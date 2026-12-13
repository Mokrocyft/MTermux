//! Pure-Rust JNI 1.6 bridge (`libmtermux-core.so`) — zero C/C++ glue, zero external crates.
//!
//! Uses the frozen JNI 1.6 `JNINativeInterface` / `JNIInvokeInterface` C ABI directly
//! (verified against the Oracle JNI 1.6 specification & Android NDK `jni.h`).

use std::ffi::{CStr, c_char, c_int, c_void};
use std::ptr;
use std::sync::Mutex;
use std::sync::atomic::{AtomicPtr, Ordering};

use crate::{
    mtermux_rs_calculate_dir_weight, mtermux_rs_compute_liquid_pill_step,
    mtermux_rs_compute_m3_loading_polygon, mtermux_rs_convert_chmod_info,
    mtermux_rs_discover_custom_fonts, mtermux_rs_eval_anim_curve, mtermux_rs_exec_root_shell,
    mtermux_rs_free_i32_array, mtermux_rs_free_string, mtermux_rs_generate_theme_palette,
    mtermux_rs_get_installed_packages, mtermux_rs_list_remote_sftp_dir, mtermux_rs_parse_ssh_command,
    mtermux_rs_ping_host_ms, mtermux_rs_power_is_background, mtermux_rs_power_set_background,
    mtermux_rs_power_set_power_save, mtermux_rs_run_remote_sftp_command,
    mtermux_rs_stage_key_or_parse_filezilla, mtermux_rs_tokenize_code_syntax,
    mtermux_rs_translate_ui, app_logic, icons, paths, root_daemon, session_mgr, ssh, ssh_net, svg, vt_keys, archive_extract, fs_ops, zip_writer,
};

pub type JBoolean = u8;
pub type JChar = u16;
pub type JInt = i32;
pub type JLong = i64;
pub type JFloat = f32;
pub type JSize = i32;
pub type JObject = *mut c_void;
pub type JClass = JObject;
pub type JString = JObject;
pub type JArray = JObject;
pub type JByteArray = JObject;
pub type JIntArray = JObject;
pub type JLongArray = JObject;
pub type JFloatArray = JObject;
pub type JMethodId = *mut c_void;

pub const JNI_FALSE: JBoolean = 0;
pub const JNI_TRUE: JBoolean = 1;
pub const JNI_OK: JInt = 0;
pub const JNI_VERSION_1_6: JInt = 0x0001_0006;

#[repr(C)]
pub union JValue {
    pub z: JBoolean,
    pub i: JInt,
    pub j: JLong,
    pub f: JFloat,
    pub l: JObject,
}

#[repr(C)]
pub struct JNIInvokeInterface {
    pub fns: [*const c_void; 8],
}
pub type JavaVM = *const JNIInvokeInterface;

#[repr(C)]
pub struct JNINativeInterface {
    pub fns: [*const c_void; 233],
}
pub type JNIEnv = *const JNINativeInterface;

// Frozen JNIInvokeInterface vtable indices
const VM_ATTACH_CURRENT_THREAD: usize = 4;
const VM_DETACH_CURRENT_THREAD: usize = 5;
const VM_GET_ENV: usize = 6;

// Frozen JNINativeInterface vtable indices (JNI 1.6 specification)
const ENV_EXCEPTION_CLEAR: usize = 17;
const ENV_NEW_GLOBAL_REF: usize = 21;
const ENV_DELETE_GLOBAL_REF: usize = 22;
const ENV_DELETE_LOCAL_REF: usize = 23;
const ENV_NEW_LOCAL_REF: usize = 25;
const ENV_GET_OBJECT_CLASS: usize = 31;
const ENV_GET_METHOD_ID: usize = 33;
const ENV_CALL_VOID_METHOD_A: usize = 63;
const ENV_NEW_STRING: usize = 163;
const ENV_GET_STRING_LENGTH: usize = 164;
const ENV_GET_STRING_CHARS: usize = 165;
const ENV_RELEASE_STRING_CHARS: usize = 166;
const ENV_GET_STRING_UTF_CHARS: usize = 169;
const ENV_RELEASE_STRING_UTF_CHARS: usize = 170;
const ENV_GET_ARRAY_LENGTH: usize = 171;
const ENV_NEW_BYTE_ARRAY: usize = 176;
const ENV_NEW_INT_ARRAY: usize = 179;
const ENV_NEW_LONG_ARRAY: usize = 180;
const ENV_NEW_FLOAT_ARRAY: usize = 181;
const ENV_GET_BYTE_ARRAY_REGION: usize = 200;
const ENV_SET_BYTE_ARRAY_REGION: usize = 208;
const ENV_SET_INT_ARRAY_REGION: usize = 211;
const ENV_SET_LONG_ARRAY_REGION: usize = 212;
const ENV_SET_FLOAT_ARRAY_REGION: usize = 213;
const ENV_EXCEPTION_CHECK: usize = 228;
const ENV_GET_DIRECT_BUFFER_ADDRESS: usize = 230;
const ENV_GET_DIRECT_BUFFER_CAPACITY: usize = 231;

const SIGPIPE: c_int = 13;
const SIG_IGN: usize = 1;

unsafe extern "C" {
    fn signal(sig: c_int, handler: usize) -> usize;
    static blob: u8;
    static blob_size: i32;
}

struct SurfaceState {
    view: usize,
    post_invalidate_id: usize,
}

static G_JVM: AtomicPtr<JavaVM> = AtomicPtr::new(ptr::null_mut());
static G_SURFACE: Mutex<SurfaceState> = Mutex::new(SurfaceState {
    view: 0,
    post_invalidate_id: 0,
});

#[inline]
unsafe fn env_fn<T: Copy>(env: *mut JNIEnv, idx: usize) -> T {
    unsafe {
        let table = *env;
        std::mem::transmute_copy::<*const c_void, T>(&(*table).fns[idx])
    }
}

#[inline]
unsafe fn vm_fn<T: Copy>(vm: *mut JavaVM, idx: usize) -> T {
    unsafe {
        let table = *vm;
        std::mem::transmute_copy::<*const c_void, T>(&(*table).fns[idx])
    }
}

unsafe fn jni_new_string(env: *mut JNIEnv, u16_ptr: *const JChar, len: JSize) -> JString {
    unsafe {
        let f: extern "C" fn(*mut JNIEnv, *const JChar, JSize) -> JString =
            env_fn(env, ENV_NEW_STRING);
        f(env, u16_ptr, len)
    }
}

unsafe fn jni_get_string_utf_chars(env: *mut JNIEnv, s: JString) -> *const c_char {
    if s.is_null() {
        return ptr::null();
    }
    unsafe {
        let f: extern "C" fn(*mut JNIEnv, JString, *mut JBoolean) -> *const c_char =
            env_fn(env, ENV_GET_STRING_UTF_CHARS);
        f(env, s, ptr::null_mut())
    }
}

