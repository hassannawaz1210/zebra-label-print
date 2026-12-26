package app.zebralabelprint.mobile;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;
import java.util.*;

/**
 * Product labels packaged with the app, named CODE-Product-Name.png.
 * They are 208 × 156 dots, which fits the edge marks roll at 100% without resampling the bars.
 */
final class BuiltInLabels {
 private static final String FOLDER="premio";
 private final AssetManager assets;
 BuiltInLabels(AssetManager assets){this.assets=assets;}
 String[] files()throws IOException{
  String[] files=assets.list(FOLDER);
  if(files==null||files.length==0)throw new IOException("No built-in labels");
  Arrays.sort(files);return files;
 }
 static String code(String file){return file.substring(0,file.indexOf('-'));}
 static String title(String file){
  return file.substring(file.indexOf('-')+1,file.lastIndexOf('.')).replace('-',' ')+" · "+code(file);
 }
 Bitmap image(String file)throws IOException{
  try(InputStream in=assets.open(FOLDER+"/"+file)){
   Bitmap image=BitmapFactory.decodeStream(in);
   if(image==null)throw new IOException("Unreadable label "+file);
   return image;
  }
 }
}
