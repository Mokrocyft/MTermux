// MTermux (Material Termux — com.mtermux) C++26 Native Core Engine

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <jni.h>
#include <ctype.h>
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <math.h>
#include <poll.h>
#include <sys/eventfd.h>
#include <netinet/ip.h>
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
#include <sys/socket.h>
#include <netdb.h>
#include <arpa/inet.h>
#include <netinet/in.h>
#include <netinet/tcp.h>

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

constexpr const char APP_ROOT_PATH[]   = "/data/data/com.mtermux";
constexpr const char FILES_REAL_PATH[] = "/data/data/com.mtermux/file";
constexpr const char FILES_LINK_PATH[] = "/data/data/com.mtermux/files";
constexpr const char PREFIX_PATH[]     = "/data/data/com.mtermux/file/usr";
constexpr const char STAGING_PATH[]    = "/data/data/com.mtermux/file/usr-staging";
constexpr const char BIN_PATH[]        = "/data/data/com.mtermux/file/usr/bin";
constexpr const char LIB_PATH[]        = "/data/data/com.mtermux/file/usr/lib";
constexpr const char TMP_PATH[]        = "/data/data/com.mtermux/file/usr/tmp";
constexpr const char HOME_PATH[]       = "/data/data/com.mtermux/file/home";
constexpr const char APT_ARCHIVES_PARTIAL[] = "/data/data/com.mtermux/cach/apt/archives/partial";
constexpr const char SECOND_STAGE_MARKER[]  = "/data/data/com.mtermux/file/usr/etc/termux/.mtermux_stage2_done";

constexpr const char OLD_FILES_16[] = "com.termux/files";
constexpr const char LEG_FILES_16[] = "com.mtermux/file";
constexpr const char NEW_FILES_16[] = "com.mtermux/file";
constexpr const char OLD_CACHE_16[] = "com.termux/cache";
constexpr const char LEG_CACHE_16[] = "com.mtermux/cach";
constexpr const char NEW_CACHE_16[] = "com.mtermux/cach";
constexpr size_t TOKEN_16_LEN = 16;

// Cell style bit flags
constexpr uint16_t FLAG_BOLD             = 1u << 0;
constexpr uint16_t FLAG_DIM              = 1u << 1;
constexpr uint16_t FLAG_ITALIC           = 1u << 2;
constexpr uint16_t FLAG_UNDERLINE        = 1u << 3;
constexpr uint16_t FLAG_BLINK            = 1u << 4;
constexpr uint16_t FLAG_INVERSE          = 1u << 5;
constexpr uint16_t FLAG_INVISIBLE        = 1u << 6;
constexpr uint16_t FLAG_STRIKETHROUGH    = 1u << 7;
constexpr uint16_t FLAG_WIDE_LEAD        = 1u << 8;
constexpr uint16_t FLAG_WIDE_TRAIL       = 1u << 9;
constexpr uint16_t FLAG_UNDERCURL        = 1u << 10;
constexpr uint16_t FLAG_DOUBLE_UNDERLINE = 1u << 11;

// Mode mask bits
constexpr int MODE_APP_CURSOR_KEYS = 1 << 0;
constexpr int MODE_BRACKETED_PASTE = 1 << 1;
constexpr int MODE_ALT_SCREEN      = 1 << 2;
constexpr int MODE_MOUSE_TRACKING  = 1 << 3;
constexpr int MODE_MOUSE_SGR       = 1 << 4;
constexpr int MODE_BELL_TRIGGERED  = 1 << 5;
constexpr int MODE_AUTOWRAP        = 1 << 6;
constexpr int MODE_SYNC_OUTPUT     = 1 << 7;
constexpr int MODE_FOCUS_EVENTS    = 1 << 8;

// Pure Dark AMOLED Palette + ColorOS 17 Neutral Gray Selection Highlight (#52525A)
constexpr uint32_t DEFAULT_FG   = 0xFFD0D6E0u;
constexpr uint32_t DEFAULT_BG   = 0xFF000000u;
constexpr uint32_t SELECTION_BG = 0xFF52525Au;
constexpr uint32_t SELECTION_FG = 0xFFFFFFFFu;
constexpr uint32_t PREDELETE_BG = 0xFF5C1D24u;
constexpr uint32_t PREDELETE_FG = 0xFFFFDAD6u;

static void applyOryonSmartAffinity(bool isBurst) noexcept {
    cpu_set_t mask;
    CPU_ZERO(&mask);
    for (int c = 0; c < 8; ++c) CPU_SET(c, &mask);
    sched_setaffinity(0, sizeof(mask), &mask);
    setpriority(PRIO_PROCESS, 0, isBurst ? -12 : 0);
}

// Android KeyEvent constants
constexpr int AKEYCODE_ENTER        = 66;
constexpr int AKEYCODE_NUMPAD_ENTER = 160;
constexpr int AKEYCODE_DEL          = 67;
constexpr int AKEYCODE_FORWARD_DEL  = 112;
constexpr int AKEYCODE_INSERT       = 124;
constexpr int AKEYCODE_TAB          = 61;
constexpr int AKEYCODE_ESCAPE       = 111;
constexpr int AKEYCODE_DPAD_UP      = 19;
constexpr int AKEYCODE_DPAD_DOWN    = 20;
constexpr int AKEYCODE_DPAD_LEFT    = 21;
constexpr int AKEYCODE_DPAD_RIGHT   = 22;
constexpr int AKEYCODE_MOVE_HOME    = 122;
constexpr int AKEYCODE_MOVE_END     = 123;
constexpr int AKEYCODE_PAGE_UP      = 92;
constexpr int AKEYCODE_PAGE_DOWN    = 93;
constexpr int AKEYCODE_F1           = 131;
constexpr int AKEYCODE_F2           = 132;
constexpr int AKEYCODE_F3           = 133;
constexpr int AKEYCODE_F4           = 134;
constexpr int AKEYCODE_F5           = 135;
constexpr int AKEYCODE_F6           = 136;
constexpr int AKEYCODE_F7           = 137;
constexpr int AKEYCODE_F8           = 138;
constexpr int AKEYCODE_F9           = 139;
constexpr int AKEYCODE_F10          = 140;
constexpr int AKEYCODE_F11          = 141;
constexpr int AKEYCODE_F12          = 142;

constexpr int AMETA_SHIFT_ON = 1;
constexpr int AMETA_ALT_ON   = 2;
constexpr int AMETA_CTRL_ON  = 4096;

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
    if (!gJvm) return;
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

struct alignas(16) Cell {
    uint32_t codepoint;
    uint32_t fg;
    uint32_t bg;
    uint16_t flags;
    uint16_t reserved;

    void reset(uint32_t defaultFg = DEFAULT_FG, uint32_t defaultBg = DEFAULT_BG, uint16_t defaultFlags = 0) noexcept {
        codepoint = ' ';
        fg = defaultFg;
        bg = defaultBg;
        flags = defaultFlags;
        reserved = 0;
    }

    bool isDefaultBlank() const noexcept {
        return codepoint == ' ' && bg == DEFAULT_BG &&
               (flags & (FLAG_INVERSE | FLAG_UNDERLINE | FLAG_UNDERCURL | FLAG_DOUBLE_UNDERLINE |
                         FLAG_STRIKETHROUGH | FLAG_WIDE_LEAD | FLAG_WIDE_TRAIL)) == 0;
    }
};

struct Row {
    std::vector<Cell> cells;
    bool dirty = true;
    bool wrapped = false;

    explicit Row(int cols = 80) : cells(static_cast<size_t>(std::max(1, cols))) {
        clear(DEFAULT_FG, DEFAULT_BG, 0);
    }

    void resize(int newCols) {
        newCols = std::max(1, newCols);
        size_t oldSize = cells.size();
        cells.resize(static_cast<size_t>(newCols));
        for (size_t i = oldSize; i < cells.size(); ++i) {
            cells[i].reset();
        }
        dirty = true;
    }

    void clear(uint32_t fg = DEFAULT_FG, uint32_t bg = DEFAULT_BG, uint16_t flags = 0) noexcept {
#if defined(__aarch64__)
        uint32_t raw[4] = {
            static_cast<uint32_t>(' '),
            fg,
            bg,
            static_cast<uint32_t>(flags)
        };
        for (auto& c : cells) {
            std::memcpy(&c, raw, sizeof(Cell));
        }
#else
        for (auto& c : cells) {
            c.reset(fg, bg, flags);
        }
#endif
        dirty = true;
        wrapped = false;
    }
};

static int unicodeCharWidth(uint32_t ucs) noexcept {
    if (ucs == 0) return 0;
    if (ucs < 0x20 || (ucs >= 0x7F && ucs < 0xA0)) return -1;
    if (ucs < 0x300) return 1;
    if ((ucs >= 0x0300 && ucs <= 0x036F) ||
        (ucs >= 0x1AB0 && ucs <= 0x1AFF) ||
        (ucs >= 0x1DC0 && ucs <= 0x1DFF) ||
        (ucs >= 0x200B && ucs <= 0x200F) ||
        (ucs >= 0x20D0 && ucs <= 0x20FF) ||
        (ucs >= 0xFE00 && ucs <= 0xFE0F) ||
        (ucs >= 0xFE20 && ucs <= 0xFE2F)) {
        return 0;
    }
    if (ucs >= 0x1100 && (
        ucs <= 0x115F || ucs == 0x2329 || ucs == 0x232A ||
        (ucs >= 0x2E80 && ucs <= 0xA4CF && ucs != 0x303F) ||
        (ucs >= 0xAC00 && ucs <= 0xD7A3) ||
        (ucs >= 0xF900 && ucs <= 0xFAFF) ||
        (ucs >= 0xFE10 && ucs <= 0xFE19) ||
        (ucs >= 0xFE30 && ucs <= 0xFE6F) ||
        (ucs >= 0xFF00 && ucs <= 0xFF60) ||
        (ucs >= 0xFFE0 && ucs <= 0xFFE6) ||
        (ucs >= 0x1F300 && ucs <= 0x1FAFF) ||
        (ucs >= 0x20000 && ucs <= 0x3FFFD))) {
        return 2;
    }
    return 1;
}

