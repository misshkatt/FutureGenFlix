package com.futuregen.flix;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Poster loader with memory + disk cache; newest requests load first (smooth scrolling). */
public class ImageLoader {
    private static ImageLoader inst;
    private final LruCache<String, Bitmap> mem;
    private final ThreadPoolExecutor pool;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final File dir;

    public static synchronized ImageLoader get(Context c) {
        if (inst == null) inst = new ImageLoader(c.getApplicationContext());
        return inst;
    }

    private ImageLoader(Context c) {
        int max = (int) (Runtime.getRuntime().maxMemory() / 1024);
        mem = new LruCache<String, Bitmap>(max / 5) {
            @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount() / 1024; }
        };
        LinkedBlockingDeque<Runnable> lifo = new LinkedBlockingDeque<Runnable>() {
            @Override public boolean offer(Runnable r) { return super.offerFirst(r); }
        };
        pool = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, lifo);
        dir = new File(c.getCacheDir(), "img");
        dir.mkdirs();
    }

    public void load(final String url, final ImageView iv, final int targetW) {
        if (url == null || url.isEmpty()) {
            iv.setTag(null);
            iv.setImageDrawable(null);
            return;
        }
        final String key = url + "#" + targetW;
        iv.setTag(key);
        Bitmap hit = mem.get(key);
        if (hit != null) {
            iv.setImageBitmap(hit);
            iv.setAlpha(1f);
            return;
        }
        iv.setImageDrawable(null);
        pool.execute(() -> {
            if (!key.equals(iv.getTag())) return;
            final Bitmap b = fetch(url, targetW);
            if (b != null) mem.put(key, b);
            main.post(() -> {
                if (b != null && key.equals(iv.getTag())) {
                    iv.setAlpha(0f);
                    iv.setImageBitmap(b);
                    iv.animate().alpha(1f).setDuration(220).start();
                }
            });
        });
    }

    private Bitmap fetch(String url, int targetW) {
        try {
            File f = new File(dir, Integer.toHexString(url.hashCode()) + "_" + url.length());
            byte[] data;
            if (f.exists() && f.length() > 0) {
                data = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) {
                    int off = 0, n;
                    while (off < data.length && (n = in.read(data, off, data.length - off)) > 0) off += n;
                }
            } else {
                data = Api.download(url);
                try (FileOutputStream out = new FileOutputStream(f)) { out.write(data); }
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            int sample = 1;
            if (targetW > 0) while (o.outWidth / (sample * 2) >= targetW) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            o2.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            return null;
        }
    }

    public void clearDisk() {
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        mem.evictAll();
    }
}
