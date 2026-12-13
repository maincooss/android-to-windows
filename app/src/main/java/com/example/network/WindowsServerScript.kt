package com.example.network

/**
 * 100% pure Rust Windows companion server (zero external crates required).
 * Uses direct Win32 FFI (user32.dll / kernel32.dll / advapi32.dll / powrprof.dll / ole32.dll)
 * for ultra-low-latency TCP (TCP_NODELAY) + UDP + LAN Discovery control,
 * plus native Windows SCM service support and Session 1 Winlogon desktop switching.
 */
object WindowsServerScript {
    const val MAIN_FILE_NAME = "src/main.rs"
    const val CARGO_FILE_NAME = "Cargo.toml"
    const val BUILD_BAT_NAME = "build.bat"

    val CARGO_TOML: String = """
[package]
name = "lanpad-server"
version = "1.0.0"
edition = "2021"

# 零第三方依赖：纯 Rust 标准库 + 原生 Win32 FFI
[dependencies]

[profile.release]
opt-level = 3
lto = true
codegen-units = 1
strip = true
panic = "abort"
""".trimIndent()

    val BUILD_BAT: String = """
@echo off
chcp 65001 >nul
echo [LanPad] 正在使用纯 Rust 编译 Windows 端...
cargo build --release
if %errorlevel% neq 0 (
    echo [错误] 编译失败，请确认已安装 Rust (https://rustup.rs) 与 MSVC Build Tools。
    pause
    exit /b 1
)
echo [完成] 已生成: target\release\lanpad-server.exe
echo [提示] 首次运行请放行 Windows 防火墙端口: TCP 45678 / UDP 45679 / UDP 45680
echo [服务] 如需锁屏远程控制与开机自启，请以管理员身份运行:
echo        sc create LanPadSvc binPath= "\"%cd%\target\release\lanpad-server.exe\" --service" start= auto obj= LocalSystem
pause
""".trimIndent()

