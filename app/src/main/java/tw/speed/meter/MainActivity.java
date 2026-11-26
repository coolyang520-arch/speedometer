package tw.speed.meter;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private static final int REQ = 1;
    private LocationManager lm;
    private TextView speedTv, unitTv, maxTv, statusTv;
    private float maxKmh = 0f;
    private Location last;
    private long lastFixTime = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // 若超過 4 秒沒新定位，顯示訊號中斷
    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (lastFixTime > 0 && System.currentTimeMillis() - lastFixTime > 4000) {
                statusTv.setText("GPS 訊號中斷，等待中…");
                statusTv.setTextColor(Color.parseColor("#FFB300"));
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0B0F14"));
        root.setPadding(40, 40, 40, 40);

        speedTv = new TextView(this);
        speedTv.setText("--");
        speedTv.setTextSize(150);
        speedTv.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        speedTv.setTextColor(Color.WHITE);
        speedTv.setGravity(Gravity.CENTER);

        unitTv = new TextView(this);
        unitTv.setText("公里 / 小時");
        unitTv.setTextSize(24);
        unitTv.setTextColor(Color.parseColor("#7FD1FF"));
        unitTv.setGravity(Gravity.CENTER);

        maxTv = new TextView(this);
        maxTv.setText("最高 0 km/h");
        maxTv.setTextSize(20);
        maxTv.setTextColor(Color.parseColor("#B0BEC5"));
        maxTv.setGravity(Gravity.CENTER);
        maxTv.setPadding(0, 60, 0, 0);

        statusTv = new TextView(this);
        statusTv.setText("等待 GPS 定位…（請在戶外）");
        statusTv.setTextSize(16);
        statusTv.setTextColor(Color.parseColor("#FFB300"));
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setPadding(0, 20, 0, 40);

        Button reset = new Button(this);
        reset.setText("最高速度歸零");
        reset.setOnClickListener(v -> { maxKmh = 0; maxTv.setText("最高 0 km/h"); });

        root.addView(speedTv);
        root.addView(unitTv);
        root.addView(maxTv);
        root.addView(statusTv);
        root.addView(reset);
        setContentView(root);

        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
    }

    @Override protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, REQ);
        } else {
            start();
        }
        handler.post(watchdog);
    }

    @Override protected void onPause() {
        super.onPause();
        try { lm.removeUpdates(this); } catch (Exception ignored) {}
        handler.removeCallbacks(watchdog);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == REQ && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) {
            start();
        } else {
            statusTv.setText("需要「精確位置」權限才能測速");
            statusTv.setTextColor(Color.parseColor("#FF5252"));
        }
    }

    private void start() {
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            statusTv.setText("請開啟手機的定位 (GPS)");
            statusTv.setTextColor(Color.parseColor("#FF5252"));
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, this);
        } catch (SecurityException e) {
            statusTv.setText("沒有位置權限");
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        float mps;
        if (loc.hasSpeed()) {
            mps = loc.getSpeed();
        } else if (last != null) {
            float dt = (loc.getTime() - last.getTime()) / 1000f;
            mps = dt > 0 ? loc.distanceTo(last) / dt : 0;
        } else {
            mps = 0;
        }
        last = loc;
        lastFixTime = System.currentTimeMillis();

        float kmh = mps * 3.6f;
        if (kmh < 1.5f) kmh = 0; // 靜止時過濾 GPS 飄移
        if (kmh > maxKmh) maxKmh = kmh;

        speedTv.setText(String.format(Locale.US, "%.0f", kmh));
        maxTv.setText(String.format(Locale.US, "最高 %.0f km/h", maxKmh));
        statusTv.setText(String.format(Locale.US, "GPS 已定位　精度 ±%.0f 公尺", loc.getAccuracy()));
        statusTv.setTextColor(Color.parseColor("#69F0AE"));
    }

    @Override public void onProviderDisabled(String p) {
        statusTv.setText("GPS 已關閉，請開啟定位");
        statusTv.setTextColor(Color.parseColor("#FF5252"));
    }
    @Override public void onProviderEnabled(String p) {
        statusTv.setText("等待 GPS 定位…");
    }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
}
