package com.example.detect_demo.data.source

import android.os.ParcelFileDescriptor
import com.example.detect_demo.data.model.WiegandCard
import java.io.File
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
                    openNode()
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
            if (n > 0) cards.tryEmit(parse(buf, n))
            if (n < 0) {
                runCatching { input.close() }
                input = null
            }
        }
        runCatching { input?.close() }
    }

    private fun openNode(): InputStream {
        val file = File(NODE)
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd)
    }

    private fun parse(buf: ByteArray, n: Int): WiegandCard {
        val bytes = buf.copyOf(n)
        val hex = bytes.joinToString(" ") { "%02X".format(it) }
        var value = 0L
        for (b in bytes) {
            value = (value shl 8) or (b.toLong() and 0xFF)
        }
        val format = when (n) {
            3 -> "韦根 26"
            4 -> "韦根 34"
            else -> "原始数据"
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
        const val NODE = "/dev/wiegand"
        const val THREAD_NAME = "wiegand-reader"
        const val RETRY_MS = 300L
    }
}
