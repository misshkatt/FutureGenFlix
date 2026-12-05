package com.futuregen.flix;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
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
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen player built on the VLC engine (libVLC): plays every format and every audio codec
 * (AC3, E-AC3, DTS...), switches audio tracks (dual audio) and subtitles, audio/subtitle sync,
 * volume boost, gestures, speed, aspect, lock, picture-in-picture, sleep timer, resume and auto next.
 */
public class PlayerActivity extends Activity {

    // ---------------------------------------------------------------- launching

    public static void start(Activity a, Post post, JSONArray playlist, int index) {
        if (Store.get().bool("external", false)) {
            JSONObject it = playlist.optJSONObject(index);
            if (!it.optString("url").startsWith("dm:")) {
                openExternal(a, it.optString("url"), it.optString("title"));
                return;
            }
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

    /** Opens the link in the VLC app (or any installed video player). */
    public static void openExternal(Activity a, String url, String title) {
        if (url == null || url.startsWith("dm:")) {
            Ui.toast(a, "This file is already downloaded — play it here in the app");
            return;
        }
        Uri u = Uri.parse(Api.fixUrl(url));
        Intent vlc = new Intent(Intent.ACTION_VIEW);
        vlc.setPackage("org.videolan.vlc");
        vlc.setDataAndTypeAndNormalize(u, "video/*");
        vlc.putExtra("title", title);
        try {
            a.startActivity(vlc);
            return;
        } catch (Exception ignored) {
            // VLC not installed: fall back to any player
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "video/*");
            i.putExtra("title", title);
            a.startActivity(Intent.createChooser(i, "Open with"));
        } catch (Exception e) {
            new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("No video player found")
                    .setMessage("Install VLC from the Play Store to open videos outside the app.")
                    .setPositiveButton("Get VLC", (d, w) -> {
                        try {
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=org.videolan.vlc")));
                        } catch (Exception ex) {
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=org.videolan.vlc")));
                        }
                    })
                    .setNegativeButton("Close", null).show();
        }
    }

    // ---------------------------------------------------------------- state

    private final Handler h = new Handler(Looper.getMainLooper());
    private JSONObject postBrief;
    private JSONArray playlist;
    private int index;
    private String url, title, label, key;

    private LibVLC vlc;
    private MediaPlayer mp;
    private VLCVideoLayout videoLayout;
    private ParcelFileDescriptor pfd;
    private boolean attached, started, wantPlay = true, locked, userSeeking, controlsShown, inPip, audioApplied, ended;
    private long resumePos, duration;
    private int aspect, ticks, mpVolume = 100;
    private float speed = 1f;
    private final List<Api.Entry> extSubs = new ArrayList<>();
    private long sleepAt;

    private FrameLayout root, controls;
    private TextView tvTitle, tvLabel, tvPos, tvDur, tvCenter, tvAspect, tvSpeed;
    private ImageView btnPlay, lockBadge;
    private LinearLayout nextBtn;
    private SeekBar seek;
    private ProgressBar spinner;
    private AudioManager am;
    private GestureDetector gd;

    private static final int G_NONE = 0, G_BRIGHT = 1, G_VOL = 2, G_SEEK = 3;
    private int gMode;
    private float gx, gy, gBright, gVolLevel;
    private long gPos, gTarget;

    private static final String[] ASPECTS = {"Best fit", "Fit screen", "Fill", "16:9", "4:3", "Original"};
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
        aspect = Store.get().integer("vlcAspect", 0);
        buildUi();
        hideSystemUi();
        createVlc();
        loadItem(index);
    }

