package app.zebralabelprint.mobile;

import android.content.Context;
import android.content.pm.PackageInfo;
import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;

final class Updates {
 static final String RELEASES="https://github.com/hassannawaz1210/zebra-label-print/releases/";
 final String installed;
 final int code;
 Updates(Context context){
  try{
   PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),0);
   installed=info.versionName;code=info.versionCode;
  }catch(android.content.pm.PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
 }
 static String newer(String text,int current)throws IOException{
  if(!text.matches("[1-9][0-9]{0,8} [0-9]{1,5}\\.[0-9]{1,5}\\.[0-9]{1,5}"))throw new IOException("Invalid version");
  String[] parts=text.split(" ");
  return Integer.parseInt(parts[0])>current?parts[1]:null;
 }
 String check()throws IOException{
  URL url=new URL(RELEASES+"latest/download/android-version.txt");
  HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
  c.setRequestProperty("User-Agent","ZebraLabelPrint-Android/"+installed);
  c.setConnectTimeout(7000);c.setReadTimeout(7000);c.setUseCaches(false);
  try{
   if(c.getResponseCode()!=200)throw new IOException("Update service unavailable");
   try(InputStream in=c.getInputStream()){
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    for(int v;(v=in.read())!=-1;){
     if(out.size()>=64)throw new IOException("Invalid version");
     out.write(v);
    }
    return newer(out.toString("US-ASCII").trim(),code);
   }
  }finally{c.disconnect();}
 }
}
