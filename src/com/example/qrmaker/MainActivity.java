package com.example.qrmaker;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * QR code generator with color themes, optional center logo, save and share.
 * UI is built in code, so no layout XML is needed.
 * Requires: implementation 'com.google.zxing:core:3.5.3'
 * minSdk 29 (MediaStore saving needs no storage permission).
 */
public class MainActivity extends Activity {

    private static final int PICK_LOGO = 1001;
    private static final int SIZE = 800;

    // Dark foreground on light background keeps every theme scannable.
    private static final String[] THEME_NAMES = {
            "Black on White", "Navy on White", "Green on White",
            "Dark Red on White", "Black on Light Yellow"};
    private static final int[][] THEMES = {
            {Color.BLACK, Color.WHITE},
            {0xFF0D2B6B, Color.WHITE},
            {0xFF1B5E20, Color.WHITE},
            {0xFF8B0000, Color.WHITE},
            {Color.BLACK, 0xFFFFF8C4}};

    private EditText input;
    private Spinner themeSpinner;
    private ImageView preview;
    private Button removeLogoBtn;
    private Bitmap qrBitmap;
    private Bitmap logoBitmap;
    private Uri savedUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);
        root.setFitsSystemWindows(true);

        input = new EditText(this);
        input.setHint("Text or URL");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        root.addView(input, matchWrap());

        themeSpinner = new Spinner(this);
        themeSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, THEME_NAMES));
        themeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (qrBitmap != null) generate(); // live re-render when a code exists
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(themeSpinner, matchWrap());

        LinearLayout logoRow = row();
        Button addLogo = new Button(this);
        addLogo.setText("Add logo");
        addLogo.setOnClickListener(v -> pickLogo());
        logoRow.addView(addLogo, weight());
        removeLogoBtn = new Button(this);
        removeLogoBtn.setText("Remove logo");
        removeLogoBtn.setEnabled(false);
        removeLogoBtn.setOnClickListener(v -> {
            logoBitmap = null;
            removeLogoBtn.setEnabled(false);
            if (qrBitmap != null) generate();
        });
        logoRow.addView(removeLogoBtn, weight());
        root.addView(logoRow, matchWrap());

        Button generate = new Button(this);
        generate.setText("Generate QR");
        generate.setOnClickListener(v -> generate());
        root.addView(generate, matchWrap());

        preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        imgLp.gravity = Gravity.CENTER;
        root.addView(preview, imgLp);

        LinearLayout actionRow = row();
        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> {
            if (ensureSaved()) toast("Saved to Pictures/QRMaker");
        });
        actionRow.addView(save, weight());
        Button share = new Button(this);
        share.setText("Share");
        share.setOnClickListener(v -> share());
        actionRow.addView(share, weight());
        root.addView(actionRow, matchWrap());

        setContentView(root);
    }

    // ---------- Generate ----------

    private void generate() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            toast("Enter some text first");
            return;
        }
        try {
            int[] theme = THEMES[themeSpinner.getSelectedItemPosition()];
            qrBitmap = encode(text, theme[0], theme[1]);
            savedUri = null; // new image, not saved yet
            preview.setImageBitmap(qrBitmap);
            hideKeyboard(input);
        } catch (WriterException e) {
            toast("Could not create QR: " + e.getMessage());
        }
    }

    private Bitmap encode(String text, int fg, int bg) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        // Level H survives ~30% damage, which is what makes a center logo safe.
        hints.put(EncodeHintType.ERROR_CORRECTION,
                logoBitmap != null ? ErrorCorrectionLevel.H : ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 2);

        BitMatrix matrix = new QRCodeWriter()
                .encode(text, BarcodeFormat.QR_CODE, SIZE, SIZE, hints);

        int w = matrix.getWidth();
        int h = matrix.getHeight();
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                pixels[y * w + x] = matrix.get(x, y) ? fg : bg;
            }
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.setPixels(pixels, 0, w, 0, 0, w, h);

        if (logoBitmap != null) drawLogo(bmp, bg);
        return bmp;
    }

    private void drawLogo(Bitmap qr, int bgColor) {
        Canvas canvas = new Canvas(qr);
        int logoSize = qr.getWidth() / 5;      // 20% of width = ~4% of area
        int pad = logoSize / 8;
        int left = (qr.getWidth() - logoSize) / 2;
        int top = (qr.getHeight() - logoSize) / 2;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(bgColor);
        canvas.drawRoundRect(new RectF(left - pad, top - pad,
                left + logoSize + pad, top + logoSize + pad), pad, pad, paint);

        Bitmap scaled = Bitmap.createScaledBitmap(logoBitmap, logoSize, logoSize, true);
        canvas.drawBitmap(scaled, left, top, null);
    }

    // ---------- Logo picking ----------

    private void pickLogo() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(i, PICK_LOGO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_LOGO || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            logoBitmap = decodeSampled(data.getData(), 256);
            if (logoBitmap == null) throw new Exception("Unreadable image");
            removeLogoBtn.setEnabled(true);
            if (qrBitmap != null) generate();
            else toast("Logo added. Tap Generate QR.");
        } catch (Exception e) {
            toast("Logo failed: " + e.getMessage());
        }
    }

    private Bitmap decodeSampled(Uri uri, int target) throws Exception {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, opts);
        }
        int sample = 1;
        while (opts.outWidth / (sample * 2) >= target && opts.outHeight / (sample * 2) >= target) {
            sample *= 2;
        }
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }

    // ---------- Save / Share ----------

    /** Saves the current QR once; later calls reuse the same Uri. */
    private boolean ensureSaved() {
        if (qrBitmap == null) {
            toast("Generate a QR code first");
            return false;
        }
        if (savedUri != null) return true;

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "qr_" + System.currentTimeMillis() + ".png");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/QRMaker");

        try {
            Uri uri = getContentResolver()
                    .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("Insert failed");
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            savedUri = uri;
            return true;
        } catch (Exception e) {
            toast("Save failed: " + e.getMessage());
            return false;
        }
    }

    private void share() {
        if (!ensureSaved()) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("image/png");
        send.putExtra(Intent.EXTRA_STREAM, savedUri);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Share QR code"));
    }

    // ---------- Helpers ----------

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    private void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
