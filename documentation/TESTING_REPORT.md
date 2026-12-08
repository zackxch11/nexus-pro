# NEXUS Controller — Automated Build & Testing Report

**Date**: December 6, 2026  
**Execution Environment**: Debian 12 Linux x86_64 Sandbox (`g++`, OpenJDK 17, Python 3.11.2, Node.js; offline mode)

---

## 1. Test Classification Summary

| Category | Executed? | Result | Scope & Evidence |
|---|---|---|---|
| **Automated C++ Native Bridge Tests** (`tests/test_native_bridge.cpp`) | Yes (Compiled & Run) | **5 / 5 Passed** | Compiled `nexus_virtualhid_bridge.cpp` with `g++ -std=c++20 -O2 -Wall -Wextra` (0 warnings). Verified neutral init, 16-bit axis clamping, reserved bit 11 masking, NaN/Infinity fail-safe neutral reset, and null/uninitialized safety codes. |
| **Automated Protocol & Analog Math Tests** (`tests/test_protocol_and_math.py`) | Yes (Executed) | **9 / 9 Passed** | Verified JSON schema, radial inner/outer deadzones, 360° unit-circle clamping, all 5 monotonic response curves (Linear, Exponential, Aggressive, Precision, FPS S-Curve), axis inversion, independent X/Y sensitivity, spring-back anti-drift snap, analog & digital triggers, simultaneous button bitmasks, and RFC1918 LAN-only IP validation. |
| **Simulated Live WebSocket E2E & Safety Watchdog Suite** (`tests/test_websocket_e2e.py`) | Yes (Executed) | **8 / 8 Passed** | Live localhost RFC-6455 WebSocket server + client: rejected invalid 6-digit PIN, accepted valid PIN with 256-bit session token, measured loopback heartbeat RTT (`0.13 ms`), processed a 1,200-packet simultaneous multi-button + 360° analog burst in `76.8 ms`, and verified automatic neutral-state resets on `malformed_json`, `out_of_range_axis`, `watchdog_timeout`, `client_disconnected`, and `receiver_stopped`. |
| **Android APK Compilation (Debug & Release)** | Not Run in Sandbox | **Pending Host/CI** | Requires Android SDK (API 35), Gradle, and internet access to fetch Jetpack Compose / OkHttp / Material 3 Maven artifacts. Automated via `scripts/build_android.sh` and `.github/workflows/build-release.yml`. |
| **Windows EXE, Installer & Live Virtual HID Driver Test** | Not Run in Sandbox | **Pending Windows 11 Host** | Requires Windows 10/11 x64, .NET 8 Desktop SDK, MSVC/CMake, Inno Setup, and the LizardByte `libvirtualhid` SDK + licensed Windows UMDF2/VHF Virtual HID Driver. Automated via `scripts/build_all.ps1`. |
| **Physical Android Phone + Windows 11 Hardware Test** | Not Run in Sandbox | **Pending Physical Devices** | Multi-touch touchscreen feel, real Android `VibratorManager` actuator response, 5 GHz Wi-Fi jitter at 30/60/90/120 Hz, and in-game `joy.cpl` / XInput verification require physical Android and Windows 11 devices. |

---

## 2. Exact Next Automated Steps to Produce Binaries & Installers

1. **Windows 11 PC (Produces `NexusVirtualHidBridge.dll`, `NexusReceiver.exe`, `NEXUS-Receiver-Setup-1.0.0-x64.exe`, Debug APK, and Release APK)**:
   ```powershell
   .\scripts\build_all.ps1 -LibVirtualHidPrefix "C:\path\to\libvirtualhid\install"
   ```
2. **GitHub Actions CI (Zero Local Setup)**:
   Push `NEXUS-Controller/` to a GitHub repository and run `.github/workflows/build-release.yml` to automatically compile and upload the Windows x64 receiver bundle and Android Debug/Release APKs.
3. **Physical Verification Checklist**:
   - Install LizardByte Virtual HID Driver on Windows 11 and verify `libvirtualhid_broker` shows **Ready** in the NEXUS Receiver Dashboard.
   - Pair NEXUS Mobile over 5 GHz local Wi-Fi using the 6-digit PIN or QR code.
   - Verify all buttons, simultaneous chords, sticks, and triggers in both the NEXUS Live Controller Tester and Windows `joy.cpl`.
   - Force-close NEXUS Mobile while holding a button and confirm the virtual Xbox controller returns to neutral within `500 ms`.
