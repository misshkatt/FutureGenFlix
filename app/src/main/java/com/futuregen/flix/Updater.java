package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * In-app updates: checks the GitHub Releases of the app, downloads the newer APK and installs it
 * over the current app (settings, My List and history are kept).
 */
public final class Updater {
    static final String RELEASES = "https://api.github.com/repos/misshkatt/FutureGenFlix/releases?per_page=20";
    private static final Pattern TAG = Pattern.compile("^v\\d+\\.\\d+\\.(\\d+)$");
    private static File pendingApk;
    private static boolean running;

    public static class Info {
        public int code;
        public String name = "", notes = "", url = "";
        public long size;
    }

    public static int currentCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String currentName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    static Info latest() throws Exception {
        JSONArray a = new JSONArray(Api.text(RELEASES));
        Info best = null;
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.optJSONObject(i);
            if (r == null || r.optBoolean("draft") || r.optBoolean("prerelease")) continue;
            Matcher m = TAG.matcher(r.optString("tag_name"));
            if (!m.find()) continue;
            JSONArray assets = r.optJSONArray("assets");
            if (assets == null) continue;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject as = assets.optJSONObject(j);
                if (as == null || !as.optString("name").toLowerCase().endsWith(".apk")) continue;
                int code = Integer.parseInt(m.group(1));
                if (best == null || code > best.code) {
                    best = new Info();
                    best.code = code;
                    best.name = r.optString("tag_name").substring(1);
                    best.notes = cleanNotes(r.optString("body", ""));
                    best.url = as.optString("browser_download_url");
                    best.size = as.optLong("size");
                }
                break;
            }
        }
        return best;
    }

    private static String cleanNotes(String body) {
        String s = body == null ? "" : body.replace("\r", "");
        s = s.replaceAll("(?m)^(Co-Authored-By|Claude-Session|https://claude\\.ai).*$", "").trim();
        return s;
    }

    /** Automatic check (at most every 3 hours) or a manual one from Settings. */
    public static void check(final Activity a, final boolean manual) {
        Store st = Store.get();
        if (!manual) {
            if (!st.bool("autoupdate", true) || running) return;
            long last = Long.parseLong(st.str("updCheck", "0"));
            if (System.currentTimeMillis() - last < 3 * 3600_000L) return;
        }
        st.put("updCheck", String.valueOf(System.currentTimeMillis()));
        if (manual) Ui.toast(a, "Checking for updates...");
        App.async(a, Updater::latest, info -> {
            if (info != null && info.code > currentCode(a)) {
                Store.get().put("updAvail", info.code);
                if (!manual && String.valueOf(info.code).equals(Store.get().str("updSkip", ""))) return;
                offer(a, info);
            } else if (manual) {
                Ui.toast(a, "You have the latest version (v" + currentName(a) + ")");
            }
        }, e -> {
            if (manual) Ui.toast(a, "Could not check for updates. Check your internet connection.");
        });
    }

    static void offer(final Activity a, final Info info) {
        String msg = "Version " + info.name + " is available (you have " + currentName(a) + ")."
                + (info.size > 0 ? "\nSize: " + Ui.size(info.size) : "")
                + (info.notes.isEmpty() ? "" : "\n\nWhat's new:\n" + info.notes)
                + "\n\nYour My List, history and settings stay as they are.";
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Update available")
                .setMessage(msg)
                .setPositiveButton("Update now", (d, w) -> download(a, info))
                .setNegativeButton("Later", null)
                .setNeutralButton("Skip this version", (d, w) -> Store.get().put("updSkip", String.valueOf(info.code)))
                .show();
    }

    private static void download(final Activity a, final Info info) {
        if (running) return;
        running = true;
        LinearLayout box = Ui.vbox(a);
        box.setPadding(Ui.dp(24), Ui.dp(20), Ui.dp(24), Ui.dp(10));
        final TextView label = Ui.text(a, "Downloading update...", 14, Ui.WHITE, Ui.NORMAL);
        box.addView(label);
        final ProgressBar pb = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        Ui.tint(pb);
        pb.setMax(1000);
        box.addView(pb, Ui.lpm(Ui.MATCH, Ui.dp(8), 0, Ui.dp(14), 0, 0));
        final AlertDialog dlg = new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Updating FutureGen Flix").setView(box).setCancelable(false).show();

        App.IO.execute(() -> {
            File out = new File(a.getCacheDir(), "update.apk");
            try {
                HttpURLConnection c = Api.open(info.url);
                long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : info.size;
                try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[65536];
                    long done = 0, lastUi = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                        done += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUi > 150) {
                            lastUi = now;
                            final long d = done;
                            App.MAIN.post(() -> {
                                if (total > 0) pb.setProgress((int) (d * 1000 / total));
                                label.setText("Downloading update...  " + Ui.size(d) + (total > 0 ? " / " + Ui.size(total) : ""));
                            });
                        }
                    }
                } finally {
                    c.disconnect();
                }
                App.MAIN.post(() -> {
                    running = false;
                    try { dlg.dismiss(); } catch (Exception ignored) { }
                    install(a, out);
                });
            } catch (final Exception e) {
                App.MAIN.post(() -> {
                    running = false;
                    try { dlg.dismiss(); } catch (Exception ignored) { }
                    Ui.toast(a, "Update download failed: " + e.getMessage());
                });
            }
        });
    }

    /** Installs over the current app. Android asks once to allow installs from this app. */
    static void install(final Activity a, File apk) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("One-time permission")
                    .setMessage("To update itself, FutureGen Flix needs permission to install apps.\n\n"
                            + "On the next screen, turn on \"Allow from this source\", then come back.")
                    .setPositiveButton("Open settings", (d, w) -> {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                        } catch (Exception e) {
                            Ui.toast(a, "Please allow installing unknown apps for FutureGen Flix in Settings");
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        pendingApk = null;
        try {
            PackageInstaller pi = a.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(a.getPackageName());
            p.setSize(apk.length());
            if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            int id = pi.createSession(p);
            try (PackageInstaller.Session s = pi.openSession(id)) {
                try (OutputStream os = s.openWrite("base.apk", 0, apk.length()); InputStream in = new FileInputStream(apk)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    s.fsync(os);
                }
                Intent cb = new Intent(a, UpdateReceiver.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                PendingIntent pIntent = PendingIntent.getBroadcast(a, id, cb, flags);
                s.commit(pIntent.getIntentSender());
            }
            Ui.toast(a, "Installing update... the app will close and update.");
        } catch (Exception e) {
            Ui.toast(a, "Install failed: " + e.getMessage());
        }
    }

    /** Called from onResume: continues an install that waited for the permission screen. */
    public static void resume(Activity a) {
        if (pendingApk != null && pendingApk.exists() && Build.VERSION.SDK_INT >= 26
                && a.getPackageManager().canRequestPackageInstalls()) {
            install(a, pendingApk);
        }
    }

    private Updater() {}
}
