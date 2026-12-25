package ir.rava.installer

import android.content.Intent
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

@Composable
internal fun Library(vm: Studio) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var target by remember { mutableStateOf<Chat?>(null) }
    var confirm by remember { mutableStateOf(false) }
    Header(vm)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row {
            Title("Library", 54)
            Text(vm.history.size.toString(), color = orange, fontSize = 24.sp, fontWeight = bold)
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(vertical = 14.dp)
                .background(bg, CircleShape)
                .border(1.dp, fg, CircleShape)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icons.Search, null)
            BasicTextField(
                query,
                { query = it },
                Modifier.padding(start = 10.dp).weight(1f),
                textStyle = TextStyle(color = fg, fontSize = 16.sp),
                cursorBrush = SolidColor(orange),
                singleLine = true,
                decorationBox = {
                    if (query.isEmpty()) Text("Search chats")
                    it()
                },
            )
            if (query.isNotEmpty()) Icon(icons.Close, "Clear", Modifier.clickable { query = "" })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("All", "Pinned", "Archived").forEachIndexed { i, t ->
                Text(
                    t,
                    Modifier.clip(CircleShape)
                        .background(if (i == filter) fg else bg)
                        .border(1.dp, fg, CircleShape)
                        .clickable { filter = i }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = if (i == filter) bg else fg,
                    fontWeight = bold,
                )
            }
        }
        val visible =
            vm.history.filter { c ->
                (when (filter) {
                    1 -> c.pinned && !c.archived
                    2 -> c.archived
                    else -> !c.archived
                }) &&
                    (c.title.contains(query, true) ||
                        c.messages.any { it.text.contains(query, true) })
            }
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 18.dp, bottom = 78.dp),
            ) {
                val pins = visible.filter { it.pinned }.take(2)
                if (pins.isNotEmpty())
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pins.forEachIndexed { i, c ->
                                Box(Modifier.weight(1f)) {
                                    Cover(c.title, i + 1, Modifier.fillMaxWidth().height(192.dp)) {
                                        vm.open(c)
                                    }
                                    Icon(
                                        icons.PushPin,
                                        "Unpin",
                                        Modifier.align(Alignment.TopEnd)
                                            .clickable { vm.update(c.copy(pinned = false)) }
                                            .padding(8.dp),
                                        tint = paper,
                                    )
                                }
                            }
                        }
                    }
                if (visible.isEmpty())
                    item { Text("No chats here yet.", Modifier.padding(vertical = 18.dp)) }
                visible
                    .groupBy {
                        Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDate()
                    }
                    .forEach { (date, chats) ->
                        item {
                            Row(
                                Modifier.padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    when (date) {
                                        LocalDate.now() -> "Today"
                                        LocalDate.now().minusDays(1) -> "Yesterday"
                                        else -> date.toString()
                                    },
                                    fontWeight = bold,
                                    fontSize = 19.sp,
                                )
                                HorizontalDivider(
                                    Modifier.padding(start = 10.dp),
                                    color = fg.copy(.3f),
                                )
                            }
                        }
                        items(chats, key = { it.id }) { c ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { vm.open(c) }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (c.pinned) icons.PushPin else icons.ChatBubbleOutline,
                                    null,
                                    Modifier.size(43.dp)
                                        .background(fg, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    tint = bg,
                                )
                                Column(Modifier.padding(horizontal = 10.dp).weight(1f)) {
                                    Text(
                                        c.title,
                                        fontWeight = bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        c.messages.lastOrNull()?.text.orEmpty(),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    Instant.ofEpochMilli(c.time)
                                        .atZone(ZoneId.systemDefault())
                                        .format(DateTimeFormatter.ofPattern("HH:mm")),
                                    fontSize = 12.sp,
                                )
                                Action(icons.MoreVert, "Manage chat") { target = c }
                            }
                            HorizontalDivider(color = fg.copy(.22f))
                        }
                    }
            }
            FloatingActionButton(
                { vm.open() },
                Modifier.align(Alignment.BottomEnd).padding(bottom = 14.dp),
                shape = CircleShape,
                containerColor = orange,
                contentColor = paper,
            ) {
                Icon(icons.Edit, "New chat")
            }
        }
    }
    target?.let { c ->
        AlertDialog(
            onDismissRequest = {
                target = null
                confirm = false
            },
            title = { Text(if (confirm) "Delete local chat?" else c.title) },
            text = {
                Column {
                    if (!confirm) {
                        TextButton({
                            vm.update(c.copy(pinned = !c.pinned))
                            target = null
                        }) {
                            Text(if (c.pinned) "Unpin" else "Pin")
                        }
                        TextButton({
                            vm.update(c.copy(archived = !c.archived))
                            target = null
                        }) {
                            Text(if (c.archived) "Restore" else "Archive")
                        }
                        TextButton({ confirm = true }, enabled = !vm.busy) { Text("Delete") }
                    } else Text("The provider may still keep its own session.")
                }
            },
            dismissButton = {
                TextButton({
                    target = null
                    confirm = false
                }) {
                    Text("Close")
                }
            },
            confirmButton = {
                if (confirm)
                    TextButton({
                        vm.update(c, true)
                        target = null
                        confirm = false
                    }) {
                        Text("Delete")
                    }
            },
        )
    }
}

