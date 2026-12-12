package com.yingjian.feiyi.feature.craft;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ActivityPaperCutBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;

public final class PaperCutActivity extends AppCompatActivity {
    static final String EXTRA_LESSON = "paper_lesson";
    static final String EXTRA_REFERENCE = "paper_reference";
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
            binding.paperCanvas.restore(cuts, state.getBoolean("unfolded"),
                    state.getBoolean("lesson"), state.getInt("lesson_folds"));
        } else if (getIntent().getBooleanExtra(EXTRA_LESSON, false)) {
            binding.paperCanvas.startLesson();
        }
        int referenceIndex = getIntent().getIntExtra(EXTRA_REFERENCE, -1);
        PaperCutPattern[] references = PaperCutPattern.values();
        if (referenceIndex >= 0 && referenceIndex < references.length) {
            PaperCutPattern reference = references[referenceIndex];
            binding.reference.setVisibility(View.VISIBLE);
            binding.reference.setText(getString(R.string.paper_reference_name, getString(reference.title)));
            binding.reference.setOnClickListener(view -> showReference(reference));
        }
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.paperCanvas.setListeners(this::renderControls,
                () -> binding.instructions.setText(binding.paperCanvas.isLesson()
                        ? R.string.paper_lesson_retry : R.string.paper_cut_retry));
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
        state.putBoolean("lesson", binding.paperCanvas.isLesson());
        state.putInt("lesson_folds", binding.paperCanvas.lessonFolds());
        for (int index = 0; index < cuts.size(); index++) {
            state.putFloatArray("cut_" + index, cuts.get(index));
        }
        super.onSaveInstanceState(state);
    }

    private void renderControls() {
        PaperCutView paper = binding.paperCanvas;
        binding.instructions.setText(paper.instruction());
        binding.undo.setVisibility(paper.hasCuts() ? View.VISIBLE : View.INVISIBLE);
        binding.undo.setEnabled(paper.canUndo());
        boolean foldReady = paper.canToggleFold();
        binding.fold.setVisibility(foldReady || paper.isUnfolded() || !paper.isLesson()
                ? View.VISIBLE : View.INVISIBLE);
        binding.fold.setEnabled(foldReady);
        binding.fold.setText(paper.foldLabel());
        binding.save.setVisibility(paper.isUnfolded() ? View.VISIBLE : View.INVISIBLE);
        binding.save.setEnabled(paper.canSave() && !saving);
    }

    private void showReference(PaperCutPattern pattern) {
        FrameLayout panel = new FrameLayout(this);
        PaperCutView sample = new PaperCutView(this, null);
        sample.setContentDescription(getString(pattern.title));
        sample.showSample(pattern);
        int height = (int) (240 * getResources().getDisplayMetrics().density);
        panel.addView(sample, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, height));
        new MaterialAlertDialogBuilder(this)
                .setTitle(pattern.title)
                .setView(panel)
                .setPositiveButton(R.string.paper_reference_continue, null)
                .show();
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
            new PaperCutRenderer().artwork(canvas, shape);
            return bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException | SecurityException error) {
            return false;
        } finally {
            bitmap.recycle();
        }
    }
}
