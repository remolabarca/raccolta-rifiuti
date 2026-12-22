package it.rifiuti.promemoria;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import android.widget.VideoView;

import java.util.List;

/** Disegna i bidoni del giorno sopra il video di sfondo, sincronizzati al secondo. */
public class ScenaView extends View {

    private final BidoneDisegno disegno = new BidoneDisegno();
    private final Path pannello = new Path();
    private List<String> tipi;
    private boolean natale;
    private VideoView video;
    private boolean partito = false, finito = false;
    private long fineMs = 0;

    public ScenaView(Context c) {
        super(c);
    }

    public void imposta(List<String> tipi, boolean natale, VideoView video) {
        this.tipi = tipi.size() > 3 ? tipi.subList(0, 3) : tipi;
        this.natale = natale;
        this.video = video;
    }

    public void partito() {
        partito = true;
        invalidate();
    }

    public void finito() {
        if (!finito) {
            finito = true;
            fineMs = SystemClock.uptimeMillis();
        }
    }

    private double tempo() {
        if (finito) return Coreografia.FINE_VIDEO + (SystemClock.uptimeMillis() - fineMs) / 1000.0;
        try {
            return video.getCurrentPosition() / 1000.0;
        } catch (Exception e) {
            return 0;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (tipi == null || tipi.isEmpty() || !partito) {
            postInvalidateOnAnimation();
            return;
        }
        double t = tempo();
        float s = getWidth() / (float) Coreografia.LARG;
        c.save();
        c.scale(s, s);
        double[] q = Coreografia.pannello(t);
        pannello.reset();
        pannello.moveTo((float) q[0], (float) q[1]);
        pannello.lineTo((float) q[2], (float) q[3]);
        pannello.lineTo((float) q[4], (float) q[5]);
        pannello.lineTo((float) q[6], (float) q[7]);
        pannello.close();
        for (Coreografia.Stato st : Coreografia.stati(t, tipi.size())) {
            String tipo = tipi.get(st.indice);
            if (st.dentro) {
                c.save();
                c.clipOutPath(pannello);          // il cancellino copre chi è ancora nel cortile
                disegno.disegna(c, st, tipo, natale);
                c.restore();
            } else {
                disegno.disegna(c, st, tipo, natale);
            }
        }
        c.restore();
        postInvalidateOnAnimation();
    }
}
