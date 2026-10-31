package tv.dumbtv.home;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.format.Formatter;

import java.util.List;
import java.util.Locale;

/** What the quick menu shows, and the one thing it does to the system: ends idle background apps. */
final class Quick {
    private static final long WEEK_MS = 7L * 24 * 60 * 60 * 1000;

    private Quick() {}

    static long available(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem;
    }

    static String status(Context c) {
        StringBuilder s = new StringBuilder();
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        String net;
        if (ni == null || !ni.isConnected()) net = "nicht verbunden";
        else if (ni.getType() == ConnectivityManager.TYPE_ETHERNET) net = "LAN";
        else if (ni.getType() == ConnectivityManager.TYPE_WIFI) net = "WLAN";
        else net = ni.getTypeName();
        s.append("Netzwerk: ").append(net).append('\n');

        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            s.append("Arbeitsspeicher frei: ").append(Formatter.formatFileSize(c, mi.availMem))
                    .append(" von ").append(Formatter.formatFileSize(c, mi.totalMem)).append('\n');
        }
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        s.append("Speicherplatz frei: ").append(Formatter.formatFileSize(c, fs.getAvailableBytes())).append('\n');

        long up = SystemClock.elapsedRealtime();
        long days = up / (24L * 60 * 60 * 1000), hours = up / (60L * 60 * 1000) % 24;
        s.append(String.format(Locale.getDefault(), "Läuft seit: %d Tg %d Std", days, hours));
        if (up > WEEK_MS) {
            s.append("\nNeustart empfohlen: Einstellungen > Mein Fire TV > Neu starten");
        }
        return s.toString();
    }

    /** Ends background processes of the listed apps; Android only ends the ones it can spare. */
    static void clean(Context c, List<Item> apps) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        for (Item it : apps) {
            if (!it.id.equals(c.getPackageName())) am.killBackgroundProcesses(it.id);
        }
    }
}