static void appendUtf8(std::string& out, uint32_t cp) {
    if (cp <= 0x7F) {
        out.push_back(static_cast<char>(cp));
    } else if (cp <= 0x7FF) {
        out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
    } else if (cp <= 0xFFFF) {
        out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
    } else if (cp <= 0x10FFFF) {
        out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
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

static std::string decodeBase64(const std::string& in) {
    static constexpr int8_t T[256] = {
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,62,-1,-1,-1,63,
        52,53,54,55,56,57,58,59,60,61,-1,-1,-1,-1,-1,-1,
        -1, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9,10,11,12,13,14,
        15,16,17,18,19,20,21,22,23,24,25,-1,-1,-1,-1,-1,
        -1,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,
        41,42,43,44,45,46,47,48,49,50,51,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,
        -1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1,-1
    };
    std::string out;
    out.reserve(in.size() * 3 / 4);
    int val = 0, valb = -8;
    for (unsigned char c : in) {
        if (T[c] == -1) {
            if (c == '=') break;
            continue;
        }
        val = (val << 6) + T[c];
        valb += 6;
        if (valb >= 0) {
            out.push_back(static_cast<char>((val >> valb) & 0xFF));
            valb -= 8;
        }
    }
    return out;
}

static inline uint32_t resolveFgColor(uint32_t fg, uint32_t bg, uint16_t flags) noexcept {
    uint32_t out = (flags & FLAG_INVERSE) ? bg : fg;
    if (flags & FLAG_DIM) {
        uint32_t r = ((out >> 16) & 0xFFu) * 2u / 3u;
        uint32_t g = ((out >> 8) & 0xFFu) * 2u / 3u;
        uint32_t b = (out & 0xFFu) * 2u / 3u;
        out = 0xFF000000u | (r << 16) | (g << 8) | b;
    }
    return out;
}

static inline uint32_t resolveBgColor(uint32_t fg, uint32_t bg, uint16_t flags) noexcept {
    return (flags & FLAG_INVERSE) ? fg : bg;
}

// ============================================================================
// C++26 Procedural Box-Drawing (U+2500..U+257F) & Block Elements (U+2580..U+259F)
// Encodes fractional 1/16th cell rectangles directly into outGlyphs (cp = -1)
// ============================================================================
static inline int packRect16(int x0, int y0, int x1, int y1) noexcept {
    return ((x0 & 0xFF) << 24) | ((y0 & 0xFF) << 16) | ((x1 & 0xFF) << 8) | (y1 & 0xFF);
}

static bool emitProceduralBoxOrBlockInCpp26(
    uint32_t cp,
    int col,
    uint32_t fg,
    jint* glPtr,
    int& glCount,
    int maxGlyphs) noexcept {

    if (cp < 0x2500 || cp > 0x259F) return false;

    auto pushRect = [&](int x0, int y0, int x1, int y1) {
        if (glCount >= maxGlyphs) return;
        int base = glCount * 4;
        glPtr[base]     = -1;
        glPtr[base + 1] = col;
        glPtr[base + 2] = static_cast<jint>(fg);
        glPtr[base + 3] = packRect16(x0, y0, x1, y1);
        glCount++;
    };

    if (cp >= 0x2580 && cp <= 0x259F) {
        switch (cp) {
            case 0x2580: pushRect(0, 0, 16, 8); return true;
            case 0x2581: pushRect(0, 14, 16, 16); return true;
            case 0x2582: pushRect(0, 12, 16, 16); return true;
            case 0x2583: pushRect(0, 10, 16, 16); return true;
            case 0x2584: pushRect(0, 8, 16, 16); return true;
            case 0x2585: pushRect(0, 6, 16, 16); return true;
            case 0x2586: pushRect(0, 4, 16, 16); return true;
            case 0x2587: pushRect(0, 2, 16, 16); return true;
            case 0x2588: pushRect(0, 0, 16, 16); return true;
            case 0x2589: pushRect(0, 0, 14, 16); return true;
            case 0x258A: pushRect(0, 0, 12, 16); return true;
            case 0x258B: pushRect(0, 0, 10, 16); return true;
            case 0x258C: pushRect(0, 0, 8, 16); return true;
            case 0x258D: pushRect(0, 0, 6, 16); return true;
            case 0x258E: pushRect(0, 0, 4, 16); return true;
            case 0x258F: pushRect(0, 0, 2, 16); return true;
            case 0x2590: pushRect(8, 0, 16, 16); return true;
            case 0x2594: pushRect(0, 0, 16, 2); return true;
            case 0x2595: pushRect(14, 0, 16, 16); return true;
            default: return false;
        }
    }

    switch (cp) {
        case 0x2500: case 0x2501: pushRect(0, 7, 16, 9); return true;
        case 0x2502: case 0x2503: pushRect(7, 0, 9, 16); return true;
        case 0x250C: case 0x250F: case 0x256D:
            pushRect(7, 7, 16, 9); pushRect(7, 7, 9, 16); return true;
        case 0x2510: case 0x2513: case 0x256E:
            pushRect(0, 7, 9, 9); pushRect(7, 7, 9, 16); return true;
        case 0x2514: case 0x2517: case 0x2570:
            pushRect(7, 7, 16, 9); pushRect(7, 0, 9, 9); return true;
        case 0x2518: case 0x251B: case 0x256F:
            pushRect(0, 7, 9, 9); pushRect(7, 0, 9, 9); return true;
        case 0x251C: case 0x2523:
            pushRect(7, 0, 9, 16); pushRect(7, 7, 16, 9); return true;
        case 0x2524: case 0x252B:
            pushRect(7, 0, 9, 16); pushRect(0, 7, 9, 9); return true;
        case 0x252C: case 0x2533:
            pushRect(0, 7, 16, 9); pushRect(7, 7, 9, 16); return true;
        case 0x2534: case 0x253B:
            pushRect(0, 7, 16, 9); pushRect(7, 0, 9, 9); return true;
        case 0x253C: case 0x254B:
            pushRect(0, 7, 16, 9); pushRect(7, 0, 9, 16); return true;
        default: return false;
    }
}

static void replaceAllTokens16(uint8_t* data, size_t len, const char* oldTok, const char* newTok) noexcept {
    if (!data || len < TOKEN_16_LEN) return;
    uint8_t* cur = data;
    size_t rem = len;
    while (rem >= TOKEN_16_LEN) {
        auto* hit = static_cast<uint8_t*>(memmem(cur, rem, oldTok, TOKEN_16_LEN));
        if (!hit) break;
        memcpy(hit, newTok, TOKEN_16_LEN);
        size_t adv = static_cast<size_t>(hit - cur) + TOKEN_16_LEN;
        cur += adv;
        rem -= adv;
    }
}

static void patchBufferTokensInPlace(uint8_t* data, size_t len) noexcept {
    replaceAllTokens16(data, len, OLD_FILES_16, NEW_FILES_16);
    replaceAllTokens16(data, len, LEG_FILES_16, NEW_FILES_16);
    replaceAllTokens16(data, len, OLD_CACHE_16, NEW_CACHE_16);
    replaceAllTokens16(data, len, LEG_CACHE_16, NEW_CACHE_16);
}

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

static void copyFileBinary(const char* srcPath, const char* dstPath, mode_t mode) noexcept {
    int inFd = open(srcPath, O_RDONLY | O_CLOEXEC);
    if (inFd < 0) return;
    struct stat dstSt{};
    if (lstat(dstPath, &dstSt) == 0 && S_ISLNK(dstSt.st_mode)) {
        unlink(dstPath);
    }
    int outFd = open(dstPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC | O_NOFOLLOW, 0700);
    if (outFd < 0) {
        close(inFd);
        return;
    }
    applyOryonSmartAffinity(false);
        uint8_t buf[65536];
    ssize_t n;
    while ((n = read(inFd, buf, sizeof(buf))) > 0) {
        writeAllFd(outFd, buf, static_cast<size_t>(n));
    }
    close(outFd);
    close(inFd);
    chmod(dstPath, mode);
}

static void mkdirsRecursive(const char* dirPath, mode_t mode = 0700) noexcept {
    char tmp[1024];
    snprintf(tmp, sizeof(tmp), "%s", dirPath);
    size_t len = strlen(tmp);
    if (len == 0) return;
    if (tmp[len - 1] == '/') tmp[len - 1] = '\0';
    for (char* p = tmp + 1; *p; ++p) {
        if (*p == '/') {
            *p = '\0';
            mkdir(tmp, mode);
            *p = '/';
        }
    }
    mkdir(tmp, mode);
}

static void mkdirsForFile(const char* filePath, mode_t mode = 0700) noexcept {
    const char* lastSlash = strrchr(filePath, '/');
    if (!lastSlash || lastSlash == filePath) return;
    std::string parent(filePath, static_cast<size_t>(lastSlash - filePath));
    mkdirsRecursive(parent.c_str(), mode);
}

static void removeRecursiveNative(const char* path) noexcept {
    struct stat st{};
    if (lstat(path, &st) != 0) return;
    if (S_ISDIR(st.st_mode) && !S_ISLNK(st.st_mode)) {
        DIR* d = opendir(path);
        if (d) {
            struct dirent* de;
            while ((de = readdir(d)) != nullptr) {
                if (strcmp(de->d_name, ".") == 0 || strcmp(de->d_name, "..") == 0) continue;
                std::string child = std::string(path) + "/" + de->d_name;
                removeRecursiveNative(child.c_str());
            }
            closedir(d);
        }
        rmdir(path);
    } else {
        if (!S_ISLNK(st.st_mode)) {
            chmod(path, 0700);
        }
        unlink(path);
    }
}

static inline uint16_t readLe16(const uint8_t* p) noexcept {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

static inline uint32_t readLe32(const uint8_t* p) noexcept {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

static bool extractBootstrapInCpp26(const uint8_t* zipData, size_t zipSize) noexcept {
    if (!zipData || zipSize < 22) return false;

    size_t minOff = (zipSize > 65557) ? (zipSize - 65557) : 0;
    size_t eocdOff = zipSize;
    for (size_t pos = zipSize - 22; pos >= minOff; --pos) {
        if (readLe32(zipData + pos) == 0x06054b50u) {
            eocdOff = pos;
            break;
        }
        if (pos == 0) break;
    }
    if (eocdOff == zipSize) return false;

    uint16_t totalEntries = readLe16(zipData + eocdOff + 10);
    uint32_t cdSize       = readLe32(zipData + eocdOff + 12);
    uint32_t cdOffset     = readLe32(zipData + eocdOff + 16);
    if (static_cast<size_t>(cdOffset) + cdSize > zipSize) return false;

    removeRecursiveNative(STAGING_PATH);
    mkdirsRecursive(STAGING_PATH, 0700);

    std::vector<uint8_t> outBuf;
    outBuf.reserve(512 * 1024);
    std::vector<std::pair<std::string, std::string>> symlinks;
    symlinks.reserve(1024);

    size_t ptr = cdOffset;
    for (uint16_t i = 0; i < totalEntries && ptr + 46 <= zipSize; ++i) {
        if (readLe32(zipData + ptr) != 0x02014b50u) break;

        uint16_t method    = readLe16(zipData + ptr + 10);
        uint32_t compSize  = readLe32(zipData + ptr + 20);
        uint32_t uncompSz  = readLe32(zipData + ptr + 24);
        uint16_t nameLen   = readLe16(zipData + ptr + 28);
        uint16_t extraLen  = readLe16(zipData + ptr + 30);
        uint16_t commLen   = readLe16(zipData + ptr + 32);
        uint32_t extAttr   = readLe32(zipData + ptr + 38);
        uint32_t lfhOffset = readLe32(zipData + ptr + 42);

        if (ptr + 46 + nameLen > zipSize) break;
        std::string entryName(reinterpret_cast<const char*>(zipData + ptr + 46), nameLen);
        ptr += 46 + nameLen + extraLen + commLen;

        // Reject Zip Slip / path traversal entries
        auto isSafeRelPath = [](const std::string& p) noexcept -> bool {
            if (p.empty() || p[0] == '/' || p.find('\0') != std::string::npos) return false;
            size_t pos = 0;
            while (pos < p.size()) {
                size_t slash = p.find('/', pos);
                size_t lenSeg = (slash == std::string::npos) ? (p.size() - pos) : (slash - pos);
                if (lenSeg == 2 && p[pos] == '.' && p[pos + 1] == '.') return false;
                if (slash == std::string::npos) break;
                pos = slash + 1;
            }
            return true;
        };
        if (!isSafeRelPath(entryName)) continue;

        if (uncompSz > 256u * 1024u * 1024u) continue;
        if (lfhOffset + 30 > zipSize || readLe32(zipData + lfhOffset) != 0x04034b50u) continue;
        uint16_t lfhNameLen  = readLe16(zipData + lfhOffset + 26);
        uint16_t lfhExtraLen = readLe16(zipData + lfhOffset + 28);
        size_t dataOffset = static_cast<size_t>(lfhOffset) + 30 + lfhNameLen + lfhExtraLen;
        if (dataOffset + compSize > zipSize) continue;

        if (!entryName.empty() && entryName.back() == '/') {
            std::string dirPath = std::string(STAGING_PATH) + "/" + entryName;
            mkdirsRecursive(dirPath.c_str(), 0700);
            continue;
        }

        outBuf.resize(uncompSz);
        if (uncompSz > 0) {
            if (method == 0 && compSize == uncompSz) {
                memcpy(outBuf.data(), zipData + dataOffset, uncompSz);
            } else if (method == Z_DEFLATED) {
                z_stream strm{};
                strm.next_in = const_cast<Bytef*>(reinterpret_cast<const Bytef*>(zipData + dataOffset));
                strm.avail_in = compSize;
                strm.next_out = reinterpret_cast<Bytef*>(outBuf.data());
                strm.avail_out = uncompSz;
                if (inflateInit2(&strm, -MAX_WBITS) != Z_OK) continue;
                int ret = inflate(&strm, Z_FINISH);
                inflateEnd(&strm);
                if (ret != Z_STREAM_END) continue;
            } else {
                continue;
            }
            patchBufferTokensInPlace(outBuf.data(), outBuf.size());
        }

        if (entryName == "SYMLINKS.txt") {
            std::string text(reinterpret_cast<const char*>(outBuf.data()), outBuf.size());
            size_t lineStart = 0;
            while (lineStart < text.size()) {
                size_t nl = text.find('\n', lineStart);
                if (nl == std::string::npos) nl = text.size();
                std::string line = text.substr(lineStart, nl - lineStart);
                if (!line.empty() && line.back() == '\r') line.pop_back();
                size_t arrow = line.find("\xE2\x86\x90");
                if (arrow != std::string::npos && arrow > 0) {
                    std::string oldTarget = line.substr(0, arrow);
                    std::string relLink   = line.substr(arrow + 3);
                    if (isSafeRelPath(relLink)) {
                        std::string fullLink  = std::string(STAGING_PATH) + "/" + relLink;
                        symlinks.emplace_back(std::move(oldTarget), std::move(fullLink));
                    }
                }
                lineStart = nl + 1;
            }
        } else {
            std::string dstFile = std::string(STAGING_PATH) + "/" + entryName;
            mkdirsForFile(dstFile.c_str(), 0700);
            uint16_t zipUnixMode = static_cast<uint16_t>((extAttr >> 16) & 0xFFFFu);
            bool isElf = (outBuf.size() >= 4 &&
                          outBuf[0] == 0x7F && outBuf[1] == 'E' && outBuf[2] == 'L' && outBuf[3] == 'F');
            bool isShebang = (outBuf.size() >= 2 && outBuf[0] == '#' && outBuf[1] == '!');
            bool isExec = isElf || isShebang ||
                          ((zipUnixMode & 0111u) != 0) ||
                          (entryName.rfind("bin/", 0) == 0) ||
                          (entryName.rfind("libexec", 0) == 0) ||
                          (entryName.rfind("lib/apt/apt-helper", 0) == 0) ||
                          (entryName.rfind("lib/apt/methods", 0) == 0) ||
                          (entryName.rfind("etc/termux/bootstrap/", 0) == 0) ||
                          (entryName.rfind("var/lib/dpkg/info/", 0) == 0);
            mode_t finalMode = isExec ? 0700 : 0600;
            int fd = open(dstFile.c_str(), O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0700);
            if (fd >= 0) {
                if (!outBuf.empty()) writeAllFd(fd, outBuf.data(), outBuf.size());
                close(fd);
                chmod(dstFile.c_str(), finalMode);
            }
        }
    }

    for (const auto& pair : symlinks) {
        mkdirsForFile(pair.second.c_str(), 0700);
        unlink(pair.second.c_str());
        symlink(pair.first.c_str(), pair.second.c_str());
    }

    // Recompute MD5 hashes for Conffiles in STAGING_PATH/var/lib/dpkg/status after in-place patching
    {
        auto computeFileMd5Hex = [](const std::string& fpath) noexcept -> std::string {
            int fd = open(fpath.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
            if (fd < 0) return {};
            struct stat st{};
            if (fstat(fd, &st) != 0 || !S_ISREG(st.st_mode)) { close(fd); return {}; }

            static constexpr uint32_t kS[64] = {
                7,12,17,22,7,12,17,22,7,12,17,22,7,12,17,22,
                5, 9,14,20,5, 9,14,20,5, 9,14,20,5, 9,14,20,
                4,11,16,23,4,11,16,23,4,11,16,23,4,11,16,23,
                6,10,15,21,6,10,15,21,6,10,15,21,6,10,15,21
            };
            static constexpr uint32_t kK[64] = {
                0xd76aa478u,0xe8c7b756u,0x242070dbu,0xc1bdceeeu,0xf57c0fafu,0x4787c62au,0xa8304613u,0xfd469501u,
                0x698098d8u,0x8b44f7afu,0xffff5bb1u,0x895cd7beu,0x6b901122u,0xfd987193u,0xa679438eu,0x49b40821u,
                0xf61e2562u,0xc040b340u,0x265e5a51u,0xe9b6c7aau,0xd62f105du,0x02441453u,0xd8a1e681u,0xe7d3fbc8u,
                0x21e1cde6u,0xc33707d6u,0xf4d50d87u,0x455a14edu,0xa9e3e905u,0xfcefa3f8u,0x676f02d9u,0x8d2a4c8au,
                0xfffa3942u,0x8771f681u,0x6d9d6122u,0xfde5380cu,0xa4beea44u,0x4bdecfa9u,0xf6bb4b60u,0xbebfbc70u,
                0x289b7ec6u,0xeaa127fau,0xd4ef3085u,0x04881d05u,0xd9d4d039u,0xe6db99e5u,0x1fa27cf8u,0xc4ac5665u,
                0xf4292244u,0x432aff97u,0xab9423a7u,0xfc93a039u,0x655b59c3u,0x8f0ccc92u,0xffeff47du,0x85845dd1u,
                0x6fa87e4fu,0xfe2ce6e0u,0xa3014314u,0x4e0811a1u,0xf7537e82u,0xbd3af235u,0x2ad7d2bbu,0xeb86d391u
            };
            uint32_t a0 = 0x67452301u, b0 = 0xefcdab89u, c0 = 0x98badcfeu, d0 = 0x10325476u;
            uint64_t totalBits = 0;
            uint8_t block[64];
            size_t blockLen = 0;

            auto processBlock = [&](const uint8_t* blk) noexcept {
                uint32_t M[16];
                for (int j = 0; j < 16; ++j) M[j] = readLe32(blk + j * 4);
                uint32_t A = a0, B = b0, C = c0, D = d0;
                for (int j = 0; j < 64; ++j) {
                    uint32_t F = 0, g = 0;
                    if (j < 16)      { F = (B & C) | ((~B) & D); g = static_cast<uint32_t>(j); }
                    else if (j < 32) { F = (D & B) | ((~D) & C); g = static_cast<uint32_t>((5 * j + 1) & 15); }
                    else if (j < 48) { F = B ^ C ^ D;            g = static_cast<uint32_t>((3 * j + 5) & 15); }
                    else             { F = C ^ (B | (~D));       g = static_cast<uint32_t>((7 * j) & 15); }
                    F = F + A + kK[j] + M[g];
                    A = D;
                    D = C;
                    C = B;
                    B = B + ((F << kS[j]) | (F >> (32u - kS[j])));
                }
                a0 += A; b0 += B; c0 += C; d0 += D;
            };

            uint8_t ioBuf[16384];
            for (;;) {
                ssize_t n = read(fd, ioBuf, sizeof(ioBuf));
                if (n < 0) { if (errno == EINTR) continue; close(fd); return {}; }
                if (n == 0) break;
                totalBits += static_cast<uint64_t>(n) * 8u;
                size_t off = 0;
                while (off < static_cast<size_t>(n)) {
                    size_t take = std::min(64u - blockLen, static_cast<size_t>(n) - off);
                    memcpy(block + blockLen, ioBuf + off, take);
                    blockLen += take;
                    off += take;
                    if (blockLen == 64) {
                        processBlock(block);
                        blockLen = 0;
                    }
                }
            }
            close(fd);

            block[blockLen++] = 0x80u;
            if (blockLen > 56) {
                memset(block + blockLen, 0, 64 - blockLen);
                processBlock(block);
                blockLen = 0;
            }
            memset(block + blockLen, 0, 56 - blockLen);
            for (int j = 0; j < 8; ++j) block[56 + j] = static_cast<uint8_t>((totalBits >> (j * 8)) & 0xFFu);
            processBlock(block);

            uint32_t digest[4] = {a0, b0, c0, d0};
            static constexpr char kHex[] = "0123456789abcdef";
            std::string hex;
            hex.reserve(32);
            for (int w = 0; w < 4; ++w) {
                for (int b = 0; b < 4; ++b) {
                    uint8_t v = static_cast<uint8_t>((digest[w] >> (b * 8)) & 0xFFu);
                    hex.push_back(kHex[v >> 4]);
                    hex.push_back(kHex[v & 0x0Fu]);
                }
            }
            return hex;
        };

        std::string statusFile = std::string(STAGING_PATH) + "/var/lib/dpkg/status";
        int sfd = open(statusFile.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
        if (sfd >= 0) {
            std::string content;
            char rbuf[16384];
            ssize_t rn;
            while ((rn = read(sfd, rbuf, sizeof(rbuf))) > 0) {
                content.append(rbuf, static_cast<size_t>(rn));
            }
            close(sfd);

            const std::string usrPref = std::string(PREFIX_PATH) + "/";
            std::string out;
            out.reserve(content.size() + 256);
            bool inConffiles = false;
            bool changed = false;
            size_t pos = 0;
            while (pos < content.size()) {
                size_t nl = content.find('\n', pos);
                bool hasNl = (nl != std::string::npos);
                std::string line = content.substr(pos, hasNl ? (nl - pos) : (content.size() - pos));
                pos = hasNl ? (nl + 1) : content.size();

                if (line.rfind("Conffiles:", 0) == 0) {
                    inConffiles = true;
                } else if (inConffiles) {
                    if (!line.empty() && (line[0] == ' ' || line[0] == '	')) {
                        size_t p1 = line.find_first_not_of(" 	");
                        size_t sp1 = (p1 != std::string::npos) ? line.find_first_of(" 	", p1) : std::string::npos;
                        if (p1 != std::string::npos && sp1 != std::string::npos) {
                            std::string cfAbs = line.substr(p1, sp1 - p1);
                            size_t p2 = line.find_first_not_of(" 	", sp1);
                            size_t sp2 = (p2 != std::string::npos) ? line.find_first_of(" 	", p2) : std::string::npos;
                            if (p2 != std::string::npos && cfAbs.rfind(usrPref, 0) == 0) {
                                std::string oldMd5 = (sp2 == std::string::npos) ? line.substr(p2) : line.substr(p2, sp2 - p2);
                                std::string suffix = (sp2 == std::string::npos) ? std::string() : line.substr(sp2);
                                std::string diskPath = std::string(STAGING_PATH) + "/" + cfAbs.substr(usrPref.size());
                                std::string realMd5 = computeFileMd5Hex(diskPath);
                                if (realMd5.size() == 32 && realMd5 != oldMd5) {
                                    line = " " + cfAbs + " " + realMd5 + suffix;
                                    changed = true;
                                }
                            }
                        }
                    } else {
                        inConffiles = false;
                    }
                }
                out += line;
                if (hasNl) out.push_back('\n');
            }
            if (changed) {
                int wfd = open(statusFile.c_str(), O_WRONLY | O_TRUNC | O_CLOEXEC | O_NOFOLLOW, 0600);
                if (wfd >= 0) {
                    writeAllFd(wfd, out.data(), out.size());
                    close(wfd);
                }
            }
        }
    }

    removeRecursiveNative(PREFIX_PATH);
    if (rename(STAGING_PATH, PREFIX_PATH) != 0) {
        return false;
    }
    return true;
}

static const char* resolveExecutable(const char* const* candidates, size_t count) noexcept {
    for (size_t i = 0; i < count; ++i) {
        if (access(candidates[i], R_OK) == 0) return candidates[i];
    }
    return candidates[count - 1];
}

// ============================================================================
// Android 17 (targetSdk 37) Environment & Unified Preload Initializer
// ============================================================================
static void ensureExecutablePermissionsInDir(const char* dirPath) noexcept {
    DIR* d = opendir(dirPath);
    if (!d) return;
    struct dirent* de;
    while ((de = readdir(d)) != nullptr) {
        if (strcmp(de->d_name, ".") == 0 || strcmp(de->d_name, "..") == 0) continue;
        std::string full = std::string(dirPath) + "/" + de->d_name;
        struct stat st{};
        if (lstat(full.c_str(), &st) == 0) {
            if (S_ISDIR(st.st_mode) && !S_ISLNK(st.st_mode)) {
                chmod(full.c_str(), 0700);
                ensureExecutablePermissionsInDir(full.c_str());
            } else if (S_ISREG(st.st_mode)) {
                chmod(full.c_str(), 0700);
            }
        }
    }
    closedir(d);
}

static void installUnifiedRedirectLibrary(const char* nativeLibDir) noexcept {
    std::string dstSo = std::string(LIB_PATH) + "/libmtermux-redirect.so";
    if (nativeLibDir && nativeLibDir[0] != '\0') {
        std::string srcSo = std::string(nativeLibDir) + "/libmtermux-redirect.so";
        if (access(srcSo.c_str(), R_OK) == 0) {
            copyFileBinary(srcSo.c_str(), dstSo.c_str(), 0700);
        }
    }
    if (access(dstSo.c_str(), R_OK) == 0) {
        chmod(dstSo.c_str(), 0700);
        static const char* const execAliases[] = {
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-ld-preload.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-direct-ld-preload.so",
            "/data/data/com.mtermux/file/usr/lib/libtermux-exec-nosandbox-ld-preload.so"
        };
        for (const char* aliasPath : execAliases) {
            unlink(aliasPath);
            symlink("libmtermux-redirect.so", aliasPath);
        }
    }
}


static void wrapBinaryForDirectExec(const char* binName, const std::string& execProxyPath) noexcept {
    std::string binPath = std::string(BIN_PATH) + "/" + binName;
    std::string realDir = std::string(BIN_PATH) + "/.mtermux-real";
    std::string realPath = realDir + "/" + binName;

    struct stat st{};
    if (lstat(binPath.c_str(), &st) != 0) return;

    if (S_ISLNK(st.st_mode)) {
        char linkBuf[PATH_MAX] = {0};
        ssize_t n = readlink(binPath.c_str(), linkBuf, sizeof(linkBuf) - 1);
        if (n > 0) {
            linkBuf[n] = '\0';
            if (strstr(linkBuf, "libmtermux-exec.so") != nullptr) {
                if (strcmp(linkBuf, execProxyPath.c_str()) != 0) {
                    unlink(binPath.c_str());
                    symlink(execProxyPath.c_str(), binPath.c_str());
                }
                return; // Already wrapped (and symlink updated to current nativeLibraryDir if needed)!
            }
            std::string targetStr(linkBuf);
            std::string baseTarget = targetStr;
            size_t slashPos = baseTarget.rfind('/');
            if (slashPos != std::string::npos) baseTarget = baseTarget.substr(slashPos + 1);
            std::string realSibling = realDir + "/" + baseTarget;
            char resolved[PATH_MAX] = {0};
            if (access(realSibling.c_str(), R_OK) == 0) {
                unlink(realPath.c_str());
                symlink(realSibling.c_str(), realPath.c_str());
            } else if (realpath(binPath.c_str(), resolved) != nullptr &&
                       strstr(resolved, "libmtermux-exec.so") == nullptr) {
                unlink(realPath.c_str());
                symlink(resolved, realPath.c_str());
            } else {
                if (targetStr[0] != '/') {
                    targetStr = std::string(BIN_PATH) + "/" + targetStr;
                }
                unlink(realPath.c_str());
                symlink(targetStr.c_str(), realPath.c_str());
            }
            unlink(binPath.c_str());
            symlink(execProxyPath.c_str(), binPath.c_str());
        }
        return;
    }

    if (S_ISREG(st.st_mode)) {
        if (rename(binPath.c_str(), realPath.c_str()) == 0) {
            chmod(realPath.c_str(), 0700);
            symlink(execProxyPath.c_str(), binPath.c_str());
        }
    }
}

static void unwrapBinaryFromDirectExec(const char* binName) noexcept {
    std::string binPath = std::string(BIN_PATH) + "/" + binName;
    std::string realPath = std::string(BIN_PATH) + "/.mtermux-real/" + binName;
    struct stat st{};
    if (lstat(binPath.c_str(), &st) != 0 || !S_ISLNK(st.st_mode)) return;
    char linkBuf[PATH_MAX] = {0};
    ssize_t n = readlink(binPath.c_str(), linkBuf, sizeof(linkBuf) - 1);
    if (n <= 0) return;
    linkBuf[n] = '\0';
    if (strstr(linkBuf, "libmtermux-exec.so") == nullptr) return;

    struct stat rst{};
    if (lstat(realPath.c_str(), &rst) != 0) return;
    if (S_ISLNK(rst.st_mode)) {
        char rBuf[PATH_MAX] = {0};
        ssize_t rn = readlink(realPath.c_str(), rBuf, sizeof(rBuf) - 1);
        if (rn > 0) {
            rBuf[rn] = '\0';
            unlink(binPath.c_str());
            symlink(rBuf, binPath.c_str());
            unlink(realPath.c_str());
        }
    } else if (S_ISREG(rst.st_mode)) {
        unlink(binPath.c_str());
        if (rename(realPath.c_str(), binPath.c_str()) == 0) {
            chmod(binPath.c_str(), 0700);
        }
    }
}

static void wrapCommonDirectExecBinaries(const char* nativeLibDir) noexcept {
    if (nativeLibDir && nativeLibDir[0]) {
        mkdirsRecursive("/data/data/com.mtermux/file/usr/etc", 0700);
        const char* libDirMarker = "/data/data/com.mtermux/file/usr/etc/.mtermux_native_lib_dir";
        int lfd = open(libDirMarker, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644);
        if (lfd >= 0) {
            writeAllFd(lfd, nativeLibDir, strlen(nativeLibDir));
            close(lfd);
        }
    }
    static const char* const kUnwrapBins[] = {
        "bash", "sh", "zsh", "dash",
        "less", "curl", "tar", "bsdtar",
        "unzip", "gzip", "xz", "sed", "awk", "grep", "find",
        "env", "nano", "vim"
    };
    for (const char* name : kUnwrapBins) {
        unwrapBinaryFromDirectExec(name);
    }

    if (!nativeLibDir || !nativeLibDir[0]) return;
    std::string execProxyPath = std::string(nativeLibDir) + "/libmtermux-exec.so";
    if (access(execProxyPath.c_str(), X_OK) != 0) return;

    std::string realDir = std::string(BIN_PATH) + "/.mtermux-real";
    mkdirsRecursive(realDir.c_str(), 0700);

    static const char* const kDirectExecBins[] = {
        "git", "ssh", "scp", "sftp", "ssh-keygen", "gpg", "gpgv"
    };
    for (const char* name : kDirectExecBins) {
        wrapBinaryForDirectExec(name, execProxyPath);
    }
}

static void installBuiltInSudoWrapper(const char* nativeLibDir) noexcept {
    const char* sudoPath = "/data/data/com.mtermux/file/usr/bin/sudo";
    const char* sudoScript = R"SH(#!/data/data/com.mtermux/file/usr/bin/sh
for s in /data/adb/ksu/bin/su /data/adb/ap/bin/su /debug_ramdisk/su /sbin/su /system/bin/su /system/xbin/su; do
  if [ -x "$s" ]; then SU_BIN="$s"; break; fi
done
if [ -z "$SU_BIN" ]; then echo 'No su binary found on device' >&2; exit 1; fi
MM_FLAG=""
case "$SU_BIN" in /data/adb/ksu/*|/data/adb/ap/*|/debug_ramdisk/*|/sbin/*) MM_FLAG="--mount-master" ;; esac
unset LD_PRELOAD
sq() { printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\\\''/g")"; }
ENV_PREFIX='unset LD_PRELOAD; export PATH=/data/data/com.mtermux/file/usr/bin:/data/data/com.mtermux/file/usr/bin/applets:/sbin:/system/bin:/system/xbin; export LD_LIBRARY_PATH=/data/data/com.mtermux/file/usr/lib; export PREFIX=/data/data/com.mtermux/file/usr; export HOME=/data/data/com.mtermux/file/home; export TMPDIR=/data/data/com.mtermux/file/usr/tmp'
if [ $# -eq 0 ] || [ "$1" = "-s" ] || [ "$1" = "-i" ]; then
  INNER="$ENV_PREFIX; exec /data/data/com.mtermux/file/usr/bin/bash -l"
else
  CMD="exec"
  for arg in "$@"; do
    CMD="$CMD $(sq "$arg")"
  done
  INNER="$ENV_PREFIX; $CMD"
fi
INNER_SQ=$(sq "$INNER")
exec "$SU_BIN" $MM_FLAG -c "if [ \"\$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"\$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; fi; fi; exec /system/bin/sh -c $INNER_SQ"
)SH";
    int fd = open(sudoPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0700);
    if (fd >= 0) {
        writeAllFd(fd, sudoScript, strlen(sudoScript));
        close(fd);
        chmod(sudoPath, 0700);
    }

    const char* suWrapperPath = "/data/data/com.mtermux/file/usr/bin/su";
    const char* suScript = R"SH(#!/data/data/com.mtermux/file/usr/bin/sh
for s in /data/adb/ksu/bin/su /data/adb/ap/bin/su /debug_ramdisk/su /sbin/su /system/bin/su /system/xbin/su; do
  if [ -x "$s" ]; then SU_BIN="$s"; break; fi
done
if [ -z "$SU_BIN" ]; then echo 'No su program found on this device.' >&2; exit 1; fi
MM_FLAG=""
case " $* " in *' --mount-master '*|*' -mm '*) ;; *) case "$SU_BIN" in /data/adb/ksu/*|/data/adb/ap/*|/debug_ramdisk/*|/sbin/*) MM_FLAG="--mount-master" ;; esac ;; esac
unset LD_PRELOAD
sq() { printf "'%s'" "$(printf '%s' "$1" | sed "s/'/'\\\\''/g")"; }
if [ $# -eq 0 ]; then
  exec "$SU_BIN" $MM_FLAG -c 'if [ "$(readlink /proc/1/ns/mnt 2>/dev/null)" != "$(readlink /proc/self/ns/mnt 2>/dev/null)" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh; fi; fi; exec /system/bin/sh'
elif [ "$1" = "-c" ] && [ $# -ge 2 ]; then
  shift
  INNER_SQ=$(sq "$*")
  exec "$SU_BIN" $MM_FLAG -c "if [ \"\$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"\$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh -c $INNER_SQ; fi; fi; exec /system/bin/sh -c $INNER_SQ"
fi
exec "$SU_BIN" $MM_FLAG "$@"
)SH";
    int sfd = open(suWrapperPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0700);
    if (sfd >= 0) {
        writeAllFd(sfd, suScript, strlen(suScript));
        close(sfd);
        chmod(suWrapperPath, 0700);
    }

    // Built-in Android Intent & OSC-52/OSC-777 Terminal Integration Tools
    // (100% compatible with Go's gh cli, Python webbrowser, Node open, CMake, etc. - bypasses fork/exec EACCES!)
    const char* openUrlPath = "/data/data/com.mtermux/file/usr/bin/termux-open-url";
    const char* openUrlScript = R"SH(#!/data/data/com.mtermux/file/usr/bin/sh
if [ $# -eq 0 ]; then
  echo "Usage: termux-open-url <url>" >&2
  exit 1
fi
URL="$1"
if [ -w /dev/tty ]; then
  printf '\033]777;open;%s\007' "$URL" > /dev/tty 2>/dev/null || true
else
  printf '\033]777;open;%s\007' "$URL" 2>/dev/null || true
fi
/system/bin/am start --user 0 -a android.intent.action.VIEW -d "$URL" >/dev/null 2>&1 || \
/system/bin/cmd activity start -a android.intent.action.VIEW -d "$URL" >/dev/null 2>&1 || true
exit 0
)SH";
    std::string nativeOpenBin = (nativeLibDir && nativeLibDir[0])
        ? (std::string(nativeLibDir) + "/libmtermux-open.so") : std::string();
    bool hasNativeOpen = (!nativeOpenBin.empty() && access(nativeOpenBin.c_str(), X_OK) == 0);

    static const char* const openAliases[] = {
        "/data/data/com.mtermux/file/usr/bin/termux-open-url",
        "/data/data/com.mtermux/file/usr/bin/xdg-open",
        "/data/data/com.mtermux/file/usr/bin/termux-open",
        "/data/data/com.mtermux/file/usr/bin/sensible-browser",
        "/data/data/com.mtermux/file/usr/bin/www-browser",
        "/data/data/com.mtermux/file/usr/bin/x-www-browser"
    };
    (void)openUrlPath;
    for (const char* p : openAliases) {
        unlink(p);
        if (hasNativeOpen) {
            symlink(nativeOpenBin.c_str(), p);
        } else {
            int fd = open(p, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0755);
            if (fd >= 0) {
                writeAllFd(fd, openUrlScript, strlen(openUrlScript));
                close(fd);
                chmod(p, 0755);
            }
        }
    }

    const char* clipSetPath = "/data/data/com.mtermux/file/usr/bin/termux-clipboard-set";
    const char* clipSetScript = R"SH(#!/data/data/com.mtermux/file/usr/bin/sh
for arg in "$@"; do
  case "$arg" in
    -version|--version|-v)
      echo "xclip version 0.13"
      exit 0
      ;;
    -o|-out)
      exit 0
      ;;
  esac
done
if [ $# -gt 0 ] && [ "${1#-}" = "$1" ] && [ ! -f "$1" ]; then
  DATA=$(printf "%s" "$*")
else
  DATA=$(cat)
fi
if [ -n "$DATA" ]; then
  B64=$(printf "%s" "$DATA" | base64 | tr -d '\n')
  if [ -w /dev/tty ]; then
    printf '\033]52;c;%s\007' "$B64" > /dev/tty 2>/dev/null || printf '\033]52;c;%s\007' "$B64"
  else
    printf '\033]52;c;%s\007' "$B64"
  fi
fi
exit 0
)SH";
    static const char* const clipAliases[] = {
        "/data/data/com.mtermux/file/usr/bin/termux-clipboard-set",
        "/data/data/com.mtermux/file/usr/bin/xclip",
        "/data/data/com.mtermux/file/usr/bin/xsel",
        "/data/data/com.mtermux/file/usr/bin/wl-copy",
        "/data/data/com.mtermux/file/usr/bin/pbcopy"
    };
    std::string nativeClipBin = (nativeLibDir && nativeLibDir[0])
        ? (std::string(nativeLibDir) + "/libmtermux-clip.so") : std::string();
    bool hasNativeClip = (!nativeClipBin.empty() && access(nativeClipBin.c_str(), X_OK) == 0);

    (void)clipSetPath;
    for (const char* p : clipAliases) {
        unlink(p);
        if (hasNativeClip) {
            symlink(nativeClipBin.c_str(), p);
        } else {
            int fd = open(p, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0755);
            if (fd >= 0) {
                writeAllFd(fd, clipSetScript, strlen(clipSetScript));
                close(fd);
                chmod(p, 0755);
            }
        }
    }

    const char* reloadPath = "/data/data/com.mtermux/file/usr/bin/termux-reload-settings";
    const char* reloadScript = "#!/data/data/com.mtermux/file/usr/bin/sh\nexit 0\n";
    unlink(reloadPath);
    int rfd = open(reloadPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0755);
    if (rfd >= 0) {
        writeAllFd(rfd, reloadScript, strlen(reloadScript));
        close(rfd);
        chmod(reloadPath, 0755);
    }
}

static void runSecondStageBootstrapSilently(const char* preloadPath, bool forceRun) noexcept {
    if (!forceRun && access(SECOND_STAGE_MARKER, F_OK) == 0) return;
    const char* bashBin = "/data/data/com.mtermux/file/usr/bin/bash";
    if (access(bashBin, R_OK) != 0) return;

    pid_t pid = fork();
    if (pid == 0) {
        int devNull = open("/dev/null", O_RDWR);
        if (devNull >= 0) {
            dup2(devNull, 0);
            dup2(devNull, 1);
            dup2(devNull, 2);
            if (devNull > 2) close(devNull);
        }
        setenv("PREFIX", PREFIX_PATH, 1);
        setenv("HOME", HOME_PATH, 1);
        setenv("TMPDIR", TMP_PATH, 1);
        setenv("PATH", "/data/data/com.mtermux/file/usr/bin:/data/data/com.mtermux/file/usr/bin/applets:/system/bin", 1);
        setenv("LD_LIBRARY_PATH", LIB_PATH, 1);
        if (preloadPath && access(preloadPath, R_OK) == 0) {
            setenv("LD_PRELOAD", preloadPath, 1);
        }
        setenv("ANDROID__BUILD_VERSION_SDK", "37", 1);
        if (chdir(HOME_PATH) != 0) (void)chdir("/");
        execl(bashBin, "-bash", "-l", "-c", "true", nullptr);
        execl("/system/bin/linker64", "linker64", bashBin, "-l", "-c", "true", nullptr);
        _exit(0);
    } else if (pid > 0) {
        int status = 0;
        while (waitpid(pid, &status, 0) < 0 && errno == EINTR) {}
        mkdirsForFile(SECOND_STAGE_MARKER, 0700);
        int mfd = open(SECOND_STAGE_MARKER, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600);
        if (mfd >= 0) close(mfd);
    }
}

static pthread_mutex_t gInitOnceMutex = PTHREAD_MUTEX_INITIALIZER;
static bool gEnvInitialized = false;

static void initializeEnvironmentAndAutoUpdater(const char* nativeLibDir, bool justExtracted) noexcept {
    pthread_mutex_lock(&gInitOnceMutex);
    if (gEnvInitialized && !justExtracted) {
        pthread_mutex_unlock(&gInitOnceMutex);
        return;
    }

    mkdirsRecursive(APP_ROOT_PATH, 0700);
    mkdirsRecursive(FILES_REAL_PATH, 0700);
    mkdirsRecursive(FILES_LINK_PATH, 0700);
    mkdirsRecursive(HOME_PATH, 0700);
    mkdirsRecursive(TMP_PATH, 0700);
    mkdirsRecursive(APT_ARCHIVES_PARTIAL, 0700);
    mkdirsRecursive("/data/data/com.mtermux/cache/apt/archives/partial", 0700);
    mkdirsRecursive("/data/data/com.mtermux/file/usr/var/lib/proot-distro/installed-rootfs", 0700);

    unlink("/data/data/com.mtermux/files/usr");
    symlink(PREFIX_PATH, "/data/data/com.mtermux/files/usr");
    unlink("/data/data/com.mtermux/files/home");
    symlink(HOME_PATH, "/data/data/com.mtermux/files/home");

    // Pre-select default Termux mirror group if not yet chosen so `pkg` never warns or pings 70 mirrors
    const char* chosenMirrorsPath = "/data/data/com.mtermux/file/usr/etc/termux/chosen_mirrors";
    const char* defaultMirrorsDir = "/data/data/com.mtermux/file/usr/etc/termux/mirrors/default";
    struct stat cmSt{};
    if (lstat(chosenMirrorsPath, &cmSt) != 0 && access(defaultMirrorsDir, F_OK) == 0) {
        unlink(chosenMirrorsPath);
        symlink(defaultMirrorsDir, chosenMirrorsPath);
    }

    ensureExecutablePermissionsInDir(BIN_PATH);
    ensureExecutablePermissionsInDir("/data/data/com.mtermux/file/usr/libexec");
    ensureExecutablePermissionsInDir("/data/data/com.mtermux/file/usr/lib/apt");

    installUnifiedRedirectLibrary(nativeLibDir);
    installBuiltInSudoWrapper(nativeLibDir);
    wrapCommonDirectExecBinaries(nativeLibDir);
    std::string dstSo = std::string(LIB_PATH) + "/libmtermux-redirect.so";

    ensureExecutablePermissionsInDir("/data/data/com.mtermux/file/usr/var/lib/dpkg/info");
    mkdirsRecursive("/data/data/com.mtermux/file/usr/var/log/apt", 0700);
    mkdirsRecursive("/data/data/com.mtermux/file/usr/etc/apt/apt.conf.d", 0700);
    unlink("/data/data/com.mtermux/file/usr/etc/apt/apt.conf.d/00mtermux");
    const char* aptConfPath = "/data/data/com.mtermux/file/usr/etc/apt/apt.conf.d/00mtermux";
    const char* aptConfText =
        "Dir \"/\";\n"
        "Dir::State \"/data/data/com.mtermux/file/usr/var/lib/apt\";\n"
        "Dir::State::status \"/data/data/com.mtermux/file/usr/var/lib/dpkg/status\";\n"
        "Dir::Cache \"/data/data/com.mtermux/cach/apt\";\n"
        "Dir::Cache::archives \"/data/data/com.mtermux/cach/apt/archives\";\n"
        "Dir::Log \"/data/data/com.mtermux/file/usr/var/log/apt\";\n"
        "Dir::Etc \"/data/data/com.mtermux/file/usr/etc/apt\";\n"
        "Dir::Bin::dpkg \"/data/data/com.mtermux/file/usr/bin/dpkg\";\n"
        "Dir::Bin::Methods \"/data/data/com.mtermux/file/usr/lib/apt/methods\";\n"
        "Dir::Bin::gpg \"/data/data/com.mtermux/file/usr/bin/gpgv\";\n"
        "Acquire::Sandbox::User \"root\";\n"
        "Dpkg::Options {\n"
        "   \"--force-not-root\";\n"
        "   \"--force-bad-path\";\n"
        "   \"--force-overwrite\";\n"
        "   \"--force-confdef\";\n"
        "   \"--force-confold\";\n"
        "};\n";
    int afd = open(aptConfPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644);
    if (afd >= 0) {
        writeAllFd(afd, aptConfText, strlen(aptConfText));
        close(afd);
    }

    mkdirsRecursive("/data/data/com.mtermux/file/usr/etc/profile.d", 0700);
    const char* profPath = "/data/data/com.mtermux/file/usr/etc/profile.d/99-mtermux-preload.sh";
    const char* profText =
        "if [ -f \"/data/data/com.mtermux/file/usr/lib/libmtermux-redirect.so\" ]; then\n"
        "  export LD_PRELOAD=\"/data/data/com.mtermux/file/usr/lib/libmtermux-redirect.so\"\n"
        "fi\n"
        "export HISTCONTROL=ignoredups:erasedups\n"
        "export HISTSIZE=10000\n"
        "export HISTFILESIZE=20000\n"
        "export PROOT_TMP_DIR=/data/data/com.mtermux/file/usr/tmp\n";
    int pfd = open(profPath, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0644);
    if (pfd >= 0) {
        writeAllFd(pfd, profText, strlen(profText));
        close(pfd);
    }

    runSecondStageBootstrapSilently(dstSo.c_str(), justExtracted);
    installUnifiedRedirectLibrary(nativeLibDir);

    std::string bashrcPath = std::string(HOME_PATH) + "/.bashrc";
    const char* rcText =
        "export TERM=xterm-256color\n"
        "export COLORTERM=truecolor\n"
        "export PREFIX=/data/data/com.mtermux/file/usr\n"
        "export HOME=/data/data/com.mtermux/file/home\n"
        "export TMPDIR=/data/data/com.mtermux/file/usr/tmp\n"
        "export PROOT_TMP_DIR=/data/data/com.mtermux/file/usr/tmp\n"
        "export PATH=\"$PREFIX/bin:$PREFIX/bin/applets:/system/bin:/system/xbin\"\n"
        "export LD_LIBRARY_PATH=\"$PREFIX/lib\"\n"
        "if [ -f \"$PREFIX/lib/libmtermux-redirect.so\" ]; then\n"
        "  export LD_PRELOAD=\"$PREFIX/lib/libmtermux-redirect.so\"\n"
        "fi\n"
        "export HISTCONTROL=ignoredups:erasedups\n"
        "export HISTSIZE=10000\n"
        "export HISTFILESIZE=20000\n"
        "shopt -s histappend 2>/dev/null || true\n"
        "PROMPT_COMMAND='history -a'\n"
        "alias ll='ls -lah --color=auto'\n"
        "alias update='pkg update -y && pkg upgrade -y'\n"
        "PS1='\\[\\e[1;38;2;110;148;204m\\]\\w\\[\\e[0m\\] \\[\\e[1;90m\\]›\\[\\e[0m\\] '\n";
    if (justExtracted || access(bashrcPath.c_str(), F_OK) != 0) {
        int fd = open(bashrcPath.c_str(), O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600);
        if (fd >= 0) {
            writeAllFd(fd, rcText, strlen(rcText));
            close(fd);
        }
    }

    unlink("/data/data/com.mtermux/file/usr/etc/motd");
    gEnvInitialized = true;
    pthread_mutex_unlock(&gInitOnceMutex);
}

static bool isWordChar(uint32_t cp) noexcept {
    if (cp <= 0x20) return false;
    if (cp < 0x7F) {
        const char ch = static_cast<char>(cp);
        return isalnum(static_cast<unsigned char>(ch)) ||
               ch == '_' || ch == '-' || ch == '.' || ch == '/' || ch == ':' ||
               ch == '~' || ch == '+' || ch == '@' || ch == '?' || ch == '=' || ch == '&';
    }
    return true;
}

class NeoTerminalEngine {
public:
    mutable pthread_mutex_t mMutex;
    int mRows;
    int mCols;
    int mCellWidthPx = 18;
    int mCellHeightPx = 36;
    int mMaxScrollback;

    std::vector<Row> mPrimaryGrid;
    std::vector<Row> mAltGrid;
    std::vector<Row> mScrollback;
    int mScrollbackHead = 0;
    int mScrollbackCount = 0;

    int mCursorRow = 0;
    int mCursorCol = 0;
    int mCursorShape = gDefaultCursorShape; // 0 = Block, 1 = Underline, 2 = Bar/Beam (DECSCUSR)
    bool mCursorVisible = true;
    bool mPendingWrap = false;

    int mSavedRowPrimary = 0, mSavedColPrimary = 0;
    int mSavedRowAlt = 0, mSavedColAlt = 0;
    uint32_t mSavedFg = DEFAULT_FG, mSavedBg = DEFAULT_BG;
    uint16_t mSavedFlags = 0;

    int mScrollTop = 0;
    int mScrollBottom = 0;

    uint32_t mCurFg = DEFAULT_FG;
    uint32_t mCurBg = DEFAULT_BG;
    uint16_t mCurFlags = 0;

    std::atomic<int> mModes{MODE_AUTOWRAP};
    uint32_t mPalette[256];

    // ColorOS 17 Logical-Row Text Selection & Handle Drag State:
    bool mSelActive = false;
    int mSelX1 = -1, mSelY1 = -1;
    int mSelX2 = -1, mSelY2 = -1;
    int mDragHandle = 0;
    int mPreDeleteCount = 0; // 0 = none, 1 = start handle, 2 = end handle
    float mDragOffsetX = 0.0f;
    float mDragOffsetY = 0.0f;

    enum class State { NORMAL, ESC, CSI, OSC, OSC_ESC, CHARSET };
    State mState = State::NORMAL;
    char mCsiPrefix = 0;
    char mCsiIntermediate = 0;
    std::vector<int> mCsiParams;
    std::vector<bool> mCsiColonSubparam;
    bool mNextParamIsSub = false;
    int mCurParam = -1;
    std::string mOscBuffer;

    uint32_t mUtf8Codepoint = 0;
    int mUtf8BytesNeeded = 0;

    std::string mWindowTitle;
    bool mTitleChanged = false;
    std::string mOsc52Clipboard;
    bool mOsc52Changed = false;

    int mPtyFd = -1;
    int mWakeEventFd = -1;
    int mShellPid = -1;
    bool mIsRoot = false;
    bool mStarted = false;
    std::atomic<bool> mRunning{false};
    std::atomic<bool> mFrameDirty{true};
    std::atomic<int> mExitCode{0};
    pthread_t mReaderThread{};
    bool mThreadStarted = false;

    NeoTerminalEngine(int rows, int cols, int maxScrollback, bool isRoot)
        : mRows(std::max(2, rows)),
          mCols(std::max(4, cols)),
          mMaxScrollback(std::max(100, maxScrollback)),
          mScrollTop(0),
          mScrollBottom(std::max(2, rows) - 1),
          mIsRoot(isRoot) {
        pthread_mutex_init(&mMutex, nullptr);
        initPalette();
        mPrimaryGrid.reserve(static_cast<size_t>(mRows));
        mAltGrid.reserve(static_cast<size_t>(mRows));
        for (int r = 0; r < mRows; ++r) {
            mPrimaryGrid.emplace_back(mCols);
            mAltGrid.emplace_back(mCols);
        }
        mScrollback.reserve(256);
    }

    ~NeoTerminalEngine() {
        stopSession();
        pthread_mutex_destroy(&mMutex);
    }

    void lock() const noexcept { pthread_mutex_lock(&mMutex); }
    void unlock() const noexcept { pthread_mutex_unlock(&mMutex); }

    void initPalette() noexcept {
        static constexpr uint32_t base16[16] = {
            0xFF000000u, 0xFFE06C75u, 0xFF98C379u, 0xFFE5C07Bu,
            0xFF61AFEFu, 0xFFC678DDu, 0xFF56B6C2u, 0xFFABB2BFu,
            0xFF5C6370u, 0xFFFF7A85u, 0xFFB5E890u, 0xFFFFD68Au,
            0xFF82C8FFu, 0xFFDE98F5u, 0xFF70D6E3u, 0xFFFFFFFFu
        };
        for (int i = 0; i < 16; ++i) mPalette[i] = base16[i];
        static constexpr uint8_t cube[6] = {0, 95, 135, 175, 215, 255};
        for (int i = 0; i < 216; ++i) {
            uint32_t r = cube[(i / 36) % 6];
            uint32_t g = cube[(i / 6) % 6];
            uint32_t b = cube[i % 6];
            mPalette[16 + i] = 0xFF000000u | (r << 16) | (g << 8) | b;
        }
        for (int i = 0; i < 24; ++i) {
            uint32_t v = static_cast<uint32_t>(8 + i * 10);
            mPalette[232 + i] = 0xFF000000u | (v << 16) | (v << 8) | v;
        }
    }

    std::vector<Row>& activeGrid() noexcept {
        return (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) ? mAltGrid : mPrimaryGrid;
    }

    void markAllDirtyLocked() noexcept {
        for (auto& r : mPrimaryGrid) r.dirty = true;
        for (auto& r : mAltGrid) r.dirty = true;
        mFrameDirty.store(true, std::memory_order_release);
    }

    void markAllDirty() noexcept {
        lock();
        markAllDirtyLocked();
        unlock();
    }

    const Row& getRowByLogicalY(int logicalY) const noexcept {
        int modes = mModes.load(std::memory_order_relaxed);
        const auto& grid = (modes & MODE_ALT_SCREEN) ? mAltGrid : mPrimaryGrid;
        if ((modes & MODE_ALT_SCREEN) || logicalY >= 0 || mScrollbackCount == 0) {
            int r = std::clamp(logicalY, 0, mRows - 1);
            return grid[static_cast<size_t>(r)];
        }
        int sbLogical = std::clamp(mScrollbackCount + logicalY, 0, mScrollbackCount - 1);
        int sbPhysical = (mScrollbackHead + sbLogical) % mMaxScrollback;
        return mScrollback[static_cast<size_t>(sbPhysical)];
    }

    [[nodiscard]] bool isCurrentlyRootOrSu() const noexcept {
        if (mIsRoot) return true;
        int fd = mPtyFd;
        int shellPid = mShellPid;
        if (fd >= 0 && shellPid > 0) {
            pid_t fgPgrp = tcgetpgrp(fd);
            if (fgPgrp > 0 && fgPgrp != shellPid) {
                // Kernel guarantee: kill(pid, 0) returns -1 with EPERM iff process is alive under UID 0 (root)
                if (kill(fgPgrp, 0) < 0 && errno == EPERM) {
                    return true;
                }
                char pathBuf[64];
                snprintf(pathBuf, sizeof(pathBuf), "/proc/%d", static_cast<int>(fgPgrp));
                struct stat st{};
                if (stat(pathBuf, &st) == 0 && st.st_uid == 0) {
                    return true;
                }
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
        // Also inspect active shell prompt line for root '#' prompt indicator (e.g. "root@... # " or ":/ # ")
        int modes = mModes.load(std::memory_order_relaxed);
        if (!(modes & MODE_ALT_SCREEN)) {
            lock();
            int cr = std::clamp(mCursorRow, 0, mRows - 1);
            int cc = std::clamp(mCursorCol, 0, mCols - 1);
            const Row& row = mPrimaryGrid[static_cast<size_t>(cr)];
            bool rootPrompt = false;
            // Scan first 48 columns up to cursor for prompt ending in "# "
            int limit = std::min(cc, std::min(48, static_cast<int>(row.cells.size()) - 1));
            for (int c = limit; c >= 1; --c) {
                uint32_t cp = row.cells[static_cast<size_t>(c)].codepoint;
                if (cp == '#') {
                    uint32_t prevCp = row.cells[static_cast<size_t>(c - 1)].codepoint;
                    uint32_t nextCp = (c + 1 < static_cast<int>(row.cells.size())) ? row.cells[static_cast<size_t>(c + 1)].codepoint : ' ';
                    if (nextCp == ' ' && (prevCp == ' ' || prevCp == '~' || prevCp == '/' || prevCp == '$' || prevCp == ']' || prevCp == ')' || isalnum(static_cast<unsigned char>(prevCp)))) {
                        rootPrompt = true;
                        break;
                    }
                }
            }
            unlock();
            if (rootPrompt) return true;
        }
        return false;
    }

    bool isLogicalCellSelected(int logicalY, int col) const noexcept {
        if (!mSelActive) return false;
        if (logicalY < mSelY1 || logicalY > mSelY2) return false;
        if (mSelY1 == mSelY2) return col >= mSelX1 && col <= mSelX2;
        if (logicalY == mSelY1) return col >= mSelX1;
        if (logicalY == mSelY2) return col <= mSelX2;
        return true;
    }

    void startSelectionAt(int scrollOffset, int screenCol, int screenRow) noexcept {
        lock();
        int modes = mModes.load(std::memory_order_relaxed);
        int maxSb = (modes & MODE_ALT_SCREEN) ? 0 : mScrollbackCount;
        int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp(scrollOffset, 0, maxSb);
        int logicalY = std::clamp(screenRow - clampedOffset, -maxSb, mRows - 1);
        int col = std::clamp(screenCol, 0, mCols - 1);

        const Row& row = getRowByLogicalY(logicalY);
        int x1 = col;
        int x2 = col;
        if (col < static_cast<int>(row.cells.size()) && isWordChar(row.cells[static_cast<size_t>(col)].codepoint)) {
            while (x1 > 0 && isWordChar(row.cells[static_cast<size_t>(x1 - 1)].codepoint)) x1--;
            while (x2 + 1 < static_cast<int>(row.cells.size()) && isWordChar(row.cells[static_cast<size_t>(x2 + 1)].codepoint)) x2++;
        }

        mSelX1 = x1;
        mSelX2 = x2;
        mSelY1 = logicalY;
        mSelY2 = logicalY;
        mSelActive = true;
        mDragHandle = 0;
        markAllDirtyLocked();
        unlock();
    }

    void updateSelectionHandle(bool isStartHandle, int col, int logicalY) noexcept {
        lock();
        updateSelectionHandleLocked(isStartHandle, col, logicalY);
        unlock();
    }

    void updateSelectionHandleLocked(bool isStartHandle, int col, int logicalY) noexcept {
        if (!mSelActive) return;
        int modes = mModes.load(std::memory_order_relaxed);
        int maxSb = (modes & MODE_ALT_SCREEN) ? 0 : mScrollbackCount;
        col = std::clamp(col, 0, mCols - 1);
        logicalY = std::clamp(logicalY, -maxSb, mRows - 1);

        const Row& row = getRowByLogicalY(logicalY);
        if (isStartHandle) {
            mSelX1 = col;
            mSelY1 = logicalY;
            if (mSelY1 > mSelY2 || (mSelY1 == mSelY2 && mSelX1 > mSelX2)) {
                std::swap(mSelX1, mSelX2);
                std::swap(mSelY1, mSelY2);
                if (mDragHandle == 1) mDragHandle = 2;
            }
            if (mSelX1 > 0 && mSelX1 < static_cast<int>(row.cells.size()) &&
                (row.cells[static_cast<size_t>(mSelX1)].flags & FLAG_WIDE_TRAIL)) {
                mSelX1--;
            }
        } else {
            mSelX2 = col;
            mSelY2 = logicalY;
            if (mSelY2 < mSelY1 || (mSelY1 == mSelY2 && mSelX2 < mSelX1)) {
                std::swap(mSelX1, mSelX2);
                std::swap(mSelY1, mSelY2);
                if (mDragHandle == 2) mDragHandle = 1;
            }
            if (mSelX2 + 1 < mCols && mSelX2 < static_cast<int>(row.cells.size()) &&
                (row.cells[static_cast<size_t>(mSelX2)].flags & FLAG_WIDE_LEAD)) {
                mSelX2++;
            }
        }
        markAllDirtyLocked();
    }

    // ColorOS 17 Lollipop Selection Geometry & Touch State Machine in C++26:
    // Start Handle: vertical stem on left edge of mSelX1, circle on TOP of stem (or bottom if rowTop1 < 2*radius)
    // End Handle:   vertical stem on right edge of mSelX2, circle on BOTTOM of stem
    bool computeSelectionGeometryLocked(
        int scrollOffset,
        float cellW,
        float cellH,
        float viewW,
        float viewH,
        float radiusPx,
        float outGeom[14]) const noexcept {

        if (!mSelActive) return false;
        cellW = std::max(1.0f, cellW);
        cellH = std::max(1.0f, cellH);
        viewW = std::max(2.0f, viewW);
        viewH = std::max(2.0f, viewH);

        int modes = mModes.load(std::memory_order_relaxed);
        int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp(scrollOffset, 0, mScrollbackCount);

        float x1 = static_cast<float>(mSelX1) * cellW;
        float top1 = static_cast<float>(mSelY1 + clampedOffset) * cellH;
        float bot1 = top1 + cellH;
        float circleY1 = (top1 >= radiusPx * 2.1f) ? (top1 - radiusPx) : (bot1 + radiusPx);

        float x2 = static_cast<float>(mSelX2 + 1) * cellW;
        float top2 = static_cast<float>(mSelY2 + clampedOffset) * cellH;
        float bot2 = top2 + cellH;
        float circleY2 = (bot2 + radiusPx * 2.1f <= viewH) ? (bot2 + radiusPx) : (top2 - radiusPx);

        outGeom[0] = std::clamp(x1, 1.0f, std::max(1.0f, viewW - 1.0f));
        outGeom[1] = top1;
        outGeom[2] = bot1;
        outGeom[3] = outGeom[0];
        outGeom[4] = circleY1;

        outGeom[5] = std::clamp(x2, 1.0f, std::max(1.0f, viewW - 1.0f));
        outGeom[6] = top2;
        outGeom[7] = bot2;
        outGeom[8] = outGeom[5];
        outGeom[9] = circleY2;

        float rectLeft = (mSelY1 == mSelY2) ? std::min(x1, x2) : 0.0f;
        float rectRight = (mSelY1 == mSelY2) ? std::max(x1, x2) : viewW;
        float rectTop = std::min(top1, circleY1 - radiusPx) - radiusPx * 0.6f;
        float rectBot = std::max(bot2, circleY2 + radiusPx) + radiusPx * 0.6f;

        outGeom[10] = std::clamp(rectLeft, 0.0f, std::max(1.0f, viewW));
        outGeom[11] = std::clamp(rectTop, 0.0f, std::max(1.0f, viewH));
        outGeom[12] = std::clamp(rectRight, outGeom[10] + 1.0f, std::max(outGeom[10] + 1.0f, viewW));
        outGeom[13] = std::clamp(rectBot, outGeom[11] + 1.0f, std::max(outGeom[11] + 1.0f, viewH));
        return true;
    }

    int onSelectionTouchLocked(
        int action,
        int scrollOffset,
        float touchX,
        float touchY,
        float cellW,
        float cellH,
        float viewW,
        float viewH,
        float radiusPx) noexcept {

        if (!mSelActive || !std::isfinite(touchX) || !std::isfinite(touchY)) return 0;
        cellW = std::max(1.0f, cellW);
        cellH = std::max(1.0f, cellH);

        float geom[14];
        computeSelectionGeometryLocked(scrollOffset, cellW, cellH, viewW, viewH, radiusPx, geom);

        if (action == 0) { // ACTION_DOWN
            float dx1 = touchX - geom[3];
            float dy1 = touchY - geom[4];
            float d1Sq = dx1 * dx1 + dy1 * dy1;

            float stemMid1Y = 0.5f * (geom[1] + geom[2]);
            float d1StemSq = (touchX - geom[0]) * (touchX - geom[0]) + (touchY - stemMid1Y) * (touchY - stemMid1Y);
            d1Sq = std::min(d1Sq, d1StemSq);

            float dx2 = touchX - geom[8];
            float dy2 = touchY - geom[9];
            float d2Sq = dx2 * dx2 + dy2 * dy2;
            float stemMid2Y = 0.5f * (geom[6] + geom[7]);
            float d2StemSq = (touchX - geom[5]) * (touchX - geom[5]) + (touchY - stemMid2Y) * (touchY - stemMid2Y);
            d2Sq = std::min(d2Sq, d2StemSq);

            float hitRad = radiusPx * 3.6f;
            float hitRadSq = hitRad * hitRad;

            if (d1Sq <= hitRadSq || d2Sq <= hitRadSq) {
                if (d1Sq <= d2Sq) {
                    mDragHandle = 1;
                    mDragOffsetX = touchX - (geom[0] + cellW * 0.5f);
                    mDragOffsetY = touchY - stemMid1Y;
                } else {
                    mDragHandle = 2;
                    mDragOffsetX = touchX - (geom[5] - cellW * 0.5f);
                    mDragOffsetY = touchY - stemMid2Y;
                }
                return 1;
            }
            mDragHandle = 0;
            return 0;
        } else if (action == 2) { // ACTION_MOVE
            if (mDragHandle == 0) return 0;
            int modes = mModes.load(std::memory_order_relaxed);
            int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp(scrollOffset, 0, mScrollbackCount);
            float targetX = touchX - mDragOffsetX;
            float targetY = touchY - mDragOffsetY;

            int maxSb = (modes & MODE_ALT_SCREEN) ? 0 : mScrollbackCount;
            int screenCol = std::clamp(static_cast<int>(targetX / cellW), 0, mCols - 1);
            int screenRow = static_cast<int>(std::floor(targetY / cellH));
            int logicalY = std::clamp(screenRow - clampedOffset, -maxSb, mRows - 1);

            updateSelectionHandleLocked(mDragHandle == 1, screenCol, logicalY);
            return 1;
        } else if (action == 1 || action == 3) { // ACTION_UP / ACTION_CANCEL
            if (mDragHandle != 0) {
                mDragHandle = 0;
                return 2;
            }
        }
        return 0;
    }

    bool stopSelection() noexcept {
        lock();
        if (!mSelActive) {
            unlock();
            return false;
        }
        mSelActive = false;
        mDragHandle = 0;
        mSelX1 = mSelY1 = mSelX2 = mSelY2 = -1;
        markAllDirtyLocked();
        unlock();
        return true;
    }

    std::string extractSelectedTextLocked() const {
        if (!mSelActive) return "";
        std::string out;
        out.reserve(4096);

        for (int y = mSelY1; y <= mSelY2; ++y) {
            const Row& row = getRowByLogicalY(y);
            int xStart = (y == mSelY1) ? std::max(0, mSelX1) : 0;
            int xEnd   = (y == mSelY2) ? std::min<int>(mCols - 1, mSelX2) : (mCols - 1);

            int lastNonSpace = xStart - 1;
            for (int c = xEnd; c >= xStart; --c) {
                if (c < static_cast<int>(row.cells.size()) &&
                    row.cells[static_cast<size_t>(c)].codepoint != ' ' &&
                    !(row.cells[static_cast<size_t>(c)].flags & FLAG_WIDE_TRAIL)) {
                    lastNonSpace = c;
                    break;
                }
            }
            if (y == mSelY2 && lastNonSpace < xEnd && xEnd < static_cast<int>(row.cells.size())) {
                if (mSelY1 == mSelY2 && lastNonSpace < xStart) lastNonSpace = xEnd;
            }
            for (int c = xStart; c <= lastNonSpace; ++c) {
                const Cell& cell = row.cells[static_cast<size_t>(c)];
                if (cell.flags & FLAG_WIDE_TRAIL) continue;
                appendUtf8(out, cell.codepoint);
            }
            if (y < mSelY2 && !row.wrapped) {
                out.push_back('\n');
            }
        }
        return out;
    }

    void resetLocked() noexcept {
        mCurFg = DEFAULT_FG;
        mCurBg = DEFAULT_BG;
        mCurFlags = 0;
        mCursorRow = 0;
        mCursorCol = 0;
        mCursorShape = gDefaultCursorShape;
        mCursorVisible = true;
        mPendingWrap = false;
        mScrollTop = 0;
        mScrollBottom = mRows - 1;
        mModes.store(MODE_AUTOWRAP, std::memory_order_relaxed);
        mState = State::NORMAL;
        mUtf8BytesNeeded = 0;
        mSelActive = false;
        mDragHandle = 0;
        for (auto& r : mPrimaryGrid) r.clear();
        for (auto& r : mAltGrid) r.clear();
        mFrameDirty.store(true, std::memory_order_release);
    }

    void reflowPrimaryAndScrollback(int newRows, int newCols) {
        mSelActive = false;
        mDragHandle = 0;
        int maxActivePrimary = mCursorRow;
        for (int r = mRows - 1; r > mCursorRow; --r) {
            const Row& row = mPrimaryGrid[static_cast<size_t>(r)];
            bool nonEmpty = row.wrapped;
            if (!nonEmpty) {
                for (const auto& c : row.cells) {
                    if (!c.isDefaultBlank()) { nonEmpty = true; break; }
                }
            }
            if (nonEmpty) {
                maxActivePrimary = r;
                break;
            }
        }

        int totalInputRows = mScrollbackCount + (maxActivePrimary + 1);
        auto getInputRow = [&](int idx) -> const Row& {
            if (idx < mScrollbackCount) {
                int phys = (mScrollbackHead + idx) % mMaxScrollback;
                return mScrollback[static_cast<size_t>(phys)];
            }
            return mPrimaryGrid[static_cast<size_t>(idx - mScrollbackCount)];
        };

        int cursorInputRow = mScrollbackCount + mCursorRow;
        int newCursorGlobalRow = 0;
        int newCursorCol = mCursorCol;
        bool cursorMapped = false;

        std::vector<Row> outRows;
        outRows.reserve(static_cast<size_t>(totalInputRows + 32));
        std::vector<Cell> logicalLine;
        logicalLine.reserve(static_cast<size_t>(std::max(mCols, newCols) * 4));

        int idx = 0;
        while (idx < totalInputRows) {
            logicalLine.clear();
            int cursorOffsetInLogical = -1;

            while (idx < totalInputRows) {
                const Row& r = getInputRow(idx);
                bool isCursorRow = (idx == cursorInputRow);
                int rowCols = static_cast<int>(r.cells.size());

                int effectiveLen = rowCols;
                if (!r.wrapped) {
                    effectiveLen = 0;
                    for (int c = rowCols - 1; c >= 0; --c) {
                        if (!r.cells[static_cast<size_t>(c)].isDefaultBlank()) {
                            effectiveLen = c + 1;
                            break;
                        }
                    }
                    if (isCursorRow) {
                        effectiveLen = std::max(effectiveLen, std::min(mCursorCol, rowCols));
                    }
                }

                if (isCursorRow) {
                    cursorOffsetInLogical = static_cast<int>(logicalLine.size()) + std::min(mCursorCol, rowCols);
                }

                for (int c = 0; c < effectiveLen; ++c) {
                    logicalLine.push_back(r.cells[static_cast<size_t>(c)]);
                }

                idx++;
                if (!r.wrapped) break;
            }

            if (logicalLine.empty()) {
                Row blankRow(newCols);
                if (cursorOffsetInLogical >= 0 && !cursorMapped) {
                    newCursorGlobalRow = static_cast<int>(outRows.size());
                    newCursorCol = 0;
                    cursorMapped = true;
                }
                outRows.push_back(std::move(blankRow));
                continue;
            }

            size_t pos = 0;
            size_t totalCells = logicalLine.size();
            while (pos < totalCells) {
                Row slice(newCols);
                int dstCol = 0;
                while (pos < totalCells && dstCol < newCols) {
                    const Cell& cell = logicalLine[pos];
                    if ((cell.flags & FLAG_WIDE_LEAD) && dstCol == newCols - 1) {
                        break;
                    }
                    if (cursorOffsetInLogical >= 0 && !cursorMapped && static_cast<size_t>(cursorOffsetInLogical) == pos) {
                        newCursorGlobalRow = static_cast<int>(outRows.size());
                        newCursorCol = dstCol;
                        cursorMapped = true;
                    }
                    slice.cells[static_cast<size_t>(dstCol++)] = cell;
                    pos++;
                }
                if (cursorOffsetInLogical >= 0 && !cursorMapped && static_cast<size_t>(cursorOffsetInLogical) <= pos) {
                    newCursorGlobalRow = static_cast<int>(outRows.size());
                    newCursorCol = std::min(dstCol, newCols - 1);
                    cursorMapped = true;
                }
                slice.wrapped = (pos < totalCells);
                slice.dirty = true;
                outRows.push_back(std::move(slice));
            }
        }

        mScrollback.clear();
        mScrollbackHead = 0;
        mScrollbackCount = 0;

        mPrimaryGrid.assign(static_cast<size_t>(newRows), Row(newCols));
        int totalOut = static_cast<int>(outRows.size());
        if (totalOut <= newRows) {
            for (int r = 0; r < totalOut; ++r) {
                mPrimaryGrid[static_cast<size_t>(r)] = std::move(outRows[static_cast<size_t>(r)]);
            }
            mCursorRow = std::clamp(newCursorGlobalRow, 0, newRows - 1);
        } else {
            int sbCount = totalOut - newRows;
            for (int i = 0; i < sbCount; ++i) {
                pushScrollbackRow(outRows[static_cast<size_t>(i)]);
            }
            for (int r = 0; r < newRows; ++r) {
                mPrimaryGrid[static_cast<size_t>(r)] = std::move(outRows[static_cast<size_t>(sbCount + r)]);
            }
            mCursorRow = std::clamp(newCursorGlobalRow - sbCount, 0, newRows - 1);
        }
        mCursorCol = std::clamp(newCursorCol, 0, newCols - 1);
    }

    void resize(int newRows, int newCols, int cellW = 18, int cellH = 36) {
        newRows = std::max(2, newRows);
        newCols = std::max(4, newCols);

        lock();
        mCellWidthPx = std::max(4, cellW);
        mCellHeightPx = std::max(8, cellH);

        if (newRows != mRows || newCols != mCols) {
            int modes = mModes.load(std::memory_order_relaxed);
            if (!(modes & MODE_ALT_SCREEN)) {
                reflowPrimaryAndScrollback(newRows, newCols);
            } else {
                mPrimaryGrid.resize(static_cast<size_t>(newRows), Row(newCols));
                for (auto& r : mPrimaryGrid) r.resize(newCols);
                for (auto& r : mScrollback) r.resize(newCols);
            }

            mAltGrid.resize(static_cast<size_t>(newRows), Row(newCols));
            for (auto& r : mAltGrid) r.resize(newCols);

            mRows = newRows;
            mCols = newCols;
            mScrollTop = 0;
            mScrollBottom = mRows - 1;
            mCursorRow = std::clamp(mCursorRow, 0, mRows - 1);
            mCursorCol = std::clamp(mCursorCol, 0, mCols - 1);
            mPendingWrap = false;
            markAllDirtyLocked();
        }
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

    void pushScrollbackRow(const Row& row) noexcept {
        if (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) return;
        int idx = (mScrollbackHead + mScrollbackCount) % mMaxScrollback;
        if (mScrollbackCount < mMaxScrollback) {
            if (static_cast<int>(mScrollback.size()) <= idx) {
                mScrollback.push_back(row);
            } else {
                mScrollback[static_cast<size_t>(idx)] = row;
            }
            mScrollbackCount++;
        } else {
            mScrollback[static_cast<size_t>(mScrollbackHead)] = row;
            mScrollbackHead = (mScrollbackHead + 1) % mMaxScrollback;
        }
    }

    void scrollUp(int top, int bottom, int count) noexcept {
        auto& grid = activeGrid();
        top = std::clamp(top, 0, mRows - 1);
        bottom = std::clamp(bottom, top, mRows - 1);
        count = std::clamp(count, 1, bottom - top + 1);
        int modes = mModes.load(std::memory_order_relaxed);

        for (int n = 0; n < count; ++n) {
            if (top == 0 && !(modes & MODE_ALT_SCREEN)) {
                pushScrollbackRow(grid[0]);
                if (mSelActive) {
                    mSelY1--;
                    mSelY2--;
                    if (mSelY1 < -mScrollbackCount) {
                        mSelActive = false;
                        mDragHandle = 0;
                    }
                }
            }
            for (int r = top; r < bottom; ++r) {
                grid[static_cast<size_t>(r)] = std::move(grid[static_cast<size_t>(r + 1)]);
                grid[static_cast<size_t>(r)].dirty = true;
            }
            grid[static_cast<size_t>(bottom)] = Row(mCols);
            grid[static_cast<size_t>(bottom)].clear(mCurFg, mCurBg, 0);
        }
    }

    void scrollDown(int top, int bottom, int count) noexcept {
        auto& grid = activeGrid();
        top = std::clamp(top, 0, mRows - 1);
        bottom = std::clamp(bottom, top, mRows - 1);
        count = std::clamp(count, 1, bottom - top + 1);

        for (int n = 0; n < count; ++n) {
            for (int r = bottom; r > top; --r) {
                grid[static_cast<size_t>(r)] = std::move(grid[static_cast<size_t>(r - 1)]);
                grid[static_cast<size_t>(r)].dirty = true;
            }
            grid[static_cast<size_t>(top)] = Row(mCols);
            grid[static_cast<size_t>(top)].clear(mCurFg, mCurBg, 0);
        }
    }

    void lineFeed() noexcept {
        mPendingWrap = false;
        if (mCursorRow == mScrollBottom) {
            scrollUp(mScrollTop, mScrollBottom, 1);
        } else if (mCursorRow < mRows - 1) {
            mCursorRow++;
        }
        activeGrid()[static_cast<size_t>(mCursorRow)].dirty = true;
    }

    void reverseIndex() noexcept {
        mPendingWrap = false;
        if (mCursorRow == mScrollTop) {
            scrollDown(mScrollTop, mScrollBottom, 1);
        } else if (mCursorRow > 0) {
            mCursorRow--;
        }
        activeGrid()[static_cast<size_t>(mCursorRow)].dirty = true;
    }

    static void clearWidePairIfSplit(Row& row, int col) noexcept {
        int nCols = static_cast<int>(row.cells.size());
        if (col < 0 || col >= nCols) return;
        uint16_t fl = row.cells[static_cast<size_t>(col)].flags;
        if ((fl & FLAG_WIDE_TRAIL) && col > 0) {
            row.cells[static_cast<size_t>(col - 1)].reset();
        } else if ((fl & FLAG_WIDE_LEAD) && col + 1 < nCols) {
            row.cells[static_cast<size_t>(col + 1)].reset();
        }
    }

    void emitCodepoint(uint32_t cp) noexcept {
        int w = unicodeCharWidth(cp);
        if (w <= 0) return;

        auto& grid = activeGrid();
        int modes = mModes.load(std::memory_order_relaxed);
        if (mPendingWrap && (modes & MODE_AUTOWRAP)) {
            grid[static_cast<size_t>(mCursorRow)].wrapped = true;
            mCursorCol = 0;
            lineFeed();
        }

        if (w == 2 && mCursorCol == mCols - 1) {
            clearWidePairIfSplit(grid[static_cast<size_t>(mCursorRow)], mCursorCol);
            grid[static_cast<size_t>(mCursorRow)].cells[static_cast<size_t>(mCursorCol)].reset(mCurFg, mCurBg, mCurFlags);
            grid[static_cast<size_t>(mCursorRow)].dirty = true;
            if (modes & MODE_AUTOWRAP) {
                grid[static_cast<size_t>(mCursorRow)].wrapped = true;
                mCursorCol = 0;
                lineFeed();
            }
        }

        Row& row = grid[static_cast<size_t>(mCursorRow)];
        row.dirty = true;

        clearWidePairIfSplit(row, mCursorCol);
        if (w == 2 && mCursorCol + 1 < mCols) {
            clearWidePairIfSplit(row, mCursorCol + 1);
        }

        Cell& target = row.cells[static_cast<size_t>(mCursorCol)];
        target.codepoint = cp;
        target.fg = mCurFg;
        target.bg = mCurBg;
        target.flags = mCurFlags | (w == 2 ? FLAG_WIDE_LEAD : 0);

        if (w == 2 && mCursorCol + 1 < mCols) {
            Cell& trail = row.cells[static_cast<size_t>(mCursorCol + 1)];
            trail.codepoint = ' ';
            trail.fg = mCurFg;
            trail.bg = mCurBg;
            trail.flags = mCurFlags | FLAG_WIDE_TRAIL;
            if (mCursorCol + 2 < mCols) {
                mCursorCol += 2;
            } else {
                mCursorCol = mCols - 1;
                mPendingWrap = true;
            }
        } else {
            if (mCursorCol + 1 < mCols) {
                mCursorCol++;
            } else {
                mPendingWrap = true;
            }
        }
    }

    void handleControlChar(uint8_t b) noexcept {
        switch (b) {
            case 0x07: mModes.fetch_or(MODE_BELL_TRIGGERED, std::memory_order_relaxed); break;
            case 0x08: mPendingWrap = false; if (mCursorCol > 0) mCursorCol--; break;
            case 0x09: mPendingWrap = false; mCursorCol = std::min(mCols - 1, (mCursorCol & ~7) + 8); break;
            case 0x0A:
            case 0x0B:
            case 0x0C: lineFeed(); break;
            case 0x0D: mPendingWrap = false; mCursorCol = 0; break;
            case 0x1B: mState = State::ESC; break;
            default: break;
        }
    }

    void handleSgr() noexcept {
        if (mCsiParams.empty()) {
            mCsiParams.push_back(0);
            mCsiColonSubparam.push_back(false);
        }
        for (size_t i = 0; i < mCsiParams.size(); ++i) {
            int p = mCsiParams[i];
            if (p <= 0) {
                mCurFg = DEFAULT_FG;
                mCurBg = DEFAULT_BG;
                mCurFlags = 0;
            } else if (p == 1) {
                mCurFlags |= FLAG_BOLD;
            } else if (p == 2) {
                mCurFlags |= FLAG_DIM;
            } else if (p == 3) {
                mCurFlags |= FLAG_ITALIC;
            } else if (p == 4) {
                if (i + 1 < mCsiParams.size() && i + 1 < mCsiColonSubparam.size() && mCsiColonSubparam[i + 1]) {
                    int sub = mCsiParams[++i];
                    mCurFlags &= ~(FLAG_UNDERLINE | FLAG_UNDERCURL | FLAG_DOUBLE_UNDERLINE);
                    if (sub == 1 || sub == 4 || sub == 5) mCurFlags |= FLAG_UNDERLINE;
                    else if (sub == 2) mCurFlags |= FLAG_DOUBLE_UNDERLINE;
                    else if (sub == 3) mCurFlags |= FLAG_UNDERCURL;
                } else {
                    mCurFlags |= FLAG_UNDERLINE;
                }
            } else if (p == 5 || p == 6) {
                mCurFlags |= FLAG_BLINK;
            } else if (p == 7) {
                mCurFlags |= FLAG_INVERSE;
            } else if (p == 8) {
                mCurFlags |= FLAG_INVISIBLE;
            } else if (p == 9) {
                mCurFlags |= FLAG_STRIKETHROUGH;
            } else if (p == 21) {
                mCurFlags |= FLAG_DOUBLE_UNDERLINE;
            } else if (p == 22) {
                mCurFlags &= ~(FLAG_BOLD | FLAG_DIM);
            } else if (p == 23) {
                mCurFlags &= ~FLAG_ITALIC;
            } else if (p == 24) {
                mCurFlags &= ~(FLAG_UNDERLINE | FLAG_UNDERCURL | FLAG_DOUBLE_UNDERLINE);
            } else if (p == 25) {
                mCurFlags &= ~FLAG_BLINK;
            } else if (p == 27) {
                mCurFlags &= ~FLAG_INVERSE;
            } else if (p == 28) {
                mCurFlags &= ~FLAG_INVISIBLE;
            } else if (p == 29) {
                mCurFlags &= ~FLAG_STRIKETHROUGH;
            } else if (p >= 30 && p <= 37) {
                mCurFg = mPalette[p - 30];
            } else if (p == 39) {
                mCurFg = DEFAULT_FG;
            } else if (p >= 40 && p <= 47) {
                mCurBg = mPalette[p - 40];
            } else if (p == 49) {
                mCurBg = DEFAULT_BG;
            } else if (p == 59) {
                // Reset underline color
            } else if (p >= 90 && p <= 97) {
                mCurFg = mPalette[8 + (p - 90)];
            } else if (p >= 100 && p <= 107) {
                mCurBg = mPalette[8 + (p - 100)];
            } else if (p == 38 || p == 48 || p == 58) {
                bool isFg = (p == 38);
                bool isBg = (p == 48);
                if (i + 1 < mCsiParams.size()) {
                    int mode = mCsiParams[i + 1];
                    if (mode == 5 && i + 2 < mCsiParams.size()) {
                        int idx = std::clamp(mCsiParams[i + 2], 0, 255);
                        if (isFg) mCurFg = mPalette[idx];
                        else if (isBg) mCurBg = mPalette[idx];
                        i += 2;
                    } else if (mode == 2 && i + 4 < mCsiParams.size()) {
                        size_t rIdx = i + 2;
                        if (i + 5 < mCsiParams.size() &&
                            i + 5 < mCsiColonSubparam.size() &&
                            mCsiColonSubparam[i + 2] &&
                            mCsiColonSubparam[i + 3] &&
                            mCsiColonSubparam[i + 4] &&
                            mCsiColonSubparam[i + 5]) {
                            rIdx = i + 3;
                        }
                        if (rIdx + 2 < mCsiParams.size()) {
                            uint32_t r = static_cast<uint32_t>(std::clamp(mCsiParams[rIdx], 0, 255));
                            uint32_t g = static_cast<uint32_t>(std::clamp(mCsiParams[rIdx + 1], 0, 255));
                            uint32_t b = static_cast<uint32_t>(std::clamp(mCsiParams[rIdx + 2], 0, 255));
                            uint32_t color = 0xFF000000u | (r << 16) | (g << 8) | b;
                            if (isFg) mCurFg = color;
                            else if (isBg) mCurBg = color;
                            i = rIdx + 2;
                        }
                    }
                }
            }
        }
    }

    void setDecPrivateMode(int mode, bool enabled) noexcept {
        auto setBit = [&](int bit) {
            if (enabled) mModes.fetch_or(bit, std::memory_order_relaxed);
            else mModes.fetch_and(~bit, std::memory_order_relaxed);
        };
        switch (mode) {
            case 1: setBit(MODE_APP_CURSOR_KEYS); break;
            case 7: setBit(MODE_AUTOWRAP); break;
            case 25: mCursorVisible = enabled; break;
            case 47:
            case 1047:
            case 1049: {
                bool currentlyAlt = (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) != 0;
                if (enabled && !currentlyAlt) {
                    mSavedRowPrimary = mCursorRow;
                    mSavedColPrimary = mCursorCol;
                    mModes.fetch_or(MODE_ALT_SCREEN, std::memory_order_relaxed);
                    for (auto& r : mAltGrid) r.clear(DEFAULT_FG, DEFAULT_BG, 0);
                    mCursorRow = 0; mCursorCol = 0; mPendingWrap = false;
                    markAllDirtyLocked();
                } else if (!enabled && currentlyAlt) {
                    mModes.fetch_and(~MODE_ALT_SCREEN, std::memory_order_relaxed);
                    mCursorRow = std::clamp(mSavedRowPrimary, 0, mRows - 1);
                    mCursorCol = std::clamp(mSavedColPrimary, 0, mCols - 1);
                    mPendingWrap = false;
                    markAllDirtyLocked();
                }
                break;
            }
            case 1000:
            case 1002:
            case 1003: setBit(MODE_MOUSE_TRACKING); break;
            case 1004: setBit(MODE_FOCUS_EVENTS); break;
            case 1006:
            case 1016: setBit(MODE_MOUSE_SGR); break;
            case 2004: setBit(MODE_BRACKETED_PASTE); break;
            case 2026:
                if (enabled) {
                    mModes.fetch_or(MODE_SYNC_OUTPUT, std::memory_order_relaxed);
                } else {
                    mModes.fetch_and(~MODE_SYNC_OUTPUT, std::memory_order_relaxed);
                    mFrameDirty.store(true, std::memory_order_release);
                }
                break;
            default: break;
        }
    }

    void dispatchCsi(char finalByte, std::string& reply) {
        if (mCurParam >= 0 || !mCsiParams.empty()) {
            mCsiParams.push_back(mCurParam < 0 ? 0 : mCurParam);
            mCsiColonSubparam.push_back(mNextParamIsSub);
        }
        auto param = [&](size_t idx, int defVal) -> int {
            if (idx >= mCsiParams.size() || mCsiParams[idx] <= 0) return defVal;
            return mCsiParams[idx];
        };
        auto& grid = activeGrid();

        if (mCsiIntermediate == ' ' && finalByte == 'q') {
            int style = param(0, 1);
            if (style <= 2) mCursorShape = gDefaultCursorShape;
            else if (style <= 4) mCursorShape = 1;
            else if (style <= 6) mCursorShape = 2;
            return;
        }

        if (mCsiPrefix == '>' && finalByte == 'q') {
            reply += "\x1bP>|Termuxx-C++26(4.0)\x1b\\";
            return;
        }

        if (mCsiPrefix == '?') {
            if (finalByte == 'h' || finalByte == 'l') {
                bool en = (finalByte == 'h');
                for (int p : mCsiParams) setDecPrivateMode(p, en);
            }
            return;
        }

        switch (finalByte) {
            case 'A': mPendingWrap = false; mCursorRow = std::max(mScrollTop, mCursorRow - param(0, 1)); break;
            case 'B': mPendingWrap = false; mCursorRow = std::min(mScrollBottom, mCursorRow + param(0, 1)); break;
            case 'C': mPendingWrap = false; mCursorCol = std::min(mCols - 1, mCursorCol + param(0, 1)); break;
            case 'D': mPendingWrap = false; mCursorCol = std::max(0, mCursorCol - param(0, 1)); break;
            case 'E': mPendingWrap = false; mCursorCol = 0; mCursorRow = std::min(mScrollBottom, mCursorRow + param(0, 1)); break;
            case 'F': mPendingWrap = false; mCursorCol = 0; mCursorRow = std::max(mScrollTop, mCursorRow - param(0, 1)); break;
            case 'G':
            case '`': mPendingWrap = false; mCursorCol = std::clamp(param(0, 1) - 1, 0, mCols - 1); break;
            case 'H':
            case 'f':
                mPendingWrap = false;
                mCursorRow = std::clamp(param(0, 1) - 1, 0, mRows - 1);
                mCursorCol = std::clamp(param(1, 1) - 1, 0, mCols - 1);
                break;
            case 'd': mPendingWrap = false; mCursorRow = std::clamp(param(0, 1) - 1, 0, mRows - 1); break;
            case 'J': {
                int mode = mCsiParams.empty() ? 0 : mCsiParams[0];
                if (mode == 0) {
                    Row& cur = grid[static_cast<size_t>(mCursorRow)];
                    clearWidePairIfSplit(cur, mCursorCol);
                    for (int c = mCursorCol; c < mCols; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                    cur.dirty = true;
                    for (int r = mCursorRow + 1; r < mRows; ++r) grid[static_cast<size_t>(r)].clear(mCurFg, mCurBg, 0);
                } else if (mode == 1) {
                    for (int r = 0; r < mCursorRow; ++r) grid[static_cast<size_t>(r)].clear(mCurFg, mCurBg, 0);
                    Row& cur = grid[static_cast<size_t>(mCursorRow)];
                    clearWidePairIfSplit(cur, mCursorCol);
                    for (int c = 0; c <= mCursorCol && c < mCols; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                    cur.dirty = true;
                } else if (mode == 2 || mode == 3) {
                    for (int r = 0; r < mRows; ++r) grid[static_cast<size_t>(r)].clear(mCurFg, mCurBg, 0);
                    if (mode == 3) { mScrollback.clear(); mScrollbackHead = 0; mScrollbackCount = 0; }
                }
                break;
            }
            case 'K': {
                int mode = mCsiParams.empty() ? 0 : mCsiParams[0];
                Row& cur = grid[static_cast<size_t>(mCursorRow)];
                cur.dirty = true;
                if (mode == 0) {
                    clearWidePairIfSplit(cur, mCursorCol);
                    for (int c = mCursorCol; c < mCols; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                } else if (mode == 1) {
                    clearWidePairIfSplit(cur, mCursorCol);
                    for (int c = 0; c <= mCursorCol && c < mCols; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                } else if (mode == 2) {
                    cur.clear(mCurFg, mCurBg, 0);
                }
                break;
            }
            case 'L': if (mCursorRow >= mScrollTop && mCursorRow <= mScrollBottom) scrollDown(mCursorRow, mScrollBottom, param(0, 1)); break;
            case 'M': if (mCursorRow >= mScrollTop && mCursorRow <= mScrollBottom) scrollUp(mCursorRow, mScrollBottom, param(0, 1)); break;
            case '@': {
                int count = std::min(param(0, 1), mCols - mCursorCol);
                Row& cur = grid[static_cast<size_t>(mCursorRow)];
                cur.dirty = true;
                clearWidePairIfSplit(cur, mCursorCol);
                for (int c = mCols - 1; c >= mCursorCol + count; --c) cur.cells[static_cast<size_t>(c)] = cur.cells[static_cast<size_t>(c - count)];
                for (int c = mCursorCol; c < mCursorCol + count; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                break;
            }
            case 'P': {
                int count = std::min(param(0, 1), mCols - mCursorCol);
                Row& cur = grid[static_cast<size_t>(mCursorRow)];
                cur.dirty = true;
                clearWidePairIfSplit(cur, mCursorCol);
                if (mCursorCol + count < mCols) clearWidePairIfSplit(cur, mCursorCol + count);
                for (int c = mCursorCol; c < mCols - count; ++c) cur.cells[static_cast<size_t>(c)] = cur.cells[static_cast<size_t>(c + count)];
                for (int c = mCols - count; c < mCols; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                break;
            }
            case 'X': {
                int count = std::min(param(0, 1), mCols - mCursorCol);
                Row& cur = grid[static_cast<size_t>(mCursorRow)];
                cur.dirty = true;
                clearWidePairIfSplit(cur, mCursorCol);
                if (mCursorCol + count - 1 < mCols) clearWidePairIfSplit(cur, mCursorCol + count - 1);
                for (int c = mCursorCol; c < mCursorCol + count; ++c) cur.cells[static_cast<size_t>(c)].reset(mCurFg, mCurBg, 0);
                break;
            }
            case 'S': scrollUp(mScrollTop, mScrollBottom, param(0, 1)); break;
            case 'T': scrollDown(mScrollTop, mScrollBottom, param(0, 1)); break;
            case 'r': {
                int top = std::clamp(param(0, 1) - 1, 0, mRows - 1);
                int bottom = std::clamp(param(1, mRows) - 1, 0, mRows - 1);
                if (top < bottom) { mScrollTop = top; mScrollBottom = bottom; mCursorRow = 0; mCursorCol = 0; mPendingWrap = false; }
                break;
            }
            case 'm': handleSgr(); break;
            case 's':
                if (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) {
                    mSavedRowAlt = mCursorRow; mSavedColAlt = mCursorCol;
                } else {
                    mSavedRowPrimary = mCursorRow; mSavedColPrimary = mCursorCol;
                }
                break;
            case 'u':
                if (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) {
                    mCursorRow = std::clamp(mSavedRowAlt, 0, mRows - 1);
                    mCursorCol = std::clamp(mSavedColAlt, 0, mCols - 1);
                } else {
                    mCursorRow = std::clamp(mSavedRowPrimary, 0, mRows - 1);
                    mCursorCol = std::clamp(mSavedColPrimary, 0, mCols - 1);
                }
                mPendingWrap = false;
                break;
            case 'n': {
                int p = param(0, 0);
                if (p == 5) reply += "\x1b[0n";
                else if (p == 6) {
                    char buf[32];
                    snprintf(buf, sizeof(buf), "\x1b[%d;%dR", mCursorRow + 1, mCursorCol + 1);
                    reply += buf;
                }
                break;
            }
            case 't': {
                int op = param(0, 0);
                char buf[64];
                if (op == 14) {
                    snprintf(buf, sizeof(buf), "\x1b[4;%d;%dt", mRows * mCellHeightPx, mCols * mCellWidthPx);
                    reply += buf;
                } else if (op == 16) {
                    snprintf(buf, sizeof(buf), "\x1b[6;%d;%dt", mCellHeightPx, mCellWidthPx);
                    reply += buf;
                } else if (op == 18) {
                    snprintf(buf, sizeof(buf), "\x1b[8;%d;%dt", mRows, mCols);
                    reply += buf;
                }
                break;
            }
            case 'c':
                if (mCsiPrefix == 0) reply += "\x1b[?62;22c";
                else if (mCsiPrefix == '>') reply += "\x1b[>41;350;0c";
                break;
            default: break;
        }
    }

    void handleOscComplete() noexcept {
        size_t semi = mOscBuffer.find(';');
        if (semi == std::string::npos) return;
        int code = atoi(mOscBuffer.substr(0, semi).c_str());
        if (code == 0 || code == 2) {
            mWindowTitle = mOscBuffer.substr(semi + 1);
            mTitleChanged = true;
        } else if (code == 52) {
            size_t secondSemi = mOscBuffer.find(';', semi + 1);
            if (secondSemi != std::string::npos) {
                std::string decoded = decodeBase64(mOscBuffer.substr(secondSemi + 1));
                // Never allow untrusted OSC 52 clipboard writes to spoof OSC 777 URL opener
                if (!decoded.empty() && decoded.rfind("__MTERMUX_OPEN_URL__:", 0) != 0) {
                    mOsc52Clipboard = std::move(decoded);
                    mOsc52Changed = true;
                }
            }
        } else if (code == 777) {
            std::string rest = mOscBuffer.substr(semi + 1);
            if (rest.rfind("open;", 0) == 0) {
                std::string url = rest.substr(5);
                bool safeScheme = (url.rfind("https://", 0) == 0 || url.rfind("http://", 0) == 0);
                if (safeScheme && url.size() <= 8192) {
                    mOsc52Clipboard = "__MTERMUX_OPEN_URL__:" + url;
                    mOsc52Changed = true;
                }
            }
        }
    }

    void processStream(const uint8_t* data, size_t len, std::string& reply) {
        mPreDeleteCount = 0;
        size_t i = 0;
        while (i < len) {
            if (mState == State::NORMAL && mUtf8BytesNeeded == 0) {
#if defined(__aarch64__)
                while (i + 16 <= len && !mPendingWrap && (mCursorCol + 16 < mCols)) {
                    uint8x16_t chunk = vld1q_u8(data + i);
                    uint8x16_t ge20 = vcgeq_u8(chunk, vdupq_n_u8(0x20));
                    uint8x16_t le7e = vcleq_u8(chunk, vdupq_n_u8(0x7E));
                    uint8x16_t valid = vandq_u8(ge20, le7e);
                    if (vminvq_u8(valid) != 0xFF) break;

                    Row& row = activeGrid()[static_cast<size_t>(mCursorRow)];
                    row.dirty = true;
                    clearWidePairIfSplit(row, mCursorCol);
                    clearWidePairIfSplit(row, mCursorCol + 15);
                    for (int k = 0; k < 16; ++k) {
                        Cell& c = row.cells[static_cast<size_t>(mCursorCol + k)];
                        c.codepoint = data[i + k];
                        c.fg = mCurFg;
                        c.bg = mCurBg;
                        c.flags = mCurFlags;
                    }
                    mCursorCol += 16;
                    i += 16;
                }
                if (i >= len) break;
#endif
                uint8_t b = data[i];
                if (b >= 0x20 && b <= 0x7E) {
                    emitCodepoint(b);
                    i++;
                    continue;
                } else if (b < 0x20 || b == 0x7F) {
                    if (b != 0x7F) handleControlChar(b);
                    i++;
                    continue;
                }
            }

            uint8_t b = data[i++];

            if (mState == State::NORMAL) {
                if ((b & 0x80) == 0) {
                    mUtf8BytesNeeded = 0;
                    if (b < 0x20) handleControlChar(b);
                    else if (b < 0x7F) emitCodepoint(b);
                } else if ((b & 0xC0) == 0x80) {
                    if (mUtf8BytesNeeded > 0) {
                        mUtf8Codepoint = (mUtf8Codepoint << 6) | (b & 0x3F);
                        if (--mUtf8BytesNeeded == 0) emitCodepoint(mUtf8Codepoint);
                    }
                } else if ((b & 0xE0) == 0xC0) {
                    mUtf8Codepoint = b & 0x1F; mUtf8BytesNeeded = 1;
                } else if ((b & 0xF0) == 0xE0) {
                    mUtf8Codepoint = b & 0x0F; mUtf8BytesNeeded = 2;
                } else if ((b & 0xF8) == 0xF0) {
                    mUtf8Codepoint = b & 0x07; mUtf8BytesNeeded = 3;
                } else {
                    mUtf8BytesNeeded = 0;
                }
                continue;
            }

            switch (mState) {
                case State::ESC:
                    if (b == '[') {
                        mState = State::CSI;
                        mCsiPrefix = 0;
                        mCsiIntermediate = 0;
                        mCsiParams.clear();
                        mCsiColonSubparam.clear();
                        mNextParamIsSub = false;
                        mCurParam = -1;
                    } else if (b == ']') {
                        mState = State::OSC; mOscBuffer.clear();
                    } else if (b == '(' || b == ')' || b == '*' || b == '+') {
                        mState = State::CHARSET;
                    } else {
                        if (b == '7') {
                            if (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) {
                                mSavedRowAlt = mCursorRow; mSavedColAlt = mCursorCol;
                            } else {
                                mSavedRowPrimary = mCursorRow; mSavedColPrimary = mCursorCol;
                            }
                            mSavedFg = mCurFg; mSavedBg = mCurBg; mSavedFlags = mCurFlags;
                        } else if (b == '8') {
                            if (mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) {
                                mCursorRow = std::clamp(mSavedRowAlt, 0, mRows - 1);
                                mCursorCol = std::clamp(mSavedColAlt, 0, mCols - 1);
                            } else {
                                mCursorRow = std::clamp(mSavedRowPrimary, 0, mRows - 1);
                                mCursorCol = std::clamp(mSavedColPrimary, 0, mCols - 1);
                            }
                            mCurFg = mSavedFg; mCurBg = mSavedBg; mCurFlags = mSavedFlags; mPendingWrap = false;
                        } else if (b == 'D') lineFeed();
                        else if (b == 'E') { mCursorCol = 0; lineFeed(); }
                        else if (b == 'M') reverseIndex();
                        else if (b == 'c') resetLocked();
                        mState = State::NORMAL;
                    }
                    break;
                case State::CHARSET: mState = State::NORMAL; break;
                case State::CSI:
                    if (b == 0x1B) mState = State::ESC;
                    else if (b >= '0' && b <= '9') {
                        int cur = (mCurParam < 0) ? 0 : mCurParam;
                        if (cur < 65535) {
                            cur = cur * 10 + (b - '0');
                            if (cur > 65535) cur = 65535;
                        }
                        mCurParam = cur;
                    } else if (b == ';' || b == ':') {
                        if (mCsiParams.size() < 32) {
                            mCsiParams.push_back(mCurParam < 0 ? 0 : mCurParam);
                            mCsiColonSubparam.push_back(mNextParamIsSub);
                        }
                        mNextParamIsSub = (b == ':');
                        mCurParam = -1;
                    } else if (b >= '<' && b <= '?') mCsiPrefix = static_cast<char>(b);
                    else if (b >= 0x20 && b <= 0x2F) mCsiIntermediate = static_cast<char>(b);
                    else if (b >= 0x40 && b <= 0x7E) { dispatchCsi(static_cast<char>(b), reply); mState = State::NORMAL; }
                    else if (b < 0x20) handleControlChar(b);
                    break;
                case State::OSC:
                    if (b == 0x07) { handleOscComplete(); mState = State::NORMAL; }
                    else if (b == 0x1B) mState = State::OSC_ESC;
                    else if (mOscBuffer.size() < 8192) mOscBuffer.push_back(static_cast<char>(b));
                    break;
                case State::OSC_ESC:
                    if (b == '\\') handleOscComplete();
                    mState = State::NORMAL;
                    break;
                default: mState = State::NORMAL; break;
            }
        }
        if (!(mModes.load(std::memory_order_relaxed) & MODE_SYNC_OUTPUT)) {
            mFrameDirty.store(true, std::memory_order_release);
        }
    }

    static void* readerThreadEntry(void* arg) {
        static_cast<NeoTerminalEngine*>(arg)->readerLoop();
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
            int timeoutMs = (mModes.load(std::memory_order_relaxed) & MODE_SYNC_OUTPUT) ? 16 : 250;
            int prc = poll(pfds, nfds, timeoutMs);
            if (!mRunning.load(std::memory_order_acquire)) break;
            if (prc < 0) {
                if (errno == EINTR) continue;
                break;
            }
            if (nfds == 2 && (pfds[1].revents & POLLIN)) {
                break;
            }
            if (prc == 0) {
                if (mModes.load(std::memory_order_relaxed) & MODE_SYNC_OUTPUT) {
                    mFrameDirty.store(true, std::memory_order_release);
                    notifySurfaceFromNative();
                }
                continue;
            }

            if (pfds[0].revents & (POLLIN | POLLERR | POLLHUP)) {
                ssize_t n = read(fd, buf, sizeof(buf));
                if (n <= 0) {
                    if (n < 0 && (errno == EINTR || errno == EAGAIN)) continue;
                    break;
                }
                bool isBurst = (n >= 8192);
                applyOryonSmartAffinity(isBurst);
                reply.clear();
                lock();
                processStream(buf, static_cast<size_t>(n), reply);
                // Batch-drain additional immediately available kernel PTY chunks under the same lock
                int maxBatches = isBurst ? 6 : 3;
                for (int b = 0; b < maxBatches; ++b) {
                    struct pollfd bpfd{fd, POLLIN, 0};
                    if (poll(&bpfd, 1, 0) <= 0 || !(bpfd.revents & POLLIN)) break;
                    ssize_t bn = read(fd, buf, sizeof(buf));
                    if (bn <= 0) break;
                    processStream(buf, static_cast<size_t>(bn), reply);
                }
                bool shouldWake = !(mModes.load(std::memory_order_relaxed) & MODE_SYNC_OUTPUT);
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
        mModes.fetch_and(~MODE_SYNC_OUTPUT, std::memory_order_relaxed);
        processStream(reinterpret_cast<const uint8_t*>(exitMsg), strlen(exitMsg), dummy);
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
    NeoTerminalEngine* engine,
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
        applyOryonSmartAffinity(true);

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

    if (pthread_create(&engine->mReaderThread, nullptr, &NeoTerminalEngine::readerThreadEntry, engine) == 0) {
        engine->mThreadStarted = true;
    }
    return true;
}

static void restartEngineIfExited(NeoTerminalEngine* engine, const char* nativeLibDir) noexcept {
    if (!engine || engine->mRunning.load(std::memory_order_acquire)) return;
    engine->stopSession();
    engine->lock();
    int r = engine->mRows;
    int c = engine->mCols;
    int cw = engine->mCellWidthPx;
    int ch = engine->mCellHeightPx;
    engine->mStarted = false;
    engine->unlock();
    startSessionProcess(engine, nativeLibDir, r, c, cw, ch);
}

static pthread_mutex_t gGlobalMutex = PTHREAD_MUTEX_INITIALIZER;
static std::vector<std::shared_ptr<NeoTerminalEngine>> gSessions;
static int gActiveIdx = -1;
static std::string gNativeLibDir;
static std::atomic<int> gBootstrapState{0};
static bool gCtrlArmed = false;
static bool gAltArmed  = false;

static std::shared_ptr<NeoTerminalEngine> activeEngineLocked() noexcept {
    if (gActiveIdx >= 0 && gActiveIdx < static_cast<int>(gSessions.size())) {
        return gSessions[static_cast<size_t>(gActiveIdx)];
    }
    return nullptr;
}

static std::shared_ptr<NeoTerminalEngine> getActiveEngineSafe() noexcept {
    pthread_mutex_lock(&gGlobalMutex);
    auto eng = activeEngineLocked();
    pthread_mutex_unlock(&gGlobalMutex);
    return eng;
}

static bool sendKeyCodeInternal(NeoTerminalEngine* engine, int keyCode, int metaState) noexcept {
    if (!engine) return false;
    bool appCursor = (engine->mModes.load(std::memory_order_relaxed) & MODE_APP_CURSOR_KEYS) != 0;
    bool shift = (metaState & AMETA_SHIFT_ON) != 0;
    bool alt   = (metaState & AMETA_ALT_ON) != 0;
    bool ctrl  = (metaState & AMETA_CTRL_ON) != 0;
    int mod    = 1 + (shift ? 1 : 0) + (alt ? 2 : 0) + (ctrl ? 4 : 0);

    char buf[32];
    const char* seq = nullptr;

    switch (keyCode) {
        case AKEYCODE_ENTER:
        case AKEYCODE_NUMPAD_ENTER: seq = alt ? "\x1b\r" : "\r"; break;
        case AKEYCODE_DEL: seq = alt ? "\x1b\x7f" : (ctrl ? "\x08" : "\x7f"); break;
        case AKEYCODE_FORWARD_DEL:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[3;%d~", mod); seq = buf; }
            else seq = "\x1b[3~";
            break;
        case AKEYCODE_INSERT:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[2;%d~", mod); seq = buf; }
            else seq = "\x1b[2~";
            break;
        case AKEYCODE_TAB: seq = shift ? "\x1b[Z" : "\t"; break;
        case AKEYCODE_ESCAPE: seq = "\x1b"; break;
        case AKEYCODE_DPAD_UP:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dA", mod); seq = buf; }
            else seq = appCursor ? "\x1bOA" : "\x1b[A";
            break;
        case AKEYCODE_DPAD_DOWN:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dB", mod); seq = buf; }
            else seq = appCursor ? "\x1bOB" : "\x1b[B";
            break;
        case AKEYCODE_DPAD_RIGHT:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dC", mod); seq = buf; }
            else seq = appCursor ? "\x1bOC" : "\x1b[C";
            break;
        case AKEYCODE_DPAD_LEFT:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dD", mod); seq = buf; }
            else seq = appCursor ? "\x1bOD" : "\x1b[D";
            break;
        case AKEYCODE_MOVE_HOME:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dH", mod); seq = buf; }
            else seq = appCursor ? "\x1bOH" : "\x1b[H";
            break;
        case AKEYCODE_MOVE_END:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[1;%dF", mod); seq = buf; }
            else seq = appCursor ? "\x1bOF" : "\x1b[F";
            break;
        case AKEYCODE_PAGE_UP:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[5;%d~", mod); seq = buf; }
            else seq = "\x1b[5~";
            break;
        case AKEYCODE_PAGE_DOWN:
            if (mod > 1) { snprintf(buf, sizeof(buf), "\x1b[6;%d~", mod); seq = buf; }
            else seq = "\x1b[6~";
            break;
        case AKEYCODE_F1:  seq = "\x1bOP"; break;
        case AKEYCODE_F2:  seq = "\x1bOQ"; break;
        case AKEYCODE_F3:  seq = "\x1bOR"; break;
        case AKEYCODE_F4:  seq = "\x1bOS"; break;
        case AKEYCODE_F5:  seq = "\x1b[15~"; break;
        case AKEYCODE_F6:  seq = "\x1b[17~"; break;
        case AKEYCODE_F7:  seq = "\x1b[18~"; break;
        case AKEYCODE_F8:  seq = "\x1b[19~"; break;
        case AKEYCODE_F9:  seq = "\x1b[20~"; break;
        case AKEYCODE_F10: seq = "\x1b[21~"; break;
        case AKEYCODE_F11: seq = "\x1b[23~"; break;
        case AKEYCODE_F12: seq = "\x1b[24~"; break;
        default: break;
    }

    if (seq) {
        engine->writeToPty(seq, strlen(seq));
        return true;
    }
    return false;
}

static void sendCodepointInternal(NeoTerminalEngine* engine, int codepoint, bool ctrlDown, bool altDown) noexcept {
    if (!engine) return;
    if (ctrlDown) {
        if (codepoint >= 'a' && codepoint <= 'z') codepoint = codepoint - 'a' + 1;
        else if (codepoint >= 'A' && codepoint <= 'Z') codepoint = codepoint - 'A' + 1;
        else if (codepoint == ' ' || codepoint == '2' || codepoint == '@') codepoint = 0;
        else if (codepoint == '[' || codepoint == '3') codepoint = 27;
        else if (codepoint == '\\' || codepoint == '4') codepoint = 28;
        else if (codepoint == ']' || codepoint == '5') codepoint = 29;
        else if (codepoint == '^' || codepoint == '6') codepoint = 30;
        else if (codepoint == '_' || codepoint == '/' || codepoint == '7') codepoint = 31;
        else if (codepoint == '8' || codepoint == '?') codepoint = 127;
    }
    std::string out;
    if (altDown) out.push_back('\x1b');
    appendUtf8(out, static_cast<uint32_t>(codepoint));
    engine->writeToPty(out.data(), out.size());
}

static void* bootstrapWorkerThread(void* /*arg*/) {
    bool extracted = false;
    struct stat bashSt{};
    struct stat realBashSt{};
    bool hasBash = (lstat("/data/data/com.mtermux/file/usr/bin/bash", &bashSt) == 0) ||
                   (lstat("/data/data/com.mtermux/file/usr/bin/.mtermux-real/bash", &realBashSt) == 0);
    bool hasDpkgStatus = (access("/data/data/com.mtermux/file/usr/var/lib/dpkg/status", R_OK) == 0);
    if ((!hasBash || !hasDpkgStatus) && blob_size > 0) {
        extracted = extractBootstrapInCpp26(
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
    auto engine = std::make_shared<NeoTerminalEngine>(rows, cols, gDefaultMaxScrollback, asRoot == JNI_TRUE);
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
    std::shared_ptr<NeoTerminalEngine> toClose;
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
    std::vector<std::shared_ptr<NeoTerminalEngine>> oldSessions;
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
    std::shared_ptr<NeoTerminalEngine> eng =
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
    bool d = eng && eng->mFrameDirty.exchange(false, std::memory_order_acq_rel);
    return d ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeOsc52Clipboard(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return nullptr;
    eng->lock();
    if (!eng->mOsc52Changed) {
        eng->unlock();
        return nullptr;
    }
    eng->mOsc52Changed = false;
    std::string clip = eng->mOsc52Clipboard;
    eng->unlock();
    return toJStringSafe(env, clip);
}

// ============================================================================
// ColorOS 17 Selection JNI Methods (C++26 Handle Geometry & Touch Dragging)
// ============================================================================
JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStartTextSelection(
    JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset, jint screenCol, jint screenRow) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->startSelectionAt(scrollOffset, screenCol, screenRow);
    }
}


JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeOnSelectionTouchPx(
    JNIEnv* /*env*/,
    jclass /*clazz*/,
    jint action,
    jint scrollOffset,
    jfloat touchX,
    jfloat touchY,
    jfloat cellW,
    jfloat cellH,
    jfloat viewW,
    jfloat viewH,
    jfloat radiusPx) {
    auto eng = getActiveEngineSafe();
    int res = 0;
    if (eng) {
        eng->lock();
        res = eng->onSelectionTouchLocked(action, scrollOffset, touchX, touchY, cellW, cellH, viewW, viewH, radiusPx);
        eng->unlock();
    }
    return res;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectionGeometryPx(
    JNIEnv* env,
    jclass /*clazz*/,
    jint scrollOffset,
    jfloat cellW,
    jfloat cellH,
    jfloat viewW,
    jfloat viewH,
    jfloat radiusPx,
    jfloatArray outGeom) {
    auto eng = getActiveEngineSafe();
    float geom[14] = {0};
    bool ok = false;
    if (eng) {
        eng->lock();
        ok = eng->computeSelectionGeometryLocked(scrollOffset, cellW, cellH, viewW, viewH, radiusPx, geom);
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
    bool stopped = eng && eng->stopSelection();
    return stopped ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsSelectingText(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return JNI_FALSE;
    eng->lock();
    bool active = eng->mSelActive;
    eng->unlock();
    return active ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSelectAll(JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->lock();
        int modes = eng->mModes.load(std::memory_order_relaxed);
        int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp<int>(scrollOffset, 0, eng->mScrollbackCount);
        eng->mSelActive = true;
        eng->mSelY1 = -clampedOffset;
        eng->mSelX1 = 0;
        eng->mSelY2 = eng->mRows - 1 - clampedOffset;
        eng->mSelX2 = eng->mCols - 1;
        eng->markAllDirtyLocked();
        eng->unlock();
    }
}


JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectedText(JNIEnv* env, jclass /*clazz*/) {
    auto engine = getActiveEngineSafe();
    if (!engine) return toJStringSafe(env, std::string(""));

    engine->lock();
    std::string out = engine->extractSelectedTextLocked();
    engine->unlock();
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

    std::shared_ptr<NeoTerminalEngine> eng;
    std::string libDir;
    int meta = 0;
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
        meta = (ctrl ? AMETA_CTRL_ON : 0) | (alt ? AMETA_ALT_ON : 0);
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
        if (label == "ESC") sendKeyCodeInternal(eng.get(), AKEYCODE_ESCAPE, meta);
        else if (label == "TAB") sendKeyCodeInternal(eng.get(), AKEYCODE_TAB, meta);
        else if (label == "ENTER" || label == "RET") sendKeyCodeInternal(eng.get(), AKEYCODE_ENTER, meta);
        else if (label == "BKSP") sendKeyCodeInternal(eng.get(), AKEYCODE_DEL, meta);
        else if (label == "DEL") sendKeyCodeInternal(eng.get(), AKEYCODE_FORWARD_DEL, meta);
        else if (label == "INS") sendKeyCodeInternal(eng.get(), AKEYCODE_INSERT, meta);
        else if (label == "▲" || label == "UP") sendKeyCodeInternal(eng.get(), AKEYCODE_DPAD_UP, meta);
        else if (label == "▼" || label == "DOWN") sendKeyCodeInternal(eng.get(), AKEYCODE_DPAD_DOWN, meta);
        else if (label == "◀" || label == "LEFT") sendKeyCodeInternal(eng.get(), AKEYCODE_DPAD_LEFT, meta);
        else if (label == "▶" || label == "RIGHT") sendKeyCodeInternal(eng.get(), AKEYCODE_DPAD_RIGHT, meta);
        else if (label == "HOME") sendKeyCodeInternal(eng.get(), AKEYCODE_MOVE_HOME, meta);
        else if (label == "END") sendKeyCodeInternal(eng.get(), AKEYCODE_MOVE_END, meta);
        else if (label == "PGUP") sendKeyCodeInternal(eng.get(), AKEYCODE_PAGE_UP, meta);
        else if (label == "PGDN") sendKeyCodeInternal(eng.get(), AKEYCODE_PAGE_DOWN, meta);
        else if (label == "F1") sendKeyCodeInternal(eng.get(), AKEYCODE_F1, meta);
        else if (label == "F2") sendKeyCodeInternal(eng.get(), AKEYCODE_F2, meta);
        else if (label == "F3") sendKeyCodeInternal(eng.get(), AKEYCODE_F3, meta);
        else if (label == "F4") sendKeyCodeInternal(eng.get(), AKEYCODE_F4, meta);
        else if (label == "F5") sendKeyCodeInternal(eng.get(), AKEYCODE_F5, meta);
        else if (label == "F6") sendKeyCodeInternal(eng.get(), AKEYCODE_F6, meta);
        else if (label == "F7") sendKeyCodeInternal(eng.get(), AKEYCODE_F7, meta);
        else if (label == "F8") sendKeyCodeInternal(eng.get(), AKEYCODE_F8, meta);
        else if (label == "F9") sendKeyCodeInternal(eng.get(), AKEYCODE_F9, meta);
        else if (label == "F10") sendKeyCodeInternal(eng.get(), AKEYCODE_F10, meta);
        else if (label == "F11") sendKeyCodeInternal(eng.get(), AKEYCODE_F11, meta);
        else if (label == "F12") sendKeyCodeInternal(eng.get(), AKEYCODE_F12, meta);
        else if (label == "SPACE" || label == "SPC") {
            sendCodepointInternal(eng.get(), ' ', ctrl, alt);
        } else if (label.rfind("CTRL+", 0) == 0 && label.size() > 5) {
            std::string sub = label.substr(5);
            if (sub == "SPACE" || sub == "SPC") {
                sendCodepointInternal(eng.get(), ' ', true, alt);
            } else {
                size_t consumed = 0;
                uint32_t cp = decodeFirstUtf8Codepoint(sub, consumed);
                sendCodepointInternal(eng.get(), static_cast<int>(cp), true, alt);
            }
        } else if (label.rfind("ALT+", 0) == 0 && label.size() > 4) {
            std::string sub = label.substr(4);
            if (sub == "BKSP" || sub == "DEL") {
                sendKeyCodeInternal(eng.get(), AKEYCODE_DEL, meta | AMETA_ALT_ON);
            } else {
                size_t consumed = 0;
                uint32_t cp = decodeFirstUtf8Codepoint(sub, consumed);
                sendCodepointInternal(eng.get(), static_cast<int>(cp), ctrl, true);
            }
        } else {
            std::string expanded;
            expanded.reserve(label.size());
            for (size_t i = 0; i < label.size(); ++i) {
                if (label[i] == '\\' && i + 1 < label.size()) {
                    char nx = label[i + 1];
                    if (nx == 'n' || nx == 'r') { expanded.push_back('\r'); ++i; continue; }
                    if (nx == 't') { expanded.push_back('\t'); ++i; continue; }
                    if (nx == 'e') { expanded.push_back('\x1b'); ++i; continue; }
                }
                expanded.push_back(label[i]);
            }
            size_t consumed = 0;
            uint32_t cp = decodeFirstUtf8Codepoint(expanded, consumed);
            sendCodepointInternal(eng.get(), static_cast<int>(cp), ctrl, alt);
            if (consumed < expanded.size()) {
                eng->writeToPty(expanded.data() + consumed, expanded.size() - consumed);
            }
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
        if ((engine->mModes.load(std::memory_order_relaxed) & MODE_BRACKETED_PASTE) != 0) {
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
    int modes = engine->mModes.load(std::memory_order_relaxed);
    if ((modes & MODE_MOUSE_TRACKING) == 0) return;
    if ((modes & MODE_MOUSE_SGR) != 0) {
        engine->lock();
        int maxC = engine->mCols;
        int maxR = engine->mRows;
        engine->unlock();
        int c = std::clamp<int>(col, 1, maxC);
        int r = std::clamp<int>(row, 1, maxR);
        char buf[48];
        snprintf(buf, sizeof(buf), "\x1b[<%d;%d;%d%c", button, c, r, pressed ? 'M' : 'm');
        engine->writeToPty(buf, strlen(buf));
    }
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetActiveScrollback(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return 0;
    eng->lock();
    int sb = (eng->mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) ? 0 : eng->mScrollbackCount;
    eng->unlock();
    return sb;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsRowDirty(JNIEnv* /*env*/, jclass /*clazz*/, jint screenRow) {
    auto eng = getActiveEngineSafe();
    bool dirty = false;
    if (eng) {
        eng->lock();
        if (screenRow >= 0 && screenRow < eng->mRows) {
            dirty = eng->activeGrid()[static_cast<size_t>(screenRow)].dirty;
        }
        eng->unlock();
    }
    return dirty ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeClearDirtyFlags(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (eng) {
        eng->lock();
        for (auto& r : eng->activeGrid()) r.dirty = false;
        eng->unlock();
    }
}

static int findPromptEndColOnRow(const Row& row, int cursorCol) noexcept {
    int maxC = std::min(cursorCol, static_cast<int>(row.cells.size()));
    int rowSize = static_cast<int>(row.cells.size());
    for (int c = 0; c < maxC; ++c) {
        if (row.cells[static_cast<size_t>(c)].codepoint == 0x203A) {
            return (c + 1 < rowSize && row.cells[static_cast<size_t>(c + 1)].codepoint == ' ')
                ? std::min(maxC, c + 2)
                : std::min(maxC, c + 1);
        }
    }
    for (int c = 0; c < maxC; ++c) {
        uint32_t cp = row.cells[static_cast<size_t>(c)].codepoint;
        if (cp == '$' || cp == '#' || cp == '>') {
            return (c + 1 < rowSize && row.cells[static_cast<size_t>(c + 1)].codepoint == ' ')
                ? std::min(maxC, c + 2)
                : std::min(maxC, c + 1);
        }
    }
    return 0;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackRowRender(
    JNIEnv* env,
    jclass /*clazz*/,
    jint scrollOffset,
    jint screenRow,
    jintArray outBgRuns,
    jintArray outGlyphs) {

    if (!outBgRuns || !outGlyphs) return 0;
    auto engine = getActiveEngineSafe();
    if (!engine) return 0;

    int maxBgRuns = static_cast<int>(env->GetArrayLength(outBgRuns)) / 3;
    int maxGlyphs = static_cast<int>(env->GetArrayLength(outGlyphs)) / 4;
    if (maxBgRuns <= 0 || maxGlyphs <= 0) return 0;

    engine->lock();
    int modes = engine->mModes.load(std::memory_order_relaxed);
    int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp<int>(scrollOffset, 0, engine->mScrollbackCount);
    int logicalY = screenRow - clampedOffset;
    if ((modes & MODE_ALT_SCREEN) ? (logicalY < 0 || logicalY >= engine->mRows)
                                  : (logicalY < -engine->mScrollbackCount || logicalY >= engine->mRows)) {
        engine->unlock();
        return 0;
    }
    const Row& row = engine->getRowByLogicalY(logicalY);
    int cols = std::min<int>(engine->mCols, static_cast<int>(row.cells.size()));

    auto* bgPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outBgRuns, nullptr));
    auto* glPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outGlyphs, nullptr));

    int bgCount = 0;
    int glCount = 0;

    if (bgPtr && glPtr) {
        const bool isCursorRow = (logicalY == engine->mCursorRow);
        const int promptEndCol = isCursorRow ? findPromptEndColOnRow(row, engine->mCursorCol) : 0;
        const int preDelStart = (isCursorRow && engine->mPreDeleteCount > 0)
            ? std::clamp(engine->mCursorCol - engine->mPreDeleteCount, promptEndCol, engine->mCursorCol)
            : -1;
        const int preDelEnd = (isCursorRow && engine->mPreDeleteCount > 0)
            ? engine->mCursorCol
            : -1;

        auto cellBgAt = [&](int c) -> uint32_t {
            if (engine->isLogicalCellSelected(logicalY, c)) return SELECTION_BG;
            if (c >= preDelStart && c < preDelEnd) return PREDELETE_BG;
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            return resolveBgColor(cell.fg, cell.bg, cell.flags);
        };

        int runStart = 0;
        while (runStart < cols && bgCount < maxBgRuns) {
            uint32_t bg = cellBgAt(runStart);
            int runEnd = runStart + 1;
            while (runEnd < cols && cellBgAt(runEnd) == bg) {
                runEnd++;
            }
            if (bg != DEFAULT_BG) {
                int base = bgCount * 3;
                bgPtr[base]     = runStart;
                bgPtr[base + 1] = runEnd;
                bgPtr[base + 2] = static_cast<jint>(bg);
                bgCount++;
            }
            runStart = runEnd;
        }

        for (int c = 0; c < cols && glCount < maxGlyphs; ++c) {
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            if (cell.codepoint <= ' ' || (cell.flags & (FLAG_INVISIBLE | FLAG_WIDE_TRAIL)) != 0) {
                continue;
            }
            uint32_t fg = engine->isLogicalCellSelected(logicalY, c)
                ? SELECTION_FG
                : ((c >= preDelStart && c < preDelEnd)
                    ? PREDELETE_FG
                    : resolveFgColor(cell.fg, cell.bg, cell.flags));

            if (!emitProceduralBoxOrBlockInCpp26(cell.codepoint, c, fg, glPtr, glCount, maxGlyphs)) {
                if (glCount < maxGlyphs) {
                    int base = glCount * 4;
                    glPtr[base]     = static_cast<jint>(cell.codepoint);
                    glPtr[base + 1] = c;
                    glPtr[base + 2] = static_cast<jint>(fg);
                    glPtr[base + 3] = static_cast<jint>(cell.flags);
                    glCount++;
                }
            }
        }
    }

    if (glPtr) env->ReleasePrimitiveArrayCritical(outGlyphs, glPtr, 0);
    if (bgPtr) env->ReleasePrimitiveArrayCritical(outBgRuns, bgPtr, 0);
    engine->unlock();

    return (bgCount << 16) | (glCount & 0xFFFF);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetDefaultCursorShape(JNIEnv* /*env*/, jclass /*clazz*/, jint shape) {
    pthread_mutex_lock(&gGlobalMutex);
    gDefaultCursorShape = std::clamp<int>(shape, 0, 2);
    for (auto& eng : gSessions) {
        if (eng) {
            eng->mCursorShape = gDefaultCursorShape;
            eng->markAllDirty();
        }
    }
    pthread_mutex_unlock(&gGlobalMutex);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetPreDeleteCount(JNIEnv* /*env*/, jclass /*clazz*/, jint count) {
    auto eng = getActiveEngineSafe();
    if (!eng) return;
    eng->lock();
    int maxDeletable = 0;
    if (eng->mCursorRow >= 0 && eng->mCursorRow < eng->mRows) {
        const Row& row = eng->activeGrid()[static_cast<size_t>(eng->mCursorRow)];
        int startC = findPromptEndColOnRow(row, eng->mCursorCol);
        maxDeletable = std::max(0, eng->mCursorCol - startC);
    }
    int clamped = std::clamp(static_cast<int>(count), 0, maxDeletable);
    if (eng->mPreDeleteCount != clamped) {
        eng->mPreDeleteCount = clamped;
        if (eng->mCursorRow >= 0 && eng->mCursorRow < eng->mRows) {
            eng->activeGrid()[static_cast<size_t>(eng->mCursorRow)].dirty = true;
        }
        eng->mFrameDirty.store(true, std::memory_order_release);
    }
    eng->unlock();
    notifySurfaceFromNative();
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInputLineBeforeCursor(JNIEnv* env, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    if (!eng) return toJStringSafe(env, std::string(""));
    std::string line;
    eng->lock();
    if (eng->mCursorRow >= 0 && eng->mCursorRow < eng->mRows) {
        const Row& row = eng->activeGrid()[static_cast<size_t>(eng->mCursorRow)];
        int maxC = std::min(eng->mCursorCol, static_cast<int>(row.cells.size()));
        int startC = findPromptEndColOnRow(row, eng->mCursorCol);
        for (int c = startC; c < maxC; ++c) {
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            if (cell.flags & FLAG_WIDE_TRAIL) continue;
            uint32_t cp = (cell.codepoint == 0) ? ' ' : cell.codepoint;
            appendUtf8(line, cp);
        }
    }
    eng->unlock();
    return toJStringSafe(env, line);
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
    std::string out = "'";
    for (char c : s) {
        if (c == '\'') out += "'\"'\"'";
        else out.push_back(c);
    }
    out.push_back('\'');
    return out;
}

static std::string trimCpp(const std::string& s) {
    size_t a = 0;
    while (a < s.size() && isspace(static_cast<unsigned char>(s[a]))) a++;
    size_t b = s.size();
    while (b > a && isspace(static_cast<unsigned char>(s[b - 1]))) b--;
    return s.substr(a, b - a);
}

static std::string normalizeForwardSpecCpp(const std::string& spec) {
    std::string t = trimCpp(spec);
    if (t.empty()) return "";
    int colons = 0;
    for (char c : t) {
        if (c == ':') colons++;
    }
    if (colons == 0) {
        // Port only (e.g. "54321") -> "8080:127.0.0.1:80"
        return t + ":127.0.0.1:" + t;
    } else if (colons == 1) {
        // "54321:80" -> "54321:127.0.0.1:80"
        size_t pos = t.find(':');
        return t.substr(0, pos) + ":127.0.0.1:" + t.substr(pos + 1);
    }
    return t;
}

static void appendForwardFlagsCpp(std::string& out, const char* flag, const std::string& rawList) {
    std::string cur;
    for (size_t i = 0; i <= rawList.size(); ++i) {
        char c = (i < rawList.size()) ? rawList[i] : ',';
        if (c == ',' || c == ';' || isspace(static_cast<unsigned char>(c))) {
            std::string norm = normalizeForwardSpecCpp(cur);
            if (!norm.empty()) {
                out += " ";
                out += flag;
                out += " ";
                out += shellEscapeSingleCpp(norm);
            }
            cur.clear();
        } else {
            cur.push_back(c);
        }
    }
}

// C++26 Secure SSH Key Stager: copies any key from /sdcard or custom path into ~/.ssh/ with strict 0600 permissions
[[nodiscard]] static std::string stagePrivateKeySecureCpp26(const std::string& rawInput) {
    std::string trimmed = trimCpp(rawInput);
    std::string sshDir = std::string(HOME_PATH) + "/.ssh";
    mkdirsRecursive(sshDir.c_str(), 0700);
    chmod(sshDir.c_str(), 0700);

    auto readFileBytes = [](const std::string& path, std::string& out) -> bool {
        int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC);
        if (fd < 0) return false;
        struct stat st{};
        if (fstat(fd, &st) != 0 || !S_ISREG(st.st_mode) || st.st_size <= 32 || st.st_size > 128 * 1024) {
            close(fd);
            return false;
        }
        out.resize(static_cast<size_t>(st.st_size));
        size_t total = 0;
        while (total < out.size()) {
            ssize_t r = read(fd, out.data() + total, out.size() - total);
            if (r <= 0) break;
            total += static_cast<size_t>(r);
        }
        close(fd);
        out.resize(total);
        return out.find("PRIVATE KEY") != std::string::npos;
    };

    std::string keyContent;
    std::string tag = "default";

    if (trimmed.find("-----BEGIN ") != std::string::npos && trimmed.find("PRIVATE KEY") != std::string::npos) {
        keyContent = trimmed;
        tag = "inline";
    } else {
        std::vector<std::string> candidates;
        if (!trimmed.empty()) {
            candidates.push_back(trimmed);
            size_t slash = trimmed.find_last_of("/\\");
            std::string base = (slash != std::string::npos) ? trimmed.substr(slash + 1) : trimmed;
            if (!base.empty()) {
                candidates.push_back(sshDir + "/" + base);
                candidates.push_back("/sdcard/Download/" + base);
                candidates.push_back("/sdcard/" + base);
                candidates.push_back("/storage/emulated/0/Download/" + base);
            }
        }
        candidates.push_back(sshDir + "/id_ed25519");
        candidates.push_back(sshDir + "/id_rsa");
        candidates.push_back("/sdcard/Download/id_ed25519");
        candidates.push_back("/sdcard/id_ed25519");

        for (const auto& cand : candidates) {
            if (readFileBytes(cand, keyContent)) {
                size_t slash = cand.find_last_of('/');
                tag = (slash != std::string::npos) ? cand.substr(slash + 1) : "id_ed25519";
                break;
            }
        }
    }

    if (keyContent.empty()) return "";

    // Normalize CRLF -> LF and ensure trailing newline required by OpenSSH libcrypto parser
    std::string normalized;
    normalized.reserve(keyContent.size() + 2);
    for (char c : keyContent) {
        if (c != '\r') normalized.push_back(c);
    }
    if (normalized.empty() || normalized.back() != '\n') {
        normalized.push_back('\n');
    }

    std::string safeTag;
    for (char c : tag) {
        if (isalnum(static_cast<unsigned char>(c)) || c == '_' || c == '-') safeTag.push_back(c);
    }
    if (safeTag.empty()) safeTag = "id_ed25519";

    std::string stagedPath = sshDir + "/.staged_" + safeTag;
    int fd = open(stagedPath.c_str(), O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0600);
    if (fd < 0) return "";
    writeAllFd(fd, normalized.data(), normalized.size());
    close(fd);
    chmod(stagedPath.c_str(), 0600);
    return stagedPath;
}

static std::string createOneShotAskPassEnvCpp(int authType, const std::string& secret) {
    if (authType != 0 || secret.empty()) return "";
    // If secret is actually a private key path or inline key, do not treat it as a password
    if (secret.find("PRIVATE KEY") != std::string::npos || secret.find("/id_") != std::string::npos) {
        return "";
    }
    mkdirsRecursive(TMP_PATH, 0700);
    std::string tmpl = std::string(TMP_PATH) + "/.ssh_ap_XXXXXX";
    std::vector<char> pathBuf(tmpl.begin(), tmpl.end());
    pathBuf.push_back('\0');
    int fd = mkstemp(pathBuf.data());
    if (fd < 0) return "";
    std::string askPath(pathBuf.data());
    (void)fchmod(fd, 0700);
    // Self-deleting one-shot askpass helper (0700, unique path per call)
    std::string script = "#!/system/bin/sh\n"
                         "rm -f -- \"$0\" 2>/dev/null || true\n"
                         "printf '%s\\n' " + shellEscapeSingleCpp(secret) + "\n";
    writeAllFd(fd, script.data(), script.size());
    close(fd);
    return "DISPLAY=:0 SSH_ASKPASS=" + shellEscapeSingleCpp(askPath) + " SSH_ASKPASS_REQUIRE=force ";
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePingHostMs(
    JNIEnv* env, jclass /*clazz*/, jstring jHost, jint port, jint timeoutMs) {
    std::string host = trimCpp(jstringToStdString(env, jHost));
    if (host.empty()) return -1;
    int targetPort = (port > 0 && port <= 65535) ? static_cast<int>(port) : 22;
    int maxWaitMs = std::clamp(static_cast<int>(timeoutMs), 200, 10000);

    char portStr[16];
    snprintf(portStr, sizeof(portStr), "%d", targetPort);

    struct addrinfo hints{};
    hints.ai_family = AF_UNSPEC;
    hints.ai_socktype = SOCK_STREAM;
    struct addrinfo* res = nullptr;
    if (getaddrinfo(host.c_str(), portStr, &hints, &res) != 0 || !res) {
        return -1;
    }

    // Happy Eyeballs (RFC 8305) concurrent low-latency TCP connect across candidate addresses
    std::vector<int> socks;
    std::vector<struct pollfd> pfds;
    struct timespec t0{}, t1{};
    clock_gettime(CLOCK_MONOTONIC, &t0);
    int rttMs = -1;

    for (struct addrinfo* rp = res; rp != nullptr && socks.size() < 6; rp = rp->ai_next) {
        int sock = socket(rp->ai_family, rp->ai_socktype | SOCK_NONBLOCK | SOCK_CLOEXEC, rp->ai_protocol);
        if (sock < 0) continue;

        int one = 1;
        setsockopt(sock, IPPROTO_TCP, TCP_NODELAY, &one, sizeof(one));
#ifdef TCP_QUICKACK
        setsockopt(sock, IPPROTO_TCP, TCP_QUICKACK, &one, sizeof(one));
#endif
        if (rp->ai_family == AF_INET) {
            int tos = IPTOS_LOWDELAY;
            setsockopt(sock, IPPROTO_IP, IP_TOS, &tos, sizeof(tos));
        }

        int rc = connect(sock, rp->ai_addr, rp->ai_addrlen);
        if (rc == 0) {
            clock_gettime(CLOCK_MONOTONIC, &t1);
            long long diffNs = (static_cast<long long>(t1.tv_sec - t0.tv_sec) * 1000000000LL) +
                               static_cast<long long>(t1.tv_nsec - t0.tv_nsec);
            rttMs = std::max(1, static_cast<int>((diffNs + 500000LL) / 1000000LL));
            close(sock);
            break;
        } else if (errno == EINPROGRESS) {
            socks.push_back(sock);
            pfds.push_back(pollfd{sock, POLLOUT, 0});
        } else {
            close(sock);
        }
    }

    if (rttMs < 0 && !pfds.empty()) {
        int pr = poll(pfds.data(), static_cast<nfds_t>(pfds.size()), maxWaitMs);
        if (pr > 0) {
            for (size_t i = 0; i < pfds.size(); ++i) {
                if (pfds[i].revents & POLLOUT) {
                    int soErr = 0;
                    socklen_t len = sizeof(soErr);
                    if (getsockopt(pfds[i].fd, SOL_SOCKET, SO_ERROR, &soErr, &len) == 0 && soErr == 0) {
                        clock_gettime(CLOCK_MONOTONIC, &t1);
                        long long diffNs = (static_cast<long long>(t1.tv_sec - t0.tv_sec) * 1000000000LL) +
                                           static_cast<long long>(t1.tv_nsec - t0.tv_nsec);
                        rttMs = std::max(1, static_cast<int>((diffNs + 500000LL) / 1000000LL));
                        break;
                    }
                }
            }
        }
    }
    for (int s : socks) close(s);

    freeaddrinfo(res);
    return rttMs;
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

    std::string host = trimCpp(jstringToStdString(env, jHost));
    std::string user = trimCpp(jstringToStdString(env, jUser));
    if (user.empty()) user = "root";
    int p = (port > 0 && port <= 65535) ? static_cast<int>(port) : 22;
    std::string secret = jstringToStdString(env, jSecret);
    std::string localFwds = trimCpp(jstringToStdString(env, jLocalFwds));
    std::string remoteFwds = trimCpp(jstringToStdString(env, jRemoteFwds));
    std::string dynamicPort = trimCpp(jstringToStdString(env, jDynamicPort));
    std::string jumpHost = trimCpp(jstringToStdString(env, jJumpHost));
    std::string customFlags = trimCpp(jstringToStdString(env, jCustomFlags));
    std::string startupCmd = trimCpp(jstringToStdString(env, jStartupCmd));

    std::string cmd;
    if (withAskPass) {
        cmd += createOneShotAskPassEnvCpp(static_cast<int>(authType), secret);
    }
    cmd += "ssh";
    if (p != 22) {
        cmd += " -p " + std::to_string(p);
    }
    if (ipv4Only) cmd += " -4";
    if (compression) cmd += " -C";
    if (forwardAgent || authType == 2) cmd += " -A";
    if (tunnelOnlyN) cmd += " -N";

    if (!localFwds.empty()) appendForwardFlagsCpp(cmd, "-L", localFwds);
    if (!remoteFwds.empty()) appendForwardFlagsCpp(cmd, "-R", remoteFwds);
    if (!dynamicPort.empty()) {
        cmd += " -D " + shellEscapeSingleCpp(dynamicPort);
    }
    if (!jumpHost.empty()) {
        cmd += " -J " + shellEscapeSingleCpp(jumpHost);
    }
    if (authType == 1 && !secret.empty()) {
        std::string trimmedKey = trimCpp(secret);
        std::string keyToUse = trimmedKey;
        if (withAskPass || trimmedKey.rfind("/sdcard", 0) == 0 || trimmedKey.rfind("/storage", 0) == 0 || access(trimmedKey.c_str(), R_OK) != 0) {
            std::string staged = stagePrivateKeySecureCpp26(trimmedKey);
            if (!staged.empty()) keyToUse = staged;
        }
        cmd += " -i " + shellEscapeSingleCpp(keyToUse);
    }
    if (keepAliveSec > 0) {
        cmd += " -o ServerAliveInterval=" + std::to_string(static_cast<int>(keepAliveSec));
        cmd += " -o ServerAliveCountMax=3";
    }
    if (!customFlags.empty()) {
        // Tokenize customFlags safely, stripping shell metacharacters and blocking ProxyCommand/LocalCommand
        std::string curTok;
        auto flushTok = [&]() {
            if (curTok.empty()) return;
            std::string lower = curTok;
            for (char& ch : lower) ch = static_cast<char>(tolower(static_cast<unsigned char>(ch)));
            if (lower.find("proxycommand") == std::string::npos &&
                lower.find("localcommand") == std::string::npos) {
                cmd += " " + shellEscapeSingleCpp(curTok);
            }
            curTok.clear();
        };
        for (char c : customFlags) {
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                flushTok();
            } else if (static_cast<unsigned char>(c) >= 0x20) {
                curTok.push_back(c);
            }
        }
        flushTok();
    }
    auto sanitizeTargetToken = [](const std::string& s) -> std::string {
        std::string out;
        out.reserve(s.size());
        for (unsigned char c : s) {
            if (c > 0x20 && c != 0x7F && c != ';' && c != '&' && c != '|' && c != '$' && c != '`' && c != '\'' && c != '"') {
                out.push_back(static_cast<char>(c));
            }
        }
        while (!out.empty() && out[0] == '-') out.erase(out.begin());
        return out;
    };
    std::string safeUser = sanitizeTargetToken(user);
    std::string safeHost = sanitizeTargetToken(host);
    if (safeUser.empty()) safeUser = "root";
    if (!tunnelOnlyN && !startupCmd.empty()) {
        cmd += " -t";
    }
    cmd += " -- " + shellEscapeSingleCpp(safeUser + "@" + safeHost);
    if (!tunnelOnlyN && !startupCmd.empty()) {
        cmd += " " + shellEscapeSingleCpp(startupCmd);
    }
    return toJStringSafe(env, cmd);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeParseSshCommand(
    JNIEnv* env, jclass /*clazz*/, jstring jRawCmd) {
    std::string raw = trimCpp(jstringToStdString(env, jRawCmd));
    std::vector<std::string> tokens;
    std::string cur;
    char quote = 0;
    for (size_t i = 0; i < raw.size(); ++i) {
        char c = raw[i];
        if (quote) {
            if (c == quote) quote = 0;
            else cur.push_back(c);
        } else if (c == '\'' || c == '"') {
            quote = c;
        } else if (isspace(static_cast<unsigned char>(c))) {
            if (!cur.empty()) { tokens.push_back(cur); cur.clear(); }
        } else {
            cur.push_back(c);
        }
    }
    if (!cur.empty()) tokens.push_back(cur);

    std::string host;
    std::string port = "22";
    std::string user = "root";
    std::string localFwds;
    std::string remoteFwds;
    std::string dynamicPort;
    std::string jumpHost;
    std::string keyPath;
    bool tunnelOnlyN = false;
    bool compression = false;
    bool forwardAgent = false;
    bool ipv4Only = false;
    std::string customFlags;

    for (size_t i = 0; i < tokens.size(); ++i) {
        const std::string& t = tokens[i];
        if (i == 0 && t == "ssh") continue;
        if (t == "-p" && i + 1 < tokens.size()) {
            port = tokens[++i];
        } else if (t == "-l" && i + 1 < tokens.size()) {
            user = tokens[++i];
        } else if (t == "-L" && i + 1 < tokens.size()) {
            if (!localFwds.empty()) localFwds += ", ";
            localFwds += normalizeForwardSpecCpp(tokens[++i]);
        } else if (t == "-R" && i + 1 < tokens.size()) {
            if (!remoteFwds.empty()) remoteFwds += ", ";
            remoteFwds += normalizeForwardSpecCpp(tokens[++i]);
        } else if (t == "-D" && i + 1 < tokens.size()) {
            dynamicPort = tokens[++i];
        } else if (t == "-J" && i + 1 < tokens.size()) {
            jumpHost = tokens[++i];
        } else if (t == "-i" && i + 1 < tokens.size()) {
            keyPath = tokens[++i];
        } else if (t == "-N") {
            tunnelOnlyN = true;
        } else if (t == "-C") {
            compression = true;
        } else if (t == "-A") {
            forwardAgent = true;
        } else if (t == "-4") {
            ipv4Only = true;
        } else if (!t.empty() && t[0] != '-' && host.empty()) {
            size_t atPos = t.find('@');
            if (atPos != std::string::npos) {
                user = t.substr(0, atPos);
                host = t.substr(atPos + 1);
            } else {
                host = t;
            }
            size_t colonPos = host.find(':');
            if (colonPos != std::string::npos && port == "22") {
                port = host.substr(colonPos + 1);
                host = host.substr(0, colonPos);
            }
        } else {
            if (!customFlags.empty()) customFlags += " ";
            customFlags += t;
        }
    }

    std::string out = host + "\t" + port + "\t" + user + "\t" + localFwds + "\t" +
                      remoteFwds + "\t" + dynamicPort + "\t" + jumpHost + "\t" +
                      keyPath + "\t" + (tunnelOnlyN ? "1" : "0") + "\t" +
                      (compression ? "1" : "0") + "\t" + (forwardAgent ? "1" : "0") + "\t" +
                      (ipv4Only ? "1" : "0") + "\t" + customFlags;
    return toJStringSafe(env, out);
}

static const char* resolveRootSuBinaryCpp26() noexcept {
    static const char* const suBins[] = {
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/debug_ramdisk/su",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/data/com.mtermux/file/usr/bin/su"
    };
    for (const char* p : suBins) {
        if (access(p, X_OK) == 0) return p;
    }
    return "/system/bin/su";
}

static pthread_mutex_t gRootDaemonMutex = PTHREAD_MUTEX_INITIALIZER;
static pid_t gRootDaemonPid = -1;
static int gRootDaemonInFd = -1;
static int gRootDaemonOutFd = -1;
static uint32_t gRootDaemonSeq = 1;

static void closeRootDaemonLockedCpp26() noexcept {
    if (gRootDaemonInFd >= 0) {
        close(gRootDaemonInFd);
        gRootDaemonInFd = -1;
    }
    if (gRootDaemonOutFd >= 0) {
        close(gRootDaemonOutFd);
        gRootDaemonOutFd = -1;
    }
    if (gRootDaemonPid > 0) {
        kill(-gRootDaemonPid, SIGKILL);
        kill(gRootDaemonPid, SIGKILL);
        int st = 0;
        while (waitpid(gRootDaemonPid, &st, 0) < 0 && errno == EINTR) {}
        gRootDaemonPid = -1;
    }
}

static bool ensureRootDaemonStartedLockedCpp26() noexcept {
    if (gRootDaemonPid > 0 && gRootDaemonInFd >= 0 && gRootDaemonOutFd >= 0) {
        int st = 0;
        pid_t w = waitpid(gRootDaemonPid, &st, WNOHANG);
        if (w == 0) return true;
        closeRootDaemonLockedCpp26();
    }

    const char* suBin = resolveRootSuBinaryCpp26();
    int inPipe[2];
    int outPipe[2];
    if (pipe2(inPipe, O_CLOEXEC) != 0) return false;
    if (pipe2(outPipe, O_CLOEXEC | O_NONBLOCK) != 0) {
        close(inPipe[0]);
        close(inPipe[1]);
        return false;
    }

    pid_t pid = fork();
    if (pid < 0) {
        close(inPipe[0]);
        close(inPipe[1]);
        close(outPipe[0]);
        close(outPipe[1]);
        return false;
    }
    if (pid == 0) {
        setsid();
        close(inPipe[1]);
        close(outPipe[0]);
        dup2(inPipe[0], STDIN_FILENO);
        close(inPipe[0]);

        int fl = fcntl(outPipe[1], F_GETFL, 0);
        if (fl >= 0) fcntl(outPipe[1], F_SETFL, fl & ~O_NONBLOCK);
        dup2(outPipe[1], STDOUT_FILENO);
        close(outPipe[1]);

        int devNull = open("/dev/null", O_WRONLY);
        if (devNull >= 0) {
            dup2(devNull, STDERR_FILENO);
            if (devNull > 2) close(devNull);
        }
        unsetenv("LD_PRELOAD");
        bool useMountMaster = (strstr(suBin, "/ksu/") != nullptr ||
                               strstr(suBin, "/ap/") != nullptr ||
                               strstr(suBin, "/debug_ramdisk/") != nullptr ||
                               strstr(suBin, "/sbin/") != nullptr);
        if (useMountMaster) {
            execl(suBin, "su", "--mount-master", static_cast<char*>(nullptr));
        }
        execl(suBin, "su", static_cast<char*>(nullptr));
        _exit(127);
    }

    close(inPipe[0]);
    close(outPipe[1]);
    gRootDaemonPid = pid;
    gRootDaemonInFd = inPipe[1];
    gRootDaemonOutFd = outPipe[0];

    std::string initCmd =
        "if [ \"$(readlink /proc/1/ns/mnt 2>/dev/null)\" != \"$(readlink /proc/self/ns/mnt 2>/dev/null)\" ]; then "
        "if command -v nsenter >/dev/null 2>&1; then exec nsenter -t 1 -m -- /system/bin/sh; "
        "elif [ -x /system/bin/toybox ]; then exec /system/bin/toybox nsenter -t 1 -m -- /system/bin/sh; fi; fi\n"
        "export PATH=\"" + std::string(BIN_PATH) + ":/system/bin:/system/xbin:/sbin:$PATH\"\n";
    ssize_t wr = write(gRootDaemonInFd, initCmd.data(), initCmd.size());
    (void)wr;
    return true;
}

static bool execRootShellCommandCpp26(const std::string& shellCmd, std::string& outStdout, int timeoutMs = 6000) noexcept {
    outStdout.clear();
    pthread_mutex_lock(&gRootDaemonMutex);
    if (!ensureRootDaemonStartedLockedCpp26()) {
        pthread_mutex_unlock(&gRootDaemonMutex);
        return false;
    }

    uint32_t seq = ++gRootDaemonSeq;
    uint64_t rnd = static_cast<uint64_t>(seq) ^ static_cast<uint64_t>(getpid());
    {
        int ufd = open("/dev/urandom", O_RDONLY | O_CLOEXEC);
        if (ufd >= 0) {
            uint64_t rtmp = 0;
            if (read(ufd, &rtmp, sizeof(rtmp)) == static_cast<ssize_t>(sizeof(rtmp))) rnd = rtmp;
            close(ufd);
        }
    }
    char tokHex[24];
    snprintf(tokHex, sizeof(tokHex), "%016llx", static_cast<unsigned long long>(rnd));
    std::string startMarker = std::string("__R_B_") + tokHex + "__";
    std::string endPrefix = std::string("__R_E_") + tokHex + "__:";

    std::string payload = "printf '" + startMarker + "\\n'; /system/bin/sh -c " +
        shellEscapeSingleCpp(shellCmd) + " 2>/dev/null; printf '\\n" + endPrefix + "%d\\n' $?\n";

    size_t totalWritten = 0;
    while (totalWritten < payload.size()) {
        ssize_t w = write(gRootDaemonInFd, payload.data() + totalWritten, payload.size() - totalWritten);
        if (w <= 0) {
            if (errno == EINTR) continue;
            closeRootDaemonLockedCpp26();
            pthread_mutex_unlock(&gRootDaemonMutex);
            return false;
        }
        totalWritten += static_cast<size_t>(w);
    }

    std::string rawBuf;
    rawBuf.reserve(16384);
    char buf[16384];
    struct pollfd pfd{gRootDaemonOutFd, POLLIN | POLLERR | POLLHUP, 0};
    int elapsed = 0;
    int exitCode = -1;
    bool foundEnd = false;

    while (elapsed < timeoutMs) {
        int pr = poll(&pfd, 1, 15);
        if (pr < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (pr == 0) {
            elapsed += 15;
            continue;
        }
        if (pfd.revents & (POLLIN | POLLERR | POLLHUP)) {
            ssize_t n = read(gRootDaemonOutFd, buf, sizeof(buf));
            if (n > 0) {
                rawBuf.append(buf, static_cast<size_t>(n));
                size_t endPos = rawBuf.find(endPrefix);
                if (endPos != std::string::npos) {
                    size_t nlPos = rawBuf.find('\n', endPos);
                    if (nlPos != std::string::npos) {
                        std::string codeStr = rawBuf.substr(endPos + endPrefix.size(), nlPos - (endPos + endPrefix.size()));
                        exitCode = atoi(codeStr.c_str());
                        size_t startPos = rawBuf.find(startMarker + "\n");
                        size_t contentStart = (startPos != std::string::npos) ? (startPos + startMarker.size() + 1) : 0;
                        if (endPos > contentStart) {
                            outStdout.assign(rawBuf, contentStart, endPos - contentStart);
                            if (!outStdout.empty() && outStdout.back() == '\n') {
                                outStdout.pop_back();
                            }
                        }
                        foundEnd = true;
                        break;
                    }
                }
                if (rawBuf.size() > 2 * 1024 * 1024) break;
            } else if (n == 0 || (errno != EAGAIN && errno != EINTR)) {
                break;
            }
        }
    }

    if (!foundEnd) {
        closeRootDaemonLockedCpp26();
        pthread_mutex_unlock(&gRootDaemonMutex);
        return false;
    }
    pthread_mutex_unlock(&gRootDaemonMutex);
    return (exitCode == 0);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeExecLocalRootCmd(
    JNIEnv* env, jclass /*clazz*/, jstring jShellCmd) {
    std::string cmd = jstringToStdString(env, jShellCmd);
    std::string out;
    bool ok = execRootShellCommandCpp26(cmd, out, 10000);
    std::string res = (ok ? "OK\n" : "ERR\n") + out;
    return toJStringSafe(env, res);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeListLocalDir(
    JNIEnv* env, jclass /*clazz*/, jstring jDirPath, jboolean showHidden, jstring jSearchQuery) {
    std::string dirPath = jstringToStdString(env, jDirPath);
    if (dirPath.empty()) dirPath = "/";
    std::string query = trimCpp(jstringToStdString(env, jSearchQuery));
    for (char& c : query) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));

    struct LocalEntry {
        std::string name;
        std::string lowerName;
        std::string fullPath;
        bool isDir;
        long long sizeBytes;
        long long mtimeMs;
        std::string perms;
    };
    std::vector<LocalEntry> entries;

    DIR* dir = opendir(dirPath.c_str());
    if (dir != nullptr) {
        struct dirent* de;
        while ((de = readdir(dir)) != nullptr) {
            const char* n = de->d_name;
            if (strcmp(n, ".") == 0 || strcmp(n, "..") == 0) continue;
            if (!showHidden && n[0] == '.' && query.empty()) continue;

            std::string nameStr(n);
            std::string lowerStr = nameStr;
            for (char& c : lowerStr) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
            if (!query.empty() && lowerStr.find(query) == std::string::npos) continue;

            std::string full = (dirPath == "/") ? ("/" + nameStr) : (dirPath + "/" + nameStr);
            struct stat st{};
            if (stat(full.c_str(), &st) != 0) {
                if (lstat(full.c_str(), &st) != 0) continue;
            }
            LocalEntry item{};
            item.name = std::move(nameStr);
            item.lowerName = std::move(lowerStr);
            item.fullPath = std::move(full);
            item.isDir = S_ISDIR(st.st_mode);
            item.sizeBytes = item.isDir ? 0LL : static_cast<long long>(st.st_size);
            item.mtimeMs = static_cast<long long>(st.st_mtime) * 1000LL;
            char pbuf[11];
            pbuf[0] = item.isDir ? 'd' : (S_ISLNK(st.st_mode) ? 'l' : '-');
            pbuf[1] = (st.st_mode & S_IRUSR) ? 'r' : '-';
            pbuf[2] = (st.st_mode & S_IWUSR) ? 'w' : '-';
            pbuf[3] = (st.st_mode & S_IXUSR) ? 'x' : '-';
            pbuf[4] = (st.st_mode & S_IRGRP) ? 'r' : '-';
            pbuf[5] = (st.st_mode & S_IWGRP) ? 'w' : '-';
            pbuf[6] = (st.st_mode & S_IXGRP) ? 'x' : '-';
            pbuf[7] = (st.st_mode & S_IROTH) ? 'r' : '-';
            pbuf[8] = (st.st_mode & S_IWOTH) ? 'w' : '-';
            pbuf[9] = (st.st_mode & S_IXOTH) ? 'x' : '-';
            pbuf[10] = '\0';
            item.perms = pbuf;
            entries.push_back(std::move(item));
        }
        closedir(dir);
    }

    // If directory could not be read by unprivileged app UID (e.g. /, /data, /data/adb, /system),
    // automatically use root `su -c` fallback so root users can browse all system directories!
    if (dir == nullptr || (entries.empty() && (dirPath == "/" || dirPath.rfind("/data", 0) == 0 || dirPath.rfind("/system", 0) == 0))) {
        std::string pattern = showHidden ? "* .*" : "*";
        std::string rootScript = "cd -- " + shellEscapeSingleCpp(dirPath) + " 2>/dev/null && { stat -L -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; stat -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; }; true";
        std::string rootOut;
        if (execRootShellCommandCpp26(rootScript, rootOut, 6000) && !rootOut.empty()) {
            entries.clear();
            std::vector<std::string> seenNames;
            std::string_view sv(rootOut);
            size_t pos = 0;
            while (pos < sv.size()) {
                size_t nl = sv.find('\n', pos);
                if (nl == std::string_view::npos) nl = sv.size();
                std::string_view line = sv.substr(pos, nl - pos);
                pos = nl + 1;
                if (!line.empty() && line.back() == '\r') line.remove_suffix(1);
                if (line.rfind("@@E@@", 0) != 0) continue;
                line.remove_prefix(5);

                size_t p1 = line.find('|');
                if (p1 == std::string_view::npos) continue;
                size_t p2 = line.find('|', p1 + 1);
                if (p2 == std::string_view::npos) continue;
                size_t p3 = line.find('|', p2 + 1);
                if (p3 == std::string_view::npos) continue;
                size_t p4 = line.find('|', p3 + 1);
                if (p4 == std::string_view::npos) continue;

                std::string fType(line.substr(0, p1));
                for (char& c : fType) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
                long long sz = atoll(std::string(line.substr(p1 + 1, p2 - (p1 + 1))).c_str());
                long long mtSec = atoll(std::string(line.substr(p2 + 1, p3 - (p2 + 1))).c_str());
                std::string pm(line.substr(p3 + 1, p4 - (p3 + 1)));
                std::string nameStr(line.substr(p4 + 1));
                if (nameStr.rfind("./", 0) == 0) nameStr.erase(0, 2);
                if (nameStr.empty() || nameStr == "." || nameStr == ".." || nameStr == "*") continue;
                if (std::find(seenNames.begin(), seenNames.end(), nameStr) != seenNames.end()) continue;
                seenNames.push_back(nameStr);

                std::string lowerStr = nameStr;
                for (char& c : lowerStr) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
                if (!query.empty() && lowerStr.find(query) == std::string::npos) continue;

                bool isDir = (fType.find("dir") != std::string::npos) || (!pm.empty() && pm[0] == 'd');
                std::string full = (dirPath == "/") ? ("/" + nameStr) : (dirPath + "/" + nameStr);
                entries.push_back(LocalEntry{
                    std::move(nameStr),
                    std::move(lowerStr),
                    std::move(full),
                    isDir,
                    isDir ? 0LL : sz,
                    mtSec * 1000LL,
                    std::move(pm)
                });
            }
        }
    }

    std::sort(entries.begin(), entries.end(), [](const LocalEntry& a, const LocalEntry& b) {
        if (a.isDir != b.isDir) return a.isDir > b.isDir;
        return a.lowerName < b.lowerName;
    });

    std::string out;
    out.reserve(entries.size() * 64);
    for (const auto& e : entries) {
        out += e.name;
        out.push_back('\t');
        out += e.fullPath;
        out.push_back('\t');
        out += (e.isDir ? "1\t" : "0\t");
        out += std::to_string(e.sizeBytes);
        out.push_back('\t');
        out += std::to_string(e.mtimeMs);
        out.push_back('\t');
        out += e.perms;
        out.push_back('\n');
    }
    return toJStringSafe(env, out);
}

static bool runRemoteSftpCommandInternalCpp26(
    const std::string& host,
    int port,
    const std::string& user,
    int authType,
    const std::string& secret,
    const std::string& jumpHost,
    const std::string& remoteSh,
    std::string& outResult) noexcept {

    std::string sshBin = std::string(BIN_PATH) + "/ssh";
    if (access(sshBin.c_str(), R_OK) != 0) {
        outResult = "Бинарный файл ssh ещё не готов. Подождите завершения распаковки окружения или выполните pkg install -y openssh";
        return false;
    }

    std::string cleanUser = user.empty() ? "root" : user;
    int p = (port > 0 && port <= 65535) ? port : 22;

    mkdirsRecursive(TMP_PATH, 0700);
    std::string sshDir = std::string(HOME_PATH) + "/.ssh";
    mkdirsRecursive(sshDir.c_str(), 0700);
    chmod(sshDir.c_str(), 0700);

    std::string stagedKey = stagePrivateKeySecureCpp26(authType == 1 ? secret : "");
    std::string askPassPrefix = createOneShotAskPassEnvCpp(authType, secret);
    std::string muxPath = std::string(TMP_PATH) + "/.m_%C";

    std::string knownHostsPath = sshDir + "/known_hosts";
    std::string sshArgs = "-p " + std::to_string(p) +
        " -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=" + shellEscapeSingleCpp(knownHostsPath) + " -o LogLevel=ERROR"
        " -o ConnectTimeout=8 -o ControlMaster=auto -o ControlPath=" + shellEscapeSingleCpp(muxPath) +
        " -o ControlPersist=900 -o IPQoS=lowdelay -o TCPKeepAlive=yes"
        " -o ServerAliveInterval=15 -o ServerAliveCountMax=3";

    if (authType != 0 || askPassPrefix.empty()) {
        sshArgs += " -o BatchMode=yes";
    } else {
        sshArgs += " -o NumberOfPasswordPrompts=1";
    }
    if (authType == 2) sshArgs += " -A";
    if (!stagedKey.empty()) {
        sshArgs += " -i " + shellEscapeSingleCpp(stagedKey);
    } else if (authType == 1 && !secret.empty()) {
        sshArgs += " -i " + shellEscapeSingleCpp(trimCpp(secret));
    }
    if (!jumpHost.empty()) {
        sshArgs += " -J " + shellEscapeSingleCpp(jumpHost);
    }

    std::string redirectSo = std::string(LIB_PATH) + "/libmtermux-redirect.so";
    std::string fullShellLine =
        "export PATH=\"" + std::string(BIN_PATH) + ":$PATH\"; "
        "export LD_LIBRARY_PATH=\"" + std::string(LIB_PATH) + "\"; "
        "export HOME=\"" + std::string(HOME_PATH) + "\"; ";
    if (access(redirectSo.c_str(), R_OK) == 0) {
        fullShellLine += "export LD_PRELOAD=\"" + redirectSo + "\"; ";
    }
    fullShellLine += askPassPrefix + shellEscapeSingleCpp(sshBin) + " " + sshArgs + " -- " +
                     shellEscapeSingleCpp(cleanUser + "@" + host) + " " +
                     shellEscapeSingleCpp(remoteSh);

    int outPipe[2];
    int errPipe[2];
    if (pipe2(outPipe, O_CLOEXEC | O_NONBLOCK) != 0) {
        outResult = "Не удалось создать канал pipe()";
        return false;
    }
    if (pipe2(errPipe, O_CLOEXEC | O_NONBLOCK) != 0) {
        close(outPipe[0]);
        close(outPipe[1]);
        outResult = "Не удалось создать канал stderr pipe()";
        return false;
    }

    std::string shBin = std::string(BIN_PATH) + "/sh";
    if (access(shBin.c_str(), R_OK) != 0) shBin = "/system/bin/sh";

    pid_t pid = fork();
    if (pid < 0) {
        close(outPipe[0]); close(outPipe[1]);
        close(errPipe[0]); close(errPipe[1]);
        outResult = "Ошибка fork()";
        return false;
    }
    if (pid == 0) {
        setsid();
        close(outPipe[0]);
        close(errPipe[0]);
        int devNull = open("/dev/null", O_RDONLY);
        if (devNull >= 0) {
            dup2(devNull, STDIN_FILENO);
            if (devNull > 2) close(devNull);
        }
        int fOut = fcntl(outPipe[1], F_GETFL, 0);
        if (fOut >= 0) fcntl(outPipe[1], F_SETFL, fOut & ~O_NONBLOCK);
        int fErr = fcntl(errPipe[1], F_GETFL, 0);
        if (fErr >= 0) fcntl(errPipe[1], F_SETFL, fErr & ~O_NONBLOCK);
        dup2(outPipe[1], STDOUT_FILENO);
        dup2(errPipe[1], STDERR_FILENO);
        close(outPipe[1]);
        close(errPipe[1]);

        std::string pathEnv = std::string(BIN_PATH) + ":" + std::string(BIN_PATH) + "/applets:/system/bin:/system/xbin:/sbin";
        setenv("HOME", HOME_PATH, 1);
        setenv("PREFIX", PREFIX_PATH, 1);
        setenv("TMPDIR", TMP_PATH, 1);
        setenv("TMP", TMP_PATH, 1);
        setenv("PATH", pathEnv.c_str(), 1);
        setenv("LD_LIBRARY_PATH", LIB_PATH, 1);
        if (access(redirectSo.c_str(), R_OK) == 0) {
            setenv("LD_PRELOAD", redirectSo.c_str(), 1);
        }

        if (access(shBin.c_str(), R_OK) == 0) {
            execl(shBin.c_str(), "sh", "-c", fullShellLine.c_str(), static_cast<char*>(nullptr));
            execl("/system/bin/linker64", "/system/bin/linker64", shBin.c_str(), "-c", fullShellLine.c_str(), static_cast<char*>(nullptr));
        }
        execl("/system/bin/sh", "sh", "-c", fullShellLine.c_str(), static_cast<char*>(nullptr));
        _exit(127);
    }

    close(outPipe[1]);
    close(errPipe[1]);

    std::string stdOutStr;
    std::string stdErrStr;
    stdOutStr.reserve(16384);
    char buf[16384];

    struct pollfd pfds[2] = {
        {outPipe[0], POLLIN | POLLERR | POLLHUP, 0},
        {errPipe[0], POLLIN | POLLERR | POLLHUP, 0}
    };
    bool outOpen = true;
    bool errOpen = true;
    int elapsedMs = 0;
    constexpr int kMaxWaitMs = 14000;

    while ((outOpen || errOpen) && elapsedMs < kMaxWaitMs) {
        pfds[0].fd = outOpen ? outPipe[0] : -1;
        pfds[1].fd = errOpen ? errPipe[0] : -1;
        int pr = poll(pfds, 2, 200);
        if (pr < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (pr == 0) {
            elapsedMs += 200;
            continue;
        }
        if (outOpen && (pfds[0].revents & (POLLIN | POLLERR | POLLHUP))) {
            ssize_t n = read(outPipe[0], buf, sizeof(buf));
            if (n > 0) {
                stdOutStr.append(buf, static_cast<size_t>(n));
                if (stdOutStr.size() > 2 * 1024 * 1024) outOpen = false;
            } else if (n == 0 || (errno != EAGAIN && errno != EINTR)) {
                outOpen = false;
            }
        }
        if (errOpen && (pfds[1].revents & (POLLIN | POLLERR | POLLHUP))) {
            ssize_t n = read(errPipe[0], buf, sizeof(buf));
            if (n > 0) {
                stdErrStr.append(buf, static_cast<size_t>(n));
                if (stdErrStr.size() > 65536) errOpen = false;
            } else if (n == 0 || (errno != EAGAIN && errno != EINTR)) {
                errOpen = false;
            }
        }
    }
    close(outPipe[0]);
    close(errPipe[0]);

    int status = 0;
    if (elapsedMs >= kMaxWaitMs) {
        kill(-pid, SIGKILL);
        kill(pid, SIGKILL);
    }
    while (waitpid(pid, &status, 0) < 0) {
        if (errno != EINTR) break;
    }
    bool ok = WIFEXITED(status) && (WEXITSTATUS(status) == 0);
    if (ok) {
        outResult = std::move(stdOutStr);
        return true;
    } else {
        std::string errMsg = trimCpp(stdErrStr);
        if (errMsg.empty()) errMsg = trimCpp(stdOutStr);
        if (errMsg.empty()) errMsg = "SSH exit code " + std::to_string(WIFEXITED(status) ? WEXITSTATUS(status) : -1);
        outResult = std::move(errMsg);
        return false;
    }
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
    bool ok = runRemoteSftpCommandInternalCpp26(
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

    std::string host = trimCpp(jstringToStdString(env, jHost));
    std::string user = trimCpp(jstringToStdString(env, jUser));
    std::string secret = jstringToStdString(env, jSecret);
    std::string jumpHost = trimCpp(jstringToStdString(env, jJumpHost));
    std::string remoteDir = trimCpp(jstringToStdString(env, jRemoteDir));
    if (remoteDir.empty()) remoteDir = "/";
    std::string query = trimCpp(jstringToStdString(env, jSearchQuery));
    for (char& c : query) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));

    // Build POSIX-compliant remote listing wrapped in /bin/sh -c WITHOUT subshell around `cd`!
    // Uses fast single-pass batch `stat -L -c` first (1 process for the whole directory!), with fallback loop for BSD/BusyBox.
    std::string pattern = showHidden ? "* .*" : "*";
    std::string innerPosixScript =
        "if ! cd -- " + shellEscapeSingleCpp(remoteDir) + " 2>/dev/null; then cd -- \"$HOME\" 2>/dev/null || cd /; fi; "
        "printf '@@PWD@@%s\\n' \"$(pwd)\"; "
        "if stat -c '%F' . >/dev/null 2>&1; then "
        "stat -L -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; "
        "stat -c '@@E@@%F|%s|%Y|%A|%n' -- " + pattern + " 2>/dev/null; "
        "else "
        "for f in " + pattern + "; do " +
        std::string(R"sh([ "$f" = "." ] || [ "$f" = ".." ] || [ "$f" = "*" ] || [ "$f" = ".*" ] && continue; [ -e "$f" ] || [ -L "$f" ] || continue; stat -L -f '@@E@@%HT|%z|%m|%Sp|%N' -- "$f" 2>/dev/null || stat -f '@@E@@%HT|%z|%m|%Sp|%N' -- "$f" 2>/dev/null || (if [ -d "$f" ]; then printf '@@E@@directory|0|0|drwxr-xr-x|%s\n' "$f"; else printf '@@E@@file|0|0|-rw-r--r--|%s\n' "$f"; fi); done; )sh") +
        "fi; true";
    std::string remoteScript = "sh -c " + shellEscapeSingleCpp(innerPosixScript);

    std::string rawOut;
    if (!runRemoteSftpCommandInternalCpp26(
            host, static_cast<int>(port), user, static_cast<int>(authType), secret, jumpHost, remoteScript, rawOut)) {
        std::string errOut = "ERR\n" + rawOut;
        return toJStringSafe(env, errOut);
    }

    struct RemoteItem {
        std::string name;
        std::string lowerName;
        std::string fullPath;
        bool isDir;
        long long sizeBytes;
        long long mtimeMs;
        std::string perms;
    };
    std::vector<RemoteItem> items;
    std::string resolvedPwd = remoteDir;

    std::string_view sv(rawOut);
    size_t pos = 0;
    while (pos < sv.size()) {
        size_t nl = sv.find('\n', pos);
        if (nl == std::string_view::npos) nl = sv.size();
        std::string_view line = sv.substr(pos, nl - pos);
        pos = nl + 1;
        if (!line.empty() && line.back() == '\r') line.remove_suffix(1);

        if (line.rfind("@@PWD@@", 0) == 0) {
            std::string pwdCand = trimCpp(std::string(line.substr(7)));
            if (!pwdCand.empty()) resolvedPwd = std::move(pwdCand);
            continue;
        }
        if (line.rfind("@@E@@", 0) != 0) continue;
        line.remove_prefix(5);

        size_t p1 = line.find('|');
        if (p1 == std::string_view::npos) continue;
        size_t p2 = line.find('|', p1 + 1);
        if (p2 == std::string_view::npos) continue;
        size_t p3 = line.find('|', p2 + 1);
        if (p3 == std::string_view::npos) continue;
        size_t p4 = line.find('|', p3 + 1);
        if (p4 == std::string_view::npos) continue;

        std::string fType(line.substr(0, p1));
        for (char& c : fType) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
        long long sz = atoll(std::string(line.substr(p1 + 1, p2 - (p1 + 1))).c_str());
        long long mtSec = atoll(std::string(line.substr(p2 + 1, p3 - (p2 + 1))).c_str());
        std::string pm(line.substr(p3 + 1, p4 - (p3 + 1)));
        std::string nameStr(line.substr(p4 + 1));
        if (nameStr.rfind("./", 0) == 0) nameStr.erase(0, 2);
        if (nameStr.empty() || nameStr == "." || nameStr == ".." || nameStr == "*" || nameStr == ".*") continue;
        bool alreadyAdded = false;
        for (const auto& existing : items) {
            if (existing.name == nameStr) { alreadyAdded = true; break; }
        }
        if (alreadyAdded) continue;

        std::string lowerStr = nameStr;
        for (char& c : lowerStr) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));
        if (!query.empty() && lowerStr.find(query) == std::string::npos) continue;

        bool isDir = (fType.find("dir") != std::string::npos) || (!pm.empty() && pm[0] == 'd');
        std::string full = (resolvedPwd == "/") ? ("/" + nameStr) : (resolvedPwd + "/" + nameStr);
        items.push_back(RemoteItem{
            std::move(nameStr),
            std::move(lowerStr),
            std::move(full),
            isDir,
            isDir ? 0LL : sz,
            mtSec * 1000LL,
            std::move(pm)
        });
    }

    std::sort(items.begin(), items.end(), [](const RemoteItem& a, const RemoteItem& b) {
        if (a.isDir != b.isDir) return a.isDir > b.isDir;
        return a.lowerName < b.lowerName;
    });

    std::string out = "OK\n" + resolvedPwd + "\n";
    out.reserve(out.size() + items.size() * 64);
    for (const auto& e : items) {
        out += e.name;
        out.push_back('\t');
        out += e.fullPath;
        out.push_back('\t');
        out += (e.isDir ? "1\t" : "0\t");
        out += std::to_string(e.sizeBytes);
        out.push_back('\t');
        out += std::to_string(e.mtimeMs);
        out.push_back('\t');
        out += e.perms;
        out.push_back('\n');
    }
    return toJStringSafe(env, out);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInstalledPackages(JNIEnv* env, jclass /*clazz*/) {
    std::string statusPath = std::string(PREFIX_PATH) + "/var/lib/dpkg/status";
    int fd = open(statusPath.c_str(), O_RDONLY | O_CLOEXEC);
    if (fd < 0) return toJStringSafe(env, std::string(""));

    struct stat st{};
    if (fstat(fd, &st) != 0 || st.st_size <= 0) {
        close(fd);
        return toJStringSafe(env, std::string(""));
    }
    std::string content(static_cast<size_t>(st.st_size), '\0');
    size_t totalRead = 0;
    while (totalRead < content.size()) {
        ssize_t r = read(fd, content.data() + totalRead, content.size() - totalRead);
        if (r <= 0) break;
        totalRead += static_cast<size_t>(r);
    }
    close(fd);
    content.resize(totalRead);

    struct PkgEntry {
        std::string name;
        std::string version;
        std::string sizeKb;
        std::string desc;
        bool isCore;
    };
    std::vector<PkgEntry> pkgs;

    auto isBaseBootstrapPkg = [](const std::string& n) -> bool {
        static const char* const kCoreNames[] = {
            "apt", "attr", "bash", "bzip2", "ca-certificates", "command-not-found",
            "coreutils", "curl", "dash", "debianutils", "dialog", "diffutils",
            "dos2unix", "dpkg", "ed", "findutils", "gpgv", "grep", "gzip",
            "inetutils", "less", "lsof", "nano", "ncurses", "ncurses-ui-libs",
            "net-tools", "openssl", "patch", "pcre2", "procps", "psmisc",
            "readline", "resolv-conf", "sed", "tar", "termux-am", "termux-am-socket",
            "termux-core", "termux-exec", "termux-keyring", "termux-licenses",
            "termux-tools", "unzip", "util-linux", "xxd", "xz-utils", "zlib"
        };
        if (n.rfind("lib", 0) == 0) return true;
        for (const char* c : kCoreNames) {
            if (n == c) return true;
        }
        return false;
    };

    size_t pos = 0;
    while (pos < content.size()) {
        size_t endBlock = content.find("\n\n", pos);
        if (endBlock == std::string::npos) endBlock = content.size();
        std::string_view block(content.data() + pos, endBlock - pos);

        std::string pkg, ver, status, sizeKb = "0", desc, essential, priority;
        size_t lpos = 0;
        while (lpos < block.size()) {
            size_t lend = block.find('\n', lpos);
            if (lend == std::string_view::npos) lend = block.size();
            std::string_view line = block.substr(lpos, lend - lpos);
            if (line.rfind("Package: ", 0) == 0) pkg = std::string(line.substr(9));
            else if (line.rfind("Version: ", 0) == 0) ver = std::string(line.substr(9));
            else if (line.rfind("Status: ", 0) == 0) status = std::string(line.substr(8));
            else if (line.rfind("Installed-Size: ", 0) == 0) sizeKb = std::string(line.substr(16));
            else if (line.rfind("Description: ", 0) == 0) desc = std::string(line.substr(13));
            else if (line.rfind("Essential: ", 0) == 0) essential = std::string(line.substr(11));
            else if (line.rfind("Priority: ", 0) == 0) priority = std::string(line.substr(10));
            lpos = lend + 1;
        }
        if (!pkg.empty() && status.find("installed") != std::string::npos) {
            std::string cleanName = trimCpp(pkg);
            std::string cleanEss = trimCpp(essential);
            std::string cleanPrio = trimCpp(priority);
            bool core = (cleanEss == "yes") || (cleanPrio == "required") || (cleanPrio == "important") || isBaseBootstrapPkg(cleanName);
            pkgs.push_back(PkgEntry{cleanName, trimCpp(ver), trimCpp(sizeKb), trimCpp(desc), core});
        }
        pos = endBlock + 2;
    }

    std::sort(pkgs.begin(), pkgs.end(), [](const PkgEntry& a, const PkgEntry& b) {
        if (a.isCore != b.isCore) return !a.isCore; // User-installed removable packages first!
        return a.name < b.name;
    });

    std::string out;
    out.reserve(pkgs.size() * 72);
    for (const auto& p : pkgs) {
        out += p.name + "\t" + p.version + "\t" + p.sizeKb + "\t" + p.desc + "\t" + (p.isCore ? "1" : "0") + "\n";
    }
    return toJStringSafe(env, out);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetCursorState(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    int state = -1;
    if (eng) {
        eng->lock();
        if (eng->mCursorVisible) {
            state = ((eng->mCursorShape & 3) << 29) |
                    ((eng->mCursorRow & 0x1FFF) << 16) |
                    (eng->mCursorCol & 0xFFFF);
        }
        eng->unlock();
    }
    return state;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetModesMask(JNIEnv* /*env*/, jclass /*clazz*/) {
    auto eng = getActiveEngineSafe();
    return eng ? eng->mModes.load(std::memory_order_relaxed) : 0;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetTranscriptText(JNIEnv* env, jclass /*clazz*/) {
    auto engine = getActiveEngineSafe();
    if (!engine) return toJStringSafe(env, std::string(""));

    std::string out;
    out.reserve(16384);

    engine->lock();
    int sbCount = (engine->mModes.load(std::memory_order_relaxed) & MODE_ALT_SCREEN) ? 0 : engine->mScrollbackCount;
    for (int i = -sbCount; i < engine->mRows; ++i) {
        const Row& row = engine->getRowByLogicalY(i);
        int lastNonSpace = -1;
        for (int c = static_cast<int>(row.cells.size()) - 1; c >= 0; --c) {
            if (row.cells[static_cast<size_t>(c)].codepoint != ' ' &&
                !(row.cells[static_cast<size_t>(c)].flags & FLAG_WIDE_TRAIL)) {
                lastNonSpace = c;
                break;
            }
        }
        for (int c = 0; c <= lastNonSpace; ++c) {
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            if (cell.flags & FLAG_WIDE_TRAIL) continue;
            appendUtf8(out, cell.codepoint);
        }
        if (!row.wrapped && i < engine->mRows - 1) out.push_back('\n');
    }
    engine->unlock();
    return toJStringSafe(env, out);
}


// ============================================================================
// Material 3 Expressive ColorSpec 2026 Perceptual OKLCH Dynamic Scheme Engine
// Supports styles: 0 = Tonal Spot, 1 = Neutral, 2 = Vibrant, 3 = Expressive
// ============================================================================
namespace {

inline float srgbToLinear(float c) noexcept {
    return (c <= 0.04045f) ? (c / 12.92f) : std::pow((c + 0.055f) / 1.055f, 2.4f);
}

inline float linearToSrgb(float c) noexcept {
    c = std::clamp(c, 0.0f, 1.0f);
    return (c <= 0.0031308f) ? (12.92f * c) : (1.055f * std::pow(c, 1.0f / 2.4f) - 0.055f);
}

struct OklchColor {
    float L;
    float C;
    float hDeg;
};

inline OklchColor argbToOklch(uint32_t argb) noexcept {
    float r = srgbToLinear(static_cast<float>((argb >> 16) & 0xFF) / 255.0f);
    float g = srgbToLinear(static_cast<float>((argb >> 8) & 0xFF) / 255.0f);
    float b = srgbToLinear(static_cast<float>(argb & 0xFF) / 255.0f);

    float l = 0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b;
    float m = 0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b;
    float s = 0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b;

    float l_ = std::cbrt(l);
    float m_ = std::cbrt(m);
    float s_ = std::cbrt(s);

    float L = 0.2104542553f * l_ + 0.7936177850f * m_ - 0.0040720468f * s_;
    float A = 1.9779984951f * l_ - 2.4285922050f * m_ + 0.4505937099f * s_;
    float B = 0.0259040371f * l_ + 0.7827717662f * m_ - 0.8086757660f * s_;

    float C = std::hypot(A, B);
    float h = std::atan2(B, A) * (180.0f / 3.14159265358979323846f);
    if (h < 0.0f) h += 360.0f;
    return {L, C, h};
}

inline jint oklchToArgb(float L, float C, float hDeg) noexcept {
    L = std::clamp(L, 0.0f, 1.0f);
    float hRad = hDeg * (3.14159265358979323846f / 180.0f);
    float cosH = std::cos(hRad);
    float sinH = std::sin(hRad);

    // Binary search gamut clip on chroma so high-chroma Vibrant/Expressive tones never clip ugly
    float curC = std::max(0.0f, C);
    float rLin = 0.0f, gLin = 0.0f, bLin = 0.0f;
    for (int iter = 0; iter < 6; ++iter) {
        float a = curC * cosH;
        float b = curC * sinH;

        float l_ = L + 0.3963377774f * a + 0.2158037573f * b;
        float m_ = L - 0.1055613458f * a - 0.0638541728f * b;
        float s_ = L - 0.0894841775f * a - 1.2914855480f * b;

        float l = l_ * l_ * l_;
        float m = m_ * m_ * m_;
        float s = s_ * s_ * s_;

        rLin = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s;
        gLin = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s;
        bLin = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s;

        if (rLin >= -0.001f && rLin <= 1.001f &&
            gLin >= -0.001f && gLin <= 1.001f &&
            bLin >= -0.001f && bLin <= 1.001f) {
            break;
        }
        curC *= 0.82f;
    }

    uint32_t R = static_cast<uint32_t>( std::clamp(std::lround(linearToSrgb(rLin) * 255.0f), 0L, 255L) );
    uint32_t G = static_cast<uint32_t>( std::clamp(std::lround(linearToSrgb(gLin) * 255.0f), 0L, 255L) );
    uint32_t B = static_cast<uint32_t>( std::clamp(std::lround(linearToSrgb(bLin) * 255.0f), 0L, 255L) );
    return static_cast<jint>(0xFF000000u | (R << 16) | (G << 8) | B);
}

inline float wrapHue(float h) noexcept {
    float r = std::fmod(h, 360.0f);
    return (r < 0.0f) ? (r + 360.0f) : r;
}

} // namespace

JNIEXPORT jintArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGenerateColorSpec2026Palette(
    JNIEnv* env, jclass /*clazz*/, jint seedArgb, jint styleIndex
) {
    OklchColor seed = argbToOklch(static_cast<uint32_t>(seedArgb));
    bool isMonochromeSeed = (seed.C < 0.015f);
    float H = seed.hDeg;
    float baseC = isMonochromeSeed ? 0.0f : std::clamp(seed.C, 0.06f, 0.20f);

    float hPrimary = H;
    float cPrimary = 0.125f;
    float hSecondary = wrapHue(H + 14.0f);
    float cSecondary = 0.055f;
    float hTertiary = wrapHue(H + 56.0f);
    float cTertiary = 0.095f;
    float hNeutral = H;
    float cNeutral = 0.015f;

    switch (styleIndex) {
        case 0: // Tonal Spot (ColorSpec 2026 default balanced Material 3 Expressive)
            hPrimary = H;
            cPrimary = std::clamp(baseC * 1.08f, 0.105f, 0.148f);
            hSecondary = wrapHue(H + 15.0f);
            cSecondary = cPrimary * 0.46f;
            hTertiary = wrapHue(H + 58.0f);
            cTertiary = cPrimary * 0.82f;
            hNeutral = H;
            cNeutral = 0.016f;
            break;

        case 1: // Neutral (ColorSpec 2026 Spritz / low-chroma refined neutral)
            hPrimary = H;
            cPrimary = 0.042f;
            hSecondary = wrapHue(H + 8.0f);
            cSecondary = 0.026f;
            hTertiary = wrapHue(H + 32.0f);
            cTertiary = 0.048f;
            hNeutral = H;
            cNeutral = 0.007f;
            break;

        case 2: // Vibrant (ColorSpec 2026 high-chroma dynamic energy)
            hPrimary = H;
            cPrimary = std::clamp(baseC * 1.45f, 0.155f, 0.215f);
            hSecondary = wrapHue(H + 24.0f);
            cSecondary = 0.092f;
            hTertiary = wrapHue(H + 46.0f);
            cTertiary = 0.138f;
            hNeutral = wrapHue(H + 6.0f);
            cNeutral = 0.025f;
            break;

        case 3: // Expressive (ColorSpec 2026 bold hue-shifted triad)
        default:
            hPrimary = wrapHue(H + 28.0f);
            cPrimary = std::clamp(baseC * 1.32f, 0.142f, 0.195f);
            hSecondary = wrapHue(H + 105.0f);
            cSecondary = 0.082f;
            hTertiary = wrapHue(H + 160.0f);
            cTertiary = 0.135f;
            hNeutral = wrapHue(H + 14.0f);
            cNeutral = 0.021f;
            break;
    }

    if (isMonochromeSeed) {
        cPrimary = 0.0f;
        cSecondary = 0.0f;
        cTertiary = 0.0f;
        cNeutral = 0.0f;
    }

    jint tokens[14];
    tokens[0]  = oklchToArgb(0.79f, cPrimary, hPrimary);              // primary
    tokens[1]  = oklchToArgb(0.22f, cPrimary * 0.55f, hPrimary);      // onPrimary
    tokens[2]  = oklchToArgb(0.31f, cPrimary * 0.78f, hPrimary);      // primaryContainer
    tokens[3]  = oklchToArgb(0.91f, cPrimary * 0.42f, hPrimary);      // onPrimaryContainer
    tokens[4]  = oklchToArgb(0.77f, cSecondary, hSecondary);          // secondary
    tokens[5]  = oklchToArgb(0.29f, cSecondary * 0.78f, hSecondary);  // secondaryContainer
    tokens[6]  = oklchToArgb(0.81f, cTertiary, hTertiary);            // tertiary
    tokens[7]  = oklchToArgb(0.32f, cTertiary * 0.78f, hTertiary);    // tertiaryContainer
    tokens[8]  = oklchToArgb(0.135f, cNeutral, hNeutral);             // surface (Settings / Hub page bg)
    tokens[9]  = oklchToArgb(0.185f, cNeutral * 1.15f, hNeutral);     // surfaceContainerLow (Segmented cards)
    tokens[10] = oklchToArgb(0.215f, cNeutral * 1.25f, hNeutral);     // surfaceContainer (Floating bar)
    tokens[11] = oklchToArgb(0.265f, cNeutral * 1.35f, hNeutral);     // surfaceContainerHigh (Dialogs / Track)
    tokens[12] = oklchToArgb(0.325f, cNeutral * 1.45f, hNeutral);     // outlineVariant (Card borders)
    tokens[13] = oklchToArgb(0.195f, cNeutral * 1.20f, hNeutral);     // previewSquare (ColorPreviewCanvas bg)

    jintArray result = env->NewIntArray(14);
    if (result) {
        env->SetIntArrayRegion(result, 0, 14, tokens);
    }
    return result;
}


JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDiscoverCustomFonts(JNIEnv* env, jclass /*clazz*/) {
    applyOryonSmartAffinity(true);
    std::vector<std::string> searchDirs = {
        "/data/data/com.mtermux/file/home/.termux",
        "/data/data/com.mtermux/file/home",
        "/sdcard/Download",
        "/sdcard/Fonts",
        "/sdcard/Documents"
    };
    std::string out;
    for (const auto& dirPath : searchDirs) {
        DIR* dir = opendir(dirPath.c_str());
        if (!dir) continue;
        struct dirent* ent = nullptr;
        while ((ent = readdir(dir)) != nullptr) {
            std::string name(ent->d_name);
            if (name.size() < 5) continue;
            std::string ext = name.substr(name.size() - 4);
            for (char& c : ext) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
            if (ext == ".ttf" || ext == ".otf") {
                std::string fullPath = dirPath + "/" + name;
                struct stat st{};
                if (stat(fullPath.c_str(), &st) == 0 && S_ISREG(st.st_mode) && st.st_size > 4096) {
                    out += name + "\t" + fullPath + "\n";
                }
            }
        }
        closedir(dir);
    }
    return toJStringSafe(env, out);
}


JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetMaxScrollback(JNIEnv* /*env*/, jclass /*clazz*/, jint maxLines) {
    int clamped = (maxLines <= 0 || maxLines >= 1000000) ? 2000000 : std::clamp<int>(maxLines, 500, 1000000);
    pthread_mutex_lock(&gGlobalMutex);
    gDefaultMaxScrollback = clamped;
    for (auto& eng : gSessions) {
        if (eng) {
            eng->lock();
            if (eng->mScrollbackCount > 0 && !eng->mScrollback.empty()) {
                int oldCap = static_cast<int>(eng->mScrollback.size());
                int keep = std::min(eng->mScrollbackCount, clamped);
                int drop = eng->mScrollbackCount - keep;
                std::vector<Row> linearized;
                linearized.reserve(static_cast<size_t>(keep));
                for (int i = 0; i < keep; ++i) {
                    int idx = (eng->mScrollbackHead + drop + i) % oldCap;
                    linearized.push_back(std::move(eng->mScrollback[static_cast<size_t>(idx)]));
                }
                eng->mScrollback = std::move(linearized);
                eng->mScrollbackHead = 0;
                eng->mScrollbackCount = keep;
            } else {
                eng->mScrollback.clear();
                eng->mScrollbackHead = 0;
                eng->mScrollbackCount = 0;
            }
            eng->mMaxScrollback = clamped;
            eng->unlock();
        }
    }
    pthread_mutex_unlock(&gGlobalMutex);
}


// ============================================================================
// C++26 Material 3 Expressive LoadingIndicator Polygon Morphing Engine
// Implements exact Jetpack Compose Material 3 `LoadingIndicatorDefaults`:
// - Determinate pull (0..1): Circle (rotated 18 deg) -> SoftBurst (10-pointed)
// - Indeterminate cycle: SoftBurst -> Cookie9Sided -> Pentagon -> Pill -> Sunny -> Cookie4Sided -> Oval
// ============================================================================
namespace {

constexpr float kPi26 = 3.14159265358979323846f;
constexpr int kM3PolygonVertices = 120;

// Exact analytical solution of Material 3 Expressive LoadingIndicator's underdamped morph spring:
// Spring(dampingRatio = 0.6f, stiffness = 200f) over MORPH_INTERVAL = 650ms (0.65s).
[[nodiscard]] inline float m3LoadingMorphSpringCpp26(float uNormalized) noexcept {
    float u = std::clamp(uNormalized, 0.0f, 1.0f);
    // Hold shape briefly for first 12% of step so each distinct shape (10-star, 9-cookie, pentagon, etc.) is crisp!
    if (u < 0.12f) return 0.0f;
    float tSec = ((u - 0.12f) / 0.88f) * 0.65f;
    float decay = std::exp(-8.4852814f * tSec);
    float angle = 11.3137085f * tSec;
    return 1.0f - decay * (std::cos(angle) + 0.75f * std::sin(angle));
}

// Per-shape 90-degree step rotation over 194ms using CubicBezier(0.24, 0.0, 0.68, 0.91)
[[nodiscard]] inline float m3StepRotationProgressCpp26(float uNormalized) noexcept {
    float u = std::clamp(uNormalized, 0.0f, 1.0f);
    if (u < 0.12f) return 0.0f;
    float tMs = ((u - 0.12f) / 0.88f) * 650.0f;
    if (tMs >= 194.0f) return 1.0f;
    float s = tMs / 194.0f;
    float inv = 1.0f - s;
    return 3.0f * inv * inv * s * 0.08f + 3.0f * inv * s * s * 0.91f + s * s * s;
}

// Independent 500ms scale bounce keyframes from Material 3 Expressive LoadingIndicator:
// 1.0x at 0ms -> 0.985x at 75ms -> 1.10x at 175ms -> 0.975x at 400ms -> 1.0x at 500..650ms
[[nodiscard]] inline float m3ScaleBounceKeyframesCpp26(float uNormalized) noexcept {
    float tMs = std::clamp(uNormalized, 0.0f, 1.0f) * 650.0f;
    auto smoothStep = [](float a, float b, float x) noexcept {
        float f = std::clamp((x - a) / (b - a), 0.0f, 1.0f);
        return f * f * (3.0f - 2.0f * f);
    };
    if (tMs < 75.0f) {
        return 1.0f + (0.985f - 1.0f) * smoothStep(0.0f, 75.0f, tMs);
    } else if (tMs < 175.0f) {
        return 0.985f + (1.10f - 0.985f) * smoothStep(75.0f, 175.0f, tMs);
    } else if (tMs < 400.0f) {
        return 1.10f + (0.975f - 1.10f) * smoothStep(175.0f, 400.0f, tMs);
    } else if (tMs < 500.0f) {
        return 0.975f + (1.0f - 0.975f) * smoothStep(400.0f, 500.0f, tMs);
    }
    return 1.0f;
}

// Exact C++26 Tangent-Fillet RoundedPolygon radial sampler matching Jetpack Compose MaterialShapes
static void buildTangentRoundedStarRadiiCpp26(
    int nPeaks,
    float rOut,
    float rIn,
    float roundOut,
    float roundIn,
    float rotOffset,
    float outRadii[kM3PolygonVertices]
) noexcept {
    struct Pt { float x, y; };
    struct ArcSeg { Pt t1, t2, c; float rc, a1, da; };

    Pt verts[24];
    float radii[24];
    int m = (rIn < 0.0f) ? nPeaks : (nPeaks * 2);
    if (rIn < 0.0f) {
        for (int i = 0; i < nPeaks; ++i) {
            float ang = rotOffset + static_cast<float>(i) * (2.0f * kPi26 / static_cast<float>(nPeaks));
            verts[i] = {rOut * std::cos(ang), rOut * std::sin(ang)};
            radii[i] = roundOut;
        }
    } else {
        for (int i = 0; i < m; ++i) {
            float ang = rotOffset + static_cast<float>(i) * (kPi26 / static_cast<float>(nPeaks));
            float r = (i % 2 == 0) ? rOut : rIn;
            verts[i] = {r * std::cos(ang), r * std::sin(ang)};
            radii[i] = (i % 2 == 0) ? roundOut : roundIn;
        }
    }

    ArcSeg arcs[24];
    for (int i = 0; i < m; ++i) {
        Pt pPrev = verts[(i - 1 + m) % m];
        Pt pCurr = verts[i];
        Pt pNext = verts[(i + 1) % m];

        float v1x = pPrev.x - pCurr.x, v1y = pPrev.y - pCurr.y;
        float v2x = pNext.x - pCurr.x, v2y = pNext.y - pCurr.y;
        float l1 = std::hypot(v1x, v1y);
        float l2 = std::hypot(v2x, v2y);
        float u1x = v1x / l1, u1y = v1y / l1;
        float u2x = v2x / l2, u2y = v2y / l2;

        float dot = std::clamp(u1x * u2x + u1y * u2y, -0.99999f, 0.99999f);
        float halfAng = 0.5f * std::acos(dot);
        float tanHalf = std::tan(halfAng);
        float sinHalf = std::sin(halfAng);

        float maxD = 0.495f * std::min(l1, l2);
        float rc = radii[i];
        float d = (tanHalf > 1e-5f) ? (rc / tanHalf) : 0.0f;
        if (d > maxD) {
            d = maxD;
            rc = d * tanHalf;
        }

        Pt t1{pCurr.x + u1x * d, pCurr.y + u1y * d};
        Pt t2{pCurr.x + u2x * d, pCurr.y + u2y * d};

        float bx = u1x + u2x, by = u1y + u2y;
        float bl = std::hypot(bx, by);
        bx /= bl; by /= bl;
        float centerDist = (sinHalf > 1e-5f) ? (rc / sinHalf) : 0.0f;
        Pt c{pCurr.x + bx * centerDist, pCurr.y + by * centerDist};

        float a1 = std::atan2(t1.y - c.y, t1.x - c.x);
        float a2 = std::atan2(t2.y - c.y, t2.x - c.x);
        float da = std::fmod(a2 - a1 + 3.0f * kPi26, 2.0f * kPi26) - kPi26;
        arcs[i] = {t1, t2, c, rc, a1, da};
    }

    std::vector<Pt> dense;
    dense.reserve(static_cast<size_t>(m * 40));
    for (int i = 0; i < m; ++i) {
        const auto& a = arcs[i];
        constexpr int kArcSteps = 24;
        for (int s = 0; s <= kArcSteps; ++s) {
            float ang = a.a1 + a.da * (static_cast<float>(s) / static_cast<float>(kArcSteps));
            dense.push_back({a.c.x + a.rc * std::cos(ang), a.c.y + a.rc * std::sin(ang)});
        }
        Pt nextT1 = arcs[(i + 1) % m].t1;
        constexpr int kLineSteps = 12;
        for (int s = 1; s < kLineSteps; ++s) {
            float u = static_cast<float>(s) / static_cast<float>(kLineSteps);
            dense.push_back({a.t2.x + (nextT1.x - a.t2.x) * u, a.t2.y + (nextT1.y - a.t2.y) * u});
        }
    }

    const size_t nd = dense.size();
    for (int k = 0; k < kM3PolygonVertices; ++k) {
        float theta = -0.5f * kPi26 + static_cast<float>(k) * (2.0f * kPi26 / static_cast<float>(kM3PolygonVertices));
        float dx = std::cos(theta), dy = std::sin(theta);
        float bestR = 0.80f;
        for (size_t j = 0; j < nd; ++j) {
            Pt p1 = dense[j];
            Pt p2 = dense[(j + 1) % nd];
            float sx = p2.x - p1.x, sy = p2.y - p1.y;
            float det = -dx * sy + dy * sx;
            if (std::abs(det) > 1e-7f) {
                float tRay = (-p1.x * sy + p1.y * sx) / det;
                float uSeg = (dx * p1.y - dy * p1.x) / det;
                if (tRay > 0.0f && uSeg >= -1e-4f && uSeg <= 1.0001f) {
                    bestR = tRay;
                    break;
                }
            }
        }
        outRadii[k] = bestR;
    }
}

static void buildOvalRadiiCpp26(float rx, float ry, float tiltRad, float outRadii[kM3PolygonVertices]) noexcept {
    float ct = std::cos(tiltRad), st = std::sin(tiltRad);
    for (int k = 0; k < kM3PolygonVertices; ++k) {
        float theta = -0.5f * kPi26 + static_cast<float>(k) * (2.0f * kPi26 / static_cast<float>(kM3PolygonVertices));
        float dx = std::cos(theta), dy = std::sin(theta);
        float lx = dx * ct + dy * st;
        float ly = -dx * st + dy * ct;
        float denom = std::hypot(lx / rx, ly / ry);
        outRadii[k] = (denom > 1e-5f) ? (1.0f / denom) : rx;
    }
}

static float gM3ShapeRadiiTable[6][kM3PolygonVertices];
static pthread_once_t gM3ShapeTableOnce = PTHREAD_ONCE_INIT;

static void initM3ShapeTableCpp26() noexcept {
    // Exact 6 shapes from video #2 & user screenshots (image_89a9a8.png .. image_89a967.png):
    // 0: SoftBurst (10-pointed star, image_89a9a8.png)
    buildTangentRoundedStarRadiiCpp26(10, 0.96f, 0.65f, 0.105f, 0.115f, -0.5f * kPi26, gM3ShapeRadiiTable[0]);
    // 1: Cookie9Sided (9-lobed wavy cookie, image_89a9a2.png)
    buildTangentRoundedStarRadiiCpp26(9, 0.90f, 0.76f, 0.16f, 0.16f, -0.5f * kPi26, gM3ShapeRadiiTable[1]);
    // 2: Pentagon (5-sided flat-edged rounded pentagon, image_89a988.png)
    buildTangentRoundedStarRadiiCpp26(5, 0.95f, -1.0f, 0.30f, 0.0f, -0.5f * kPi26 - 0.12f, gM3ShapeRadiiTable[2]);
    // 3: Cookie4Sided (4-lobed clover with concave waist, image_89a984.png)
    buildTangentRoundedStarRadiiCpp26(4, 1.04f, 0.60f, 0.32f, 0.24f, -0.25f * kPi26 + 0.12f, gM3ShapeRadiiTable[3]);
    // 4: Pill / Oval (tilted capsule / oval, image_89a981.png)
    buildOvalRadiiCpp26(0.61f, 0.92f, -0.28f, gM3ShapeRadiiTable[4]);
    // 5: Sunny / SoftBurst rotated (10-pointed star, image_89a967.png)
    buildTangentRoundedStarRadiiCpp26(10, 0.96f, 0.65f, 0.105f, 0.115f, -0.5f * kPi26 + 0.18f, gM3ShapeRadiiTable[5]);
}

} // namespace

JNIEXPORT jfloatArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeComputeM3LoadingPolygon(
    JNIEnv* env,
    jclass /*clazz*/,
    jfloat phase,
    jfloat pullProgress,
    jboolean isRefreshing,
    jfloat radiusPx
) {
    pthread_once(&gM3ShapeTableOnce, initM3ShapeTableCpp26);
    jfloat coords[kM3PolygonVertices * 2];

    int shapeA = 0;
    int shapeB = 0;
    float morphT = 0.0f;
    float rotRad = 0.0f;
    float scalePulse = 1.0f;

    if (!isRefreshing) {
        // During pull-to-refresh drag: show the iconic 10-pointed star (SoftBurst, image_89a9a8.png)
        // rotating and scaling smoothly with pull progress!
        float p = std::clamp(static_cast<float>(pullProgress), 0.0f, 1.25f);
        shapeA = 0;
        shapeB = 0;
        morphT = 0.0f;
        rotRad = (p * 90.0f) * (kPi26 / 180.0f);
        scalePulse = 0.85f + 0.15f * std::clamp(p, 0.0f, 1.0f);
    } else {
        // Exact 6-shape cycle matching the user's screenshots from video #2:
        // 0: SoftBurst (10-star) -> 1: Cookie9Sided (9-cookie) -> 2: Pentagon (5-gon)
        // -> 3: Cookie4Sided (4-clover) -> 4: Oval/Pill -> 5: Sunny (10-star rotated) -> 0
        float cleanPhase = std::max(0.0f, static_cast<float>(phase));
        int stepIdx = static_cast<int>(std::floor(cleanPhase));
        float u = cleanPhase - static_cast<float>(stepIdx);
        shapeA = stepIdx % 6;
        shapeB = (stepIdx + 1) % 6;

        morphT = m3LoadingMorphSpringCpp26(u);

        float totalTimeMs = cleanPhase * 650.0f;
        float globalRotDeg = (totalTimeMs / 4666.0f) * 360.0f;
        float stepRotDeg = (static_cast<float>(stepIdx) + m3StepRotationProgressCpp26(u)) * 60.0f;
        rotRad = (globalRotDeg + stepRotDeg) * (kPi26 / 180.0f);

        scalePulse = m3ScaleBounceKeyframesCpp26(u);
    }

    const float effRadius = static_cast<float>(radiusPx) * scalePulse;
    const float angleStep = (2.0f * kPi26) / static_cast<float>(kM3PolygonVertices);

    for (int i = 0; i < kM3PolygonVertices; ++i) {
        float localAngle = -0.5f * kPi26 + static_cast<float>(i) * angleStep;
        float rA = gM3ShapeRadiiTable[shapeA][i];
        float rB = gM3ShapeRadiiTable[shapeB][i];
        float r = std::clamp(rA + (rB - rA) * morphT, 0.35f, 1.12f) * effRadius;
        float worldAngle = localAngle + rotRad;
        coords[i * 2] = r * std::cos(worldAngle);
        coords[i * 2 + 1] = r * std::sin(worldAngle);
    }

    jfloatArray out = env->NewFloatArray(kM3PolygonVertices * 2);
    if (out != nullptr) {
        env->SetFloatArrayRegion(out, 0, kM3PolygonVertices * 2, coords);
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
    if (!isFileZillaXml) {
        std::string staged = stagePrivateKeySecureCpp26(input);
        return toJStringSafe(env, staged);
    }

    // Parse FileZilla <Server>...</Server> blocks in C++26
    auto extractTag = [](std::string_view block, std::string_view tag) -> std::string {
        std::string openTag = "<" + std::string(tag);
        std::string closeTag = "</" + std::string(tag) + ">";
        size_t p1 = block.find(openTag);
        if (p1 == std::string_view::npos) return "";
        size_t gt = block.find('>', p1);
        if (gt == std::string_view::npos) return "";
        size_t p2 = block.find(closeTag, gt + 1);
        if (p2 == std::string_view::npos) return "";
        return trimCpp(std::string(block.substr(gt + 1, p2 - (gt + 1))));
    };

    std::string out;
    std::string_view sv(input);
    size_t pos = 0;
    while (true) {
        size_t s1 = sv.find("<Server>", pos);
        if (s1 == std::string_view::npos) break;
        size_t s2 = sv.find("</Server>", s1);
        if (s2 == std::string_view::npos) break;
        std::string_view srvBlock = sv.substr(s1 + 8, s2 - (s1 + 8));

        std::string host = extractTag(srvBlock, "Host");
        std::string port = extractTag(srvBlock, "Port");
        std::string user = extractTag(srvBlock, "User");
        std::string keyfile = extractTag(srvBlock, "Keyfile");
        std::string pass = extractTag(srvBlock, "Pass");
        std::string name = extractTag(srvBlock, "Name");

        if (!host.empty()) {
            if (port.empty()) port = "22";
            if (user.empty()) user = "root";
            if (name.empty()) name = user + "@" + host;
            std::string stagedKey = !keyfile.empty() ? stagePrivateKeySecureCpp26(keyfile) : "";
            std::string authType = (!stagedKey.empty() || !keyfile.empty()) ? "1" : "0";
            std::string secret = !stagedKey.empty() ? stagedKey : (!keyfile.empty() ? keyfile : pass);
            out += name + "\t" + host + "\t" + port + "\t" + user + "\t" + authType + "\t" + secret + "\n";
        }
        pos = s2 + 9;
    }
    return toJStringSafe(env, out);
}


// ============================================================================
// C++26 Unified Animation Engine, Liquid Geometry, Chmod & Directory Weight
// ============================================================================
namespace {

[[nodiscard]] constexpr float evalCubicBezierYForXCpp26(float xTarget, float x1, float y1, float x2, float y2) noexcept {
    float x = std::clamp(xTarget, 0.0f, 1.0f);
    if (x <= 0.0f) return 0.0f;
    if (x >= 1.0f) return 1.0f;
    float t = x;
    for (int i = 0; i < 6; ++i) {
        float inv = 1.0f - t;
        float bx = 3.0f * inv * inv * t * x1 + 3.0f * inv * t * t * x2 + t * t * t;
        float dbx = 3.0f * inv * inv * x1 + 6.0f * inv * t * (x2 - x1) + 3.0f * t * t * (1.0f - x2);
        if (dbx > 1e-5f || dbx < -1e-5f) {
            t = std::clamp(t - (bx - x) / dbx, 0.0f, 1.0f);
        }
    }
    float inv = 1.0f - t;
    return 3.0f * inv * inv * t * y1 + 3.0f * inv * t * t * y2 + t * t * t;
}

[[nodiscard]] inline float evalAnimCurveCpp26(int curveType, float rawT) noexcept {
    float t = std::clamp(rawT, 0.0f, 1.0f);
    switch (curveType) {
        case 0: // CURVE_SPATIAL: PathInterpolator(0.22, 1.0, 0.36, 1.0)
            return evalCubicBezierYForXCpp26(t, 0.22f, 1.0f, 0.36f, 1.0f);
        case 1: // CURVE_PREDICTIVE: PathInterpolator(0.18, 1.0, 0.30, 1.0)
            return evalCubicBezierYForXCpp26(t, 0.18f, 1.0f, 0.30f, 1.0f);
        case 2: { // CURVE_OVERSHOOT_SOFT (tension = 1.9f)
            float u = t - 1.0f;
            return u * u * ((1.9f + 1.0f) * u + 1.9f) + 1.0f;
        }
        case 3: { // CURVE_OVERSHOOT_BOUNCE (tension = 2.2f)
            float u = t - 1.0f;
            return u * u * ((2.2f + 1.0f) * u + 2.2f) + 1.0f;
        }
        case 4: { // CURVE_LIQUID_LEAD
            float inv = 1.0f - t;
            return 1.0f - inv * inv * inv * inv;
        }
        case 5: { // CURVE_LIQUID_TRAIL
            if (t < 0.26f) {
                float r = t / 0.26f;
                return r * r * 0.16f;
            }
            float p = (t - 0.26f) / 0.74f;
            float spring = 1.0f - std::exp(-4.8f * p) * std::cos(4.6f * p);
            return std::clamp(0.16f + 0.84f * spring, 0.0f, 1.03f);
        }
        default:
            return t;
    }
}

static void sumDirWeightRecursiveCpp26(
    const char* dirPath,
    int depth,
    long long& totalBytes,
    long long& fileCount
) noexcept {
    if (!dirPath || depth > 24 || fileCount > 150000) return;
    DIR* d = opendir(dirPath);
    if (!d) return;
    struct dirent* de = nullptr;
    while ((de = readdir(d)) != nullptr) {
        const char* n = de->d_name;
        if (strcmp(n, ".") == 0 || strcmp(n, "..") == 0) continue;
        std::string full = (strcmp(dirPath, "/") == 0)
            ? (std::string("/") + n)
            : (std::string(dirPath) + "/" + n);
        struct stat st{};
        if (lstat(full.c_str(), &st) == 0) {
            if (S_ISREG(st.st_mode)) {
                totalBytes += static_cast<long long>(st.st_size);
                fileCount++;
            } else if (S_ISDIR(st.st_mode) && !S_ISLNK(st.st_mode)) {
                sumDirWeightRecursiveCpp26(full.c_str(), depth + 1, totalBytes, fileCount);
            }
        }
    }
    closedir(d);
}

} // namespace

JNIEXPORT jfloat JNICALL
Java_com_mtermux_app_TermuxActivity_nativeEvalAnimCurve(
    JNIEnv* /*env*/,
    jclass /*clazz*/,
    jint curveType,
    jfloat t
) {
    return evalAnimCurveCpp26(static_cast<int>(curveType), static_cast<float>(t));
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
    jfloat minPillW
) {
    float t = std::clamp(static_cast<float>(rawT), 0.0f, 1.0f);
    float outerW = std::max(24.0f, static_cast<float>(liveOuterW));
    float tabW = std::max(1.0f, static_cast<float>(liveTabW));
    float eLeft = std::clamp(static_cast<float>(endLeft), 0.0f, std::max(0.0f, outerW - tabW));
    float eRight = std::clamp(static_cast<float>(endRight), eLeft + 1.0f, std::max(eLeft + 1.0f, outerW));

    float curLeft = eLeft;
    float curRight = eRight;
    float scaleY = 1.0f;

    if (t < 0.999f) {
        float sLeft = std::clamp(static_cast<float>(startLeft), 0.0f, std::max(0.0f, outerW - 1.0f));
        float sRight = std::clamp(static_cast<float>(startRight), sLeft + 1.0f, std::max(sLeft + 1.0f, outerW));
        float leadT = evalAnimCurveCpp26(4, t);
        float trailT = evalAnimCurveCpp26(5, t);
        if (movingRight) {
            curLeft = sLeft + (eLeft - sLeft) * trailT;
            curRight = sRight + (eRight - sRight) * leadT;
        } else {
            curLeft = sLeft + (eLeft - sLeft) * leadT;
            curRight = sRight + (eRight - sRight) * trailT;
        }
        float rawW = std::max(1.0f, curRight - curLeft);
        float stretchRatio = std::clamp(rawW / tabW, 0.86f, 1.75f);
        float settleBounce = (t > 0.65f)
            ? (0.03f * std::sin(((t - 0.65f) / 0.35f) * kPi26))
            : 0.0f;
        scaleY = std::clamp(
            std::clamp(1.0f / std::sqrt(stretchRatio), 0.90f, 1.02f) + settleBounce,
            0.90f,
            1.04f
        );
    }

    float clampedLeft = std::clamp(curLeft, 0.0f, std::max(0.0f, outerW - 1.0f));
    float minRight = std::min(clampedLeft + std::max(12.0f, static_cast<float>(minPillW)), outerW);
    float clampedRight = std::clamp(curRight, minRight, std::max(minRight, outerW));
    float curW = std::max(1.0f, clampedRight - clampedLeft);

    jfloat out[3] = {clampedLeft, curW, scaleY};
    jfloatArray arr = env->NewFloatArray(3);
    if (arr != nullptr) {
        env->SetFloatArrayRegion(arr, 0, 3, out);
    }
    return arr;
}

JNIEXPORT jlongArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeCalculateDirWeight(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jDirPath
) {
    std::string dirPath = jstringToStdString(env, jDirPath);
    long long totalBytes = 0;
    long long fileCount = 0;
    if (!dirPath.empty()) {
        if (access(dirPath.c_str(), R_OK) == 0) {
            sumDirWeightRecursiveCpp26(dirPath.c_str(), 0, totalBytes, fileCount);
        }
        if (totalBytes == 0 && fileCount == 0) {
            std::string rootOut;
            std::string cmd = "du -sb -- " + shellEscapeSingleCpp(dirPath);
            if (execRootShellCommandCpp26(cmd, rootOut, 5000) && !rootOut.empty()) {
                totalBytes = atoll(rootOut.c_str());
            }
        }
    }
    jlong res[2] = {static_cast<jlong>(totalBytes), static_cast<jlong>(fileCount)};
    jlongArray arr = env->NewLongArray(2);
    if (arr != nullptr) {
        env->SetLongArrayRegion(arr, 0, 2, res);
    }
    return arr;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConvertChmodInfo(
    JNIEnv* env,
    jclass /*clazz*/,
    jstring jInput,
    jboolean isDir,
    jint bitMaskOverride
) {
    int mask = 0;
    if (bitMaskOverride >= 0) {
        mask = static_cast<int>(bitMaskOverride) & 0777;
    } else {
        std::string s = trimCpp(jstringToStdString(env, jInput));
        bool allOctal = (s.size() >= 3);
        for (char c : s) {
            if (c < '0' || c > '7') { allOctal = false; break; }
        }
        if (allOctal) {
            std::string last3 = s.substr(s.size() - 3);
            mask = ((last3[0] - '0') << 6) | ((last3[1] - '0') << 3) | (last3[2] - '0');
        } else {
            std::string rwx = (s.size() >= 10) ? s.substr(1, 9) : ((s.size() == 9) ? s : "");
            if (rwx.size() == 9) {
                for (int g = 0; g < 3; ++g) {
                    int d = 0;
                    char cr = rwx[static_cast<size_t>(g * 3 + 0)];
                    char cw = rwx[static_cast<size_t>(g * 3 + 1)];
                    char cx = rwx[static_cast<size_t>(g * 3 + 2)];
                    if (cr == 'r') d |= 4;
                    if (cw == 'w') d |= 2;
                    if (cx == 'x' || cx == 's' || cx == 't') d |= 1;
                    mask |= (d << ((2 - g) * 3));
                }
            } else {
                mask = isDir ? 0755 : 0644;
            }
        }
    }
    int u = (mask >> 6) & 7;
    int g = (mask >> 3) & 7;
    int o = mask & 7;
    char octal[4] = {
        static_cast<char>('0' + u),
        static_cast<char>('0' + g),
        static_cast<char>('0' + o),
        '\0'
    };
    char sym[11];
    sym[0] = isDir ? 'd' : '-';
    const int groups[3] = {u, g, o};
    for (int i = 0; i < 3; ++i) {
        sym[i * 3 + 1] = (groups[i] & 4) ? 'r' : '-';
        sym[i * 3 + 2] = (groups[i] & 2) ? 'w' : '-';
        sym[i * 3 + 3] = (groups[i] & 1) ? 'x' : '-';
    }
    sym[10] = '\0';
    std::string out = std::string(octal) + "\t" + std::string(sym) + "\t" + std::to_string(mask);
    return toJStringSafe(env, out);
}

// ============================================================================
// Dual-Pane / Split-Screen Session-Indexed C++26 JNI Methods
// ============================================================================
static std::shared_ptr<NeoTerminalEngine> getEngineAtIndexSafe(int index) {
    pthread_mutex_lock(&gGlobalMutex);
    std::shared_ptr<NeoTerminalEngine> eng =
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
    std::shared_ptr<NeoTerminalEngine> eng =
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
Java_com_mtermux_app_TermuxActivity_nativeConsumeSessionFrameDirty(
    JNIEnv* /*env*/,
    jclass /*clazz*/,
    jint index
) {
    auto eng = getEngineAtIndexSafe(static_cast<int>(index));
    bool d = eng && eng->mFrameDirty.exchange(false, std::memory_order_acq_rel);
    return d ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSessionCursorState(
    JNIEnv* /*env*/,
    jclass /*clazz*/,
    jint index
) {
    auto eng = getEngineAtIndexSafe(static_cast<int>(index));
    int state = -1;
    if (eng) {
        eng->lock();
        if (eng->mCursorVisible) {
            state = ((eng->mCursorShape & 3) << 29) |
                    ((eng->mCursorRow & 0x1FFF) << 16) |
                    (eng->mCursorCol & 0xFFFF);
        }
        eng->unlock();
    }
    return state;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackSessionRowRender(
    JNIEnv* env,
    jclass /*clazz*/,
    jint index,
    jint scrollOffset,
    jint screenRow,
    jintArray outBgRuns,
    jintArray outGlyphs
) {
    if (!outBgRuns || !outGlyphs) return 0;
    auto engine = getEngineAtIndexSafe(static_cast<int>(index));
    if (!engine) return 0;

    int maxBgRuns = static_cast<int>(env->GetArrayLength(outBgRuns)) / 3;
    int maxGlyphs = static_cast<int>(env->GetArrayLength(outGlyphs)) / 4;
    if (maxBgRuns <= 0 || maxGlyphs <= 0) return 0;

    engine->lock();
    int modes = engine->mModes.load(std::memory_order_relaxed);
    int clampedOffset = (modes & MODE_ALT_SCREEN) ? 0 : std::clamp<int>(scrollOffset, 0, engine->mScrollbackCount);
    int logicalY = screenRow - clampedOffset;
    if ((modes & MODE_ALT_SCREEN) ? (logicalY < 0 || logicalY >= engine->mRows)
                                  : (logicalY < -engine->mScrollbackCount || logicalY >= engine->mRows)) {
        engine->unlock();
        return 0;
    }
    const Row& row = engine->getRowByLogicalY(logicalY);
    int cols = std::min<int>(engine->mCols, static_cast<int>(row.cells.size()));

    auto* bgPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outBgRuns, nullptr));
    auto* glPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outGlyphs, nullptr));

    int bgCount = 0;
    int glCount = 0;

    if (bgPtr && glPtr) {
        const bool isCursorRow = (logicalY == engine->mCursorRow);
        const int promptEndCol = isCursorRow ? findPromptEndColOnRow(row, engine->mCursorCol) : 0;
        const int preDelStart = (isCursorRow && engine->mPreDeleteCount > 0)
            ? std::clamp(engine->mCursorCol - engine->mPreDeleteCount, promptEndCol, engine->mCursorCol)
            : -1;
        const int preDelEnd = (isCursorRow && engine->mPreDeleteCount > 0)
            ? engine->mCursorCol
            : -1;

        auto cellBgAt = [&](int c) -> uint32_t {
            if (engine->isLogicalCellSelected(logicalY, c)) return SELECTION_BG;
            if (c >= preDelStart && c < preDelEnd) return PREDELETE_BG;
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            return resolveBgColor(cell.fg, cell.bg, cell.flags);
        };

        int runStart = 0;
        while (runStart < cols && bgCount < maxBgRuns) {
            uint32_t bg = cellBgAt(runStart);
            int runEnd = runStart + 1;
            while (runEnd < cols && cellBgAt(runEnd) == bg) {
                runEnd++;
            }
            if (bg != DEFAULT_BG) {
                int base = bgCount * 3;
                bgPtr[base]     = runStart;
                bgPtr[base + 1] = runEnd;
                bgPtr[base + 2] = static_cast<jint>(bg);
                bgCount++;
            }
            runStart = runEnd;
        }

        for (int c = 0; c < cols && glCount < maxGlyphs; ++c) {
            const Cell& cell = row.cells[static_cast<size_t>(c)];
            if (cell.codepoint <= ' ' || (cell.flags & (FLAG_INVISIBLE | FLAG_WIDE_TRAIL)) != 0) {
                continue;
            }
            uint32_t fg = engine->isLogicalCellSelected(logicalY, c)
                ? SELECTION_FG
                : ((c >= preDelStart && c < preDelEnd)
                    ? PREDELETE_FG
                    : resolveFgColor(cell.fg, cell.bg, cell.flags));

            if (!emitProceduralBoxOrBlockInCpp26(cell.codepoint, c, fg, glPtr, glCount, maxGlyphs)) {
                if (glCount < maxGlyphs) {
                    int base = glCount * 4;
                    glPtr[base]     = static_cast<jint>(cell.codepoint);
                    glPtr[base + 1] = c;
                    glPtr[base + 2] = static_cast<jint>(fg);
                    glPtr[base + 3] = static_cast<jint>(cell.flags);
                    glCount++;
                }
            }
        }
    }

    if (glPtr) env->ReleasePrimitiveArrayCritical(outGlyphs, glPtr, 0);
    if (bgPtr) env->ReleasePrimitiveArrayCritical(outBgRuns, bgPtr, 0);
    engine->unlock();

    return (bgCount << 16) | (glCount & 0xFFFF);
}

// ============================================================================
// Native C++26 Multi-Language Code Syntax Highlighter Lexer
// Returns packed triples: [startUtf16Idx, endUtf16Idx, tokenCategory]
// Categories:
//   1 = Keyword / Control Flow
//   2 = String / Char / Template Literal
//   3 = Comment (Line / Block / XML)
//   4 = Number / Hex / Boolean / Null
//   5 = Function Call / Shell Variable ($VAR) / Builtin
//   6 = Preprocessor (#include) / Decorator (@Annot) / CLI Flag (--flag)
//   7 = Markup Tag (<tag>) / Config Key ("key":) / Markdown Heading (###)
// ============================================================================
static inline bool isIdentStart16(jchar ch) noexcept {
    return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_';
}

static inline bool isIdentCont16(jchar ch) noexcept {
    return isIdentStart16(ch) || (ch >= '0' && ch <= '9');
}

static inline bool isDigit16(jchar ch) noexcept {
    return (ch >= '0' && ch <= '9');
}

static inline bool isHexDigit16(jchar ch) noexcept {
    return isDigit16(ch) || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F') || ch == '_';
}

static int classifyIdentifierCpp26(const jchar* buf, int start, int end) noexcept {
    int len = end - start;
    if (len < 2 || len > 20) return 0;
    char w[24];
    for (int i = 0; i < len; ++i) {
        jchar c = buf[start + i];
        if (c > 127) return 0;
        w[i] = static_cast<char>(c);
    }
    w[len] = '\0';

    static const char* const kBoolOrNull[] = {
        "true", "false", "null", "nullptr", "None", "True", "False", "nil", "undefined", "NaN"
    };
    for (const char* b : kBoolOrNull) {
        if (strcmp(w, b) == 0) return 4;
    }

    static const char* const kKeywords[] = {
        "if", "else", "elif", "fi", "then", "for", "while", "do", "done", "until",
        "case", "esac", "in", "function", "return", "break", "continue", "switch",
        "default", "try", "catch", "finally", "throw", "raise", "except", "with",
        "as", "import", "from", "export", "package", "class", "struct", "enum",
        "interface", "trait", "impl", "pub", "priv", "private", "protected",
        "public", "internal", "open", "final", "abstract", "override", "virtual",
        "static", "const", "constexpr", "val", "var", "let", "mut", "fn", "fun",
        "def", "lambda", "async", "await", "yield", "match", "where", "type",
        "typedef", "typename", "template", "namespace", "using", "new", "delete",
        "this", "super", "self", "sizeof", "typeof", "instanceof", "is", "when",
        "object", "companion", "init", "defer", "go", "chan", "select", "fallthrough",
        "local", "readonly", "declare", "typeset", "unset", "shift", "exit", "source"
    };
    for (const char* kw : kKeywords) {
        if (strcmp(w, kw) == 0) return 1;
    }

    static const char* const kTypesAndBuiltins[] = {
        "void", "int", "long", "short", "char", "float", "double", "bool", "boolean",
        "byte", "usize", "isize", "u8", "u16", "u32", "u64", "i8", "i16", "i32", "i64",
        "f32", "f64", "size_t", "ssize_t", "uint8_t", "uint16_t", "uint32_t", "uint64_t",
        "int8_t", "int16_t", "int32_t", "int64_t", "String", "Int", "Long", "Float",
        "Double", "Boolean", "Unit", "Any", "List", "Map", "Set", "Array", "Vec",
        "Option", "Result", "Some", "Ok", "Err", "std", "string", "vector", "auto",
        "echo", "printf", "read", "cd", "pwd", "ls", "cat", "grep", "sed", "awk",
        "find", "xargs", "chmod", "chown", "mkdir", "rm", "cp", "mv", "ln", "tar",
        "curl", "wget", "ssh", "scp", "sftp", "git", "apt", "pkg", "dpkg", "su",
        "sudo", "print", "len", "range", "open", "str", "dict", "list", "set", "tuple"
    };
    for (const char* tb : kTypesAndBuiltins) {
        if (strcmp(w, tb) == 0) return 5;
    }
    return 0;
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
    for (char& c : fname) c = static_cast<char>(tolower(static_cast<unsigned char>(c)));

    auto endsWith = [&](const char* suffix) -> bool {
        size_t sl = strlen(suffix);
        return fname.size() >= sl && fname.compare(fname.size() - sl, sl, suffix) == 0;
    };

    const bool isXmlOrSvg = endsWith(".xml") || endsWith(".html") || endsWith(".htm") ||
                            endsWith(".svg") || endsWith(".plist") || endsWith(".xhtml");
    const bool isMarkdown = endsWith(".md") || endsWith(".markdown");
    const bool isConfig   = endsWith(".json") || endsWith(".yaml") || endsWith(".yml") ||
                            endsWith(".toml") || endsWith(".ini") || endsWith(".conf") ||
                            endsWith(".cfg") || endsWith(".properties");
    const bool isShellOrPy = endsWith(".sh") || endsWith(".bash") || endsWith(".zsh") ||
                             endsWith(".py") || endsWith(".pyw") || endsWith(".rb") ||
                             endsWith(".pl") || endsWith(".env") || isConfig ||
                             fname == ".bashrc" || fname == ".profile" || fname == "makefile" ||
                             fname == "dockerfile" || fname == "cmakelists.txt";

    const int limit = std::min<int>(static_cast<int>(totalLen), 131072);
    constexpr size_t kMaxTriples = 8192;
    std::vector<jint> out;
    out.reserve(2048 * 3);

    auto pushToken = [&](int s, int e, int cat) {
        if (e > s && (out.size() / 3) < kMaxTriples) {
            out.push_back(s);
            out.push_back(e);
            out.push_back(cat);
        }
    };

    int i = 0;
    bool atLineStart = true;

    while (i < limit && (out.size() / 3) < kMaxTriples) {
        jchar c = chars[i];
        if (c == '\n' || c == '\r') {
            atLineStart = true;
            ++i;
            continue;
        }
        if (c == ' ' || c == '\t') {
            ++i;
            continue;
        }

        // 1. Markdown headings / bold / inline code
        if (isMarkdown) {
            if (atLineStart && c == '#') {
                int s = i;
                while (i < limit && chars[i] != '\n') ++i;
                pushToken(s, i, 7);
                atLineStart = false;
                continue;
            }
            if (c == '`') {
                int s = i++;
                if (i + 1 < limit && chars[i] == '`' && chars[i + 1] == '`') {
                    i += 2;
                    while (i + 2 < limit && !(chars[i] == '`' && chars[i + 1] == '`' && chars[i + 2] == '`')) ++i;
                    if (i + 2 < limit) i += 3; else i = limit;
                } else {
                    while (i < limit && chars[i] != '`' && chars[i] != '\n') ++i;
                    if (i < limit && chars[i] == '`') ++i;
                }
                pushToken(s, i, 2);
                atLineStart = false;
                continue;
            }
        }

        // 2. XML / HTML / SVG comments and tags
        if (isXmlOrSvg || (c == '<' && i + 3 < limit && chars[i + 1] == '!' && chars[i + 2] == '-' && chars[i + 3] == '-')) {
            if (c == '<' && i + 3 < limit && chars[i + 1] == '!' && chars[i + 2] == '-' && chars[i + 3] == '-') {
                int s = i;
                i += 4;
                while (i + 2 < limit && !(chars[i] == '-' && chars[i + 1] == '-' && chars[i + 2] == '>')) ++i;
                if (i + 2 < limit) i += 3; else i = limit;
                pushToken(s, i, 3);
                atLineStart = false;
                continue;
            }
            if (isXmlOrSvg && c == '<') {
                int s = i++;
                if (i < limit && (chars[i] == '/' || chars[i] == '?' || chars[i] == '!')) ++i;
                while (i < limit && (isIdentCont16(chars[i]) || chars[i] == ':' || chars[i] == '-')) ++i;
                pushToken(s, i, 7);
                while (i < limit && chars[i] != '>') {
                    if (chars[i] == '"' || chars[i] == '\'') {
                        jchar q = chars[i];
                        int qs = i++;
                        while (i < limit && chars[i] != q) {
                            if (chars[i] == '\\' && i + 1 < limit) ++i;
                            ++i;
                        }
                        if (i < limit) ++i;
                        pushToken(qs, i, 2);
                    } else if (isIdentStart16(chars[i])) {
                        int as = i++;
                        while (i < limit && (isIdentCont16(chars[i]) || chars[i] == '-' || chars[i] == ':')) ++i;
                        pushToken(as, i, 6);
                    } else {
                        if (chars[i] == '/' && i + 1 < limit && chars[i + 1] == '>') {
                            pushToken(i, i + 2, 7);
                            i += 2;
                            break;
                        }
                        ++i;
                    }
                }
                if (i < limit && chars[i] == '>') {
                    pushToken(i, i + 1, 7);
                    ++i;
                }
                atLineStart = false;
                continue;
            }
        }

        // 3. C/C++/JS/Kotlin/Go/Rust Comments (// and /* */)
        if (c == '/' && i + 1 < limit) {
            if (chars[i + 1] == '/') {
                int s = i;
                i += 2;
                while (i < limit && chars[i] != '\n') ++i;
                pushToken(s, i, 3);
                atLineStart = false;
                continue;
            }
            if (chars[i + 1] == '*') {
                int s = i;
                i += 2;
                while (i + 1 < limit && !(chars[i] == '*' && chars[i + 1] == '/')) ++i;
                if (i + 1 < limit) i += 2; else i = limit;
                pushToken(s, i, 3);
                atLineStart = false;
                continue;
            }
        }

        // 4. Hash (#): Shebang / Preprocessor (#include, #define) / Comment (# ...)
        if (c == '#') {
            if (i == 0 && i + 1 < limit && chars[i + 1] == '!') {
                int s = i;
                while (i < limit && chars[i] != '\n') ++i;
                pushToken(s, i, 6);
                atLineStart = false;
                continue;
            }
            if (!isShellOrPy && atLineStart) {
                int s = i++;
                while (i < limit && (chars[i] == ' ' || chars[i] == '\t')) ++i;
                while (i < limit && isIdentCont16(chars[i])) ++i;
                pushToken(s, i, 6);
                atLineStart = false;
                continue;
            }
            int s = i;
            while (i < limit && chars[i] != '\n') ++i;
            pushToken(s, i, 3);
            atLineStart = false;
            continue;
        }

        // 5. INI / TOML section headers [section]
        if (isConfig && atLineStart && c == '[') {
            int s = i++;
            while (i < limit && chars[i] != ']' && chars[i] != '\n') ++i;
            if (i < limit && chars[i] == ']') ++i;
            pushToken(s, i, 7);
            atLineStart = false;
            continue;
        }

        // 6. Strings ("...", '...', `...`, triple-quoted)
        if (c == '"' || c == '\'' || c == '`') {
            jchar q = c;
            int s = i++;
            if ((q == '"' || q == '\'') && i + 1 < limit && chars[i] == q && chars[i + 1] == q) {
                i += 2;
                while (i + 2 < limit && !(chars[i] == q && chars[i + 1] == q && chars[i + 2] == q)) {
                    if (chars[i] == '\\' && i + 1 < limit) ++i;
                    ++i;
                }
                if (i + 2 < limit) i += 3; else i = limit;
                pushToken(s, i, 2);
            } else {
                while (i < limit && chars[i] != q && (q == '`' || chars[i] != '\n')) {
                    if (chars[i] == '\\' && i + 1 < limit) ++i;
                    ++i;
                }
                if (i < limit && chars[i] == q) ++i;
                int look = i;
                while (look < limit && (chars[look] == ' ' || chars[look] == '\t')) ++look;
                int cat = (q == '"' && look < limit && chars[look] == ':') ? 7 : 2;
                pushToken(s, i, cat);
            }
            atLineStart = false;
            continue;
        }

        // 7. Shell / PHP / Perl Variables ($VAR, ${VAR}, $1, $@)
        if (c == '$' && i + 1 < limit) {
            jchar nx = chars[i + 1];
            if (nx == '{') {
                int s = i;
                i += 2;
                while (i < limit && chars[i] != '}' && chars[i] != '\n') ++i;
                if (i < limit && chars[i] == '}') ++i;
                pushToken(s, i, 5);
                atLineStart = false;
                continue;
            }
            if (isIdentStart16(nx) || isDigit16(nx) || nx == '@' || nx == '?' || nx == '#' || nx == '*') {
                int s = i;
                i += 2;
                while (i < limit && isIdentCont16(chars[i])) ++i;
                pushToken(s, i, 5);
                atLineStart = false;
                continue;
            }
        }

        // 8. Annotations / Decorators (@Override, @JvmStatic)
        if (c == '@' && i + 1 < limit && isIdentStart16(chars[i + 1])) {
            int s = i;
            i += 2;
            while (i < limit && (isIdentCont16(chars[i]) || chars[i] == '.')) ++i;
            pushToken(s, i, 6);
            atLineStart = false;
            continue;
        }

        // 9. CLI flags in Shell (--flag or -f after whitespace)
        if (c == '-' && i + 1 < limit && (i == 0 || chars[i - 1] == ' ' || chars[i - 1] == '\t') &&
            (chars[i + 1] == '-' || isIdentStart16(chars[i + 1]))) {
            int s = i;
            ++i;
            if (i < limit && chars[i] == '-') ++i;
            while (i < limit && (isIdentCont16(chars[i]) || chars[i] == '-')) ++i;
            if (i > s + 1) {
                pushToken(s, i, 6);
                atLineStart = false;
                continue;
            }
        }

        // 10. Numbers (decimal, hex 0x..., binary 0b..., float)
        if (isDigit16(c)) {
            int s = i++;
            if (c == '0' && i < limit && (chars[i] == 'x' || chars[i] == 'X' || chars[i] == 'b' || chars[i] == 'B')) {
                ++i;
                while (i < limit && isHexDigit16(chars[i])) ++i;
            } else {
                while (i < limit && (isDigit16(chars[i]) || chars[i] == '.' || chars[i] == '_')) ++i;
                if (i < limit && (chars[i] == 'e' || chars[i] == 'E')) {
                    ++i;
                    if (i < limit && (chars[i] == '+' || chars[i] == '-')) ++i;
                    while (i < limit && isDigit16(chars[i])) ++i;
                }
            }
            while (i < limit && (chars[i] == 'f' || chars[i] == 'F' || chars[i] == 'L' || chars[i] == 'u' || chars[i] == 'U')) ++i;
            pushToken(s, i, 4);
            atLineStart = false;
            continue;
        }

        // 11. Identifiers, Keywords, Types, YAML/INI keys, and Function Calls
        if (isIdentStart16(c)) {
            int s = i++;
            while (i < limit && (isIdentCont16(chars[i]) || (isConfig && chars[i] == '-'))) ++i;

            int look = i;
            while (look < limit && (chars[look] == ' ' || chars[look] == '\t')) ++look;

            if (atLineStart && isConfig && look < limit && (chars[look] == ':' || chars[look] == '=')) {
                pushToken(s, i, 7);
            } else {
                int cat = classifyIdentifierCpp26(chars, s, i);
                if (cat == 0 && look < limit && chars[look] == '(') {
                    cat = 5;
                } else if (cat == 0 && chars[s] >= 'A' && chars[s] <= 'Z') {
                    cat = 5;
                }
                if (cat != 0) {
                    pushToken(s, i, cat);
                }
            }
            atLineStart = false;
            continue;
        }

        atLineStart = false;
        ++i;
    }

    env->ReleaseStringChars(codeStr, chars);

    jintArray arr = env->NewIntArray(static_cast<jsize>(out.size()));
    if (arr != nullptr && !out.empty()) {
        env->SetIntArrayRegion(arr, 0, static_cast<jsize>(out.size()), out.data());
    }
    return arr;
}

} // extern "C"
