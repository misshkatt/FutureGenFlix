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

/** Title page in the purple design: big artwork with a play button, info panel, episodes, Watch button. */
public class DetailActivity extends Activity {
    private Post post;
    private boolean autoplay;
    private LinearLayout panel, episodesBox, errorBox;
    private TextView watchBtn, desc, progressText;
    private ProgressBar progressBar;
    private ImageView heart;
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
        getWindow().setNavigationBarColor(Ui.BG);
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
        if (post != null && post.hasContent() && watchBtn != null) {
            updateWatchLabel();
            if (post.isSeries()) renderEpisodes();
        }
    }

    private void load() {
        watchBtn.setText("Loading...");
        errorBox.removeAllViews();
        App.async(this, () -> Api.post(post.id), p -> {
            if (p.id.isEmpty()) p.id = post.id;
            if (p.name.isEmpty()) p.name = post.name;
            if (p.image.isEmpty()) p.image = post.image;
            if (p.imageSm.isEmpty()) p.imageSm = post.imageSm;
            post = p;
            ready();
        }, e -> {
            watchBtn.setText("Retry");
            errorBox.removeAllViews();
            errorBox.addView(Ui.errorView(this, Ui.friendlyError(e), this::load));
        });
    }

    private void ready() {
        errorBox.removeAllViews();
        updateWatchLabel();
        desc.setText(post.meta.isEmpty() ? "No description available." : post.meta);
        if (post.isSeries()) renderSeasons();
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
        LinearLayout col = Ui.vbox(this);
        sv.addView(col);
        root.addView(sv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));

        // ---- artwork with the big play button
        int hh = Math.round(Ui.screenH(this) * 0.52f);
        FrameLayout art = new FrameLayout(this);
        ImageView bg = new ImageView(this);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.addView(bg, Ui.flp(Ui.MATCH, hh, Gravity.TOP));
        View shade = new View(this);
        shade.setBackground(Ui.vgrad(0x55000000, 0x00000000));
        art.addView(shade, Ui.flp(Ui.MATCH, Ui.dp(120), Gravity.TOP));
        ImageView bigPlay = Ui.playCircle(this, 74, true);
        bigPlay.setOnClickListener(v -> play());
        art.addView(bigPlay, Ui.flp(Ui.dp(74), Ui.dp(74), Gravity.CENTER));
        ImageLoader.get(this).load(post.backdrop(), bg, Ui.screenW(this));
        col.addView(art, Ui.lp(Ui.MATCH, hh));

        // ---- info panel that overlaps the artwork
        panel = Ui.vbox(this);
        android.graphics.drawable.GradientDrawable pb = new android.graphics.drawable.GradientDrawable();
        pb.setColor(Ui.BG);
        float r = Ui.dp(28);
        pb.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        panel.setBackground(pb);
        panel.setPadding(Ui.dp(20), Ui.dp(22), Ui.dp(20), Ui.dp(120));
        LinearLayout.LayoutParams plp = Ui.lp(Ui.MATCH, Ui.WRAP);
        plp.topMargin = -Ui.dp(30);
        col.addView(panel, plp);

        LinearLayout top = Ui.hbox(this);
        top.setGravity(Gravity.TOP);
        FrameLayout pf = new FrameLayout(this);
        pf.setBackground(Ui.round(Ui.CARD, 14));
        pf.setElevation(Ui.dp(8));
        ImageView poster = new ImageView(this);
        poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pf.addView(poster, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        pf.setClipToOutline(true);
        top.addView(pf, Ui.lp(Ui.dp(96), Ui.dp(138)));
        ImageLoader.get(this).load(post.poster(), poster, Ui.dp(96));

        LinearLayout tcol = Ui.vbox(this);
        tcol.setPadding(Ui.dp(14), Ui.dp(2), 0, 0);
        LinearLayout tags = Ui.hbox(this);
        TextView tag = Ui.chip(this, post.isSeries() ? "Series" : (post.badge().isEmpty() ? "Movie" : post.badge()), 0, Ui.WHITE);
        tag.setBackground(Ui.accentGrad(6));
        tags.addView(tag);
        if (!post.quality.isEmpty()) {
            TextView q = Ui.chip(this, post.quality, Ui.CARD2, Ui.SUB);
            tags.addView(q, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.dp(6), 0, 0, 0));
        }
        tcol.addView(tags);
        TextView title = Ui.text(this, post.displayName(), 21, Ui.WHITE, Ui.BLACK);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(0, Ui.dp(8), 0, Ui.dp(4));
        tcol.addView(title);
        StringBuilder m = new StringBuilder();
        for (String s : new String[]{post.watchTime, post.year, post.isSeries() ? "TV Series" : "Movie"}) {
            if (s == null || s.isEmpty()) continue;
            if (m.length() > 0) m.append("  •  ");
            m.append(s);
        }
        tcol.addView(Ui.text(this, m.toString(), 12.5f, Ui.SUB, Ui.NORMAL));
        LinearLayout acts = Ui.hbox(this);
        acts.setPadding(0, Ui.dp(10), 0, 0);
        acts.addView(circleAction(Icon.DOWNLOAD, v -> downloadCurrent()));
        acts.addView(circleAction(Icon.EXTERNAL, v -> externalCurrent()));
        acts.addView(circleAction(Icon.SHARE, v -> share()));
        tcol.addView(acts);
        top.addView(tcol, Ui.lp(0, Ui.WRAP, 1));
        panel.addView(top);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        Ui.tint(progressBar);
        progressBar.setMax(1000);
        progressBar.setVisibility(View.GONE);
        panel.addView(progressBar, Ui.lpm(Ui.MATCH, Ui.dp(4), 0, Ui.dp(16), 0, 0));
        progressText = Ui.text(this, "", 12, Ui.MUTED, Ui.NORMAL);
        progressText.setVisibility(View.GONE);
        panel.addView(progressText, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.dp(4), 0, 0));

        desc = Ui.text(this, post.meta, 14, 0xFFD8D2E8, Ui.NORMAL);
        desc.setLineSpacing(0, 1.3f);
        desc.setMaxLines(4);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        desc.setPadding(0, Ui.dp(16), 0, Ui.dp(4));
        desc.setOnClickListener(v -> desc.setMaxLines(desc.getMaxLines() == 4 ? 300 : 4));
        panel.addView(desc);

        if (!post.tags.isEmpty()) {
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout gl = Ui.hbox(this);
            gl.setPadding(0, Ui.dp(12), 0, 0);
            int n = 0;
            for (String g : post.tags.split("[,|/]")) {
                g = g.trim();
                if (g.isEmpty() || n++ >= 8) continue;
                TextView c = Ui.text(this, g, 12.5f, Ui.SUB, Ui.MEDIUM);
                c.setPadding(Ui.dp(14), Ui.dp(7), Ui.dp(14), Ui.dp(7));
                c.setBackground(Ui.roundStroke(Ui.CARD, 18, 0x22FFFFFF));
                gl.addView(c, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.dp(8), 0));
            }
            hs.addView(gl);
            panel.addView(hs);
        }

        errorBox = Ui.vbox(this);
        panel.addView(errorBox);
        episodesBox = Ui.vbox(this);
        panel.addView(episodesBox);

        TextView credit = Ui.text(this, "FutureGen Flix  •  Md Mishkatullah  •  FutureGen Academy", 11, 0xFF5E5875, Ui.MEDIUM);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, Ui.dp(28), 0, 0);
        panel.addView(credit, Ui.lp(Ui.MATCH, Ui.WRAP));

        // ---- floating buttons
        ImageView back = Ui.glassButton(this, Icon.BACK, 42, v -> finish());
        FrameLayout.LayoutParams bp = Ui.flp(Ui.dp(42), Ui.dp(42), Gravity.TOP | Gravity.START);
        bp.setMargins(Ui.dp(16), Ui.statusBar(this) + Ui.dp(8), 0, 0);
        root.addView(back, bp);
        heart = Ui.glassButton(this, Icon.HEART, 42, v -> {
            boolean on = Store.get().toggleList(post);
            setHeart(on);
            Ui.toast(this, on ? "Added to My List" : "Removed from My List");
        });
        setHeart(Store.get().inList(post.id));
        FrameLayout.LayoutParams hp = Ui.flp(Ui.dp(42), Ui.dp(42), Gravity.TOP | Gravity.END);
        hp.setMargins(0, Ui.statusBar(this) + Ui.dp(8), Ui.dp(16), 0);
        root.addView(heart, hp);

        // ---- fixed bottom button
        LinearLayout bottom = Ui.vbox(this);
        bottom.setPadding(Ui.dp(20), Ui.dp(26), Ui.dp(20), Ui.dp(18));
        bottom.setBackground(Ui.vgrad(0x0013111C, 0xFF13111C));
        watchBtn = Ui.accentButton(this, Icon.PLAY, "Watch Now", v -> {
            if (!post.hasContent() && errorBox.getChildCount() > 0) load(); else play();
        });
        bottom.addView(watchBtn, Ui.lp(Ui.MATCH, Ui.dp(56)));
        root.addView(bottom, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        setContentView(root);
    }

    private ImageView circleAction(int icon, View.OnClickListener l) {
        ImageView v = Ui.iconButton(this, icon, Ui.WHITE, 40, 10, l);
        v.setBackground(Ui.ripple(Ui.oval(Ui.CARD2), 20));
        v.setLayoutParams(Ui.lpm(Ui.dp(40), Ui.dp(40), 0, 0, Ui.dp(10), 0));
        return v;
    }

    private void setHeart(boolean on) {
        heart.setImageDrawable(new Icon(on ? Icon.HEART_ON : Icon.HEART, on ? 0xFFFF4D6D : Ui.WHITE));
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

    private void updateWatchLabel() {
        JSONArray pl = post.playlist();
        if (pl.length() == 0) {
            watchBtn.setText("Not available");
            return;
        }
        int idx = resumeIndex(pl);
        JSONObject it = pl.optJSONObject(idx);
        JSONObject e = Store.get().entry(it.optString("key"));
        boolean resume = e != null && !Store.finished(e) && e.optLong("pos") > 15000;
        String label = resume ? "Resume" : "Watch Now";
        if (post.isSeries()) label += "  •  S" + (it.optInt("season") + 1) + " E" + (it.optInt("episode") + 1);
        watchBtn.setText(label);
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
            Ui.toast(a, "Download started — see the Downloads tab");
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
        h.setPadding(0, Ui.dp(24), 0, Ui.dp(12));
        episodesBox.addView(h);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = Ui.hbox(this);
        chips.setTag("chips");
        chips.setPadding(0, 0, 0, Ui.dp(8));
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
            TextView c = Ui.pillChip(this, seasons.get(i).get(0).seasonName, i == season);
            if (i != season) c.setBackground(Ui.ripple(Ui.round(Ui.CARD, 20), 20));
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
        for (int i = 0; i < eps.size(); i++) list.addView(episodeRow(eps.get(i), pl, flatStart + i));
    }

    private View episodeRow(final Post.Episode ep, final JSONArray pl, final int flat) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(Ui.dp(10), Ui.dp(10), Ui.dp(4), Ui.dp(10));
        r.setBackground(Ui.ripple(Ui.round(Ui.SURFACE, 16), 16));

        FrameLayout th = new FrameLayout(this);
        th.setBackground(Ui.round(Ui.CARD2, 12));
        th.setClipToOutline(true);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setAlpha(0.55f);
        th.addView(img, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        ImageLoader.get(this).load(post.backdrop(), img, Ui.dp(110));
        ImageView pc = Ui.playCircle(this, 30, false);
        th.addView(pc, Ui.flp(Ui.dp(30), Ui.dp(30), Gravity.CENTER));
        JSONObject e = Store.get().entry(Store.key(post.id, ep.season, ep.index));
        if (e != null && !Store.finished(e)) {
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            Ui.tint(pb);
            pb.setMax(1000);
            pb.setProgress((int) (e.optLong("pos") * 1000 / Math.max(1, e.optLong("dur"))));
            th.addView(pb, Ui.flp(Ui.MATCH, Ui.dp(3), Gravity.BOTTOM));
        }
        r.addView(th, Ui.lp(Ui.dp(104), Ui.dp(62)));

        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(4), 0);
        TextView t = Ui.text(this, (ep.index + 1) + ". " + ep.title, 14, Ui.WHITE, Ui.BOLD);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        tx.addView(t);
        String sub = "S" + (ep.season + 1) + " · E" + (ep.index + 1);
        if (e != null) sub += Store.finished(e) ? "  •  Watched" : "  •  " + Ui.time(e.optLong("dur") - e.optLong("pos")) + " left";
        TextView s = Ui.text(this, sub, 12, e != null && Store.finished(e) ? 0xFF46D369 : Ui.MUTED, Ui.NORMAL);
        s.setPadding(0, Ui.dp(3), 0, 0);
        tx.addView(s);
        r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        r.addView(Ui.iconButton(this, Icon.DOWNLOAD, Ui.SUB, 42, 11,
                v -> download(this, ep.url, post.displayName() + " S" + (ep.season + 1) + "E" + (ep.index + 1))));
        r.setOnClickListener(v -> PlayerActivity.start(this, post, pl, flat));
        r.setOnLongClickListener(v -> {
            PlayerActivity.openExternal(this, ep.url, ep.title);
            return true;
        });
        r.setLayoutParams(Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.dp(10)));
        return r;
    }
}
