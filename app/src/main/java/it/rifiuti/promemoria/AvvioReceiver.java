package it.rifiuti.promemoria;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Dopo il riavvio del telefono (o un cambio d'ora) riprogramma l'avviso. */
public class AvvioReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Dati.pianifica(c, null);
    }
}
