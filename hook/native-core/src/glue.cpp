#include <jni.h>

#include <android/log.h>

#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <cerrno>
#include <mutex>
#include <string>
#include <string_view>
#include <unordered_map>
#include <algorithm>
#include <vector>

#include <elf.h>
#include <link.h>
#include <sys/stat.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <unistd.h>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <csignal>

extern "C" int xp_crash_init(const char *dir, uint32_t sdk_int, const char *process);

#include "lsplant.hpp"
#include "dobby.h"
#include "xdl.h"

namespace {

constexpr const char *kTag = "XPatchCore";

void logv(const char *fmt, ...) {
    va_list ap;
    va_start(ap, fmt);
    __android_log_vprint(ANDROID_LOG_INFO, kTag, fmt, ap);
    va_end(ap);
}

struct SymbolEntry {
    std::string_view name;
    uintptr_t addr;
};

std::mutex g_syms_lock;
void *g_xdl_handle = nullptr;
bool g_xdl_opened = false;
bool g_symbol_index_built = false;
std::vector<SymbolEntry> g_symbol_index;
std::unordered_map<std::string, void *> g_exact_cache;
std::unordered_map<std::string, void *> g_prefix_cache;

bool ensure_xdl_handle_locked() {
    if (g_xdl_opened) return g_xdl_handle != nullptr;
    g_xdl_opened = true;
    g_xdl_handle = xdl_open("libart.so", XDL_DEFAULT);
    if (g_xdl_handle == nullptr) {
        logv("xdl open libart.so failed");
        return false;
    }
    return true;
}

void collect_symbol(const char *name, void *addr, size_t, void *data) {
    static_cast<std::vector<SymbolEntry> *>(data)->push_back(
        SymbolEntry{std::string_view(name), reinterpret_cast<uintptr_t>(addr)});
}

const std::vector<SymbolEntry> &symbol_index_locked() {
    if (g_symbol_index_built) return g_symbol_index;
    g_symbol_index_built = true;
    std::vector<SymbolEntry> symbols;
    xdl_iterate_symbols(g_xdl_handle, collect_symbol, &symbols);
    std::stable_sort(symbols.begin(), symbols.end(),
                     [](const SymbolEntry &a, const SymbolEntry &b) { return a.name < b.name; });
    symbols.erase(std::unique(symbols.begin(), symbols.end(),
                              [](const SymbolEntry &a, const SymbolEntry &b) {
                                  return a.name == b.name;
                              }),
                  symbols.end());
    g_symbol_index = std::move(symbols);
    logv("xdl symbol index: %zu symbols", g_symbol_index.size());
    return g_symbol_index;
}

void *exact_from_index_locked(std::string_view name) {
    const auto &symbols = symbol_index_locked();
    auto it = std::lower_bound(
        symbols.begin(), symbols.end(), name,
        [](const SymbolEntry &entry, std::string_view value) { return entry.name < value; });
    if (it == symbols.end() || it->name != name) return nullptr;
    return reinterpret_cast<void *>(it->addr);
}

bool init_symbols() {
    std::lock_guard<std::mutex> guard(g_syms_lock);
    return ensure_xdl_handle_locked();
}

void *resolve_exact(std::string_view name) {
    std::lock_guard<std::mutex> guard(g_syms_lock);
    if (!ensure_xdl_handle_locked()) return nullptr;
    std::string key(name);
    auto cached = g_exact_cache.find(key);
    if (cached != g_exact_cache.end()) return cached->second;
    void *addr = xdl_sym(g_xdl_handle, key.c_str(), nullptr);
    if (addr == nullptr) addr = exact_from_index_locked(name);
    g_exact_cache.emplace(std::move(key), addr);
    return addr;
}

void *resolve_prefix(std::string_view prefix) {
    std::lock_guard<std::mutex> guard(g_syms_lock);
    if (!ensure_xdl_handle_locked()) return nullptr;
    std::string key(prefix);
    auto cached = g_prefix_cache.find(key);
    if (cached != g_prefix_cache.end()) return cached->second;
    void *addr = xdl_sym(g_xdl_handle, key.c_str(), nullptr);
    if (addr == nullptr) {
        const auto &symbols = symbol_index_locked();
        auto it = std::lower_bound(
            symbols.begin(), symbols.end(), prefix,
            [](const SymbolEntry &entry, std::string_view value) { return entry.name < value; });
        if (it != symbols.end() && it->name.size() >= prefix.size()
            && it->name.compare(0, prefix.size(), prefix) == 0) {
            addr = reinterpret_cast<void *>(it->addr);
        }
    }
    g_prefix_cache.emplace(std::move(key), addr);
    return addr;
}

void set_hidden_api_exemptions(JNIEnv *env) {
    void *fn = resolve_prefix(
        "_ZN3artL32VMRuntime_setHiddenApiExemptionsEP7_JNIEnvP7_jclassP13_jobjectArray");
    if (!fn) {
        logv("hidden api exemptions symbol not found");
        return;
    }
    jclass string_cls = env->FindClass("java/lang/String");
    if (!string_cls) {
        env->ExceptionClear();
        logv("string class not found");
        return;
    }
    jobjectArray arr = env->NewObjectArray(1, string_cls, nullptr);
    if (!arr) {
        env->ExceptionClear();
        logv("exemptions array alloc failed");
        return;
    }
    jstring v = env->NewStringUTF("L");
    if (!v) {
        env->ExceptionClear();
        logv("exemptions string alloc failed");
        return;
    }
    env->SetObjectArrayElement(arr, 0, v);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        logv("exemptions element set failed");
        return;
    }
    using Fn = void (*)(JNIEnv *, jclass, jobjectArray);
    reinterpret_cast<Fn>(fn)(env, nullptr, arr);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        logv("hidden api exemptions call failed");
        return;
    }
    logv("hidden api exemptions set");
}

