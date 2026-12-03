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

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Login: Rumble-Account (user.login + MD5Ex-Hashes). */
public class LoginActivity extends Activity {

    private EditText userInput, passInput;
    private TextView statusTxt;
    private Button loginBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.rgb(18, 18, 22));
        root.setPadding(80, 60, 80, 60);

        TextView title = new TextView(this);
        title.setText("Rumble Login");
        title.setTextColor(Color.rgb(255, 140, 0));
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
        loginBtn.setBackgroundColor(Color.rgb(255, 140, 0));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 40, 0, 20);
        loginBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doLogin(); }
        });
        root.addView(loginBtn, bp);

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
        e.setBackgroundColor(Color.rgb(35, 35, 45));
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
                    ui.post(new Runnable() { public void run() {
                        loginBtn.setEnabled(true);
                        statusTxt.setText("Login fehlgeschlagen: " + msg);
                    }});
                }
            }
        });
    }

    @Override public boolean dispatchKeyEvent(KeyEvent ev) {
        if (TvCursor.handleKey(this, ev)) return true;
        return super.dispatchKeyEvent(ev);
    }
}
