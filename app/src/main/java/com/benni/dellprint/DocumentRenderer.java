package com.benni.dellprint;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.IOException;
import java.io.InputStream;

public final class DocumentRenderer {
    public static final int A4_WIDTH = 2480;
    public static final int A4_HEIGHT = 3508;

    private DocumentRenderer() {
    }

    public interface PageCallback {
        void onPage(Bitmap bitmap, int pageIndex) throws Exception;
    }

    public static void render(Context context, Uri uri, PageCallback callback) throws Exception {
        if (isPdf(context, uri)) {
            renderPdf(context, uri, callback);
        } else {
            renderImage(context, uri, callback);
        }
    }

    private static boolean isPdf(Context context, Uri uri) throws IOException {
        String type = context.getContentResolver().getType(uri);
        if (type != null && type.equalsIgnoreCase("application/pdf")) {
            return true;
        }
        if (type != null && type.startsWith("image/")) {
            return false;
        }
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) {
                return false;
            }
            byte[] magic = new byte[5];
            int offset = 0;
            while (offset < magic.length) {
                int count = stream.read(magic, offset, magic.length - offset);
                if (count < 0) {
                    break;
                }
                offset += count;
            }
            return offset == magic.length && magic[0] == '%' && magic[1] == 'P'
                    && magic[2] == 'D' && magic[3] == 'F' && magic[4] == '-';
        }
    }

    private static void renderPdf(Context context, Uri uri, PageCallback callback) throws Exception {
        ParcelFileDescriptor descriptor = context.getContentResolver().openFileDescriptor(uri, "r");
        if (descriptor == null) {
            throw new IOException("PDF konnte nicht geöffnet werden");
        }
        try (ParcelFileDescriptor closeable = descriptor;
             PdfRenderer renderer = new PdfRenderer(descriptor)) {
            for (int index = 0; index < renderer.getPageCount(); index++) {
                PdfRenderer.Page page = renderer.openPage(index);
                Bitmap pageBitmap = null;
                Bitmap outputBitmap = null;
                try {
                    int[] pageSize = getPageSize(page.getWidth(), page.getHeight());
                    int pageWidth = pageSize[0];
                    int pageHeight = pageSize[1];
                    int[] size = fitSize(page.getWidth(), page.getHeight(), pageWidth, pageHeight);
                    pageBitmap = Bitmap.createBitmap(size[0], size[1], Bitmap.Config.ARGB_8888);
                    pageBitmap.eraseColor(Color.WHITE);
                    page.render(pageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
                    outputBitmap = newPageBitmap(pageWidth, pageHeight);
                    Canvas canvas = new Canvas(outputBitmap);
                    canvas.drawBitmap(pageBitmap, (pageWidth - size[0]) / 2.0f,
                            (pageHeight - size[1]) / 2.0f, null);
                    callback.onPage(outputBitmap, index);
                } finally {
                    if (pageBitmap != null) {
                        pageBitmap.recycle();
                    }
                    if (outputBitmap != null) {
                        outputBitmap.recycle();
                    }
                    page.close();
                }
            }
        }
    }

    private static void renderImage(Context context, Uri uri, PageCallback callback) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Bild konnte nicht geöffnet werden");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException(context.getString(R.string.unsupported_file));
        }
        int[] pageSize = getPageSize(bounds.outWidth, bounds.outHeight);
        int pageWidth = pageSize[0];
        int pageHeight = pageSize[1];
        int[] size = fitSize(bounds.outWidth, bounds.outHeight, pageWidth, pageHeight);
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= size[0]
                && bounds.outHeight / (sample * 2) >= size[1]) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Bild konnte nicht geöffnet werden");
            }
            decoded = BitmapFactory.decodeStream(input, null, options);
        }
        if (decoded == null) {
            throw new IOException("Bild konnte nicht dekodiert werden");
        }
        Bitmap outputBitmap = null;
        try {
            outputBitmap = newPageBitmap(pageWidth, pageHeight);
            Canvas canvas = new Canvas(outputBitmap);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            int left = (pageWidth - size[0]) / 2;
            int top = (pageHeight - size[1]) / 2;
            canvas.drawBitmap(decoded, null, new android.graphics.Rect(left, top,
                    left + size[0], top + size[1]), paint);
            callback.onPage(outputBitmap, 0);
        } finally {
            decoded.recycle();
            if (outputBitmap != null) {
                outputBitmap.recycle();
            }
        }
    }

    private static int[] getPageSize(int sourceWidth, int sourceHeight) {
        boolean landscape = sourceWidth > sourceHeight;
        return new int[]{landscape ? A4_HEIGHT : A4_WIDTH, landscape ? A4_WIDTH : A4_HEIGHT};
    }

    private static Bitmap newPageBitmap(int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        return bitmap;
    }

    private static int[] fitSize(int width, int height, int pageWidth, int pageHeight) {
        float scale = Math.min(pageWidth / (float) width, pageHeight / (float) height);
        return new int[]{Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale))};
    }
}
