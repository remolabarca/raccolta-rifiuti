package it.rifiuti.promemoria;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Dati, lettura del file .ics, orari e programmazione degli avvisi. */
public final class Dati {

    static final ZoneId ROMA = ZoneId.of("Europe/Rome");
    static final String CANALE = "promemoria_rifiuti_v2";
    private static final String CANALE_VECCHIO = "promemoria_rifiuti";
    static final int ID_NOTIFICA = 100;
    private static final String PREF = "rifiuti";
    private static final Locale IT = Locale.ITALIAN;

    private Dati() { }

    // ------------------------------------------------------------ aspetto dei rifiuti
    static String emoji(String tipo) {
        switch (tipo) {
            case "Carta": return "\uD83D\uDCF0";            // giornale
            case "Plastica": return "\uD83E\uDDF4";         // flacone
            case "Lattine": return "\uD83E\uDD6B";          // lattina
            case "Vetro": return "\uD83C\uDF7E";            // bottiglia
            case "Organico": return "\uD83C\uDF4E";         // mela
            case "Indistinto": return "\uD83D\uDDD1\uFE0F"; // cestino
            case "Verde (a pagamento)": return "\uD83C\uDF3F";
            case "Cartoni ditte": return "\uD83D\uDCE6";
            case "Ingombranti": return "\uD83D\uDECB\uFE0F";
            default: return "\u267B\uFE0F";                 // riciclo
        }
    }

    static int colore(String tipo) {
        switch (tipo) {
            case "Carta": return Color.parseColor("#2563EB");
            case "Plastica": return Color.parseColor("#CA8A04");
            case "Lattine": return Color.parseColor("#6B7280");
            case "Vetro": return Color.parseColor("#16A34A");
            case "Organico": return Color.parseColor("#92400E");
            case "Indistinto": return Color.parseColor("#4B5563");
            case "Verde (a pagamento)": return Color.parseColor("#65A30D");
            case "Cartoni ditte": return Color.parseColor("#B45309");
            case "Ingombranti": return Color.parseColor("#7C3AED");
            default: return Color.parseColor("#16A34A");
        }
    }

