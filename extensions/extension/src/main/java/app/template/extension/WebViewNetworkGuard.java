package app.template.extension;

import android.webkit.ServiceWorkerController;
import android.webkit.WebView;
import android.webkit.WebSettings;
import java.util.WeakHashMap;

/** Keep network disabled until both the process guard and proxy override are active. */
public final class WebViewNetworkGuard {
 private WebViewNetworkGuard() {}
 private static final WeakHashMap<WebSettings,WebViewRef> pending=new WeakHashMap<>();
 private static boolean requested,ready;
 private static final class WebViewRef extends java.lang.ref.WeakReference<WebView> {
  WebViewRef(WebView v){super(v);}
 }
 private static synchronized void applied(){
  ready=true;
  for(WebViewRef ref:pending.values()){
   WebView view=ref.get();
   if(view!=null)view.post(()->enable(view));
  }
 }
 private static synchronized void enable(WebView view){
  try {
   WebSettings s=view.getSettings();
   if(ready && pending.remove(s)!=null && GuardBootstrap.webRedirectReady())s.setBlockNetworkLoads(false);
  }catch(RuntimeException ignored){}
 }
 public static synchronized void disable(WebView view) {
  WebSettings s=view.getSettings();
  s.setBlockNetworkLoads(true);
  ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setBlockNetworkLoads(true);
  if(!GuardBootstrap.webRedirectReady())return;
  pending.put(s,new WebViewRef(view));
  if(ready){enable(view);return;}
  if(requested)return;
  requested=true;
  try {ExperimentalWebProxy.install(WebViewNetworkGuard::applied);}
  catch(Throwable ignored){pending.clear();}
 }
 public static synchronized void enforce(WebSettings settings, boolean block) {
  if(block)pending.remove(settings);
  settings.setBlockNetworkLoads(block||!ready||!GuardBootstrap.webRedirectReady());
 }
}
