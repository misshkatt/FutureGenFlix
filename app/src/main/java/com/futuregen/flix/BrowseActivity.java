package com.futuregen.flix;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** "See all" grid for one category, with endless scrolling. */
public class BrowseActivity extends Activity {
    private int cat, page = 1;
    private boolean loading, more = true;
    private Cards.Grid grid;
    private TextView status;
    private LinearLayout col;

    public static void open(Activity a, int cat, String title) {
        Intent i = new Intent(a, BrowseActivity.class);
        i.putExtra("cat", cat);
        i.putExtra("title", title);
        a.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        cat = getIntent().getIntExtra("cat", 0);
        LinearLayout root = Ui.vbox(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.header(this, getIntent().getStringExtra("title")));
        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        col = Ui.vbox(this);
        col.setPadding(0, Ui.dp(8), 0, Ui.dp(30));
        grid = new Cards.Grid(this);
        col.addView(grid.root);
        status = Ui.text(this, "", 13, Ui.MUTED, Ui.NORMAL);
        status.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), 0);
        col.addView(status);
        sv.addView(col);
        root.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setContentView(root);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View c = sv.getChildAt(0);
            if (c != null && y + sv.getHeight() > c.getHeight() - Ui.dp(700)) loadMore();
        });
        loadMore();
    }

    private void loadMore() {
        if (loading || !more) return;
        loading = true;
        status.setText("Loading...");
        final int p = page;
        App.async(this, () -> Api.posts(cat, null, p, 30), r -> {
            loading = false;
            for (Post post : r.posts) grid.add(post);
            page++;
            more = r.posts.size() >= 30;
            status.setText(grid.count() == 0 ? "Nothing here yet." : (more ? "" : grid.count() + " titles"));
        }, e -> {
            loading = false;
            status.setText(Ui.friendlyError(e));
            if (grid.count() == 0) {
                col.removeView(status);
                col.addView(Ui.errorView(this, Ui.friendlyError(e), this::recreate));
            }
        });
    }
}
