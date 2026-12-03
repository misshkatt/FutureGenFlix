package com.futuregen.flix;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** Title page: backdrop, Play/Resume, My List, download, share, seasons and episodes. */
public class DetailActivity extends Activity {
    private Post post;
    private boolean autoplay;
    private LinearLayout col, playBox, episodesBox, listAction;
    private TextView playBtn, progressText;
    private ProgressBar progressBar;
    private int season;

    public static void open(Activity a, Post p, boolean autoplay) {
        Intent i = new Intent(a, DetailActivity.class);
        i.putExtra("post", p.json.toString());
        i.putExtra("autoplay", autoplay);
        a.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        try {
            post = Post.from(new JSONObject(getIntent().getStringExtra("post")));
        } catch (Exception e) {
            finish();
            return;
        }
        autoplay = getIntent().getBooleanExtra("autoplay", false);
        build();
        if (post.hasContent()) ready(); else load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (post != null && post.hasContent() && playBtn != null) {
            updatePlayLabel();
            if (post.isSeries()) renderEpisodes();
        }
    }

    private void load() {
        playBtn.setText("Loading...");
        App.async(this, () -> Api.post(post.id), p -> {
            if (p.id.isEmpty()) p.id = post.id;
            if (p.name.isEmpty()) p.name = post.name;
            if (p.image.isEmpty()) p.image = post.image;
            if (p.imageSm.isEmpty()) p.imageSm = post.imageSm;
            post = p;
            ready();
        }, e -> {
            playBox.removeAllViews();
            playBox.addView(Ui.errorView(this, Ui.friendlyError(e), () -> {
                playBox.removeAllViews();
                buildPlayBox();
                load();
            }));
        });
    }

    private void ready() {
        updatePlayLabel();
        if (post.isSeries()) renderSeasons();
        TextView desc = (TextView) col.findViewWithTag("desc");
        if (desc != null) desc.setText(post.meta.isEmpty() ? "No description available." : post.meta);
        if (autoplay) {
            autoplay = false;
            play();
        }
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        col = Ui.vbox(this);
        col.setPadding(0, 0, 0, Ui.dp(40));
        sv.addView(col);
        root.addView(sv);

        // ---- header
        int hh = Ui.dp(330) + Ui.statusBar(this);
        FrameLayout head = new FrameLayout(this);
        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        head.addView(bg, Ui.flp(Ui.MATCH, hh, Gravity.TOP));
        View shade = new View(this);
        shade.setBackground(Cards.heroShade());
        head.addView(shade, Ui.flp(Ui.MATCH, hh, Gravity.TOP));
        ImageLoader.get(this).load(post.backdrop(), bg, Ui.screenW(this));

        LinearLayout info = Ui.hbox(this);
        info.setGravity(Gravity.BOTTOM);
        info.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
        FrameLayout pf = new FrameLayout(this);
        pf.setBackground(Ui.round(Ui.CARD, 8));
        pf.setElevation(Ui.dp(10));
        ImageView poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pf.addView(poster, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        pf.setClipToOutline(true);
        info.addView(pf, Ui.lp(Ui.dp(104), Ui.dp(154)));
        ImageLoader.get(this).load(post.poster(), poster, Ui.dp(104));

        LinearLayout tcol = Ui.vbox(this);
        tcol.setPadding(Ui.dp(14), 0, 0, Ui.dp(4));
        TextView title = Ui.text(this, post.displayName(), 23, Ui.WHITE, Ui.BLACK);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setShadowLayer(10, 0, 2, 0xCC000000);
        tcol.addView(title);
        TextView meta = Ui.text(this, post.metaLine(), 12.5f, Ui.SUB, Ui.MEDIUM);
        meta.setPadding(0, Ui.dp(6), 0, Ui.dp(6));
        tcol.addView(meta);
        LinearLayout chips = Ui.hbox(this);
        if (!post.badge().isEmpty()) chips.addView(Ui.chip(this, post.badge(), Ui.RED, Ui.WHITE), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.dp(6), 0));
        if (!post.quality.isEmpty()) chips.addView(Ui.chip(this, post.quality, 0x33FFFFFF, Ui.WHITE));
        tcol.addView(chips);
        info.addView(tcol, Ui.lp(0, Ui.WRAP, 1));
        FrameLayout.LayoutParams ip = Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM);
        head.addView(info, ip);
        col.addView(head, Ui.lp(Ui.MATCH, hh));

