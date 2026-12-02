package dev.singleswipe;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class SetupActivity extends Activity {
    private TextView status;

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                screen.setPadding(padding + bars.left, padding + bars.top,
                        padding + bars.right, padding + bars.bottom);
                return WindowInsets.CONSUMED;
            }
            screen.setPadding(padding + insets.getSystemWindowInsetLeft(),
                    padding + insets.getSystemWindowInsetTop(),
                    padding + insets.getSystemWindowInsetRight(),
                    padding + insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });

        status = new TextView(this);
        status.setTextSize(26);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        screen.addView(status);

        TextView instructions = new TextView(this);
        instructions.setText(R.string.enable_instructions);
        instructions.setTextSize(16);
        instructions.setPadding(0, padding, 0, padding);
        screen.addView(instructions);

        Button button = new Button(this);
        button.setText(R.string.settings_button);
        button.setOnClickListener(view -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        screen.addView(button);
        Button start = new Button(this);
        start.setText(R.string.start_check);
        start.setOnClickListener(view -> {
            PlayerCheck.start();
            new AlertDialog.Builder(this)
                    .setMessage(R.string.check_instructions)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        });
        screen.addView(start);

        Button report = new Button(this);
        report.setText(R.string.show_check);
        report.setOnClickListener(view -> {
            String result = PlayerCheck.finish();
            new AlertDialog.Builder(this)
                    .setTitle(R.string.show_check)
                    .setMessage(result)
                    .setPositiveButton(R.string.copy_check, (dialog, which) -> {
                        ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.show_check), result));
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });
        screen.addView(report);
        setContentView(screen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ComponentName service = new ComponentName(this, SwipeService.class);
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        boolean enabled = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .stream().anyMatch(info -> service.equals(ComponentName.unflattenFromString(info.getId())));
        status.setText(enabled ? R.string.protection_on : R.string.protection_off);
    }
}
