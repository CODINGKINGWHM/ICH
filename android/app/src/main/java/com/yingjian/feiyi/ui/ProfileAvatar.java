package com.yingjian.feiyi.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class ProfileAvatar {
    private static final int SIZE = 512;

    private ProfileAvatar() {}

    static Bitmap decode(Context context, Uri uri) {
        var resolver = context.getContentResolver();
        var options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        } catch (IOException | SecurityException error) {
            return null;
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > SIZE * 2) {
            options.inSampleSize *= 2;
        }
        try (InputStream stream = resolver.openInputStream(uri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            return bitmap == null ? null : orient(context, uri, bitmap);
        } catch (IOException | SecurityException error) {
            return null;
        }
    }

    private static Bitmap orient(Context context, Uri uri, Bitmap bitmap) {
        try (InputStream stream = context.getContentResolver().openInputStream(uri)) {
            if (stream == null) return bitmap;
            int tag = new ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
            Matrix matrix = new Matrix();
            switch (tag) {
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1, 1);
                case ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180);
                case ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1, -1);
                case ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90); matrix.postScale(-1, 1); }
                case ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90);
                case ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90); matrix.postScale(-1, 1); }
                case ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90);
                default -> { return bitmap; }
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (IOException | SecurityException unsupported) {
            return bitmap;
        }
    }

    static synchronized boolean store(Context context, Bitmap bitmap) {
        int side = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap square = Bitmap.createBitmap(bitmap, (bitmap.getWidth() - side) / 2,
                (bitmap.getHeight() - side) / 2, side, side);
        if (side > SIZE) square = Bitmap.createScaledBitmap(square, SIZE, SIZE, true);
        AtomicFile destination = new AtomicFile(context.getFileStreamPath("profile-avatar.jpg"));
        FileOutputStream output = null;
        try {
            output = destination.startWrite();
            if (!square.compress(Bitmap.CompressFormat.JPEG, 90, output)) throw new IOException("Avatar encoding failed");
            destination.finishWrite(output);
            return true;
        } catch (IOException error) {
            if (output != null) destination.failWrite(output);
            return false;
        }
    }

    static Bitmap load(Context context) {
        return BitmapFactory.decodeFile(context.getFileStreamPath("profile-avatar.jpg").getPath());
    }
}
