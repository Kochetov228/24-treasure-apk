package com.kochetov228.treasure;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.Locale;

public class MainActivity extends AppCompatActivity implements SensorEventListener {
    private static final float SCALE_MAX = 60f;
    private static final long CAL_MS = 1400L;
    private static final long AUTO_CAL_MS = 1600L;
    private static final int COLOR_OK = 0xFF35F0C0;
    private static final int COLOR_WEAK = 0xFF7EEB6A;
    private static final int COLOR_MID = 0xFFFFC24B;
    private static final int COLOR_STRONG = 0xFFFF9F43;
    private static final int COLOR_ALERT = 0xFFFF5A5F;

    private SensorManager sensorManager;
    private Sensor magnetic;
    private Vibrator vibrator;
    private ToneEngine tone;
    private AppPrefs prefs;

    private GaugeView gauge;
    private HistoryView history;
    private TextView tvStatus;
    private TextView tvFound;
    private TextView tvSensor;
    private TextView tvBaseline;
    private TextView tvPeak;
    private TextView tvField;
    private TextView tvHint;
    private MaterialButton btnCalibrate;
    private MaterialButton btnReset;
    private SwitchMaterial swSound;
    private SwitchMaterial swVib;

    private float baseline;
    private boolean hasBaseline;
    private boolean calibrating;
    private boolean autoCalibration;
    private boolean sensorReady;
    private long calStarted;
    private long lastUi;
    private long lastHistory;
    private long lastVibrate;
    private double calSum;
    private int calCount;
    private float smooth = -1f;
    private float signal;
    private float peak;
    private float field;
    private boolean targetLock;

