# Use Rava from an Android app

Choose the integration that fits your app. Both use the same client library.

| Goal | API | User interaction |
|---|---|---|
| [Send text and continue a conversation](#send-a-message) | Bound service | Your app displays the reply. |
| [Request a device task](#device-tasks) | Activity result | The user reviews the target screen and decides what to return. |

## Set up the client

1. Install Rava and your app on the same device. Sign both APKs with the **same signing certificate**. For local builds, check that both projects use the same debug keystore. Rava needs no per-app registration.
2. In Rava, open **App integration → Save client AAR**. Copy the exported file to `app/libs/rava-client-release.aar` in your project.
3. Set the client app’s minimum SDK to 26 or higher. Add the dependency to `app/build.gradle.kts` and sync Gradle.

```kotlin
dependencies {
    implementation(files("libs/rava-client-release.aar"))
}
```

You can also build the library from this repository. Run the following from the repository root and copy the resulting AAR from [the library module](../android-installer/rava-client) under `build/outputs/aar/`.

```sh
cd android-installer
./gradlew :rava-client:assembleRelease
```

The AAR manifest declares `ir.rava.installer.permission.USE_ENGINE` and the package visibility query for `ir.rava.installer`. Android enforces the signature permission. Rava also verifies the sending UID for each service request.

## Send a message

Sign in to a provider in Rava and select a default in **Models**. Text requests work with Accessibility disabled.

Create `RavaSession.java` in your app’s package. Keep your package declaration above these imports.

```java
import android.content.Context;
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
}
```

In your Activity, declare `private RavaSession session;` and import `android.os.Bundle` and `ir.rava.client.RavaClient`. The example assumes a `TextView` named `output`. Connect when the Activity starts and call `sendTest()` from a button.

```java
@Override protected void onStart() {
    super.onStart();
    session = new RavaSession(this);
    if (!session.connect()) output.setText("Check Rava installation and signing.");
}

private void sendTest() {
    if (!session.ready()) {
        output.setText("Rava is not connected yet. Try again.");
        return;
    }
    session.ask("Reply with OK", new RavaClient.Callback() {
        public void onResult(Bundle result) {
            output.setText(result.getString("text"));
        }
        public void onError(String error) {
            output.setText(error);
        }
    });
}

@Override protected void onStop() {
    session.close();
    super.onStop();
}
```

A successful `connect()` starts an asynchronous bind. Wait for `ready()` before calling `ask()` or `models()`. Closing the client clears pending callbacks. If you need a reply after leaving the Activity, keep the session alive until the request finishes.

### Models and follow-ups

- Call `session.models(callback)` and parse `result.getString("models_json", "[]")` as a JSON array. Each entry contains `id`, `provider`, `model` and `name`. Use the full `id` to select a specific model for a new session.
- `RavaClient.DEFAULT_MODEL` resolves to the default selected in Rava. If none is set, choose one in **Models** or supply an explicit ID.
- Call `ask()` again on the same session for a follow-up. The wrapper keeps the returned `model` and `conversation_id` together so a change of default does not switch providers. Persist and restore both values to resume across sessions. Start a fresh session for an unrelated conversation.

`RavaClient.cancel()` requests cancellation of the active provider operation.
The service permits one active turn at a time. A second send receives an error
until the active turn completes or is canceled. Results are delivered once a
provider turn completes; this v1 client contract does not stream partial text.
Only the client UID that owns the active turn may cancel it.

## Messenger protocol

For clients that implement Messenger directly, bind an explicit package intent
to action `ir.rava.installer.action.BIND_ENGINE` and set `replyTo` on every
request. Put a caller-generated request ID in `arg1`.

| Request | `what` | Bundle fields |
|---|---:|---|
| List models | 1 | none |
| Send | 2 | `model`, `prompt`, optional `conversation_id` |
| Cancel | 3 | none |

| Response | `what` | Bundle fields |
|---|---:|---|
| Models | 101 | `models_json` |
| Message | 102 | `conversation_id`, `model`, `text` |
| Error | 199 | `error` |

## Device tasks

Use the AAR exported from **App integration**. A device task is a foreground
Activity result, independent of the Messenger connection. The same signature
permission applies. No registration or list of consumer apps is required.

Register inside an AndroidX ComponentActivity before it starts.

```kotlin
import androidx.activity.result.contract.ActivityResultContracts
import ir.rava.client.RavaClient

// Inside your ComponentActivity
private val task = registerForActivityResult(
    ActivityResultContracts.StartActivityForResult()
) { result ->
    val answer = RavaClient.deviceResult(result.resultCode, result.data)
    if (answer != null) showAnswer(answer)
    else showCancellation(result.data?.getStringExtra("error"))
}

fun reviewVisibleItems(targetPackage: String) {
    task.launch(RavaClient.deviceTask(targetPackage, "Summarize the visible items."))
}
```

Replace the example UI handlers and handle ActivityNotFoundException and
SecurityException for missing, old or differently signed installations.
Supply a launcher package and a goal of 1–1,200 characters. The caller must
launch for result without NEW_TASK. The result may be delivered when the
caller resumes. Only an explicit Send result returns text. Stop, timeout,
activity recreation and disconnection cancel the task.

1. The user enables Rava Device Agent in Android accessibility settings and
   confirms the requesting package, goal and destination.
2. Review screen reads the active target window on demand. No screenshots,
   private files or background event history are requested. Accessibility
   text can contain sensitive data. Avoid sensitive screens. Some controls
   and custom views expose no text.
3. Preview result allows local text to be returned without inference.
   Ask Codex sends the goal, the reviewed screen and approved step descriptions
   to the configured Codex model. A device task uses ephemeral threads.
4. Approve once applies one suggested tap, scroll or search-field edit after
   checking the screen again. Review the new page manually. There are at most
   eight model calls and five minutes per task. The Android accessibility
   setting stays enabled after a task until the user disables it.

## Verify the integration

- Send the test prompt and check that your app displays the response. Send a follow-up and verify that the conversation ID is reused.
- If binding fails, check that Rava is installed and compare the signing certificates of the installed builds. If the engine reports a busy turn, wait for the pending response.
- For a device task, test **Stop** and **Send result** separately. Only the latter should deliver text. If the screen is empty, check that Device Agent is enabled and that the target exposes accessible text.

See the [sample Android app](../sampleApss/RavaMovie) and the [client source](../android-installer/rava-client/src/main/java/ir/rava/client/RavaClient.java).
