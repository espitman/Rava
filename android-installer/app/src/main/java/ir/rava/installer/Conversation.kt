package ir.rava.installer

import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.util.Locale
import kotlinx.coroutines.*

@Composable
internal fun PromptBar(vm: Studio, attach: () -> Unit) {
    val voice =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                vm.draft += it
            }
        }
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(30.dp))
            .background(ink)
            .border(1.dp, Color.DarkGray, RoundedCornerShape(30.dp))
            .padding(6.dp)
    ) {
        vm.photo?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    it.asImageBitmap(),
                    "Attached image",
                    Modifier.padding(8.dp).size(66.dp).clip(round),
                )
                Action(icons.Close, "Remove photo") { vm.photo = null }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                vm.draft,
                { vm.draft = it },
                Modifier.weight(1f).padding(horizontal = 13.dp),
                textStyle =
                    TextStyle(
                        color = paper,
                        fontSize = 17.sp,
                        textDirection = TextDirection.Content,
                    ),
                cursorBrush = SolidColor(orange),
                maxLines = 6,
                decorationBox = { field ->
                    if (vm.draft.isEmpty())
                        Text("Ask Rava anything", fontSize = 16.sp, color = Color.LightGray)
                    field()
                },
            )
            VerticalDivider(Modifier.height(24.dp), color = Color.Gray)
            CompositionLocalProvider(LocalContentColor provides paper) {
                Action(icons.Add, "Attach", attach)
            }
            val send = vm.draft.isNotBlank() || vm.photo != null
            IconButton(
                {
                    when {
                        vm.busy -> vm.cancel()
                        send -> vm.send()
                        else ->
                            runCatching {
                                    voice.launch(
                                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                            .putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                            )
                                    )
                                }
                                .onFailure { vm.error = "Voice input unavailable" }
                    }
                },
                Modifier.size(44.dp).background(orange, CircleShape),
            ) {
                Icon(
                    when {
                        vm.busy -> icons.Stop
                        send -> icons.Send
                        else -> icons.GraphicEq
                    },
                    if (vm.busy) "Stop" else if (send) "Send" else "Dictate",
                    tint = paper,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Attach(vm: Studio, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) vm.photo = bitmap
            close()
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) close()
            else
                scope.launch {
                    runCatching {
                            withContext(Dispatchers.IO) {
                                val resolver = context.contentResolver
                                if (resolver.getType(uri)?.startsWith("image/") == true) {
                                    val opts =
                                        BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    resolver.openInputStream(uri)?.use {
                                        BitmapFactory.decodeStream(it, null, opts)
                                    }
                                    while (
                                        maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize >
                                            1600
                                    ) opts.inSampleSize *= 2
                                    opts.inJustDecodeBounds = false
                                    val image =
                                        resolver.openInputStream(uri)?.use {
                                            BitmapFactory.decodeStream(it, null, opts)
                                        }
                                    withContext(Dispatchers.Main) {
                                        vm.photo = requireNotNull(image)
                                    }
                                } else {
                                    val text =
                                        resolver.openInputStream(uri)!!.bufferedReader().use {
                                            val buffer = CharArray(60001)
                                            var n = 0
                                            while (n < buffer.size) {
                                                val count = it.read(buffer, n, buffer.size - n)
                                                if (count < 0) break
                                                n += count
                                            }
                                            require(n <= 60000)
                                            String(buffer, 0, n)
                                        }
                                    withContext(Dispatchers.Main) { vm.draft += "\n" + text }
                                }
                            }
                        }
                        .onFailure {
                            vm.error = "Choose a photo or text file under 60,000 characters."
                        }
                    close()
                }
        }
    ModalBottomSheet(onDismissRequest = close, containerColor = paper, contentColor = ink) {
        Column(Modifier.padding(20.dp)) {
            Title("+  Add to chat", 28)
            Row(
                Modifier.padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Tile("Camera", icons.PhotoCamera) {
                    runCatching { camera.launch(null) }
                        .onFailure {
                            vm.error = "Camera unavailable"
                            close()
                        }
                }
                Tile("Photos", icons.PhotoLibrary) { picker.launch(arrayOf("image/*")) }
                Tile("Files", icons.Description) {
                    picker.launch(arrayOf("text/*", "application/json"))
                }
            }
            vm.photo?.let { Image(it.asImageBitmap(), null, Modifier.height(150.dp).clip(round)) }
        }
    }
}

