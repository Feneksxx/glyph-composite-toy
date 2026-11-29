package com.feneksxx.glyphcomposite;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Companion settings screen for Glyph Composite with live interactive previews,
 * brightness profiles, virtualized app filter picker, and a test button that plays the
 * notification animation on the real matrix.
 */
public class MainActivity extends Activity {
    private static final long SCENE_HOLD_MS = 4000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable restoreDefaultScene = this::restoreDefaultScene;
    private final GlyphSettings currentSettings = new GlyphSettings();

    private GlyphMatrixView livePreview;
    private TextView previewCaption;
    private Button notificationAccessButton;
    private AlertDialog notificationDialog;
    private volatile boolean activityDestroyed;
    private volatile Thread notificationAppsLoader;
    private List<AppEntry> notificationApplicationsCache;

    // Profile & slider synchronization
    private final Map<String, SliderBinding> brightnessSliders = new LinkedHashMap<>();
    private Button[] profileButtons;
    private boolean syncingSliders;

    // Overlay options container (shown only when Ring/Heart style is selected)
    private LinearLayout overlayOptionsContainer;
    private TextView overlayOptionsHint;

    private boolean volumeReceiverRegistered;
    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (livePreview == null) return;
            AudioManager audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audio == null) return;
            int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            livePreview.setLiveVolume(audio.getStreamVolume(AudioManager.STREAM_MUSIC), max);
            showScene(GlyphPreviewRenderer.Scene.VOLUME, getString(R.string.preview_volume_buttons));
        }
    };
    private SharedPreferences preferences;

    private static final class SliderBinding {
        final SeekBar bar;
        final TextView valueText;
        final int min;

        SliderBinding(SeekBar bar, TextView valueText, int min) {
            this.bar = bar;
            this.valueText = valueText;
            this.min = min;
        }
    }

    private static final class AppEntry {
        final String packageName;
        final String label;
        final String labelLower;
        final String packageLower;
        final boolean system;
        final boolean hasLauncher;
        Drawable icon;

        AppEntry(String packageName, String label, boolean system, boolean hasLauncher,
                Drawable icon) {
            this.packageName = packageName;
            this.label = label;
            this.labelLower = label.toLowerCase(Locale.ROOT);
            this.packageLower = packageName.toLowerCase(Locale.ROOT);
            this.system = system;
            this.hasLauncher = hasLauncher;
            this.icon = icon;
        }
    }

    @Override protected void attachBaseContext(Context base) {
        String language = base.getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE)
                .getString(GlyphSettings.LANGUAGE, GlyphSettings.LANGUAGE_SYSTEM);
        if (GlyphSettings.LANGUAGE_SYSTEM.equals(language)) {
            super.attachBaseContext(base);
            return;
        }
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(Locale.forLanguageTag(language));
        super.attachBaseContext(base.createConfigurationContext(configuration));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences(GlyphSettings.PREFS, MODE_PRIVATE);
        GlyphSettings.migrate(preferences);
        currentSettings.load(preferences);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int baseSidePad = dp(24);
        int baseBottomPad = dp(24);
        root.setPadding(baseSidePad, dp(14), baseSidePad, baseBottomPad);
        root.setBackgroundColor(Color.BLACK);

        TextView title = text(getString(R.string.ui_title), 32, Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView description = text(getString(R.string.ui_description), 15,
                Color.rgb(175, 175, 175));
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(14);
        root.addView(description, descriptionParams);

        addLanguageControl(root);
        addNotificationFilterControl(root);

        root.addView(new Space(this), new LinearLayout.LayoutParams(1, dp(18)));

        addBrightnessProfilesCard(root);
        addMasterBrightnessCard(root);

        // Every brightness slider lives in the card of the thing it controls.
        addClockCard(root);
        addBatteryCard(root);
        addVisualizerControls(root);
        addVolumeCard(root);
        addNotificationAnimationControl(root);
        addLongPressCard(root);

        LinearLayout.LayoutParams firstButtonParams = new LinearLayout.LayoutParams(-1, dp(52));
        firstButtonParams.topMargin = dp(12);
        notificationAccessButton = actionButton(getString(R.string.notification_access), false);
        notificationAccessButton.setOnClickListener(v -> openNotificationListenerSettings());
        root.addView(notificationAccessButton, firstButtonParams);

        LinearLayout.LayoutParams managerParams = new LinearLayout.LayoutParams(-1, dp(52));
        managerParams.topMargin = dp(10);
        Button manager = actionButton(getString(R.string.open_glyph_toys), true);
        manager.setOnClickListener(v -> openGlyphToysManager());
        root.addView(manager, managerParams);

        TextView credit = text(getString(R.string.author_credit), 12, Color.rgb(135, 135, 135));
        credit.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams creditParams = new LinearLayout.LayoutParams(-1, -2);
        creditParams.topMargin = dp(18);
        root.addView(credit, creditParams);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.BLACK);
        scrollView.setClipToPadding(false);
        scrollView.addView(root);

        View header = buildLivePreview();
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.BLACK);
        page.addView(header, new LinearLayout.LayoutParams(-1, -2));
        page.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));

        // Respect system bars & display cutouts on edge-to-edge Android 15+ devices.
        View previewRow = ((ViewGroup) header).getChildAt(0);
        int headerLeftPad = previewRow.getPaddingLeft();
        int headerTopPad = previewRow.getPaddingTop();
        int headerRightPad = previewRow.getPaddingRight();
        int headerBottomPad = previewRow.getPaddingBottom();
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets sys = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            previewRow.setPadding(headerLeftPad + sys.left, headerTopPad + sys.top,
                    headerRightPad + sys.right, headerBottomPad);
            root.setPadding(baseSidePad + sys.left, dp(14),
                    baseSidePad + sys.right, baseBottomPad + sys.bottom);
            return insets;
        });

        setContentView(page);
    }

    @Override protected void onResume() {
        super.onResume();
        updateNotificationAccessButton();
        currentSettings.load(preferences);
        if (!volumeReceiverRegistered) {
            registerReceiver(volumeReceiver, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
            volumeReceiverRegistered = true;
        }
    }

    @Override protected void onPause() {
        if (volumeReceiverRegistered) {
            unregisterReceiver(volumeReceiver);
            volumeReceiverRegistered = false;
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        activityDestroyed = true;
        handler.removeCallbacksAndMessages(null);
        Thread loader = notificationAppsLoader;
        if (loader != null) loader.interrupt();
        if (notificationDialog != null && notificationDialog.isShowing()) {
            notificationDialog.dismiss();
        }
        notificationDialog = null;
        super.onDestroy();
    }

    private View buildLivePreview() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(24), dp(16), dp(24), dp(12));
        bar.setBackgroundColor(Color.BLACK);

        livePreview = new GlyphMatrixView(this);
        bar.addView(livePreview, new LinearLayout.LayoutParams(dp(124), dp(124)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView eyebrow = text(getString(R.string.preview_title), 11, Color.rgb(135, 135, 135));
        eyebrow.setLetterSpacing(0.12f);
        texts.addView(eyebrow);
        previewCaption = text(getString(R.string.preview_all), 14, Color.WHITE);
        previewCaption.setPadding(0, dp(6), 0, 0);
        texts.addView(previewCaption);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1f);
        textParams.leftMargin = dp(16);
        bar.addView(texts, textParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(45, 45, 45));
        header.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        return header;
    }

    private void showScene(GlyphPreviewRenderer.Scene scene, CharSequence caption) {
        if (livePreview == null) return;
        livePreview.setScene(scene);
        livePreview.replay();
        previewCaption.setText(caption);
        handler.removeCallbacks(restoreDefaultScene);
        handler.postDelayed(restoreDefaultScene, holdFor(scene));
    }

    /**
     * How long a scene stays in the preview. A notification needs its whole loop (the flash and
     * the return into the dot), otherwise the ending is cut off half way and the dot just pops in.
     */
    private long holdFor(GlyphPreviewRenderer.Scene scene) {
        if (scene == GlyphPreviewRenderer.Scene.NOTIFICATION) {
            return Math.max(SCENE_HOLD_MS, GlyphPreviewRenderer.notificationCycleMs(
                    preferences.getInt(GlyphSettings.NOTIFICATION_STYLE, 0)));
        }
        return SCENE_HOLD_MS;
    }

    /**
     * Plays the chosen notification animation on the real matrix too, the same way the test
     * button does. It shows only when Glyph Composite is the toy selected with the Glyph Button:
     * Nothing's SDK gives a toy priority over anything an app draws, so there is no other way to
     * get a picture onto the back. When the toy is not running, the caption says so.
     */
    private void playNotificationOnDevice(long flashWindowMs) {
        GlyphNotificationListener.showTestNotification(
                preferences.getInt(GlyphSettings.NOTIFICATION_STYLE, 0), flashWindowMs);
        Intent render = new Intent(CompositeGlyphToyService.ACTION_RENDER_TEST_NOTIFICATION);
        render.setPackage(getPackageName());
        sendBroadcast(render);
        if (!CompositeGlyphToyService.isActive() && previewCaption != null) {
            previewCaption.setText(previewCaption.getText() + "\n"
                    + getString(R.string.preview_device_hint));
        }
    }

    private CharSequence notificationCaption(int style) {
        if (style == GlyphOverlayAnimations.STYLE_HEART) {
            return getString(R.string.preview_notification_heart);
        }
        return getString(GlyphOverlayAnimations.isOverlayStyle(style)
                ? R.string.preview_notification_ring : R.string.preview_notification);
    }

    private void restoreDefaultScene() {
        if (livePreview == null || activityDestroyed) return;
        livePreview.setScene(GlyphPreviewRenderer.Scene.ALL);
        previewCaption.setText(R.string.preview_all);
    }

    // --------------------------------------------------- language & profiles

    private void addLanguageControl(LinearLayout root) {
        LinearLayout box = card();
        TextView title = sectionTitle(getString(R.string.language_title));
        box.addView(title);

        String[] labels = {
                getString(R.string.language_system),
                getString(R.string.language_russian),
                getString(R.string.language_english)
        };
        String[] values = {GlyphSettings.LANGUAGE_SYSTEM, "ru", "en"};
        String saved = preferences.getString(GlyphSettings.LANGUAGE, GlyphSettings.LANGUAGE_SYSTEM);
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(saved)) { selected = i; break; }
        }
        addPillSelector(box, labels, selected, chosen -> {
            if (!values[chosen].equals(preferences.getString(
                    GlyphSettings.LANGUAGE, GlyphSettings.LANGUAGE_SYSTEM))) {
                preferences.edit().putString(GlyphSettings.LANGUAGE, values[chosen]).apply();
                recreate();
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        root.addView(box, params);
    }

    private void addBrightnessProfilesCard(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.profiles_title)));

        String[] labels = {
                getString(R.string.profile_minimal),
                getString(R.string.profile_nothing),
                getString(R.string.profile_bright)
        };
        currentSettings.load(preferences);
        profileButtons = addPillSelector(box, labels, currentSettings.matchingProfile(), chosen -> {
            GlyphSettings.applyProfile(preferences, chosen);
            syncSlidersFromPreferences();
            refreshProfileHighlight();
            showScene(GlyphPreviewRenderer.Scene.ALL, labels[chosen]);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(4);
        root.addView(box, params);
    }

    private void syncSlidersFromPreferences() {
        syncingSliders = true;
        try {
            int[] defaults = {
                    GlyphSettings.DEFAULT_MASTER_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS,
                    GlyphSettings.DEFAULT_BRIGHTNESS
            };
            String[] keys = {
                    GlyphSettings.MASTER_BRIGHTNESS,
                    GlyphSettings.CLOCK_BRIGHTNESS,
                    GlyphSettings.MUSIC_BRIGHTNESS,
                    GlyphSettings.VOLUME_BRIGHTNESS,
                    GlyphSettings.BATTERY_BRIGHTNESS,
                    GlyphSettings.NOTIFICATION_BRIGHTNESS,
                    GlyphSettings.NOTIFICATION_FLASH_BRIGHTNESS
            };
            for (int i = 0; i < keys.length; i++) {
                SliderBinding binding = brightnessSliders.get(keys[i]);
                if (binding == null) continue;
                int raw = preferences.getInt(keys[i], defaults[i]);
                int clamped = Math.max(binding.min,
                        Math.min(GlyphSettings.MAX_BRIGHTNESS, raw));
                binding.bar.setProgress(clamped - binding.min);
                binding.valueText.setText(percent(clamped));
            }
        } finally {
            syncingSliders = false;
        }
    }

    private void refreshProfileHighlight() {
        if (profileButtons == null) return;
        currentSettings.load(preferences);
        int match = currentSettings.matchingProfile();
        for (int i = 0; i < profileButtons.length; i++) {
            stylePill(profileButtons[i], i == match);
        }
    }

    // --------------------------------------------------- notifications picker

    private void addNotificationFilterControl(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.notification_apps_title)));

        TextView summary = text(notificationFilterSummary(), 13, Color.rgb(135, 135, 135));
        summary.setPadding(0, dp(8), 0, dp(8));
        box.addView(summary);

        Button choose = actionButton(getString(R.string.notification_apps_choose), false);
        choose.setOnClickListener(v -> showNotificationPackageDialog(summary));
        box.addView(choose, new LinearLayout.LayoutParams(-1, dp(48)));

        Switch dndSwitch = styledSwitch(getString(R.string.notification_respect_dnd),
                preferences.getBoolean(GlyphSettings.NOTIFICATION_RESPECT_DND, false));
        dndSwitch.setOnCheckedChangeListener((btn, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.NOTIFICATION_RESPECT_DND, checked).apply();
            // On: during Do Not Disturb there is no flash at all, only the quiet dot stays, so
            // the preview shows exactly that. Off: the notification flashes as usual.
            showScene(checked ? GlyphPreviewRenderer.Scene.NOTIFICATION_QUIET
                            : GlyphPreviewRenderer.Scene.NOTIFICATION,
                    getString(checked ? R.string.preview_dnd_on : R.string.preview_dnd_off));
        });
        LinearLayout.LayoutParams dndParams = new LinearLayout.LayoutParams(-1, -2);
        dndParams.topMargin = dp(10);
        box.addView(dndSwitch, dndParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        root.addView(box, params);
    }

    private String notificationFilterSummary() {
        Set<String> selected = preferences.getStringSet(GlyphSettings.NOTIFICATION_PACKAGES,
                Collections.emptySet());
        if (selected.contains(GlyphSettings.NOTIFICATION_NONE)) {
            return getString(R.string.notification_apps_none);
        }
        if (selected.isEmpty()) return getString(R.string.notification_apps_all);
        return getString(R.string.notification_apps_selected, selected.size());
    }

    private void showNotificationPackageDialog(TextView summary) {
        if (notificationDialog != null && notificationDialog.isShowing()) return;
        final List<AppEntry> allApps = new ArrayList<>();
        final List<AppEntry> filteredApps = new ArrayList<>();

        Set<String> saved = preferences.getStringSet(GlyphSettings.NOTIFICATION_PACKAGES,
                Collections.emptySet());
        boolean disabled = saved.contains(GlyphSettings.NOTIFICATION_NONE);
        boolean allSelected = saved.isEmpty();
        HashSet<String> working = new HashSet<>();
        if (!disabled && !allSelected) working.addAll(saved);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(14), dp(20), dp(4));
        content.setBackgroundColor(Color.rgb(14, 14, 14));

        TextView heading = text(getString(R.string.notification_apps_title), 13, Color.WHITE);
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setLetterSpacing(0.08f);
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        TextView countCaption = text("", 12, Color.rgb(150, 150, 150));
        countCaption.setPadding(0, dp(4), 0, 0);
        content.addView(countCaption);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint(getString(R.string.notification_apps_search));
        search.setHintTextColor(Color.rgb(120, 120, 120));
        search.setTextColor(Color.WHITE);
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(Color.rgb(28, 28, 28));
        searchBg.setCornerRadius(dp(22));
        search.setBackground(searchBg);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(46));
        searchParams.topMargin = dp(10);
        content.addView(search, searchParams);

        LinearLayout bulkActions = new LinearLayout(this);
        bulkActions.setGravity(Gravity.CENTER_VERTICAL);
        Button enableAll = actionButton(getString(R.string.notification_apps_enable_all), false);
        Button disableAll = actionButton(getString(R.string.notification_apps_disable_all), false);
        enableAll.setEnabled(false);
        disableAll.setEnabled(false);
        bulkActions.addView(enableAll, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams disableParams = new LinearLayout.LayoutParams(0, dp(42), 1);
        disableParams.leftMargin = dp(8);
        bulkActions.addView(disableAll, disableParams);
        LinearLayout.LayoutParams bulkParams = new LinearLayout.LayoutParams(-1, dp(42));
        bulkParams.topMargin = dp(10);
        content.addView(bulkActions, bulkParams);

        LinearLayout loading = new LinearLayout(this);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(0, dp(36), 0, dp(36));
        loading.addView(new ProgressBar(this), new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView loadingText = text(getString(R.string.notification_apps_loading), 13,
                Color.rgb(175, 175, 175));
        LinearLayout.LayoutParams loadingTextParams = new LinearLayout.LayoutParams(-2, -2);
        loadingTextParams.leftMargin = dp(12);
        loading.addView(loadingText, loadingTextParams);
        content.addView(loading, new LinearLayout.LayoutParams(-1, dp(420)));

        Runnable updateCount = () -> {
            if (allApps.isEmpty()) {
                countCaption.setText("");
            } else {
                countCaption.setText(getString(R.string.notification_apps_selected_count,
                        working.size(), allApps.size()));
            }
        };

        NotificationAppsAdapter adapter = new NotificationAppsAdapter(filteredApps, working,
                updateCount);
        ListView listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setAdapter(adapter);
        listView.setVisibility(View.GONE);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, dp(420));
        listParams.topMargin = dp(10);
        content.addView(listView, listParams);

        Runnable applyFilter = () -> {
            String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filteredApps.clear();
            for (AppEntry entry : allApps) {
                if (query.isEmpty() || entry.labelLower.contains(query)
                        || entry.packageLower.contains(query)) {
                    filteredApps.add(entry);
                }
            }
            adapter.notifyDataSetChanged();
        };

        enableAll.setOnClickListener(v -> {
            for (AppEntry entry : filteredApps) working.add(entry.packageName);
            adapter.notifyDataSetChanged();
            updateCount.run();
        });
        disableAll.setOnClickListener(v -> {
            for (AppEntry entry : filteredApps) working.remove(entry.packageName);
            adapter.notifyDataSetChanged();
            updateCount.run();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                applyFilter.run();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(content)
                .setPositiveButton(R.string.notification_apps_done, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        notificationDialog = dialog;
        dialog.setOnShowListener(ignored -> {
            if (dialog.getWindow() != null) {
                GradientDrawable dialogBg = new GradientDrawable();
                dialogBg.setColor(Color.rgb(14, 14, 14));
                dialogBg.setCornerRadius(dp(22));
                dialog.getWindow().setBackgroundDrawable(dialogBg);
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.WHITE);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.rgb(170, 170, 170));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (!allApps.isEmpty() && working.size() >= allApps.size()) {
                    preferences.edit().remove(GlyphSettings.NOTIFICATION_PACKAGES).apply();
                    GlyphNotificationListener.setAllowedPackages(Collections.emptySet());
                } else if (working.isEmpty()) {
                    HashSet<String> none = new HashSet<>();
                    none.add(GlyphSettings.NOTIFICATION_NONE);
                    preferences.edit().putStringSet(GlyphSettings.NOTIFICATION_PACKAGES, none)
                            .apply();
                    GlyphNotificationListener.setAllowedPackages(none);
                } else {
                    preferences.edit().putStringSet(GlyphSettings.NOTIFICATION_PACKAGES,
                            new HashSet<>(working)).apply();
                    GlyphNotificationListener.setAllowedPackages(working);
                }
                summary.setText(notificationFilterSummary());
                dialog.dismiss();
            });
        });
        dialog.setOnDismissListener(ignored -> notificationDialog = null);
        dialog.show();

        Runnable populateReady = () -> {
            loading.setVisibility(View.GONE);
            listView.setVisibility(View.VISIBLE);
            if (!disabled && allSelected) {
                for (AppEntry entry : allApps) working.add(entry.packageName);
            }
            enableAll.setEnabled(true);
            disableAll.setEnabled(true);
            applyFilter.run();
            updateCount.run();
        };

        if (notificationApplicationsCache != null) {
            allApps.addAll(notificationApplicationsCache);
            populateReady.run();
            return;
        }

        Thread loader = new Thread(() -> {
            ArrayList<AppEntry> loaded = new ArrayList<>();
            PackageManager pm = getPackageManager();
            for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                if (Thread.currentThread().isInterrupted() || activityDestroyed) return;
                if (getPackageName().equals(info.packageName)) continue;
                boolean system = isSystemApplication(info);
                boolean hasLauncher = pm.getLaunchIntentForPackage(info.packageName) != null;
                if (system && !hasLauncher) continue;
                String label = String.valueOf(pm.getApplicationLabel(info));
                Drawable icon = info.loadIcon(pm);
                loaded.add(new AppEntry(info.packageName, label, system, hasLauncher, icon));
            }
            Collections.sort(loaded, Comparator
                    .comparing((AppEntry e) -> e.system)
                    .thenComparing(e -> !e.hasLauncher)
                    .thenComparing(e -> e.labelLower));
            runOnUiThread(() -> {
                if (activityDestroyed || isFinishing() || isDestroyed()
                        || notificationDialog == null || !notificationDialog.isShowing()) return;
                notificationApplicationsCache = loaded;
                allApps.addAll(loaded);
                populateReady.run();
            });
        }, "glyph-app-list");
        notificationAppsLoader = loader;
        loader.start();
    }

    private final class NotificationAppsAdapter extends BaseAdapter {
        private final List<AppEntry> items;
        private final Set<String> working;
        private final Runnable onToggle;

        NotificationAppsAdapter(List<AppEntry> items, Set<String> working, Runnable onToggle) {
            this.items = items;
            this.working = working;
            this.onToggle = onToggle;
        }

        @Override public int getCount() { return items.size(); }
        @Override public AppEntry getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            RowHolder holder;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4), dp(7), 0, dp(7));

                ImageView icon = new ImageView(MainActivity.this);
                row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

                LinearLayout names = new LinearLayout(MainActivity.this);
                names.setOrientation(LinearLayout.VERTICAL);
                names.setPadding(dp(12), 0, dp(8), 0);
                TextView title = text("", 14, Color.WHITE);
                title.setSingleLine(true);
                TextView pkg = text("", 10, Color.rgb(125, 125, 125));
                pkg.setSingleLine(true);
                names.addView(title);
                names.addView(pkg, new LinearLayout.LayoutParams(-1, -2));
                row.addView(names, new LinearLayout.LayoutParams(0, -2, 1));

                CheckBox check = new CheckBox(MainActivity.this);
                check.setButtonTintList(new ColorStateList(
                        new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                        new int[] {Color.WHITE, Color.rgb(100, 100, 100)}));
                row.addView(check, new LinearLayout.LayoutParams(dp(48), dp(48)));

                holder = new RowHolder(icon, title, pkg, check);
                row.setTag(holder);
                convertView = row;
            } else {
                holder = (RowHolder) convertView.getTag();
            }

            AppEntry entry = items.get(position);
            holder.icon.setImageDrawable(entry.icon);
            holder.title.setText(entry.label);
            holder.pkg.setText(entry.packageName);

            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(working.contains(entry.packageName));
            holder.check.setOnCheckedChangeListener((button, checked) -> {
                if (checked) working.add(entry.packageName);
                else working.remove(entry.packageName);
                onToggle.run();
            });
            convertView.setOnClickListener(v -> holder.check.setChecked(!holder.check.isChecked()));
            return convertView;
        }
    }

    private static final class RowHolder {
        final ImageView icon;
        final TextView title;
        final TextView pkg;
        final CheckBox check;

        RowHolder(ImageView icon, TextView title, TextView pkg, CheckBox check) {
            this.icon = icon;
            this.title = title;
            this.pkg = pkg;
            this.check = check;
        }
    }

    private static boolean isSystemApplication(ApplicationInfo info) {
        int mask = ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
        return (info.flags & mask) != 0;
    }

    // --------------------------------------------------- clock & visualizer

    private void addClockCard(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.clock_font)));
        String[] fonts = {
                getString(R.string.font_classic),
                getString(R.string.font_thin),
                getString(R.string.font_grid)
        };
        addOptionTiles(box, GlyphSettings.CLOCK_FONT, GlyphSettings.DEFAULT_CLOCK_FONT, fonts, 3,
                (tile, i) -> {
                    tile.setScene(GlyphPreviewRenderer.Scene.CLOCK);
                    tile.setCrop(0, 7, 25, 11, dp(10));
                    tile.setOverrides(i, -1, -1);
                }, GlyphPreviewRenderer.Scene.ALL, i -> getString(R.string.preview_font));

        TextView formatLabel = sectionTitle(getString(R.string.clock_time_format));
        formatLabel.setPadding(0, dp(14), 0, 0);
        box.addView(formatLabel);
        String[] formats = {
                getString(R.string.time_format_system),
                getString(R.string.time_format_24h),
                getString(R.string.time_format_12h)
        };
        addPillSelector(box, formats,
                preferences.getInt(GlyphSettings.CLOCK_TIME_FORMAT, GlyphSettings.TIME_FORMAT_SYSTEM),
                chosen -> {
                    preferences.edit().putInt(GlyphSettings.CLOCK_TIME_FORMAT, chosen).apply();
                    showScene(GlyphPreviewRenderer.Scene.ALL, getString(R.string.preview_font));
                });

        Switch blinkColon = styledSwitch(getString(R.string.clock_blink_colon),
                preferences.getBoolean(GlyphSettings.CLOCK_BLINK_COLON, false));
        blinkColon.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.CLOCK_BLINK_COLON, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.ALL, getString(checked
                    ? R.string.preview_blink_colon_on : R.string.preview_blink_colon_off));
        });
        LinearLayout.LayoutParams blinkParams = new LinearLayout.LayoutParams(-1, -2);
        blinkParams.topMargin = dp(10);
        box.addView(blinkColon, blinkParams);

        addBrightnessSlider(box, getString(R.string.brightness_clock),
                GlyphSettings.CLOCK_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.ALL, 16);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    // ----------------------------------------------------------------- battery

    private void addBatteryCard(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.battery_style)));
        String[] styles = {
                getString(R.string.battery_style_line),
                getString(R.string.battery_style_icon),
                getString(R.string.battery_style_segments)
        };
        // The sizes on offer depend on the style, so that section is rebuilt when the style changes.
        final LinearLayout sizeBox = new LinearLayout(this);
        sizeBox.setOrientation(LinearLayout.VERTICAL);

        // Every tile shows the clock together with the battery, in the size chosen below.
        addOptionTiles(box, GlyphSettings.BATTERY_STYLE, GlyphBatteryStyles.STYLE_LINE, styles, 3,
                (tile, i) -> {
                    tile.setScene(GlyphPreviewRenderer.Scene.BATTERY);
                    tile.setCrop(3, 7, 19, 14, dp(10));
                    tile.setBatteryOverrides(i, -1);
                }, GlyphPreviewRenderer.Scene.ALL, i -> getString(R.string.preview_battery_style),
                null, style -> buildBatterySizeTiles(sizeBox, style));

        box.addView(sizeBox);
        buildBatterySizeTiles(sizeBox, Math.max(0, Math.min(GlyphBatteryStyles.STYLE_COUNT - 1,
                preferences.getInt(GlyphSettings.BATTERY_STYLE, GlyphBatteryStyles.STYLE_LINE))));

        Switch chargingLarge = styledSwitch(getString(R.string.battery_charging_large),
                preferences.getBoolean(GlyphSettings.CHARGING_LARGE_BATTERY, false));
        chargingLarge.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.CHARGING_LARGE_BATTERY, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.CHARGING, getString(checked
                    ? R.string.preview_charging_large : R.string.preview_charging_same));
        });
        LinearLayout.LayoutParams chargingParams = new LinearLayout.LayoutParams(-1, -2);
        chargingParams.topMargin = dp(12);
        box.addView(chargingLarge, chargingParams);

        Button showCharging = actionButton(getString(R.string.battery_show_charging), false);
        showCharging.setOnClickListener(v -> showScene(GlyphPreviewRenderer.Scene.CHARGING,
                getString(preferences.getBoolean(GlyphSettings.CHARGING_LARGE_BATTERY, false)
                        ? R.string.preview_charging_large : R.string.preview_charging_same)));
        LinearLayout.LayoutParams showParams = new LinearLayout.LayoutParams(-1, dp(44));
        showParams.topMargin = dp(10);
        box.addView(showCharging, showParams);

        addBrightnessSlider(box, getString(R.string.brightness_battery),
                GlyphSettings.BATTERY_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.ALL, 16);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    private void addVolumeCard(LinearLayout root) {
        LinearLayout box = card();
        addBrightnessSlider(box, getString(R.string.brightness_volume),
                GlyphSettings.VOLUME_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.VOLUME, 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    private void addVisualizerControls(LinearLayout root) {
        LinearLayout box = card();
        Switch enabled = styledSwitch(getString(R.string.visualizer_enabled),
                preferences.getBoolean(GlyphSettings.VISUALIZER_ENABLED, true));
        enabled.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.VISUALIZER_ENABLED, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.ALL, getString(checked
                    ? R.string.preview_visualizer : R.string.preview_visualizer_off));
        });
        box.addView(enabled);

        Switch screenOn = styledSwitch(getString(R.string.visualizer_screen_on),
                preferences.getBoolean(GlyphSettings.VISUALIZER_SCREEN_ON, true));
        screenOn.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.VISUALIZER_SCREEN_ON, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.ALL, getString(R.string.preview_visualizer_screen));
        });
        LinearLayout.LayoutParams onParams = new LinearLayout.LayoutParams(-1, -2);
        onParams.topMargin = dp(6);
        box.addView(screenOn, onParams);

        Switch screenOff = styledSwitch(getString(R.string.visualizer_screen_off),
                preferences.getBoolean(GlyphSettings.VISUALIZER_SCREEN_OFF, true));
        screenOff.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.VISUALIZER_SCREEN_OFF, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.ALL, getString(R.string.preview_visualizer_screen));
        });
        LinearLayout.LayoutParams offParams = new LinearLayout.LayoutParams(-1, -2);
        offParams.topMargin = dp(6);
        box.addView(screenOff, offParams);

        TextView styleTitle = sectionTitle(getString(R.string.visualizer_style));
        styleTitle.setPadding(0, dp(12), 0, 0);
        box.addView(styleTitle);
        String[] styles = {
                getString(R.string.visualizer_wave),
                getString(R.string.visualizer_pulse)
        };
        addOptionTiles(box, GlyphSettings.VISUALIZER_STYLE, 0, styles, 2, (tile, i) -> {
            tile.setScene(GlyphPreviewRenderer.Scene.VISUALIZER);
            tile.setCrop(4, 19, 17, 6, dp(10));
            tile.setOverrides(-1, i, -1);
        }, GlyphPreviewRenderer.Scene.ALL, i -> getString(R.string.preview_visualizer));

        box.addView(new Space(this), new LinearLayout.LayoutParams(1, dp(12)));
        addPreferenceSlider(box, getString(R.string.visualizer_speed),
                GlyphSettings.VISUALIZER_SPEED, 50, 200, 100,
                GlyphPreviewRenderer.Scene.ALL, getString(R.string.preview_visualizer));
        addBrightnessSlider(box, getString(R.string.brightness_music),
                GlyphSettings.MUSIC_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.ALL, 16);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    // --------------------------------------------------------- notifications

    private void addNotificationAnimationControl(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.notification_style)));

        String[] styles = {
                getString(R.string.notification_style_breathe),
                getString(R.string.notification_style_radar),
                getString(R.string.notification_style_orbit),
                getString(R.string.notification_style_spiral),
                getString(R.string.notification_style_diagonal),
                getString(R.string.notification_style_checkerboard),
                getString(R.string.notification_style_figure_eight),
                getString(R.string.notification_style_ring_spin),
                getString(R.string.notification_style_ring_heartbeat),
                getString(R.string.notification_style_ring_chase),
                getString(R.string.notification_style_ring_fill),
                getString(R.string.notification_style_heart)
        };

        overlayOptionsContainer = new LinearLayout(this);
        overlayOptionsContainer.setOrientation(LinearLayout.VERTICAL);

        overlayOptionsHint = text(getString(R.string.notification_overlay_options_hint),
                12, Color.rgb(135, 135, 135));
        overlayOptionsHint.setPadding(0, dp(10), 0, 0);

        addOptionTiles(box, GlyphSettings.NOTIFICATION_STYLE, 0, styles, 3, (tile, i) -> {
            if (GlyphOverlayAnimations.isOverlayStyle(i)) {
                tile.setScene(GlyphPreviewRenderer.Scene.NOTIFICATION_WITH_CLOCK);
            } else {
                tile.setScene(GlyphPreviewRenderer.Scene.NOTIFICATION_ONLY);
                tile.setCrop(8, 0, 9, 9, dp(10));
            }
            tile.setOverrides(-1, -1, i);
        }, GlyphPreviewRenderer.Scene.NOTIFICATION, this::notificationCaption, null, chosen -> {
            updateOverlayOptionsVisibility(chosen);
            playNotificationOnDevice(GlyphNotificationState.PREVIEW_FLASH_WINDOW_MS);
        });

        TextView smoothingTitle = sectionTitle(getString(R.string.notification_smoothing));
        smoothingTitle.setPadding(0, dp(14), 0, 0);
        overlayOptionsContainer.addView(smoothingTitle);
        String[] smoothing = {
                getString(R.string.smoothing_soft),
                getString(R.string.smoothing_crisp)
        };
        addOptionTiles(overlayOptionsContainer, GlyphSettings.NOTIFICATION_SMOOTHING, 0, smoothing, 2,
                (tile, i) -> {
                    tile.setScene(GlyphPreviewRenderer.Scene.NOTIFICATION_WITH_CLOCK);
                    tile.setSmoothingOverride(i);
                }, GlyphPreviewRenderer.Scene.NOTIFICATION, i -> getString(i == 1
                        ? R.string.preview_smoothing_crisp : R.string.preview_smoothing_soft),
                null, chosen -> playNotificationOnDevice(
                        GlyphNotificationState.PREVIEW_FLASH_WINDOW_MS));

        Switch invert = styledSwitch(getString(R.string.notification_invert),
                preferences.getBoolean(GlyphSettings.NOTIFICATION_INVERT, true));
        invert.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.NOTIFICATION_INVERT, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.NOTIFICATION, getString(checked
                    ? R.string.preview_invert_on : R.string.preview_invert_off));
            playNotificationOnDevice(GlyphNotificationState.PREVIEW_FLASH_WINDOW_MS);
        });
        LinearLayout.LayoutParams invertParams = new LinearLayout.LayoutParams(-1, -2);
        invertParams.topMargin = dp(10);
        overlayOptionsContainer.addView(invert, invertParams);

        Switch guard = styledSwitch(getString(R.string.notification_clock_guard),
                preferences.getBoolean(GlyphSettings.NOTIFICATION_CLOCK_GUARD, true));
        guard.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.NOTIFICATION_CLOCK_GUARD, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.NOTIFICATION, getString(checked
                    ? R.string.preview_guard_on : R.string.preview_guard_off));
            playNotificationOnDevice(GlyphNotificationState.PREVIEW_FLASH_WINDOW_MS);
        });
        LinearLayout.LayoutParams guardParams = new LinearLayout.LayoutParams(-1, -2);
        guardParams.topMargin = dp(8);
        overlayOptionsContainer.addView(guard, guardParams);

        box.addView(overlayOptionsContainer);
        box.addView(overlayOptionsHint);
        updateOverlayOptionsVisibility(preferences.getInt(GlyphSettings.NOTIFICATION_STYLE, 0));

        addBrightnessSlider(box, getString(R.string.brightness_flash),
                GlyphSettings.NOTIFICATION_FLASH_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.NOTIFICATION, 16);
        addBrightnessSlider(box, getString(R.string.brightness_notifications),
                GlyphSettings.NOTIFICATION_BRIGHTNESS, 0, GlyphSettings.DEFAULT_BRIGHTNESS,
                GlyphPreviewRenderer.Scene.ALL, 12);

        Button test = actionButton(getString(R.string.notification_test), true);
        LinearLayout.LayoutParams testParams = new LinearLayout.LayoutParams(-1, dp(44));
        testParams.topMargin = dp(12);
        test.setOnClickListener(v -> {
            showScene(GlyphPreviewRenderer.Scene.NOTIFICATION, notificationCaption(
                    preferences.getInt(GlyphSettings.NOTIFICATION_STYLE, 0)));
            playNotificationOnDevice(GlyphNotificationState.FLASH_WINDOW_MS);
        });
        box.addView(test, testParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    private void updateOverlayOptionsVisibility(int notificationStyle) {
        boolean overlay = GlyphOverlayAnimations.isOverlayStyle(notificationStyle);
        if (overlayOptionsContainer != null) {
            overlayOptionsContainer.setVisibility(overlay ? View.VISIBLE : View.GONE);
        }
        if (overlayOptionsHint != null) {
            overlayOptionsHint.setVisibility(overlay ? View.GONE : View.VISIBLE);
        }
    }

    // -------------------------------------------------------------- long press

    private void addLongPressCard(LinearLayout root) {
        LinearLayout box = card();
        box.addView(sectionTitle(getString(R.string.long_press_title)));

        // One action only: the battery percent in the big clock font for 4 seconds.
        Button status = pillButton(getString(R.string.long_press_status));
        stylePill(status, true);
        status.setOnClickListener(v -> showScene(GlyphPreviewRenderer.Scene.STATUS_OVERLAY,
                getString(R.string.preview_status_overlay)));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, dp(40));
        statusParams.topMargin = dp(10);
        box.addView(status, statusParams);

        // The other control: switch the long press on or off (on by default).
        Switch enabled = styledSwitch(getString(R.string.long_press_enabled),
                preferences.getBoolean(GlyphSettings.LONG_PRESS_BATTERY, true));
        enabled.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(GlyphSettings.LONG_PRESS_BATTERY, checked).apply();
            showScene(GlyphPreviewRenderer.Scene.STATUS_OVERLAY, getString(checked
                    ? R.string.preview_long_press_on : R.string.preview_long_press_off));
        });
        LinearLayout.LayoutParams enabledParams = new LinearLayout.LayoutParams(-1, -2);
        enabledParams.topMargin = dp(12);
        box.addView(enabled, enabledParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    // -------------------------------------------------------- system actions

    private void updateNotificationAccessButton() {
        if (notificationAccessButton == null) return;
        boolean granted = isNotificationAccessGranted();
        notificationAccessButton.setText(getString(granted
                ? R.string.notification_access_granted : R.string.notification_access_needed));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(26));
        bg.setColor(Color.rgb(26, 26, 26));
        bg.setStroke(dp(1), granted ? Color.rgb(120, 200, 140) : Color.rgb(220, 140, 80));
        notificationAccessButton.setBackground(bg);
    }

    private boolean isNotificationAccessGranted() {
        if (GlyphNotificationListener.isConnected()) return true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        return nm != null && nm.isNotificationListenerAccessGranted(
                new ComponentName(this, GlyphNotificationListener.class));
    }

    private void openNotificationListenerSettings() {
        Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException ignored) { }
    }

    private void openGlyphToysManager() {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName("com.nothing.thirdparty",
                "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity"));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.glyph_toys_open_error, Toast.LENGTH_SHORT).show();
        }
    }

    // ----------------------------------------------------------- ui builders

    /** The battery size tiles for one style: the icon has two sizes, the others three. */
    private void buildBatterySizeTiles(LinearLayout sizeBox, int style) {
        sizeBox.removeAllViews();
        TextView sizeTitle = sectionTitle(getString(R.string.battery_size));
        sizeTitle.setPadding(0, dp(14), 0, 0);
        sizeBox.addView(sizeTitle);
        final int[] options = GlyphBatteryStyles.sizeOptions(style);
        String[] labels = new String[options.length];
        for (int i = 0; i < options.length; i++) {
            labels[i] = getString(options[i] == GlyphBatteryStyles.SIZE_LARGE
                    ? R.string.battery_size_large
                    : options[i] == GlyphBatteryStyles.SIZE_MEDIUM
                    ? R.string.battery_size_medium : R.string.battery_size_small);
        }
        addOptionTiles(sizeBox, GlyphSettings.BATTERY_SIZE, GlyphBatteryStyles.SIZE_SMALL, labels,
                options.length, (tile, size) -> {
                    tile.setScene(GlyphPreviewRenderer.Scene.BATTERY);
                    tile.setCrop(3, 7, 19, 14, dp(10));
                    tile.setBatteryOverrides(-1, size);
                }, GlyphPreviewRenderer.Scene.ALL, size -> getString(
                        size == GlyphBatteryStyles.SIZE_LARGE ? R.string.preview_battery_large
                        : size == GlyphBatteryStyles.SIZE_MEDIUM ? R.string.preview_battery_medium
                        : R.string.preview_battery_small),
                options, null);
    }

    private interface TileConfigurer { void configure(GlyphMatrixView tile, int optionIndex); }
    private interface CaptionProvider { CharSequence caption(int optionIndex); }
    private interface PillSelectionListener { void onSelected(int index); }
    private interface ChoiceListener { void onChosen(int value); }

    private void addOptionTiles(LinearLayout box, String key, int defaultValue,
            String[] labels, int columns, TileConfigurer configurer,
            GlyphPreviewRenderer.Scene scene, CaptionProvider captions) {
        addOptionTiles(box, key, defaultValue, labels, columns, configurer, scene, captions,
                null, null);
    }

    /**
     * @param values   the saved value of each tile, or null when tile i saves the value i. The
     *                 configurer and the captions also get this value. A saved value that no tile
     *                 has selects the first tile.
     * @param chosen   called with the saved value after a tile was tapped, or null
     */
    private void addOptionTiles(LinearLayout box, String key, int defaultValue,
            String[] labels, int columns, TileConfigurer configurer,
            GlyphPreviewRenderer.Scene scene, CaptionProvider captions, int[] values,
            ChoiceListener chosenListener) {
        final int count = labels.length;
        final LinearLayout[] tiles = new LinearLayout[count];
        final int stored = preferences.getInt(key, defaultValue);
        int found = values == null ? Math.max(0, Math.min(count - 1, stored)) : 0;
        if (values != null) {
            for (int i = 0; i < count; i++) {
                if (values[i] == stored) found = i;
            }
        }
        final int selected = found;

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int rows = (count + columns - 1) / columns;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rowParams.topMargin = dp(8);
            grid.addView(row, rowParams);
            for (int c = 0; c < columns; c++) {
                int index = r * columns + c;
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c > 0) cell.leftMargin = dp(8);
                if (index >= count) {
                    row.addView(new Space(this), cell);
                    continue;
                }
                LinearLayout tile = new LinearLayout(this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setPadding(dp(6), dp(6), dp(6), dp(6));
                tile.setContentDescription(labels[index]);
                GlyphMatrixView picture = new GlyphMatrixView(this);
                configurer.configure(picture, values == null ? index : values[index]);
                tile.addView(picture, new LinearLayout.LayoutParams(-1, -2));
                TextView label = text(labels[index], 9, Color.rgb(175, 175, 175));
                label.setGravity(Gravity.CENTER);
                label.setLetterSpacing(0.04f);
                label.setPadding(0, dp(6), 0, 0);
                tile.addView(label, new LinearLayout.LayoutParams(-1, -2));

                final int chosen = index;
                tile.setOnClickListener(v -> {
                    int value = values == null ? chosen : values[chosen];
                    preferences.edit().putInt(key, value).apply();
                    for (int i = 0; i < count; i++) styleTile(tiles[i], i == chosen);
                    showScene(scene, captions.caption(value));
                    if (chosenListener != null) chosenListener.onChosen(value);
                });
                tiles[index] = tile;
                styleTile(tile, index == selected);
                row.addView(tile, cell);
            }
        }
        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(-1, -2);
        gridParams.topMargin = dp(10);
        box.addView(grid, gridParams);
    }

    private Button[] addPillSelector(LinearLayout box, String[] labels, int selectedIndex,
            PillSelectionListener listener) {
        LinearLayout row = new LinearLayout(this);
        Button[] buttons = new Button[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int chosen = i;
            Button pill = pillButton(labels[i]);
            stylePill(pill, i == selectedIndex);
            pill.setOnClickListener(v -> {
                for (int j = 0; j < buttons.length; j++) stylePill(buttons[j], j == chosen);
                listener.onSelected(chosen);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            if (i > 0) lp.leftMargin = dp(6);
            row.addView(pill, lp);
            buttons[i] = pill;
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        box.addView(row, params);
        return buttons;
    }

    private Button pillButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(10);
        button.setSingleLine(true);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setLetterSpacing(0.06f);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return button;
    }

    private void stylePill(Button button, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        if (selected) {
            bg.setColor(Color.WHITE);
            button.setTextColor(Color.BLACK);
        } else {
            bg.setColor(Color.rgb(20, 20, 20));
            bg.setStroke(dp(1), Color.rgb(65, 65, 65));
            button.setTextColor(Color.rgb(175, 175, 175));
        }
        button.setBackground(bg);
    }

    private void styleTile(LinearLayout tile, boolean selected) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(14));
        background.setColor(selected ? Color.rgb(34, 34, 34) : Color.rgb(20, 20, 20));
        background.setStroke(dp(selected ? 2 : 1), selected ? Color.WHITE : Color.rgb(55, 55, 55));
        tile.setBackground(background);
        ((TextView) tile.getChildAt(1)).setTextColor(selected
                ? Color.WHITE : Color.rgb(150, 150, 150));
    }

    private void addPreferenceSlider(LinearLayout root, String label, String key,
            int min, int max, int def, GlyphPreviewRenderer.Scene scene, CharSequence caption) {
        TextView value = text("", 16, Color.WHITE);
        TextView title = text(label, 12, Color.rgb(175, 175, 175));
        LinearLayout row = new LinearLayout(this);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(value);
        root.addView(row);

        SeekBar bar = new SeekBar(this);
        int saved = Math.max(min, Math.min(max, preferences.getInt(key, def)));
        bar.setMax(max - min);
        bar.setProgress(saved - min);
        value.setText(saved + "%");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                int v = progress + min;
                value.setText(v + "%");
                preferences.edit().putInt(key, v).apply();
                showScene(scene, caption);
            }
            @Override public void onStartTrackingTouch(SeekBar b) { showScene(scene, caption); }
            @Override public void onStopTrackingTouch(SeekBar b) { }
        });
        root.addView(bar);
    }

    /** The overall brightness, in a card of its own at the top: it belongs to everything. */
    private void addMasterBrightnessCard(LinearLayout root) {
        LinearLayout box = card();
        addBrightnessSlider(box, getString(R.string.brightness_master),
                GlyphSettings.MASTER_BRIGHTNESS, GlyphSettings.MIN_MASTER_BRIGHTNESS,
                GlyphSettings.DEFAULT_MASTER_BRIGHTNESS, GlyphPreviewRenderer.Scene.ALL, 0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        root.addView(box, params);
    }

    /**
     * A brightness slider inside the card of the thing it controls. It is registered by its
     * preference key, so the brightness profiles still move it.
     */
    private void addBrightnessSlider(LinearLayout container, String label, String key,
            int minBrightness, int defaultBrightness, GlyphPreviewRenderer.Scene scene,
            int topMarginDp) {
        TextView brightnessTitle = sectionTitle(label);
        TextView brightnessValue = text("", 18, Color.WHITE);
        brightnessValue.setTypeface(Typeface.create("monospace", Typeface.BOLD));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(brightnessTitle, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(brightnessValue, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(topMarginDp);
        container.addView(row, rowParams);

        SeekBar slider = new SeekBar(this);
        slider.setMax(GlyphSettings.MAX_BRIGHTNESS - minBrightness);
        int saved = Math.max(minBrightness, Math.min(GlyphSettings.MAX_BRIGHTNESS,
                preferences.getInt(key, defaultBrightness)));
        slider.setProgress(saved - minBrightness);
        brightnessValue.setText(percent(saved));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (syncingSliders) return;
                int value = progress + minBrightness;
                brightnessValue.setText(percent(value));
                preferences.edit().putInt(key, value).apply();
                refreshProfileHighlight();
                showScene(scene, label);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { showScene(scene, label); }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });

        brightnessSliders.put(key, new SliderBinding(slider, brightnessValue, minBrightness));
        container.addView(slider, new LinearLayout.LayoutParams(-1, -2));
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(14));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(26, 26, 26));
        background.setCornerRadius(dp(18));
        background.setStroke(dp(1), Color.rgb(55, 55, 55));
        card.setBackground(background);
        return card;
    }

    private Switch styledSwitch(String label, boolean checked) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Color.WHITE);
        sw.setTextSize(12);
        sw.setChecked(checked);
        return sw;
    }

    private TextView sectionTitle(String value) {
        TextView title = text(value, 12, Color.rgb(175, 175, 175));
        title.setLetterSpacing(0.10f);
        return title;
    }

    private Button actionButton(String label, boolean filled) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setLetterSpacing(0.08f);
        button.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(26));
        if (filled) {
            background.setColor(Color.WHITE);
            button.setTextColor(Color.BLACK);
        } else {
            background.setColor(Color.rgb(26, 26, 26));
            background.setStroke(dp(1), Color.rgb(90, 90, 90));
            button.setTextColor(Color.WHITE);
        }
        button.setBackground(background);
        return button;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setFontFeatureSettings("tnum");
        return view;
    }

    private static String percent(int brightness) {
        return Math.round(brightness / (float) GlyphSettings.MAX_BRIGHTNESS * 100f) + "%";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
