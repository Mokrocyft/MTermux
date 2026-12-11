// MTermux (Material Termux — com.mtermux) C++26 Native Core Engine

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <jni.h>
#include "mtermux_rust.h"
#include <ctype.h>
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <math.h>
#include <poll.h>
#include <sys/eventfd.h>
#include <thread>
#include <pthread.h>
#include <sched.h>
#include <sys/resource.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <termios.h>
#include <time.h>
#include <unistd.h>
#include <zlib.h>

#include <algorithm>
#include <atomic>
#include <cmath>
#include <memory>
#include <string>
#include <utility>
#include <vector>

#if defined(__aarch64__)
#include <arm_neon.h>
#endif

extern "C" {
extern const jbyte blob[];
extern const int32_t blob_size;
}

namespace {

constexpr const char PREFIX_PATH[]     = "/data/data/com.mtermux/file/usr";
constexpr const char BIN_PATH[]        = "/data/data/com.mtermux/file/usr/bin";
constexpr const char LIB_PATH[]        = "/data/data/com.mtermux/file/usr/lib";
constexpr const char TMP_PATH[]        = "/data/data/com.mtermux/file/usr/tmp";
constexpr const char HOME_PATH[]       = "/data/data/com.mtermux/file/home";


// Cell style bit flags (bits 0=BOLD, 2=ITALIC, 4=BLINK are set in Rust vt_core.rs)

// Mode mask bits
constexpr int MODE_APP_CURSOR_KEYS = 1 << 0;
constexpr int MODE_BRACKETED_PASTE = 1 << 1;
constexpr int MODE_MOUSE_TRACKING  = 1 << 3;
constexpr int MODE_MOUSE_SGR       = 1 << 4;
constexpr int MODE_SYNC_OUTPUT     = 1 << 7;

// Pure Dark AMOLED Palette + ColorOS 17 Neutral Gray Selection Highlight (#52525A)

// Android KeyEvent constants (all keycode mapping lives in rust/mtermux-core-rs/src/vt_keys.rs)
constexpr int AKEYCODE_ENTER        = 66;
constexpr int AKEYCODE_NUMPAD_ENTER = 160;
constexpr int AMETA_ALT_ON          = 2;
constexpr int AMETA_CTRL_ON         = 4096;

// Event-driven JNI UI wakeup state
static JavaVM* gJvm = nullptr;
static int gDefaultCursorShape = 0;
static int gDefaultMaxScrollback = 4000;
static pthread_mutex_t gViewMutex = PTHREAD_MUTEX_INITIALIZER;
static jobject gSurfaceView = nullptr;
static jmethodID gPostInvalidateId = nullptr;

// Safe UTF-8 to Java String converter (decodes to UTF-16 jchar with surrogate pairs,
// replacing malformed bytes with U+FFFD so Android ART never aborts with SIGABRT).
static jstring toJStringSafe(JNIEnv* env, const std::string& utf8) noexcept {
    if (!env) return nullptr;
    std::vector<jchar> u16;
    u16.reserve(utf8.size());
    const uint8_t* s = reinterpret_cast<const uint8_t*>(utf8.data());
    size_t len = utf8.size();
    size_t i = 0;
    while (i < len) {
        uint8_t b0 = s[i];
        uint32_t cp = 0xFFFDu;
        if (b0 < 0x80u) {
            cp = b0;
            i += 1;
        } else if ((b0 & 0xE0u) == 0xC0u && i + 1 < len && (s[i + 1] & 0xC0u) == 0x80u) {
            cp = ((b0 & 0x1Fu) << 6) | (s[i + 1] & 0x3Fu);
            if (cp < 0x80u) cp = 0xFFFDu;
            i += 2;
        } else if ((b0 & 0xF0u) == 0xE0u && i + 2 < len &&
                   (s[i + 1] & 0xC0u) == 0x80u && (s[i + 2] & 0xC0u) == 0x80u) {
            cp = ((b0 & 0x0Fu) << 12) | ((s[i + 1] & 0x3Fu) << 6) | (s[i + 2] & 0x3Fu);
            if (cp < 0x800u || (cp >= 0xD800u && cp <= 0xDFFFu)) cp = 0xFFFDu;
            i += 3;
        } else if ((b0 & 0xF8u) == 0xF0u && i + 3 < len &&
                   (s[i + 1] & 0xC0u) == 0x80u && (s[i + 2] & 0xC0u) == 0x80u && (s[i + 3] & 0xC0u) == 0x80u) {
            cp = ((b0 & 0x07u) << 18) | ((s[i + 1] & 0x3Fu) << 12) | ((s[i + 2] & 0x3Fu) << 6) | (s[i + 3] & 0x3Fu);
            if (cp < 0x10000u || cp > 0x10FFFFu) cp = 0xFFFDu;
            i += 4;
        } else {
            i += 1;
        }
        if (cp <= 0xFFFFu) {
            u16.push_back(static_cast<jchar>(cp));
        } else {
            cp -= 0x10000u;
            u16.push_back(static_cast<jchar>(0xD800u + (cp >> 10)));
            u16.push_back(static_cast<jchar>(0xDC00u + (cp & 0x3FFu)));
        }
    }
    return env->NewString(u16.data(), static_cast<jsize>(u16.size()));
}

static void notifySurfaceFromNative() noexcept {
    if (!gJvm || mtermux_rs_power_is_background()) return;
    JNIEnv* env = nullptr;
    int status = gJvm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    bool attachedHere = false;
    if (status != JNI_OK || !env) {
        if (gJvm->AttachCurrentThread(&env, nullptr) == JNI_OK && env) {
            attachedHere = true;
        }
    }
    if (!env) return;

    jobject localView = nullptr;
    jmethodID mid = nullptr;
    pthread_mutex_lock(&gViewMutex);
    if (gSurfaceView && gPostInvalidateId) {
        localView = env->NewLocalRef(gSurfaceView);
        mid = gPostInvalidateId;
    }
    pthread_mutex_unlock(&gViewMutex);

    if (localView && mid) {
        env->CallVoidMethod(localView, mid);
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }
        env->DeleteLocalRef(localView);
    }
    if (attachedHere) {
        gJvm->DetachCurrentThread();
    }
}

static uint32_t decodeFirstUtf8Codepoint(const std::string& s, size_t& bytesConsumed) noexcept {
    if (s.empty()) {
        bytesConsumed = 0;
        return 0;
    }
    const auto b0 = static_cast<uint8_t>(s[0]);
    if ((b0 & 0x80) == 0) {
        bytesConsumed = 1;
        return b0;
    }
    if ((b0 & 0xE0) == 0xC0 && s.size() >= 2) {
        bytesConsumed = 2;
        if (b0 == 0xC0 && static_cast<uint8_t>(s[1]) == 0x80) return 0;
        return ((b0 & 0x1Fu) << 6) | (static_cast<uint8_t>(s[1]) & 0x3Fu);
    }
    if ((b0 & 0xF0) == 0xE0 && s.size() >= 3) {
        bytesConsumed = 3;
        return ((b0 & 0x0Fu) << 12) |
               ((static_cast<uint8_t>(s[1]) & 0x3Fu) << 6) |
               (static_cast<uint8_t>(s[2]) & 0x3Fu);
    }
    if ((b0 & 0xF8) == 0xF0 && s.size() >= 4) {
        bytesConsumed = 4;
        return ((b0 & 0x07u) << 18) |
               ((static_cast<uint8_t>(s[1]) & 0x3Fu) << 12) |
               ((static_cast<uint8_t>(s[2]) & 0x3Fu) << 6) |
               (static_cast<uint8_t>(s[3]) & 0x3Fu);
    }
    bytesConsumed = 1;
    return b0;
}

// ============================================================================
// C++26 Procedural Box-Drawing (U+2500..U+257F) & Block Elements (U+2580..U+259F)
// Encodes fractional 1/16th cell rectangles directly into outGlyphs (cp = -1)
// ============================================================================
static void writeAllFd(int fd, const void* buf, size_t len) noexcept {
    if (fd < 0 || !buf || len == 0) return;
    const auto* p = static_cast<const uint8_t*>(buf);
    size_t left = len;
    while (left > 0) {
        ssize_t n = write(fd, p, left);
        if (n < 0) {
            if (errno == EINTR) continue;
            break;
        }
        p += n;
        left -= static_cast<size_t>(n);
    }
}

static bool zlibInflateRawCallback(
    const uint8_t* src, size_t srcLen, uint8_t* dst, size_t dstLen) noexcept {
    z_stream strm{};
    strm.next_in = const_cast<Bytef*>(reinterpret_cast<const Bytef*>(src));
    strm.avail_in = static_cast<uInt>(srcLen);
    strm.next_out = reinterpret_cast<Bytef*>(dst);
    strm.avail_out = static_cast<uInt>(dstLen);
    if (inflateInit2(&strm, -MAX_WBITS) != Z_OK) return false;
    int ret = inflate(&strm, Z_FINISH);
    inflateEnd(&strm);
    return ret == Z_STREAM_END;
}

// Delegated to pure Rust (`bootstrap_installer.rs`)
static bool extractBootstrapArchive(const uint8_t* zipData, size_t zipSize) noexcept {
    return mtermux_rs_extract_bootstrap_zip(zipData, zipSize, &zlibInflateRawCallback);
}

