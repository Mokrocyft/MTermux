// MTermux (com.mtermux) Thin JNI Bridge to Pure Rust Core (`rust/mtermux-core-rs`)
// Zero business logic lives here — 100% of PTY, VT100/xterm, sessions, bootstrap,
// SSH/SFTP, power governor, OKLCH, syntax lexer, and animations run in Rust.

#include <jni.h>
#include "mtermux_rust.h"
#include <pthread.h>
#include <signal.h>
#include <stdint.h>
#include <string.h>
#include <zlib.h>

#include <string>
#include <vector>

extern "C" {
extern const jbyte blob[];
extern const int32_t blob_size;
}

namespace {

constexpr const char PREFIX_PATH[] = "/data/data/com.mtermux/file/usr";

static JavaVM* gJvm = nullptr;
static pthread_mutex_t gViewMutex = PTHREAD_MUTEX_INITIALIZER;
static jobject gSurfaceView = nullptr;
static jmethodID gPostInvalidateId = nullptr;

// Safe UTF-8 -> UTF-16 jstring conversion (replaces malformed bytes with U+FFFD so ART never aborts)
static jstring toJStringSafe(JNIEnv* env, const char* data, size_t len) noexcept {
    if (!env) return nullptr;
    std::vector<jchar> u16;
    u16.reserve(len);
    const uint8_t* s = reinterpret_cast<const uint8_t*>(data);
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

static jstring takeRustString(JNIEnv* env, char* ptr, const char* fallback = "") noexcept {
    if (!ptr) return toJStringSafe(env, fallback, strlen(fallback));
    jstring res = toJStringSafe(env, ptr, strlen(ptr));
    mtermux_rs_free_string(ptr);
    return res;
}

static jstring takeRustStringNullable(JNIEnv* env, char* ptr) noexcept {
    if (!ptr) return nullptr;
    jstring res = toJStringSafe(env, ptr, strlen(ptr));
    mtermux_rs_free_string(ptr);
    return res;
}

static std::string fromJString(JNIEnv* env, jstring jStr) {
    if (!jStr) return {};
    const char* utf = env->GetStringUTFChars(jStr, nullptr);
    if (!utf) return {};
    std::string out(utf);
    env->ReleaseStringUTFChars(jStr, utf);
    return out;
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
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(localView);
    }
    if (attachedHere) gJvm->DetachCurrentThread();
}

static bool zlibInflateRawCallback(
    const uint8_t* compPtr, size_t compLen, uint8_t* outPtr, size_t outLen) noexcept {
    z_stream zs{};
    zs.next_in = const_cast<Bytef*>(reinterpret_cast<const Bytef*>(compPtr));
    zs.avail_in = static_cast<uInt>(compLen);
    zs.next_out = reinterpret_cast<Bytef*>(outPtr);
    zs.avail_out = static_cast<uInt>(outLen);
    if (inflateInit2(&zs, -MAX_WBITS) != Z_OK) return false;
    int zrc = inflate(&zs, Z_FINISH);
    inflateEnd(&zs);
    return (zrc == Z_STREAM_END || zrc == Z_OK);
}

static jint packRowViaRust(
    JNIEnv* env, jint index, jint scrollOffset, jint screenRow,
    jintArray outBgRuns, jintArray outGlyphs) noexcept {
    if (!outBgRuns || !outGlyphs) return 0;
    jsize bgLen = env->GetArrayLength(outBgRuns);
    jsize glLen = env->GetArrayLength(outGlyphs);
    if (bgLen < 3 || glLen < 4) return 0;
    auto* bgPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outBgRuns, nullptr));
    auto* glPtr = static_cast<jint*>(env->GetPrimitiveArrayCritical(outGlyphs, nullptr));
    jint packed = 0;
    if (bgPtr && glPtr) {
        packed = static_cast<jint>(mtermux_rs_mgr_pack_row_render(
            static_cast<int32_t>(index),
            static_cast<int32_t>(scrollOffset),
            static_cast<int32_t>(screenRow),
            reinterpret_cast<int32_t*>(bgPtr),
            static_cast<size_t>(bgLen),
            reinterpret_cast<int32_t*>(glPtr),
            static_cast<size_t>(glLen)
        ));
    }
    if (glPtr) env->ReleasePrimitiveArrayCritical(outGlyphs, glPtr, 0);
    if (bgPtr) env->ReleasePrimitiveArrayCritical(outBgRuns, bgPtr, 0);
    return packed;
}

} // namespace