void *inline_hooker(void *target, void *hooker) {
    void *backup = nullptr;
    int rc = DobbyHook(target, reinterpret_cast<dobby_dummy_func_t>(hooker),
                       reinterpret_cast<dobby_dummy_func_t *>(&backup));
    if (rc != 0) {
        return nullptr;
    }
    return backup;
}

bool inline_unhooker(void *func) { return DobbyDestroy(func) == 0; }

struct CallbackIds {
    jmethodID ctor;
    jmethodID callback;
    jfieldID backup;
};

std::mutex g_callback_cache_lock;
std::vector<std::pair<jclass, CallbackIds>> g_callback_cache;
jclass g_method_class = nullptr;
jmethodID g_method_invoke = nullptr;

bool init_jni_cache(JNIEnv *env) {
    jclass local = env->FindClass("java/lang/reflect/Method");
    if (local == nullptr) {
        env->ExceptionClear();
        return false;
    }
    g_method_class = reinterpret_cast<jclass>(env->NewGlobalRef(local));
    env->DeleteLocalRef(local);
    if (g_method_class == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return false;
    }
    g_method_invoke = env->GetMethodID(g_method_class, "invoke",
                                       "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;");
    if (g_method_invoke == nullptr) {
        env->ExceptionClear();
        env->DeleteGlobalRef(g_method_class);
        g_method_class = nullptr;
        return false;
    }
    return true;
}

bool get_callback_ids(JNIEnv *env, jclass callback_cls, CallbackIds *out) {
    std::lock_guard<std::mutex> guard(g_callback_cache_lock);
    for (const auto &entry : g_callback_cache) {
        if (env->IsSameObject(entry.first, callback_cls)) {
            *out = entry.second;
            return true;
        }
    }
    CallbackIds ids{};
    ids.ctor = env->GetMethodID(callback_cls, "<init>", "(Ljava/lang/reflect/Executable;)V");
    if (ids.ctor == nullptr) {
        logv("callback ctor not found");
        env->ExceptionClear();
        return false;
    }
    ids.callback = env->GetMethodID(callback_cls, "callback",
                                    "([Ljava/lang/Object;)Ljava/lang/Object;");
    if (ids.callback == nullptr) {
        logv("callback method not found");
        env->ExceptionClear();
        return false;
    }
    ids.backup = env->GetFieldID(callback_cls, "backup", "Ljava/lang/reflect/Executable;");
    if (ids.backup == nullptr) env->ExceptionClear();
    jclass global = reinterpret_cast<jclass>(env->NewGlobalRef(callback_cls));
    if (global == nullptr) return false;
    g_callback_cache.emplace_back(global, ids);
    *out = ids;
    return true;
}

