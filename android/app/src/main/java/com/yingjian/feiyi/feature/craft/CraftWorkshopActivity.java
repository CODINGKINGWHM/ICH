package com.yingjian.feiyi.feature.craft;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.yingjian.feiyi.databinding.ActivityCraftWorkshopBinding;
import com.yingjian.feiyi.databinding.ItemPaperReferenceBinding;

public final class CraftWorkshopActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityCraftWorkshopBinding binding = ActivityCraftWorkshopBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.sample.showSample(PaperCutPattern.FLOWER);
        binding.startLesson.setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)
                .putExtra(PaperCutActivity.EXTRA_LESSON, true)));
        binding.startPaperCut.setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)));
        int gap = (int) (6 * getResources().getDisplayMetrics().density);
        for (PaperCutPattern pattern : PaperCutPattern.values()) {
            ItemPaperReferenceBinding card = ItemPaperReferenceBinding.inflate(
                    getLayoutInflater(), binding.references, false);
            card.thumbnail.showSample(pattern);
            card.patternName.setText(pattern.title);
            card.getRoot().setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)
                    .putExtra(PaperCutActivity.EXTRA_REFERENCE, pattern.ordinal())));
            LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (binding.references.getChildCount() > 0) cell.setMarginStart(gap);
            binding.references.addView(card.getRoot(), cell);
        }
    }
}
