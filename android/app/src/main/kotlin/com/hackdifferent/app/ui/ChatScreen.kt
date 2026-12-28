package com.hackdifferent.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import com.hackdifferent.core.TribeChannel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.audiencekit.ChatMessage
import com.audiencekit.ReportCopy
import com.hackdifferent.app.ChatConnectionStatus
import com.hackdifferent.app.ChatRoomController
import com.hackdifferent.app.HackDifferentAppState
import com.hackdifferent.core.ChatRoomTarget
import com.hackdifferent.core.SpaceCategory
import com.hackdifferent.core.senderName
import com.hackdifferent.core.text

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(appState: HackDifferentAppState) {
    var query by rememberSaveable { mutableStateOf("") }
    val activeRoom = appState.activeChatRoom
    if (activeRoom != null) {
        RoomChatView(
            room = activeRoom,
            appState = appState,
            onBack = { appState.activeChatRoom = null },
        )
        return
    }

    val context = LocalContext.current
    val userId = appState.currentUser?.id
    var mineOnly by remember(userId) { mutableStateOf(false) }
    var selected by remember(userId) { mutableStateOf<Set<String>?>(null) }
    var loadFailed by remember(userId) { mutableStateOf(false) }
    LaunchedEffect(userId, mineOnly) {
        if (!mineOnly || userId == null) return@LaunchedEffect
        selected = null
        loadFailed = false
        try {
            selected = appState.client.tribes().mine.map { it.tag.id.lowercase() }.toSet()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            loadFailed = true
        }
    }
    val search = query.trim()
    fun matches(value: String) = value.contains(search, ignoreCase = true)
    val topics = TribeChannel.directory.filter { it.matches(search, if (mineOnly) selected else null) }
    val eventRooms = if (search.isEmpty()) emptyList() else appState.events.mapNotNull { event ->
        val venue = event.venue ?: return@mapNotNull null
        if (!matches(event.name)) return@mapNotNull null
        ChatRoomTarget.VenueRoom(venue.id, venue.name, event.name, event.discordLink)
    }.distinctBy { it.id }
    val events = appState.events.mapNotNull { it.discordLink }
        .filter { matches(it.title) && it.webUrl.matches(Regex("https://(www[.])?discord[.](gg|com)/.+", RegexOption.IGNORE_CASE)) }
        .distinctBy { it.id }
    val venues = appState.venues.filter {
        matches(listOfNotNull(it.name, it.locale.name, it.locale.label).joinToString(" "))
    }
    val locales = appState.locales.filter {
        matches((listOfNotNull(it.name, it.label) + it.cityNames.orEmpty()).joinToString(" "))
    }
    fun open(url: String) = appState.openExternalUrl(context, url)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Chat") })
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = appState.isLoadingDirectory,
            onRefresh = { appState.refreshAll() },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Tribes, events, venues or cities") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (search.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Hack Different on Discord", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Try /help for a walkthrough and /rules for guidelines. Use /whatis privately or /wtfis to share. " +
                                        "Report a message with /report in its channel. Reviewers can see who reported it.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedButton(onClick = { open(TribeChannel.discord("1559605631223079015")) }) {
                                    Text("Open #general")
                                }
                                TextButton(onClick = { open(TribeChannel.commandGuide) }) { Text("Pinned command guide") }
                                Row {
                                    TextButton(onClick = { open("https://discord.gg/nUZC4aCM9r") }) { Text("Join server") }
                                    TextButton(onClick = { open(TribeChannel.discord("1559621020237832314")) }) { Text("Rules") }
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Tribes on Discord", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Public to the server. Filtering here doesn’t assign a Discord role.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { open(TribeChannel.tribeGuide) }) { Text("Pinned tribe directory") }
                    if (userId != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = mineOnly, onCheckedChange = { mineOnly = it })
                            Text("My tribes only")
                        }
                    }
                }
                if (mineOnly && selected == null) {
                    item { Text(if (loadFailed) "Couldn’t load your tribes. Turn the filter off and on to retry." else "Loading tribes…") }
                } else if (topics.isEmpty()) {
                    item { Text("No matching tribe channels.") }
                } else {
                    items(topics, key = { it.tribeId }) { topic ->
                        ChatRoomRow(topic.name, "#" + topic.channel + " · Discord") { open(topic.url) }
                    }
                }
                if (eventRooms.isNotEmpty()) {
                    item { Text("Event venue chats", style = MaterialTheme.typography.titleMedium) }
                    items(eventRooms, key = { "event-" + it.id }) { room ->
                        ChatRoomRow(room.subtitle ?: room.displayName, room.displayName) { appState.activeChatRoom = room }
                    }
                }
                if (events.isNotEmpty()) {
                    item { Text("Event Discords", style = MaterialTheme.typography.titleMedium) }
                    items(events, key = { it.id }) { event ->
                        ChatRoomRow(event.title, event.subtitle) { open(event.webUrl) }
                    }
                }

                if (locales.isNotEmpty()) {
                    item {
                        Text(
                            text = "Regional Hacker Chats",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(locales, key = { "locale-${it.id}" }) { locale ->
                        val name = locale.name ?: locale.label ?: "Regional Chat"
                        ChatRoomRow(
                            title = name,
                            subtitle = "Regional Hacker Chat",
                            onClick = {
                                appState.activeChatRoom = ChatRoomTarget.LocaleRoom(
                                    recordId = locale.id,
                                    displayName = name,
                                )
                            },
                        )
                    }
                }

                if (venues.isNotEmpty()) {
                    item {
                        Text(
                            text = "Hackerspace & Con Venue Rooms",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(venues, key = { "venue-${it.id}" }) { venue ->
                        val category = SpaceCategory.classify(venue.tags, venue.name)
                        ChatRoomRow(
                            title = venue.name,
                            subtitle = "${category.label}${venue.locale.name?.let { " • $it" }.orEmpty()}",
                            onClick = {
                                appState.activeChatRoom = ChatRoomTarget.VenueRoom(
                                    recordId = venue.id,
                                    displayName = venue.name,
                                    subtitle = venue.location?.address,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRoomRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomChatView(
    room: ChatRoomTarget,
    appState: HackDifferentAppState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val controller = remember(room.id, appState.currentUser?.id) {
        ChatRoomController(
            room = room,
            cable = appState.cable,
            client = appState.client,
            scope = appState.scope,
        )
    }
    BackHandler(onBack = onBack)
    var draft by remember(room.id, appState.currentUser?.id) { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(controller.messages.lastOrNull()?.id) {
        val last = controller.messages.lastIndex
        val visible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
        if (last >= 0 && (visible == null || visible >= last - 1 ||
                (appState.currentUser != null && controller.messages.last().userId == appState.currentUser?.id))) {
            listState.scrollToItem(last)
        }
    }
    var reporting by remember { mutableStateOf<ChatMessage?>(null) }
    var blocking by remember { mutableStateOf<ChatMessage?>(null) }
    var showingRoster by remember { mutableStateOf(false) }

    DisposableEffect(controller) {
        controller.connect(watch = true)
        onDispose { controller.disconnect() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(room.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = when (val st = controller.status) {
                                ChatConnectionStatus.Connecting -> "Connecting…"
                                ChatConnectionStatus.Connected -> "${controller.participants.size} online"
                                ChatConnectionStatus.OutOfRange -> "Watching (out of range)"
                                is ChatConnectionStatus.NotPresent -> "Presence required"
                                is ChatConnectionStatus.Disconnected -> if (st.reconnecting) "Reconnecting…" else "Disconnected"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showingRoster = true }) {
                        Icon(Icons.Default.Group, contentDescription = "In room now")
                    }
                    room.discordLink?.let { discord ->
                        IconButton(onClick = { appState.openExternalUrl(context, discord.webUrl) }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Discord")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            controller.pinnedMessage?.let { pinned ->
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = pinned.text,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            (controller.status as? ChatConnectionStatus.NotPresent)?.let { notPresent ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = notPresent.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(controller.messages, key = { it.id }) { msg ->
                    val isMine = msg.userId != null && msg.userId == appState.currentUser?.id
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (isMine) {
                                IconButton(onClick = { controller.deleteOwnMessage(msg) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete message")
                                }
                            } else {
                                MessageActions(
                                    canBlock = msg.userId != null,
                                    onReport = { reporting = msg },
                                    onBlock = { blocking = msg },
                                )
                            }
                        }
                    }
                }
            }

            controller.notice?.let { notice ->
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { controller.notice = null },
                )
            }

            controller.sendError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (controller.status == ChatConnectionStatus.Disconnected(false)) {
                TextButton(onClick = { controller.connect(watch = true) }) { Text("Reconnect") }
            } else if (controller.isReadOnly) {
                HorizontalDivider()
                ReplyOnDiscord(
                    roomName = room.displayName,
                    replyUrl = controller.replyUrl ?: room.discordLink?.webUrl,
                    onOpen = { appState.openExternalUrl(context, it) },
                )
            } else if (controller.canPost) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Message ${room.displayName}…") },
                        maxLines = 4,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val toSend = draft
                            controller.sendMessage(toSend) {
                                if (draft == toSend) draft = ""
                            }
                        },
                        enabled = draft.isNotBlank() && !controller.isSending,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    if (showingRoster) {
        RoomRoster(controller = controller, onDismiss = { showingRoster = false })
    }

    reporting?.let { message ->
        ReportMessageDialog(
            canBlock = message.userId != null,
            onDismiss = { reporting = null },
            onReport = { reason, block ->
                reporting = null
                controller.reportMessage(message, reason, block)
            },
        )
    }

    blocking?.let { message ->
        AlertDialog(
            onDismissRequest = { blocking = null },
            title = { Text(ReportCopy.BLOCK_TITLE) },
            // The SDK's copy promises unblocking later, which this app has no screen for yet (same as iOS).
            text = { Text("You'll stop seeing each other's messages.") },
            confirmButton = {
                TextButton(onClick = {
                    blocking = null
                    controller.blockSender(message)
                }) { Text(ReportCopy.BLOCK_PERSON) }
            },
            dismissButton = { TextButton(onClick = { blocking = null }) { Text("Cancel") } },
        )
    }
}

/** Report and block for someone else's message (Google Play's user-generated content policy). */
@Composable
private fun MessageActions(canBlock: Boolean, onReport: () -> Unit, onBlock: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Message options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(ReportCopy.REPORT_MESSAGE) },
                onClick = {
                    expanded = false
                    onReport()
                },
            )
            if (canBlock) {
                DropdownMenuItem(
                    text = { Text(ReportCopy.BLOCK_PERSON) },
                    onClick = {
                        expanded = false
                        onBlock()
                    },
                )
            }
        }
    }
}

@Composable
private fun ReportMessageDialog(canBlock: Boolean, onDismiss: () -> Unit, onReport: (String?, Boolean) -> Unit) {
    var reason by remember { mutableStateOf<String?>(null) }
    var alsoBlock by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ReportCopy.REPORT_TITLE) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(ReportCopy.REPORT_DETAIL, style = MaterialTheme.typography.bodyMedium)
                ReportCopy.REASONS.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { reason = option },
                    ) {
                        RadioButton(selected = reason == option, onClick = { reason = option })
                        Text(option)
                    }
                }
                if (canBlock) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoBlock = !alsoBlock },
                    ) {
                        Checkbox(checked = alsoBlock, onCheckedChange = { alsoBlock = it })
                        Text(ReportCopy.ALSO_BLOCK)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onReport(reason, alsoBlock) }) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** In a room that mirrors Discord: where to reply, since sending from here can't work. */
@Composable
private fun ReplyOnDiscord(roomName: String, replyUrl: String?, onOpen: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        replyUrl?.let { url ->
            Button(onClick = { onOpen(url) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text("Reply on Discord")
            }
        }
        Text(
            text = "This room mirrors $roomName's Discord channel. Read and report here; replies happen on Discord.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Who's in the room now (iOS's Room Roster sheet). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomRoster(controller: ChatRoomController, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "In Room Now (${controller.participants.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            if (controller.participants.isEmpty()) {
                Text(
                    text = "No one else is currently visible in this room.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            controller.participants.forEach { person ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(person.name ?: "Someone", style = MaterialTheme.typography.bodyLarge)
                    if (person.friend) {
                        Text("Friend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
