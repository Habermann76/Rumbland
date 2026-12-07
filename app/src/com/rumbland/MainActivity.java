package com.rumbland;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Startbildschirm: Menu-Kacheln fuer alle Bereiche. */
public class MainActivity extends Activity {

    private static final int COLS = 4;

    private static class Item {
        final String label, sub, mode;
        Item(String l, String s, String m) { label = l; sub = s; mode = m; }
    }

    private final List<Item> items = new ArrayList<>();
    private GridView grid;
    private int selPos = -1;
    private TextView statusTxt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        RumbleApi.get().restoreSession(Store.get(this).session(), Store.get(this).username());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Brand.BG);
        root.setPadding(48, 36, 48, 36);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = new TextView(this);
        logo.setText("RUMBLAND");
        logo.setTextColor(Brand.GREEN);
        logo.setTextSize(34);
        logo.getPaint().setFakeBoldText(true);
        header.addView(logo);

        statusTxt = new TextView(this);
        statusTxt.setTextColor(Color.LTGRAY);
        statusTxt.setTextSize(15);
        statusTxt.setGravity(Gravity.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        header.addView(statusTxt, lp);
        root.addView(header);

        grid = new GridView(this);
        grid.setNumColumns(COLS);
        grid.setHorizontalSpacing(28);
        grid.setVerticalSpacing(28);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(android.R.color.transparent);

        buildItems();
        grid.setAdapter(new TileAdapter());
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            public void onItemClick(android.widget.AdapterView<?> p, View v, int pos, long id) {
                open(items.get(pos));
            }
        });
        grid.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                selPos = pos;
                if (grid.getAdapter() != null) ((BaseAdapter) grid.getAdapter()).notifyDataSetChanged();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(grid, glp);
        setContentView(root);
        updateStatus();
        // Erster Start: Sprache waehlen (einmalig, in Settings aenderbar)
        if (!Lang.isChosen(this)) {
            new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
                public void run() {
                    if (!isFinishing() && !isDestroyed()) Lang.pick(MainActivity.this, null);
                }
            }, 600);
        }
        // Spenden-Dialog nach ~2s (bleibt bis weggeklickt)
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            public void run() {
                if (!isFinishing()) DonateDialog.show(MainActivity.this);
            }
        }, 2000);
        // Update-Check beim Start (auto: nur Dialog wenn was Neues)
        new android.os.Handler(getMainLooper()).postDelayed(new Runnable() {
            public void run() {
                if (!isFinishing() && !isDestroyed() && !updateChecked) {
                    updateChecked = true;
                    SettingsActivity.checkUpdate(MainActivity.this, true);
                }
            }
        }, 5000);
    }

    private static boolean updateChecked = false;

    @Override protected void onResume() {
        super.onResume();
        RumbleApi.get().restoreSession(Store.get(this).session(), Store.get(this).username());
        buildItems();
        grid.setAdapter(new TileAdapter());
        updateStatus();
    }

    private void updateStatus() {
        RumbleApi api = RumbleApi.get();
        String s = api.loggedIn()
                ? Lang.t(this, "m.loggedin") + api.username
                : Lang.t(this, "m.notloggedin");
        if (ProxyVpnService.tunnelActive) s += "  |  " + Lang.t(this, "m.tunnel") + ProxyManager.get(this).getStatus();
        else if (!AutoGeo.MODE_OFF.equals(AutoGeo.getMode(this)))
            s += "  |  " + Lang.t(this, "m.auto") + AutoGeo.modeLabel(AutoGeo.getMode(this));
        statusTxt.setText(s);
    }

    private void buildItems() {
        items.clear();
        items.add(new Item(Lang.t(this, "m.search"), Lang.t(this, "m.search.sub"), "search"));
        items.add(new Item(Lang.t(this, "m.live"), Lang.t(this, "m.live.sub"), "live"));
        items.add(new Item(Lang.t(this, "m.featured"), Lang.t(this, "m.featured.sub"), "featured"));
        items.add(new Item(Lang.t(this, "m.pills"), Lang.t(this, "m.pills.sub"), "pills"));
        if (RumbleApi.get().loggedIn()) {
            items.add(new Item(Lang.t(this, "m.subs"), Lang.t(this, "m.subs.sub"), "subs"));
            items.add(new Item(Lang.t(this, "m.following"), Lang.t(this, "m.following.sub"), "following"));
            items.add(new Item(Lang.t(this, "m.watchlater"), Lang.t(this, "m.watchlater.sub"), "watchlater"));
        }
        items.add(new Item(Lang.t(this, "m.favorites"), Lang.t(this, "m.favorites.sub"), "favorites"));
        items.add(new Item(Lang.t(this, "m.shorts"), Lang.t(this, "m.shorts.sub"), "shorts"));
        items.add(new Item(Lang.t(this, "m.settings"), Lang.t(this, "m.settings.sub"), "settings"));
        boolean in = RumbleApi.get().loggedIn();
        items.add(new Item(in ? Lang.t(this, "m.logout") : Lang.t(this, "m.login"),
                in ? RumbleApi.get().username : Lang.t(this, "m.login.sub"), "login"));
    }

    private String icon(String mode) {
        switch (mode) {
            case "search": return "\uD83D\uDD0D";
            case "live": return "\uD83D\uDD34";
            case "featured": return "\u2B50";
            case "pills": return "\uD83D\uDDD2";
            case "subs": return "\uD83D\uDCE1";
            case "following": return "\uD83D\uDC65";
            case "watchlater": return "\u23F1";
            case "favorites": return "\u2665";
            case "shorts": return "\uD83D\uDCF1";
            case "login": return "\uD83D\uDC64";
            case "settings": return "\u2699";
            default: return "\u2022";
        }
    }

    private void open(Item it) {
        if (it.mode.equals("search")) {
            startActivity(new Intent(this, SearchActivity.class));
        } else if (it.mode.equals("settings")) {
            startActivity(new Intent(this, SettingsActivity.class));
        } else if (it.mode.equals("login")) {
            if (RumbleApi.get().loggedIn()) {
                RumbleApi.get().logout();
                onResume();
            } else {
                startActivity(new Intent(this, LoginActivity.class));
            }
        } else {
            Intent i = new Intent(this, GridActivity.class);
            i.putExtra("mode", it.mode);
            startActivity(i);
        }
    }

    private class TileAdapter extends BaseAdapter {
        public int getCount() { return items.size(); }
        public Object getItem(int p) { return items.get(p); }
        public long getItemId(int p) { return p; }
        public View getView(int pos, View cv, ViewGroup p) {
            Item it = items.get(pos);
            LinearLayout cell;
            if (cv instanceof LinearLayout) {
                cell = (LinearLayout) cv;
            } else {
                cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(24, 30, 24, 30);
                TextView ic = new TextView(MainActivity.this);
                ic.setId(1);
                ic.setTextSize(44);
                ic.setGravity(Gravity.CENTER);
                cell.addView(ic, new LinearLayout.LayoutParams(-1, -2));
                TextView lb = new TextView(MainActivity.this);
                lb.setId(2);
                lb.setTextSize(17);
                lb.setTextColor(Color.WHITE);
                lb.setGravity(Gravity.CENTER);
                cell.addView(lb, new LinearLayout.LayoutParams(-1, -2));
                TextView sb = new TextView(MainActivity.this);
                sb.setId(3);
                sb.setTextSize(12);
                sb.setTextColor(Color.GRAY);
                sb.setGravity(Gravity.CENTER);
                cell.addView(sb, new LinearLayout.LayoutParams(-1, -2));
                cell.setBackgroundColor(Brand.CELL);
            }
            ((TextView) cell.findViewById(1)).setText(icon(it.mode));
            TextView lb = (TextView) cell.findViewById(2);
            lb.setText(it.label);
            lb.setTextColor(pos == selPos ? Brand.GREEN : Color.WHITE);
            ((TextView) cell.findViewById(3)).setText(it.sub);
            cell.setBackground(Brand.cellBg(pos == selPos));
            return cell;
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
