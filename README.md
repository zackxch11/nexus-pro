# NEXUS Controller

**NEXUS Controller** is a local-network wireless Android-to-Windows Xbox controller ecosystem with zero cloud dependency, zero external accounts, and strict input-safety guarantees.

## Architecture
- **NEXUS Mobile (`android/`)**: Kotlin + Jetpack Compose + Material 3 touchscreen Xbox gamepad featuring 360-degree analog thumbsticks, 5 response curves (including FPS S-curve), pressure-sensitive analog/digital triggers, hardware-backed Android `VibratorManager` haptics (11 independent control events + 6 presets), 8 instant themes, customizable layout & button mapping, and OkHttp WebSockets over local Wi-Fi.
- **NEXUS Receiver (`windows/`)**: C# / .NET 8 WPF desktop host with automatic private-LAN IP detection, 6-digit PIN + QR pairing, live Xbox controller tester, SQLite connection history & profile storage, system tray support, mandatory `InputWatchdog` neutral-state safety, and a C++ P/Invoke bridge (`NexusVirtualHidBridge.dll`) targeting **LizardByte `libvirtualhid`** (user-mode UMDF2 + Virtual HID Framework Xbox 360 controller).
- **Wire Protocol (`protocol/`)**: Versioned JSON-over-WebSocket protocol (`nexus_protocol_v1.json`) with sequence numbers, constant-time PIN authentication, 256-bit session tokens, heartbeat RTT measurement, and fail-safe neutral reset.

## Quick Build (Automated)
1. **Windows 11/10 (EXE + Installer + Native Bridge + APKs)**:
   ```powershell
   .\scripts\build_all.ps1 -LibVirtualHidPrefix "C:\path\to\libvirtualhid\install"
   ```
2. **Android APKs only (Linux / macOS / Windows)**:
   ```bash
   ./scripts/build_android.sh
   ```
3. **GitHub Actions CI**: Push to `main` or trigger `.github/workflows/build-release.yml` to build Windows EXE, Inno Setup Installer, Debug APK, and Release APK automatically.

## Automated Tests
Run all automated verification tests locally on Linux, macOS, or Windows:
```bash
g++ -std=c++20 -O2 -Iwindows/NexusReceiver/VirtualGamepad/native \
  windows/NexusReceiver/VirtualGamepad/native/nexus_virtualhid_bridge.cpp \
  tests/test_native_bridge.cpp -o /tmp/test_native_bridge && /tmp/test_native_bridge
python3 tests/test_protocol_and_math.py
python3 tests/test_websocket_e2e.py
```
