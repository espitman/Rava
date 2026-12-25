package ir.rava.installer;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@SuppressLint({"SetTextI18n", "UnspecifiedRegisterReceiverFlag"})
public class MainActivity extends Activity {
    private static final int RUN_PERMISSION_REQUEST = 41;
    private static final int STATUS_PENDING = 0;
    private static final int STATUS_READY = 1;
    private static final int STATUS_ACTION = 2;
    private static final String ENABLE_EXTERNAL_APPS =
            "mkdir -p ~/.termux && (grep -q '^allow-external-apps=true$' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps=true' >> ~/.termux/termux.properties) && termux-reload-settings";
    private TextView prerequisites;
    private TextView termuxStatus;
    private TextView termuxPermissionStatus;
    private TextView antigravityStatus;
    private TextView googleStatus;
    private TextView codexStatus;
    private TextView progress;
    private TextView output;
    private ProgressBar spinner;
    private Typeface chatTypeface;
    private AntigravityProvider antigravityProvider;
    private CodexProvider codexProvider;
    private TextView codexAuthStatus;
    private final AtomicInteger setupStatusGeneration = new AtomicInteger();
    private boolean codexLoginPending;
    private boolean darkMode;
    private int termuxState = STATUS_PENDING;
    private int permissionState = STATUS_PENDING;
    private int antigravityState = STATUS_PENDING;
    private int googleState = STATUS_PENDING;
    private int codexState = STATUS_PENDING;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final BroadcastReceiver resultReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            renderLastResult();
            refreshSetupStatus();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        darkMode = getIntent().getBooleanExtra("ink", false);
        applySystemBars();
        chatTypeface = getResources().getFont(R.font.vazirmatn_regular);
        antigravityProvider = new AntigravityProvider(this);
        codexProvider = new CodexProvider(this);
        setContentView(buildSetupUi());
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(CommandResultService.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(resultReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(resultReceiver, filter);
        }
        refreshSetupStatus();
        renderLastResult();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(resultReceiver);
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == RUN_PERMISSION_REQUEST) refreshSetupStatus();
    }

    @Override
    protected void onDestroy() {
        if (antigravityProvider != null) antigravityProvider.close();
        if (codexProvider != null) codexProvider.close();
        super.onDestroy();
    }

    private View buildSetupUi() {
        int pad = dp(16);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(pad, dp(12), pad, dp(28));
        content.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        content.setBackgroundColor(screenColor());

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), dp(4), dp(4), dp(8));

        TextView badge = text("←", 24, true);
        badge.setTextColor(Color.WHITE);
        badge.setOnClickListener(v -> finish());
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(rounded(Color.rgb(235, 70, 0), 14));
        header.addView(badge, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout headerCopy = new LinearLayout(this);
        headerCopy.setOrientation(LinearLayout.VERTICAL);
        headerCopy.setPadding(dp(12), 0, 0, 0);
        TextView title = text("Accounts", 24, true);
        title.setTextColor(primaryTextColor());
        headerCopy.addView(title);
        TextView subtitle = text("AI engines on this phone", 13, false);
        subtitle.setTextColor(secondaryTextColor());
        headerCopy.addView(subtitle);
        header.addView(headerCopy, new LinearLayout.LayoutParams(0, -2, 1));

        TextView refreshStatus = compactAction("Refresh", view -> refreshSetupStatus());
        header.addView(refreshStatus, new LinearLayout.LayoutParams(dp(82), dp(38)));
        content.addView(header);

        prerequisites = text("Checking your setup…", 16, true);
        prerequisites.setPadding(dp(16), dp(14), dp(16), dp(14));
        prerequisites.setBackground(rounded(softAccentColor(), 16));
        content.addView(prerequisites, spaced());

        TextView section = sectionTitle("GOOGLE · GEMINI");
        content.addView(section, sectionGap());

        LinearLayout googleCard = setupCard();
        termuxStatus = addSetupRow(googleCard, "Termux", "Required host app", "Open",
                view -> launchPackage(TermuxBridge.TERMUX_PACKAGE,
                        "https://github.com/termux/termux-app/releases"), true);
        termuxPermissionStatus = addSetupRow(googleCard, "Command access",
                "Lets Rava start the CLI", "Enable", view -> {
                    if (!isInstalled(TermuxBridge.TERMUX_PACKAGE)) {
                        launchPackage(TermuxBridge.TERMUX_PACKAGE,
                                "https://github.com/termux/termux-app/releases");
                    } else if (checkSelfPermission(TermuxBridge.RUN_PERMISSION)
                            != PackageManager.PERMISSION_GRANTED) {
                        boolean prepared = getSharedPreferences("setup_state", MODE_PRIVATE)
                                .getBoolean("termux_access_prepared", false);
                        if (prepared) requestRunPermission(); else prepareTermux();
                    } else {
                        showMessage("Termux access is already enabled.");
                    }
                }, true);
        antigravityStatus = addSetupRow(googleCard, "Antigravity CLI",
                "Google's command-line engine", "Install", view -> installAntigravity(), true);
        googleStatus = addSetupRow(googleCard, "Google account",
                "Used only by Google's official CLI", "Sign in",
                view -> startAntigravityLogin(), false);
        content.addView(googleCard);

        section = sectionTitle("OPENAI · CODEX");
        content.addView(section, sectionGap());

        LinearLayout codexCard = setupCard();
        TextView runtimeStatus = addSetupRow(codexCard, "Codex runtime",
                "Included inside Rava", null, null, true);
        setReadinessStatus(runtimeStatus, "✓ Built in", STATUS_READY);
        codexStatus = addSetupRow(codexCard, "ChatGPT account",
                "Your ChatGPT subscription", "Sign in", view -> {
                    codexLoginPending = true;
                    codexState = STATUS_PENDING;
                    setReadinessStatus(codexStatus, "Waiting…", STATUS_PENDING);
                    updateReadinessSummary();
                    codexProvider.startLogin(codexAccountListener());
                }, false);
        content.addView(codexCard);

        codexAuthStatus = text("Codex account has not been checked.", 14, false);
        codexAuthStatus.setVisibility(View.GONE);

        section = sectionTitle("SETUP ACTIVITY");
        content.addView(section, sectionGap());
        LinearLayout activityCard = setupCard();
        activityCard.setPadding(dp(16), dp(12), dp(16), dp(14));
        spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        spinner.setVisibility(View.GONE);
        LinearLayout.LayoutParams spinnerParams = new LinearLayout.LayoutParams(dp(28), dp(28));
        activityCard.addView(spinner, spinnerParams);

        progress = text("No setup task is running", 14, true);
        progress.setTextColor(primaryTextColor());
        activityCard.addView(progress, smallGap());

        output = text("No command has run yet.", 13, false);
        output.setTextColor(secondaryTextColor());
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextDirection(View.TEXT_DIRECTION_LTR);
        output.setGravity(Gravity.START);
        output.setTextIsSelectable(true);
        output.setMovementMethod(new ScrollingMovementMethod());
        output.setBackground(rounded(softSurfaceColor(), 12));
        output.setPadding(dp(12), dp(10), dp(12), dp(10));
        activityCard.addView(output, new LinearLayout.LayoutParams(-1, dp(112)));
        content.addView(activityCard);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        return scroll;
    }

    private void applySystemBars() {
        getWindow().setStatusBarColor(screenColor());
        getWindow().setNavigationBarColor(navigationColor());
        int flags = 0;
        if (!darkMode) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void prepareTermux() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Enable Rava", ENABLE_EXTERNAL_APPS));
        getSharedPreferences("setup_state", MODE_PRIVATE).edit()
                .putBoolean("termux_access_prepared", true).apply();
        Toast.makeText(this, "Command copied. Paste and run it in Termux.", Toast.LENGTH_LONG).show();
        launchPackage(TermuxBridge.TERMUX_PACKAGE, "https://github.com/termux/termux-app/releases");
    }

    private void installAntigravity() {
        try {
            String root = "$HOME/.local/share/rava-antigravity/installer";
            StringBuilder script = new StringBuilder("set -eu\n")
                    .append("mkdir -p \"").append(root).append("/scripts\"\n");
            appendAssetInstall(script, "antigravity/antigravity-termux.env",
                    root + "/antigravity-termux.env", false);
            appendAssetInstall(script, "antigravity/scripts/install-antigravity-termux.sh",
                    root + "/scripts/install-antigravity-termux.sh", true);
            appendAssetInstall(script, "antigravity/scripts/run-antigravity-termux.sh",
                    root + "/scripts/run-antigravity-termux.sh", true);
            script.append("if ! \"").append(root)
                    .append("/scripts/install-antigravity-termux.sh\" verify; then\n")
                    .append("  \"").append(root)
                    .append("/scripts/install-antigravity-termux.sh\" install\n")
                    .append("fi\n");
            runCommand("Install Antigravity", script.toString(), true);
        } catch (IOException error) {
            showMessage("Could not prepare the verified Antigravity installer: "
                    + error.getMessage());
        }
    }

    private void appendAssetInstall(StringBuilder script, String asset, String destination,
            boolean executable) throws IOException {
        String encoded = android.util.Base64.encodeToString(readAsset(asset),
                android.util.Base64.NO_WRAP);
        script.append("printf '%s' '").append(encoded).append("' | base64 -d > \"")
                .append(destination).append("\"\n")
                .append("chmod ").append(executable ? "700" : "600").append(" \"")
                .append(destination).append("\"\n");
    }

    private void startAntigravityLogin() {
        String runner = "$HOME/.local/share/rava-antigravity/installer/scripts/"
                + "run-antigravity-termux.sh";
        runCommand("Google sign-in", "set -eu\nRAVA_AGY_REMOTE_AUTH=1 \"" + runner
                + "\"\n", false);
        uiHandler.postDelayed(() -> launchPackage(TermuxBridge.TERMUX_PACKAGE,
                "https://github.com/termux/termux-app/releases"), 600);
    }

    private CodexProvider.AccountListener codexAccountListener() {
        return new CodexProvider.AccountListener() {
            @Override public void onStatus(String status) {
                runOnUiThread(() -> {
                    codexAuthStatus.setText(status);
                    setReadinessStatus(codexStatus, "Checking…", STATUS_PENDING);
                });
            }

            @Override public void onAccount(boolean authenticated, String accountType,
                    String planType) {
                String value = authenticated
                        ? "Codex signed in" + (planType == null ? "" : " — " + planType)
                        : "Codex is signed out.";
                runOnUiThread(() -> {
                    codexLoginPending = false;
                    codexState = authenticated ? STATUS_READY : STATUS_ACTION;
                    setReadinessStatus(codexStatus,
                            authenticated ? "✓ Signed in" : "Sign-in required", codexState);
                    codexAuthStatus.setText(value);
                    updateReadinessSummary();
                });
            }

            @Override public void onDeviceCode(String verificationUrl, String userCode) {
                runOnUiThread(() -> {
                    codexAuthStatus.setText("Enter this one-time code on the official page:\n\n"
                            + userCode + "\n\n" + verificationUrl);
                    if (CodexAuthProtocol.isTrustedVerificationUrl(verificationUrl)) {
                        showCodexDeviceCode(verificationUrl, userCode);
                    }
                });
            }

            @Override public void onLoginCompleted(boolean success, String error) {
                runOnUiThread(() -> {
                    codexLoginPending = false;
                    codexAuthStatus.setText(success
                            ? "Codex sign-in completed."
                            : "Codex sign-in failed: "
                                    + (error == null ? "unknown error" : error));
                    if (success) {
                        codexState = STATUS_READY;
                        setReadinessStatus(codexStatus, "✓ Signed in", STATUS_READY);
                    } else {
                        codexState = STATUS_ACTION;
                        setReadinessStatus(codexStatus, "Could not sign in", STATUS_ACTION);
                    }
                    updateReadinessSummary();
                });
            }

            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    codexLoginPending = false;
                    codexState = STATUS_ACTION;
                    codexAuthStatus.setText("Codex error: " + error);
                    setReadinessStatus(codexStatus, "Could not verify", STATUS_ACTION);
                    updateReadinessSummary();
                });
            }
        };
    }

    private void checkCodexAccount(int generation) {
        codexState = STATUS_PENDING;
        setReadinessStatus(codexStatus, "Checking…", STATUS_PENDING);
        updateReadinessSummary();
        codexProvider.readAccount(new CodexProvider.AccountListener() {
            @Override public void onStatus(String status) {}

            @Override public void onAccount(boolean authenticated, String accountType,
                    String planType) {
                runOnUiThread(() -> {
                    if (setupStatusGeneration.get() != generation) return;
                    codexState = authenticated ? STATUS_READY : STATUS_ACTION;
                    setReadinessStatus(codexStatus,
                            authenticated ? "✓ Signed in" : "Sign-in required", codexState);
                    codexAuthStatus.setText(authenticated
                            ? "Codex signed in" + (planType == null ? "" : " — " + planType)
                            : "Codex is signed out.");
                    updateReadinessSummary();
                });
            }

            @Override public void onDeviceCode(String verificationUrl, String userCode) {}
            @Override public void onLoginCompleted(boolean success, String error) {}

            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    if (setupStatusGeneration.get() != generation) return;
                    codexState = STATUS_ACTION;
                    setReadinessStatus(codexStatus, "Could not verify", STATUS_ACTION);
                    codexAuthStatus.setText("Codex status could not be checked.");
                    updateReadinessSummary();
                });
            }
        });
    }

    private void showCodexDeviceCode(String verificationUrl, String userCode) {
        TextView code = chatText(userCode, 24, true);
        code.setTextIsSelectable(true);
        code.setGravity(Gravity.CENTER);
        code.setPadding(dp(24), dp(28), dp(24), dp(28));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("ChatGPT sign-in code")
                .setMessage("Copy this one-time code, then enter it on the official page.")
                .setView(code)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Copy code", null)
                .setPositiveButton("Open official page", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                ClipboardManager clipboard = (ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText(
                        "ChatGPT one-time sign-in code", userCode));
                Toast.makeText(this, "Code copied", Toast.LENGTH_SHORT).show();
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view ->
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(verificationUrl))));
        });
        dialog.show();
    }

    private void requestRunPermission() {
        if (!isInstalled(TermuxBridge.TERMUX_PACKAGE)) {
            showMessage("Install Termux first.");
            return;
        }
        if (checkSelfPermission(TermuxBridge.RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            showMessage("Command permission is already granted.");
            return;
        }
        requestPermissions(new String[]{TermuxBridge.RUN_PERMISSION}, RUN_PERMISSION_REQUEST);
    }

    private void runCommand(String label, String script, boolean background) {
        if (!isInstalled(TermuxBridge.TERMUX_PACKAGE)) {
            showMessage("Termux is not installed.");
            return;
        }
        if (checkSelfPermission(TermuxBridge.RUN_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            showMessage("Complete step 2 and grant command permission first.");
            return;
        }
        try {
            int id = TermuxBridge.run(this, label, script, background);
            showRunning(label, id);
        } catch (SecurityException exception) {
            showMessage("Termux denied access. Check steps 1 and 2.");
        } catch (Exception exception) {
            showMessage("Could not run the command: " + exception.getMessage());
        }
    }

    private void refreshSetupStatus() {
        if (prerequisites == null) return;
        int generation = setupStatusGeneration.incrementAndGet();
        boolean termux = isInstalled(TermuxBridge.TERMUX_PACKAGE);
        boolean permission = checkSelfPermission(TermuxBridge.RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED;
        termuxState = termux ? STATUS_READY : STATUS_ACTION;
        permissionState = permission ? STATUS_READY : STATUS_ACTION;
        setReadinessStatus(termuxStatus, termux ? "✓ Installed" : "Install", termuxState);
        setReadinessStatus(termuxPermissionStatus, permission ? "✓ Granted" : "Grant access",
                permissionState);

        if (!termux || !permission) {
            antigravityState = STATUS_ACTION;
            googleState = STATUS_ACTION;
            setReadinessStatus(antigravityStatus, "Setup required", STATUS_ACTION);
            setReadinessStatus(googleStatus, "Setup required", STATUS_ACTION);
        } else {
            SharedPreferences commands = getSharedPreferences("command_results", MODE_PRIVATE);
            int activeId = commands.getInt("active_id", -1);
            if (activeId >= 0) {
                String label = commands.getString("active_label", "Setup");
                antigravityState = STATUS_PENDING;
                googleState = STATUS_PENDING;
                setReadinessStatus(antigravityStatus,
                        "Google sign-in".equals(label) ? "Check after sign-in" : "Working…",
                        STATUS_PENDING);
                setReadinessStatus(googleStatus,
                        "Google sign-in".equals(label) ? "Signing in…" : "Waiting…",
                        STATUS_PENDING);
            } else {
                antigravityState = STATUS_PENDING;
                googleState = STATUS_PENDING;
                setReadinessStatus(antigravityStatus, "Checking…", STATUS_PENDING);
                setReadinessStatus(googleStatus, "Waiting…", STATUS_PENDING);
                antigravityProvider.checkInstallation(new ChatProvider.Result<Boolean>() {
                    @Override public void onSuccess(Boolean installed) {
                        runOnUiThread(() -> {
                            if (setupStatusGeneration.get() != generation) return;
                            antigravityState = installed ? STATUS_READY : STATUS_ACTION;
                            setReadinessStatus(antigravityStatus,
                                    installed ? "✓ Installed" : "Install", antigravityState);
                            if (!installed) {
                                googleState = STATUS_ACTION;
                                setReadinessStatus(googleStatus, "Setup required", STATUS_ACTION);
                                updateReadinessSummary();
                                return;
                            }
                            setReadinessStatus(googleStatus, "Checking…", STATUS_PENDING);
                            checkGoogleAccount(generation);
                            updateReadinessSummary();
                        });
                    }

                    @Override public void onError(String message) {
                        runOnUiThread(() -> {
                            if (setupStatusGeneration.get() != generation) return;
                            antigravityState = STATUS_ACTION;
                            googleState = STATUS_ACTION;
                            setReadinessStatus(antigravityStatus, "Could not verify", STATUS_ACTION);
                            setReadinessStatus(googleStatus, "Could not verify", STATUS_ACTION);
                            updateReadinessSummary();
                        });
                    }
                });
            }
        }

        if (codexLoginPending) {
            codexState = STATUS_PENDING;
            setReadinessStatus(codexStatus, "Waiting for sign-in…", STATUS_PENDING);
        } else {
            checkCodexAccount(generation);
        }
        updateReadinessSummary();
    }

    private void checkGoogleAccount(int generation) {
        antigravityProvider.checkReadiness(new ChatProvider.Result<List<ProviderModel>>() {
            @Override public void onSuccess(List<ProviderModel> models) {
                runOnUiThread(() -> {
                    if (setupStatusGeneration.get() != generation) return;
                    googleState = STATUS_READY;
                    setReadinessStatus(googleStatus, "✓ Signed in", STATUS_READY);
                    updateReadinessSummary();
                });
            }

            @Override public void onError(String message) {
                runOnUiThread(() -> {
                    if (setupStatusGeneration.get() != generation) return;
                    googleState = STATUS_ACTION;
                    setReadinessStatus(googleStatus,
                            message != null && message.contains("sign-in")
                                    ? "Sign-in required" : "Could not verify",
                            STATUS_ACTION);
                    updateReadinessSummary();
                });
            }
        });
    }

    private void updateReadinessSummary() {
        int ready = (termuxState == STATUS_READY ? 1 : 0)
                + (permissionState == STATUS_READY ? 1 : 0)
                + (antigravityState == STATUS_READY ? 1 : 0)
                + (googleState == STATUS_READY ? 1 : 0)
                + (codexState == STATUS_READY ? 1 : 0);
        boolean checking = termuxState == STATUS_PENDING || permissionState == STATUS_PENDING
                || antigravityState == STATUS_PENDING || googleState == STATUS_PENDING
                || codexState == STATUS_PENDING;
        boolean complete = ready == 5;
        prerequisites.setText(complete ? "✓ Rava is ready"
                : ready + " of 5 ready" + (checking ? " — checking…" : ""));
        prerequisites.setTextColor(complete ? readyTextColor() : primaryTextColor());
        prerequisites.setBackground(rounded(complete ? readySurfaceColor() : softAccentColor(), 18));
    }

    private void setReadinessStatus(TextView view, String value, int state) {
        if (view == null) return;
        view.setText(value);
        int foreground = state == STATUS_READY
                ? readyTextColor()
                : state == STATUS_PENDING ? secondaryTextColor() : actionTextColor();
        int background = state == STATUS_READY
                ? readySurfaceColor()
                : state == STATUS_PENDING ? softSurfaceColor() : actionSurfaceColor();
        view.setTextColor(foreground);
        view.setBackground(rounded(background, 14));
    }

    private void renderLastResult() {
        SharedPreferences preferences = getSharedPreferences("command_results", MODE_PRIVATE);
        int activeId = preferences.getInt("active_id", -1);
        if (activeId >= 0) {
            showRunning(preferences.getString("active_label", "Command"), activeId);
            return;
        }
        long finished = preferences.getLong("finished_at", 0);
        if (finished == 0 || progress == null) return;
        String label = preferences.getString("label", "Command");
        int exitCode = preferences.getInt("exit_code", -1);
        int internalError = preferences.getInt("internal_error", -1);
        String stdout = preferences.getString("stdout", "");
        String stderr = preferences.getString("stderr", "");
        String error = preferences.getString("error_message", "");
        spinner.setVisibility(View.GONE);
        progress.setText(label + (exitCode == 0 && internalError == -1 ? " completed" : " failed")
                + " — " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(finished)));
        output.setText("exit=" + exitCode + " internal=" + internalError + "\n\n"
                + stdout + (stderr.isEmpty() ? "" : "\n[stderr]\n" + stderr)
                + (error.isEmpty() ? "" : "\n[error]\n" + error));
    }

    private void showRunning(String label, int id) {
        spinner.setVisibility(View.VISIBLE);
        progress.setText(label + " is running… (ID " + id + ")");
        output.setText("The verified Termux command is running. Its result will appear here when it finishes. You may leave Rava and return later.");
    }

    private byte[] readAsset(String name) throws IOException {
        try (InputStream input = getAssets().open(name); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private boolean isInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException exception) {
            return false;
        }
    }

    private void launchPackage(String packageName, String fallbackUrl) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launch != null) {
            startActivity(launch);
        } else {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)));
        }
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        if (progress != null) progress.setText(message);
    }

    private TextView text(String value, int size, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(primaryTextColor());
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private TextView chatText(String value, int size, boolean bold) {
        TextView view = text(value, size, false);
        view.setTypeface(chatTypeface, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private TextView sectionTitle(String value) {
        TextView section = text(value, 12, true);
        section.setTextColor(accentColor());
        section.setLetterSpacing(0.08f);
        return section;
    }

    private LinearLayout setupCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(4), dp(14), dp(4));
        card.setBackground(rounded(cardColor(), 20));
        return card;
    }

    private TextView addSetupRow(LinearLayout parent, String title, String detail,
            String action, View.OnClickListener listener, boolean divider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(2), dp(10), dp(2), dp(10));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = text(title, 15, true);
        titleView.setTextColor(primaryTextColor());
        labels.addView(titleView);
        TextView detailView = text(detail, 11, false);
        detailView.setTextColor(secondaryTextColor());
        labels.addView(detailView, smallGap());
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));

        TextView statusView = text("Checking…", 13, true);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(10), 0, dp(10), 0);
        setReadinessStatus(statusView, "Checking…", STATUS_PENDING);
        row.addView(statusView, new LinearLayout.LayoutParams(-2, dp(34)));

        if (action != null && listener != null) {
            TextView actionView = compactAction(action, listener);
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                    dp(72), dp(36));
            actionParams.leftMargin = dp(8);
            row.addView(actionView, actionParams);
        }
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        if (divider) {
            View line = new View(this);
            line.setBackgroundColor(borderColor());
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(-1, dp(1));
            lineParams.leftMargin = dp(2);
            lineParams.rightMargin = dp(2);
            parent.addView(line, lineParams);
        }
        return statusView;
    }

    private TextView compactAction(String label, View.OnClickListener listener) {
        TextView action = text(label, 13, true);
        action.setTextColor(accentColor());
        action.setGravity(Gravity.CENTER);
        action.setBackground(strokedRounded(softAccentColor(), accentBorderColor(), 12));
        action.setOnClickListener(listener);
        action.setClickable(true);
        action.setFocusable(true);
        action.setContentDescription(label);
        return action;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        return params;
    }

    private LinearLayout.LayoutParams smallGap() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(6);
        return params;
    }

    private LinearLayout.LayoutParams sectionGap() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(22);
        params.bottomMargin = dp(4);
        return params;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private GradientDrawable strokedRounded(int color, int strokeColor, int radiusDp) {
        GradientDrawable drawable = rounded(color, radiusDp);
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private int screenColor() {
        return darkMode ? Color.rgb(11, 11, 11) : Color.rgb(248, 239, 225);
    }

    private int navigationColor() {
        return darkMode ? Color.rgb(25, 24, 28) : Color.WHITE;
    }

    private int cardColor() {
        return darkMode ? Color.rgb(31, 30, 35) : Color.WHITE;
    }

    private int softSurfaceColor() {
        return darkMode ? Color.rgb(43, 41, 47) : Color.rgb(240, 240, 244);
    }

    private int softAccentColor() {
        return darkMode ? Color.rgb(61, 30, 20) : Color.rgb(255, 221, 193);
    }

    private int primaryTextColor() {
        return darkMode ? Color.rgb(243, 240, 247) : Color.rgb(29, 27, 32);
    }

    private int secondaryTextColor() {
        return darkMode ? Color.rgb(184, 179, 190) : Color.rgb(102, 98, 108);
    }

    private int borderColor() {
        return darkMode ? Color.rgb(63, 60, 68) : Color.rgb(229, 226, 233);
    }

    private int accentColor() {
        return darkMode ? Color.rgb(255, 120, 53) : Color.rgb(235, 70, 0);
    }

    private int accentBorderColor() {
        return darkMode ? Color.rgb(89, 73, 119) : Color.rgb(215, 207, 232);
    }

    private int readyTextColor() {
        return darkMode ? Color.rgb(144, 224, 170) : Color.rgb(35, 91, 57);
    }

    private int readySurfaceColor() {
        return darkMode ? Color.rgb(29, 65, 43) : Color.rgb(224, 244, 231);
    }

    private int actionTextColor() {
        return darkMode ? Color.rgb(255, 190, 138) : Color.rgb(137, 61, 20);
    }

    private int actionSurfaceColor() {
        return darkMode ? Color.rgb(72, 45, 28) : Color.rgb(255, 238, 224);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