unsafe fn jni_release_string_utf_chars(env: *mut JNIEnv, s: JString, chars: *const c_char) {
    if !s.is_null() && !chars.is_null() {
        unsafe {
            let f: extern "C" fn(*mut JNIEnv, JString, *const c_char) =
                env_fn(env, ENV_RELEASE_STRING_UTF_CHARS);
            f(env, s, chars);
        }
    }
}

struct JUtfGuard {
    env: *mut JNIEnv,
    jstr: JString,
    ptr: *const c_char,
}

impl JUtfGuard {
    unsafe fn new(env: *mut JNIEnv, jstr: JString) -> Self {
        let ptr = unsafe { jni_get_string_utf_chars(env, jstr) };
        Self { env, jstr, ptr }
    }

    #[inline]
    fn as_ptr(&self) -> *const c_char {
        if self.ptr.is_null() {
            c"".as_ptr()
        } else {
            self.ptr
        }
    }

    fn as_str(&self) -> std::borrow::Cow<'_, str> {
        if self.ptr.is_null() {
            std::borrow::Cow::Borrowed("")
        } else {
            unsafe { CStr::from_ptr(self.ptr) }.to_string_lossy()
        }
    }
}

impl Drop for JUtfGuard {
    fn drop(&mut self) {
        unsafe { jni_release_string_utf_chars(self.env, self.jstr, self.ptr) };
    }
}

unsafe fn to_jstring_safe(env: *mut JNIEnv, text: &str) -> JString {
    if env.is_null() {
        return ptr::null_mut();
    }
    let mut stack_buf = [0u16; 512];
    let mut count = 0usize;
    let mut overflow = false;
    for unit in text.encode_utf16() {
        if count < stack_buf.len() {
            stack_buf[count] = unit;
            count += 1;
        } else {
            overflow = true;
            break;
        }
    }
    if !overflow {
        unsafe { jni_new_string(env, stack_buf.as_ptr(), count as JSize) }
    } else {
        let heap: Vec<u16> = text.encode_utf16().collect();
        unsafe { jni_new_string(env, heap.as_ptr(), heap.len() as JSize) }
    }
}

unsafe fn take_rust_string(env: *mut JNIEnv, ptr: *mut c_char, fallback: &str) -> JString {
    if ptr.is_null() {
        return unsafe { to_jstring_safe(env, fallback) };
    }
    let cow = unsafe { CStr::from_ptr(ptr) }.to_string_lossy();
    let res = unsafe { to_jstring_safe(env, &cow) };
    unsafe { mtermux_rs_free_string(ptr); }
    res
}

unsafe fn take_rust_string_nullable(env: *mut JNIEnv, ptr: *mut c_char) -> JString {
    if ptr.is_null() {
        return ptr::null_mut();
    }
    let cow = unsafe { CStr::from_ptr(ptr) }.to_string_lossy();
    let res = unsafe { to_jstring_safe(env, &cow) };
    unsafe { mtermux_rs_free_string(ptr); }
    res
}

unsafe fn new_int_array_from_slice(env: *mut JNIEnv, data: &[i32]) -> JIntArray {
    unsafe {
        let new_arr: extern "C" fn(*mut JNIEnv, JSize) -> JIntArray =
            env_fn(env, ENV_NEW_INT_ARRAY);
        let arr = new_arr(env, data.len() as JSize);
        if !arr.is_null() && !data.is_empty() {
            let set_reg: extern "C" fn(*mut JNIEnv, JIntArray, JSize, JSize, *const JInt) =
                env_fn(env, ENV_SET_INT_ARRAY_REGION);
            set_reg(env, arr, 0, data.len() as JSize, data.as_ptr());
        }
        arr
    }
}

unsafe fn new_float_array_from_slice(env: *mut JNIEnv, data: &[f32]) -> JFloatArray {
    unsafe {
        let new_arr: extern "C" fn(*mut JNIEnv, JSize) -> JFloatArray =
            env_fn(env, ENV_NEW_FLOAT_ARRAY);
        let arr = new_arr(env, data.len() as JSize);
        if !arr.is_null() && !data.is_empty() {
            let set_reg: extern "C" fn(*mut JNIEnv, JFloatArray, JSize, JSize, *const JFloat) =
                env_fn(env, ENV_SET_FLOAT_ARRAY_REGION);
            set_reg(env, arr, 0, data.len() as JSize, data.as_ptr());
        }
        arr
    }
}

unsafe fn new_long_array_from_slice(env: *mut JNIEnv, data: &[i64]) -> JLongArray {
    unsafe {
        let new_arr: extern "C" fn(*mut JNIEnv, JSize) -> JLongArray =
            env_fn(env, ENV_NEW_LONG_ARRAY);
        let arr = new_arr(env, data.len() as JSize);
        if !arr.is_null() && !data.is_empty() {
            let set_reg: extern "C" fn(*mut JNIEnv, JLongArray, JSize, JSize, *const JLong) =
                env_fn(env, ENV_SET_LONG_ARRAY_REGION);
            set_reg(env, arr, 0, data.len() as JSize, data.as_ptr());
        }
        arr
    }
}

