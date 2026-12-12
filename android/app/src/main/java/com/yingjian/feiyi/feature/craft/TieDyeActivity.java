package com.yingjian.feiyi.feature.craft;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ActivityTieDyeBinding;
import com.yingjian.feiyi.databinding.DialogCraftPhotoBinding;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TieDyeActivity extends AppCompatActivity {
    private static final int MAX_KNOTS = 5;
    private static final float MIN_SPACING = .125f;

    private enum Stage { BIND, DIP, UNTIE, OPEN }

    private final ArrayList<DyeCloth.Knot> knots = new ArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> saveDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), this::save);

    private ActivityTieDyeBinding binding;
    private Stage stage = Stage.BIND;
    private Bitmap dyed;
    private int tied;
    private float immersion;
    private int releasingKnot = -1;
    private float release = 1f;
    private boolean busy;
    private boolean wide;
    private boolean alive = true;
    private ValueAnimator animation;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityTieDyeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (state != null) restore(state);
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.toolbar.getMenu().add(R.string.dye_process_title)
                .setOnMenuItemClickListener(item -> {
                    showProcessPhoto();
                    return true;
                })
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
        binding.ties.check(wide ? R.id.dye_tie_wide : R.id.dye_tie_small);
        binding.ties.setOnCheckedChangeListener((group, checkedId) -> wide = checkedId == R.id.dye_tie_wide);
        binding.fabric.setListener(this::touchCloth);
        binding.secondary.setOnClickListener(view -> {
            if (stage == Stage.OPEN) {
                knots.clear();
                dyed = null;
                tied = 0;
                immersion = 0f;
                stage = Stage.BIND;
            } else if (stage == Stage.BIND && !knots.isEmpty()) {
                knots.remove(knots.size() - 1);
                tied = (1 << knots.size()) - 1;
            }
            refresh();
        });
        binding.advance.setOnClickListener(view -> {
            if (busy) return;
            switch (stage) {
                case BIND -> startDye();
                case UNTIE -> untie(Integer.numberOfTrailingZeros(tied));
                case OPEN -> saveDocument.launch("遗境智游-扎染.png");
                default -> { }
            }
        });
        if (stage != Stage.BIND) prepareCloth(stage == Stage.DIP);
        refresh();
    }

    private void showProcessPhoto() {
        DialogCraftPhotoBinding reference = DialogCraftPhotoBinding.inflate(getLayoutInflater());
        reference.referencePhoto.setImageResource(R.drawable.craft_dye_process);
        reference.referencePhoto.setContentDescription(getString(R.string.dye_process_caption));
        reference.credits.setText(HtmlCompat.fromHtml(getString(R.string.dye_process_credits),
                HtmlCompat.FROM_HTML_MODE_COMPACT));
        reference.credits.setMovementMethod(LinkMovementMethod.getInstance());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.dye_process_caption)
                .setView(reference.getRoot())
                .setPositiveButton(R.string.dye_process_return, null)
                .show();
    }

    private void touchCloth(int knotIndex, float x, float y) {
        if (busy) return;
        if (stage == Stage.UNTIE) {
            if (knotIndex >= 0) untie(knotIndex);
            return;
        }
        if (stage != Stage.BIND) return;
        if (x < 0f || x > 1f || y < 0f || y > 1f) return;
        if (knotIndex < 0 && knots.size() >= MAX_KNOTS) {
            binding.instructions.setText(R.string.dye_limit);
            return;
        }
        float newX = Math.max(DyeCloth.KNOT_MARGIN, Math.min(1f - DyeCloth.KNOT_MARGIN, x));
        float newY = Math.max(DyeCloth.KNOT_MARGIN, Math.min(1f - DyeCloth.KNOT_MARGIN, y));
        for (int i = 0; i < knots.size(); i++) {
            if (i == knotIndex) continue;
            DyeCloth.Knot other = knots.get(i);
            if (Math.hypot(newX - other.x(), newY - other.y()) < MIN_SPACING) {
                binding.instructions.setText(R.string.dye_spacing);
                return;
            }
        }
        if (knotIndex >= 0) {
            DyeCloth.Knot existing = knots.get(knotIndex);
            knots.set(knotIndex, new DyeCloth.Knot(newX, newY, existing.wide()));
        } else {
            knots.add(new DyeCloth.Knot(newX, newY, wide));
            tied |= 1 << (knots.size() - 1);
        }
        refresh();
    }

    private void startDye() {
        if (knots.isEmpty()) return;
        stage = Stage.DIP;
        prepareCloth(true);
    }

    private void prepareCloth(boolean animateDip) {
        busy = true;
        refresh();
        List<DyeCloth.Knot> pattern = new ArrayList<>(knots);
        DyeCloth material = binding.fabric.clothMaterial();
        worker.execute(() -> {
            Bitmap rendered = material.render(pattern);
            runOnUiThread(() -> {
                if (!alive) return;
                dyed = rendered;
                if (animateDip) {
                    animate(1850, value -> immersion = value, () -> {
                        stage = Stage.UNTIE;
                        busy = false;
                    });
                } else {
                    busy = false;
                    refresh();
                }
            });
        });
    }

    private void untie(int index) {
        if (busy || index < 0 || index >= knots.size() || (tied & (1 << index)) == 0) return;
        releasingKnot = index;
        release = 0f;
        tied &= ~(1 << index);
        if (tied == 0) stage = Stage.OPEN;
        busy = true;
        refresh();
        animate(tied == 0 ? 960 : 680, value -> release = value, () -> {
            releasingKnot = -1;
            busy = false;
        });
    }

    private void animate(long duration, FractionUpdate update, Runnable done) {
        animation = ValueAnimator.ofFloat(0f, 1f);
        animation.setDuration(duration);
        animation.addUpdateListener(animator -> {
            update.set((float) animator.getAnimatedValue());
            redraw();
        });
        animation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animator) {
                if (!alive) return;
                animation = null;
                done.run();
                refresh();
            }
        });
        animation.start();
    }

    private interface FractionUpdate {
        void set(float fraction);
    }

    private void refresh() {
        binding.ties.setVisibility(stage == Stage.BIND ? View.VISIBLE : View.INVISIBLE);
        binding.secondary.setVisibility(stage == Stage.BIND || stage == Stage.OPEN ? View.VISIBLE : View.INVISIBLE);
        binding.secondary.setText(stage == Stage.OPEN ? R.string.dye_restart : R.string.dye_undo);
        binding.secondary.setEnabled(!busy && !knots.isEmpty());
        switch (stage) {
            case BIND -> {
                binding.phase.setText(R.string.dye_phase_bind);
                binding.instructions.setText(getString(R.string.dye_bind_hint, knots.size(), MAX_KNOTS));
                binding.advance.setText(R.string.dye_dip);
            }
            case DIP -> {
                binding.phase.setText(R.string.dye_phase_dip);
                binding.instructions.setText(R.string.dye_dip_hint);
                binding.advance.setText(R.string.dye_dipping);
            }
            case UNTIE -> {
                binding.phase.setText(R.string.dye_phase_untie);
                binding.instructions.setText(getString(R.string.dye_untie_hint, Integer.bitCount(tied)));
                binding.advance.setText(R.string.dye_untie_next);
            }
            case OPEN -> {
                binding.phase.setText(R.string.dye_phase_open);
                binding.instructions.setText(R.string.dye_open_hint);
                binding.advance.setText(R.string.dye_save);
            }
        }
        boolean canAdvance = !busy && !knots.isEmpty();
        binding.advance.setEnabled(canAdvance);
        binding.advance.setAlpha(canAdvance ? 1f : .43f);
        redraw();
    }

    private void redraw() {
        binding.fabric.setCloth(knots, tied, dyed, immersion, releasingKnot, release, stage == Stage.DIP,
                stage == Stage.UNTIE || stage == Stage.OPEN,
                !busy && (stage == Stage.BIND || stage == Stage.UNTIE));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("dyeStage", stage.name());
        state.putInt("dyeTied", tied);
        state.putBoolean("dyeWide", wide);
        float[] points = new float[knots.size() * 3];
        for (int i = 0; i < knots.size(); i++) {
            DyeCloth.Knot knot = knots.get(i);
            points[i * 3] = knot.x();
            points[i * 3 + 1] = knot.y();
            points[i * 3 + 2] = knot.wide() ? 1f : 0f;
        }
        state.putFloatArray("dyeKnots", points);
    }

    private void restore(Bundle state) {
        stage = Stage.valueOf(state.getString("dyeStage", Stage.BIND.name()));
        tied = state.getInt("dyeTied");
        wide = state.getBoolean("dyeWide");
        float[] points = state.getFloatArray("dyeKnots");
        if (points == null) return;
        for (int i = 0; i < points.length; i += 3) {
            knots.add(new DyeCloth.Knot(points[i], points[i + 1], points[i + 2] == 1f));
        }
    }

    private void save(Uri uri) {
        Bitmap image = dyed;
        if (uri == null || image == null || busy || stage != Stage.OPEN) return;
        busy = true;
        refresh();
        worker.execute(() -> {
            boolean saved;
            try (OutputStream output = getContentResolver().openOutputStream(uri, "w")) {
                saved = output != null && image.compress(Bitmap.CompressFormat.PNG, 100, output);
            } catch (IOException | SecurityException error) {
                saved = false;
            }
            int message = saved ? R.string.dye_saved : R.string.dye_save_failed;
            runOnUiThread(() -> {
                if (!alive) return;
                busy = false;
                refresh();
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            });
        });
    }

    @Override
    protected void onDestroy() {
        alive = false;
        if (animation != null) animation.cancel();
        worker.shutdown();
        super.onDestroy();
    }
}
