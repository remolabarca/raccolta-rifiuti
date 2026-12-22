package it.rifiuti.promemoria;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.VideoView;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Schermata di avviso: video della casa con i bidoni del giorno, riquadro con i rifiuti e "Fatto". */
public class AvvisoActivity extends Activity {

    private static final Locale IT = Locale.ITALIAN;
    private VideoView video;
    private ScenaView scena;
    private boolean inPausa = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.parseColor("#141820"));
        mostra(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        mostra(intent);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (video != null && video.isPlaying()) {
            video.pause();
            inPausa = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (video != null && inPausa) {
            video.start();
            inPausa = false;
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView testo(String s, float sp, boolean grassetto, int colore) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colore);
        if (grassetto) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void mostra(Intent intent) {
        LocalDate data = null;
        String s = intent.getStringExtra("data");
        if (s != null) {
            try {
                data = LocalDate.parse(s);
            } catch (Exception ignored) { }
        }
        if (data == null) data = Dati.prossimaRaccolta(this);
        List<String> tipi = data != null ? Dati.raccolte(this).get(data) : null;
        LocalDate oggi = LocalDate.now(Dati.ROMA);
        Dati.Scena sc = Dati.scena(oggi);

        LinearLayout radice = new LinearLayout(this);
        radice.setOrientation(LinearLayout.VERTICAL);
        radice.setBackgroundColor(Color.parseColor("#141820"));

        // ---------------- video + bidoni
        int larg = getResources().getDisplayMetrics().widthPixels;
        int alt = (int) (larg * Coreografia.ALT / Coreografia.LARG);
        FrameLayout box = new FrameLayout(this);
        radice.addView(box, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, alt));
        video = new VideoView(this);
        box.addView(video, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        scena = new ScenaView(this);
        box.addView(scena, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        if (tipi != null && !tipi.isEmpty()) {
            scena.imposta(tipi, sc.natale, video);
            video.setVideoURI(Uri.parse("android.resource://" + getPackageName() + "/" + sc.video));
            video.setOnPreparedListener(mp -> {
                video.start();
                scena.partito();
            });
            video.setOnCompletionListener(mp -> scena.finito());
            video.setOnErrorListener((mp, w, e) -> {
                scena.partito();
                scena.finito();
                return true;
            });
        }

        // ---------------- riquadro sotto il video
        ScrollView sv = new ScrollView(this);
        LinearLayout pan = new LinearLayout(this);
        pan.setOrientation(LinearLayout.VERTICAL);
        pan.setPadding(dp(18), dp(18), dp(18), dp(16));
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(Color.parseColor("#FAFAFC"));
        fondo.setCornerRadii(new float[]{dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0});
        sv.setBackground(fondo);
        sv.addView(pan);
        radice.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        if (tipi == null || tipi.isEmpty()) {
            pan.addView(testo("Nessuna raccolta in calendario.\nCarica il file .ics del nuovo anno.",
                    18, false, Color.parseColor("#334155")));
            Button chiudi = new Button(this);
            chiudi.setText("Chiudi");
            chiudi.setOnClickListener(v -> finish());
            pan.addView(chiudi);
            setContentView(radice);
            return;
        }

        boolean domani = data.equals(oggi.plusDays(1));
        String etichetta = (domani ? "DOMANI · " : "") + Dati.dataEstesa(data).toUpperCase(IT);
        pan.addView(testo(etichetta, 13, true, Color.parseColor("#64748B")));
        TextView tit = testo(domani ? "Stasera porta fuori" : "Prossima raccolta", 23, true, Color.parseColor("#0F172A"));
        tit.setPadding(0, dp(2), 0, dp(8));
        pan.addView(tit);
        for (String tipo : tipi) {
            int col = BidoneDisegno.colore(tipo);
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.argb(34, Color.red(col), Color.green(col), Color.blue(col)));
            bg.setCornerRadius(dp(16));
            chip.setBackground(bg);
            chip.addView(testo(Dati.emoji(tipo), 26, false, Color.BLACK));
            TextView nome = testo("  " + tipo, 22, true, col);
            chip.addView(nome);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(7);
            pan.addView(chip, lp);
        }
        TextView info = testo("\u23F0  Esporre fronte strada entro le 05:00", 15, false, Color.parseColor("#475569"));
        info.setPadding(0, dp(12), 0, dp(4));
        pan.addView(info);

        Button fatto = new Button(this);
        fatto.setText("Fatto  \u2713");
        fatto.setAllCaps(false);
        fatto.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        fatto.setTypeface(Typeface.DEFAULT_BOLD);
        fatto.setTextColor(Color.WHITE);
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(Color.parseColor("#16A34A"));
        bb.setCornerRadius(dp(32));
        fatto.setBackground(bb);
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(62));
        lpb.topMargin = dp(12);
        pan.addView(fatto, lpb);
        final LocalDate giorno = data;
        fatto.setOnClickListener(v -> {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Dati.ID_NOTIFICA);
            Dati.segnaFatto(this, giorno);
            startActivity(new Intent(this, FestaActivity.class).putExtra("data", giorno.toString()));
            finish();
        });
        // il pulsante "respira" quando il video è finito
        ValueAnimator pulsa = ValueAnimator.ofFloat(1f, 1.04f);
        pulsa.setDuration(700);
        pulsa.setRepeatMode(ValueAnimator.REVERSE);
        pulsa.setRepeatCount(ValueAnimator.INFINITE);
        pulsa.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            fatto.setScaleX(f);
            fatto.setScaleY(f);
        });
        fatto.postDelayed(pulsa::start, 11000);

        ZonedDateTime m = Dati.momentoAvviso(this, data);
        TextView piede = testo("Promemoria delle " + m.format(DateTimeFormatter.ofPattern("HH:mm"))
                + " \u00B7 Raccolta Rifiuti", 12, false, Color.parseColor("#94A3B8"));
        piede.setGravity(Gravity.CENTER);
        piede.setPadding(0, dp(12), 0, 0);
        pan.addView(piede, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(radice);
    }
}
