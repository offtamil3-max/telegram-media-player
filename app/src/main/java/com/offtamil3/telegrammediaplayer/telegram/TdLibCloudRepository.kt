package com.offtamil3.telegrammediaplayer.telegram

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal data class CloudChat(val id: Long, val title: String, val lastMessage: String = "")
internal data class CloudMedia(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val title: String,
    val mimeType: String,
    val size: Long,
    val isVideo: Boolean
)

internal class TdLibCloudRepository(private val client: TdLibReflectionClient) {
    fun loadChats(onResult: (Result<List<CloudChat>>) -> Unit) {
        client.execute("GetChats", mapOf("chatList" to create("ChatListMain"), "limit" to 100)) { result ->
            if (isError(result)) return@execute onResult(Result.failure(error(result)))
            val ids = field(result, "chatIds") as? LongArray ?: longArrayOf()
            if (ids.isEmpty()) return@execute onResult(Result.success(emptyList()))
            val chats = java.util.Collections.synchronizedList(mutableListOf<CloudChat>())
            val remaining = java.util.concurrent.atomic.AtomicInteger(ids.size)
            ids.forEach { id ->
                client.execute("GetChat", mapOf("chatId" to id)) { chat ->
                    if (!isError(chat) && chat != null) {
                        chats.add(CloudChat(
                            id,
                            field(chat, "title") as? String ?: "Telegram chat",
                            preview(field(chat, "lastMessage"))
                        ))
                    }
                    if (remaining.decrementAndGet() == 0) {
                        onResult(Result.success(chats.sortedBy { it.title.lowercase() }))
                    }
                }
            }
        }
    }

    fun loadMessages(chatId: Long, onResult: (Result<List<CloudMedia>>) -> Unit) {
        client.execute(
            "GetChatHistory",
            mapOf("chatId" to chatId, "fromMessageId" to 0L, "offset" to 0, "limit" to 80, "onlyLocal" to false)
        ) { result ->
            if (isError(result)) return@execute onResult(Result.failure(error(result)))
            val messages = field(result, "messages") as? Array<*> ?: emptyArray<Any>()
            val media = messages.mapNotNull { parseMedia(chatId, it ?: return@mapNotNull null) }
            onResult(Result.success(media))
        }
    }

    private fun parseMedia(chatId: Long, message: Any): CloudMedia? {
        val content = field(message, "content") ?: return null
        val type = content.javaClass.simpleName
        val file = when (type) {
            "MessageVideo" -> field(field(content, "video") ?: return null, "video")
            "MessageAnimation" -> field(field(content, "animation") ?: return null, "animation")
            "MessageDocument" -> field(field(content, "document") ?: return null, "document")
            "MessageAudio" -> field(field(content, "audio") ?: return null, "audio")
            else -> return null
        } ?: return null
        val id = (field(file, "id") as? Number)?.toInt() ?: return null
        val size = (field(file, "size") as? Number)?.toLong() ?: 0L
        val mime = field(file, "mimeType") as? String ?: "application/octet-stream"
        val name = field(file, "fileName") as? String ?: type.removePrefix("Message")
        val isVideo = type == "MessageVideo" || type == "MessageAnimation"
        return CloudMedia(
            chatId,
            (field(message, "id") as? Number)?.toLong() ?: 0L,
            id,
            name,
            mime,
            size,
            isVideo
        )
    }

    private fun preview(message: Any?): String {
        val content = message?.let { field(it, "content") } ?: return ""
        return when (content.javaClass.simpleName) {
            "MessageText" -> field(field(content, "text") ?: return "", "text") as? String ?: ""
            "MessagePhoto" -> "Photo"
            "MessageVideo" -> "Video"
            "MessageDocument" -> "Document"
            else -> "Message"
        }
    }

    private fun create(name: String): Any =
        Class.forName("org.drinkless.tdlib.TdApi\$$name").getDeclaredConstructor().newInstance()

    private fun field(target: Any?, name: String): Any? =
        target?.let { runCatching { it.javaClass.getField(name).get(it) }.getOrNull() }

    private fun isError(value: Any?): Boolean = value?.javaClass?.simpleName == "Error"
    private fun error(value: Any?): Throwable =
        IllegalStateException("Telegram error ${field(value, "code")}: ${field(value, "message")}")
}
