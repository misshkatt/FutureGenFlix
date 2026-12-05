package com.futuregen.flix;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Small view toolkit: the whole UI is built in code so the app needs no layout files. */
public final class Ui {
    public static final int BG = 0xFF13111C;
    public static final int SURFACE = 0xFF1B1828;
    public static final int CARD = 0xFF242036;
    public static final int CARD2 = 0xFF2E2944;
    public static final int ACCENT = 0xFF8B3DFF;
    public static final int ACCENT2 = 0xFFB06BFF;
    public static final int ACCENT_DARK = 0xFF5B1FD1;
    public static final int GOLD = 0xFFFFC23D;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int SUB = 0xFFBDB6D2;
    public static final int MUTED = 0xFF807A99;
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static final int NORMAL = 0, MEDIUM = 1, BOLD = 2, BLACK = 3;

    private static float density = 3f;

    public interface IntCb { void on(int i); }

    public static void init(Context c) {
        DisplayMetrics m = c.getResources().getDisplayMetrics();
        density = m.density;
    }

    public static int dp(float v) { return Math.round(v * density); }

    public static int screenW(Context c) { return c.getResources().getDisplayMetrics().widthPixels; }

    public static int screenH(Context c) { return c.getResources().getDisplayMetrics().heightPixels; }

    public static int statusBar(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(24);
    }

