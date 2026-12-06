package com.muzikgroup.music.listentogether

const val MAX_CHAT_MESSAGE_LENGTH = 500

/** Client-side validation shared by Android and desktop UI before transport. */
data class SocialChatMessage(
    val id: String,
    val userId: String,
    val username: String,
    val message: String,
    val timestamp: Long,
) {
    init {
        require(id.isNotBlank() && userId.isNotBlank() && username.isNotBlank())
        require(message.isNotBlank() && message.length <= MAX_CHAT_MESSAGE_LENGTH)
    }
}

class SocialMessageBuffer(private val maxMessages: Int = 200) {
    private val messages = LinkedHashMap<String, SocialChatMessage>()

    init { require(maxMessages in 1..1000) }

    fun add(message: SocialChatMessage): List<SocialChatMessage> {
        messages.putIfAbsent(message.id, message)
        while (messages.size > maxMessages) messages.remove(messages.keys.first())
        return messages.values.sortedWith(compareBy<SocialChatMessage> { it.timestamp }.thenBy { it.id })
    }

    fun snapshot(): List<SocialChatMessage> = messages.values
        .sortedWith(compareBy<SocialChatMessage> { it.timestamp }.thenBy { it.id })
}
