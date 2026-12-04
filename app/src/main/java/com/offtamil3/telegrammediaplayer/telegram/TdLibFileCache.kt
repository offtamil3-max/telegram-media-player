package com.offtamil3.telegrammediaplayer.telegram

import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Downloads a file only when the user explicitly opens it in a viewer. */
internal class TdLibFileCache(private val client: TdLibReflectionClient) {
    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun downloadForViewer(fileId: Int, onResult: (Result<String>) -> Unit) {
        executor.execute {
            try {
                val started = CountDownLatch(1)
                var startError: Throwable? = null
                client.execute(
                    "DownloadFile",
                    mapOf("fileId" to fileId, "priority" to 32, "offset" to 0L, "limit" to 0L, "synchronous" to false)
                ) { result ->
                    if (result?.javaClass?.simpleName == "Error") {
                        startError = IllegalStateException(
                            "Telegram ${field(result, "code")}: ${field(result, "message")}"
                        )
                    }
                    started.countDown()
                }
                if (!started.await(15, TimeUnit.SECONDS)) throw IOException("Telegram did not accept the download request")
                startError?.let { throw it }

                val deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(10)
                while (System.nanoTime() < deadline) {
                    val file = getFile(fileId)
                    val local = field(file, "local")
                    val path = field(local, "path") as? String
                    val completed = field(local, "isDownloadingCompleted") as? Boolean ?: false
                    if (!path.isNullOrBlank() && completed) {
                        val cached = File(path)
                        if (cached.isFile && cached.length() > 0L) {
                            deliver(onResult, Result.success(cached.absolutePath))
                            return@execute
                        }
                    }
                    Thread.sleep(350)
                }
                throw IOException("Timed out while downloading this Telegram file")
            } catch (error: Throwable) {
                deliver(onResult, Result.failure(error))
            }
        }
    }

    private fun getFile(fileId: Int): Any? {
        val latch = CountDownLatch(1)
        var value: Any? = null
        var failure: Throwable? = null
        client.execute("GetFile", mapOf("fileId" to fileId)) { result ->
            if (result?.javaClass?.simpleName == "Error") {
                failure = IllegalStateException(
                    "Telegram ${field(result, "code")}: ${field(result, "message")}"
                )
            } else value = result
            latch.countDown()
        }
        if (!latch.await(12, TimeUnit.SECONDS)) throw IOException("Telegram file status request timed out")
        failure?.let { throw it }
        return value ?: throw IOException("Telegram returned no file information")
    }

    private fun field(target: Any?, name: String): Any? =
        target?.let { runCatching { it.javaClass.getField(name).get(it) }.getOrNull() }

    private fun deliver(callback: (Result<String>) -> Unit, result: Result<String>) {
        mainHandler.post { callback(result) }
    }
}
