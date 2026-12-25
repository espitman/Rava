package ir.rava.installer

import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

class PaperActivity : ComponentActivity() {
    private val vm by viewModels<Studio>()

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Paper(vm) }
    }
}

internal val paper = Color(0xFFF8EFE1)
internal val ink = Color(0xFF0B0B0B)
internal val orange = Color(0xFFFF5306)
internal val icons = Icons.Outlined
internal val round = RoundedCornerShape(18.dp)
internal val bold = FontWeight.Black
internal val mono = FontFamily.Monospace
internal val fg: Color
    @Composable get() = LocalContentColor.current
internal val bg: Color
    @Composable get() = if (fg == ink) paper else ink

internal fun label(id: String) =
    id.substringAfter('/')
        .replace("gpt-", "GPT-")
        .replace("-astra", " Astra")
        .replace("-sol", " Sol")
        .replace("-luna", " Luna")
        .replace("-terra", " Terra")

@Composable
internal fun Action(icon: ImageVector, name: String, click: () -> Unit) {
    IconButton(onClick = click) { Icon(icon, name, Modifier.size(25.dp)) }
}

@Composable
internal fun Title(value: String, size: Int = 50) {
    Text(
        value,
        fontWeight = bold,
        fontSize = size.sp,
        lineHeight = (size * .98).sp,
        letterSpacing = (-size * .058).sp,
    )
}

@Composable
internal fun Ribbon(m: Modifier) {
    Image(painterResource(R.drawable.ribbon), null, m, contentScale = ContentScale.FillBounds)
}

@Composable
internal fun Art(index: Int, m: Modifier) {
    val atlas = ImageBitmap.imageResource(R.drawable.atlas)
    Canvas(m.clipToBounds()) {
        val n = atlas.width / 2
        val w = size.width.toInt()
        val h = size.height.toInt()
        val side = maxOf(w, h)
        drawImage(
            atlas,
            IntOffset(index % 2 * n + 2, index / 2 * n + 2),
            IntSize(n - 4, n - 4),
            IntOffset((w - side) / 2, (h - side) / 2),
            IntSize(side, side),
            filterQuality = FilterQuality.Medium,
        )
    }
}

@Composable
internal fun Header(vm: Studio) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Action(icons.ArrowBack, "Back") { vm.back() }
        Spacer(Modifier.weight(1f))
        if (vm.page == Page.Library) Action(icons.AddComment, "New chat") { vm.open() }
    }
}

@Composable
private fun Paper(vm: Studio) {
    val night = vm.theme == "Ink" || (vm.theme == "System" && isSystemInDarkTheme())
    val dark = vm.page == Page.Chat || vm.page == Page.Models || night
    val host = LocalContext.current as PaperActivity
    SideEffect {
        val bars =
            androidx.core.view.WindowCompat.getInsetsController(host.window, host.window.decorView)
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
    }
    BackHandler(vm.page != Page.Home) { vm.back() }
    val pages = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.error) {
        if (vm.error.isNotBlank()) {
            snackbar.showSnackbar(vm.error)
            vm.error = ""
        }
    }
    var attach by remember(vm.page) { mutableStateOf(false) }
    MaterialTheme(
        colorScheme =
            if (dark) darkColorScheme(primary = orange) else lightColorScheme(primary = orange)
    ) {
        AnimatedContent(
            vm.page,
            transitionSpec = {
                if (vm.reverse) {
                    // Reveal the previous page in place underneath the departing page.
                    ContentTransform(
                        targetContentEnter = EnterTransition.None,
                        initialContentExit =
                            fadeOut(tween(165)) + slideOutHorizontally(tween(250)) { it / 8 },
                        targetContentZIndex = -1f,
                        sizeTransform = null,
                    )
                } else {
                    (fadeIn(tween(240, 45)) + slideInHorizontally(tween(320)) { it / 5 }) togetherWith
                        (fadeOut(tween(165)) + slideOutHorizontally(tween(250)) { -it / 8 })
                }
            },
            label = "Page",
        ) { screen ->
            val stateKey =
                remember(screen) {
                    if (screen == Page.Models && vm.forChat) "console-models" else screen.name
                }
            pages.SaveableStateProvider(stateKey) {
                CompositionLocalProvider(
                    LocalContentColor provides
                        if (night || screen == Page.Models || screen == Page.Chat) paper else ink
                ) {
                    Box(Modifier.fillMaxSize().background(bg)) {
                        if (screen in listOf(Page.Home, Page.Library)) {
                            val h = if (screen == Page.Home) 312.dp else 172.dp
                            Box(Modifier.align(Alignment.TopEnd).width(265.dp).height(h)) {
                                Ribbon(Modifier.fillMaxSize().offset(x = 64.dp))
                                Box(
                                    Modifier.fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                .77f to Color.Transparent,
                                                1f to bg,
                                            )
                                        )
                                )
                                Box(
                                    Modifier.fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                0f to bg,
                                                .52f to bg.copy(.42f),
                                                .74f to Color.Transparent,
                                            )
                                        )
                                )
                            }
                        }
                        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                            when (screen) {
                                Page.Home -> Dashboard(vm)
                                Page.Integration -> Integration(vm)
                                Page.Agent -> AgentSettings(vm)
                                Page.Requests -> Requests(vm)
                                Page.Chat -> Conversation(vm, Modifier.weight(1f))
                                Page.Library -> Library(vm)
                                Page.Models -> Models(vm)
                                Page.Settings,
                                Page.Engine -> Settings(vm, screen)
                            }
                            if (screen == Page.Chat) PromptBar(vm) { attach = true }
                        }
                        SnackbarHost(
                            snackbar,
                            Modifier.align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 86.dp),
                        )
                        if (attach && screen == Page.Chat) Attach(vm) { attach = false }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RowScope.Tile(name: String, icon: ImageVector, action: () -> Unit) {
    Column(
        Modifier.weight(1f)
            .clip(round)
            .border(1.5.dp, fg, round)
            .clickable(onClick = action)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(38.dp))
        Text(name, fontSize = 16.sp, fontWeight = bold)
    }
}

@Composable
internal fun Cover(title: String, index: Int, m: Modifier, click: () -> Unit) {
    Box(m.clip(round).background(ink).clickable(onClick = click)) {
        Art(index, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(.65f), Color.Transparent))
                )
        )
        Text(
            title,
            Modifier.padding(14.dp),
            color = paper,
            fontSize = 26.sp,
            lineHeight = 28.sp,
            letterSpacing = (-1).sp,
            fontWeight = bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
