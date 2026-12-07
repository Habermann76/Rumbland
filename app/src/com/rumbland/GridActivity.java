package com.rumbland;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Generischer Video-Browser. Modi (Intent-Extra "mode"):
 * live, featured, pills, collection, channel, subs, following,
 * watchlater, favorites, shorts.
 * Extras: id (collection/channel-id), name (Titel).
 */
public class GridActivity extends Activity {

    private static final int COLS = 5;
    private static final int PAGE = 24;

    private String mode, id, name;
    private final List<V> videos = new ArrayList<>();
    private final List<V> collections = new ArrayList<>(); // pills-Modus
    private boolean loading, hasMore = true, needLogin;
    private int page = 1;
    private GridView grid;
    private TextView titleTxt, statusTxt;
    private Button followBtn;
    private boolean chanFollowed;
    private String chanSlug = "", chanType = "channel";
    private int geoRetries;
    private int selPos = -1;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private long lastOkDown = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        mode = getIntent().getStringExtra("mode");
        id = getIntent().getStringExtra("id");
        name = getIntent().getStringExtra("name");
        if (mode == null) mode = "featured";
        RumbleApi.get().restoreSession(Store.get(this).session(), Store.get(this).username());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Brand.BG);
        root.setPadding(40, 28, 40, 28);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        titleTxt = new TextView(this);
        titleTxt.setTextColor(Brand.GREEN);
        titleTxt.setTextSize(24);
        titleTxt.getPaint().setFakeBoldText(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        header.addView(titleTxt, tlp);
        // Folgen-Button auf Kanal-/Collections-Seiten (nur bei Login)
        if ((mode.equals("channel") || mode.equals("collection"))
                && RumbleApi.get().loggedIn() && id != null && !id.isEmpty()) {
            followBtn = new Button(this);
            followBtn.setText(Lang.t(this, "common.follow"));
            followBtn.setTextSize(15);
            followBtn.setBackgroundColor(Brand.INPUT);
            followBtn.setTextColor(Brand.GREEN);
            followBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { toggleChannelFollow(); }
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(16, 0, 16, 0);
            header.addView(followBtn, flp);
            loadChannelMeta();
        }
        statusTxt = new TextView(this);
        statusTxt.setTextColor(Color.GRAY);
        statusTxt.setTextSize(14);
        header.addView(statusTxt);
        root.addView(header);

        grid = new GridView(this);
        grid.setNumColumns(COLS);
        grid.setHorizontalSpacing(22);
        grid.setVerticalSpacing(22);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(android.R.color.transparent);
        grid.setClipToPadding(false);
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long i2) {
                int idx = headerCount() + pos;
                if (mode.equals("pills")) {
                    V c = collections.get(pos);
                    // Kategorie -> Suche mit Namen
                    Intent si = new Intent(GridActivity.this, SearchActivity.class);
                    si.putExtra("q", c.channelName);
                    startActivity(si);
                } else if (mode.equals("following")) {
                    V c = collections.get(pos);
                    openCollection(c);
                } else {
                    V v2 = videos.get(idx);
                    play(v2);
                }
            }
        });
        grid.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long i2) {
                selPos = pos;
                if (grid.getAdapter() != null) ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        grid.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {}
            public void onScroll(AbsListView v, int first, int vis, int tot) {
                if (tot - (first + vis) < 8) loadMore();
            }
        });
        // Long-Press OK = Kontextmenue
        grid.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int kc, KeyEvent ev) {
                if (kc == KeyEvent.KEYCODE_DPAD_CENTER) {
                    if (ev.getAction() == KeyEvent.ACTION_DOWN) lastOkDown = System.currentTimeMillis();
                    if (ev.getAction() == KeyEvent.ACTION_UP) {
                        if (System.currentTimeMillis() - lastOkDown > 550) {
                            int pos = grid.getSelectedItemPosition();
                            if (pos >= 0) showContext(pos);
                            return true;
                        }
                    }
                }
                return false;
            }
        });

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(grid, glp);
        setContentView(root);

        titleTxt.setText(title());
        grid.setAdapter(new GridAdapter());
        loadFirst();
    }

    private String title() {
        if (name != null && !name.isEmpty()) return name;
        switch (mode) {
            case "live": return Lang.t(this, "g.live");
            case "featured": return Lang.t(this, "g.featured");
            case "pills": return Lang.t(this, "g.pills");
            case "collection": return id != null ? id : Lang.t(this, "g.collection");
            case "channel": return id != null ? id : Lang.t(this, "g.channel");
            case "subs": return Lang.t(this, "g.subs");
            case "following": return Lang.t(this, "g.following");
            case "watchlater": return Lang.t(this, "g.watchlater");
            case "favorites": return Lang.t(this, "g.favorites");
            case "shorts": return Lang.t(this, "g.shorts");
            default: return mode;
        }
    }

    private int headerCount() { return mode.equals("pills") ? 0 : 0; }

    // ---------- Laden ----------

    private void loadFirst() {
        page = 1;
        videos.clear(); collections.clear();
        hasMore = true;
        loadPage();
    }

    private void loadMore() {
        if (loading || !hasMore) return;
        loadPage();
    }

    private void loadPage() {
        loading = true;
        statusTxt.setText(Lang.t(this, "common.loading"));
        final int pg = page;
        io.execute(new Runnable() {
            public void run() {
                try {
                    RumbleApi api = RumbleApi.get();
                    JSONArray arr = null;
                    switch (mode) {
                        case "live":
                            arr = api.liveVideos((pg - 1) * PAGE, PAGE).optJSONArray("items");
                            break;
                        case "featured": {
                            // pills&with_videos=1: 13 Collections x ~7
                            // echte Videos (fid+thumbnail+by, Streams via
                            // media.details nachgeladen). video_collection.
                            // featured selbst liefert nur Kanaele.
                            JSONObject d = api.pillsWithVideos();
                            JSONArray colls = d == null ? null : d.optJSONArray("collections");
                            final JSONArray fi = colls;
                            ui.post(new Runnable() { public void run() {
                                if (fi != null) {
                                    for (int i = 0; i < fi.length(); i++) {
                                        JSONObject c = fi.optJSONObject(i);
                                        if (c == null) continue;
                                        JSONArray vids = c.optJSONArray("videos");
                                        if (vids == null) continue;
                                        for (int j = 0; j < vids.length(); j++) {
                                            JSONObject it = vids.optJSONObject(j);
                                            if (it == null) continue;
                                            V v = V.fromMedia(it);
                                            if (v.fid == 0) continue;
                                            boolean dup = false;
                                            for (V x : videos) if (x.fid == v.fid) { dup = true; break; }
                                            if (!dup) videos.add(v);
                                        }
                                    }
                                }
                                hasMore = false;
                                grid.setAdapter(new GridAdapter());
                                statusTxt.setText(videos.size() + Lang.t(GridActivity.this, "g.recvids"));
                                loading = false;
                            }});
                            return;
                        }
                        case "pills": {
                            // Site-Collections sind per API nicht abrufbar
                            // (video_collection.videos liefert leer) -> als
                            // Such-Shortcuts oeffnen
                            JSONObject d = api.pills();
                            JSONArray items = d == null ? null : d.optJSONArray("collections");
                            if (items == null && d != null) items = d.optJSONArray("items");
                            final JSONArray pi = items;
                            ui.post(new Runnable() { public void run() {
                                if (pi != null) {
                                    for (int i = 0; i < pi.length(); i++) {
                                        JSONObject o = pi.optJSONObject(i);
                                        if (o == null) continue;
                                        V c = new V();
                                        c.title = o.optString("name", o.optString("title", ""));
                                        c.thumb = o.optString("thumb", o.optString("thumbnail", ""));
                                        c.channelName = c.title; // Suchbegriff
                                        collections.add(c);
                                    }
                                }
                                grid.setAdapter(new GridAdapter());
                                statusTxt.setText(collections.size() + Lang.t(GridActivity.this, "g.catscount"));
                                loading = false;
                            }});
                            return;
                        }
                        case "collection":
                            arr = api.collectionVideos(id, (pg - 1) * PAGE, PAGE).optJSONArray("items");
                            break;
                        case "channel": {
                            JSONObject d = api.collectionVideos(id, (pg - 1) * PAGE, PAGE);
                            arr = d == null ? null : d.optJSONArray("items");
                            break;
                        }
                        case "subs":
                            needLogin = true;
                            arr = api.subscriptionFeed(pg, PAGE);
                            break;
                        case "watchlater":
                            arr = api.watchLater((pg - 1) * PAGE, PAGE);
                            break;
                        case "favorites": {
                            List<JSONObject> favs = Store.get(GridActivity.this).favorites();
                            final List<V> fv = new ArrayList<>();
                            int from = (pg - 1) * PAGE, to = Math.min(favs.size(), pg * PAGE);
                            for (int i = from; i < to; i++) fv.add(V.fromStore(favs.get(i)));
                            hasMore = to < favs.size();
                            ui.post(new Runnable() { public void run() {
                                videos.addAll(fv);
                                grid.setAdapter(new GridAdapter());
                                statusTxt.setText(videos.size() + Lang.t(GridActivity.this, "g.favcount"));
                                loading = false;
                            }});
                            return;
                        }
                        case "shorts": {
                            JSONObject d = api.shorts();
                            arr = d == null ? null : (d.optJSONArray("items") != null ? d.optJSONArray("items") : d.optJSONArray("videos"));
                            break;
                        }
                        case "following": {
                            // folgt-Kanaele -> collection-Kacheln
                            JSONArray fl = api.followingList();
                            final List<V> chans = new ArrayList<>();
                            for (int i = 0; i < fl.length(); i++) {
                                JSONObject o = fl.optJSONObject(i);
                                if (o == null) continue;
                                V c = new V();
                                c.title = o.optString("title", o.optString("name", o.optString("slug", "")));
                                c.thumb = o.optString("thumb", o.optString("thumbnail", ""));
                                c.channelName = c.title;
                                // following_list liefert nackte numerische
                                // Channel-IDs -> Collection-Id ist _c<id>
                                String cid0 = o.optString("id", o.optString("collection_id", ""));
                                if (o.optString("type", "channel").equals("channel") && cid0.matches("\\d+")) cid0 = "_c" + cid0;
                                c.channelCollId = cid0;
                                if (c.channelCollId.isEmpty()) {
                                    String sid = o.optString("synthetic_id", "");
                                    if (!sid.isEmpty()) c.channelCollId = "_" + sid;
                                }
                                c.channelRelUrl = o.optString("url", o.optString("relative_url", ""));
                                chans.add(c);
                            }
                            ui.post(new Runnable() { public void run() {
                                collections.addAll(chans);
                                grid.setAdapter(new GridAdapter());
                                statusTxt.setText(chans.size() + Lang.t(GridActivity.this, "g.chancount"));
                                loading = false;
                            }});
                            return;
                        }
                    }
                    final JSONArray res = arr;
                    ui.post(new Runnable() { public void run() { onLoaded(res, pg); }});
                } catch (Exception e) {
                    if (e instanceof RumbleApi.GeoBlockedException && geoRetries < 2) {
                        geoRetries++;
                        int st = GeoAuto.ensureTunnel(GridActivity.this);
                        if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                            ui.postDelayed(new Runnable() { public void run() {
                                loading = false;
                                loadPage();
                            }}, 4000);
                            return;
                        }
                    }
                    final String msg = e.getMessage();
                    ui.post(new Runnable() { public void run() {
                        loading = false;
                        statusTxt.setText(Lang.t(GridActivity.this, "common.error") + (msg == null ? Lang.t(GridActivity.this, "common.unknown") : msg)
                                + (e instanceof RumbleApi.GeoBlockedException ? Lang.t(GridActivity.this, "s.geoblock") : ""));
                    }});
                }
            }
        });
    }

    private void onLoaded(JSONArray arr, int pg) {
        loading = false;
        geoRetries = 0;
        if (arr == null) {
            hasMore = false;
            statusTxt.setText(videos.size() == 0 ? Lang.t(GridActivity.this, "common.noresults") : videos.size() + Lang.t(GridActivity.this, "common.videos"));
            grid.setAdapter(new GridAdapter());
            return;
        }
        int added = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            V v;
            // subscription_feed/playlist koennen video.full-Objekte enthalten
            if (o.has("videos") || o.has("by") || o.has("fid")) v = V.fromMedia(o);
            else v = V.fromCollection(o);
            // Kanal-Kontext aus dem Grid selbst (collection/channel-Modus)
            if (mode.equals("channel") || mode.equals("collection")) {
                if (v.channelName.isEmpty() && name != null) v.channelName = name;
                if (v.channelCollId.isEmpty() && id != null) v.channelCollId = id;
            }
            // Dedupe per fid
            boolean dup = false;
            for (V x : videos) if (x.fid != 0 && x.fid == v.fid) { dup = true; break; }
            if (!dup) { videos.add(v); added++; }
        }
        // sichtbare Videos im Hintergrund vorladen (Details-Cache)
        for (int i = 0; i < videos.size() && i < 12; i++) {
            V w = videos.get(i);
            if (!w.isLive) RumbleApi.warmDetails(w.fid);
        }
        hasMore = arr.length() >= PAGE;
        if (!hasMore && added == 0 && pg == 1) {
            statusTxt.setText(Lang.t(GridActivity.this, "common.noresults"));
        } else {
            statusTxt.setText(videos.size() + (hasMore ? "+" + Lang.t(GridActivity.this, "common.videos") : Lang.t(GridActivity.this, "common.videos")));
        }
        page = pg + 1;
        grid.setAdapter(new GridAdapter());
    }

    private void openCollection(V c) {
        String cid = !c.channelCollId.isEmpty() ? c.channelCollId : c.channelName;
        Intent i = new Intent(this, GridActivity.class);
        i.putExtra("mode", "channel");
        i.putExtra("id", cid);
        i.putExtra("name", c.title);
        startActivity(i);
    }

    // ---------- Aktionen ----------

    private void play(V v) {
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("fid", v.fid);
        i.putExtra("title", v.title);
        i.putExtra("thumb", v.thumb);
        i.putExtra("permalink", v.permalink);
        i.putExtra("pageUrl", v.pageUrl);
        startActivity(i);
    }

    private void showContext(int pos) {
        int idx = pos; // GridAdapter liefert Video-Index direkt (ohne header)
        if (mode.equals("pills")) {
            V c = collections.get(pos);
            Intent si = new Intent(GridActivity.this, SearchActivity.class);
            si.putExtra("q", c.channelName);
            startActivity(si);
            return;
        }
        if (mode.equals("following")) {
            V c = collections.get(pos);
            openCollection(c);
            return;
        }
        final V v = videos.get(idx);
        final String chPfx = Lang.t(this, "common.channel") + ": ";
        final String folL = Lang.t(this, "common.follow");
        final String unfL = Lang.t(this, "common.unfollow");
        final String playL = Lang.t(this, "common.play");
        final String favAddL = Lang.t(this, "common.fav_add");
        final String favRemL = Lang.t(this, "common.fav_remove");
        final List<String> opts = new ArrayList<>();
        opts.add(playL);
        if (!v.channelCollId.isEmpty() || !v.channelSlug.isEmpty()) {
            opts.add(chPfx + (v.channelName.isEmpty() ? "?" : v.channelName));
            if (RumbleApi.get().loggedIn()) opts.add(v.followed ? unfL : folL);
        }
        opts.add(Store.get(this).isFav(v.fid) ? favRemL : favAddL);
        if (RumbleApi.get().loggedIn()) opts.add(Lang.t(this, "common.watchlater"));
        new AlertDialog.Builder(this)
                .setTitle(v.title)
                .setItems(opts.toArray(new String[0]), new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        String o = opts.get(which);
                        if (o.equals(playL)) play(v);
                        else if (o.startsWith(chPfx)) openChannel(v);
                        else if (o.equals(folL) || o.equals(unfL)) toggleFollow(v);
                        else if (o.equals(favAddL) || o.equals(favRemL)) {
                            Store.get(GridActivity.this).toggleFav(v);
                            Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.fav_updated"), Toast.LENGTH_SHORT).show();
                        } else if (o.equals(Lang.t(GridActivity.this, "common.watchlater"))) addWatchLater(v);
                    }
                })
                .setNegativeButton(Lang.t(this, "common.cancel"), null)
                .show();
    }

    private void openChannel(V v) {
        String cid = v.channelCollId;
        if (cid.isEmpty() && !v.channelSlug.isEmpty()) {
            // Slug -> collection-id suchen
            io.execute(new Runnable() { public void run() {
                try {
                    JSONObject d = RumbleApi.get().collectionSearch(v.channelSlug);
                    JSONArray items = d == null ? null : d.optJSONArray("items");
                    String found = null, cname = v.channelName;
                    if (items != null) {
                        for (int i = 0; i < items.length(); i++) {
                            JSONObject o = items.optJSONObject(i);
                            if (o == null) continue;
                            String slug = o.optString("slug", "");
                            String nm = o.optString("name", o.optString("title", ""));
                            if (slug.equalsIgnoreCase(v.channelSlug) || nm.equalsIgnoreCase(v.channelName)) {
                                found = o.optString("id", "");
                                break;
                            }
                        }
                    }
                    final String fid2 = found;
                    ui.post(new Runnable() { public void run() {
                        if (fid2 == null || fid2.isEmpty()) {
                            Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.channelnotfound"), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Intent i = new Intent(GridActivity.this, GridActivity.class);
                        i.putExtra("mode", "channel");
                        i.putExtra("id", fid2);
                        i.putExtra("name", v.channelName);
                        startActivity(i);
                    }});
                } catch (Exception e) {
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }});
                }
            }});
            return;
        }
        if (cid.isEmpty()) return;
        Intent i = new Intent(this, GridActivity.class);
        i.putExtra("mode", "channel");
        i.putExtra("id", cid);
        i.putExtra("name", v.channelName);
        startActivity(i);
    }

    /** Laedt slug/type/followed der Collection fuer den Header-Button. */
    private void loadChannelMeta() {
        final String cid = id;
        io.execute(new Runnable() { public void run() {
            try {
                JSONObject m = RumbleApi.get().collectionMeta(cid);
                if (m == null) return;
                final boolean fol = m.optBoolean("followed", false);
                final String sl = m.optString("slug", "");
                final String ty = m.optString("type", "channel");
                ui.post(new Runnable() { public void run() {
                    chanFollowed = fol;
                    chanSlug = sl;
                    chanType = ty;
                    if (followBtn != null) followBtn.setText(fol ? Lang.t(GridActivity.this, "common.unfollow") : Lang.t(GridActivity.this, "common.follow"));
                }});
            } catch (Exception e) {
                android.util.Log.w("Rumbland", "collectionMeta failed", e);
            }
        }});
    }

    private void toggleChannelFollow() {
        if (!RumbleApi.get().loggedIn() || chanSlug.isEmpty()) {
            Toast.makeText(this, Lang.t(this, "common.channelinfowait"), Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean add = !chanFollowed;
        followBtn.setEnabled(false);
        statusTxt.setText(add ? Lang.t(GridActivity.this, "common.following") : Lang.t(GridActivity.this, "common.unfollowing"));
        io.execute(new Runnable() { public void run() {
            try {
                RumbleApi.get().subscribe(chanType, chanSlug, add);
                chanFollowed = add;
                ui.post(new Runnable() { public void run() {
                    followBtn.setEnabled(true);
                    followBtn.setText(add ? Lang.t(GridActivity.this, "common.unfollow") : Lang.t(GridActivity.this, "common.follow"));
                    statusTxt.setText(videos.size() + Lang.t(GridActivity.this, "common.videos"));
                    Toast.makeText(GridActivity.this, add ? Lang.t(GridActivity.this, "common.followed") : Lang.t(GridActivity.this, "common.unfollowed"), Toast.LENGTH_SHORT).show();
                }});
            } catch (Exception e) {
                ui.post(new Runnable() { public void run() {
                    followBtn.setEnabled(true);
                    Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_LONG).show();
                }});
            }
        }});
    }

    private void toggleFollow(V v) {
        if (!RumbleApi.get().loggedIn()) return;
        final boolean add = !v.followed;
        String type = v.channelType.isEmpty() ? "channel" : v.channelType;
        String slug = v.channelSlug.isEmpty() ? v.channelName : v.channelSlug;
        if (slug.isEmpty()) {
            Toast.makeText(this, Lang.t(this, "common.channelslug"), Toast.LENGTH_SHORT).show();
            return;
        }
        statusTxt.setText(add ? Lang.t(GridActivity.this, "common.following") : Lang.t(GridActivity.this, "common.unfollowing"));
        io.execute(new Runnable() { public void run() {
            try {
                RumbleApi.get().subscribe(type, slug, add);
                v.followed = add;
                ui.post(new Runnable() { public void run() {
                    statusTxt.setText(videos.size() + Lang.t(GridActivity.this, "common.videos"));
                    Toast.makeText(GridActivity.this, add ? Lang.t(GridActivity.this, "common.followed") : Lang.t(GridActivity.this, "common.unfollowed"), Toast.LENGTH_SHORT).show();
                }});
            } catch (Exception e) {
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_LONG).show();
                }});
            }
        }});
    }

    private void addWatchLater(V v) {
        if (v.fid == 0) { Toast.makeText(this, Lang.t(this, "common.novideoid"), Toast.LENGTH_SHORT).show(); return; }
        io.execute(new Runnable() { public void run() {
            try {
                RumbleApi.get().playlistAdd(v.fid);
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.fav_added"), Toast.LENGTH_SHORT).show();
                }});
            } catch (Exception e) {
                ui.post(new Runnable() { public void run() {
                    Toast.makeText(GridActivity.this, Lang.t(GridActivity.this, "common.error") + e.getMessage(), Toast.LENGTH_LONG).show();
                }});
            }
        }});
    }

    // ---------- Adapter ----------

    private class GridAdapter extends BaseAdapter {
        private boolean pillMode() { return mode.equals("pills") || mode.equals("following"); }

        public int getCount() {
            return pillMode() ? collections.size() : videos.size();
        }
        public Object getItem(int p) { return pillMode() ? collections.get(p) : videos.get(p); }
        public long getItemId(int p) { return p; }

        public View getView(int pos, View cv, ViewGroup parent) {
            V v = (V) getItem(pos);
            LinearLayout cell;
            if (cv instanceof LinearLayout) {
                cell = (LinearLayout) cv;
            } else {
                cell = new LinearLayout(GridActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                int pad = dp(8);
                cell.setPadding(pad, pad, pad, pad);

                FrameLayout thumbWrap = new FrameLayout(GridActivity.this);
                ImageView iv = new ImageView(GridActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setAdjustViewBounds(true);
                thumbWrap.addView(iv, new FrameLayout.LayoutParams(-1, -2));
                TextView dur = new TextView(GridActivity.this);
                dur.setTextSize(11);
                dur.setTextColor(Color.WHITE);
                dur.setBackgroundColor(Color.argb(180, 0, 0, 0));
                dur.setPadding(dp(6), dp(2), dp(6), dp(2));
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
                dlp.bottomMargin = dp(4); dlp.rightMargin = dp(4);
                thumbWrap.addView(dur, dlp);
                TextView live = new TextView(GridActivity.this);
                live.setText("LIVE");
                live.setTextSize(11);
                live.setTextColor(Color.WHITE);
                live.setBackgroundColor(Color.RED);
                live.setPadding(dp(6), dp(2), dp(6), dp(2));
                FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
                llp.topMargin = dp(4); llp.leftMargin = dp(4);
                thumbWrap.addView(live, llp);
                LinearLayout.LayoutParams twp = new LinearLayout.LayoutParams(-1, -2);
                cell.addView(thumbWrap, twp);

                TextView title = new TextView(GridActivity.this);
                title.setId(10);
                title.setTextSize(13);
                title.setTextColor(Color.WHITE);
                title.setMaxLines(2);
                title.setPadding(0, dp(6), 0, 0);
                cell.addView(title, new LinearLayout.LayoutParams(-1, -2));

                TextView meta = new TextView(GridActivity.this);
                meta.setId(11);
                meta.setTextSize(11);
                meta.setTextColor(Color.GRAY);
                meta.setPadding(0, dp(2), 0, 0);
                cell.addView(meta, new LinearLayout.LayoutParams(-1, -2));

                cell.setBackgroundColor(Brand.CELL);
            }
            ImageView iv = (ImageView) ((FrameLayout) ((LinearLayout) cell).getChildAt(0)).getChildAt(0);
            TextView dur = (TextView) ((FrameLayout) ((LinearLayout) cell).getChildAt(0)).getChildAt(1);
            TextView live = (TextView) ((FrameLayout) ((LinearLayout) cell).getChildAt(0)).getChildAt(2);
            TextView title = cell.findViewById(10);
            TextView meta = cell.findViewById(11);

            iv.setTag(v.thumb);
            ImageLoader.load(iv, v.thumb);
            title.setText(v.title);
            live.setVisibility(v.isLive ? View.VISIBLE : View.GONE);
            if (v.duration > 0) dur.setText(V.fmtDuration(v.duration));
            else dur.setText("");
            StringBuilder mb = new StringBuilder();
            if (!v.channelName.isEmpty()) mb.append(v.channelName);
            if (v.views > 0) {
                if (mb.length() > 0) mb.append("  ·  ");
                mb.append(V.fmtViews(v.views)).append(" ").append(Lang.t(GridActivity.this, "g.views"));
            }
            if (v.followed) { if (mb.length() > 0) mb.append("  "); mb.append("✓"); }
            meta.setText(mb.toString());
            cell.setBackground(Brand.cellBg(pos == selPos));
            return cell;
        }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
