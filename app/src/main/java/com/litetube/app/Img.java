package com.litetube.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Minimal thumbnail loader with a small memory cache. */
final class Img {
    private Img() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 12)) {
                @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
            };

    static void load(Context ctx, final String url, final ImageView iv) {
        final boolean relaxed = Prefs.compat(ctx);
        iv.setTag(url);
        Bitmap hit = CACHE.get(url);
        if (hit != null) {
            iv.setImageBitmap(hit);
            return;
        }
        iv.setImageBitmap(null);
        POOL.execute(new Runnable() {
            @Override public void run() {
                HttpURLConnection c = null;
                try {
                    c = Net.open(url, relaxed);
                    InputStream in = c.getInputStream();
                    final Bitmap bm = BitmapFactory.decodeStream(in);
                    in.close();
                    if (bm != null) {
                        CACHE.put(url, bm);
                        MAIN.post(new Runnable() {
                            @Override public void run() {
                                if (url.equals(iv.getTag())) iv.setImageBitmap(bm);
                            }
                        });
                    }
                } catch (Exception ignored) {
                } finally {
                    if (c != null) c.disconnect();
                }
            }
        });
    }
}
