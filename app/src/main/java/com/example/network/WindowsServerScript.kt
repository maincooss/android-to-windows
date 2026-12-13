package com.example.network

/**
 * 100% pure Rust Windows companion server (zero external crates required).
 * Uses direct Win32 FFI (user32.dll / powrprof.dll / ole32.dll Core Audio COM)
 * for ultra-low-latency TCP (TCP_NODELAY) + UDP + LAN Discovery control.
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

# 零第三方依赖：纯 Rust 标准库 + 原生 Win32 FFI / Core Audio COM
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
if not exist src mkdir src
cargo build --release
if %errorlevel% neq 0 (
    echo [错误] 编译失败，请确认已安装 Rust (https://rustup.rs) 与 MSVC Build Tools。
    pause
    exit /b 1
)
echo [完成] 已生成: target\release\lanpad-server.exe
echo [提示] 首次运行请放行 Windows 防火墙端口: TCP 45678 / UDP 45679 / UDP 45680
pause
""".trimIndent()

    val MAIN_RS: String = """
// LanPad Windows Companion Server — 100% Pure Rust (Zero external crates)
// -----------------------------------------------------------------------
// 音量引擎: 原生 Win32 Core Audio COM (ole32.dll / IAudioEndpointVolume)
// 编译: cargo build --release
// 产物: target\release\lanpad-server.exe
// 端口: TCP 45678 (TCP_NODELAY) / UDP 45679 (极速触控) / UDP 45680 (局域网发现)

use std::io::{BufRead, BufReader, Write};
use std::net::{TcpListener, TcpStream, UdpSocket};
#[cfg(windows)]
use std::sync::atomic::{AtomicI32, Ordering};
use std::thread;
#[cfg(windows)]
use std::time::Duration;

const TCP_PORT: u16 = 45678;
const UDP_PORT: u16 = 45679;
const DISCOVERY_PORT: u16 = 45680;

#[cfg(windows)]
static CACHED_BRIGHTNESS: AtomicI32 = AtomicI32::new(70);

#[cfg(windows)]
mod win32 {
    use std::ffi::c_void;
    use std::mem::{size_of, zeroed};
    use std::os::windows::process::CommandExt;
    use std::process::Command;
    use std::ptr::{null, null_mut};

    pub const CREATE_NO_WINDOW: u32 = 0x0800_0000;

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

    #[link(name = "user32")]
    extern "system" {
        fn mouse_event(dw_flags: u32, dx: i32, dy: i32, dw_data: u32, dw_extra_info: usize);
        fn keybd_event(b_vk: u8, b_scan: u8, dw_flags: u32, dw_extra_info: usize);
        fn SendInput(c_inputs: u32, p_inputs: *const Input, cb_size: i32) -> u32;
        fn LockWorkStation() -> i32;
        fn SendMessageW(hwnd: isize, msg: u32, wparam: usize, lparam: isize) -> isize;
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
        unsafe { mouse_event(MOUSEEVENTF_MOVE, dx, dy, 0, 0) };
    }

    #[inline]
    pub fn scroll(sx: i32, sy: i32) {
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
        unsafe {
            keybd_event(0x11, 0, 0, 0);
            mouse_event(MOUSEEVENTF_WHEEL, 0, 0, delta as u32, 0);
            keybd_event(0x11, 0, KEYEVENTF_KEYUP, 0);
        }
    }

    #[inline]
    pub fn click(btn: &str) {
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
                eprintln!("[WARN] 收到 P:UNLOCK 指令：Windows 安全桌面 (Winlogon) 默认拦截普通用户态 SendInput，若锁屏无响应请使用远程桌面 (RDP)、SYSTEM 服务或硬件 HID/KVM 解锁。");
                mouse_move(1, 0);
                mouse_move(-1, 0);
                tap_vk(0x20);
                std::thread::sleep(std::time::Duration::from_millis(450));
                let pwd = crate::unescape_text(&s[7..]);
                if !pwd.is_empty() {
                    send_unicode_text(&pwd);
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

fn handle_tcp_client(stream: TcpStream) {
    let _ = stream.set_nodelay(true);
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
    let listener = TcpListener::bind(("0.0.0.0", TCP_PORT))
        .expect("无法绑定 TCP 端口 45678");
    for incoming in listener.incoming() {
        if let Ok(stream) = incoming {
            thread::spawn(move || handle_tcp_client(stream));
        }
    }
}

fn run_udp_server() {
    let sock = UdpSocket::bind(("0.0.0.0", UDP_PORT))
        .expect("无法绑定 UDP 端口 45679");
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
    let sock = UdpSocket::bind(("0.0.0.0", DISCOVERY_PORT))
        .expect("无法绑定 UDP 发现端口 45680");
    let host = std::env::var("COMPUTERNAME").unwrap_or_else(|_| "Windows-PC".to_string());
    let mac = get_mac_address();
    let offer = format!("LANPAD_OFFER|{host}|{TCP_PORT}|{UDP_PORT}|{mac}|Windows\n");
    let offer_bytes = offer.as_bytes();
    let mut buf = [0u8; 256];
    loop {
        if let Ok((n, src)) = sock.recv_from(&mut buf) {
            if buf[..n].windows(15).any(|w| w == b"LANPAD_DISCOVER") {
                let _ = sock.send_to(offer_bytes, src);
            }
        }
    }
}

fn main() {
    let ip = get_local_ip();
    let mac = get_mac_address();
    println!("================================================");
    println!("  LanPad Windows Companion Server (100% Rust)");
    println!("  本机 IP : {ip}");
    println!("  MAC 地址: {mac} (用于 WOL 远程开机)");
    println!("  监听端口: TCP {TCP_PORT} / UDP {UDP_PORT} / 发现 {DISCOVERY_PORT}");
    println!("  音量引擎: 原生 Core Audio COM (IAudioEndpointVolume)");
    println!("================================================");

    thread::spawn(run_tcp_server);
    thread::spawn(run_udp_server);
    run_discovery_server();
}
""".trimIndent()
}
