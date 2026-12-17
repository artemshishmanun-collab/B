package app.imotion;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout root;
    private boolean english = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("imotion", MODE_PRIVATE);
        english = prefs.getBoolean("english", false);
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private String s(String ru, String en) { return english ? en : ru; }

    private TextView text(String value, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(0xFFF3F3F7);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(7), 0, dp(7));
        return t;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF101116);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(28));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("iMotion", 30, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button lang = new Button(this);
        lang.setText(english ? "RU" : "EN");
        lang.setOnClickListener(v -> {
            english = !english;
            prefs.edit().putBoolean("english", english).apply();
            buildUi();
        });
        top.addView(lang);
        root.addView(top);

        TextView sub = text(s("Плавность в стиле iOS", "iOS-inspired motion"), 15, false);
        sub.setTextColor(0xFFB8B9C5);
        root.addView(sub);

        root.addView(section(s("ОСНОВНЫЕ НАСТРОЙКИ", "GENERAL")));
        Switch enabled = new Switch(this);
        enabled.setText(s("Включить iMotion", "Enable iMotion"));
        enabled.setTextColor(0xFFF3F3F7);
        enabled.setChecked(prefs.getBoolean("enabled", false));
        enabled.setPadding(0, dp(12), 0, dp(12));
        enabled.setOnCheckedChangeListener((b, checked) -> prefs.edit().putBoolean("enabled", checked).apply());
        root.addView(enabled);

        root.addView(section(s("СКОРОСТЬ АНИМАЦИИ", "ANIMATION SPEED")));
        TextView speedLabel = text("", 14, false);
        root.addView(speedLabel);
        SeekBar speed = new SeekBar(this);
        speed.setMax(180);
        speed.setProgress(prefs.getInt("speed", 90));
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean u) {
                speedLabel.setText((p + 20) + "%");
                if (u) prefs.edit().putInt("speed", p).apply();
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        speedLabel.setText((speed.getProgress() + 20) + "%");
        root.addView(speed);

        root.addView(section(s("СТИЛЬ", "STYLE")));
        Spinner styles = new Spinner(this);
        String[] options = english
                ? new String[]{"iOS Zoom", "Soft Scale", "Fade + Zoom"}
                : new String[]{"iOS Zoom", "Мягкое увеличение", "Появление + Zoom"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
        styles.setAdapter(adapter);
        styles.setSelection(prefs.getInt("style", 0));
        styles.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                prefs.edit().putInt("style", pos).apply();
            }
            public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        root.addView(styles);

        root.addView(section(s("СОСТОЯНИЕ МОДУЛЯ", "MODULE STATUS")));
        TextView status = text(s("Ожидает подключения к движку анимаций. Сейчас доступна безопасная базовая сборка: системные процессы не перехватываются.",
                "Waiting for the animation engine. This safe bootstrap build does not hook system processes."), 13, false);
        status.setTextColor(0xFFFFD28A);
        root.addView(status);

        root.addView(section(s("ДИАГНОСТИКА", "DIAGNOSTICS")));
        Button copy = new Button(this);
        copy.setText(s("Скопировать код состояния", "Copy status code"));
        copy.setOnClickListener(v -> {
            String code = "IMOTION-BOOTSTRAP-001 | API=102 | system_hooks=disabled | enabled="
                    + prefs.getBoolean("enabled", false);
            ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("iMotion status", code));
            Toast.makeText(this, s("Код скопирован", "Status code copied"), Toast.LENGTH_SHORT).show();
        });
        root.addView(copy);
        TextView foot = text(s("Настройки сохраняются на устройстве. Переключатель пока не активирует системные переходы — для этого нужен отдельный проверенный движок под прошивку Samsung.",
                "Settings are stored locally. The toggle does not yet activate system transitions; a Samsung-specific, verified hook engine is still required."), 12, false);
        foot.setTextColor(0xFF9294A1);
        root.addView(foot);
    }

    private TextView section(String title) {
        TextView t = text(title, 12, true);
        t.setTextColor(0xFF9EA4FF);
        t.setPadding(0, dp(22), 0, dp(8));
        return t;
    }
}