    private void createVlc() {
        ArrayList<String> o = new ArrayList<>();
        o.add("--http-reconnect");
        o.add("--network-caching=" + Store.get().integer("cache", 3000));
        o.add("--audio-time-stretch");
        o.add("--avcodec-skiploopfilter=1");
        int s = Store.get().integer("subSize", 1);
        o.add("--freetype-rel-fontsize=" + (s == 0 ? 20 : s == 2 ? 13 : s == 3 ? 10 : 16));
        o.add("--freetype-background-opacity=110");
        o.add("--freetype-outline-thickness=4");
        o.add("--subsdec-encoding=UTF-8");
        vlc = new LibVLC(this, o);
        mp = new MediaPlayer(vlc);
        mp.setEventListener(this::onVlcEvent);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            String pb = intent.getStringExtra("post");
            JSONArray pl = new JSONArray(intent.getStringExtra("playlist"));
            saveProgress();
            postBrief = pb == null ? null : new JSONObject(pb);
            playlist = pl;
            wantPlay = true;
            loadItem(intent.getIntExtra("index", 0));
            if (attached) startItem();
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
        duration = 0;
        audioApplied = false;
        ended = false;
        started = false;
        tvTitle.setText(title);
        tvLabel.setText(label);
        tvLabel.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
        nextBtn.setVisibility(index + 1 < playlist.length() ? View.VISIBLE : View.GONE);
        seek.setProgress(0);
        tvPos.setText("00:00");
        tvDur.setText("00:00");
        extSubs.clear();
        findSubtitleFiles();
    }

    /** Opens the current item in the VLC engine. */
    private void startItem() {
        if (mp == null) return;
        spinner.setVisibility(View.VISIBLE);
        closePfd();
        try {
            Media media;
            if (url.startsWith("dm:")) {
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                pfd = dm.openDownloadedFile(Long.parseLong(url.substring(3)));
                media = new Media(vlc, pfd.getFileDescriptor());
            } else {
                media = new Media(vlc, Uri.parse(Api.fixUrl(url)));
            }
            boolean hw = Store.get().integer("hw", 0) == 0;
            media.setHWDecoderEnabled(hw, false);
            if (resumePos > 5000) media.addOption(":start-time=" + String.format(Locale.US, "%.2f", resumePos / 1000.0));
            mp.setMedia(media);
            media.release();
            mp.play();
            started = true;
            if (!wantPlay) h.postDelayed(() -> { if (mp != null) mp.pause(); }, 600);
            if (resumePos > 5000) Ui.toast(this, "Resumed from " + Ui.time(resumePos));
            applyScale();
            h.removeCallbacks(tick);
            h.post(tick);
        } catch (Exception e) {
            onPlayError();
        }
    }

    private void closePfd() {
        if (pfd != null) {
            try { pfd.close(); } catch (Exception ignored) { }
            pfd = null;
        }
    }

    private void onVlcEvent(MediaPlayer.Event e) {
        if (mp == null) return;
        switch (e.type) {
            case MediaPlayer.Event.Buffering:
                spinner.setVisibility(e.getBuffering() < 100f ? View.VISIBLE : View.GONE);
                break;
            case MediaPlayer.Event.Playing:
                spinner.setVisibility(View.GONE);
                if (speed != 1f) mp.setRate(speed);
                if (mpVolume != 100) mp.setVolume(mpVolume);
                updatePlayIcon();
                scheduleHide();
                if (!audioApplied) h.postDelayed(this::applyPreferredAudio, 700);
                break;
            case MediaPlayer.Event.Paused:
            case MediaPlayer.Event.Stopped:
                updatePlayIcon();
                break;
            case MediaPlayer.Event.LengthChanged:
                duration = e.getLengthChanged();
                seek.setMax((int) Math.max(0, duration));
                tvDur.setText(Ui.time(duration));
                break;
            case MediaPlayer.Event.EndReached:
                onCompleted();
                break;
            case MediaPlayer.Event.EncounteredError:
                onPlayError();
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        videoLayout = new VLCVideoLayout(this);
        root.addView(videoLayout, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));

        spinner = new ProgressBar(this);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(Ui.ACCENT2));
        root.addView(spinner, Ui.flp(Ui.dp(56), Ui.dp(56), Gravity.CENTER));

