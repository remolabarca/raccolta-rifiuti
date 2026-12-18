package it.rifiuti.promemoria;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.util.List;

/** Suona all'ora dell'avviso: mostra la notifica e programma il prossimo. */
public class AllarmeReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String s = intent.getStringExtra("data");
        LocalDate data = null;
        if (s != null) {
            try {
                data = LocalDate.parse(s);
            } catch (Exception ignored) { }
        }
        if (data != null) {
            List<String> tipi = Dati.raccolte(c).get(data);
            if (tipi != null && !tipi.isEmpty()) Dati.notifica(c, data, tipi);
        }
        Dati.pianifica(c, data);
    }
}
