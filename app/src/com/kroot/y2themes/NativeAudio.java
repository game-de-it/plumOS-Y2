package com.kroot.y2themes;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Load the bundled audio libraries even when Android 4.4 keeps this APK in /system/app. */
final class NativeAudio {
    private static final String TAG = "Y2NativeAudio";
    private static final String[] NAMES = {"libc++_shared.so", "libvlc.so", "libvlcjni.so"};

    private NativeAudio() {}

    static boolean prepare(Context context) {
        try {
            File directory = context.getDir("plumos_audio", Context.MODE_PRIVATE);
            extract(context.getApplicationInfo().sourceDir, directory);
            prependLibraryDirectory(context.getClassLoader(), directory);
            verifyLibraryPaths(context.getClassLoader(), directory);
            System.loadLibrary("c++_shared");
            System.loadLibrary("vlc");
            System.loadLibrary("vlcjni");
            Log.i(TAG, "audio libraries ready from private directory");
            return true;
        } catch (Throwable error) {
            Log.e(TAG, "audio libraries unavailable", error);
            return false;
        }
    }

    private static void extract(String apkPath, File directory) throws Exception {
        if (!directory.isDirectory() && !directory.mkdirs())
            throw new IllegalStateException("Cannot create audio library directory");
        ZipFile apk = new ZipFile(apkPath);
        try {
            for (String name : NAMES) {
                ZipEntry entry = apk.getEntry("lib/armeabi-v7a/" + name);
                if (entry == null || entry.getSize() <= 0 || entry.getSize() > 32L * 1024 * 1024)
                    throw new IllegalStateException("Missing or invalid " + name);
                File target = new File(directory, name);
                if (target.isFile() && target.length() == entry.getSize() &&
                        checksum(target) == entry.getCrc()) continue;
                File temporary = new File(directory, name + ".tmp");
                if (temporary.exists() && !temporary.delete())
                    throw new IllegalStateException("Cannot replace temporary library");
                InputStream input = apk.getInputStream(entry);
                try {
                    FileOutputStream output = new FileOutputStream(temporary);
                    try {
                        byte[] buffer = new byte[65536];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        output.getFD().sync();
                    } finally { output.close(); }
                } finally { input.close(); }
                if (temporary.length() != entry.getSize() || checksum(temporary) != entry.getCrc())
                    throw new IllegalStateException("Audio library checksum mismatch: " + name);
                if (!temporary.setReadable(true, true) || !temporary.setExecutable(true, true))
                    throw new IllegalStateException("Cannot use audio library: " + name);
                if (target.exists() && !target.delete())
                    throw new IllegalStateException("Cannot replace audio library: " + name);
                if (!temporary.renameTo(target))
                    throw new IllegalStateException("Cannot install audio library: " + name);
            }
        } finally { apk.close(); }
    }

    private static long checksum(File file) throws Exception {
        CRC32 crc = new CRC32();
        FileInputStream input = new FileInputStream(file);
        try {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) crc.update(buffer, 0, count);
        } finally { input.close(); }
        return crc.getValue();
    }

    private static void prependLibraryDirectory(ClassLoader loader, File directory) throws Exception {
        Class<?> base = Class.forName("dalvik.system.BaseDexClassLoader");
        Field pathListField = base.getDeclaredField("pathList");
        pathListField.setAccessible(true);
        Object pathList = pathListField.get(loader);
        Field directoriesField = pathList.getClass().getDeclaredField("nativeLibraryDirectories");
        directoriesField.setAccessible(true);
        Object current = directoriesField.get(pathList);
        if (current instanceof File[]) {
            File[] old = (File[]) current;
            File[] replacement = new File[old.length + 1];
            replacement[0] = directory;
            System.arraycopy(old, 0, replacement, 1, old.length);
            directoriesField.set(pathList, replacement);
        } else if (current instanceof List) {
            ArrayList<File> replacement = new ArrayList<File>();
            replacement.add(directory);
            for (Object entry : (List<?>) current) if (entry instanceof File) replacement.add((File) entry);
            directoriesField.set(pathList, replacement);
        } else {
            throw new IllegalStateException("Unknown Android library path layout");
        }
    }

    private static void verifyLibraryPaths(ClassLoader loader, File directory) throws Exception {
        Method findLibrary = Class.forName("dalvik.system.BaseDexClassLoader")
                .getDeclaredMethod("findLibrary", String.class);
        findLibrary.setAccessible(true);
        String[] shortNames = {"c++_shared", "vlc", "vlcjni"};
        for (int i = 0; i < NAMES.length; i++) {
            Object resolved = findLibrary.invoke(loader, shortNames[i]);
            if (!(resolved instanceof String) ||
                    !new File((String) resolved).getCanonicalFile().equals(
                            new File(directory, NAMES[i]).getCanonicalFile()))
                throw new IllegalStateException("Audio library path mismatch: " + NAMES[i]);
        }
    }
}
