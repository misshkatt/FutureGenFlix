package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaFormat;
import android.media.MediaPlayer;
import android.media.TimedText;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Full-screen player on the platform MediaPlayer: audio-track (dual audio) switching, embedded and
 * external subtitles, gestures (brightness, volume, seek, double-tap), speed, aspect, lock,
 * picture-in-picture, sleep timer, resume and auto next episode.
 */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {

    // ---------------------------------------------------------------- launching

    public static void start(Activity a, Post post, JSONArray playlist, int index) {
        if (Store.get().bool("external", false)) {
            JSONObject it = playlist.optJSONObject(index);
            openExternal(a, it.optString("url"), it.optString("title"));
            return;
        }
        Intent i = new Intent(a, PlayerActivity.class);
        if (post != null) i.putExtra("post", post.brief().toString());
        i.putExtra("playlist", playlist.toString());
        i.putExtra("index", index);
        a.startActivity(i);
    }

    public static void playSingle(Activity a, String url, String title, String label) {
        playFolder(a, new String[]{url}, new String[]{title}, label, 0);
    }

    /** Plays one file of a folder; the other videos of the folder become "next episode". */
    public static void playFolder(Activity a, String[] urls, String[] titles, String label, int index) {
        JSONArray pl = new JSONArray();
        try {
            for (int i = 0; i < urls.length; i++) {
                JSONObject it = new JSONObject();
                it.put("url", urls[i]);
                it.put("title", titles[i]);
                it.put("label", urls.length > 1 ? (i + 1) + " / " + urls.length : (label == null ? "" : label));
                it.put("key", "f:" + urls[i]);
                pl.put(it);
            }
        } catch (Exception ignored) {
        }
        start(a, null, pl, index);
    }

    public static void openExternal(Activity a, String url, String title) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse(Api.fixUrl(url)), "video/*");
            i.putExtra("title", title);
            a.startActivity(Intent.createChooser(i, "Open with (VLC / MX Player)"));
        } catch (Exception e) {
            Ui.toast(a, "No external video player found. Install VLC or MX Player.");
        }
    }

    // ---------------------------------------------------------------- state

    private final Handler h = new Handler(Looper.getMainLooper());
    private JSONObject postBrief;
    private JSONArray playlist;
    private int index;
    private String url, title, label, key;

    private MediaPlayer mp;
    private boolean prepared, wantPlay = true, locked, userSeeking, controlsShown, inPip;
    private long resumePos, duration;
    private int videoW, videoH, aspect, ticks;
    private float speed = 1f;
    private List<Srt.Cue> cues;
    private final List<Api.Entry> extSubs = new ArrayList<>();
    private long sleepAt;

    private FrameLayout root, controls;
    private SurfaceView surface;
    private TextView tvTitle, tvLabel, tvPos, tvDur, tvCenter, tvSubtitle, tvAspect, tvSpeed, tvNext;
    private ImageView btnPlay, lockBadge;
    private LinearLayout nextBtn;
    private SeekBar seek;
    private ProgressBar spinner;
    private AudioManager am;
    private GestureDetector gd;

    // gestures
    private static final int G_NONE = 0, G_BRIGHT = 1, G_VOL = 2, G_SEEK = 3;
    private int gMode;
    private float gx, gy, gBright;
    private int gVol;
    private long gPos, gTarget;

    private static final String[] ASPECTS = {"Fit", "Zoom", "Stretch", "16:9", "4:3"};
    private static final float[] SPEEDS = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        try {
            String pb = getIntent().getStringExtra("post");
            postBrief = pb == null ? null : new JSONObject(pb);
            playlist = new JSONArray(getIntent().getStringExtra("playlist"));
        } catch (Exception e) {
            finish();
            return;
        }
        index = getIntent().getIntExtra("index", 0);
        aspect = Store.get().integer("aspect", 0);
        buildUi();
        hideSystemUi();
        loadItem(index);
        surface.getHolder().addCallback(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            String pb = intent.getStringExtra("post");
            JSONArray pl = new JSONArray(intent.getStringExtra("playlist"));
            saveProgress();
            release();
            postBrief = pb == null ? null : new JSONObject(pb);
            playlist = pl;
            wantPlay = true;
            loadItem(intent.getIntExtra("index", 0));
            if (surface.getHolder().getSurface() != null && surface.getHolder().getSurface().isValid()) initPlayer();
        } catch (Exception ignored) {
        }
    }

    private void loadItem(int i) {
        index = Math.max(0, Math.min(i, playlist.length() - 1));
        JSONObject it = playlist.optJSONObject(index);
        url = it.optString("url");
        title = it.optString("title");
        label = it.optString("label");
        key = it.optString("key");
        resumePos = Store.get().position(key);
        tvTitle.setText(title);
        tvLabel.setText(label);
        tvLabel.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        nextBtn.setVisibility(index + 1 < playlist.length() ? View.VISIBLE : View.GONE);
        cues = null;
        extSubs.clear();
        tvSubtitle.setText("");
        tvSubtitle.setVisibility(View.GONE);
        findSubtitleFiles();
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        surface = new SurfaceView(this);
        root.addView(surface, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));

        tvSubtitle = Ui.text(this, "", subtitleSize(), Ui.WHITE, Ui.MEDIUM);
        tvSubtitle.setGravity(Gravity.CENTER);
        tvSubtitle.setShadowLayer(6, 0, 2, 0xFF000000);
        tvSubtitle.setBackground(Ui.round(0x66000000, 6));
        tvSubtitle.setPadding(Ui.dp(10), Ui.dp(3), Ui.dp(10), Ui.dp(3));
        tvSubtitle.setVisibility(View.GONE);
        FrameLayout.LayoutParams sp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        sp.setMargins(Ui.dp(40), 0, Ui.dp(40), Ui.dp(34));
        root.addView(tvSubtitle, sp);

        spinner = new ProgressBar(this);
        spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.RED));
        root.addView(spinner, Ui.flp(Ui.dp(56), Ui.dp(56), Gravity.CENTER));

        tvCenter = Ui.text(this, "", 17, Ui.WHITE, Ui.BOLD);
        tvCenter.setGravity(Gravity.CENTER);
        tvCenter.setBackground(Ui.round(0xB3000000, 14));
        tvCenter.setPadding(Ui.dp(18), Ui.dp(12), Ui.dp(18), Ui.dp(12));
        tvCenter.setVisibility(View.GONE);
        tvCenter.setCompoundDrawablePadding(Ui.dp(10));
        FrameLayout.LayoutParams cp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER);
        cp.bottomMargin = Ui.dp(110);
        root.addView(tvCenter, cp);

        controls = new FrameLayout(this);
        root.addView(controls, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        buildControls();

        lockBadge = Ui.iconButton(this, Icon.LOCK, Ui.WHITE, 52, 13, v -> {
            locked = false;
            lockBadge.setVisibility(View.GONE);
            showControls();
            Ui.toast(this, "Screen unlocked");
        });
        lockBadge.setBackground(Ui.ripple(Ui.oval(0x99000000), 26));
        lockBadge.setVisibility(View.GONE);
        FrameLayout.LayoutParams lp = Ui.flp(Ui.dp(52), Ui.dp(52), Gravity.START | Gravity.CENTER_VERTICAL);
        lp.leftMargin = Ui.dp(34);
        root.addView(lockBadge, lp);

        gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (locked) {
                    lockBadge.setVisibility(View.VISIBLE);
                    h.removeCallbacks(hideLock);
                    h.postDelayed(hideLock, 2500);
                } else if (controlsShown) hideControls(); else showControls();
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                if (locked || !prepared) return true;
                float w = root.getWidth();
                if (e.getX() < w / 3) skip(-10000);
                else if (e.getX() > w * 2 / 3) skip(10000);
                else togglePlay();
                return true;
            }
        });
        root.setOnTouchListener((v, e) -> {
            onGesture(e);
            gd.onTouchEvent(e);
            return true;
        });
        root.addOnLayoutChangeListener((v, l, t, r, bt, ol, ot, or, ob) -> {
            if (r - l != or - ol || bt - t != ob - ot) layoutVideo();
        });
        setContentView(root);
    }

    private void buildControls() {
        View top = new View(this);
        top.setBackground(Ui.vgrad(0xCC000000, 0x00000000));
        controls.addView(top, Ui.flp(Ui.MATCH, Ui.dp(120), Gravity.TOP));
        View bottom = new View(this);
        bottom.setBackground(Ui.vgrad(0x00000000, 0xE6000000));
        controls.addView(bottom, Ui.flp(Ui.MATCH, Ui.dp(170), Gravity.BOTTOM));

        // top bar
        LinearLayout tb = Ui.hbox(this);
        tb.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), 0);
        tb.addView(Ui.iconButton(this, Icon.BACK, Ui.WHITE, 46, 11, v -> finish()));
        LinearLayout tt = Ui.vbox(this);
        tt.setPadding(Ui.dp(6), 0, Ui.dp(8), 0);
        tvTitle = Ui.text(this, "", 16.5f, Ui.WHITE, Ui.BOLD);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        tt.addView(tvTitle);
        tvLabel = Ui.text(this, "", 12.5f, Ui.SUB, Ui.NORMAL);
        tvLabel.setSingleLine(true);
        tvLabel.setEllipsize(TextUtils.TruncateAt.END);
        tt.addView(tvLabel);
        tb.addView(tt, Ui.lp(0, Ui.WRAP, 1));
        tb.addView(Ui.iconButton(this, Icon.AUDIO, Ui.WHITE, 46, 11, v -> showAudio()));
        tb.addView(Ui.iconButton(this, Icon.SUBS, Ui.WHITE, 46, 11, v -> showSubtitles()));
        if (Build.VERSION.SDK_INT >= 26) tb.addView(Ui.iconButton(this, Icon.PIP, Ui.WHITE, 46, 11, v -> enterPip()));
        tb.addView(Ui.iconButton(this, Icon.MORE, Ui.WHITE, 46, 11, v -> showMore()));
        controls.addView(tb, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));

        // center
        LinearLayout center = Ui.hbox(this);
        center.setGravity(Gravity.CENTER);
        center.addView(Ui.iconButton(this, Icon.REW, Ui.WHITE, 60, 12, v -> skip(-10000)));
        btnPlay = Ui.iconButton(this, Icon.PAUSE, Ui.WHITE, 78, 18, v -> togglePlay());
        btnPlay.setBackground(Ui.ripple(Ui.oval(0x40000000), 39));
        center.addView(btnPlay, Ui.lpm(Ui.dp(78), Ui.dp(78), Ui.dp(44), 0, Ui.dp(44), 0));
        center.addView(Ui.iconButton(this, Icon.FWD, Ui.WHITE, 60, 12, v -> skip(10000)));
        controls.addView(center, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));

        // bottom: seekbar + labelled buttons
        LinearLayout bb = Ui.vbox(this);
        bb.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(10));
        LinearLayout sr = Ui.hbox(this);
        tvPos = Ui.text(this, "00:00", 12.5f, Ui.WHITE, Ui.MEDIUM);
        sr.addView(tvPos);
        seek = new SeekBar(this);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.RED));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.RED));
        seek.setSecondaryProgressTintList(android.content.res.ColorStateList.valueOf(0x88FFFFFF));
        seek.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0x55FFFFFF));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) tvPos.setText(Ui.time(p));
            }

            @Override public void onStartTrackingTouch(SeekBar s) {
                userSeeking = true;
                h.removeCallbacks(autoHide);
            }

            @Override public void onStopTrackingTouch(SeekBar s) {
                userSeeking = false;
                if (prepared) mp.seekTo(s.getProgress());
                scheduleHide();
            }
        });
        sr.addView(seek, Ui.lp(0, Ui.WRAP, 1));
        tvDur = Ui.text(this, "00:00", 12.5f, Ui.WHITE, Ui.MEDIUM);
        sr.addView(tvDur);
        bb.addView(sr);

        LinearLayout btns = Ui.hbox(this);
        btns.setGravity(Gravity.CENTER);
        btns.addView(barButton(Icon.LOCK, "Lock", v -> lock()));
        LinearLayout asp = barButton(Icon.ASPECT, ASPECTS[aspect], v -> cycleAspect());
        tvAspect = (TextView) asp.getChildAt(1);
        btns.addView(asp);
        LinearLayout spd = barButton(Icon.SPEED, "Speed (1x)", v -> showSpeed());
        tvSpeed = (TextView) spd.getChildAt(1);
        btns.addView(spd);
        btns.addView(barButton(Icon.AUDIO, "Audio & Subtitles", v -> showAudio()));
        nextBtn = barButton(Icon.NEXT, "Next Episode", v -> playNext());
        tvNext = (TextView) nextBtn.getChildAt(1);
        btns.addView(nextBtn);
        bb.addView(btns);
        controls.addView(bb, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        controlsShown = true;
    }

    private LinearLayout barButton(int icon, String label, View.OnClickListener l) {
        LinearLayout b = Ui.hbox(this);
        b.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
        b.addView(Ui.icon(this, icon, Ui.WHITE, 22, 0));
        TextView t = Ui.text(this, label, 13, Ui.WHITE, Ui.MEDIUM);
        t.setPadding(Ui.dp(7), 0, 0, 0);
        t.setSingleLine(true);
        b.addView(t);
        b.setBackground(Ui.ripple(null, 18));
        b.setOnClickListener(l);
        return b;
    }

    private final Runnable autoHide = this::hideControls;
    private final Runnable hideLock = () -> lockBadge.setVisibility(View.GONE);
    private final Runnable hideCenter = () -> tvCenter.setVisibility(View.GONE);

    private void showControls() {
        if (inPip || locked) return;
        controlsShown = true;
        controls.setVisibility(View.VISIBLE);
        controls.animate().alpha(1f).setDuration(180).start();
        scheduleHide();
    }

    private void hideControls() {
        controlsShown = false;
        h.removeCallbacks(autoHide);
        controls.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            if (!controlsShown) controls.setVisibility(View.GONE);
        }).start();
        hideSystemUi();
    }

    private void scheduleHide() {
        h.removeCallbacks(autoHide);
        if (prepared && mp != null && mp.isPlaying()) h.postDelayed(autoHide, 4000);
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    private void flash(int icon, String text) {
        Icon ic = new Icon(icon, Ui.WHITE, 26);
        ic.setBounds(0, 0, Ui.dp(26), Ui.dp(26));
        tvCenter.setCompoundDrawables(ic, null, null, null);
        tvCenter.setText(text);
        tvCenter.setVisibility(View.VISIBLE);
        h.removeCallbacks(hideCenter);
        h.postDelayed(hideCenter, 900);
    }

    // ---------------------------------------------------------------- player

    @Override public void surfaceCreated(SurfaceHolder holder) {
        if (mp == null) initPlayer(); else mp.setDisplay(holder);
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int hh) { }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        saveProgress();
        if (mp != null) {
            resumePos = prepared ? mp.getCurrentPosition() : resumePos;
        }
        release();
    }

    private void initPlayer() {
        prepared = false;
        spinner.setVisibility(View.VISIBLE);
        mp = new MediaPlayer();
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", "FutureGenFlix/1.0 (Android)");
            mp.setDataSource(this, Uri.parse(Api.fixUrl(url)), headers);
            mp.setDisplay(surface.getHolder());
            mp.setScreenOnWhilePlaying(true);
            mp.setOnPreparedListener(this::onPrepared);
            mp.setOnVideoSizeChangedListener((p, w, hh) -> {
                videoW = w;
                videoH = hh;
                layoutVideo();
            });
            mp.setOnBufferingUpdateListener((p, pct) -> seek.setSecondaryProgress((int) (duration * pct / 100)));
            mp.setOnInfoListener((p, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) spinner.setVisibility(View.VISIBLE);
                else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END || what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)
                    spinner.setVisibility(View.GONE);
                return false;
            });
            mp.setOnTimedTextListener(this::onTimedText);
            mp.setOnCompletionListener(p -> onCompleted());
            mp.setOnErrorListener((p, what, extra) -> {
                onPlayError(what, extra);
                return true;
            });
            mp.prepareAsync();
        } catch (Exception e) {
            onPlayError(-1, 0);
        }
    }

    private void onPrepared(MediaPlayer p) {
        prepared = true;
        spinner.setVisibility(View.GONE);
        duration = p.getDuration();
        seek.setMax((int) Math.max(0, duration));
        tvDur.setText(Ui.time(duration));
        if (resumePos > 5000 && (duration <= 0 || resumePos < duration - 8000)) {
            p.seekTo((int) resumePos);
            if (ticks == 0) Ui.toast(this, "Resumed from " + Ui.time(resumePos));
        }
        applyPreferredAudio();
        if (wantPlay) {
            p.start();
            if (speed != 1f) applySpeed(speed);
        }
        updatePlayIcon();
        showControls();
        h.removeCallbacks(tick);
        h.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp != null && prepared) {
                long pos = mp.getCurrentPosition();
                if (!userSeeking) {
                    seek.setProgress((int) pos);
                    tvPos.setText(Ui.time(pos));
                }
                if (cues != null) {
                    String s = Srt.at(cues, pos);
                    tvSubtitle.setText(s);
                    tvSubtitle.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
                }
                if (++ticks % 20 == 0) saveProgress();
                if (sleepAt > 0 && System.currentTimeMillis() > sleepAt) {
                    sleepAt = 0;
                    if (mp.isPlaying()) togglePlay();
                    Ui.toast(PlayerActivity.this, "Sleep timer: playback paused");
                }
            }
            h.postDelayed(this, 250);
        }
    };

    private void onTimedText(MediaPlayer p, TimedText t) {
        if (cues != null) return;
        String s = t == null || t.getText() == null ? "" : t.getText().trim();
        tvSubtitle.setText(s);
        tvSubtitle.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void onCompleted() {
        if (mp != null && prepared) {
            Store.get().saveProgress(key, meta(), duration, duration);
        }
        if (index + 1 < playlist.length() && Store.get().bool("autonext", true)) {
            flash(Icon.NEXT, "Playing next episode");
            h.postDelayed(this::playNext, 1200);
        } else {
            updatePlayIcon();
            showControls();
        }
    }

    private void onPlayError(int what, int extra) {
        spinner.setVisibility(View.GONE);
        if (isFinishing()) return;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Can't play this video")
                .setMessage("This file could not be played by the built-in player (format/codec not supported by your phone, "
                        + "or the Circle server is not reachable).\n\nTry opening it in VLC or MX Player.\n\nError: " + what + "/" + extra)
                .setPositiveButton("Open in VLC / MX", (d, w) -> {
                    openExternal(this, url, title);
                    finish();
                })
                .setNeutralButton("Retry", (d, w) -> {
                    release();
                    initPlayer();
                })
                .setNegativeButton("Close", (d, w) -> finish())
                .setCancelable(false)
                .show();
    }

    private void release() {
        h.removeCallbacks(tick);
        if (mp != null) {
            try { mp.release(); } catch (Exception ignored) { }
            mp = null;
        }
        prepared = false;
    }

    private JSONObject meta() {
        JSONObject m = new JSONObject();
        try {
            JSONObject it = playlist.optJSONObject(index);
            m.put("title", title);
            m.put("label", label);
            m.put("url", url);
            m.put("season", it.optInt("season"));
            m.put("episode", it.optInt("episode"));
            if (postBrief != null) {
                m.put("postId", postBrief.optString("id"));
                m.put("image", postBrief.optString("image", postBrief.optString("imageSm")));
                m.put("post", postBrief);
            } else {
                m.put("postId", key);
            }
        } catch (Exception ignored) {
        }
        return m;
    }

    private void saveProgress() {
        if (mp == null || !prepared || duration <= 0) return;
        try {
            Store.get().saveProgress(key, meta(), mp.getCurrentPosition(), duration);
        } catch (Exception ignored) {
        }
    }

    private void togglePlay() {
        if (mp == null || !prepared) return;
        if (mp.isPlaying()) {
            mp.pause();
            wantPlay = false;
            saveProgress();
            h.removeCallbacks(autoHide);
        } else {
            mp.start();
            wantPlay = true;
            scheduleHide();
        }
        updatePlayIcon();
    }

    private void updatePlayIcon() {
        boolean playing = mp != null && prepared && mp.isPlaying();
        btnPlay.setImageDrawable(new Icon(playing ? Icon.PAUSE : Icon.PLAY, Ui.WHITE));
    }

    private void skip(long ms) {
        if (mp == null || !prepared) return;
        long t = Math.max(0, Math.min(duration, mp.getCurrentPosition() + ms));
        mp.seekTo((int) t);
        flash(ms < 0 ? Icon.REW : Icon.FWD, (ms < 0 ? "- " : "+ ") + Math.abs(ms / 1000) + "s");
    }

    private void playNext() {
        if (index + 1 >= playlist.length()) return;
        saveProgress();
        release();
        loadItem(index + 1);
        wantPlay = true;
        resumePos = Store.get().position(key);
        initPlayer();
    }

    // ---------------------------------------------------------------- video layout

    private void layoutVideo() {
        int W = root.getWidth(), H = root.getHeight();
        if (W == 0 || H == 0 || videoW == 0 || videoH == 0) return;
        float vr = videoW / (float) videoH;
        if (aspect == 3) vr = 16f / 9f;
        if (aspect == 4) vr = 4f / 3f;
        int w, hgt;
        if (aspect == 2) {
            w = W;
            hgt = H;
        } else if (aspect == 1) {
            if (W / (float) H > vr) { w = W; hgt = Math.round(W / vr); } else { hgt = H; w = Math.round(H * vr); }
        } else {
            if (W / (float) H > vr) { hgt = H; w = Math.round(H * vr); } else { w = W; hgt = Math.round(W / vr); }
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surface.getLayoutParams();
        lp.width = w;
        lp.height = hgt;
        lp.gravity = Gravity.CENTER;
        surface.setLayoutParams(lp);
    }

    private void cycleAspect() {
        aspect = (aspect + 1) % ASPECTS.length;
        Store.get().put("aspect", aspect);
        tvAspect.setText(ASPECTS[aspect]);
        layoutVideo();
        flash(Icon.ASPECT, ASPECTS[aspect]);
        scheduleHide();
    }

    private void lock() {
        locked = true;
        hideControls();
        lockBadge.setVisibility(View.VISIBLE);
        h.postDelayed(hideLock, 2500);
        Ui.toast(this, "Screen locked — tap the lock to unlock");
    }

    // ---------------------------------------------------------------- tracks

    private static final Map<String, String> LANGS = new HashMap<>();

    static {
        String[] m = {"ben", "Bengali", "bn", "Bengali", "bng", "Bengali", "hin", "Hindi", "hi", "Hindi", "eng", "English", "en", "English",
                "tam", "Tamil", "ta", "Tamil", "tel", "Telugu", "te", "Telugu", "mal", "Malayalam", "ml", "Malayalam",
                "kan", "Kannada", "kn", "Kannada", "urd", "Urdu", "ur", "Urdu", "jpn", "Japanese", "ja", "Japanese",
                "kor", "Korean", "ko", "Korean", "chi", "Chinese", "zho", "Chinese", "zh", "Chinese", "spa", "Spanish",
                "es", "Spanish", "fre", "French", "fra", "French", "fr", "French", "ger", "German", "deu", "German",
                "de", "German", "ara", "Arabic", "ar", "Arabic", "rus", "Russian", "ru", "Russian", "ita", "Italian",
                "it", "Italian", "por", "Portuguese", "pt", "Portuguese", "tur", "Turkish", "tr", "Turkish",
                "ind", "Indonesian", "id", "Indonesian", "tha", "Thai", "th", "Thai", "pan", "Punjabi", "pa", "Punjabi",
                "mar", "Marathi", "mr", "Marathi", "guj", "Gujarati", "gu", "Gujarati"};
        for (int i = 0; i < m.length; i += 2) LANGS.put(m[i], m[i + 1]);
    }

    static String langName(String code) {
        if (code == null) return "Unknown";
        String c = code.trim().toLowerCase(Locale.US);
        if (c.isEmpty() || c.equals("und") || c.equals("unknown")) return "Unknown";
        if (LANGS.containsKey(c)) return LANGS.get(c);
        try {
            String n = new Locale(c).getDisplayLanguage(Locale.ENGLISH);
            if (n != null && !n.isEmpty() && !n.equalsIgnoreCase(c)) return n;
        } catch (Exception ignored) {
        }
        return code;
    }

    private static String fmtInfo(MediaPlayer.TrackInfo t) {
        if (Build.VERSION.SDK_INT < 19) return "";
        try {
            MediaFormat f = t.getFormat();
            if (f == null) return "";
            StringBuilder b = new StringBuilder();
            if (f.containsKey(MediaFormat.KEY_MIME)) {
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null) {
                    String s = mime.substring(mime.indexOf('/') + 1).toUpperCase(Locale.US);
                    if (s.startsWith("MP4A")) s = "AAC";
                    if (s.equals("EAC3")) s = "E-AC3";
                    if (s.contains("SUBRIP") || s.contains("3GPP")) s = "SRT";
                    b.append(s);
                }
            }
            if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                int ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                if (b.length() > 0) b.append(" ");
                b.append(ch == 6 ? "5.1" : ch == 8 ? "7.1" : ch == 2 ? "Stereo" : ch == 1 ? "Mono" : ch + "ch");
            }
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void showAudio() {
        if (mp == null || !prepared) {
            Ui.toast(this, "Please wait, video is loading...");
            return;
        }
        MediaPlayer.TrackInfo[] tr;
        try { tr = mp.getTrackInfo(); } catch (Exception e) { tr = new MediaPlayer.TrackInfo[0]; }
        final List<Integer> idx = new ArrayList<>();
        final List<String> langs = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int sel = -1, cur = -1;
        try { cur = mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO); } catch (Exception ignored) { }
        for (int i = 0; i < tr.length; i++) {
            if (tr[i].getTrackType() != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) continue;
            String info = fmtInfo(tr[i]);
            langs.add(tr[i].getLanguage());
            labels.add("Audio " + (idx.size() + 1) + "  —  " + langName(tr[i].getLanguage()) + (info.isEmpty() ? "" : "   (" + info + ")"));
            if (i == cur) sel = idx.size();
            idx.add(i);
        }
        if (labels.isEmpty()) {
            Ui.toast(this, "No switchable audio tracks found in this file");
            return;
        }
        if (sel < 0) sel = 0;
        final int audioCount = labels.size();
        labels.add("Subtitles...");
        h.removeCallbacks(autoHide);
        Ui.sheet(this, audioCount > 1 ? "Audio (" + audioCount + " languages)" : "Audio", labels, sel, i -> {
            if (i >= audioCount) {
                showSubtitles();
                return;
            }
            try {
                long pos = mp.getCurrentPosition();
                mp.selectTrack(idx.get(i));
                mp.seekTo((int) pos);
                Store.get().put("lastAudio", langName(langs.get(i)));
                flash(Icon.AUDIO, langName(langs.get(i)));
            } catch (Exception e) {
                Ui.toast(this, "Could not switch audio on this device. Try VLC / MX Player.");
            }
            scheduleHide();
        });
    }

    /** Picks the user's preferred language track when a file has several (dual audio). */
    private void applyPreferredAudio() {
        String pref = Store.get().str("audioLang", "last");
        if (pref.equals("default")) return;
        if (pref.equals("last")) pref = Store.get().str("lastAudio", "");
        if (pref.isEmpty()) return;
        try {
            MediaPlayer.TrackInfo[] tr = mp.getTrackInfo();
            int cur = mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO);
            int count = 0;
            for (MediaPlayer.TrackInfo t : tr) if (t.getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO) count++;
            if (count < 2) return;
            for (int i = 0; i < tr.length; i++) {
                if (tr[i].getTrackType() == MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO
                        && langName(tr[i].getLanguage()).equalsIgnoreCase(pref)) {
                    if (i != cur) mp.selectTrack(i);
                    return;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void findSubtitleFiles() {
        final String u = url;
        if (u == null || !u.contains("/")) return;
        final String dir = u.substring(0, u.lastIndexOf('/') + 1);
        App.async(this, () -> Api.listDir(dir), list -> {
            if (!u.equals(url)) return;
            extSubs.clear();
            for (Api.Entry e : list) if (!e.folder && Api.isSubtitle(e.name)) extSubs.add(e);
        }, null);
    }

    private void showSubtitles() {
        if (mp == null || !prepared) {
            Ui.toast(this, "Please wait, video is loading...");
            return;
        }
        MediaPlayer.TrackInfo[] tr;
        try { tr = mp.getTrackInfo(); } catch (Exception e) { tr = new MediaPlayer.TrackInfo[0]; }
        final List<Integer> emb = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        labels.add("Off");
        int sel = 0, cur = -1;
        try { cur = mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT); } catch (Exception ignored) { }
        boolean anyOn = tvSubtitle.getVisibility() == View.VISIBLE || cues != null || cur >= 0;
        for (int i = 0; i < tr.length; i++) {
            int t = tr[i].getTrackType();
            if (t != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT && t != MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_SUBTITLE) continue;
            String info = fmtInfo(tr[i]);
            labels.add("Built-in: " + langName(tr[i].getLanguage()) + (info.isEmpty() ? "" : "  (" + info + ")"));
            if (i == cur && cues == null) sel = labels.size() - 1;
            emb.add(i);
        }
        final int embCount = emb.size();
        for (Api.Entry e : extSubs) labels.add("File: " + e.name);
        if (!anyOn) sel = 0;
        if (labels.size() == 1) labels.add("(No subtitles found for this video)");
        h.removeCallbacks(autoHide);
        Ui.sheet(this, "Subtitles", labels, sel, i -> {
            if (i == 0) {
                subtitlesOff();
            } else if (i <= embCount) {
                subtitlesOff();
                try {
                    mp.selectTrack(emb.get(i - 1));
                    flash(Icon.SUBS, "Subtitles on");
                } catch (Exception e) {
                    Ui.toast(this, "This subtitle format is not supported here");
                }
            } else if (i - 1 - embCount < extSubs.size()) {
                loadExternalSub(extSubs.get(i - 1 - embCount));
            }
            scheduleHide();
        });
    }

    private void subtitlesOff() {
        cues = null;
        tvSubtitle.setText("");
        tvSubtitle.setVisibility(View.GONE);
        try {
            int cur = mp.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT);
            if (cur >= 0) mp.deselectTrack(cur);
        } catch (Exception ignored) {
        }
    }

    private void loadExternalSub(final Api.Entry e) {
        flash(Icon.SUBS, "Loading subtitle...");
        App.async(this, () -> Srt.parse(Api.text(e.url)), list -> {
            subtitlesOff();
            if (list.isEmpty()) {
                Ui.toast(this, "Subtitle file is empty or unsupported");
                return;
            }
            cues = list;
            flash(Icon.SUBS, "Subtitles on");
        }, err -> Ui.toast(this, "Could not load subtitle"));
    }

    private float subtitleSize() {
        int s = Store.get().integer("subSize", 1);
        return s == 0 ? 15 : s == 2 ? 23 : s == 3 ? 27 : 19;
    }

    // ---------------------------------------------------------------- speed / more

    private void showSpeed() {
        List<String> labels = new ArrayList<>();
        int sel = 2;
        for (int i = 0; i < SPEEDS.length; i++) {
            labels.add(SPEEDS[i] == 1f ? "Normal (1x)" : trim(SPEEDS[i]) + "x");
            if (SPEEDS[i] == speed) sel = i;
        }
        h.removeCallbacks(autoHide);
        Ui.sheet(this, "Playback speed", labels, sel, i -> {
            applySpeed(SPEEDS[i]);
            scheduleHide();
        });
    }

    private static String trim(float f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    private void applySpeed(float s) {
        speed = s;
        tvSpeed.setText("Speed (" + trim(s) + "x)");
        if (mp == null || !prepared || Build.VERSION.SDK_INT < 23) return;
        try {
            boolean playing = mp.isPlaying();
            mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(s));
            if (!playing) mp.pause();
            updatePlayIcon();
        } catch (Exception e) {
            Ui.toast(this, "Speed change not supported for this file");
        }
    }

    private void showMore() {
        List<String> labels = new ArrayList<>();
        labels.add("Open in VLC / MX Player");
        labels.add("Download this video");
        labels.add("Sleep timer" + (sleepAt > 0 ? "  (" + Math.max(1, (sleepAt - System.currentTimeMillis()) / 60000) + " min left)" : ""));
        labels.add("Subtitle size");
        labels.add("Rotate screen");
        h.removeCallbacks(autoHide);
        Ui.sheet(this, "More", labels, -1, i -> {
            if (i == 0) {
                if (mp != null && prepared && mp.isPlaying()) togglePlay();
                openExternal(this, url, title);
            } else if (i == 1) {
                DetailActivity.download(this, url, title);
            } else if (i == 2) {
                showSleep();
            } else if (i == 3) {
                List<String> s = new ArrayList<>();
                s.add("Small");
                s.add("Medium");
                s.add("Large");
                s.add("Extra large");
                Ui.sheet(this, "Subtitle size", s, Store.get().integer("subSize", 1), k -> {
                    Store.get().put("subSize", k);
                    tvSubtitle.setTextSize(subtitleSize());
                });
            } else if (i == 4) {
                boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
                setRequestedOrientation(land ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            }
            scheduleHide();
        });
    }

    private void showSleep() {
        List<String> s = new ArrayList<>();
        final int[] mins = {0, 15, 30, 45, 60, 90};
        for (int m : mins) s.add(m == 0 ? "Off" : m + " minutes");
        Ui.sheet(this, "Sleep timer", s, -1, i -> {
            sleepAt = mins[i] == 0 ? 0 : System.currentTimeMillis() + mins[i] * 60000L;
            Ui.toast(this, mins[i] == 0 ? "Sleep timer off" : "Playback will pause in " + mins[i] + " minutes");
        });
    }

    // ---------------------------------------------------------------- gestures

    private void onGesture(MotionEvent e) {
        if (locked || inPip) return;
        int W = root.getWidth(), H = root.getHeight();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                gx = e.getX();
                gy = e.getY();
                gMode = G_NONE;
                float br = getWindow().getAttributes().screenBrightness;
                if (br < 0) {
                    try { br = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS) / 255f; } catch (Exception ex) { br = 0.5f; }
                }
                gBright = br;
                gVol = am.getStreamVolume(AudioManager.STREAM_MUSIC);
                gPos = mp != null && prepared ? mp.getCurrentPosition() : 0;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - gx, dy = e.getY() - gy;
                if (gMode == G_NONE) {
                    if (gy < Ui.dp(60) || gy > H - Ui.dp(40)) return; // leave system gesture edges alone
                    if (Math.abs(dy) > Ui.dp(22) && Math.abs(dy) > Math.abs(dx) * 1.4f) gMode = gx < W / 2f ? G_BRIGHT : G_VOL;
                    else if (Math.abs(dx) > Ui.dp(28) && prepared) gMode = G_SEEK;
                }
                if (gMode == G_BRIGHT) {
                    float b = Math.max(0.02f, Math.min(1f, gBright - dy / (H * 0.8f)));
                    WindowManager.LayoutParams lp = getWindow().getAttributes();
                    lp.screenBrightness = b;
                    getWindow().setAttributes(lp);
                    flash(Icon.SUN, "Brightness  " + Math.round(b * 100) + "%");
                } else if (gMode == G_VOL) {
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int v = Math.max(0, Math.min(max, gVol + Math.round(-dy / (H * 0.7f) * max)));
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0);
                    flash(Icon.VOLUME, "Volume  " + Math.round(v * 100f / max) + "%");
                } else if (gMode == G_SEEK) {
                    long range = Math.min(Math.max(duration, 60000), 240000);
                    gTarget = Math.max(0, Math.min(duration, gPos + (long) (dx / W * range)));
                    long d = gTarget - gPos;
                    flash(d < 0 ? Icon.REW : Icon.FWD, (d < 0 ? "-" : "+") + Ui.time(Math.abs(d)) + "   " + Ui.time(gTarget));
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (gMode == G_SEEK && mp != null && prepared) mp.seekTo((int) gTarget);
                gMode = G_NONE;
                break;
            default: break;
        }
    }

    // ---------------------------------------------------------------- PiP & lifecycle

    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            int w = videoW > 0 ? videoW : 16, hh = videoH > 0 ? videoH : 9;
            float r = w / (float) hh;
            if (r > 2.39f) { w = 239; hh = 100; } else if (r < 0.42f) { w = 42; hh = 100; }
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(w, hh)).build());
        } catch (Exception e) {
            Ui.toast(this, "Picture-in-picture is not available");
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Store.get().bool("autopip", true) && mp != null && prepared && mp.isPlaying()) enterPip();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean pip, Configuration c) {
        super.onPictureInPictureModeChanged(pip, c);
        inPip = pip;
        if (pip) {
            controls.setVisibility(View.GONE);
            tvCenter.setVisibility(View.GONE);
        } else {
            showControls();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        boolean pip = Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode();
        if (!pip && mp != null && prepared && mp.isPlaying()) {
            mp.pause();
            wantPlay = true;
            updatePlayIcon();
        }
        saveProgress();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (mp != null && prepared && wantPlay && !mp.isPlaying()) {
            mp.start();
            updatePlayIcon();
            scheduleHide();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (inPip) finish(); // PiP window was closed
    }

    @Override
    protected void onDestroy() {
        saveProgress();
        release();
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_SPACE:
                togglePlay();
                showControls();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                skip(10000);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                skip(-10000);
                return true;
            default:
                return super.onKeyDown(keyCode, e);
        }
    }
}
