package app.zebralabelprint.mobile;

import android.graphics.*;


// Compiled only for the emulator, never packaged in the release APK.
final class PreviewActivity {
 static void load(Main app){
  app.small=app.getIntent().getBooleanExtra("small",false);
  Bitmap source=Bitmap.createBitmap(384,203,Bitmap.Config.ARGB_8888);
  app.source=source;
  Canvas c=new Canvas(source);
  c.drawColor(Color.WHITE);
  Paint ink=new Paint();ink.setColor(Color.BLACK);
  for(int i=0;i<27;i++)c.drawRect(95+i*7,55,97+i*7+i%4,112,ink);
  ink.setTextSize(22);ink.setTextAlign(Paint.Align.CENTER);ink.setFakeBoldText(true);
  c.drawText("SAMPLE",192,143,ink);
  app.fit();
  int width=app.label.getWidth(),height=app.label.getHeight();
  int original=app.placement.right-app.placement.left;
  app.resize(50);
  if(app.placement.right-app.placement.left>=original)throw new AssertionError("Resize failed");
  app.position(1000,-1000);
  app.resize(300);
  Placement a=app.placement;
  if(a.right-a.left<=original||a.right+a.x>width-Placement.MARGIN||a.top+a.y<Placement.MARGIN||
    app.label.getWidth()!=width||app.label.getHeight()!=height)throw new AssertionError("Sticker bounds changed");
  app.fit();
 }
}
