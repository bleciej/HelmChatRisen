package dev.communicator.helmchatrisen.ui.home

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.communicator.helmchatrisen.R
import dev.communicator.helmchatrisen.data.AppLanguage
import dev.communicator.helmchatrisen.data.RecentRoom
import dev.communicator.helmchatrisen.data.canonicalServerKey
import dev.communicator.helmchatrisen.data.normalizeServerListEntry
import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.ui.theme.HelmChatRisenTheme
import dev.communicator.helmchatrisen.ui.theme.MotorcyclePrimary
import dev.communicator.helmchatrisen.ui.theme.MotorcycleSecondary
import androidx.core.content.edit

/**
 * Motorcycle-optimized join screen.
 *
 * All controls are intentionally large and high-contrast so they can be operated
 * with riding gloves. The form is stateless; state is provided by [HomeViewModel].
 */
@SuppressLint("BatteryLife", "UseKtx")
@Composable
fun HomeScreen(
    state: HomeUiState,
    recentRooms: List<RecentRoom>,
    onRoomNameChange: (String) -> Unit,
    onGenerateRoomName: () -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onUseCustomServerChange: (Boolean) -> Unit,
    onServerSelected: (JitsiServer) -> Unit = {},
    onServerAdded: (String) -> Unit = {},
    onServerRemoved: (JitsiServer) -> Unit = {},
    onCustomServerUrlChange: (String) -> Unit,
    onJwtTokenChange: (String) -> Unit,
    onRecentRoomSelected: (RecentRoom) -> Unit,
    onRecentRoomDelete: (RecentRoom) -> Unit,
    onClearRecentRooms: () -> Unit,
    onHostSetup: () -> Unit,
    onJoinCall: () -> Unit,
    onInvite: () -> Unit,
    currentLanguageTag: String? = null,
    onLanguageSelected: (String?) -> Unit = {},
    @SuppressLint("ModifierParameter") modifier: Modifier = Modifier,
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showAppInfoDialog by remember { mutableStateOf(false) }
    var showAddServerDialog by remember { mutableStateOf(false) }

    val context: Context = LocalContext.current
    LaunchedEffect(Unit) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (powerManager != null && !powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
            val prefs = context.getSharedPreferences("helmchat_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("battery_optimization_requested", false)) {
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                    )
                } catch (_: Exception) {
                    // Ignore if the system cannot handle the request.
                }
                prefs.edit { putBoolean("battery_optimization_requested", true) }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val horizontalPadding = if (maxWidth >= 600.dp) 48.dp else 20.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned top bar: absolute edges keep info physically left and language physically
            // right even when the system uses an RTL locale.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = horizontalPadding, vertical = 4.dp),
            ) {
                IconButton(
                    onClick = { showAppInfoDialog = true },
                    modifier = Modifier
                        .align(AbsoluteAlignment.CenterLeft)
                        .size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.app_info_button),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(
                    onClick = { showLanguageDialog = true },
                    modifier = Modifier
                        .align(AbsoluteAlignment.CenterRight)
                        .size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = stringResource(R.string.language_button),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = horizontalPadding, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HomeHeader()
                    if (recentRooms.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        RecentRoomsSection(
                            rooms = recentRooms,
                            onSelect = onRecentRoomSelected,
                            onDelete = onRecentRoomDelete,
                            onClear = onClearRecentRooms,
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    JoinCard(
                        state = state,
                        onRoomNameChange = onRoomNameChange,
                        onGenerateRoomName = onGenerateRoomName,
                        onDisplayNameChange = onDisplayNameChange,
                        onUseCustomServerChange = onUseCustomServerChange,
                        onServerSelected = onServerSelected,
                        onAddServer = { showAddServerDialog = true },
                        onServerRemoved = onServerRemoved,
                        onCustomServerUrlChange = onCustomServerUrlChange,
                        onJwtTokenChange = onJwtTokenChange,
                        onHostSetup = onHostSetup,
                        onJoinCall = onJoinCall,
                        onInvite = onInvite,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.home_join_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguageDialog(
            currentTag = currentLanguageTag,
            onSelect = {
                showLanguageDialog = false
                onLanguageSelected(it)
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showAppInfoDialog) {
        AppInfoDialog(onDismiss = { showAppInfoDialog = false })
    }

    if (showAddServerDialog) {
        AddServerDialog(
            existingServers = state.servers,
            onAdd = { url ->
                showAddServerDialog = false
                onServerAdded(url)
            },
            onDismiss = { showAddServerDialog = false },
        )
    }
}

/**
 * Language picker. Options show each language in its own name so a rider can find their
 * language even when the app is currently displayed in a different one.
 */
@Composable
private fun LanguageDialog(
    currentTag: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LanguageOption(
                    flag = AppLanguage.SYSTEM_FLAG,
                    label = stringResource(R.string.language_system),
                    selected = currentTag == null,
                    onClick = { onSelect(null) },
                )
                AppLanguage.supportedTags.forEach { tag ->
                    LanguageOption(
                        flag = AppLanguage.nativeFlags[tag].orEmpty(),
                        label = AppLanguage.nativeNames[tag] ?: tag,
                        selected = currentTag?.startsWith(tag) == true,
                        onClick = { onSelect(tag) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.language_close))
            }
        },
    )
}

@Composable
private fun LanguageOption(
    flag: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MotorcyclePrimary.copy(alpha = 0.14f) else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(8.dp))
            Text(
                text = flag,
                fontSize = 22.sp,
                // Flags are decorative; TalkBack should read the language name only.
                modifier = Modifier.clearAndSetSemantics {},
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun HomeHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.size(96.dp),
            shape = CircleShape,
            color = Color(0xFF090B0E),
            border = BorderStroke(2.dp, MotorcyclePrimary.copy(alpha = 0.5f)),
        ) {
            Image(
                painter = painterResource(R.drawable.helmchat_logo),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        AudioOnlyBadge()
    }
}

@Composable
private fun AudioOnlyBadge() {
    Surface(
        shape = CircleShape,
        color = MotorcycleSecondary.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MotorcycleSecondary.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = null,
                tint = MotorcycleSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.home_mode_badge),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MotorcycleSecondary,
            )
        }
    }
}

