package com.futuregen.flix;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Opening screen with the app brand and the developer credit. */
public class SplashActivity extends Activity {
    private boolean gone;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.darkWindow(this, true);
        getWindow().setNavigationBarColor(Color.BLACK);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF000000, 0xFF0A0A0F, 0xFF1A0003}));

        // soft red glow behind the logo
        View glow = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[]{0x66E50914, 0x00E50914});
        g.setGradientRadius(Ui.dp(190));
        glow.setBackground(g);
        root.addView(glow, Ui.flp(Ui.dp(420), Ui.dp(420), Gravity.CENTER));

        LinearLayout center = Ui.vbox(this);
        center.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView mark = Ui.text(this, "F", 64, Ui.WHITE, Ui.BLACK);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFF2A35, 0xFFB0060F}));
        ((GradientDrawable) mark.getBackground()).setCornerRadius(Ui.dp(26));
        mark.setElevation(Ui.dp(12));
        center.addView(mark, Ui.lp(Ui.dp(116), Ui.dp(116)));

        TextView name = Ui.text(this, "FUTUREGEN", 34, Ui.RED, Ui.BLACK);
        name.setLetterSpacing(0.08f);
        name.setPadding(0, Ui.dp(22), 0, 0);
        center.addView(name);
        TextView flix = Ui.text(this, "F L I X", 15, Ui.WHITE, Ui.BOLD);
        flix.setLetterSpacing(0.35f);
        center.addView(flix);
        TextView tag = Ui.text(this, "Movies & Series from Circle FTP", 13, Ui.MUTED, Ui.NORMAL);
        tag.setPadding(0, Ui.dp(10), 0, 0);
        center.addView(tag);
        root.addView(center, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));

        LinearLayout credit = Ui.vbox(this);
        credit.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView by = Ui.text(this, "DEVELOPED BY", 10.5f, Ui.MUTED, Ui.BOLD);
        by.setLetterSpacing(0.25f);
        credit.addView(by);
        TextView dev = Ui.text(this, "Md Mishkatullah", 20, Ui.WHITE, Ui.BOLD);
        dev.setPadding(0, Ui.dp(6), 0, Ui.dp(2));
        credit.addView(dev);
        TextView org = Ui.text(this, "FutureGen Academy", 14, Ui.RED, Ui.BOLD);
        org.setLetterSpacing(0.04f);
        credit.addView(org);
        FrameLayout.LayoutParams cp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cp.bottomMargin = Ui.dp(56);
        root.addView(credit, cp);
        setContentView(root);

        mark.setScaleX(0.3f);
        mark.setScaleY(0.3f);
        mark.setAlpha(0f);
        mark.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(700).setInterpolator(new OvershootInterpolator(1.6f)).start();
        for (View v : new View[]{name, flix, tag}) {
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(18));
            v.animate().alpha(1f).translationY(0).setStartDelay(380).setDuration(600).setInterpolator(new DecelerateInterpolator()).start();
        }
        credit.setAlpha(0f);
        credit.setTranslationY(Ui.dp(24));
        credit.animate().alpha(1f).translationY(0).setStartDelay(800).setDuration(700).start();
        glow.setAlpha(0f);
        glow.animate().alpha(1f).setDuration(1400).start();

        root.setOnClickListener(v -> go());
        root.postDelayed(this::go, 2600);
    }

    private void go() {
        if (gone || isFinishing()) return;
        gone = true;
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
