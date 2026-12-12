package app.template.extension;

import android.content.ContentResolver;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.InetSocketAddress;

/** Defense in depth for the audited ContentResolver call sites, not a global IPC guard. */
public final class ContentDescriptorGuard {
 private ContentDescriptorGuard() {}
 private static void check(ParcelFileDescriptor fd) throws IOException {
  if(fd==null)return;
  try { if(Os.getsockname(fd.getFileDescriptor()) instanceof InetSocketAddress) throw new IOException("IP socket descriptor rejected"); }
  catch(ErrnoException e) { if(e.errno!=OsConstants.ENOTSOCK) throw new IOException("Cannot inspect descriptor",e); }
 }
 private static ParcelFileDescriptor checked(ParcelFileDescriptor fd) throws FileNotFoundException {
  try { check(fd);return fd; } catch(IOException e) { if(fd!=null)try{fd.close();}catch(IOException ignored){} FileNotFoundException f=new FileNotFoundException("Unsafe content descriptor");f.initCause(e);throw f; }
 }
 private static AssetFileDescriptor checked(AssetFileDescriptor fd) throws FileNotFoundException {
  try { if(fd!=null)check(fd.getParcelFileDescriptor());return fd; } catch(IOException e) { if(fd!=null)try{fd.close();}catch(IOException ignored){} FileNotFoundException f=new FileNotFoundException("Unsafe content descriptor");f.initCause(e);throw f; }
 }
 public static ParcelFileDescriptor openFileDescriptor(ContentResolver r,Uri u,String m) throws FileNotFoundException {return checked(r.openFileDescriptor(u,m));}
 public static ParcelFileDescriptor openFileDescriptor(ContentResolver r,Uri u,String m,CancellationSignal c) throws FileNotFoundException {return checked(r.openFileDescriptor(u,m,c));}
 public static AssetFileDescriptor openAssetFileDescriptor(ContentResolver r,Uri u,String m) throws FileNotFoundException {return checked(r.openAssetFileDescriptor(u,m));}
 public static AssetFileDescriptor openAssetFileDescriptor(ContentResolver r,Uri u,String m,CancellationSignal c) throws FileNotFoundException {return checked(r.openAssetFileDescriptor(u,m,c));}
 public static AssetFileDescriptor openTypedAssetFileDescriptor(ContentResolver r,Uri u,String m,Bundle b) throws FileNotFoundException {return checked(r.openTypedAssetFileDescriptor(u,m,b));}
 public static AssetFileDescriptor openTypedAssetFileDescriptor(ContentResolver r,Uri u,String m,Bundle b,CancellationSignal c) throws FileNotFoundException {return checked(r.openTypedAssetFileDescriptor(u,m,b,c));}
}
