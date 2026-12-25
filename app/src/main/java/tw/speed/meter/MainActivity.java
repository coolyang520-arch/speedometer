package tw.speed.meter;

import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private static final int REQ = 1;
    private static final int MODE_DIAL = 0, MODE_DIGITAL = 1, MODE_HUD = 2;
    private static final int BG = Color.parseColor("#0E1116"), BG_ALERT = Color.parseColor("#1C0D0C"),
            CARD = Color.parseColor("#171B22"), LINE = Color.parseColor("#262C36"),
            INK = Color.parseColor("#F2F4F7"), MUTED = Color.parseColor("#9AA3AF"),
            AMBER = Color.parseColor("#FFA41B"), RED = Color.parseColor("#FF5A4E"),
            HUD_GREEN = Color.parseColor("#7CF5B0");

    private LocationManager lm;
    private SharedPreferences prefs;

    // 畫面
    private FrameLayout frame;
    private ScrollView mainScroll, settingsScroll;
    private LinearLayout mainRoot, digitalBox, skinSection, hudBox, banner;
    private DialView dial;
    private SegBar seg;
    private TextView gpsTv, skinNameTv, distTv, timeTv, avgTv, maxTv, startBtn, digNum, bannerTitle, bannerSub;
    private TextView hudNum, hudLimit, hudKm, limitTv;
    private final LinearLayout[] skinBtns = new LinearLayout[DialView.SKINS.length];
    private final List<TextView[]> modeSegs = new ArrayList<>();
    private final TextView[] presetBtns = new TextView[4];
    private static final int[] PRESETS = {30, 40, 50, 60};

    // 狀態
    private int mode = MODE_DIAL, lastNormalMode = MODE_DIAL;
    private int limit = 50;
    private boolean vibOn = true, soundOn = false, keepOn = true, over = false;
    private long lastBuzz = 0;
    private float curKmh = 0;
    private float fixKmh = 0, accel = 0; // accel: km/h 每秒
    private long fixAt = 0;

    /** 兩次 GPS 之間，依加減速趨勢先移動指針（最多預判 0.8 秒）。 */
    private final Runnable predictor = new Runnable() {
        @Override public void run() {
            if (fixAt > 0) {
                float t = Math.min(0.8f, (SystemClock.elapsedRealtime() - fixAt) / 1000f);
                float est = Math.max(0f, fixKmh + accel * t);
                if (fixKmh == 0 && accel <= 0) est = 0;
                dial.setSpeed(est);
            }
            handler.postDelayed(this, 50);
        }
    };
    private Location last;
    private long lastFixTime = 0;
    private boolean running = false;
    private long elapsedMs = 0, runStart = 0;
    private double tripM = 0, odoKm = 0;
    private float maxKmh = 0;
    private ToneGenerator tone;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            updateStats();
            if (lastFixTime > 0 && System.currentTimeMillis() - lastFixTime > 4000) {
                setGps("GPS 訊號中斷", "#FFB300");
                fixAt = 0; accel = 0; fixKmh = 0;
                showSpeed(0);
            }
            handler.postDelayed(this, 1000);
        }
    };

    // ---------- 小工具 ----------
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

    private TextView button(String s, float sp, int fg, int bg, int strokeColor) {
        TextView b = text(s, sp, fg, false);
        b.setGravity(Gravity.CENTER);
        b.setBackground(box(bg, 14, strokeColor == 0 ? 0 : 1, strokeColor));
        b.setMinHeight(dp(44));
        return b;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight, int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h, weight);
        l.topMargin = dp(top);
        return l;
    }

    private Typeface cond(int style) { return Typeface.create("sans-serif-condensed", style); }

    // ---------- 建立畫面 ----------
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("meter", MODE_PRIVATE);
        odoKm = prefs.getFloat("odoKm", 0f);
        limit = prefs.getInt("limit", 50);
        vibOn = prefs.getBoolean("vib", true);
        soundOn = prefs.getBoolean("sound", false);
        keepOn = prefs.getBoolean("keepOn", true);
        applyKeepOn();
        try { tone = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90); } catch (Exception ignored) {}

        frame = new FrameLayout(this);
        frame.setBackgroundColor(BG);
        buildMain();
        buildSettings();
        buildHud();
        setContentView(frame);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);

        int saved = 0;
        String id = prefs.getString("skin", "classic");
        for (int i = 0; i < DialView.SKINS.length; i++) if (DialView.SKINS[i].id.equals(id)) saved = i;
        selectSkin(saved);
        int m = prefs.getInt("mode", MODE_DIAL);
        lastNormalMode = m == MODE_HUD ? MODE_DIAL : m;
        setMode(m == MODE_HUD ? MODE_DIAL : m);
        refreshLimitUi();
        updateStats();
        showSpeed(0);
    }

    private void buildMain() {
        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setPadding(dp(20), dp(14), dp(20), dp(20));
        mainScroll.addView(mainRoot);
        frame.addView(mainScroll, new FrameLayout.LayoutParams(-1, -1));

        // 標題列
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("時速表", 22, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        gpsTv = text("等待 GPS…", 13, Color.parseColor("#FFB300"), false);
        gpsTv.setPadding(dp(10), dp(6), dp(10), dp(6));
        gpsTv.setBackground(box(Color.parseColor("#1F1A10"), 999, 0, 0));
        top.addView(gpsTv);
        TextView gear = button("設定", 14, Color.parseColor("#C9D0DA"), CARD, LINE);
        gear.setPadding(dp(12), 0, dp(12), 0);
        gear.setOnClickListener(v -> openSettings(true));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, dp(44));
        gl.leftMargin = dp(8);
        top.addView(gear, gl);
        mainRoot.addView(top);

        // 超速提示條
        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setPadding(dp(16), dp(12), dp(16), dp(12));
        banner.setBackground(box(RED, 16, 0, 0));
        bannerTitle = text("超速！", 18, Color.parseColor("#1C0503"), true);
        bannerSub = text("", 13, Color.parseColor("#1C0503"), false);
        banner.addView(bannerTitle);
        banner.addView(bannerSub);
        banner.setVisibility(View.GONE);
        mainRoot.addView(banner, lp(-1, -2, 0, 12));

        // 模式切換
        mainRoot.addView(modeSegment(), lp(-1, dp(46), 0, 12));

        // 錶盤
        dial = new DialView(this);
        dial.setOdometer(odoKm);
        LinearLayout.LayoutParams dlp = lp(-1, -2, 0, 14);
        dlp.leftMargin = dp(4); dlp.rightMargin = dp(4);
        mainRoot.addView(dial, dlp);

        // 數位大字
        digitalBox = new LinearLayout(this);
        digitalBox.setOrientation(LinearLayout.VERTICAL);
        digitalBox.setGravity(Gravity.CENTER_HORIZONTAL);
        digNum = text("0", 150, INK, false);
        digNum.setTypeface(cond(Typeface.NORMAL));
        digNum.setIncludeFontPadding(false);
        digNum.setGravity(Gravity.CENTER);
        digitalBox.addView(digNum, new LinearLayout.LayoutParams(-1, -2));
        digitalBox.addView(text("公里 / 小時", 18, MUTED, false));
        seg = new SegBar(this);
        digitalBox.addView(seg, lp(-1, dp(26), 0, 22));
        LinearLayout ticks = new LinearLayout(this);
        String[] tl = {"0", "30", "60", "90", "120"};
        for (int i = 0; i < tl.length; i++) {
            TextView t = text(tl[i], 13, MUTED, false);
            t.setGravity(i == 0 ? Gravity.START : i == tl.length - 1 ? Gravity.END : Gravity.CENTER);
            ticks.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        digitalBox.addView(ticks, lp(-1, -2, 0, 6));
        mainRoot.addView(digitalBox, lp(-1, -2, 0, 18));

        // 換錶盤
        skinSection = new LinearLayout(this);
        skinSection.setOrientation(LinearLayout.VERTICAL);
        LinearLayout lab = new LinearLayout(this);
        lab.addView(text("更換錶盤", 13, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        skinNameTv = text("", 13, Color.parseColor("#C9D0DA"), false);
        lab.addView(skinNameTv);
        skinSection.addView(lab);
        for (int row = 0; row < 2; row++) {
            LinearLayout r = new LinearLayout(this);
            for (int col = 0; col < 3; col++) {
                final int i = row * 3 + col;
                DialView.Skin s = DialView.SKINS[i];
                LinearLayout btn = new LinearLayout(this);
                btn.setGravity(Gravity.CENTER);
                View dot = new View(this);
                GradientDrawable dg = new GradientDrawable();
                dg.setShape(GradientDrawable.OVAL); dg.setColor(s.face0);
                dg.setStroke(dp(2), s.id.equals("classic") ? Color.parseColor("#C9CED4") : s.id.equals("cream") ? s.needle : s.tick);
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
            skinSection.addView(r, lp(-1, dp(46), 0, 8));
        }
        mainRoot.addView(skinSection, lp(-1, -2, 0, 12));

        // 行程數據
        LinearLayout stats = new LinearLayout(this);
        stats.setBaselineAligned(false);
        distTv = statCell(stats, "距離 km", false, 1f);
        timeTv = statCell(stats, "時間", false, 1.25f);
        avgTv = statCell(stats, "平均 km/h", false, 1f);
        maxTv = statCell(stats, "最高 km/h", true, 1f);
        mainRoot.addView(stats, lp(-1, -2, 0, 14));

        // 按鈕
        mainRoot.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout btns = new LinearLayout(this);
        startBtn = text("開始行程", 18, Color.parseColor("#1A1206"), true);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setBackground(box(AMBER, 18, 0, 0));
        startBtn.setOnClickListener(v -> toggleRun());
        LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(0, -1, 1);
        sbl.rightMargin = dp(10);
        btns.addView(startBtn, sbl);
        TextView reset = button("歸零", 16, Color.parseColor("#E3E7ED"), CARD, Color.parseColor("#2E3541"));
        reset.setBackground(box(CARD, 18, 1, Color.parseColor("#2E3541")));
        reset.setOnClickListener(v -> resetTrip());
        btns.addView(reset, new LinearLayout.LayoutParams(dp(96), -1));
        mainRoot.addView(btns, lp(-1, dp(56), 0, 16));
    }

    private LinearLayout modeSegment() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(4), dp(4), dp(4), dp(4));
        wrap.setBackground(box(CARD, 14, 0, 0));
        String[] names = {"錶盤", "數位", "HUD"};
        TextView[] tvs = new TextView[3];
        for (int i = 0; i < 3; i++) {
            final int m = i;
            TextView t = text(names[i], 15, MUTED, false);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> setMode(m));
            wrap.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
            tvs[i] = t;
        }
        modeSegs.add(tvs);
        return wrap;
    }

    private TextView statCell(LinearLayout parent, String label, boolean accent, float weight) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(dp(10), dp(8), dp(6), dp(8));
        cell.setBackground(box(CARD, 14, 0, 0));
        TextView l = text(label, 12, MUTED, false);
        l.setSingleLine(true);
        l.setEllipsize(TextUtils.TruncateAt.END);
        cell.addView(l);
        TextView v = text("0", 24, accent ? AMBER : INK, false);
        v.setTypeface(cond(Typeface.BOLD));
        v.setSingleLine(true);
        if (Build.VERSION.SDK_INT >= 26) {
            v.setAutoSizeTextTypeUniformWithConfiguration(14, 24, 1, TypedValue.COMPLEX_UNIT_SP);
            v.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(34)));
        }
        cell.addView(v);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, -1, weight);
        if (parent.getChildCount() < 3) l2.rightMargin = dp(8);
        parent.addView(cell, l2);
        return v;
    }

    private void buildSettings() {
        settingsScroll = new ScrollView(this);
        settingsScroll.setBackgroundColor(BG);
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setPadding(dp(20), dp(14), dp(20), dp(24));
        settingsScroll.addView(s);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = button("‹ 返回", 15, Color.parseColor("#C9D0DA"), CARD, LINE);
        back.setPadding(dp(12), 0, dp(12), 0);
        back.setOnClickListener(v -> openSettings(false));
        top.addView(back, new LinearLayout.LayoutParams(-2, dp(44)));
        TextView t = text("提醒與設定", 22, INK, true);
        t.setPadding(dp(12), 0, 0, 0);
        top.addView(t);
        s.addView(top);

        // 超速提醒
        s.addView(text("超速提醒：超過這個速度就提醒", 13, MUTED, false), lp(-1, -2, 0, 18));
        LinearLayout c1 = card();
        LinearLayout stepper = new LinearLayout(this);
        stepper.setGravity(Gravity.CENTER_VERTICAL);
        TextView minus = button("−", 26, INK, BG, Color.parseColor("#2E3541"));
        minus.setOnClickListener(v -> setLimit(limit - 5));
        stepper.addView(minus, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout mid = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER);
        limitTv = text("50", 54, AMBER, false);
        limitTv.setTypeface(cond(Typeface.BOLD));
        mid.addView(limitTv);
        TextView unit = text(" km/h", 15, MUTED, false);
        mid.addView(unit);
        stepper.addView(mid, new LinearLayout.LayoutParams(0, -2, 1));
        TextView plus = button("+", 26, INK, BG, Color.parseColor("#2E3541"));
        plus.setOnClickListener(v -> setLimit(limit + 5));
        stepper.addView(plus, new LinearLayout.LayoutParams(dp(56), dp(56)));
        c1.addView(stepper);
        LinearLayout presets = new LinearLayout(this);
        for (int i = 0; i < PRESETS.length; i++) {
            final int val = PRESETS[i];
            TextView pb = button(String.valueOf(val), 17, INK, BG, Color.parseColor("#2E3541"));
            pb.setOnClickListener(v -> setLimit(val));
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, dp(44), 1);
            if (i < PRESETS.length - 1) pl.rightMargin = dp(8);
            presets.addView(pb, pl);
            presetBtns[i] = pb;
        }
        c1.addView(presets, lp(-1, -2, 0, 12));
        c1.addView(switchRow("震動", null, vibOn, on -> { vibOn = on; prefs.edit().putBoolean("vib", on).apply(); }), lp(-1, -2, 0, 10));
        c1.addView(switchRow("提示音", null, soundOn, on -> { soundOn = on; prefs.edit().putBoolean("sound", on).apply(); }));
        s.addView(c1, lp(-1, -2, 0, 8));

        // 畫面
        s.addView(text("畫面", 13, MUTED, false), lp(-1, -2, 0, 18));
        LinearLayout c2 = card();
        c2.addView(text("顯示樣式", 16, INK, false));
        c2.addView(modeSegment(), lp(-1, dp(46), 0, 8));
        c2.addView(switchRow("螢幕保持常亮", "開著時螢幕不會自動關", keepOn, on -> {
            keepOn = on; prefs.edit().putBoolean("keepOn", on).apply(); applyKeepOn();
        }), lp(-1, -2, 0, 10));
        s.addView(c2, lp(-1, -2, 0, 8));

        TextView foot = text("不放廣告 · 不需要網路 · 資料只存在手機裡", 13, MUTED, false);
        foot.setGravity(Gravity.CENTER);
        s.addView(foot, lp(-1, -2, 0, 24));

        settingsScroll.setVisibility(View.GONE);
        frame.addView(settingsScroll, new FrameLayout.LayoutParams(-1, -1));
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(10));
        c.setBackground(box(CARD, 18, 0, 0));
        return c;
    }

    interface OnToggle { void set(boolean on); }

    private LinearLayout switchRow(String label, String sub, boolean on, OnToggle cb) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(text(label, 16, INK, false));
        if (sub != null) txt.addView(text(sub, 13, MUTED, false));
        row.addView(txt, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setContentDescription(label);
        sw.setOnCheckedChangeListener((b, c) -> cb.set(c));
        row.addView(sw);
        return row;
    }

    private void buildHud() {
        hudBox = new LinearLayout(this);
        hudBox.setOrientation(LinearLayout.VERTICAL);
        hudBox.setBackgroundColor(Color.BLACK);

        LinearLayout mirror = new LinearLayout(this);
        mirror.setGravity(Gravity.CENTER);
        mirror.setScaleX(-1f); // 左右相反，反射到擋風玻璃上才是正的
        hudNum = text("0", 190, HUD_GREEN, false);
        hudNum.setTypeface(cond(Typeface.NORMAL));
        hudNum.setIncludeFontPadding(false);
        mirror.addView(hudNum);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.setPadding(dp(28), 0, 0, 0);
        TextView u = text("km/h", 30, HUD_GREEN, false);
        u.setTypeface(cond(Typeface.NORMAL));
        side.addView(u);
        hudLimit = text("50", 34, HUD_GREEN, true);
        hudLimit.setGravity(Gravity.CENTER);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL); ring.setStroke(dp(6), HUD_GREEN);
        hudLimit.setBackground(ring);
        side.addView(hudLimit, lp(dp(84), dp(84), 0, 18));
        hudKm = text("0.0 km", 28, HUD_GREEN, false);
        hudKm.setTypeface(cond(Typeface.NORMAL));
        side.addView(hudKm, lp(-2, -2, 0, 16));
        mirror.addView(side);
        hudBox.addView(mirror, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView exit = button("結束 HUD", 14, HUD_GREEN, Color.parseColor("#050A07"), Color.parseColor("#1F3A2B"));
        exit.setPadding(dp(16), 0, dp(16), 0);
        exit.setOnClickListener(v -> setMode(lastNormalMode));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, dp(44));
        el.setMargins(dp(16), 0, 0, dp(12));
        hudBox.addView(exit, el);

        hudBox.setVisibility(View.GONE);
        frame.addView(hudBox, new FrameLayout.LayoutParams(-1, -1));
    }

    // ---------- 動作 ----------
    private void setMode(int m) {
        mode = m;
        if (m != MODE_HUD) lastNormalMode = m;
        prefs.edit().putInt("mode", m).apply();
        for (TextView[] tvs : modeSegs) {
            for (int i = 0; i < tvs.length; i++) {
                boolean on = i == m;
                tvs[i].setTextColor(on ? INK : MUTED);
                tvs[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                tvs[i].setBackground(on ? box(Color.parseColor("#2A303B"), 10, 0, 0) : null);
            }
        }
        boolean hud = m == MODE_HUD;
        if (hud) {
            settingsScroll.setVisibility(View.GONE);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            frame.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            frame.setSystemUiVisibility(0);
        }
        hudBox.setVisibility(hud ? View.VISIBLE : View.GONE);
        mainScroll.setVisibility(hud ? View.GONE : View.VISIBLE);
        dial.setVisibility(m == MODE_DIAL ? View.VISIBLE : View.GONE);
        skinSection.setVisibility(m == MODE_DIAL ? View.VISIBLE : View.GONE);
        digitalBox.setVisibility(m == MODE_DIGITAL ? View.VISIBLE : View.GONE);
        applyAlertColors();
    }

    private void openSettings(boolean show) {
        settingsScroll.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) settingsScroll.scrollTo(0, 0);
    }

    @Override public void onBackPressed() {
        if (settingsScroll.getVisibility() == View.VISIBLE) openSettings(false);
        else if (mode == MODE_HUD) setMode(lastNormalMode);
        else super.onBackPressed();
    }

    private void setLimit(int v) {
        limit = Math.max(10, Math.min(200, v));
        prefs.edit().putInt("limit", limit).apply();
        refreshLimitUi();
        showSpeed(curKmh);
    }

    private void refreshLimitUi() {
        limitTv.setText(String.valueOf(limit));
        hudLimit.setText(String.valueOf(limit));
        for (int i = 0; i < PRESETS.length; i++) {
            boolean on = PRESETS[i] == limit;
            presetBtns[i].setTextColor(on ? Color.parseColor("#1A1206") : INK);
            presetBtns[i].setBackground(on ? box(AMBER, 14, 0, 0) : box(BG, 14, 1, Color.parseColor("#2E3541")));
        }
    }

    private void applyKeepOn() {
        if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
        hudKm.setText(String.format(Locale.US, "%.1f km", km));
    }

    /** 把速度顯示到三種模式上，並處理超速提醒。 */
    private void showSpeed(float kmh) {
        curKmh = kmh;
        dial.setSpeed(kmh);
        String n = String.format(Locale.US, "%.0f", kmh);
        digNum.setText(n);
        hudNum.setText(n);

        boolean nowOver = kmh > limit;
        if (nowOver != over) { over = nowOver; applyAlertColors(); }
        seg.set(kmh, limit, over ? Color.parseColor("#3A2220") : Color.parseColor("#2A303B"));
        if (over) {
            bannerSub.setText(String.format(Locale.US, "已超過 %.0f km/h（提醒速度 %d）", kmh - limit, limit));
            long now = System.currentTimeMillis();
            if (now - lastBuzz > 3000) {
                lastBuzz = now;
                if (vibOn) buzz();
                if (soundOn && tone != null) tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 300);
            }
        }
    }

    private void applyAlertColors() {
        int bg = over ? BG_ALERT : BG;
        frame.setBackgroundColor(bg);
        mainScroll.setBackgroundColor(bg);
        getWindow().setStatusBarColor(mode == MODE_HUD ? Color.BLACK : bg);
        banner.setVisibility(over ? View.VISIBLE : View.GONE);
        digNum.setTextColor(over ? RED : INK);
        hudNum.setTextColor(over ? RED : HUD_GREEN);
    }

    private void buzz() {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (v == null) return;
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE));
        else v.vibrate(400);
    }

    private void setGps(String s, String color) {
        gpsTv.setText(s);
        gpsTv.setTextColor(Color.parseColor(color));
    }

    // ---------- GPS ----------
    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ);
        } else {
            start();
        }
        handler.post(ticker);
        handler.post(predictor);
    }

    @Override protected void onPause() {
        super.onPause();
        try { lm.removeUpdates(this); } catch (Exception ignored) {}
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(predictor);
        prefs.edit().putFloat("odoKm", (float) odoKm).apply();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (tone != null) tone.release();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == REQ && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) start();
        else setGps("需要位置權限", "#FF5252");
    }

    private void start() {
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) setGps("請開啟定位", "#FF5252");
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, this);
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

        long nowFix = SystemClock.elapsedRealtime();
        if (fixAt > 0) {
            float dtf = (nowFix - fixAt) / 1000f;
            if (dtf > 0.05f && dtf < 3f) {
                float a = (kmh - fixKmh) / dtf;
                accel = accel * 0.4f + Math.max(-25f, Math.min(25f, a)) * 0.6f;
            } else accel = 0;
        }
        if (kmh == 0) accel = 0;
        fixKmh = kmh; fixAt = nowFix;

        showSpeed(kmh);
        setGps(String.format(Locale.US, "GPS ±%.0f 公尺", loc.getAccuracy()), "#6BE39A");
        updateStats();
    }

    @Override public void onProviderDisabled(String p) { setGps("GPS 已關閉", "#FF5252"); }
    @Override public void onProviderEnabled(String p) { setGps("等待 GPS…", "#FFB300"); }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
}
