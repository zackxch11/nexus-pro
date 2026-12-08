# NEXUS Controller Wire Protocol v1.0

## Transport & Network Binding
- **Transport**: WebSocket (`ws://` over trusted private LAN, with optional `wss://` TLS certificate pinning for untrusted Wi-Fi networks).
- **Port**: Default `47890` (configurable `1024–65535`).
- **Interface Binding**: Receiver binds strictly to private RFC1918 LAN IPv4 interfaces (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`) or loopback (`127.0.0.1` for local testing). Public internet interfaces are rejected at startup.
- **No Cloud Dependency**: Zero external servers, accounts, or telemetry endpoints.

## Pairing & Authentication
1. Receiver generates a cryptographically random 6-digit PIN (`000000`–`999999`) per session and encodes `nexus://pair?ip=<LAN_IP>&port=<PORT>&pin=<PIN>&v=1` in a QR code.
2. Mobile connects and sends `pair_req` containing `pin`, `deviceName`, `androidVersion`, `batteryPercent`, `isCharging`.
3. Receiver verifies the PIN using constant-time comparison, enforces single-controller exclusivity, and returns `pair_ack` with a 256-bit hex `sessionToken` and negotiated `maxRateHz`.
4. Every subsequent `input_state` packet MUST include `sessionToken` and a monotonically increasing `seq` number.

## Button Bitmask (16-bit unsigned integer `buttons`)
| Bit | Mask | Xbox Control |
|---|---|---|
| 0 | `0x0001` | D-Pad Up |
| 1 | `0x0002` | D-Pad Down |
| 2 | `0x0004` | D-Pad Left |
| 3 | `0x0008` | D-Pad Right |
| 4 | `0x0010` | Start / Menu |
| 5 | `0x0020` | Back / View |
| 6 | `0x0040` | Left Stick Click (L3) |
| 7 | `0x0080` | Right Stick Click (R3) |
| 8 | `0x0100` | Left Bumper (LB) |
| 9 | `0x0200` | Right Bumper (RB) |
| 10 | `0x0400` | Guide / NEXUS Home |
| 12 | `0x1000` | A |
| 13 | `0x2000` | B |
| 14 | `0x4000` | X |
| 15 | `0x8000` | Y |

## Analog Axes & Triggers
- `lx`, `ly`, `rx`, `ry`: IEEE-754 float in `[-1.0, 1.0]`. Converted on receiver to signed 16-bit integer `[-32768, 32767]`. NaN/Infinity values are rejected as malformed packets and trigger immediate neutral-state safety reset.
- `lt`, `rt`: IEEE-754 float in `[0.0, 1.0]`. Converted on receiver to unsigned 8-bit integer `[0, 255]`.

## Mandatory Input Safety & Watchdog Contract
The receiver MUST reset the virtual Xbox controller to an all-zero neutral state (`buttons=0, lx=0, ly=0, rx=0, ry=0, lt=0, rt=0`) on ANY of the following events:
1. Client WebSocket disconnect (graceful or abrupt TCP drop).
2. Watchdog timeout (default `500 ms` without a valid `input_state` or `heartbeat` packet, configurable `250 ms–5000 ms`).
3. Malformed JSON, out-of-range/NaN axis values, invalid `sessionToken`, or schema violation.
4. Receiver Stop button clicked.
5. Windows application shutdown / process exit.
6. Explicit `disconnect` packet from mobile app (e.g., onPause/onDestroy).
