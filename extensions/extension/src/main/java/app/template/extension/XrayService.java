package app.template.extension;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.ParcelFileDescriptor;
import android.system.Os;
import java.io.FileDescriptor;
import org.json.JSONObject;
import go.Seq;
import libXray.LibXray;

/** Experimental internal host. No exported controls or automatic startup. */
public final class XrayService extends Service {
    private volatile boolean running;
    private volatile LocalServerSocket broker;
    private final ExecutorService workers = Executors.newCachedThreadPool();

    private static final class Route {
        final int port;
        final byte[] auth;
        final java.util.Set<String> allowed;
        Route(int port,byte[] auth,java.util.Set<String> allowed){this.port=port;this.auth=auth;this.allowed=allowed;}
    }
    // Mirror only the exact allow-list + catch-all block profile. Other rule sets stay with Xray.
    private static java.util.Set<String> permitted(JSONObject config)throws Exception {
        org.json.JSONArray rules=config.getJSONObject("routing").getJSONArray("rules");
        if(rules.length()!=2)return null;
        JSONObject allow=rules.getJSONObject(0),block=rules.getJSONObject(1);
        org.json.JSONArray outs=config.getJSONArray("outbounds");
        if(outs.length()!=2||!"vless".equals(outs.getJSONObject(0).getString("protocol"))||
           !outs.getJSONObject(0).getString("tag").equals(allow.optString("outboundTag"))||
           !outs.getJSONObject(1).getString("tag").equals(block.optString("outboundTag"))||
           !block.optString("network").contains("tcp")||block.length()!=3||allow.length()!=3)return null;
        org.json.JSONArray names=allow.optJSONArray("domain");
        if(names==null)return null;
        java.util.Set<String> result=new java.util.HashSet<>();
        for(int i=0;i<names.length();i++){
            String name=names.getString(i);
            if(!name.startsWith("full:"))return null;
            result.add(name.substring(5).toLowerCase(java.util.Locale.ROOT));
        }
        return result;
    }
    private volatile Route route;
    private final java.util.Set<Socket> active=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private boolean coreStarted;
    private synchronized boolean reload(boolean enable){
        DiagnosticLog.event(this,enable?"reload.xray.begin":"reload.direct.begin",null);
        route=null;
        for(Socket s:active)try{s.close();}catch(IOException ignored){}
        try {
            if(coreStarted){
                JSONObject reply=new JSONObject(LibXray.invoke(new JSONObject().put("apiVersion",3).put("method","stopXray").toString()));
                if(!reply.optBoolean("success",false))return false;
                coreStarted=false;
            }
            if(!enable){route=new Route(-1,null,null);DiagnosticLog.event(this,"reload.direct.ready",null);return true;}
            File config = new File(getFilesDir(), "xray/config.json");
            if (!config.isFile() || config.length() > 262144) throw new IOException("configuration unavailable");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (FileInputStream in = new FileInputStream(config)) {
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > 262144) throw new IllegalStateException();
                    bytes.write(buffer, 0, n);
                }
            }
            JSONObject inputConfig = new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
            JSONObject parsed = new JSONObject();
            parsed.put("inbounds",inputConfig.getJSONArray("inbounds"));
            parsed.put("outbounds",inputConfig.getJSONArray("outbounds"));
            parsed.put("routing",inputConfig.getJSONObject("routing"));
            parsed.put("log", new JSONObject().put("loglevel", "none"));
            org.json.JSONArray outbounds = parsed.getJSONArray("outbounds");
            int proxyCount = 0, rejectCount = 0;
            for (int i = 0; i < outbounds.length(); i++) {
                String protocol = outbounds.getJSONObject(i).optString("protocol");
                if ("vless".equals(protocol)) {
                    JSONObject stream=outbounds.getJSONObject(i).getJSONObject("streamSettings");
                    if(!"reality".equals(stream.optString("security")))throw new IOException();
                    proxyCount++;
                }
                else if ("blackhole".equals(protocol)) rejectCount++;
                else throw new IOException("unsupported outbound");
            }
            if (proxyCount != 1 || rejectCount < 1) throw new IOException("invalid outbounds");
            org.json.JSONArray inbounds = parsed.getJSONArray("inbounds");
            if (inbounds.length() != 1) throw new IOException("invalid inbound count");
            JSONObject inbound = inbounds.getJSONObject(0);
            if (!"127.0.0.1".equals(inbound.optString("listen")) || !"socks".equals(inbound.optString("protocol"))) throw new IOException("invalid inbound");
            int port;
            try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) { port = free.getLocalPort(); }
            inbound = new JSONObject().put("listen","127.0.0.1").put("port",port);
            parsed.put("inbounds",new org.json.JSONArray().put(inbound));
            byte[] random = new byte[32];
            new java.security.SecureRandom().nextBytes(random);
            String password = android.util.Base64.encodeToString(random, android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
            inbound.put("protocol", "http");
            inbound.put("settings", new JSONObject().put("users", new org.json.JSONArray().put(new JSONObject().put("user", "local").put("pass", password))));
            final byte[] auth = ("Proxy-Authorization: Basic " + android.util.Base64.encodeToString(("local:" + password).getBytes(StandardCharsets.UTF_8), android.util.Base64.NO_WRAP) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII);
            Seq.setContext(getApplicationContext());
            JSONObject payload = new JSONObject().put("xrayJson", parsed.toString());
            JSONObject request = new JSONObject().put("apiVersion", 3).put("method", "runXray").put("payload", payload);
            JSONObject response = new JSONObject(LibXray.invoke(request.toString()));
            if (!response.optBoolean("success", false)) throw new IOException("core start failed");
            coreStarted = true;
            DiagnosticLog.event(this,"xray.core.started",null);
            try (Socket probe = new Socket("127.0.0.1", port)) {
                probe.setSoTimeout(5000);
                probe.getOutputStream().write("CONNECT example.invalid:443 HTTP/1.1\r\nHost: example.invalid:443\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                probe.getOutputStream().flush();
                String status = new java.io.BufferedReader(new java.io.InputStreamReader(probe.getInputStream(), StandardCharsets.US_ASCII)).readLine();
                if (status == null || !status.contains(" 407 ")) throw new IOException("proxy authentication unavailable");
            }
            DiagnosticLog.event(this,"xray.proxy.ready",null);
            route=new Route(port,auth,permitted(parsed));
            return true;
        }catch(Throwable failure){DiagnosticLog.event(this,"reload.failed",failure);return false;}
    }
    private boolean profileExists(){
        return new File(getFilesDir(),"xray/config.json").exists();
    }
    private synchronized int command(int operation){
        if(operation==4)return route==null?0:route.port==-1?2:1;
        boolean enable=operation==3 && profileExists();
        if(!enable && operation==3 && route!=null && route.port==-1)return 2;
        if(enable && !getSharedPreferences("xray_mode",0).edit().putBoolean("direct",false).commit()){
            route=null;
            for(Socket socket:active)try{socket.close();}catch(IOException ignored){}
            return 0;
        }
        if(!reload(enable))return 0;
        if(operation==2 && !getSharedPreferences("xray_mode",0).edit().putBoolean("direct",true).commit())return 0;
        return operation==3&&!enable?2:1;
    }
    private void startCore(){
        try{
            if(getApplication().getClass()!=android.app.Application.class)return;
            broker=new LocalServerSocket(GuardBootstrap.brokerName(this));
            reload(HttpsTunnel.useXray(profileExists(),getSharedPreferences("xray_mode",0).getBoolean("direct",false)));
            while(running){
                LocalSocket client=broker.accept();
                if(client.getPeerCredentials().getUid()!=getApplicationInfo().uid){client.close();continue;}
                workers.execute(()->control(client));
            }
        }catch(IOException ignored){}finally{running=false;}
    }

    private final java.util.concurrent.Semaphore capacity=new java.util.concurrent.Semaphore(48);
    private void control(LocalSocket client) {
        try (LocalSocket c=client) {
            while(running) {
                int op=c.getInputStream().read();
                if(op==2||op==3||op==4){
                    c.getOutputStream().write(command(op));
                    continue;
                }
                if(op!=1)return;
                Route current=route;
                if(current==null){DiagnosticLog.event(this,"channel.no_route",null);c.getOutputStream().write(0);continue;}
                if(!capacity.tryAcquire()){DiagnosticLog.event(this,"channel.capacity",null);c.getOutputStream().write(0);continue;}
                boolean sent=false;
                ParcelFileDescriptor[] pair=null;
                try {
                    pair=ParcelFileDescriptor.createSocketPair();
                    c.setFileDescriptorsForSend(new FileDescriptor[]{pair[0].getFileDescriptor()});
                    c.getOutputStream().write(1);
                    final ParcelFileDescriptor endpoint=pair[1];
                    workers.execute(()->{try{forward(endpoint,current);}finally{capacity.release();}});
                    sent=true;
                } finally {
                    c.setFileDescriptorsForSend(null);
                    if(!sent)capacity.release();
                    if(pair!=null){
                        try{pair[0].close();}finally{if(!sent)pair[1].close();}
                    }
                }
            }
        } catch(Exception ignored) { }
    }
    private final java.util.concurrent.atomic.AtomicLong sequence=new java.util.concurrent.atomic.AtomicLong();
    private void forward(ParcelFileDescriptor side, Route current) {
        final long identifier=sequence.incrementAndGet();
        final String event="tunnel."+identifier+".";
        try (ParcelFileDescriptor owner=side; Socket proxy=new Socket(java.net.Proxy.NO_PROXY)) {
            active.add(proxy);
            FileDescriptor descriptor=owner.getFileDescriptor();
            try {
                if(current!=route)return;
                Os.setsockoptTimeval(descriptor,android.system.OsConstants.SOL_SOCKET,
                    android.system.OsConstants.SO_RCVTIMEO,android.system.StructTimeval.fromMillis(15000));
                FileInputStream input=new FileInputStream(descriptor);
                java.io.FileOutputStream output=new java.io.FileOutputStream(descriptor);
                DiagnosticLog.event(this,event+(current.port==-1?"direct.open":"xray.open"),null);
                if(!HttpsTunnel.open(input,output,proxy,current.port,current.auth,current.allowed)){DiagnosticLog.event(this,event+"denied",null);return;}
                DiagnosticLog.event(this,event+"proxy.socket.connected",null);
                Os.setsockoptTimeval(descriptor,android.system.OsConstants.SOL_SOCKET,
                    android.system.OsConstants.SO_RCVTIMEO,android.system.StructTimeval.fromMillis(0));
                if(current!=route)return;
                workers.execute(()->{
                    try {
                        HttpsTunnel.copy(input,proxy.getOutputStream());
                        DiagnosticLog.event(this,event+"client.eof",null);
                        proxy.shutdownOutput();
                    } catch(IOException failure){DiagnosticLog.event(this,event+"client.write.failed",failure);try{proxy.close();}catch(IOException ignored){}}
                });
                HttpsTunnel.copy(proxy.getInputStream(),output);
                DiagnosticLog.event(this,event+"proxy.eof",null);
            } finally {
                active.remove(proxy);
                try{Os.shutdown(descriptor,android.system.OsConstants.SHUT_RDWR);}catch(Exception ignored){}
            }
        } catch(Exception failure) { DiagnosticLog.event(this,event+"failed",failure); }
    }

    @Override public void onDestroy() {
        running = false;
        if (broker != null) try { broker.close(); } catch (IOException ignored) { }
        workers.shutdownNow();
        super.onDestroy();
        // Close all existing tunnels and the native runtime, including active workers.
        if (android.app.Application.getProcessName().equals(getPackageName()+":xray"))
            android.os.Process.killProcess(android.os.Process.myPid());
    }
    @Override public IBinder onBind(Intent intent) {
        if(!running){running=true;workers.execute(this::startCore);}
        return new android.os.Binder();
    }
}
