package tv.dumbtv.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Every app on the TV, in a grid. OK opens one; holding OK puts it on the home screen or takes it
 * off again (the home screen holds twelve: two rows of six).
 */
public final class AllApps extends Activity {
    static final int HOME_MAX = 12, COLUMNS = 6;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Map<String, TextView> badges = new HashMap<>();
    private Config cfg;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        cfg = Config.get(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(0xFF0C0C0E);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(dp(56), dp(36), dp(56), dp(40));
        scroll.addView(list);

        TextView title = Ui.text(this, 30, Ui.TEXT, Ui.LIGHT);
        title.setText("Alle Apps");
        TextView hint = Ui.text(this, 14, Ui.MUTED, Ui.MEDIUM);
        hint.setText("OK: öffnen   ·   OK lange drücken: auf die Startseite oder von ihr entfernen   ·   ★ = auf der Startseite");
        hint.setPadding(0, dp(8), 0, dp(24));
        list.addView(title);
        list.addView(hint);
        setContentView(scroll);

        io.execute(() -> {
            List<Item> items = new ArrayList<>();
            for (Item it : Catalog.apps(this)) {
                if (!it.id.startsWith("tv.dumbtv.") && !it.id.equals("com.amazon.tv.launcher")) items.add(it);
            }
            ui.post(() -> {
                if (!isDestroyed()) build(items);
            });
        });
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    private void build(List<Item> items) {
        int w = (getResources().getDisplayMetrics().widthPixels - dp(112) - COLUMNS * dp(18)) / COLUMNS;
        int h = w * 9 / 16;
        List<String> pinned = cfg.list("home.apps");
        LinearLayout row = null;
        View first = null;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (i % COLUMNS == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                list.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, WRAP));
            }
            Tile t = new Tile(this, it, Catalog.APPS, Catalog.label(cfg, it), w, h, "always", cfg.accent());
            t.setOnClickListener(v -> open(it));
            t.setOnLongClickListener(v -> {
                choose(it);
                return true;
            });
            FrameLayout cell = new FrameLayout(this);
            cell.setClipChildren(false);
            cell.addView(t, new FrameLayout.LayoutParams(WRAP, WRAP));
            TextView star = Ui.text(this, 16, 0xFFFFD60A, Ui.MEDIUM);
            star.setText("★");
            star.setShadowLayer(dp(3), 0, dp(1), 0xCC000000);
            star.setVisibility(pinned.contains(it.id) ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP | Gravity.END);
            sp.topMargin = dp(6);
            sp.rightMargin = dp(10);
            cell.addView(star, sp);
            badges.put(it.id, star);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
            lp.rightMargin = dp(18);
            lp.bottomMargin = dp(14);
            row.addView(cell, lp);
            if (first == null) first = t;
            if (!it.artRequested) {
                it.artRequested = true;
                io.execute(() -> {
                    Catalog.art(getPackageManager(), it, false);
                    ui.post(t::invalidate);
                });
            }
        }
        if (first != null) first.requestFocus();
    }

    private void open(Item it) {
        try {
            startActivity(new Intent(it.intent)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            Recent.opened(this, it.id);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Konnte nicht geöffnet werden", Toast.LENGTH_SHORT).show();
        }
    }

    /** Puts the app on the home screen, or takes it off, after the owner chose so. */
    private void choose(Item it) {
        List<String> ids = cfg.list("home.apps");
        boolean on = ids.contains(it.id);
        String[] actions = {on ? "Von der Startseite entfernen" : "Zur Startseite hinzufügen", "App-Info"};
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle(Catalog.label(cfg, it))
                .setItems(actions, (d, which) -> {
                    if (which == 1) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", it.id, null)));
                        return;
                    }
                    if (on) {
                        ids.remove(it.id);
                    } else if (ids.size() >= HOME_MAX) {
                        Toast.makeText(this, "Die Startseite ist voll (12 Apps). Erst eine App entfernen.",
                                Toast.LENGTH_LONG).show();
                        return;
                    } else {
                        ids.add(it.id);
                    }
                    cfg.setList("home.apps", ids);
                    TextView star = badges.get(it.id);
                    if (star != null) star.setVisibility(on ? View.GONE : View.VISIBLE);
                })
                .show();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