static const char* resolveExecutable(const char* const* candidates, size_t count) noexcept {
    for (size_t i = 0; i < count; ++i) {
        if (access(candidates[i], R_OK) == 0) return candidates[i];
    }
    return candidates[count - 1];
}

// ============================================================================
// Android 17 (targetSdk 37) Environment & Unified Preload Initializer
// Delegated to pure Rust (`rust/mtermux-core-rs/src/bootstrap_installer.rs`)
// ============================================================================
static void initializeEnvironmentAndAutoUpdater(const char* nativeLibDir, bool justExtracted) noexcept {
    mtermux_rs_initialize_environment(nativeLibDir ? nativeLibDir : "", justExtracted);
}

class TerminalEngine {
public:
    mutable pthread_mutex_t mMutex;
    MTermuxVtEngine* mVt = nullptr;
    int mCellWidthPx = 18;
    int mCellHeightPx = 36;

    int mPtyFd = -1;
    int mWakeEventFd = -1;
    int mShellPid = -1;
    bool mIsRoot = false;
    bool mStarted = false;
    std::atomic<bool> mRunning{false};
    std::atomic<int> mExitCode{0};
    pthread_t mReaderThread{};
    bool mThreadStarted = false;

    TerminalEngine(int rows, int cols, int maxScrollback, bool isRoot)
        : mIsRoot(isRoot) {
        pthread_mutex_init(&mMutex, nullptr);
        mVt = mtermux_rs_vt_new(rows, cols, maxScrollback, gDefaultCursorShape);
    }

    ~TerminalEngine() {
        stopSession();
        if (mVt) {
            mtermux_rs_vt_free(mVt);
            mVt = nullptr;
        }
        pthread_mutex_destroy(&mMutex);
    }

    void lock() const noexcept { pthread_mutex_lock(&mMutex); }
    void unlock() const noexcept { pthread_mutex_unlock(&mMutex); }

    int rowsLocked() const noexcept { return mtermux_rs_vt_get_rows(mVt); }
    int colsLocked() const noexcept { return mtermux_rs_vt_get_cols(mVt); }
    int modesLocked() const noexcept { return mtermux_rs_vt_get_modes(mVt); }

    void markAllDirtyLocked() noexcept { mtermux_rs_vt_mark_all_dirty(mVt); }
    void markAllDirty() noexcept {
        lock();
        mtermux_rs_vt_mark_all_dirty(mVt);
        unlock();
    }

    void feedStreamLocked(const uint8_t* data, size_t len, std::string& reply) {
        size_t replyLen = 0;
        uint8_t* rptr = mtermux_rs_vt_process_stream(mVt, data, len, &replyLen);
        if (rptr && replyLen > 0) {
            reply.append(reinterpret_cast<const char*>(rptr), replyLen);
            mtermux_rs_vt_free_bytes(rptr, replyLen);
        }
    }

    void resize(int newRows, int newCols, int cellW = 18, int cellH = 36) {
        newRows = std::max(2, newRows);
        newCols = std::max(4, newCols);
        lock();
        mCellWidthPx = std::max(4, cellW);
        mCellHeightPx = std::max(8, cellH);
        mtermux_rs_vt_resize(mVt, newRows, newCols, mCellWidthPx, mCellHeightPx);
        int fd = mPtyFd;
        int pid = mShellPid;
        int cw = mCellWidthPx;
        int ch = mCellHeightPx;
        unlock();

        if (fd >= 0) {
            struct winsize sz{};
            sz.ws_row = static_cast<unsigned short>(newRows);
            sz.ws_col = static_cast<unsigned short>(newCols);
            sz.ws_xpixel = static_cast<unsigned short>(newCols * cw);
            sz.ws_ypixel = static_cast<unsigned short>(newRows * ch);
            ioctl(fd, TIOCSWINSZ, &sz);
            if (pid > 0) {
                kill(-pid, SIGWINCH);
                kill(pid, SIGWINCH);
            }
        }
    }

    [[nodiscard]] bool isCurrentlyRootOrSu() const noexcept {
        if (mIsRoot) return true;
        int fd = mPtyFd;
        int shellPid = mShellPid;
        if (fd >= 0 && shellPid > 0) {
            pid_t fgPgrp = tcgetpgrp(fd);
            if (fgPgrp > 0 && fgPgrp != shellPid) {
                if (kill(fgPgrp, 0) < 0 && errno == EPERM) return true;
                char pathBuf[64];
                snprintf(pathBuf, sizeof(pathBuf), "/proc/%d", static_cast<int>(fgPgrp));
                struct stat st{};
                if (stat(pathBuf, &st) == 0 && st.st_uid == 0) return true;
                snprintf(pathBuf, sizeof(pathBuf), "/proc/%d/comm", static_cast<int>(fgPgrp));
                int cfd = open(pathBuf, O_RDONLY | O_CLOEXEC);
                if (cfd >= 0) {
                    char comm[32] = {0};
                    ssize_t n = read(cfd, comm, sizeof(comm) - 1);
                    close(cfd);
                    if (n > 0) {
                        for (ssize_t i = 0; i < n; ++i) {
                            if (comm[i] == '\n' || comm[i] == '\r') { comm[i] = '\0'; break; }
                        }
                        if (strcmp(comm, "su") == 0 || strcmp(comm, "sudo") == 0 ||
                            strcmp(comm, "tsu") == 0 || strcmp(comm, "ksud") == 0 ||
                            strcmp(comm, "magisk") == 0) {
                            return true;
                        }
                    }
                }
            }
        }
        lock();
        bool rootPrompt = mtermux_rs_vt_has_root_prompt(mVt);
        unlock();
        return rootPrompt;
    }

    static void* readerThreadEntry(void* arg) {
        static_cast<TerminalEngine*>(arg)->readerLoop();
        return nullptr;
    }

    void readerLoop() {
        JNIEnv* threadEnv = nullptr;
        bool attached = false;
        if (gJvm && gJvm->AttachCurrentThread(&threadEnv, nullptr) == JNI_OK) {
            attached = true;
        }

        uint8_t buf[65536];
        std::string reply;
        reply.reserve(64);

        while (mRunning.load(std::memory_order_acquire)) {
            int fd = mPtyFd;
            int wakeFd = mWakeEventFd;
            if (fd < 0) break;

            struct pollfd pfds[2]{};
            pfds[0].fd = fd;
            pfds[0].events = POLLIN | POLLERR | POLLHUP;
            nfds_t nfds = 1;
            if (wakeFd >= 0) {
                pfds[1].fd = wakeFd;
                pfds[1].events = POLLIN;
                nfds = 2;
            }
            lock(); bool syncOut = (modesLocked() & MODE_SYNC_OUTPUT) != 0; unlock();
            bool inBg = mtermux_rs_power_is_background();
            MtermuxPowerDecision idleDec{};
            mtermux_rs_power_decide(inBg, syncOut, false, &idleDec);
            int prc = poll(pfds, nfds, idleDec.poll_timeout_ms);
            if (!mRunning.load(std::memory_order_acquire)) break;
            if (prc < 0) {
                if (errno == EINTR) continue;
                break;
            }
            if (nfds == 2 && (pfds[1].revents & POLLIN)) {
                break;
            }
            if (prc == 0) {
                lock();
                bool needNotify = (modesLocked() & MODE_SYNC_OUTPUT) != 0;
                if (needNotify) markAllDirtyLocked();
                unlock();
                if (needNotify) notifySurfaceFromNative();
                continue;
            }

            if (pfds[0].revents & (POLLIN | POLLERR | POLLHUP)) {
                ssize_t n = read(fd, buf, sizeof(buf));
                if (n <= 0) {
                    if (n < 0 && (errno == EINTR || errno == EAGAIN)) continue;
                    break;
                }
                struct timespec actTs{};
                if (clock_gettime(CLOCK_MONOTONIC, &actTs) == 0) {
                    int64_t nowMs = static_cast<int64_t>(actTs.tv_sec) * 1000LL +
                                    static_cast<int64_t>(actTs.tv_nsec) / 1000000LL;
                    mtermux_rs_power_record_activity_ms(nowMs);
                }
                bool isBurst = (n >= 8192);
                inBg = mtermux_rs_power_is_background();
                lock(); syncOut = (modesLocked() & MODE_SYNC_OUTPUT) != 0; unlock();
                MtermuxPowerDecision dec{};
                mtermux_rs_power_decide(inBg, syncOut, isBurst, &dec);
                if (inBg) {
                    setpriority(PRIO_PROCESS, 0, dec.nice_level);
                } else {
                }
                reply.clear();
                lock();
                feedStreamLocked(buf, static_cast<size_t>(n), reply);
                // Batch-drain additional immediately available kernel PTY chunks under the same lock
                for (int b = 0; b < dec.max_drain_batches; ++b) {
                    struct pollfd bpfd{fd, POLLIN, 0};
                    if (poll(&bpfd, 1, 0) <= 0 || !(bpfd.revents & POLLIN)) break;
                    ssize_t bn = read(fd, buf, sizeof(buf));
                    if (bn <= 0) break;
                    feedStreamLocked(buf, static_cast<size_t>(bn), reply);
                }
                bool shouldWake = (dec.notify_ui != 0) && !(modesLocked() & MODE_SYNC_OUTPUT);
                unlock();
                if (!reply.empty()) writeAllFd(fd, reply.data(), reply.size());
                if (shouldWake) notifySurfaceFromNative();
            }
        }

        int status = 0;
        if (mShellPid > 0) {
            while (waitpid(mShellPid, &status, 0) < 0) {
                if (errno != EINTR) break;
            }
            if (WIFEXITED(status)) mExitCode.store(WEXITSTATUS(status), std::memory_order_release);
            else if (WIFSIGNALED(status)) mExitCode.store(-WTERMSIG(status), std::memory_order_release);
        }

        mRunning.store(false, std::memory_order_release);
        if (mPtyFd >= 0) {
            close(mPtyFd);
            mPtyFd = -1;
        }

        char exitMsg[128];
        snprintf(exitMsg, sizeof(exitMsg),
                 "\r\n\x1b[1;90m[Process exited (%d) — press Enter]\x1b[0m\r\n",
                 mExitCode.load(std::memory_order_relaxed));
        std::string dummy;
        lock();
        mtermux_rs_vt_clear_sync_output(mVt);
        feedStreamLocked(reinterpret_cast<const uint8_t*>(exitMsg), strlen(exitMsg), dummy);
        unlock();
        notifySurfaceFromNative();

        if (attached && gJvm) {
            gJvm->DetachCurrentThread();
        }
    }

