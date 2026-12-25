package ir.rava.installer

import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlinx.coroutines.*

private val levels = listOf("low", "medium", "high", "xhigh")

private fun family(id: String) = label(id).substringAfter(' ')

private fun version(id: String) = label(id).substringBefore(' ').removePrefix("GPT-")

@Composable
internal fun ColumnScope.Models(vm: Studio) {
    val chat = remember { vm.forChat }
    var id by rememberSaveable {
        mutableStateOf(
            if (chat) vm.model
            else EngineMonitor.defaultModel.ifEmpty { vm.models.firstOrNull() ?: vm.model }
        )
    }
    var level by rememberSaveable {
        mutableIntStateOf(
            levels.indexOf(if (chat) vm.effort else EngineMonitor.defaultEffort).coerceAtLeast(0)
        )
    }
    val rotation by
        androidx.compose.animation.core.animateFloatAsState(
            level * 22f,
            androidx.compose.animation.core.spring(dampingRatio = .8f),
            label = "Effort",
        )
    val supports = id.startsWith("codex/")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Action(icons.Close, "Close") { vm.back() }
        Text("Model studio", Modifier.weight(1f), fontWeight = bold, fontSize = 20.sp)
        if (vm.refreshing) CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp))
        else Action(icons.Refresh, "Refresh models") { vm.refresh() }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
        item {
            AnimatedContent(
                id,
                transitionSpec = {
                    (slideInVertically { it / 3 } + fadeIn()) togetherWith
                        (slideOutVertically { -it / 3 } + fadeOut())
                },
                label = "Model name",
            ) { selected ->
                Row {
                    Text(
                        family(selected),
                        fontWeight = bold,
                        fontSize = if (family(selected).length < 6) 90.sp else 31.sp,
                        letterSpacing = (-3).sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f, false),
                    )
                    if (selected.startsWith("codex/"))
                        Text(version(selected), fontWeight = bold, fontSize = 32.sp, color = orange)
                }
            }
            if (supports) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.sizeIn(maxWidth = 330.dp)
                            .fillMaxWidth(.88f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures { p ->
                                    val a = atan2(p.x - size.width / 2, p.y * -1 + size.height / 2)
                                    level = ((a * 180 / PI + 120) / 80).roundToInt().coerceIn(0, 3)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Art(0, Modifier.fillMaxSize().rotate(rotation - 44f))
                        Canvas(Modifier.fillMaxSize()) {
                            for (i in -24..24) {
                                val angle = i * 5 * PI / 180
                                val unit = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                                val r = size.width * .25f
                                drawLine(
                                    paper,
                                    center + unit * r,
                                    center +
                                        unit * (r - if (i % 4 == 0) 10.dp.toPx() else 5.dp.toPx()),
                                    1.dp.toPx(),
                                )
                                if (i == 0) {
                                    val pointer = (rotation / 22 * 80 - 120) * PI / 180
                                    val dir =
                                        Offset(sin(pointer).toFloat(), -cos(pointer).toFloat())
                                    drawLine(
                                        orange,
                                        center + dir * r * .75f,
                                        center + dir * r * 1.35f,
                                        3.dp.toPx(),
                                    )
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("REASONING", fontSize = 10.sp, fontFamily = mono)
                            AnimatedContent(level, label = "Reasoning") {
                                Title(listOf("Low", "Medium", "High", "Extra")[it], 29)
                            }
                        }
                    }
                }
                Canvas(
                    Modifier.fillMaxWidth().height(36.dp).pointerInput(Unit) {
                        detectTapGestures {
                            level = (it.x / size.width * 3).roundToInt().coerceIn(0, 3)
                        }
                    }
                ) {
                    val pad = 12.dp.toPx()
                    drawLine(
                        Color.Gray,
                        Offset(pad, center.y),
                        Offset(size.width - pad, center.y),
                        2.dp.toPx(),
                    )
                    repeat(4) { i ->
                        drawCircle(
                            if (i == level) orange else paper,
                            if (i == level) 8.dp.toPx() else 4.dp.toPx(),
                            Offset(pad + (size.width - 2 * pad) * i / 3, center.y),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("Low", "Medium", "High", "Extra").forEachIndexed { i, t ->
                        Text(
                            t,
                            Modifier.clickable { level = i },
                            color = if (i == level) orange else paper,
                        )
                    }
                }
            }
        }
        if (!chat)
            item {
                Text(
                    "Applies to apps using rava/default. Explicit model requests stay unchanged.",
                    Modifier.padding(vertical = 10.dp),
                    fontSize = 13.sp,
                    color = Color.LightGray,
                )
            }
        items(vm.models.distinct()) { key ->
            HorizontalDivider(color = Color.DarkGray)
            Row(
                Modifier.fillMaxWidth().clickable { id = key }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint =
                    when (family(key)) {
                        "Sol" -> Color(0xFFFFBE00)
                        "Terra" -> Color(0xFF3058FF)
                        else -> null
                    }
                Image(
                    painterResource(R.drawable.ribbon),
                    null,
                    Modifier.size(52.dp, 38.dp).rotate(35f),
                    colorFilter = tint?.let { ColorFilter.tint(it, BlendMode.SrcAtop) },
                )
                Text(
                    if (key.startsWith("codex/")) family(key) + " " + version(key) else label(key),
                    Modifier.padding(start = 16.dp).weight(1f),
                    fontWeight = bold,
                    fontSize = 21.sp,
                )
                Icon(
                    if (key == id) icons.CheckCircle else icons.RadioButtonUnchecked,
                    null,
                    tint = if (key == id) orange else paper,
                )
            }
        }
        item { TextButton({ vm.loadGoogle() }) { Text("Load Google models") } }
    }
    Box(
        Modifier.fillMaxWidth()
            .padding(18.dp)
            .clip(round)
            .background(orange)
            .clickable { vm.select(id, levels[level]) }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            (if (chat) "Use " else "Set default · ") +
                (if (supports) family(id) + " " + version(id) else label(id)) +
                " ↗",
            color = ink,
            fontWeight = bold,
            fontSize = 20.sp,
        )
    }
}
