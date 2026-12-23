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
        add(l, "Resim yükle (16x16)", () -> pick(16));
        add(l, "Resim yükle (32x32)", () -> pick(32));
        add(l, "Yüzen simgeyi göster (Erişilebilirlik’i aç)",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        setContentView(l);
    }
    void add(LinearLayout l, String text, Runnable r) {
        Button x = new Button(this);
        x.setText(text);
        x.setOnClickListener(v -> r.run());
        l.addView(x);
    }
    void pick(int size) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");
        startActivityForResult(i, size);
    }
    @Override protected void onActivityResult(int size, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            Bitmap src = BitmapFactory.decodeStream(in);
            // En-boy oranını koru, boş yerler saydam kalır
            float k = (float) size / Math.max(src.getWidth(), src.getHeight());
            float w = src.getWidth() * k, h = src.getHeight() * k;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            RectF dst = new RectF((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2);
            new Canvas(out).drawBitmap(src, null, dst, null);
            File f = new File(getFilesDir(), System.currentTimeMillis() + ".png");
            try (OutputStream os = new FileOutputStream(f)) { out.compress(Bitmap.CompressFormat.PNG, 100, os); }
            Toast.makeText(this, "Resim kaydedildi", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Resim açılamadı", Toast.LENGTH_LONG).show();
        }
    }
}
