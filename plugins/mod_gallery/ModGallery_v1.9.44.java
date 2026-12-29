package com.fiistudio.fiinote;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.List;

public final class ModGallery {
    private ModGallery() {
    }

    private static final String[] GALLERY_PKGS = {
            "com.miui.gallery",
            "com.google.android.apps.photos",
            "com.android.gallery3d",
            "com.sec.android.app.gallery",
            "com.huawei.hidisk",
            "com.oppo.gallery3d",
            "com.vivo.gallery"
    };

    public static Intent create(Context ctx, boolean multi) {
        try {
            Intent pick = new Intent(Intent.ACTION_PICK);
            pick.setTypeAndNormalize("image/*");
            if (multi) {
                pick.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
            }
            PackageManager pm = ctx.getPackageManager();
            if (pm != null) {
                List<ResolveInfo> all = pm.queryIntentActivities(pick, 0);
                if (all != null) {
                    for (int i = 0; i < all.size(); i++) {
                        ResolveInfo ri = (ResolveInfo) all.get(i);
                        String pkg = ri == null || ri.activityInfo == null
                                ? null : ri.activityInfo.packageName;
                        if (pkg != null && inList(pkg)) {
                            return pick;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            // fall through
        }
        try {
            Intent gc = new Intent(Intent.ACTION_GET_CONTENT);
            gc.setTypeAndNormalize("image/*");
            gc.addCategory(Intent.CATEGORY_OPENABLE);
            if (multi) {
                gc.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
            }
            gc.putExtra(Intent.EXTRA_LOCAL_ONLY, true);
            return Intent.createChooser(gc, null);
        } catch (Throwable t) {
            return new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
        }
    }

    private static boolean inList(String pkg) {
        for (int i = 0; i < GALLERY_PKGS.length; i++) {
            if (GALLERY_PKGS[i].equals(pkg)) {
                return true;
            }
        }
        return false;
    }
}
