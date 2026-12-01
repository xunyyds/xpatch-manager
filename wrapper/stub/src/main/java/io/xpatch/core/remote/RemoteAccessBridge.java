package io.xpatch.core.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.ParcelFileDescriptor;

import java.io.FileNotFoundException;

public final class RemoteAccessBridge {
    public static SharedPreferences getRemotePreferences(Context context, String str, String second) {
        return null;
    }

    public static String[] listRemoteFiles(Context context, String str) {
        return null;
    }

    public static ParcelFileDescriptor openRemoteFile(Context context, String str, String second) throws FileNotFoundException {
        return null;
    }
}