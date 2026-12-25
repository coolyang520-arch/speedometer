package tw.speed.meter;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private static final int REQ = 1;
    private static final int BG = Color.parseColor("#0E1116"), CARD = Color.parseColor("#171B22"),
            LINE = Color.parseColor("#262C36"), INK = Color.parseColor("#F2F4F7"),
            MUTED = Color.parseColor("#9AA3AF"), AMBER = Color.parseColor("#FFA41B");

    private LocationManager lm;
    private SharedPreferences prefs;
    private DialView dial;
    private TextView gpsTv, skinNameTv, distTv, timeTv, avgTv, maxTv, startBtn;
    private final LinearLayout[] skinBtns = new LinearLayout[DialView.SKINS.length];

    private Location last;
    private long lastFixTime = 0;
    private boolean running = false;
    private long elapsedMs = 0, runStart = 0;
    private double tripM = 0, odoKm = 0;
    private float maxKmh = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateStats();
            if (lastFixTime > 0 && System.currentTimeMillis() - lastFixTime > 4000) {
                setGps("GPS 訊號中斷", "#FFB300");
                dial.setSpeed(0);
            }
            handler.postDelayed(this, 1000);
        }
    };

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable box(int fill, int radiusDp, int strokeDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("meter", MODE_PRIVATE);
        odoKm = prefs.getFloat("odoKm", 0f);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(20));
        scroll.addView(root);

        // 標題列
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("時速表", 22, INK, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        gpsTv = text("等待 GPS…", 13, Color.parseColor("#FFB300"), false);
        gpsTv.setPadding(dp(10), dp(6), dp(10), dp(6));
        gpsTv.setBackground(box(Color.parseColor("#1F1A10"), 999, 0, 0));
        top.addView(gpsTv);
        root.addView(top);

        // 錶盤
        dial = new DialView(this);
        dial.setOdometer(odoKm);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(dp(4), dp(16), dp(4), dp(12));
        root.addView(dial, dlp);

        // 換錶盤
        LinearLayout lab = new LinearLayout(this);
        lab.addView(text("更換錶盤", 13, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        skinNameTv = text("", 13, Color.parseColor("#C9D0DA"), false);
        lab.addView(skinNameTv);
        root.addView(lab);
        for (int row = 0; row < 2; row++) {
            LinearLayout r = new LinearLayout(this);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, dp(46));
            rlp.topMargin = dp(8);
            for (int col = 0; col < 3; col++) {
                final int i = row * 3 + col;
                DialView.Skin s = DialView.SKINS[i];
                LinearLayout btn = new LinearLayout(this);
                btn.setGravity(Gravity.CENTER);
                View dot = new View(this);
                GradientDrawable dg = new GradientDrawable();
                dg.setShape(GradientDrawable.OVAL); dg.setColor(s.face0); dg.setStroke(dp(2), s.needle == s.red ? s.tick : s.needle);
                if (s.id.equals("classic")) dg.setStroke(dp(2), Color.parseColor("#C9CED4"));
                if (s.id.equals("cream")) dg.setStroke(dp(2), s.needle);
                dot.setBackground(dg);
                LinearLayout.LayoutParams dotp = new LinearLayout.LayoutParams(dp(14), dp(14));
                dotp.rightMargin = dp(8);
                btn.addView(dot, dotp);
                btn.addView(text(s.name, 14, Color.parseColor("#E3E7ED"), false));
                btn.setOnClickListener(v -> selectSkin(i));
                btn.setContentDescription(s.name);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -1, 1);
                if (col < 2) blp.rightMargin = dp(8);
                r.addView(btn, blp);
                skinBtns[i] = btn;
            }
            root.addView(r, rlp);
        }

        // 行程數據
        LinearLayout stats = new LinearLayout(this);
        stats.setBaselineAligned(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = dp(14);
        distTv = statCell(stats, "距離 km", false);
        timeTv = statCell(stats, "時間", false);
        ((LinearLayout.LayoutParams) ((View) timeTv.getParent()).getLayoutParams()).weight = 1.25f;
        avgTv = statCell(stats, "平均 km/h", false);
        maxTv = statCell(stats, "最高 km/h", true);
        root.addView(stats, slp);

        // 按鈕
        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout btns = new LinearLayout(this);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(56));
        bl.topMargin = dp(16);
        startBtn = text("開始行程", 18, Color.parseColor("#1A1206"), true);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setBackground(box(AMBER, 18, 0, 0));
        startBtn.setOnClickListener(v -> toggleRun());
        LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(0, -1, 1);
        sbl.rightMargin = dp(10);
        btns.addView(startBtn, sbl);
        TextView reset = text("歸零", 16, Color.parseColor("#E3E7ED"), false);
        reset.setGravity(Gravity.CENTER);
        reset.setBackground(box(CARD, 18, 1, Color.parseColor("#2E3541")));
        reset.setOnClickListener(v -> resetTrip());
        btns.addView(reset, new LinearLayout.LayoutParams(dp(96), -1));
        root.addView(btns, bl);

        setContentView(scroll);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);

        int saved = 0;
        String id = prefs.getString("skin", "classic");
        for (int i = 0; i < DialView.SKINS.length; i++) if (DialView.SKINS[i].id.equals(id)) saved = i;
        selectSkin(saved);
        updateStats();
    }

    private TextView statCell(LinearLayout parent, String label, boolean accent) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(10), dp(8), dp(6), dp(8));
        cell.setBackground(box(CARD, 14, 0, 0));
        TextView l = text(label, 12, MUTED, false);
        l.setSingleLine(true);
        l.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(l);
        TextView v = text("0", 24, accent ? AMBER : INK, false);
        v.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        v.setSingleLine(true);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            v.setAutoSizeTextTypeUniformWithConfiguration(14, 24, 1, TypedValue.COMPLEX_UNIT_SP);
            v.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(34)));
        }
        cell.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
        if (parent.getChildCount() < 3) lp.rightMargin = dp(8);
        parent.addView(cell, lp);
        return v;
    }

    private void selectSkin(int i) {
        DialView.Skin s = DialView.SKINS[i];
        dial.setSkin(s);
        skinNameTv.setText(s.name);
        for (int j = 0; j < skinBtns.length; j++) {
            boolean on = j == i;
            skinBtns[j].setBackground(on ? box(Color.parseColor("#262C36"), 12, 2, AMBER) : box(CARD, 12, 1, LINE));
        }
        prefs.edit().putString("skin", s.id).apply();
    }

    private void toggleRun() {
        if (running) {
            elapsedMs += SystemClock.elapsedRealtime() - runStart;
            running = false;
            startBtn.setText("繼續行程");
        } else {
            runStart = SystemClock.elapsedRealtime();
            running = true;
            startBtn.setText("暫停行程");
        }
        updateStats();
    }

    private void resetTrip() {
        if (running) runStart = SystemClock.elapsedRealtime();
        elapsedMs = 0; tripM = 0; maxKmh = 0;
        if (!running) startBtn.setText("開始行程");
        updateStats();
    }

    private long elapsed() {
        return elapsedMs + (running ? SystemClock.elapsedRealtime() - runStart : 0);
    }

    private void updateStats() {
        long sec = elapsed() / 1000;
        double km = tripM / 1000.0;
        distTv.setText(String.format(Locale.US, "%.2f", km));
        if (sec >= 3600) timeTv.setText(String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60));
        else timeTv.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
        avgTv.setText(sec > 0 ? String.format(Locale.US, "%.0f", km / (sec / 3600.0)) : "0");
        maxTv.setText(String.format(Locale.US, "%.0f", maxKmh));
    }

    private void setGps(String s, String color) {
        gpsTv.setText(s);
        gpsTv.setTextColor(Color.parseColor(color));
    }

    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ);
        } else {
            start();
        }
        handler.post(ticker);
    }

    @Override protected void onPause() {
        super.onPause();
        try { lm.removeUpdates(this); } catch (Exception ignored) {}
        handler.removeCallbacks(ticker);
        prefs.edit().putFloat("odoKm", (float) odoKm).apply();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == REQ && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) start();
        else setGps("需要位置權限", "#FF5252");
    }

    private void start() {
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) setGps("請開啟定位", "#FF5252");
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, this);
        } catch (SecurityException e) {
            setGps("沒有位置權限", "#FF5252");
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        float mps;
        if (loc.hasSpeed()) mps = loc.getSpeed();
        else if (last != null) {
            float dt = (loc.getTime() - last.getTime()) / 1000f;
            mps = dt > 0 ? loc.distanceTo(last) / dt : 0;
        } else mps = 0;

        float kmh = mps * 3.6f;
        if (kmh < 1.5f) kmh = 0; // 靜止時過濾 GPS 飄移

        if (running && last != null && kmh > 0 && loc.getAccuracy() < 30) {
            float d = loc.distanceTo(last);
            if (d < 200) { tripM += d; odoKm += d / 1000.0; dial.setOdometer(odoKm); }
        }
        if (running && kmh > maxKmh) maxKmh = kmh;
        last = loc;
        lastFixTime = System.currentTimeMillis();

        dial.setSpeed(kmh);
        setGps(String.format(Locale.US, "GPS ±%.0f 公尺", loc.getAccuracy()), "#6BE39A");
        updateStats();
    }

    @Override public void onProviderDisabled(String p) { setGps("GPS 已關閉", "#FF5252"); }
    @Override public void onProviderEnabled(String p) { setGps("等待 GPS…", "#FFB300"); }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
}
