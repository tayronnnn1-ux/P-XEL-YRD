package com.pixel.yapici;

import android.accessibilityservice.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import java.io.File;
import java.util.*;

public class PaintService extends AccessibilityService {
    // Oyunun paleti, ekran görüntüsündeki sırayla (renk seçici ve damlalık hariç)
    static final int[][] PALETTE = {
        {0x000000,0xFFFFFF,0xD80A1B,0xFFA348,0xFFDE00,0x1EFF00},
        {0x00E981,0x62A0EA,0xC061CB,0xFF69B4,0x63452C,0xE01B24,0xFF7800},
        {0xF6D32D,0x33D17A,0x3584E4,0x9141AC,0x986A44,0xF66151,0xFFBE6F},
        {0xF9F06B,0x8FF0A4,0x99C1F1,0xDC8ADD,0xFFC0CB,0xCDAB8F},
        {0x70FFE4,0x42DBFF,0x8B4DC9,0xB160FF,0x252C35,0x73839A,0x9AAECB}};
    static PaintService instance;
    void show() { bubble.setVisibility(View.VISIBLE); }
    final Handler handler = new Handler(Looper.getMainLooper());
    WindowManager wm;
    TextView bubble;
    View panel;
    WindowManager.LayoutParams bp;
    SharedPreferences prefs;
    boolean painting;
    int delay = 150, run;

