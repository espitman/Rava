package ir.rava.installer

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

private const val libraryName = "rava-client-release.aar"
private const val gradleSnippet =
    """dependencies {
    implementation(files("libs/rava-client-release.aar"))
}"""
private const val clientSnippet =
    """import android.content.Context;
import android.os.Bundle;
import ir.rava.client.RavaClient;

public final class RavaSession implements AutoCloseable {
    private final RavaClient client;
    private String model = RavaClient.DEFAULT_MODEL;
    private String thread;

    public RavaSession(Context context) {
        client = new RavaClient(context);
    }

    public boolean connect() {
        try {
            return client.bind();
        } catch (SecurityException denied) {
            return false;
        }
    }

    public boolean ready() {
        return client.isConnected();
    }

    public void models(RavaClient.Callback callback) {
        client.listModels(callback);
    }

    public void ask(String prompt, RavaClient.Callback callback) {
        client.sendMessage(model, thread, prompt,
            new RavaClient.Callback() {
                public void onResult(Bundle result) {
                    model = result.getString("model");
                    thread = result.getString("conversation_id");
                    callback.onResult(result);
                }

                public void onError(String error) {
                    callback.onError(error);
                }
            });
    }

    public void cancel() { client.cancel(); }

    @Override public void close() { client.close(); }
}"""
private const val example =
    """// In an Activity, after session.connect() succeeds:
// Call from a button once session.ready() is true.
session.ask("Reply with OK", new RavaClient.Callback() {
    public void onResult(Bundle result) {
        output.setText(result.getString("text"));
    }
    public void onError(String error) {
        output.setText(error);
    }
});"""

@Composable
private fun Note(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            title,
            fontSize = 20.sp,
            fontWeight = bold,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        )
        Text(
            body,
            Modifier.fillMaxWidth().padding(top = 6.dp),
            lineHeight = 26.sp,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
        )
    }
}

@Composable
private fun Snippet(name: String, code: String) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(code == gradleSnippet) }
    Column(
        Modifier.fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(ink, round)
            .border(1.dp, paper.copy(.24f), round)
    ) {
        CompositionLocalProvider(LocalContentColor provides paper) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clickable { expanded = !expanded }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (expanded) icons.ExpandLess else icons.ExpandMore,
                        "Show code",
                        tint = orange,
                    )
                    Text(name, Modifier.padding(start = 5.dp), fontFamily = mono, fontSize = 14.sp)
                }
                Action(icons.ContentCopy, "Copy $name") {
                    clipboard.setText(AnnotatedString(code))
                    Toast.makeText(ctx, "Code copied", Toast.LENGTH_SHORT).show()
                }
            }
            androidx.compose.animation.AnimatedVisibility(expanded) {
                SelectionContainer {
                    Text(
                        code,
                        Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
                        fontFamily = mono,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = paper,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Integration(vm: Studio) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri != null)
                scope.launch {
                    val ok =
                        withContext(Dispatchers.IO) {
                            try {
                                ctx.assets.open(libraryName).use { input ->
                                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).use {
                                        output ->
                                        input.copyTo(output)
                                    }
                                }
                                true
                            } catch (_: java.io.IOException) {
                                false
                            } catch (_: SecurityException) {
                                false
                            } catch (_: IllegalArgumentException) {
                                false
                            }
                        }
                    Toast.makeText(
                            ctx,
                            if (ok) "Client library saved"
                            else "Could not save the library. Choose another location.",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                }
        }
    Header(vm)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
    ) {
        Title("App integration", 36)
        Text(
            "ANDROID  /  RAVA CLIENT",
            Modifier.padding(vertical = 8.dp),
            fontFamily = mono,
            fontSize = 13.sp,
        )
        Note(
            "1. Set up both apps",
            "Install Rava and your app on the same device running Android 8 or later. Sign both with the same certificate. In Rava, sign in and choose a default under Models. No app registration is required.",
        )
        Row(
            Modifier.fillMaxWidth()
                .background(orange, round)
                .clickable { save.launch(libraryName) }
                .padding(16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icons.Download, null, tint = ink)
            Text("  Save client AAR", fontWeight = bold, color = ink)
        }
        Note(
            "2. Add the client library",
            "Save rava-client-release.aar in your project’s app/libs folder. Add this dependency to the app module and sync Gradle. The library manifest includes the service permission and package visibility query.",
        )
        Snippet("build.gradle.kts", gradleSnippet)
        Note(
            "3. Connect to Rava",
            "Paste the Java class below after your package declaration. Create one session per conversation. A successful connect() starts the connection. Wait until ready() returns true before sending a request. Keep the UI thread free while you wait.",
        )
        Snippet("RavaSession.java", clientSnippet)
        Snippet(
            "Activity",
            """// Fields in your Activity
private RavaSession session;
private android.widget.TextView output;

@Override protected void onStart() {
    super.onStart();
    session = new RavaSession(this);
    if (!session.connect()) {
        output.setText("Check installation and signing");
    }
}

@Override protected void onStop() {
    session.close();
    super.onStop();
}""",
        )
        Note(
            "4. Send your first request",
            "In your Activity, import Bundle and RavaClient as shown above. Assign a TextView to output in onCreate(). Run this example from your send button once session.ready() is true. Read the reply from the text field.",
        )
        Snippet("Send message", example)
        Note(
            "5. Choose a model and resume a conversation",
            "Use rava/default for the model selected in Rava. To choose another model, replace RavaClient.DEFAULT_MODEL with an id from the models_json array. The session keeps the returned model and conversation_id for follow-up requests. Save both in your app to resume after restarting.",
        )
        Snippet(
            "List models",
            """session.models(new RavaClient.Callback() {
    public void onResult(Bundle result) {
        output.setText(result.getString("models_json", "[]"));
    }
    public void onError(String error) {
        output.setText(error);
    }
});""",
        )
        Note(
            "6. Cancel or troubleshoot a request",
            "Rava handles one message at a time. Call session.cancel() to stop your request. If the connection fails, check the installation and signing certificates. If no default is set, choose one in Models. Open History to check the status of accepted requests.",
        )
        HorizontalDivider()
        Note(
            "7. Device Agent",
            "Open another app, review visible text and return an approved result to your app.",
        )
        DeviceGuide()
        TextButton({ vm.go(Page.Agent) }) { Text("Open Device Agent") }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
internal fun DeviceGuide(showSetup: Boolean = true) {
    if (showSetup) AccessGuide()
    TaskGuide()
    Note(
        "Call from another app",
        "Use the latest client AAR and the same signing certificate as Rava. Register the launcher in an AndroidX ComponentActivity. Call reviewApp(targetPackage) from a button. Replace the sample goal with up to 1,200 characters. No bind() call is needed.",
    )
    Snippet(
        "Device task · Java",
        """// In an AndroidX ComponentActivity with an output TextView
// Import ir.rava.client.RavaClient in the Activity file.
private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> agent =
    registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
        result -> {
            String text = RavaClient.deviceResult(
                result.getResultCode(), result.getData());
            output.setText(text == null ? "Canceled or unavailable" : text);
        });

private void reviewApp(String targetPackage) {
    try {
        agent.launch(RavaClient.deviceTask(
            targetPackage, "Summarize the visible items."));
    } catch (android.content.ActivityNotFoundException | SecurityException e) {
        output.setText("Check the installed Rava version and signing");
    }
}""",
    )
    Note(
        "If the screen is unreadable",
        "Unlock the phone and bring the target app to the foreground. Some screens hide sensitive content or expose no accessible text. If the screen has changed, review it again before approving an action.",
    )
}
