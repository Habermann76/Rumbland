package com.rumbland;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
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
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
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
    private int stallTried, errCount, qDownTried, qLevel;
    // Bitraten-Decken fuer Auto-Downgrade bei anhaltendem Stall
    private static final int[] QCAP = {Integer.MAX_VALUE, 2500000, 1200000, 600000};
    private long bufSince;
    private V.Stream curStream;
    private long lastKey = 0;
    private V currentV;
    private LinearLayout actionBar;
    private Button btnKanal, btnFollow, btnFav, btnWatchLater, btnPlay, btnClose;

    private final Runnable stallCheck = new Runnable() {
        public void run() {
            if (player == null || curStream == null) return;
            if (player.getPlaybackState() == Player.STATE_BUFFERING
                    && System.currentTimeMillis() - bufSince > 12000) {
                if (stallTried < 2) {
                    stallTried++;
                    bufSince = System.currentTimeMillis();
                    int st = GeoAuto.ensureTunnel(PlayerActivity.this);
                    if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                        statusTxt.setText(Lang.t(PlayerActivity.this, "p.tunnel"));
                        ui.postDelayed(new Runnable() { public void run() {
                            if (player != null) { player.release(); player = null; }
                            startPlayback(curStream);
                        }}, 4000);
                    } else {
                        statusTxt.setText(Lang.t(PlayerActivity.this, "p.buffer"));
                    }
                } else if (qLevel < QCAP.length - 1 && qDownTried < QCAP.length - 1) {
                    // Leitung zu schwach: Qualitaet schrittweise senken
                    qDownTried++;
                    qLevel++;
                    bufSince = System.currentTimeMillis();
                    statusTxt.setText(Lang.t(PlayerActivity.this, "p.lowerq"));
                    ui.postDelayed(new Runnable() { public void run() {
                        if (player != null) { player.release(); player = null; }
                        startPlayback(curStream);
                    }}, 500);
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
        if (title == null) title = Lang.t(PlayerActivity.this, "p.video");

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

        actionBar = buildActionBar();
        actionBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.gravity = Gravity.BOTTOM;
        root.addView(actionBar, alp);
        setContentView(root);

        loadDetails();
    }

    private void loadDetails() {
        statusTxt.setText(Lang.t(PlayerActivity.this, "p.loading"));
        qLevel = 0; qDownTried = 0;
        io.execute(new Runnable() {
            public void run() {
                // Auto-Modus: Leitung parallel zum Details-Fetch messen
                // und den Start-Level vorab setzen (kein Downgrade-
                // Zirkus mehr noetig)
                final int[] bw = new int[]{-1};
                Thread bwT = null;
                if ("auto".equals(Store.get(PlayerActivity.this).quality())) {
                    bwT = new Thread(new Runnable() {
                        public void run() { bw[0] = measureBandwidth(); }
                    });
                    bwT.start();
                }
                try {
                    JSONObject d = RumbleApi.get().videoDetails(fid);
                    V v = V.fromMedia(d);
                    currentV = v;
                    final List<V.Stream> streams = v.streams;
                    if (streams.isEmpty()) throw new Exception(Lang.t(PlayerActivity.this, "p.nostreams"));
                    if (bwT != null) {
                        try { bwT.join(6000); } catch (InterruptedException ig) {}
                        if (bw[0] >= 0) qLevel = bw[0];
                    }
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
                        statusTxt.setText(Lang.t(PlayerActivity.this, "common.error") + msg
                                + (e instanceof RumbleApi.GeoBlockedException ? Lang.t(PlayerActivity.this, "s.geoblock") : ""));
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
        if (usable.isEmpty()) { statusTxt.setText(Lang.t(PlayerActivity.this, "p.playable")); return; }

        // nur ein Stream (z.B. HLS auto) -> direkt abspielen
        if (usable.size() == 1) { startPlayback(usable.get(0)); return; }

        // nach Aufloesung sortieren (absteigend)
        java.util.Collections.sort(usable, new java.util.Comparator<V.Stream>() {
            public int compare(V.Stream a, V.Stream b) { return b.res - a.res; }
        });

        // Globale Qualitaets-Einstellung: ohne Dialog starten
        String qp = Store.get(this).quality();
        if (!"ask".equals(qp)) {
            if ("auto".equals(qp)) { startPlayback(usable.get(0)); return; }
            V.Stream pick = pickCapped(usable, Integer.parseInt(qp));
            if (pick != null) { startPlayback(pick); return; }
        }

        String[] labels = new String[usable.size() + 1];
        labels[0] = Lang.t(PlayerActivity.this, "p.auto");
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
                .setNegativeButton(Lang.t(PlayerActivity.this, "common.cancel"), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { finish(); }
                })
                .show();
    }

    /** Action-Bar unten: Kanal / Folgen / Favorit / Watch Later / Zu. */
    private LinearLayout buildActionBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(0xCC000000);
        bar.setPadding(16, 10, 16, 10);
        btnKanal = actBtn(Lang.t(PlayerActivity.this, "common.channel"));
        btnFollow = actBtn(Lang.t(PlayerActivity.this, "common.follow"));
        btnFav = actBtn(Lang.t(PlayerActivity.this, "common.fav"));
        btnWatchLater = actBtn(Lang.t(PlayerActivity.this, "common.watchlater"));
        btnPlay = actBtn(Lang.t(PlayerActivity.this, "common.resume"));
        btnClose = actBtn(Lang.t(PlayerActivity.this, "common.close"));
        btnPlay.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (player != null) player.play();
        }});
        btnKanal.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openChannel(); }});
        btnFollow.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleFollow(); }});
        btnFav.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { toggleFav(); }});
        btnWatchLater.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { addWatchLater(); }});
        btnClose.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { finish(); }});
        bar.addView(btnPlay); bar.addView(btnKanal); bar.addView(btnFollow);
        bar.addView(btnFav); bar.addView(btnWatchLater); bar.addView(btnClose);
        return bar;
    }

    private Button actBtn(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(14);
        b.setBackgroundColor(Brand.INPUT);
        b.setTextColor(Brand.GREEN);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(6, 0, 6, 0);
        b.setLayoutParams(lp);
        // Fokussiert = grell (sonst sieht man nicht wo man ist)
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                b.setBackgroundColor(has ? Brand.GREEN : Brand.INPUT);
                b.setTextColor(has ? Color.BLACK : Brand.GREEN);
            }
        });
        return b;
    }

    /** Bar nur bei Pause zeigen; Fokus auf ersten Button. */
    private void updateActionBar() {
        boolean show = player != null && actionBar != null
                && player.getPlaybackState() == Player.STATE_READY
                && !player.isPlaying();
        actionBar.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) actionBar.clearFocus();
        refreshActionLabels();
    }

    private void refreshActionLabels() {
        if (currentV == null) return;
        btnFollow.setText(currentV.followed ? Lang.t(PlayerActivity.this, "common.unfollow") : Lang.t(PlayerActivity.this, "common.follow"));
        btnFollow.setEnabled(RumbleApi.get().loggedIn()
                && !(currentV.channelSlug.isEmpty() && currentV.channelCollId.isEmpty()));
        btnFav.setText(Store.get(this).isFav(currentV.fid) ? "★ " + Lang.t(PlayerActivity.this, "common.fav") : Lang.t(PlayerActivity.this, "common.fav"));
        btnWatchLater.setEnabled(RumbleApi.get().loggedIn());
        btnKanal.setEnabled(!currentV.channelCollId.isEmpty() || !currentV.channelSlug.isEmpty());
    }

    private void openChannel() {
        if (currentV == null) return;
        String cid = currentV.channelCollId;
        if (cid.isEmpty()) {
            Toast.makeText(this, Lang.t(PlayerActivity.this, "common.channelid2"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, GridActivity.class);
        i.putExtra("mode", "channel");
        i.putExtra("id", cid);
        i.putExtra("name", currentV.channelName);
        startActivity(i);
    }

    private void toggleFollow() {
        if (currentV == null || !RumbleApi.get().loggedIn()) {
            Toast.makeText(this, Lang.t(PlayerActivity.this, "common.loginneeded"), Toast.LENGTH_SHORT).show();
            return;
        }
        String type = currentV.channelType.isEmpty() ? "channel" : currentV.channelType;
        String slug = currentV.channelSlug.isEmpty() ? currentV.channelName : currentV.channelSlug;
        if (slug.isEmpty()) { Toast.makeText(this, Lang.t(PlayerActivity.this, "common.channelslug"), Toast.LENGTH_SHORT).show(); return; }
        final boolean add = !currentV.followed;
        btnFollow.setEnabled(false);
        io.execute(new Runnable() { public void run() {
            try {
                RumbleApi.get().subscribe(type, slug, add);
                currentV.followed = add;
                ui.post(new Runnable() { public void run() {
                    btnFollow.setEnabled(true);
                    btnFollow.setText(add ? Lang.t(PlayerActivity.this, "common.unfollow") : Lang.t(PlayerActivity.this, "common.follow"));
                    Toast.makeText(PlayerActivity.this, add ? Lang.t(PlayerActivity.this, "common.followed") : Lang.t(PlayerActivity.this, "common.unfollowed"), Toast.LENGTH_SHORT).show();
                }});
            } catch (Exception e) {
                ui.post(new Runnable() { public void run() {
                    btnFollow.setEnabled(true);
                    Toast.makeText(PlayerActivity.this, Lang.t(PlayerActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_LONG).show();
                }});
            }
        }});
    }

    private void toggleFav() {
        if (currentV == null) return;
        Store.get(this).toggleFav(currentV);
        refreshActionLabels();
        Toast.makeText(this, Store.get(this).isFav(currentV.fid) ? Lang.t(PlayerActivity.this, "common.fav") : Lang.t(PlayerActivity.this, "common.fav_removed"), Toast.LENGTH_SHORT).show();
    }

    private void addWatchLater() {
        if (currentV == null || fid == 0) return;
        if (!RumbleApi.get().loggedIn()) {
            Toast.makeText(this, Lang.t(PlayerActivity.this, "common.loginneeded"), Toast.LENGTH_SHORT).show();
            return;
        }
        io.execute(new Runnable() { public void run() {
            try {
                RumbleApi.get().playlistAdd(fid);
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(PlayerActivity.this, Lang.t(PlayerActivity.this, "common.fav_added"), Toast.LENGTH_SHORT).show();
                }});
            } catch (Exception e) {
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(PlayerActivity.this, Lang.t(PlayerActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_LONG).show();
                }});
            }
        }});
    }

    /** Hoechste Qualitaet <= target (Cap-Semantik); sonst niedrigste. */
    private V.Stream pickCapped(List<V.Stream> sortedDesc, int target) {
        V.Stream lowest = null;
        for (V.Stream s : sortedDesc) {
            int q = streamRes(s);
            if (lowest == null || q < streamRes(lowest)) lowest = s;
            if (q <= target) return s; // Liste absteigend -> erstes Treffer = hoechste
        }
        return lowest;
    }

    private int streamRes(V.Stream s) {
        if (s.quality != null && s.quality.endsWith("p")) {
            try { return Integer.parseInt(s.quality.substring(0, s.quality.length() - 1)); }
            catch (Exception ignore) {}
        }
        return s.res;
    }

    /** HLS-Stream: Master-Playlist parsen, Aufloesungen anbieten. */
    private void chooseHls(final List<V.Stream> hls) {
        final V.Stream master = hls.get(0);
        io.execute(new Runnable() {
            public void run() {
                final List<String[]> vars = fetchHlsVariants(master.url);
                ui.post(new Runnable() { public void run() {
                    if (vars == null || vars.isEmpty()) { startPlayback(master); return; }
                    // Globale Qualitaets-Einstellung: ohne Dialog starten
                    String qp = Store.get(PlayerActivity.this).quality();
                    if (!"ask".equals(qp)) {
                        if ("auto".equals(qp)) { startPlayback(master); return; }
                        int target = Integer.parseInt(qp);
                        String[] best = null; int bestRes = -1, lowRes = Integer.MAX_VALUE;
                        for (String[] v : vars) {
                            int r = hlsRes(v[0]);
                            if (r <= target && r > bestRes) { best = v; bestRes = r; }
                            if (r < lowRes) lowRes = r;
                        }
                        if (best == null) {
                            for (String[] v : vars) if (hlsRes(v[0]) == lowRes) { best = v; break; }
                        }
                        if (best != null) {
                            V.Stream s = new V.Stream();
                            s.url = best[1]; s.type = "hls"; s.quality = best[0];
                            startPlayback(s);
                            return;
                        }
                    }
                    final List<V.Stream> picks = new ArrayList<>();
                    picks.add(master); // Auto = ABR
                    String[] labels = new String[vars.size() + 1];
                    labels[0] = Lang.t(PlayerActivity.this, "p.hls");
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
                            .setNegativeButton(Lang.t(PlayerActivity.this, "common.cancel"), new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) { finish(); }
                            })
                            .show();
                }});
            }
        });
    }

    /** Schneller Leitungs-Test (max ~400KB/~5s) -> QCAP-Level.
     *  Laeuft durch den aktiven Proxy/VPN-Tunnel (VpnService routet
     *  allen Traffic) = misst den echten Pfad. */
    private int measureBandwidth() {
        java.net.HttpURLConnection c = null;
        try {
            c = (java.net.HttpURLConnection) new java.net.URL(
                    "https://speed.cloudflare.com/__down?bytes=400000").openConnection();
            c.setConnectTimeout(4000);
            c.setReadTimeout(5000);
            c.setRequestProperty("User-Agent", "Rumble/2.12.1 (Android)");
            long t0 = System.currentTimeMillis();
            java.io.InputStream in = c.getInputStream();
            byte[] buf = new byte[16384];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0 && total < 400000
                    && System.currentTimeMillis() - t0 < 5000) total += n;
            in.close();
            double secs = (System.currentTimeMillis() - t0) / 1000.0;
            if (secs <= 0.2 || total < 50000) return 3;
            double mbps = total * 8.0 / secs / 1000000.0;
            if (mbps >= 6.0) return 0;
            if (mbps >= 2.5) return 1;
            if (mbps >= 1.0) return 2;
            return 3;
        } catch (Exception e) {
            return 1; // Test ungueltig -> konservativ, nicht strafen
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private int hlsRes(String label) {
        String d = label.replaceAll("[^0-9]", "");
        try { return d.isEmpty() ? 0 : Integer.parseInt(d); }
        catch (Exception e) { return 0; }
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
        statusTxt.setText(Lang.t(PlayerActivity.this, "p.buffering") + title);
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

        ExoPlayer.Builder eb = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(msf);
        // Auto-Downgrade: Bitraten-Decke deckelt die Track-Auswahl
        // (wirkt bei HLS-ABR/Auto; feste mp4-URLs sind eh eine Spur)
        if (qLevel > 0 && qLevel < QCAP.length) {
            DefaultTrackSelector ts = new DefaultTrackSelector(this);
            ts.setParameters(ts.buildUponParameters()
                    .setMaxVideoBitrate(QCAP[qLevel])
                    .build());
            eb.setTrackSelector(ts);
        }
        // Settings-Schalter „schlechte Verbindung": grosserer Puffer,
        // laenger vorpuffern (min 90s, max ~4min, Start nach 8s,
        // Rebuffer 20s). Aus = ExoPlayer-Standard.
        if (Store.get(this).bufferMore()) {
            eb.setLoadControl(new DefaultLoadControl.Builder()
                    .setBufferDurationsMs(90000, 240000, 8000, 20000)
                    .build());
        }
        player = eb.build();
        player.setVideoSurfaceView(surface);
        player.setMediaItem(item);
        player.prepare();
        player.play();
        player.addListener(this);
    }

    private void seekBy(long deltaMs) {
        if (player == null) return;
        player.seekTo(Math.max(0, player.getCurrentPosition() + deltaMs));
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
            statusTxt.setText(Lang.t(PlayerActivity.this, "p.buffering") + title);
            if (bufSince == 0) {
                bufSince = System.currentTimeMillis();
                ui.postDelayed(stallCheck, 12000);
            }
        } else if (state == Player.STATE_ENDED) {
            finish();
        }
        updateActionBar();
    }

    /** Seitenverhaeltnis anpassen: SurfaceView auf Video-Aspekt
     *  zentrieren (Shorts 9:16 bleiben korrekt statt gestreckt). */
    public void onVideoSizeChanged(VideoSize vs) {
        if (surface == null || root == null) return;
        int vw = vs.width, vh = vs.height;
        if (vs.unappliedRotationDegrees == 90 || vs.unappliedRotationDegrees == 270) {
            int t = vw; vw = vh; vh = t;
        }
        if (!Store.get(this).videoFit() || vw <= 0 || vh <= 0) {
            surface.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
            return;
        }
        int sw = root.getWidth(), sh = root.getHeight();
        if (sw <= 0 || sh <= 0) {
            ui.post(new Runnable() { public void run() { onVideoSizeChanged(vs); }});
            return;
        }
        float scale = Math.min((float) sw / vw, (float) sh / vh);
        int w = Math.round(vw * scale), h = Math.round(vh * scale);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER;
        surface.setLayoutParams(lp);
    }

    public void onPlayerError(androidx.media3.common.PlaybackException e) {
        statusTxt.setText(Lang.t(PlayerActivity.this, "p.err") + e.getErrorCodeName());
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
        // Action-Bar sichtbar (Pause):
        // - kein Button fokussiert: LINKS/RECHTS = spulen ±10s,
        //   OK oder RUNTER = in die Button-Leiste springen
        // - Button fokussiert: D-Pad navigiert; an den Raendern
        //   (erster/letzter Button) LEFT/RIGHT = ebenfalls spulen
        if (actionBar != null && actionBar.getVisibility() == View.VISIBLE) {
            View f = actionBar.findFocus();
            if (ev.getAction() == KeyEvent.ACTION_DOWN && player != null) {
                int kc = ev.getKeyCode();
                if (f == null) {
                    if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { seekBy(-10000); return true; }
                    if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { seekBy(10000); return true; }
                    if (kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER
                            || kc == KeyEvent.KEYCODE_DPAD_DOWN) {
                        btnPlay.requestFocus();
                        return true;
                    }
                } else {
                    if (kc == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                            || kc == KeyEvent.KEYCODE_MEDIA_PLAY
                            || kc == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                        if (player.isPlaying()) player.pause(); else player.play();
                        ui.post(new Runnable() { public void run() { updateActionBar(); }});
                        return true;
                    }
                    // Rand-Sek: links vom ersten bzw. rechts vom letzten Button
                    if (kc == KeyEvent.KEYCODE_DPAD_LEFT && f == btnPlay) { seekBy(-10000); return true; }
                    if (kc == KeyEvent.KEYCODE_DPAD_RIGHT && f == btnClose) { seekBy(10000); return true; }
                }
            }
            return super.dispatchKeyEvent(ev);
        }
        if (ev.getAction() == KeyEvent.ACTION_DOWN) {
            lastKey = System.currentTimeMillis();
            switch (ev.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (player != null) {
                        if (player.isPlaying()) player.pause(); else player.play();
                        ui.post(new Runnable() { public void run() { updateActionBar(); }});
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    if (player != null) {
                        if (player.isPlaying()) player.pause(); else player.play();
                        ui.post(new Runnable() { public void run() { updateActionBar(); }});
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
