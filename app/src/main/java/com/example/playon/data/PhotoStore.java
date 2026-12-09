package com.example.playon.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Foto profil: diperkecil lalu disalin ke penyimpanan internal app, karena izin baca
 * URI dari galeri hanya sementara.
 */
public final class PhotoStore {

    public static final int MAX_PX = 512;
    private static final String DIR = "avatars";

    private PhotoStore() {
    }

    /** Baca foto dari galeri, perkecil sisi terpanjang ke maxPx, dan luruskan rotasi EXIF. */
    @Nullable
    public static Bitmap loadScaled(Context context, Uri uri, int maxPx) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap bmp;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                bmp = BitmapFactory.decodeStream(in, null, opts);
            }
            if (bmp == null) {
                return null;
            }

            int rotation = 0;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                if (in != null) {
                    int o = new ExifInterface(in).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (o == ExifInterface.ORIENTATION_ROTATE_90) rotation = 90;
                    else if (o == ExifInterface.ORIENTATION_ROTATE_180) rotation = 180;
                    else if (o == ExifInterface.ORIENTATION_ROTATE_270) rotation = 270;
                }
            } catch (IOException ignored) {
                // Tanpa EXIF: pakai apa adanya.
            }

            float scale = Math.min(1f, maxPx / (float) Math.max(bmp.getWidth(), bmp.getHeight()));
            if (scale < 1f || rotation != 0) {
                Matrix m = new Matrix();
                m.postScale(scale, scale);
                m.postRotate(rotation);
                Bitmap out = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                if (out != bmp) {
                    bmp.recycle();
                }
                bmp = out;
            }
            return bmp;
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    /** Simpan sebagai JPEG di filesDir/avatars. Mengembalikan path file, atau null kalau gagal. */
    @Nullable
    public static String save(Context context, long userId, Bitmap photo) {
        File dir = new File(context.getFilesDir(), DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        // Nama file memakai waktu supaya foto baru tidak tertukar dengan cache foto lama.
        File file = new File(dir, "user_" + userId + "_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(file)) {
            photo.compress(Bitmap.CompressFormat.JPEG, 85, out);
            return file.getAbsolutePath();
        } catch (IOException e) {
            return null;
        }
    }

    public static void delete(@Nullable String path) {
        if (path != null) {
            //noinspection ResultOfMethodCallIgnored
            new File(path).delete();
        }
    }
}
