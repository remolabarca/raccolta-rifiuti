package it.rifiuti.promemoria;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Dopo "Fatto": Brava Monica!, frase del giorno, bidoni in festa e prossima raccolta. */
public class FestaActivity extends Activity {

    private static final Locale IT = Locale.ITALIAN;
    private MediaPlayer musica;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView testo(String s, float sp, int stile, int colore) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colore);
        t.setTypeface(Typeface.create(Typeface.DEFAULT, stile));
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true);
        LocalDate data;
        try {
            data = LocalDate.parse(getIntent().getStringExtra("data"));
        } catch (Exception e) {
            data = LocalDate.now(Dati.ROMA);
        }
        List<String> tipi = Dati.raccolte(this).get(data);
        Dati.Scena sc = Dati.scena(LocalDate.now(Dati.ROMA));
        getWindow().setStatusBarColor(sc.sfondoAlto);

        FrameLayout radice = new FrameLayout(this);
        radice.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{sc.sfondoAlto, sc.sfondoBasso}));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(20), dp(36), dp(20), dp(24));
        radice.addView(col, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        String nome = Dati.nome(this);
        TextView brava = testo(nome.isEmpty() ? "Bravissima!" : "Brava " + nome + "!", 38, Typeface.BOLD,
                Color.parseColor("#15803D"));
        brava.setGravity(Gravity.CENTER);
        col.addView(brava);
        TextView frase = testo(Dati.frase(), 18, Typeface.ITALIC, Color.parseColor("#334155"));
        frase.setGravity(Gravity.CENTER);
        frase.setPadding(0, dp(6), 0, 0);
        col.addView(frase);

        View zona = new View(this);              // qui saltano i bidoni (disegnati da FestaView)
        col.addView(zona, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230)));

        // riquadro con la prossima raccolta
        LocalDate prox = Dati.prossimaDopo(this, data);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(Color.WHITE);
        cb.setCornerRadius(dp(20));
        card.setBackground(cb);
        card.setElevation(dp(4));
        card.addView(testo("PROSSIMA RACCOLTA", 12, Typeface.BOLD, Color.parseColor("#64748B")));
        if (prox == null) {
            card.addView(testo("Nessuna in calendario: carica il file del nuovo anno.", 16, Typeface.NORMAL,
                    Color.parseColor("#0F172A")));
        } else {
            card.addView(testo(Dati.dataEstesa(prox), 24, Typeface.BOLD, Color.parseColor("#0F172A")));
            for (String t : Dati.raccolte(this).get(prox)) {
                TextView chip = testo(Dati.emoji(t) + "  " + t, 18, Typeface.BOLD, BidoneDisegno.colore(t));
                chip.setPadding(0, dp(4), 0, 0);
                card.addView(chip);
            }
            ZonedDateTime m = Dati.momentoAvviso(this, prox);
            card.addView(testo("Promemoria: " + Dati.dataEstesa(m.toLocalDate()).toLowerCase(IT) + " alle "
                    + m.format(DateTimeFormatter.ofPattern("HH:mm")), 14, Typeface.NORMAL, Color.parseColor("#64748B")));
        }
        col.addView(card, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        Button chiudi = new Button(this);
        chiudi.setText("Chiudi");
        chiudi.setAllCaps(false);
        chiudi.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        chiudi.setTextColor(Color.parseColor("#16A34A"));
        chiudi.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable kb = new GradientDrawable();
        kb.setColor(Color.TRANSPARENT);
        kb.setStroke(dp(2), Color.parseColor("#16A34A"));
        kb.setCornerRadius(dp(28));
        chiudi.setBackground(kb);
        LinearLayout.LayoutParams lpc = new LinearLayout.LayoutParams(dp(200), dp(54));
        lpc.topMargin = dp(26);
        col.addView(chiudi, lpc);
        chiudi.setOnClickListener(v -> finish());

        FestaView festa = new FestaView(this);
        if (tipi != null) festa.imposta(tipi, sc.natale);
        radice.addView(festa, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        zona.addOnLayoutChangeListener((v, l, t, r, bo, ol, ot, or, ob) ->
                festa.zonaBidoni(l + col.getLeft(), t + col.getTop(), r + col.getLeft(), bo + col.getTop()));

        setContentView(radice);
        try {
            musica = MediaPlayer.create(this, R.raw.fanfara);
            if (musica != null) {
                musica.setOnCompletionListener(MediaPlayer::release);
                musica.start();
            }
        } catch (Exception ignored) { }
    }
}