    void signalStopImmediate() noexcept {
        mRunning.store(false, std::memory_order_release);
        if (mWakeEventFd >= 0) {
            uint64_t one = 1;
            (void)write(mWakeEventFd, &one, sizeof(one));
        }
        int fd = mPtyFd;
        if (fd >= 0) {
            pid_t fgPgrp = tcgetpgrp(fd);
            if (fgPgrp > 0) {
                kill(-fgPgrp, SIGHUP);
                kill(-fgPgrp, SIGTERM);
                kill(-fgPgrp, SIGKILL);
            }
        }
        if (mShellPid > 0) {
            kill(-mShellPid, SIGHUP);
            kill(-mShellPid, SIGTERM);
            kill(-mShellPid, SIGKILL);
            kill(mShellPid, SIGKILL);
        }
    }

    void stopSession() noexcept {
        signalStopImmediate();
        if (mThreadStarted) {
            pthread_join(mReaderThread, nullptr);
            mThreadStarted = false;
        }
        int fd = mPtyFd;
        mPtyFd = -1;
        if (fd >= 0) {
            close(fd);
        }
        if (mWakeEventFd >= 0) {
            close(mWakeEventFd);
            mWakeEventFd = -1;
        }
        if (mShellPid > 0) {
            int st = 0;
            while (waitpid(mShellPid, &st, 0) < 0 && errno == EINTR) {}
            mShellPid = -1;
        }
    }

    void writeToPty(const void* data, size_t len) noexcept {
        if (!mRunning.load(std::memory_order_relaxed) || mPtyFd < 0) return;
        writeAllFd(mPtyFd, data, len);
    }
};

static bool startSessionProcess(
    TerminalEngine* engine,
    const char* nativeLibDir,
    int rows,
    int cols,
    int cellW,
    int cellH) noexcept {

    engine->lock();
    bool alreadyStarted = engine->mStarted;
    engine->mStarted = true;
    engine->unlock();
    if (alreadyStarted) {
        engine->resize(rows, cols, cellW, cellH);
        return true;
    }
    engine->resize(rows, cols, cellW, cellH);

    initializeEnvironmentAndAutoUpdater(nativeLibDir, false);
    std::string preloadPath = std::string(LIB_PATH) + "/libmtermux-redirect.so";
    std::string fullPreload = preloadPath;

    static const char* const userShells[] = {
        "/data/data/com.mtermux/file/usr/bin/zsh",
        "/data/data/com.mtermux/file/usr/bin/bash",
        "/data/data/com.mtermux/file/usr/bin/sh",
        "/system/bin/sh"
    };
    static const char* const suBins[] = {
        "/debug_ramdisk/su",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/data/data/com.mtermux/file/usr/bin/su"
    };

    const char* userShell = resolveExecutable(userShells, 4);
    const char* loginBin = "/data/data/com.mtermux/file/usr/bin/login";
    bool hasLogin = (access(loginBin, R_OK) == 0);

    std::vector<std::string> envStrings;
    envStrings.emplace_back("TERM=xterm-256color");
    envStrings.emplace_back("COLORTERM=truecolor");
    envStrings.emplace_back("TERM_PROGRAM=MTermux-C++26");
    envStrings.emplace_back("HOME=" + std::string(HOME_PATH));
    envStrings.emplace_back("PREFIX=" + std::string(PREFIX_PATH));
    envStrings.emplace_back("TERMUX_PREFIX=" + std::string(PREFIX_PATH));
    envStrings.emplace_back("TERMUX_APP__PACKAGE_NAME=com.mtermux");
    envStrings.emplace_back("TERMUX_MAIN_PACKAGE_FORMAT=debian");
    envStrings.emplace_back("TMPDIR=" + std::string(TMP_PATH));
    envStrings.emplace_back("TMP=" + std::string(TMP_PATH));
    envStrings.emplace_back("PROOT_TMP_DIR=" + std::string(TMP_PATH));
    envStrings.emplace_back("LANG=en_US.UTF-8");
    envStrings.emplace_back("PATH=" + std::string(BIN_PATH) + ":" + std::string(BIN_PATH) + "/applets:/system/bin:/system/xbin:/sbin");
    envStrings.emplace_back("LD_LIBRARY_PATH=" + std::string(LIB_PATH));
    if (access(preloadPath.c_str(), R_OK) == 0) {
        envStrings.emplace_back("LD_PRELOAD=" + fullPreload);
    }
    envStrings.emplace_back("ANDROID_DATA=/data");
    envStrings.emplace_back("ANDROID_ROOT=/system");
    envStrings.emplace_back("ANDROID__BUILD_VERSION_SDK=37");
    envStrings.emplace_back("TERMUX_VERSION=0.119.0");
    envStrings.emplace_back("BROWSER=/data/data/com.mtermux/file/usr/bin/termux-open-url");
    if (nativeLibDir && nativeLibDir[0]) {
        envStrings.emplace_back(std::string("MTERMUX_NATIVE_LIB_DIR=") + nativeLibDir);
    }
    envStrings.emplace_back("SHELL=" + std::string(userShell));

    std::string execPath;
    std::vector<std::string> argStrings;

    if (engine->mIsRoot) {
        execPath = resolveExecutable(suBins, 7);
        std::string rootCmd =
            "export PATH=\"" + std::string(BIN_PATH) + ":" + std::string(BIN_PATH) + "/applets:/sbin:/system/bin:/system/xbin:$PATH\"; "
            "export LD_LIBRARY_PATH=\"" + std::string(LIB_PATH) + "\"; "
            "export PREFIX=\"" + std::string(PREFIX_PATH) + "\"; "
            "export HOME=\"" + std::string(HOME_PATH) + "\"; "
            "export TMPDIR=\"" + std::string(TMP_PATH) + "\"; "
            "export TERM=xterm-256color; export COLORTERM=truecolor; ";
        rootCmd += "unset LD_PRELOAD; ";
        rootCmd += "cd \"" + std::string(HOME_PATH) + "\" 2>/dev/null || true; ";
        rootCmd += "if [ \"$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then ";
        rootCmd += "if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- \"" + std::string(userShell) + "\" -l; ";
        rootCmd += "elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- \"" + std::string(userShell) + "\" -l; fi; fi; ";
        rootCmd += "exec \"" + std::string(userShell) + "\" -l";

        argStrings.push_back(execPath);
        if (execPath.find("/ksu/") != std::string::npos ||
            execPath.find("/ap/") != std::string::npos ||
            execPath.find("/debug_ramdisk/") != std::string::npos ||
            execPath.find("/sbin/") != std::string::npos) {
            argStrings.push_back("--mount-master");
        }
        argStrings.push_back("-c");
        argStrings.push_back(rootCmd);
    } else if (hasLogin) {
        execPath = loginBin;
        argStrings.push_back("-login");
    } else {
        execPath = userShell;
        argStrings.push_back("-sh");
    }

    int ptm = open("/dev/ptmx", O_RDWR | O_NOCTTY | O_NONBLOCK | O_CLOEXEC);
    if (ptm < 0) return false;

    if (grantpt(ptm) != 0 || unlockpt(ptm) != 0) { close(ptm); return false; }

    char devname[64];
    if (ptsname_r(ptm, devname, sizeof(devname)) != 0) { close(ptm); return false; }

    struct termios tios{};
    tcgetattr(ptm, &tios);
    tios.c_iflag |= ICRNL | IXON | IXANY | IMAXBEL | IUTF8;
    tios.c_oflag |= OPOST | ONLCR;
    tios.c_cflag |= CS8 | CREAD | HUPCL;
    tios.c_lflag |= ISIG | ICANON | ECHO | ECHOE | ECHOK | ECHOCTL | ECHOKE | IEXTEN;
    tios.c_cc[VMIN] = 1;
    tios.c_cc[VTIME] = 0;
    cfsetispeed(&tios, B38400);
    cfsetospeed(&tios, B38400);
    tcsetattr(ptm, TCSANOW, &tios);

    struct winsize sz{};
    sz.ws_row = static_cast<unsigned short>(rows);
    sz.ws_col = static_cast<unsigned short>(cols);
    sz.ws_xpixel = static_cast<unsigned short>(cols * std::max(4, cellW));
    sz.ws_ypixel = static_cast<unsigned short>(rows * std::max(8, cellH));
    ioctl(ptm, TIOCSWINSZ, &sz);

    pid_t pid = fork();
    if (pid < 0) { close(ptm); return false; }

    if (pid == 0) {
        sigset_t mask;
        sigfillset(&mask);
        sigprocmask(SIG_UNBLOCK, &mask, nullptr);

        close(ptm);
        setsid();
        umask(0022);

        int pts = open(devname, O_RDWR);
        if (pts < 0) _exit(127);

        ioctl(pts, TIOCSCTTY, 0);
        dup2(pts, 0);
        dup2(pts, 1);
        dup2(pts, 2);

        DIR* dir = opendir("/proc/self/fd");
        if (dir) {
            int dfd = dirfd(dir);
            struct dirent* de;
            while ((de = readdir(dir)) != nullptr) {
                int fd = atoi(de->d_name);
                if (fd > 2 && fd != dfd) close(fd);
            }
            closedir(dir);
        }

        clearenv();
        for (const auto& s : envStrings) putenv(strdup(s.c_str()));
        if (chdir(HOME_PATH) != 0) (void)chdir("/");

        std::vector<char*> argv;
        for (const auto& a : argStrings) argv.push_back(strdup(a.c_str()));
        argv.push_back(nullptr);

        execve(execPath.c_str(), argv.data(), environ);
        if (!engine->mIsRoot) {
            char* linkerArgs[] = {
                const_cast<char*>("/system/bin/linker64"),
                const_cast<char*>(userShell),
                const_cast<char*>("-l"),
                nullptr
            };
            execve("/system/bin/linker64", linkerArgs, environ);
        }
        _exit(127);
    }

    engine->mPtyFd = ptm;
    engine->mWakeEventFd = eventfd(0, EFD_NONBLOCK | EFD_CLOEXEC);
    engine->mShellPid = static_cast<int>(pid);
    engine->mRunning.store(true, std::memory_order_release);

    if (pthread_create(&engine->mReaderThread, nullptr, &TerminalEngine::readerThreadEntry, engine) == 0) {
        engine->mThreadStarted = true;
    }
    return true;
}

