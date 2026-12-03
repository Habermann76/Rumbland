package com.rumbland;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Player: media.details -> Qualitaetswahl -> ExoPlayer. */
@UnstableApi
public class PlayerActivity extends Activity implements Player.Listener {

    private long fid;
    private String title, thumb, permalink, pageUrl;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private ExoPlayer player;
    private SurfaceView surface;
    private FrameLayout root;
    private LinearLayout loading;
    private TextView statusTxt;
    private ProgressBar pb;
    private boolean controllerVisible = true;
    private int geoRetries;
    private long lastKey = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        fid = getIntent().getLongExtra("fid", 0);
        title = getIntent().getStringExtra("title");
        thumb = getIntent().getStringExtra("thumb");
        permalink = getIntent().getStringExtra("permalink");
        pageUrl = getIntent().getStringExtra("pageUrl");
        if (title == null) title = "Video";

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));

        loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.VERTICAL);
        loading.setGravity(Gravity.CENTER);
        pb = new ProgressBar(this);
        statusTxt = new TextView(this);
        statusTxt.setTextColor(Color.LTGRAY);
        statusTxt.setTextSize(16);
        statusTxt.setGravity(Gravity.CENTER);
        loading.addView(pb);
        loading.addView(statusTxt);
        root.addView(loading, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        loadDetails();
    }

    private void loadDetails() {
        statusTxt.setText("Video-Details werden geladen...");
        io.execute(new Runnable() {
            public void run() {
                try {
                    JSONObject d = RumbleApi.get().videoDetails(fid);
                    V v = V.fromMedia(d);
                    final List<V.Stream> streams = v.streams;
                    if (streams.isEmpty()) throw new Exception("Keine Streams gefunden");
                    ui.post(new Runnable() { public void run() { chooseQuality(streams); }});
                } catch (Exception e) {
                    if (e instanceof RumbleApi.GeoBlockedException && geoRetries < 2) {
                        geoRetries++;
                        int st = GeoAuto.ensureTunnel(PlayerActivity.this);
                        if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                            ui.postDelayed(new Runnable() { public void run() { loadDetails(); }}, 4000);
                            return;
                        }
                    }
                    final String msg = e.getMessage();
                    ui.post(new Runnable() { public void run() {
                        statusTxt.setText("Fehler: " + msg
                                + (e instanceof RumbleApi.GeoBlockedException ? " (Geo-Block - Proxy in den Einstellungen)" : ""));
                        loading.setVisibility(View.VISIBLE);
                    }});
                }
            }
        });
    }

    private void chooseQuality(final List<V.Stream> streams) {
        // Bevorzugt progressive mp4; HLS nur wenn kein mp4
        List<V.Stream> mp4 = new ArrayList<>(), hls = new ArrayList<>();
        for (V.Stream s : streams) {
            if (s.type != null && s.type.contains("hls")) hls.add(s);
            else if (s.url != null && (s.url.endsWith(".m3u8") || s.url.contains(".m3u8?"))) hls.add(s);
            else mp4.add(s);
        }
        final List<V.Stream> usable = mp4.isEmpty() ? hls : mp4;
        if (usable.isEmpty()) { statusTxt.setText("Keine abspielbaren Streams"); return; }

        // nur ein Stream (z.B. HLS auto) -> direkt abspielen
        if (usable.size() == 1) { startPlayback(usable.get(0)); return; }

        // nach Aufloesung sortieren (absteigend)
        java.util.Collections.sort(usable, new java.util.Comparator<V.Stream>() {
            public int compare(V.Stream a, V.Stream b) { return b.res - a.res; }
        });

        String[] labels = new String[usable.size() + 1];
        labels[0] = "Automatisch (beste Qualitaet)";
        for (int i = 0; i < usable.size(); i++) {
            V.Stream s = usable.get(i);
            String q = s.quality.isEmpty() ? (s.res > 0 ? s.res + "p" : "Stream") : s.quality;
            labels[i + 1] = q + (s.kbps > 0 ? "  (" + (s.kbps / 1000) + " Mbps)" : "");
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        V.Stream pick = which == 0 ? usable.get(0) : usable.get(which - 1);
                        startPlayback(pick);
                    }
                })
                .setNegativeButton("Abbrechen", new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { finish(); }
                })
                .show();
    }

    private void startPlayback(V.Stream s) {
        loading.setVisibility(View.GONE);
        statusTxt.setText(title);

        DefaultHttpDataSource.Factory dsf = new DefaultHttpDataSource.Factory()
                .setUserAgent("Rumble/2.12.1 (Android)")
                .setAllowCrossProtocolRedirects(true);
        DefaultMediaSourceFactory msf = new DefaultMediaSourceFactory(dsf);

        MediaItem item = new MediaItem.Builder()
                .setUri(s.url)
                .setMimeType(isHls(s) ? MimeTypes.APPLICATION_M3U8 : null)
                .build();

        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(msf)
                .build();
        player.setVideoSurfaceView(surface);
        player.setMediaItem(item);
        player.prepare();
        player.play();
        player.addListener(this);
    }

    private boolean isHls(V.Stream s) {
        return s.type != null && s.type.contains("hls")
                || s.url != null && (s.url.contains(".m3u8") || s.url.contains("type=m3u8"));
    }

    // ---------- Player.Listener ----------

    public void onPlaybackStateChanged(int state) {
        if (state == Player.STATE_READY) {
            statusTxt.setText(title);
        } else if (state == Player.STATE_ENDED) {
            finish();
        }
    }

    public void onPlayerError(androidx.media3.common.PlaybackException e) {
        statusTxt.setText("Wiedergabefehler: " + e.getErrorCodeName());
        loading.setVisibility(View.VISIBLE);
        // Retry einmal mit Details neu laden
        ui.postDelayed(new Runnable() { public void run() { loadDetails(); } }, 1500);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (ev.getAction() == KeyEvent.ACTION_DOWN) {
            lastKey = System.currentTimeMillis();
            switch (ev.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (player != null) {
                        if (player.isPlaying()) player.pause(); else player.play();
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    if (player != null) {
                        if (player.isPlaying()) player.pause(); else player.play();
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (player != null) { player.seekTo(Math.max(0, player.getCurrentPosition() - 10000)); return true; }
                    break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (player != null) { player.seekTo(player.getCurrentPosition() + 10000); return true; }
                    break;
                case KeyEvent.KEYCODE_BACK:
                    finish();
                    return true;
            }
        }
        return super.dispatchKeyEvent(ev);
    }

    @Override protected void onPause() {
        super.onPause();
        if (player != null && player.isPlaying()) player.pause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (player != null && player.getPlaybackState() != Player.STATE_IDLE) player.play();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (player != null) { player.release(); player = null; }
        io.shutdownNow();
    }
}
