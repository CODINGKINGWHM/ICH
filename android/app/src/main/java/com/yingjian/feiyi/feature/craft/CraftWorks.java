package com.yingjian.feiyi.feature.craft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.AtomicFile;
import android.widget.ImageView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yingjian.feiyi.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.UUID;

final class CraftWorks {
    enum Kind {
        PAPER("paper_cut", R.string.paper_cutting),
        DYE("tie_dye", R.string.craft_dye_title),
        TYPE("wood_type", R.string.craft_type_title);

        final String key;
        final int title;

        Kind(String key, int title) {
            this.key = key;
            this.title = title;
        }
    }

    private CraftWorks() {}

    static void chooseDestination(Context context, Runnable store, Runnable export) {
        CharSequence[] choices = {context.getText(R.string.craft_store_work), context.getText(R.string.craft_export_png)};
        new MaterialAlertDialogBuilder(context).setTitle(R.string.craft_save_work)
                .setItems(choices, (dialog, index) -> {
                    if (index == 0) store.run();
                    else export.run();
                }).show();
    }

    static boolean write(Context context, Kind kind, Uri export, Bitmap image) {
        try {
            if (export == null) {
                storePng(directory(context), kind.key, image);
                return true;
            }
            try (OutputStream output = context.getContentResolver().openOutputStream(export, "w")) {
                return output != null && image.compress(Bitmap.CompressFormat.PNG, 100, output);
            }
        } catch (IOException | SecurityException error) {
            return false;
        }
    }

    static File storePng(File directory, String category, Bitmap image) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Cannot create craft storage");
        }
        File file = new File(directory, category + "-" + UUID.randomUUID() + ".png");
        AtomicFile destination = new AtomicFile(file);
        FileOutputStream output = destination.startWrite();
        try {
            if (!image.compress(Bitmap.CompressFormat.PNG, 100, output)) throw new IOException("PNG encoding failed");
            destination.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            destination.failWrite(output);
            throw error;
        }
        return file;
    }

    static File[] images(File directory) {
        File[] files = directory.listFiles(file -> file.isFile() && file.getName().endsWith(".png"));
        if (files == null) return new File[0];
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files;
    }

    private static File directory(Context context) {
        return new File(context.getFilesDir(), "craft-works");
    }

    static void showLibrary(Context context) {
        File[] works = images(directory(context));
        MaterialAlertDialogBuilder chooser = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.craft_my_works).setNegativeButton(android.R.string.cancel, null);
        if (works.length == 0) {
            chooser.setMessage(R.string.craft_no_works).show();
            return;
        }
        String[] names = new String[works.length];
        for (int i = 0; i < works.length; i++) {
            String filename = works[i].getName();
            Kind kind = filename.startsWith(Kind.PAPER.key + "-") ? Kind.PAPER
                    : filename.startsWith(Kind.DYE.key + "-") ? Kind.DYE : Kind.TYPE;
            names[i] = context.getString(kind.title) + "  ·  "
                    + DateFormat.getDateTimeInstance().format(new Date(works[i].lastModified()));
        }
        chooser.setItems(names, (dialog, index) -> {
            Bitmap image = BitmapFactory.decodeFile(works[index].getPath());
            MaterialAlertDialogBuilder preview = new MaterialAlertDialogBuilder(context)
                    .setTitle(names[index]).setPositiveButton(android.R.string.ok, null);
            if (image == null) {
                preview.setMessage(R.string.craft_work_read_failed).show();
                return;
            }
            ImageView view = new ImageView(context);
            view.setImageBitmap(image);
            view.setAdjustViewBounds(true);
            view.setMaxHeight(Math.round(420 * context.getResources().getDisplayMetrics().density));
            preview.setView(view).show();
        }).show();
    }
}
