#include <android/log.h>
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <cstdio>
#include <fcntl.h>
#include <signal.h>
#include <sys/syscall.h>
#include <sys/types.h>
#include <ucontext.h>
#include <unistd.h>
#include <zlib.h>

#if defined(__aarch64__) || defined(__x86_64__)
#include <libunwind.h>
#endif

namespace {

constexpr size_t MAX_FRAMES = 64;
constexpr size_t MAX_MAPS = 128;
constexpr size_t MAX_READABLE_RANGES = 1024;
constexpr size_t ALT_STACK_SIZE = 128 * 1024;
constexpr size_t TEXT_CAPACITY = 64 * 1024;
constexpr uint32_t MAP_INDEX_UNMAPPED = 0xFFFFFFFFu;

struct Frame {
    uint64_t pc;
    uint64_t sp;
    uint64_t fp;
    uint32_t map_index;
};

struct MapEntry {
    uint64_t start;
    uint64_t end;
    uint64_t offset;
    char path[192];
    bool has_path;
};

struct Frames {
    Frame items[MAX_FRAMES];
    size_t len;
    bool truncated;
};

struct AddressSpace {
    uint64_t readable_start[MAX_READABLE_RANGES];
    uint64_t readable_end[MAX_READABLE_RANGES];
    size_t readable_count;
    bool readable_overflow;
    MapEntry maps[MAX_MAPS];
    size_t map_count;
    bool map_overflow;

    bool is_readable(uint64_t address, size_t size) const {
        size_t low = 0;
        size_t high = readable_count;
        while (low < high) {
            size_t middle = low + (high - low) / 2;
            if (readable_start[middle] <= address) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        if (low == 0) return false;
        const size_t index = low - 1;
        return address >= readable_start[index] && address <= readable_end[index] &&
               size <= readable_end[index] - address;
    }

    uint32_t map_index_for(uint64_t pc) const {
        for (size_t i = 0; i < map_count; ++i) {
            if (pc >= maps[i].start && pc < maps[i].end) return static_cast<uint32_t>(i);
        }
        return MAP_INDEX_UNMAPPED;
    }
};

struct PreviousAction {
    struct sigaction action;
    bool valid;
    bool simple;
};

struct TextBuilder {
    char *data;
    size_t len;
    size_t cap;

    void text(const char *value) {
        if (value == nullptr) return;
        size_t count = std::strlen(value);
        if (len + count > cap) count = cap - len;
        std::memcpy(data + len, value, count);
        len += count;
    }

    void number(uint64_t value) {
        char digits[24];
        size_t count = 0;
        if (value == 0) {
            digits[count++] = '0';
        } else {
            while (value > 0) {
                digits[count++] = static_cast<char>('0' + value % 10);
                value /= 10;
            }
        }
        for (size_t i = count; i > 0; --i) {
            if (len < cap) data[len++] = digits[i - 1];
        }
    }

    void hex(uint64_t value) {
        static const char kHex[] = "0123456789abcdef";
        char digits[16];
        size_t count = 0;
        if (value == 0) {
            digits[count++] = '0';
        } else {
            while (value > 0) {
                digits[count++] = kHex[value & 0xF];
                value >>= 4;
            }
        }
        if (len + 2 < cap) {
            data[len++] = '0';
            data[len++] = 'x';
        }
        for (size_t i = count; i > 0; --i) {
            if (len < cap) data[len++] = digits[i - 1];
        }
    }

    void line(const char *key, const char *value) {
        text(key);
        if (len < cap) data[len++] = '=';
        text(value);
        if (len < cap) data[len++] = '\n';
    }