    private final Runnable calibrationWatchdog = () -> {
        if (calibrating && calCount == 0) {
            calibrating = false;
            autoCalibration = false;
            btnCalibrate.setEnabled(sensorReady);
            btnCalibrate.setText(R.string.calibrate);
            tvHint.setText(R.string.hint_default);
            setStatus("Датчик не отвечает", COLOR_ALERT);
            updateStats();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        prefs = new AppPrefs(this);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        tone = new ToneEngine();

        gauge = findViewById(R.id.gauge);
        history = findViewById(R.id.history);
        tvStatus = findViewById(R.id.tvStatus);
        tvFound = findViewById(R.id.tvFound);
        tvSensor = findViewById(R.id.tvSensor);
        tvBaseline = findViewById(R.id.tvBaseline);
        tvPeak = findViewById(R.id.tvPeak);
        tvField = findViewById(R.id.tvField);
        tvHint = findViewById(R.id.tvHint);
        btnCalibrate = findViewById(R.id.btnCalibrate);
        btnReset = findViewById(R.id.btnReset);
        swSound = findViewById(R.id.swSound);
        swVib = findViewById(R.id.swVib);

        baseline = prefs.baseline();
        hasBaseline = baseline > 0.5f;
        gauge.setBaseline(hasBaseline ? baseline : 0f);
        gauge.setValues(0f, 0f, 0f, baseline);

        swSound.setChecked(prefs.sound());
        swVib.setChecked(prefs.vibration());

        swSound.setOnCheckedChangeListener((buttonView, checked) -> {
            prefs.setSound(checked);
            if (checked) tone.start();
            else tone.stop();
        });
        swVib.setOnCheckedChangeListener((buttonView, checked) -> prefs.setVibration(checked));

        btnCalibrate.setOnClickListener(v -> startCalibration(false));
        btnReset.setOnClickListener(v -> {
            peak = 0f;
            signal = 0f;
            targetLock = false;
            gauge.setPeak(0f);
            tvFound.setVisibility(View.GONE);
            history.reset();
            updateStats();
            setStatus(hasBaseline ? "Фон спокоен" : "Сначала откалибруйте фон", COLOR_OK);
            Toast.makeText(this, "Пик сброшен", Toast.LENGTH_SHORT).show();
        });

        if (sensorManager != null) {
            magnetic = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (magnetic == null) {
                magnetic = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED);
            }
        }
        sensorReady = magnetic != null;

        if (!sensorReady) {
            tvSensor.setText(R.string.sensor_missing);
            tvSensor.setTextColor(COLOR_ALERT);
            gauge.setReady(false);
            btnCalibrate.setEnabled(false);
            btnReset.setEnabled(false);
            tvHint.setText("На этом устройстве нет датчика магнитного поля.\nМеталлоискатель не сможет работать.");
            setStatus("Магнитометр не найден", COLOR_ALERT);
        } else {
            tvSensor.setText(R.string.sensor_ready);
            tvSensor.setTextColor(COLOR_OK);
            if (hasBaseline) {
                setStatus("Фон записан — ищите металл", COLOR_OK);
            } else {
                setStatus("Ожидание калибровки…", COLOR_MID);
            }
        }
        updateStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorReady && sensorManager != null) {
            sensorManager.registerListener(this, magnetic, SensorManager.SENSOR_DELAY_GAME);
            if (!hasBaseline && !calibrating) {
                startCalibration(true);
            }
        }
        if (swSound.isChecked()) tone.start();
    }

    @Override
    protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        tone.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tone.stop();
        super.onDestroy();
    }

    private void startCalibration(boolean auto) {
        if (!sensorReady || calibrating) return;
        calibrating = true;
        autoCalibration = auto;
        calStarted = SystemClock.elapsedRealtime();
        calSum = 0;
        calCount = 0;
        peak = 0f;
        targetLock = false;
        gauge.setPeak(0f);
        tvFound.setVisibility(View.GONE);
        btnCalibrate.setEnabled(false);
        btnCalibrate.setText(auto ? "Калибровка…" : "Собираю фон…");
        tvHint.setText(auto
                ? "Не двигайте телефон: записываю магнитный фон…"
                : "Держите телефон вдали от металла…");
        setStatus("Калибровка фона…", COLOR_MID);
        gauge.postDelayed(calibrationWatchdog, 3300);
    }

    private void finishCalibration() {
        if (!calibrating) return;
        boolean wasAuto = autoCalibration;
        boolean measured = calCount > 0;
        if (measured) {
            baseline = (float) (calSum / calCount);
            hasBaseline = true;
            prefs.setBaseline(baseline);
            gauge.setBaseline(baseline);
            smooth = baseline;
            signal = 0f;
        }
        calibrating = false;
        autoCalibration = false;
        btnCalibrate.setEnabled(sensorReady);
        btnCalibrate.setText(R.string.calibrate);
        tvHint.setText(R.string.hint_default);
        peak = 0f;
        gauge.setPeak(0f);
        history.reset();
        updateStats();
        if (measured) {
            setStatus("Фон записан — ищите металл", COLOR_OK);
            if (!wasAuto) {
                Toast.makeText(this, "Фон: " + fmt(baseline) + " мкТл", Toast.LENGTH_SHORT).show();
                buzz(new long[]{0, 35, 55, 35});
            }
        } else {
            setStatus("Не удалось измерить фон", COLOR_ALERT);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.values.length < 3) return;
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        float magnitude = (float) Math.sqrt(x * x + y * y + z * z);

        if (smooth < 0f) smooth = magnitude;
        else smooth += (magnitude - smooth) * 0.18f;
        field = smooth;

        if (calibrating) {
            calSum += magnitude;
            calCount++;
            long elapsed = SystemClock.elapsedRealtime() - calStarted;
            long need = autoCalibration ? AUTO_CAL_MS : CAL_MS;
            if (elapsed >= need || calCount >= 240) {
                finishCalibration();
            } else {
                gauge.setValues(0f, 0f, smooth, hasBaseline ? baseline : 0f);
                updateStats();
            }
            return;
        }

        if (!hasBaseline) {
            startCalibration(true);
            return;
        }

        signal = Math.abs(smooth - baseline);
        if (signal < 0.35f) signal = 0f;

        if (signal > peak) {
            peak = signal;
            gauge.setPeak(peak);
        }

        long now = SystemClock.elapsedRealtime();
        if (now - lastUi >= 60) {
            lastUi = now;
            gauge.setValues(signal, peak, field, baseline);
            updateStats();
            updateStatus();
        }
        if (now - lastHistory >= 110) {
            lastHistory = now;
            history.push(signal);
        }
        updateFeedback(now);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void updateFeedback(long now) {
        float n = clamp01((signal - 1f) / 28f);
        tone.setLevel(swSound.isChecked() ? n : 0f);

        if (swVib.isChecked() && vibrator != null && vibrator.hasVibrator() && signal > 2f) {
            long interval = (long) (650f - 520f * n);
            int duration = 22 + (int) (50f * n);
            int amplitude = 110 + (int) (145f * n);
            if (now - lastVibrate >= interval) {
                lastVibrate = now;
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude));
            }
        }

        if (signal > 20f && !targetLock) {
            targetLock = true;
            tvFound.setVisibility(View.VISIBLE);
            buzz(new long[]{0, 50, 70, 90});
        }
        if (signal < 7f && targetLock) {
            targetLock = false;
            tvFound.setVisibility(View.GONE);
        }
    }

    private void updateStatus() {
        if (!sensorReady || calibrating || !hasBaseline) return;
        if (signal < 1.2f) {
            setStatus("Фон спокоен", COLOR_OK);
        } else if (signal < 4f) {
            setStatus("Слабый отклик", COLOR_WEAK);
        } else if (signal < 10f) {
            setStatus("Металл рядом", COLOR_MID);
        } else if (signal < 20f) {
            setStatus("Сильный сигнал", COLOR_STRONG);
        } else {
            setStatus("ЦЕЛЬ! Рядом металл", COLOR_ALERT);
        }
    }

    private void updateStats() {
        if (calibrating) {
            tvBaseline.setText("…");
        } else {
            tvBaseline.setText(hasBaseline ? fmt(baseline) : "—");
        }
        tvPeak.setText(fmt(peak));
        tvField.setText(sensorReady && field > 0f ? fmt(field) : "—");
    }

    private void setStatus(String text, int color) {
        tvStatus.setText(text);
        tvStatus.setTextColor(color);
    }

    private void buzz(long[] pattern) {
        if (swVib.isChecked() && vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
        }
    }

    private static float clamp01(float v) {
        if (v < 0f) return 0f;
        if (v > 1f) return 1f;
        return v;
    }

    private static String fmt(float v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
