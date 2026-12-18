package it.rifiuti.promemoria;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Bidone con faccina che entra saltellando, alza il coperchio e fa l'occhiolino. */
public class BidoneView extends View {

    private static final float DURATA = 4.5f;   // secondi di un ciclo

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int colore = Color.parseColor("#4B5563");
    private float t = 0f;
    private ValueAnimator anim;

    public BidoneView(Context c) {
        super(c);
    }

    public void setColore(int c) {
        colore = c;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        anim = ValueAnimator.ofFloat(0f, DURATA);
        anim.setDuration((long) (DURATA * 1000));
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            t = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    private static float scuro(int c, int canale, float f) {
        return Math.max(0, Math.min(255, canale * f));
    }

    private int scurisci(int c, float f) {
        return Color.rgb((int) scuro(c, Color.red(c), f), (int) scuro(c, Color.green(c), f),
                (int) scuro(c, Color.blue(c), f));
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float w = getWidth(), h = getHeight();
        float suolo = h * 0.86f;
        float bw = Math.min(w, h) * 0.36f;
        float bh = bw * 1.25f;

        // marciapiede
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.parseColor("#D6D3D1"));
        cv.drawRect(0, suolo, w, h, p);
        p.setColor(Color.parseColor("#A8A29E"));
        cv.drawRect(0, suolo, w, suolo + h * 0.02f, p);

        // movimento: 4 saltelli dall'esterno sinistro fino al centro
        float x, dy = 0f, sq = 1f;
        float entrata = 1.6f;
        if (t < entrata) {
            float f = t / entrata;
            x = -bw + (w / 2f + bw) * (1f - (1f - f) * (1f - f));
            float fase = (t / 0.4f) % 1f;
            dy = -(float) Math.sin(fase * Math.PI) * bh * 0.30f;
            if (fase < 0.12f || fase > 0.92f) sq = 0.88f;
        } else {
            x = w / 2f;
            if (t < entrata + 0.15f) sq = 0.9f;   // atterraggio
        }

        float corpoH = bh * sq;
        float corpoW = bw * (2f - sq);
        float base = suolo + dy;
        float top = base - corpoH;

        // ombra
        p.setColor(Color.argb(50, 0, 0, 0));
        float ombra = 1f + dy / (bh * 0.6f);
        r.set(x - corpoW * 0.55f * ombra, suolo - h * 0.015f, x + corpoW * 0.55f * ombra, suolo + h * 0.02f);
        cv.drawOval(r, p);

        // corpo
        p.setColor(colore);
        r.set(x - corpoW / 2f, top, x + corpoW / 2f, base);
        cv.drawRoundRect(r, bw * 0.12f, bw * 0.12f, p);
        // strisce
        p.setColor(scurisci(colore, 0.85f));
        float sw = corpoW * 0.07f;
        for (int i = -1; i <= 1; i++) {
            float sx = x + i * corpoW * 0.28f;
            r.set(sx - sw / 2f, top + corpoH * 0.62f, sx + sw / 2f, base - corpoH * 0.08f);
            cv.drawRoundRect(r, sw / 2f, sw / 2f, p);
        }

        // coperchio (si alza tra 1.8 e 2.3 s)
        float alza = 0f, ang = 0f;
        if (t > 1.8f && t < 2.3f) {
            float f = (t - 1.8f) / 0.5f;
            alza = (float) Math.sin(f * Math.PI) * bh * 0.22f;
            ang = (float) Math.sin(f * Math.PI) * -14f;
        }
        cv.save();
        cv.rotate(ang, x - corpoW / 2f, top - alza);
        p.setColor(scurisci(colore, 0.75f));
        r.set(x - corpoW * 0.6f, top - bh * 0.14f - alza, x + corpoW * 0.6f, top - alza);
        cv.drawRoundRect(r, bw * 0.06f, bw * 0.06f, p);
        r.set(x - bw * 0.13f, top - bh * 0.22f - alza, x + bw * 0.13f, top - bh * 0.13f - alza);
        cv.drawRoundRect(r, bw * 0.04f, bw * 0.04f, p);
        cv.restore();

        // occhi (occhiolino tra 2.5 e 2.9 s)
        float oy = top + corpoH * 0.30f;
        float ox = corpoW * 0.18f;
        float er = bw * 0.11f;
        boolean occhiolino = t > 2.5f && t < 2.9f;
        p.setColor(Color.WHITE);
        r.set(x - ox - er, oy - er * 1.15f, x - ox + er, oy + er * 1.15f);
        cv.drawOval(r, p);
        if (occhiolino) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(er * 0.35f);
            p.setStrokeCap(Paint.Cap.ROUND);
            cv.drawLine(x + ox - er, oy, x + ox + er, oy, p);
            p.setStyle(Paint.Style.FILL);
        } else {
            r.set(x + ox - er, oy - er * 1.15f, x + ox + er, oy + er * 1.15f);
            cv.drawOval(r, p);
        }
        p.setColor(Color.parseColor("#111827"));
        cv.drawCircle(x - ox + er * 0.15f, oy + er * 0.1f, er * 0.45f, p);
        if (!occhiolino) cv.drawCircle(x + ox + er * 0.15f, oy + er * 0.1f, er * 0.45f, p);

        // guance
        p.setColor(Color.argb(150, 249, 168, 212));
        cv.drawCircle(x - corpoW * 0.32f, oy + er * 1.6f, er * 0.5f, p);
        cv.drawCircle(x + corpoW * 0.32f, oy + er * 1.6f, er * 0.5f, p);

        // sorriso
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(er * 0.35f);
        p.setStrokeCap(Paint.Cap.ROUND);
        r.set(x - corpoW * 0.18f, oy + er * 0.6f, x + corpoW * 0.18f, oy + er * 2.6f);
        cv.drawArc(r, 20, 140, false, p);
        p.setStyle(Paint.Style.FILL);
    }
}
