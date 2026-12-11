package com.example.btchess

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.concurrent.thread

@SuppressLint("MissingPermission")
class BtLink(
    private val onMessage: (String) -> Unit,
    private val onState: (String) -> Unit
) {

    private val uuid: UUID = UUID.fromString("8d2c5e4a-3b1f-4c7e-9a60-5f1d2b7c9e11")
    private val writer = Executors.newSingleThreadExecutor()

    private var server: BluetoothServerSocket? = null
    private var socket: BluetoothSocket? = null

    @Volatile
    private var out: OutputStream? = null

    @Volatile
    private var closed = false

    fun host(adapter: BluetoothAdapter) {
        thread {
            try {
                val srv = adapter.listenUsingRfcommWithServiceRecord("BtChess", uuid)
                server = srv
                val s = srv.accept()
                srv.close()
                attach(s)
            } catch (e: Exception) {
                if (!closed) onState("Ошибка: ${e.message}")
            }
        }
    }

    fun connect(adapter: BluetoothAdapter, device: BluetoothDevice) {
        thread {
            try {
                // ВАЖНО: cancelDiscovery() здесь не вызываем — на Android 12+
                // он требует разрешение BLUETOOTH_SCAN и роняет приложение.
                val s = device.createRfcommSocketToServiceRecord(uuid)
                socket = s
                s.connect()
                attach(s)
            } catch (e: Exception) {
                if (!closed) {
                    onState(
                        "Не удалось подключиться. На втором телефоне должна быть нажата «Создать игру». (" +
                            (e.message ?: "ошибка") + ")"
                    )
                }
            }
        }
    }

    private fun attach(s: BluetoothSocket) {
        socket = s
        out = s.outputStream
        onState("connected")
        try {
            val reader = BufferedReader(InputStreamReader(s.inputStream))
            while (true) {
                val line = reader.readLine() ?: break
                if (!closed) onMessage(line)
            }
        } catch (e: IOException) {
            // связь оборвана
        }
        if (!closed) onState("disconnected")
    }

    fun send(line: String) {
        try {
            writer.execute {
                try {
                    out?.write((line + "\n").toByteArray())
                    out?.flush()
                } catch (e: IOException) {
                    // придёт disconnected
                }
            }
        } catch (e: Exception) {
            // канал уже закрыт
        }
    }

    fun close() {
        closed = true
        try {
            server?.close()
        } catch (e: Exception) {
        }
        try {
            socket?.close()
        } catch (e: Exception) {
        }
        try {
            writer.shutdown()
        } catch (e: Exception) {
        }
    }
}
