package com.yingjian.feiyi.feature.craft;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.view.MenuItem;
import android.view.View;
import android.widget.GridLayout;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;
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
import java.io.File;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WoodTypeActivity extends AppCompatActivity {
    private static final String DRAWER = "山水風月";
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> saveDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), uri -> {
                if (uri != null) save(uri);
            });
    private final float[] ink = new float[WoodTypeView.CAPACITY];
    private ActivityWoodTypeBinding binding;
    private Stage stage = Stage.COMPOSE;
    private final ArrayList<WoodGlyph> letters = new ArrayList<>();
    private PoemLine line;
    private MenuItem lineMenu;
    private boolean busy;
    private boolean hasInk;
    private ValueAnimator animation;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityWoodTypeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (state != null) {
            line = PoemLine.find(state.getString("typeLine"));
            ArrayList<String> keys = state.getStringArrayList("typeGlyphKeys");
            if (keys == null) {
                keys = new ArrayList<>();
                for (char key : state.getString("typeLetters", "").toCharArray()) keys.add(String.valueOf(key));
            }
            for (String key : keys) {
                WoodGlyph glyph = readGlyph(key);
                if (glyph != null) letters.add(glyph);
            }
            stage = Stage.valueOf(state.getString("typeStage", Stage.COMPOSE.name()));
            float[] savedInk = state.getFloatArray("typeInk");
            if (savedInk != null) System.arraycopy(savedInk, 0, ink, 0, ink.length);
            for (float amount : ink) hasInk |= amount > 0f;
        }
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        lineMenu = binding.toolbar.getMenu().add(R.string.type_choose_line);
        lineMenu.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        lineMenu.setOnMenuItemClickListener(item -> {
            showLinePicker();
            return true;
        });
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
                    GridLayout.spec(0), GridLayout.spec(i, 1f));
            size.width = 0;
            size.height = dp(46);
            size.setMargins(dp(2), 0, dp(2), 0);
            key.setOnClickListener(view -> {
                addGlyph(new WoodGlyph(letter, letter, null));
            });
            binding.typeDrawer.addView(key, size);
        }
        MaterialButton write = new MaterialButton(this);
        write.setText(R.string.type_handwriting);
        write.setOnClickListener(view -> showWritingPad());
        addDrawerAction(write, 0);
        MaterialButton library = new MaterialButton(this);
        library.setText(R.string.type_my_glyphs);
        library.setOnClickListener(view -> showGlyphs());
        addDrawerAction(library, 2);
    }

    private void addDrawerAction(MaterialButton action, int column) {
        GridLayout.LayoutParams size = new GridLayout.LayoutParams(
                GridLayout.spec(1), GridLayout.spec(column, 2, 1f));
        size.width = 0;
        size.setMargins(dp(2), 0, dp(2), 0);
        binding.typeDrawer.addView(action, size);
    }

    private void addGlyph(WoodGlyph glyph) {
        if (stage != Stage.COMPOSE || letters.size() >= slotCount()) return;
        letters.add(glyph);
        refresh();
    }

    private int slotCount() { return line == null ? WoodTypeView.CAPACITY : line.text().length(); }

    private boolean canStartInking() {
        return line == null ? !letters.isEmpty() : letters.size() == slotCount();
    }

    private String nextCharacter() {
        return line.text().substring(letters.size(), letters.size() + 1);
    }

    private void showLinePicker() {
        CharSequence[] labels = new CharSequence[PoemLine.OPTIONS.length + 1];
        labels[0] = getText(R.string.type_line_free);
        for (int i = 0; i < PoemLine.OPTIONS.length; i++) {
            PoemLine option = PoemLine.OPTIONS[i];
            labels[i + 1] = getString(R.string.type_line_option, option.text(), option.title(),
                    option.period(), option.author());
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.type_line_picker_title)
                .setItems(labels, (dialog, index) -> chooseLine(index == 0 ? null : PoemLine.OPTIONS[index - 1]))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void chooseLine(PoemLine next) {
        if (next == line || stage != Stage.COMPOSE || busy) return;
        if (letters.isEmpty()) {
            line = next;
            refresh();
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.type_line_switch_title)
                .setMessage(R.string.type_line_switch_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.type_line_switch_confirm, (dialog, which) -> {
                    letters.clear();
                    line = next;
                    refresh();
                }).show();
    }

    private File glyphDirectory() { return new File(getFilesDir(), "wood-glyphs"); }

    private WoodGlyph readGlyph(String key) {
        if (key.length() == 1) return new WoodGlyph(key, key, null);
        Bitmap image = BitmapFactory.decodeFile(new File(glyphDirectory(), key).getPath());
        return image == null ? null : new WoodGlyph(key, getString(R.string.type_handwritten_glyph), image);
    }

    private void showWritingPad() {
        if (letters.size() >= slotCount()) return;
        HandwritingPad pad = new HandwritingPad(this);
        FrameLayout panel = new FrameLayout(this);
        panel.addView(pad, new FrameLayout.LayoutParams(-1, dp(260)));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(line == null ? getString(R.string.type_handwriting)
                        : getString(R.string.type_line_write, nextCharacter()))
                .setView(panel)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.type_undo_stroke, null)
                .setPositiveButton(R.string.type_make_glyph, null)
                .show();
        Runnable update = () -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(pad.hasStrokes());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(pad.hasStrokes());
        };
        pad.onChange(update);
        update.run();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> pad.undo());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            Bitmap image = pad.glyph();
            try {
                File file = CraftWorks.storePng(glyphDirectory(), "glyph", image);
                addGlyph(new WoodGlyph(file.getName(), getString(R.string.type_handwritten_glyph), image));
                dialog.dismiss();
            } catch (IOException error) {
                image.recycle();
                Toast.makeText(this, R.string.craft_work_save_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showGlyphs() {
        File[] files = CraftWorks.images(glyphDirectory());
        if (files.length == 0) {
            Toast.makeText(this, R.string.type_glyphs_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.type_my_glyphs)
                .setView(scroll).setNegativeButton(android.R.string.cancel, null).create();
        for (int i = 0; i < files.length; i++) {
            File file = files[i];
            ImageView tile = new ImageView(this);
            tile.setImageURI(Uri.fromFile(file));
            tile.setPadding(dp(6), dp(6), dp(6), dp(6));
            tile.setContentDescription(getString(R.string.type_glyph_number, i + 1));
            tile.setOnClickListener(view -> {
                WoodGlyph glyph = readGlyph(file.getName());
                if (glyph != null) addGlyph(glyph);
                dialog.dismiss();
            });
            GridLayout.LayoutParams size = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 4), GridLayout.spec(i % 4, 1f));
            size.width = 0;
            size.height = dp(64);
            grid.addView(tile, size);
        }
        dialog.show();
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
                if (canStartInking()) {
                    stage = Stage.INK;
                    refresh();
                }
            }
            case INK -> {
                if (hasInk) animate(Stage.COVERED, 650);
            }
            case COVERED -> animate(Stage.RESULT, 1050);
            case RESULT -> CraftWorks.chooseDestination(this, () -> save(null),
                    () -> saveDocument.launch(getString(R.string.type_export_name)));
        }
    }

    private void secondary() {
        if (busy) return;
        switch (stage) {
            case COMPOSE -> {
                if (!letters.isEmpty()) letters.remove(letters.size() - 1);
                refresh();
            }
            case INK -> {
                Arrays.fill(ink, 0, letters.size(), 1f);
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
        Collections.swap(letters, from, to);
        refresh();
        binding.printingBench.announceForAccessibility(getString(R.string.type_swap_done,
                letters.get(to).label(), letters.get(from).label()));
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
        lineMenu.setVisible(composing);
        binding.typeDrawer.setVisibility(composing ? View.VISIBLE : View.GONE);
        for (int i = 0; i < binding.typeDrawer.getChildCount(); i++) {
            View key = binding.typeDrawer.getChildAt(i);
            key.setVisibility(i < DRAWER.length() && line != null ? View.GONE : View.VISIBLE);
            key.setEnabled(letters.size() < slotCount());
        }
        binding.typeSecondary.setVisibility(stage == Stage.COVERED ? View.GONE : View.VISIBLE);
        binding.typeEdit.setVisibility(stage == Stage.INK || stage == Stage.RESULT ? View.VISIBLE : View.GONE);
        binding.typeEdit.setEnabled(!busy);
        binding.typeSecondary.setEnabled(!busy && (!composing || !letters.isEmpty()));
        binding.typeAdvance.setEnabled(!busy && (!composing || canStartInking())
                && (stage != Stage.INK || hasInk));
        binding.typeEdit.setText(R.string.type_edit);
        switch (stage) {
            case COMPOSE -> {
                if (line == null) {
                    binding.typePhase.setText(R.string.type_phase_compose);
                    binding.typeHint.setText(getString(R.string.type_compose_hint, letters.size(), slotCount()));
                } else {
                    binding.typePhase.setText(getString(R.string.type_line_card_title, line.title()));
                    binding.typeHint.setText(canStartInking()
                            ? getString(R.string.type_line_ready, line.text(), slotCount())
                            : getString(R.string.type_line_next, line.text(),
                                    letters.size() + 1, slotCount(), nextCharacter()));
                }
                binding.typeAdvance.setText(R.string.type_start_ink);
                binding.typeSecondary.setText(R.string.type_undo);
            }
            case INK -> {
                binding.typePhase.setText(R.string.type_phase_ink);
                binding.typeHint.setText(line == null ? R.string.type_ink_hint : R.string.type_line_ink);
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
                binding.typeHint.setText(line == null ? R.string.type_result_hint : R.string.type_line_result);
                binding.typeAdvance.setText(R.string.type_save);
                binding.typeSecondary.setText(R.string.type_ink_again);
            }
        }
        redraw(1f);
    }

    private void redraw(float progress) {
        binding.printingBench.show(stage, letters, ink, progress, line == null ? 0 : slotCount());
    }

    private void save(Uri uri) {
        if (busy || stage != Stage.RESULT) return;
        Bitmap print = binding.printingBench.renderPrint();
        busy = true;
        refresh();
        writer.execute(() -> {
            boolean success;
            try {
                success = CraftWorks.write(this, CraftWorks.Kind.TYPE, uri, print);
            } finally {
                print.recycle();
            }
            int message = success ? (uri == null ? R.string.craft_work_saved : R.string.type_export_success)
                    : R.string.craft_work_save_failed;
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
        ArrayList<String> keys = new ArrayList<>();
        for (WoodGlyph glyph : letters) keys.add(glyph.key());
        state.putStringArrayList("typeGlyphKeys", keys);
        if (line != null) state.putString("typeLine", line.id());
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
