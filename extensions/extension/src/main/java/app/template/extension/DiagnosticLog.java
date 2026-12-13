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
 static String causes(Throwable error){
  StringBuilder result=new StringBuilder();
  for(int depth=0;error!=null && depth<6;depth++,error=error.getCause()){
   if(depth>0)result.append('>');
   String name=error.getClass().getName();
   if(name.startsWith("java.")||name.startsWith("javax.")||name.startsWith("android.")||name.startsWith("org.conscrypt."))result.append(name);
   else result.append("other");
  }
  return result.toString();
 }
 static synchronized void event(Context context,String stage,Throwable error){
  if(!enabled(context))return;
  try {
   File file=file(context);
   if(file.length()>1048576)file.delete();
   String line=System.currentTimeMillis()+" "+stage+(error==null?"":" error="+causes(error))+"\n";
   try(FileOutputStream output=new FileOutputStream(file,true)){output.write(line.getBytes(StandardCharsets.UTF_8));}
  }catch(IOException ignored){}
 }
}
