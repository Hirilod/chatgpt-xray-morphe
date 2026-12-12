package app.template.extension;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import java.io.*;
import android.system.Os;
import android.system.OsConstants;
import java.lang.reflect.Field;
import java.net.*;
import java.util.Collections;
import java.util.List;
import javax.net.SocketFactory;

/** Experimental adapter for ChatGPT 1.2026.293 (2629310). Not a complete leak guard. */
public final class OkHttpBridge {
 private OkHttpBridge() {}
 public static SocketFactory protectedSocketFactory() { return new Factory(); }
 public static void configure(Object builder) {
  try {
   Field proxy=builder.getClass().getDeclaredField("m");Field socketFactory=builder.getClass().getDeclaredField("o");Field dns=builder.getClass().getDeclaredField("l");
   proxy.setAccessible(true);socketFactory.setAccessible(true);dns.setAccessible(true);
   Proxy fixed=new Proxy(Proxy.Type.HTTP,new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}),9));
   proxy.set(builder,new ProxySelector(){public List<Proxy> select(URI uri){return Collections.singletonList(fixed);}public void connectFailed(URI uri,SocketAddress sa,IOException e) {}});
   socketFactory.set(builder,new Factory());
   Class<?> dnsInterface=Class.forName("wzw",true,builder.getClass().getClassLoader());
   dns.set(builder,dnsInterface.getField("a").get(null));

  } catch(Exception e) {throw new IllegalStateException("OkHttp Xray bridge unavailable",e);}
 }
 private static final class Factory extends SocketFactory {
  public Socket createSocket(){return new UnixSocket();}
  public Socket createSocket(String h,int p)throws IOException {throw new IOException("unsupported");}
  public Socket createSocket(String h,int p,InetAddress l,int lp)throws IOException {throw new IOException("unsupported");}
  public Socket createSocket(InetAddress h,int p)throws IOException {throw new IOException("unsupported");}
  public Socket createSocket(InetAddress h,int p,InetAddress l,int lp)throws IOException {throw new IOException("unsupported");}
 }
 private static final class UnixSocket extends Socket {
  private FileDescriptor fd;private boolean closed;private int timeout;
  public void connect(SocketAddress address,int ms)throws IOException {
   if(!(address instanceof InetSocketAddress))throw new IOException("unexpected proxy");InetSocketAddress a=(InetSocketAddress)address;
   if(a.getPort()!=9||a.getAddress()==null||!a.getAddress().isLoopbackAddress())throw new IOException("unexpected proxy");
   fd=GuardBootstrap.takeChannel();if(timeout>0)setSoTimeout(timeout);
  }
  public void connect(SocketAddress a)throws IOException{connect(a,10000);}
  public InputStream getInputStream(){return new InputStream(){public int read()throws IOException{byte[] b=new byte[1];int n=read(b,0,1);return n<0?-1:b[0]&255;}public int read(byte[] b,int off,int len)throws IOException{if(len==0)return 0;try{int n=Os.read(fd,b,off,len);return n==0?-1:n;}catch(android.system.ErrnoException e){throw new IOException(e);}}};}
  public OutputStream getOutputStream(){return new OutputStream(){public void write(int v)throws IOException{write(new byte[]{(byte)v});}public void write(byte[] b,int off,int len)throws IOException{try{while(len>0){int n=Os.write(fd,b,off,len);if(n<=0)throw new IOException();off+=n;len-=n;}}catch(android.system.ErrnoException e){throw new IOException(e);}}};}
  public synchronized void close()throws IOException{if(!closed){closed=true;if(fd!=null)try{Os.close(fd);}catch(android.system.ErrnoException e){throw new IOException(e);}}}public boolean isClosed(){return closed;}public boolean isConnected(){return fd!=null&&!closed;}
  public void setSoTimeout(int t)throws SocketException {timeout=t;if(fd!=null)try{Os.setsockoptTimeval(fd,OsConstants.SOL_SOCKET,OsConstants.SO_RCVTIMEO,android.system.StructTimeval.fromMillis(t));}catch(Exception e){throw new SocketException();}}
  public synchronized int getSoTimeout(){return timeout;}public void setTcpNoDelay(boolean b){}public boolean getTcpNoDelay(){return true;}
  public int getPort(){return 9;}public InetAddress getInetAddress(){return InetAddress.getLoopbackAddress();}
 }
}
