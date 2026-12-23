package com.pixel.yapici;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.io.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 48, 48, 48);
        add(l, "Resim yükle", this::pick);
        add(l, "Yüzen simgeyi göster", () -> {
            if (PaintService.instance != null) {
                PaintService.instance.show();
                Toast.makeText(this, "Simge gösterildi", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Önce Pixel Yapıcı erişilebilirliğini aç", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });
        add(l, "Erişilebilirlik ayarlarını aç",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        setContentView(l);
    }
    void add(LinearLayout l, String text, Runnable r) {
        Button x = new Button(this);
        x.setText(text);
        x.setOnClickListener(v -> r.run());
        l.addView(x);
    }
    void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        startActivityForResult(i, 1);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            Bitmap src = BitmapFactory.decodeStream(in);
            // 32'lik örnekte her 2x2 blok tek renkse resim 16x16'dır
            int size = 16;
            if (Math.max(src.getWidth(), src.getHeight()) > 16) {
                Bitmap t = fit(src, 32);
                int different = 0;
                for (int y = 0; y < 32; y += 2)
                    for (int x = 0; x < 32; x += 2) {
                        int c = t.getPixel(x, y);
                        if (!near(c, t.getPixel(x + 1, y)) || !near(c, t.getPixel(x, y + 1))
                            || !near(c, t.getPixel(x + 1, y + 1))) different++;
                    }
                if (different > 8) size = 32;
            }
            Bitmap out = fit(src, size);
            File f = new File(getFilesDir(), System.currentTimeMillis() + ".png");
            try (OutputStream os = new FileOutputStream(f)) { out.compress(Bitmap.CompressFormat.PNG, 100, os); }
            Toast.makeText(this, size + "x" + size + " olarak kaydedildi", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Resim açılamadı", Toast.LENGTH_LONG).show();
        }
    }
    static boolean near(int a, int b) {
        return Math.abs(Color.alpha(a) - Color.alpha(b)) + Math.abs(Color.red(a) - Color.red(b))
            + Math.abs(Color.green(a) - Color.green(b)) + Math.abs(Color.blue(a) - Color.blue(b)) < 40;
    }
    static Bitmap fit(Bitmap src, int size) {
            // En-boy oranını koru, boş yerler saydam kalır
            float k = (float) size / Math.max(src.getWidth(), src.getHeight());
            float w = src.getWidth() * k, h = src.getHeight() * k;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            RectF dst = new RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2);
            new Canvas(out).drawBitmap(src, null, dst, null);
            return out;
    }
}
