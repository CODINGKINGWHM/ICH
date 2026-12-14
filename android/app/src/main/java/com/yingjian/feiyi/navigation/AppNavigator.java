package com.yingjian.feiyi.navigation;

import android.app.Activity;
import android.content.Intent;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.feature.craft.CraftWorkshopActivity;
import com.yingjian.feiyi.feature.viewer.ViewerActivity;

public final class AppNavigator {
    private AppNavigator() {}

    public static void openCraftWorkshop(Activity from) {
        from.startActivity(new Intent(from, CraftWorkshopActivity.class));
    }

    public static void openViewer(Activity from, String assetId) {
        if (!ViewerActivity.isSupported(from)) {
            new MaterialAlertDialogBuilder(from)
                    .setTitle(R.string.gallery)
                    .setMessage(R.string.viewer_unsupported)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        from.startActivity(new Intent(from, ViewerActivity.class)
                .putExtra(ViewerActivity.EXTRA_ASSET_ID, assetId));
    }
}