        // ---- play + actions
        playBox = Ui.vbox(this);
        playBox.setPadding(Ui.dp(16), Ui.dp(18), Ui.dp(16), 0);
        col.addView(playBox);
        buildPlayBox();

        LinearLayout actions = Ui.hbox(this);
        actions.setPadding(Ui.dp(8), Ui.dp(14), Ui.dp(8), Ui.dp(4));
        listAction = Ui.action(this, Store.get().inList(post.id) ? Icon.CHECK : Icon.PLUS, "My List", v -> {
            boolean on = Store.get().toggleList(post);
            ((ImageView) listAction.getChildAt(0)).setImageDrawable(new Icon(on ? Icon.CHECK : Icon.PLUS, Ui.WHITE));
            Ui.toast(this, on ? "Added to My List" : "Removed from My List");
        });
        actions.addView(listAction, Ui.lp(0, Ui.WRAP, 1));
        actions.addView(Ui.action(this, Icon.DOWNLOAD, "Download", v -> downloadCurrent()), Ui.lp(0, Ui.WRAP, 1));
        actions.addView(Ui.action(this, Icon.EXTERNAL, "VLC / MX", v -> externalCurrent()), Ui.lp(0, Ui.WRAP, 1));
        actions.addView(Ui.action(this, Icon.SHARE, "Share", v -> share()), Ui.lp(0, Ui.WRAP, 1));
        col.addView(actions);

