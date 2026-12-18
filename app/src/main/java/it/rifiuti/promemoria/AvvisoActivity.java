package it.rifiuti.promemoria;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

/** Schermata di avviso: saluto, bidone animato, rifiuti da portare fuori. */
public class AvvisoActivity extends Activity {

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
        mostra(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        mostra(intent);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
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

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(40), dp(24), dp(32));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        GradientDrawable sfondo = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#E0F2FE"), Color.parseColor("#DCFCE7")});
        scroll.setBackground(sfondo);
        scroll.addView(col);

        String saluto = Dati.saluto(this);
        TextView ciao = testo(saluto.isEmpty() ? "Promemoria rifiuti" : saluto + "!", 34, true,
                Color.parseColor("#14532D"));
        col.addView(ciao);

        if (tipi == null || tipi.isEmpty()) {
            col.addView(testo("Nessuna raccolta in calendario.\nCarica il file .ics del nuovo anno.",
                    18, false, Color.parseColor("#334155")));
        } else {
            LocalDate domani = LocalDate.now(Dati.ROMA).plusDays(1);
            String intro = data.equals(domani) ? "Stasera porta fuori:"
                    : "Prossima raccolta: " + Dati.dataEstesa(data).toLowerCase(java.util.Locale.ITALIAN);
            TextView t = testo(intro, 20, false, Color.parseColor("#334155"));
            t.setPadding(0, dp(6), 0, 0);
            col.addView(t);

            BidoneView bidone = new BidoneView(this);
            bidone.setColore(Dati.colore(tipi.get(0)));
            col.addView(bidone, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(230)));

            for (String tipo : tipi) {
                TextView chip = testo(Dati.emoji(tipo) + "  " + tipo, 26, true, Dati.colore(tipo));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.argb(36, Color.red(Dati.colore(tipo)),
                        Color.green(Dati.colore(tipo)), Color.blue(Dati.colore(tipo))));
                bg.setCornerRadius(dp(18));
                chip.setBackground(bg);
                chip.setPadding(dp(16), dp(12), dp(16), dp(12));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(10);
                col.addView(chip, lp);
            }

            TextView nota = testo("Raccolta di " + Dati.dataEstesa(data).toLowerCase(java.util.Locale.ITALIAN)
                    + "\nEsporre fronte strada entro le 05:00", 15, false, Color.parseColor("#64748B"));
            nota.setPadding(0, dp(16), 0, 0);
            col.addView(nota);
        }

        Button fatto = new Button(this);
        fatto.setText("Fatto  \u2713");
        fatto.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        fatto.setTextColor(Color.WHITE);
        fatto.setAllCaps(false);
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(Color.parseColor("#16A34A"));
        bb.setCornerRadius(dp(28));
        fatto.setBackground(bb);
        LinearLayout.LayoutParams lpb = new LinearLayout.LayoutParams(dp(220), dp(56));
        lpb.topMargin = dp(24);
        col.addView(fatto, lpb);
        fatto.setOnClickListener(v -> {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(Dati.ID_NOTIFICA);
            finish();
        });

        setContentView(scroll);
    }

    private TextView testo(String s, float sp, boolean grassetto, int colore) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colore);
        t.setGravity(Gravity.CENTER);
        if (grassetto) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
}
