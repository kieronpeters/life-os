package com.lifeos.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.NoteEntity
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.GlassTextField
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.vm.ImportViewModel
import com.lifeos.hub.ui.vm.NotesViewModel
import java.time.Instant

@Composable
fun NotesScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: NotesViewModel = lifeOsViewModel { NotesViewModel(container) }
    val exportVm: ImportViewModel = lifeOsViewModel { ImportViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val exportState by exportVm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var editing by remember { mutableStateOf<NoteEntity?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(exportState.message) {
        exportState.message?.let {
            messenger.show(it)
            exportVm.clearMessage()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Notes",
                subtitle = "Local by default · export any time",
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.FileDownload,
                        contentDescription = "Export notes",
                        size = 40.dp,
                        onClick = { exportVm.exportNotes() },
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "New note",
                        size = 40.dp,
                        onClick = { creating = true },
                    )
                },
            )
        }

        item {
            GlassTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                label = "Search notes",
                leadingIcon = Icons.Rounded.Search,
            )
        }

        if (state.notes.isEmpty()) {
            item {
                EmptyGlassState(
                    title = "No notes yet",
                    message = "Capture a thought, a checklist or a weekly review. Notes travel with your encrypted backup.",
                    icon = Icons.Rounded.StickyNote2,
                    actionLabel = "New note",
                    onAction = { creating = true },
                )
            }
        } else {
            items(state.notes, key = { "note-${it.id}" }) { note ->
                NoteCard(
                    note = note,
                    onOpen = { editing = note },
                    onPin = { vm.togglePin(note) },
                    onDelete = {
                        vm.delete(note.id)
                        messenger.show("Note deleted")
                    },
                )
            }
        }

        item { SectionHeader("Export") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.FileDownload, size = 38.dp, tint = colors.portfolio)
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Write a Markdown copy to Drive", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            "Creates lifeos-notes.md in the LifeOS folder you linked in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                GradientButton(
                    text = "Export all notes",
                    icon = Icons.Rounded.FileDownload,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { exportVm.exportNotes() },
                )
            }
        }
    }

    if (creating) {
        NoteEditorSheet(
            titleText = "New note",
            initialTitle = "",
            initialBody = "",
            onDismiss = { creating = false },
            onSave = { title, body ->
                if (title.isBlank()) {
                    messenger.show("Give the note a title")
                    false
                } else {
                    vm.create(title, body)
                    messenger.show("Note saved")
                    true
                }
            },
            onDelete = null,
        )
    }

    editing?.let { note ->
        NoteEditorSheet(
            titleText = "Edit note",
            initialTitle = note.title,
            initialBody = note.body,
            onDismiss = { editing = null },
            onSave = { title, body ->
                if (title.isBlank()) {
                    messenger.show("Give the note a title")
                    false
                } else {
                    vm.update(note, title, body)
                    messenger.show("Note updated")
                    true
                }
            },
            onDelete = {
                vm.delete(note.id)
                messenger.show("Note deleted")
                editing = null
            },
        )
    }
}

@Composable
private fun NoteCard(
    note: NoteEntity,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.portfolio.copy(alpha = 0.14f))
                    .border(1.dp, colors.portfolio.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.StickyNote2, contentDescription = null, tint = colors.portfolio, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Edited " + Dates.relativeDayLabel(
                        Dates.localDate(Instant.ofEpochMilli(note.updatedAt), java.time.ZoneId.systemDefault()),
                        Dates.localDate(Instant.now(), java.time.ZoneId.systemDefault()),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (note.pinned) colors.portfolio.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable(onClick = onPin),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = if (note.pinned) "Unpin" else "Pin",
                    tint = if (note.pinned) colors.portfolio else colors.textTertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete note",
                    tint = colors.textTertiary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        if (note.body.isNotBlank()) {
            Text(
                note.body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoteEditorSheet(
    titleText: String,
    initialTitle: String,
    initialBody: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Boolean,
    onDelete: (() -> Unit)?,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var body by remember { mutableStateOf(initialBody) }
    com.lifeos.hub.ui.sheets.GlassSheet(title = titleText, onDismiss = onDismiss) {
        GlassTextField(value = title, onValueChange = { title = it }, label = "Title")
        GlassTextField(
            value = body,
            onValueChange = { body = it },
            label = "Note",
            singleLine = false,
            minLines = 6,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onDelete != null) {
                com.lifeos.hub.core.design.GhostButton(text = "Delete", onClick = onDelete)
            }
            GradientButton(
                text = "Save note",
                icon = Icons.Rounded.Edit,
                modifier = Modifier.weight(1f),
                onClick = { if (onSave(title, body)) onDismiss() },
            )
        }
    }
}
