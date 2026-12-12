cmake_minimum_required(VERSION 4.0)
project(mtermux-redirect LANGUAGES C)

find_program(CCACHE_PROGRAM ccache)
if(CCACHE_PROGRAM)
    set(CMAKE_C_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
endif()

include(CheckCCompilerFlag)

set(COMMON_C_FLAGS
    -std=c11
    -Wall -Wextra -Werror -Wno-unused-command-line-argument
    -Wno-unused-parameter -Wno-unused-function
    -O3 -fno-math-errno -fomit-frame-pointer
    -fvisibility=hidden -fdata-sections -ffunction-sections
    -D_FORTIFY_SOURCE=3 -fstack-protector-strong
)

check_c_compiler_flag("-mbranch-protection=standard" HAS_BRANCH_PROTECTION)
if(HAS_BRANCH_PROTECTION)
    list(APPEND COMMON_C_FLAGS -mbranch-protection=standard)
endif()

check_c_compiler_flag("-flto=thin" HAS_THIN_LTO)
if(HAS_THIN_LTO)
    list(APPEND COMMON_C_FLAGS -flto=thin)
endif()

check_c_compiler_flag("-march=armv8.2-a+crypto+dotprod+fp16" HAS_ARMV8_2)
if(HAS_ARMV8_2)
    list(APPEND COMMON_C_FLAGS -march=armv8.2-a+crypto+dotprod+fp16)
endif()

if(NOT DEFINED MTERMUX_RUST_LIB OR MTERMUX_RUST_LIB STREQUAL "")
    get_filename_component(REPO_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../.." ABSOLUTE)
    set(MTERMUX_RUST_LIB "${REPO_ROOT}/rust/target/aarch64-linux-android/release/libmtermux_core_rs.a")
endif()

if(NOT EXISTS "${MTERMUX_RUST_LIB}")
    message(FATAL_ERROR "Missing Rust staticlib at ${MTERMUX_RUST_LIB}. Build it with Cargo for aarch64-linux-android first.")
endif()

add_library(mtermux-rust-core STATIC IMPORTED GLOBAL)
set_target_properties(mtermux-rust-core PROPERTIES IMPORTED_LOCATION "${MTERMUX_RUST_LIB}")

# libmtermux-core.so is built directly as a pure-Rust cdylib (zero C/C++).
# CMake only links the thin C11 LD_PRELOAD syscall shim for libmtermux-redirect.so.
add_library(mtermux-redirect SHARED mtermux_redirect.c)
target_compile_options(mtermux-redirect PRIVATE ${COMMON_C_FLAGS})
target_link_libraries(mtermux-redirect mtermux-rust-core dl)

set(COMMON_LINK_FLAGS
    -Wl,-z,max-page-size=16384
    -Wl,-z,common-page-size=16384
    -Wl,-z,relro,-z,now
    -Wl,-z,noexecstack
    -Wl,--gc-sections
    -Wl,--exclude-libs,ALL
    -Wl,-O3
    -Wl,--strip-all
)
if(HAS_THIN_LTO)
    list(APPEND COMMON_LINK_FLAGS -flto=thin)
endif()

target_link_options(mtermux-redirect PRIVATE ${COMMON_LINK_FLAGS})
