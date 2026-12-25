package ir.rava.installer

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

internal data class Entry(val user: Boolean, val text: String)

internal data class Chat(
    val id: String,
    val title: String,
    val model: String,
    val thread: String?,
    val time: Long,
    val messages: List<Entry>,
    val pinned: Boolean = false,
    val archived: Boolean = false,
) {
    fun json() =
        JSONObject()
            .put("id", id)
            .put("title", title)
            .put("model", model)
            .put("conversation_id", thread.orEmpty())
            .put("updated_at", time)
            .put("pinned", pinned)
            .put("archived", archived)
            .put(
                "messages",
                JSONArray(
                    messages.map {
                        JSONObject()
                            .put("role", if (it.user) "user" else "assistant")
                            .put("content", it.text)
                    }
                ),
            )

    companion object {
        fun read(o: JSONObject): Chat {
            val a = o.getJSONArray("messages")
            return Chat(
                o.getString("id"),
                o.getString("title"),
                o.getString("model"),
                o.optString("conversation_id").ifBlank { null },
                o.optLong("updated_at"),
                List(a.length()) { i ->
                    val m = a.getJSONObject(i)
                    Entry(m.optString("role") == "user", m.optString("content"))
                },
                o.optBoolean("pinned"),
                o.optBoolean("archived"),
            )
        }
    }
}

internal enum class Page {
    Home,
    Chat,
    Library,
    Settings,
    Models,
    Engine,
    Requests,
    Integration,
    Agent,
}