    void lineNumber(const char *key, uint64_t value) {
        text(key);
        if (len < cap) data[len++] = '=';
        number(value);
        if (len < cap) data[len++] = '\n';
    }
};

std::atomic<bool> g_in_handler{false};
std::atomic<bool> g_initialized{false};
AddressSpace g_space{};
Frames g_frames{};
uint8_t g_thread_name[16]{};
uint8_t g_process_name[64]{};
uint32_t g_sdk_int = 0;
PreviousAction g_previous[6]{};
void *g_old_stack = nullptr;
int g_dir_fd = -1;
char g_text[TEXT_CAPACITY]{};

constexpr int SIGNAL_LIST[6] = {SIGSEGV, SIGBUS, SIGILL, SIGFPE, SIGABRT, SIGTRAP};
static_assert(std::atomic<bool>::is_always_lock_free);

uint64_t now_ms() {
    timespec ts{};
    clock_gettime(CLOCK_REALTIME, &ts);
    return static_cast<uint64_t>(ts.tv_sec) * 1000u +
           static_cast<uint64_t>(ts.tv_nsec) / 1000000u;
}

uint32_t thread_id_u32() {
    return static_cast<uint32_t>(syscall(SYS_gettid));
}

int signal_index(int sig) {
    for (int i = 0; i < 6; ++i) {
        if (SIGNAL_LIST[i] == sig) return i;
    }
    return -1;
}

void copy_c_str(const uint8_t *src, size_t src_cap, uint8_t *dst, size_t dst_cap) {
    size_t len = 0;
    while (len < src_cap && src[len] != 0) ++len;
    if (len > dst_cap) len = dst_cap;
    if (len > 0) std::memcpy(dst, src, len);
}

bool parse_hex(const char *line, size_t len, size_t *pos, uint64_t *out) {
    uint64_t value = 0;
    size_t digits = 0;
    while (*pos < len) {
        char c = line[*pos];
        uint64_t digit;
        if (c >= '0' && c <= '9') {
            digit = static_cast<uint64_t>(c - '0');
        } else if (c >= 'a' && c <= 'f') {
            digit = static_cast<uint64_t>(c - 'a' + 10);
        } else if (c >= 'A' && c <= 'F') {
            digit = static_cast<uint64_t>(c - 'A' + 10);
        } else {
            break;
        }
        if (value > (UINT64_MAX - digit) / 16) return false;
        value = value * 16 + digit;
        ++digits;
        ++*pos;
    }
    if (digits == 0) return false;
    *out = value;
    return true;
}

bool parse_map_line(const char *line, size_t len, MapEntry *out, bool *readable,
                    bool *executable) {
    if (len < 10) return false;
    size_t pos = 0;
    uint64_t start = 0;
    uint64_t end = 0;
    uint64_t offset = 0;
    if (!parse_hex(line, len, &pos, &start)) return false;
    if (pos >= len || line[pos] != '-') return false;
    ++pos;
    if (!parse_hex(line, len, &pos, &end)) return false;
    if (pos >= len || line[pos] != ' ') return false;
    ++pos;
    if (pos + 4 > len) return false;
    *readable = line[pos] == 'r';
    *executable = line[pos + 2] == 'x';
    pos += 4;
    if (pos >= len || line[pos] != ' ') return false;
    ++pos;
    if (!parse_hex(line, len, &pos, &offset)) return false;
    out->start = start;
    out->end = end;
    out->offset = offset;
    out->has_path = false;
    out->path[0] = 0;
    for (size_t i = pos; i + 1 < len; ++i) {
        if (line[i] == ' ' && line[i + 1] == '/') {
            size_t path_len = len - i - 1;
            if (path_len >= sizeof(out->path)) path_len = sizeof(out->path) - 1;
            std::memcpy(out->path, line + i + 1, path_len);
            out->path[path_len] = 0;
            out->has_path = true;
            break;
        }
    }
    return true;
}

void capture_address_space(AddressSpace *space) {
    space->readable_count = 0;
    space->readable_overflow = false;
    space->map_count = 0;
    space->map_overflow = false;
    int fd = open("/proc/self/maps", O_RDONLY);
    if (fd < 0) return;
    uint8_t buf[8192];
    uint8_t carry[8192];
    size_t carry_len = 0;
    uint8_t data[16384];
    while (true) {
        ssize_t n = read(fd, buf, sizeof(buf));
        if (n <= 0) break;
        size_t carried = carry_len;
        size_t total = carried + static_cast<size_t>(n);
        if (total > sizeof(data)) total = sizeof(data);
        if (carried > 0) std::memcpy(data, carry, carried);
        carry_len = 0;
        size_t copy = total - carried;
        if (copy > static_cast<size_t>(n)) copy = static_cast<size_t>(n);
        std::memcpy(data + carried, buf, copy);
        size_t start = 0;
        while (start < total) {
            size_t end = start;
            while (end < total && data[end] != '\n') ++end;
            if (end > start) {
                MapEntry map{};
                bool readable = false;
                bool executable = false;
                if (parse_map_line(reinterpret_cast<const char *>(data + start), end - start,
                                   &map, &readable, &executable)) {
                    if (readable) {
                        if (space->readable_count < MAX_READABLE_RANGES) {
                            space->readable_start[space->readable_count] = map.start;
                            space->readable_end[space->readable_count] = map.end;
                            ++space->readable_count;
                        } else {
                            space->readable_overflow = true;
                        }
                    }
                    if (executable) {
                        if (space->map_count < MAX_MAPS) {
                            space->maps[space->map_count] = map;
                            ++space->map_count;
                        } else {
                            space->map_overflow = true;
                        }
                    }
                }
            }
            if (end < total) {
                start = end + 1;
            } else {
                carry_len = total - start;
                if (carry_len > sizeof(carry)) carry_len = sizeof(carry);
                std::memcpy(carry, data + start, carry_len);
                break;
            }
        }
    }
    close(fd);
}

uint64_t read_u64(uint64_t address) {
    uint64_t value = 0;
    std::memcpy(&value, reinterpret_cast<const void *>(address), sizeof(value));
    return value;
}

void push_frame(Frames *frames, uint64_t pc, uint64_t sp, uint64_t fp) {
    if (frames->len > 0 && frames->items[frames->len - 1].pc == pc) return;
    if (frames->len < MAX_FRAMES) {
        frames->items[frames->len] = Frame{pc, sp, fp, MAP_INDEX_UNMAPPED};
        ++frames->len;
    } else {
        frames->truncated = true;
    }
}

#if defined(__aarch64__) || defined(__x86_64__)
void capture_cfi(uint64_t pc, uint64_t sp, uint64_t fp, uint64_t lr, Frames *frames,
                 const AddressSpace *space) {
    (void) lr;
    if (pc == 0 || sp == 0 || !space->is_readable(sp, sizeof(uint64_t))) return;
    unw_context_t local{};
    unw_cursor_t cursor{};
    if (unw_getcontext(&local) != 0) return;
    if (unw_init_local(&cursor, &local) != 0) return;
    if (unw_set_reg(&cursor, UNW_REG_IP, pc) != 0) return;
    if (unw_set_reg(&cursor, UNW_REG_SP, sp) != 0) return;
#if defined(__aarch64__)
    if (unw_set_reg(&cursor, UNW_AARCH64_FP, fp) != 0) return;
    if (unw_set_reg(&cursor, UNW_AARCH64_X30, lr) != 0) return;
#else
    if (unw_set_reg(&cursor, UNW_X86_64_RBP, fp) != 0) return;
#endif
    for (;;) {
        int rc = unw_step(&cursor);
        if (rc <= 0) return;
        unw_word_t ip = 0;
        if (unw_get_reg(&cursor, UNW_REG_IP, &ip) != 0 || ip == 0) return;
        unw_word_t next_sp = 0;
        unw_word_t next_fp = 0;
        (void) unw_get_reg(&cursor, UNW_REG_SP, &next_sp);
#if defined(__aarch64__)
        (void) unw_get_reg(&cursor, UNW_AARCH64_FP, &next_fp);
#else
        (void) unw_get_reg(&cursor, UNW_X86_64_RBP, &next_fp);
#endif
        if (frames->len >= MAX_FRAMES) {
            frames->truncated = true;
            return;
        }
        push_frame(frames, static_cast<uint64_t>(ip), static_cast<uint64_t>(next_sp),
                   static_cast<uint64_t>(next_fp));
    }
}
#endif

void capture_frame_pointer(uint64_t fp, Frames *frames, const AddressSpace *space) {
    uint64_t current_fp = fp;
    uint64_t previous_return = 0;
    size_t count = 0;
    while (current_fp != 0 && count < MAX_FRAMES) {
        if (current_fp % 8 != 0 || current_fp < 0x1000) break;
        if (!space->is_readable(current_fp, 16)) break;
        uint64_t next_fp = read_u64(current_fp);
        uint64_t return_pc = read_u64(current_fp + 8);
        if (return_pc == 0 || return_pc == previous_return) break;
        push_frame(frames, return_pc, 0, current_fp);
        previous_return = return_pc;
        current_fp = next_fp;
        ++count;
    }
}

Frames capture_frames(uint64_t pc, uint64_t sp, uint64_t fp, uint64_t lr,
                      const AddressSpace *space) {
    (void) lr;
    Frames frames{};
    frames.len = 0;
    frames.truncated = false;
    if (pc != 0) push_frame(&frames, pc, sp, fp);
#if defined(__aarch64__) || defined(__x86_64__)
    capture_cfi(pc, sp, fp, lr, &frames, space);
#endif
    if (frames.len < 3 && space->is_readable(fp, 16)) {
        capture_frame_pointer(fp, &frames, space);
    }
    for (size_t i = 0; i < frames.len; ++i) {
        frames.items[i].map_index = space->map_index_for(frames.items[i].pc);
    }
    return frames;
}

void read_signal_context(void *context, uint64_t *pc, uint64_t *sp, uint64_t *fp,
                         uint64_t *lr) {
    *pc = 0;
    *sp = 0;
    *fp = 0;
    *lr = 0;
    if (context == nullptr) return;
    const ucontext_t *uc = static_cast<const ucontext_t *>(context);
#if defined(__aarch64__)
    *pc = static_cast<uint64_t>(uc->uc_mcontext.pc);
    *sp = static_cast<uint64_t>(uc->uc_mcontext.sp);
    *fp = static_cast<uint64_t>(uc->uc_mcontext.regs[29]);
    *lr = static_cast<uint64_t>(uc->uc_mcontext.regs[30]);
#elif defined(__x86_64__)
    *pc = static_cast<uint64_t>(uc->uc_mcontext.gregs[REG_RIP]);
    *sp = static_cast<uint64_t>(uc->uc_mcontext.gregs[REG_RSP]);
    *fp = static_cast<uint64_t>(uc->uc_mcontext.gregs[REG_RBP]);
#elif defined(__arm__)
    *pc = static_cast<uint64_t>(uc->uc_mcontext.arm_pc);
    *sp = static_cast<uint64_t>(uc->uc_mcontext.arm_sp);
    *fp = static_cast<uint64_t>(uc->uc_mcontext.arm_fp);
    *lr = static_cast<uint64_t>(uc->uc_mcontext.arm_lr);
#endif
}

uint64_t fault_address(void *context) {
    if (context == nullptr) return 0;
    const ucontext_t *uc = static_cast<const ucontext_t *>(context);
#if defined(__aarch64__)
    return static_cast<uint64_t>(uc->uc_mcontext.fault_address);
#elif defined(__x86_64__)
    return static_cast<uint64_t>(uc->uc_mcontext.gregs[REG_CR2]);
#else
    (void) uc;
    return 0;
#endif
}

void get_thread_name(uint8_t out[16]) {
    std::memset(out, 0, 16);
    const char prefix[] = "/proc/self/task/";
    char path[64]{};
    size_t cursor = 0;
    const size_t prefix_len = sizeof(prefix) - 1;
    std::memcpy(path, prefix, prefix_len);
    cursor = prefix_len;
    int32_t tid = static_cast<int32_t>(syscall(SYS_gettid));
    char digits[12];
    size_t index = sizeof(digits);
    uint32_t value = static_cast<uint32_t>(tid);
    if (tid > 0) {
        while (value > 0 && index > 0) {
            --index;
            digits[index] = static_cast<char>('0' + value % 10);
            value /= 10;
        }
    }
    for (size_t i = index; i < sizeof(digits); ++i) path[cursor++] = digits[i];
    path[cursor++] = 'c';
    path[cursor++] = 'o';
    path[cursor++] = 'm';
    path[cursor++] = 'm';
    path[cursor] = 0;
    int fd = open(path, O_RDONLY);
    if (fd >= 0) {
        uint8_t buffer[256];
        ssize_t n = read(fd, buffer, sizeof(buffer));
        close(fd);
        if (n > 0) {
            size_t length = static_cast<size_t>(n);
            if (length > 16) length = 16;
            std::memcpy(out, buffer, length);
            for (size_t i = 0; i < 16; ++i) {
                if (out[i] == '\n' || out[i] == '\r') {
                    out[i] = 0;
                    break;
                }
            }
        }
    }
}

void append_escaped(TextBuilder *out, const uint8_t *value, size_t cap) {
    size_t len = 0;
    while (len < cap && value[len] != 0) ++len;
    for (size_t i = 0; i < len; ++i) {
        char c = static_cast<char>(value[i]);
        if (c == '\n' || c == '\r') c = ' ';
        if (out->len < out->cap) out->data[out->len++] = c;
    }
}

void format_name(char out[64], uint64_t ts, uint32_t pid, uint32_t tid) {
    std::memset(out, 0, 64);
    size_t index = 0;
    auto append = [&out, &index](uint64_t value) {
        char digits[24];
        size_t count = 0;
        if (value == 0) digits[count++] = '0';
        while (value > 0) {
            digits[count++] = static_cast<char>('0' + value % 10);
            value /= 10;
        }
        for (size_t i = count; i > 0 && index < 63; --i) out[index++] = digits[i - 1];
    };
    append(ts);
    out[index++] = '-';
    append(pid);
    out[index++] = '-';
    append(tid);
    out[index++] = '-';
    const char suffix[] = "native.xcr";
    for (size_t i = 0; i < sizeof(suffix) - 1 && index < 63; ++i) out[index++] = suffix[i];
    out[index] = 0;
}

void publish_record(size_t length, int dir_fd, uint32_t pid, uint32_t tid, uint64_t ts) {
    char name[64];
    format_name(name, ts, pid, tid);
    char temp_name[72];
    size_t len = 0;
    while (len < 63 && name[len] != 0) {
        temp_name[len] = name[len];
        ++len;
    }
    const char suffix[] = ".tmp";
    for (size_t i = 0; i < 4; ++i) temp_name[len++] = suffix[i];
    temp_name[len] = 0;
    int fd = openat(dir_fd, temp_name, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600);
    if (fd < 0) {
        __android_log_print(ANDROID_LOG_ERROR, "XPatchCrash", "openat failed");
        return;
    }
    size_t written = 0;
    while (written < length) {
        ssize_t n = write(fd, g_text + written, length - written);
        if (n <= 0) break;
        written += static_cast<size_t>(n);
    }
    close(fd);
    if (written != length) {
        unlinkat(dir_fd, temp_name, 0);
        return;
    }
    if (renameat(dir_fd, temp_name, dir_fd, name) != 0) {
        unlinkat(dir_fd, temp_name, 0);
        __android_log_print(ANDROID_LOG_ERROR, "XPatchCrash", "renameat failed");
    }
}

[[noreturn]] void forward_default(int sig) {
    struct sigaction action{};
    action.sa_handler = SIG_DFL;
    sigemptyset(&action.sa_mask);
    action.sa_flags = 0;
    sigaction(sig, &action, nullptr);
    sigset_t set;
    sigemptyset(&set);
    sigaddset(&set, sig);
    sigprocmask(SIG_UNBLOCK, &set, nullptr);
    pid_t pid = getpid();
    long tid = syscall(SYS_gettid);
    syscall(SYS_tgkill, pid, tid, sig);
    _exit(128 + sig);
}

void forward_previous(int sig, siginfo_t *info, void *context) {
    int index = signal_index(sig);
    PreviousAction previous = index >= 0 ? g_previous[index] : PreviousAction{};
    if (!previous.valid) {
        forward_default(sig);
    }
    uintptr_t handler = previous.simple
        ? reinterpret_cast<uintptr_t>(previous.action.sa_handler)
        : reinterpret_cast<uintptr_t>(previous.action.sa_sigaction);
    if (handler == 0 ||
        handler == reinterpret_cast<uintptr_t>(SIG_DFL) ||
        handler == reinterpret_cast<uintptr_t>(SIG_IGN)) {
        forward_default(sig);
    }
    if ((previous.action.sa_flags & SA_RESETHAND) != 0) {
        struct sigaction action{};
        action.sa_handler = SIG_DFL;
        sigemptyset(&action.sa_mask);
        action.sa_flags = 0;
        sigaction(sig, &action, nullptr);
    }
    sigset_t old_mask;
    sigprocmask(SIG_BLOCK, &previous.action.sa_mask, &old_mask);
    if ((previous.action.sa_flags & SA_NODEFER) != 0) {
        sigset_t set;
        sigemptyset(&set);
        sigaddset(&set, sig);
        sigprocmask(SIG_UNBLOCK, &set, nullptr);
    }
    if (previous.simple) {
        previous.action.sa_handler(sig);
    } else {
        previous.action.sa_sigaction(sig, info, context);
    }
    sigprocmask(SIG_SETMASK, &old_mask, nullptr);
}

void build_text(uint64_t ts, uint32_t tid, int sig, uint32_t sigcode, uint64_t fault,
                uint64_t pc, uint64_t sp, uint64_t fp, uint64_t lr) {
    TextBuilder out{g_text, 0, TEXT_CAPACITY};
    out.text("XCR1 native\n");
    out.lineNumber("time", ts);
    out.lineNumber("pid", static_cast<uint64_t>(getpid()));
    out.lineNumber("tid", tid);
    out.text("process=");
    append_escaped(&out, g_process_name, 64);
    out.text("\nthread=");
    append_escaped(&out, g_thread_name, 16);
    out.text("\n");
    out.lineNumber("sdk", g_sdk_int);
    out.lineNumber("signal", static_cast<uint64_t>(sig));
    out.lineNumber("sigcode", sigcode);
    out.text("fault=");
    out.hex(fault);
    out.text("\npc=");
    out.hex(pc);
    out.text("\nsp=");
    out.hex(sp);
    out.text("\nfp=");
    out.hex(fp);
    out.text("\nlr=");
    out.hex(lr);
    out.text("\n---\n");
    for (size_t i = 0; i < g_frames.len; ++i) {
        const Frame &frame = g_frames.items[i];
        out.text("#");
        out.number(i);
        out.text(" pc=");
        out.hex(frame.pc);
        if (frame.map_index != MAP_INDEX_UNMAPPED && frame.map_index < g_space.map_count) {
            const MapEntry &map = g_space.maps[frame.map_index];
            uint64_t offset = map.offset + (frame.pc - map.start);
            out.text(" ");
            if (map.has_path) out.text(map.path); else out.text("?");
            out.text("+");
            out.hex(offset);
        }
        out.text("\n");
    }
    size_t prefix_len = out.len;
    uint32_t sum = static_cast<uint32_t>(
        crc32(0L, reinterpret_cast<const Bytef *>(g_text), static_cast<uInt>(prefix_len)));
    out.text("crc32=");
    out.hex(sum);
    out.text("\nbytes=");
    out.number(prefix_len);
    out.text("\nXCR1-END\n");
    if (out.len < TEXT_CAPACITY) g_text[out.len] = 0;
}

void xp_crash_handler(int sig, siginfo_t *info, void *context) {
    if (g_in_handler.exchange(true, std::memory_order_seq_cst)) {
        forward_default(sig);
    }
    capture_address_space(&g_space);
    uint64_t pc = 0;
    uint64_t sp = 0;
    uint64_t fp = 0;
    uint64_t lr = 0;
    read_signal_context(context, &pc, &sp, &fp, &lr);
    uint64_t fault = fault_address(context);
    uint32_t sigcode = info == nullptr ? 0 : static_cast<uint32_t>(info->si_code);
    g_frames = capture_frames(pc, sp, fp, lr, &g_space);
    get_thread_name(g_thread_name);
    uint64_t ts = now_ms();
    uint32_t tid = thread_id_u32();
    build_text(ts, tid, sig, sigcode, fault, pc, sp, fp, lr);
    size_t length = std::strlen(g_text);
    publish_record(length, g_dir_fd, static_cast<uint32_t>(getpid()), tid, ts);
    forward_previous(sig, info, context);
}

void install_handlers() {
    for (int i = 0; i < 6; ++i) {
        struct sigaction action{};
        action.sa_flags = SA_SIGINFO | SA_ONSTACK;
        sigemptyset(&action.sa_mask);
        action.sa_sigaction = xp_crash_handler;
        struct sigaction previous{};
        int rc = sigaction(SIGNAL_LIST[i], &action, &previous);
        if (rc != 0) continue;
        PreviousAction previous_action{};
        previous_action.action = previous;
        previous_action.valid = true;
        previous_action.simple = (previous.sa_flags & SA_SIGINFO) == 0;
        g_previous[i] = previous_action;
    }
}

void init_alt_stack() {
    size_t size = static_cast<size_t>(SIGSTKSZ) > ALT_STACK_SIZE
        ? static_cast<size_t>(SIGSTKSZ)
        : ALT_STACK_SIZE;
    void *stack = std::malloc(size);
    if (stack == nullptr) return;
    stack_t alt{};
    alt.ss_sp = stack;
    alt.ss_flags = 0;
    alt.ss_size = size;
    if (sigaltstack(&alt, nullptr) != 0) {
        std::free(stack);
        return;
    }
    g_old_stack = stack;
}

}

extern "C" int xp_crash_init(const char *dir, uint32_t sdk_int, const char *process) {
    if (g_initialized.load(std::memory_order_seq_cst)) return 0;
    if (dir == nullptr) return -1;
    int fd = open(dir, O_RDONLY | O_DIRECTORY | O_CLOEXEC);
    if (fd < 0) return -2;
    int probe = openat(fd, ".probe", O_WRONLY | O_CREAT | O_EXCL | O_CLOEXEC, 0600);
    if (probe < 0) {
        close(fd);
        return -3;
    }
    unlinkat(fd, ".probe", 0);
    g_dir_fd = fd;
    g_sdk_int = sdk_int;
    if (process != nullptr) {
        size_t len = 0;
        while (len < 64 && process[len] != 0) ++len;
        std::memcpy(g_process_name, process, len);
    }
    (void) crc32(0L, Z_NULL, 0);
    install_handlers();
    init_alt_stack();
    g_initialized.store(true, std::memory_order_seq_cst);
    return 0;
}
