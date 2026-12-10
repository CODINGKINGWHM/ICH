package com.yingjian.feiyi.feature.craft;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ActivityPaperCutBinding;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

public final class PaperCutActivity extends AppCompatActivity {
    private static final int EXPORT_SIZE = 1024;
    private final ActivityResultLauncher<String> saveDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), this::export);
    private ActivityPaperCutBinding binding;
    private boolean saving;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityPaperCutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (state != null) {
            ArrayList<float[]> cuts = new ArrayList<>();
            int count = state.getInt("cut_count");
            for (int index = 0; index < count; index++) {
                float[] cut = state.getFloatArray("cut_" + index);
                if (cut != null) cuts.add(cut);
            }
            binding.paperCanvas.restore(cuts, state.getBoolean("unfolded"));
        }
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.paperCanvas.setListeners(this::renderControls,
                () -> binding.instructions.setText(R.string.paper_cut_retry));
        binding.undo.setOnClickListener(view -> binding.paperCanvas.undo());
        binding.fold.setOnClickListener(view -> binding.paperCanvas.toggleFold());
        binding.save.setOnClickListener(view -> saveDocument.launch("遗境智游-剪纸.png"));
        renderControls();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        ArrayList<float[]> cuts = binding.paperCanvas.snapshot();
        state.putInt("cut_count", cuts.size());
        state.putBoolean("unfolded", binding.paperCanvas.isUnfolded());
        for (int index = 0; index < cuts.size(); index++) {
            state.putFloatArray("cut_" + index, cuts.get(index));
        }
        super.onSaveInstanceState(state);
    }

    private void renderControls() {
        PaperCutView paper = binding.paperCanvas;
        boolean unfolded = paper.isUnfolded();
        binding.instructions.setText(unfolded ? R.string.paper_open_hint : R.string.paper_folded_hint);
        binding.undo.setEnabled(paper.hasCuts());
        binding.fold.setEnabled(paper.hasCuts() || unfolded);
        binding.fold.setText(unfolded ? R.string.paper_refold : R.string.paper_unfold);
        binding.save.setEnabled(paper.canSave() && !saving);
    }

    private void export(Uri uri) {
        if (uri == null || saving || !binding.paperCanvas.canSave()) return;
        Path shape = binding.paperCanvas.exportPath();
        saving = true;
        renderControls();
        new Thread(() -> {
            int message = writePng(uri, shape) ? R.string.paper_export_success : R.string.paper_export_error;
            runOnUiThread(() -> {
                saving = false;
                if (isFinishing() || isDestroyed()) return;
                renderControls();
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            });
        }, "paper-export").start();
    }

    private boolean writePng(Uri uri, Path shape) {
        Bitmap bitmap = Bitmap.createBitmap(EXPORT_SIZE, EXPORT_SIZE, Bitmap.Config.ARGB_8888);
        try (OutputStream out = getContentResolver().openOutputStream(uri, "w")) {
            if (out == null) return false;
            Canvas canvas = new Canvas(bitmap);
            canvas.translate(EXPORT_SIZE / 2f, EXPORT_SIZE / 2f);
            canvas.scale(476f, 476f);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(PaperCutView.PAPER_COLOR);
            canvas.drawPath(shape, paint);
            return bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException | SecurityException error) {
            return false;
        } finally {
            bitmap.recycle();
        }
    }
}
