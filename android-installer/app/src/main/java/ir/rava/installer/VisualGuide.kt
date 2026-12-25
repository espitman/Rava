package ir.rava.installer

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

private data class Panel(
    val result: String,
    val title: String,
    val body: String,
    val heading: String,
    val icon: ImageVector,
    val row: String,
    val hint: String,
    val end: ImageVector = icons.ChevronRight,
)

private val setup =
    listOf(
        Panel(
            "Find the services list",
            "Find Accessibility",
            "Open Android settings below. If the shortcut is unavailable, search Settings for “Accessibility”. Menu names vary by phone.",
            "Settings",
            icons.AccessibilityNew,
            "Accessibility",
            "Search settings",
            icons.Search,
        ),
        Panel(
            "Select Rava Device Agent",
            "Find the service",
            "Look for Downloaded apps, Installed apps or Installed services. Some phones list Rava Device Agent directly under Accessibility.",
            "Accessibility",
            icons.Widgets,
            "Installed services",
            "Apps and services",
        ),
        Panel(
            "Read the permission warning",
            "Enable Device Agent",
            "Tap Rava Device Agent. Read Android’s warning and enable the service only if you trust Rava. If the switch is disabled, open the help below.",
            "Accessibility services",
            icons.TouchApp,
            "Rava Device Agent",
            "Use service",
            icons.ToggleOn,
        ),
        Panel(
            "Return to Rava after confirming",
            "Review the warning",
            "Some phones show a countdown and an acknowledgement box. Read the risks. If you agree, select the box, wait for the timer and tap OK or Allow. Otherwise, tap Cancel.",
            "Android permission",
            icons.CheckBox,
            "Allow access",
            "Only if you trust this app",
            icons.Check,
        ),
        Panel(
            "Select your preferred model",
            "Return to Rava",
            "Check for “Accessibility enabled” in Device Agent. For AI suggestions, sign in and choose a Codex default in Models. Local review works without a model.",
            "Rava",
            icons.Layers,
            "Models",
            "Choose a Codex default",
        ),
    )

private val tasks =
    listOf(
        Panel(
            "Review the destination app",
            "Start a task",
            "A connected app sends a request to Rava. Check the caller, destination and goal before opening the app.",
            "Device task",
            icons.OpenInNew,
            "Open app and review",
            "Find the lowest price",
        ),
        Panel(
            "Check the text before sharing",
            "Check the text",
            "In the floating Rava panel, tap Review screen. Only accessible text in the target app can be read. Avoid sign-in codes, payment details and private content.",
            "Rava panel",
            icons.Visibility,
            "Review screen",
            "Visible text only",
        ),
        Panel(
            "Review the suggestion",
            "Choose what to share",
            "Preview result keeps the review local. Ask Codex sends the goal, visible text, available controls and previous steps to the selected model.",
            "Screen review",
            icons.AutoAwesome,
            "Ask Codex",
            "Or use Preview result",
        ),
        Panel(
            "Review the updated screen",
            "Approve one action",
            "Check each suggested tap, scroll or search edit. Choose Approve once or Skip. Review the updated screen again. Tasks allow eight model calls and last up to five minutes.",
            "Suggested action",
            icons.TouchApp,
            "Approve once",
            "Scroll down",
            icons.Check,
        ),
        Panel(
            "Return to the requesting app",
            "Return the result",
            "Send result returns the previewed text to the caller. Stop cancels without sending it. Accessibility stays on until you disable it in Android settings.",
            "Result preview",
            icons.Send,
            "Send result",
            "Return to the requesting app",
        ),
    )

private val restriction =
    Panel(
        "Go back to Accessibility settings",
        "Restricted setting",
        "Tap the disabled service once and dismiss the warning. Open Rava app info. Look in the ⋮ menu or scroll to Advanced settings. Choose Allow restricted settings only if you trust Rava, then confirm and return to Accessibility.",
        "App info   /   Rava",
        icons.LockOpen,
        "Allow restricted settings",
        "More options or Advanced settings",
        icons.MoreVert,
    )

private const val sceneMillis = 6200

private fun Float.segment(start: Float, end: Float): Float =
    FastOutSlowInEasing.transform(((this - start) / (end - start)).coerceIn(0f, 1f))

