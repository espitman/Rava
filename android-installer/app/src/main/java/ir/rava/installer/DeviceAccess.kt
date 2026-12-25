package ir.rava.installer

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** No accessibility event stream. A user gesture initiates each snapshot. */
class DeviceAccess : AccessibilityService() {
    companion object {
        internal var connected by mutableStateOf<DeviceAccess?>(null)
            private set
    }

    private var panel: LinearLayout? = null
    private var stopTask: (() -> Unit)? = null
    private var target = ""
    private val windows
        get() = getSystemService(WindowManager::class.java)

    override fun onServiceConnected() {
        connected = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopTask?.invoke()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        if (connected === this) connected = null
        stopTask?.invoke()
        detach()
    }

    internal fun attach(pkg: String, stop: () -> Unit): Boolean {
        if (stopTask != null || connected !== this) return false
        target = pkg
        stopTask = stop
        return true
    }

    internal fun detach() {
        stopTask = null
        target = ""
        panel?.let { runCatching { windows.removeViewImmediate(it) } }
        panel = null
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    internal fun show(title: String, detail: String, actions: List<Pair<String, () -> Unit>>) {
        if (stopTask == null) return
        val root =
            panel
                ?: LinearLayout(this).also {
                    it.orientation = LinearLayout.VERTICAL
                    it.setPadding(dp(14), dp(10), dp(14), dp(10))
                    it.background =
                        GradientDrawable().apply {
                            setColor(Color.rgb(17, 17, 17))
                            cornerRadius = dp(18).toFloat()
                        }
                    val params =
                        WindowManager.LayoutParams(
                                minOf(resources.displayMetrics.widthPixels - dp(20), dp(450)),
                                WindowManager.LayoutParams.WRAP_CONTENT,
                                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                    WindowManager.LayoutParams.FLAG_SECURE,
                                PixelFormat.TRANSLUCENT,
                            )
                            .apply {
                                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                                y = dp(14)
                            }
                    try {
                        windows.addView(it, params)
                    } catch (_: RuntimeException) {
                        stopTask?.invoke()
                        return
                    }
                    panel = it
                }
        root.removeAllViews()
        fun button(label: String, action: () -> Unit) =
            Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 14f
                filterTouchesWhenObscured = true
                setTextColor(Color.BLACK)
                background =
                    GradientDrawable().apply {
                        setColor(if (label == "Stop") Color.WHITE else Color.rgb(255, 111, 45))
                        cornerRadius = dp(12).toFloat()
                    }
                setOnClickListener { if (isAttachedToWindow) action() }
            }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(
            TextView(this).apply {
                text = "Rava · $title"
                setTextColor(Color.WHITE)
                textSize = 16f
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        head.addView(button("Stop") { stopTask?.invoke() }, dp(72), dp(44))
        root.addView(head)
        if (detail.isNotEmpty()) {
            val body =
                TextView(this).apply {
                    text = detail
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    setPadding(0, dp(9), 0, dp(9))
                    maxHeight = resources.displayMetrics.heightPixels / 3
                    movementMethod = android.text.method.ScrollingMovementMethod()
                }
            root.addView(body)
        }
        if (actions.isNotEmpty()) {
            val row = LinearLayout(this)
            for ((name, action) in actions) row.addView(
                button(name, action),
                LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    setMargins(dp(2), dp(6), dp(2), 0)
                },
            )
            root.addView(row)
        }
    }

    private data class Snapshot(val screen: Screen, val nodes: List<AccessibilityNodeInfo>)

    private fun snapshot(): Snapshot? {
        if (target.isEmpty() || getSystemService(KeyguardManager::class.java).isDeviceLocked)
            return null
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() != target) return null
        val lines = linkedSetOf<String>()
        val controls = mutableListOf<Control>()
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        var budget = 6000
        var visited = 0
        var sensitive = false
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (
                depth > 32 ||
                    visited++ >= 350 ||
                    sensitive ||
                    node.packageName?.toString() != target
            )
                return
            if (node.isVisibleToUser) {
                if (
                    node.isPassword ||
                        (android.os.Build.VERSION.SDK_INT >= 34 &&
                            node.isAccessibilityDataSensitive)
                ) {
                    sensitive = true
                    return
                }
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val label =
                    (if (node.isEditable) node.hintText else node.text ?: node.contentDescription)
                        ?.toString()
                        ?.trim()
                        ?.take(380)
                        .orEmpty()
                if (label.isNotBlank() && budget >= label.length && lines.add(label))
                    budget -= label.length
                fun add(name: String) {
                    if (controls.size >= 28 || rect.isEmpty || !node.isEnabled) return
                    nodes.add(node)
                    controls.add(Control(name, label.take(80), rect.flattenToString()))
                }
                if (node.isEditable) {
                    if (label.contains("search", true) || label.contains("جستجو")) add("Search")
                } else if (node.isClickable && label.isNotBlank()) add("Tap")
                if (node.isScrollable) {
                    if (
                        node.actionList.contains(
                            AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD
                        )
                    )
                        add("Scroll down")
                    if (
                        node.actionList.contains(
                            AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD
                        )
                    )
                        add("Scroll up")
                }
            }
            for (i in 0 until node.childCount) {
                if (visited >= 350 || sensitive) break
                node.getChild(i)?.let { visit(it, depth + 1) }
            }
        }
        visit(root, 0)
        if (sensitive || (lines.isEmpty() && controls.isEmpty())) return null
        return Snapshot(Screen(root.windowId, lines.toList(), controls), nodes)
    }

    internal fun read(): Screen? = snapshot()?.screen

    internal fun applyStep(expected: Screen, step: DevicePlan.Step): Boolean {
        val now = snapshot() ?: return false
        if (now.screen != expected) return false
        val node = now.nodes[step.index]
        return when (expected.controls[step.index].action) {
            "Tap" -> node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            "Scroll down" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            "Scroll up" -> node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            "Search" ->
                node.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT,
                    Bundle().apply {
                        putCharSequence(
                            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            step.value,
                        )
                    },
                )
            else -> false
        }
    }
}