    public static GradientDrawable round(int color, float rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(rDp));
        return g;
    }

    public static GradientDrawable roundStroke(int color, float rDp, int stroke) {
        GradientDrawable g = round(color, rDp);
        g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    public static GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    public static GradientDrawable vgrad(int top, int bottom) {
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
    }

    public static GradientDrawable grad(GradientDrawable.Orientation o, int... colors) {
        return new GradientDrawable(o, colors);
    }

    /** Ripple bounded by a rounded mask; content may be null for a transparent button. */
    public static Drawable ripple(Drawable content, float rDp) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, round(Color.WHITE, rDp));
    }

    public static Drawable rippleOval() {
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), null, oval(Color.WHITE));
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(font(weight));
        t.setIncludeFontPadding(true);
        return t;
    }

    public static Typeface font(int weight) {
        switch (weight) {
            case MEDIUM: return Typeface.create("sans-serif-medium", Typeface.NORMAL);
            case BOLD: return Typeface.create("sans-serif", Typeface.BOLD);
            case BLACK: return Typeface.create("sans-serif-black", Typeface.NORMAL);
            default: return Typeface.create("sans-serif", Typeface.NORMAL);
        }
    }

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    public static LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    public static FrameLayout.LayoutParams flp(int w, int h, int gravity) { return new FrameLayout.LayoutParams(w, h, gravity); }

    public static ImageView icon(Context c, int type, int color, int boxDp, int padDp) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(new Icon(type, color));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(boxDp), dp(boxDp)));
        return v;
    }

    /** Round icon button with ripple. */
    public static ImageView iconButton(Context c, int type, int color, int boxDp, int padDp, View.OnClickListener l) {
        ImageView v = icon(c, type, color, boxDp, padDp);
        v.setBackground(rippleOval());
        v.setClickable(true);
        v.setOnClickListener(l);
        return v;
    }

    /** Pill button with a leading icon: primary = white (Netflix "Play"), else glass. */
    public static TextView pill(Context c, int iconType, String label, boolean primary, View.OnClickListener l) {
        TextView t = text(c, label, 15, primary ? 0xFF000000 : WHITE, BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(18), dp(11), dp(20), dp(11));
        if (iconType != 0) {
            Icon ic = new Icon(iconType, primary ? 0xFF000000 : WHITE, 22);
            ic.setBounds(0, 0, dp(22), dp(22));
            t.setCompoundDrawables(ic, null, null, null);
            t.setCompoundDrawablePadding(dp(8));
        }
        t.setBackground(ripple(round(primary ? WHITE : 0x38FFFFFF, 6), 6));
        t.setOnClickListener(l);
        return t;
    }

    /** Icon above a small label, the Netflix action style ("My List", "Share"). */
    public static LinearLayout action(Context c, int iconType, String label, View.OnClickListener l) {
        LinearLayout box = vbox(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(8), dp(6), dp(8), dp(6));
        ImageView iv = icon(c, iconType, WHITE, 28, 2);
        box.addView(iv);
        TextView t = text(c, label, 11.5f, SUB, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(4), 0, 0);
        box.addView(t);
        box.setBackground(ripple(null, 10));
        box.setOnClickListener(l);
        return box;
    }

    public static TextView chip(Context c, String s, int bg, int fg) {
        TextView t = text(c, s, 11, fg, BOLD);
        t.setPadding(dp(6), dp(2), dp(6), dp(2));
        t.setBackground(round(bg, 4));
        return t;
    }

    public static View space(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(hDp)));
        return v;
    }

    public static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); }

    public static View loading(Context c) {
        FrameLayout f = new FrameLayout(c);
        ProgressBar pb = new ProgressBar(c);
        pb.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        f.addView(pb, flp(dp(44), dp(44), Gravity.CENTER));
        f.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(260)));
        return f;
    }

    public static String friendlyError(Exception e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        String cls = e == null ? "" : e.getClass().getSimpleName();
        if (cls.contains("UnknownHost") || cls.contains("Connect") || cls.contains("Timeout") || m.contains("timeout")
                || m.contains("Unable to resolve") || m.contains("failed to connect")) {
            return "Can't reach the Circle FTP server.\nMake sure you are on Circle Network (BDIX).\n\nসার্কেল নেটওয়ার্কের সাথে কানেক্টেড আছেন কিনা চেক করুন।";
        }
        return "Something went wrong.\n" + m;
    }

    public static View errorView(Context c, String msg, Runnable retry) {
        LinearLayout box = vbox(c);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(32), dp(60), dp(32), dp(60));
        ImageView iv = icon(c, Icon.SERVER, MUTED, 64, 8);
        box.addView(iv);
        TextView t = text(c, msg, 14.5f, SUB, NORMAL);
        t.setGravity(Gravity.CENTER);
        t.setLineSpacing(0, 1.2f);
        t.setPadding(0, dp(14), 0, dp(20));
        box.addView(t);
        if (retry != null) {
            TextView b = pill(c, 0, "Try again", true, v -> retry.run());
            box.addView(b, lp(WRAP, WRAP));
        }
        return box;
    }

    public static String time(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000, h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, sec) : String.format(Locale.US, "%02d:%02d", m, sec);
    }

    public static String size(long bytes) {
        if (bytes <= 0) return "";
        double gb = bytes / 1073741824.0;
        if (gb >= 1) return String.format(Locale.US, "%.2f GB", gb);
        return String.format(Locale.US, "%.0f MB", bytes / 1048576.0);
    }

    public static void tint(ProgressBar pb) {
        pb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
        pb.setProgressBackgroundTintMode(PorterDuff.Mode.SRC_IN);
    }

    /** Modern option sheet: bottom sheet in portrait, side panel in landscape. */
    public static Dialog sheet(Activity a, String title, List<String> items, int checked, IntCb cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        boolean land = a.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        LinearLayout box = vbox(a);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF41A1A23);
        float r = dp(18);
        bg.setCornerRadii(land ? new float[]{r, r, 0, 0, 0, 0, r, r} : new float[]{r, r, r, r, 0, 0, 0, 0});
        box.setBackground(bg);
        box.setPadding(dp(8), dp(10), dp(8), dp(16));

        if (!land) {
            View handle = new View(a);
            handle.setBackground(round(0x55FFFFFF, 3));
            LinearLayout.LayoutParams hp = lpm(dp(40), dp(5), 0, 0, 0, dp(10));
            hp.gravity = Gravity.CENTER_HORIZONTAL;
            box.addView(handle, hp);
        }
        TextView t = text(a, title, 18, WHITE, BOLD);
        t.setPadding(dp(16), dp(6), dp(16), dp(10));
        box.addView(t);

        ScrollView sv = new ScrollView(a);
        LinearLayout list = vbox(a);
        sv.addView(list);
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            LinearLayout row = hbox(a);
            row.setPadding(dp(14), dp(13), dp(14), dp(13));
            row.setBackground(ripple(null, 10));
            ImageView ck = icon(a, Icon.CHECK, ACCENT, 22, 0);
            ck.setVisibility(i == checked ? View.VISIBLE : View.INVISIBLE);
            row.addView(ck);
            TextView tv = text(a, items.get(i), 15, i == checked ? WHITE : SUB, i == checked ? BOLD : NORMAL);
            tv.setPadding(dp(14), 0, 0, 0);
            row.addView(tv, lp(0, WRAP, 1));
            row.setOnClickListener(v -> {
                d.dismiss();
                cb.on(idx);
            });
            list.addView(row, lp(MATCH, WRAP));
        }
        box.addView(sv, lp(MATCH, WRAP));
        d.setContentView(box);

        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(land ? (Gravity.END | Gravity.CENTER_VERTICAL) : Gravity.BOTTOM);
            w.setDimAmount(0.45f);
            // Keep the player immersive while the sheet is open.
            w.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            w.getDecorView().setSystemUiVisibility(a.getWindow().getDecorView().getSystemUiVisibility());
        }
        d.show();
        if (w != null) {
            int maxH = (int) (screenH(a) * (land ? 0.92f : 0.7f));
            w.setLayout(land ? dp(360) : MATCH, WRAP);
            w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            box.measure(View.MeasureSpec.makeMeasureSpec(land ? dp(360) : screenW(a), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            if (box.getMeasuredHeight() > maxH) w.setLayout(land ? dp(360) : MATCH, maxH);
        }
        return d;
    }

    /** Status/nav bar styling shared by the browsing screens. */
    public static void darkWindow(Activity a, boolean drawUnderStatus) {
        Window w = a.getWindow();
        w.setNavigationBarColor(0xFF0E0E14);
        if (drawUnderStatus) {
            w.setStatusBarColor(Color.TRANSPARENT);
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        } else {
            w.setStatusBarColor(BG);
        }
    }

    /** Standard screen header with back button (used by sub screens). */
    public static LinearLayout header(Activity a, String title) {
        LinearLayout bar = hbox(a);
        bar.setPadding(dp(4), statusBar(a) + dp(4), dp(8), dp(4));
        bar.setBackground(vgrad(0xFF101017, 0xF20A0A0F));
        bar.addView(iconButton(a, Icon.BACK, WHITE, 48, 12, v -> a.finish()));
        TextView t = text(a, title, 19, WHITE, BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(t, lp(0, WRAP, 1));
        return bar;
    }


    /** The app's logo mark (purple tile with a play symbol), from res/drawable-nodpi/logo_mark.png. */
    public static ImageView logo(Context c, int sizeDp) {
        ImageView v = new ImageView(c);
        int id = c.getResources().getIdentifier("logo_mark", "drawable", c.getPackageName());
        if (id != 0) v.setImageResource(id);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return v;
    }

    /** "FutureGen Flix" wordmark with an optional tagline under it. */
    public static LinearLayout wordmark(Context c, float sp, String tagline) {
        LinearLayout col = vbox(c);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("FutureGen Flix");
        sb.setSpan(new android.text.style.ForegroundColorSpan(ACCENT2), 10, 14, 0);
        TextView t = text(c, sb, sp, WHITE, BLACK);
        t.setLetterSpacing(-0.01f);
        col.addView(t);
        if (tagline != null) {
            TextView g = text(c, tagline, sp * 0.45f, MUTED, MEDIUM);
            g.setPadding(0, 0, 0, 0);
            col.addView(g);
        }
        return col;
    }

    /** Purple round play button used on cards and the detail page. */
    public static ImageView playCircle(Context c, int sizeDp, boolean whiteBg) {
        ImageView v = icon(c, Icon.PLAY, whiteBg ? ACCENT : WHITE, sizeDp, Math.max(6, sizeDp / 4));
        v.setBackground(whiteBg ? oval(WHITE) : grad(GradientDrawable.Orientation.TL_BR, ACCENT2, ACCENT_DARK));
        ((GradientDrawable) v.getBackground()).setShape(GradientDrawable.OVAL);
        v.setElevation(dp(6));
        return v;
    }

    public static GradientDrawable accentGrad(float rDp) {
        GradientDrawable g = grad(GradientDrawable.Orientation.LEFT_RIGHT, ACCENT2, ACCENT, ACCENT_DARK);
        g.setCornerRadius(dp(rDp));
        return g;
    }

    /** Big purple pill button ("Watch Now"). */
    public static TextView accentButton(Context c, int iconType, String label, View.OnClickListener l) {
        TextView t = text(c, label, 16, WHITE, BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(14), dp(20), dp(14));
        if (iconType != 0) {
            Icon ic = new Icon(iconType, WHITE, 22);
            ic.setBounds(0, 0, dp(22), dp(22));
            t.setCompoundDrawables(ic, null, null, null);
            t.setCompoundDrawablePadding(dp(10));
        }
        t.setBackground(ripple(accentGrad(30), 30));
        t.setElevation(dp(4));
        t.setOnClickListener(l);
        return t;
    }

    /** Selectable chip ("ALL", "MOVIES"...). */
    public static TextView pillChip(Context c, String label, boolean on) {
        TextView t = text(c, label, 13, on ? WHITE : SUB, on ? BOLD : MEDIUM);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setBackground(ripple(on ? accentGrad(20) : round(0x00000000, 20), 20));
        return t;
    }

    /** Small circular glass button for overlays (back, heart). */
    public static ImageView glassButton(Context c, int iconType, int sizeDp, View.OnClickListener l) {
        ImageView v = iconButton(c, iconType, WHITE, sizeDp, sizeDp / 4, l);
        v.setBackground(ripple(oval(0x66140F22), sizeDp / 2f));
        return v;
    }

    private Ui() {}
}
