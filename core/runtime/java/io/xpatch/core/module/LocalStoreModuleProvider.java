package io.xpatch.core.module;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Environment;
import android.text.TextUtils;
import io.xpatch.hook.AppEnv;
import io.xpatch.hook.XpHook;
import io.xpatch.utils.DataUtils;
import io.xpatch.utils.FileUtils;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

class LocalStoreModuleProvider implements IModuleProvider {
    private static final String TAG = "LocalStoreModuleProvider";
    private static final String CONFIG_DIR = "XPatch";
    private final Context context;

    public LocalStoreModuleProvider(Context context) {
        this.context = context;
    }

    @Override
    public List<RemoteModule> getModules() {
        for (String str : getScopeFilePaths()) {
            if (!new File(str).isFile()) {
                continue;
            }
            try {
                String scope = readScopeFile(str);
                if (scope == null) {
                    continue;
                }
                return resolveModulePaths(RemoteModuleProvider.parseModules(scope));
            } catch (Exception e) {
                XpHook.log0(TAG, "读取作用域文件失败：" + str + " " + e);
            }
        }
        return Collections.emptyList();
    }

    private List<RemoteModule> resolveModulePaths(List<RemoteModule> modules) {
        List<RemoteModule> resolved = new ArrayList<RemoteModule>();
        for (RemoteModule module : modules) {
            if (module == null || TextUtils.isEmpty(module.packageName)) {
                continue;
            }
            String latest = resolveLatestApkPath(module.packageName);
            if (!TextUtils.isEmpty(latest)) {
                module.apkPath = latest;
            }
            if (TextUtils.isEmpty(module.apkPath) || !new File(module.apkPath).isFile()) {
                XpHook.log0(TAG, "模块 APK 不存在，本次跳过：" + module.packageName);
                continue;
            }
            resolved.add(module);
        }
        return resolved;
    }

    public void refreshScopeModulePaths() {
        if (this.context == null) {
            return;
        }
        String scopeFile = findScopeFile();
        if (scopeFile == null) {
            return;
        }
        try {
            refreshScopeFile(scopeFile);
        } catch (Exception e) {
            XpHook.log0(TAG, "刷新模块路径失败：" + scopeFile + " " + e);
        }
    }

    private String findScopeFile() {
        String[] scopeFilePaths = getScopeFilePaths();
        for (String str : scopeFilePaths) {
            if (new File(str).isFile()) {
                return str;
            }
        }
        return null;
    }

    private String readScopeFile(String path) {
        if (TextUtils.isEmpty(path) || !new File(path).isFile()) {
            return null;
        }
        byte[] bytes = FileUtils.readBytes(path);
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }

    private void refreshScopeFile(String str) throws Exception {
        boolean zRefreshScopeArray;
        String string;
        String string2 = readScopeFile(str);
        if (TextUtils.isEmpty(string2)) {
            return;
        }
        String strTrim = string2.trim();
        if (TextUtils.isEmpty(strTrim)) {
            return;
        }
        if (strTrim.startsWith("[")) {
            JSONArray jSONArray = new JSONArray(strTrim);
            zRefreshScopeArray = refreshScopeArray(jSONArray, true);
            string = jSONArray.toString();
        } else {
            JSONObject jSONObject = new JSONObject(strTrim);
            JSONArray jSONArrayOptJSONArray = jSONObject.optJSONArray("scopes");
            if (jSONArrayOptJSONArray == null) {
                return;
            }
            zRefreshScopeArray = refreshScopeArray(jSONArrayOptJSONArray, false);
            string = jSONObject.toString();
        }
        if (zRefreshScopeArray) {
            FileUtils.write(str, string);
        }
    }

    private boolean refreshScopeArray(JSONArray jSONArray, boolean z) {
        boolean flag2 = false;
        for (int i = 0; i < jSONArray.length(); i++) {
            JSONObject jSONObjectOptJSONObject = jSONArray.optJSONObject(i);
            if (jSONObjectOptJSONObject != null) {
                String strOptString = jSONObjectOptJSONObject.optString("packageName", jSONObjectOptJSONObject.optString("pkg"));
                if (!TextUtils.isEmpty(strOptString)) {
                    String key = z ? "path" : "apkPath";
                    String alias = z ? "apkPath" : "path";
                    String strOptString2 = jSONObjectOptJSONObject.optString(key);
                    String strResolveLatestApkPath = resolveLatestApkPath(strOptString);
                    if (!TextUtils.isEmpty(strResolveLatestApkPath)
                            && (!TextUtils.equals(strOptString2, strResolveLatestApkPath)
                            || jSONObjectOptJSONObject.has(alias)
                            && !TextUtils.equals(jSONObjectOptJSONObject.optString(alias), strResolveLatestApkPath))) {
                        try {
                            jSONObjectOptJSONObject.put(key, strResolveLatestApkPath);
                            if (jSONObjectOptJSONObject.has(alias)) {
                                jSONObjectOptJSONObject.put(alias, strResolveLatestApkPath);
                            }
                            flag2 = true;
                            XpHook.log0(TAG, "更新模块 apk 路径： " + strOptString + " -> " + strResolveLatestApkPath);
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }
        return flag2;
    }

    private String resolveLatestApkPath(String str) {
        if (this.context == null) {
            return null;
        }
        try {
            PackageInfo packageInfo = this.context.getPackageManager().getPackageInfo(str, 0);
            if (packageInfo != null && packageInfo.applicationInfo != null) {
                String second = packageInfo.applicationInfo.sourceDir;
                if (!TextUtils.isEmpty(second) && new File(second).isFile()) {
                    return second;
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String[] getScopeFilePaths() {
        String strSha1 = DataUtils.getStrSha1(AppEnv.packageName + ".scope");
        if (strSha1 == null || strSha1.isEmpty()) {
            strSha1 = String.valueOf((AppEnv.packageName + ".scope").hashCode());
        }
        File externalStorageDirectory = Environment.getExternalStorageDirectory();
        return new String[]{
            new File(new File(new File(externalStorageDirectory, "Android/media/" + AppEnv.packageName), CONFIG_DIR), strSha1).getAbsolutePath(),
            new File(new File(new File(externalStorageDirectory, "Android/data/" + AppEnv.packageName), CONFIG_DIR), strSha1).getAbsolutePath(),
            new File(new File(externalStorageDirectory, "Android/media/" + AppEnv.packageName), strSha1).getAbsolutePath(),
            new File(new File(externalStorageDirectory, "Android/data/" + AppEnv.packageName), strSha1).getAbsolutePath()
        };
    }
}