@Composable
internal fun Conversation(vm: Studio, m: Modifier) {
    val messages = vm.chat?.messages.orEmpty()
    val scroll = rememberLazyListState()
    var lastThread by rememberSaveable { mutableStateOf<String?>(null) }
    var lastSize by rememberSaveable { mutableIntStateOf(-1) }
    val clip = LocalClipboardManager.current
    val ctx = LocalContext.current
    val speech = remember { TextToSpeech(ctx) {} }
    DisposableEffect(Unit) { onDispose { speech.shutdown() } }
    Column(m.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(paper),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides ink) {
                Action(icons.Menu, "Library") { vm.go(Page.Library) }
                Row(
                    Modifier.weight(1f).clickable { vm.go(Page.Models) },
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        label(vm.model),
                        fontSize = 17.sp,
                        fontWeight = bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, false),
                    )
                    Icon(icons.ExpandMore, "Model studio")
                }
                Action(icons.AddComment, "New chat") { vm.open() }
            }
        }
        LaunchedEffect(vm.chat?.id, messages.size, vm.partial) {
            val changed = lastThread != vm.chat?.id || lastSize != messages.size
            if (messages.isNotEmpty() && (changed || (vm.busy && !scroll.canScrollForward))) {
                scroll.scrollToItem(if (vm.busy) messages.size else messages.lastIndex)
            }
            lastThread = vm.chat?.id
            lastSize = messages.size
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = scroll,
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            itemsIndexed(messages) { i, msg ->
                if (msg.user)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        SelectionContainer {
                            Text(
                                msg.text,
                                Modifier.widthIn(max = 300.dp)
                                    .background(paper, round)
                                    .padding(14.dp),
                                color = ink,
                                fontSize = 17.sp,
                                style = TextStyle(textDirection = TextDirection.Content),
                            )
                        }
                    }
                else
                    Column {
                        Answer(msg.text)
                        Row(
                            Modifier.fillMaxWidth().padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                    "Copy" to icons.ContentCopy,
                                    "Retry" to icons.Refresh,
                                    "Speak" to icons.VolumeUp,
                                )
                                .forEach { (name, icon) ->
                                    Row(
                                        Modifier.clip(CircleShape)
                                            .border(1.dp, paper, CircleShape)
                                            .clickable {
                                                when (name) {
                                                    "Copy" ->
                                                        clip.setText(AnnotatedString(msg.text))
                                                    "Retry" ->
                                                        if (!vm.busy) {
                                                            vm.draft =
                                                                messages
                                                                    .getOrNull(i - 1)
                                                                    ?.text
                                                                    .orEmpty()
                                                            vm.send()
                                                        }
                                                    else -> {
                                                        speech.language =
                                                            if (msg.text.any { it in '؀'..'ۿ' })
                                                                Locale("fa")
                                                            else Locale.ENGLISH
                                                        if (
                                                            speech.speak(
                                                                msg.text,
                                                                TextToSpeech.QUEUE_FLUSH,
                                                                null,
                                                                "answer",
                                                            ) == TextToSpeech.ERROR
                                                        )
                                                            vm.error = "Speech unavailable"
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(icon, null, Modifier.size(17.dp))
                                        Text(" " + name, fontSize = 13.sp)
                                    }
                                }
                        }
                    }
            }
            if (vm.busy) item { Answer(vm.partial.ifBlank { "Thinking…" }) }
        }
    }
}

@Composable
private fun Answer(body: String) {
    val clip = LocalClipboardManager.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ribbon(Modifier.size(28.dp))
        Text("  Rava", fontSize = 18.sp, fontWeight = bold)
    }
    val fence = 96.toChar().toString().repeat(3)
    val images = Regex("""!\[([^\]]*)\]\((https://[^\s)]+)\)""")
    body.split(fence).forEachIndexed { i, part ->
        if (i % 2 == 1) {
            val code = part.substringAfter('\n').trimEnd()
            Column(
                Modifier.fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .clip(round)
                    .background(Color(0xff202020))
            ) {
                Row(
                    Modifier.background(Color(0xff303030)).padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(part.substringBefore('\n', "Code"), Modifier.weight(1f), fontFamily = mono)
                    Action(icons.ContentCopy, "Copy code") { clip.setText(AnnotatedString(code)) }
                }
                SelectionContainer {
                    Text(
                        buildAnnotatedString {
                            append(code)
                            Regex(
                                    """\b(fun|val|var|def|class|return|import|const|let|if|else|function)\b|"[^"]*""" +
                                        "\""
                                )
                                .findAll(code)
                                .forEach {
                                    addStyle(
                                        SpanStyle(
                                            if (it.value.startsWith('"')) Color.Yellow else orange
                                        ),
                                        it.range.first,
                                        it.range.last + 1,
                                    )
                                }
                        },
                        Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
                        fontFamily = mono,
                        fontSize = 15.sp,
                    )
                }
            }
        } else if (part.isNotBlank()) {
            SelectionContainer {
                Column {
                    part.trim().lines().forEach { line ->
                        val image = images.find(line)
                        if (image != null) {
                            val source = image.groupValues[2]
                            val uri = LocalUriHandler.current
                            coil.compose.AsyncImage(
                                source,
                                image.groupValues[1],
                                modifier =
                                    Modifier.fillMaxWidth().height(226.dp).clip(round).clickable {
                                        uri.openUri(source)
                                    },
                                contentScale = ContentScale.Crop,
                                error = painterResource(android.R.drawable.ic_menu_gallery),
                            )
                        }
                        val heading = line.startsWith("#")
                        Text(
                            buildAnnotatedString {
                                line
                                    .replace(images, "")
                                    .trimStart('#', ' ')
                                    .split("**")
                                    .forEachIndexed { n, s ->
                                        if (n % 2 == 1)
                                            withStyle(SpanStyle(fontWeight = bold)) { append(s) }
                                        else append(s)
                                    }
                            },
                            Modifier.fillMaxWidth().padding(top = 3.dp),
                            fontSize = if (heading) 28.sp else 18.sp,
                            fontWeight = if (heading) bold else FontWeight.Normal,
                            lineHeight = if (heading) 32.sp else 26.sp,
                            style = TextStyle(textDirection = TextDirection.Content),
                        )
                    }
                }
            }
        }
    }
}
