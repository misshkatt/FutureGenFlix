package com.futuregen.flix;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Rounded poster cards, "Last watch" cards, rows and grids in the purple design. */
public final class Cards {

    public static View poster(final Activity a, final Post p, int w) {
        LinearLayout box = Ui.vbox(a);
        int h = Math.round(w * 1.45f);
        FrameLayout f = new FrameLayout(a);
        f.setBackground(Ui.round(Ui.CARD, 14));

        TextView ph = Ui.text(a, p.displayName(), 12.5f, Ui.SUB, Ui.MEDIUM);
        ph.setGravity(Gravity.CENTER);
        ph.setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
        ph.setMaxLines(4);
        ph.setEllipsize(TextUtils.TruncateAt.END);
        f.addView(ph, Ui.flp(w, h, Gravity.CENTER));

        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, Ui.flp(w, h, Gravity.TOP));

        String b = p.badge();
        if (!b.isEmpty()) {
            TextView badge = Ui.chip(a, b, b.equals("4K") ? Ui.GOLD : 0xE68B3DFF, b.equals("4K") ? 0xFF000000 : Ui.WHITE);
            badge.setTextSize(9.5f);
            FrameLayout.LayoutParams lp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.TOP | Gravity.START);
            lp.setMargins(Ui.dp(7), Ui.dp(7), 0, 0);
            f.addView(badge, lp);
        }
        if (p.isSeries()) {
            TextView s = Ui.chip(a, "SERIES", 0xCC140F22, Ui.WHITE);
            s.setTextSize(8.5f);
            FrameLayout.LayoutParams lp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.START);
            lp.setMargins(Ui.dp(7), 0, 0, Ui.dp(7));
            f.addView(s, lp);
        }
        f.setClipToOutline(true);
        f.setForeground(Ui.ripple(null, 14));
        f.setOnClickListener(v -> DetailActivity.open(a, p, false));
        box.addView(f, Ui.lp(w, h));

        TextView t = Ui.text(a, p.displayName(), 12.5f, Ui.WHITE, Ui.MEDIUM);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(2), Ui.dp(7), Ui.dp(2), 0);
        box.addView(t, Ui.lp(w, Ui.WRAP));
        String sub = p.year.isEmpty() ? (p.isSeries() ? "Series" : "Movie") : p.year + (p.isSeries() ? " · Series" : "");
        TextView s = Ui.text(a, sub, 11, Ui.MUTED, Ui.NORMAL);
        s.setSingleLine(true);
        s.setPadding(Ui.dp(2), Ui.dp(1), Ui.dp(2), 0);
        box.addView(s, Ui.lp(w, Ui.WRAP));
        box.setLayoutParams(new LinearLayout.LayoutParams(w, Ui.WRAP));
        ImageLoader.get(a).load(p.poster(), iv, w);
        return box;
    }

    /** "Last watch" card: wide image, progress and a purple play button. */
    public static View resume(final Activity a, final JSONObject e) {
        int w = Ui.dp(236), h = Ui.dp(134);
        LinearLayout box = Ui.vbox(a);
        FrameLayout f = new FrameLayout(a);
        f.setBackground(Ui.round(Ui.CARD, 16));
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, Ui.flp(w, h, Gravity.TOP));
        View shade = new View(a);
        shade.setBackground(Ui.vgrad(0x00000000, 0xB3000000));
        f.addView(shade, Ui.flp(w, h, Gravity.TOP));

        ImageView play = Ui.playCircle(a, 38, false);
        FrameLayout.LayoutParams pp = Ui.flp(Ui.dp(38), Ui.dp(38), Gravity.BOTTOM | Gravity.END);
        pp.setMargins(0, 0, Ui.dp(10), Ui.dp(12));
        f.addView(play, pp);

        long dur = Math.max(1, e.optLong("dur"));
        TextView left = Ui.text(a, Ui.time(dur - e.optLong("pos")) + " left", 11, Ui.WHITE, Ui.MEDIUM);
        FrameLayout.LayoutParams lp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.START);
        lp.setMargins(Ui.dp(10), 0, 0, Ui.dp(14));
        f.addView(left, lp);

        ProgressBar pb = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        Ui.tint(pb);
        pb.setMax(1000);
        pb.setProgress((int) (e.optLong("pos") * 1000 / dur));
        f.addView(pb, Ui.flp(Ui.MATCH, Ui.dp(4), Gravity.BOTTOM));
        f.setClipToOutline(true);
        f.setForeground(Ui.ripple(null, 16));
        box.addView(f, Ui.lp(w, h));

        TextView t = Ui.text(a, e.optString("title", ""), 14, Ui.WHITE, Ui.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(2), Ui.dp(8), 0, 0);
        box.addView(t, Ui.lp(w, Ui.WRAP));
        String label = e.optString("label", "");
        if (!label.isEmpty()) {
            TextView l = Ui.text(a, label, 11.5f, Ui.MUTED, Ui.NORMAL);
            l.setSingleLine(true);
            l.setEllipsize(TextUtils.TruncateAt.END);
            l.setPadding(Ui.dp(2), Ui.dp(2), 0, 0);
            box.addView(l, Ui.lp(w, Ui.WRAP));
        }
        f.setOnClickListener(v -> resumeEntry(a, e));
        String img = e.optString("image", "");
        ImageLoader.get(a).load(img.isEmpty() ? null : Api.imageUrl(img), iv, w);
        return box;
    }

    public static void resumeEntry(Activity a, JSONObject e) {
        JSONObject post = e.optJSONObject("post");
        if (post != null && !post.optString("id").isEmpty()) {
            DetailActivity.open(a, Post.from(post), true);
        } else {
            PlayerActivity.playSingle(a, e.optString("url"), e.optString("title"), e.optString("label"));
        }
    }

    public static View header(Activity a, String title, View.OnClickListener seeAll) {
        LinearLayout head = Ui.hbox(a);
        head.setPadding(Ui.dp(18), 0, Ui.dp(10), Ui.dp(10));
        TextView t = Ui.text(a, title, 18, Ui.WHITE, Ui.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(t, Ui.lp(0, Ui.WRAP, 1));
        if (seeAll != null) {
            TextView more = Ui.text(a, "See all", 13, Ui.ACCENT2, Ui.BOLD);
            more.setPadding(Ui.dp(10), Ui.dp(4), Ui.dp(8), Ui.dp(4));
            more.setBackground(Ui.ripple(null, 12));
            more.setOnClickListener(seeAll);
            head.addView(more);
        }
        return head;
    }

    public static View row(Activity a, String title, List<View> cards, View.OnClickListener seeAll) {
        LinearLayout box = Ui.vbox(a);
        box.setPadding(0, Ui.dp(18), 0, Ui.dp(2));
        box.addView(header(a, title, seeAll));
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout line = Ui.hbox(a);
        line.setGravity(Gravity.TOP);
        line.setPadding(Ui.dp(18), 0, Ui.dp(6), 0);
        for (View c : cards) {
            LinearLayout.LayoutParams p = c.getLayoutParams() instanceof LinearLayout.LayoutParams
                    ? (LinearLayout.LayoutParams) c.getLayoutParams() : Ui.lp(Ui.WRAP, Ui.WRAP);
            p.rightMargin = Ui.dp(12);
            line.addView(c, p);
        }
        hs.addView(line);
        box.addView(hs);
        return box;
    }

    public static View postRow(final Activity a, String title, List<Post> posts, View.OnClickListener seeAll) {
        int w = Ui.dp(124);
        List<View> cards = new ArrayList<>();
        for (Post p : posts) cards.add(poster(a, p, w));
        return row(a, title, cards, seeAll);
    }

    /** Grid built from rows of posters; supports appending pages. */
    public static class Grid {
        public final LinearLayout root;
        private final Activity a;
        private final int cols, w;
        private LinearLayout cur;
        private int n;

        public Grid(Activity a) {
            this.a = a;
            int sw = Ui.screenW(a);
            cols = Math.max(3, Math.round(sw / (float) Ui.dp(130)));
            w = (sw - Ui.dp(18) * 2 - Ui.dp(12) * (cols - 1)) / cols;
            root = Ui.vbox(a);
            root.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
        }

        public void add(Post p) { addView(poster(a, p, w)); }

        public void addView(View v) {
            if (cur == null || n % cols == 0) {
                cur = Ui.hbox(a);
                cur.setGravity(Gravity.TOP);
                root.addView(cur, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.dp(16)));
            }
            LinearLayout.LayoutParams lp = Ui.lp(w, Ui.WRAP);
            if (n % cols != cols - 1) lp.rightMargin = Ui.dp(12);
            cur.addView(v, lp);
            n++;
        }

        public int count() { return n; }

        public void clear() {
            root.removeAllViews();
            cur = null;
            n = 0;
        }
    }

    public static GradientDrawable heroShade() {
        return Ui.grad(GradientDrawable.Orientation.TOP_BOTTOM, 0x33000000, 0x00000000, 0x00000000, 0xB3100C1C, 0xF2100C1C);
    }

    private Cards() {}
}