@Composable
private fun Diagram(steps: List<Panel>, progress: Float) {
    val clock = progress * steps.size
    val index = clock.toInt().coerceAtMost(steps.lastIndex)
    val local = clock - index
    val morph = if (index == steps.lastIndex) 0f else local.segment(.85f, 1f)
    val panel = steps[index]
    val phase = clock * 1.65f
    Box(
        Modifier.fillMaxWidth().clip(round).background(ink).clearAndSetSemantics {
            contentDescription =
                "Example: ${panel.heading}, ${panel.row}. ${panel.hint}. ${panel.result}"
        }
    ) {
        Ribbon(
            Modifier.align(Alignment.TopEnd).offset(45.dp, (-29).dp).size(167.dp).graphicsLayer {
                rotationZ = 14f + 12f * kotlin.math.sin(phase)
                translationY = 14.dp.toPx() * kotlin.math.cos(phase)
            }
        )
        steps.forEachIndexed { i, item ->
            val current = i == index
            val incoming = i == index + 1
            val opacity = if (current) 1f - morph else if (incoming) morph else 0f
            val scale = if (current) 1f + .38f * morph else .78f + .22f * morph
            Column(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        alpha = opacity
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.82f, .57f)
                        scaleX = scale
                        scaleY = scale
                    }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Scene(item, if (current) local else 0f)
            }
        }
    }
}

@Composable
private fun Scene(panel: Panel, time: Float) {
    val travel = time.segment(.05f, .43f) - time.segment(.60f, .84f)
    val press = time.segment(.43f, .48f) - time.segment(.48f, .55f)
    val ripple = time.segment(.47f, .65f)
    val highlight = time.segment(.24f, .43f)
    val outcome = time.segment(.61f, .75f)
    val shape = RoundedCornerShape(12.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            panel.heading,
            Modifier.weight(1f, false).background(ink, shape).padding(end = 8.dp),
            fontWeight = bold,
            color = paper,
            fontSize = 17.sp,
        )
        Text(
            "DEMO",
            Modifier.background(paper, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
            color = ink,
            fontFamily = mono,
            fontSize = 10.sp,
        )
    }
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth(.94f).background(paper, shape).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                panel.hint,
                color = ink,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 5.dp),
            )
            Box(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth()
                        .graphicsLayer {
                            scaleX = 1 - press * .04f
                            scaleY = 1 - press * .04f
                        }
                        .background(orange.copy(.05f + .18f * highlight), shape)
                        .border(1.7.dp, orange.copy(.16f + .84f * highlight), shape)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(panel.icon, null, tint = ink, modifier = Modifier.size(21.dp))
                    Text(
                        panel.row,
                        Modifier.weight(1f),
                        fontSize = 14.sp,
                        fontWeight = bold,
                        color = ink,
                        lineHeight = 18.sp,
                    )
                    if (panel.end == icons.ToggleOn) {
                        Box(
                            Modifier.size(32.dp, 19.dp)
                                .background(lerp(Color.Gray, orange, ripple), CircleShape)
                        ) {
                            Box(
                                Modifier.offset(x = (2 + 13 * ripple).dp, y = 2.dp)
                                    .size(15.dp)
                                    .background(ink, CircleShape)
                            )
                        }
                    } else Icon(panel.end, null, tint = ink, modifier = Modifier.size(22.dp))
                }
                val tip = Modifier.align(Alignment.CenterEnd).offset(x = (-9).dp).size(30.dp)
                Canvas(tip) {
                    drawCircle(
                        orange.copy(.38f * (1 - ripple) * highlight),
                        radius = (11 + 21 * ripple).dp.toPx(),
                    )
                    drawCircle(
                        orange.copy((1 - ripple) * highlight),
                        radius = (12 + 23 * ripple).dp.toPx(),
                        style = Stroke(2.dp.toPx()),
                    )
                }
                Icon(
                    icons.TouchApp,
                    null,
                    tint = paper,
                    modifier =
                        tip.graphicsLayer {
                                translationX = ((travel - 1) * 134 + 7).dp.toPx()
                                translationY =
                                    ((1 - travel) * 27 - 30 * kotlin.math.sin(travel * 3.14f) + 14)
                                        .dp
                                        .toPx()
                                rotationZ = -25f + travel * 10
                                scaleX = 1 - press * .23f
                                scaleY = scaleX
                            }
                            .background(ink, CircleShape)
                            .padding(4.dp),
                )
            }
        }
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 27.dp), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier.graphicsLayer { alpha = 1 - outcome },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icons.TouchApp, null, tint = orange, modifier = Modifier.size(18.dp))
            Text("  Follow the pointer", color = paper, fontSize = 13.sp)
        }
        Row(
            Modifier.graphicsLayer {
                alpha = outcome
                translationY = (1 - outcome) * 12.dp.toPx()
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icons.ArrowForward, null, tint = orange, modifier = Modifier.size(18.dp))
            Text(
                panel.result,
                Modifier.padding(start = 7.dp),
                color = paper,
                fontSize = 13.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun MotionGuide(name: String, steps: List<Panel>) {
    val duration = steps.size * sceneMillis
    var running by rememberSaveable {
        mutableStateOf(android.animation.ValueAnimator.areAnimatorsEnabled())
    }
    var position by rememberSaveable { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(visible, focused, running, duration) {
        if (visible && focused && running) {
            animate(
                position,
                1f,
                animationSpec =
                    tween(
                        ((1 - position) * duration).toInt().coerceAtLeast(1),
                        easing = LinearEasing,
                    ),
            ) { value, _ ->
                position = value
            }
            running = false
        }
    }
    val done = position >= 1f
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), fontFamily = mono, fontSize = 12.sp, color = fg)
            IconButton(
                onClick = {
                    if (done) {
                        position = 0f
                        running = true
                    } else running = !running
                },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    if (done) icons.Replay else if (running) icons.Pause else icons.PlayArrow,
                    if (done) "Replay guide" else if (running) "Pause guide" else "Play guide",
                    tint = fg,
                )
            }
        }
        Box(
            Modifier.onGloballyPositioned {
                visible = it.boundsInWindow().height > it.size.height * .7f
            }
        ) {
            Diagram(steps, position)
        }
        // Reserve the tallest caption so controls below the movie stay in place.
        val clock = position * steps.size
        val index = clock.toInt().coerceAtMost(steps.lastIndex)
        val blend = if (index == steps.lastIndex) 0f else (clock - index).segment(.85f, 1f)
        Box {
            steps.forEachIndexed { i, item ->
                val opacity =
                    when (i) {
                        index -> 1f - blend
                        index + 1 -> blend
                        else -> 0f
                    }
                Column(
                    Modifier.graphicsLayer {
                            alpha = opacity
                            translationY = (i - index - blend) * 14.dp.toPx()
                        }
                        .then(if (opacity < .5f) Modifier.clearAndSetSemantics {} else Modifier),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(item.title, fontWeight = bold, fontSize = 21.sp)
                    Text(item.body, lineHeight = 22.sp)
                }
            }
        }
    }
}

