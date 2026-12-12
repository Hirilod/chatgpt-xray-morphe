package app.template.extension;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Process;
import java.io.File;
import java.io.IOException;
import java.io.FileDescriptor;
import android.system.Os;

/** Experimental offline-only guard. NOT an audited fail-closed boundary. */
public final class GuardBootstrap {
 private GuardBootstrap() {}
 public static String applicationName(String original) {
  String process=Application.getProcessName();
  if(process==null)throw new IllegalStateException();
  return process.endsWith(":xray") ? "android.app.Application" : original;
 }
 private static LocalSocket control;
 private static LocalSocket webControl;
 private static Context owner;
 private static final android.content.ServiceConnection connection=new android.content.ServiceConnection(){
  public void onServiceConnected(android.content.ComponentName name, android.os.IBinder binder) {}
  public void onServiceDisconnected(android.content.ComponentName name){stop();}
  public void onBindingDied(android.content.ComponentName name){stop();}
 };
 static synchronized boolean command(int op){
  if(control==null||owner==null)return false;
  try{
   control.getOutputStream().write(op);
   return control.getInputStream().read()==1;
  }catch(IOException ignored){return false;}
 }
 public static boolean hasBroker(){return owner!=null && control!=null;}
 public static void stop(){
  Context c=owner;
  owner=null;
  if(c!=null)c.unbindService(connection);
 }
 static String brokerName(Context c){return c.getPackageName()+".xraybroker";}
 public static boolean webRedirectReady() { return webControl != null; }
 private static native boolean isUnixStream(FileDescriptor fd);
 static synchronized FileDescriptor takeChannel() throws IOException {
  if(control==null)throw new IOException("Xray control unavailable");
  control.getOutputStream().write(1);control.getOutputStream().flush();
  if(control.getInputStream().read()!=1)throw new IOException("Xray control closed");
  FileDescriptor[] fds=control.getAncillaryFileDescriptors();
  if(fds==null||fds.length!=1){if(fds!=null)for(FileDescriptor fd:fds)try{Os.close(fd);}catch(Exception ignored){}throw new IOException("Invalid channel count");}
  if(!isUnixStream(fds[0])){try{Os.close(fds[0]);}catch(Exception ignored){}throw new IOException("Invalid channel type");}
  return fds[0];
 }
 private static native int installStrictGuard();
 private static native int shutdownIpSockets();
 public static void start(Context context) {
  String process=Application.getProcessName();
  if(process==null) throw new IllegalStateException("Cannot identify app process");
  if(process.endsWith(":xray")) return;
  // Test prototype: establish the authenticated control channel before seccomp.
  if(process.equals(context.getPackageName())) {
   try {
    Context binding=context.createConfigurationContext(new android.content.res.Configuration());
    if(!binding.bindService(new Intent(context,XrayService.class),connection,Context.BIND_AUTO_CREATE))throw new IOException();
    owner=binding;
    int expectedUid=Process.myUid();
    long deadline=android.os.SystemClock.elapsedRealtime()+3500;
    while(control==null && android.os.SystemClock.elapsedRealtime()<deadline) {
     LocalSocket channel=new LocalSocket();
     try {channel.connect(new LocalSocketAddress(brokerName(context)));
      if(channel.getPeerCredentials().getUid()!=expectedUid)throw new IOException("Untrusted broker");
      channel.setSoTimeout(5000);control=channel;
      try {
       LocalSocket web = new LocalSocket();
       web.connect(new LocalSocketAddress(brokerName(context)));
       if(web.getPeerCredentials().getUid()!=expectedUid) { web.close(); throw new IOException("Untrusted WebView broker"); }
       web.setSoTimeout(5000);if(com.bytedance.android.bytehook.ByteHook.init()!=0 || ExperimentalWebNative.start(web.getFileDescriptor())!=0) { web.close(); throw new IOException("WebView hook unavailable"); }
       webControl=web;
      } catch(Throwable ignored) { android.util.Log.i("ChatGPTXrayPrototype","WEBVIEW_REDIRECT_UNAVAILABLE"); }
     } catch(IOException e) {try{channel.close();}catch(IOException ignored){} android.os.SystemClock.sleep(100);}
    }
    if(control==null)stop();
   } catch(Exception e) { android.util.Log.i("ChatGPTXrayPrototype","BROKER_SETUP_FAILED: "+e.getClass().getSimpleName()); }
  }
  System.loadLibrary("guardtest");
  if(installStrictGuard()!=0) throw new IllegalStateException("Network guard failed");
  if(shutdownIpSockets()<0) throw new IllegalStateException("Socket inspection failed");
  android.util.Log.i("ChatGPTXrayPrototype","EXPERIMENTAL_GUARD_INSTALLED");
 }
}