@Composable
private fun Setting(title: String, icon: ImageVector, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = action).padding(vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(28.dp))
        Text(title, Modifier.weight(1f).padding(start = 18.dp), fontSize = 21.sp, fontWeight = bold)
        Icon(icons.ChevronRight, null)
    }
    HorizontalDivider(color = fg.copy(.25f))
}

@Composable
internal fun Settings(vm: Studio, screen: Page) {
    val ctx = LocalContext.current
    val dark = bg == ink
    val setup =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            vm.checkAccount()
            vm.refresh()
        }
    LaunchedEffect(Unit) { vm.checkAccount() }
    Header(vm)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
    ) {
        if (screen == Page.Engine) {
            Title("Engine")
            Text("Codex  0.180.0  ·  ARM64", Modifier.padding(vertical = 18.dp), fontFamily = mono)
            Setting("Provider setup", icons.Tune) {
                setup.launch(Intent(ctx, MainActivity::class.java).putExtra("ink", dark))
            }
            Setting("Refresh models", icons.Refresh) {
                vm.refresh()
                vm.go(Page.Models)
            }
            return@Column
        }
        Title("Settings", 54)
        Box(
            Modifier.padding(vertical = 20.dp)
                .fillMaxWidth()
                .clip(round)
                .background(ink)
                .clickable {
                    setup.launch(Intent(ctx, MainActivity::class.java).putExtra("ink", dark))
                }
        ) {
            Ribbon(Modifier.align(Alignment.CenterEnd).size(145.dp).offset(40.dp, 12.dp))
            Column(Modifier.padding(18.dp)) {
                Text("Espitman", fontSize = 31.sp, fontWeight = bold, color = paper)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(10.dp)
                            .background(
                                if (vm.account.endsWith("connected")) Color.Green else orange,
                                CircleShape,
                            )
                    )
                    Text("  " + vm.account, color = paper)
                }
                Spacer(Modifier.height(18.dp))
                Text("Manage account   ›", color = paper)
            }
        }
        Setting("Models", icons.Layers) { vm.go(Page.Models) }
        Setting("Request history", icons.History) { vm.go(Page.Requests) }
        Setting("Device Agent", icons.TouchApp) { vm.go(Page.Agent) }
        Setting("App integration", icons.IntegrationInstructions) { vm.go(Page.Integration) }
        Setting("Test console", icons.Terminal) { vm.go(Page.Chat) }
        Setting("Engine", icons.Settings) { vm.go(Page.Engine) }
        Spacer(Modifier.height(23.dp))
        Title("Appearance", 28)
        Row(
            Modifier.padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf("Paper", "Ink", "System").forEach { option ->
                Column(
                    Modifier.weight(1f).clickable { vm.appearance(option) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .aspectRatio(.84f)
                            .clip(round)
                            .background(if (option == "Ink") ink else paper)
                            .border(2.dp, if (option == vm.theme) orange else fg.copy(.3f), round)
                    ) {
                        if (option == "System")
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(.5f)
                                    .align(Alignment.CenterEnd)
                                    .background(ink)
                            )
                        Ribbon(Modifier.fillMaxSize().offset(24.dp, 34.dp))
                        if (option == vm.theme)
                            Icon(
                                icons.CheckCircle,
                                null,
                                Modifier.align(Alignment.TopEnd).padding(6.dp),
                                tint = orange,
                            )
                    }
                    Text(option, fontWeight = bold)
                }
            }
        }
        Text(
            "r.   Rava " + ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName,
            Modifier.padding(vertical = 16.dp),
        )
    }
}
