package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Browses Circle's HTTP index servers folder by folder; videos play in the app player. */
public class FtpActivity extends Activity {
    private String url;
    private LinearLayout list;
    private List<Api.Entry> entries = new ArrayList<>();
    private String filter = "";

    public static void open(Activity a, String url, String title) {
        Intent i = new Intent(a, FtpActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", title);
        a.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        url = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        LinearLayout root = Ui.vbox(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout header = Ui.header(this, title == null ? "FTP Servers" : title);
        header.addView(Ui.iconButton(this, Icon.PLUS, Ui.WHITE, 44, 10, v -> openUrlDialog()));
        root.addView(header);

        LinearLayout field = Ui.hbox(this);
        field.setBackground(Ui.roundStroke(0xFF1F1F29, 10, 0x22FFFFFF));
        field.setPadding(Ui.dp(12), 0, Ui.dp(8), 0);
        field.addView(Ui.icon(this, Icon.SEARCH, Ui.MUTED, 22, 1));
        EditText et = new EditText(this);
        et.setBackground(null);
        et.setSingleLine(true);
        et.setHint("Filter this folder");
        et.setHintTextColor(Ui.MUTED);
        et.setTextColor(Ui.WHITE);
        et.setTextSize(14.5f);
        et.setPadding(Ui.dp(10), Ui.dp(10), 0, Ui.dp(10));
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) {
                filter = s.toString().trim().toLowerCase(Locale.US);
                render();
            }
        });
        field.addView(et, Ui.lp(0, Ui.WRAP, 1));
        root.addView(field, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(14), Ui.dp(4), Ui.dp(14), Ui.dp(6)));

        ScrollView sv = new ScrollView(this);
        list = Ui.vbox(this);
        list.setPadding(0, 0, 0, Ui.dp(30));
        sv.addView(list);
        root.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setContentView(root);
        load();
    }

    private void load() {
        list.removeAllViews();
        list.addView(Ui.loading(this));
        if (url == null) {
            App.async(this, Api::indexRoots, groups -> {
                list.removeAllViews();
                entries = new ArrayList<>();
                for (Api.Group g : groups) {
                    Api.Entry head = new Api.Entry();
                    head.name = g.name;
                    head.url = "";
                    entries.add(head);
                    entries.addAll(g.items);
                }
                if (entries.isEmpty()) showError(new Exception("No index servers listed"));
                else render();
            }, this::showError);
        } else {
            App.async(this, () -> Api.listDir(url), es -> {
                entries = es;
                render();
            }, this::showError);
        }
    }

    private void showError(Exception e) {
        list.removeAllViews();
        list.addView(Ui.errorView(this, Ui.friendlyError(e), this::load));
    }

    private void render() {
        list.removeAllViews();
        final List<Api.Entry> videos = new ArrayList<>();
        for (Api.Entry e : entries) if (!e.folder && !e.url.isEmpty() && Api.isVideo(e.name)) videos.add(e);
        int shown = 0;
        for (final Api.Entry e : entries) {
            if (!filter.isEmpty() && !e.name.toLowerCase(Locale.US).contains(filter)) continue;
            if (e.url.isEmpty()) {
                TextView g = Ui.text(this, e.name, 16, Ui.ACCENT, Ui.BOLD);
                g.setPadding(Ui.dp(18), Ui.dp(18), Ui.dp(18), Ui.dp(6));
                list.addView(g);
                continue;
            }
            boolean video = !e.folder && Api.isVideo(e.name);
            if (!e.folder && !video && !Api.isSubtitle(e.name)) continue;
            LinearLayout r = Ui.hbox(this);
            r.setPadding(Ui.dp(16), Ui.dp(11), Ui.dp(12), Ui.dp(11));
            r.setBackground(Ui.ripple(null, 0));
            ImageView ic = Ui.icon(this, e.folder ? Icon.FOLDER : (video ? Icon.FILE : Icon.SUBS), e.folder ? 0xFFFFC857 : Ui.WHITE, 40, 8);
            ic.setBackground(Ui.round(e.folder ? 0x22FFC857 : 0x33E50914, 10));
            r.addView(ic);
            LinearLayout tx = Ui.vbox(this);
            tx.setPadding(Ui.dp(14), 0, 0, 0);
            TextView n = Ui.text(this, e.folder ? e.name : Api.cleanName(e.name), 14.5f, Ui.WHITE, Ui.MEDIUM);
            n.setMaxLines(2);
            n.setEllipsize(TextUtils.TruncateAt.END);
            tx.addView(n);
            String sub = e.folder ? (e.date.isEmpty() ? "Folder" : e.date) : (e.name + (e.size > 0 ? "  •  " + Ui.size(e.size) : ""));
            TextView s = Ui.text(this, sub, 11.5f, Ui.MUTED, Ui.NORMAL);
            s.setSingleLine(true);
            s.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            tx.addView(s);
            r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
            if (e.folder) r.addView(Ui.icon(this, Icon.CHEV, Ui.MUTED, 20, 2));
            else if (video) r.addView(Ui.iconButton(this, Icon.MORE, Ui.SUB, 40, 10, v -> fileMenu(e, videos)));
            r.setOnClickListener(v -> {
                if (e.folder) open(this, e.url, e.name);
                else if (Api.isVideo(e.name)) play(e, videos);
                else DetailActivity.download(this, e.url, e.name);
            });
            if (video) r.setOnLongClickListener(v -> {
                fileMenu(e, videos);
                return true;
            });
            list.addView(r);
            shown++;
        }
        if (shown == 0) {
            TextView t = Ui.text(this, filter.isEmpty() ? "This folder is empty." : "No match for \"" + filter + "\"", 14, Ui.MUTED, Ui.NORMAL);
            t.setPadding(Ui.dp(18), Ui.dp(20), Ui.dp(18), 0);
            list.addView(t);
        }
    }

    private void play(Api.Entry e, List<Api.Entry> videos) {
        String[] urls = new String[videos.size()], titles = new String[videos.size()];
        int idx = 0;
        for (int i = 0; i < videos.size(); i++) {
            urls[i] = videos.get(i).url;
            titles[i] = Api.cleanName(videos.get(i).name);
            if (videos.get(i) == e) idx = i;
        }
        PlayerActivity.playFolder(this, urls, titles, "", idx);
    }

    private void fileMenu(final Api.Entry e, final List<Api.Entry> videos) {
        List<String> items = new ArrayList<>();
        items.add("Play");
        items.add("Open in VLC / MX Player");
        items.add("Download");
        items.add("Share link");
        Ui.sheet(this, Api.cleanName(e.name), items, -1, i -> {
            if (i == 0) play(e, videos);
            else if (i == 1) PlayerActivity.openExternal(this, e.url, e.name);
            else if (i == 2) DetailActivity.download(this, e.url, e.name);
            else {
                Intent s = new Intent(Intent.ACTION_SEND);
                s.setType("text/plain");
                s.putExtra(Intent.EXTRA_TEXT, Api.fixUrl(e.url));
                startActivity(Intent.createChooser(s, "Share link"));
            }
        });
    }

    private void openUrlDialog() {
        final EditText et = new EditText(this);
        et.setHint("http://ftp15.circleftp.net/FILE/");
        et.setSingleLine(true);
        if (url != null) et.setText(url);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Open folder or video link")
                .setView(et)
                .setPositiveButton("Open", (d, w) -> {
                    String u = et.getText().toString().trim();
                    if (u.isEmpty()) return;
                    if (!u.startsWith("http")) u = "http://" + u;
                    if (Api.isVideo(u)) PlayerActivity.playSingle(this, u, Api.cleanName(u.substring(u.lastIndexOf('/') + 1)), "");
                    else open(this, u, u);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

}
