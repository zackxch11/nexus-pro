# Windows Virtual Xbox Controller Architecture

## Driver Evaluation (2026)
1. **LizardByte `libvirtualhid` (Primary Backend — Implemented)**
   - **Repository**: https://github.com/LizardByte/libvirtualhid
   - **Architecture**: Platform-neutral MIT-licensed C++ library backed on Windows by a user-mode UMDF2 driver (`Virtual HID Driver`) using Microsoft's Virtual HID Framework (VHF) and a per-controller UMDF2 XUSB personality for Xbox 360.
   - **OS Support**: Windows 11 21H2+ officially supported; Windows 10 2004+ best-effort.
   - **Important Licensing Note**: While `libvirtualhid` (C++ library) is MIT-licensed, LizardByte's Windows `Virtual HID Driver` requires a paid yearly or lifetime license per host machine. NEXUS Receiver checks `libvirtualhid_broker` service status and reports `NEXUS_ERR_LICENSE_REQUIRED` transparently rather than faking controller input.
2. **VIIPER (Open-Source Alternative)**
   - GPL-3.0 user-space controller emulation over USB/IP (`usbip-win2`), used by DS4Windows 5 release candidates. Can be added as an additional `IVirtualGamepadBackend` implementation without modifying networking or UI code.
3. **ViGEmBus (Avoided as Silent Dependency)**
   - Retired/archived by Nefarius Software Solutions on November 2, 2023 (final release `1.22.0`). NEXUS Receiver intentionally does not silently depend on archived ViGEmBus.

## No Fake Controller Guarantee
When the Windows Virtual HID Driver is not installed or licensed, NEXUS Receiver explicitly switches to `LoopbackDiagnosticBackend` and displays a clear warning banner stating that games will not see a hardware Xbox controller until the driver is installed.
