package app.template.extension;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class DiagnosticLog {
 static File file(Context context){return new File(context.getFilesDir(),"xray-diagnostics.log");}
 static boolean available(Context context){
  try(InputStream ignored=context.getAssets().open("xray-diagnostics-enabled")){return true;}
  catch(IOException unavailable){return false;}
 }
 static boolean enabled(Context context){return available(context) && new File(context.getFilesDir(),"xray-diagnostics.enabled").exists();}
 static synchronized void event(Context context,String stage,Throwable error){
  if(!enabled(context))return;
  try {
   File file=file(context);
   if(file.length()>1048576)file.delete();
   String line=System.currentTimeMillis()+" "+stage+(error==null?"":" error="+error.getClass().getName())+"\n";
   try(FileOutputStream output=new FileOutputStream(file,true)){output.write(line.getBytes(StandardCharsets.UTF_8));}
  }catch(IOException ignored){}
 }
}