static void restartEngineIfExited(TerminalEngine* engine, const char* nativeLibDir) noexcept {
    if (!engine || engine->mRunning.load(std::memory_order_acquire)) return;
    engine->stopSession();
    engine->lock();
    int r = engine->rowsLocked();
    int c = engine->colsLocked();
    int cw = engine->mCellWidthPx;
    int ch = engine->mCellHeightPx;
    engine->mStarted = false;
    engine->unlock();
    startSessionProcess(engine, nativeLibDir, r, c, cw, ch);
}

static pthread_mutex_t gGlobalMutex = PTHREAD_MUTEX_INITIALIZER;
static std::vector<std::shared_ptr<TerminalEngine>> gSessions;
static int gActiveIdx = -1;
static std::string gNativeLibDir;
static std::atomic<int> gBootstrapState{0};
static bool gCtrlArmed = false;
static bool gAltArmed  = false;

static std::shared_ptr<TerminalEngine> activeEngineLocked() noexcept {
    if (gActiveIdx >= 0 && gActiveIdx < static_cast<int>(gSessions.size())) {
        return gSessions[static_cast<size_t>(gActiveIdx)];
    }
    return nullptr;
}

static std::shared_ptr<TerminalEngine> getActiveEngineSafe() noexcept {
    pthread_mutex_lock(&gGlobalMutex);
    auto eng = activeEngineLocked();
    pthread_mutex_unlock(&gGlobalMutex);
    return eng;
}

static bool sendKeyCodeInternal(TerminalEngine* engine, int keyCode, int metaState) noexcept {
    if (!engine) return false;
    engine->lock(); bool appCursor = (engine->modesLocked() & MODE_APP_CURSOR_KEYS) != 0; engine->unlock();
    uint8_t buf[32];
    size_t n = mtermux_rs_encode_key_event(keyCode, metaState, appCursor, buf, sizeof(buf));
    if (n > 0) {
        engine->writeToPty(reinterpret_cast<const char*>(buf), n);
        return true;
    }
    return false;
}

static void sendCodepointInternal(TerminalEngine* engine, int codepoint, bool ctrlDown, bool altDown) noexcept {
    if (!engine) return;
    uint8_t buf[16];
    size_t n = mtermux_rs_encode_codepoint(static_cast<uint32_t>(codepoint), ctrlDown, altDown, buf, sizeof(buf));
    if (n > 0) {
        engine->writeToPty(reinterpret_cast<const char*>(buf), n);
    }
}

