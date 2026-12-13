package app.template.extension;
import android.app.*;
import android.content.*;
import java.util.List;

public final class BridgeBootstrap {
 private static Context app;
 private static final String KEY="local_xray_settings";
 public static void start(Context c){
  if(!c.getPackageName().equals(Application.getProcessName()))return;
  app=c;
  if(c.getApplicationContext() instanceof Application && DiagnosticLog.available(c)){
   ((Application)c.getApplicationContext()).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
    public void onActivityCreated(Activity a,android.os.Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityResumed(Activity a){DiagnosticLog.event(a,"app.activity.resumed",null);}
    public void onActivityPaused(Activity a){DiagnosticLog.event(a,"app.activity.paused",null);}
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
  }catch(ReflectiveOperationException ignored){}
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
  }catch(ReflectiveOperationException ignored){}
 }
}