    @Override protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        bubble = new TextView(this);
        bubble.setText("🎨");
        bubble.setTextSize(32);
        bp = params(-2, -2);
        bp.y = 200;
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy; boolean moved;
            public boolean onTouch(View v, MotionEvent e) {
                int dx = (int) (e.getRawX() - sx), dy = (int) (e.getRawY() - sy);
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    sx = e.getRawX(); sy = e.getRawY(); ox = bp.x; oy = bp.y; moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    if (Math.abs(dx) + Math.abs(dy) > 20) moved = true;
                    if (moved) { bp.x = ox + dx; bp.y = oy + dy; wm.updateViewLayout(bubble, bp); }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                    if (painting) stop("Durduruldu");
                    else if (panel != null) close();
                    else images();
                }
                return true;
            }
        });
        wm.addView(bubble, bp);
    }
    WindowManager.LayoutParams params(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }
    void close() {
        if (panel != null) wm.removeView(panel);
        panel = null;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    LinearLayout open() {
        close();
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(0xEE222222);
        s.addView(l);
        panel = s;
        WindowManager.LayoutParams p = params(700, -1);
        p.gravity = Gravity.RIGHT;
        wm.addView(s, p);
        return l;
    }
    Button button(LinearLayout l, String text, Runnable r) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> r.run());
        l.addView(b);
        return b;
    }
    void images() {
        LinearLayout l = open();
        button(l, "Çizim alanını ayarla", this::calibrate);
        button(l, "Resim yükle", () -> {
            close();
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        button(l, "Hız: " + delay + " ms", () -> { delay = delay == 80 ? 150 : delay == 150 ? 300 : delay == 300 ? 500 : 80; images(); });
        File[] files = getFilesDir().listFiles((d, n) -> n.endsWith(".png"));
        for (File f : files) {
            Bitmap bm = BitmapFactory.decodeFile(f.getPath());
            if (bm == null) continue;
            BitmapDrawable d = new BitmapDrawable(getResources(), Bitmap.createScaledBitmap(bm, 128, 128, false));
            d.setBounds(0, 0, 128, 128);
            Button b = button(l, bm.getWidth() + "x" + bm.getWidth() + " (silmek için basılı tut)", () -> colors(bm));
            b.setCompoundDrawables(d, null, null, null);
            b.setOnLongClickListener(v -> { f.delete(); images(); return true; });
        }
        if (files.length == 0) button(l, "Önce uygulamadan resim yükle", this::close);
        button(l, "Kapat", this::close);
        button(l, "Simgeyi gizle", () -> { close(); bubble.setVisibility(View.GONE); });
    }
    static int distance(int a, int b) {
        int r = Color.red(a) - Color.red(b), g = Color.green(a) - Color.green(b), u = Color.blue(a) - Color.blue(b);
        return 2 * r * r + 4 * g * g + 3 * u * u;
    }
    void colors(Bitmap bm) {
        // Resmin kendi renkleri; yalnızca gözle ayırt edilemeyenler birleşir
        Map<Integer, List<Point>> groups = new LinkedHashMap<>();
        int n = bm.getWidth();
        Bitmap view = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                int c = bm.getPixel(x, y);
                if (Color.alpha(c) < 128) continue;
                int key = c & 0xFFFFFF;
                for (int old : groups.keySet())
                    if (distance(old, key) < 150) { key = old; break; }
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(new Point(x, y));
                view.setPixel(x, y, 0xFF000000 | key);
            }
        LinearLayout l = open();
        button(l, "Geri", this::images);
        ImageView preview = new ImageView(this);
        preview.setImageBitmap(Bitmap.createScaledBitmap(view, 480, 480, false));
        l.addView(preview);
        button(l, "Köşe testi (4 köşeye dokunur)", () -> paint(Arrays.asList(
            new Point(0, 0), new Point(n - 1, 0), new Point(0, n - 1), new Point(n - 1, n - 1)), n));
        groups.forEach((rgb, pixels) -> {
            String hex = String.format("#%06X", rgb);
            String place = "";
            for (int i = 0; i < PALETTE.length; i++)
                for (int j = 0; j < PALETTE[i].length; j++)
                    if (distance(rgb, PALETTE[i][j]) < 600)
                        place = "\n" + (i + 1) + ". sıra " + (j + (i == 0 ? 2 : 1)) + ". kutu";
            LinearLayout row = new LinearLayout(this);
            l.addView(row);
            Button b = button(row, hex + " : " + pixels.size() + " piksel" + place, () -> paint(pixels, n));
            b.setBackgroundColor(0xFF000000 | rgb);
            b.setTextColor(distance(rgb, 0) > 400000 ? Color.BLACK : Color.WHITE);
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1));
            button(row, "Kopyala", () -> {
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("renk", hex));
                toast(hex + " kopyalandı");
            });
        });
    }
    void calibrate() {
        close();
        float[] c = new float[4];
        int[] count = {0};
        Paint pen = new Paint();
        pen.setColor(Color.RED);
        pen.setStrokeWidth(3);
        View v = new View(this) {
            @Override protected void onDraw(Canvas canvas) {
                int[] o = new int[2];
                getLocationOnScreen(o);
                canvas.translate(-o[0], -o[1]);
                for (int i = 0; i < count[0]; i++) canvas.drawCircle(c[2 * i], c[2 * i + 1], 10, pen);
                if (count[0] < 2) return;
                for (int i = 0; i <= 16; i++) {
                    float x = c[0] + (c[2] - c[0]) * i / 16, y = c[1] + (c[3] - c[1]) * i / 16;
                    canvas.drawLine(x, c[1], x, c[3], pen);
                    canvas.drawLine(c[0], y, c[2], y, pen);
                }
            }
        };
        v.setBackgroundColor(0x22FF0000);
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                if (count[0] == 2) count[0] = 0;
                count[0]++;
            }
            int i = 2 * (count[0] - 1);
            if (i >= 0) { c[i] = e.getRawX(); c[i + 1] = e.getRawY(); }
            v.invalidate();
            return true;
        });
        FrameLayout frame = new FrameLayout(this);
        frame.addView(v);
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        button(menu, "Kaydet", () -> {
            if (count[0] < 2) { toast("İki köşeye de dokun"); return; }
            prefs.edit().putFloat("x0", c[0]).putFloat("y0", c[1])
                .putFloat("x1", c[2]).putFloat("y1", c[3]).apply();
            close(); toast("Alan kaydedildi");
        });
        button(menu, "İptal", this::close);
        frame.addView(menu, new FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        panel = frame;
        wm.addView(frame, params(-1, -1));
        toast("Sol üst, sonra sağ alt köşeye dokun");
    }
    void paint(List<Point> pixels, int size) {
        if (!prefs.contains("x1")) { toast("Önce çizim alanını ayarla"); return; }
        close();
        // Kaçan dokunmalar için iki tur
        List<Point> all = new ArrayList<>(pixels);
        all.addAll(pixels);
        painting = true;
        run++;
        bubble.setText("⏹");
        bp.x = 0; bp.y = 0; wm.updateViewLayout(bubble, bp);
        int id = run;
        handler.postDelayed(() -> tap(all, size, 0, id), 800);
    }
    void stop(String message) {
        painting = false;
        bubble.setText("🎨");
        toast(message);
    }
    void tap(List<Point> pixels, int size, int i, int id) {
        if (!painting || id != run) return;
        if (i == pixels.size()) { stop("Tamamlandı"); return; }
        float x0 = prefs.getFloat("x0", 0), y0 = prefs.getFloat("y0", 0);
        float cw = (prefs.getFloat("x1", 0) - x0) / size, ch = (prefs.getFloat("y1", 0) - y0) / size;
        Path p = new Path();
        p.moveTo(x0 + (pixels.get(i).x + 0.5f) * cw, y0 + (pixels.get(i).y + 0.5f) * ch);
        GestureDescription g = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build();
        boolean sent = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) {
                handler.postDelayed(() -> tap(pixels, size, i + 1, id), delay);
            }
            @Override public void onCancelled(GestureDescription d) {
                if (id == run) stop("Kesildi, aynı renge tekrar bas");
            }
        }, null);
        if (!sent) stop("Dokunma gönderilemedi");
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        instance = null;
        painting = false;
        close();
        if (bubble != null) wm.removeView(bubble);
        super.onDestroy();
    }
}
