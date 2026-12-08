package com.nexus.controller.networking

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import com.nexus.controller.controller.GamepadState
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class PairedBtDevice(val name: String, val address: String)

/**
 * Local Bluetooth Classic (RFCOMM SPP) transport with serialized zero-drop writer
 * and 250ms keepalive heartbeat so buttons/sticks never corrupt or time out.
 */
class BluetoothTransportClient(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val seq = AtomicLong(1)
    private var socket: BluetoothSocket? = null
    private var outStream: OutputStream? = null
    private val writeLock = Any()
    private var connectJob: Job? = null
    private var writerJob: Job? = null
    private var heartbeatJob: Job? = null
    private val stateChannel = Channel<GamepadState>(Channel.CONFLATED)

    private val _status = MutableStateFlow("Bluetooth Idle")
    val status: StateFlow<String> = _status

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private fun adapter(): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PairedBtDevice> {
        val bt = adapter() ?: return emptyList()
        return runCatching {
            bt.bondedDevices?.map { PairedBtDevice(it.name ?: "Unnamed PC", it.address) } ?: emptyList()
        }.getOrElse { emptyList() }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        disconnect()
        connectJob = scope.launch(Dispatchers.IO) {
            _status.value = "Connecting via Bluetooth..."
            runCatching {
                val bt = adapter() ?: error("Bluetooth unavailable on device")
                val dev: BluetoothDevice = bt.getRemoteDevice(address)
                val sock = dev.createRfcommSocketToServiceRecord(sppUuid)
                bt.cancelDiscovery()
                sock.connect()
                socket = sock
                outStream = sock.outputStream
                _connected.value = true
                _status.value = "Bluetooth Connected (${dev.name ?: address})"

                val devName = "${Build.MANUFACTURER} ${Build.MODEL}".replace("\"", "")
                val hello = "{\"v\":1,\"type\":\"pair_req\",\"seq\":${seq.getAndIncrement()},\"ts\":${System.currentTimeMillis()},\"payload\":{\"pin\":\"BT_SPP\",\"deviceName\":\"$devName\",\"androidVersion\":\"Android ${Build.VERSION.RELEASE}\"}}"
                writeLineSafe(hello)

                startWriterLoop()
                startHeartbeatLoop()
            }.onFailure { err ->
                _connected.value = false
                _status.value = "Bluetooth Error: ${err.message ?: "Check PC Bluetooth COM port & pairing"}"
                disconnect()
            }
        }
    }

    fun sendGamepadState(state: GamepadState) {
        if (!_connected.value) return
        stateChannel.trySend(state)
    }

    private fun startWriterLoop() {
        writerJob?.cancel()
        writerJob = scope.launch(Dispatchers.IO) {
            var lastSent: GamepadState? = null
            var lastSendMs = 0L
            for (state in stateChannel) {
                if (!_connected.value) break
                val isCritical = lastSent == null ||
                    state.buttons != lastSent.buttons ||
                    (state.lx == 0f && lastSent.lx != 0f) ||
                    (state.ly == 0f && lastSent.ly != 0f) ||
                    (state.rx == 0f && lastSent.rx != 0f) ||
                    (state.ry == 0f && lastSent.ry != 0f) ||
                    (state.lt == 0f && lastSent.lt != 0f) ||
                    (state.rt == 0f && lastSent.rt != 0f)

                if (!isCritical) {
                    val elapsed = System.currentTimeMillis() - lastSendMs
                    if (elapsed < 10L) delay(10L - elapsed)
                }

                var latest = state
                while (true) {
                    val newer = stateChannel.tryReceive().getOrNull() ?: break
                    latest = newer
                }

                val pkt = "{\"v\":1,\"type\":\"input_state\",\"seq\":${seq.getAndIncrement()},\"ts\":${System.currentTimeMillis()},\"sessionToken\":\"bt_spp_session\",\"payload\":{\"buttons\":${latest.buttons},\"lx\":${latest.lx.coerceIn(-1f, 1f)},\"ly\":${latest.ly.coerceIn(-1f, 1f)},\"rx\":${latest.rx.coerceIn(-1f, 1f)},\"ry\":${latest.ry.coerceIn(-1f, 1f)},\"lt\":${latest.lt.coerceIn(0f, 1f)},\"rt\":${latest.rt.coerceIn(0f, 1f)}}}"
                writeLineSafe(pkt)
                lastSent = latest
                lastSendMs = System.currentTimeMillis()
            }
        }
    }

    private fun startHeartbeatLoop() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && _connected.value) {
                val hb = "{\"v\":1,\"type\":\"heartbeat\",\"seq\":${seq.getAndIncrement()},\"ts\":${System.currentTimeMillis()},\"sessionToken\":\"bt_spp_session\",\"payload\":{}}"
                writeLineSafe(hb)
                delay(250)
            }
        }
    }

    private fun writeLineSafe(line: String) {
        synchronized(writeLock) {
            runCatching {
                outStream?.write((line + "\n").toByteArray(Charsets.UTF_8))
                outStream?.flush()
            }.onFailure {
                _connected.value = false
                _status.value = "Bluetooth Disconnected"
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        writerJob?.cancel()
        heartbeatJob?.cancel()
        synchronized(writeLock) {
            runCatching { outStream?.close() }
            runCatching { socket?.close() }
            outStream = null
            socket = null
        }
        _connected.value = false
        _status.value = "Bluetooth Disconnected"
    }
}
