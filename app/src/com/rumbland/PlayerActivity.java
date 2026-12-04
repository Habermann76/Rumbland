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
    private int stallTried, errCount;
    private long bufSince;
    private V.Stream curStream;
    private long lastKey = 0;

    private final Runnable stallCheck = new Runnable() {
        public void run() {
            if (player == null || curStream == null) return;
            if (player.getPlaybackState() == Player.STATE_BUFFERING
                    && System.currentTimeMillis() - bufSince > 12000
                    && stallTried < 2) {
                stallTried++;
                bufSince = System.currentTimeMillis();
                int st = GeoAuto.ensureTunnel(PlayerActivity.this);
                if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                    statusTxt.setText("Tunnel wird aufgebaut - neuer Versuch...");
                    ui.postDelayed(new Runnable() { public void run() {
                        if (player != null) { player.release(); player = null; }
                        startPlayback(curStream);
                    }}, 4000);
                } else {
                    statusTxt.setText("Puffert - Proxy/VPN in den Einstellungen noetig?");
                }
            }
        }
    };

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
        // HLS: Varianten des Master-Playlists anbieten (Auto + feste Qualitaet)
        if (mp4.isEmpty() && !hls.isEmpty()) { chooseHls(hls); return; }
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

    /** HLS-Stream: Master-Playlist parsen, Aufloesungen anbieten. */
    private void chooseHls(final List<V.Stream> hls) {
        final V.Stream master = hls.get(0);
        io.execute(new Runnable() {
            public void run() {
                final List<String[]> vars = fetchHlsVariants(master.url);
                ui.post(new Runnable() { public void run() {
                    if (vars == null || vars.isEmpty()) { startPlayback(master); return; }
                    final List<V.Stream> picks = new ArrayList<>();
                    picks.add(master); // Auto = ABR
                    String[] labels = new String[vars.size() + 1];
                    labels[0] = "Auto (adaptive - empfohlen)";
                    for (int i = 0; i < vars.size(); i++) {
                        String[] v = vars.get(i);
                        V.Stream s = new V.Stream();
                        s.url = v[1]; s.type = "hls"; s.quality = v[0];
                        picks.add(s);
                        labels[i + 1] = v[0];
                    }
                    new AlertDialog.Builder(PlayerActivity.this)
                            .setTitle(title + "  (HLS)")
                            .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int which) {
                                    startPlayback(picks.get(which));
                                }
                            })
                            .setNegativeButton("Abbrechen", new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) { finish(); }
                            })
                            .show();
                }});
            }
        });
    }

    /** Liefert ["1080p", url, ...] aus #EXT-X-STREAM-INF Bloecken. */
    private List<String[]> fetchHlsVariants(String masterUrl) {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(masterUrl).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "Rumble/2.12.1 (Android)");
            java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(c.getInputStream(), "UTF-8"));
            List<String[]> out = new ArrayList<>();
            String line, pendingRes = null;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    int r = line.indexOf("RESOLUTION=");
                    if (r >= 0) {
                        int x = line.indexOf('x', r);
                        int comma = line.indexOf(',', r);
                        int end = comma > 0 ? comma : line.length();
                        if (x > 0 && x < end)
                            pendingRes = line.substring(x + 1, end).trim() + "p";
                    }
                } else if (!line.startsWith("#") && !line.isEmpty() && pendingRes != null) {
                    String u = line;
                    if (u.startsWith("/")) {
                        java.net.URL b = new java.net.URL(masterUrl);
                        u = b.getProtocol() + "://" + b.getHost() + u;
                    } else if (!u.startsWith("http")) {
                        u = masterUrl.substring(0, masterUrl.lastIndexOf('/') + 1) + u;
                    }
                    out.add(new String[]{pendingRes, u});
                    pendingRes = null;
                }
            }
            br.close();
            // absteigend nach Aufloesung
            java.util.Collections.sort(out, new java.util.Comparator<String[]>() {
                public int compare(String[] a, String[] b) {
                    return Integer.parseInt(b[0].replace("p","")) - Integer.parseInt(a[0].replace("p",""));
                }
            });
            return out;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void startPlayback(V.Stream s) {
        curStream = s;
        bufSince = System.currentTimeMillis();
        statusTxt.setText("Puffert: " + title);
        loading.setVisibility(View.VISIBLE);

        DefaultHttpDataSource.Factory dsf = new DefaultHttpDataSource.Factory()
                .setUserAgent("Rumble/2.12.1 (Android)")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8000)
                .setReadTimeoutMs(15000);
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
            loading.setVisibility(View.GONE);
            statusTxt.setText(title);
            bufSince = 0; stallTried = 0; errCount = 0;
        } else if (state == Player.STATE_BUFFERING) {
            loading.setVisibility(View.VISIBLE);
            statusTxt.setText("Puffert: " + title);
            if (bufSince == 0) {
                bufSince = System.currentTimeMillis();
                ui.postDelayed(stallCheck, 12000);
            }
        } else if (state == Player.STATE_ENDED) {
            finish();
        }
    }

    public void onPlayerError(androidx.media3.common.PlaybackException e) {
        statusTxt.setText("Wiedergabefehler: " + e.getErrorCodeName());
        loading.setVisibility(View.VISIBLE);
        errCount++;
        // nach 2 Fehlern: Tunnel aufbauen und Details neu laden
        if (errCount >= 2 && stallTried < 2) {
            stallTried++;
            int st = GeoAuto.ensureTunnel(PlayerActivity.this);
            if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                ui.postDelayed(new Runnable() { public void run() { loadDetails(); }}, 4000);
                return;
            }
        }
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
