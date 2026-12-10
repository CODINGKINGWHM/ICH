package com.yingjian.feiyi.feature.craft;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.yingjian.feiyi.databinding.ActivityCraftWorkshopBinding;

public final class CraftWorkshopActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityCraftWorkshopBinding binding = ActivityCraftWorkshopBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.sample.showSample();
        binding.startPaperCut.setOnClickListener(view ->
                startActivity(new Intent(this, PaperCutActivity.class)));
    }
}