jobject do_hook(JNIEnv *env, jobject target, jclass callback_cls) {
    CallbackIds ids{};
    if (!get_callback_ids(env, callback_cls, &ids)) return nullptr;
    jobject callback = env->NewObject(callback_cls, ids.ctor, target);
    if (!callback) {
        logv("callback alloc failed");
        env->ExceptionClear();
        return nullptr;
    }
    jobject cb_method = env->ToReflectedMethod(callback_cls, ids.callback, JNI_FALSE);
    if (!cb_method) {
        logv("callback reflect failed");
        env->ExceptionClear();
        return nullptr;
    }
    jobject backup = lsplant::Hook(env, target, callback, cb_method);
    if (!backup) {
        logv("lsplant hook failed");
        env->ExceptionClear();
        return nullptr;
    }
    logv("lsplant hook ok backup=%p", reinterpret_cast<void *>(backup));
    if (ids.backup) env->SetObjectField(callback, ids.backup, backup);
    return callback;
}

jboolean native_hook_method(JNIEnv *env, jclass, jobject target, jclass callback_cls) {
    jobject callback = do_hook(env, target, callback_cls);
    return callback != nullptr ? JNI_TRUE : JNI_FALSE;
}

jboolean native_deopt(JNIEnv *env, jclass, jobject target) {
    return lsplant::Deoptimize(env, target) ? JNI_TRUE : JNI_FALSE;
}

jobject native_invoke(JNIEnv *env, jclass, jobject backup, jobject this_obj,
                      jobjectArray args) {
    if (g_method_invoke == nullptr) return nullptr;
    return env->CallObjectMethod(backup, g_method_invoke, this_obj, args);
}

void native_disable_profile_saver(JNIEnv *, jclass) {}

bool init_lsplant(JNIEnv *env) {
    if (!init_symbols()) return false;
    lsplant::InitInfo info{};
    info.inline_hooker = [](void *target, void *hooker) { return inline_hooker(target, hooker); };
    info.inline_unhooker = [](void *func) { return inline_unhooker(func); };
    info.art_symbol_resolver = [](std::string_view name) { return resolve_exact(name); };
    info.art_symbol_prefix_resolver = [](std::string_view prefix) { return resolve_prefix(prefix); };
    info.generated_field_name = "backup";
    return lsplant::Init(env, info);
}

}

