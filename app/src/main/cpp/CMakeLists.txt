cmake_minimum_required(VERSION 4.0)
project(mtermux-core LANGUAGES C CXX)

# Automatically use ccache when available to cache C++ object compilation across builds
find_program(CCACHE_PROGRAM ccache)
if(CCACHE_PROGRAM)
    set(CMAKE_C_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
    set(CMAKE_CXX_COMPILER_LAUNCHER "${CCACHE_PROGRAM}")
endif()

include(CheckCXXCompilerFlag)

# Prefer C++26 (-std=c++26 / -std=c++2c) with safe C++23 fallback
check_cxx_compiler_flag("-std=c++26" HAS_CXX26)
check_cxx_compiler_flag("-std=c++2c" HAS_CXX2C)
if(HAS_CXX26)
    set(CXX_STD_FLAG "-std=c++26")
elseif(HAS_CXX2C)
    set(CXX_STD_FLAG "-std=c++2c")
else()
    set(CXX_STD_FLAG "-std=c++23")
endif()

set(COMMON_CXX_FLAGS
    ${CXX_STD_FLAG}
    -Wall -Wextra -Werror -Wno-unused-command-line-argument
    -Wno-unused-parameter -Wno-unused-function
    -O3 -fno-math-errno -fomit-frame-pointer -fno-exceptions -fno-rtti
    -fvisibility=hidden -fdata-sections -ffunction-sections
    -D_FORTIFY_SOURCE=3 -fstack-protector-strong
)

# 2026 NDK r31 ARM64 hardware CFI (PAC + BTI) & ThinLTO
check_cxx_compiler_flag("-mbranch-protection=standard" HAS_BRANCH_PROTECTION)
if(HAS_BRANCH_PROTECTION)
    list(APPEND COMMON_CXX_FLAGS -mbranch-protection=standard)
endif()

check_cxx_compiler_flag("-flto=thin" HAS_THIN_LTO)
if(HAS_THIN_LTO)
    list(APPEND COMMON_CXX_FLAGS -flto=thin)
endif()

# Locate pre-built Rust core staticlib (built by Cargo for aarch64-linux-android,
# containing core algorithms + 16 KB page-aligned bootstrap-aarch64.zip blob)
if(NOT DEFINED MTERMUX_RUST_LIB OR MTERMUX_RUST_LIB STREQUAL "")
    get_filename_component(REPO_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../.." ABSOLUTE)
    set(MTERMUX_RUST_LIB "${REPO_ROOT}/rust/target/aarch64-linux-android/release/libmtermux_core_rs.a")
endif()

if(NOT EXISTS "${MTERMUX_RUST_LIB}")
    message(FATAL_ERROR "Missing Rust staticlib at ${MTERMUX_RUST_LIB}. Build it with Cargo for aarch64-linux-android first.")
endif()

add_library(mtermux-rust-core STATIC IMPORTED GLOBAL)
set_target_properties(mtermux-rust-core PROPERTIES
    IMPORTED_LOCATION "${MTERMUX_RUST_LIB}"
)

add_library(mtermux-core SHARED
    termux_core.cpp
)

add_library(mtermux-redirect SHARED
    mtermux_redirect.cpp
)

target_compile_options(mtermux-core PRIVATE
    $<$<COMPILE_LANGUAGE:CXX>:${COMMON_CXX_FLAGS}>
)

target_compile_options(mtermux-redirect PRIVATE
    $<$<COMPILE_LANGUAGE:CXX>:${COMMON_CXX_FLAGS}>
)

# Use ARMv8.2-A with NEON/DotProd/FP16/Crypto instead of SVE2 to prevent SIGILL
# on Qualcomm Oryon (Snapdragon 8 Elite / Gen 5) and other ARM64 SoCs without SVE2.
check_cxx_compiler_flag("-march=armv8.2-a+crypto+dotprod+fp16" HAS_ARMV8_2)
if(HAS_ARMV8_2)
    target_compile_options(mtermux-core PRIVATE $<$<COMPILE_LANGUAGE:CXX>:-march=armv8.2-a+crypto+dotprod+fp16>)
    target_compile_options(mtermux-redirect PRIVATE $<$<COMPILE_LANGUAGE:CXX>:-march=armv8.2-a+crypto+dotprod+fp16>)
endif()

find_library(log-lib log)
find_library(z-lib z)

target_link_libraries(mtermux-core
    mtermux-rust-core
    ${log-lib}
    ${z-lib}
    dl
)

target_link_libraries(mtermux-redirect
    mtermux-rust-core
    dl
)

set(COMMON_LINK_FLAGS
    -Wl,-z,max-page-size=16384
    -Wl,-z,common-page-size=16384
    -Wl,-z,relro,-z,now
    -Wl,-z,noexecstack
    -Wl,--gc-sections
    -Wl,-O3
    -Wl,--strip-all
)
if(HAS_THIN_LTO)
    list(APPEND COMMON_LINK_FLAGS -flto=thin)
endif()

target_link_options(mtermux-core PRIVATE ${COMMON_LINK_FLAGS})
target_link_options(mtermux-redirect PRIVATE ${COMMON_LINK_FLAGS})

# Note: libmtermux-open.so, libmtermux-clip.so, and libmtermux-exec.so are built in pure Rust
# from rust/mtermux-bins and packaged via app/src/main/jniLibs/arm64-v8a/.