@Composable
private fun RecentRoomsSection(
    rooms: List<RecentRoom>,
    onSelect: (RecentRoom) -> Unit,
    onDelete: (RecentRoom) -> Unit,
    onClear: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel(
                    icon = Icons.Filled.History,
                    text = stringResource(R.string.home_recent_section),
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_clear),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            rooms.forEachIndexed { index, room ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                    )
                }
                RecentRoomRow(
                    room = room,
                    onSelect = { onSelect(room) },
                    onDelete = { onDelete(room) },
                )
            }
        }
    }
}

@Composable
private fun RecentRoomRow(
    room: RecentRoom,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Groups,
                contentDescription = null,
                tint = MotorcyclePrimary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.roomName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = serverHost(room.serverUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(
                        R.string.home_recent_delete,
                        room.roomName,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun serverHost(serverUrl: String): String {
    return serverUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .trimEnd('/')
}

/**
 * Drop-down with the curated and rider-added Jitsi servers. Rows are intentionally tall (76 dp)
 * and show a short description so the choice can be made with gloves on. Every row has a remove
 * action, and the menu ends with an "Add server" entry.
 *
 * @param servers the selectable servers.
 * @param selected the currently selected server.
 * @param onSelect picks a server.
 * @param onRemove removes a server from the stored list.
 * @param onAdd opens the add-server dialog.
 */
@Composable
private fun ServerPicker(
    servers: List<JitsiServer>,
    selected: JitsiServer,
    onSelect: (JitsiServer) -> Unit,
    onRemove: (JitsiServer) -> Unit,
    onAdd: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedEntry = servers.firstOrNull {
        it.url.equals(selected.url, ignoreCase = true)
    }

    Box {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Dns,
                    contentDescription = null,
                    tint = MotorcyclePrimary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedEntry?.host ?: stringResource(R.string.home_server_none),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = selectedEntry?.let { serverDescription(it) }
                            ?: stringResource(R.string.home_server_none_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            servers.forEach { server ->
                DropdownMenuItem(
                    modifier = Modifier.heightIn(min = 76.dp),
                    text = {
                        Column {
                            Text(
                                text = server.host,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (server.url == selectedEntry?.url) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                            )
                            Text(
                                text = serverDescription(server),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(server)
                    },
                    leadingIcon = if (server.url == selectedEntry?.url) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MotorcyclePrimary,
                            )
                        }
                    } else {
                        null
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { onRemove(server) },
                            modifier = Modifier.size(56.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = stringResource(
                                    R.string.home_server_remove,
                                    server.host,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            }

            if (servers.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                )
            }

            DropdownMenuItem(
                modifier = Modifier.heightIn(min = 64.dp),
                text = {
                    Text(
                        text = stringResource(R.string.home_server_add),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MotorcyclePrimary,
                    )
                },
                onClick = {
                    expanded = false
                    onAdd()
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = MotorcyclePrimary,
                    )
                },
            )
        }
    }
}

/**
 * Resolves the short description shown for [server].
 *
 * @param server the server to describe.
 * @return the translated preset description, or the generic rider-added description.
 */
@Composable
private fun serverDescription(server: JitsiServer): String =
    server.descriptionRes?.let { stringResource(it) }
        ?: stringResource(R.string.home_server_added_description)

/**
 * Dialog for adding a Jitsi server to the stored picker list.
 *
 * The confirmation button stays disabled until the text resolves to a valid URL that is not
 * already visible in [existingServers].
 *
 * @param existingServers the servers currently shown in the picker.
 * @param onAdd stores the normalized URL.
 * @param onDismiss closes the dialog without adding anything.
 */
@Composable
private fun AddServerDialog(
    existingServers: List<JitsiServer>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember { mutableStateOf("") }
    val normalized = normalizeServerListEntry(url)
    val duplicate = normalized != null && existingServers.any {
        canonicalServerKey(it.url) == canonicalServerKey(normalized)
    }
    val showError = url.isNotBlank() && (normalized == null || duplicate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_server_add_title)) },
        text = {
            Column {
                Text(stringResource(R.string.home_server_add_body))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.home_server_custom_label)) },
                    placeholder = { Text(stringResource(R.string.home_server_custom_support)) },
                    singleLine = true,
                    isError = showError,
                    supportingText = {
                        when {
                            normalized == null && url.isNotBlank() -> {
                                Text(stringResource(R.string.home_server_invalid))
                            }
                            duplicate -> {
                                Text(stringResource(R.string.home_server_duplicate))
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { normalized?.let(onAdd) },
                enabled = normalized != null && !duplicate,
            ) {
                Text(stringResource(R.string.home_server_add_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.home_server_add_cancel))
            }
        },
    )
}

@Composable
private fun JoinCard(
    state: HomeUiState,
    onRoomNameChange: (String) -> Unit,
    onGenerateRoomName: () -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onUseCustomServerChange: (Boolean) -> Unit,
    onServerSelected: (JitsiServer) -> Unit,
    onAddServer: () -> Unit,
    onServerRemoved: (JitsiServer) -> Unit,
    onCustomServerUrlChange: (String) -> Unit,
    onJwtTokenChange: (String) -> Unit,
    onHostSetup: () -> Unit,
    onJoinCall: () -> Unit,
    onInvite: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            SectionLabel(
                icon = Icons.Filled.Groups,
                text = stringResource(R.string.home_room_section),
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.roomName,
                onValueChange = onRoomNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.home_room_label)) },
                placeholder = { Text(stringResource(R.string.home_room_placeholder)) },
                trailingIcon = {
                    IconButton(
                        onClick = onGenerateRoomName,
                        modifier = Modifier.size(56.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Casino,
                            contentDescription = stringResource(R.string.home_generate_room_name),
                            tint = MotorcyclePrimary,
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = state.displayName,
                onValueChange = onDisplayNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.home_display_name_label)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Spacer(Modifier.height(20.dp))

            SectionLabel(
                icon = Icons.Filled.Dns,
                text = stringResource(R.string.home_server_section),
            )
            Spacer(Modifier.height(12.dp))

            ServerPicker(
                servers = state.servers,
                selected = state.selectedServer,
                onSelect = onServerSelected,
                onRemove = onServerRemoved,
                onAdd = onAddServer,
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_server_custom_switch),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(16.dp))
                Switch(
                    checked = state.useCustomServer,
                    onCheckedChange = onUseCustomServerChange,
                )
            }

            AnimatedVisibility(visible = state.useCustomServer) {
                Column {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.customServerUrl,
                        onValueChange = onCustomServerUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.home_server_custom_label)) },
                        placeholder = { Text(stringResource(R.string.home_server_custom_support)) },
                        singleLine = true,
                        isError = !state.isServerUrlValid,
                        supportingText = {
                            if (!state.isServerUrlValid) {
                                Text(stringResource(R.string.home_server_invalid))
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.jwtToken,
                        onValueChange = onJwtTokenChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.home_jwt_label)) },
                        placeholder = { Text(stringResource(R.string.home_jwt_placeholder)) },
                        supportingText = {
                            Text(stringResource(R.string.home_jwt_support))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Go,
                        ),
                    )
                }
            }

            AnimatedVisibility(visible = state.conferenceAuthRequired && state.jwtToken.isBlank()) {
                Column {
                    Spacer(Modifier.height(20.dp))
                    HostSignInPrompt(
                        onHostSetup = onHostSetup,
                        enabled = state.canJoin,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onJoinCall,
                enabled = state.canJoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MotorcyclePrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.home_join),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onInvite,
                enabled = state.canInvite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, MotorcyclePrimary),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MotorcyclePrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.home_invite),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Explains that the selected server needs a signed-in host and offers the browser sign-in.
 *
 * A server with an authenticated moderator only lets guests join a room that a host has already
 * started. Starting that room requires the moderator to sign in, which is done in the in-app
 * host setup flow.
 *
 * @param onHostSetup starts the in-app host sign-in flow for the current room.
 * @param enabled whether the host action can be started.
 */
