package com.rumbland;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Login: Rumble-Account (user.login + MD5Ex-Hashes). */
public class LoginActivity extends Activity {

    private EditText userInput, passInput;
    private TextView statusTxt;
    private Button loginBtn;
    private LinearLayout pairPanel;
    private TextView pairCodeTxt;
    private String pairCode;
    private long pairDeadline;
    private boolean pairing;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Brand.BG);
        root.setPadding(80, 60, 80, 60);

        TextView title = new TextView(this);
        title.setText("Rumble Login");
        title.setTextColor(Brand.GREEN);
        title.setTextSize(30);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Fuer Abos, Watch Later & Follow");
        hint.setTextColor(Color.GRAY);
        hint.setTextSize(15);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 8, 0, 40);
        root.addView(hint);

        userInput = field("Benutzername / E-Mail");
        root.addView(userInput);

        passInput = field("Passwort");
        passInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        root.addView(passInput);

        loginBtn = new Button(this);
        loginBtn.setText("Anmelden");
        loginBtn.setTextSize(18);
        loginBtn.setBackgroundColor(Brand.GREEN);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 40, 0, 20);
        loginBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doLogin(); }
        });
        root.addView(loginBtn, bp);

        Button codeBtn = new Button(this);
        codeBtn.setText("Per Code anmelden (empfohlen)");
        codeBtn.setTextSize(16);
        codeBtn.setBackgroundColor(Brand.INPUT);
        codeBtn.setTextColor(Brand.GREEN);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, 20);
        codeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startPairing(); }
        });
        root.addView(codeBtn, cp);

        // --- Pairing-Panel (initial versteckt) ---
        pairPanel = new LinearLayout(this);
        pairPanel.setOrientation(LinearLayout.VERTICAL);
        pairPanel.setGravity(Gravity.CENTER_HORIZONTAL);
        pairPanel.setVisibility(View.GONE);

        TextView pairHint = new TextView(this);
        pairHint.setText("Oeffne auf Handy oder PC:\nrumble.com/pair");
        pairHint.setTextColor(Color.WHITE);
        pairHint.setTextSize(20);
        pairHint.setGravity(Gravity.CENTER);
        pairHint.setPadding(0, 30, 0, 10);
        pairPanel.addView(pairHint);

        pairCodeTxt = new TextView(this);
        pairCodeTxt.setTextColor(Brand.GREEN);
        pairCodeTxt.setTextSize(52);
        pairCodeTxt.setGravity(Gravity.CENTER);
        pairPanel.addView(pairCodeTxt);

        TextView pairSub = new TextView(this);
        pairSub.setText("Code eingeben und warten...");
        pairSub.setTextColor(Color.GRAY);
        pairSub.setTextSize(15);
        pairSub.setGravity(Gravity.CENTER);
        pairSub.setPadding(0, 10, 0, 10);
        pairPanel.addView(pairSub);

        Button pairCancel = new Button(this);
        pairCancel.setText("Abbrechen");
        pairCancel.setTextSize(15);
        pairCancel.setBackgroundColor(Brand.INPUT);
        pairCancel.setTextColor(Color.WHITE);
        pairCancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { stopPairing(); }
        });
        pairPanel.addView(pairCancel);
        root.addView(pairPanel);

        statusTxt = new TextView(this);
        statusTxt.setTextColor(Color.LTGRAY);
        statusTxt.setTextSize(14);
        statusTxt.setGravity(Gravity.CENTER);
        root.addView(statusTxt);

        setContentView(root);

        passInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int action, KeyEvent ev) {
                if (action == EditorInfo.IME_ACTION_DONE) { doLogin(); return true; }
                return false;
            }
        });
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Color.GRAY);
        e.setTextColor(Color.WHITE);
        e.setTextSize(18);
        e.setSingleLine(true);
        e.setPadding(24, 16, 24, 16);
        e.setBackgroundColor(Brand.INPUT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 10, 0, 10);
        e.setLayoutParams(lp);
        return e;
    }

    private void doLogin() {
        final String u = userInput.getText().toString().trim();
        final String p = passInput.getText().toString();
        if (u.isEmpty() || p.isEmpty()) {
            statusTxt.setText("Bitte Benutzername und Passwort eingeben");
            return;
        }
        loginBtn.setEnabled(false);
        statusTxt.setText("Login laeuft...");
        io.execute(new Runnable() {
            public void run() {
                try {
                    RumbleApi.get().login(u, p);
                    ui.post(new Runnable() { public void run() {
                        Toast.makeText(LoginActivity.this, "Angemeldet als " + u, Toast.LENGTH_LONG).show();
                        finish();
                    }});
                } catch (Exception e) {
                    final String msg = e.getMessage();
                    android.util.Log.w("Rumbland", "login failed", e);
                    ui.post(new Runnable() { public void run() {
                        loginBtn.setEnabled(true);
                        statusTxt.setText("Login fehlgeschlagen: " + msg);
                    }});
                }
            }
        });
    }

    // ---------- TV-Pairing (rumble.com/tv) ----------

    private void startPairing() {
        userInput.setVisibility(View.GONE);
        passInput.setVisibility(View.GONE);
        loginBtn.setVisibility(View.GONE);
        pairPanel.setVisibility(View.VISIBLE);
        pairCodeTxt.setText("...");
        statusTxt.setText("Pairing-Code wird angefordert...");
        pairing = true;
        String deviceId = android.provider.Settings.Secure.getString(
                getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
        if (deviceId == null || deviceId.isEmpty()) {
            // Fallback: persistente ID (ANDROID_ID kann null sein)
            deviceId = Store.get().deviceId();
            if (deviceId == null || deviceId.isEmpty()) {
                deviceId = java.util.UUID.randomUUID().toString().replace("-", "");
                Store.get().setDeviceId(deviceId);
            }
        }
        final String did = deviceId;
        io.execute(new Runnable() {
            public void run() {
                try {
                    final JSONObject d = RumbleApi.get().pairingCodeGet(did);
                    final String code = d.optString("regCode", "");
                    final long interval = Math.max(3, d.optLong("retryInterval", 5)) * 1000L;
                    final long duration = Math.max(60, d.optLong("retryDuration", 600)) * 1000L;
                    ui.post(new Runnable() { public void run() {
                        if (!pairing) return;
                        pairCode = code;
                        pairCodeTxt.setText(code);
                        pairDeadline = System.currentTimeMillis() + duration;
                        statusTxt.setText("Warte auf Bestaetigung auf rumble.com/tv ...");
                        ui.postDelayed(pairPoll, interval);
                    }});
                } catch (Exception e) {
                    ui.post(new Runnable() { public void run() {
                        pairing = false;
                        statusTxt.setText("Fehler: " + e.getMessage());
                        stopPairing();
                    }});
                }
            }
        });
    }

    private final Runnable pairPoll = new Runnable() {
        public void run() {
            if (!pairing || pairCode == null) return;
            if (System.currentTimeMillis() > pairDeadline) {
                statusTxt.setText("Code abgelaufen - bitte erneut versuchen");
                pairCodeTxt.setText("--");
                pairing = false;
                return;
            }
            final String code = pairCode;
            io.execute(new Runnable() {
                public void run() {
                    try {
                        final String st = RumbleApi.get().pairingCodeVerify(code);
                        ui.post(new Runnable() { public void run() {
                            if (!pairing) return;
                            if ("success".equalsIgnoreCase(st)) {
                                pairing = false;
                                statusTxt.setText("Angemeldet als " + RumbleApi.get().username);
                                Toast.makeText(LoginActivity.this,
                                        "Angemeldet als " + RumbleApi.get().username,
                                        Toast.LENGTH_LONG).show();
                                finish();
                            } else if ("incomplete".equalsIgnoreCase(st)) {
                                statusTxt.setText("Warte auf Bestaetigung ... (" + code + ")");
                                ui.postDelayed(pairPoll, 5000);
                            } else {
                                pairing = false;
                                statusTxt.setText("Login abgelehnt: " + st);
                            }
                        }});
                    } catch (Exception e) {
                        android.util.Log.w("Rumbland", "pairing verify failed", e);
                        ui.post(new Runnable() { public void run() {
                            if (!pairing) return;
                            statusTxt.setText("Verbindungsfehler, neuer Versuch ... (" + e.getMessage() + ")");
                            ui.postDelayed(pairPoll, 5000);
                        }});
                    }
                }
            });
        }
    };

    private void stopPairing() {
        pairing = false;
        pairCode = null;
        ui.removeCallbacks(pairPoll);
        pairPanel.setVisibility(View.GONE);
        userInput.setVisibility(View.VISIBLE);
        passInput.setVisibility(View.VISIBLE);
        loginBtn.setVisibility(View.VISIBLE);
        statusTxt.setText("");
    }

    @Override protected void onDestroy() {
        pairing = false;
        ui.removeCallbacks(pairPoll);
        super.onDestroy();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
