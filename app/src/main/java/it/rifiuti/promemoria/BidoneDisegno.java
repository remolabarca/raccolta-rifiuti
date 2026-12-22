package it.rifiuti.promemoria;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Disegna un bidone-personaggio (stesso disegno dell'anteprima). Unità: bidone alto 50. */
public final class BidoneDisegno {

    private static final int BIANCO = Color.rgb(250, 250, 250);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    // stato del disegno corrente
    private double x, y, k, ca, sa;

    static int colore(String tipo) {
        switch (tipo) {
            case "Organico": return Color.rgb(146, 64, 14);
            case "Vetro": return Color.rgb(22, 163, 74);
            case "Carta": return Color.rgb(37, 99, 235);
            case "Plastica": return Color.rgb(214, 160, 4);
            case "Lattine": return Color.rgb(107, 114, 128);
            case "Verde (a pagamento)": return Color.rgb(101, 163, 13);
            default: return Color.rgb(75, 85, 99);
        }
    }

    static int mix(int a, int b, double t) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private float[] T(double dx, double dy) {
        return new float[]{(float) (x + (dx * ca - dy * sa) * k), (float) (y + (dx * sa + dy * ca) * k)};
    }

    private void riempi(int col, int alfa) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        p.setAlpha(alfa);
    }

    private void poly(Canvas c, int col, float[]... pts) {
        path.reset();
        path.moveTo(pts[0][0], pts[0][1]);
        for (int i = 1; i < pts.length; i++) path.lineTo(pts[i][0], pts[i][1]);
        path.close();
        riempi(col, 255);
        c.drawPath(path, p);
    }

    private void circ(Canvas c, double cx, double cy, double rr, int col, int alfa) {
        riempi(col, alfa);
        c.drawCircle((float) cx, (float) cy, (float) rr, p);
    }

    private void ell(Canvas c, double cx, double cy, double rx, double ry, double ang, int col, int alfa) {
        riempi(col, alfa);
        c.save();
        c.rotate((float) ang, (float) cx, (float) cy);
        r.set((float) (cx - rx), (float) (cy - ry), (float) (cx + rx), (float) (cy + ry));
        c.drawOval(r, p);
        c.restore();
    }

    private void linea(Canvas c, double x0, double y0, double x1, double y1, int col, double w) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth((float) w);
        p.setColor(col);
        c.drawLine((float) x0, (float) y0, (float) x1, (float) y1, p);
    }

    private void arco(Canvas c, double cx, double cy, double rx, double ry, double a0, double a1,
                      int col, double w, double ang) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth((float) w);
        p.setColor(col);
        c.save();
        c.rotate((float) ang, (float) cx, (float) cy);
        r.set((float) (cx - rx), (float) (cy - ry), (float) (cx + rx), (float) (cy + ry));
        c.drawArc(r, (float) a0, (float) (a1 - a0), false, p);
        c.restore();
    }

    public void disegna(Canvas c, Coreografia.Stato s, String tipo, boolean natale) {
        x = s.x;
        y = s.y - s.salto;
        k = s.h / 50.0;
        double ang = s.cammina ? Math.toRadians(7 * Math.sin(s.fase)) : 0;
        ca = Math.cos(ang);
        sa = Math.sin(ang);
        double angG = Math.toDegrees(ang);
        int col = colore(tipo);
        int scuro = mix(col, Color.BLACK, 0.32);

        // ombra
        ell(c, x, s.y + 1 * k, 19 * k, 3.5 * k, 0, Color.rgb(45, 50, 40), 110);
        // piedini
        for (int i = 0; i < 2; i++) {
            double px = i == 0 ? -8 : 8;
            double alza = s.cammina ? Math.max(0, Math.sin(s.fase + i * Math.PI)) * 4 : 0;
            float[] f = T(px, -1 - alza);
            ell(c, f[0], f[1], 5.5 * k, 3 * k, angG, Color.rgb(45, 40, 40), 255);
        }
        // braccio sinistro
        float[] sh = T(-16, -27);
        double bs = Math.toRadians(115 + (s.cammina ? 10 * Math.sin(s.fase) : 0));
        double ex = sh[0] + Math.cos(bs) * 13 * k, ey = sh[1] + Math.sin(bs) * 13 * k;
        linea(c, sh[0], sh[1], ex, ey, scuro, 2.6 * k);
        circ(c, ex, ey, 3.4 * k, BIANCO, 255);
        // corpo
        poly(c, col, T(-17, -46), T(17, -46), T(14, -4), T(-14, -4));
        poly(c, mix(col, Color.WHITE, 0.18), T(-17, -46), T(-12, -46), T(-10, -4), T(-14, -4));
        // simbolo
        float[] cc = T(0, -10.5);
        double q = k * 0.82, cx = cc[0], cy = cc[1];
        switch (tipo) {
            case "Organico":
                circ(c, cx, cy, 5.2 * q, BIANCO, 255);
                linea(c, cx, cy - 5 * q, cx + 1 * q, cy - 8.5 * q, BIANCO, 1.3 * q);
                ell(c, cx + 3.5 * q, cy - 7.5 * q, 3 * q, 1.5 * q, -25, BIANCO, 255);
                break;
            case "Vetro":
                poly(c, BIANCO, new float[]{(float) (cx - 1.6 * q), (float) (cy - 9 * q)},
                        new float[]{(float) (cx + 1.6 * q), (float) (cy - 9 * q)},
                        new float[]{(float) (cx + 1.6 * q), (float) (cy - 5 * q)},
                        new float[]{(float) (cx + 4 * q), (float) (cy - 2 * q)},
                        new float[]{(float) (cx + 4 * q), (float) (cy + 6 * q)},
                        new float[]{(float) (cx - 4 * q), (float) (cy + 6 * q)},
                        new float[]{(float) (cx - 4 * q), (float) (cy - 2 * q)},
                        new float[]{(float) (cx - 1.6 * q), (float) (cy - 5 * q)});
                break;
            case "Carta":
                riempi(BIANCO, 255);
                c.drawRect((float) (cx - 6 * q), (float) (cy - 6 * q), (float) (cx + 6 * q), (float) (cy + 6 * q), p);
                for (int d = -3; d <= 3; d += 3) {
                    linea(c, cx - 4 * q, cy + d * q, cx + 4 * q, cy + d * q, col, 1.1 * q);
                }
                break;
            case "Lattine":
            case "Plastica":
                riempi(BIANCO, 255);
                r.set((float) (cx - 4 * q), (float) (cy - 6 * q), (float) (cx + 4 * q), (float) (cy + 6 * q));
                c.drawRoundRect(r, (float) (1.5 * q), (float) (1.5 * q), p);
                ell(c, cx, cy - 6 * q, 4 * q, 1.4 * q, 0, mix(col, Color.WHITE, 0.5), 255);
                break;
            default:
                linea(c, cx - 4 * q, cy - 4 * q, cx + 4 * q, cy + 4 * q, BIANCO, 2 * q);
                linea(c, cx + 4 * q, cy - 4 * q, cx - 4 * q, cy + 4 * q, BIANCO, 2 * q);
        }
        // guance
        for (double gx : new double[]{-11.5, 11.5}) {
            float[] g = T(gx, -26);
            circ(c, g[0], g[1], 2.6 * k, Color.rgb(250, 160, 180), 170);
        }
        // occhi
        for (int i = 0; i < 2; i++) {
            float[] e = T(i == 0 ? -7 : 7, -34);
            if (s.occhiolino && i == 1) {
                arco(c, e[0], e[1] + 1 * k, 4.2 * k, 2.4 * k, 200, 340, BIANCO, 1.6 * k, 0);
            } else {
                ell(c, e[0], e[1], 4.4 * k, 5.2 * k, angG, BIANCO, 255);
                circ(c, e[0] + s.lx * k, e[1] + s.ly * k, 2.3 * k, Color.rgb(30, 25, 25), 255);
                circ(c, e[0] + s.lx * k + 0.8 * k, e[1] + s.ly * k - 0.9 * k, 0.8 * k, BIANCO, 255);
            }
        }
        // bocca
        float[] m = T(0, -24);
        arco(c, m[0], m[1], 5 * k, 3.6 * k, 15, 165, BIANCO, 1.6 * k, angG);
        // braccio destro (saluta con la manina)
        float[] sd = T(16, -27);
        if (s.saluto > 0) {
            double a = Math.toRadians(-70 + 28 * Math.sin(s.saluto * 13));
            double mx = sd[0] + Math.cos(a) * 8 * k, my = sd[1] + Math.sin(a) * 8 * k;
            double a2 = a - Math.toRadians(25);
            double hx = mx + Math.cos(a2) * 8 * k, hy = my + Math.sin(a2) * 8 * k;
            linea(c, sd[0], sd[1], mx, my, scuro, 2.6 * k);
            linea(c, mx, my, hx, hy, scuro, 2.6 * k);
            circ(c, hx, hy, 3.8 * k, BIANCO, 255);
            for (int dd = -1; dd <= 1; dd++) {
                circ(c, hx + Math.cos(a2 + dd * 0.5) * 3.8 * k, hy + Math.sin(a2 + dd * 0.5) * 3.8 * k,
                        1.3 * k, BIANCO, 255);
            }
        } else {
            double b = Math.toRadians(65 - (s.cammina ? 10 * Math.sin(s.fase) : 0));
            double bx = sd[0] + Math.cos(b) * 13 * k, by = sd[1] + Math.sin(b) * 13 * k;
            linea(c, sd[0], sd[1], bx, by, scuro, 2.6 * k);
            circ(c, bx, by, 3.4 * k, BIANCO, 255);
        }
        // coperchio
        double ac = Math.toRadians(-35 * s.coperchio) + ang;
        float[] o = T(-19, -46);
        double cac = Math.cos(ac), sac = Math.sin(ac);
        java.util.function.BiFunction<Double, Double, float[]> R = (dx, dy) -> new float[]{
                (float) (o[0] + (dx * cac - dy * sac) * k), (float) (o[1] + (dx * sac + dy * cac) * k)};
        poly(c, scuro, R.apply(0.0, 0.0), R.apply(38.0, 0.0), R.apply(38.0, -7.0), R.apply(0.0, -7.0));
        poly(c, scuro, R.apply(14.0, -7.0), R.apply(24.0, -7.0), R.apply(24.0, -11.0), R.apply(14.0, -11.0));
        if (natale) {
            int rosso = Color.rgb(210, 40, 40);
            poly(c, rosso, R.apply(4.0, -7.0), R.apply(34.0, -7.0), R.apply(26.0, -24.0), R.apply(14.0, -27.0));
            poly(c, rosso, R.apply(14.0, -27.0), R.apply(26.0, -24.0), R.apply(36.0, -18.0), R.apply(33.0, -15.0));
            poly(c, BIANCO, R.apply(2.0, -5.0), R.apply(36.0, -5.0), R.apply(36.0, -10.0), R.apply(2.0, -10.0));
            float[] pp = R.apply(36.0, -16.0);
            circ(c, pp[0], pp[1], 3.6 * k, BIANCO, 255);
        }
    }
}
