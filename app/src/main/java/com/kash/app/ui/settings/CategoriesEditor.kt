package com.kash.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kash.app.data.CategorySettings
import com.kash.app.ui.CATEGORY_ICON_CHOICES
import com.kash.app.ui.components.ButtonStyle
import com.kash.app.ui.components.KashButton
import com.kash.app.ui.components.pressable
import com.kash.app.ui.icon
import com.kash.app.ui.icons.Lucide
import com.kash.app.ui.theme.Kash
import com.kash.app.ui.theme.Space
import com.kash.insights.Category

/** Which category is being edited; null category = adding a new one. */
private data class CategoryEdit(val category: Category?)

/**
 * Full-screen list of categories. Tap one to rename it or change its icon; your own ones can also
 * be deleted (their payments go back to unsorted). "Add a category" creates a new one.
 */
@Composable
fun CategoriesEditor(
    settings: CategorySettings,
    onRename: (Category, String) -> Unit,
    onIcon: (Category, String) -> Unit,
    onAdd: (String, String) -> Unit,
    onDelete: (Category) -> Unit,
    onClose: () -> Unit,
) {
    val c = Kash.colors
    var editing by remember { mutableStateOf<CategoryEdit?>(null) }
    // Read the version so the list redraws after each edit.
    val list = remember(settings.version) { Category.active.filter { it != Category.MONEY_IN && it != Category.TRANSFER } }
    val canAdd = remember(settings.version) { Category.freeSlot() != null }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.background).padding(horizontal = Space.screen, vertical = Space.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Categories", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
                Box(
                    Modifier.size(Space.touch).pressable(onClose, RoundedCornerShape(50), onClickLabel = "Close"),
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.X, "Close", Modifier.size(20.dp), tint = c.text) }
            }
            Text(
                "Tap a category to rename it or change its icon. Categories you add can also be deleted.",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            )
            Spacer(Modifier.height(Space.m))
            LazyColumn(Modifier.weight(1f)) {
                items(list, key = { it.name }) { cat ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .pressable({ editing = CategoryEdit(cat) }, RoundedCornerShape(12.dp), onClickLabel = "Edit ${cat.label}")
                            .padding(horizontal = Space.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(36.dp).background(c.glassStrong, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(cat.icon(), null, Modifier.size(18.dp), tint = c.accentText) }
                        Spacer(Modifier.width(Space.m))
                        Column(Modifier.weight(1f)) {
                            Text(cat.label, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (cat.isCustom) Text("Your own", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            else if (cat.label != cat.defaultLabel) Text("Was \"${cat.defaultLabel}\"", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                        Icon(Lucide.Pencil, null, Modifier.size(16.dp), tint = c.textMuted)
                    }
                }
            }
            Spacer(Modifier.height(Space.s))
            KashButton(
                if (canAdd) "Add a category" else "You've added the most (12)",
                { editing = CategoryEdit(null) },
                enabled = canAdd,
                icon = Lucide.Plus,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    editing?.let { e ->
        CategoryDialog(
            category = e.category,
            onDismiss = { editing = null },
            onSave = { name, icon ->
                if (e.category == null) onAdd(name, icon)
                else {
                    onRename(e.category, name)
                    onIcon(e.category, icon)
                }
                editing = null
            },
            onDelete = e.category?.takeIf { it.isCustom }?.let { cat -> { onDelete(cat); editing = null } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    category: Category?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = Kash.colors
    var name by remember { mutableStateOf(category?.label ?: "") }
    val currentIcon = category?.let { cat -> CATEGORY_ICON_CHOICES.firstOrNull { it.second == cat.icon() }?.first }
    var icon by remember { mutableStateOf(currentIcon ?: "tag".takeIf { category == null } ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    val valid = name.isNotBlank() || (category != null && !category.isCustom) // blank = back to original name

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        title = { Text(if (category == null) "New category" else "Edit category", style = MaterialTheme.typography.titleMedium, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Name") },
                    placeholder = { Text(category?.defaultLabel?.takeIf { !category.isCustom } ?: "e.g. Church, Chama, Gym") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (category != null && !category.isCustom) {
                    Text("Leave it empty to go back to \"${category.defaultLabel}\".", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
                Spacer(Modifier.height(Space.m))
                Text("Icon", style = MaterialTheme.typography.labelLarge, color = c.text)
                Spacer(Modifier.height(Space.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    CATEGORY_ICON_CHOICES.forEach { (key, vector) ->
                        val on = key == icon
                        Box(
                            Modifier
                                .size(Space.touch)
                                .pressable({ icon = key }, RoundedCornerShape(12.dp), onClickLabel = "Use this icon")
                                .background(if (on) c.accent.copy(alpha = 0.16f) else c.glass, RoundedCornerShape(12.dp))
                                .then(if (on) Modifier.border(2.dp, c.accent, RoundedCornerShape(12.dp)) else Modifier)
                                .semantics { selected = on; contentDescription = key.replace('-', ' ') },
                            contentAlignment = Alignment.Center,
                        ) { Icon(vector, null, Modifier.size(20.dp), tint = if (on) c.accentText else c.text) }
                    }
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(Space.m))
                    if (!confirmDelete) {
                        KashButton("Delete this category", { confirmDelete = true }, style = ButtonStyle.QUIET, icon = Lucide.Trash2)
                    } else {
                        Text(
                            "Payments in \"${category?.label}\" will go back to unsorted, and its budgets are removed. Delete it?",
                            style = MaterialTheme.typography.bodySmall, color = c.negative,
                        )
                        Spacer(Modifier.height(Space.xs))
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            KashButton("Yes, delete", onDelete, icon = Lucide.Trash2)
                            KashButton("Keep it", { confirmDelete = false }, style = ButtonStyle.QUIET)
                        }
                    }
                }
            }
        },
        confirmButton = { KashButton("Save", { onSave(name, icon) }, enabled = valid && icon.isNotEmpty()) },
        dismissButton = { KashButton("Cancel", onDismiss, style = ButtonStyle.QUIET) },
    )
}
