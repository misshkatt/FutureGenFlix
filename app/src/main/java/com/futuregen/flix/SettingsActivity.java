package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.Arrays;

public class SettingsActivity extends Activity {
    private static final String[] AUDIO_KEYS = {"last", "default", "Bengali", "Hindi", "English", "Tamil", "Telugu", "Japanese", "Korean"};
    private static final String[] AUDIO_LABELS = {"Remember my last choice", "File's default track", "Bangla (Bengali)", "Hindi", "English",
            "Tamil", "Telugu", "Japanese", "Korean"};
    private static final String[] SUB_SIZES = {"Small", "Medium", "Large", "Extra large"};

    private LinearLayout col;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        LinearLayout root = Ui.vbox(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.header(this, "Settings"));
        ScrollView sv = new ScrollView(this);
        col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(4), 0, Ui.dp(40));
        sv.addView(col);
        root.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setContentView(root);
        render();
    }

    private void render() {
        col.removeAllViews();
        final Store s = Store.get();

        section("Playback");
        int ai = Math.max(0, Arrays.asList(AUDIO_KEYS).indexOf(s.str("audioLang", "last")));
        row(Icon.AUDIO, "Preferred audio language", AUDIO_LABELS[ai] + "\nUsed automatically for dual-audio files", () ->
                Ui.sheet(this, "Preferred audio language", Arrays.asList(AUDIO_LABELS), ai, i -> {
                    s.put("audioLang", AUDIO_KEYS[i]);
                    render();
                }));
        toggle(Icon.NEXT, "Auto-play next episode", "Start the next episode when one ends", "autonext", true);
        toggle(Icon.PIP, "Picture-in-picture", "Keep watching in a small window when you leave the app", "autopip", true);
        toggle(Icon.EXTERNAL, "Always open in VLC app", "Use the VLC app instead of the built-in VLC player", "external", false);
        int ss = s.integer("subSize", 1);
        row(Icon.SUBS, "Subtitle size", SUB_SIZES[ss], () ->
                Ui.sheet(this, "Subtitle size", Arrays.asList(SUB_SIZES), ss, i -> {
                    s.put("subSize", i);
                    render();
                }));

        int hw = s.integer("hw", 0);
        row(Icon.CPU, "Video decoder", hw == 0 ? "Hardware (fast, saves battery)" : "Software (most compatible)", () ->
                Ui.sheet(this, "Video decoder", Arrays.asList("Hardware (recommended)", "Software (use if video looks broken)"), hw, i -> {
                    s.put("hw", i);
                    render();
                }));
        toggle(Icon.VOLUME, "Volume boost up to 200%", "Swipe up on the right side of the player beyond 100%", "boost", true);
        final int[] caches = {1500, 3000, 6000, 10000};
        final String[] cacheLabels = {"Small (1.5 s, starts fastest)", "Normal (3 s)", "Large (6 s)", "Extra large (10 s, for slow Wi-Fi)"};
        int ci = Math.max(0, Arrays.binarySearch(caches, s.integer("cache", 3000)));
        row(Icon.SYNC, "Streaming buffer", cacheLabels[ci], () ->
                Ui.sheet(this, "Streaming buffer", Arrays.asList(cacheLabels), ci, i -> {
                    s.put("cache", caches[i]);
                    render();
                }));

        section("Server");
        row(Icon.SERVER, "Circle FTP API address", s.apiBase(), this::editServer);

        section("Updates");
        row(Icon.DOWNLOAD, "Check for updates", "Installed version: v" + Updater.currentName(this), () -> Updater.check(this, true));
        toggle(Icon.INFO, "Automatic update check", "Tell me when a new version is available", "autoupdate", true);

        section("Storage");
        row(Icon.HISTORY, "Clear watch history", "Removes Continue Watching and resume points", () ->
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Clear watch history?")
                        .setPositiveButton("Clear", (d, w) -> {
                            s.clearHistory();
                            Ui.toast(this, "Watch history cleared");
                        })
                        .setNegativeButton("Cancel", null).show());
        row(Icon.TRASH, "Clear image cache", "Frees space used by posters", () -> {
            ImageLoader.get(this).clearDisk();
            Ui.toast(this, "Image cache cleared");
        });

        section("About");
        LinearLayout about = Ui.vbox(this);
        about.setGravity(Gravity.CENTER_HORIZONTAL);
        about.setPadding(Ui.dp(20), Ui.dp(22), Ui.dp(20), Ui.dp(22));
        about.setBackground(Ui.round(Ui.CARD, 14));
        TextView logo = Ui.text(this, "FUTUREGEN", 26, Ui.ACCENT, Ui.BLACK);
        logo.setLetterSpacing(0.06f);
        about.addView(logo);
        TextView fl = Ui.text(this, "F L I X   v" + Updater.currentName(this), 12, Ui.SUB, Ui.BOLD);
        about.addView(fl);
        TextView by = Ui.text(this, "Developed by", 12, Ui.MUTED, Ui.NORMAL);
        by.setPadding(0, Ui.dp(16), 0, 0);
        about.addView(by);
        about.addView(Ui.text(this, "Md Mishkatullah", 18, Ui.WHITE, Ui.BOLD));
        about.addView(Ui.text(this, "FutureGen Academy", 14, Ui.ACCENT, Ui.BOLD));
        TextView note = Ui.text(this, "This app does not host any content. It plays files from the Circle Network FTP "
                + "servers that your own internet connection can reach.", 11.5f, Ui.MUTED, Ui.NORMAL);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, Ui.dp(14), 0, 0);
        about.addView(note);
        col.addView(about, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(16), Ui.dp(4), Ui.dp(16), 0));
    }

    private void section(String t) {
        TextView v = Ui.text(this, t.toUpperCase(), 12, Ui.ACCENT, Ui.BOLD);
        v.setLetterSpacing(0.12f);
        v.setPadding(Ui.dp(18), Ui.dp(22), Ui.dp(18), Ui.dp(8));
        col.addView(v);
    }

    private LinearLayout baseRow(int icon, String title, String sub) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        r.setBackground(Ui.ripple(null, 0));
        ImageView iv = Ui.icon(this, icon, Ui.WHITE, 40, 9);
        iv.setBackground(Ui.round(Ui.CARD2, 10));
        r.addView(iv);
        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(14), 0, Ui.dp(8), 0);
        tx.addView(Ui.text(this, title, 15, Ui.WHITE, Ui.MEDIUM));
        TextView s = Ui.text(this, sub, 12, Ui.MUTED, Ui.NORMAL);
        s.setPadding(0, Ui.dp(2), 0, 0);
        tx.addView(s);
        r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        col.addView(r);
        return r;
    }

    private void row(int icon, String title, String sub, Runnable click) {
        LinearLayout r = baseRow(icon, title, sub);
        r.addView(Ui.icon(this, Icon.CHEV, Ui.MUTED, 20, 2));
        r.setOnClickListener(v -> click.run());
    }

    private void toggle(int icon, String title, String sub, final String key, boolean def) {
        LinearLayout r = baseRow(icon, title, sub);
        final Switch sw = new Switch(this);
        sw.setChecked(Store.get().bool(key, def));
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{Ui.ACCENT, 0xFFBBBBBB}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0x88E50914, 0x55FFFFFF}));
        sw.setOnCheckedChangeListener((v, on) -> Store.get().put(key, on));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
    }

    private void editServer() {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setText(Store.get().apiBase());
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Circle FTP API address")
                .setMessage("Only change this if Circle moves its site. Default:\n" + Api.DEFAULT_BASE)
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    Store.get().put("api", et.getText().toString().trim());
                    render();
                })
                .setNeutralButton("Reset", (d, w) -> {
                    Store.get().put("api", Api.DEFAULT_BASE);
                    render();
                })
                .setNegativeButton("Cancel", null).show();
    }

}
