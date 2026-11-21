package com.opencode.habitflow.ui.components

import android.icu.text.BreakIterator
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.AppIcon

@Composable
fun IconPickerRow(
    icons: List<AppIcon>,
    selected: String,
    onSelect: (String) -> Unit,
    onAddIcon: (String, (Boolean) -> Unit) -> Unit,
    onRenameIcon: (AppIcon, String, (Boolean) -> Unit) -> Unit,
    onDeleteIcon: (Long) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icons.forEach { icon ->
            val isSelected = icon.emoji == selected
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable { onSelect(icon.emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Text(icon.emoji, fontSize = 21.sp)
            }
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { showDialog = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Gerenciar ícones",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }

    if (showDialog) {
        IconLibraryDialog(
            icons = icons,
            selected = selected,
            onSelect = onSelect,
            onDismiss = { showDialog = false },
            onAddIcon = onAddIcon,
            onRenameIcon = onRenameIcon,
            onDeleteIcon = onDeleteIcon,
        )
    }
}

@Composable
private fun IconLibraryDialog(
    icons: List<AppIcon>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddIcon: (String, (Boolean) -> Unit) -> Unit,
    onRenameIcon: (AppIcon, String, (Boolean) -> Unit) -> Unit,
    onDeleteIcon: (Long) -> Unit,
) {
    var managing by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<AppIcon?>(null) }
    var deleting by remember { mutableStateOf<AppIcon?>(null) }

    fun validate(raw: String): String? {
        val normalized = normalizeSingleEmoji(raw) ?: run {
            error = if (raw.isBlank()) "Cole um emoji" else "Use apenas um emoji"
            return null
        }
        if (!looksLikeEmoji(normalized)) {
            error = "Use um emoji, não texto"
            return null
        }
        if (icons.any { it.emoji == normalized }) {
            error = "Este ícone já existe"
            return null
        }
        error = null
        return normalized
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (managing) "Gerenciar ícones" else "Ícones") },
        text = {
            Column {
                Text(
                    if (managing) "Toque para renomear. Use o × para remover da biblioteca."
                    else "Toque em um ícone para usar. Use + para adicionar um novo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                if (icons.isEmpty()) {
                    Text(
                        "Nenhum ícone salvo.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(48.dp),
                        modifier = Modifier.fillMaxWidth().height(252.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(icons, key = { it.id }) { icon ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (icon.emoji == selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        if (managing) renaming = icon else {
                                            onSelect(icon.emoji)
                                            onDismiss()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(icon.emoji, fontSize = 23.sp)
                                if (managing) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.error)
                                            .clickable { deleting = icon },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remover ${icon.emoji}",
                                            tint = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            error = null
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = error != null,
                        placeholder = { Text("Cole um emoji") },
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        val emoji = validate(input) ?: return@TextButton
                        onAddIcon(emoji) { ok ->
                            if (ok) {
                                input = ""
                                error = null
                            } else {
                                error = "Este ícone já existe"
                            }
                        }
                    }) { Text("Adicionar") }
                }
                if (error != null) {
                    Text(
                        error!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { managing = !managing }) {
                Text(if (managing) "Concluir" else "Gerenciar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )

    renaming?.let { icon ->
        var value by remember(icon.id) { mutableStateOf(icon.emoji) }
        var renameError by remember(icon.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Renomear ícone") },
            text = {
                Column {
                    OutlinedTextField(
                        value = value,
                        onValueChange = {
                            value = it
                            renameError = null
                        },
                        singleLine = true,
                        isError = renameError != null,
                        label = { Text("Emoji") },
                    )
                    if (renameError != null) {
                        Text(
                            renameError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        "Os hábitos que usam este ícone também serão atualizados.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val normalized = normalizeSingleEmoji(value)
                    if (normalized == null || !looksLikeEmoji(normalized)) {
                        renameError = "Use apenas um emoji"
                        return@TextButton
                    }
                    if (icons.any { it.id != icon.id && it.emoji == normalized }) {
                        renameError = "Este ícone já existe"
                        return@TextButton
                    }
                    onRenameIcon(icon, normalized) { ok ->
                        if (ok) renaming = null else renameError = "Este ícone já existe"
                    }
                }) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("Cancelar") }
            },
        )
    }

    deleting?.let { icon ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Remover ícone?") },
            text = {
                Text(
                    "O ícone ${icon.emoji} sai da biblioteca. Hábitos que já o usam continuam com ele."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteIcon(icon.id)
                    deleting = null
                }) { Text("Remover") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancelar") }
            },
        )
    }
}

fun normalizeSingleEmoji(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val end = iterator.next()
    if (end == BreakIterator.DONE || end <= 0) return null
    if (iterator.next() != BreakIterator.DONE) return null
    return text.substring(0, end)
}

fun looksLikeEmoji(text: String): Boolean {
    if (text.isEmpty()) return false
    val codePoints = text.codePoints().toArray()
    return codePoints.any { cp ->
        cp == 0xFE0F || cp == 0x20E3 ||
            cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2190..0x21FF ||
            cp in 0x2B00..0x2BFF
    }
}
