# NEXUS Controller Troubleshooting

1. **Phone cannot connect to PC**:
   - Ensure both phone and PC are on the same private Wi-Fi subnet (`192.168.x.x`, `10.x.x.x`, or `172.16-31.x.x`).
   - Disable AP Isolation / Client Isolation on your Wi-Fi router.
   - Verify Windows Firewall allows inbound TCP port `47890` on the **Private** network profile.
2. **Virtual Xbox controller not visible in games (`joy.cpl`)**:
   - Check the **Driver Status** card in NEXUS Receiver.
   - Confirm LizardByte Virtual HID Driver is installed, `libvirtualhid_broker` service is running, and an active Windows driver license is present.
   - Confirm `NexusVirtualHidBridge.dll` is in the same directory as `NexusReceiver.exe`.
3. **High latency or jitter**:
   - Use 5 GHz Wi-Fi (or Ethernet on PC + 5 GHz Wi-Fi on phone).
   - Enable **Adaptive Update Mode** in NEXUS Mobile settings; do not assume 120 Hz reduces latency on congested 2.4 GHz networks without testing.
4. **No vibration on phone**:
   - Check `Haptic Feedback Studio` hardware status line. Some budget Android devices lack amplitude control or disable vibration in system Battery Saver mode.
