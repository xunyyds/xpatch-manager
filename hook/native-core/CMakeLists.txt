cmake_minimum_required(VERSION 3.22)
project(xpCore C CXX ASM)

set(LSPLANT_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(DEX_BUILDER_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(PHMAP_INSTALL OFF CACHE BOOL "" FORCE)
set(PHMAP_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(PHMAP_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(BUILD_EXAMPLE OFF CACHE BOOL "" FORCE)
set(BUILD_TEST OFF CACHE BOOL "" FORCE)
set(DOBBY_GENERATE_SHARED OFF CACHE BOOL "" FORCE)
set(Plugin.SymbolResolver OFF CACHE BOOL "" FORCE)

add_compile_options(
  "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=/xp-native"
  "-fmacro-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=/xp-native"
  "-fdebug-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=/xp-native")

add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/third_party/lsplant/src/main/jni" "${CMAKE_CURRENT_BINARY_DIR}/lsplant")
add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/third_party/dobby" "${CMAKE_CURRENT_BINARY_DIR}/dobby")

add_library(xdl_static STATIC
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/xdl.c"
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/xdl_iterate.c"
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/xdl_linker.c"
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/xdl_lzma.c"
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/xdl_util.c")
target_include_directories(xdl_static PUBLIC "${CMAKE_CURRENT_SOURCE_DIR}/third_party/xdl/include")
target_compile_features(xdl_static PUBLIC c_std_17)
target_compile_options(xdl_static PRIVATE -Os -ffunction-sections -fdata-sections)

add_library(xpCore SHARED src/glue.cpp src/plt_redirect.cpp src/crash_capture.cpp)
target_compile_features(xpCore PRIVATE cxx_std_23)

target_compile_options(xpCore PRIVATE
  -Os -fno-exceptions -fno-rtti
  -ffunction-sections -fdata-sections
  -fvisibility=hidden
  -fvisibility-inlines-hidden)

target_include_directories(xpCore PRIVATE
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/lsplant/src/main/jni/include"
  "${CMAKE_CURRENT_SOURCE_DIR}/third_party/dobby/include")

target_link_libraries(xpCore PRIVATE
  lsplant_static
  dex_builder_static
  dobby
  xdl_static
  log z dl)

target_link_options(xpCore PRIVATE
  "-Wl,--undefined=Java_io_xpatch_core_NativeCalls_enable_1io_1redirect"
  "-Wl,--undefined=Java_io_xpatch_core_NativeCalls_enable_1io_1redirect_1plt"
  "-Wl,--undefined=Java_io_xpatch_core_NativeCalls_crash_1init"
  -Wl,--exclude-libs,ALL
  -Wl,--gc-sections
  -Wl,-s
  -Wl,-z,max-page-size=16384
  -Wl,-z,common-page-size=16384)

set_target_properties(xpCore PROPERTIES OUTPUT_NAME hook_core)
