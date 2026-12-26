package app.zebralabelprint.mobile;

import android.graphics.*;


// Compiled only for the emulator, never packaged in the release APK.
final class PreviewActivity {
 static int requested;
 static void checkConnections(Main app){
  boolean previous=app.wireless;
  String host=app.host,mac=app.mac;
  for(boolean preferWifi:new boolean[]{true,false}){
   for(boolean wifiFirst:new boolean[]{true,false}){
    for(int available=0;available<4;available++){
     app.wireless=preferWifi;
     app.setLink(0,Main.WORKING,"","");
     app.setLink(1,Main.WORKING,"","");
     boolean wifi=(available&1)!=0,bt=(available&2)!=0;
     for(boolean w:new boolean[]{wifiFirst,!wifiFirst}){
      app.checked(w,w?(wifi?"192.0.2.4":""):(bt?"00:00:00:00:00:00":""),w?"70":"40","Not connected");
     }
     if(app.wireless!=(wifi==bt?preferWifi:wifi))throw new AssertionError("Wrong startup connection");
     if(!app.charges[0].equals(wifi?"70":"")||!app.charges[1].equals(bt?"40":""))throw new AssertionError("Wrong battery");
     if(wifi&&bt){
      app.expire[0].run();
      if(app.linkStates[1]!=Main.OK)throw new AssertionError("Bluetooth expired with Wi-Fi");
     }
    }
   }
  }
  app.host=host;app.mac=mac;app.wireless=previous;
  app.prefs.edit().putString("ip",host).putString("bt",mac).apply();
  app.expire[0].run();app.expire[1].run();
 }
 static void load(Main app){
  checkConnections(app);
  app.small=app.getIntent().getBooleanExtra("small",false);
  Bitmap source=Bitmap.createBitmap(384,203,Bitmap.Config.ARGB_8888);
  app.source=source;
  Canvas c=new Canvas(source);
  c.drawColor(Color.WHITE);
  Paint ink=new Paint();ink.setColor(Color.BLACK);
  for(int i=0;i<27;i++)c.drawRect(95+i*7,55,97+i*7+i%4,112,ink);
  ink.setTextSize(22);ink.setTextAlign(Paint.Align.CENTER);ink.setFakeBoldText(true);
  c.drawText("SAMPLE",192,143,ink);
  app.fit();app.resetHistory();
  Barcode.read(source);
  requested=0;
  app.print.performClick();
  if(requested!=1||app.busy)throw new AssertionError("Single print must go directly to the printer");
  app.count=3;app.refresh();app.print.performClick();
  if(app.sheet==null||!app.sheet.isShowing()||app.busy||requested!=1)throw new AssertionError("Batch must offer a test copy first");
  app.close();app.count=1;app.refresh();
  int center=app.label.getPixel(app.widthDots()/2,app.heightDots()/2);
  app.flip();
  if(app.label.getPixel(0,0)!=Color.WHITE||app.label.getPixel(app.widthDots()/2,app.heightDots()/2)==center)throw new AssertionError("Inversion");
  app.travel(false);if(app.inverted)throw new AssertionError("Undo");
  app.travel(true);if(!app.inverted)throw new AssertionError("Redo");
  app.resize(70);app.position(3,4);app.writeLabel(new android.widget.EditText(app),"Test");
  String[] saved=app.getFilesDir().list((dir,name)->name.endsWith(".preview"));
  app.flip();
  for(String file:saved){
   String id=file.split("[.]")[0];
   if("Test".equals(app.prefs.getString(id,null))){app.loadLabel(id);break;}
  }
  if(!app.inverted||app.count!=1||app.zoom!=70||app.placement.x!=3)throw new AssertionError("Saved label");
  app.flip();
  app.prefs.edit().putInt("cw",280).putInt("ch",160).apply();
  app.setRoll(2);
  if(app.widthDots()!=280||app.heightDots()!=160)throw new AssertionError("Custom size");
  app.setRoll(app.getIntent().getBooleanExtra("small",false)?1:0);
  int width=app.label.getWidth(),height=app.label.getHeight();
  int original=app.placement.right-app.placement.left;
  app.resize(50);
  if(app.placement.right-app.placement.left>=original)throw new AssertionError("Resize failed");
  app.position(1000,-1000);
  app.resize(300);
  Placement a=app.placement;
  if(a.right-a.left<=original||a.right+a.x>width-Placement.MARGIN||a.top+a.y<Placement.MARGIN||
    app.label.getWidth()!=width||app.label.getHeight()!=height)throw new AssertionError("Sticker bounds changed");
  app.fit();app.resetHistory();
  String screen=app.getIntent().getStringExtra("editor");
  if("library".equals(screen)){
   // Remove only synthetic thumbnails in the emulator fixture.
   for(String file:saved)app.deleteFile(file);
   app.writeLabel(new android.widget.EditText(app),"Premio Crown");
   android.os.SystemClock.sleep(5);
   app.writeLabel(new android.widget.EditText(app),"Twin Cup");
   builtIn(app);
   app.library();
  }
  if("settings".equals(screen))app.settings();
  if("align".equals(screen)){
   int x=app.placement.x,y=app.placement.y;
   Alignment draft=new Alignment(app,true,new int[]{0,0});
   draft.fields[0].setText("1.125");draft.fields[1].setText("-0.75");
   if(draft.offset[0]!=9||draft.offset[1]!=-6||!draft.save.isEnabled())throw new AssertionError("Signed offset entry");
   draft.fields[0].setText("7");
   if(draft.save.isEnabled()||draft.test.isEnabled())throw new AssertionError("Out-of-range offset");
   draft.set(99,-99);
   if(draft.offset[0]!=32||draft.offset[1]!=-32)throw new AssertionError("Roll limits");
   app.close();
   if(app.placement.x!=x||app.placement.y!=y||app.shift("x")!=0||app.shift("y")!=0)throw new AssertionError("Cancel changed position");
   Alignment image=new Alignment(app,false,new int[]{0,0});
   image.set(2,-3);image.save.performClick();
   if(app.placement.x!=2||app.placement.y!=-3||app.shift("x")!=0)throw new AssertionError("Image position affected roll");
   app.travel(false);
   if(app.placement.x!=x||app.placement.y!=y)throw new AssertionError("Undo image position");
   Alignment roll=new Alignment(app,true,new int[]{7,-4});
   roll.save.performClick();
   if(app.shift("x")!=7||app.shift("y")!=-4||app.placement.x!=7||app.placement.y!=-4)throw new AssertionError("Roll offset");
   app.setRoll(0);if(app.shift("x")!=0)throw new AssertionError("Roll isolation");
   app.setRoll(1);if(app.shift("x")!=7)throw new AssertionError("Roll restoration");
   new Alignment(app,true,new int[]{0,0}).save.performClick();
   app.align();
  }
  if("custom".equals(screen))app.customRoll();
  if("copies".equals(screen))app.copies.performClick();
  if("size".equals(screen))app.percentage.performClick();
  if("darkness".equals(screen))app.darkness();
 }

 /** Every built-in label must fit the edge marks roll dot for dot and stay readable. */
 static void builtIn(Main app){
  try{
   BuiltInLabels labels=new BuiltInLabels(app.getAssets());
   String[] files=labels.files();
   if(files.length!=9)throw new AssertionError("Built-in labels");
   for(String file:files){
    app.loadBuiltIn(file);
    if(!app.small||app.custom||app.zoom!=100)throw new AssertionError("Built-in roll");
    Bitmap art=labels.image(file);
    for(int y=0;y<180;y++)for(int x=0;x<240;x++){
     boolean inside=x>=16&&x<224&&y>=12&&y<168;
     int expected=inside?art.getPixel(x-16,y-12):Color.WHITE;
     if(app.label.getPixel(x,y)!=expected)throw new AssertionError("Built-in dots "+file);
    }
    if(!("CODE_128 "+BuiltInLabels.code(file)).equals(Barcode.read(app.label)))throw new AssertionError("Built-in barcode "+file);
   }
  }catch(java.io.IOException e){throw new AssertionError(e);}
 }
}
