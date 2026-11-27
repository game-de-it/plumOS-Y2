package com.kroot.y2themes;

import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

/** Y2's FM policy sends unity gain for every nonzero volume index. */
final class FmAudioVolume {
    private static final int STREAM_FM = 10;
    private static final int PRIMARY_OUTPUT = 2;
    private static final int SET_STREAM_VOLUME = 12;

    static float gainForIndex(int index, int maximum) {
        if (index <= 0) return 0f;
        return (float)Math.pow(10.0, -2.0 * (Math.max(1, maximum) - index) / 20.0);
    }

    static boolean applyGain(float gain) {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            IBinder flinger = (IBinder)Class.forName("android.os.ServiceManager")
                    .getMethod("getService", String.class).invoke(null, "media.audio_flinger");
            if (flinger == null) return false;
            data.writeInterfaceToken("android.media.IAudioFlinger");
            data.writeInt(STREAM_FM);
            data.writeFloat(Math.max(0f, Math.min(1f, gain)));
            data.writeInt(PRIMARY_OUTPUT);
            if (!flinger.transact(SET_STREAM_VOLUME, data, reply, 0)) return false;
            int status = reply.readInt();
            Log.i("Y2FM", "mixer gain=" + gain + " status=" + status);
            return status == 0;
        } catch (Exception error) {
            Log.e("Y2FM", "cannot set FM mixer volume", error);
            return false;
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    private FmAudioVolume() {}
}
