package tw.speed.meter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import java.util.Locale;

/** 復古指針錶盤：0–140 km/h，240 度刻度，120 以上紅區，可換六種樣式。 */
public class DialView extends View {

    public static class Skin {
        final String id, name;
        int face0, face1, bz0, bz1, bz2, bz3, ring, tick, num, unit, needle, red;
        int odoBg, odoLine, odoInk, hub0, hub1, hubLine, hubDot;
        float bzW, ringW, redW, numSize, labelR;
        Typeface tf;
        boolean glow, odo;
        Skin(String id, String name) { this.id = id; this.name = name; }
    }

    public static final Skin[] SKINS = buildSkins();

    private static int c(String s) { return Color.parseColor(s); }

    private static Skin[] buildSkins() {
        Typeface cond = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        Typeface condMed = Typeface.create("sans-serif-condensed", Typeface.NORMAL);
        Typeface condIt = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC);
        Typeface mono = Typeface.create("monospace", Typeface.BOLD);

        Skin a = new Skin("classic", "經典鍍鉻");
        a.face0 = c("#33373D"); a.face1 = c("#0B0D10");
        a.bz0 = c("#FAFBFC"); a.bz1 = c("#8A9198"); a.bz2 = c("#E8EBEE"); a.bz3 = c("#4E545B"); a.bzW = 12;
        a.ring = c("#000000"); a.ringW = 2; a.tick = c("#ECEEF0"); a.num = c("#ECEEF0"); a.unit = c("#9AA3AF");
        a.needle = c("#FF3B2F"); a.red = c("#FF3B2F"); a.redW = 6; a.tf = cond; a.numSize = 24; a.labelR = 104;
        a.odo = true; a.odoBg = c("#050608"); a.odoLine = c("#5B6168"); a.odoInk = c("#ECEEF0");
        a.hub0 = c("#F2F4F6"); a.hub1 = c("#5B6168"); a.hubLine = c("#2A2D31"); a.hubDot = c("#1A1C1F");

        Skin b = new Skin("cream", "復古奶油");
        b.face0 = c("#F7F1E1"); b.face1 = c("#DDD0B2");
        b.bz0 = c("#FFFFFF"); b.bz1 = c("#A3A39D"); b.bz2 = c("#F0F0EC"); b.bz3 = c("#6A6A64"); b.bzW = 12;
        b.ring = c("#2A241B"); b.ringW = 1.5f; b.tick = c("#221D16"); b.num = c("#221D16"); b.unit = c("#5E5446");
        b.needle = c("#C42A1E"); b.red = c("#C42A1E"); b.redW = 6; b.tf = condMed; b.numSize = 23; b.labelR = 104;
        b.odo = true; b.odoBg = c("#221D16"); b.odoLine = c("#221D16"); b.odoInk = c("#F7F1E1");
        b.hub0 = c("#FFFFFF"); b.hub1 = c("#8C8C86"); b.hubLine = c("#4A4A45"); b.hubDot = c("#C42A1E");

        Skin d = new Skin("amber", "琥珀夜光");
        d.face0 = c("#2E1C0D"); d.face1 = c("#060402");
        d.bz0 = c("#3A2612"); d.bz1 = c("#1C1209"); d.bz2 = c("#3A2612"); d.bz3 = c("#120B05"); d.bzW = 6;
        d.ring = c("#FF8A1F"); d.ringW = 2; d.tick = c("#FF9A2E"); d.num = c("#FFB45C"); d.unit = c("#C98A4A");
        d.needle = c("#FFE3B8"); d.red = c("#FF4A1C"); d.redW = 8; d.tf = cond; d.numSize = 24; d.labelR = 104;
        d.glow = true;
        d.hub0 = c("#5A3A1C"); d.hub1 = c("#120B05"); d.hubLine = c("#FF8A1F"); d.hubDot = c("#FFB45C");

        Skin e = new Skin("neon", "冰藍霓虹");
        e.face0 = c("#0C2148"); e.face1 = c("#020713");
        e.bz0 = c("#2F7BFF"); e.bz1 = c("#123C9A"); e.bz2 = c("#2F7BFF"); e.bz3 = c("#0A2160"); e.bzW = 5;
        e.ring = c("#2F7BFF"); e.ringW = 2; e.tick = c("#7FD6FF"); e.num = c("#A6EBFF"); e.unit = c("#6FA6D8");
        e.needle = c("#FF3B5C"); e.red = c("#FF3B5C"); e.redW = 7; e.tf = mono; e.numSize = 18; e.labelR = 104;
        e.glow = true; e.odo = true; e.odoBg = c("#03122E"); e.odoLine = c("#2F7BFF"); e.odoInk = c("#7FD6FF");
        e.hub0 = c("#2F7BFF"); e.hub1 = c("#061537"); e.hubLine = c("#7FD6FF"); e.hubDot = c("#A6EBFF");

