package tv.dumbtv.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Every wallpaper as a thumbnail with its description. OK asks whether to delete the picture, so
 * single pictures that do not please can go. The file itself is removed from the wallpapers folder.
 */
public final class Gallery extends Activity {
    private static final int COLUMNS = 4;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> thumbs = new LruCache<>(48);
    private final List<File> files = new ArrayList<>();
    private Config cfg;
    private BaseAdapter adapter;
    private TextView title;
    private int cellW, thumbH;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        cfg = Config.get(this);
        files.addAll(cfg.allWallpapers());
        cellW = (getResources().getDisplayMetrics().widthPixels - dp(112) - (COLUMNS - 1) * dp(18)) / COLUMNS;
        thumbH = cellW * 9 / 16;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0C0C0E);
        root.setPadding(dp(56), dp(32), dp(56), 0);
        title = Ui.text(this, 30, Ui.TEXT, Ui.LIGHT);
        TextView hint = Ui.text(this, 14, Ui.MUTED, Ui.MEDIUM);
        hint.setText("OK: Bild löschen   ·   Zurück: schließen   ·   Gelöschte Bilder lassen sich mit tools/wallpapers.py wieder laden");
        hint.setPadding(0, dp(8), 0, dp(20));
        root.addView(title);
        root.addView(hint);

        GridView grid = new GridView(this);
        grid.setNumColumns(COLUMNS);
        grid.setHorizontalSpacing(dp(18));
        grid.setVerticalSpacing(dp(14));
        grid.setClipToPadding(false);
        grid.setPadding(0, dp(6), 0, dp(24));
        grid.setVerticalScrollBarEnabled(false);
        GradientDrawable selector = new GradientDrawable();
        selector.setColor(0x00000000);
        selector.setStroke(dp(3), cfg.accent());
        selector.setCornerRadius(dp(8));
        grid.setSelector(selector);
        grid.setDrawSelectorOnTop(true);
        adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return files.size();
            }

            @Override
            public Object getItem(int i) {
                return files.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                Cell c = convert instanceof Cell ? (Cell) convert : new Cell();
                c.bind(files.get(i));
                return c;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> confirm(pos));
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        updateTitle();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    private void updateTitle() {
        title.setText("Hintergrundbilder (" + files.size() + ")");
    }

    private void confirm(int pos) {
        if (pos < 0 || pos >= files.size()) return;
        File f = files.get(pos);
        String text = cfg.caption(f);
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle("Bild löschen?")
                .setMessage((text.isEmpty() ? "" : text + "\n") + f.getName())
                .setPositiveButton("Löschen", (d, w) -> {
                    if (f.delete()) {
                        files.remove(f);
                        thumbs.remove(f.getPath());
                        adapter.notifyDataSetChanged();
                        updateTitle();
                        Toast.makeText(this, "Gelöscht", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Löschen nicht möglich. Per adb: adb shell rm "
                                + f.getPath(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    /** A thumbnail with a line of text under it. */
    private final class Cell extends LinearLayout {
        private final ImageView image;
        private final TextView label;
        private String path = "";

        Cell() {
            super(Gallery.this);
            setOrientation(VERTICAL);
            image = new ImageView(Gallery.this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(0xFF1C1D21);
            label = Ui.text(Gallery.this, 13, Ui.MUTED, Ui.MEDIUM);
            label.setMaxLines(2);
            label.setGravity(Gravity.START);
            label.setPadding(dp(2), dp(6), dp(2), 0);
            addView(image, new LinearLayout.LayoutParams(cellW, thumbH));
            addView(label, new LinearLayout.LayoutParams(cellW, WRAP));
            setLayoutParams(new AbsListView.LayoutParams(cellW, thumbH + dp(46)));
        }

        void bind(File f) {
            path = f.getPath();
            String text = cfg.caption(f);
            label.setText(text.isEmpty() ? f.getName() : text);
            Bitmap cached = thumbs.get(path);
            image.setImageBitmap(cached);
            if (cached != null) return;
            final String wanted = path;
            io.execute(() -> {
                Bitmap b = decode(f);
                if (b == null) return;
                ui.post(() -> {
                    thumbs.put(wanted, b);
                    if (wanted.equals(path)) image.setImageBitmap(b);
                });
            });
        }
    }

    private Bitmap decode(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = Math.max(1, o.outWidth / cellW);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
