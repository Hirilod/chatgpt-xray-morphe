package app.template.extension;
import android.app.*;
import android.content.*;
import java.util.List;

public final class BridgeBootstrap {
 private static Context app;
 private static java.lang.ref.WeakReference<Activity> foreground=new java.lang.ref.WeakReference<>(null);
 private static android.view.View retryButton;
 private static final android.os.Handler screenHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private static Runnable screenWatcher;
 private static boolean containsNodeTitle(android.view.accessibility.AccessibilityNodeInfo node,String title,int depth){
  if(node==null||depth>40)return false;
  CharSequence text=node.getText();
  if(node.isVisibleToUser() && text!=null && title.contentEquals(text))return true;
  for(int index=0;index<node.getChildCount();index++)if(containsNodeTitle(node.getChild(index),title,depth+1))return true;
  return false;
 }
 private static boolean containsErrorTitle(android.view.View view,String title){
  if(view==retryButton||view.getVisibility()!=android.view.View.VISIBLE)return false;
  android.view.accessibility.AccessibilityNodeProvider provider=view.getAccessibilityNodeProvider();
  if(provider!=null){
   java.util.List<android.view.accessibility.AccessibilityNodeInfo> nodes=provider.findAccessibilityNodeInfosByText(title,android.view.View.NO_ID);
   if(containsNodeTitle(provider.createAccessibilityNodeInfo(android.view.View.NO_ID),title,0))return true;
   if(nodes!=null)for(android.view.accessibility.AccessibilityNodeInfo node:nodes){
    CharSequence text=node.getText();
    if(node.isVisibleToUser() && text!=null && title.contentEquals(text))return true;
   }
  }
  if(view instanceof android.view.ViewGroup){
   android.view.ViewGroup group=(android.view.ViewGroup)view;
   for(int index=0;index<group.getChildCount();index++)if(containsErrorTitle(group.getChildAt(index),title))return true;
  }
  return false;
 }
 public static void certificateScreen(){
  Activity activity=foreground.get();
  if(activity==null)return;
  activity.runOnUiThread(()->{
   if(activity.isFinishing()||screenWatcher!=null)return;
   int identifier=activity.getResources().getIdentifier("f92","string",activity.getPackageName());
   if(identifier==0)return;
   String title=activity.getString(identifier);
   screenWatcher=new Runnable(){
    int missing=0;
    public void run(){
     if(foreground.get()!=activity||activity.isFinishing()){removeRetry();return;}
     boolean visible;
     try{visible=containsErrorTitle(activity.getWindow().getDecorView(),title);}
     catch(RuntimeException failure){DiagnosticLog.event(activity,"retry.screen_check.failed",failure);removeRetry();return;}
     if(visible){missing=0;if(retryButton==null)showRetry(activity);}
     else {removeRetryView();missing++;}
     if(missing<20)screenHandler.postDelayed(this,250);else screenWatcher=null;
    }
   };
   screenHandler.post(screenWatcher);
  });
 }
 private static void showRetry(Activity activity){
  android.widget.TextView button=new android.widget.TextView(activity);
  button.setText("Переподключить и открыть заново");
  button.setTextSize(16);
  boolean dark=(activity.getResources().getConfiguration().uiMode&48)==32;
  button.setTextColor(dark?android.graphics.Color.WHITE:android.graphics.Color.BLACK);
  button.setGravity(android.view.Gravity.CENTER);
  button.setContentDescription("Переподключить и открыть заново");
  float density=activity.getResources().getDisplayMetrics().density;
  android.widget.FrameLayout.LayoutParams params=new android.widget.FrameLayout.LayoutParams(-1,(int)(52*density),android.view.Gravity.BOTTOM);
  params.setMargins((int)(24*density),0,(int)(24*density),(int)(64*density));
  button.setOnClickListener(view->{
   button.setEnabled(false);button.setText("Подключение…");
   new Thread(()->{
    int result=GuardBootstrap.command(3);
    activity.runOnUiThread(()->{
     if(activity.isFinishing())return;
     if(result!=1 && result!=2){button.setEnabled(true);button.setText("Не удалось подключиться — повторить");return;}
     Intent launch=activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
     if(launch==null){button.setEnabled(true);button.setText("Не удалось открыть приложение");return;}
     launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
     activity.startActivity(launch);
     activity.finish();
    });
   }).start();
  });
  activity.addContentView(button,params);retryButton=button;
 }
 private static void removeRetryView(){
  if(retryButton!=null){android.view.ViewParent parent=retryButton.getParent();if(parent instanceof android.view.ViewGroup)((android.view.ViewGroup)parent).removeView(retryButton);retryButton=null;}
 }
 private static void removeRetry(){
  if(screenWatcher!=null)screenHandler.removeCallbacks(screenWatcher);
  screenWatcher=null;removeRetryView();
 }
 private static final String KEY="local_xray_settings";
 public static void start(Context c){
  if(!c.getPackageName().equals(Application.getProcessName()))return;
  app=c;
  DiagnosticLog.installCrashHandler(c.getApplicationContext());
  if(c.getApplicationContext() instanceof Application){
   ((Application)c.getApplicationContext()).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
    public void onActivityCreated(Activity a,android.os.Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityResumed(Activity a){foreground=new java.lang.ref.WeakReference<>(a);DiagnosticLog.event(a,"app.activity.resumed",null);}
    public void onActivityPaused(Activity a){removeRetry();foreground.clear();DiagnosticLog.event(a,"app.activity.paused",null);}
    public void onActivityStopped(Activity a){DiagnosticLog.event(a,"app.activity.stopped",null);}
    public void onActivitySaveInstanceState(Activity a,android.os.Bundle b){}
    public void onActivityDestroyed(Activity a){}
   });
  }
 }
 @SuppressWarnings("unchecked")
 public static void insert(Object items,String key){
  if(!"general_settings".equals(key)||app==null)return;
  try{
   int label=app.getResources().getIdentifier("local_xray_title","string",app.getPackageName());
   if(label==0)return;
   Object icon=Class.forName("r940").getField("c").get(null);
   Object click=Class.forName("zat0").getConstructor(String.class).newInstance(KEY);
   Object row=Class.forName("hct0").getConstructors()[0].newInstance(KEY,icon,label,null,click,0,false);
   ((List<Object>)items).add(row);
  }catch(ReflectiveOperationException | RuntimeException failure){DiagnosticLog.event(app,"settings.insert.failed",failure);}
 }
 public static boolean handleSettingsClick(Object callback){
  if(callback==null||app==null)return false;
  try{
   if(callback.getClass().getField("a").getByte(callback)!=14)return false;
   Object item=callback.getClass().getField("c").get(callback);
   if(item==null||!"hct0".equals(item.getClass().getName())||!KEY.equals(item.getClass().getField("a").get(item)))return false;
   app.startActivity(new Intent(app,XrayConfigActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   return true;
  }catch(ReflectiveOperationException | RuntimeException failure){DiagnosticLog.event(app,"settings.click.failed",failure);return false;}
 }
 public static boolean handle(Object event){
  if(event==null||!"zat0".equals(event.getClass().getName())||app==null)return false;
  try{
   if(!KEY.equals(event.getClass().getField("a").get(event)))return false;
   app.startActivity(new Intent(app,XrayConfigActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   return true;
  }catch(ReflectiveOperationException ignored){return false;}
 }

 private static Object guestClick,guestTitle;
 private static Object callback(Class<?> type,java.lang.reflect.InvocationHandler body){
  return java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},(proxy,method,args)->{
   switch(method.getName()){
    case "equals":return proxy==args[0];
    case "hashCode":return System.identityHashCode(proxy);
    case "toString":return KEY;
    default:return body.invoke(proxy,method,args);
   }
  });
 }
 public static void guest(Object list,String key,boolean flag,Object leading,Object item){
  if(app==null||item==null||!"jhn".equals(item.getClass().getName()))return;
  try{
   if(item.getClass().getField("a").getInt(item)!=640374536)return;
   if(guestTitle==null){
    int label=app.getResources().getIdentifier("local_xray_title","string",app.getPackageName());
    if(label==0)return;
    Object unit=Class.forName("q111").getField("a").get(null);
    guestClick=callback(Class.forName("kotlin.jvm.functions.Function0"),(proxy,method,args)->{
     app.startActivity(new Intent(app,XrayConfigActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     return unit;
    });
    java.lang.reflect.Method render=Class.forName("ohq0").getMethod("S",Class.forName("mnv0"),int.class,Class.forName("esd0"),long.class,Class.forName("ltn"),int.class,int.class);
    Object empty=Class.forName("bsd0").getField("a").get(null);
    Object block=callback(Class.forName("kotlin.jvm.functions.Function3"),(proxy,method,args)->{
     render.invoke(null,args[0],label,empty,0L,args[1],((Integer)args[2])&14,30);
     return unit;
    });
    guestTitle=Class.forName("jhn").getConstructor(int.class,Object.class,boolean.class).newInstance(1642201321,block,false);
   }
   Class<?> fun=Class.forName("kotlin.jvm.functions.Function3");
   Object icon=Class.forName("kv61").getField("l").get(null);
   Object modifier=Class.forName("bsd0").getField("a").get(null);
   Object result=Class.forName("q111").getField("a").get(null);
   for(java.lang.reflect.Method m:Class.forName("ggt0").getMethods()){
    if(m.getName().equals("m")&&m.getParameterTypes().length==19){
     Object row=callback(fun,(proxy,method,args)->{
      m.invoke(args[0],guestClick,modifier,icon,null,null,null,null,null,false,false,false,null,null,null,guestTitle,args[1],384,24576,16378);
      return result;
     });
     Object slot=Class.forName("jhn").getConstructor(int.class,Object.class,boolean.class).newInstance(1642201322,row,true);
     list.getClass().getMethod("b",list.getClass(),String.class,boolean.class,fun,fun,int.class).invoke(null,list,KEY,false,null,slot,14);
     break;
    }
   }
  }catch(ReflectiveOperationException | RuntimeException failure){DiagnosticLog.event(app,"settings.guest.failed",failure);}
 }
}
