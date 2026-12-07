package com.agy.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.agy.runtime.RuntimeManager;
import com.agy.theme.ThemeManager;

import java.io.File;

/**
 * Native dialog for selecting a project directory: supports typing/editing a
 * custom filesystem path, launching Android's SAF Files picker to populate it,
 * quick folder shortcuts, and strict existing-directory validation.
 */
public final class ProjectFolderDialog {

    public interface Callback {
        void onRequestFilesPicker(String currentPath);
        void onPathConfirmed(String absolutePath);
        void onCancelled();
    }

    private static final String PREFS_NAME = "agy_folder_picker";
    private static final String KEY_LAST_PATH = "last_path";

    private final Activity activity;
    private final ThemeManager themeManager;
    private final RuntimeManager runtimeManager;
    private final Callback callback;

    private AlertDialog dialog;
    private EditText pathInput;
    private TextView statusView;
    private Button permissionBtn;
    private Button positiveBtn;
    private boolean delivered = false;

    public ProjectFolderDialog(Activity activity, ThemeManager themeManager,
                               RuntimeManager runtimeManager, Callback callback) {
        this.activity = activity;
        this.themeManager = themeManager;
        this.runtimeManager = runtimeManager;
        this.callback = callback;
    }

    public void show() {
        boolean dark = themeManager != null && themeManager.isDark();
        int dialogTheme = dark
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;

        int bgColor = dark ? Color.parseColor("#1C1C1E") : Color.parseColor("#FFFFFF");
        int inputBgColor = dark ? Color.parseColor("#2C2C2E") : Color.parseColor("#F2F2F7");
        int borderColor = dark ? Color.parseColor("#3A3A3C") : Color.parseColor("#D1D1D6");
        int textColor = dark ? Color.parseColor("#F5F5F7") : Color.parseColor("#111111");
        int subTextColor = dark ? Color.parseColor("#AEAEB2") : Color.parseColor("#636366");
        int accentColor = dark ? Color.parseColor("#4DA3FF") : Color.parseColor("#007AFF");

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, dp(12), pad, dp(8));
        root.setBackgroundColor(bgColor);

        TextView subtitle = new TextView(activity);
        subtitle.setText("Ketik path folder yang sudah ada atau pilih lewat Files");
        subtitle.setTextColor(subTextColor);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        root.addView(subtitle);

        pathInput = new EditText(activity);
        pathInput.setSingleLine(true);
        pathInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        pathInput.setHint("/storage/emulated/0/Projects/...");
        pathInput.setTextColor(textColor);
        pathInput.setHintTextColor(subTextColor);
        pathInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        pathInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        pathInput.setBackground(roundedBox(inputBgColor, borderColor, dp(8)));

        LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLp.topMargin = dp(10);
        root.addView(pathInput, inputLp);

        String initialPath = resolveInitialPath();
        pathInput.setText(initialPath);
        pathInput.setSelection(initialPath.length());

        // Row: "Pilih lewat Files" + optional "Buka Izin"
        LinearLayout actionRow = new LinearLayout(activity);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionRowLp.topMargin = dp(10);
        root.addView(actionRow, actionRowLp);