static void* bootstrapWorkerThread(void* /*arg*/) {
    bool extracted = false;
    struct stat bashSt{};
    struct stat realBashSt{};
    bool hasBash = (lstat("/data/data/com.mtermux/file/usr/bin/bash", &bashSt) == 0) ||
                   (lstat("/data/data/com.mtermux/file/usr/bin/.mtermux-real/bash", &realBashSt) == 0);
    bool hasDpkgStatus = (access("/data/data/com.mtermux/file/usr/var/lib/dpkg/status", R_OK) == 0);
    if ((!hasBash || !hasDpkgStatus) && blob_size > 0) {
        extracted = extractBootstrapArchive(
            reinterpret_cast<const uint8_t*>(blob),
            static_cast<size_t>(blob_size)
        );
    }

    pthread_mutex_lock(&gGlobalMutex);
    std::string libDir = gNativeLibDir;
    pthread_mutex_unlock(&gGlobalMutex);

    initializeEnvironmentAndAutoUpdater(libDir.c_str(), extracted);
    gBootstrapState.store(2, std::memory_order_release);
    notifySurfaceFromNative();
    return nullptr;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    signal(SIGPIPE, SIG_IGN);
    gJvm = vm;
    return JNI_VERSION_1_6;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeRegisterSurface(JNIEnv* env, jclass /*clazz*/, jobject surface) {
    pthread_mutex_lock(&gViewMutex);
    if (gSurfaceView) {
        env->DeleteGlobalRef(gSurfaceView);
        gSurfaceView = nullptr;
        gPostInvalidateId = nullptr;
    }
    if (surface) {
        gSurfaceView = env->NewGlobalRef(surface);
        jclass cls = env->GetObjectClass(surface);
        if (cls) {
            gPostInvalidateId = env->GetMethodID(cls, "postInvalidateOnAnimation", "()V");
            env->DeleteLocalRef(cls);
        }
    }
    pthread_mutex_unlock(&gViewMutex);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeInitAndPollBootstrap(JNIEnv* env, jclass /*clazz*/, jstring nativeLibDir) {
    int state = gBootstrapState.load(std::memory_order_acquire);
    if (state == 2) return 2;

    if (state == 0) {
        pthread_mutex_lock(&gGlobalMutex);
        if (gBootstrapState.load(std::memory_order_relaxed) == 0) {
            if (nativeLibDir) {
                const char* utf = env->GetStringUTFChars(nativeLibDir, nullptr);
                if (utf) {
                    gNativeLibDir = utf;
                    env->ReleaseStringUTFChars(nativeLibDir, utf);
                }
            }
            gBootstrapState.store(1, std::memory_order_release);
            pthread_t th{};
            pthread_create(&th, nullptr, &bootstrapWorkerThread, nullptr);
            pthread_detach(th);
        }
        pthread_mutex_unlock(&gGlobalMutex);
    }
    return gBootstrapState.load(std::memory_order_acquire);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeNewSession(
    JNIEnv* /*env*/, jclass /*clazz*/, jboolean asRoot, jint rows, jint cols, jint cellW, jint cellH) {
    pthread_mutex_lock(&gGlobalMutex);
    auto engine = std::make_shared<TerminalEngine>(rows, cols, gDefaultMaxScrollback, asRoot == JNI_TRUE);
    std::string libDir = gNativeLibDir;
    gSessions.push_back(engine);
    gActiveIdx = static_cast<int>(gSessions.size()) - 1;
    int idx = gActiveIdx;
    pthread_mutex_unlock(&gGlobalMutex);

    if (rows > 0 && cols > 0) {
        startSessionProcess(engine.get(), libDir.c_str(), rows, cols, cellW, cellH);
    }
    return idx;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSwitchSession(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    pthread_mutex_lock(&gGlobalMutex);
    if (index >= 0 && index < static_cast<int>(gSessions.size())) {
        gActiveIdx = index;
        gSessions[static_cast<size_t>(index)]->markAllDirty();
    }
    pthread_mutex_unlock(&gGlobalMutex);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeCloseSession(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    std::shared_ptr<TerminalEngine> toClose;
    pthread_mutex_lock(&gGlobalMutex);
    if (index >= 0 && index < static_cast<int>(gSessions.size())) {
        toClose = gSessions[static_cast<size_t>(index)];
        gSessions.erase(gSessions.begin() + index);
        if (gSessions.empty()) {
            gActiveIdx = -1;
        } else if (gActiveIdx >= static_cast<int>(gSessions.size())) {
            gActiveIdx = static_cast<int>(gSessions.size()) - 1;
        }
        if (gActiveIdx >= 0) {
            gSessions[static_cast<size_t>(gActiveIdx)]->markAllDirty();
        }
    }
    int rem = static_cast<int>(gSessions.size());
    pthread_mutex_unlock(&gGlobalMutex);

    if (toClose) {
        toClose->signalStopImmediate();
        std::thread([toClose]() {
            toClose->stopSession();
        }).detach();
    }
    return rem;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDestroyAll(JNIEnv* /*env*/, jclass /*clazz*/) {
    std::vector<std::shared_ptr<TerminalEngine>> oldSessions;
    pthread_mutex_lock(&gGlobalMutex);
    oldSessions.swap(gSessions);
    gActiveIdx = -1;
    pthread_mutex_unlock(&gGlobalMutex);

    for (auto& eng : oldSessions) {
        if (eng) eng->stopSession();
    }
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSessionCount(JNIEnv* /*env*/, jclass /*clazz*/) {
    pthread_mutex_lock(&gGlobalMutex);
    int c = static_cast<int>(gSessions.size());
    pthread_mutex_unlock(&gGlobalMutex);
    return c;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetActiveIndex(JNIEnv* /*env*/, jclass /*clazz*/) {
    pthread_mutex_lock(&gGlobalMutex);
    int idx = gActiveIdx;
    pthread_mutex_unlock(&gGlobalMutex);
    return idx;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsSessionRoot(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    pthread_mutex_lock(&gGlobalMutex);
    std::shared_ptr<TerminalEngine> eng =
        (index >= 0 && index < static_cast<int>(gSessions.size())) ? gSessions[static_cast<size_t>(index)] : nullptr;
    pthread_mutex_unlock(&gGlobalMutex);
    bool r = (eng != nullptr) && eng->isCurrentlyRootOrSu();
    return r ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeResizeActive(
    JNIEnv* /*env*/, jclass /*clazz*/, jint rows, jint cols, jint cellW, jint cellH) {
    pthread_mutex_lock(&gGlobalMutex);
    auto eng = activeEngineLocked();
    std::string libDir = gNativeLibDir;
    pthread_mutex_unlock(&gGlobalMutex);
    if (eng) {
        startSessionProcess(eng.get(), libDir.c_str(), rows, cols, cellW, cellH);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeFrameDirty(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool d = mtermux_rs_vt_consume_frame_dirty(eng->mVt);
    eng->unlock();
    return d ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeOsc52Clipboard(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return nullptr;
    eng->lock();
    char* clip = mtermux_rs_vt_consume_osc52(eng->mVt);
    eng->unlock();
    if (!clip) return nullptr;
    std::string out(clip);
    mtermux_rs_free_string(clip);
    return toJStringSafe(env, out);
}

// ============================================================================
// ColorOS 17 Selection JNI Methods (C++26 Handle Geometry & Touch Dragging)
// ============================================================================
JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStartTextSelection(
    JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset, jint screenCol, jint screenRow) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->lock();
        mtermux_rs_vt_start_selection(eng->mVt, scrollOffset, screenCol, screenRow);
        eng->unlock();
    }
}


JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeOnSelectionTouchPx(
    JNIEnv* /*env*/, jclass /*clazz*/, jint action, jint scrollOffset,
    jfloat touchX, jfloat touchY, jfloat cellW, jfloat cellH, jfloat viewW, jfloat viewH, jfloat radiusPx) {
    auto eng = getActiveEngineSafe();
    int res = 0;
    if (eng) {
        eng->lock();
        res = mtermux_rs_vt_on_selection_touch(
            eng->mVt, action, scrollOffset, touchX, touchY, cellW, cellH, viewW, viewH, radiusPx);
        eng->unlock();
    }
    return res;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectionGeometryPx(
    JNIEnv* env, jclass /*clazz*/, jint scrollOffset,
    jfloat cellW, jfloat cellH, jfloat viewW, jfloat viewH, jfloat radiusPx, jfloatArray outGeom) {
    auto eng = getActiveEngineSafe();
    float geom[14]{};
    bool ok = false;
    if (eng) {
        eng->lock();
        ok = mtermux_rs_vt_compute_selection_geometry(eng->mVt, scrollOffset, cellW, cellH, viewW, viewH, radiusPx, geom);
        eng->unlock();
    }
    if (ok && outGeom && env->GetArrayLength(outGeom) >= 14) {
        env->SetFloatArrayRegion(outGeom, 0, 14, geom);
    }
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStopTextSelection(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool stopped = mtermux_rs_vt_stop_selection(eng->mVt);
    eng->unlock();
    return stopped ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsSelectingText(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool active = mtermux_rs_vt_is_selection_active(eng->mVt);
    eng->unlock();
    return active ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSelectAll(JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->lock();
        mtermux_rs_vt_select_visible_page(eng->mVt, scrollOffset);
        eng->unlock();
    }
}


JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectedText(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return toJStringSafe(env, std::string(""));
    eng->lock();
    char* text = mtermux_rs_vt_extract_selected_text(eng->mVt);
    eng->unlock();
    std::string out = text ? std::string(text) : std::string();
    mtermux_rs_free_string(text);
    return toJStringSafe(env, out);
}

// ============================================================================
// Universal Customizable Extra-Key & Input JNI Methods
// ============================================================================
JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDispatchCustomKey(JNIEnv* env, jclass /*clazz*/, jstring keyLabel) {
    if (!keyLabel) return 0;
    const char* utf = env->GetStringUTFChars(keyLabel, nullptr);
    if (!utf) return 0;
    std::string label(utf);
    env->ReleaseStringUTFChars(keyLabel, utf);

    std::shared_ptr<TerminalEngine> eng;
    std::string libDir;
    bool ctrl = false;
    bool alt = false;
    int mask = 0;

    pthread_mutex_lock(&gGlobalMutex);
    if (label == "CTRL") {
        gCtrlArmed = !gCtrlArmed;
        mask = (gCtrlArmed ? 1 : 0) | (gAltArmed ? 2 : 0);
        pthread_mutex_unlock(&gGlobalMutex);
        return mask;
    } else if (label == "ALT") {
        gAltArmed = !gAltArmed;
        mask = (gCtrlArmed ? 1 : 0) | (gAltArmed ? 2 : 0);
        pthread_mutex_unlock(&gGlobalMutex);
        return mask;
    } else {
        eng = activeEngineLocked();
        libDir = gNativeLibDir;
        ctrl = gCtrlArmed;
        alt = gAltArmed;
        gCtrlArmed = false;
        gAltArmed = false;
        mask = 0;
    }
    pthread_mutex_unlock(&gGlobalMutex);

    if (eng && !label.empty()) {
        if (!eng->mRunning.load(std::memory_order_acquire) &&
            (label == "ENTER" || label == "RET")) {
            restartEngineIfExited(eng.get(), libDir.c_str());
            return mask;
        }
        eng->lock(); bool appCursor = (eng->modesLocked() & MODE_APP_CURSOR_KEYS) != 0; eng->unlock();
        uint8_t kbuf[256];
        size_t n = mtermux_rs_encode_custom_key(label.c_str(), ctrl, alt, appCursor, kbuf, sizeof(kbuf));
        if (n > 0) {
            eng->writeToPty(reinterpret_cast<const char*>(kbuf), n);
        }
    }
    return mask;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetModifierMask(JNIEnv* /*env*/, jclass /*clazz*/) {
    pthread_mutex_lock(&gGlobalMutex);
    int mask = (gCtrlArmed ? 1 : 0) | (gAltArmed ? 2 : 0);
    pthread_mutex_unlock(&gGlobalMutex);
    return mask;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendText(
    JNIEnv* env, jclass /*clazz*/, jstring text, jboolean isPaste) {
    if (!text) return;
    pthread_mutex_lock(&gGlobalMutex);
    auto engine = activeEngineLocked();
    std::string libDir = gNativeLibDir;
    bool ctrl = gCtrlArmed;
    bool alt  = gAltArmed;
    gCtrlArmed = false;
    gAltArmed  = false;
    pthread_mutex_unlock(&gGlobalMutex);
    if (!engine) return;

    const char* utf = env->GetStringUTFChars(text, nullptr);
    if (!utf) return;
    std::string payload(utf);
    env->ReleaseStringUTFChars(text, utf);

    if (!engine->mRunning.load(std::memory_order_acquire) &&
        (payload == "\n" || payload == "\r" || payload == "\r\n")) {
        restartEngineIfExited(engine.get(), libDir.c_str());
        return;
    }

    std::string sanitized;
    sanitized.reserve(payload.size());
    for (size_t i = 0; i < payload.size(); ++i) {
        unsigned char c = static_cast<unsigned char>(payload[i]);
        if (c == 0xC2 && i + 1 < payload.size() && static_cast<unsigned char>(payload[i + 1]) == 0xA0) {
            sanitized.push_back(' ');
            i++;
        } else if (c == '\r' && i + 1 < payload.size() && payload[i + 1] == '\n') {
            sanitized.push_back('\r');
            i++;
        } else if (c == '\n') {
            sanitized.push_back('\r');
        } else if (isPaste && c == 0x1B) {
            continue;
        } else {
            sanitized.push_back(static_cast<char>(c));
        }
    }

    if (isPaste) {
        engine->lock(); bool bp = (engine->modesLocked() & MODE_BRACKETED_PASTE) != 0; engine->unlock(); if (bp) {
            std::string wrapped = "\x1b[200~" + sanitized + "\x1b[201~";
            engine->writeToPty(wrapped.data(), wrapped.size());
        } else {
            engine->writeToPty(sanitized.data(), sanitized.size());
        }
    } else if ((ctrl || alt) && !sanitized.empty()) {
        size_t consumed = 0;
        uint32_t cp = decodeFirstUtf8Codepoint(sanitized, consumed);
        sendCodepointInternal(engine.get(), static_cast<int>(cp), ctrl, alt);
        if (consumed < sanitized.size()) {
            engine->writeToPty(sanitized.data() + consumed, sanitized.size() - consumed);
        }
    } else if (!sanitized.empty()) {
        engine->writeToPty(sanitized.data(), sanitized.size());
    }
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendKeyEvent(
    JNIEnv* /*env*/, jclass /*clazz*/, jint keyCode, jint unicodeChar, jint metaState) {
    pthread_mutex_lock(&gGlobalMutex);
    auto engine = activeEngineLocked();
    if (!engine) {
        pthread_mutex_unlock(&gGlobalMutex);
        return 0;
    }

    if (!engine->mRunning.load(std::memory_order_acquire) &&
        (keyCode == AKEYCODE_ENTER || keyCode == AKEYCODE_NUMPAD_ENTER)) {
        pthread_mutex_unlock(&gGlobalMutex);
        return 2;
    }

    int meta = metaState | (gCtrlArmed ? AMETA_CTRL_ON : 0) | (gAltArmed ? AMETA_ALT_ON : 0);
    gCtrlArmed = false;
    gAltArmed  = false;
    pthread_mutex_unlock(&gGlobalMutex);

    if (sendKeyCodeInternal(engine.get(), keyCode, meta)) return 1;
    if (unicodeChar > 0) {
        sendCodepointInternal(engine.get(), unicodeChar, (meta & AMETA_CTRL_ON) != 0, (meta & AMETA_ALT_ON) != 0);
        return 1;
    }
    return 0;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendMouse(
    JNIEnv* /*env*/, jclass /*clazz*/, jint button, jint col, jint row, jboolean pressed) {
    auto engine = getActiveEngineSafe();
    if (!engine) return;
    engine->lock();
    int modes = engine->modesLocked();
    int maxC = engine->colsLocked();
    int maxR = engine->rowsLocked();
    engine->unlock();
    if ((modes & MODE_MOUSE_TRACKING) == 0) return;
    if ((modes & MODE_MOUSE_SGR) != 0) {
        uint8_t buf[48];
        size_t n = mtermux_rs_encode_sgr_mouse(
            static_cast<int32_t>(button),
            static_cast<int32_t>(col),
            static_cast<int32_t>(row),
            maxC,
            maxR,
            pressed != JNI_FALSE,
            buf,
            sizeof(buf));
        if (n > 0) {
            engine->writeToPty(reinterpret_cast<const char*>(buf), n);
        }
    }
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetActiveScrollback(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return 0;
    eng->lock();
    int sb = mtermux_rs_vt_get_scrollback(eng->mVt);
    eng->unlock();
    return sb;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsRowDirty(JNIEnv* /*env*/, jclass /*clazz*/, jint screenRow) {
    auto eng = getActiveEngineSafe();
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool dirty = mtermux_rs_vt_is_row_dirty(eng->mVt, screenRow);
    eng->unlock();
    return dirty ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeClearDirtyFlags(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->lock();
        mtermux_rs_vt_clear_dirty_flags(eng->mVt);
        eng->unlock();
    }
}

static jint packEngineRowRenderViaRust(
    JNIEnv* env,
    const std::shared_ptr<TerminalEngine>& engine,
    jint screenRow,
    jint scrollOffset,
    jintArray outBgRuns,
    jintArray outGlyphs) noexcept {
    if (!engine) return 0;
    jsize bgLen = env->GetArrayLength(outBgRuns);
    jsize glLen = env->GetArrayLength(outGlyphs);
    if (bgLen < 3 || glLen < 4) return 0;

    engine->lock();
    auto* bgPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outBgRuns, nullptr));
    auto* glPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outGlyphs, nullptr));
    jint packed = 0;
    if (bgPtr && glPtr) {
        packed = static_cast<jint>(mtermux_rs_vt_pack_row_render(
            engine->mVt,
            static_cast<int32_t>(screenRow),
            static_cast<int32_t>(scrollOffset),
            reinterpret_cast<int32_t*>(bgPtr),
            static_cast<size_t>(bgLen),
            reinterpret_cast<int32_t*>(glPtr),
            static_cast<size_t>(glLen)
        ));
    }
    if (glPtr) env->ReleasePrimitiveArrayCritical(outGlyphs, glPtr, 0);
    if (bgPtr) env->ReleasePrimitiveArrayCritical(outBgRuns, bgPtr, 0);
    engine->unlock();
    return packed;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackRowRender(
    JNIEnv* env, jclass /*clazz*/, jint scrollOffset, jint screenRow, jintArray outBgRuns, jintArray outGlyphs) {
    return packEngineRowRenderViaRust(env, getActiveEngineSafe(), screenRow, scrollOffset, outBgRuns, outGlyphs);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetDefaultCursorShape(JNIEnv* /*env*/, jclass /*clazz*/, jint shape) {
    pthread_mutex_lock(&gGlobalMutex);
    gDefaultCursorShape = std::clamp<int>(shape, 0, 2);
    for (auto& eng : gSessions) {
        if (eng) {
            eng->lock();
            mtermux_rs_vt_set_default_cursor_shape(eng->mVt, gDefaultCursorShape);
            eng->unlock();
        }
    }
    pthread_mutex_unlock(&gGlobalMutex);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetPreDeleteCount(JNIEnv* /*env*/, jclass /*clazz*/, jint count) {
    auto eng = getActiveEngineSafe();
    if (!eng) return;
    eng->lock();
    mtermux_rs_vt_set_pre_delete_count(eng->mVt, count);
    eng->unlock();
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInputLineBeforeCursor(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return toJStringSafe(env, std::string(""));
    eng->lock();
    char* line = mtermux_rs_vt_get_input_line_before_cursor(eng->mVt);
    eng->unlock();
    std::string out = line ? std::string(line) : std::string();
    mtermux_rs_free_string(line);
    return toJStringSafe(env, out);
}

static std::string jstringToStdString(JNIEnv* env, jstring jStr) {
    if (!jStr) return "";
    const char* utf = env->GetStringUTFChars(jStr, nullptr);
    if (!utf) return "";
    std::string out(utf);
    env->ReleaseStringUTFChars(jStr, utf);
    return out;
}

static std::string shellEscapeSingleCpp(const std::string& s) {
    char* esc = mtermux_rs_shell_escape_single(s.c_str());
    std::string out = esc ? std::string(esc) : "''";
    mtermux_rs_free_string(esc);
    return out;
}

static bool execRootShellCommandCpp26(const std::string& shellCmd, std::string& outStdout, int timeoutMs = 6000) noexcept {
    outStdout.clear();
    char* resPtr = mtermux_rs_exec_root_shell(shellCmd.c_str(), static_cast<int32_t>(timeoutMs));
    if (!resPtr) return false;
    std::string res(resPtr);
    mtermux_rs_free_string(resPtr);
    if (res.rfind("OK\n", 0) == 0) {
        outStdout = res.substr(3);
        return true;
    }
    if (res.rfind("ERR\n", 0) == 0) outStdout = res.substr(4);
    return false;
}

static std::string trimCpp(const std::string& s) {
    size_t a = 0;
    while (a < s.size() && isspace(static_cast<unsigned char>(s[a]))) a++;
    size_t b = s.size();
    while (b > a && isspace(static_cast<unsigned char>(s[b - 1]))) b--;
    return s.substr(a, b - a);
}

// Delegated to pure Rust (`ssh_net.rs`): 0600 atomic key staging & TOCTOU-safe one-shot AskPass
[[nodiscard]] static std::string stagePrivateKeySecure(const std::string& rawInput) {
    char* staged = mtermux_rs_stage_private_key_secure(rawInput.c_str());
    std::string out = staged ? std::string(staged) : std::string();
    mtermux_rs_free_string(staged);
    return out;
}

static std::string createOneShotAskPassEnvCpp(int authType, const std::string& secret) {
    char* envPrefix = mtermux_rs_create_one_shot_askpass_env(authType, secret.c_str());
    std::string out = envPrefix ? std::string(envPrefix) : std::string();
    mtermux_rs_free_string(envPrefix);
    return out;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePingHostMs(
    JNIEnv* env, jclass /*clazz*/, jstring jHost, jint port, jint timeoutMs) {
    std::string host = jstringToStdString(env, jHost);
    return static_cast<jint>(mtermux_rs_ping_host_ms(
        host.c_str(), static_cast<int32_t>(port), static_cast<int32_t>(timeoutMs)));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeBuildSshCommand(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jHost,
    jint port,
    jstring jUser,
    jint authType,
    jstring jSecret,
    jstring jLocalFwds,
    jstring jRemoteFwds,
    jstring jDynamicPort,
    jstring jJumpHost,
    jint keepAliveSec,
    jboolean tunnelOnlyN,
    jboolean compression,
    jboolean forwardAgent,
    jboolean ipv4Only,
    jstring jCustomFlags,
    jstring jStartupCmd,
    jboolean withAskPass) {

    std::string host = jstringToStdString(env, jHost);
    std::string user = jstringToStdString(env, jUser);
    std::string secret = jstringToStdString(env, jSecret);
    std::string localFwds = jstringToStdString(env, jLocalFwds);
    std::string remoteFwds = jstringToStdString(env, jRemoteFwds);
    std::string dynamicPort = jstringToStdString(env, jDynamicPort);
    std::string jumpHost = jstringToStdString(env, jJumpHost);
    std::string customFlags = jstringToStdString(env, jCustomFlags);
    std::string startupCmd = jstringToStdString(env, jStartupCmd);

    std::string askpassPrefix;
    if (withAskPass) {
        askpassPrefix = createOneShotAskPassEnvCpp(static_cast<int>(authType), secret);
    }
    std::string keyToUse;
    if (authType == 1 && !secret.empty()) {
        std::string trimmedKey = trimCpp(secret);
        keyToUse = trimmedKey;
        if (withAskPass || trimmedKey.rfind("/sdcard", 0) == 0 || trimmedKey.rfind("/storage", 0) == 0 || access(trimmedKey.c_str(), R_OK) != 0) {
            std::string staged = stagePrivateKeySecure(trimmedKey);
            if (!staged.empty()) keyToUse = staged;
        }
    }

    char* built = mtermux_rs_build_ssh_command(
        askpassPrefix.c_str(),
        host.c_str(),
        static_cast<int32_t>(port),
        user.c_str(),
        static_cast<int32_t>(authType),
        keyToUse.c_str(),
        localFwds.c_str(),
        remoteFwds.c_str(),
        dynamicPort.c_str(),
        jumpHost.c_str(),
        static_cast<int32_t>(keepAliveSec),
        tunnelOnlyN != JNI_FALSE,
        compression != JNI_FALSE,
        forwardAgent != JNI_FALSE,
        ipv4Only != JNI_FALSE,
        customFlags.c_str(),
        startupCmd.c_str());
    std::string out = built ? std::string(built) : std::string();
    mtermux_rs_free_string(built);
    return toJStringSafe(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeParseSshCommand(
    JNIEnv* env, jclass /*clazz*/, jstring jRawCmd) {
    std::string raw = jstringToStdString(env, jRawCmd);
    char* parsed = mtermux_rs_parse_ssh_command(raw.c_str());
    std::string out = parsed ? std::string(parsed) : std::string();
    mtermux_rs_free_string(parsed);
    return toJStringSafe(env, out);
}

// Persistent Root Shell Daemon delegated to pure Rust (`rust/mtermux-core-rs/src/root_daemon.rs`)
JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeExecLocalRootCmd(
    JNIEnv* env, jclass /*clazz*/, jstring jShellCmd) {
    std::string cmd = jstringToStdString(env, jShellCmd);
    char* resPtr = mtermux_rs_exec_root_shell(cmd.c_str(), 10000);
    std::string res = resPtr ? std::string(resPtr) : std::string("ERR\n");
    mtermux_rs_free_string(resPtr);
    return toJStringSafe(env, res);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeTranslateUi(
    JNIEnv* env, jclass /*clazz*/, jstring jLang, jstring jRu, jstring jEn) {
    std::string lang = jstringToStdString(env, jLang);
    std::string ru = jstringToStdString(env, jRu);
    std::string en = jstringToStdString(env, jEn);
    char* trPtr = mtermux_rs_translate_ui(lang.c_str(), ru.c_str(), en.c_str());
    std::string out = trPtr ? std::string(trPtr) : en;
    mtermux_rs_free_string(trPtr);
    return toJStringSafe(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeListLocalDir(
    JNIEnv* env, jclass /*clazz*/, jstring jDirPath, jboolean showHidden, jstring jSearchQuery) {
    std::string dirPath = jstringToStdString(env, jDirPath);
    if (dirPath.empty()) dirPath = "/";
    std::string query = jstringToStdString(env, jSearchQuery);

    bool openedOk = false;
    size_t entryCount = 0;
    char* directTsv = mtermux_rs_list_local_dir(
        dirPath.c_str(), showHidden != JNI_FALSE, query.c_str(), &openedOk, &entryCount);
    std::string out = directTsv ? std::string(directTsv) : std::string();
    mtermux_rs_free_string(directTsv);

    // Root `su -c` fallback for protected system directories (/, /data, /system)
    if (!openedOk || (entryCount == 0 && (dirPath == "/" || dirPath.rfind("/data", 0) == 0 || dirPath.rfind("/system", 0) == 0))) {
        std::string pattern = showHidden ? "* .*" : "*";
        std::string rootScript = "cd -- " + shellEscapeSingleCpp(dirPath) + " 2>/dev/null && { stat -L -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; stat -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; }; true";
        std::string rootOut;
        if (execRootShellCommandCpp26(rootScript, rootOut, 6000) && !rootOut.empty()) {
            char* parsed = mtermux_rs_parse_local_stat_lines(
                rootOut.data(), rootOut.size(), dirPath.c_str(), query.c_str());
            if (parsed) {
                out.assign(parsed);
                mtermux_rs_free_string(parsed);
            }
        }
    }
    return toJStringSafe(env, out);
}

// Delegated to pure Rust (`ssh_net.rs`): direct argv OpenSSH runner (zero sh -c, 14s watchdog)
static bool runRemoteSftpCommandInternal(
    const std::string& host,
    int port,
    const std::string& user,
    int authType,
    const std::string& secret,
    const std::string& jumpHost,
    const std::string& remoteSh,
    std::string& outResult) noexcept {
    bool ok = false;
    char* res = mtermux_rs_run_remote_sftp_command(
        host.c_str(),
        port,
        user.c_str(),
        authType,
        secret.c_str(),
        jumpHost.c_str(),
        remoteSh.c_str(),
        &ok
    );
    outResult = res ? std::string(res) : std::string();
    mtermux_rs_free_string(res);
    return ok;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeExecRemoteSftp(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jHost,
    jint port,
    jstring jUser,
    jint authType,
    jstring jSecret,
    jstring jJumpHost,
    jstring jRemoteShCmd) {

    std::string host = trimCpp(jstringToStdString(env, jHost));
    std::string user = trimCpp(jstringToStdString(env, jUser));
    std::string secret = jstringToStdString(env, jSecret);
    std::string jumpHost = trimCpp(jstringToStdString(env, jJumpHost));
    std::string remoteSh = jstringToStdString(env, jRemoteShCmd);

    std::string res;
    bool ok = runRemoteSftpCommandInternal(
        host, static_cast<int>(port), user, static_cast<int>(authType), secret, jumpHost, remoteSh, res
    );
    std::string finalOut = (ok ? "OK\n" : "ERR\n") + res;
    return toJStringSafe(env, finalOut);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeListRemoteSftpDir(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jHost,
    jint port,
    jstring jUser,
    jint authType,
    jstring jSecret,
    jstring jJumpHost,
    jstring jRemoteDir,
    jboolean showHidden,
    jstring jSearchQuery) {
    std::string host = jstringToStdString(env, jHost);
    std::string user = jstringToStdString(env, jUser);
    std::string secret = jstringToStdString(env, jSecret);
    std::string jumpHost = jstringToStdString(env, jJumpHost);
    std::string remoteDir = jstringToStdString(env, jRemoteDir);
    std::string query = jstringToStdString(env, jSearchQuery);
    char* res = mtermux_rs_list_remote_sftp_dir(
        host.c_str(), static_cast<int32_t>(port), user.c_str(),
        static_cast<int32_t>(authType), secret.c_str(), jumpHost.c_str(),
        remoteDir.c_str(), showHidden == JNI_TRUE, query.c_str());
    std::string out = res ? std::string(res) : std::string("ERR\n");
    mtermux_rs_free_string(res);
    return toJStringSafe(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInstalledPackages(JNIEnv* env, jclass /*clazz*/) {
    char* parsed = mtermux_rs_get_installed_packages(PREFIX_PATH);
    std::string out = parsed ? std::string(parsed) : std::string();
    mtermux_rs_free_string(parsed);
    return toJStringSafe(env, out);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetCursorState(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return -1;
    eng->lock();
    int state = mtermux_rs_vt_get_cursor_state(eng->mVt);
    eng->unlock();
    return state;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetModesMask(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return 0;
    eng->lock();
    int m = eng->modesLocked();
    eng->unlock();
    return m;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetTranscriptText(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return toJStringSafe(env, std::string(""));
    eng->lock();
    char* text = mtermux_rs_vt_get_transcript_text(eng->mVt);
    eng->unlock();
    std::string out = text ? std::string(text) : std::string();
    mtermux_rs_free_string(text);
    return toJStringSafe(env, out);
}


// ============================================================================
// Material 3 Expressive ColorSpec 2026 Perceptual OKLCH Dynamic Scheme Engine
// Delegated to memory-safe Rust core (`rust/mtermux-core-rs/src/oklch.rs`).
// ============================================================================
JNIEXPORT jintArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGenerateColorSpec2026Palette(
    JNIEnv* env, jclass /*clazz*/, jint seedArgb, jint styleIndex
) {
    int32_t tokens[14];
    mtermux_rs_generate_colorspec2026_palette(
        static_cast<uint32_t>(seedArgb),
        static_cast<int32_t>(styleIndex),
        tokens
    );
    jintArray result = env->NewIntArray(14);
    if (result) {
        static_assert(sizeof(jint) == sizeof(int32_t));
        env->SetIntArrayRegion(result, 0, 14, reinterpret_cast<const jint*>(tokens));
    }
    return result;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDiscoverCustomFonts(JNIEnv* env, jclass /*clazz*/) {
    char* discovered = mtermux_rs_discover_custom_fonts();
    std::string out = discovered ? std::string(discovered) : std::string();
    mtermux_rs_free_string(discovered);
    return toJStringSafe(env, out);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetBackgroundMode(JNIEnv* /*env*/, jclass /*clazz*/, jboolean inBackground) {
    mtermux_rs_power_set_background(inBackground != JNI_FALSE);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetPowerSaveMode(JNIEnv* /*env*/, jclass /*clazz*/, jboolean powerSave) {
    mtermux_rs_power_set_power_save(powerSave != JNI_FALSE);
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeShouldAutoReleaseWakeLock(JNIEnv* /*env*/, jclass /*clazz*/) {
    pthread_mutex_lock(&gGlobalMutex);
    int32_t sessions = static_cast<int32_t>(gSessions.size());
    pthread_mutex_unlock(&gGlobalMutex);
    struct timespec ts{};
    int64_t nowMs = 0;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) == 0) {
        nowMs = static_cast<int64_t>(ts.tv_sec) * 1000LL +
                static_cast<int64_t>(ts.tv_nsec) / 1000000LL;
    }
    return mtermux_rs_power_should_auto_release_wakelock(nowMs, sessions) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetMaxScrollback(JNIEnv* /*env*/, jclass /*clazz*/, jint maxLines) {
    int clamped = (maxLines <= 0 || maxLines >= 1000000) ? 2000000 : std::clamp<int>(maxLines, 500, 1000000);
    pthread_mutex_lock(&gGlobalMutex);
    gDefaultMaxScrollback = clamped;
    for (auto& eng : gSessions) {
        if (eng) {
            eng->lock();
            mtermux_rs_vt_set_max_scrollback(eng->mVt, clamped);
            eng->unlock();
        }
    }
    pthread_mutex_unlock(&gGlobalMutex);
}


// ============================================================================
// Material 3 Expressive LoadingIndicator Polygon Morphing Engine
// Delegated to memory-safe Rust core (`rust/mtermux-core-rs/src/geometry.rs`).
// ============================================================================
JNIEXPORT jfloatArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeComputeM3LoadingPolygon(
    JNIEnv* env,
    jclass /*clazz*/,
    jfloat phase,
    jfloat pullProgress,
    jboolean isRefreshing,
    jfloat radiusPx
) {
    constexpr jsize kCoordCount = 120 * 2;
    jfloat coords[kCoordCount];
    mtermux_rs_compute_m3_loading_polygon(
        static_cast<float>(phase),
        static_cast<float>(pullProgress),
        isRefreshing != JNI_FALSE,
        static_cast<float>(radiusPx),
        coords
    );
    jfloatArray out = env->NewFloatArray(kCoordCount);
    if (out != nullptr) {
        env->SetFloatArrayRegion(out, 0, kCoordCount, coords);
    }
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStageKeyOrParseFileZillaXml(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jInput,
    jboolean isFileZillaXml
) {
    std::string input = jstringToStdString(env, jInput);
    char* res = mtermux_rs_stage_key_or_parse_filezilla(input.c_str(), isFileZillaXml == JNI_TRUE);
    std::string out = res ? std::string(res) : std::string();
    mtermux_rs_free_string(res);
    return toJStringSafe(env, out);
}

// ============================================================================
// Unified Animation Engine, Geometry, Chmod & Directory Weight
// Delegated to memory-safe Rust core (`rust/mtermux-core-rs/src/{anim,fs_utils}.rs`).
// ============================================================================
JNIEXPORT jfloat JNICALL
Java_com_mtermux_app_TermuxActivity_nativeEvalAnimCurve(
    JNIEnv* /*env*/, jclass /*clazz*/, jint curveType, jfloat rawT) {
    return static_cast<jfloat>(mtermux_rs_eval_anim_curve(
        static_cast<int32_t>(curveType), static_cast<float>(rawT)));
}

JNIEXPORT jfloatArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeComputeLiquidPillStep(
    JNIEnv* env,
    jclass /*clazz*/,
    jfloat rawT,
    jboolean movingRight,
    jfloat startLeft,
    jfloat startRight,
    jfloat endLeft,
    jfloat endRight,
    jfloat liveOuterW,
    jfloat liveTabW,
    jfloat minPillW) {
    float xyz[3] = {0.0f, 0.0f, 1.0f};
    mtermux_rs_compute_liquid_pill_step(
        static_cast<float>(rawT),
        movingRight != JNI_FALSE,
        static_cast<float>(startLeft),
        static_cast<float>(startRight),
        static_cast<float>(endLeft),
        static_cast<float>(endRight),
        static_cast<float>(liveOuterW),
        static_cast<float>(liveTabW),
        static_cast<float>(minPillW),
        xyz);
    jfloatArray arr = env->NewFloatArray(3);
    if (arr) {
        jfloat out[3] = {xyz[0], xyz[1], xyz[2]};
        env->SetFloatArrayRegion(arr, 0, 3, out);
    }
    return arr;
}

JNIEXPORT jlongArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeCalculateDirWeight(
    JNIEnv* env, jclass /*clazz*/, jstring jDirPath) {
    std::string dirPath = jstringToStdString(env, jDirPath);
    int64_t totalBytes = 0;
    int64_t fileCount = 0;
    mtermux_rs_calculate_dir_weight(dirPath.c_str(), &totalBytes, &fileCount);
    jlongArray arr = env->NewLongArray(2);
    if (arr) {
        jlong out[2] = {static_cast<jlong>(totalBytes), static_cast<jlong>(fileCount)};
        env->SetLongArrayRegion(arr, 0, 2, out);
    }
    return arr;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConvertChmodInfo(
    JNIEnv* env, jclass /*clazz*/, jstring jInput, jboolean isDir, jint bitMaskOverride) {
    std::string input = jstringToStdString(env, jInput);
    char* converted = mtermux_rs_convert_chmod_info(
        input.c_str(), isDir != JNI_FALSE, static_cast<int32_t>(bitMaskOverride));
    std::string out = converted ? std::string(converted) : std::string("000\t----------\t0");
    mtermux_rs_free_string(converted);
    return toJStringSafe(env, out);
}

// ============================================================================
// Dual-Pane / Split-Screen Session-Indexed C++26 JNI Methods
// ============================================================================
static std::shared_ptr<TerminalEngine> getEngineAtIndexSafe(int index) {
    pthread_mutex_lock(&gGlobalMutex);
    std::shared_ptr<TerminalEngine> eng =
        (index >= 0 && index < static_cast<int>(gSessions.size()))
            ? gSessions[static_cast<size_t>(index)]
            : nullptr;
    pthread_mutex_unlock(&gGlobalMutex);
    return eng;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeResizeSessionAt(
    JNIEnv* /*env*/,
    jclass /*clazz*/,
    jint index,
    jint rows,
    jint cols,
    jint cellW,
    jint cellH
) {
    pthread_mutex_lock(&gGlobalMutex);
    std::shared_ptr<TerminalEngine> eng =
        (index >= 0 && index < static_cast<int>(gSessions.size()))
            ? gSessions[static_cast<size_t>(index)]
            : nullptr;
    std::string libDir = gNativeLibDir;
    pthread_mutex_unlock(&gGlobalMutex);
    if (eng && rows > 0 && cols > 0) {
        startSessionProcess(eng.get(), libDir.c_str(), rows, cols, cellW, cellH);
    }
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeSessionFrameDirty(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    auto eng = getEngineAtIndexSafe(static_cast<int>(index));
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool d = mtermux_rs_vt_consume_frame_dirty(eng->mVt);
    eng->unlock();
    return d ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSessionCursorState(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    auto eng = getEngineAtIndexSafe(static_cast<int>(index));
    if (!eng) return -1;
    eng->lock();
    int state = mtermux_rs_vt_get_cursor_state(eng->mVt);
    eng->unlock();
    return state;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackSessionRowRender(
    JNIEnv* env, jclass /*clazz*/, jint index, jint scrollOffset, jint screenRow, jintArray outBgRuns, jintArray outGlyphs) {
    return packEngineRowRenderViaRust(env, getEngineAtIndexSafe(static_cast<int>(index)), screenRow, scrollOffset, outBgRuns, outGlyphs);
}

JNIEXPORT jintArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeTokenizeCodeSyntax(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring codeStr,
    jstring fileNameStr
) {
    if (!codeStr) return env->NewIntArray(0);
    jsize totalLen = env->GetStringLength(codeStr);
    if (totalLen <= 0) return env->NewIntArray(0);

    const jchar* chars = env->GetStringChars(codeStr, nullptr);
    if (!chars) return env->NewIntArray(0);

    std::string fname = jstringToStdString(env, fileNameStr);
    size_t outLen = 0;
    static_assert(sizeof(jchar) == sizeof(uint16_t));
    int32_t* tokens = mtermux_rs_tokenize_code_syntax(
        reinterpret_cast<const uint16_t*>(chars),
        static_cast<size_t>(totalLen),
        fname.c_str(),
        &outLen
    );
    env->ReleaseStringChars(codeStr, chars);

    jintArray arr = env->NewIntArray(static_cast<jsize>(outLen));
    if (arr != nullptr && tokens != nullptr && outLen > 0) {
        static_assert(sizeof(jint) == sizeof(int32_t));
        env->SetIntArrayRegion(arr, 0, static_cast<jsize>(outLen), reinterpret_cast<const jint*>(tokens));
    }
    mtermux_rs_free_i32_array(tokens, outLen);
    return arr;
}

} // extern "C"
