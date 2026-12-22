package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.GroceryItem
import io.github.dathaze20.familyhq.data.Kitchen
import io.github.dathaze20.familyhq.data.KitchenItem
import io.github.dathaze20.familyhq.data.Stock

private fun stockColor(s: Stock) = when (s) {
    Stock.FULL -> HQ.Green
    Stock.LOW -> HQ.Gold
    Stock.OUT -> HQ.Red
}

private fun stockLabel(s: Stock) = when (s) {
    Stock.FULL -> "Plenty"
    Stock.LOW -> "Low"
    Stock.OUT -> "Out"
}

/**
 * What's in the fridge, freezer and pantry, and the shopping list it fills by itself.
 * Anyone can tap an item to say it's running low. Parents add and remove items.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KitchenScreen(
    vm: AppViewModel,
    items: List<KitchenItem>,
    grocery: List<GroceryItem>,
    back: Screen,
    parent: Boolean,
    haptics: Haptics,
) {
    BackHandler { vm.go(back) }
    val tabs = Kitchen.places + "list"
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<KitchenItem?>(null) }
    val needed = Kitchen.needed(items)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Kitchen", haptics, { vm.go(back) }) {
            if (parent && tabs[tab] != "list") {
                IconButton(onClick = { haptics.tap(); adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add an item", tint = HQ.Cyan) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, t ->
                val (emoji, label) = when (t) {
                    "list" -> "🛒" to "List"
                    "fridge" -> "🧊" to "Fridge"
                    "freezer" -> "❄️" to "Freezer"
                    else -> "🥫" to "Pantry"
                }
                val count = if (t == "list") needed.size + grocery.count { !it.done } else 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (i == tab) HQ.Orange else HQ.Surface)
                        .clickable { haptics.tick(); tab = i }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                ) {
                    Text(emoji, fontSize = 22.sp)
                    FitText(
                        if (count > 0) "$label $count" else label,
                        MaterialTheme.typography.labelLarge,
                        color = if (i == tab) HQ.Ground else HQ.TextPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.padding(4.dp))
        if (tabs[tab] == "list") {
            ShoppingList(vm, needed, grocery, haptics, Modifier.weight(1f))
        } else {
            val here = items.filter { it.place == tabs[tab] }.sortedBy { it.name }
            Text("Tap something when it's running low.", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
            if (here.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.padding(20.dp))
                    Text("Nothing here yet.", color = HQ.TextSecondary)
                    if (items.isEmpty()) {
                        TextButton(onClick = { haptics.tap(); vm.addKitchenStarters() }) { Text("Add starters: milk, eggs, bread…") }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(here, key = { it.id }) { item ->
                        val c = stockColor(item.stock)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (item.stock == Stock.FULL) HQ.Surface else c.copy(alpha = 0.16f))
                                .border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .combinedClickable(
                                    onClick = { haptics.tap(); vm.setStock(item.id, Kitchen.next(item.stock)) },
                                    onLongClick = { if (parent) { haptics.tick(); removing = item } },
                                )
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                        ) {
                            Text(item.emoji, fontSize = 34.sp)
                            Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stockLabel(item.stock), color = c, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        KitchenItemDialog(tabs[tab], onDismiss = { adding = false }) { emoji, name ->
            vm.addKitchenItem(emoji, name, tabs[tab])
            haptics.success()
            adding = false
        }
    }
    removing?.let { item ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${item.name}?") },
            confirmButton = { TextButton(onClick = { vm.deleteKitchenItem(item.id); removing = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun ShoppingList(vm: AppViewModel, needed: List<KitchenItem>, grocery: List<GroceryItem>, haptics: Haptics, modifier: Modifier) {
    var bought by remember { mutableStateOf(setOf<String>()) }
    var typing by remember { mutableStateOf("") }
    val anyDone = bought.isNotEmpty() || grocery.any { it.done }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typing,
                onValueChange = { typing = it.take(40) },
                label = { Text("Add to the list") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (typing.isNotBlank()) { vm.addGrocery(typing); typing = ""; haptics.tap() }
                }),
            )
            IconButton(onClick = { if (typing.isNotBlank()) { vm.addGrocery(typing); typing = ""; haptics.tap() } }) {
                Icon(Icons.Filled.Add, contentDescription = "Add", tint = HQ.Cyan)
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (needed.isEmpty() && grocery.isEmpty()) {
                item { Text("The list is empty. Items marked Low or Out show up here by themselves.", color = HQ.TextSecondary) }
            }
            if (needed.isNotEmpty()) item { Text("FROM THE KITCHEN", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary) }
            items(needed, key = { "k" + it.id }) { k ->
                ListRow("${k.emoji} ${k.name}", stockLabel(k.stock), stockColor(k.stock), k.id in bought, haptics) {
                    bought = if (k.id in bought) bought - k.id else bought + k.id
                }
            }
            if (grocery.isNotEmpty()) item { Text("ADDED", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary) }
            items(grocery.sortedBy { it.done }, key = { "g" + it.id }) { g ->
                ListRow(g.name, null, HQ.Cyan, g.done, haptics) { vm.setGroceryDone(g.id, !g.done) }
            }
        }
        if (anyDone) {
            GlowButton("Done shopping", HQ.sweep(HQ.Green), haptics) {
                haptics.success()
                vm.finishShopping(needed.filter { it.id in bought })
                bought = emptySet()
            }
        }
    }
}

@Composable
private fun ListRow(text: String, tag: String?, color: androidx.compose.ui.graphics.Color, checked: Boolean, haptics: Haptics, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HQ.Surface)
            .clickable { haptics.tick(); onToggle() }
            .padding(horizontal = 6.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = { haptics.tick(); onToggle() }, colors = CheckboxDefaults.colors(checkedColor = HQ.Green))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            textDecoration = if (checked) TextDecoration.LineThrough else null,
            color = if (checked) HQ.TextSecondary else HQ.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (tag != null) Text(tag, color = color, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun KitchenItemDialog(place: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var emoji by remember { mutableStateOf("🍽️") }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${Kitchen.placeLabel(place)}") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(24) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(2f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(emoji, name) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