namespace io_redirect {

std::recursive_mutex g_lock;
std::string g_self;
std::string g_self_alt;
std::string g_self_name;
std::string g_source;
bool g_installed = false;
int g_hit_count = 0;
bool g_miss_logged = false;

using openat_t = int (*)(int, const char *, int, ...);
using open_t = int (*)(const char *, int, ...);
using fopen_t = FILE *(*)(const char *, const char *);

dobby_dummy_func_t g_openat_raw = nullptr;
dobby_dummy_func_t g_open_raw = nullptr;
dobby_dummy_func_t g_fopen_raw = nullptr;
bool g_openat_hooked = false;
bool g_open_hooked = false;
bool g_fopen_hooked = false;

std::string strip_deleted(const char *path) {
    std::string value(path);
    const std::string suffix = " (deleted)";
    if (value.size() > suffix.size()
        && value.compare(value.size() - suffix.size(), suffix.size(), suffix) == 0) {
        value.erase(value.size() - suffix.size());
    }
    return value;
}

std::string swap_user_prefix(const std::string &path) {
    const std::string data_prefix = "/data/data/";
    const std::string user_prefix = "/data/user/0/";
    if (path.compare(0, data_prefix.size(), data_prefix) == 0) {
        return user_prefix + path.substr(data_prefix.size());
    }
    if (path.compare(0, user_prefix.size(), user_prefix) == 0) {
        return data_prefix + path.substr(user_prefix.size());
    }
    return std::string();
}

std::string base_name_of(const std::string &path) {
    size_t slash = path.find_last_of('/');
    if (slash == std::string::npos) return path;
    return path.substr(slash + 1);
}

bool is_self_apk(const char *path) {
    if (g_self.empty()) return false;
    if (g_self == path) return true;
    if (!g_self_alt.empty() && g_self_alt == path) return true;
    std::string normalized = strip_deleted(path);
    if (g_self == normalized) return true;
    if (!g_self_alt.empty() && g_self_alt == normalized) return true;
    return false;
}

bool looks_like_self(const char *path) {
    if (g_self_name.empty()) return false;
    return strstr(path, g_self_name.c_str()) != nullptr;
}

const char *redirect(const char *path) {
    if (path == nullptr) return path;
    std::lock_guard<std::recursive_mutex> guard(g_lock);
    if (g_source.empty()) return path;
    if (is_self_apk(path)) {
        if (g_hit_count < 8) {
            g_hit_count++;
            logv("io_redirect hit #%d -> %s", g_hit_count, g_source.c_str());
        } else if (g_hit_count == 8) {
            g_hit_count++;
            logv("io_redirect hit 命中已确认，后续不再逐条记录");
        }
        return g_source.c_str();
    }
    if (!g_miss_logged && looks_like_self(path)) {
        g_miss_logged = true;
        logv("io_redirect miss 形似本包但未匹配: %s", path);
    }
    return path;
}

int g_maps_hit = 0;

bool is_proc_maps(const char *path) {
    if (path == nullptr) return false;
    if (strncmp(path, "/proc/", 6) != 0) return false;
    size_t len = strlen(path);
    if (len >= 5 && strcmp(path + len - 5, "/maps") == 0) return true;
    if (len >= 6 && strcmp(path + len - 6, "/smaps") == 0) return true;
    return false;
}

bool hidden_line(const std::string &line) {
    if (line.find("hook_core") != std::string::npos) return true;
    if (line.find("/xp/") != std::string::npos) return true;
    if (line.find("libnpth") != std::string::npos) return true;
    return false;
}

int build_filtered_maps() {
    open_t raw = reinterpret_cast<open_t>(g_open_raw);
    if (raw == nullptr) return -1;
    int source = raw("/proc/self/maps", O_RDONLY | O_CLOEXEC, 0);
    if (source < 0) return -1;
    std::string content;
    char buffer[8192];
    ssize_t read;
    while ((read = ::read(source, buffer, sizeof(buffer))) > 0) {
        content.append(buffer, static_cast<size_t>(read));
    }
    ::close(source);
    std::string filtered;
    filtered.reserve(content.size());
    size_t start = 0;
    while (start < content.size()) {
        size_t end = content.find('\n', start);
        if (end == std::string::npos) end = content.size();
        std::string line = content.substr(start, end - start);
        if (!hidden_line(line)) {
            filtered.append(line);
            filtered.push_back('\n');
        }
        start = end + 1;
    }
    int fd = static_cast<int>(syscall(SYS_memfd_create, "maps", 1U));
    if (fd < 0) return -1;
    size_t written = 0;
    while (written < filtered.size()) {
        ssize_t chunk = ::write(fd, filtered.data() + written, filtered.size() - written);
        if (chunk <= 0) {
            ::close(fd);
            return -1;
        }
        written += static_cast<size_t>(chunk);
    }
    lseek(fd, 0, SEEK_SET);
    if (g_maps_hit < 6) {
        g_maps_hit++;
        logv("io_redirect maps 已过滤 #%d（隐藏 %zu 字节）", g_maps_hit,
             content.size() - filtered.size());
    }
    return fd;
}

int openat_hook(int dirfd, const char *path, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) != 0) {
        va_list ap;
        va_start(ap, flags);
        mode = static_cast<mode_t>(va_arg(ap, int));
        va_end(ap);
    }
    openat_t raw = reinterpret_cast<openat_t>(g_openat_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    if (is_proc_maps(path)) {
        int mapsFd = build_filtered_maps();
        if (mapsFd >= 0) return mapsFd;
    }
    const char *next = redirect(path);
    if (next != path) {
        return raw(AT_FDCWD, next, flags, mode);
    }
    return raw(dirfd, path, flags, mode);
}