@Composable
private fun HostSignInPrompt(
    onHostSetup: () -> Unit,
    enabled: Boolean = true,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_meet_jitsi_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.home_meet_jitsi_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.home_meet_jitsi_password_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onHostSetup,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MotorcyclePrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnKey,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.home_meet_jitsi_host),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MotorcyclePrimary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B0E)
@Composable
private fun HomeScreenPreview() {
    HelmChatRisenTheme {
        HomeScreen(
            state = HomeUiState(
                roomName = "niedzielna-przejezdzajka",
            ),
            recentRooms = listOf(
                RecentRoom(
                    roomName = "niedzielna-przejezdzajka",
                    serverUrl = "https://meet.ffmuc.net",
                    lastUsedAt = 0L,
                ),
            ),
            onRoomNameChange = {},
            onGenerateRoomName = {},
            onDisplayNameChange = {},
            onUseCustomServerChange = {},
            onServerSelected = {},
            onServerAdded = {},
            onServerRemoved = {},
            onCustomServerUrlChange = {},
            onJwtTokenChange = {},
            onRecentRoomSelected = {},
            onRecentRoomDelete = {},
            onClearRecentRooms = {},
            onHostSetup = {},
            onJoinCall = {},
            onInvite = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090B0E)
@Composable
private fun HomeScreenHostSignInPreview() {
    HelmChatRisenTheme {
        HomeScreen(
            state = HomeUiState(
                roomName = "niedzielna-przejezdzajka",
                selectedServerUrl = "https://meet.jit.si",
                conferenceAuthRequired = true,
            ),
            recentRooms = emptyList(),
            onRoomNameChange = {},
            onGenerateRoomName = {},
            onDisplayNameChange = {},
            onUseCustomServerChange = {},
            onServerSelected = {},
            onServerAdded = {},
            onServerRemoved = {},
            onCustomServerUrlChange = {},
            onJwtTokenChange = {},
            onRecentRoomSelected = {},
            onRecentRoomDelete = {},
            onClearRecentRooms = {},
            onHostSetup = {},
            onJoinCall = {},
            onInvite = {},
        )
    }
}
