package com.offtamil3.telegrammediaplayer.telegram

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

/**
 * Reads bounded byte ranges from TDLib's cloud file cache. Only a small window is
 * requested at a time; this is not a whole-file download implementation.
 */
internal interface TdLibRangeReader {
    @Throws(IOException::class)
    fun readRange(fileId: Int, offset: Long, length: Int): ByteArray
    fun cancel(fileId: Int)
}

internal class TdLibStreamingDataSource(
    private val fileId: Int,
    private val fileSize: Long,
    private val rangeReader: TdLibRangeReader
) : BaseDataSource(true) {
    private var position = 0L
    private var remaining = C.LENGTH_UNSET.toLong()
    private var opened = false
    private val closed = AtomicBoolean(false)
    private var uri: Uri? = null

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        position = dataSpec.position
        if (position < 0 || position > fileSize) throw IOException("Invalid media position")
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
            fileSize - position
        } else min(dataSpec.length, fileSize - position)
        uri = dataSpec.uri
        opened = true
        closed.set(false)
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!opened || closed.get()) throw IOException("Streaming source is closed")
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val wanted = min(min(length.toLong(), remaining), MAX_RANGE_BYTES.toLong()).toInt()
        val bytes = rangeReader.readRange(fileId, position, wanted)
        if (bytes.isEmpty()) return C.RESULT_END_OF_INPUT
        val count = min(bytes.size, wanted)
        bytes.copyInto(buffer, offset, 0, count)
        position += count
        if (remaining != C.LENGTH_UNSET.toLong()) remaining -= count
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        if (opened) {
            opened = false
            rangeReader.cancel(fileId)
            uri = null
            transferEnded()
        }
    }

    companion object {
        private const val MAX_RANGE_BYTES = 512 * 1024
    }
}

internal class TdLibStreamingDataSourceFactory(
    private val fileId: Int,
    private val fileSize: Long,
    private val reader: TdLibRangeReader
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        TdLibStreamingDataSource(fileId, fileSize, reader)
}

/**
 * Uses TDLib's offset/limit downloadFile API and reads only the requested range
 * from TDLib's private cache after update state reports that range is available.
 */
internal class TdLibReflectionRangeReader(
    private val client: TdLibReflectionClient
) : TdLibRangeReader {
    @Volatile private var activeFileId: Int? = null

    override fun readRange(fileId: Int, offset: Long, length: Int): ByteArray {
        if (length <= 0) return ByteArray(0)
        activeFileId = fileId
        client.execute(
            "DownloadFile",
            mapOf("fileId" to fileId, "priority" to 32, "offset" to offset, "limit" to length.toLong(), "synchronous" to false)
        )
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45)
        while (System.nanoTime() < deadline) {
            val file = requestFile(fileId)
            val local = file?.let { field(it, "local") }
            val path = local?.let { field(it, "path") as? String }.orEmpty()
            val start = (local?.let { field(it, "downloadOffset") } as? Number)?.toLong() ?: 0L
            val prefix = (local?.let { field(it, "downloadedPrefixSize") } as? Number)?.toLong() ?: 0L
            if (path.isNotBlank() && offset >= start && offset + length <= start + prefix) {
                try {
                    java.io.RandomAccessFile(path, "r").use { raf ->
                        raf.seek(offset)
                        val result = ByteArray(length)
                        raf.readFully(result)
                        return result
                    }
                } catch (e: Exception) {
                    throw IOException("Unable to read TDLib streaming cache", e)
                }
            }
            Thread.sleep(180)
        }
        throw IOException("Timed out waiting for Telegram streaming data")
    }

    override fun cancel(fileId: Int) {
        if (activeFileId == fileId) {
            client.execute("CancelDownloadFile", mapOf("fileId" to fileId, "onlyIfPending" to false))
            activeFileId = null
        }
    }

    private fun requestFile(fileId: Int): Any? {
        val latch = CountDownLatch(1)
        var result: Any? = null
        client.execute("GetFile", mapOf("fileId" to fileId)) {
            if (it?.javaClass?.simpleName != "Error") result = it
            latch.countDown()
        }
        if (!latch.await(8, TimeUnit.SECONDS)) throw IOException("TDLib GetFile request timed out")
        return result
    }

    private fun field(target: Any, name: String): Any? =
        runCatching { target.javaClass.getField(name).get(target) }.getOrNull()
}
