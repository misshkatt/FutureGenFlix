package com.futuregen.flix;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Home", "Movies", "Series", "Search", "My List"};
    private static final int[] TAB_ICONS = {Icon.HOME, Icon.MOVIE, Icon.TV, Icon.SEARCH, Icon.BOOKMARK};

    private final Handler h = new Handler(Looper.getMainLooper());
    private FrameLayout content;
    private View topBg;
    private final View[] pages = new View[5];
    private final LinearLayout[] navItems = new LinearLayout[5];
    private int tab = -1;
    private int topH;

    // home
    private LinearLayout homeCw;
    private List<Post> heroItems = new ArrayList<>();
    private int heroIndex;
    private Runnable heroTick;
    private ImageView heroImg;
    private TextView heroTitle, heroMeta;
    private LinearLayout heroList, heroDots;

    // search
    private EditText searchBox;
    private Cards.Grid searchGrid;
    private TextView searchStatus;
    private String searchTerm = "";
    private int searchPage = 1, searchGen;
    private boolean searchLoading, searchMore;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        topH = Ui.statusBar(this) + Ui.dp(56);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        content = new FrameLayout(this);
        FrameLayout.LayoutParams cp = Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP);
        cp.bottomMargin = Ui.dp(62);
        root.addView(content, cp);
        root.addView(buildTopBar(), Ui.flp(Ui.MATCH, topH, Gravity.TOP));
        root.addView(buildNav(), Ui.flp(Ui.MATCH, Ui.dp(62), Gravity.BOTTOM));
        setContentView(root);
        select(0);
        h.postDelayed(() -> Updater.check(this, false), 2500);
    }

    private View buildTopBar() {
        FrameLayout bar = new FrameLayout(this);
        View shade = new View(this);
        shade.setBackground(Ui.vgrad(0xCC000000, 0x00000000));
        bar.addView(shade, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        topBg = new View(this);
        topBg.setBackgroundColor(0xF20A0A0F);
        topBg.setAlpha(0f);
        bar.addView(topBg, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));

        LinearLayout row = Ui.hbox(this);
        row.setPadding(Ui.dp(16), Ui.statusBar(this), Ui.dp(6), 0);
        TextView logo = Ui.text(this, "FUTUREGEN", 23, Ui.RED, Ui.BLACK);
        logo.setLetterSpacing(0.04f);
        logo.setShadowLayer(8, 0, 2, 0x99000000);
        row.addView(logo);
        TextView flix = Ui.text(this, " FLIX", 13, Ui.WHITE, Ui.BOLD);
        flix.setLetterSpacing(0.2f);
        row.addView(flix);
        row.addView(new View(this), Ui.lp(0, 1, 1));
        row.addView(Ui.iconButton(this, Icon.SERVER, Ui.WHITE, 44, 11, v -> startActivity(new Intent(this, FtpActivity.class))));
        row.addView(Ui.iconButton(this, Icon.SEARCH, Ui.WHITE, 44, 10, v -> select(3)));
        row.addView(Ui.iconButton(this, Icon.SETTINGS, Ui.WHITE, 44, 10, v -> startActivity(new Intent(this, SettingsActivity.class))));
        bar.addView(row, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        return bar;
    }

    private View buildNav() {
        LinearLayout nav = Ui.hbox(this);
        nav.setBackground(Ui.vgrad(0xF5121219, 0xFF0B0B10));
        nav.setElevation(Ui.dp(8));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            LinearLayout it = Ui.vbox(this);
            it.setGravity(Gravity.CENTER);
            it.addView(Ui.icon(this, TAB_ICONS[i], Ui.MUTED, 26, 1));
            TextView t = Ui.text(this, TABS[i], 10.5f, Ui.MUTED, Ui.MEDIUM);
            t.setPadding(0, Ui.dp(3), 0, 0);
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
        if (tab == i && pages[i] != null && i != 4) return;
        tab = i;
        for (int k = 0; k < navItems.length; k++) {
            int c = k == i ? Ui.WHITE : Ui.MUTED;
            ((ImageView) navItems[k].getChildAt(0)).setImageDrawable(new Icon(TAB_ICONS[k], c));
            ((TextView) navItems[k].getChildAt(1)).setTextColor(c);
            ((TextView) navItems[k].getChildAt(1)).setTypeface(Ui.font(k == i ? Ui.BOLD : Ui.MEDIUM));
        }
        if (pages[i] == null || i == 4) {
            if (i == 0) pages[i] = buildHome();
            else if (i == 1) pages[i] = buildShelf(Api.MOVIE_CATS, "Movies");
            else if (i == 2) pages[i] = buildShelf(Api.SERIES_CATS, "TV Series");
            else if (i == 3) pages[i] = buildSearch();
            else pages[i] = buildMyList();
        }
        content.removeAllViews();
        View p = pages[i];
        if (p.getParent() != null) ((FrameLayout) p.getParent()).removeView(p);
        content.addView(p, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        p.setAlpha(0f);
        p.animate().alpha(1f).setDuration(180).start();
        topBg.animate().alpha(i == 0 ? 0f : 1f).setDuration(150).start();
        if (i == 0 && p instanceof FrameLayout && ((FrameLayout) p).getChildAt(0) instanceof ScrollView) {
            ScrollView sv = (ScrollView) ((FrameLayout) p).getChildAt(0);
            topBg.setAlpha(Math.min(1f, sv.getScrollY() / (float) Ui.dp(220)));
        }
        if (i == 3 && searchBox != null && searchTerm.isEmpty()) {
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
        Updater.resume(this);
        if (tab == 4) {
            pages[4] = null;
            int t = tab;
            tab = -1;
            select(t);
        }
    }

    @Override
    public void onBackPressed() {
        if (tab != 0) select(0); else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ Home

    private void reloadHome() {
        pages[0] = null;
        tab = -1;
        select(0);
    }

    private View buildHome() {
        final FrameLayout holder = new FrameLayout(this);
        View load = Ui.loading(this);
        holder.addView(load, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        App.async(this, Api::home, d -> {
            holder.removeAllViews();
            holder.addView(fillHome(d), Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        }, e -> {
            holder.removeAllViews();
            ScrollView sv = new ScrollView(this);
            LinearLayout col = Ui.vbox(this);
            col.setPadding(0, topH, 0, 0);
            col.addView(Ui.errorView(this, Ui.friendlyError(e), this::reloadHome));
            homeCw = Ui.vbox(this);
            col.addView(homeCw);
            refreshContinue();
            sv.addView(col);
            holder.addView(sv);
        });
        return holder;
    }

    private View fillHome(Api.Home d) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, 0, 0, Ui.dp(24));
        heroItems = new ArrayList<>();
        for (Post p : d.latest) {
            if (heroItems.size() >= 6) break;
            heroItems.add(p);
        }
        if (!heroItems.isEmpty()) col.addView(buildHero());
        else col.addView(Ui.space(this, 90));

        homeCw = Ui.vbox(this);
        col.addView(homeCw);
        refreshContinue();

        for (Api.Row r : d.rows) {
            final Api.Row row = r;
            col.addView(Cards.postRow(this, r.title, r.posts,
                    r.categoryId > 0 ? v -> BrowseActivity.open(this, row.categoryId, row.title) : null));
        }
        col.addView(footer());
        sv.addView(col);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (tab == 0) topBg.setAlpha(Math.min(1f, y / (float) Ui.dp(220)));
        });
        return sv;
    }

    private View buildHero() {
        int hh = Math.min((int) (Ui.screenH(this) * 0.68f), Ui.dp(620));
        FrameLayout f = new FrameLayout(this);
        heroImg = new ImageView(this);
        heroImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(heroImg, Ui.flp(Ui.MATCH, hh, Gravity.TOP));
        View shade = new View(this);
        shade.setBackground(Cards.heroShade());
        f.addView(shade, Ui.flp(Ui.MATCH, hh, Gravity.TOP));

        LinearLayout info = Ui.vbox(this);
        info.setGravity(Gravity.CENTER_HORIZONTAL);
        info.setPadding(Ui.dp(24), 0, Ui.dp(24), Ui.dp(8));
        heroMeta = Ui.text(this, "", 12.5f, 0xFFDDDDE5, Ui.MEDIUM);
        heroMeta.setGravity(Gravity.CENTER);
        heroMeta.setShadowLayer(6, 0, 1, 0xCC000000);
        info.addView(heroMeta);
        heroTitle = Ui.text(this, "", 30, Ui.WHITE, Ui.BLACK);
        heroTitle.setGravity(Gravity.CENTER);
        heroTitle.setMaxLines(2);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroTitle.setShadowLayer(14, 0, 3, 0xDD000000);
        heroTitle.setPadding(0, Ui.dp(6), 0, Ui.dp(16));
        info.addView(heroTitle);

        LinearLayout btns = Ui.hbox(this);
        btns.setGravity(Gravity.CENTER);
        heroList = Ui.action(this, Icon.PLUS, "My List", v -> {
            Post p = heroItems.get(heroIndex);
            boolean on = Store.get().toggleList(p);
            setListIcon(on);
            Ui.toast(this, on ? "Added to My List" : "Removed from My List");
        });
        btns.addView(heroList, Ui.lp(Ui.dp(84), Ui.WRAP));
        TextView play = Ui.pill(this, Icon.PLAY, "Play", true, v -> DetailActivity.open(this, heroItems.get(heroIndex), true));
        btns.addView(play, Ui.lpm(Ui.dp(130), Ui.WRAP, Ui.dp(10), 0, Ui.dp(10), 0));
        btns.addView(Ui.action(this, Icon.INFO, "Info", v -> DetailActivity.open(this, heroItems.get(heroIndex), false)),
                Ui.lp(Ui.dp(84), Ui.WRAP));
        info.addView(btns);

        heroDots = Ui.hbox(this);
        heroDots.setGravity(Gravity.CENTER);
        heroDots.setPadding(0, Ui.dp(14), 0, 0);
        for (int i = 0; i < heroItems.size(); i++) {
            View dot = new View(this);
            heroDots.addView(dot, Ui.lpm(Ui.dp(6), Ui.dp(6), Ui.dp(3), 0, Ui.dp(3), 0));
        }
        info.addView(heroDots);
        f.addView(info, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        f.setLayoutParams(Ui.lp(Ui.MATCH, hh));

        heroIndex = 0;
        showHero(false);
        if (heroTick != null) h.removeCallbacks(heroTick);
        heroTick = new Runnable() {
            @Override public void run() {
                if (heroItems.size() > 1 && tab == 0) {
                    heroIndex = (heroIndex + 1) % heroItems.size();
                    showHero(true);
                }
                h.postDelayed(this, 8000);
            }
        };
        h.postDelayed(heroTick, 8000);

        f.setOnTouchListener(new View.OnTouchListener() {
            float sx;
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) sx = e.getX();
                if (e.getAction() == android.view.MotionEvent.ACTION_UP && Math.abs(e.getX() - sx) > Ui.dp(60) && heroItems.size() > 1) {
                    int n = heroItems.size();
                    heroIndex = (heroIndex + (e.getX() < sx ? 1 : n - 1)) % n;
                    showHero(true);
                    h.removeCallbacks(heroTick);
                    h.postDelayed(heroTick, 9000);
                    return true;
                }
                return e.getAction() == android.view.MotionEvent.ACTION_DOWN;
            }
        });
        return f;
    }

    private void setListIcon(boolean on) {
        ((ImageView) heroList.getChildAt(0)).setImageDrawable(new Icon(on ? Icon.CHECK : Icon.PLUS, Ui.WHITE));
    }

    private void showHero(boolean animate) {
        final Post p = heroItems.get(heroIndex);
        Runnable apply = () -> {
            ImageLoader.get(this).load(p.backdrop(), heroImg, Ui.screenW(this));
            heroTitle.setText(p.displayName());
            String meta = p.metaLine();
            if (!p.quality.isEmpty()) meta = meta + "  •  " + p.quality;
            heroMeta.setText(meta);
            setListIcon(Store.get().inList(p.id));
            for (int i = 0; i < heroDots.getChildCount(); i++) {
                heroDots.getChildAt(i).setBackground(Ui.oval(i == heroIndex ? Ui.RED : 0x66FFFFFF));
            }
        };
        if (!animate) {
            apply.run();
            return;
        }
        heroTitle.animate().alpha(0f).setDuration(200).withEndAction(() -> {
            apply.run();
            heroTitle.animate().alpha(1f).setDuration(300).start();
        }).start();
    }

    private void refreshContinue() {
        if (homeCw == null) return;
        homeCw.removeAllViews();
        List<JSONObject> cw = Store.get().continueWatching();
        if (cw.isEmpty()) return;
        List<View> cards = new ArrayList<>();
        for (JSONObject e : cw) cards.add(Cards.resume(this, e));
        homeCw.addView(Cards.row(this, "Continue Watching", cards, null));
    }

    private View footer() {
        LinearLayout f = Ui.vbox(this);
        f.setGravity(Gravity.CENTER_HORIZONTAL);
        f.setPadding(0, Ui.dp(30), 0, Ui.dp(10));
        TextView a = Ui.text(this, "Developed by Md Mishkatullah", 12, Ui.MUTED, Ui.MEDIUM);
        f.addView(a);
        TextView b = Ui.text(this, "FutureGen Academy", 12, Ui.RED, Ui.BOLD);
        f.addView(b);
        return f;
    }

    // ------------------------------------------------------------------ Movies / Series shelves

    private View buildShelf(final int[] ids, String title) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout col = Ui.vbox(this);
        col.setPadding(0, topH + Ui.dp(4), 0, Ui.dp(24));
        TextView t = Ui.text(this, title, 28, Ui.WHITE, Ui.BLACK);
        t.setPadding(Ui.dp(16), Ui.dp(4), 0, Ui.dp(4));
        col.addView(t);
        final View load = Ui.loading(this);
        col.addView(load);
        sv.addView(col);
        App.async(this, Api::categories, names -> {
            col.removeView(load);
            for (int id : ids) {
                if (!names.isEmpty() && !names.containsKey(id)) continue;
                final LinearLayout slot = Ui.vbox(this);
                col.addView(slot);
                loadShelfRow(slot, id, names);
            }
        }, e -> {
            col.removeView(load);
            col.addView(Ui.errorView(this, Ui.friendlyError(e), () -> {
                int cur = tab;
                pages[cur] = null;
                tab = -1;
                select(cur);
            }));
        });
        return sv;
    }

    private void loadShelfRow(final LinearLayout slot, final int id, final Map<Integer, String> names) {
        final String name = names.containsKey(id) ? names.get(id) : "Category " + id;
        App.async(this, () -> Api.posts(id, null, 1, 20), page -> {
            if (page.posts.isEmpty()) return;
            slot.addView(Cards.postRow(this, name, page.posts, v -> BrowseActivity.open(this, id, name)));
        }, null);
    }

    // ------------------------------------------------------------------ Search

    private View buildSearch() {
        LinearLayout col = Ui.vbox(this);
        col.setPadding(0, topH + Ui.dp(4), 0, 0);

        LinearLayout field = Ui.hbox(this);
        field.setBackground(Ui.roundStroke(0xFF1F1F29, 10, 0x22FFFFFF));
        field.setPadding(Ui.dp(12), 0, Ui.dp(4), 0);
        field.addView(Ui.icon(this, Icon.SEARCH, Ui.MUTED, 24, 1));
        searchBox = new EditText(this);
        searchBox.setBackground(null);
        searchBox.setHint("Search movies, series...");
        searchBox.setHintTextColor(Ui.MUTED);
        searchBox.setTextColor(Ui.WHITE);
        searchBox.setTextSize(16);
        searchBox.setSingleLine(true);
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setPadding(Ui.dp(10), Ui.dp(12), Ui.dp(4), Ui.dp(12));
        field.addView(searchBox, Ui.lp(0, Ui.WRAP, 1));
        final ImageView clear = Ui.iconButton(this, Icon.CLOSE, Ui.SUB, 40, 11, v -> searchBox.setText(""));
        clear.setVisibility(View.GONE);
        field.addView(clear);
        col.addView(field, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(16), 0, Ui.dp(16), Ui.dp(10)));

        searchStatus = Ui.text(this, "Find anything on Circle FTP — movies, dual audio, series, anime.", 13, Ui.MUTED, Ui.NORMAL);
        searchStatus.setPadding(Ui.dp(18), Ui.dp(4), Ui.dp(18), Ui.dp(10));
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
            searchStatus.setText("Find anything on Circle FTP — movies, dual audio, series, anime.");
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
        col.setPadding(0, topH + Ui.dp(4), 0, Ui.dp(30));
        TextView t = Ui.text(this, "My List", 28, Ui.WHITE, Ui.BLACK);
        t.setPadding(Ui.dp(16), Ui.dp(4), 0, Ui.dp(12));
        col.addView(t);

        JSONArray list = Store.get().myList();
        if (list.length() == 0) {
            TextView empty = Ui.text(this, "Your list is empty.\nTap \"My List\" on any title to save it here.", 14, Ui.MUTED, Ui.NORMAL);
            empty.setPadding(Ui.dp(18), 0, Ui.dp(18), Ui.dp(10));
            empty.setLineSpacing(0, 1.2f);
            col.addView(empty);
        } else {
            Cards.Grid g = new Cards.Grid(this);
            for (int i = 0; i < list.length(); i++) g.add(Post.from(list.optJSONObject(i)));
            col.addView(g.root);
        }

        List<JSONObject> cw = Store.get().continueWatching();
        if (!cw.isEmpty()) {
            List<View> cards = new ArrayList<>();
            for (JSONObject e : cw) cards.add(Cards.resume(this, e));
            col.addView(Cards.row(this, "Continue Watching", cards, null));
        }

        TextView more = Ui.text(this, "More", 17, Ui.WHITE, Ui.BOLD);
        more.setPadding(Ui.dp(16), Ui.dp(22), 0, Ui.dp(8));
        col.addView(more);
        col.addView(linkRow(Icon.SERVER, "Browse FTP Servers", "Open Circle's direct index folders",
                v -> startActivity(new Intent(this, FtpActivity.class))));
        col.addView(linkRow(Icon.SETTINGS, "Settings", "Audio language, player, server",
                v -> startActivity(new Intent(this, SettingsActivity.class))));
        col.addView(footer());
        sv.addView(col);
        return sv;
    }

    private View linkRow(int icon, String title, String sub, View.OnClickListener l) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(10), Ui.dp(12));
        r.setBackground(Ui.ripple(Ui.round(Ui.CARD, 12), 12));
        ImageView iv = Ui.icon(this, icon, Ui.WHITE, 40, 8);
        iv.setBackground(Ui.round(0x33E50914, 10));
        r.addView(iv);
        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(14), 0, 0, 0);
        tx.addView(Ui.text(this, title, 15, Ui.WHITE, Ui.BOLD));
        tx.addView(Ui.text(this, sub, 12, Ui.MUTED, Ui.NORMAL));
        r.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        r.addView(Ui.icon(this, Icon.CHEV, Ui.MUTED, 22, 2));
        r.setOnClickListener(l);
        r.setLayoutParams(Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.dp(16), 0, Ui.dp(16), Ui.dp(10)));
        return r;
    }
}
