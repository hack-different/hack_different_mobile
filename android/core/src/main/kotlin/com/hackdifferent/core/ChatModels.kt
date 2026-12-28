package com.hackdifferent.core

import com.audiencekit.ChatMessage
import com.audiencekit.ChatRoom
import com.audiencekit.ChatRosterPerson

/**
 * Identifies a live chat room on Action Cable: either a Venue (hackerspace / con venue) or a Locale.
 */
public sealed interface ChatRoomTarget {
    public val id: String
    public val recordId: String
    public val displayName: String
    public val subtitle: String?
    public val discordLink: DiscordChannelLink?

    /** The SDK's room for this target. IDs are sent lowercased, as the API stores them. */
    public val room: ChatRoom

    public data class VenueRoom(
        override val recordId: String,
        override val displayName: String,
        override val subtitle: String? = null,
        override val discordLink: DiscordChannelLink? = null,
    ) : ChatRoomTarget {
        override val id: String = "venue:$recordId"
        override val room: ChatRoom get() = ChatRoom.Venue(recordId.lowercase())
    }

    public data class LocaleRoom(
        override val recordId: String,
        override val displayName: String,
    ) : ChatRoomTarget {
        override val id: String = "locale:$recordId"
        override val subtitle: String = "Regional Hacker Chat"
        override val discordLink: DiscordChannelLink? = null
        override val room: ChatRoom get() = ChatRoom.Locale(recordId.lowercase())
    }
}

/** Who sent it, for display. */
public val ChatMessage.senderName: String get() = name ?: "Hacker"

/** What it says, for display. */
public val ChatMessage.text: String get() = body.ifBlank { message }

/** Their name, for display. */
public val ChatRosterPerson.displayName: String get() = name ?: "Hacker"

@kotlinx.serialization.Serializable
public data class TribeChannel(
    val name: String,
    val tribeId: String,
    val channel: String,
    val channelId: String,
    val roleId: String,
) {
    public val url: String get() = discord(channelId)

    public fun matches(search: String, selected: Set<String>?): Boolean =
        (selected == null || tribeId.lowercase() in selected) &&
            "$name #$channel".contains(search.trim(), ignoreCase = true)

    public companion object {
        public val commandGuide: String = discord("1559605631223079015") + "/1585198601636946110"
        public val tribeGuide: String = discord("1559622022705717300") + "/1585198604090605590"

        public fun discord(id: String): String = "https://discord.com/channels/1559605630417764485/$id"

        public val directory: List<TribeChannel> by lazy {
            val data = TribeChannel::class.java.getResourceAsStream("/TribeChannels.json")
                ?.bufferedReader()?.use { it.readText() } ?: return@lazy emptyList()
            kotlinx.serialization.json.Json.decodeFromString<List<TribeChannel>>(data)
        }
    }
}
