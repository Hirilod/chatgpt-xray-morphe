package app.template.extension;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.HttpURLConnection;
import java.net.URL;

/** Exact-version adapter for callers that require only HttpURLConnection. */
public final class UrlConnectionBridge {
 private UrlConnectionBridge() {}
 public static HttpURLConnection open(URL url) throws IOException {
  String scheme=url.getProtocol();
  if(!"https".equalsIgnoreCase(scheme))throw new IOException("Only HTTPS is supported by this adapter");
  try {
   ClassLoader loader=UrlConnectionBridge.class.getClassLoader();
   Class<?> clientType=Class.forName("n5g0",true,loader);
   Object client=clientType.getConstructor().newInstance();
   Class<?> connectionType=Class.forName("a6g0",true,loader);
   Object connection=connectionType.getConstructor(URL.class,clientType).newInstance(url,client);
   if(!(connection instanceof HttpURLConnection))throw new IOException("Invalid connection adapter");
   return (HttpURLConnection)connection;
  }catch(InvocationTargetException e){throw new IOException("Unable to initialize protected HTTP transport",e.getCause());}
  catch(ReflectiveOperationException e){throw new IOException("Protected HTTP transport unavailable",e);}
 }
 /** Smoke test deliberately stops before connecting. */
 public static void smokeTest() {
  try {HttpURLConnection c=open(new URL("https://example.invalid/"));android.util.Log.i("ChatGPTXrayPrototype","URL_ADAPTER_READY: "+c.getClass().getSimpleName());c.disconnect();}
  catch(Exception e){android.util.Log.i("ChatGPTXrayPrototype","URL_ADAPTER_FAILED: "+e.getClass().getSimpleName());}
 }
}
