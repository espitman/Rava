package ir.rava.installer

import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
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
private fun Section(name: String, click: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = click).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), fontFamily = mono, fontSize = 15.sp)
        Icon(icons.ArrowForward, null)
    }
}

@Composable
private fun Pulse() {
    val t = rememberInfiniteTransition(label = "Active request")
    val phase by
        t.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(1100, easing = LinearEasing)),
            label = "Pulse",
        )
    Canvas(Modifier.size(24.dp)) {
        drawCircle(orange.copy(1f - phase), size.width * .5f * phase)
        drawCircle(orange, 4.dp.toPx())
    }
}

@Composable
internal fun Dashboard(vm: Studio) {
    val entrance = remember { Animatable(if (vm.reverse) 1f else 0f) }
    LaunchedEffect(entrance) {
        if (entrance.value < 1f) entrance.animateTo(1f, tween(450, 90, FastOutSlowInEasing))
    }
    val monitor = EngineMonitor
    val current = monitor.running
    val name =
        when {
            current != null -> "Running"
            monitor.bound -> "Connected"
            else -> "On demand"
        }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title("r", 38)
            Box(Modifier.size(10.dp).offset(y = 8.dp).background(orange, CircleShape))
            Spacer(Modifier.width(10.dp))
            Title("Rava", 25)
            Spacer(Modifier.weight(1f))
            Action(icons.IntegrationInstructions, "App integration") { vm.go(Page.Integration) }
            Action(icons.Tune, "Settings") { vm.go(Page.Settings) }
        }
        Column(Modifier.padding(vertical = 12.dp)) {
            Title("AI service", 53)
            Row(
                Modifier.padding(vertical = 12.dp)
                    .clip(CircleShape)
                    .background(fg)
                    .clickable { vm.go(Page.Engine) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current != null) Pulse()
                else Box(Modifier.size(9.dp).background(orange, CircleShape))
                AnimatedContent(name, label = "Connection") {
                    Text("  " + it, color = bg, fontWeight = bold)
                }
                Icon(icons.ChevronRight, null, tint = bg)
            }
            AnimatedContent(vm.account, label = "Account status") { status ->
                Text(
                    status,
                    Modifier.clickable { vm.go(Page.Settings) },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        }
        Column {
            Section("Service overview") { vm.go(Page.Engine) }
            val card = Modifier.size(width = 242.dp, height = 155.dp).clip(round)
            LazyRow(
                Modifier.graphicsLayer {
                    alpha = entrance.value
                    translationX = (1 - entrance.value) * 52.dp.toPx()
                },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Box(card.background(ink).clickable { vm.go(Page.Models) }) {
                        Art(3, Modifier.fillMaxSize().offset(y = 58.dp))
                        Column(Modifier.padding(14.dp)) {
                            Text("Codex", color = paper, fontSize = 25.sp, fontWeight = bold)
                            val count = vm.models.count { it.startsWith("codex/") }
                            val summary =
                                when {
                                    vm.refreshing -> "Refreshing…"
                                    count == 0 -> "Check models"
                                    count == 1 -> "1 model"
                                    else -> "$count models"
                                }
                            Text(summary, color = paper, fontSize = 13.sp, fontFamily = mono)
                        }
                    }
                }
                item {
                    Box(card.background(Color(0xff1435df)).clickable { vm.go(Page.Requests) }) {
                        Art(1, Modifier.fillMaxSize().offset(y = 54.dp))
                        Text(
                            "Request\nhistory",
                            Modifier.padding(12.dp),
                            fontWeight = bold,
                            color = paper,
                            fontSize = 21.sp,
                            lineHeight = 21.sp,
                        )
                    }
                }
            }
        }
        Column {
            Section("Requests") { vm.go(Page.Requests) }
            AnimatedContent(current ?: monitor.events.firstOrNull(), label = "Latest request") {
                entry ->
                if (entry == null)
                    Text(
                        "No requests yet",
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        fontSize = 18.sp,
                        fontWeight = bold,
                    )
                else EventRow(entry)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Tile("History", icons.History) { vm.go(Page.Requests) }
            Tile("Models", icons.Layers) { vm.go(Page.Models) }
            Tile("Engine", icons.Memory) { vm.go(Page.Engine) }
        }
        Row(
            Modifier.padding(bottom = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(ink)
                .border(1.dp, Color.DarkGray, RoundedCornerShape(32.dp))
                .clickable { vm.go(Page.Models) }
                .padding(start = 19.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Default model", fontFamily = mono, color = paper.copy(.72f), fontSize = 12.sp)
                Text(
                    label(monitor.defaultModel).ifEmpty { "Choose a model" },
                    fontWeight = bold,
                    color = paper,
                    maxLines = 1,
                )
            }
            Icon(
                icons.ArrowOutward,
                "Choose default",
                Modifier.size(44.dp).background(orange, CircleShape).padding(10.dp),
                tint = paper,
            )
        }
    }
}

@Composable
private fun EventRow(e: Event) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (e.status == "Running") Pulse()
            Text(e.status, fontWeight = bold, modifier = Modifier.weight(1f))
            Text(
                Instant.ofEpochMilli(e.time)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d · HH:mm")),
                fontSize = 12.sp,
            )
        }
        Text(label(e.model), fontSize = 14.sp)
    }
}

@Composable
internal fun Requests(vm: Studio) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Header(vm)
    LazyColumn(Modifier.padding(horizontal = 20.dp)) {
        item {
            Title("Requests")
            Text("Last 50 requests · no message content", Modifier.padding(vertical = 16.dp))
            EngineMonitor.running?.let { EventRow(it) }
            if (EngineMonitor.events.isEmpty()) Text("No completed requests yet.")
        }
        items(EngineMonitor.events) {
            HorizontalDivider()
            EventRow(it)
        }
        if (EngineMonitor.events.isNotEmpty())
            item { TextButton({ confirm = true }) { Text("Clear history") } }
    }
    if (confirm)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear request history?") },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton({
                    EngineMonitor.clear(ctx)
                    confirm = false
                }) {
                    Text("Clear")
                }
            },
        )
}