        final TextView desc = Ui.text(this, post.meta.isEmpty() ? "" : post.meta, 14, 0xFFD5D5DD, Ui.NORMAL);
        desc.setTag("desc");
        desc.setLineSpacing(0, 1.25f);
        desc.setMaxLines(4);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(4));
        desc.setOnClickListener(v -> desc.setMaxLines(desc.getMaxLines() == 4 ? 200 : 4));
        col.addView(desc);
        if (!post.tags.isEmpty()) {
            TextView tg = Ui.text(this, "Tags: " + post.tags, 12, Ui.MUTED, Ui.NORMAL);
            tg.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), 0);
            tg.setMaxLines(2);
            tg.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(tg);
        }

        episodesBox = Ui.vbox(this);
        col.addView(episodesBox);

        TextView credit = Ui.text(this, "FutureGen Flix  •  Md Mishkatullah  •  FutureGen Academy", 11, 0xFF55555F, Ui.MEDIUM);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, Ui.dp(28), 0, 0);
        col.addView(credit);

        ImageView back = Ui.iconButton(this, Icon.BACK, Ui.WHITE, 42, 10, v -> finish());
        back.setBackground(Ui.ripple(Ui.oval(0x99000000), 21));
        FrameLayout.LayoutParams bp = Ui.flp(Ui.dp(42), Ui.dp(42), Gravity.TOP | Gravity.START);
        bp.setMargins(Ui.dp(12), Ui.statusBar(this) + Ui.dp(8), 0, 0);
        root.addView(back, bp);
        setContentView(root);
    }

    private void buildPlayBox() {
        playBtn = Ui.pill(this, Icon.PLAY, "Play", true, v -> play());
        playBtn.setTextSize(16);
        playBox.addView(playBtn, Ui.lp(Ui.MATCH, Ui.dp(50)));
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        Ui.tint(progressBar);
        progressBar.setMax(1000);
        progressBar.setVisibility(View.GONE);
        playBox.addView(progressBar, Ui.lpm(Ui.MATCH, Ui.dp(4), 0, Ui.dp(10), 0, 0));
        progressText = Ui.text(this, "", 12, Ui.MUTED, Ui.NORMAL);
        progressText.setVisibility(View.GONE);
        playBox.addView(progressText, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.dp(4), 0, 0));
    }

    private int resumeIndex(JSONArray pl) {
        JSONObject last = Store.get().lastForPost(post.id);
        if (last == null) return 0;
        String key = last.optString("key");
        for (int i = 0; i < pl.length(); i++) {
            if (key.equals(pl.optJSONObject(i).optString("key"))) {
                if (Store.finished(last)) return Math.min(i + 1, pl.length() - 1);
                return i;
            }
        }
        return 0;
    }

    private void updatePlayLabel() {
        JSONArray pl = post.playlist();
        if (pl.length() == 0) {
            playBtn.setText("Not available");
            return;
        }
        int idx = resumeIndex(pl);
        JSONObject it = pl.optJSONObject(idx);
        JSONObject e = Store.get().entry(it.optString("key"));
        boolean resume = e != null && !Store.finished(e) && e.optLong("pos") > 15000;
        String label = resume ? "Resume" : "Play";
        if (post.isSeries()) label += "  S" + (it.optInt("season") + 1) + ":E" + (it.optInt("episode") + 1);
        playBtn.setText(label);
        if (resume) {
            long dur = Math.max(1, e.optLong("dur"));
            progressBar.setProgress((int) (e.optLong("pos") * 1000 / dur));
            progressBar.setVisibility(View.VISIBLE);
            progressText.setText(Ui.time(dur - e.optLong("pos")) + " left");
            progressText.setVisibility(View.VISIBLE);
        } else {
            progressBar.setVisibility(View.GONE);
            progressText.setVisibility(View.GONE);
        }
    }

    private void play() {
        if (!post.hasContent()) {
            autoplay = true;
            return;
        }
        JSONArray pl = post.playlist();
        if (pl.length() == 0) {
            Ui.toast(this, "No playable file found for this title");
            return;
        }
        PlayerActivity.start(this, post, pl, resumeIndex(pl));
    }

    private String currentUrl() {
        JSONArray pl = post.playlist();
        if (pl.length() == 0) return null;
        return pl.optJSONObject(resumeIndex(pl)).optString("url");
    }

    private void downloadCurrent() {
        if (!post.hasContent()) { Ui.toast(this, "Please wait, loading..."); return; }
        if (post.isSeries()) {
            Ui.toast(this, "Tap the download icon next to an episode");
            return;
        }
        String u = currentUrl();
        if (u != null) download(this, u, post.displayName());
    }

    private void externalCurrent() {
        String u = post.hasContent() ? currentUrl() : null;
        if (u == null) { Ui.toast(this, "Please wait, loading..."); return; }
        PlayerActivity.openExternal(this, u, post.displayName());
    }

    private void share() {
        String u = post.hasContent() ? currentUrl() : null;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, post.displayName() + (u != null ? "\n" + Api.fixUrl(u) : "") + "\n\nShared from FutureGen Flix");
        startActivity(Intent.createChooser(i, "Share"));
    }

    public static void download(Activity a, String url, String title) {
        if (Build.VERSION.SDK_INT < 29 && a.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 7);
            Ui.toast(a, "Allow storage permission, then tap download again");
            return;
        }
        try {
            String fixed = Api.fixUrl(url);
            String fn = Uri.decode(fixed.substring(fixed.lastIndexOf('/') + 1));
            fn = fn.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (fn.isEmpty()) fn = title + ".mkv";
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(fixed));
            r.setTitle(fn);
            r.setDescription("FutureGen Flix");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "FutureGenFlix/" + fn);
            DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(r);
            Ui.toast(a, "Download started: " + fn);
        } catch (Exception e) {
            Ui.toast(a, "Download failed: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ seasons & episodes

    private void renderSeasons() {
        episodesBox.removeAllViews();
        List<List<Post.Episode>> seasons = post.seasons();
        if (seasons.isEmpty()) return;
        JSONObject last = Store.get().lastForPost(post.id);
        if (last != null) season = Math.min(last.optInt("season"), seasons.size() - 1);

        TextView h = Ui.text(this, "Episodes", 19, Ui.WHITE, Ui.BOLD);
        h.setPadding(Ui.dp(16), Ui.dp(22), Ui.dp(16), Ui.dp(10));
        episodesBox.addView(h);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.hbox(this);
        chips.setTag("chips");
        chips.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(6));
        hs.addView(chips);
        episodesBox.addView(hs);
        LinearLayout list = Ui.vbox(this);
        list.setTag("eps");
        episodesBox.addView(list);
        renderEpisodes();
    }

    private void renderEpisodes() {
        LinearLayout chips = (LinearLayout) episodesBox.findViewWithTag("chips");
        LinearLayout list = (LinearLayout) episodesBox.findViewWithTag("eps");
        if (chips == null || list == null) return;
        final List<List<Post.Episode>> seasons = post.seasons();
        if (season >= seasons.size()) season = 0;
        chips.removeAllViews();
        for (int i = 0; i < seasons.size(); i++) {
            final int si = i;
            String name = seasons.get(i).get(0).seasonName;
            TextView c = Ui.text(this, name, 13.5f, i == season ? 0xFF000000 : Ui.WHITE, Ui.BOLD);
            c.setPadding(Ui.dp(14), Ui.dp(8), Ui.dp(14), Ui.dp(8));
            c.setBackground(Ui.ripple(i == season ? Ui.round(Ui.WHITE, 18) : Ui.roundStroke(0x00000000, 18, 0x55FFFFFF), 18));
            c.setOnClickListener(v -> {
                season = si;
                renderEpisodes();
            });
            chips.addView(c, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.dp(8), 0));
        }
        list.removeAllViews();
        final JSONArray pl = post.playlist();
        int flatStart = 0;
        for (int i = 0; i < season; i++) flatStart += seasons.get(i).size();
        List<Post.Episode> eps = seasons.get(season);
        for (int i = 0; i < eps.size(); i++) {
            final Post.Episode ep = eps.get(i);
            final int flat = flatStart + i;
            list.addView(episodeRow(ep, pl, flat));
        }
    }

    private View episodeRow(final Post.Episode ep, final JSONArray pl, final int flat) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(6), Ui.dp(10));
        r.setBackground(Ui.ripple(null, 0));

        FrameLayout num = new FrameLayout(this);
        num.setBackground(Ui.round(Ui.CARD2, 8));
        TextView n = Ui.text(this, String.valueOf(ep.index + 1), 17, Ui.WHITE, Ui.BLACK);
        n.setGravity(Gravity.CENTER);
        num.addView(n, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        ImageView pi = Ui.icon(this, Icon.PLAY, Ui.WHITE, 18, 2);
        pi.setBackground(Ui.oval(Ui.RED));
        FrameLayout.LayoutParams pp = Ui.flp(Ui.dp(18), Ui.dp(18), Gravity.BOTTOM | Gravity.END);
        pp.setMargins(0, 0, Ui.dp(4), Ui.dp(4));
        num.addView(pi, pp);
        r.addView(num, Ui.lp(Ui.dp(64), Ui.dp(48)));

        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(14), 0, Ui.dp(8), 0);
        TextView t = Ui.text(this, ep.title, 14.5f, Ui.WHITE, Ui.MEDIUM);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(t);
        JSONObject e = Store.get().entry(Store.key(post.id, ep.season, ep.index));
        String sub = "S" + (ep.season + 1) + " · E" + (ep.index + 1);
        if (e != null) sub += Store.finished(e) ? "  •  Watched" : "  •  " + Ui.time(e.optLong("dur") - e.optLong("pos")) + " left";
        TextView s = Ui.text(this, sub, 12, e != null && Store.finished(e) ? 0xFF46D369 : Ui.MUTED, Ui.NORMAL);
        s.setPadding(0, Ui.dp(3), 0, 0);
        tx.addView(s);
        if (e != null && !Store.finished(e)) {
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            Ui.tint(pb);
            pb.setMax(1000);
            pb.setProgress((int) (e.optLong("pos") * 1000 / Math.max(1, e.optLong("dur"))));
            tx.addView(pb, Ui.lpm(Ui.MATCH, Ui.dp(3), 0, Ui.dp(6), 0, 0));
        }
        r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        r.addView(Ui.iconButton(this, Icon.DOWNLOAD, Ui.SUB, 44, 11,
                v -> download(this, ep.url, post.displayName() + " S" + (ep.season + 1) + "E" + (ep.index + 1))));
        r.setOnClickListener(v -> PlayerActivity.start(this, post, pl, flat));
        r.setOnLongClickListener(v -> {
            PlayerActivity.openExternal(this, ep.url, ep.title);
            return true;
        });
        return r;
    }
}
