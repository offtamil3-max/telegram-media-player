package com.offtamil3.telegrammediaplayer.telegram

data class CloudChat(
    val id: Long,
    val title: String,
    val lastMessage: String = "",
    val folder: String = "Private Chats"
)

data class CloudMedia(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val title: String,
    val mimeType: String,
    val size: Long,
    val isVideo: Boolean,
    val kind: String = "File"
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
                        val title = field(chat, "title") as? String ?: "Telegram chat"
                        chats.add(CloudChat(id, title, preview(field(chat, "lastMessage")), folderFor(chat, title)))
                    }
                    if (remaining.decrementAndGet() == 0) {
                        onResult(Result.success(chats.sortedWith(compareBy<CloudChat>({ folderOrder(it.folder) }, { it.title.lowercase() }))))
                    }
                }
            }
        }
    }

    /**
     * Loads chat history in pages. TDLib supplies remote file metadata first;
     * media bytes are requested later by the streaming DataSource only when played.
     */
    fun loadMessages(chatId: Long, onResult: (Result<List<CloudMedia>>) -> Unit) {
        val collected = java.util.Collections.synchronizedList(mutableListOf<CloudMedia>())
        fun page(fromMessageId: Long, pagesLeft: Int) {
            if (pagesLeft <= 0) {
                onResult(Result.success(collected.toList()))
                return
            }
            client.execute(
                "GetChatHistory",
                mapOf("chatId" to chatId, "fromMessageId" to fromMessageId, "offset" to 0, "limit" to 100, "onlyLocal" to false)
            ) { result ->
                if (isError(result)) {
                    if (collected.isEmpty()) onResult(Result.failure(error(result)))
                    else onResult(Result.success(collected.toList()))
                    return@execute
                }
                val messages = field(result, "messages") as? Array<*> ?: emptyArray<Any>()
                val pageMedia = messages.mapNotNull { parseMedia(chatId, it ?: return@mapNotNull null) }
                collected.addAll(pageMedia)
                val lastId = messages.lastOrNull()?.let { (field(it, "id") as? Number)?.toLong() } ?: 0L
                if (messages.size < 100 || lastId == 0L || lastId == fromMessageId) {
                    onResult(Result.success(collected.toList()))
                } else {
                    page(lastId, pagesLeft - 1)
                }
            }
        }
        page(0L, 20)
    }

    private fun folderFor(chat: Any, title: String): String {
        if (title.equals("Saved Messages", ignoreCase = true)) return "Saved Messages"
        val type = field(chat, "type") ?: return "Private Chats"
        return when (type.javaClass.simpleName) {
            "ChatTypePrivate" -> {
                val userId = (field(type, "userId") as? Number)?.toLong()
                val myId = (field(chat, "id") as? Number)?.toLong()
                if (title.equals("Saved Messages", true) || (userId != null && myId == userId)) "Saved Messages" else "Private Chats"
            }
            "ChatTypeBasicGroup" -> "Groups"
            "ChatTypeSupergroup" -> if (field(type, "isChannel") == true) "Channels" else "Groups"
            else -> "Private Chats"
        }
    }

    private fun parseMedia(chatId: Long, message: Any): CloudMedia? {
        val content = field(message, "content") ?: return null
        val type = content.javaClass.simpleName
        val pair: Pair<Any?, String> = when (type) {
            "MessageVideo" -> field(content, "video") to "Video"
            "MessageAnimation" -> field(content, "animation") to "Animation"
            "MessageDocument" -> field(content, "document") to "Document"
            "MessageAudio" -> field(content, "audio") to "Audio"
            "MessagePhoto" -> field(content, "photo") to "Image"
            "MessageVoiceNote" -> field(content, "voiceNote") to "Voice"
            "MessageVideoNote" -> field(content, "videoNote") to "Video"
            "MessageSticker" -> field(content, "sticker") to "Image"
            else -> return null
        }
        val mediaObject = pair.first ?: return null
        val file = when (pair.second) {
            "Video" -> field(mediaObject, "video") ?: field(mediaObject, "videoNote") ?: field(mediaObject, "sticker")
            "Animation" -> field(mediaObject, "animation")
            "Document" -> field(mediaObject, "document")
            "Audio" -> field(mediaObject, "audio")
            "Image" -> bestPhotoFile(mediaObject)
            "Voice" -> field(mediaObject, "voice")
            else -> null
        } ?: return null
        val id = (field(file, "id") as? Number)?.toInt() ?: return null
        val size = ((field(file, "size") as? Number)?.toLong()?.takeIf { it > 0L }
            ?: (field(file, "expectedSize") as? Number)?.toLong()
            ?: 0L)
        val name = (field(mediaObject, "fileName") as? String)
            ?: (field(file, "fileName") as? String)
            ?: "${pair.second} ${(field(message, "id") as? Number)?.toLong() ?: ""}"
        val declaredMime = (field(mediaObject, "mimeType") as? String)
            ?: (field(file, "mimeType") as? String)
        val extension = name.substringAfterLast('.', "").lowercase()
        val mime = declaredMime?.takeIf { it.isNotBlank() } ?: when {
            extension in setOf("mkv") -> "video/x-matroska"
            extension in setOf("mp4", "m4v", "mov") -> "video/mp4"
            extension in setOf("webm") -> "video/webm"
            extension in setOf("avi") -> "video/x-msvideo"
            extension in setOf("jpg", "jpeg") -> "image/jpeg"
            extension == "png" -> "image/png"
            extension == "webp" -> "image/webp"
            pair.second == "Video" || pair.second == "Animation" -> "video/mp4"
            pair.second == "Image" -> "image/jpeg"
            pair.second == "Audio" || pair.second == "Voice" -> "audio/*"
            else -> "application/octet-stream"
        }
        val isVideo = pair.second == "Video" || pair.second == "Animation" ||
            mime.startsWith("video/") || extension in setOf("mkv", "mp4", "m4v", "mov", "webm", "avi")
        return CloudMedia(
            chatId = chatId,
            messageId = (field(message, "id") as? Number)?.toLong() ?: 0L,
            fileId = id,
            title = name,
            mimeType = mime,
            size = size,
            isVideo = isVideo,
            kind = pair.second
        )
    }

    private fun bestPhotoFile(photo: Any): Any? {
        val sizes = field(photo, "sizes") as? Array<*> ?: return null
        return sizes.lastOrNull()?.let { field(it, "photo") }
    }

    private fun preview(message: Any?): String {
        val content = message?.let { field(it, "content") } ?: return ""
        return when (content.javaClass.simpleName) {
            "MessageText" -> field(field(content, "text"), "text") as? String ?: ""
            "MessagePhoto" -> "Photo"
            "MessageVideo" -> "Video"
            "MessageDocument" -> "Document"
            "MessageAudio" -> "Audio"
            else -> "Message"
        }
    }

    private fun folderOrder(folder: String) = when (folder) {
        "Channels" -> 0
        "Groups" -> 1
        "Private Chats" -> 2
        else -> 3
    }

    private fun create(name: String): Any =
        Class.forName("org.drinkless.tdlib.TdApi\$$name").getDeclaredConstructor().newInstance()

    private fun field(target: Any?, name: String): Any? =
        target?.let { runCatching { it.javaClass.getField(name).get(it) }.getOrNull() }

    private fun isError(value: Any?): Boolean = value?.javaClass?.simpleName == "Error"
    private fun error(value: Any?): Throwable =
        IllegalStateException("Telegram error ${field(value, "code")}: ${field(value, "message")}")
}