package app.imotion;

import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout root;
    private String lang = "ru";
    private final String[] langs = {"ru","en","de","fr","es"};
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private String t(String key) {
        String[][] rows = {
            {"iOS-inspired motion","Плавность в стиле iOS","iOS-Bewegungsstil","Animations façon iOS","Movimiento estilo iOS"},
            {"GENERAL","ОСНОВНЫЕ НАСТРОЙКИ","ALLGEMEIN","GÉNÉRAL","GENERAL"},
            {"Enable iMotion","Включить iMotion","iMotion aktivieren","Activer iMotion","Activar iMotion"},
            {"ANIMATION SPEED","СКОРОСТЬ АНИМАЦИИ","ANIMATIONSTEMPO","VITESSE D’ANIMATION","VELOCIDAD DE ANIMACIÓN"},
            {"STYLE","СТИЛЬ","STIL","STYLE","ESTILO"},
            {"iOS Zoom","iOS Zoom","iOS Zoom","Zoom iOS","Zoom iOS"},
            {"Soft Scale","Мягкое увеличение","Sanfte Skalierung","Zoom doux","Escala suave"},
            {"Fade + Zoom","Появление + Zoom","Einblenden + Zoom","Fondu + Zoom","Fundido + Zoom"},
            {"MODULE STATUS","СОСТОЯНИЕ МОДУЛЯ","MODULSTATUS","ÉTAT DU MODULE","ESTADO DEL MÓDULO"},
            {"Waiting for animation engine. System processes are not hooked in this safe preview build.","Ожидает подключения движка анимаций. В безопасной сборке системные процессы не перехватываются.","Wartet auf die Animations-Engine. In dieser sicheren Vorschau werden keine Systemprozesse abgefangen.","En attente du moteur d’animation. Cette version sûre n’intercepte aucun processus système.","Esperando el motor de animación. Esta versión segura no intercepta procesos del sistema."},
            {"DIAGNOSTICS","ДИАГНОСТИКА","DIAGNOSE","DIAGNOSTICS","DIAGNÓSTICO"},
            {"Copy status code","Скопировать код состояния","Statuscode kopieren","Copier le code d’état","Copiar código de estado"},
            {"Status code copied","Код скопирован","Statuscode kopiert","Code copié","Código copiado"},
            {"Settings are stored locally. The switch does not yet activate system transitions.","Настройки сохраняются локально. Переключатель пока не активирует системные переходы.","Einstellungen werden lokal gespeichert. Der Schalter aktiviert noch keine Systemanimationen.","Les réglages sont enregistrés localement. Le bouton n’active pas encore les transitions système.","Los ajustes se guardan localmente. El interruptor aún no activa las transiciones del sistema."}
        };
        String[] keys={"subtitle","general","enabled","speed","style","ios","soft","fade","status","warning","diagnostics","copy","copied","foot"};
        for(int i=0;i<keys.length;i++) if(keys[i].equals(key)) {
            int idx=java.util.Arrays.asList(langs).indexOf(lang);
            return rows[i][idx<0?0:idx];
        }
        return key;
    }
    private TextView label(String value,float size,boolean bold) {
        TextView v=new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(0xFFF3F3F7);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        v.setPadding(0,dp(7),0,dp(7)); return v;
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); prefs=getSharedPreferences("imotion",MODE_PRIVATE);
        lang=prefs.getString("language","ru"); buildUi();
    }
    private void buildUi() {
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(0xFF101116);
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(22),dp(24),dp(22),dp(28)); scroll.addView(root); setContentView(scroll);
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(label("iMotion",30,true),new LinearLayout.LayoutParams(0,-2,1));
        Button language=new Button(this); language.setText(lang.toUpperCase());
        language.setOnClickListener(v->{int i=(java.util.Arrays.asList(langs).indexOf(lang)+1)%langs.length;lang=langs[i];prefs.edit().putString("language",lang).apply();buildUi();});
        top.addView(language); root.addView(top);
        TextView sub=label(t("subtitle"),15,false);sub.setTextColor(0xFFB8B9C5);root.addView(sub);
        root.addView(section(t("general")));
        Switch enabled=new Switch(this);enabled.setText(t("enabled"));enabled.setTextColor(0xFFF3F3F7);enabled.setChecked(prefs.getBoolean("enabled",false));
        enabled.setPadding(0,dp(12),0,dp(12));enabled.setOnCheckedChangeListener((b,c)->prefs.edit().putBoolean("enabled",c).apply());root.addView(enabled);
        root.addView(section(t("speed")));TextView speedLabel=label("",14,false);root.addView(speedLabel);
        SeekBar speed=new SeekBar(this);speed.setMax(180);speed.setProgress(prefs.getInt("speed",90));
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean u){speedLabel.setText((p+20)+"%");if(u)prefs.edit().putInt("speed",p).apply();}
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
        });speedLabel.setText((speed.getProgress()+20)+"%");root.addView(speed);
        root.addView(section(t("style")));Spinner styles=new Spinner(this);
        String[] options={t("ios"),t("soft"),t("fade")};
        styles.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,options));
        styles.setSelection(prefs.getInt("style",0));styles.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){prefs.edit().putInt("style",pos).apply();}
            public void onNothingSelected(AdapterView<?> p){}
        });root.addView(styles);
        root.addView(section(t("status")));TextView status=label(t("warning"),13,false);status.setTextColor(0xFFFFD28A);root.addView(status);
        root.addView(section(t("diagnostics")));Button copy=new Button(this);copy.setText(t("copy"));
        copy.setOnClickListener(v->{String code="IMOTION-BOOTSTRAP-001 | API=102 | system_hooks=disabled | enabled="+prefs.getBoolean("enabled",false);
            ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("iMotion status",code));
            Toast.makeText(this,t("copied"),Toast.LENGTH_SHORT).show();});root.addView(copy);
        TextView foot=label(t("foot"),12,false);foot.setTextColor(0xFF9294A1);root.addView(foot);
    }
    private TextView section(String title){TextView v=label(title,12,true);v.setTextColor(0xFF9EA4FF);v.setPadding(0,dp(22),0,dp(8));return v;}
}