    val MAIN_RS: String = """
#![cfg_attr(windows, windows_subsystem = "windows")]

// LanPad Windows Companion Server — 100% Pure Rust (Zero external crates)
// -----------------------------------------------------------------------
// 目录结构:
//   windows-server/
//   ├── Cargo.toml
//   └── src/main.rs
// 编译: cargo build --release
// 产物: target\release\lanpad-server.exe (极小单文件，无任何运行时依赖)
// 端口: TCP 45678 (TCP_NODELAY) / UDP 45679 (极速触控) / UDP 45680 (局域网发现)
// 模式:
//   1) 双击运行 / --console : 普通控制台模式（自动检测非服务启动）
//   2) Windows 服务 (LocalSystem) : 原生 SCM 服务控制分发 + Session 1 交互工作进程，
//      支持跨 winsta0\Default 与 winsta0\Winlogon (锁屏安全桌面) 动态切换。
// 注册服务示例 (管理员 CMD):
//   sc create LanPadSvc binPath= "\"D:\Program Files\lanpad-server.exe\" --service" start= auto obj= LocalSystem
//   sc start LanPadSvc
// 特性: 原生 Win32 Core Audio COM (ole32.dll) 毫秒级精确音量/静音控制

use std::io::{BufRead, BufReader, Write};
use std::net::{TcpListener, TcpStream, UdpSocket};
use std::sync::atomic::{AtomicBool, Ordering};
#[cfg(windows)]
use std::sync::atomic::AtomicI32;
use std::sync::{Arc, Mutex};
use std::thread;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

const TCP_PORT: u16 = 45678;
const UDP_PORT: u16 = 45679;
const DISCOVERY_PORT: u16 = 45680;

static SERVICE_LOG_ENABLED: AtomicBool = AtomicBool::new(false);

#[cfg(windows)]
static CACHED_BRIGHTNESS: AtomicI32 = AtomicI32::new(70);

fn service_log_path() -> std::path::PathBuf {
    #[cfg(windows)]
    {
        let sys_temp = std::path::PathBuf::from(r"C:\Windows\Temp");
        if sys_temp.is_dir() {
            return sys_temp.join("lanpad-service.log");
        }
    }
    std::env::temp_dir().join("lanpad-service.log")
}

fn enable_service_logging() {
    SERVICE_LOG_ENABLED.store(true, Ordering::Relaxed);
    let path = service_log_path();
    if let Ok(meta) = std::fs::metadata(&path) {
        if meta.len() > 262_144 {
            let _ = std::fs::write(&path, b"");
        }
    }
}

fn log_service(msg: &str) {
    if !SERVICE_LOG_ENABLED.load(Ordering::Relaxed) {
        return;
    }
    let path = service_log_path();
    if let Ok(mut file) = std::fs::OpenOptions::new()
        .create(true)
        .append(true)
        .open(path)
    {
        let secs = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_secs())
            .unwrap_or(0);
        let _ = writeln!(file, "[{secs}] {msg}");
    }
}

#[cfg(windows)]
mod win32 {
    use std::cell::Cell;
    use std::ffi::c_void;
    use std::mem::{size_of, zeroed};
    use std::os::windows::process::CommandExt;
    use std::process::Command;
    use std::ptr::{null, null_mut};
    use std::sync::atomic::{AtomicBool, AtomicU32, AtomicUsize, Ordering};

    pub const CREATE_NO_WINDOW: u32 = 0x0800_0000;
    const NORMAL_PRIORITY_CLASS: u32 = 0x0000_0020;

    const INPUT_KEYBOARD: u32 = 1;
    const KEYEVENTF_EXTENDEDKEY: u32 = 0x0001;
    const KEYEVENTF_KEYUP: u32 = 0x0002;
    const KEYEVENTF_UNICODE: u32 = 0x0004;

    const MOUSEEVENTF_MOVE: u32 = 0x0001;
    const MOUSEEVENTF_LEFTDOWN: u32 = 0x0002;
    const MOUSEEVENTF_LEFTUP: u32 = 0x0004;
    const MOUSEEVENTF_RIGHTDOWN: u32 = 0x0008;
    const MOUSEEVENTF_RIGHTUP: u32 = 0x0010;
    const MOUSEEVENTF_MIDDLEDOWN: u32 = 0x0020;
    const MOUSEEVENTF_MIDDLEUP: u32 = 0x0040;
    const MOUSEEVENTF_WHEEL: u32 = 0x0800;
    const MOUSEEVENTF_HWHEEL: u32 = 0x01000;

    const HWND_BROADCAST: isize = 0xFFFF;
    const WM_SYSCOMMAND: u32 = 0x0112;
    const SC_MONITORPOWER: usize = 0xF170;

    const COINIT_MULTITHREADED: u32 = 0x0;
    const CLSCTX_ALL: u32 = 0x17;
    const E_RENDER: u32 = 0;
    const E_MULTIMEDIA: u32 = 1;

    // Windows Service / SCM constants
    const SERVICE_WIN32_OWN_PROCESS: u32 = 0x0000_0010;
    const SERVICE_STOPPED: u32 = 1;
    const SERVICE_STOP_PENDING: u32 = 3;
    const SERVICE_RUNNING: u32 = 4;
    const SERVICE_ACCEPT_STOP: u32 = 0x0000_0001;
    const SERVICE_ACCEPT_SHUTDOWN: u32 = 0x0000_0004;
    const SERVICE_CONTROL_STOP: u32 = 1;
    const SERVICE_CONTROL_INTERROGATE: u32 = 4;
    const SERVICE_CONTROL_SHUTDOWN: u32 = 5;
    const ERROR_FAILED_SERVICE_CONTROLLER_CONNECT: u32 = 1063;

    // Token / Session / Process constants
    const TOKEN_ASSIGN_PRIMARY: u32 = 0x0001;
    const TOKEN_DUPLICATE: u32 = 0x0002;
    const TOKEN_QUERY: u32 = 0x0008;
    const TOKEN_ADJUST_DEFAULT: u32 = 0x0080;
    const TOKEN_ADJUST_SESSIONID: u32 = 0x0100;
    const MAXIMUM_ALLOWED: u32 = 0x0200_0000;
    const SECURITY_IMPERSONATION: u32 = 2;
    const TOKEN_PRIMARY: u32 = 1;
    const TOKEN_SESSION_ID_CLASS: u32 = 12;

    const WAIT_OBJECT_0: u32 = 0;
    const WAIT_TIMEOUT: u32 = 258;
    const INVALID_SESSION_ID: u32 = 0xFFFF_FFFF;
    const UOI_NAME: i32 = 2;

    static IS_WORKER_MODE: AtomicBool = AtomicBool::new(false);
    static SVC_STATUS_HANDLE: AtomicUsize = AtomicUsize::new(0);
    static STOP_EVENT: AtomicUsize = AtomicUsize::new(0);
    static CURRENT_SVC_STATE: AtomicU32 = AtomicU32::new(SERVICE_STOPPED);

    thread_local! {
        static OWNED_DESKTOP: Cell<*mut c_void> = Cell::new(null_mut());
    }

    #[repr(C)]
    #[derive(Copy, Clone)]
    struct Guid {
        data1: u32,
        data2: u16,
        data3: u16,
        data4: [u8; 8],
    }

    const CLSID_MM_DEVICE_ENUMERATOR: Guid = Guid {
        data1: 0xBCDE0395,
        data2: 0xE52F,
        data3: 0x467C,
        data4: [0x8E, 0x3D, 0xC4, 0x57, 0x92, 0x91, 0x69, 0x2E],
    };
    const IID_IMM_DEVICE_ENUMERATOR: Guid = Guid {
        data1: 0xA95664D2,
        data2: 0x9614,
        data3: 0x4F35,
        data4: [0xA7, 0x46, 0xDE, 0x8D, 0xB6, 0x36, 0x17, 0xE6],
    };
    const IID_I_AUDIO_ENDPOINT_VOLUME: Guid = Guid {
        data1: 0x5CDF2C82,
        data2: 0x841E,
        data3: 0x4546,
        data4: [0x97, 0x22, 0x0C, 0xF7, 0x40, 0x78, 0x22, 0x9A],
    };

    // 精确匹配 64 位 Windows Win32 INPUT 结构体大小 (40 字节)
    #[repr(C)]
    #[derive(Copy, Clone)]
    struct MouseInput {
        dx: i32,
        dy: i32,
        mouse_data: u32,
        dw_flags: u32,
        time: u32,
        dw_extra_info: usize,
    }

    #[repr(C)]
    #[derive(Copy, Clone)]
    struct KeybdInput {
        w_vk: u16,
        w_scan: u16,
        dw_flags: u32,
        time: u32,
        dw_extra_info: usize,
    }

    #[repr(C)]
    #[derive(Copy, Clone)]
    struct HardwareInput {
        u_msg: u32,
        w_param_l: u16,
        w_param_h: u16,
    }

    #[repr(C)]
    union InputUnion {
        mi: MouseInput,
        ki: KeybdInput,
        hi: HardwareInput,
    }

    #[repr(C)]
    struct Input {
        input_type: u32,
        u: InputUnion,
    }

    #[repr(C)]
    struct ServiceStatus {
        dw_service_type: u32,
        dw_current_state: u32,
        dw_controls_accepted: u32,
        dw_win32_exit_code: u32,
        dw_service_specific_exit_code: u32,
        dw_check_point: u32,
        dw_wait_hint: u32,
    }

    #[repr(C)]
    struct ServiceTableEntryW {
        lp_service_name: *mut u16,
        lp_service_proc: Option<extern "system" fn(u32, *mut *mut u16)>,
    }

    #[repr(C)]
    struct StartupInfoW {
        cb: u32,
        lp_reserved: *mut u16,
        lp_desktop: *mut u16,
        lp_title: *mut u16,
        dw_x: u32,
        dw_y: u32,
        dw_x_size: u32,
        dw_y_size: u32,
        dw_x_count_chars: u32,
        dw_y_count_chars: u32,
        dw_fill_attribute: u32,
        dw_flags: u32,
        w_show_window: u16,
        cb_reserved2: u16,
        lp_reserved2: *mut u8,
        h_std_input: *mut c_void,
        h_std_output: *mut c_void,
        h_std_error: *mut c_void,
    }

    #[repr(C)]
    struct ProcessInformation {
        h_process: *mut c_void,
        h_thread: *mut c_void,
        dw_process_id: u32,
        dw_thread_id: u32,
    }

    #[link(name = "user32")]
    extern "system" {
        fn mouse_event(dw_flags: u32, dx: i32, dy: i32, dw_data: u32, dw_extra_info: usize);
        fn keybd_event(b_vk: u8, b_scan: u8, dw_flags: u32, dw_extra_info: usize);
        fn SendInput(c_inputs: u32, p_inputs: *const Input, cb_size: i32) -> u32;
        fn LockWorkStation() -> i32;
        fn SendMessageW(hwnd: isize, msg: u32, wparam: usize, lparam: isize) -> isize;
        fn OpenInputDesktop(dw_flags: u32, f_inherit: i32, dw_desired_access: u32) -> *mut c_void;
        fn CloseDesktop(h_desktop: *mut c_void) -> i32;
        fn SetThreadDesktop(h_desktop: *mut c_void) -> i32;
        fn GetThreadDesktop(dw_thread_id: u32) -> *mut c_void;
        fn GetUserObjectInformationW(
            h_obj: *mut c_void,
            n_index: i32,
            pv_info: *mut c_void,
            n_length: u32,
            lpn_length_needed: *mut u32,
        ) -> i32;
        fn VkKeyScanW(ch: u16) -> i16;
        fn MapVirtualKeyW(u_code: u32, u_map_type: u32) -> u32;
    }

    #[link(name = "kernel32")]
    extern "system" {
        fn GetCurrentProcess() -> *mut c_void;
        fn GetCurrentProcessId() -> u32;
        fn GetCurrentThreadId() -> u32;
        fn ProcessIdToSessionId(dw_process_id: u32, p_session_id: *mut u32) -> i32;
        fn CloseHandle(h_object: *mut c_void) -> i32;
        fn GetLastError() -> u32;
        fn CreateEventW(
            lp_event_attributes: *mut c_void,
            b_manual_reset: i32,
            b_initial_state: i32,
            lp_name: *const u16,
        ) -> *mut c_void;
        fn SetEvent(h_event: *mut c_void) -> i32;
        fn WaitForSingleObject(h_handle: *mut c_void, dw_milliseconds: u32) -> u32;
        fn TerminateProcess(h_process: *mut c_void, u_exit_code: u32) -> i32;
        fn WTSGetActiveConsoleSessionId() -> u32;
    }

    #[link(name = "advapi32")]
    extern "system" {
        fn StartServiceCtrlDispatcherW(lp_service_start_table: *const ServiceTableEntryW) -> i32;
        fn RegisterServiceCtrlHandlerW(
            lp_service_name: *const u16,
            lp_handler_proc: Option<extern "system" fn(u32)>,
        ) -> *mut c_void;
        fn SetServiceStatus(
            h_service_status: *mut c_void,
            lp_service_status: *const ServiceStatus,
        ) -> i32;
        fn OpenProcessToken(
            process_handle: *mut c_void,
            desired_access: u32,
            token_handle: *mut *mut c_void,
        ) -> i32;
        fn DuplicateTokenEx(
            h_existing_token: *mut c_void,
            dw_desired_access: u32,
            lp_token_attributes: *mut c_void,
            impersonation_level: u32,
            token_type: u32,
            ph_new_token: *mut *mut c_void,
        ) -> i32;
        fn SetTokenInformation(
            token_handle: *mut c_void,
            token_information_class: u32,
            token_information: *const c_void,
            token_information_length: u32,
        ) -> i32;
        fn CreateProcessAsUserW(
            h_token: *mut c_void,
            lp_application_name: *const u16,
            lp_command_line: *mut u16,
            lp_process_attributes: *mut c_void,
            lp_thread_attributes: *mut c_void,
            b_inherit_handles: i32,
            dw_creation_flags: u32,
            lp_environment: *mut c_void,
            lp_current_directory: *const u16,
            lp_startup_info: *const StartupInfoW,
            lp_process_information: *mut ProcessInformation,
        ) -> i32;
    }

    #[link(name = "powrprof")]
    extern "system" {
        fn SetSuspendState(hibernate: u8, force_critical: u8, disable_wake_event: u8) -> u8;
    }

    #[link(name = "ole32")]
    extern "system" {
        fn CoInitializeEx(pv_reserved: *mut c_void, dw_co_init: u32) -> i32;
        fn CoCreateInstance(
            rclsid: *const Guid,
            p_unk_outer: *mut c_void,
            dw_cls_context: u32,
            riid: *const Guid,
            ppv: *mut *mut c_void,
        ) -> i32;
    }

    fn to_wide(s: &str) -> Vec<u16> {
        s.encode_utf16().chain(std::iter::once(0)).collect()
    }

    pub fn enable_worker_mode() {
        IS_WORKER_MODE.store(true, Ordering::Relaxed);
        crate::enable_service_logging();
    }

    pub fn current_pid() -> u32 {
        unsafe { GetCurrentProcessId() }
    }

    pub fn current_session_id() -> u32 {
        let mut sid: u32 = 0;
        let ok = unsafe { ProcessIdToSessionId(GetCurrentProcessId(), &mut sid) };
        if ok != 0 {
            sid
        } else {
            INVALID_SESSION_ID
        }
    }

    fn desktop_name(hdesk: *mut c_void) -> Option<Vec<u16>> {
        if hdesk.is_null() {
            return None;
        }
        let mut buf = [0u16; 128];
        let mut needed: u32 = 0;
        let ok = unsafe {
            GetUserObjectInformationW(
                hdesk,
                UOI_NAME,
                buf.as_mut_ptr() as *mut c_void,
                (buf.len() * 2) as u32,
                &mut needed,
            )
        };
        if ok == 0 {
            return None;
        }
        let len = buf.iter().position(|&c| c == 0).unwrap_or(buf.len());
        Some(buf[..len].to_vec())
    }

    // 在 Session 1 的 LocalSystem worker 进程内，自动将当前线程切换到实时活动桌面
    // (winsta0\Default <-> winsta0\Winlogon 锁屏桌面 <-> UAC 安全桌面)
    fn sync_thread_to_input_desktop() {
        if !IS_WORKER_MODE.load(Ordering::Relaxed) {
            return;
        }
        unsafe {
            let input_desk = OpenInputDesktop(0, 0, MAXIMUM_ALLOWED);
            if input_desk.is_null() {
                return;
            }
            let cur_desk = GetThreadDesktop(GetCurrentThreadId());
            let input_name = desktop_name(input_desk);
            let cur_name = desktop_name(cur_desk);
            if input_name.is_some() && input_name == cur_name {
                CloseDesktop(input_desk);
                return;
            }
            if SetThreadDesktop(input_desk) != 0 {
                let prev = OWNED_DESKTOP.with(|c| c.replace(input_desk));
                if !prev.is_null() && prev != input_desk {
                    CloseDesktop(prev);
                }
            } else {
                CloseDesktop(input_desk);
            }
        }
    }

    // ---- Native Windows Service (SCM) + Session 1 Worker Supervisor ----
    unsafe fn report_service_status(state: u32, controls: u32, wait_hint: u32) {
        CURRENT_SVC_STATE.store(state, Ordering::Relaxed);
        let handle = SVC_STATUS_HANDLE.load(Ordering::Relaxed) as *mut c_void;
        if handle.is_null() {
            return;
        }
        let status = ServiceStatus {
            dw_service_type: SERVICE_WIN32_OWN_PROCESS,
            dw_current_state: state,
            dw_controls_accepted: controls,
            dw_win32_exit_code: 0,
            dw_service_specific_exit_code: 0,
            dw_check_point: 0,
            dw_wait_hint: wait_hint,
        };
        SetServiceStatus(handle, &status);
    }

    extern "system" fn service_ctrl_handler(ctrl: u32) {
        unsafe {
            match ctrl {
                SERVICE_CONTROL_STOP | SERVICE_CONTROL_SHUTDOWN => {
                    report_service_status(SERVICE_STOP_PENDING, 0, 5000);
                    let ev = STOP_EVENT.load(Ordering::Relaxed) as *mut c_void;
                    if !ev.is_null() {
                        SetEvent(ev);
                    }
                }
                SERVICE_CONTROL_INTERROGATE => {
                    let st = CURRENT_SVC_STATE.load(Ordering::Relaxed);
                    let acc = if st == SERVICE_RUNNING {
                        SERVICE_ACCEPT_STOP | SERVICE_ACCEPT_SHUTDOWN
                    } else {
                        0
                    };
                    report_service_status(st, acc, 0);
                }
                _ => {}
            }
        }
    }

    unsafe fn spawn_session_worker(session_id: u32) -> *mut c_void {
        let exe_path = match std::env::current_exe() {
            Ok(p) => p.to_string_lossy().into_owned(),
            Err(_) => return null_mut(),
        };
        let mut sys_token: *mut c_void = null_mut();
        let desired_access = TOKEN_QUERY
            | TOKEN_DUPLICATE
            | TOKEN_ASSIGN_PRIMARY
            | TOKEN_ADJUST_DEFAULT
            | TOKEN_ADJUST_SESSIONID;
        if OpenProcessToken(GetCurrentProcess(), desired_access, &mut sys_token) == 0
            || sys_token.is_null()
        {
            return null_mut();
        }
        let mut primary_token: *mut c_void = null_mut();
        let dup_ok = DuplicateTokenEx(
            sys_token,
            MAXIMUM_ALLOWED,
            null_mut(),
            SECURITY_IMPERSONATION,
            TOKEN_PRIMARY,
            &mut primary_token,
        );
        CloseHandle(sys_token);
        if dup_ok == 0 || primary_token.is_null() {
            return null_mut();
        }
        let sid = session_id;
        let set_ok = SetTokenInformation(
            primary_token,
            TOKEN_SESSION_ID_CLASS,
            &sid as *const u32 as *const c_void,
            size_of::<u32>() as u32,
        );
        if set_ok == 0 {
            CloseHandle(primary_token);
            return null_mut();
        }

        let exe_wide = to_wide(&exe_path);
        let cmd_str = format!("\"{exe_path}\" --worker");
        let cur_dir_wide = std::path::Path::new(&exe_path)
            .parent()
            .map(|p| to_wide(&p.to_string_lossy()));
        let cur_dir_ptr = cur_dir_wide
            .as_ref()
            .map(|v| v.as_ptr())
            .unwrap_or(null());
        let desktops = ["winsta0\\Default", "winsta0\\Winlogon"];
        let mut spawned: *mut c_void = null_mut();

        for desk in &desktops {
            let mut cmd_wide = to_wide(&cmd_str);
            let mut desk_wide = to_wide(desk);
            let mut si: StartupInfoW = zeroed();
            si.cb = size_of::<StartupInfoW>() as u32;
            si.lp_desktop = desk_wide.as_mut_ptr();
            let mut pi: ProcessInformation = zeroed();
            let ok = CreateProcessAsUserW(
                primary_token,
                exe_wide.as_ptr(),
                cmd_wide.as_mut_ptr(),
                null_mut(),
                null_mut(),
                0,
                CREATE_NO_WINDOW | NORMAL_PRIORITY_CLASS,
                null_mut(),
                cur_dir_ptr,
                &si,
                &mut pi,
            );
            if ok != 0 && !pi.h_process.is_null() {
                if !pi.h_thread.is_null() {
                    CloseHandle(pi.h_thread);
                }
                crate::log_service(&format!(
                    "worker spawned pid={} session={session_id} desktop={desk}",
                    pi.dw_process_id
                ));
                spawned = pi.h_process;
                break;
            } else {
                let err = GetLastError();
                crate::log_service(&format!(
                    "CreateProcessAsUserW failed session={session_id} desktop={desk} err={err}"
                ));
            }
        }

        CloseHandle(primary_token);
        spawned
    }

    extern "system" fn service_main(_argc: u32, _argv: *mut *mut u16) {
        unsafe {
            crate::enable_service_logging();
            crate::log_service(&format!(
                "service_main started pid={} session={}",
                current_pid(),
                current_session_id()
            ));
            let svc_name = to_wide("LanPadSvc");
            let status_handle =
                RegisterServiceCtrlHandlerW(svc_name.as_ptr(), Some(service_ctrl_handler));
            if status_handle.is_null() {
                return;
            }
            SVC_STATUS_HANDLE.store(status_handle as usize, Ordering::Relaxed);

            let stop_event = CreateEventW(null_mut(), 1, 0, null());
            if stop_event.is_null() {
                report_service_status(SERVICE_STOPPED, 0, 0);
                return;
            }
            STOP_EVENT.store(stop_event as usize, Ordering::Relaxed);

            // 立即向 SCM 上报 RUNNING，彻底避免错误 1053
            report_service_status(
                SERVICE_RUNNING,
                SERVICE_ACCEPT_STOP | SERVICE_ACCEPT_SHUTDOWN,
                0,
            );

            let mut worker_handle: *mut c_void = null_mut();
            let mut worker_session: u32 = INVALID_SESSION_ID;

            loop {
                let active_session = WTSGetActiveConsoleSessionId();
                if active_session != INVALID_SESSION_ID {
                    if !worker_handle.is_null() {
                        let alive = WaitForSingleObject(worker_handle, 0) == WAIT_TIMEOUT;
                        if !alive || active_session != worker_session {
                            crate::log_service(&format!(
                                "worker recycle alive={alive} old_session={worker_session} active_session={active_session}"
                            ));
                            if alive {
                                TerminateProcess(worker_handle, 0);
                                WaitForSingleObject(worker_handle, 1500);
                            }
                            CloseHandle(worker_handle);
                            worker_handle = null_mut();
                            worker_session = INVALID_SESSION_ID;
                        }
                    }
                    if worker_handle.is_null() {
                        let h = spawn_session_worker(active_session);
                        if !h.is_null() {
                            worker_handle = h;
                            worker_session = active_session;
                        }
                    }
                }

                if WaitForSingleObject(stop_event, 1000) == WAIT_OBJECT_0 {
                    break;
                }
            }

            report_service_status(SERVICE_STOP_PENDING, 0, 3000);
            crate::log_service("service stopping");
            if !worker_handle.is_null() {
                TerminateProcess(worker_handle, 0);
                WaitForSingleObject(worker_handle, 2000);
                CloseHandle(worker_handle);
            }
            CloseHandle(stop_event);
            STOP_EVENT.store(0, Ordering::Relaxed);
            report_service_status(SERVICE_STOPPED, 0, 0);
        }
    }

    pub fn try_run_as_service() -> Result<bool, u32> {
        let mut svc_name = to_wide("LanPadSvc");
        let table = [
            ServiceTableEntryW {
                lp_service_name: svc_name.as_mut_ptr(),
                lp_service_proc: Some(service_main),
            },
            ServiceTableEntryW {
                lp_service_name: null_mut(),
                lp_service_proc: None,
            },
        ];
        let ok = unsafe { StartServiceCtrlDispatcherW(table.as_ptr()) };
        if ok != 0 {
            return Ok(true);
        }
        let err = unsafe { GetLastError() };
        if err == ERROR_FAILED_SERVICE_CONTROLLER_CONNECT {
            Ok(false)
        } else {
            Err(err)
        }
    }

    // ---- Pure Rust Win32 Core Audio COM Helper (zero crates, zero PowerShell) ----
    unsafe fn com_release(obj: *mut c_void) {
        if obj.is_null() {
            return;
        }
        let vtable = *(obj as *const *const usize);
        let release: extern "system" fn(*mut c_void) -> u32 =
            std::mem::transmute(*vtable.add(2));
        release(obj);
    }

    unsafe fn with_audio_endpoint<F: FnOnce(*mut c_void) -> bool>(f: F) -> bool {
        let hr_init = CoInitializeEx(null_mut(), COINIT_MULTITHREADED);
        // S_OK (0), S_FALSE (1), RPC_E_CHANGED_MODE (0x80010106) 均可继续使用 COM
        if hr_init < 0 && hr_init != (0x8001_0106u32 as i32) {
            return false;
        }

        let mut enumerator: *mut c_void = null_mut();
        if CoCreateInstance(
            &CLSID_MM_DEVICE_ENUMERATOR,
            null_mut(),
            CLSCTX_ALL,
            &IID_IMM_DEVICE_ENUMERATOR,
            &mut enumerator,
        ) < 0
            || enumerator.is_null()
        {
            return false;
        }

        let enum_vtbl = *(enumerator as *const *const usize);
        let get_default: extern "system" fn(*mut c_void, u32, u32, *mut *mut c_void) -> i32 =
            std::mem::transmute(*enum_vtbl.add(4));
        let mut device: *mut c_void = null_mut();
        let hr_dev = get_default(enumerator, E_RENDER, E_MULTIMEDIA, &mut device);
        if hr_dev < 0 || device.is_null() {
            com_release(enumerator);
            return false;
        }

        let dev_vtbl = *(device as *const *const usize);
        let activate: extern "system" fn(
            *mut c_void,
            *const Guid,
            u32,
            *mut c_void,
            *mut *mut c_void,
        ) -> i32 = std::mem::transmute(*dev_vtbl.add(3));
        let mut endpoint: *mut c_void = null_mut();
        let hr_ep = activate(
            device,
            &IID_I_AUDIO_ENDPOINT_VOLUME,
            CLSCTX_ALL,
            null_mut(),
            &mut endpoint,
        );

        let ok = if hr_ep >= 0 && !endpoint.is_null() {
            let res = f(endpoint);
            com_release(endpoint);
            res
        } else {
            false
        };

        com_release(device);
        com_release(enumerator);
        ok
    }

    pub fn set_volume_percent(pct: i32) {
        let level = (pct.clamp(0, 100) as f32) / 100.0;
        let ok = unsafe {
            with_audio_endpoint(|ep| {
                let vtbl = *(ep as *const *const usize);
                let set_scalar: extern "system" fn(*mut c_void, f32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(7));
                let set_mute: extern "system" fn(*mut c_void, i32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(14));
                if level > 0.0 {
                    let _ = set_mute(ep, 0, null());
                }
                set_scalar(ep, level, null()) >= 0
            })
        };
        if !ok {
            eprintln!("[WARN] CoreAudio SetMasterVolumeLevelScalar failed");
        }
    }

    pub fn adjust_volume(delta_pct: i32) {
        let ok = unsafe {
            with_audio_endpoint(|ep| {
                let vtbl = *(ep as *const *const usize);
                let get_scalar: extern "system" fn(*mut c_void, *mut f32) -> i32 =
                    std::mem::transmute(*vtbl.add(9));
                let set_scalar: extern "system" fn(*mut c_void, f32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(7));
                let set_mute: extern "system" fn(*mut c_void, i32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(14));
                let mut current: f32 = 0.0;
                if get_scalar(ep, &mut current) < 0 {
                    return false;
                }
                let next = (current + (delta_pct as f32) / 100.0).clamp(0.0, 1.0);
                if delta_pct > 0 {
                    let _ = set_mute(ep, 0, null());
                }
                set_scalar(ep, next, null()) >= 0
            })
        };
        if !ok {
            tap_vk(if delta_pct >= 0 { 0xAF } else { 0xAE });
        }
    }

    pub fn toggle_mute() {
        let ok = unsafe {
            with_audio_endpoint(|ep| {
                let vtbl = *(ep as *const *const usize);
                let get_mute: extern "system" fn(*mut c_void, *mut i32) -> i32 =
                    std::mem::transmute(*vtbl.add(15));
                let set_mute: extern "system" fn(*mut c_void, i32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(14));
                let mut muted: i32 = 0;
                if get_mute(ep, &mut muted) < 0 {
                    return false;
                }
                let next = if muted == 0 { 1 } else { 0 };
                set_mute(ep, next, null()) >= 0
            })
        };
        if !ok {
            tap_vk(0xAD);
        }
    }

    pub fn set_mute(mute: bool) {
        let ok = unsafe {
            with_audio_endpoint(|ep| {
                let vtbl = *(ep as *const *const usize);
                let set_mute: extern "system" fn(*mut c_void, i32, *const Guid) -> i32 =
                    std::mem::transmute(*vtbl.add(14));
                set_mute(ep, if mute { 1 } else { 0 }, null()) >= 0
            })
        };
        if !ok {
            tap_vk(0xAD);
        }
    }

    #[inline]
    pub fn mouse_move(dx: i32, dy: i32) {
        sync_thread_to_input_desktop();
        unsafe { mouse_event(MOUSEEVENTF_MOVE, dx, dy, 0, 0) };
    }

    #[inline]
    pub fn scroll(sx: i32, sy: i32) {
        sync_thread_to_input_desktop();
        unsafe {
            if sy != 0 {
                mouse_event(MOUSEEVENTF_WHEEL, 0, 0, sy as u32, 0);
            }
            if sx != 0 {
                mouse_event(MOUSEEVENTF_HWHEEL, 0, 0, sx as u32, 0);
            }
        }
    }

    #[inline]
    pub fn zoom(delta: i32) {
        sync_thread_to_input_desktop();
        unsafe {
            keybd_event(0x11, 0, 0, 0); // VK_CONTROL down
            mouse_event(MOUSEEVENTF_WHEEL, 0, 0, delta as u32, 0);
            keybd_event(0x11, 0, KEYEVENTF_KEYUP, 0); // VK_CONTROL up
        }
    }

    #[inline]
    pub fn click(btn: &str) {
        sync_thread_to_input_desktop();
        unsafe {
            match btn {
                "L" => mouse_event(MOUSEEVENTF_LEFTDOWN | MOUSEEVENTF_LEFTUP, 0, 0, 0, 0),
                "DL" => {
                    mouse_event(MOUSEEVENTF_LEFTDOWN | MOUSEEVENTF_LEFTUP, 0, 0, 0, 0);
                    std::thread::sleep(std::time::Duration::from_millis(30));
                    mouse_event(MOUSEEVENTF_LEFTDOWN | MOUSEEVENTF_LEFTUP, 0, 0, 0, 0);
                }
                "R" => mouse_event(MOUSEEVENTF_RIGHTDOWN | MOUSEEVENTF_RIGHTUP, 0, 0, 0, 0),
                "DR" => {
                    mouse_event(MOUSEEVENTF_RIGHTDOWN | MOUSEEVENTF_RIGHTUP, 0, 0, 0, 0);
                    std::thread::sleep(std::time::Duration::from_millis(30));
                    mouse_event(MOUSEEVENTF_RIGHTDOWN | MOUSEEVENTF_RIGHTUP, 0, 0, 0, 0);
                }
                "M" => mouse_event(MOUSEEVENTF_MIDDLEDOWN | MOUSEEVENTF_MIDDLEUP, 0, 0, 0, 0),
                _ => {}
            }
        }
    }

    #[inline]
    pub fn button_state(btn: &str, down: bool) {
        sync_thread_to_input_desktop();
        let flag = match (btn, down) {
            ("L", true) => MOUSEEVENTF_LEFTDOWN,
            ("L", false) => MOUSEEVENTF_LEFTUP,
            ("R", true) => MOUSEEVENTF_RIGHTDOWN,
            ("R", false) => MOUSEEVENTF_RIGHTUP,
            ("M", true) => MOUSEEVENTF_MIDDLEDOWN,
            ("M", false) => MOUSEEVENTF_MIDDLEUP,
            _ => return,
        };
        unsafe { mouse_event(flag, 0, 0, 0, 0) };
    }

    #[inline]
    fn is_extended_vk(vk: u8) -> bool {
        matches!(
            vk,
            0x21..=0x28 | 0x2D | 0x2E | 0x5B | 0x5C | 0xAD..=0xB3
        )
    }

    #[inline]
    pub fn tap_vk(vk: u8) {
        sync_thread_to_input_desktop();
        let ext = if is_extended_vk(vk) {
            KEYEVENTF_EXTENDEDKEY
        } else {
            0
        };
        unsafe {
            keybd_event(vk, 0, ext, 0);
            keybd_event(vk, 0, ext | KEYEVENTF_KEYUP, 0);
        }
    }

    pub fn send_hotkey(combo: &str) {
        sync_thread_to_input_desktop();
        let mut vks: Vec<u8> = Vec::with_capacity(6);
        for part in combo.split('+') {
            let token = part.trim().to_ascii_uppercase();
            if let Some(vk) = vk_code(&token) {
                vks.push(vk);
            }
        }
        if vks.is_empty() {
            return;
        }
        unsafe {
            for &vk in &vks {
                let ext = if is_extended_vk(vk) {
                    KEYEVENTF_EXTENDEDKEY
                } else {
                    0
                };
                keybd_event(vk, 0, ext, 0);
            }
            std::thread::sleep(std::time::Duration::from_millis(12));
            for &vk in vks.iter().rev() {
                let ext = if is_extended_vk(vk) {
                    KEYEVENTF_EXTENDEDKEY
                } else {
                    0
                };
                keybd_event(vk, 0, ext | KEYEVENTF_KEYUP, 0);
            }
        }
    }

    pub fn send_unicode_text(text: &str) {
        sync_thread_to_input_desktop();
        let mut batch: Vec<Input> = Vec::with_capacity(text.len() * 2);
        for unit in text.encode_utf16() {
            if unit == 0x000A {
                if !batch.is_empty() {
                    unsafe {
                        SendInput(batch.len() as u32, batch.as_ptr(), size_of::<Input>() as i32);
                    }
                    batch.clear();
                }
                tap_vk(0x0D);
                continue;
            }
            unsafe {
                let mut down: Input = zeroed();
                down.input_type = INPUT_KEYBOARD;
                down.u.ki = KeybdInput {
                    w_vk: 0,
                    w_scan: unit,
                    dw_flags: KEYEVENTF_UNICODE,
                    time: 0,
                    dw_extra_info: 0,
                };
                let mut up: Input = zeroed();
                up.input_type = INPUT_KEYBOARD;
                up.u.ki = KeybdInput {
                    w_vk: 0,
                    w_scan: unit,
                    dw_flags: KEYEVENTF_UNICODE | KEYEVENTF_KEYUP,
                    time: 0,
                    dw_extra_info: 0,
                };
                batch.push(down);
                batch.push(up);
            }
        }
        if !batch.is_empty() {
            unsafe {
                SendInput(batch.len() as u32, batch.as_ptr(), size_of::<Input>() as i32);
            }
        }
    }

    // 针对 Winlogon/LogonUI 锁屏输入框，优先使用真实 VK + 硬件扫描码，非 ASCII 回退 Unicode
    pub fn send_unlock_text(text: &str) {
        sync_thread_to_input_desktop();
        let push_key = |list: &mut Vec<Input>, key_vk: u8, key_scan: u16, flags: u32| unsafe {
            let mut inp: Input = zeroed();
            inp.input_type = INPUT_KEYBOARD;
            inp.u.ki = KeybdInput {
                w_vk: key_vk as u16,
                w_scan: key_scan,
                dw_flags: flags,
                time: 0,
                dw_extra_info: 0,
            };
            list.push(inp);
        };
        for ch in text.chars() {
            if ch == '\n' {
                tap_vk(0x0D);
                std::thread::sleep(std::time::Duration::from_millis(8));
                continue;
            }
            if ch.is_ascii() {
                let mapped = unsafe { VkKeyScanW(ch as u16) };
                if mapped != -1 {
                    let vk = (mapped & 0xFF) as u8;
                    let shift_state = (mapped >> 8) & 0xFF;
                    let scan = unsafe { MapVirtualKeyW(vk as u32, 0) as u16 };
                    let need_shift = (shift_state & 1) != 0;
                    let need_ctrl = (shift_state & 2) != 0;
                    let need_alt = (shift_state & 4) != 0;
                    let mut inputs: Vec<Input> = Vec::with_capacity(8);
                    if need_ctrl {
                        push_key(&mut inputs, 0x11, 0x1D, 0);
                    }
                    if need_alt {
                        push_key(&mut inputs, 0x12, 0x38, 0);
                    }
                    if need_shift {
                        push_key(&mut inputs, 0x10, 0x2A, 0);
                    }
                    let ext = if is_extended_vk(vk) {
                        KEYEVENTF_EXTENDEDKEY
                    } else {
                        0
                    };
                    push_key(&mut inputs, vk, scan, ext);
                    push_key(&mut inputs, vk, scan, ext | KEYEVENTF_KEYUP);
                    if need_shift {
                        push_key(&mut inputs, 0x10, 0x2A, KEYEVENTF_KEYUP);
                    }
                    if need_alt {
                        push_key(&mut inputs, 0x12, 0x38, KEYEVENTF_KEYUP);
                    }
                    if need_ctrl {
                        push_key(&mut inputs, 0x11, 0x1D, KEYEVENTF_KEYUP);
                    }
                    unsafe {
                        SendInput(inputs.len() as u32, inputs.as_ptr(), size_of::<Input>() as i32);
                    }
                    std::thread::sleep(std::time::Duration::from_millis(8));
                    continue;
                }
            }
            let mut buf = [0u16; 2];
            let units = ch.encode_utf16(&mut buf);
            let mut batch: Vec<Input> = Vec::with_capacity(units.len() * 2);
            for &unit in units.iter() {
                unsafe {
                    let mut down: Input = zeroed();
                    down.input_type = INPUT_KEYBOARD;
                    down.u.ki = KeybdInput {
                        w_vk: 0,
                        w_scan: unit,
                        dw_flags: KEYEVENTF_UNICODE,
                        time: 0,
                        dw_extra_info: 0,
                    };
                    let mut up: Input = zeroed();
                    up.input_type = INPUT_KEYBOARD;
                    up.u.ki = KeybdInput {
                        w_vk: 0,
                        w_scan: unit,
                        dw_flags: KEYEVENTF_UNICODE | KEYEVENTF_KEYUP,
                        time: 0,
                        dw_extra_info: 0,
                    };
                    batch.push(down);
                    batch.push(up);
                }
            }
            if !batch.is_empty() {
                unsafe {
                    SendInput(batch.len() as u32, batch.as_ptr(), size_of::<Input>() as i32);
                }
            }
            std::thread::sleep(std::time::Duration::from_millis(8));
        }
    }

    pub fn set_brightness_percent(pct: i32) {
        let p = pct.clamp(0, 100);
        let ps = format!(
            "(Get-WmiObject -Namespace root/WMI -Class WmiMonitorBrightnessMethods).WmiSetBrightness(1,{p})"
        );
        let _ = Command::new("powershell")
            .args(["-NoProfile", "-Command", &ps])
            .creation_flags(CREATE_NO_WINDOW)
            .spawn();
    }

    pub fn handle_power(arg: &str) {
        match arg {
            "LOCK" => unsafe {
                LockWorkStation();
            },
            "SLEEP" => unsafe {
                SetSuspendState(0, 1, 0);
            },
            "OFF" => {
                let _ = Command::new("shutdown")
                    .args(["/s", "/t", "0"])
                    .creation_flags(CREATE_NO_WINDOW)
                    .spawn();
            }
            "RESTART" => {
                let _ = Command::new("shutdown")
                    .args(["/r", "/t", "0"])
                    .creation_flags(CREATE_NO_WINDOW)
                    .spawn();
            }
            "SCREENOFF" => unsafe {
                SendMessageW(HWND_BROADCAST, WM_SYSCOMMAND, SC_MONITORPOWER, 2);
            },
            "WAKE" => {
                mouse_move(1, 0);
                mouse_move(-1, 0);
                tap_vk(0x20);
            }
            s if s.starts_with("UNLOCK:") => {
                crate::log_service("power UNLOCK attempt (switching to input desktop)");
                if !IS_WORKER_MODE.load(Ordering::Relaxed) {
                    eprintln!("[INFO] 正在尝试唤醒并输入锁屏密码 (P:UNLOCK)；若未以 LocalSystem 服务模式启动，Windows 安全桌面 (Winlogon) 会拦截模拟按键。");
                }
                mouse_move(1, 0);
                mouse_move(-1, 0);
                tap_vk(0x20);
                std::thread::sleep(std::time::Duration::from_millis(600));
                let pwd = crate::unescape_text(&s[7..]);
                if !pwd.is_empty() {
                    send_unlock_text(&pwd);
                    std::thread::sleep(std::time::Duration::from_millis(80));
                    tap_vk(0x0D);
                }
            }
            s if s.starts_with("TIMER:") => {
                if let Ok(mins) = s[6..].parse::<i64>() {
                    if mins <= 0 {
                        let _ = Command::new("shutdown")
                            .arg("/a")
                            .creation_flags(CREATE_NO_WINDOW)
                            .spawn();
                    } else {
                        let secs = (mins * 60).to_string();
                        let _ = Command::new("shutdown")
                            .args(["/s", "/t", &secs])
                            .creation_flags(CREATE_NO_WINDOW)
                            .spawn();
                    }
                }
            }
            _ => {}
        }
    }

    pub fn run_command(cmdline: &str) {
        let trimmed = cmdline.trim();
        if trimmed.is_empty() {
            return;
        }
        let _ = Command::new("cmd")
            .args(["/C", "start", "", trimmed])
            .creation_flags(CREATE_NO_WINDOW)
            .spawn();
    }

    fn vk_code(name: &str) -> Option<u8> {
        let code = match name {
            "BACKSPACE" => 0x08,
            "TAB" => 0x09,
            "ENTER" | "RETURN" => 0x0D,
            "SHIFT" => 0x10,
            "CTRL" | "CONTROL" => 0x11,
            "ALT" => 0x12,
            "PAUSE" => 0x13,
            "CAPSLOCK" => 0x14,
            "ESC" | "ESCAPE" => 0x1B,
            "SPACE" => 0x20,
            "PGUP" => 0x21,
            "PGDN" => 0x22,
            "END" => 0x23,
            "HOME" => 0x24,
            "LEFT" => 0x25,
            "UP" => 0x26,
            "RIGHT" => 0x27,
            "DOWN" => 0x28,
            "PRTSCR" | "PRINTSCREEN" => 0x2C,
            "INSERT" => 0x2D,
            "DELETE" | "DEL" => 0x2E,
            "WIN" | "LWIN" => 0x5B,
            "RWIN" => 0x5C,
            "VOL_MUTE" => 0xAD,
            "VOL_DOWN" => 0xAE,
            "VOL_UP" => 0xAF,
            "MEDIA_NEXT" => 0xB0,
            "MEDIA_PREV" => 0xB1,
            "MEDIA_STOP" => 0xB2,
            "MEDIA_PLAY" => 0xB3,
            "/" => 0xBF,
            "." => 0xBE,
            "," => 0xBC,
            "-" => 0xBD,
            "=" => 0xBB,
            ";" => 0xBA,
            "'" => 0xDE,
            "[" => 0xDB,
            "]" => 0xDD,
            "\\" => 0xDC,
            "`" => 0xC0,
            other => {
                if let Some(num) = other.strip_prefix('F') {
                    if let Ok(n) = num.parse::<u8>() {
                        if (1..=24).contains(&n) {
                            return Some(0x6F + n);
                        }
                    }
                }
                if other.len() == 1 {
                    let ch = other.as_bytes()[0];
                    if ch.is_ascii_uppercase() || ch.is_ascii_digit() {
                        return Some(ch);
                    }
                }
                return None;
            }
        };
        Some(code)
    }
}

#[cfg(windows)]
fn unescape_text(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut chars = raw.chars();
    while let Some(c) = chars.next() {
        if c == '\\' {
            match chars.next() {
                Some('n') => out.push('\n'),
                Some('\\') => out.push('\\'),
                Some(other) => {
                    out.push('\\');
                    out.push(other);
                }
                None => out.push('\\'),
            }
        } else {
            out.push(c);
        }
    }
    out
}

fn execute_command<F>(line: &str, mut reply: F)
where
    F: FnMut(&str),
{
    let line = line.trim();
    if line.is_empty() {
        return;
    }
    if let Some(seq) = line.strip_prefix("PING:") {
        let pong = format!("PONG:{seq}\n");
        reply(&pong);
        return;
    }

    #[cfg(windows)]
    {
        if let Some(rest) = line.strip_prefix("M:") {
            let mut it = rest.split(',');
            if let (Some(dx), Some(dy)) = (
                it.next().and_then(|v| v.parse::<i32>().ok()),
                it.next().and_then(|v| v.parse::<i32>().ok()),
            ) {
                win32::mouse_move(dx, dy);
            }
        } else if let Some(rest) = line.strip_prefix("S:") {
            let mut it = rest.split(',');
            if let (Some(sx), Some(sy)) = (
                it.next().and_then(|v| v.parse::<i32>().ok()),
                it.next().and_then(|v| v.parse::<i32>().ok()),
            ) {
                win32::scroll(sx, sy);
            }
        } else if let Some(rest) = line.strip_prefix("Z:") {
            if let Ok(delta) = rest.parse::<i32>() {
                win32::zoom(delta);
            }
        } else if let Some(btn) = line.strip_prefix("C:") {
            win32::click(btn);
        } else if let Some(rest) = line.strip_prefix("D:") {
            let mut it = rest.split(':');
            if let (Some(btn), Some(state)) = (it.next(), it.next()) {
                win32::button_state(btn, state == "1");
            }
        } else if let Some(combo) = line.strip_prefix("K:") {
            win32::send_hotkey(combo);
        } else if let Some(arg) = line.strip_prefix("V:") {
            match arg {
                "UP" => win32::adjust_volume(5),
                "DN" => win32::adjust_volume(-5),
                "MT" => win32::toggle_mute(),
                "MUTE:1" => win32::set_mute(true),
                "MUTE:0" => win32::set_mute(false),
                s if s.starts_with("SET:") => {
                    if let Ok(pct) = s[4..].parse::<i32>() {
                        win32::set_volume_percent(pct);
                    }
                }
                _ => {}
            }
        } else if let Some(arg) = line.strip_prefix("B:") {
            match arg {
                "UP" => {
                    let next = (CACHED_BRIGHTNESS.load(Ordering::Relaxed) + 10).clamp(0, 100);
                    CACHED_BRIGHTNESS.store(next, Ordering::Relaxed);
                    win32::set_brightness_percent(next);
                }
                "DN" => {
                    let next = (CACHED_BRIGHTNESS.load(Ordering::Relaxed) - 10).clamp(0, 100);
                    CACHED_BRIGHTNESS.store(next, Ordering::Relaxed);
                    win32::set_brightness_percent(next);
                }
                s if s.starts_with("SET:") => {
                    if let Ok(pct) = s[4..].parse::<i32>() {
                        CACHED_BRIGHTNESS.store(pct.clamp(0, 100), Ordering::Relaxed);
                        win32::set_brightness_percent(pct);
                    }
                }
                _ => {}
            }
        } else if let Some(rest) = line.strip_prefix("T:") {
            if let Some(idx) = rest.find(':') {
                let press_enter = &rest[..idx] == "1";
                let text = unescape_text(&rest[idx + 1..]);
                win32::send_unicode_text(&text);
                if press_enter {
                    win32::tap_vk(0x0D);
                }
            }
        } else if let Some(arg) = line.strip_prefix("P:") {
            win32::handle_power(arg);
        } else if let Some(cmd) = line.strip_prefix("CMD:") {
            win32::run_command(cmd);
        } else if let Some(seq) = line.strip_prefix("MACRO:") {
            for step in seq.split('|') {
                let s = step.trim();
                if s.is_empty() {
                    continue;
                }
                if let Ok(ms) = s.parse::<u64>() {
                    thread::sleep(Duration::from_millis(ms));
                } else {
                    win32::send_hotkey(s);
                }
            }
        }
    }

    #[cfg(not(windows))]
    {
        let _ = line;
    }
}

fn get_local_ip() -> String {
    if let Ok(sock) = UdpSocket::bind("0.0.0.0:0") {
        if sock.connect("8.8.8.8:80").is_ok() {
            if let Ok(addr) = sock.local_addr() {
                return addr.ip().to_string();
            }
        }
    }
    "127.0.0.1".to_string()
}

fn get_mac_address() -> String {
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        use std::process::Command;
        if let Ok(out) = Command::new("getmac")
            .args(["/fo", "csv", "/nh"])
            .creation_flags(win32::CREATE_NO_WINDOW)
            .output()
        {
            let text = String::from_utf8_lossy(&out.stdout);
            for line in text.lines() {
                if let Some(first) = line.split(',').next() {
                    let mac = first.trim().trim_matches('"').replace('-', ":");
                    if mac.len() == 17 && mac.chars().filter(|&c| c == ':').count() == 5 {
                        return mac.to_ascii_uppercase();
                    }
                }
            }
        }
    }
    String::new()
}

fn bind_tcp_retry(port: u16) -> TcpListener {
    for attempt in 1..=20 {
        match TcpListener::bind(("0.0.0.0", port)) {
            Ok(listener) => {
                log_service(&format!("TCP {port} bound OK (attempt {attempt})"));
                return listener;
            }
            Err(e) => {
                if attempt == 1 || attempt == 20 {
                    log_service(&format!("TCP {port} bind failed (attempt {attempt}): {e}"));
                }
                thread::sleep(Duration::from_millis(250));
            }
        }
    }
    TcpListener::bind(("0.0.0.0", port)).expect("无法绑定 TCP 端口 45678")
}

fn bind_udp_retry(port: u16, label: &str) -> UdpSocket {
    for attempt in 1..=20 {
        match UdpSocket::bind(("0.0.0.0", port)) {
            Ok(sock) => {
                log_service(&format!("{label} UDP {port} bound OK (attempt {attempt})"));
                return sock;
            }
            Err(e) => {
                if attempt == 1 || attempt == 20 {
                    log_service(&format!(
                        "{label} UDP {port} bind failed (attempt {attempt}): {e}"
                    ));
                }
                thread::sleep(Duration::from_millis(250));
            }
        }
    }
    UdpSocket::bind(("0.0.0.0", port)).expect("无法绑定 UDP 端口")
}

fn handle_tcp_client(stream: TcpStream) {
    let _ = stream.set_nodelay(true);
    if let Ok(peer) = stream.peer_addr() {
        log_service(&format!("TCP client connected: {peer}"));
    }
    let mut writer = match stream.try_clone() {
        Ok(s) => s,
        Err(_) => return,
    };
    let reader = BufReader::with_capacity(4096, stream);
    for line_res in reader.lines() {
        match line_res {
            Ok(line) => {
                execute_command(&line, |reply| {
                    let _ = writer.write_all(reply.as_bytes());
                    let _ = writer.flush();
                });
            }
            Err(_) => break,
        }
    }
}

fn run_tcp_server() {
    let listener = bind_tcp_retry(TCP_PORT);
    for incoming in listener.incoming() {
        if let Ok(stream) = incoming {
            thread::spawn(move || handle_tcp_client(stream));
        }
    }
}

fn run_udp_server() {
    let sock = bind_udp_retry(UDP_PORT, "Control");
    let mut buf = [0u8; 4096];
    loop {
        if let Ok((n, src)) = sock.recv_from(&mut buf) {
            if let Ok(text) = std::str::from_utf8(&buf[..n]) {
                for line in text.lines() {
                    execute_command(line, |reply| {
                        let _ = sock.send_to(reply.as_bytes(), src);
                    });
                }
            }
        }
    }
}

fn run_discovery_server() {
    let sock = bind_udp_retry(DISCOVERY_PORT, "Discovery");
    let _ = sock.set_broadcast(true);
    let host = std::env::var("COMPUTERNAME").unwrap_or_else(|_| "Windows-PC".to_string());
    // 异步获取 MAC，绝不阻塞局域网发现端口立即响应
    let mac = Arc::new(Mutex::new(String::new()));
    let mac_bg = Arc::clone(&mac);
    thread::spawn(move || {
        let detected = get_mac_address();
        if let Ok(mut g) = mac_bg.lock() {
            *g = detected;
        }
    });
    let mut buf = [0u8; 256];
    loop {
        if let Ok((n, src)) = sock.recv_from(&mut buf) {
            if buf[..n].windows(15).any(|w| w == b"LANPAD_DISCOVER") {
                let cur_mac = mac.lock().map(|g| g.clone()).unwrap_or_default();
                let offer =
                    format!("LANPAD_OFFER|{host}|{TCP_PORT}|{UDP_PORT}|{cur_mac}|Windows\n");
                let _ = sock.send_to(offer.as_bytes(), src);
                log_service(&format!("DISCOVER replied to {src}"));
            }
        }
    }
}

fn run_servers(print_banner: bool) {
    if print_banner {
        let ip = get_local_ip();
        let mac = get_mac_address();
        println!("================================================");
        println!("  LanPad Windows Companion Server (100% Rust)");
        println!("  本机 IP : {ip}");
        println!("  MAC 地址: {mac} (用于 WOL 远程开机)");
        println!("  监听端口: TCP {TCP_PORT} / UDP {UDP_PORT} / 发现 {DISCOVERY_PORT}");
        println!("  音量引擎: 原生 Core Audio COM (IAudioEndpointVolume)");
        println!("  服务模式: 支持 sc create 注册为 LocalSystem 服务");
        println!("================================================");
    }
    thread::spawn(run_tcp_server);
    thread::spawn(run_udp_server);
    run_discovery_server();
}

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let is_worker = args.iter().any(|a| a == "--worker");
    let force_console = args.iter().any(|a| a == "--console");
    let force_service = args.iter().any(|a| a == "--service");

    #[cfg(windows)]
    {
        if is_worker {
            win32::enable_worker_mode();
            log_service(&format!(
                "worker started pid={} session={}",
                win32::current_pid(),
                win32::current_session_id()
            ));
            run_servers(false);
            return;
        }
        if !force_console {
            match win32::try_run_as_service() {
                Ok(true) => return,
                Ok(false) => {
                    if force_service {
                        eprintln!("[错误] --service 参数只能由 Windows 服务管理器 (SCM) 启动。");
                        eprintln!("请使用 sc create 注册服务后通过 services.msc 或 sc start 启动。");
                        std::process::exit(1);
                    }
                }
                Err(code) => {
                    if force_service {
                        eprintln!("[错误] 启动 Windows 服务分发器失败，错误码: {code}");
                        std::process::exit(1);
                    }
                }
            }
        }
    }

    #[cfg(not(windows))]
    let _ = (is_worker, force_console, force_service);

    run_servers(true);
}
""".trimIndent()
}
