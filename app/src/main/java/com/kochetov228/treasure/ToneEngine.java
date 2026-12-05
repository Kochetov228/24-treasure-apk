package com.kochetov228.treasure;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/**
 * Small continuous-tone generator. The frequency and volume follow the
 * measured magnetic deviation, so the sound rises as the phone gets closer
 * to a metal object.
 */
public final class ToneEngine {
    private static final int RATE = 44100;
    private static final int CHUNK = 1024;

    private final Object lock = new Object();
    private volatile boolean running;
    private volatile float targetAmp;
    private volatile float targetFreq = 520f;
    private volatile AudioTrack track;
    private Thread thread;
    private float amp;
    private float freq = 520f;
    private double phase;

    public void start() {
        synchronized (lock) {
            if (running) return;
            int min = AudioTrack.getMinBufferSize(
                    RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) min = 4096;
            int bufSize = Math.max(min * 2, 8192);
            try {
                AudioTrack t = new AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufSize,
                        AudioTrack.MODE_STREAM);
                if (t.getState() != AudioTrack.STATE_INITIALIZED) {
                    t.release();
                    return;
                }
                t.play();
                track = t;
            } catch (Exception e) {
                return;
            }
            running = true;
            thread = new Thread(this::loop, "treasure-tone");
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        }
    }

    public void setLevel(float level) {
        float v = Math.max(0f, Math.min(1f, level));
        synchronized (lock) {
            targetAmp = v < 0.02f ? 0f : (0.14f + 0.86f * v);
            targetFreq = 430f + 980f * v;
        }
    }

    private void loop() {
        short[] buffer = new short[CHUNK];
        while (running) {
            float ta;
            float tf;
            synchronized (lock) {
                ta = targetAmp;
                tf = targetFreq;
            }
            amp += (ta - amp) * 0.0035f;
            freq += (tf - freq) * 0.006f;
            double step = 2.0 * Math.PI * freq / RATE;
            for (int i = 0; i < buffer.length; i++) {
                double s = Math.sin(phase)
                        + 0.22 * Math.sin(phase * 2.0)
                        + 0.10 * Math.sin(phase * 3.0);
                buffer[i] = (short) (s * amp * 0.24 * 32767.0);
                phase += step;
                if (phase > 2.0 * Math.PI * 1000.0) {
                    phase -= 2.0 * Math.PI * 1000.0;
                }
            }
            AudioTrack t = track;
            if (t == null) break;
            try {
                t.write(buffer, 0, buffer.length);
            } catch (Exception e) {
                break;
            }
        }
    }

    public void stop() {
        Thread t;
        synchronized (lock) {
            running = false;
            t = thread;
            thread = null;
            targetAmp = 0f;
            amp = 0f;
        }
        if (t != null) {
            try {
                t.join(400);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (lock) {
            AudioTrack at = track;
            track = null;
            if (at != null) {
                try {
                    at.pause();
                    at.flush();
                } catch (Exception ignored) {
                }
                try {
                    at.release();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
