package app.template.extension;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** Local configuration importer. Credentials remain in app-private storage. */
public final class XrayConfigActivity extends Activity {
 private static final int PICK_CONFIG=841;
 private static final int EXPORT_LOG=842;
 private TextView status;
 private LinearLayout layout;
 private int fg,muted,card;
 private boolean busy;
 private boolean updatingSwitches;
 private android.widget.Switch xraySwitch,diagnosticSwitch;
 private volatile int currentMode=-1;
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String t,int size,int color){
  TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);
  v.setPadding(dp(18),dp(13),dp(18),dp(13));v.setGravity(android.view.Gravity.CENTER_VERTICAL);
  return v;
 }
 private LinearLayout section(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
  bg.setColor(card);bg.setCornerRadius(dp(20));box.setBackground(bg);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(16);
  layout.addView(box,lp);return box;
 }
 private void row(LinearLayout group,String name,int color,Runnable click){
  LinearLayout line=new LinearLayout(this);line.setGravity(android.view.Gravity.CENTER_VERTICAL);
  TextView text=label(name,16,color);line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
  TextView arrow=label("›",23,muted);arrow.setImportantForAccessibility(2);line.addView(arrow);
  android.util.TypedValue value=new android.util.TypedValue();
  if(getTheme().resolveAttribute(android.R.attr.selectableItemBackground,value,true))line.setBackgroundResource(value.resourceId);
  line.setMinimumHeight(dp(54));line.setFocusable(true);line.setOnClickListener(v->{if(!busy)click.run();});
  group.addView(line);
 }
 private android.widget.Switch toggle(LinearLayout group,String title){
  LinearLayout line=new LinearLayout(this);line.setGravity(android.view.Gravity.CENTER_VERTICAL);
  TextView text=label(title,16,fg);line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
  android.widget.Switch control=new android.widget.Switch(this);
  control.setContentDescription(title);
  LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,-2);params.setMargins(dp(8),0,dp(18),0);
  line.addView(control,params);line.setMinimumHeight(dp(54));group.addView(line);return control;
 }
 private void syncSwitches(){
  updatingSwitches=true;
  if(xraySwitch!=null){xraySwitch.setChecked(currentMode==1);xraySwitch.setEnabled(!busy && currentMode>=0);}
  if(diagnosticSwitch!=null){diagnosticSwitch.setChecked(DiagnosticLog.enabled(this));diagnosticSwitch.setEnabled(!busy);}
  updatingSwitches=false;
 }
 private void work(String progress,java.util.concurrent.Callable<String> run){
  if(busy)return;
  busy=true;syncSwitches();status.setText(progress);
  new Thread(()->{
   String result;
   try{result=run.call();}catch(Exception e){result="Не удалось применить настройки";}
   currentMode=GuardBootstrap.command(4);
   String message=result;
   runOnUiThread(()->{busy=false;if(!isDestroyed()){status.setText(message);syncSwitches();}});
  }).start();
 }
 private String mode(){
  currentMode=GuardBootstrap.command(4);
  switch(currentMode){
   case 1:return "Xray запущен";
   case 2:return "Прямое HTTPS-соединение. Для Xray выберите профиль или подключите сохранённый.";
   case 0:return "Сеть заблокирована. Проверьте профиль Xray.";
   default:return "Сетевой сервис недоступен";
  }
 }
 private String activate(){
  return GuardBootstrap.command(3)==1?check():mode();
 }
 private String check(){
  java.util.concurrent.FutureTask<String> original=new java.util.concurrent.FutureTask<>(()->probe(true));
  new Thread(original).start();
  String adapter=probe(false);
  String app;
  try{app=original.get(25,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception failed){app="нет ответа";}
  return mode()+"\nChatGPT (OkHttp) — "+app+"\nURLConnection — "+adapter;
 }
 private void reconnect(){
  work("Подключение…",this::activate);
 }
 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  boolean dark=(getResources().getConfiguration().uiMode&48)==32;
  fg=dark?0xfff5f5f5:0xff171717;
  muted=dark?0xffaaaaaa:0xff656565;
  card=dark?0xff212121:0xffffffff;
  android.widget.ScrollView scroll=new android.widget.ScrollView(this);
  scroll.setBackgroundColor(dark?0xff000000:0xfff5f5f5);
  scroll.setOnApplyWindowInsetsListener((v,i)->{
   android.graphics.Insets in=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
   v.setPadding(in.left,in.top,in.right,in.bottom);return i;
  });
  layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(16),dp(8),dp(16),dp(12));
  LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);
  TextView back=label("←",24,fg);back.setContentDescription("Назад");back.setOnClickListener(v->finish());header.addView(back);
  TextView title=label("Xray",20,fg);title.setTypeface(null,1);header.addView(title);layout.addView(header);
  status=label("",15,muted);layout.addView(status);
  LinearLayout network=section();
  xraySwitch=toggle(network,"Xray");
  xraySwitch.setEnabled(false);
  xraySwitch.setOnCheckedChangeListener((button,checked)->{
   if(updatingSwitches||busy)return;
   work(checked?"Подключение…":"Остановка…",()->{
    if(checked){if(!new File(getFilesDir(),"xray/config.json").isFile())return "Сначала добавьте конфигурацию Xray";return activate();}
    return GuardBootstrap.command(2)==1?"Xray выключен. HTTPS подключается напрямую.":"Не удалось отключить Xray";
   });
  });
  row(network,"Проверить соединение",fg,()->work("Проверка chatgpt.com…",this::check));
  row(network,"Переподключить",fg,this::reconnect);
  if(DiagnosticLog.available(this)){
  layout.addView(label("Диагностика (временно)",14,muted));
  LinearLayout diagnostics=section();
  diagnosticSwitch=toggle(diagnostics,"Записывать диагностику");
  diagnosticSwitch.setChecked(DiagnosticLog.enabled(this));
  diagnosticSwitch.setOnCheckedChangeListener((button,checked)->{
   if(updatingSwitches||busy)return;
   work(checked?"Включение диагностики…":"Выключение диагностики…",()->{
    File marker=new File(getFilesDir(),"xray-diagnostics.enabled");
    if(checked){if(!marker.exists()&&!marker.createNewFile())return "Не удалось включить диагностику";DiagnosticLog.event(this,"diagnostics.enabled",null);return "Диагностика включена";}
    DiagnosticLog.event(this,"diagnostics.disabled",null);
    return !marker.exists()||marker.delete()?"Диагностика выключена":"Не удалось выключить диагностику";
   });
  });
  row(diagnostics,"Сохранить журнал",fg,()->{Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("text/plain");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"chatgpt-xray-diagnostics.txt");startActivityForResult(intent,EXPORT_LOG);});
  row(diagnostics,"Очистить журнал",fg,()->work("Очистка…",()->{DiagnosticLog.file(this).delete();return "Журнал очищен";}));
  }
  layout.addView(label("Профиль",14,muted));
  LinearLayout profile=section();
  row(profile,"Ввести конфигурацию JSON",fg,()->{
   android.widget.EditText editor=new android.widget.EditText(this);
   editor.setSingleLine(false);editor.setMinLines(6);editor.setMaxLines(15);
   editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
   editor.setHint("Вставьте JSON конфигурации");
   editor.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
   new android.app.AlertDialog.Builder(this).setTitle("Конфигурация Xray").setView(editor)
    .setNegativeButton("Отмена",null).setPositiveButton("Сохранить",(dialog,which)->{
     byte[] content=editor.getText().toString().getBytes(StandardCharsets.UTF_8);
     editor.setText("");
     work("Применение профиля…",()->saveConfig(content));
    }).show();
  });
  row(profile,"Выбрать файл JSON",fg,()->{
   Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);
   startActivityForResult(i,PICK_CONFIG);
  });
  row(profile,"Удалить профиль",dark?0xffff7777:0xffbf2828,()->new android.app.AlertDialog.Builder(this)
   .setTitle("Удалить профиль Xray?").setMessage("Соединения будут закрыты. HTTPS будет подключаться напрямую.")
   .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(dialog,id)->work("Удаление…",()->{
    if(GuardBootstrap.command(2)!=1)return "Не удалось остановить Xray";
    android.util.AtomicFile f=new android.util.AtomicFile(new File(getFilesDir(),"xray/config.json"));
    f.delete();return f.getBaseFile().exists()?"Не удалось удалить профиль":"Профиль удалён. HTTPS подключается напрямую.";
   })).show());
  layout.addView(label("Профиль VLESS + REALITY хранится в приложении. Новый файл применяется автоматически. Внешний браузер использует свои настройки сети.",14,muted));
  scroll.addView(layout);setContentView(scroll);
  work("Проверка профиля…",this::mode);
 }
 private String probe(boolean original){
  try{
   java.net.URL url=new java.net.URL("https://chatgpt.com/");
   java.net.HttpURLConnection c=original?UrlConnectionBridge.open(url):(java.net.HttpURLConnection)StrictUrlConnectionBridge.open(url);
   try {
    c.setUseCaches(false);
    c.setConnectTimeout(12000);
    c.setReadTimeout(15000);
    c.setInstanceFollowRedirects(false);
    c.setRequestProperty("Connection","close");
    int code=c.getResponseCode();
    DiagnosticLog.event(this,(original?"probe.okhttp.http.":"probe.urlconnection.http.")+code,null);
    return code>=100?"HTTPS "+code:"нет ответа";
   }finally{c.disconnect();}
  }catch(Exception e){DiagnosticLog.event(this,original?"probe.okhttp.failed":"probe.urlconnection.failed",e);return "нет соединения";}
 }
 @Override protected void onActivityResult(int request,int result,Intent data) {
  super.onActivityResult(request,result,data);
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  if(request==EXPORT_LOG){
   work("Сохранение журнала…",()->{
    try(InputStream input=new java.io.FileInputStream(DiagnosticLog.file(this));java.io.OutputStream output=getContentResolver().openOutputStream(data.getData())){
     if(output==null)throw new java.io.IOException();byte[] buffer=new byte[8192];int count;while((count=input.read(buffer))!=-1)output.write(buffer,0,count);
     return "Журнал сохранён";
    }catch(Exception failure){return "Не удалось сохранить журнал";}
   });return;
  }
  if(request!=PICK_CONFIG)return;
  work("Применение профиля…",()->{
  try {
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();
   try(InputStream input=new android.os.ParcelFileDescriptor.AutoCloseInputStream(ContentDescriptorGuard.openFileDescriptor(getContentResolver(),data.getData(),"r"))) {
    if(input==null)throw new IllegalArgumentException();byte[] buffer=new byte[4096];int n;
    while((n=input.read(buffer))!=-1){if(bytes.size()+n>262144)throw new IllegalArgumentException();bytes.write(buffer,0,n);}
   }
   return saveConfig(bytes.toByteArray());
  }catch(Exception e){return "Не удалось импортировать профиль. Проверьте файл JSON.";}
  });
 }
 private String saveConfig(byte[] content){
  try {
   if(content.length>262144)throw new IllegalArgumentException();
   JSONObject cfg=new JSONObject(new String(content,StandardCharsets.UTF_8));cfg.getJSONObject("routing").getJSONArray("rules");
   JSONArray inputs=cfg.getJSONArray("inbounds");if(inputs.length()!=1||!"socks".equals(inputs.getJSONObject(0).optString("protocol"))||!"127.0.0.1".equals(inputs.getJSONObject(0).optString("listen")))throw new IllegalArgumentException();
   JSONArray outs=cfg.getJSONArray("outbounds");int proxy=0,reject=0;
   for(int i=0;i<outs.length();i++){String p=outs.getJSONObject(i).optString("protocol");if("vless".equals(p)){if(!"reality".equals(outs.getJSONObject(i).getJSONObject("streamSettings").getString("security")))throw new IllegalArgumentException();proxy++;}else if("blackhole".equals(p))reject++;else throw new IllegalArgumentException();}
   if(proxy!=1||reject<1)throw new IllegalArgumentException();
   File dir=new File(getFilesDir(),"xray");if(!dir.isDirectory()&&!dir.mkdir())throw new IllegalStateException();
   android.util.AtomicFile file=new android.util.AtomicFile(new File(dir,"config.json"));FileOutputStream out=file.startWrite();
   try {out.write(content);file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}
   return activate();
  }catch(Exception e){return "Не удалось импортировать профиль. Проверьте файл JSON.";}
 }
}
