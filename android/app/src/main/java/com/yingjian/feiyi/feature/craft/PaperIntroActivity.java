package com.yingjian.feiyi.feature.craft;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.yingjian.feiyi.databinding.ActivityPaperIntroBinding;
import com.yingjian.feiyi.databinding.ItemPaperReferenceBinding;

public final class PaperIntroActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityPaperIntroBinding binding = ActivityPaperIntroBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.sample.showSample(PaperCutPattern.FLOWER);
        binding.startLesson.setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)
                .putExtra(PaperCutActivity.EXTRA_LESSON, true)));
        binding.startPaperCut.setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)));
        for (PaperCutPattern pattern : PaperCutPattern.values()) {
            ItemPaperReferenceBinding row = ItemPaperReferenceBinding.inflate(
                    getLayoutInflater(), binding.references, false);
            row.thumbnail.showSample(pattern);
            row.patternName.setText(pattern.title);
            row.getRoot().setOnClickListener(view -> startActivity(new Intent(this, PaperCutActivity.class)
                    .putExtra(PaperCutActivity.EXTRA_REFERENCE, pattern.ordinal())));
            binding.references.addView(row.getRoot());
        }
    }
}
