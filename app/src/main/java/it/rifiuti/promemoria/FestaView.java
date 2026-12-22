package it.rifiuti.promemoria;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.List;
import java.util.Random;

/** Coriandoli e bidoni che saltano e salutano (schermata "Brava Monica!"). */
public class FestaView extends View {

    private static final int N = 90;
    private static final int[] COLORI = {Color.rgb(244, 63, 94), Color.rgb(245, 158, 11), Color.rgb(16, 185, 129),
            Color.rgb(59, 130, 246), Color.rgb(168, 85, 247), Color.rgb(250, 204, 21)};
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BidoneDisegno disegno = new BidoneDisegno();
    private final RectF zona = new RectF();
    private final float[] vx = new float[N], vy = new float[N], rot = new float[N], vr = new float[N];
    private final int[] col = new int[N];
    private List<String> tipi;
    private boolean natale;
    private final long inizio = SystemClock.uptimeMillis();

    public FestaView(Context c) {
        super(c);
        Random r = new Random();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < N; i++) {
            vx[i] = (r.nextFloat() - 0.5f) * 520 * d;
            vy[i] = -(320 + r.nextFloat() * 420) * d;
            rot[i] = r.nextFloat() * 360;
            vr[i] = (r.nextFloat() - 0.5f) * 720;
            col[i] = COLORI[i % COLORI.length];
        }
    }

    public void imposta(List<String> tipi, boolean natale) {
        this.tipi = tipi.size() > 3 ? tipi.subList(0, 3) : tipi;
        this.natale = natale;
    }

    public void zonaBidoni(float l, float t, float r, float b) {
        zona.set(l, t, r, b);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float t = (SystemClock.uptimeMillis() - inizio) / 1000f;
        float d = getResources().getDisplayMetrics().density;
        // bidoni che saltellano
        if (tipi != null && !zona.isEmpty()) {
            int n = tipi.size();
            float h = zona.height() * 0.8f;
            float passo = h * 0.95f;
            for (int j = 0; j < n; j++) {
                Coreografia.Stato s = new Coreografia.Stato();
                s.x = zona.centerX() + (j - (n - 1) / 2f) * passo;
                s.y = zona.bottom - 6 * d;
                s.h = h;
                s.salto = Math.abs(Math.sin(t * Math.PI * 1.8 + j * 1.2)) * h * 0.16;
                s.saluto = t + j;
                s.occhiolino = ((t + j * 0.7) % 2.4) < 0.25;
                s.coperchio = Math.abs(Math.sin(t * Math.PI * 1.8 + j)) * 0.6;
                s.lx = 0;
                s.ly = 0.4;
                disegno.disegna(c, s, tipi.get(j), natale);
            }
        }
        // coriandoli (primi 5 secondi)
        if (t < 5) {
            float x0 = getWidth() / 2f, y0 = getHeight() * 0.82f, g = 900 * d;
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < N; i++) {
                float x = x0 + vx[i] * t, y = y0 + vy[i] * t + 0.5f * g * t * t;
                if (y > getHeight() + 20) continue;
                c.save();
                c.rotate(rot[i] + vr[i] * t, x, y);
                p.setColor(col[i]);
                c.drawRect(x - 5 * d, y - 3 * d, x + 5 * d, y + 3 * d, p);
                c.restore();
            }
        }
        postInvalidateOnAnimation();
    }
}