extern "C" {

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    signal(SIGPIPE, SIG_IGN);
    gJvm = vm;
    mtermux_rs_mgr_set_callbacks(&notifySurfaceFromNative, &zlibInflateRawCallback);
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
    std::string libDir = fromJString(env, nativeLibDir);
    return static_cast<jint>(mtermux_rs_mgr_init_and_poll_bootstrap(
        libDir.c_str(),
        reinterpret_cast<const uint8_t*>(blob),
        blob_size > 0 ? static_cast<size_t>(blob_size) : 0
    ));
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeNewSession(
    JNIEnv* /*env*/, jclass /*clazz*/, jboolean asRoot, jint rows, jint cols, jint cellW, jint cellH) {
    return static_cast<jint>(mtermux_rs_mgr_new_session(asRoot == JNI_TRUE, rows, cols, cellW, cellH));
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSwitchSession(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    mtermux_rs_mgr_switch_session(index);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeCloseSession(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    return static_cast<jint>(mtermux_rs_mgr_close_session(index));
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDestroyAll(JNIEnv* /*env*/, jclass /*clazz*/) {
    mtermux_rs_mgr_destroy_all();
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSessionCount(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_session_count());
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetActiveIndex(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_active_index());
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsSessionRoot(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    return mtermux_rs_mgr_is_session_root(index) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeResizeActive(
    JNIEnv* /*env*/, jclass /*clazz*/, jint rows, jint cols, jint cellW, jint cellH) {
    mtermux_rs_mgr_resize_active(rows, cols, cellW, cellH);
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeFrameDirty(JNIEnv* /*env*/, jclass /*clazz*/) {
    return mtermux_rs_mgr_consume_frame_dirty(-1) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeOsc52Clipboard(JNIEnv* env, jclass /*clazz*/) {
    return takeRustStringNullable(env, mtermux_rs_mgr_consume_osc52());
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStartTextSelection(
    JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset, jint screenCol, jint screenRow) {
    mtermux_rs_mgr_start_selection(scrollOffset, screenCol, screenRow);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeOnSelectionTouchPx(
    JNIEnv* /*env*/, jclass /*clazz*/, jint action, jint scrollOffset,
    jfloat touchX, jfloat touchY, jfloat cellW, jfloat cellH, jfloat viewW, jfloat viewH, jfloat radiusPx) {
    return static_cast<jint>(mtermux_rs_mgr_on_selection_touch(
        action, scrollOffset, touchX, touchY, cellW, cellH, viewW, viewH, radiusPx));
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectionGeometryPx(
    JNIEnv* env, jclass /*clazz*/, jint scrollOffset,
    jfloat cellW, jfloat cellH, jfloat viewW, jfloat viewH, jfloat radiusPx, jfloatArray outGeom) {
    float geom[14]{};
    bool ok = mtermux_rs_mgr_get_selection_geom(scrollOffset, cellW, cellH, viewW, viewH, radiusPx, geom);
    if (ok && outGeom && env->GetArrayLength(outGeom) >= 14) {
        env->SetFloatArrayRegion(outGeom, 0, 14, geom);
    }
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStopTextSelection(JNIEnv* /*env*/, jclass /*clazz*/) {
    return mtermux_rs_mgr_stop_selection() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsSelectingText(JNIEnv* /*env*/, jclass /*clazz*/) {
    return mtermux_rs_mgr_is_selecting() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSelectAll(JNIEnv* /*env*/, jclass /*clazz*/, jint scrollOffset) {
    mtermux_rs_mgr_select_all(scrollOffset);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSelectedText(JNIEnv* env, jclass /*clazz*/) {
    return takeRustString(env, mtermux_rs_mgr_get_selected_text());
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDispatchCustomKey(JNIEnv* env, jclass /*clazz*/, jstring keyLabel) {
    std::string label = fromJString(env, keyLabel);
    return static_cast<jint>(mtermux_rs_mgr_dispatch_custom_key(label.c_str()));
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetModifierMask(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_modifier_mask());
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendText(JNIEnv* env, jclass /*clazz*/, jstring text, jboolean isPaste) {
    if (!text) return;
    std::string payload = fromJString(env, text);
    mtermux_rs_mgr_send_text(payload.c_str(), isPaste != JNI_FALSE);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendKeyEvent(
    JNIEnv* /*env*/, jclass /*clazz*/, jint keyCode, jint unicodeChar, jint metaState) {
    return static_cast<jint>(mtermux_rs_mgr_send_key_event(keyCode, unicodeChar, metaState));
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSendMouse(
    JNIEnv* /*env*/, jclass /*clazz*/, jint button, jint col, jint row, jboolean pressed) {
    mtermux_rs_mgr_send_mouse(button, col, row, pressed != JNI_FALSE);
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetActiveScrollback(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_get_scrollback());
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeIsRowDirty(JNIEnv* /*env*/, jclass /*clazz*/, jint screenRow) {
    return mtermux_rs_mgr_is_row_dirty(screenRow) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeClearDirtyFlags(JNIEnv* /*env*/, jclass /*clazz*/) {
    mtermux_rs_mgr_clear_dirty_flags();
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackRowRender(
    JNIEnv* env, jclass /*clazz*/, jint scrollOffset, jint screenRow, jintArray outBgRuns, jintArray outGlyphs) {
    return packRowViaRust(env, -1, scrollOffset, screenRow, outBgRuns, outGlyphs);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetDefaultCursorShape(JNIEnv* /*env*/, jclass /*clazz*/, jint shape) {
    mtermux_rs_mgr_set_default_cursor_shape(shape);
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetPreDeleteCount(JNIEnv* /*env*/, jclass /*clazz*/, jint count) {
    mtermux_rs_mgr_set_pre_delete_count(count);
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInputLineBeforeCursor(JNIEnv* env, jclass /*clazz*/) {
    return takeRustString(env, mtermux_rs_mgr_get_input_line_before_cursor());
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePingHostMs(
    JNIEnv* env, jclass /*clazz*/, jstring jHost, jint port, jint timeoutMs) {
    std::string host = fromJString(env, jHost);
    return static_cast<jint>(mtermux_rs_ping_host_ms(host.c_str(), port, timeoutMs));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeBuildSshCommand(
    JNIEnv* env, jclass /*clazz*/,
    jstring jHost, jint port, jstring jUser, jint authType, jstring jSecret,
    jstring jLocalFwds, jstring jRemoteFwds, jstring jDynamicPort, jstring jJumpHost,
    jint keepAliveSec, jboolean tunnelOnlyN, jboolean compression, jboolean forwardAgent,
    jboolean ipv4Only, jstring jCustomFlags, jstring jStartupCmd, jboolean withAskPass) {
    std::string host = fromJString(env, jHost);
    std::string user = fromJString(env, jUser);
    std::string secret = fromJString(env, jSecret);
    std::string localFwds = fromJString(env, jLocalFwds);
    std::string remoteFwds = fromJString(env, jRemoteFwds);
    std::string dynamicPort = fromJString(env, jDynamicPort);
    std::string jumpHost = fromJString(env, jJumpHost);
    std::string customFlags = fromJString(env, jCustomFlags);
    std::string startupCmd = fromJString(env, jStartupCmd);
    return takeRustString(env, mtermux_rs_mgr_build_ssh_command_full(
        host.c_str(), port, user.c_str(), authType, secret.c_str(),
        localFwds.c_str(), remoteFwds.c_str(), dynamicPort.c_str(), jumpHost.c_str(),
        keepAliveSec, tunnelOnlyN != JNI_FALSE, compression != JNI_FALSE,
        forwardAgent != JNI_FALSE, ipv4Only != JNI_FALSE,
        customFlags.c_str(), startupCmd.c_str(), withAskPass != JNI_FALSE));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeParseSshCommand(JNIEnv* env, jclass /*clazz*/, jstring jRawCmd) {
    std::string raw = fromJString(env, jRawCmd);
    return takeRustString(env, mtermux_rs_parse_ssh_command(raw.c_str()));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeExecLocalRootCmd(JNIEnv* env, jclass /*clazz*/, jstring jShellCmd) {
    std::string cmd = fromJString(env, jShellCmd);
    return takeRustString(env, mtermux_rs_exec_root_shell(cmd.c_str(), 10000), "ERR\n");
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeTranslateUi(
    JNIEnv* env, jclass /*clazz*/, jstring jLang, jstring jRu, jstring jEn) {
    std::string lang = fromJString(env, jLang);
    std::string ru = fromJString(env, jRu);
    std::string en = fromJString(env, jEn);
    return takeRustString(env, mtermux_rs_translate_ui(lang.c_str(), ru.c_str(), en.c_str()), en.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeListLocalDir(
    JNIEnv* env, jclass /*clazz*/, jstring jDirPath, jboolean showHidden, jstring jSearchQuery) {
    std::string dirPath = fromJString(env, jDirPath);
    std::string query = fromJString(env, jSearchQuery);
    return takeRustString(env, mtermux_rs_mgr_list_local_dir_full(
        dirPath.c_str(), showHidden != JNI_FALSE, query.c_str()));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeExecRemoteSftp(
    JNIEnv* env, jclass /*clazz*/,
    jstring jHost, jint port, jstring jUser, jint authType, jstring jSecret,
    jstring jJumpHost, jstring jRemoteShCmd) {
    std::string host = fromJString(env, jHost);
    std::string user = fromJString(env, jUser);
    std::string secret = fromJString(env, jSecret);
    std::string jumpHost = fromJString(env, jJumpHost);
    std::string remoteSh = fromJString(env, jRemoteShCmd);
    bool ok = false;
    char* res = mtermux_rs_run_remote_sftp_command(
        host.c_str(), port, user.c_str(), authType, secret.c_str(), jumpHost.c_str(), remoteSh.c_str(), &ok);
    std::string out = std::string(ok ? "OK\n" : "ERR\n") + (res ? res : "");
    mtermux_rs_free_string(res);
    return toJStringSafe(env, out.data(), out.size());
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeListRemoteSftpDir(
    JNIEnv* env, jclass /*clazz*/,
    jstring jHost, jint port, jstring jUser, jint authType, jstring jSecret,
    jstring jJumpHost, jstring jRemoteDir, jboolean showHidden, jstring jSearchQuery) {
    std::string host = fromJString(env, jHost);
    std::string user = fromJString(env, jUser);
    std::string secret = fromJString(env, jSecret);
    std::string jumpHost = fromJString(env, jJumpHost);
    std::string remoteDir = fromJString(env, jRemoteDir);
    std::string query = fromJString(env, jSearchQuery);
    return takeRustString(env, mtermux_rs_list_remote_sftp_dir(
        host.c_str(), port, user.c_str(), authType, secret.c_str(),
        jumpHost.c_str(), remoteDir.c_str(), showHidden == JNI_TRUE, query.c_str()), "ERR\n");
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetInstalledPackages(JNIEnv* env, jclass /*clazz*/) {
    return takeRustString(env, mtermux_rs_get_installed_packages(PREFIX_PATH));
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetCursorState(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_get_cursor_state(-1));
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetModesMask(JNIEnv* /*env*/, jclass /*clazz*/) {
    return static_cast<jint>(mtermux_rs_mgr_get_modes_mask());
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetTranscriptText(JNIEnv* env, jclass /*clazz*/) {
    return takeRustString(env, mtermux_rs_mgr_get_transcript_text());
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSearchTerminal(
    JNIEnv* env, jclass /*clazz*/, jstring jQuery, jint maxMatches) {
    std::string q = fromJString(env, jQuery);
    return takeRustString(env, mtermux_rs_mgr_search_terminal(q.c_str(), maxMatches));
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetUrlAtCell(
    JNIEnv* env, jclass /*clazz*/, jint scrollOffset, jint screenRow, jint col) {
    return takeRustString(env, mtermux_rs_mgr_get_url_at_cell(scrollOffset, screenRow, col));
}

JNIEXPORT jintArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGenerateColorSpec2026Palette(
    JNIEnv* env, jclass /*clazz*/, jint seedArgb, jint styleIndex) {
    int32_t tokens[14];
    mtermux_rs_generate_colorspec2026_palette(static_cast<uint32_t>(seedArgb), styleIndex, tokens);
    jintArray result = env->NewIntArray(14);
    if (result) env->SetIntArrayRegion(result, 0, 14, reinterpret_cast<const jint*>(tokens));
    return result;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeDiscoverCustomFonts(JNIEnv* env, jclass /*clazz*/) {
    return takeRustString(env, mtermux_rs_discover_custom_fonts());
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
    return mtermux_rs_mgr_should_auto_release_wakelock() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeSetMaxScrollback(JNIEnv* /*env*/, jclass /*clazz*/, jint maxLines) {
    mtermux_rs_mgr_set_max_scrollback(maxLines);
}

JNIEXPORT jfloatArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeComputeM3LoadingPolygon(
    JNIEnv* env, jclass /*clazz*/, jfloat phase, jfloat pullProgress, jboolean isRefreshing, jfloat radiusPx) {
    constexpr jsize kCoordCount = 120 * 2;
    jfloat coords[kCoordCount];
    mtermux_rs_compute_m3_loading_polygon(phase, pullProgress, isRefreshing != JNI_FALSE, radiusPx, coords);
    jfloatArray out = env->NewFloatArray(kCoordCount);
    if (out) env->SetFloatArrayRegion(out, 0, kCoordCount, coords);
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_mtermux_app_TermuxActivity_nativeStageKeyOrParseFileZillaXml(
    JNIEnv* env, jclass /*clazz*/, jstring jInput, jboolean isFileZillaXml) {
    std::string input = fromJString(env, jInput);
    return takeRustString(env, mtermux_rs_stage_key_or_parse_filezilla(input.c_str(), isFileZillaXml == JNI_TRUE));
}

JNIEXPORT jfloat JNICALL
Java_com_mtermux_app_TermuxActivity_nativeEvalAnimCurve(JNIEnv* /*env*/, jclass /*clazz*/, jint curveType, jfloat rawT) {
    return static_cast<jfloat>(mtermux_rs_eval_anim_curve(curveType, rawT));
}

JNIEXPORT jfloatArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeComputeLiquidPillStep(
    JNIEnv* env, jclass /*clazz*/,
    jfloat rawT, jboolean movingRight, jfloat startLeft, jfloat startRight,
    jfloat endLeft, jfloat endRight, jfloat liveOuterW, jfloat liveTabW, jfloat minPillW) {
    float xyz[3] = {0.0f, 0.0f, 1.0f};
    mtermux_rs_compute_liquid_pill_step(
        rawT, movingRight != JNI_FALSE, startLeft, startRight, endLeft, endRight, liveOuterW, liveTabW, minPillW, xyz);
    jfloatArray arr = env->NewFloatArray(3);
    if (arr) env->SetFloatArrayRegion(arr, 0, 3, xyz);
    return arr;
}

JNIEXPORT jlongArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeCalculateDirWeight(JNIEnv* env, jclass /*clazz*/, jstring jDirPath) {
    std::string dirPath = fromJString(env, jDirPath);
    int64_t totalBytes = 0, fileCount = 0;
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
    std::string input = fromJString(env, jInput);
    return takeRustString(env, mtermux_rs_convert_chmod_info(input.c_str(), isDir != JNI_FALSE, bitMaskOverride), "000\t----------\t0");
}

JNIEXPORT void JNICALL
Java_com_mtermux_app_TermuxActivity_nativeResizeSessionAt(
    JNIEnv* /*env*/, jclass /*clazz*/, jint index, jint rows, jint cols, jint cellW, jint cellH) {
    mtermux_rs_mgr_resize_session_at(index, rows, cols, cellW, cellH);
}

JNIEXPORT jboolean JNICALL
Java_com_mtermux_app_TermuxActivity_nativeConsumeSessionFrameDirty(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    return mtermux_rs_mgr_consume_frame_dirty(index) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativeGetSessionCursorState(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    return static_cast<jint>(mtermux_rs_mgr_get_cursor_state(index));
}

JNIEXPORT jint JNICALL
Java_com_mtermux_app_TermuxActivity_nativePackSessionRowRender(
    JNIEnv* env, jclass /*clazz*/, jint index, jint scrollOffset, jint screenRow, jintArray outBgRuns, jintArray outGlyphs) {
    return packRowViaRust(env, index, scrollOffset, screenRow, outBgRuns, outGlyphs);
}

JNIEXPORT jintArray JNICALL
Java_com_mtermux_app_TermuxActivity_nativeTokenizeCodeSyntax(
    JNIEnv* env, jclass /*clazz*/, jstring codeStr, jstring fileNameStr) {
    if (!codeStr) return env->NewIntArray(0);
    jsize totalLen = env->GetStringLength(codeStr);
    if (totalLen <= 0) return env->NewIntArray(0);
    const jchar* chars = env->GetStringChars(codeStr, nullptr);
    if (!chars) return env->NewIntArray(0);
    std::string fname = fromJString(env, fileNameStr);
    size_t outLen = 0;
    static_assert(sizeof(jchar) == sizeof(uint16_t));
    int32_t* tokens = mtermux_rs_tokenize_code_syntax(
        reinterpret_cast<const uint16_t*>(chars), static_cast<size_t>(totalLen), fname.c_str(), &outLen);
    env->ReleaseStringChars(codeStr, chars);
    jintArray arr = env->NewIntArray(static_cast<jsize>(outLen));
    if (arr && tokens && outLen > 0) {
        static_assert(sizeof(jint) == sizeof(int32_t));
        env->SetIntArrayRegion(arr, 0, static_cast<jsize>(outLen), reinterpret_cast<const jint*>(tokens));
    }
    mtermux_rs_free_i32_array(tokens, outLen);
    return arr;
}

} // extern "C"
