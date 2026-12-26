package app.zebralabelprint.mobile;

import android.graphics.*;
import android.os.Bundle;

// Compiled only for the emulator, never packaged in the release APK.
public class PreviewActivity extends Main {
 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  small=false;
  source=Bitmap.createBitmap(384,203,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(source);
  c.drawColor(Color.WHITE);
  Paint ink=new Paint();ink.setColor(Color.BLACK);
  for(int i=0;i<27;i++)c.drawRect(95+i*7,55,97+i*7+i%4,112,ink);
  ink.setTextSize(22);ink.setTextAlign(Paint.Align.CENTER);ink.setFakeBoldText(true);
  c.drawText("SAMPLE",192,143,ink);
  fit();
 }
}
