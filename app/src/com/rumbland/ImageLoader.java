package com.rumbland;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Thumbnail-Loader: Memory-Cache + Worker-Pool, Main-Thread-sicher. */
public class ImageLoader {

    private static final LruCache<String, Bitmap> MEM =
            new LruCache<String, Bitmap>(24 * 1024 * 1024) {
                @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
            };
    private static final ExecutorService IO = Executors.newFixedThreadPool(4);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    public static void load(final ImageView iv, final String url) {
        if (url == null || url.isEmpty()) { iv.setImageDrawable(null); return; }
        iv.setTag(url);
        Bitmap cached = MEM.get(url);
        if (cached != null) { iv.setImageBitmap(cached); return; }
        iv.setImageDrawable(null);
        IO.execute(new Runnable() {
            public void run() {
                Bitmap bmp = fetch(url);
                if (bmp != null) MEM.put(url, bmp);
                final Bitmap fb = bmp;
                UI.post(new Runnable() {
                    public void run() {
                        if (url.equals(iv.getTag())) {
                            if (fb != null) iv.setImageBitmap(fb);
                        }
                    }
                });
            }
        });
    }

    private static Bitmap fetch(String u) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "Rumble/2.12.1 (Android)");
            c.setRequestProperty("Referer", "https://rumble.com/");
            InputStream in = c.getInputStream();
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            return bmp;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
