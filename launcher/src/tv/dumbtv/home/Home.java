package tv.dumbtv.home;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class Home extends Activity {
    /** How long Menu is held to open Options while the child lock is on. */
    static final long UNLOCK_MS = 3000;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final ExecutorService colorIo = Executors.newSingleThreadExecutor();
    private final List<TextView> chips = new ArrayList<>();
    private Config cfg;
    private TvInputManager tv;
    private int applied = -1, appsGeneration;
    private boolean resumed, landed, unlockOpened;
    private String lastFocusedKind;
    private String lastAppId;
    private String lastInputId;
    private FrameLayout root;
    private ImageView wall;
    private View shade;
    private View tint;
    private TextView clock, date;
    private Meter meter;
    private ScrollView page;
    private TextView caption, vpn;
    private ObjectAnimator drift;
    private final ConnectivityManager.NetworkCallback vpnWatch = new ConnectivityManager.NetworkCallback() {
        @Override
        public void onAvailable(Network n) {
            ui.post(Home.this::updateVpn);
        }

        @Override
        public void onLost(Network n) {
            ui.post(Home.this::updateVpn);
        }
    };
    private Row apps, inputs, used;
    private TextView heroTitle, heroSub;
    private Ambient ambient;
    private String lastUsedId;
    private Map<String, Long> lastUsed = new HashMap<>();
    private final Runnable idle = () -> {
        if (resumed && this.moving == null && ambient != null) ambient.show();
    };
    private Map<String, Long> recent = new HashMap<>();
    private Tile moving;
    private String wallKey;
    private String backgroundMode;
    private ValueAnimator colorAnimation;
    private int displayedColor, targetColor;
    private boolean tintWallpaper;

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            Uri data = i.getData();
            loadApps(data == null ? null : data.getSchemeSpecificPart());
        }
    };

    private final BroadcastReceiver time = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            tick();
        }
    };

    private final TvInputManager.TvInputCallback inputWatch = new TvInputManager.TvInputCallback() {
        @Override
        public void onInputStateChanged(String id, int state) {
            loadInputs();
        }

        @Override
        public void onInputAdded(String id) {
            loadInputs();
        }

        @Override
        public void onInputRemoved(String id) {
            loadInputs();
        }

        @Override
        public void onInputUpdated(String id) {
            loadInputs();
        }
    };

    private final class Row {
        final String kind;
        final TextView title;
        final HorizontalScrollView scroll;
        final LinearLayout strip;
        final Grid grid;
        List<Item> all = new ArrayList<>();

        Row(String kind, String name, LinearLayout parent) {
            this.kind = kind;
            int edge = dp(56), bleed = dp(14);
            title = Ui.text(Home.this, 12, Ui.MUTED, Ui.MEDIUM);
            title.setShadowLayer(dp(4), 0, dp(1), 0xB0000000);
            title.setText(name.toUpperCase(Locale.ROOT));
            title.setLetterSpacing(0.14f);
            title.setPadding(edge, dp(20), edge, dp(2));
            strip = new LinearLayout(Home.this);
            strip.setClipChildren(false);
            strip.setClipToPadding(false);
            strip.setPadding(bleed, dp(12), bleed, dp(8));
            scroll = new HorizontalScrollView(Home.this) {
                /** Keeps the focused tile centered, except near either end of the row. */
                @Override
                protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) {
                    if (getChildCount() == 0) return 0;
                    int range = Math.max(0, getChildAt(0).getWidth() - (getWidth() - getPaddingLeft() - getPaddingRight()));
                    int target = Math.max(0, Math.min(range, r.centerX() - getWidth() / 2));
                    return target - getScrollX();
                }
            };
            scroll.setFocusable(false);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            scroll.setClipChildren(false);
            scroll.setClipToPadding(false);
            scroll.setPadding(edge - bleed, 0, edge - bleed, 0);
            scroll.addView(strip, new FrameLayout.LayoutParams(WRAP, WRAP));
            grid = new Grid(Home.this);
            grid.setPadding(edge, dp(12), edge, dp(8));
            parent.addView(title, new LinearLayout.LayoutParams(MATCH, WRAP));
            parent.addView(scroll, new LinearLayout.LayoutParams(MATCH, WRAP));
            parent.addView(grid, new LinearLayout.LayoutParams(MATCH, WRAP));
        }

        /** Whichever container currently holds the tiles, following Options › Layout. */
        ViewGroup tiles() {
            return "grid".equals(cfg.get(Config.LAYOUT)) ? grid : strip;
        }

        void setVisible(boolean on) {
            boolean gridMode = "grid".equals(cfg.get(Config.LAYOUT));
            // The two home rows carry no heading; only the inputs row does.
            title.setVisibility(on && Catalog.INPUTS.equals(kind) ? View.VISIBLE : View.GONE);
            scroll.setVisibility(on && !gridMode ? View.VISIBLE : View.GONE);
            grid.setVisibility(on && gridMode ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Future<List<Item>> catalog = io.submit(() -> Catalog.apps(this));
        cfg = Config.get(this);
        Future<Map<String, Long>> times = io.submit(() -> Recent.times(this));
        tv = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        setContentView(build());

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
        Keeper.start(this);
        if (tv != null) tv.registerCallback(inputWatch, ui);
        firstApps(catalog, times);
        loadInputs();
    }

    /**
     * Waits for the app list and loads the art of the tiles that fit on screen, so the first
     * frame is complete. After a cold start that frame is what people see first: loading in the
     * background drew the Inputs row alone, focused HDMI 1 for ~0.3 s, then popped the apps and
     * their banners in.
     */
    private void firstApps(Future<List<Item>> catalog, Future<Map<String, Long>> times) {
        try {
            apps.all = catalog.get();
            lastUsed = times.get();
            recent = lastUsed;
        } catch (ExecutionException e) {
            loadApps(null);
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            loadApps(null);
            return;
        }
        int fit = getResources().getDisplayMetrics().widthPixels / (cardSize()[0] + dp(18)) + 1;
        for (Item it : homeApps()) {
            if (fit-- <= 0) break;
            Catalog.art(getPackageManager(), it, "afterglow".equals(cfg.get(Config.TILE_STYLE)));
            it.artRequested = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Guard.arrived(this);
        cfg.refresh();
        cfg.visited();
        if (cfg.version() != applied) apply();
        else background();
        refreshRecent();
        armIdle();
        realign();
        startDrift();
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            try {
                cm.registerNetworkCallback(new NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), vpnWatch);
            } catch (RuntimeException ignored) {
                // the periodic check in tick() still shows the state
            }
        }
        updateVpn();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(time, f);
        tick();
    }

    @Override
    public void onEnterAnimationComplete() {
        Guard.shown();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        ui.removeCallbacks(idle);
        stopDrift();
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            try {
                cm.unregisterNetworkCallback(vpnWatch);
            } catch (IllegalArgumentException ignored) {
                // it was never registered
            }
        }
        if (ambient != null) ambient.hide();
        stopColorAnimation();
        targetColor = 0;
        unregisterReceiver(time);
        if (moving != null) stopMoving();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(packages);
        if (tv != null) tv.unregisterCallback(inputWatch);
        io.shutdownNow();
        colorIo.shutdownNow();
        if (ambient != null) ambient.close();
        super.onDestroy();
    }

    /**
     * Android 9 keeps a hidden window's GPU context (about 35 MB on this TV) unless memory is
     * critical. Dropping it while an app plays costs one context rebuild on the way back.
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level < TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_COMPLETE) return;
        try {
            Class<?> wmg = Class.forName("android.view.WindowManagerGlobal");
            Object global = wmg.getMethod("getInstance").invoke(null);
            wmg.getMethod("trimMemory", int.class).invoke(global, TRIM_MEMORY_COMPLETE);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // not reachable on this build: the context simply stays
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (moving != null) stopMoving();
        if (resumed) focusFirst();
    }

    @Override
    public void onBackPressed() {
        focusFirst();
    }

    /** Idle mode starts after Home › ambient minutes without a key (home.conf ambient=off|1|3|5|10). */
    private void armIdle() {
        ui.removeCallbacks(idle);
        String v = cfg.get("ambient", "3");
        if (!resumed || "off".equals(v)) return;
        int minutes;
        try {
            minutes = Integer.parseInt(v);
        } catch (NumberFormatException e) {
            minutes = 3;
        }
        ui.postDelayed(idle, Math.max(1, minutes) * 60_000L);
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        if (ambient == null || !ambient.showing()) armIdle();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (ambient != null && ambient.showing()) {
            // The key that wakes the screen does nothing else.
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                ambient.hide();
                armIdle();
            }
            return true;
        }
        if (moving == null) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    shift(-1);
                    break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    shift(1);
                    break;
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    // In a grid, up and down move the tile a whole line; a strip has no lines.
                    if (moving.getParent() instanceof Grid) {
                        int cols = ((Grid) moving.getParent()).columns();
                        shift(e.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP ? -cols : cols);
                    }
                    break;
                default:
                    stopMoving();
            }
        }
        return true;
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_MENU && locked()) {
            // Repeats keep arriving while the button is held; the first one past the hold opens it.
            if (e.getRepeatCount() == 0) {
                unlockOpened = false;
            } else if (!unlockOpened && e.getEventTime() - e.getDownTime() >= UNLOCK_MS) {
                unlockOpened = true;
                startActivity(new Intent(this, Options.class));
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_MENU) {
            View f = getCurrentFocus();
            if (f instanceof Tile) menu((Tile) f);
            else startActivity(new Intent(this, Options.class));
            return true;
        }
        return super.onKeyDown(code, e);
    }

    /**
     * The scroll position for a focused rect {@code r}: the earliest of the top, the apps row or
     * the inputs row that still shows the row holding {@code r} whole.
     */
    private int rowTarget(ScrollView page, Rect r) {
        View content = page.getChildAt(0);
        List<int[]> rows = rowBlocks(content);
        int[] at = null;
        for (int[] b : rows) {
            if (r.centerY() >= b[0]) at = b;
        }
        if (at == null) return 0;
        int visible = page.getHeight() - page.getPaddingTop() - page.getPaddingBottom();
        int range = Math.max(0, content.getHeight() - visible);
        return Math.max(0, Math.min(range, stopFor(at, rows, visible)));
    }

    /**
     * Title top and strip bottom of each visible row, in {@code content}'s coordinates. In grid
     * mode every line of tiles is its own block (the first one starting at the row title), so
     * a grid taller than the screen still scrolls a whole line at a time.
     */
    private List<int[]> rowBlocks(View content) {
        List<int[]> rows = new ArrayList<>();
        for (Row row : new Row[] {used, apps, inputs}) {
            if (row.scroll.getVisibility() == View.VISIBLE) {
                rows.add(new int[] {startOf(row, content), topIn(row.scroll, content) + row.scroll.getHeight()});
            } else if (row.grid.getVisibility() == View.VISIBLE) {
                int gridTop = topIn(row.grid, content), lastTop = Integer.MIN_VALUE;
                for (int i = 0; i < row.grid.getChildCount(); i++) {
                    View t = row.grid.getChildAt(i);
                    if (t.getTop() == lastTop) continue;
                    int start = lastTop == Integer.MIN_VALUE ? startOf(row, content) : gridTop + t.getTop() - dp(12);
                    lastTop = t.getTop();
                    rows.add(new int[] {start, gridTop + t.getBottom() + dp(8)});
                }
            }
        }
        return rows;
    }

    /** The earliest of the top or a row title that shows the whole of {@code at}. */
    private static int stopFor(int[] at, List<int[]> rows, int height) {
        if (height >= at[1]) return 0;
        for (int[] b : rows) {
            if (b[0] <= at[0] && b[0] + height >= at[1]) return b[0];
        }
        return at[0];
    }

    /**
     * When the page is taller than the screen, pads its bottom just enough that every row's stop
     * is reachable. Otherwise the last stop is clamped and the clock above it shows half cut.
     */
    private void fitBottom(ScrollView page) {
        View content = page.getChildAt(0);
        if (content == null || page.getHeight() == 0) return;
        int base = dp(32), height = page.getHeight() - page.getPaddingTop() - page.getPaddingBottom();
        int natural = content.getHeight() - content.getPaddingBottom() + base;
        int want = base;
        if (natural > height) {
            int last = 0;
            List<int[]> rows = rowBlocks(content);
            for (int[] b : rows) last = Math.max(last, stopFor(b, rows, height));
            want = base + Math.max(0, last + height - natural);
        }
        if (content.getPaddingBottom() != want) {
            content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), content.getPaddingRight(), want);
        }
    }

    /** Top of a row in {@code content}: its heading, or the strip itself when it has no heading. */
    private int startOf(Row row, View content) {
        return topIn(row.title.getVisibility() == View.GONE ? row.scroll.getVisibility() == View.VISIBLE
                ? row.scroll : row.grid : row.title, content);
    }

    /** {@code v}'s top edge in {@code content}'s coordinates. */
    private static int topIn(View v, View content) {
        int y = 0;
        while (v != null && v != content) {
            y += v.getTop();
            v = (View) v.getParent();
        }
        return y;
    }

    private View build() {
        root = new FrameLayout(this);
        wall = new ImageView(this);
        wall.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wall, new FrameLayout.LayoutParams(MATCH, MATCH));
        shade = new View(this);
        root.addView(shade, new FrameLayout.LayoutParams(MATCH, MATCH));
        tint = new View(this);
        root.addView(tint, new FrameLayout.LayoutParams(MATCH, MATCH));

        ScrollView scroll = new ScrollView(this) {
            /** Scrolls in whole rows: the focused row shows complete, and a row starts at the top edge. */
            @Override
            protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) {
                return rowTarget(this, r) - getScrollY();
            }

            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                fitBottom(this);
            }

            /**
             * Up and down only move the focus; scrolling follows it. Left to ScrollView, a press
             * with nothing focusable that way scrolls half a screen and leaves rows cut.
             */
            @Override
            public boolean executeKeyEvent(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.KEYCODE_DPAD_UP:
                    case KeyEvent.KEYCODE_DPAD_DOWN:
                    case KeyEvent.KEYCODE_PAGE_UP:
                    case KeyEvent.KEYCODE_PAGE_DOWN:
                    case KeyEvent.KEYCODE_SPACE:
                        return false;
                    default:
                        return super.executeKeyEvent(e);
                }
            }
        };
        page = scroll;
        scroll.setFocusable(false);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setClipChildren(false);
        root.addView(scroll, new FrameLayout.LayoutParams(MATCH, MATCH));

        LinearLayout column = new LinearLayout(this) {
            @Override
            public View focusSearch(View focused, int direction) {
                if (direction == View.FOCUS_DOWN && chips.contains(focused)) {
                    View remembered = rememberedTile(lastFocusedKind);
                    if (remembered != null) return remembered;
                    View below = nearest(apps.tiles(), focused);
                    if (below != null) return below;
                }
                if (focused instanceof Tile
                        && focused.getParent() instanceof ViewGroup) {
                    Tile tile = (Tile) focused;
                    ViewGroup parent = (ViewGroup) tile.getParent();
                    int idx = parent.indexOfChild(tile);
                    int count = parent.getChildCount();
                    boolean grid = parent instanceof Grid;
                    int cols = grid ? ((Grid) parent).columns() : 1;

                    // Left and right stop at the edge of a row instead of jumping away
                    // from it: no tile of another row takes the focus.
                    if (direction == View.FOCUS_LEFT) {
                        boolean edge = grid ? idx % cols == 0 : idx == 0;
                        if (edge) return focused;
                    }
                    if (direction == View.FOCUS_RIGHT) {
                        boolean edge = grid
                                ? (idx + 1) % cols == 0 || idx == count - 1
                                : idx == count - 1;
                        if (edge) return focused;
                    }

                    // Down from the last line of the apps row lands on the input that was
                    // focused last, not on whichever one happens to be closest.
                    if (direction == View.FOCUS_DOWN
                            && Catalog.APPS.equals(tile.kind)) {
                        boolean hasBelow = grid && belowInGrid(parent, tile);
                        if (!hasBelow) {
                            View remembered = rememberedTile(Catalog.INPUTS);
                            if (remembered != null) return remembered;
                            View below = nearest(inputs.tiles(), focused);
                            if (below != null) return below;
                        }
                    }
                    // Up from the first line of the inputs row goes back to the app that was
                    // focused last.
                    if (direction == View.FOCUS_UP
                            && Catalog.INPUTS.equals(tile.kind)) {
                        boolean hasAbove = grid && aboveInGrid(parent, tile);
                        if (!hasAbove) {
                            View remembered = rememberedTile(Catalog.APPS);
                            if (remembered != null) return remembered;
                            View above = nearest(apps.tiles(), focused);
                            if (above != null) return above;
                        }
                    }
                }
                return super.focusSearch(focused, direction);
            }
        };
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);
        column.setPadding(0, dp(8), 0, dp(32));
        scroll.addView(column, new FrameLayout.LayoutParams(MATCH, WRAP));

        // Clock, buttons and the name line stay put at the top; only the rows scroll under them.
        LinearLayout top = new LinearLayout(this) {
            @Override
            public View focusSearch(View focused, int direction) {
                if (direction == View.FOCUS_DOWN && chips.contains(focused)) {
                    View remembered = rememberedTile(lastFocusedKind);
                    if (remembered != null) return remembered;
                    View below = nearest(used.tiles(), focused);
                    if (below == null) below = nearest(apps.tiles(), focused);
                    if (below != null) return below;
                }
                return super.focusSearch(focused, direction);
            }
        };
        top.setOrientation(LinearLayout.VERTICAL);
        top.setClipChildren(false);
        top.setClipToPadding(false);
        top.setPadding(0, dp(28), 0, 0);
        scroll.setPadding(0, dp(210), 0, 0); // a first guess, until the header has been measured
        top.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            int h = b - t;
            if (scroll.getPaddingTop() != h) scroll.post(() -> scroll.setPadding(0, h, 0, 0));
        });
        root.addView(top, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP));

        LinearLayout head = new LinearLayout(this);
        head.setClipChildren(false);
        head.setClipToPadding(false);
        head.setGravity(Gravity.TOP);
        head.setPadding(dp(56), 0, dp(56), dp(12));
        LinearLayout when = new LinearLayout(this);
        when.setOrientation(LinearLayout.VERTICAL);
        clock = Ui.text(this, 52, Ui.TEXT, Ui.LIGHT);
        clock.setShadowLayer(dp(8), 0, dp(1), 0x99000000);
        date = Ui.text(this, 15, Ui.MUTED, Ui.MEDIUM);
        date.setShadowLayer(dp(5), 0, dp(1), 0x99000000);
        date.setPadding(dp(2), dp(8), 0, 0);
        when.addView(clock);
        LinearLayout dateLine = new LinearLayout(this);
        dateLine.addView(date);
        vpn = Ui.text(this, 14, 0xFF34C759, Ui.MEDIUM);
        vpn.setText("●  VPN aktiv");
        vpn.setPadding(dp(18), dp(8), 0, 0);
        vpn.setShadowLayer(dp(5), 0, dp(1), 0x99000000);
        vpn.setVisibility(View.GONE);
        dateLine.addView(vpn);
        when.addView(dateLine);
        meter = new Meter(this);
        meter.setVisibility(View.GONE);
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(WRAP, WRAP);
        under.topMargin = dp(12);
        under.leftMargin = dp(2);
        when.addView(meter, under);
        head.addView(when, new LinearLayout.LayoutParams(0, WRAP, 1f));
        head.addView(chip("", v -> nextWallpaper()));
        head.addView(chip("Alle Apps", v -> startActivity(new Intent(this, AllApps.class))));
        head.addView(chip("Schnellmenü", v -> quickMenu()));
        head.addView(chip("Optionen", v -> startActivity(new Intent(this, Options.class))));
        head.addView(chip("Einstellungen", v -> openSettings()));
        top.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Top-shelf style line: the focused app's name large, and when it was last opened.
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(58), dp(6), dp(56), 0);
        hero.setMinimumHeight(dp(74));
        heroTitle = Ui.text(this, 34, Ui.TEXT, Ui.LIGHT);
        heroTitle.setSingleLine();
        heroTitle.setShadowLayer(dp(6), 0, dp(1), 0xB0000000);
        heroSub = Ui.text(this, 15, Ui.MUTED, Ui.MEDIUM);
        heroSub.setPadding(0, dp(6), 0, 0);
        heroSub.setShadowLayer(dp(4), 0, dp(1), 0xB0000000);
        hero.addView(heroTitle);
        hero.addView(heroSub);
        top.addView(hero, new LinearLayout.LayoutParams(MATCH, WRAP));

        used = new Row(Catalog.USED, "Startseite", column);
        apps = new Row(Catalog.APPS, "Startseite", column);
        inputs = new Row(Catalog.INPUTS, "Eingänge", column);
        caption = Ui.text(this, 14, Ui.MUTED, Ui.MEDIUM);
        caption.setShadowLayer(dp(5), 0, dp(1), 0xB0000000);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.END);
        cp.rightMargin = dp(56);
        cp.bottomMargin = dp(26);
        root.addView(caption, cp);
        ambient = new Ambient(this, cfg, root);
        return root;
    }

    /**
     * Scrolls the page so the row of the focused tile shows whole. A row that fills in after the
     * first layout (the recently opened one) is not measured yet when the focus lands on it, so the
     * scroll chosen then can leave the focused tile hidden under the header; this runs again once
     * the rows have their sizes.
     */
    private void realign() {
        Runnable fix = () -> {
            if (page == null || isDestroyed()) return;
            View f = getCurrentFocus();
            if (!(f instanceof Tile)) return;
            Rect r = new Rect();
            f.getDrawingRect(r);
            page.offsetDescendantRectToMyCoords(f, r);
            int target = rowTarget(page, r);
            if (page.getScrollY() != target) page.scrollTo(0, target);
        };
        ui.post(fix);
        ui.postDelayed(fix, 250);
    }

    /** True when the grid has another line below {@code tile}. */
    private static boolean belowInGrid(ViewGroup parent, Tile tile) {
        int cols = ((Grid) parent).columns();
        return parent.indexOfChild(tile) + cols < parent.getChildCount();
    }

    /** True when the grid has another line above {@code tile}. */
    private static boolean aboveInGrid(ViewGroup parent, Tile tile) {
        int cols = ((Grid) parent).columns();
        return parent.indexOfChild(tile) - cols >= 0;
    }

    /**
     * The child of {@code strip} horizontally closest to {@code from}, restricted to its top
     * visual row so a wrapped grid does not match a tile several rows further down.
     */
    private static View nearest(ViewGroup strip, View from) {
        int n = strip.getChildCount();
        if (n == 0) return null;
        int[] at = new int[2];
        from.getLocationOnScreen(at);
        int x = at[0] + from.getWidth() / 2;
        int[] ys = new int[n];
        int topY = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            strip.getChildAt(i).getLocationOnScreen(at);
            ys[i] = at[1];
            topY = Math.min(topY, at[1]);
        }
        View best = null;
        int bestGap = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (ys[i] != topY) continue;
            View c = strip.getChildAt(i);
            c.getLocationOnScreen(at);
            int gap = Math.abs(at[0] + c.getWidth() / 2 - x);
            if (gap < bestGap) {
                bestGap = gap;
                best = c;
            }
        }
        return best;
    }

    private boolean locked() {
        return "on".equals(cfg.get(Config.LOCK));
    }

    private TextView chip(String label, View.OnClickListener click) {
        boolean icon = label.isEmpty();
        TextView v = icon ? new RefreshButton(this) : Ui.text(this, 14, Ui.TEXT, Ui.MEDIUM);
        v.setText(icon ? " " : label);
        if (icon) v.setMinWidth(dp(52));
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(18), dp(9), dp(18), dp(9));
        v.setFocusable(true);
        v.setClickable(true);
        v.setOnClickListener(click);
        v.setOnFocusChangeListener((view, has) -> {
            view.animate().scaleX(has ? 1.06f : 1f).scaleY(has ? 1.06f : 1f).setDuration(110).start();
            if (has) {
                focusBackground(null);
                updateHero(null);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.leftMargin = dp(10);
        lp.topMargin = dp(6);
        v.setLayoutParams(lp);
        chips.add(v);
        return v;
    }

    private void apply() {
        applied = cfg.version();
        int accent = cfg.accent();
        for (TextView c : chips) {
            Ui.focusStyle(c, accent, 0x66000000, dp(18));
            c.setVisibility(locked() ? View.GONE : View.VISIBLE);
        }
        meter.setVisibility("on".equals(cfg.get(Config.MEMORY)) ? View.VISIBLE : View.GONE);
        meter.setAccent(accent);
        render(used);
        render(apps);
        render(inputs);
        background();
        startDrift();
        tick();
    }

    /** Rebuilds the app list, keeping loaded art for every package except {@code changed}. */
    private void loadApps(String changed) {
        int generation = ++appsGeneration;
        io.execute(() -> {
            List<Item> list = Catalog.apps(this);
            ui.post(() -> {
                if (generation != appsGeneration || isDestroyed()) return;
                for (Item fresh : list) {
                    for (Item old : apps.all) {
                        if (old.id.equals(fresh.id) && !old.id.equals(changed) && old.artRequested) {
                            fresh.banner = old.banner;
                            fresh.icon = old.icon;
                            fresh.artRequested = true;
                            fresh.backgroundColor = old.backgroundColor;
                        }
                    }
                }
                apps.all = list;
                render(apps);
                render(used);
            });
        });
    }

    private void loadInputs() {
        inputs.all = Catalog.inputs(this, tv);
        render(inputs);
    }

    /** The refresh button: the next picture now. */
    private void nextWallpaper() {
        cfg.nextWallpaper();
        background();
    }

    /** Shows "VPN aktiv" next to the date while any VPN is connected. */
    private void updateVpn() {
        boolean on = false;
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities c = cm.getNetworkCapabilities(n);
                if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    on = true;
                    break;
                }
            }
        }
        vpn.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    /** A very slow zoom of the wallpaper (Options › Bewegter Hintergrund); off when animations are off. */
    private void startDrift() {
        stopDrift();
        String mode = cfg.get(Config.BACKGROUND);
        boolean image = "image".equals(mode) || "adaptive-tint".equals(mode);
        if (!resumed || !image || !"on".equals(cfg.get(Config.DRIFT))
                || Settings.Global.getFloat(getContentResolver(), "animator_duration_scale", 1f) == 0f) {
            return;
        }
        wall.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        float w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        drift = ObjectAnimator.ofPropertyValuesHolder(wall,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.16f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.16f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, -w * 0.025f),
                PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -h * 0.02f));
        drift.setDuration(35_000);
        drift.setRepeatMode(ValueAnimator.REVERSE);
        drift.setRepeatCount(ValueAnimator.INFINITE);
        drift.setInterpolator(new AccelerateDecelerateInterpolator());
        drift.start();
    }

    private void stopDrift() {
        if (drift != null) {
            drift.cancel();
            drift = null;
        }
        wall.setScaleX(1f);
        wall.setScaleY(1f);
        wall.setTranslationX(0f);
        wall.setTranslationY(0f);
        wall.setLayerType(View.LAYER_TYPE_NONE, null);
    }

    /** The apps the owner put on the home screen, in order, at most twelve; home.apps in home.conf. */
    private List<Item> homeApps() {
        List<Item> out = new ArrayList<>();
        List<String> ids = cfg.list("home.apps");
        for (String id : ids) {
            for (Item it : apps.all) {
                if (it.id.equals(id)) {
                    out.add(it);
                    break;
                }
            }
        }
        if (ids.isEmpty()) {
            // Nothing chosen yet: the first twelve apps that were on the old home screen.
            for (Item it : Catalog.visible(cfg, Catalog.APPS, apps.all, null)) {
                if (out.size() < 12) out.add(it);
            }
        }
        return out.size() > 12 ? new ArrayList<>(out.subList(0, 12)) : out;
    }

    /** One of the two home rows: row 0 holds the first six apps, row 1 the next six. */
    private List<Item> homeRow(int row) {
        List<Item> all = homeApps();
        int from = Math.min(row * 6, all.size()), to = Math.min(from + 6, all.size());
        return new ArrayList<>(all.subList(from, to));
    }

    /** The large name line under the clock: the focused app, and when it was last opened. */
    private void updateHero(Item it) {
        if (heroTitle == null) return;
        if (it == null || it.info == null) {
            heroTitle.setText("");
            heroSub.setText("");
            return;
        }
        heroTitle.setText(Catalog.label(cfg, it));
        heroSub.setText("");
    }

    /** Status and the few things that help a TV with little memory. */
    private void quickMenu() {
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle("Schnellmenü")
                .setMessage(Quick.status(this))
                .setPositiveButton("Speicher freigeben", (d, w) -> {
                    long before = Quick.available(this);
                    Quick.clean(this, apps.all);
                    ui.postDelayed(() -> {
                        long gained = Quick.available(this) - before;
                        Toast.makeText(this, gained > 0
                                ? "Freigegeben: " + android.text.format.Formatter.formatFileSize(this, gained)
                                : "Nichts weiter freizugeben", Toast.LENGTH_LONG).show();
                    }, 1500);
                })
                .setNeutralButton("Ruhebildschirm", (d, w) -> {
                    if (ambient != null && !ambient.show()) {
                        Toast.makeText(this, "Keine Hintergrundbilder gefunden", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Schließen", null)
                .show();
    }

    /** The last-used times to sort {@code kind} by, or null when it keeps the user's order. */
    private Map<String, Long> recentFor(String kind) {
        return Catalog.APPS.equals(kind) && "recent".equals(cfg.get(Config.ORDER)) ? recent : null;
    }

    /** With App order › Recently used, re-sorts the apps row on the way back home. */
    private void refreshRecent() {
        if (recentFor(Catalog.APPS) == null) return;
        io.execute(() -> {
            Map<String, Long> times = Recent.times(this);
            ui.post(() -> {
                if (isDestroyed() || recentFor(Catalog.APPS) == null) return;
                List<Item> before = Catalog.visible(cfg, Catalog.APPS, apps.all, recent);
                recent = times;
                if (!before.equals(Catalog.visible(cfg, Catalog.APPS, apps.all, recent))) render(apps);
            });
        });
    }

    private void render(Row row) {
        if (moving != null && moving.kind.equals(row.kind)) stopMoving();
        View focused = getCurrentFocus();
        String keep = focused instanceof Tile && ((Tile) focused).kind.equals(row.kind)
                ? ((Tile) focused).item.id : null;
        boolean gridMode = "grid".equals(cfg.get(Config.LAYOUT));
        ViewGroup target = gridMode ? row.grid : row.strip;
        row.strip.removeAllViews();
        row.grid.removeAllViews();

        boolean enabled = !Catalog.INPUTS.equals(row.kind) || "on".equals(cfg.get(Config.INPUTS));
        List<Item> shown = Catalog.USED.equals(row.kind) ? homeRow(0)
                : Catalog.APPS.equals(row.kind) ? homeRow(1)
                : enabled ? Catalog.visible(cfg, row.kind, row.all, recentFor(row.kind))
                : new ArrayList<>();
        int[] size = cardSize();
        int w = size[0], h = !Catalog.INPUTS.equals(row.kind) ? size[1] : Math.round(size[1] * 0.56f);
        if (!Catalog.INPUTS.equals(row.kind)) {
            // Six tiles fill a home row exactly, whatever the screen.
            w = (getResources().getDisplayMetrics().widthPixels - dp(112) - 6 * dp(18)) / 6;
            h = w * 9 / 16;
        }
        String labels = cfg.get(Config.LABELS);
        int accent = cfg.accent();
        int index = 0, restore = -1;
        for (Item it : shown) {
            Tile t = new Tile(this, it, row.kind, Catalog.label(cfg, it), w, h, labels, accent);
            t.setOnClickListener(v -> open((Tile) v));
            t.setOnFocusChangeListener((v, has) -> {
                if (has) {
                    Tile tile = (Tile) v;
                    lastFocusedKind = tile.kind;
                    if (Catalog.APPS.equals(tile.kind)) {
                        lastAppId = tile.item.id;
                    } else if (Catalog.USED.equals(tile.kind)) {
                        lastUsedId = tile.item.id;
                    } else {
                        lastInputId = tile.item.id;
                    }
                    updateHero(Catalog.INPUTS.equals(tile.kind) ? null : tile.item);
                    focusBackground(tile.item);
                }
            });
            t.setOnLongClickListener(v -> {
                if (!locked() && !Catalog.USED.equals(((Tile) v).kind)) menu((Tile) v);
                return true;
            });
            if (gridMode) {
                target.addView(t, new ViewGroup.LayoutParams(WRAP, WRAP));
            } else {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
                lp.rightMargin = dp(18);
                target.addView(t, lp);
            }
            if (it.id.equals(keep)) restore = index;
            index++;
            if (!Catalog.INPUTS.equals(row.kind) && (!it.artRequested
                    || "afterglow".equals(cfg.get(Config.TILE_STYLE)) && it.icon == null)) loadArt(it);
        }
        row.setVisible(!shown.isEmpty());
        if (shown.isEmpty()) {
            // Nothing is left to come back to: forget the tile that used to be here.
            if (Catalog.APPS.equals(row.kind)) lastAppId = null;
            else if (Catalog.USED.equals(row.kind)) lastUsedId = null;
            else lastInputId = null;
        }
        if (restore >= 0) {
            target.getChildAt(restore).requestFocus();
        } else if (keep != null && target.getChildCount() > 0) {
            target.getChildAt(0).requestFocus();
        } else if (getCurrentFocus() == null || !landed) {
            focusFirst();
        }
        realign();
    }

    private void loadArt(Item it) {
        it.artRequested = true;
        boolean cornerIcon = "afterglow".equals(cfg.get(Config.TILE_STYLE));
        io.execute(() -> {
            Catalog.art(getPackageManager(), it, cornerIcon);
            ui.post(() -> {
                for (Row r : new Row[] {apps, used}) {
                    ViewGroup tiles = r.tiles();
                    for (int i = 0; i < tiles.getChildCount(); i++) tiles.getChildAt(i).invalidate();
                }
                if (focusedItem() == it) focusBackground(it);
            });
        });
    }

    private Item focusedItem() {
        View focused = getCurrentFocus();
        return focused instanceof Tile ? ((Tile) focused).item : null;
    }

    private void focusBackground(Item it) {
        String mode = cfg.get(Config.BACKGROUND);
        if (!resumed || !"adaptive".equals(mode) && !"adaptive-tint".equals(mode)) return;
        if ("adaptive-tint".equals(mode) && !tintWallpaper) return;
        if (it != null && it.info != null && it.backgroundColor == 0 && !it.colorRequested
                && (it.banner != null || it.icon != null)) {
            it.colorRequested = true;
            colorIo.execute(() -> {
                int color = FocusColor.from(it.banner != null ? it.banner : it.icon);
                ui.post(() -> {
                    it.backgroundColor = color;
                    if (focusedItem() == it) focusBackground(it);
                });
            });
        }
        int color = it == null || it.backgroundColor == 0 ? FocusColor.FALLBACK : it.backgroundColor;
        if ("adaptive-tint".equals(mode)) color = FocusColor.tint(color);
        if (color == targetColor) return;
        targetColor = color;
        stopColorAnimation();
        if (Settings.Global.getFloat(getContentResolver(), "animator_duration_scale", 1f) == 0f) {
            setAdaptiveColor(color);
            return;
        }
        colorAnimation = ValueAnimator.ofArgb(displayedColor, color);
        colorAnimation.setDuration(250);
        colorAnimation.addUpdateListener(a -> setAdaptiveColor((Integer) a.getAnimatedValue()));
        colorAnimation.start();
    }

    private void setAdaptiveColor(int color) {
        displayedColor = color;
        if ("adaptive-tint".equals(backgroundMode)) tint.setBackgroundColor(color);
        else root.setBackgroundColor(color);
    }

    private void stopColorAnimation() {
        if (colorAnimation != null) {
            colorAnimation.cancel();
            colorAnimation = null;
        }
    }

    private int[] cardSize() {
        switch (cfg.get(Config.TILES)) {
            case "small":
                return new int[] {dp(144), dp(81)};
            case "large":
                return new int[] {dp(224), dp(126)};
            default:
                return new int[] {dp(180), dp(101)};
        }
    }

    /**
     * The tile of {@code kind} that was focused last, or null when there is none left.
     */
    private View rememberedTile(String kind) {
        if (kind == null) return null;
        String id = Catalog.APPS.equals(kind) ? lastAppId
                : Catalog.USED.equals(kind) ? lastUsedId : lastInputId;
        if (id == null) return null;
        View v = findTile(kind, id);
        if (v == null) {
            // The tile is gone: the row was rebuilt without it.
            if (Catalog.APPS.equals(kind)) lastAppId = null;
            else if (Catalog.USED.equals(kind)) lastUsedId = null;
            else lastInputId = null;
        }
        return v;
    }

    /** The tile with this id in the row of {@code kind}, or null when there is none. */
    private View findTile(String kind, String id) {
        if (kind == null || id == null) return null;
        Row row = Catalog.APPS.equals(kind) ? apps : Catalog.USED.equals(kind) ? used : inputs;
        ViewGroup tiles = row.tiles();
        for (int i = 0; i < tiles.getChildCount(); i++) {
            View v = tiles.getChildAt(i);
            if (v instanceof Tile
                    && ((Tile) v).kind.equals(kind)
                    && ((Tile) v).item.id.equals(id)) {
                return v;
            }
        }
        return null;
    }

    private void focusFirst() {
        apps.scroll.scrollTo(0, 0);
        used.scroll.scrollTo(0, 0);
        inputs.scroll.scrollTo(0, 0);
        View first = used.tiles().getChildAt(0);
        if (first == null) first = apps.tiles().getChildAt(0);
        if (first == null) first = inputs.tiles().getChildAt(0);
        landed = used.tiles().getChildCount() > 0 || apps.tiles().getChildCount() > 0;
        if (first == null) first = chips.get(0);
        first.requestFocus();
        realign();
    }

    private void tick() {
        String mode = cfg.get(Config.CLOCK);
        boolean h24 = "24h".equals(mode) || "auto".equals(mode) && DateFormat.is24HourFormat(this);
        Date now = new Date();
        if (h24) {
            clock.setText(DateFormat.format("HH:mm", now));
        } else {
            SpannableString half = new SpannableString(" " + DateFormat.format("a", now));
            half.setSpan(new RelativeSizeSpan(0.36f), 0, half.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            clock.setText(DateFormat.format("h:mm", now));
            clock.append(half);
        }
        Locale locale = Locale.getDefault();
        date.setText(DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), now));
        if (meter.getVisibility() == View.VISIBLE) {
            meter.update((android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE));
        }
        updateVpn();
        // hourly and time-of-day rotations change while the screen stays open; a no-op otherwise
        background();
    }

    private void background() {
        String mode = cfg.get(Config.BACKGROUND);
        boolean image = "image".equals(mode) || "adaptive-tint".equals(mode);
        File file = image ? cfg.wallpaper() : null;
        tintWallpaper = "adaptive-tint".equals(mode) && file != null;
        if ("adaptive".equals(mode)) {
            if (!mode.equals(backgroundMode)) {
                stopColorAnimation();
                targetColor = 0;
                root.setBackgroundColor(FocusColor.FALLBACK);
                displayedColor = FocusColor.FALLBACK;
                tint.setBackgroundColor(Color.TRANSPARENT);
            }
            backgroundMode = mode;
            focusBackground(focusedItem());
        } else if ("adaptive-tint".equals(mode)) {
            root.setBackgroundColor(file == null ? cfg.background() : Color.BLACK);
            if (!mode.equals(backgroundMode) || file == null) {
                stopColorAnimation();
                targetColor = 0;
                tint.setBackgroundColor(Color.TRANSPARENT);
                displayedColor = Color.TRANSPARENT;
            }
            backgroundMode = mode;
            if (tintWallpaper) focusBackground(focusedItem());
        } else {
            stopColorAnimation();
            targetColor = 0;
            backgroundMode = mode;
            tint.setBackgroundColor(Color.TRANSPARENT);
            root.setBackgroundColor(cfg.background());
        }
        int dim = Integer.parseInt(cfg.get(Config.DIM));
        if (file == null) {
            shade.setBackgroundColor(Color.TRANSPARENT);
        } else {
            // Apple-TV-style scrim: the picture stays clear at the top, and darkens toward the
            // rows so tiles and labels keep their contrast.
            int base = dim * 255 / 100;
            shade.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] {Color.argb(base / 4, 0, 0, 0), Color.argb(base * 6 / 10, 0, 0, 0),
                            Color.argb(Math.min(255, base * 17 / 10), 0, 0, 0)}));
        }
        String key = file == null ? null : file.getPath() + ":" + file.lastModified();
        if (key == null ? wallKey == null : key.equals(wallKey)) return;
        wallKey = key;
        caption.setText(file == null ? "" : cfg.caption(file));
        if (file == null) {
            wall.setImageDrawable(null);
            return;
        }
        io.execute(() -> {
            Bitmap b = decode(file, getResources().getDisplayMetrics().widthPixels,
                    getResources().getDisplayMetrics().heightPixels);
            ui.post(() -> {
                if (!key.equals(wallKey)) return;
                wall.setImageBitmap(b);
                wall.setAlpha(0.35f);
                wall.animate().alpha(1f).setDuration(450).start();
            });
        });
    }

    static Bitmap decode(File f, int w, int h) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) {
            o.inSampleSize *= 2;
        }
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    /**
     * Fire OS answers the generic settings action with a stub that reopens Amazon's home, which
     * Guard then replaces with ours. The TV settings entry point opens the real settings screen.
     */
    private void openSettings() {
        Intent tvSettings = new Intent(Intent.ACTION_MAIN)
                .addCategory("android.intent.category.LEANBACK_SETTINGS");
        boolean found = tvSettings.resolveActivity(getPackageManager()) != null;
        launch(found ? tvSettings : new Intent(Settings.ACTION_SETTINGS), null);
    }

    private void open(Tile t) {
        if (!Catalog.INPUTS.equals(t.kind)) {
            launch(new Intent(t.item.intent), t.item.id);
            return;
        }
        Intent own = Input.intent(this, cfg, t.item, Catalog.label(cfg, t.item));
        // The built-in screen goes on top of this one in the same task, so BACK returns here and
        // the HOME takeover's singleTask relaunch clears it. NEW_TASK | RESET_TASK_IF_NEEDED on an
        // activity of the task that is already in front only brings that task forward and starts
        // nothing (ActivityStarter.complyActivityFlags), so it is started plainly.
        if (own != null) startActivity(own);
        else launch(new Intent(t.item.intent), null);
    }

    private void launch(Intent i, String pkg) {
        if (Guard.AMAZON.equals(pkg)) Guard.pause();
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            if (pkg != null) Recent.opened(this, pkg);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, "Konnte nicht geöffnet werden", Toast.LENGTH_SHORT).show();
        }
    }

    private void menu(Tile t) {
        if (Catalog.INPUTS.equals(t.kind)) {
            new AlertDialog.Builder(this, Ui.DIALOG)
                    .setTitle(Catalog.label(cfg, t.item))
                    .setItems(new String[] {"Umbenennen", "Ausblenden"}, (d, which) -> {
                        if (which == 0) {
                            rename(t);
                        } else {
                            Catalog.setShown(cfg, t.kind, t.item, false);
                            render(inputs);
                            Toast.makeText(this, "Ausgeblendet. Unter Optionen wieder einblendbar.", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .show();
            return;
        }
        String[] actions = {"Nach vorn", "Nach hinten", "Umbenennen", "Von der Startseite entfernen", "App-Info"};
        new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle(Catalog.label(cfg, t.item))
                .setItems(actions, (d, which) -> {
                    List<String> ids = cfg.list("home.apps");
                    int at = ids.indexOf(t.item.id);
                    switch (which) {
                        case 0:
                        case 1:
                            int to = at + (which == 0 ? -1 : 1);
                            if (at < 0 || to < 0 || to >= ids.size()) break;
                            ids.remove(at);
                            ids.add(to, t.item.id);
                            cfg.setList("home.apps", ids);
                            apply();
                            break;
                        case 2:
                            rename(t);
                            break;
                        case 3:
                            if (at >= 0) ids.remove(at);
                            cfg.setList("home.apps", ids);
                            apply();
                            Toast.makeText(this, "Entfernt. Unter „Alle Apps“ wieder hinzufügbar.", Toast.LENGTH_SHORT).show();
                            break;
                        default:
                            launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", t.item.id, null)), null);
                    }
                })
                .show();
    }

    private void rename(Tile t) {
        EditText field = new EditText(this);
        field.setSingleLine();
        field.setText(Catalog.label(cfg, t.item));
        field.setSelectAllOnFocus(true);
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(field);
        String key = "name." + t.item.id;
        AlertDialog d = new AlertDialog.Builder(this, Ui.DIALOG)
                .setTitle("Umbenennen")
                .setView(box)
                .setPositiveButton("Speichern", (dialog, w) -> {
                    String name = field.getText().toString().trim();
                    cfg.set(key, name.equals(t.item.label.toString()) ? null : name);
                    apply();
                })
                .setNeutralButton("Original", (dialog, w) -> {
                    cfg.set(key, null);
                    apply();
                })
                .setNegativeButton("Abbrechen", null)
                .create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
    }

    private void shift(int by) {
        ViewGroup strip = (ViewGroup) moving.getParent();
        int from = strip.indexOfChild(moving), to = from + by;
        if (to < 0 || to >= strip.getChildCount()) return;
        ViewGroup.LayoutParams lp = moving.getLayoutParams();
        strip.removeViewAt(from);
        strip.addView(moving, to, lp);
        moving.requestFocus();
    }

    private void stopMoving() {
        Tile t = moving;
        moving = null;
        t.setMoving(false);
        ViewGroup strip = (ViewGroup) t.getParent();
        if (strip == null) return;
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < strip.getChildCount(); i++) ids.add(((Tile) strip.getChildAt(i)).item.id);
        Catalog.saveOrder(cfg, t.kind, ids);
        applied = cfg.version();
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
