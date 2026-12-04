package com.rumbland;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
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

/** Suche: Sofort-Suche waehrend Tippen, Video-Grid + Kanal-Leiste. */
public class SearchActivity extends Activity {

    private EditText input;
    private GridView grid;
    private LinearLayout channelRow;
    private TextView statusTxt;
    private final List<V> videos = new ArrayList<>();
    private final List<V> channels = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private String lastQuery = "";
    private int geoRetries;
    private int selPos = -1;
    private Runnable debounce;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Brand.BG);
        root.setPadding(40, 28, 40, 28);

        // Suchzeile
        LinearLayout searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setHint(Lang.t(SearchActivity.this, "s.hint"));
        input.setHintTextColor(Color.GRAY);
        input.setTextColor(Color.WHITE);
        input.setTextSize(18);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        input.setBackgroundColor(Brand.INPUT);
        input.setPadding(24, 12, 24, 12);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        ilp.rightMargin = 16;
        searchBar.addView(input, ilp);

        TextView go = new TextView(this);
        go.setText(Lang.t(SearchActivity.this, "s.go"));
        go.setTextColor(Color.BLACK);
        go.setTextSize(16);
        go.setGravity(Gravity.CENTER);
        go.setBackgroundColor(Brand.GREEN);
        go.setPadding(32, 14, 32, 14);
        go.setFocusable(true);
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doSearch(input.getText().toString()); }
        });
        searchBar.addView(go);
        root.addView(searchBar);

        statusTxt = new TextView(this);
        statusTxt.setTextColor(Color.GRAY);
        statusTxt.setTextSize(14);
        statusTxt.setPadding(0, 12, 0, 8);
        root.addView(statusTxt);

        // Kanal-Leiste
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        channelRow = new LinearLayout(this);
        channelRow.setOrientation(LinearLayout.HORIZONTAL);
        hsv.addView(channelRow);
        root.addView(hsv);

        grid = new GridView(this);
        grid.setNumColumns(5);
        grid.setHorizontalSpacing(22);
        grid.setVerticalSpacing(22);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(android.R.color.transparent);
        grid.setClipToPadding(false);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(grid, glp);
        setContentView(root);

        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                final String q = s.toString().trim();
                if (debounce != null) ui.removeCallbacks(debounce);
                if (q.length() < 2) { videos.clear(); channels.clear(); refresh(); return; }
                debounce = new Runnable() { public void run() { doSearch(q); } };
                ui.postDelayed(debounce, 450);
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent ev) {
                if (action == EditorInfo.IME_ACTION_SEARCH) {
                    doSearch(input.getText().toString());
                    hideKeyboard();
                    return true;
                }
                return false;
            }
        });

        // Letzte Suchen als Chips? -> Statuszeile zeigt Hinweis
        statusTxt.setText(Store.get(this).recentSearches().isEmpty()
                ? Lang.t(SearchActivity.this, "s.empty")
                : Lang.t(SearchActivity.this, "s.last") + Store.get(this).recentSearches().get(0));
        // Vorgegebenen Suchbegriff (z.B. aus Kategorien)
        String q0 = getIntent().getStringExtra("q");
        if (q0 != null && q0.length() > 1) {
            input.setText(q0);
            doSearch(q0);
        }
        grid.setAdapter(new VideoAdapter());
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                V vd = videos.get(pos);
                Intent i = new Intent(SearchActivity.this, PlayerActivity.class);
                i.putExtra("fid", vd.fid);
                i.putExtra("title", vd.title);
                i.putExtra("thumb", vd.thumb);
                i.putExtra("permalink", vd.permalink);
                i.putExtra("pageUrl", vd.pageUrl);
                startActivity(i);
            }
        });
        grid.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                selPos = pos;
                if (grid.getAdapter() != null) ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    private void doSearch(final String q) {
        if (q == null || q.trim().length() < 2 || q.equals(lastQuery)) return;
        lastQuery = q.trim();
        geoRetries = 0;
        Store.get(this).addRecentSearch(lastQuery);
        statusTxt.setText(Lang.t(SearchActivity.this, "s.searching") + lastQuery + " ...");
        io.execute(new Runnable() {
            public void run() {
                try {
                    RumbleApi api = RumbleApi.get();
                    JSONArray vArr = api.searchVideos(lastQuery, 0, 30);
                    final List<V> vv = new ArrayList<>();
                    for (int i = 0; i < vArr.length(); i++) {
                        JSONObject o = vArr.optJSONObject(i);
                        if (o != null) vv.add(V.fromMedia(o));
                    }
                    JSONArray cArr = null;
                    try {
                        JSONObject cd = api.collectionSearch(lastQuery);
                        cArr = cd == null ? null : cd.optJSONArray("items");
                    } catch (Exception ignored) {}
                    final JSONArray cc = cArr;
                    ui.post(new Runnable() { public void run() {
                        videos.clear(); videos.addAll(vv);
                        channels.clear();
                        if (cc != null) {
                            for (int i = 0; i < cc.length() && i < 10; i++) {
                                JSONObject o = cc.optJSONObject(i);
                                if (o == null) continue;
                                V c = new V();
                                c.title = o.optString("title", o.optString("name", ""));
                                c.thumb = o.optString("thumb", o.optString("thumbnail", ""));
                                c.channelName = c.title;
                                c.channelCollId = o.optString("id", "");
                                c.channelType = o.optString("type", "");
                                c.channelSlug = o.optString("slug", "");
                                c.channelRelUrl = o.optString("url", "");
                                channels.add(c);
                            }
                        }
                        refresh();
                        for (int i = 0; i < videos.size() && i < 12; i++) {
                            V w = videos.get(i);
                            if (!w.isLive) RumbleApi.warmDetails(w.fid);
                        }
                        statusTxt.setText(videos.size() + Lang.t(SearchActivity.this, "common.videos") + ", " + channels.size() + Lang.t(SearchActivity.this, "s.channels") + lastQuery + "\"");
                    }});
                } catch (Exception e) {
                    if (e instanceof RumbleApi.GeoBlockedException && geoRetries < 2) {
                        geoRetries++;
                        int st = GeoAuto.ensureTunnel(SearchActivity.this);
                        if (st == GeoAuto.STARTED || st == GeoAuto.ALREADY) {
                            ui.postDelayed(new Runnable() { public void run() { doSearch(lastQuery); }}, 4000);
                            return;
                        }
                    }
                    final String msg = e.getMessage();
                    ui.post(new Runnable() { public void run() {
                        statusTxt.setText(Lang.t(SearchActivity.this, "common.error") + (msg == null ? Lang.t(SearchActivity.this, "common.unknown") : msg)
                                + (e instanceof RumbleApi.GeoBlockedException ? Lang.t(SearchActivity.this, "s.geoblock") : ""));
                    }});
                }
            }
        });
    }

    private void refresh() {
        // Kanal-Kacheln neu aufbauen
        channelRow.removeAllViews();
        for (final V c : channels) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(12, 8, 12, 8);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(dp(96), dp(96));
            cell.addView(iv, ivp);
            TextView lb = new TextView(this);
            lb.setText(c.title);
            lb.setTextColor(Color.WHITE);
            lb.setTextSize(12);
            lb.setMaxLines(1);
            lb.setGravity(Gravity.CENTER);
            cell.addView(lb);
            ImageLoader.load(iv, c.thumb);
            cell.setPadding(8, 4, 8, 4);
            Brand.focusable(cell);
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { openChannel(c); }
            });
            channelRow.addView(cell);
        }
        channelRow.setVisibility(channels.isEmpty() ? View.GONE : View.VISIBLE);
        grid.setAdapter(new VideoAdapter());
    }

    private void openChannel(V c) {
        if (c.channelCollId == null || c.channelCollId.isEmpty()) {
            Toast.makeText(this, Lang.t(SearchActivity.this, "common.channelid"), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, GridActivity.class);
        i.putExtra("mode", "channel");
        i.putExtra("id", c.channelCollId);
        i.putExtra("name", c.title);
        startActivity(i);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private class VideoAdapter extends BaseAdapter {
        public int getCount() { return videos.size(); }
        public Object getItem(int p) { return videos.get(p); }
        public long getItemId(int p) { return p; }
        public View getView(int pos, View cv, ViewGroup parent) {
            V v = videos.get(pos);
            LinearLayout cell;
            if (cv instanceof LinearLayout) {
                cell = (LinearLayout) cv;
            } else {
                cell = new LinearLayout(SearchActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                int pad = dp(8);
                cell.setPadding(pad, pad, pad, pad);
                FrameLayout thumbWrap = new FrameLayout(SearchActivity.this);
                ImageView iv = new ImageView(SearchActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                thumbWrap.addView(iv, new FrameLayout.LayoutParams(-1, -2));
                TextView dur = new TextView(SearchActivity.this);
                dur.setTextSize(11);
                dur.setTextColor(Color.WHITE);
                dur.setBackgroundColor(Color.argb(180, 0, 0, 0));
                dur.setPadding(dp(6), dp(2), dp(6), dp(2));
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
                dlp.bottomMargin = dp(4); dlp.rightMargin = dp(4);
                thumbWrap.addView(dur, dlp);
                TextView live = new TextView(SearchActivity.this);
                live.setText("LIVE");
                live.setTextSize(11);
                live.setTextColor(Color.WHITE);
                live.setBackgroundColor(Color.RED);
                live.setPadding(dp(6), dp(2), dp(6), dp(2));
                FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
                llp.topMargin = dp(4); llp.leftMargin = dp(4);
                thumbWrap.addView(live, llp);
                cell.addView(thumbWrap, new LinearLayout.LayoutParams(-1, -2));
                TextView title = new TextView(SearchActivity.this);
                title.setId(10);
                title.setTextSize(13);
                title.setTextColor(Color.WHITE);
                title.setMaxLines(2);
                title.setPadding(0, dp(6), 0, 0);
                cell.addView(title, new LinearLayout.LayoutParams(-1, -2));
                TextView meta = new TextView(SearchActivity.this);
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
            dur.setText(v.duration > 0 ? V.fmtDuration(v.duration) : "");
            StringBuilder mb = new StringBuilder();
            if (!v.channelName.isEmpty()) mb.append(v.channelName);
            if (v.views > 0) {
                if (mb.length() > 0) mb.append("  ·  ");
                mb.append(V.fmtViews(v.views)).append(" Views");
            }
            meta.setText(mb.toString());
            cell.setBackground(Brand.cellBg(pos == selPos));
            return cell;
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
