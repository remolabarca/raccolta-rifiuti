package it.rifiuti.promemoria;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class MainActivity extends Activity {

    private static final int SCEGLI_FILE = 10;
    private LinearLayout col;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Dati.creaCanale(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        apriFile(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        apriFile(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Dati.pianifica(this, null);
        disegna();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    // ------------------------------------------------------------ file .ics
    private void apriFile(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            importa(intent.getData());
        }
    }

    private void scegliFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, SCEGLI_FILE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == SCEGLI_FILE && res == RESULT_OK && data != null && data.getData() != null) {
            importa(data.getData());
        }
    }

    private void importa(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception("file vuoto");
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] blocco = new byte[8192];
            int n;
            while ((n = in.read(blocco)) > 0) buf.write(blocco, 0, n);
            String testo = new String(buf.toByteArray(), StandardCharsets.UTF_8);
            int giorni = Dati.importa(this, testo);
            if (giorni == 0) {
                messaggio("File non riconosciuto",
                        "Il file non contiene raccolte. Usa il file .ics creato dal programma "
                                + "Raccolta Rifiuti sul PC (pulsante «Esporta per telefoni»).");
            } else {
                LocalDate prossimo = Dati.pianifica(this, null);
                messaggio("Calendario caricato",
                        giorni + " giorni di raccolta caricati."
                                + (prossimo != null ? "\n\nPrimo avviso: " + descriviAvviso(prossimo) : ""));
            }
        } catch (Exception e) {
            messaggio("Errore", "Non riesco a leggere il file:\n" + e.getMessage());
        }
        disegna();
    }

    private String descriviAvviso(LocalDate raccolta) {
        ZonedDateTime m = Dati.momentoAvviso(this, raccolta);
        return Dati.dataEstesa(m.toLocalDate()).toLowerCase(java.util.Locale.ITALIAN)
                + " alle " + m.format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private void messaggio(String titolo, String testo) {
        new AlertDialog.Builder(this).setTitle(titolo).setMessage(testo)
                .setPositiveButton("OK", null).show();
    }

    // ------------------------------------------------------------ interfaccia
    private void disegna() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#F8FAFC"));
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(24));
        scroll.addView(col);

        TextView titolo = testo("\u267B\uFE0F  Raccolta Rifiuti", 26, true, Color.parseColor("#15803D"));
        col.addView(titolo);

        TreeMap<LocalDate, List<String>> r = Dati.raccolte(this);
        LocalDate prossimo = Dati.prossimaDaAvvisare(this, null);
        String stato;
        if (r.isEmpty()) {
            stato = "Nessun calendario caricato. Tocca «Carica calendario» e scegli il file .ics "
                    + "creato dal programma sul PC.";
        } else if (prossimo == null) {
            stato = "Non ci sono altre raccolte in calendario: carica il file del nuovo anno.";
        } else {
            stato = "Prossimo avviso: " + descriviAvviso(prossimo) + "\n"
                    + Dati.elenco(r.get(prossimo));
        }
        TextView st = testo(stato, 15, false, Color.parseColor("#334155"));
        st.setPadding(0, dp(8), 0, dp(12));
        col.addView(st);

        col.addView(pulsante("\uD83D\uDCC2  Carica calendario (.ics)", v -> scegliFile()));
        col.addView(pulsante("\uD83D\uDD14  Prova avviso", v -> provaAvviso()));
        col.addView(pulsante("\u2699\uFE0F  Preferenze", v -> preferenze()));

        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null && !nm.canUseFullScreenIntent()) {
                col.addView(pulsante("\uD83D\uDCF1  Attiva avviso a schermo intero", v -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        Toast.makeText(this, "Apri Impostazioni \u2192 App \u2192 Raccolta Rifiuti",
                                Toast.LENGTH_LONG).show();
                    }
                }));
            }
        }

        TextView h = testo("Prossime raccolte", 18, true, Color.parseColor("#0F172A"));
        h.setPadding(0, dp(20), 0, dp(6));
        col.addView(h);

        LocalDate oggi = LocalDate.now(Dati.ROMA);
        int i = 0;
        boolean evidenziata = false;
        for (Map.Entry<LocalDate, List<String>> e : r.tailMap(oggi, true).entrySet()) {
            boolean fatto = Dati.fatto(this, e.getKey());
            boolean prima = !fatto && !evidenziata;
            if (prima) evidenziata = true;
            col.addView(riga(e.getKey(), e.getValue(), prima, fatto));
            if (++i >= 40) break;
        }
        if (i == 0) col.addView(testo("Nessuna raccolta futura.", 15, false, Color.GRAY));

        setContentView(scroll);
    }

    private View riga(LocalDate d, List<String> tipi, boolean prima, boolean fatto) {
        LinearLayout riga = new LinearLayout(this);
        riga.setOrientation(LinearLayout.HORIZONTAL);
        riga.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(prima ? Color.parseColor("#DCFCE7") : (fatto ? Color.parseColor("#F1F5F9") : Color.WHITE));
        bg.setCornerRadius(dp(12));
        if (prima) bg.setStroke(dp(2), Color.parseColor("#16A34A"));
        riga.setBackground(bg);

        LinearLayout sx = new LinearLayout(this);
        sx.setOrientation(LinearLayout.VERTICAL);
        TextView data = testo(Dati.dataBreve(d), 16, true,
                Color.parseColor(prima ? "#15803D" : (fatto ? "#94A3B8" : "#0F172A")));
        sx.addView(data);
        if (prima) sx.addView(testo("PROSSIMA", 11, true, Color.parseColor("#16A34A")));
        if (fatto) sx.addView(testo("\u2713 FUORI", 11, true, Color.parseColor("#16A34A")));
        riga.addView(sx, new LinearLayout.LayoutParams(dp(96), LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout dx = new LinearLayout(this);
        dx.setOrientation(LinearLayout.VERTICAL);
        for (String t : tipi) {
            TextView tv = testo(Dati.emoji(t) + "  " + t, 16, prima, fatto ? Color.parseColor("#94A3B8") : Dati.colore(t));
            if (fatto) tv.setAlpha(0.6f);
            dx.addView(tv);
        }
        riga.addView(dx, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        riga.setLayoutParams(lp);
        return riga;
    }

    private Button pulsante(String testo, View.OnClickListener azione) {
        Button bt = new Button(this);
        bt.setText(testo);
        bt.setAllCaps(false);
        bt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        bt.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        bt.setOnClickListener(azione);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        bt.setLayoutParams(lp);
        return bt;
    }

    private TextView testo(String s, float sp, boolean grassetto, int colore) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colore);
        if (grassetto) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    // ------------------------------------------------------------ azioni
    private void provaAvviso() {
        LocalDate d = Dati.prossimaRaccolta(this);
        if (d == null) {
            messaggio("Prova avviso", "Nessuna raccolta in calendario: carica prima il file .ics.");
            return;
        }
        Dati.notifica(this, d, Dati.raccolte(this).get(d));
        startActivity(new Intent(this, AvvisoActivity.class).putExtra("data", d.toString()));
    }

    private void preferenze() {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(20), dp(8), dp(20), 0);

        f.addView(testo("Saluto (vuoto = nessuno)", 14, false, Color.DKGRAY));
        EditText saluto = campo(Dati.saluto(this), InputType.TYPE_CLASS_TEXT);
        f.addView(saluto);
        f.addView(testo("Ora avviso estate (ora legale)", 14, false, Color.DKGRAY));
        EditText estiva = campo(Dati.oraEstiva(this), InputType.TYPE_CLASS_DATETIME
                | InputType.TYPE_DATETIME_VARIATION_TIME);
        f.addView(estiva);
        f.addView(testo("Ora avviso inverno (ora solare)", 14, false, Color.DKGRAY));
        EditText invernale = campo(Dati.oraInvernale(this), InputType.TYPE_CLASS_DATETIME
                | InputType.TYPE_DATETIME_VARIATION_TIME);
        f.addView(invernale);

        new AlertDialog.Builder(this)
                .setTitle("Preferenze")
                .setView(f)
                .setNegativeButton("Annulla", null)
                .setPositiveButton("Salva", (dlg, w) -> {
                    String oe = Dati.normalizzaOra(estiva.getText().toString());
                    String oi = Dati.normalizzaOra(invernale.getText().toString());
                    if (oe == null || oi == null) {
                        Toast.makeText(this, "Ora non valida (es. 15:00)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    Dati.salvaPreferenze(this, saluto.getText().toString(), oe, oi);
                    Dati.pianifica(this, null);
                    disegna();
                })
                .show();
    }

    private EditText campo(String valore, int tipo) {
        EditText e = new EditText(this);
        e.setText(valore);
        e.setInputType(tipo);
        e.setSingleLine(true);
        return e;
    }
}