internal class Studio(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("chat_archive", 0)
    private val codex = CodexProvider(app)
    private val google = AntigravityProvider(app)
    private var active: ChatProvider? = null
    private var ticket = 0
    var theme by mutableStateOf(prefs.getString("theme", "Paper")!!)
    var reverse by mutableStateOf(false)
    var page by mutableStateOf(Page.Home)
    private val stack = mutableListOf<Page>()
    var history by mutableStateOf(emptyList<Chat>())
    var chat by mutableStateOf<Chat?>(null)
    var draft by mutableStateOf("")
    var photo by mutableStateOf<Bitmap?>(null)
    var error by mutableStateOf("")
    var busy by mutableStateOf(false)
    var partial by mutableStateOf("")
    var model by mutableStateOf(prefs.getString("selected", "codex/gpt-6.3-astra")!!)
    var effort by mutableStateOf(prefs.getString("effort", "high")!!)
    var models by mutableStateOf(listOf(model))
    var account by mutableStateOf("Checking…")
    var refreshing by mutableStateOf(false)
    private var readable = true

    init {
        try {
            val a = JSONArray(prefs.getString("chats", "[]"))
            history = List(a.length()) { Chat.read(a.getJSONObject(it)) }
        } catch (_: Exception) {
            readable = false
            error = "Cannot read your archive. Saving is disabled to protect existing chats."
        }
        EngineMonitor.load(app)
        checkAccount()
        refresh()
    }

    fun go(dest: Page) {
        if (page == Page.Chat && dest == Page.Library && stack.lastOrNull() == Page.Library) {
            back()
            return
        }
        if (page != dest) {
            reverse = false
            stack.add(page)
            page = dest
        }
    }

    fun back() {
        reverse = true
        page = stack.removeLastOrNull() ?: Page.Home
    }

    fun open(item: Chat? = null) {
        if (busy && item?.id != chat?.id) {
            error = "Stop the current response first."
            return
        }
        reverse = false
        if (page == Page.Library) {
            if (stack.lastOrNull() == Page.Chat) stack.removeAt(stack.lastIndex)
            stack.add(Page.Library)
        }
        if (item != null) {
            model = item.model
        }
        if (item == null) model = prefs.getString("selected", models.firstOrNull() ?: model)!!
        chat = item
        page = Page.Chat
        draft = ""
        photo = null
    }

    fun appearance(value: String) {
        theme = value
        prefs.edit().putString("theme", value).apply()
    }

    val forChat
        get() = stack.lastOrNull() == Page.Chat

    fun select(id: String, level: String) {
        if (busy && forChat) {
            error = "Wait for the current response."
            return
        }
        if (page == Page.Models && stack.lastOrNull() != Page.Chat) {
            EngineMonitor.setDefault(getApplication(), id, level)
            back()
            return
        }
        if (model.substringBefore('/') != id.substringBefore('/') && chat != null) {
            chat = null
        }
        model = id
        effort = level
        prefs.edit().putString("selected", id).putString("effort", level).apply()
        back()
    }

    private fun ui(action: () -> Unit) {
        viewModelScope.launch { action() }
    }

    fun checkAccount() {
        codex.readAccount(
            object : CodexProvider.AccountListener {
                override fun onStatus(status: String?) {}

                override fun onAccount(authenticated: Boolean, type: String?, plan: String?) = ui {
                    account = if (authenticated) "Codex connected" else "Sign in to Codex"
                }

                override fun onError(message: String?) = ui { account = "Check account" }

                override fun onDeviceCode(url: String?, code: String?) {}

                override fun onLoginCompleted(success: Boolean, error: String?) {}
            }
        )
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        codex.listModels(
            object : ChatProvider.Result<List<ProviderModel>> {
                override fun onSuccess(value: List<ProviderModel>) = ui {
                    refreshing = false
                    models =
                        value.map { it.archiveId() } + models.filter { !it.startsWith("codex/") }
                    if (
                        chat == null &&
                            model.startsWith("codex/") &&
                            model !in models &&
                            value.isNotEmpty()
                    )
                        model = value.first().archiveId()
                }

                override fun onError(message: String) = ui {
                    refreshing = false
                    error = message
                }
            }
        )
    }

    fun loadGoogle() {
        google.checkReadiness(
            object : ChatProvider.Result<List<ProviderModel>> {
                override fun onSuccess(value: List<ProviderModel>) = ui {
                    models = (models + value.map { it.archiveId() }).distinct()
                }

                override fun onError(message: String) = ui { error = message }
            }
        )
    }

    fun update(item: Chat, delete: Boolean = false) {
        if (chat?.id == item.id) chat = if (delete) null else item
        history =
            (if (delete) emptyList() else listOf(item))
                .plus(history.filterNot { it.id == item.id })
                .sortedByDescending { it.time }
        if (readable)
            prefs.edit().putString("chats", JSONArray(history.map { it.json() }).toString()).apply()
    }

    fun cancel() {
        ticket++
        active?.cancel()
        active = null
        busy = false
        partial = ""
    }

    fun send() {
        if (busy) return
        val image = photo
        val prompt = draft.trim().ifBlank { if (image == null) return else "Describe this image." }
        if (!model.startsWith("codex/") && !model.startsWith("antigravity/")) {
            error = "Choose a supported provider to start a new session."
            return
        }
        val provider: ChatProvider = if (model.startsWith("codex/")) codex else google
        if (image != null && provider !== codex) {
            error = "Choose Codex to send images."
            return
        }
        val now = System.currentTimeMillis()
        val base =
            chat
                ?: Chat(
                    UUID.randomUUID().toString(),
                    prompt.take(42),
                    model,
                    null,
                    now,
                    emptyList(),
                )
        val next =
            base.copy(
                model = model,
                messages = base.messages + Entry(true, prompt),
                time = now,
                archived = false,
            )
        chat = next
        update(next)
        go(Page.Chat)
        busy = true
        active = provider
        partial = ""
        draft = ""
        photo = null
        val turn = ++ticket
        viewModelScope.launch {
            val url =
                image?.let {
                    withContext(Dispatchers.Default) {
                        val out = ByteArrayOutputStream()
                        it.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        "data:image/jpeg;base64," +
                            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    }
                }
            if (turn != ticket) return@launch
            provider.send(
                ChatProvider.Request(
                    model.substringAfter('/'),
                    base.thread,
                    prompt,
                    if (provider === codex) effort else null,
                    url,
                ),
                object : ChatProvider.Result<ChatProvider.Response> {
                    override fun onDelta(text: String) = ui {
                        if (turn == ticket && busy) partial += text
                    }

                    override fun onSuccess(value: ChatProvider.Response) = ui {
                        if (turn == ticket) {
                            val current = chat ?: next
                            update(
                                current.copy(
                                    thread = value.conversationId,
                                    messages =
                                        current.messages +
                                            Entry(false, value.text.ifBlank { partial }),
                                )
                            )
                            busy = false
                            active = null
                            partial = ""
                        }
                    }

                    override fun onError(message: String) = ui {
                        if (turn == ticket) {
                            busy = false
                            active = null
                            partial = ""
                            error = message
                            if (draft.isEmpty()) {
                                draft = prompt
                                photo = image
                            }
                        }
                    }
                },
            )
        }
    }

    override fun onCleared() {
        codex.close()
        google.close()
    }
}