@Composable
internal fun AccessGuide() {
    val ctx = LocalContext.current
    var help by rememberSaveable { mutableStateOf(false) }
    fun launch(intent: Intent) {
        try {
            ctx.startActivity(intent)
        } catch (e: RuntimeException) {
            if (e !is android.content.ActivityNotFoundException && e !is SecurityException) throw e
            Toast.makeText(
                    ctx,
                    "Open Settings manually and search for Accessibility or Rava.",
                    Toast.LENGTH_LONG,
                )
                .show()
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MotionGuide("SETUP GUIDE", setup)
        Button(
            onClick = { launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = orange, contentColor = ink),
        ) {
            Text("Accessibility settings", fontWeight = bold)
            Spacer(Modifier.width(6.dp))
            Icon(icons.ArrowOutward, null)
        }
        Row(
            Modifier.fillMaxWidth().clickable { help = !help }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icons.Lock, null, Modifier.size(19.dp))
            Text(
                "Restricted setting?",
                Modifier.weight(1f).padding(horizontal = 9.dp),
                fontWeight = bold,
            )
            Icon(
                if (help) icons.ExpandLess else icons.ExpandMore,
                if (help) "Collapse help" else "Expand help",
            )
        }
        AnimatedVisibility(help) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                MotionGuide("APP INFO", listOf(restriction))
                Text(
                    "If the shortcut fails, open Settings → Apps → Rava. Some devices or work profiles do not allow this change.",
                    fontSize = 14.sp,
                )
            }
        }
        OutlinedButton(
            onClick = {
                launch(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", ctx.packageName, null),
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, fg),
        ) {
            Text("Open Rava app info", color = fg)
        }
    }
}

@Composable
internal fun TaskGuide() {
    MotionGuide("TASK GUIDE", tasks)
}