        Skin f = new Skin("green", "賽車綠光");
        f.face0 = c("#11200F"); f.face1 = c("#030703");
        f.bz0 = c("#1E3A1B"); f.bz1 = c("#0C180B"); f.bz2 = c("#1E3A1B"); f.bz3 = c("#081207"); f.bzW = 5;
        f.ring = c("#4CFF5E"); f.ringW = 2; f.tick = c("#7CFF6B"); f.num = c("#E4FFDE"); f.unit = c("#7FBF78");
        f.needle = c("#FF3B2F"); f.red = c("#FF2E24"); f.redW = 12; f.tf = condMed; f.numSize = 23; f.labelR = 104;
        f.glow = true;
        f.hub0 = c("#2C4A28"); f.hub1 = c("#050A05"); f.hubLine = c("#7CFF6B"); f.hubDot = c("#FF3B2F");

        Skin g = new Skin("yellow", "黃針跑車");
        g.face0 = c("#1A1A1A"); g.face1 = c("#000000");
        g.bz0 = c("#2A2A2A"); g.bz1 = c("#111111"); g.bz2 = c("#2A2A2A"); g.bz3 = c("#0A0A0A"); g.bzW = 4;
        g.ring = c("#000000"); g.ringW = 0; g.tick = c("#F4F4EF"); g.num = c("#F4F4EF"); g.unit = c("#FFC21A");
        g.needle = c("#FFC21A"); g.red = c("#FFC21A"); g.redW = 4; g.tf = condIt; g.numSize = 30; g.labelR = 100;
        g.hub0 = c("#3A3A3A"); g.hub1 = c("#000000"); g.hubLine = c("#FFC21A"); g.hubDot = c("#FFC21A");

