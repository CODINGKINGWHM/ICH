package com.yingjian.feiyi.feature.craft;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.text.HtmlCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.databinding.ActivityCraftWorkshopBinding;

public final class CraftWorkshopActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityCraftWorkshopBinding binding = ActivityCraftWorkshopBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        binding.toolbar.getMenu().add(R.string.craft_my_works)
                .setOnMenuItemClickListener(item -> {
                    CraftWorks.showLibrary(this);
                    return true;
                }).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
        binding.paperEntry.setOnClickListener(view -> startActivity(new Intent(this, PaperIntroActivity.class)));
        binding.dyeEntry.setOnClickListener(view -> startActivity(new Intent(this, TieDyeActivity.class)));
        binding.typeEntry.setOnClickListener(view -> startActivity(new Intent(this, WoodTypeActivity.class)));
        binding.photoSources.setOnClickListener(view -> showPhotoSources());
    }

    private void showPhotoSources() {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.craft_photo_sources)
                .setMessage(HtmlCompat.fromHtml(getString(R.string.craft_photo_credits), HtmlCompat.FROM_HTML_MODE_COMPACT))
                .setPositiveButton(android.R.string.ok, null)
                .show();
        TextView message = dialog.findViewById(android.R.id.message);
        if (message != null) message.setMovementMethod(LinkMovementMethod.getInstance());
    }
}
