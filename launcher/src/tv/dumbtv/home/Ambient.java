package tv.dumbtv.home;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Idle mode: the wallpapers cross-fade slowly, drifting a little, under a large clock. Any key
 * brings the home screen back. It uses only the pictures already in the wallpapers folder.
 */
final class Ambient {
    private static final long HOLD_MS = 15_000, FADE_MS = 2_000;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;

    private final Context context;
    private final Config cfg;
    private final FrameLayout layer;
    private final ImageView[] pics = new ImageView[2];
    private final TextView clock, date, caption;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private int generation, front, index;
    private boolean showing;

    Ambient(Context c, Config cfg, FrameLayout root) {
        this.context = c;
        this.cfg = cfg;
        layer = new FrameLayout(c);
        layer.setBackgroundColor(Color.BLACK);
        layer.setVisibility(View.GONE);
        for (int i = 0; i < pics.length; i++) {
            pics[i] = new ImageView(c);
            pics[i].setScaleType(ImageView.ScaleType.CENTER_CROP);
            pics[i].setAlpha(0f);
            layer.addView(pics[i], new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        View scrim = new View(c);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[] {0xB0000000, 0x00000000}));
        FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(MATCH, Ui.dp(c, 260), Gravity.BOTTOM);
        layer.addView(scrim, low);
        LinearLayout when = new LinearLayout(c);
        when.setOrientation(LinearLayout.VERTICAL);
        when.setPadding(Ui.dp(c, 56), 0, Ui.dp(c, 56), Ui.dp(c, 44));
        clock = Ui.text(c, 72, Ui.TEXT, Ui.LIGHT);
        clock.setShadowLayer(Ui.dp(c, 8), 0, Ui.dp(c, 1), 0x99000000);
        date = Ui.text(c, 20, Ui.MUTED, Ui.MEDIUM);
        date.setPadding(Ui.dp(c, 3), Ui.dp(c, 6), 0, 0);
        date.setShadowLayer(Ui.dp(c, 6), 0, Ui.dp(c, 1), 0x99000000);
        when.addView(clock);
        when.addView(date);
        layer.addView(when, new FrameLayout.LayoutParams(MATCH, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        caption = Ui.text(c, 15, Ui.MUTED, Ui.MEDIUM);
        caption.setShadowLayer(Ui.dp(c, 5), 0, Ui.dp(c, 1), 0xB0000000);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        cp.rightMargin = Ui.dp(c, 56);
        cp.bottomMargin = Ui.dp(c, 44);
        layer.addView(caption, cp);
        root.addView(layer, new FrameLayout.LayoutParams(MATCH, MATCH));
    }

    boolean showing() {
        return showing;
    }

    /** Starts the show; false when there is no wallpaper to show. */
    boolean show() {
        List<File> pool = cfg.wallpapers();
        if (pool.isEmpty() || showing) return false;
        showing = true;
        generation++;
        index = (int) (System.currentTimeMillis() / 1000 % pool.size());
        layer.animate().cancel();
        layer.setAlpha(0f);
        layer.setVisibility(View.VISIBLE);
        layer.animate().alpha(1f).setDuration(700).start();
        tick();
        next(generation, pool, true);
        return true;
    }

    void hide() {
        if (!showing) return;
        showing = false;
        generation++;
        ui.removeCallbacksAndMessages(null);
        layer.animate().cancel();
        layer.animate().alpha(0f).setDuration(250).withEndAction(() -> {
            if (showing) return;
            layer.setVisibility(View.GONE);
            for (ImageView p : pics) {
                p.animate().cancel();
                p.setImageDrawable(null);
            }
        }).start();
    }

    void close() {
        io.shutdownNow();
    }

    private void tick() {
        if (!showing) return;
        Date now = new Date();
        clock.setText(DateFormat.format(DateFormat.is24HourFormat(context) ? "HH:mm" : "h:mm", now));
        date.setText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now));
        ui.postDelayed(this::tick, 20_000);
    }

    private void next(int gen, List<File> pool, boolean first) {
        File f = pool.get(index++ % pool.size());
        DisplayMetrics m = context.getResources().getDisplayMetrics();
        io.execute(() -> {
            Bitmap b = Home.decode(f, m.widthPixels, m.heightPixels);
            ui.post(() -> {
                if (gen != generation || !showing) return;
                if (b != null) {
                    ImageView in = pics[1 - front], out = pics[front];
                    in.animate().cancel();
                    in.setImageBitmap(b);
                    caption.setText(cfg.caption(f));
                    in.setAlpha(0f);
                    in.animate().alpha(1f).setDuration(first ? 700 : FADE_MS).start();
                    ObjectAnimator drift = ObjectAnimator.ofPropertyValuesHolder(in,
                            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.07f),
                            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.07f));
                    drift.setDuration(HOLD_MS + 2 * FADE_MS);
                    drift.setInterpolator(new android.view.animation.LinearInterpolator());
                    drift.start();
                    out.animate().cancel();
                    out.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
                        if (gen == generation) out.setImageDrawable(null);
                    }).start();
                    front = 1 - front;
                }
                ui.postDelayed(() -> next(gen, pool, false), b == null ? 1_000 : HOLD_MS);
            });
        });
    }
}
