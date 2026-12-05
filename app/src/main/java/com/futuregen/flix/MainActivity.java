package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Home", "Search", "My List", "Downloads", "Profile"};
    private static final int[] TAB_ICONS = {Icon.HOME, Icon.SEARCH, Icon.BOOKMARK, Icon.DOWNLOAD, Icon.USER};

    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout content;
    private final View[] pages = new View[5];
    private final LinearLayout[] navItems = new LinearLayout[5];
    private int tab = -1;
    private View bellDot;
    private TextView avatar;

    // home
    private Api.Home homeData;
    private LinearLayout homeBody, chipRow, homeCw;
    private ScrollView homeScroll;
    private String chip = "ALL";
    private int homeGen;
    private List<Post> heroItems = new ArrayList<>();
    private int heroIndex;
    private Runnable heroTick;
    private ImageView heroImg, heroHeart;
    private TextView heroTitle, heroMeta, heroTag;
    private LinearLayout heroDots;
    private Cards.Grid catGrid;
    private int catPage, catId;
    private boolean catLoading, catMore;
    private TextView catStatus;

    // search
    private EditText searchBox;
    private Cards.Grid searchGrid;
    private TextView searchStatus;
    private String searchTerm = "";
    private int searchPage = 1, searchGen;
    private boolean searchLoading, searchMore;

    // downloads
    private Runnable dlTick;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, false);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.SURFACE);

        LinearLayout root = Ui.vbox(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(buildHeader());
        content = new FrameLayout(this);
        root.addView(content, Ui.lp(Ui.MATCH, 0, 1));
        root.addView(buildNav(), Ui.lp(Ui.MATCH, Ui.dp(66)));
        setContentView(root);
        select(0);
        h.postDelayed(() -> Updater.check(this, false), 2500);
    }

    // ------------------------------------------------------------------ header & nav

    private View buildHeader() {
        LinearLayout bar = Ui.hbox(this);
        bar.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(12), Ui.dp(8));
        bar.addView(Ui.logo(this, 38));
        LinearLayout wm = Ui.wordmark(this, 19, "Stream Circle FTP to the max");
        wm.setPadding(Ui.dp(10), 0, 0, 0);
        bar.addView(wm, Ui.lp(0, Ui.WRAP, 1));
        bar.addView(Ui.iconButton(this, Icon.SEARCH, Ui.WHITE, 42, 10, v -> select(1)));

        FrameLayout bell = new FrameLayout(this);
        bell.addView(Ui.iconButton(this, Icon.BELL, Ui.WHITE, 42, 10, v -> {
            Store.get().put("updAvail", 0);
            refreshBell();
            Updater.check(this, true);
        }));
        bellDot = new View(this);
        bellDot.setBackground(Ui.oval(0xFFFF4D6D));
        FrameLayout.LayoutParams dp = Ui.flp(Ui.dp(9), Ui.dp(9), Gravity.TOP | Gravity.END);
        dp.setMargins(0, Ui.dp(9), Ui.dp(10), 0);
        bell.addView(bellDot, dp);
        bar.addView(bell);

        avatar = Ui.text(this, "", 15, Ui.WHITE, Ui.BOLD);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable av = Ui.grad(GradientDrawable.Orientation.TL_BR, Ui.ACCENT2, Ui.ACCENT_DARK);
        av.setShape(GradientDrawable.OVAL);
        av.setStroke(Ui.dp(2), 0x55FFFFFF);
        avatar.setBackground(av);
        avatar.setOnClickListener(v -> select(4));
        bar.addView(avatar, Ui.lpm(Ui.dp(36), Ui.dp(36), Ui.dp(6), 0, 0, 0));
        refreshAvatar();
        return bar;
    }

    private String userName() { return Store.get().str("userName", "Movie Lover"); }

    private void refreshAvatar() {
        String n = userName().trim();
        avatar.setText(n.isEmpty() ? "F" : n.substring(0, 1).toUpperCase());
    }

    private void refreshBell() {
        if (bellDot != null) bellDot.setVisibility(Store.get().integer("updAvail", 0) > Updater.currentCode(this) ? View.VISIBLE : View.GONE);
    }

    private View buildNav() {
        LinearLayout nav = Ui.hbox(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.SURFACE);
        float r = Ui.dp(22);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        nav.setBackground(bg);
        nav.setElevation(Ui.dp(12));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            LinearLayout it = Ui.vbox(this);
            it.setGravity(Gravity.CENTER);
            it.addView(Ui.icon(this, TAB_ICONS[i], Ui.MUTED, 26, 2));
            TextView t = Ui.text(this, TABS[i], 10.5f, Ui.MUTED, Ui.MEDIUM);
            t.setPadding(0, Ui.dp(2), 0, 0);
            it.addView(t);
            it.setBackground(Ui.rippleOval());
            it.setOnClickListener(v -> {
                if (idx == tab && idx == 0) reloadHome(); else select(idx);
            });
            navItems[i] = it;
            nav.addView(it, Ui.lp(0, Ui.MATCH, 1));
        }
        return nav;
    }

    private void select(int i) {
        if (tab == i && pages[i] != null && i < 2) return;
        tab = i;
        for (int k = 0; k < navItems.length; k++) {
            int c = k == i ? Ui.ACCENT2 : Ui.MUTED;
            ((ImageView) navItems[k].getChildAt(0)).setImageDrawable(new Icon(TAB_ICONS[k], c));
            ((TextView) navItems[k].getChildAt(1)).setTextColor(k == i ? Ui.WHITE : Ui.MUTED);
            ((TextView) navItems[k].getChildAt(1)).setTypeface(Ui.font(k == i ? Ui.BOLD : Ui.MEDIUM));
        }
        if (i != 3 && dlTick != null) h.removeCallbacks(dlTick);
        if (pages[i] == null || i >= 2) {
            if (i == 0) pages[i] = buildHome();
            else if (i == 1) pages[i] = buildSearch();
            else if (i == 2) pages[i] = buildMyList();
            else if (i == 3) pages[i] = buildDownloads();
            else pages[i] = buildProfile();
        }
        content.removeAllViews();
        View p = pages[i];
        if (p.getParent() != null) ((FrameLayout) p.getParent()).removeView(p);
        content.addView(p, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        p.setAlpha(0f);
        p.animate().alpha(1f).setDuration(180).start();
        if (i == 1 && searchBox != null && searchTerm.isEmpty()) {
            searchBox.requestFocus();
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(searchBox, 0);
        } else {
            hideKeyboard();
        }
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (im != null && getCurrentFocus() != null) im.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshContinue();
        refreshBell();
        refreshAvatar();
        Updater.resume(this);
        if (tab >= 2) {
            int t = tab;
            tab = -1;
            select(t);
        }
    }

    @Override
    public void onBackPressed() {
        if (tab != 0) select(0);
        else if (!"ALL".equals(chip)) setChip("ALL");
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ Home

    private void reloadHome() {
        pages[0] = null;
        homeData = null;
        chip = "ALL";
        tab = -1;
        select(0);
    }

    private View buildHome() {
        homeScroll = new ScrollView(this);
        homeScroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(4), 0, Ui.dp(24));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chipRow = Ui.hbox(this);
        chipRow.setPadding(Ui.dp(14), Ui.dp(4), Ui.dp(14), Ui.dp(8));
        hs.addView(chipRow);
        col.addView(hs);
        homeBody = Ui.vbox(this);
        col.addView(homeBody);
        homeScroll.addView(col);
        homeScroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View c = homeScroll.getChildAt(0);
            if (catGrid != null && c != null && y + homeScroll.getHeight() > c.getHeight() - Ui.dp(700)) loadCatPage();
        });
        renderChips();
        loadHome();
        return homeScroll;
    }

    private void loadHome() {
        homeBody.removeAllViews();
        homeBody.addView(Ui.loading(this));
        App.async(this, Api::home, d -> {
            homeData = d;
            renderChips();
            if ("ALL".equals(chip)) renderAll();
        }, e -> {
            homeBody.removeAllViews();
            homeBody.addView(Ui.errorView(this, Ui.friendlyError(e), this::loadHome));
            homeCw = Ui.vbox(this);
            homeBody.addView(homeCw);
            refreshContinue();
        });
    }

    private void renderChips() {
        chipRow.removeAllViews();
        List<String> names = new ArrayList<>();
        names.add("ALL");
        names.add("MOVIES");
        names.add("TV SERIES");
        if (homeData != null) for (Api.Row r : homeData.rows) if (r.categoryId > 0) names.add(r.title.toUpperCase());
        for (final String n : names) {
            TextView c = Ui.pillChip(this, n, n.equals(chip));
            c.setOnClickListener(v -> setChip(n));
            chipRow.addView(c, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.dp(6), 0));
        }
    }

    private void setChip(String n) {
        chip = n;
        renderChips();
        homeScroll.scrollTo(0, 0);
        homeGen++;
        catGrid = null;
        if (n.equals("ALL")) {
            if (homeData != null) renderAll(); else loadHome();
        } else if (n.equals("MOVIES")) {
            renderShelf(Api.MOVIE_CATS);
        } else if (n.equals("TV SERIES")) {
            renderShelf(Api.SERIES_CATS);
        } else if (homeData != null) {
            for (Api.Row r : homeData.rows) if (r.title.toUpperCase().equals(n)) renderCategory(r.categoryId);
        }
    }

    private void renderAll() {
        homeBody.removeAllViews();
        Api.Home d = homeData;
        heroItems = new ArrayList<>();
        for (Post p : d.latest) {
            if (heroItems.size() >= 6) break;
            heroItems.add(p);
        }
        if (!heroItems.isEmpty()) homeBody.addView(buildHero());
        homeCw = Ui.vbox(this);
        homeBody.addView(homeCw);
        refreshContinue();
        for (Api.Row r : d.rows) {
            final Api.Row row = r;
            homeBody.addView(Cards.postRow(this, r.title, r.posts,
                    r.categoryId > 0 ? v -> setChip(row.title.toUpperCase()) : null));
        }
        homeBody.addView(footer());
    }

    private View buildHero() {
        int w = Ui.screenW(this) - Ui.dp(36);
        int hh = Math.min(Math.round(w * 1.12f), Ui.dp(520));
        LinearLayout wrap = Ui.vbox(this);
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.round(Ui.CARD, 26));
        f.setClipToOutline(true);
        f.setElevation(Ui.dp(8));
        heroImg = new ImageView(this);
        heroImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(heroImg, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        View shade = new View(this);
        shade.setBackground(Cards.heroShade());
        f.addView(shade, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));

        heroHeart = Ui.glassButton(this, Icon.HEART, 40, v -> {
            Post p = heroItems.get(heroIndex);
            boolean on = Store.get().toggleList(p);
            setHeart(on);
            Ui.toast(this, on ? "Added to My List" : "Removed from My List");
        });
        FrameLayout.LayoutParams hp = Ui.flp(Ui.dp(40), Ui.dp(40), Gravity.TOP | Gravity.END);
        hp.setMargins(0, Ui.dp(14), Ui.dp(14), 0);
        f.addView(heroHeart, hp);

        LinearLayout info = Ui.vbox(this);
        info.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(20));
        heroTag = Ui.text(this, "Trending 🔥", 12.5f, 0xFFE6E0F5, Ui.MEDIUM);
        info.addView(heroTag);
        heroTitle = Ui.text(this, "", 25, Ui.WHITE, Ui.BLACK);
        heroTitle.setMaxLines(2);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroTitle.setShadowLayer(12, 0, 2, 0xAA000000);
        heroTitle.setPadding(0, Ui.dp(2), 0, Ui.dp(4));
        info.addView(heroTitle);
        heroMeta = Ui.text(this, "", 12.5f, 0xFFD9D3EA, Ui.NORMAL);
        info.addView(heroMeta);
        LinearLayout btnRow = Ui.hbox(this);
        btnRow.setPadding(0, Ui.dp(14), 0, 0);
        btnRow.addView(watchNow(v -> DetailActivity.open(this, heroItems.get(heroIndex), true)));
        btnRow.addView(new View(this), Ui.lp(0, 1, 1));
        TextView info2 = Ui.text(this, "Details", 13, Ui.WHITE, Ui.BOLD);
        info2.setPadding(Ui.dp(14), Ui.dp(9), Ui.dp(14), Ui.dp(9));
        info2.setBackground(Ui.ripple(Ui.round(0x40FFFFFF, 20), 20));
        info2.setOnClickListener(v -> DetailActivity.open(this, heroItems.get(heroIndex), false));
        btnRow.addView(info2);
        info.addView(btnRow);
        f.addView(info, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        wrap.addView(f, Ui.lpm(Ui.MATCH, hh, Ui.dp(18), Ui.dp(4), Ui.dp(18), 0));

        heroDots = Ui.hbox(this);
        heroDots.setGravity(Gravity.CENTER);
        heroDots.setPadding(0, Ui.dp(12), 0, 0);
        for (int i = 0; i < heroItems.size(); i++) heroDots.addView(new View(this));
        wrap.addView(heroDots);

        heroIndex = 0;
        showHero(false);
        if (heroTick != null) h.removeCallbacks(heroTick);
        heroTick = new Runnable() {
            @Override public void run() {
                if (heroItems.size() > 1 && tab == 0 && "ALL".equals(chip)) {
                    heroIndex = (heroIndex + 1) % heroItems.size();
                    showHero(true);
                }
                h.postDelayed(this, 7000);
            }
        };
        h.postDelayed(heroTick, 7000);

        f.setOnTouchListener(new View.OnTouchListener() {
            float sx;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) sx = e.getX();
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    float dx = e.getX() - sx;
                    if (Math.abs(dx) > Ui.dp(50) && heroItems.size() > 1) {
                        int n = heroItems.size();
                        heroIndex = (heroIndex + (dx < 0 ? 1 : n - 1)) % n;
                        showHero(true);
                        h.removeCallbacks(heroTick);
                        h.postDelayed(heroTick, 9000);
                    } else if (Math.abs(dx) < Ui.dp(10)) {
                        DetailActivity.open(MainActivity.this, heroItems.get(heroIndex), false);
                    }
                    return true;
                }
                return true;
            }
        });
        return wrap;
    }

    /** White "Watch Now" pill with a purple play circle, like the design. */
    private View watchNow(View.OnClickListener l) {
        LinearLayout b = Ui.hbox(this);
        b.setPadding(Ui.dp(6), Ui.dp(6), Ui.dp(18), Ui.dp(6));
        b.setBackground(Ui.ripple(Ui.round(Ui.WHITE, 24), 24));
        ImageView pc = Ui.playCircle(this, 30, false);
        pc.setElevation(0);
        b.addView(pc, Ui.lp(Ui.dp(30), Ui.dp(30)));
        TextView t = Ui.text(this, "Watch Now", 14.5f, 0xFF1A1428, Ui.BOLD);
        t.setPadding(Ui.dp(10), 0, 0, 0);
        b.addView(t);
        b.setOnClickListener(l);
        return b;
    }

    private void setHeart(boolean on) {
        heroHeart.setImageDrawable(new Icon(on ? Icon.HEART_ON : Icon.HEART, on ? 0xFFFF4D6D : Ui.WHITE));
    }

    private void showHero(boolean animate) {
        final Post p = heroItems.get(heroIndex);
        Runnable apply = () -> {
            ImageLoader.get(this).load(p.backdrop(), heroImg, Ui.screenW(this));
            heroTitle.setText(p.displayName());
            StringBuilder m = new StringBuilder();
            for (String s : new String[]{p.watchTime, p.year, p.isSeries() ? "Series" : "Movie", p.quality}) {
                if (s == null || s.isEmpty()) continue;
                if (m.length() > 0) m.append("  •  ");
                m.append(s);
            }
            heroMeta.setText(m.toString());
            heroTag.setText(heroIndex == 0 ? "New ✨" : "Trending 🔥");
            setHeart(Store.get().inList(p.id));
            for (int i = 0; i < heroDots.getChildCount(); i++) {
                View d = heroDots.getChildAt(i);
                boolean on = i == heroIndex;
                d.setBackground(on ? Ui.accentGrad(4) : Ui.round(0x55FFFFFF, 4));
                d.setLayoutParams(Ui.lpm(Ui.dp(on ? 22 : 7), Ui.dp(7), Ui.dp(3), 0, Ui.dp(3), 0));
            }
        };
        if (!animate) {
            apply.run();
            return;
        }
        heroImg.animate().alpha(0.2f).setDuration(180).withEndAction(() -> {
            apply.run();
            heroImg.animate().alpha(1f).setDuration(320).start();
        }).start();
    }

    private void refreshContinue() {
        if (homeCw == null) return;
        homeCw.removeAllViews();
        List<JSONObject> cw = Store.get().continueWatching();
        if (cw.isEmpty()) return;
        List<View> cards = new ArrayList<>();
        for (JSONObject e : cw) cards.add(Cards.resume(this, e));
        homeCw.addView(Cards.row(this, "Last watch", cards, null));
    }

    private void renderShelf(final int[] ids) {
        homeBody.removeAllViews();
        final View load = Ui.loading(this);
        homeBody.addView(load);
        final int gen = homeGen;
        App.async(this, Api::categories, names -> {
            if (gen != homeGen) return;
            homeBody.removeView(load);
            for (int id : ids) {
                if (!names.isEmpty() && !names.containsKey(id)) continue;
                LinearLayout slot = Ui.vbox(this);
                homeBody.addView(slot);
                loadShelfRow(slot, id, names, gen);
            }
            homeBody.addView(footer());
        }, e -> {
            if (gen != homeGen) return;
            homeBody.removeAllViews();
            homeBody.addView(Ui.errorView(this, Ui.friendlyError(e), () -> setChip(chip)));
        });
    }

    private void loadShelfRow(final LinearLayout slot, final int id, final Map<Integer, String> names, final int gen) {
        final String name = names.containsKey(id) ? names.get(id) : "Category " + id;
        App.async(this, () -> Api.posts(id, null, 1, 20), page -> {
            if (gen != homeGen || page.posts.isEmpty()) return;
            slot.addView(Cards.postRow(this, name, page.posts, v -> BrowseActivity.open(this, id, name)));
        }, null);
    }

    private void renderCategory(int id) {
        homeBody.removeAllViews();
        catId = id;
        catPage = 1;
        catMore = true;
        catLoading = false;
        catGrid = new Cards.Grid(this);
        homeBody.addView(Ui.space(this, 8));
        homeBody.addView(catGrid.root);
        catStatus = Ui.text(this, "Loading...", 13, Ui.MUTED, Ui.NORMAL);
        catStatus.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(10));
        homeBody.addView(catStatus);
        loadCatPage();
    }

    private void loadCatPage() {
        if (catLoading || !catMore || catGrid == null) return;
        catLoading = true;
        final int gen = homeGen, page = catPage, id = catId;
        final Cards.Grid grid = catGrid;
        App.async(this, () -> Api.posts(id, null, page, 30), r -> {
            if (gen != homeGen) return;
            catLoading = false;
            for (Post p : r.posts) grid.add(p);
            catPage++;
            catMore = r.posts.size() >= 30;
            catStatus.setText(grid.count() == 0 ? "Nothing here yet." : (catMore ? "Loading more..." : grid.count() + " titles"));
        }, e -> {
            if (gen != homeGen) return;
            catLoading = false;
            catStatus.setText(Ui.friendlyError(e));
        });
    }

    private View footer() {
        LinearLayout f = Ui.vbox(this);
        f.setGravity(Gravity.CENTER_HORIZONTAL);
        f.setPadding(0, Ui.dp(30), 0, Ui.dp(10));
        f.addView(Ui.logo(this, 30));
        TextView a = Ui.text(this, "Developed by Md Mishkatullah", 12, Ui.MUTED, Ui.MEDIUM);
        a.setPadding(0, Ui.dp(8), 0, 0);
        f.addView(a);
        f.addView(Ui.text(this, "FutureGen Academy", 12, Ui.ACCENT2, Ui.BOLD));
        return f;
    }

    private TextView pageTitle(String s) {
        TextView t = Ui.text(this, s, 26, Ui.WHITE, Ui.BLACK);
        t.setPadding(Ui.dp(18), Ui.dp(8), 0, Ui.dp(12));
        return t;
    }

    // ------------------------------------------------------------------ Search

    private View buildSearch() {
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(4), 0, 0);
        col.addView(pageTitle("Search"));
        LinearLayout field = Ui.hbox(this);
        field.setBackground(Ui.roundStroke(Ui.CARD, 16, 0x22FFFFFF));
        field.setPadding(Ui.dp(14), 0, Ui.dp(4), 0);
        field.addView(Ui.icon(this, Icon.SEARCH, Ui.ACCENT2, 24, 1));
        searchBox = new EditText(this);
        searchBox.setBackground(null);
        searchBox.setHint("Movies, series, dual audio...");
        searchBox.setHintTextColor(Ui.MUTED);
        searchBox.setTextColor(Ui.WHITE);
        searchBox.setTextSize(16);
        searchBox.setSingleLine(true);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setPadding(Ui.dp(10), Ui.dp(14), Ui.dp(4), Ui.dp(14));
        field.addView(searchBox, Ui.lp(0, Ui.WRAP, 1));
        final ImageView clear = Ui.iconButton(this, Icon.CLOSE, Ui.SUB, 40, 11, v -> searchBox.setText(""));
        clear.setVisibility(View.GONE);
        field.addView(clear);
        col.addView(field, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(18), 0, Ui.dp(18), Ui.dp(12)));

        searchStatus = Ui.text(this, "Search everything on Circle FTP.", 13, Ui.MUTED, Ui.NORMAL);
        searchStatus.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(12));
        col.addView(searchStatus);

        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        searchGrid = new Cards.Grid(this);
        LinearLayout inner = Ui.vbox(this);
        inner.addView(searchGrid.root);
        inner.setPadding(0, 0, 0, Ui.dp(30));
        sv.addView(inner);
        col.addView(sv, Ui.lp(Ui.MATCH, 0, 1));

        final Runnable run = () -> startSearch(searchBox.getText().toString());
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                h.removeCallbacks(run);
                h.postDelayed(run, 550);
            }
        });
        searchBox.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                h.removeCallbacks(run);
                startSearch(searchBox.getText().toString());
                hideKeyboard();
                return true;
            }
            return false;
        });
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View child = sv.getChildAt(0);
            if (child != null && y + sv.getHeight() > child.getHeight() - Ui.dp(600)) loadSearchPage();
        });
        return col;
    }

    private void startSearch(String q) {
        q = q.trim();
        if (q.equals(searchTerm) && searchGrid.count() > 0) return;
        searchTerm = q;
        searchGen++;
        searchGrid.clear();
        searchPage = 1;
        searchMore = !q.isEmpty();
        searchLoading = false;
        if (q.isEmpty()) {
            searchStatus.setText("Search everything on Circle FTP.");
            return;
        }
        searchStatus.setText("Searching \"" + q + "\"...");
        loadSearchPage();
    }

    private void loadSearchPage() {
        if (searchLoading || !searchMore || searchTerm.isEmpty()) return;
        searchLoading = true;
        final int gen = searchGen;
        final String q = searchTerm;
        final int page = searchPage;
        App.async(this, () -> Api.posts(0, q, page, 30), r -> {
            if (gen != searchGen) return;
            searchLoading = false;
            for (Post p : r.posts) searchGrid.add(p);
            searchPage++;
            searchMore = r.posts.size() >= 30;
            int n = searchGrid.count();
            searchStatus.setText(n == 0 ? "Nothing found for \"" + q + "\". Try a shorter keyword."
                    : (r.total > 0 ? r.total : n) + " results for \"" + q + "\"");
        }, e -> {
            if (gen != searchGen) return;
            searchLoading = false;
            searchStatus.setText(Ui.friendlyError(e));
        });
    }

    // ------------------------------------------------------------------ My List

    private View buildMyList() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(4), 0, Ui.dp(30));
        col.addView(pageTitle("My List"));
        JSONArray list = Store.get().myList();
        if (list.length() == 0) {
            col.addView(empty(Icon.HEART, "Your list is empty", "Tap the heart on any movie or series to save it here."));
        } else {
            Cards.Grid g = new Cards.Grid(this);
            for (int i = 0; i < list.length(); i++) g.add(Post.from(list.optJSONObject(i)));
            col.addView(g.root);
        }
        List<JSONObject> cw = Store.get().continueWatching();
        if (!cw.isEmpty()) {
            List<View> cards = new ArrayList<>();
            for (JSONObject e : cw) cards.add(Cards.resume(this, e));
            col.addView(Cards.row(this, "Last watch", cards, null));
        }
        sv.addView(col);
        return sv;
    }

    private View empty(int icon, String title, String sub) {
        LinearLayout box = Ui.vbox(this);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(30), Ui.dp(40), Ui.dp(30), Ui.dp(30));
        ImageView iv = Ui.icon(this, icon, Ui.ACCENT2, 72, 18);
        iv.setBackground(Ui.oval(0x268B3DFF));
        box.addView(iv);
        TextView t = Ui.text(this, title, 17, Ui.WHITE, Ui.BOLD);
        t.setPadding(0, Ui.dp(16), 0, Ui.dp(6));
        box.addView(t);
        TextView s = Ui.text(this, sub, 13.5f, Ui.MUTED, Ui.NORMAL);
        s.setGravity(Gravity.CENTER);
        box.addView(s);
        return box;
    }

    // ------------------------------------------------------------------ Downloads

    private View buildDownloads() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(4), 0, Ui.dp(30));
        col.addView(pageTitle("Downloads"));
        final LinearLayout list = Ui.vbox(this);
        col.addView(list);
        sv.addView(col);
        dlTick = new Runnable() {
            @Override public void run() {
                boolean running = fillDownloads(list);
                if (running && tab == 3) h.postDelayed(this, 1000);
            }
        };
        h.post(dlTick);
        return sv;
    }

    /** @return true while something is still downloading. */
    private boolean fillDownloads(LinearLayout list) {
        list.removeAllViews();
        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        boolean running = false;
        int n = 0;
        try (Cursor c = dm.query(new DownloadManager.Query())) {
            while (c != null && c.moveToNext()) {
                String desc = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_DESCRIPTION));
                if (desc == null || !desc.startsWith("FutureGen Flix")) continue;
                final long id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                final String title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                final String remote = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI));
                boolean ok = status == DownloadManager.STATUS_SUCCESSFUL;
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_PAUSED) running = true;
                String sub = ok ? "Downloaded  •  " + Ui.size(total)
                        : status == DownloadManager.STATUS_FAILED ? "Failed"
                        : (total > 0 ? (done * 100 / total) + "%  •  " + Ui.size(done) + " / " + Ui.size(total) : "Waiting...");
                n++;
                LinearLayout r = Ui.hbox(this);
                r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(8), Ui.dp(12));
                r.setBackground(Ui.ripple(Ui.round(Ui.CARD, 16), 16));
                ImageView ic = Ui.icon(this, ok ? Icon.PLAY : Icon.DOWNLOAD, Ui.WHITE, 44, 12);
                ic.setBackground(ok ? Ui.accentGrad(14) : Ui.round(Ui.CARD2, 14));
                r.addView(ic);
                LinearLayout tx = Ui.vbox(this);
                tx.setPadding(Ui.dp(14), 0, Ui.dp(6), 0);
                TextView t = Ui.text(this, Api.cleanName(title == null ? "Video" : title), 14.5f, Ui.WHITE, Ui.BOLD);
                t.setMaxLines(2);
                t.setEllipsize(TextUtils.TruncateAt.END);
                tx.addView(t);
                tx.addView(Ui.text(this, sub, 12, ok ? 0xFF46D369 : Ui.MUTED, Ui.NORMAL));
                if (!ok && total > 0 && status != DownloadManager.STATUS_FAILED) {
                    ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                    Ui.tint(pb);
                    pb.setMax(1000);
                    pb.setProgress((int) (done * 1000 / total));
                    tx.addView(pb, Ui.lpm(Ui.MATCH, Ui.dp(4), 0, Ui.dp(6), 0, 0));
                }
                r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
                r.addView(Ui.iconButton(this, Icon.TRASH, Ui.SUB, 42, 11, v ->
                        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                                .setTitle(ok ? "Delete this download?" : "Cancel this download?")
                                .setMessage(Api.cleanName(title == null ? "" : title))
                                .setPositiveButton(ok ? "Delete" : "Cancel download", (d, w) -> {
                                    dm.remove(id);
                                    select(3);
                                })
                                .setNegativeButton("Keep", null).show()));
                if (ok) {
                    r.setOnClickListener(v -> PlayerActivity.playSingle(this, "dm:" + id, Api.cleanName(title == null ? "Video" : title), "Downloaded"));
                } else if (status == DownloadManager.STATUS_FAILED && remote != null) {
                    r.setOnClickListener(v -> {
                        dm.remove(id);
                        DetailActivity.download(this, remote, title == null ? "Video" : title);
                        select(3);
                    });
                }
                list.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(18), 0, Ui.dp(18), Ui.dp(10)));
            }
        } catch (Exception e) {
            running = false;
        }
        if (n == 0) list.addView(empty(Icon.DOWNLOAD, "No downloads yet", "Download a movie or an episode to watch it later, even without Circle Network."));
        return running;
    }

    // ------------------------------------------------------------------ Profile

    private View buildProfile() {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(10), 0, Ui.dp(30));

        LinearLayout card = Ui.vbox(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(20), Ui.dp(24), Ui.dp(20), Ui.dp(22));
        GradientDrawable bg = Ui.grad(GradientDrawable.Orientation.TL_BR, 0xFF3A1D7A, 0xFF241640, Ui.CARD);
        bg.setCornerRadius(Ui.dp(24));
        card.setBackground(bg);
        TextView big = Ui.text(this, avatar.getText(), 32, Ui.WHITE, Ui.BLACK);
        big.setGravity(Gravity.CENTER);
        GradientDrawable av = Ui.grad(GradientDrawable.Orientation.TL_BR, Ui.ACCENT2, Ui.ACCENT_DARK);
        av.setShape(GradientDrawable.OVAL);
        av.setStroke(Ui.dp(3), 0x66FFFFFF);
        big.setBackground(av);
        card.addView(big, Ui.lp(Ui.dp(84), Ui.dp(84)));
        TextView name = Ui.text(this, userName(), 20, Ui.WHITE, Ui.BOLD);
        name.setPadding(0, Ui.dp(12), 0, Ui.dp(2));
        card.addView(name);
        TextView edit = Ui.text(this, "Edit name", 12.5f, Ui.ACCENT2, Ui.BOLD);
        edit.setPadding(Ui.dp(10), Ui.dp(4), Ui.dp(10), Ui.dp(4));
        edit.setOnClickListener(v -> editName());
        card.addView(edit);
        LinearLayout stats = Ui.hbox(this);
        stats.setPadding(0, Ui.dp(16), 0, 0);
        stats.addView(stat(String.valueOf(Store.get().myList().length()), "My List"), Ui.lp(0, Ui.WRAP, 1));
        stats.addView(stat(String.valueOf(Store.get().all().size()), "Watched"), Ui.lp(0, Ui.WRAP, 1));
        stats.addView(stat("v" + Updater.currentName(this), "Version"), Ui.lp(0, Ui.WRAP, 1));
        card.addView(stats, Ui.lp(Ui.MATCH, Ui.WRAP));
        col.addView(card, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(18), 0, Ui.dp(18), Ui.dp(16)));

        col.addView(linkRow(Icon.SETTINGS, "Settings", "Audio language, player, subtitles, server",
                v -> startActivity(new Intent(this, SettingsActivity.class))));
        col.addView(linkRow(Icon.SERVER, "FTP Servers", "Browse Circle's direct folders",
                v -> startActivity(new Intent(this, FtpActivity.class))));
        col.addView(linkRow(Icon.SYNC, "Check for updates", "Installed: v" + Updater.currentName(this),
                v -> Updater.check(this, true)));
        col.addView(linkRow(Icon.INFO, "About FutureGen Flix", "Developed by Md Mishkatullah", v -> about()));
        col.addView(footer());
        sv.addView(col);
        return sv;
    }

    private View stat(String value, String label) {
        LinearLayout b = Ui.vbox(this);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.addView(Ui.text(this, value, 17, Ui.WHITE, Ui.BOLD));
        b.addView(Ui.text(this, label, 11.5f, Ui.SUB, Ui.NORMAL));
        return b;
    }

    private void editName() {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setText(userName());
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Your name").setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String n = et.getText().toString().trim();
                    Store.get().put("userName", n.isEmpty() ? "Movie Lover" : n);
                    refreshAvatar();
                    select(4);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void about() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("FutureGen Flix v" + Updater.currentName(this))
                .setMessage("Developed by Md Mishkatullah\nFutureGen Academy\n\n"
                        + "Video engine: VLC (libVLC), plays every format and audio track.\n\n"
                        + "This app does not host any content. It plays files from the Circle Network FTP servers "
                        + "that your own connection can reach.")
                .setPositiveButton("OK", null).show();
    }

    private View linkRow(int icon, String title, String sub, View.OnClickListener l) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(10), Ui.dp(12));
        r.setBackground(Ui.ripple(Ui.round(Ui.CARD, 16), 16));
        ImageView iv = Ui.icon(this, icon, Ui.ACCENT2, 42, 9);
        iv.setBackground(Ui.round(0x268B3DFF, 12));
        r.addView(iv);
        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(14), 0, 0, 0);
        tx.addView(Ui.text(this, title, 15, Ui.WHITE, Ui.BOLD));
        tx.addView(Ui.text(this, sub, 12, Ui.MUTED, Ui.NORMAL));
        r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        r.addView(Ui.icon(this, Icon.CHEV, Ui.MUTED, 22, 2));
        r.setOnClickListener(l);
        r.setLayoutParams(Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(18), 0, Ui.dp(18), Ui.dp(10)));
        return r;
    }
}
