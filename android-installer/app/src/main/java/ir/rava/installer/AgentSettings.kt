package ir.rava.installer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*

@Composable
internal fun AgentSettings(vm: Studio) {
    val enabled = DeviceAccess.connected != null
    Header(vm)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Title("Device Agent", 40)
        Text(
            if (enabled) "Accessibility enabled" else "Accessibility off",
            fontFamily = mono,
            fontWeight = bold,
        )
        AccessGuide()
        HorizontalDivider()
        val model = EngineMonitor.defaultModel
        Text(
            if (model.startsWith("codex/")) "Model · " + label(model)
            else "Choose a Codex default for AI suggestions. Local review works without a model.",
            Modifier.clickable { vm.go(Page.Models) },
            fontWeight = bold,
        )
        var showGuide by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { showGuide = !showGuide }) {
            Text(if (showGuide) "Hide Device Agent guide" else "Device Agent guide")
        }
        androidx.compose.animation.AnimatedVisibility(showGuide) {
            Column {
                DeviceGuide(showSetup = false)
                HorizontalDivider()
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
