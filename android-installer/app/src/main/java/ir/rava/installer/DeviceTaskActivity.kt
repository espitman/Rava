package ir.rava.installer

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.*

/** A foreground activity result keeps device consent separate from background chat IPC. */
class DeviceTaskActivity : ComponentActivity() {
    private lateinit var goal: String
    private lateinit var target: String
    private lateinit var recipient: String
    private val main = Handler(Looper.getMainLooper())
    private var access: DeviceAccess? = null
    private var provider: CodexProvider? = null
    private var ended = false
    private val steps = mutableListOf<String>()
    private var active by mutableStateOf(false)
    private var attempts = 0
    private var model = ""
    private var effort = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setResult(RESULT_CANCELED)
        recipient =
            callingPackage
                ?: run {
                    finish()
                    return
                }
        target = intent.getStringExtra("target_package").orEmpty()
        goal = intent.getStringExtra("goal")?.trim().orEmpty()
        if (
            savedInstanceState != null ||
                intent.action != "ir.rava.installer.action.DEVICE_TASK" ||
                !DevicePlan.validTarget(target) ||
                target == packageName ||
                goal.length !in 1..1200
        ) {
            stop("Invalid or interrupted device task")
            return
        }
        EngineMonitor.load(this)
        setContent {
            LocalView.current.filterTouchesWhenObscured = true
            MaterialTheme(colorScheme = lightColorScheme(primary = ink)) {
                Column(
                    Modifier.fillMaxSize()
                        .background(paper)
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Title("Device task", 42)
                    Text("REQUEST FROM", fontFamily = mono)
                    Text(recipient, fontWeight = bold)
                    Text("OPEN APP", fontFamily = mono)
                    Text(target, fontWeight = bold)
                    Text("REQUEST", fontFamily = mono)
                    SelectionContainerText(goal)
                    if (active) {
                        Text("Use the Rava panel in the requested app. Stop to cancel.")
                    } else {
                        Text(
                            "Review visible text before sending it to Codex. Approve each action separately. Only the result you approve goes back to the requesting app."
                        )
                        Text(
                            "Keep private messages, sign-in codes and payment details off screen. Stop ends this session. Android accessibility stays enabled until you turn it off."
                        )
                        if (DeviceAccess.connected == null) {
                            AccessGuide()
                            Text("Enable Rava Device Agent, then return here.")
                        } else {
                            Button(
                                onClick = { startTask() },
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = orange,
                                        contentColor = ink,
                                    ),
                            ) {
                                Text("Open app and review")
                            }
                        }
                    }
                    OutlinedButton(onClick = { stop("Canceled") }) { Text("Cancel") }
                }
            }
        }
    }

    private fun startTask() {
        if (active || ended) return
        val service = DeviceAccess.connected ?: return
        if (!service.attach(target) { stop("Stopped") }) {
            stop("Another device task is active")
            return
        }
        access = service
        active = true
        model =
            EngineMonitor.defaultModel
                .takeIf { it.startsWith("codex/") }
                ?.substringAfter('/')
                .orEmpty()
        effort = EngineMonitor.defaultEffort
        main.postDelayed({ stop("Device task timed out") }, 300_000)
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                packageManager
                    .getLaunchIntentSenderForPackage(target)
                    .sendIntent(this, 0, null, null, null)
            } else {
                val launch = packageManager.getLaunchIntentForPackage(target)
                if (launch == null) {
                    ready("Open the requested app manually, then tap Review screen.")
                    return
                }
                startActivity(launch)
            }
            ready()
        } catch (_: android.content.IntentSender.SendIntentException) {
            stop("No launcher activity for this package")
        } catch (_: android.content.ActivityNotFoundException) {
            stop("No launcher activity for this package")
        } catch (_: SecurityException) {
            stop("Android blocked this launch")
        }
    }

    private fun ready(info: String = "") {
        access?.show(target, info, listOf("Review screen" to { review() }))
    }

    private fun review() {
        val service = access ?: return
        val screen =
            service.read()
                ?: run {
                    ready("Open the requested app on a readable, non-sensitive screen.")
                    return
                }
        val choices = mutableListOf<Pair<String, () -> Unit>>("Back" to { ready() })
        if (model.isNotEmpty() && attempts < 8) choices.add("Ask Codex" to { ask(screen) })
        if (screen.lines.isNotEmpty())
            choices.add("Preview result" to { result(screen.lines.joinToString("\n")) })
        val note =
            when {
                model.isEmpty() -> "Set a Codex default in Models to enable AI."
                attempts >= 8 -> "AI step limit reached."
                else -> "Ask Codex sends the request, previous steps and this text to $model."
            }
        service.show("Review", "$note\n\n${screen.preview()}", choices)
    }

    private fun ask(screen: Screen) {
        val service = access ?: return
        if (attempts >= 8 || model.isEmpty() || provider != null) return
        attempts++
        service.show("Asking Codex", "Step $attempts of 8", emptyList())
        val engine = CodexProvider(applicationContext)
        provider = engine
        engine.send(
            ChatProvider.Request(
                model,
                null,
                DevicePlan.prompt(goal, screen, steps),
                effort,
                null,
                true,
            ),
            object : ChatProvider.Result<ChatProvider.Response> {
                override fun onError(error: String?) {
                    main.post {
                        if (provider !== engine) return@post
                        provider = null
                        engine.close()
                        ready("Codex could not complete this step. Check your account and model.")
                    }
                }

                override fun onSuccess(value: ChatProvider.Response) {
                    main.post {
                        if (provider !== engine) return@post
                        provider = null
                        engine.close()
                        val plan = runCatching { DevicePlan.parse(value.text, screen) }.getOrNull()
                        when (plan) {
                            is DevicePlan.Answer -> result(plan.text)
                            is DevicePlan.Step -> confirm(screen, plan)
                            null -> ready("No valid suggestion. No action was taken.")
                        }
                    }
                }
            },
        )
    }

    private fun confirm(screen: Screen, step: DevicePlan.Step) {
        val service = access ?: return
        val control = screen.controls[step.index]
        val description =
            listOf(control.action, control.label, step.value)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        service.show(
            "Suggested action",
            "$target\n$description",
            listOf(
                "Skip" to { ready() },
                "Approve once" to
                    {
                        if (service.applyStep(screen, step)) {
                            steps.add(description)
                            ready("Action requested. Review the updated screen.")
                        } else ready("Screen changed or action unavailable. Review again.")
                    },
            ),
        )
    }

    private fun result(text: String) {
        access?.show(
            "Return to $recipient",
            text,
            listOf(
                "Back" to { ready() },
                "Send result" to
                    {
                        if (!ended) {
                            setResult(Activity.RESULT_OK, Intent().putExtra("text", text))
                            cleanup()
                            finish()
                        }
                    },
            ),
        )
    }

    private fun stop(reason: String) {
        if (ended) return
        setResult(RESULT_CANCELED, Intent().putExtra("error", reason))
        cleanup()
        finish()
    }

    private fun cleanup() {
        ended = true
        main.removeCallbacksAndMessages(null)
        access?.detach()
        access = null
        val old = provider
        provider = null
        old?.close()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }
}

@Composable
private fun SelectionContainerText(value: String) {
    Text(value, Modifier.fillMaxWidth().background(ink, round).padding(14.dp), color = paper)
}
