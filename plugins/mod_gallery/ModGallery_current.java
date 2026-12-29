/* [JADX 阅读参考稿 - 非直接编译源]
 * 由 FiiNote_lab_v2009_glm2.apk 的 classes2.dex 经 jadx 1.5.1 (--show-bad-code) 反编译。
 * 含 jadx bad-code 局部变量/跳转拼接伪影，仅供阅读逻辑；可构建源请用同目录 smali_classes2/。
 */
package com.fiistudio.fiinote;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.List;

public final class ModGallery {
    private static final String[] GALLERY_PKGS = {"com.miui.gallery", "com.google.android.apps.photos", "com.android.gallery3d", "com.sec.android.app.gallery", "com.huawei.hidisk", "com.oppo.gallery3d", "com.vivo.gallery"};

    private ModGallery() {
    }

    public static Intent create(Context context, boolean z) {
        String str;
        try {
            Intent intent = new Intent("android.intent.action.PICK");
            intent.setTypeAndNormalize("image/*");
            if (z) {
                intent.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
            }
            PackageManager packageManager = context.getPackageManager();
            if (packageManager != null) {
                List<ResolveInfo> queryIntentActivities = packageManager.queryIntentActivities(intent, 0);
                if (queryIntentActivities != null) {
                    for (int i = 0; i < queryIntentActivities.size(); i++) {
                        ResolveInfo resolveInfo = queryIntentActivities.get(i);
                        if (resolveInfo != null && resolveInfo.activityInfo != null) {
                            str = resolveInfo.activityInfo.packageName;
                            if (str == null && inList(str)) {
                                return intent;
                            }
                        }
                        str = null;
                        if (str == null) {
                        }
                    }
                }
            }
        } catch (Throwable th) {
        }
        try {
            Intent intent2 = new Intent("android.intent.action.GET_CONTENT");
            intent2.setTypeAndNormalize("image/*");
            intent2.addCategory("android.intent.category.OPENABLE");
            if (z) {
                intent2.putExtra("android.intent.extra.ALLOW_MULTIPLE", true);
            }
            intent2.putExtra("android.intent.extra.LOCAL_ONLY", true);
            return Intent.createChooser(intent2, null);
        } catch (Throwable th2) {
            return new Intent("android.intent.action.GET_CONTENT").setType("image/*");
        }
    }

    private static boolean inList(String str) {
        for (int i = 0; i < GALLERY_PKGS.length; i++) {
            if (GALLERY_PKGS[i].equals(str)) {
                return true;
            }
        }
        return false;
    }
}
