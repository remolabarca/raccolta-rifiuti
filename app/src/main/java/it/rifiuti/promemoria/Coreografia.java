package it.rifiuti.promemoria;

import java.util.ArrayList;
import java.util.List;

/**
 * Posizione e stato dei bidoni istante per istante, sincronizzati con il video di sfondo
 * (coordinate del video 720x836). Stessa coreografia dell'anteprima.
 */
public final class Coreografia {

    public static final double LARG = 720, ALT = 836;
    // cancellino a pois
    public static final double GX0 = 412, GY0 = 333, GX1 = 456, GY1 = 386;
    static final double[] INIZIO = {(GX0 + GX1) / 2, GY1 + 2};
    static final double[][] TAPPE = {INIZIO, {405, 460}, {345, 585}, {285, 700}};
    static final double Y_ARRIVO = 808;
    static final double DURATA = 3.3;
    static final double[] APERTURA = {2.7, 3.2};
    static final double CHIUSURA = 3.3 + 0.9 * 2 + 0.9;      // fisso: il video è uno solo per 1-3 bidoni
    public static final double FINE_VIDEO = 16.0;

    private Coreografia() { }

    public static final class Stato {
        public double x, y, h, fase, lx, ly, saluto, coperchio, salto;
        public boolean cammina, occhiolino, dentro;
        public int indice;
    }

    static double smooth(double x) {
        x = Math.min(1, Math.max(0, x));
        return x * x * (3 - 2 * x);
    }

    static double seg(double t, double a, double b) {
        return Math.min(1, Math.max(0, (t - a) / (b - a)));
    }

    static double uscita(int j) {
        return 3.3 + 0.9 * j;
    }

    static double[] terrazzo(int j) {
        return new double[]{362 + 17 * j, 361};
    }

    static double[] coda(int j) {
        return new double[]{INIZIO[0] - 2 - 15 * j, 383 - 4 * j};
    }

    static double altezza(double y) {
        return 30 + (y - INIZIO[1]) / (Y_ARRIVO - INIZIO[1]) * (112 - 30);
    }

    static double[] lungo(double[][] pts, double s) {
        double tot = 0;
        double[] l = new double[pts.length - 1];
        for (int i = 0; i < l.length; i++) {
            l[i] = Math.hypot(pts[i + 1][0] - pts[i][0], pts[i + 1][1] - pts[i][1]);
            tot += l[i];
        }
        double d = Math.max(0, Math.min(1, s)) * tot;
        for (int i = 0; i < l.length; i++) {
            if (d <= l[i] || i == l.length - 1) {
                double u = l[i] > 0 ? Math.max(0, Math.min(1, d / l[i])) : 0;
                return new double[]{pts[i][0] + (pts[i + 1][0] - pts[i][0]) * u,
                        pts[i][1] + (pts[i + 1][1] - pts[i][1]) * u};
            }
            d -= l[i];
        }
        return pts[pts.length - 1];
    }

    /** 0 = cancellino chiuso, 1 = aperto. */
    public static double apertura(double t) {
        return smooth(seg(t, APERTURA[0], APERTURA[1])) - smooth(seg(t, CHIUSURA, CHIUSURA + 0.6));
    }

    /** Quadrilatero del pannello del cancellino (copre i bidoni ancora dentro il cortile). */
    public static double[] pannello(double t) {
        double ap = apertura(t);
        double w = GX1 - GX0;
        double th = Math.toRadians(80 * ap);
        double xr = w * Math.cos(th), sq = 3 * Math.sin(th);
        return new double[]{GX0, GY0, GX0 + xr, GY0 + sq, GX0 + xr, GY1 - sq, GX0, GY1};
    }

    public static List<Stato> stati(double t, int n) {
        n = Math.max(1, Math.min(3, n));
        double passo = 118;
        List<Stato> out = new ArrayList<>();
        for (int j = 0; j < n; j++) {
            Stato s = new Stato();
            s.indice = j;
            s.fase = t * 10 + j;
            double tu = uscita(j);
            if (t < tu) {
                double a = smooth(seg(t, 1.0 + 0.15 * j, 2.7 + 0.15 * j));
                double[] tr = terrazzo(j), cd = coda(j), c0 = coda(0);
                double x = tr[0] + (cd[0] - tr[0]) * a;
                double y = tr[1] + (cd[1] - tr[1]) * a;
                if (j > 0 && t > uscita(j - 1)) {
                    double bb = smooth(seg(t, uscita(j - 1), tu));
                    x = x + (c0[0] - x) * bb;
                    y = y + (c0[1] - y) * bb;
                }
                s.x = x;
                s.y = y;
                s.h = 30 + 2 * a;
                s.cammina = (t > 1.0 && t < 2.8 + 0.15 * j) || (j > 0 && t > uscita(j - 1) && t < tu);
                s.lx = 1.6;
                s.ly = 0.6;
                s.dentro = true;
            } else {
                double sv = seg(t, tu, tu + DURATA);
                double arrivoX = 205 + (j - (n - 1) / 2.0) * passo;
                double[][] pts = {coda(0), TAPPE[0], TAPPE[1], TAPPE[2], TAPPE[3], {arrivoX, Y_ARRIVO}};
                double[] p = lungo(pts, smooth(sv) * 0.15 + sv * 0.85);
                boolean arrivato = sv >= 1;
                double tArr = tu + DURATA;
                double ok = 7.6 + j * 0.45;
                s.x = p[0];
                s.y = p[1];
                s.h = altezza(Math.max(p[1], INIZIO[1]));
                s.cammina = !arrivato;
                s.lx = arrivato ? 0.0 : -1.6;
                s.ly = arrivato ? 0.4 : 0.9;
                s.occhiolino = (t > ok && t < ok + 0.35) || (t > ok + 2.4 && t < ok + 2.7)
                        || (t > FINE_VIDEO && ((t - ok) % 3.2) < 0.3);
                s.saluto = t > 7.9 + j * 0.2 ? t - 7.9 : 0;
                s.coperchio = Math.sin(seg(t, tArr, tArr + 0.5) * Math.PI);
                s.dentro = p[1] < GY1 - 1;
            }
            out.add(s);
        }
        out.sort((a, b) -> Double.compare(a.y, b.y));
        return out;
    }
}