extern "C" fn notify_surface_from_native() {
    let vm = G_JVM.load(Ordering::Acquire);
    if vm.is_null() || mtermux_rs_power_is_background() {
        return;
    }
    unsafe {
        let mut env_raw: *mut c_void = ptr::null_mut();
        let get_env: extern "C" fn(*mut JavaVM, *mut *mut c_void, JInt) -> JInt =
            vm_fn(vm, VM_GET_ENV);
        let status = get_env(vm, &mut env_raw, JNI_VERSION_1_6);
        let mut attached_here = false;
        if status != JNI_OK || env_raw.is_null() {
            let attach: extern "C" fn(*mut JavaVM, *mut *mut c_void, *mut c_void) -> JInt =
                vm_fn(vm, VM_ATTACH_CURRENT_THREAD);
            if attach(vm, &mut env_raw, ptr::null_mut()) == JNI_OK && !env_raw.is_null() {
                attached_here = true;
            }
        }
        if env_raw.is_null() {
            return;
        }
        let env = env_raw as *mut JNIEnv;

        let (local_view, mid) = {
            let guard = match G_SURFACE.lock() {
                Ok(g) => g,
                Err(e) => e.into_inner(),
            };
            if guard.view != 0 && guard.post_invalidate_id != 0 {
                let new_local: extern "C" fn(*mut JNIEnv, JObject) -> JObject =
                    env_fn(env, ENV_NEW_LOCAL_REF);
                (
                    new_local(env, guard.view as JObject),
                    guard.post_invalidate_id as JMethodId,
                )
            } else {
                (ptr::null_mut(), ptr::null_mut())
            }
        };

        if !local_view.is_null() && !mid.is_null() {
            let call_void_a: extern "C" fn(*mut JNIEnv, JObject, JMethodId, *const JValue) =
                env_fn(env, ENV_CALL_VOID_METHOD_A);
            let empty_args = JValue { j: 0 };
            call_void_a(env, local_view, mid, &empty_args);
            let exc_check: extern "C" fn(*mut JNIEnv) -> JBoolean =
                env_fn(env, ENV_EXCEPTION_CHECK);
            if exc_check(env) != JNI_FALSE {
                let exc_clear: extern "C" fn(*mut JNIEnv) = env_fn(env, ENV_EXCEPTION_CLEAR);
                exc_clear(env);
            }
            let del_local: extern "C" fn(*mut JNIEnv, JObject) = env_fn(env, ENV_DELETE_LOCAL_REF);
            del_local(env, local_view);
        }

        if attached_here {
            let detach: extern "C" fn(*mut JavaVM) -> JInt = vm_fn(vm, VM_DETACH_CURRENT_THREAD);
            let _ = detach(vm);
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn JNI_OnLoad(vm: *mut JavaVM, _reserved: *mut c_void) -> JInt {
    unsafe {
        signal(SIGPIPE, SIG_IGN);
    }
    G_JVM.store(vm, Ordering::Release);
    session_mgr::mtermux_rs_mgr_set_callbacks(Some(notify_surface_from_native));
    JNI_VERSION_1_6
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeRegisterSurface(
    env: *mut JNIEnv,
    _clazz: JClass,
    surface: JObject,
) {
    let mut guard = match G_SURFACE.lock() {
        Ok(g) => g,
        Err(e) => e.into_inner(),
    };
    unsafe {
        if guard.view != 0 {
            let del_global: extern "C" fn(*mut JNIEnv, JObject) =
                env_fn(env, ENV_DELETE_GLOBAL_REF);
            del_global(env, guard.view as JObject);
            guard.view = 0;
            guard.post_invalidate_id = 0;
        }
        if !surface.is_null() {
            let new_global: extern "C" fn(*mut JNIEnv, JObject) -> JObject =
                env_fn(env, ENV_NEW_GLOBAL_REF);
            let get_cls: extern "C" fn(*mut JNIEnv, JObject) -> JClass =
                env_fn(env, ENV_GET_OBJECT_CLASS);
            let get_mid: extern "C" fn(*mut JNIEnv, JClass, *const c_char, *const c_char) -> JMethodId =
                env_fn(env, ENV_GET_METHOD_ID);
            let del_local: extern "C" fn(*mut JNIEnv, JObject) = env_fn(env, ENV_DELETE_LOCAL_REF);

            guard.view = new_global(env, surface) as usize;
            let cls = get_cls(env, surface);
            if !cls.is_null() {
                guard.post_invalidate_id = get_mid(
                    env,
                    cls,
                    c"postInvalidateOnAnimation".as_ptr(),
                    c"()V".as_ptr(),
                ) as usize;
                let exc_check: extern "C" fn(*mut JNIEnv) -> JBoolean =
                    env_fn(env, ENV_EXCEPTION_CHECK);
                if exc_check(env) != JNI_FALSE {
                    let exc_clear: extern "C" fn(*mut JNIEnv) = env_fn(env, ENV_EXCEPTION_CLEAR);
                    exc_clear(env);
                    guard.post_invalidate_id = 0;
                }
                del_local(env, cls);
            }
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeInitAndPollBootstrap(
    env: *mut JNIEnv,
    _clazz: JClass,
    native_lib_dir: JString,
) -> JInt {
    unsafe {
        let dir = JUtfGuard::new(env, native_lib_dir);
        let sz = if blob_size > 0 { blob_size as usize } else { 0 };
        session_mgr::mtermux_rs_mgr_init_and_poll_bootstrap(dir.as_ptr(), &raw const blob, sz)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeNewSession(
    _env: *mut JNIEnv,
    _clazz: JClass,
    as_root: JBoolean,
    rows: JInt,
    cols: JInt,
    cell_w: JInt,
    cell_h: JInt,
) -> JInt {
    session_mgr::mtermux_rs_mgr_new_session(as_root == JNI_TRUE, rows, cols, cell_w, cell_h)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSwitchSession(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
) {
    session_mgr::mtermux_rs_mgr_switch_session(index);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeCloseSession(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
) -> JInt {
    session_mgr::mtermux_rs_mgr_close_session(index)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDestroyAll(
    _env: *mut JNIEnv,
    _clazz: JClass,
) {
    session_mgr::mtermux_rs_mgr_destroy_all();
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSessionCount(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_session_count()
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetActiveIndex(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_active_index()
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeIsSessionRoot(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_is_session_root(index) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeResizeActive(
    _env: *mut JNIEnv,
    _clazz: JClass,
    rows: JInt,
    cols: JInt,
    cell_w: JInt,
    cell_h: JInt,
) {
    session_mgr::mtermux_rs_mgr_resize_active(rows, cols, cell_w, cell_h);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeConsumeFrameDirty(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_consume_frame_dirty(-1) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeConsumeOsc52Clipboard(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe { take_rust_string_nullable(env, session_mgr::mtermux_rs_mgr_consume_osc52()) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeStartTextSelection(
    _env: *mut JNIEnv,
    _clazz: JClass,
    scroll_offset: JInt,
    screen_col: JInt,
    screen_row: JInt,
) {
    session_mgr::mtermux_rs_mgr_start_selection(scroll_offset, screen_col, screen_row);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeOnSelectionTouchPx(
    _env: *mut JNIEnv,
    _clazz: JClass,
    action: JInt,
    scroll_offset: JInt,
    touch_x: JFloat,
    touch_y: JFloat,
    cell_w: JFloat,
    cell_h: JFloat,
    view_w: JFloat,
    view_h: JFloat,
    radius_px: JFloat,
) -> JInt {
    session_mgr::mtermux_rs_mgr_on_selection_touch(
        action,
        scroll_offset,
        touch_x,
        touch_y,
        cell_w,
        cell_h,
        view_w,
        view_h,
        radius_px,
    )
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSelectionGeometryPx(
    env: *mut JNIEnv,
    _clazz: JClass,
    scroll_offset: JInt,
    cell_w: JFloat,
    cell_h: JFloat,
    view_w: JFloat,
    view_h: JFloat,
    radius_px: JFloat,
    out_geom: JFloatArray,
) -> JBoolean {
    let mut geom = [0.0f32; 14];
    let ok = session_mgr::mtermux_rs_mgr_get_selection_geom(
        scroll_offset,
        cell_w,
        cell_h,
        view_w,
        view_h,
        radius_px,
        geom.as_mut_ptr(),
    );
    if ok && !out_geom.is_null() {
        unsafe {
            let get_len: extern "C" fn(*mut JNIEnv, JArray) -> JSize =
                env_fn(env, ENV_GET_ARRAY_LENGTH);
            if get_len(env, out_geom) >= 14 {
                let set_reg: extern "C" fn(*mut JNIEnv, JFloatArray, JSize, JSize, *const JFloat) =
                    env_fn(env, ENV_SET_FLOAT_ARRAY_REGION);
                set_reg(env, out_geom, 0, 14, geom.as_ptr());
            }
        }
    }
    if ok { JNI_TRUE } else { JNI_FALSE }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeStopTextSelection(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_stop_selection() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeIsSelectingText(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_is_selecting() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSelectAll(
    _env: *mut JNIEnv,
    _clazz: JClass,
    scroll_offset: JInt,
) {
    session_mgr::mtermux_rs_mgr_select_all(scroll_offset);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSelectedText(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe { take_rust_string(env, session_mgr::mtermux_rs_mgr_get_selected_text(), "") }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDispatchCustomKey(
    env: *mut JNIEnv,
    _clazz: JClass,
    key_label: JString,
) -> JInt {
    unsafe {
        let label = JUtfGuard::new(env, key_label);
        session_mgr::mtermux_rs_mgr_dispatch_custom_key(label.as_ptr())
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetModifierMask(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_modifier_mask()
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSendText(
    env: *mut JNIEnv,
    _clazz: JClass,
    text: JString,
    is_paste: JBoolean,
) {
    if text.is_null() {
        return;
    }
    unsafe {
        let payload = JUtfGuard::new(env, text);
        session_mgr::mtermux_rs_mgr_send_text(payload.as_ptr(), is_paste != JNI_FALSE);
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSendKeyEvent(
    _env: *mut JNIEnv,
    _clazz: JClass,
    key_code: JInt,
    unicode_char: JInt,
    meta_state: JInt,
) -> JInt {
    session_mgr::mtermux_rs_mgr_send_key_event(key_code, unicode_char, meta_state)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSendMouse(
    _env: *mut JNIEnv,
    _clazz: JClass,
    button: JInt,
    col: JInt,
    row: JInt,
    pressed: JBoolean,
) {
    session_mgr::mtermux_rs_mgr_send_mouse(button, col, row, pressed != JNI_FALSE);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetActiveScrollback(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_get_scrollback()
}

const DIRECT_BG_INTS: usize = 512 * 3;
const DIRECT_GL_INTS: usize = 1024 * 4;
const DIRECT_TOTAL_BYTES: i64 = ((DIRECT_BG_INTS + DIRECT_GL_INTS) * 4) as i64;

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeConsumeDirtyRowsMask(
    env: *mut JNIEnv,
    _clazz: JClass,
    rows: JInt,
    out_words: JLongArray,
) -> JInt {
    if env.is_null() || out_words.is_null() || rows <= 0 {
        return 0;
    }
    unsafe {
        let get_len: extern "C" fn(*mut JNIEnv, JArray) -> JSize =
            env_fn(env, ENV_GET_ARRAY_LENGTH);
        let len = (get_len(env, out_words).max(0) as usize).min(4);
        if len == 0 {
            return 0;
        }
        let mut words = [0i64; 4];
        let count = session_mgr::mtermux_rs_mgr_consume_dirty_rows_mask(
            rows,
            words.as_mut_ptr(),
            len,
        );
        let set_region: extern "C" fn(*mut JNIEnv, JLongArray, JSize, JSize, *const JLong) =
            env_fn(env, ENV_SET_LONG_ARRAY_REGION);
        set_region(env, out_words, 0, len as JSize, words.as_ptr());
        count
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativePackRowDirect(
    env: *mut JNIEnv,
    _clazz: JClass,
    session_index: JInt,
    scroll_offset: JInt,
    screen_row: JInt,
    direct_buf: JObject,
) -> JInt {
    if env.is_null() || direct_buf.is_null() {
        return 0;
    }
    unsafe {
        let get_addr: extern "C" fn(*mut JNIEnv, JObject) -> *mut c_void =
            env_fn(env, ENV_GET_DIRECT_BUFFER_ADDRESS);
        let get_cap: extern "C" fn(*mut JNIEnv, JObject) -> JLong =
            env_fn(env, ENV_GET_DIRECT_BUFFER_CAPACITY);
        let cap = get_cap(env, direct_buf);
        if cap < DIRECT_TOTAL_BYTES {
            return 0;
        }
        let base = get_addr(env, direct_buf) as *mut i32;
        if base.is_null() {
            return 0;
        }
        session_mgr::mtermux_rs_mgr_pack_row_render(
            session_index,
            scroll_offset,
            screen_row,
            base,
            DIRECT_BG_INTS,
            base.add(DIRECT_BG_INTS),
            DIRECT_GL_INTS,
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetDefaultCursorShape(
    _env: *mut JNIEnv,
    _clazz: JClass,
    shape: JInt,
) {
    session_mgr::mtermux_rs_mgr_set_default_cursor_shape(shape);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetPreDeleteCount(
    _env: *mut JNIEnv,
    _clazz: JClass,
    count: JInt,
) {
    session_mgr::mtermux_rs_mgr_set_pre_delete_count(count);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetInputLineBeforeCursor(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe {
        take_rust_string(
            env,
            session_mgr::mtermux_rs_mgr_get_input_line_before_cursor(),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativePingHostMs(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    timeout_ms: JInt,
) -> JInt {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        mtermux_rs_ping_host_ms(host.as_ptr(), port, timeout_ms)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeBuildSshCommand(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_local_fwds: JString,
    j_remote_fwds: JString,
    j_dynamic_port: JString,
    j_jump_host: JString,
    keep_alive_sec: JInt,
    tunnel_only_n: JBoolean,
    compression: JBoolean,
    forward_agent: JBoolean,
    ipv4_only: JBoolean,
    j_custom_flags: JString,
    j_startup_cmd: JString,
    with_ask_pass: JBoolean,
) -> JString {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let local_fwds = JUtfGuard::new(env, j_local_fwds);
        let remote_fwds = JUtfGuard::new(env, j_remote_fwds);
        let dynamic_port = JUtfGuard::new(env, j_dynamic_port);
        let jump_host = JUtfGuard::new(env, j_jump_host);
        let custom_flags = JUtfGuard::new(env, j_custom_flags);
        let startup_cmd = JUtfGuard::new(env, j_startup_cmd);
        take_rust_string(
            env,
            session_mgr::mtermux_rs_mgr_build_ssh_command_full(
                host.as_ptr(),
                port,
                user.as_ptr(),
                auth_type,
                secret.as_ptr(),
                local_fwds.as_ptr(),
                remote_fwds.as_ptr(),
                dynamic_port.as_ptr(),
                jump_host.as_ptr(),
                keep_alive_sec,
                tunnel_only_n != JNI_FALSE,
                compression != JNI_FALSE,
                forward_agent != JNI_FALSE,
                ipv4_only != JNI_FALSE,
                custom_flags.as_ptr(),
                startup_cmd.as_ptr(),
                with_ask_pass != JNI_FALSE,
            ),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeParseSshCommand(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_raw_cmd: JString,
) -> JString {
    unsafe {
        let raw = JUtfGuard::new(env, j_raw_cmd);
        take_rust_string(env, mtermux_rs_parse_ssh_command(raw.as_ptr()), "")
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeExecLocalRootCmd(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_shell_cmd: JString,
) -> JString {
    unsafe {
        let cmd = JUtfGuard::new(env, j_shell_cmd);
        take_rust_string(env, mtermux_rs_exec_root_shell(cmd.as_ptr(), 10_000), "ERR\n")
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeTranslateUi(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_lang: JString,
    j_ru: JString,
    j_en: JString,
) -> JString {
    unsafe {
        let lang = JUtfGuard::new(env, j_lang);
        let ru = JUtfGuard::new(env, j_ru);
        let en = JUtfGuard::new(env, j_en);
        let fb = en.as_str();
        take_rust_string(
            env,
            mtermux_rs_translate_ui(lang.as_ptr(), ru.as_ptr(), en.as_ptr()),
            &fb,
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeListLocalDir(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_dir_path: JString,
    show_hidden: JBoolean,
    j_search_query: JString,
) -> JString {
    unsafe {
        let dir_path = JUtfGuard::new(env, j_dir_path);
        let query = JUtfGuard::new(env, j_search_query);
        take_rust_string(
            env,
            session_mgr::mtermux_rs_mgr_list_local_dir_full(
                dir_path.as_ptr(),
                show_hidden != JNI_FALSE,
                query.as_ptr(),
            ),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeExecRemoteSftp(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_jump_host: JString,
    j_remote_sh_cmd: JString,
) -> JString {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let jump_host = JUtfGuard::new(env, j_jump_host);
        let remote_sh = JUtfGuard::new(env, j_remote_sh_cmd);
        let mut ok = false;
        let res = mtermux_rs_run_remote_sftp_command(
            host.as_ptr(),
            port,
            user.as_ptr(),
            auth_type,
            secret.as_ptr(),
            jump_host.as_ptr(),
            remote_sh.as_ptr(),
            &mut ok,
        );
        let prefix = if ok { "OK\n" } else { "ERR\n" };
        let out_str = if res.is_null() {
            prefix.to_string()
        } else {
            let body = CStr::from_ptr(res).to_string_lossy();
            let mut s = String::with_capacity(prefix.len() + body.len());
            s.push_str(prefix);
            s.push_str(&body);
            mtermux_rs_free_string(res);
            s
        };
        to_jstring_safe(env, &out_str)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeListRemoteSftpDir(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_jump_host: JString,
    j_remote_dir: JString,
    show_hidden: JBoolean,
    j_search_query: JString,
) -> JString {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let jump_host = JUtfGuard::new(env, j_jump_host);
        let remote_dir = JUtfGuard::new(env, j_remote_dir);
        let query = JUtfGuard::new(env, j_search_query);
        take_rust_string(
            env,
            mtermux_rs_list_remote_sftp_dir(
                host.as_ptr(),
                port,
                user.as_ptr(),
                auth_type,
                secret.as_ptr(),
                jump_host.as_ptr(),
                remote_dir.as_ptr(),
                show_hidden == JNI_TRUE,
                query.as_ptr(),
            ),
            "ERR\n",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetInstalledPackages(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe { take_rust_string(env, mtermux_rs_get_installed_packages(paths::get().prefix_cstr.as_ptr()), "") }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetCursorState(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_get_cursor_state(-1)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetModesMask(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JInt {
    session_mgr::mtermux_rs_mgr_get_modes_mask()
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetTranscriptText(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe { take_rust_string(env, session_mgr::mtermux_rs_mgr_get_transcript_text(), "") }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSearchTerminal(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_query: JString,
    max_matches: JInt,
) -> JString {
    unsafe {
        let q = JUtfGuard::new(env, j_query);
        take_rust_string(
            env,
            session_mgr::mtermux_rs_mgr_search_terminal(q.as_ptr(), max_matches),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetUrlAtCell(
    env: *mut JNIEnv,
    _clazz: JClass,
    scroll_offset: JInt,
    screen_row: JInt,
    col: JInt,
) -> JString {
    unsafe {
        take_rust_string(
            env,
            session_mgr::mtermux_rs_mgr_get_url_at_cell(scroll_offset, screen_row, col),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGenerateThemePalette(
    env: *mut JNIEnv,
    _clazz: JClass,
    seed_argb: JInt,
    style_index: JInt,
) -> JIntArray {
    let mut tokens = [0i32; 14];
    unsafe { mtermux_rs_generate_theme_palette(seed_argb as u32, style_index, tokens.as_mut_ptr()); }
    unsafe { new_int_array_from_slice(env, &tokens) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDiscoverCustomFonts(
    env: *mut JNIEnv,
    _clazz: JClass,
) -> JString {
    unsafe { take_rust_string(env, mtermux_rs_discover_custom_fonts(), "") }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetBackgroundMode(
    _env: *mut JNIEnv,
    _clazz: JClass,
    in_background: JBoolean,
) {
    mtermux_rs_power_set_background(in_background != JNI_FALSE);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetPowerSaveMode(
    _env: *mut JNIEnv,
    _clazz: JClass,
    power_save: JBoolean,
) {
    mtermux_rs_power_set_power_save(power_save != JNI_FALSE);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeShouldAutoReleaseWakeLock(
    _env: *mut JNIEnv,
    _clazz: JClass,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_should_auto_release_wakelock() {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetMaxScrollback(
    _env: *mut JNIEnv,
    _clazz: JClass,
    max_lines: JInt,
) {
    session_mgr::mtermux_rs_mgr_set_max_scrollback(max_lines);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeComputeM3LoadingPolygon(
    env: *mut JNIEnv,
    _clazz: JClass,
    phase: JFloat,
    pull_progress: JFloat,
    is_refreshing: JBoolean,
    radius_px: JFloat,
) -> JFloatArray {
    let mut coords = [0.0f32; 240];
    unsafe {
        mtermux_rs_compute_m3_loading_polygon(
            phase,
            pull_progress,
            is_refreshing != JNI_FALSE,
            radius_px,
            coords.as_mut_ptr(),
        );
    }
    unsafe { new_float_array_from_slice(env, &coords) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeStageKeyOrParseFileZillaXml(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_input: JString,
    is_filezilla_xml: JBoolean,
) -> JString {
    unsafe {
        let input = JUtfGuard::new(env, j_input);
        take_rust_string(
            env,
            mtermux_rs_stage_key_or_parse_filezilla(input.as_ptr(), is_filezilla_xml == JNI_TRUE),
            "",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeEvalAnimCurve(
    _env: *mut JNIEnv,
    _clazz: JClass,
    curve_type: JInt,
    raw_t: JFloat,
) -> JFloat {
    mtermux_rs_eval_anim_curve(curve_type, raw_t)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeComputeLiquidPillStep(
    env: *mut JNIEnv,
    _clazz: JClass,
    raw_t: JFloat,
    moving_right: JBoolean,
    start_left: JFloat,
    start_right: JFloat,
    end_left: JFloat,
    end_right: JFloat,
    live_outer_w: JFloat,
    live_tab_w: JFloat,
    min_pill_w: JFloat,
) -> JFloatArray {
    let mut xyz = [0.0f32, 0.0f32, 1.0f32];
    unsafe {
        mtermux_rs_compute_liquid_pill_step(
            raw_t,
            moving_right != JNI_FALSE,
            start_left,
            start_right,
            end_left,
            end_right,
            live_outer_w,
            live_tab_w,
            min_pill_w,
            xyz.as_mut_ptr(),
        );
    }
    unsafe { new_float_array_from_slice(env, &xyz) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeCalculateDirWeight(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_dir_path: JString,
) -> JLongArray {
    let mut total_bytes = 0i64;
    let mut file_count = 0i64;
    unsafe {
        let dir = JUtfGuard::new(env, j_dir_path);
        mtermux_rs_calculate_dir_weight(dir.as_ptr(), &mut total_bytes, &mut file_count);
        new_long_array_from_slice(env, &[total_bytes, file_count])
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeConvertChmodInfo(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_input: JString,
    is_dir: JBoolean,
    bit_mask_override: JInt,
) -> JString {
    unsafe {
        let input = JUtfGuard::new(env, j_input);
        take_rust_string(
            env,
            mtermux_rs_convert_chmod_info(input.as_ptr(), is_dir != JNI_FALSE, bit_mask_override),
            "000\t----------\t0",
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeResizeSessionAt(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
    rows: JInt,
    cols: JInt,
    cell_w: JInt,
    cell_h: JInt,
) {
    session_mgr::mtermux_rs_mgr_resize_session_at(index, rows, cols, cell_w, cell_h);
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeConsumeSessionFrameDirty(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
) -> JBoolean {
    if session_mgr::mtermux_rs_mgr_consume_frame_dirty(index) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSessionCursorState(
    _env: *mut JNIEnv,
    _clazz: JClass,
    index: JInt,
) -> JInt {
    session_mgr::mtermux_rs_mgr_get_cursor_state(index)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeTokenizeCodeSyntax(
    env: *mut JNIEnv,
    _clazz: JClass,
    code_str: JString,
    file_name_str: JString,
) -> JIntArray {
    unsafe {
        if code_str.is_null() {
            return new_int_array_from_slice(env, &[]);
        }
        let get_str_len: extern "C" fn(*mut JNIEnv, JString) -> JSize =
            env_fn(env, ENV_GET_STRING_LENGTH);
        let total_len = get_str_len(env, code_str);
        if total_len <= 0 {
            return new_int_array_from_slice(env, &[]);
        }
        let get_chars: extern "C" fn(*mut JNIEnv, JString, *mut JBoolean) -> *const JChar =
            env_fn(env, ENV_GET_STRING_CHARS);
        let rel_chars: extern "C" fn(*mut JNIEnv, JString, *const JChar) =
            env_fn(env, ENV_RELEASE_STRING_CHARS);
        let chars = get_chars(env, code_str, ptr::null_mut());
        if chars.is_null() {
            return new_int_array_from_slice(env, &[]);
        }
        let fname = JUtfGuard::new(env, file_name_str);
        let mut out_len = 0usize;
        let tokens = mtermux_rs_tokenize_code_syntax(
            chars,
            total_len as usize,
            fname.as_ptr(),
            &mut out_len,
        );
        rel_chars(env, code_str, chars);
        let slice = if !tokens.is_null() && out_len > 0 {
            std::slice::from_raw_parts(tokens, out_len)
        } else {
            &[]
        };
        let arr = new_int_array_from_slice(env, slice);
        mtermux_rs_free_i32_array(tokens, out_len);
        arr
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeParseSvgDocument(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_svg: JString,
    default_accent: JInt,
    target_max_px: JInt,
) -> JFloatArray {
    unsafe {
        let svg_text = JUtfGuard::new(env, j_svg);
        let cmds = svg::parse_svg_document(&svg_text.as_str(), default_accent, target_max_px);
        new_float_array_from_slice(env, &cmds)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeResolveShortcut(
    _env: *mut JNIEnv,
    _clazz: JClass,
    key_code: JInt,
    ctrl: JBoolean,
    alt: JBoolean,
    shift: JBoolean,
) -> JInt {
    vt_keys::resolve_shortcut(
        key_code,
        ctrl != JNI_FALSE,
        alt != JNI_FALSE,
        shift != JNI_FALSE,
    )
}


#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeParseExtraKeyToken(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_raw: JString,
) -> JString {
    unsafe {
        let raw = JUtfGuard::new(env, j_raw);
        let out = app_logic::parse_extra_key_token(&raw.as_str());
        to_jstring_safe(env, &out)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFormatByteSize(
    env: *mut JNIEnv,
    _clazz: JClass,
    bytes: JLong,
) -> JString {
    let out = app_logic::format_byte_size(bytes);
    unsafe { to_jstring_safe(env, &out) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeShellEscapeSingle(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_input: JString,
) -> JString {
    unsafe {
        let inp = JUtfGuard::new(env, j_input);
        let out = ssh::shell_escape_single(&inp.as_str());
        to_jstring_safe(env, &out)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeComputeImeDiff(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_sent: JString,
    j_current: JString,
    grid_len: JInt,
) -> JIntArray {
    unsafe {
        let get_str_len: extern "C" fn(*mut JNIEnv, JString) -> JSize =
            env_fn(env, ENV_GET_STRING_LENGTH);
        let get_chars: extern "C" fn(*mut JNIEnv, JString, *mut JBoolean) -> *const JChar =
            env_fn(env, ENV_GET_STRING_CHARS);
        let rel_chars: extern "C" fn(*mut JNIEnv, JString, *const JChar) =
            env_fn(env, ENV_RELEASE_STRING_CHARS);

        let sent_len = if j_sent.is_null() { 0 } else { get_str_len(env, j_sent).max(0) as usize };
        let cur_len = if j_current.is_null() { 0 } else { get_str_len(env, j_current).max(0) as usize };
        let sent_ptr = if sent_len > 0 { get_chars(env, j_sent, ptr::null_mut()) } else { ptr::null() };
        let cur_ptr = if cur_len > 0 { get_chars(env, j_current, ptr::null_mut()) } else { ptr::null() };

        let sent_slice = if !sent_ptr.is_null() { std::slice::from_raw_parts(sent_ptr, sent_len) } else { &[] };
        let cur_slice = if !cur_ptr.is_null() { std::slice::from_raw_parts(cur_ptr, cur_len) } else { &[] };
        let diff = app_logic::compute_ime_diff(sent_slice, cur_slice, grid_len);

        if !cur_ptr.is_null() { rel_chars(env, j_current, cur_ptr); }
        if !sent_ptr.is_null() { rel_chars(env, j_sent, sent_ptr); }
        new_int_array_from_slice(env, &diff)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetM3IconCommands(
    env: *mut JNIEnv,
    _clazz: JClass,
    icon_ordinal: JInt,
) -> JFloatArray {
    let cmds = icons::build_m3_icon_commands(icon_ordinal);
    unsafe { new_float_array_from_slice(env, &cmds) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeResolveLangCode(
    env: *mut JNIEnv,
    _clazz: JClass,
    app_lang_pref: JInt,
    j_sys_lang: JString,
) -> JString {
    unsafe {
        let sys = JUtfGuard::new(env, j_sys_lang);
        let code = app_logic::resolve_lang_code(app_lang_pref, &sys.as_str());
        to_jstring_safe(env, code)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeLanguagePickerLabels(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_active_lang: JString,
) -> JString {
    unsafe {
        let lang = JUtfGuard::new(env, j_active_lang);
        let labels = app_logic::language_picker_labels(&lang.as_str());
        to_jstring_safe(env, &labels)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFormatTimestamp(
    env: *mut JNIEnv,
    _clazz: JClass,
    epoch_ms: JLong,
) -> JString {
    let formatted = app_logic::format_timestamp_utc(epoch_ms);
    unsafe { to_jstring_safe(env, &formatted) }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeIsImageFileName(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_name: JString,
) -> JBoolean {
    unsafe {
        let name = JUtfGuard::new(env, j_name);
        if app_logic::is_image_file_name(&name.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDetectSyntaxLanguageBadge(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_name: JString,
) -> JString {
    unsafe {
        let name = JUtfGuard::new(env, j_name);
        let badge = app_logic::detect_syntax_language_badge(&name.as_str());
        to_jstring_safe(env, badge)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeListSshVaultKeys(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_dir: JString,
) -> JString {
    unsafe {
        let dir = JUtfGuard::new(env, j_dir);
        let list = app_logic::list_ssh_vault_keys(&dir.as_str());
        to_jstring_safe(env, &list)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDetectSshKeyAlgorithmBadge(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_priv_path: JString,
) -> JString {
    unsafe {
        let path = JUtfGuard::new(env, j_priv_path);
        let badge = app_logic::detect_ssh_key_algorithm_badge(&path.as_str());
        to_jstring_safe(env, badge)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeChmodPath(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    j_octal: JString,
) -> JBoolean {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        let octal = JUtfGuard::new(env, j_octal);
        if app_logic::chmod_path(&path.as_str(), &octal.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeIsValidAptPackageName(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_name: JString,
) -> JBoolean {
    unsafe {
        let name = JUtfGuard::new(env, j_name);
        if app_logic::is_valid_apt_package_name(&name.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSanitizeSafeFilename(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_raw: JString,
    j_fallback: JString,
) -> JString {
    unsafe {
        let raw = JUtfGuard::new(env, j_raw);
        let fallback = JUtfGuard::new(env, j_fallback);
        let cleaned = app_logic::sanitize_safe_filename(&raw.as_str(), &fallback.as_str());
        to_jstring_safe(env, &cleaned)
    }
}


unsafe fn vec_to_jbyte_array(env: *mut JNIEnv, data: &[u8]) -> JByteArray {
    unsafe {
        let len = data.len().min(i32::MAX as usize) as JSize;
        let new_arr: extern "C" fn(*mut JNIEnv, JSize) -> JByteArray = env_fn(env, ENV_NEW_BYTE_ARRAY);
        let arr = new_arr(env, len);
        if arr.is_null() {
            return ptr::null_mut();
        }
        if len > 0 {
            let set_reg: extern "C" fn(*mut JNIEnv, JByteArray, JSize, JSize, *const i8) =
                env_fn(env, ENV_SET_BYTE_ARRAY_REGION);
            set_reg(env, arr, 0, len, data.as_ptr() as *const i8);
        }
        arr
    }
}

unsafe fn jbyte_array_to_vec(env: *mut JNIEnv, arr: JByteArray) -> Vec<u8> {
    unsafe {
        if arr.is_null() {
            return Vec::new();
        }
        let get_len: extern "C" fn(*mut JNIEnv, JArray) -> JSize = env_fn(env, ENV_GET_ARRAY_LENGTH);
        let len = get_len(env, arr);
        if len <= 0 {
            return Vec::new();
        }
        let mut out = vec![0u8; len as usize];
        let get_reg: extern "C" fn(*mut JNIEnv, JByteArray, JSize, JSize, *mut i8) =
            env_fn(env, ENV_GET_BYTE_ARRAY_REGION);
        get_reg(env, arr, 0, len, out.as_mut_ptr() as *mut i8);
        out
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGenerateSshKey(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_vault_dir: JString,
    j_algo: JString,
    j_key_name: JString,
    j_comment: JString,
) -> JString {
    unsafe {
        let vault_dir = JUtfGuard::new(env, j_vault_dir);
        let algo = JUtfGuard::new(env, j_algo);
        let key_name = JUtfGuard::new(env, j_key_name);
        let comment = JUtfGuard::new(env, j_comment);
        let res = ssh_net::generate_ssh_key(&vault_dir.as_str(), &algo.as_str(), &key_name.as_str(), &comment.as_str());
        to_jstring_safe(env, &res)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeDeriveSshPublicKey(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_priv_path: JString,
) -> JBoolean {
    unsafe {
        let priv_path = JUtfGuard::new(env, j_priv_path);
        if ssh_net::derive_ssh_public_key(&priv_path.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSftpDownloadFile(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_jump: JString,
    j_remote_path: JString,
    j_local_dst: JString,
) -> JString {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let jump = JUtfGuard::new(env, j_jump);
        let remote = JUtfGuard::new(env, j_remote_path);
        let local = JUtfGuard::new(env, j_local_dst);
        let res = ssh_net::sftp_download_file(
            &host.as_str(), port, &user.as_str(), auth_type, &secret.as_str(),
            &jump.as_str(), &remote.as_str(), &local.as_str(),
        );
        to_jstring_safe(env, &res)
    }
}

#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSftpReadBytes(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_jump: JString,
    j_remote_path: JString,
    max_bytes: JInt,
) -> JByteArray {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let jump = JUtfGuard::new(env, j_jump);
        let remote = JUtfGuard::new(env, j_remote_path);
        let bytes = ssh_net::sftp_read_bytes(
            &host.as_str(), port, &user.as_str(), auth_type, &secret.as_str(),
            &jump.as_str(), &remote.as_str(), max_bytes,
        );
        vec_to_jbyte_array(env, &bytes)
    }
}

#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSftpWriteBytes(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_host: JString,
    port: JInt,
    j_user: JString,
    auth_type: JInt,
    j_secret: JString,
    j_jump: JString,
    j_remote_path: JString,
    j_data: JByteArray,
    j_octal_mode: JString,
) -> JBoolean {
    unsafe {
        let host = JUtfGuard::new(env, j_host);
        let user = JUtfGuard::new(env, j_user);
        let secret = JUtfGuard::new(env, j_secret);
        let jump = JUtfGuard::new(env, j_jump);
        let remote = JUtfGuard::new(env, j_remote_path);
        let data = jbyte_array_to_vec(env, j_data);
        let octal = JUtfGuard::new(env, j_octal_mode);
        if ssh_net::sftp_write_bytes(
            &host.as_str(), port, &user.as_str(), auth_type, &secret.as_str(),
            &jump.as_str(), &remote.as_str(), &data, &octal.as_str(),
        ) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}


#[unsafe(no_mangle)]
#[allow(clippy::too_many_arguments)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativePackFrameDirect(
    env: *mut JNIEnv,
    _clazz: JClass,
    session_idx: JInt,
    scroll_offset: JInt,
    start_row: JInt,
    end_row: JInt,
    dirty_mask_lo: JLong,
    dirty_mask_hi: JLong,
    force_all: JBoolean,
    direct_buf: JObject,
) -> JInt {
    unsafe {
        if direct_buf.is_null() {
            return 0;
        }
        let get_addr: extern "C" fn(*mut JNIEnv, JObject) -> *mut c_void =
            env_fn(env, ENV_GET_DIRECT_BUFFER_ADDRESS);
        let get_cap: extern "C" fn(*mut JNIEnv, JObject) -> JLong =
            env_fn(env, ENV_GET_DIRECT_BUFFER_CAPACITY);
        let ptr_raw = get_addr(env, direct_buf);
        let cap_bytes = get_cap(env, direct_buf);
        if ptr_raw.is_null() || cap_bytes < 64 {
            return 0;
        }
        let int_cap = (cap_bytes as usize) / 4;
        let out_ints = std::slice::from_raw_parts_mut(ptr_raw as *mut i32, int_cap);
        session_mgr::pack_frame_direct(
            session_idx,
            scroll_offset,
            start_row,
            end_row,
            dirty_mask_lo,
            dirty_mask_hi,
            force_all != JNI_FALSE,
            out_ints,
        )
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeRootReadBytes(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    max_bytes: JInt,
) -> JByteArray {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        let bytes = root_daemon::read_root_file_bytes(&path.as_str(), max_bytes);
        vec_to_jbyte_array(env, &bytes)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeRootWriteBytes(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    j_data: JByteArray,
    j_octal_mode: JString,
) -> JBoolean {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        let data = jbyte_array_to_vec(env, j_data);
        let octal = JUtfGuard::new(env, j_octal_mode);
        if root_daemon::write_root_file_bytes(&path.as_str(), &data, &octal.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSessionCwd(
    env: *mut JNIEnv,
    _clazz: JClass,
    session_idx: JInt,
) -> JString {
    unsafe {
        let cwd = session_mgr::get_session_cwd(session_idx);
        to_jstring_safe(env, &cwd)
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeGetSessionLastExitCode(
    _env: *mut JNIEnv,
    _clazz: JClass,
    session_idx: JInt,
) -> JInt {
    session_mgr::get_session_last_exit_code(session_idx)
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFindPromptRow(
    _env: *mut JNIEnv,
    _clazz: JClass,
    session_idx: JInt,
    from_logical_row: JInt,
    direction: JInt,
) -> JInt {
    session_mgr::find_prompt_row(session_idx, from_logical_row, direction)
}


#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeInitPaths(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_root_dir: JString,
) {
    unsafe {
        let root = JUtfGuard::new(env, j_root_dir);
        paths::init_app_paths(&root.as_str());
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeCompressPathsToZip(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_paths_nl: JString,
    j_out_zip: JString,
) -> JBoolean {
    unsafe {
        let paths_nl = JUtfGuard::new(env, j_paths_nl);
        let out_zip = JUtfGuard::new(env, j_out_zip);
        let paths_str = paths_nl.as_str();
        let list: Vec<&str> = paths_str.lines().filter(|s| !s.trim().is_empty()).collect();
        if zip_writer::compress_paths_to_zip(&list, &out_zip.as_str()) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}


#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFsDelete(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        if fs_ops::fs_delete(&path.as_str(), allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFsCopyMove(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_src: JString,
    j_dst: JString,
    is_move: JBoolean,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let src = JUtfGuard::new(env, j_src);
        let dst = JUtfGuard::new(env, j_dst);
        if fs_ops::fs_copy_move(&src.as_str(), &dst.as_str(), is_move != 0, allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFsRename(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_src: JString,
    j_dst: JString,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let src = JUtfGuard::new(env, j_src);
        let dst = JUtfGuard::new(env, j_dst);
        if fs_ops::fs_rename(&src.as_str(), &dst.as_str(), allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFsMkdirTouch(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    is_dir: JBoolean,
    j_octal_mode: JString,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        let mode = JUtfGuard::new(env, j_octal_mode);
        if fs_ops::fs_mkdir_touch(&path.as_str(), is_dir != 0, &mode.as_str(), allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeSetupStorageSymlinks(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_home_dir: JString,
    j_pairs_tsv: JString,
) -> JInt {
    unsafe {
        let home = JUtfGuard::new(env, j_home_dir);
        let pairs = JUtfGuard::new(env, j_pairs_tsv);
        fs_ops::setup_storage_symlinks(&home.as_str(), &pairs.as_str())
    }
}


#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeFsChmod(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_path: JString,
    j_octal_mode: JString,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let path = JUtfGuard::new(env, j_path);
        let mode = JUtfGuard::new(env, j_octal_mode);
        if fs_ops::fs_chmod(&path.as_str(), &mode.as_str(), allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[unsafe(no_mangle)]
pub extern "C" fn Java_com_mtermux_app_TermuxActivity_nativeExtractArchive(
    env: *mut JNIEnv,
    _clazz: JClass,
    j_archive_path: JString,
    j_dst_dir: JString,
    allow_root: JBoolean,
) -> JBoolean {
    unsafe {
        let archive = JUtfGuard::new(env, j_archive_path);
        let dst = JUtfGuard::new(env, j_dst_dir);
        if archive_extract::extract_archive(&archive.as_str(), &dst.as_str(), allow_root != 0) {
            JNI_TRUE
        } else {
            JNI_FALSE
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn jni_abi_invariants() {
        assert_eq!(JNI_VERSION_1_6, 0x0001_0006);
        assert_eq!(std::mem::size_of::<JValue>(), 8);
        assert_eq!(ENV_EXCEPTION_CLEAR, 17);
        assert_eq!(ENV_CALL_VOID_METHOD_A, 63);
        assert_eq!(ENV_NEW_STRING, 163);
        assert_eq!(ENV_NEW_BYTE_ARRAY, 176);
        assert_eq!(ENV_GET_BYTE_ARRAY_REGION, 200);
        assert_eq!(ENV_SET_BYTE_ARRAY_REGION, 208);
        assert_eq!(ENV_SET_INT_ARRAY_REGION, 211);
        assert_eq!(ENV_EXCEPTION_CHECK, 228);
        assert_eq!(ENV_GET_DIRECT_BUFFER_ADDRESS, 230);
        assert_eq!(ENV_GET_DIRECT_BUFFER_CAPACITY, 231);
    }
}
