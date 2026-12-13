package com.yingjian.feiyi.feature.craft;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.view.View;
import android.widget.GridLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ActivityWoodTypeBinding;
import com.yingjian.feiyi.databinding.DialogCraftPhotoBinding;
import com.yingjian.feiyi.feature.craft.WoodTypeView.Stage;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WoodTypeActivity extends AppCompatActivity {
    private static final String DRAWER = "山水風月松竹清和長樂春安";
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> saveDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), this::save);
    private final float[] ink = new float[WoodTypeView.CAPACITY];
    private ActivityWoodTypeBinding binding;
    private Stage stage = Stage.COMPOSE;
    private String letters = "";
    private boolean busy;
    private boolean hasInk;
    private ValueAnimator animation;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityWoodTypeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (state != null) {
            letters = state.getString("typeLetters", "");
            stage = Stage.valueOf(state.getString("typeStage", Stage.COMPOSE.name()));
            float[] savedInk = state.getFloatArray("typeInk");
            if (savedInk != null) System.arraycopy(savedInk, 0, ink, 0, ink.length);
            for (float amount : ink) hasInk |= amount > 0f;
        }
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.toolbar.getMenu().add(R.string.type_photo_title)
                .setOnMenuItemClickListener(item -> {
                    showReference();
                    return true;
                })
                .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
        populateDrawer();
        binding.printingBench.setInkListener(this::brush);
        binding.printingBench.setSwapListener(this::swap);
        binding.typeAdvance.setOnClickListener(view -> advance());
        binding.typeSecondary.setOnClickListener(view -> secondary());
        binding.typeEdit.setOnClickListener(view -> returnTo(Stage.COMPOSE));
        refresh();
    }

    private void populateDrawer() {
        for (int i = 0; i < DRAWER.length(); i++) {
            String letter = DRAWER.substring(i, i + 1);
            MaterialButton key = new MaterialButton(this);
            key.setText(letter);
            key.setTextSize(19f);
            key.setTypeface(WoodTypeView.TYPEFACE);
            key.setTextColor(ColorStateList.valueOf(0xff553725));
            key.setBackgroundTintList(ColorStateList.valueOf(0xffe4d2bc));
            key.setCornerRadius(dp(4));
            key.setInsetTop(dp(3));
            key.setInsetBottom(dp(3));
            key.setPadding(0, 0, 0, 0);
            key.setMinWidth(0);
            key.setMinimumWidth(0);
            GridLayout.LayoutParams size = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 6), GridLayout.spec(i % 6, 1f));
            size.width = 0;
            size.height = dp(46);
            size.setMargins(dp(2), 0, dp(2), 0);
            key.setOnClickListener(view -> {
                if (stage != Stage.COMPOSE || letters.length() >= WoodTypeView.CAPACITY) return;
                letters += letter;
                refresh();
            });
            binding.typeDrawer.addView(key, size);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showReference() {
        DialogCraftPhotoBinding reference = DialogCraftPhotoBinding.inflate(getLayoutInflater());
        reference.referencePhoto.setImageResource(R.drawable.craft_type_photo);
        reference.referencePhoto.setContentDescription(getString(R.string.type_photo_title));
        reference.credits.setText(HtmlCompat.fromHtml(getString(R.string.type_photo_credits),
                HtmlCompat.FROM_HTML_MODE_COMPACT));
        reference.credits.setMovementMethod(LinkMovementMethod.getInstance());
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.type_photo_title)
                .setView(reference.getRoot())
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void advance() {
        if (busy) return;
        switch (stage) {
            case COMPOSE -> {
                if (!letters.isEmpty()) {
                    stage = Stage.INK;
                    refresh();
                }
            }
            case INK -> {
                if (hasInk) animate(Stage.COVERED, 650);
            }
            case COVERED -> animate(Stage.RESULT, 1050);
            case RESULT -> saveDocument.launch(getString(R.string.type_export_name));
        }
    }

    private void secondary() {
        if (busy) return;
        switch (stage) {
            case COMPOSE -> {
                if (!letters.isEmpty()) letters = letters.substring(0, letters.length() - 1);
                refresh();
            }
            case INK -> {
                Arrays.fill(ink, 0, letters.length(), 1f);
                hasInk = true;
                refresh();
            }
            case RESULT -> returnTo(Stage.INK);
            case COVERED -> { }
        }
    }

    private void returnTo(Stage next) {
        if (busy) return;
        stage = next;
        Arrays.fill(ink, 0f);
        hasInk = false;
        refresh();
    }

    private void swap(int from, int to) {
        if (stage != Stage.COMPOSE || busy || from == to) return;
        char[] order = letters.toCharArray();
        char first = order[from];
        order[from] = order[to];
        order[to] = first;
        letters = new String(order);
        refresh();
        binding.printingBench.announceForAccessibility(getString(R.string.type_swap_done,
                String.valueOf(order[to]), String.valueOf(order[from])));
    }

    private void brush(int slot, float amount) {
        ink[slot] = Math.min(1f, ink[slot] + amount);
        if (!hasInk && ink[slot] > 0f) {
            hasInk = true;
            binding.typeAdvance.setEnabled(true);
        }
    }

    private void animate(Stage next, long duration) {
        stage = next;
        busy = true;
        refresh();
        redraw(0f);
        animation = ValueAnimator.ofFloat(0f, 1f);
        animation.setDuration(duration);
        animation.addUpdateListener(value -> redraw((float) value.getAnimatedValue()));
        animation.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animator) {
                animation = null;
                busy = false;
                refresh();
            }
        });
        animation.start();
    }

    private void refresh() {
        boolean composing = stage == Stage.COMPOSE;
        binding.typeDrawer.setVisibility(composing ? View.VISIBLE : View.GONE);
        for (int i = 0; i < binding.typeDrawer.getChildCount(); i++) {
            binding.typeDrawer.getChildAt(i).setEnabled(letters.length() < WoodTypeView.CAPACITY);
        }
        binding.typeSecondary.setVisibility(stage == Stage.COVERED ? View.GONE : View.VISIBLE);
        binding.typeEdit.setVisibility(stage == Stage.INK || stage == Stage.RESULT ? View.VISIBLE : View.GONE);
        binding.typeEdit.setEnabled(!busy);
        binding.typeSecondary.setEnabled(!busy && (!composing || !letters.isEmpty()));
        binding.typeAdvance.setEnabled(!busy && (!composing || !letters.isEmpty())
                && (stage != Stage.INK || hasInk));
        binding.typeEdit.setText(R.string.type_edit);
        switch (stage) {
            case COMPOSE -> {
                binding.typePhase.setText(R.string.type_phase_compose);
                binding.typeHint.setText(getString(R.string.type_compose_hint,
                        letters.length(), WoodTypeView.CAPACITY));
                binding.typeAdvance.setText(R.string.type_start_ink);
                binding.typeSecondary.setText(R.string.type_undo);
            }
            case INK -> {
                binding.typePhase.setText(R.string.type_phase_ink);
                binding.typeHint.setText(R.string.type_ink_hint);
                binding.typeAdvance.setText(R.string.type_press);
                binding.typeSecondary.setText(R.string.type_even_ink);
            }
            case COVERED -> {
                binding.typePhase.setText(R.string.type_phase_press);
                binding.typeHint.setText(R.string.type_press_hint);
                binding.typeAdvance.setText(R.string.type_lift);
            }
            case RESULT -> {
                binding.typePhase.setText(R.string.type_phase_result);
                binding.typeHint.setText(R.string.type_result_hint);
                binding.typeAdvance.setText(R.string.type_save);
                binding.typeSecondary.setText(R.string.type_ink_again);
            }
        }
        redraw(1f);
    }

    private void redraw(float progress) {
        binding.printingBench.show(stage, letters, ink, progress);
    }

    private void save(Uri uri) {
        if (uri == null || busy || stage != Stage.RESULT) return;
        Bitmap print = binding.printingBench.renderPrint();
        busy = true;
        refresh();
        writer.execute(() -> {
            boolean success;
            try (OutputStream output = getContentResolver().openOutputStream(uri, "w")) {
                success = output != null && print.compress(Bitmap.CompressFormat.PNG, 100, output);
            } catch (IOException | SecurityException error) {
                success = false;
            } finally {
                print.recycle();
            }
            int message = success ? R.string.type_export_success : R.string.type_export_error;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                busy = false;
                refresh();
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            });
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("typeLetters", letters);
        state.putString("typeStage", stage.name());
        state.putFloatArray("typeInk", ink.clone());
    }

    @Override
    protected void onDestroy() {
        if (animation != null) {
            animation.removeAllListeners();
            animation.cancel();
        }
        writer.shutdown();
        super.onDestroy();
    }
}
