package com.futuregen.flix;

import android.app.Activity;
import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class App extends Application {
    public static final ExecutorService IO = Executors.newFixedThreadPool(6);
    public static Handler MAIN;

    public interface Task<T> { T run() throws Exception; }

    public interface Done<T> { void on(T t); }

    @Override
    public void onCreate() {
        super.onCreate();
        MAIN = new Handler(Looper.getMainLooper());
        Ui.init(this);
        Store.init(this);
    }

    /** Runs work off the main thread and delivers the result unless the screen has closed. */
    public static <T> void async(final Activity owner, final Task<T> task, final Done<T> ok, final Done<Exception> err) {
        IO.execute(() -> {
            try {
                final T r = task.run();
                MAIN.post(() -> {
                    if (owner != null && (owner.isFinishing() || owner.isDestroyed())) return;
                    if (ok != null) ok.on(r);
                });
            } catch (final Exception e) {
                MAIN.post(() -> {
                    if (owner != null && (owner.isFinishing() || owner.isDestroyed())) return;
                    if (err != null) err.on(e);
                });
            }
        });
    }
}