int open_hook(const char *path, int flags, ...) {
    mode_t mode = 0;
    if ((flags & O_CREAT) != 0) {
        va_list ap;
        va_start(ap, flags);
        mode = static_cast<mode_t>(va_arg(ap, int));
        va_end(ap);
    }
    open_t raw = reinterpret_cast<open_t>(g_open_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    if (is_proc_maps(path)) {
        int mapsFd = build_filtered_maps();
        if (mapsFd >= 0) return mapsFd;
    }
    const char *next = redirect(path);
    if (next != path) {
        return raw(next, flags, mode);
    }
    return raw(path, flags, mode);
}

FILE *fopen_hook(const char *path, const char *mode) {
    fopen_t raw = reinterpret_cast<fopen_t>(g_fopen_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return nullptr;
    }
    if (is_proc_maps(path)) {
        int mapsFd = build_filtered_maps();
        if (mapsFd >= 0) {
            FILE *file = fdopen(mapsFd, "r");
            if (file != nullptr) return file;
            ::close(mapsFd);
        }
    }
    const char *next = redirect(path);
    return raw(next, mode);
}

using openat2_t = int (*)(int, const char *, void *, size_t);

dobby_dummy_func_t g_openat2_raw = nullptr;
bool g_openat2_hooked = false;

int openat2_hook(int dirfd, const char *path, void *how, size_t size) {
    openat2_t raw = reinterpret_cast<openat2_t>(g_openat2_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    const char *next = redirect(path);
    if (next != path) {
        return raw(AT_FDCWD, next, how, size);
    }
    return raw(dirfd, path, how, size);
}

int hook_openat2() {
    if (g_openat2_hooked) return 1;
    void *addr = dlsym(RTLD_DEFAULT, "openat2");
    if (addr == nullptr) {
        logv("io_redirect: openat2 符号不存在（旧 bionic 或不经该入口）");
        return 0;
    }
    dobby_dummy_func_t raw = nullptr;
    int rc = DobbyHook(addr, reinterpret_cast<dobby_dummy_func_t>(openat2_hook), &raw);
    if (rc != 0 || raw == nullptr) {
        logv("io_redirect: openat2 hook 失败 rc=%d", rc);
        return 0;
    }
    g_openat2_raw = raw;
    g_openat2_hooked = true;
    logv("io_redirect: openat2 hook ok");
    return 1;
}

using stat_t = int (*)(const char *, struct stat *);
using lstat_t = int (*)(const char *, struct stat *);
using fstatat_t = int (*)(int, const char *, struct stat *, int);
using statx_t = int (*)(int, const char *, int, unsigned, struct statx *);

dobby_dummy_func_t g_stat_raw = nullptr;
dobby_dummy_func_t g_lstat_raw = nullptr;
dobby_dummy_func_t g_fstatat_raw = nullptr;
dobby_dummy_func_t g_statx_raw = nullptr;
int g_stat_hit = 0;

void spoof_size(const char *path, struct stat *buf, stat_t raw) {
    if (buf == nullptr || raw == nullptr || g_source.empty() || !is_self_apk(path)) {
        return;
    }
    struct stat src{};
    if (raw(g_source.c_str(), &src) != 0) {
        return;
    }
    if (buf->st_size == src.st_size) {
        return;
    }
    buf->st_size = src.st_size;
    if (g_stat_hit < 6) {
        g_stat_hit++;
        logv("io_redirect stat size 已伪装 #%d -> %lld", g_stat_hit,
             static_cast<long long>(src.st_size));
    }
}

int stat_hook(const char *path, struct stat *buf) {
    stat_t raw = reinterpret_cast<stat_t>(g_stat_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    int rc = raw(path, buf);
    if (rc == 0) {
        spoof_size(path, buf, raw);
    }
    return rc;
}

int lstat_hook(const char *path, struct stat *buf) {
    lstat_t raw = reinterpret_cast<lstat_t>(g_lstat_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    int rc = raw(path, buf);
    if (rc == 0) {
        spoof_size(path, buf, reinterpret_cast<stat_t>(g_stat_raw));
    }
    return rc;
}

int fstatat_hook(int dirfd, const char *path, struct stat *buf, int flags) {
    fstatat_t raw = reinterpret_cast<fstatat_t>(g_fstatat_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    int rc = raw(dirfd, path, buf, flags);
    if (rc == 0 && dirfd == AT_FDCWD) {
        spoof_size(path, buf, reinterpret_cast<stat_t>(g_stat_raw));
    }
    return rc;
}

int statx_hook(int dirfd, const char *path, int flags, unsigned mask, struct statx *buf) {
    statx_t raw = reinterpret_cast<statx_t>(g_statx_raw);
    if (raw == nullptr) {
        errno = ENOSYS;
        return -1;
    }
    int rc = raw(dirfd, path, flags, mask, buf);
    if (rc == 0 && dirfd == AT_FDCWD && buf != nullptr && g_source.size() > 0 && is_self_apk(path)) {
        struct statx src{};
        if (raw(AT_FDCWD, g_source.c_str(), flags, STATX_SIZE, &src) == 0
            && (src.stx_mask & STATX_SIZE) != 0
            && (buf->stx_mask & STATX_SIZE) != 0
            && buf->stx_size != src.stx_size) {
            buf->stx_size = src.stx_size;
            if (g_stat_hit < 6) {
                g_stat_hit++;
                logv("io_redirect statx size 已伪装 #%d -> %llu", g_stat_hit,
                     static_cast<unsigned long long>(src.stx_size));
            }
        }
    }
    return rc;
}

int hook_stat() {
    int hooked = 0;
    void *stat_addr = dlsym(RTLD_DEFAULT, "stat");
    void *lstat_addr = dlsym(RTLD_DEFAULT, "lstat");
    dobby_dummy_func_t stat_raw = nullptr;
    dobby_dummy_func_t lstat_raw = nullptr;
    if (stat_addr != nullptr
        && DobbyHook(stat_addr, reinterpret_cast<dobby_dummy_func_t>(stat_hook), &stat_raw) == 0
        && stat_raw != nullptr) {
        g_stat_raw = stat_raw;
        hooked++;
    } else {
        logv("io_redirect: stat hook 失败");
    }
    if (lstat_addr != nullptr
        && DobbyHook(lstat_addr, reinterpret_cast<dobby_dummy_func_t>(lstat_hook), &lstat_raw) == 0
        && lstat_raw != nullptr) {
        g_lstat_raw = lstat_raw;
        hooked++;
    } else {
        logv("io_redirect: lstat hook 失败");
    }
    void *fstatat_addr = dlsym(RTLD_DEFAULT, "fstatat");
    dobby_dummy_func_t fstatat_raw = nullptr;
    if (fstatat_addr != nullptr
        && DobbyHook(fstatat_addr, reinterpret_cast<dobby_dummy_func_t>(fstatat_hook), &fstatat_raw) == 0
        && fstatat_raw != nullptr) {
        g_fstatat_raw = fstatat_raw;
        hooked++;
    } else {
        logv("io_redirect: fstatat hook 失败");
    }
    void *statx_addr = dlsym(RTLD_DEFAULT, "statx");
    dobby_dummy_func_t statx_raw = nullptr;
    if (statx_addr != nullptr
        && DobbyHook(statx_addr, reinterpret_cast<dobby_dummy_func_t>(statx_hook), &statx_raw) == 0
        && statx_raw != nullptr) {
        g_statx_raw = statx_raw;
        hooked++;
    } else {
        logv("io_redirect: statx 符号不存在或 hook 失败（旧 bionic / API<30）");
    }
    logv("io_redirect: stat hook 结果 hooked=%d", hooked);
    return hooked;
}

bool install(const std::string &self, const std::string &source) {
    std::lock_guard<std::recursive_mutex> guard(g_lock);
    g_self = self;
    g_self_alt = swap_user_prefix(self);
    g_self_name = base_name_of(self);
    g_source = source;
    if (g_installed) return true;
    void *openat_addr = dlsym(RTLD_DEFAULT, "openat");
    void *open_addr = dlsym(RTLD_DEFAULT, "open");
    void *fopen_addr = dlsym(RTLD_DEFAULT, "fopen");
    if (openat_addr == nullptr || open_addr == nullptr || fopen_addr == nullptr) {
        logv("io_redirect: libc symbols missing (openat=%p open=%p fopen=%p)",
             openat_addr, open_addr, fopen_addr);
        return false;
    }
    if (!g_openat_hooked) {
        dobby_dummy_func_t raw = nullptr;
        int rc = DobbyHook(openat_addr, reinterpret_cast<dobby_dummy_func_t>(openat_hook), &raw);
        if (rc == 0 && raw != nullptr) {
            g_openat_raw = raw;
            g_openat_hooked = true;
        } else {
            logv("io_redirect: openat hook failed rc=%d raw=%p", rc, raw);
        }
    }
    if (!g_open_hooked) {
        dobby_dummy_func_t raw = nullptr;
        int rc = DobbyHook(open_addr, reinterpret_cast<dobby_dummy_func_t>(open_hook), &raw);
        if (rc == 0 && raw != nullptr) {
            g_open_raw = raw;
            g_open_hooked = true;
        } else {
            logv("io_redirect: open hook failed rc=%d raw=%p", rc, raw);
        }
    }
    if (!g_fopen_hooked) {
        dobby_dummy_func_t raw = nullptr;
        int rc = DobbyHook(fopen_addr, reinterpret_cast<dobby_dummy_func_t>(fopen_hook), &raw);
        if (rc == 0 && raw != nullptr) {
            g_fopen_raw = raw;
            g_fopen_hooked = true;
        } else {
            logv("io_redirect: fopen hook failed rc=%d raw=%p", rc, raw);
        }
    }
    int hooked = (g_openat_hooked ? 1 : 0) + (g_open_hooked ? 1 : 0) + (g_fopen_hooked ? 1 : 0);
    int extra = hook_openat2();
    int statHooked = hook_stat();
    logv("io_redirect self=%s alt=%s openat2=%d stat=%d", g_self.c_str(),
         g_self_alt.empty() ? "-" : g_self_alt.c_str(), extra, statHooked);
    g_installed = hooked == 3;
    if (!g_installed) {
        logv("io_redirect: partial install hooked=%d，已装的不再重装", hooked);
    }
    logv("io_redirect hooked=%d", hooked);
    return hooked > 0;
}

}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_NativeCalls_enable_1io_1redirect(JNIEnv *env, jclass, jstring self, jstring source) {
    if (self == nullptr || source == nullptr) return JNI_FALSE;
    const char *s = env->GetStringUTFChars(self, nullptr);
    const char *d = env->GetStringUTFChars(source, nullptr);
    bool ok = io_redirect::install(s == nullptr ? "" : s, d == nullptr ? "" : d);
    if (s != nullptr) env->ReleaseStringUTFChars(self, s);
    if (d != nullptr) env->ReleaseStringUTFChars(source, d);
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1plt(JNIEnv *env, jclass, jstring self, jstring source);

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1mix(JNIEnv *env, jclass clazz, jstring self, jstring source) {
    jboolean dobby_ok = Java_io_xpatch_core_NativeCalls_enable_1io_1redirect(env, clazz, self, source);
    jboolean plt_ok = Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1plt(env, clazz, self, source);
    return (dobby_ok == JNI_TRUE || plt_ok == JNI_TRUE) ? JNI_TRUE : JNI_FALSE;
}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1dobby(JNIEnv *env, jclass clazz, jstring self, jstring source) {
    return Java_io_xpatch_core_NativeCalls_enable_1io_1redirect(env, clazz, self, source);
}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1plt(JNIEnv *env, jclass, jstring self, jstring source);

extern "C" JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_entry_NativeHookBridge_hookMethod(JNIEnv *env, jclass, jobject target,
                                                jclass callback_cls) {
    return native_hook_method(env, nullptr, target, callback_cls);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_io_xpatch_core_entry_NativeHookBridge_deopt(JNIEnv *env, jclass, jobject target) {
    return native_deopt(env, nullptr, target);
}

extern "C" JNIEXPORT jobject JNICALL
Java_io_xpatch_core_entry_NativeHookBridge_nativeInvoke(JNIEnv *env, jclass, jobject backup,
                                                  jobject this_obj, jobjectArray args) {
    return native_invoke(env, nullptr, backup, this_obj, args);
}

extern "C" JNIEXPORT void JNICALL
Java_io_xpatch_core_entry_NativeHookBridge_disableProfileSaver(JNIEnv *, jclass) {}

using dex_settrusted_fn = void (*)(JNIEnv *, jclass, jobject);

static dex_settrusted_fn g_dex_settrusted = nullptr;
static bool g_dex_settrusted_probed = false;

static dex_settrusted_fn dex_settrusted_probe() {
    if (g_dex_settrusted_probed) return g_dex_settrusted;
    g_dex_settrusted_probed = true;
    void *hit = resolve_prefix("_ZN3artL18DexFile_setTrusted");
    if (hit == nullptr) hit = resolve_prefix("_ZN3art8DexFile10setTrusted");
    if (hit == nullptr) {
        logv("setCookieTrusted: DexFile::setTrusted 符号未找到");
        return nullptr;
    }
    g_dex_settrusted = reinterpret_cast<dex_settrusted_fn>(hit);
    return g_dex_settrusted;
}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT void JNICALL
Java_io_xpatch_core_NativeCalls_setCookieTrusted(JNIEnv *env, jclass clazz, jobject cookie) {
    if (env == nullptr || cookie == nullptr) return;
    dex_settrusted_fn fn = dex_settrusted_probe();
    if (fn == nullptr) return;
    fn(env, clazz, cookie);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        logv("setCookieTrusted: setTrusted 抛异常，已清除");
    }
}

extern "C" __attribute__((used, visibility("default"))) JNIEXPORT jint JNICALL
Java_io_xpatch_core_NativeCalls_crash_1init(JNIEnv *env, jclass, jstring dir, jint sdk_int,
                                           jstring process) {
    if (dir == nullptr) return -1;
    const char *d = env->GetStringUTFChars(dir, nullptr);
    const char *p = process == nullptr ? nullptr : env->GetStringUTFChars(process, nullptr);
    jint rc = xp_crash_init(d, static_cast<uint32_t>(sdk_int), p);
    if (d != nullptr) env->ReleaseStringUTFChars(dir, d);
    if (p != nullptr) env->ReleaseStringUTFChars(process, p);
    return rc;
}

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM *vm, void *) {
    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK) {
        return JNI_ERR;
    }
    if (!init_jni_cache(env)) {
        logv("jni cache init failed");
        return JNI_ERR;
    }
    jclass nativeCalls = env->FindClass("io/xpatch/core/NativeCalls");
    if (nativeCalls != nullptr) {
        JNINativeMethod methods[] = {
            {(char *) "enable_io_redirect", (char *) "(Ljava/lang/String;Ljava/lang/String;)Z",
             (void *) Java_io_xpatch_core_NativeCalls_enable_1io_1redirect},
            {(char *) "enable_io_redirect_mix", (char *) "(Ljava/lang/String;Ljava/lang/String;)Z",
             (void *) Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1mix},
            {(char *) "enable_io_redirect_dobby", (char *) "(Ljava/lang/String;Ljava/lang/String;)Z",
             (void *) Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1dobby},
            {(char *) "enable_io_redirect_plt", (char *) "(Ljava/lang/String;Ljava/lang/String;)Z",
             (void *) Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1plt},
            {(char *) "crash_init", (char *) "(Ljava/lang/String;ILjava/lang/String;)I",
             (void *) Java_io_xpatch_core_NativeCalls_crash_1init},
            {(char *) "setCookieTrusted", (char *) "(Ljava/lang/Object;)V",
             (void *) Java_io_xpatch_core_NativeCalls_setCookieTrusted},
        };
        env->RegisterNatives(nativeCalls, methods, sizeof(methods) / sizeof(methods[0]));
        logv("NativeCalls registered");
    } else {
        logv("NativeCalls class not found for RegisterNatives");
    }
    if (!init_lsplant(env)) {
        logv("lsplant init failed");
        return JNI_ERR;
    }
    set_hidden_api_exemptions(env);
    logv("init ok");
    return JNI_VERSION_1_6;
}
