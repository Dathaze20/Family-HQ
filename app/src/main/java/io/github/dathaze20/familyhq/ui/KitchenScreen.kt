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
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.BoxWithConstraints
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
 * The parents' kitchen: the fridge drawn like a real top-freezer fridge (freezer on top, wire
 * shelves, crisper drawers, door shelves) plus the pantry cupboard, and the shopping list they fill
 * by themselves. Low food glows orange, empty food glows red. Parents only: kids don't see it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KitchenScreen(
    vm: AppViewModel,
    items: List<KitchenItem>,
    grocery: List<GroceryItem>,
    back: Screen,
    @Suppress("UNUSED_PARAMETER") parent: Boolean,
    haptics: Haptics,
) {
    BackHandler { vm.go(back) }
    val tabs = listOf("fridge", "pantry", "list")
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<KitchenItem?>(null) }
    val needed = Kitchen.needed(items)
    val tapItem: (KitchenItem) -> Unit = { haptics.tap(); vm.setStock(it.id, Kitchen.next(it.stock)) }
    val holdItem: (KitchenItem) -> Unit = { haptics.tick(); removing = it }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
        RoomHeader("Kitchen", haptics, { vm.go(back) }) {
            if (tabs[tab] != "list") {
                IconButton(onClick = { haptics.tap(); adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add an item", tint = HQ.Cyan) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, t ->
                val (emoji, label) = when (t) {
                    "list" -> "🛒" to "List"
                    "fridge" -> "🧊" to "Fridge"
                    else -> "🥫" to "Pantry"
                }
                val count = when (t) {
                    "list" -> needed.size + grocery.count { !it.done }
                    "fridge" -> items.count { it.place != "pantry" && it.stock != Stock.FULL }
                    else -> items.count { it.place == "pantry" && it.stock != Stock.FULL }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (i == tab) HQ.Orange else HQ.Surface)
                        .clickable { haptics.tick(); tab = i }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                ) {
                    GlassOrEmoji(emoji, 30.dp)
                    Spacer(Modifier.width(4.dp))
                    FitText(
                        if (count > 0) "$label $count" else label,
                        MaterialTheme.typography.labelLarge,
                        color = if (i == tab) HQ.Ground else HQ.TextPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        when (tabs[tab]) {
            "list" -> ShoppingList(vm, needed, grocery, haptics, Modifier.weight(1f))
            "fridge" -> {
                Text("Tap food when it runs low · hold to remove", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                if (items.none { it.place != "pantry" }) {
                    EmptyKitchen(items.isEmpty(), vm, haptics, Modifier.weight(1f))
                } else {
                    FridgeView(items, tapItem, holdItem, Modifier.weight(1f).padding(bottom = 8.dp))
                }
            }
            else -> {
                Text("Tap food when it runs low · hold to remove", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                if (items.none { it.place == "pantry" }) {
                    EmptyKitchen(items.isEmpty(), vm, haptics, Modifier.weight(1f))
                } else {
                    Cupboard(items.filter { it.place == "pantry" }.sortedBy { it.name }, tapItem, holdItem, Modifier.weight(1f).padding(bottom = 8.dp))
                }
            }
        }
    }

    if (adding) {
        KitchenItemDialog(if (tabs[tab] == "pantry") "pantry" else "fridge", onDismiss = { adding = false }) { emoji, name, place ->
            vm.addKitchenItem(emoji, name, place)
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
private fun EmptyKitchen(nothingAtAll: Boolean, vm: AppViewModel, haptics: Haptics, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(30.dp))
        Text("Nothing here yet. Tap + to add food.", color = HQ.TextSecondary)
        if (nothingAtAll) {
            TextButton(onClick = { haptics.tap(); vm.addKitchenStarters() }) { Text("Add starters: milk, eggs, bread…") }
        }
    }
}

private val FridgeWall = androidx.compose.ui.graphics.Color(0xFFEAF6FF)
private val FridgeLight = androidx.compose.ui.graphics.Color(0xFFBFEFFF)
private val FridgeShell = androidx.compose.ui.graphics.Color(0xFFDCE3EE)
private val Ink = androidx.compose.ui.graphics.Color(0xFF1A2240)

/**
 * A top-freezer fridge with both doors open, like the real thing: the open door on the left holds
 * its shelves (sauces, butter, condiments), the cabinet has the freezer on top, two wire shelves and
 * the crisper drawers at the bottom for fruit and vegetables.
 */
@Composable
private fun FridgeView(items: List<KitchenItem>, onTap: (KitchenItem) -> Unit, onHold: (KitchenItem) -> Unit, modifier: Modifier) {
    val freezer = items.filter { it.place == "freezer" }.sortedBy { it.name }
    val door = items.filter { it.place == "door" }.sortedBy { it.name }
    val inside = items.filter { it.place == "fridge" }.sortedBy { it.name }
    val crisper = inside.filter { Kitchen.isProduce(it.emoji) }
    val shelves = inside.filterNot { Kitchen.isProduce(it.emoji) }
    val shelf1 = shelves.take((shelves.size + 1) / 2)
    val shelf2 = shelves.drop((shelves.size + 1) / 2)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // The open door.
        Column(
            Modifier
                .weight(0.3f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 8.dp, bottomEnd = 8.dp))
                .background(FridgeShell)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FitText("DOOR", MaterialTheme.typography.labelSmall, color = Ink.copy(alpha = 0.6f))
            val perBin = (door.size + 2) / 3
            val bins = if (door.isEmpty()) listOf(emptyList(), emptyList(), emptyList()) else door.chunked(perBin.coerceAtLeast(1)).let { it + List((3 - it.size).coerceAtLeast(0)) { emptyList() } }
            bins.take(3).forEach { bin ->
                Compartment(bin, onTap, onHold, Modifier.weight(1f).fillMaxWidth(), lip = true, light = false)
            }
        }
        // The cabinet.
        Column(
            Modifier
                .weight(0.7f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(FridgeShell)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.weight(0.32f).fillMaxWidth()) {
                Compartment(freezer, onTap, onHold, Modifier.fillMaxSize(), lip = false, light = false, frosty = true)
                FitText("❄ FREEZER", MaterialTheme.typography.labelSmall, color = Ink.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.TopStart).padding(6.dp))
            }
            // The fridge part: lit cold blue, two wire shelves, crisper drawers at the bottom.
            Column(
                Modifier
                    .weight(0.68f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(FridgeLight, FridgeWall)))
                    .padding(4.dp),
            ) {
                Compartment(shelf1, onTap, onHold, Modifier.weight(1f).fillMaxWidth(), lip = false, light = true)
                WireShelf()
                Compartment(shelf2, onTap, onHold, Modifier.weight(1f).fillMaxWidth(), lip = false, light = true)
                WireShelf()
                Box(Modifier.weight(0.8f).fillMaxWidth()) {
                    Compartment(crisper, onTap, onHold, Modifier.fillMaxSize(), lip = true, light = false, drawer = true)
                    FitText("CRISPER", MaterialTheme.typography.labelSmall, color = Ink.copy(alpha = 0.5f), modifier = Modifier.align(Alignment.BottomCenter).padding(2.dp))
                }
            }
        }
    }
}

/** The pantry: a cupboard with wooden shelves, items standing on them. */
@Composable
private fun Cupboard(items: List<KitchenItem>, onTap: (KitchenItem) -> Unit, onHold: (KitchenItem) -> Unit, modifier: Modifier) {
    val rows = 4
    val per = ((items.size + rows - 1) / rows).coerceAtLeast(1)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Color(0xFF6B4A2E))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val chunks = items.chunked(per).let { it + List((rows - it.size).coerceAtLeast(0)) { emptyList() } }
        chunks.take(rows).forEach { row ->
            Column(Modifier.weight(1f).fillMaxWidth()) {
                Compartment(row, onTap, onHold, Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(androidx.compose.ui.graphics.Color(0xFF3E2A1A)), lip = false, light = false, dark = true)
                Box(Modifier.fillMaxWidth().height(6.dp).background(androidx.compose.ui.graphics.Color(0xFFA9773F)))
            }
        }
    }
}

