package com.nexus.controller.networking

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.nexus.controller.themes.NexusPalette

@Composable
fun ConnectionScreen(
    telemetry: ConnectionTelemetry,
    btStatus: String,
    btDevices: List<PairedBtDevice>,
    onRefreshBtDevices: () -> Unit,
    palette: NexusPalette,
    onConnectWifi: (PairingTarget) -> Unit,
    onDisconnectWifi: () -> Unit,
    onConnectBt: (String) -> Unit,
    onDisconnectBt: () -> Unit,
    onBack: () -> Unit
) {
    var mode by remember { mutableStateOf("wifi") }
    var ip by remember { mutableStateOf("192.168.1.5") }
    var port by remember { mutableStateOf("47890") }
    var pin by remember { mutableStateOf("") }
    var qrError by remember { mutableStateOf<String?>(null) }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onRefreshBtDevices() }

    // Real camera QR code scanner (1-second pairing with PC Receiver)
    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents ?: return@rememberLauncherForActivityResult
        val parsed = PairingTarget.parseQrUri(raw)
        if (parsed != null) {
            ip = parsed.ip
            port = parsed.port.toString()
            pin = parsed.pin
            qrError = null
            onConnectWifi(parsed)
        } else {
            qrError = "Invalid NEXUS QR code"
        }
    }

    Column(Modifier.fillMaxSize().background(palette.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back", color = palette.accent, fontWeight = FontWeight.Bold) }
            Text("Connect to PC", color = palette.textPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "wifi", onClick = { mode = "wifi" }, label = { Text("Wi-Fi + QR") })
                FilterChip(
                    selected = mode == "bluetooth",
                    onClick = {
                        mode = "bluetooth"
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                        } else {
                            onRefreshBtDevices()
                        }
                    },
                    label = { Text("Bluetooth") }
                )
            }
        }

        if (mode == "wifi") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        val opts = ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setPrompt("Point camera at the QR code in NEXUS Receiver on your PC")
                            setBeepEnabled(true)
                            setOrientationLocked(false)
                        }
                        qrLauncher.launch(opts)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) {
                    Text("Scan PC QR Code (Instant Connect)", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                Text("Status: ${telemetry.status} (${telemetry.message})", color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
            qrError?.let { Text(it, color = Color(0xFFEF4444), style = MaterialTheme.typography.bodySmall) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("PC LAN IP") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, modifier = Modifier.width(105.dp))
                OutlinedTextField(value = pin, onValueChange = { if (it.length <= 6) pin = it }, label = { Text("6-Digit PIN") }, modifier = Modifier.width(135.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onConnectWifi(PairingTarget(ip.trim(), port.toIntOrNull() ?: 47890, pin.trim())) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text("Connect Manually", color = Color.Black, fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = onDisconnectWifi) { Text("Disconnect", color = palette.textPrimary) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bluetooth Status: $btStatus", color = palette.accent, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        btPermLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                    } else {
                        onRefreshBtDevices()
                    }
                }) { Text("Refresh PCs", color = palette.textPrimary) }
            }
            if (btDevices.isEmpty()) {
                Text("No paired PCs shown yet. Pair your phone with Windows Bluetooth first, then tap Refresh PCs.", color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(btDevices) { dev ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                        modifier = Modifier.fillMaxWidth().clickable { onConnectBt(dev.address) }
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.name, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                Text(dev.address, color = palette.textMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Connect", color = palette.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            OutlinedButton(onClick = onDisconnectBt) { Text("Disconnect Bluetooth", color = palette.textPrimary) }
        }
    }
}
