package com.steampro.scanner;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private JSONArray devices;
    private WebView web;
    private boolean viewing;
    private int current = -1;

    private final int bg = 0xff0a1525;
    private final int panel = 0xff16283c;
    private final int accent = 0xff20d9ed;
    private final int white = 0xffeff8ff;

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        prefs = getSharedPreferences("devices", MODE_PRIVATE);

        try {
            devices = new JSONArray(prefs.getString("items", "[]"));
        } catch (Exception e) {
            devices = new JSONArray();
        }

        if (b != null && b.getBoolean("viewing")
            && b.getInt("current", -1) >= 0
            && b.getInt("current") < devices.length()) {
            open(b.getInt("current"));
            return;
        }

        if (b != null && b.getBoolean("manage")) {
            manage();
            return;
        }

        if (devices.length() == 0) {
            scan();
        } else if (devices.length() == 1) {
            open(0);
        } else {
            int def = -1;
            String u = prefs.getString("defaultUrl", "");

            for (int i = 0; i < devices.length(); i++) {
                if (u.equals(devices.optJSONObject(i).optString("url"))) {
                    def = i;
                }
            }

            if (def >= 0) open(def);
            else manage();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("viewing", viewing);
        b.putBoolean("manage", !viewing);
        b.putInt("current", current);
    }

    private void save() {
        prefs.edit().putString("items", devices.toString()).apply();
    }

    private boolean valid(String s) {
        try {
            if (s == null) return false;

            Uri u = Uri.parse(s);

            if (u.getHost() == null || u.getUserInfo() != null) {
                return false;
            }

            if ("https".equalsIgnoreCase(u.getScheme())) {
                return true;
            }

            return "http".equalsIgnoreCase(u.getScheme())
                && "192.168.4.1".equals(u.getHost());

        } catch (Exception e) {
            return false;
        }
    }

    private void scan() {
        try {
            IntentIntegrator i = new IntentIntegrator(this);

            i.setDesiredBarcodeFormats(
                java.util.Collections.singletonList(
                    IntentIntegrator.QR_CODE
                )
            );

            i.setPrompt("کد QR دستگاه را مقابل دوربین بگیرید");
            i.setBeepEnabled(false);
            i.setOrientationLocked(false);
            i.initiateScan();

        } catch (Exception e) {
            Toast.makeText(this, "دوربین در دسترس نیست",
                Toast.LENGTH_LONG).show();
            manage();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);

        IntentResult r = IntentIntegrator.parseActivityResult(
            request, result, data
        );

        if (r == null) return;

        String s = r.getContents();

        if (s == null) {
            manage();
            return;
        }

        s = s.trim();

        if (!valid(s)) {
            Toast.makeText(this, "لینک دستگاه معتبر نیست",
                Toast.LENGTH_LONG).show();
            manage();
            return;
        }

        for (int i = 0; i < devices.length(); i++) {
            if (s.equals(devices.optJSONObject(i).optString("url"))) {
                open(i);
                return;
            }
        }

        try {
            String id = Uri.parse(s).getQueryParameter("device");
            JSONObject obj = new JSONObject();

            obj.put("url", s);

            if ("http".equalsIgnoreCase(Uri.parse(s).getScheme())) {
                obj.put("name", "دستگاه محلی " + (devices.length() + 1));
            } else {
                obj.put("name",
                    id == null || id.isEmpty()
                    ? "دستگاه " + (devices.length() + 1)
                    : "دستگاه " + id);
            }

            devices.put(obj);
            save();
            open(devices.length() - 1);

        } catch (Exception e) {
            manage();
        }
    }

    private void full(boolean yes) {
        getWindow().getDecorView().setSystemUiVisibility(
            yes ?
            View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            : View.SYSTEM_UI_FLAG_VISIBLE
        );
    }

    private void open(int index) {
        JSONObject obj = devices.optJSONObject(index);

        if (obj == null) {
            manage();
            return;
        }

        String url = obj.optString("url");

        if (!valid(url)) {
            manage();
            return;
        }

        destroyWeb();
        current = index;
        viewing = true;
        full(true);

        web = new WebView(this);
        web.setBackgroundColor(bg);

        WebSettings w = web.getSettings();
        w.setJavaScriptEnabled(true);
        w.setDomStorageEnabled(true);
        w.setAllowFileAccess(false);
        w.setAllowContentAccess(false);
        w.setCacheMode(WebSettings.LOAD_DEFAULT);
        w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.setJavaScriptCanOpenWindowsAutomatically(false);

        web.setWebChromeClient(new WebChromeClient());

        web.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String u) {
                return !valid(u);
            }

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView v, WebResourceRequest r
            ) {
                return !valid(r.getUrl().toString());
            }

            @Override
            public void onReceivedError(
                WebView v, WebResourceRequest r, WebResourceError e
            ) {
                if (r.isForMainFrame()) {
                    Toast.makeText(MainActivity.this,
                        "صفحه باز نشد؛ اتصال اینترنت یا وای‌فای دستگاه را بررسی کنید.",
                        Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onReceivedError(
                WebView v, int code, String desc, String url
            ) {
                if (android.os.Build.VERSION.SDK_INT < 23) {
                    Toast.makeText(MainActivity.this,
                        "خطا در اتصال", Toast.LENGTH_LONG).show();
                }
            }
        });

        setContentView(web);
        web.loadUrl(url);
    }

    private void destroyWeb() {
        if (web != null) {
            WebView old = web;
            web = null;
            old.stopLoading();

            if (old.getParent() instanceof ViewGroup) {
                ((ViewGroup) old.getParent()).removeView(old);
            }

            old.destroy();
        }
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView label(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        return t;
    }

    private TextView action(String s, Runnable run) {
        TextView t = label(s, 16, white);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        t.setBackground(shape(0xff176c82, 14));
        t.setOnClickListener(v -> run.run());
        return t;
    }

    private void add(LinearLayout l, View v) {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        l.addView(v, p);
    }

    private void manage() {
        destroyWeb();
        viewing = false;
        current = -1;
        full(false);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);

        LinearLayout l = new LinearLayout(this);
        l.setOrientation(1);
        l.setPadding(dp(20), dp(26), dp(20), dp(20));
        scroll.addView(l);

        add(l, label("دستگاه‌های من", 27, white));
        add(l, label("مدیریت دستگاه‌های ذخیره‌شده", 15, 0xffa4bbce));
        add(l, action("＋  اسکن دستگاه جدید", () -> scan()));

        for (int i = 0; i < devices.length(); i++) {
            final int n = i;
            JSONObject obj = devices.optJSONObject(i);

            if (obj == null) continue;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(1);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.setBackground(shape(panel, 18));

            TextView name = label(obj.optString("name"), 19, white);
            add(card, name);

            add(card, action("ورود به دستگاه", () -> open(n)));

            TextView more = label("ویرایش نام  /  حذف", 14, accent);
            more.setPadding(0, dp(8), 0, dp(8));
            more.setOnClickListener(v -> edit(n));

            add(card, more);
            add(l, card);
        }

        setContentView(scroll);
    }

    private void edit(int n) {
        if (n >= devices.length()) return;

        JSONObject obj = devices.optJSONObject(n);

        new AlertDialog.Builder(this)
            .setTitle("مدیریت دستگاه")
            .setItems(new String[]{
                "تغییر نام",
                "انتخاب به عنوان پیش‌فرض",
                "حذف دستگاه"
            }, (d, which) -> {

                if (which == 0) {
                    EditText e = new EditText(this);
                    e.setSingleLine(true);
                    e.setText(obj.optString("name"));

                    new AlertDialog.Builder(this)
                        .setTitle("نام دستگاه")
                        .setView(e)
                        .setPositiveButton("ذخیره", (a, b) -> {
                            String name = e.getText().toString().trim();

                            if (!name.isEmpty()) {
                                try {
                                    obj.put("name", name);
                                    save();
                                } catch (Exception ignored) {
                                }
                            }

                            manage();
                        })
                        .setNegativeButton("انصراف", null)
                        .show();

                } else if (which == 1) {

                    prefs.edit().putString(
                        "defaultUrl", obj.optString("url")
                    ).apply();

                    Toast.makeText(this,
                        "دستگاه پیش‌فرض انتخاب شد",
                        Toast.LENGTH_SHORT).show();

                    manage();

                } else {

                    new AlertDialog.Builder(this)
                        .setMessage("این دستگاه حذف شود؟")
                        .setPositiveButton("حذف", (a, b) -> {
                            devices.remove(n);
                            save();
                            manage();
                        })
                        .setNegativeButton("انصراف", null)
                        .show();
                }
            }).show();
    }

    @Override
    public void onBackPressed() {
        if (viewing && web != null) {
            if (web.canGoBack()) {
                web.goBack();
                return;
            }

            manage();
            return;
        }

        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        destroyWeb();
        super.onDestroy();
    }
}