@Composable
private fun WireShelf() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.Color.White, androidx.compose.ui.graphics.Color(0xFFB9C3D3), androidx.compose.ui.graphics.Color.White))),
    )
}

/**
 * One space in the fridge (a shelf, a door bin, the freezer, a drawer). Its food sizes itself so
 * everything always fits, however much there is: rows are built by hand, nothing is ever dropped.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Compartment(
    list: List<KitchenItem>,
    onTap: (KitchenItem) -> Unit,
    onHold: (KitchenItem) -> Unit,
    modifier: Modifier,
    lip: Boolean,
    light: Boolean,
    frosty: Boolean = false,
    drawer: Boolean = false,
    dark: Boolean = false,
) {
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    frosty -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFFF4FBFF), androidx.compose.ui.graphics.Color(0xFFD8ECFA)))
                    drawer -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0x33FFFFFF), androidx.compose.ui.graphics.Color(0x66C8E6F5)))
                    else -> androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Transparent))
                },
            ),
    ) {
        if (lip) {
            // The see-through front edge of a door bin or drawer.
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * 0.32f).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.35f)).border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), RoundedCornerShape(4.dp)))
        }
        if (list.isEmpty()) return@BoxWithConstraints
        // Pick the column count that gives the biggest tiles that still fit.
        val n = list.size
        var bestCols = 1
        var bestSize = 0.dp
        for (cols in 1..n) {
            val rows = (n + cols - 1) / cols
            val sz = minOf(maxWidth / cols, maxHeight / rows)
            if (sz > bestSize) { bestSize = sz; bestCols = cols }
        }
        val tile = bestSize
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            list.chunked(bestCols).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { item -> FoodTile(item, tile, onTap, onHold, dark) }
                }
            }
        }
    }
}

/** One food: its picture, its name, and a glow when it's running low (orange) or out (red). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FoodTile(item: KitchenItem, size: androidx.compose.ui.unit.Dp, onTap: (KitchenItem) -> Unit, onHold: (KitchenItem) -> Unit, dark: Boolean) {
    val glow = when (item.stock) {
        Stock.FULL -> null
        Stock.LOW -> HQ.Orange
        Stock.OUT -> HQ.Red
    }
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "low").animateFloat(
        0.35f, 0.85f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "lowGlow",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(size)
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(if (glow != null) Modifier.background(glow.copy(alpha = pulse * 0.45f)).border(2.dp, glow.copy(alpha = pulse), RoundedCornerShape(10.dp)) else Modifier)
            .combinedClickable(onClick = { onTap(item) }, onLongClick = { onHold(item) }),
    ) {
        GlassOrEmoji(item.emoji, size * 0.5f, Modifier.graphicsLayer { alpha = if (item.stock == Stock.OUT) 0.45f else 1f })
        if (size > 44.dp) {
            FitText(
                if (item.stock == Stock.FULL) item.name else item.name + " · " + stockLabel(item.stock),
                MaterialTheme.typography.labelSmall,
                color = if (dark) androidx.compose.ui.graphics.Color.White else Ink,
                maxLines = 1,
            )
        }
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
            .background(HQ.Glass)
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
private fun KitchenItemDialog(startPlace: String, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var emoji by remember { mutableStateOf("🍽️") }
    var name by remember { mutableStateOf("") }
    var place by remember { mutableStateOf(startPlace) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.take(24) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(2f),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                }
                Text("Where does it go? (Fruit and veggies in the fridge go in the crisper by themselves.)", style = MaterialTheme.typography.bodySmall, color = HQ.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Kitchen.places.forEach { p ->
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (p == place) HQ.Orange else HQ.SurfaceRaised)
                                .clickable { place = p }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FitText(Kitchen.placeLabel(p).replace("Fridge door", "Door"), MaterialTheme.typography.labelLarge, color = if (p == place) HQ.Ground else HQ.TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(emoji, name, place) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