        return new Skin[]{a, b, d, e, f, g};
    }

    private static final float MAX = 140f, START = 150f, SWEEP = 240f, CX = 170f, CY = 170f;

    private Skin skin = SKINS[0];
    private float target = 0f, shown = 0f;
    private long lastFrame = 0;
    private Bitmap cache;          // 錶面（不含指針）畫一次存起來
    private long cachedOdo = -1;
    private Skin cachedSkin = null;
    private double odoKm = 0;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path needlePath = new Path();
    private final RectF rect = new RectF();

    public DialView(Context ctx) {
        super(ctx);
        needlePath.moveTo(144, 165.5f);
        needlePath.lineTo(292, 168.8f);
        needlePath.lineTo(292, 171.2f);
        needlePath.lineTo(144, 174.5f);
        needlePath.close();
    }

    public void setSkin(Skin s) {
        skin = s;
        // 錶面已存成圖片；只有舊手機（Android 9 以前）畫發光指針時才需要軟體繪製
        setLayerType(s.glow && android.os.Build.VERSION.SDK_INT < 28 ? LAYER_TYPE_SOFTWARE : LAYER_TYPE_NONE, null);
        invalidate();
    }
    public void setSpeed(float kmh) { target = Math.max(0, Math.min(MAX, kmh)); invalidate(); }
    public void setOdometer(double km) { odoKm = km; invalidate(); }

    @Override protected void onMeasure(int w, int h) {
        int size = MeasureSpec.getSize(w);
        setMeasuredDimension(size, size);
    }

    private float rad(float v) { return (float) Math.toRadians(START + v / MAX * SWEEP); }

    private void glow(int color, float r) {
        if (skin.glow) p.setShadowLayer(r, 0, 0, color); else p.clearShadowLayer();
    }

    private void drawFace(Canvas cv) {
        Skin s = skin;

        // 外圈
        p.reset(); p.setAntiAlias(true);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s.bzW);
        p.setShader(new LinearGradient(0, 0, 340, 340, new int[]{s.bz0, s.bz1, s.bz2, s.bz3},
                new float[]{0f, .35f, .6f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(CX, CY, 164, p);

        // 錶面
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(CX, 142.8f, 204, s.face0, s.face1, Shader.TileMode.CLAMP));
        cv.drawCircle(CX, CY, 157, p);
        p.setShader(null);

        if (s.ringW > 0) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s.ringW); p.setColor(s.ring);
            cv.drawCircle(CX, CY, 150, p);
        }

        // 紅區 120–140
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s.redW); p.setColor(s.red);
        glow(s.red, 6);
        rect.set(CX - 147, CY - 147, CX + 147, CY + 147);
        cv.drawArc(rect, START + 120 / MAX * SWEEP, 20 / MAX * SWEEP, false, p);

        // 刻度
        for (int v = 0; v <= MAX; v += 5) {
            boolean major = v % 10 == 0;
            int col = v >= 120 ? s.red : s.tick;
            p.setColor(col); p.setStrokeWidth(major ? 3.2f : 1.6f);
            glow(col, 5);
            float a = rad(v), r2 = major ? 128 : 137;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            cv.drawLine(CX + 146 * cos, CY + 146 * sin, CX + r2 * cos, CY + r2 * sin, p);
        }

        // 數字
        p.setStyle(Paint.Style.FILL); p.setTypeface(s.tf); p.setTextSize(s.numSize);
        p.setTextAlign(Paint.Align.CENTER);
        for (int v = 0; v <= MAX; v += 20) {
            int col = v >= 120 ? s.red : s.num;
            p.setColor(col); glow(col, 5);
            float a = rad(v);
            float x = CX + s.labelR * (float) Math.cos(a);
            float y = CY + s.labelR * (float) Math.sin(a) + s.numSize * 0.35f;
            cv.drawText(String.valueOf(v), x, y, p);
        }
        p.setTextSize(14); p.setColor(s.unit); glow(s.unit, 4);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL));
        cv.drawText("km/h", CX, 117, p);
        p.clearShadowLayer();

        // 里程窗
        if (s.odo) {
            rect.set(128, 236, 212, 260);
            p.setColor(s.odoBg); cv.drawRoundRect(rect, 3, 3, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(s.odoLine);
            cv.drawRoundRect(rect, 3, 3, p);
            p.setStyle(Paint.Style.FILL); p.setColor(s.odoInk);
            p.setTypeface(Typeface.create("monospace", Typeface.BOLD)); p.setTextSize(16);
            p.setLetterSpacing(0.12f);
            cv.drawText(String.format(Locale.US, "%06d", (long) Math.floor(odoKm) % 1000000), CX, 254, p);
            p.setLetterSpacing(0);
        }

    }

    @Override protected void onDraw(Canvas cv) {
        Skin s = skin;
        int w = getWidth();
        if (w <= 0) return;
        long odo = (long) Math.floor(odoKm);
        if (cache == null || cache.getWidth() != w || cachedSkin != s || cachedOdo != odo) {
            if (cache == null || cache.getWidth() != w) {
                cache = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
            }
            cache.eraseColor(0);
            Canvas bc = new Canvas(cache);
            float k0 = w / 340f;
            bc.scale(k0, k0);
            drawFace(bc);
            cachedSkin = s; cachedOdo = odo;
        }
        cv.drawBitmap(cache, 0, 0, null);
        cv.save();
        float k = w / 340f;
        cv.scale(k, k);

        // 指針（平滑移動）
        long now = android.os.SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 16f : Math.min(100f, now - lastFrame);
        lastFrame = now;
        float alpha = 1f - (float) Math.exp(-dt / 70f); // 約 0.2 秒就跟上
        shown += (target - shown) * alpha;
        if (Math.abs(target - shown) < 0.05f) { shown = target; lastFrame = 0; }
        cv.save();
        cv.rotate(START + shown / MAX * SWEEP, CX, CY);
        p.setStyle(Paint.Style.FILL); p.setColor(s.needle); glow(s.needle, 6);
        cv.drawPath(needlePath, p);
        p.clearShadowLayer();
        cv.restore();

        // 中心軸
        p.setShader(new RadialGradient(164, 164, 21, s.hub0, s.hub1, Shader.TileMode.CLAMP));
        cv.drawCircle(CX, CY, 15, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(s.hubLine);
        cv.drawCircle(CX, CY, 15, p);
        p.setStyle(Paint.Style.FILL); p.setColor(s.hubDot);
        cv.drawCircle(CX, CY, 4, p);

        cv.restore();
        if (shown != target) postInvalidateOnAnimation();
    }
}