    static String elenco(List<String> tipi) {
        StringBuilder sb = new StringBuilder();
        for (String t : tipi) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(emoji(t)).append(' ').append(t);
        }
        return sb.toString();
    }

    static String dataEstesa(LocalDate d) {
        String s = d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", IT));
        return s.substring(0, 1).toUpperCase(IT) + s.substring(1);
    }

    static String dataBreve(LocalDate d) {
        String g = d.format(DateTimeFormatter.ofPattern("EEE", IT));
        g = g.substring(0, 1).toUpperCase(IT) + g.substring(1).replace(".", "");
        return g + " " + d.format(DateTimeFormatter.ofPattern("dd/MM", IT));
    }

    // ------------------------------------------------------------ preferenze
    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    static String saluto(Context c) { return sp(c).getString("saluto", "Ciao Monica"); }
    static String oraEstiva(Context c) { return sp(c).getString("ora_estiva", "17:00"); }
    static String oraInvernale(Context c) { return sp(c).getString("ora_invernale", "15:00"); }

    static void salvaPreferenze(Context c, String saluto, String estiva, String invernale) {
        sp(c).edit().putString("saluto", saluto.trim())
                .putString("ora_estiva", estiva).putString("ora_invernale", invernale).apply();
    }

    /** "15.0" "15:00" "9:5" -> "15:00" / "09:05"; null se non valida. */
    static String normalizzaOra(String s) {
        try {
            String[] p = s.trim().replace('.', ':').split(":");
            int h = Integer.parseInt(p[0].trim());
            int m = p.length > 1 ? Integer.parseInt(p[1].trim()) : 0;
            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return String.format(Locale.ROOT, "%02d:%02d", h, m);
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------ calendario salvato
    static TreeMap<LocalDate, List<String>> raccolte(Context c) {
        TreeMap<LocalDate, List<String>> out = new TreeMap<>();
        try {
            JSONObject o = new JSONObject(sp(c).getString("raccolte", "{}"));
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                JSONArray a = o.getJSONArray(k);
                List<String> tipi = new ArrayList<>();
                for (int i = 0; i < a.length(); i++) tipi.add(a.getString(i));
                out.put(LocalDate.parse(k), tipi);
            }
        } catch (JSONException e) {
            // dati vuoti o rovinati: si riparte da zero
        }
        return out;
    }

    static void salvaRaccolte(Context c, TreeMap<LocalDate, List<String>> r) {
        JSONObject o = new JSONObject();
        try {
            for (Map.Entry<LocalDate, List<String>> e : r.entrySet()) {
                o.put(e.getKey().toString(), new JSONArray(e.getValue()));
            }
        } catch (JSONException ignored) { }
        sp(c).edit().putString("raccolte", o.toString()).apply();
    }

    private static final Pattern RIGA = Pattern.compile(
            "^Raccolta di (\\d{2})/(\\d{2})/(\\d{4}): ([^\\n]*?)\\.\\s*(\\n|$)");

    /** Legge il testo di un .ics creato dal programma per PC. Ritorna i giorni letti. */
    static TreeMap<LocalDate, List<String>> leggiIcs(String testo) {
        TreeMap<LocalDate, List<String>> out = new TreeMap<>();
        if (testo.startsWith("\uFEFF")) testo = testo.substring(1);
        String unito = testo.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "");
        for (String riga : unito.split("\n")) {
            if (!riga.startsWith("DESCRIPTION")) continue;
            int due = riga.indexOf(':');
            if (due < 0) continue;
            String v = riga.substring(due + 1)
                    .replace("\\n", "\n").replace("\\N", "\n")
                    .replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\");
            Matcher m = RIGA.matcher(v);
            if (!m.find()) continue;
            try {
                LocalDate d = LocalDate.of(Integer.parseInt(m.group(3)),
                        Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
                List<String> tipi = new ArrayList<>();
                for (String t : m.group(4).split(",")) {
                    t = t.trim();
                    if (!t.isEmpty()) tipi.add(t);
                }
                if (!tipi.isEmpty()) out.put(d, tipi);
            } catch (Exception ignored) { }
        }
        return out;
    }

    /** Unisce il nuovo calendario a quello salvato (toglie le date di oltre un mese fa). */
    static int importa(Context c, String testo) {
        TreeMap<LocalDate, List<String>> nuove = leggiIcs(testo);
        if (nuove.isEmpty()) return 0;
        TreeMap<LocalDate, List<String>> tutte = raccolte(c);
        tutte.putAll(nuove);
        LocalDate limite = LocalDate.now(ROMA).minusDays(31);
        tutte.headMap(limite).clear();
        salvaRaccolte(c, tutte);
        return nuove.size();
    }

    // ------------------------------------------------------------ orari
    static boolean estate(LocalDate giorno) {
        return ROMA.getRules().isDaylightSavings(giorno.atTime(12, 0).atZone(ROMA).toInstant());
    }

    static LocalTime oraPer(Context c, LocalDate vigilia) {
        String s = estate(vigilia) ? oraEstiva(c) : oraInvernale(c);
        String n = normalizzaOra(s);
        return LocalTime.parse(n != null ? n : "15:00");
    }

    /** Momento dell'avviso per una raccolta: il giorno prima, all'ora della stagione. */
    static ZonedDateTime momentoAvviso(Context c, LocalDate raccolta) {
        LocalDate vigilia = raccolta.minusDays(1);
        return vigilia.atTime(oraPer(c, vigilia)).atZone(ROMA);
    }

    /** Prima raccolta il cui avviso deve ancora suonare (e successiva a 'dopo', se indicato). */
    static LocalDate prossimaDaAvvisare(Context c, LocalDate dopo) {
        ZonedDateTime adesso = ZonedDateTime.now(ROMA);
        for (LocalDate d : raccolte(c).keySet()) {
            if (dopo != null && !d.isAfter(dopo)) continue;
            if (momentoAvviso(c, d).isAfter(adesso)) return d;
        }
        return null;
    }

    /** Prima raccolta da domani in poi (per "Prova avviso"). */
    static LocalDate prossimaRaccolta(Context c) {
        LocalDate domani = LocalDate.now(ROMA).plusDays(1);
        LocalDate k = raccolte(c).ceilingKey(domani);
        return k;
    }

    // ------------------------------------------------------------ "Fatto" e frasi
    static boolean fatto(Context c, LocalDate d) {
        return sp(c).getStringSet("fatti", new HashSet<>()).contains(d.toString());
    }

    static void segnaFatto(Context c, LocalDate d) {
        Set<String> f = new HashSet<>(sp(c).getStringSet("fatti", new HashSet<>()));
        f.add(d.toString());
        LocalDate limite = LocalDate.now(ROMA).minusDays(40);
        f.removeIf(x -> {
            try {
                return LocalDate.parse(x).isBefore(limite);
            } catch (Exception e) {
                return true;
            }
        });
        sp(c).edit().putStringSet("fatti", f).apply();
    }

    /** "Ciao Monica" -> "Monica" (per "Brava Monica!"). */
    static String nome(Context c) {
        String s = saluto(c).trim();
        if (s.toLowerCase(IT).startsWith("ciao ")) return s.substring(5).trim();
        return "";
    }

    static final String[] FRASI = {
            "Anche oggi campionessa del riciclo",
            "Il pianeta ringrazia!",
            "Missione compiuta!",
            "I bidoni ti fanno l'inchino",
            "Raccolta differenziata: 10 e lode",
            "Casa in ordine, mondo più pulito",
            "Sei la regina della differenziata",
            "Anche Gattico-Veruno ringrazia",
            "Un piccolo gesto, un grande aiuto",
            "Il camion della raccolta ti saluta"};

    static String frase() {
        return FRASI[new Random().nextInt(FRASI.length)];
    }

    /** Prima raccolta dopo 'dopo' non ancora fatta. */
    static LocalDate prossimaDopo(Context c, LocalDate dopo) {
        for (LocalDate d : raccolte(c).tailMap(dopo, false).keySet()) {
            if (!fatto(c, d)) return d;
        }
        return null;
    }

    // ------------------------------------------------------------ scena della stagione
    static final class Scena {
        final int video;
        final boolean natale;
        final int sfondoAlto, sfondoBasso;

        Scena(int video, boolean natale, String alto, String basso) {
            this.video = video;
            this.natale = natale;
            this.sfondoAlto = Color.parseColor(alto);
            this.sfondoBasso = Color.parseColor(basso);
        }
    }

    static Scena scena(LocalDate oggi) {
        int m = oggi.getMonthValue();
        if (m == 12) return new Scena(R.raw.scena_natale, true, "#E0F2FE", "#F0FDF4");
        if (m <= 2) return new Scena(R.raw.scena_inverno, false, "#E0F2FE", "#F8FAFC");
        if (m <= 5) return new Scena(R.raw.scena_primavera, false, "#FCE7F3", "#F0FDF4");
        if (m <= 8) return new Scena(R.raw.scena_estate, false, "#E0F2FE", "#FEF9C3");
        if (m == 10 && oggi.getDayOfMonth() >= 20) return new Scena(R.raw.scena_halloween, false, "#FFEDD5", "#FEF3C7");
        return new Scena(R.raw.scena_autunno, false, "#FFEDD5", "#FEFCE8");
    }

    // ------------------------------------------------------------ sveglia
    private static PendingIntent intentAllarme(Context c, LocalDate data) {
        Intent i = new Intent(c, AllarmeReceiver.class);
        if (data != null) i.putExtra("data", data.toString());
        return PendingIntent.getBroadcast(c, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Programma la sveglia per il prossimo avviso (sostituisce quella precedente). */
    static LocalDate pianifica(Context c, LocalDate dopo) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        LocalDate d = prossimaDaAvvisare(c, dopo);
        if (am == null) return d;
        if (d == null) {
            am.cancel(intentAllarme(c, null));
            return null;
        }
        long quando = momentoAvviso(c, d).toInstant().toEpochMilli();
        PendingIntent pi = intentAllarme(c, d);
        boolean esatto = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        try {
            if (esatto) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi);
        }
        return d;
    }

    // ------------------------------------------------------------ notifica
    static void creaCanale(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CANALE_VECCHIO) != null) nm.deleteNotificationChannel(CANALE_VECCHIO);
        if (nm.getNotificationChannel(CANALE) != null) return;
        NotificationChannel ch = new NotificationChannel(CANALE, "Promemoria rifiuti",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Avviso del giorno prima della raccolta");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 400, 200, 400});
        Uri suono = Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.notifica);
        ch.setSound(suono, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        nm.createNotificationChannel(ch);
    }

    static void notifica(Context c, LocalDate data, List<String> tipi) {
        creaCanale(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        Intent apri = new Intent(c, AvvisoActivity.class)
                .putExtra("data", data.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 2, apri,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String s = saluto(c);
        String titolo = s.isEmpty() ? "Raccolta rifiuti" : s + "!";
        String testo = "Stasera porta fuori: " + elenco(tipi);
        Notification n = new Notification.Builder(c, CANALE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(colore(tipi.get(0)))
                .setContentTitle(titolo)
                .setContentText(testo)
                .setStyle(new Notification.BigTextStyle().bigText(
                        testo + "\nRaccolta di " + dataEstesa(data).toLowerCase(IT)
                                + " \u00B7 esporre entro le 05:00"))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .build();
        try {
            nm.notify(ID_NOTIFICA, n);
        } catch (SecurityException ignored) {
            // permesso notifiche negato
        }
    }
}
