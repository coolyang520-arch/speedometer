package tw.speed.meter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** 數位模式下方的速度格條：0–120 km/h，24 格，超過提醒速度的格子變紅。 */
public class SegBar extends View {
    private float speed = 0, limit = 50;
    private int off = Color.parseColor("#2A303B");
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public SegBar(Context c) { super(c); }

    public void set(float speed, float limit, int offColor) {
        this.speed = speed; this.limit = limit; this.off = offColor; invalidate();
    }

    @Override protected void onDraw(Canvas cv) {
        int n = 24;
        float gap = getWidth() * 0.008f;
        float w = (getWidth() - gap * (n - 1)) / n;
        float rad = Math.min(w, getHeight()) * 0.2f;
        for (int i = 0; i < n; i++) {
            float v = (i + 1) * 120f / n;
            int col = off;
            if (v <= speed + 2.5f) col = v > limit ? Color.parseColor("#FF5A4E") : Color.parseColor("#FFA41B");
            p.setColor(col);
            float x = i * (w + gap);
            r.set(x, 0, x + w, getHeight());
            cv.drawRoundRect(r, rad, rad, p);
        }
    }
}
