package com.FaceVerifyAP1.data.source

import android.util.Log
import com.FaceVerifyAP1.data.model.WiegandCard
import java.io.FileInputStream
import java.io.InputStream
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class WiegandLocalDataSource {
    private val cards = MutableSharedFlow<WiegandCard>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val lock = Any()
    private var reader: Thread? = null

    fun start() {
        synchronized(lock) {
            if (reader?.isAlive == true) return
            reader = Thread(::readLoop, THREAD_NAME).apply {
                isDaemon = true
                start()
            }
        }
    }

    fun observe(): Flow<WiegandCard> = cards.asSharedFlow()

    private fun readLoop() {
        val buf = ByteArray(16)
        var input: InputStream? = null
        while (!Thread.currentThread().isInterrupted) {
            if (input == null) {
                input = try {
                    FileInputStream(NODE)
                } catch (_: Exception) {
                    sleepRetry()
                    null
                }
                continue
            }
            val n = try {
                input.read(buf)
            } catch (_: Exception) {
                runCatching { input.close() }
                input = null
                sleepRetry()
                continue
            }
            if (n > 0) {
                val card = parse(buf, n) ?: continue
                Log.e(TAG, "刷到卡 卡号=${card.decimal}")
                cards.tryEmit(card)
            }
        }
        runCatching { input?.close() }
    }

    private fun parse(buf: ByteArray, n: Int): WiegandCard? {
        val format = when (n) {
            WG26_BYTES -> "韦根 26"
            WG34_BYTES -> "韦根 34"
            else -> return null
        }
        val bytes = buf.copyOf(n)
        val hex = bytes.joinToString(" ") { "%02X".format(it) }
        var value = 0L
        for (b in bytes) {
            value = (value shl 8) or (b.toLong() and 0xFF)
        }
        return WiegandCard(
            hex = hex,
            decimal = value.toString(),
            byteCount = n,
            format = format,
        )
    }

    private fun sleepRetry() {
        try {
            Thread.sleep(RETRY_MS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private companion object {
        const val TAG = "WiegandCard"
        const val NODE = "/dev/wiegand"
        const val THREAD_NAME = "wiegand-reader"
        const val RETRY_MS = 300L
        const val WG26_BYTES = 3
        const val WG34_BYTES = 4
    }
}