        tvCenter = Ui.text(this, "", 17, Ui.WHITE, Ui.BOLD);
        tvCenter.setGravity(Gravity.CENTER);
        tvCenter.setBackground(Ui.round(0xCC1B1430, 16));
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
        lockBadge.setBackground(Ui.ripple(Ui.accentGrad(26), 26));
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
                if (locked) return true;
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
        setContentView(root);
    }

    private void buildControls() {
        View top = new View(this);
        top.setBackground(Ui.vgrad(0xCC000000, 0x00000000));
        controls.addView(top, Ui.flp(Ui.MATCH, Ui.dp(120), Gravity.TOP));
        View bottom = new View(this);
        bottom.setBackground(Ui.vgrad(0x00000000, 0xE6000000));
        controls.addView(bottom, Ui.flp(Ui.MATCH, Ui.dp(180), Gravity.BOTTOM));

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

        LinearLayout center = Ui.hbox(this);
        center.setGravity(Gravity.CENTER);
        center.addView(Ui.iconButton(this, Icon.REW, Ui.WHITE, 60, 12, v -> skip(-10000)));
        btnPlay = Ui.iconButton(this, Icon.PAUSE, Ui.WHITE, 76, 20, v -> togglePlay());
        btnPlay.setBackground(Ui.ripple(Ui.grad(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, Ui.ACCENT2, Ui.ACCENT_DARK), 38));
        ((android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.RippleDrawable) btnPlay.getBackground()).getDrawable(0))
                .setShape(android.graphics.drawable.GradientDrawable.OVAL);
        center.addView(btnPlay, Ui.lpm(Ui.dp(76), Ui.dp(76), Ui.dp(44), 0, Ui.dp(44), 0));
        center.addView(Ui.iconButton(this, Icon.FWD, Ui.WHITE, 60, 12, v -> skip(10000)));
        controls.addView(center, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));

        LinearLayout bb = Ui.vbox(this);
        bb.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(10));
        LinearLayout sr = Ui.hbox(this);
        tvPos = Ui.text(this, "00:00", 12.5f, Ui.WHITE, Ui.MEDIUM);
        sr.addView(tvPos);
        seek = new SeekBar(this);
        seek.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT2));
        seek.setThumbTintList(ColorStateList.valueOf(Ui.WHITE));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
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
                if (mp != null) mp.setTime(s.getProgress());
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
        if (mp != null && mp.isPlaying()) h.postDelayed(autoHide, 4000);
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

    // ---------------------------------------------------------------- playback

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (mp != null && started) {
                long pos = mp.getTime();
                if (duration <= 0) {
                    long len = mp.getLength();
                    if (len > 0) {
                        duration = len;
                        seek.setMax((int) len);
                        tvDur.setText(Ui.time(len));
                    }
                }
                if (!userSeeking && pos >= 0) {
                    seek.setProgress((int) pos);
                    tvPos.setText(Ui.time(pos));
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

    private void onCompleted() {
        ended = true;
        if (duration > 0) Store.get().saveProgress(key, meta(), duration, duration);
        if (index + 1 < playlist.length() && Store.get().bool("autonext", true)) {
            flash(Icon.NEXT, "Playing next episode");
            h.postDelayed(this::playNext, 1200);
        } else {
            updatePlayIcon();
            showControls();
        }
    }

    private void onPlayError() {
        spinner.setVisibility(View.GONE);
        if (isFinishing()) return;
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Can't play this video")
                .setMessage("The video could not be opened. Usually this means the Circle server is not reachable "
                        + "right now (check that you are on Circle Network), or the link has moved.\n\n"
                        + "You can retry, switch the decoder in Settings, or open it in the VLC app.")
                .setPositiveButton("Retry", (d, w) -> {
                    resumePos = Math.max(resumePos, mp != null ? mp.getTime() : 0);
                    startItem();
                })
                .setNeutralButton("Open in VLC", (d, w) -> {
                    openExternal(this, url, title);
                    finish();
                })
                .setNegativeButton("Close", (d, w) -> finish())
                .setCancelable(false)
                .show();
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
        if (mp == null || !started || duration <= 0 || ended) return;
        long pos = mp.getTime();
        if (pos > 0) Store.get().saveProgress(key, meta(), pos, duration);
    }

    private void togglePlay() {
        if (mp == null) return;
        if (ended) {
            ended = false;
            resumePos = 0;
            startItem();
            return;
        }
        if (mp.isPlaying()) {
            mp.pause();
            wantPlay = false;
            saveProgress();
            h.removeCallbacks(autoHide);
        } else {
            mp.play();
            wantPlay = true;
            scheduleHide();
        }
        h.postDelayed(this::updatePlayIcon, 150);
    }

    private void updatePlayIcon() {
        boolean playing = mp != null && mp.isPlaying();
        btnPlay.setImageDrawable(new Icon(playing ? Icon.PAUSE : Icon.PLAY, Ui.WHITE));
    }

    private void skip(long ms) {
        if (mp == null) return;
        long t = Math.max(0, mp.getTime() + ms);
        if (duration > 0) t = Math.min(duration - 500, t);
        mp.setTime(t);
        flash(ms < 0 ? Icon.REW : Icon.FWD, (ms < 0 ? "- " : "+ ") + Math.abs(ms / 1000) + "s");
    }

    private void playNext() {
        if (index + 1 >= playlist.length()) return;
        saveProgress();
        loadItem(index + 1);
        wantPlay = true;
        startItem();
    }

    // ---------------------------------------------------------------- aspect & lock

    private void applyScale() {
        if (mp == null) return;
        MediaPlayer.ScaleType[] t = {MediaPlayer.ScaleType.SURFACE_BEST_FIT, MediaPlayer.ScaleType.SURFACE_FIT_SCREEN,
                MediaPlayer.ScaleType.SURFACE_FILL, MediaPlayer.ScaleType.SURFACE_16_9, MediaPlayer.ScaleType.SURFACE_4_3,
                MediaPlayer.ScaleType.SURFACE_ORIGINAL};
        mp.setVideoScale(t[aspect]);
    }

    private void cycleAspect() {
        aspect = (aspect + 1) % ASPECTS.length;
        Store.get().put("vlcAspect", aspect);
        tvAspect.setText(ASPECTS[aspect]);
        applyScale();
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

    private static final String[][] LANG_WORDS = {
            {"Bengali", "bengali", "bangla", "ben", "bn"}, {"Hindi", "hindi", "hin"}, {"English", "english", "eng"},
            {"Tamil", "tamil", "tam"}, {"Telugu", "telugu", "tel"}, {"Japanese", "japanese", "jpn"}, {"Korean", "korean", "kor"}};

    private static boolean matchesLang(String trackName, String pref) {
        String n = trackName.toLowerCase(Locale.US);
        for (String[] l : LANG_WORDS) {
            if (!l[0].equalsIgnoreCase(pref)) continue;
            for (int i = 1; i < l.length; i++) {
                String w = l[i];
                if (w.length() <= 3 ? n.matches(".*\\b" + w + "\\b.*") : n.contains(w)) return true;
            }
        }
        return n.contains(pref.toLowerCase(Locale.US));
    }

    private static String langOf(String trackName) {
        for (String[] l : LANG_WORDS) if (matchesLang(trackName, l[0])) return l[0];
        return "";
    }

    /** Picks the user's preferred language when a file has several audio tracks (dual audio). */
    private void applyPreferredAudio() {
        if (mp == null || audioApplied) return;
        MediaPlayer.TrackDescription[] tr = mp.getAudioTracks();
        if (tr == null || tr.length == 0) {
            if (mp.isPlaying()) h.postDelayed(this::applyPreferredAudio, 1500);
            return;
        }
        audioApplied = true;
        String pref = Store.get().str("audioLang", "last");
        if (pref.equals("default")) return;
        if (pref.equals("last")) pref = Store.get().str("lastAudio", "");
        if (pref.isEmpty()) return;
        int real = 0;
        for (MediaPlayer.TrackDescription t : tr) if (t.id >= 0) real++;
        if (real < 2) return;
        for (MediaPlayer.TrackDescription t : tr) {
            if (t.id >= 0 && t.name != null && matchesLang(t.name, pref)) {
                if (t.id != mp.getAudioTrack()) {
                    mp.setAudioTrack(t.id);
                    flash(Icon.AUDIO, "Audio: " + pref);
                }
                return;
            }
        }
    }

    private void showAudio() {
        if (mp == null) return;
        final MediaPlayer.TrackDescription[] tr = mp.getAudioTracks();
        if (tr == null || tr.length == 0) {
            Ui.toast(this, "Audio tracks are not ready yet, try again in a moment");
            return;
        }
        final List<MediaPlayer.TrackDescription> list = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int cur = mp.getAudioTrack(), sel = -1;
        for (MediaPlayer.TrackDescription t : tr) {
            if (t.id < 0) continue;
            if (t.id == cur) sel = list.size();
            list.add(t);
            labels.add(t.name == null || t.name.isEmpty() ? "Track " + list.size() : t.name);
        }
        final int count = list.size();
        labels.add("Subtitles...");
        labels.add("Audio sync (delay)...");
        h.removeCallbacks(autoHide);
        Ui.sheet(this, count > 1 ? "Audio (" + count + " tracks)" : "Audio", labels, sel, i -> {
            if (i == count) { showSubtitles(); return; }
            if (i == count + 1) { showDelay(true); return; }
            MediaPlayer.TrackDescription t = list.get(i);
            mp.setAudioTrack(t.id);
            String lang = langOf(t.name == null ? "" : t.name);
            if (!lang.isEmpty()) Store.get().put("lastAudio", lang);
            flash(Icon.AUDIO, t.name == null ? "Audio " + (i + 1) : t.name);
            scheduleHide();
        });
    }

    private void findSubtitleFiles() {
        final String u = url;
        if (u == null || u.startsWith("dm:") || !u.contains("/")) return;
        final String dir = u.substring(0, u.lastIndexOf('/') + 1);
        App.async(this, () -> Api.listDir(dir), list -> {
            if (!u.equals(url)) return;
            extSubs.clear();
            for (Api.Entry e : list) if (!e.folder && Api.isSubtitle(e.name)) extSubs.add(e);
        }, null);
    }

    private void showSubtitles() {
        if (mp == null) return;
        MediaPlayer.TrackDescription[] tr = mp.getSpuTracks();
        final List<Integer> ids = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        labels.add("Off");
        ids.add(-1);
        int cur = mp.getSpuTrack(), sel = 0;
        if (tr != null) {
            for (MediaPlayer.TrackDescription t : tr) {
                if (t.id < 0) continue;
                if (t.id == cur) sel = labels.size();
                labels.add(t.name == null || t.name.isEmpty() ? "Subtitle " + labels.size() : t.name);
                ids.add(t.id);
            }
        }
        final int embedded = labels.size();
        for (Api.Entry e : extSubs) labels.add("File: " + e.name);
        labels.add("Subtitle sync (delay)...");
        final int syncIdx = labels.size() - 1;
        h.removeCallbacks(autoHide);
        Ui.sheet(this, "Subtitles", labels, sel, i -> {
            if (i == syncIdx) {
                showDelay(false);
            } else if (i < embedded) {
                mp.setSpuTrack(ids.get(i));
                flash(Icon.SUBS, i == 0 ? "Subtitles off" : "Subtitles on");
            } else {
                Api.Entry e = extSubs.get(i - embedded);
                boolean ok = mp.addSlave(0, Uri.parse(Api.fixUrl(e.url)), true);
                flash(Icon.SUBS, ok ? "Subtitle loaded" : "Could not load subtitle");
            }
            scheduleHide();
        });
    }

    private void showDelay(final boolean audio) {
        final long[] steps = {-5000, -3000, -2000, -1000, -500, -250, 0, 250, 500, 1000, 2000, 3000, 5000};
        long cur = (audio ? mp.getAudioDelay() : mp.getSpuDelay()) / 1000;
        List<String> labels = new ArrayList<>();
        int sel = -1;
        for (int i = 0; i < steps.length; i++) {
            long s = steps[i];
            labels.add(s == 0 ? "No delay (0 ms)" : (s > 0 ? "+" : "") + s + " ms" + (s < 0 ? "  (earlier)" : "  (later)"));
            if (s == cur) sel = i;
        }
        Ui.sheet(this, audio ? "Audio sync" : "Subtitle sync", labels, sel, i -> {
            if (audio) mp.setAudioDelay(steps[i] * 1000); else mp.setSpuDelay(steps[i] * 1000);
            flash(audio ? Icon.AUDIO : Icon.SUBS, (audio ? "Audio " : "Subtitle ") + (steps[i] > 0 ? "+" : "") + steps[i] + " ms");
        });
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
            speed = SPEEDS[i];
            if (mp != null) mp.setRate(speed);
            tvSpeed.setText("Speed (" + trim(speed) + "x)");
            scheduleHide();
        });
    }

    private static String trim(float f) {
        return f == (int) f ? String.valueOf((int) f) : String.valueOf(f);
    }

    private void showMore() {
        List<String> labels = new ArrayList<>();
        labels.add("Open in VLC app");
        labels.add("Download this video");
        labels.add("Sleep timer" + (sleepAt > 0 ? "  (" + Math.max(1, (sleepAt - System.currentTimeMillis()) / 60000) + " min left)" : ""));
        labels.add("Audio sync (delay)");
        labels.add("Subtitle sync (delay)");
        labels.add("Decoder: " + (Store.get().integer("hw", 0) == 0 ? "Hardware (switch to Software)" : "Software (switch to Hardware)"));
        labels.add("Rotate screen");
        h.removeCallbacks(autoHide);
        Ui.sheet(this, "More", labels, -1, i -> {
            if (i == 0) {
                if (mp != null && mp.isPlaying()) togglePlay();
                openExternal(this, url, title);
            } else if (i == 1) {
                if (url.startsWith("dm:")) Ui.toast(this, "Already downloaded");
                else DetailActivity.download(this, url, title);
            } else if (i == 2) {
                showSleep();
            } else if (i == 3) {
                showDelay(true);
            } else if (i == 4) {
                showDelay(false);
            } else if (i == 5) {
                int hw = Store.get().integer("hw", 0) == 0 ? 1 : 0;
                Store.get().put("hw", hw);
                resumePos = mp != null ? mp.getTime() : resumePos;
                startItem();
                Ui.toast(this, hw == 0 ? "Hardware decoder on" : "Software decoder on (use it if video looks broken)");
            } else if (i == 6) {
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

    private float volumeLevel() {
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (cur >= max && mpVolume > 100) return mpVolume;
        return cur * 100f / Math.max(1, max);
    }

    private void setVolumeLevel(float level) {
        boolean boost = Store.get().bool("boost", true);
        level = Math.max(0, Math.min(boost ? 200 : 100, level));
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (level <= 100) {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(level / 100f * max), 0);
            mpVolume = 100;
        } else {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0);
            mpVolume = Math.round(level);
        }
        if (mp != null) mp.setVolume(mpVolume);
        flash(Icon.VOLUME, "Volume  " + Math.round(level) + "%" + (level > 100 ? "  (boost)" : ""));
    }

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
                gVolLevel = volumeLevel();
                gPos = mp != null ? mp.getTime() : 0;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - gx, dy = e.getY() - gy;
                if (gMode == G_NONE) {
                    if (gy < Ui.dp(60) || gy > H - Ui.dp(40)) return;
                    if (Math.abs(dy) > Ui.dp(22) && Math.abs(dy) > Math.abs(dx) * 1.4f) gMode = gx < W / 2f ? G_BRIGHT : G_VOL;
                    else if (Math.abs(dx) > Ui.dp(28) && duration > 0) gMode = G_SEEK;
                }
                if (gMode == G_BRIGHT) {
                    float b = Math.max(0.02f, Math.min(1f, gBright - dy / (H * 0.8f)));
                    WindowManager.LayoutParams lp = getWindow().getAttributes();
                    lp.screenBrightness = b;
                    getWindow().setAttributes(lp);
                    flash(Icon.SUN, "Brightness  " + Math.round(b * 100) + "%");
                } else if (gMode == G_VOL) {
                    setVolumeLevel(gVolLevel - dy / (H * 0.7f) * 100f);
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
                if (gMode == G_SEEK && mp != null) mp.setTime(gTarget);
                gMode = G_NONE;
                break;
            default: break;
        }
    }

    // ---------------------------------------------------------------- PiP & lifecycle

    private void enterPip() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            enterPictureInPictureMode(new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9)).build());
        } catch (Exception e) {
            Ui.toast(this, "Picture-in-picture is not available");
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Store.get().bool("autopip", true) && mp != null && mp.isPlaying()) enterPip();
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
    protected void onStart() {
        super.onStart();
        if (mp == null) return;
        mp.attachViews(videoLayout, null, true, false);
        attached = true;
        startItem();
    }

    @Override
    protected void onPause() {
        super.onPause();
        boolean pip = Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode();
        if (!pip && mp != null && mp.isPlaying()) {
            mp.pause();
            updatePlayIcon();
        }
        saveProgress();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (mp != null && started && wantPlay && !mp.isPlaying() && !ended) {
            mp.play();
            scheduleHide();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveProgress();
        if (mp != null) {
            long t = mp.getTime();
            if (t > 0 && !ended) resumePos = t;
            mp.stop();
            mp.detachViews();
        }
        attached = false;
        started = false;
        h.removeCallbacks(tick);
        if (inPip) finish();
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (mp != null) {
            mp.setEventListener(null);
            mp.release();
            mp = null;
        }
        if (vlc != null) {
            vlc.release();
            vlc = null;
        }
        closePfd();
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
