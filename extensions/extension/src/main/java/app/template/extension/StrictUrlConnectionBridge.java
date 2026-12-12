package app.template.extension;

import app.template.shaded.okhttp3.OkHttpClient;
import app.template.urladapter.ObsoleteUrlFactory;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/** Experimental Android URLConnection adapter using a private, isolated OkHttp. */
public final class StrictUrlConnectionBridge {
 private StrictUrlConnectionBridge() {}
 private static final OkHttpClient client=createClient();
 private static OkHttpClient createClient() {
  try {
   Proxy proxy=new Proxy(Proxy.Type.HTTP,new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),9));
   return new OkHttpClient.Builder().proxy(proxy).socketFactory(OkHttpBridge.protectedSocketFactory())
    .dns(host->{if(!"127.0.0.1".equals(host))throw new UnknownHostException("Direct DNS disabled");return Collections.singletonList(InetAddress.getByAddress(new byte[]{127,0,0,1}));})
    .connectTimeout(15,TimeUnit.SECONDS).readTimeout(20,TimeUnit.SECONDS).retryOnConnectionFailure(false)
    .addNetworkInterceptor(chain->{app.template.shaded.okhttp3.HttpUrl target=chain.request().url();if(!target.isHttps()||target.host().endsWith("."))throw new IOException("Unprotected target rejected");return chain.proceed(chain.request());})
    .build();
  }catch(Exception e){throw new IllegalStateException("Protected URL transport unavailable",e);}
 }
 public static URLConnection open(URL url) throws IOException {
  String scheme=url.getProtocol();
  if(!"https".equalsIgnoreCase(scheme)) {
   if("file".equalsIgnoreCase(scheme)||"content".equalsIgnoreCase(scheme))return url.openConnection();
   throw new IOException("Unsupported network scheme");
  }
  if(url.getHost().endsWith("."))throw new IOException("Unprotected target rejected");
  return new ObsoleteUrlFactory(client).open(url);
 }
 public static void smokeTest() {
  try {URLConnection c=open(new URL("https://example.invalid/"));android.util.Log.i("ChatGPTXrayPrototype","SHADED_URL_ADAPTER_READY: "+(c instanceof javax.net.ssl.HttpsURLConnection));}
  catch(Exception e){android.util.Log.i("ChatGPTXrayPrototype","SHADED_URL_ADAPTER_FAILED: "+e.getClass().getSimpleName());}
 }
}