        Button filesBtn = makeButton("Pilih lewat Files", inputBgColor, accentColor, borderColor);
        filesBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callback != null) {
                    callback.onRequestFilesPicker(getCurrentInput());
                }
            }
        });
        LinearLayout.LayoutParams filesLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        actionRow.addView(filesBtn, filesLp);

        permissionBtn = makeButton("Buka Izin", inputBgColor, Color.parseColor("#FF9F0A"), borderColor);
        permissionBtn.setVisibility(View.GONE);
        permissionBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAllFilesAccessSettings();
            }
        });
        LinearLayout.LayoutParams permLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permLp.leftMargin = dp(8);
        actionRow.addView(permissionBtn, permLp);

        // Quick folder shortcuts
        HorizontalScrollView chipScroll = new HorizontalScrollView(activity);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollLp.topMargin = dp(10);
        root.addView(chipScroll, scrollLp);

        LinearLayout chipRow = new LinearLayout(activity);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(chipRow);

        addShortcutChip(chipRow, "Projects", getProjectsPath(), inputBgColor, textColor, borderColor);
        addShortcutChip(chipRow, "Storage", Environment.getExternalStorageDirectory().getAbsolutePath(),
                inputBgColor, textColor, borderColor);
        addShortcutChip(chipRow, "Downloads",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).getAbsolutePath(),
                inputBgColor, textColor, borderColor);
        addShortcutChip(chipRow, "Documents",
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS).getAbsolutePath(),
                inputBgColor, textColor, borderColor);

        // Live validation status
        statusView = new TextView(activity);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = dp(10);
        root.addView(statusView, statusLp);

        pathInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                revalidate();
            }
        });

        AlertDialog.Builder builder = new AlertDialog.Builder(activity, dialogTheme)
                .setTitle("Pilih Folder Project")
                .setView(root)
                .setPositiveButton("Buka", null)
                .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        deliverCancelled();
                    }
                });

        dialog = builder.create();
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                deliverCancelled();
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                deliverCancelled();
            }
        });

        dialog.show();
        positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (positiveBtn != null) {
            positiveBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String valid = validateAndNormalize(getCurrentInput());
                    if (valid != null) {
                        saveLastPath(valid);
                        deliverConfirmed(valid);
                        dismissQuietly();
                    }
                }
            });
        }
        revalidate();
    }

    public boolean isShowing() {
        return dialog != null && dialog.isShowing();
    }

    public void onFilesPickerResult(String resolvedPath) {
        if (!isShowing()) {
            return;
        }
        if (resolvedPath != null && !resolvedPath.trim().isEmpty()) {
            String trimmed = resolvedPath.trim();
            pathInput.setText(trimmed);
            pathInput.setSelection(trimmed.length());
            revalidate();
        } else {
            statusView.setText("Gagal membaca path dari Files — coba ketik path manual");
            statusView.setTextColor(Color.parseColor("#FF9F0A"));
        }
    }

    public void revalidate() {
        if (statusView == null || pathInput == null) {
            return;
        }
        String raw = getCurrentInput();
        if (raw.isEmpty()) {
            setStatus("Masukkan path folder atau pilih lewat Files", "#AEAEB2", false, false);
            return;
        }
        File dir = new File(raw);
        if (!dir.exists()) {
            setStatus("Folder tidak ditemukan (tidak akan dibuat otomatis)", "#FF453A", false, false);
            return;
        }
        if (!dir.isDirectory()) {
            setStatus("Path bukan sebuah folder", "#FF453A", false, false);
            return;
        }
        boolean needsStoragePerm = needsAllFilesPermission(dir);
        if (needsStoragePerm && !dir.canRead()) {
            setStatus("Izin All Files Access belum aktif untuk folder ini", "#FF9F0A", true, false);
            return;
        }
        if (needsStoragePerm) {
            setStatus("Folder valid (disarankan aktifkan All Files Access): " + dir.getAbsolutePath(),
                    "#30D158", true, true);
            return;
        }
        setStatus("Folder valid: " + dir.getAbsolutePath(), "#30D158", false, true);
    }

    public void dismissQuietly() {
        if (dialog != null) {
            try {
                dialog.dismiss();
            } catch (Throwable ignored) {
            }
            dialog = null;
        }
    }

    private void setStatus(String message, String colorHex, boolean showPermBtn, boolean enableOpen) {
        statusView.setText(message);
        statusView.setTextColor(Color.parseColor(colorHex));
        if (permissionBtn != null) {
            permissionBtn.setVisibility(showPermBtn ? View.VISIBLE : View.GONE);
        }
        if (positiveBtn != null) {
            positiveBtn.setEnabled(enableOpen);
        }
    }

    private String validateAndNormalize(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        File dir = new File(raw);
        if (!dir.exists() || !dir.isDirectory()) {
            return null;
        }
        if (needsAllFilesPermission(dir) && !dir.canRead()) {
            return null;
        }
        return dir.getAbsolutePath();
    }

    private static boolean needsAllFilesPermission(File dir) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        if (Environment.isExternalStorageManager()) {
            return false;
        }
        String path = dir.getAbsolutePath();
        return path.startsWith("/storage/") || path.startsWith("/sdcard");
    }

    private void openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(intent);
        } catch (Exception e) {
            try {
                activity.startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Exception ignored) {
            }
        }
    }

    private String getCurrentInput() {
        return pathInput != null && pathInput.getText() != null
                ? pathInput.getText().toString().trim()
                : "";
    }

    private String getProjectsPath() {
        if (runtimeManager != null && runtimeManager.getProjectsDir() != null) {
            return runtimeManager.getProjectsDir().getAbsolutePath();
        }
        return Environment.getExternalStorageDirectory().getAbsolutePath();
    }

    private String resolveInitialPath() {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_LAST_PATH, null);
        if (saved != null && !saved.trim().isEmpty()) {
            return saved.trim();
        }
        return getProjectsPath();
    }

    private void saveLastPath(String path) {
        activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_PATH, path)
                .apply();
    }

    private void deliverConfirmed(String path) {
        if (!delivered) {
            delivered = true;
            if (callback != null) {
                callback.onPathConfirmed(path);
            }
        }
    }

    private void deliverCancelled() {
        if (!delivered) {
            delivered = true;
            if (callback != null) {
                callback.onCancelled();
            }
        }
    }

    private void addShortcutChip(LinearLayout parent, String label, final String targetPath,
                                 int bgColor, int textColor, int borderColor) {
        Button chip = makeButton(label, bgColor, textColor, borderColor);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        chip.setMinHeight(0);
        chip.setMinimumHeight(0);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pathInput.setText(targetPath);
                pathInput.setSelection(targetPath.length());
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        parent.addView(chip, lp);
    }

    private Button makeButton(String text, int bgColor, int textColor, int borderColor) {
        Button btn = new Button(activity);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setPadding(dp(12), dp(8), dp(12), dp(8));
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setBackground(roundedBox(bgColor, borderColor, dp(8)));
        return btn;
    }

    private GradientDrawable roundedBox(int fillColor, int strokeColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setStroke(dp(1), strokeColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, activity.getResources().getDisplayMetrics()));
    }
}
