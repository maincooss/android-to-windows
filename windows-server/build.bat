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
