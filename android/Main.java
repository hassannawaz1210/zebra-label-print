package app.zebralabelprint.mobile;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
 static final int NAVY=0xff13283f,BLUE=0xff1465d4,PALE=0xffe6effb,WHITE=Color.WHITE;
 LinearLayout root;
 TextView status,copies;
 Button wifi,bt,wide,edge,print;
 ImageView preview;
 Bitmap source,label;
 SharedPreferences prefs;
 boolean small,busy,wireless=true;
 volatile boolean stop;
 int count=1,threshold=155;
 String host="",mac="";
 final Handler main=new Handler(Looper.getMainLooper());
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 void paint(View v,int color){
  GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(12));bg.setColor(color);v.setBackground(bg);
 }
 void add(LinearLayout parent,View v,int h){
  boolean row=parent.getOrientation()==LinearLayout.HORIZONTAL;
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(row?0:-1,h>0?dp(h):h,row?1:0);
  p.setMargins(dp(4),dp(5),dp(4),dp(5));parent.addView(v,p);
 }
 LinearLayout row(){
  LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);root.addView(l);return l;
 }
 TextView title(String text,int size){
  TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(NAVY);
  t.setTypeface(Typeface.DEFAULT_BOLD);t.setGravity(Gravity.CENTER_VERTICAL);add(root,t,-2);return t;
 }
 Button button(LinearLayout parent,String text,int height,Runnable action){
  Button b=new Button(this);b.setText(text);b.setTextSize(14);b.setAllCaps(false);
  b.setPadding(dp(3),0,dp(3),0);b.setOnClickListener(v->{if(!busy)action.run();});
  style(b,false);add(parent,b,height);return b;
 }
 void style(Button b,boolean selected){paint(b,selected?BLUE:PALE);b.setTextColor(selected?WHITE:NAVY);}
 void message(String text){main.post(()->status.setText(text));}
 void refresh(){
  style(wifi,wireless);style(bt,!wireless);style(wide,!small);style(edge,small);
  copies.setText(""+count);print.setText("Print "+count+(count==1?" sticker":" stickers"));
 }
 void strip(Button b,boolean shortMark){
  Bitmap art=Bitmap.createBitmap(dp(74),dp(52),Bitmap.Config.ARGB_8888);
  Canvas g=new Canvas(art);g.drawColor(0xfffff5dc);Paint p=new Paint();
  for(int y:new int[]{16,34}){
   p.setColor(0xffdbcaa6);g.drawRect(0,dp(y),art.getWidth(),dp(y+3),p);
   p.setColor(Color.BLACK);g.drawRect(shortMark?dp(55):0,dp(y),art.getWidth(),dp(y+3),p);
  }
  android.graphics.drawable.BitmapDrawable d=new android.graphics.drawable.BitmapDrawable(getResources(),art);
  d.setBounds(0,0,art.getWidth(),art.getHeight());b.setCompoundDrawables(null,d,null,null);
  b.setCompoundDrawablePadding(dp(7));b.setPadding(0,dp(10),0,dp(8));
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);getWindow().setStatusBarColor(NAVY);
  prefs=getSharedPreferences("label",0);host=prefs.getString("ip","");mac=prefs.getString("bt","");
  small=prefs.getBoolean("small",true);wireless=prefs.getBoolean("wifi",true);
  ScrollView screen=new ScrollView(this);screen.setBackgroundColor(0xfff7f9fd);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(12),dp(14),dp(12),dp(24));
  screen.addView(root);setContentView(screen);
  title("Zebra Label Print",24);
  LinearLayout modes=row();wifi=button(modes,"Wi-Fi",46,this::find);bt=button(modes,"Bluetooth",46,this::paired);
  button(modes,"Settings",46,this::settings);
  status=title("Choose a printer connection to check it.",14);status.setMinHeight(dp(34));
  preview=new ImageView(this);preview.setPadding(dp(14),dp(12),dp(14),dp(12));
  preview.setScaleType(ImageView.ScaleType.FIT_CENTER);paint(preview,WHITE);
  preview.setImageResource(android.R.drawable.ic_menu_gallery);add(root,preview,168);
  preview.setOnClickListener(v->{if(!busy)choose();});
  LinearLayout images=row();button(images,"Open image",48,this::choose);
  button(images,"Rotate 90°",48,()->{
   if(source==null)return;Matrix m=new Matrix();m.postRotate(90);
   source=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),m,true);fit();
  });
  title("Match the back of your roll",16);
  LinearLayout rolls=row();wide=button(rolls,"Full stripe\n48 × 25.4 mm",122,()->select(false));
  edge=button(rolls,"Edge marks\n30 × 22.5 mm",122,()->select(true));strip(wide,false);strip(edge,true);
  LinearLayout batch=row();button(batch,"−",48,()->{count=Math.max(1,count-1);refresh();});
  copies=new TextView(this);copies.setGravity(Gravity.CENTER);copies.setTextSize(18);copies.setTextColor(NAVY);add(batch,copies,48);
  button(batch,"+",48,()->{count=Math.min(99,count+1);refresh();});
  print=button(root,"Print",56,()->{});
  style(print,true);print.setOnClickListener(v->{if(busy){stop=true;return;}
   if(label==null){choose();return;}
   if(count>1)confirm("Print "+count+" stickers?",()->job("Print"));else job("Print");});
  refresh();
 }
 void select(boolean value){
  small=value;prefs.edit().putBoolean("small",value).apply();fit();refresh();
  message("Roll selected. Calibrate in Settings if you changed roll types.");
 }
 void choose(){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),1);}
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=1||result!=RESULT_OK||data==null||data.getData()==null)return;
  try{
   BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
   try(InputStream in=getContentResolver().openInputStream(data.getData())){BitmapFactory.decodeStream(in,null,o);}
   o.inJustDecodeBounds=false;o.inSampleSize=1;
   while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;
   try(InputStream in=getContentResolver().openInputStream(data.getData())){
    Bitmap next=BitmapFactory.decodeStream(in,null,o);if(next==null)throw new IOException();source=next;
   }
   count=1;refresh();fit();
  }catch(Exception e){message("Could not open that image.");}
 }
 void fit(){
  if(source==null)return;
  int w=small?240:384,h=small?180:203;
  label=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(label);c.drawColor(WHITE);
  Matrix m=new Matrix();m.setRectToRect(new RectF(0,0,source.getWidth(),source.getHeight()),new RectF(16,12,w-16,h-12),Matrix.ScaleToFit.CENTER);
  c.drawBitmap(source,m,new Paint(Paint.FILTER_BITMAP_FLAG));
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){
   int v=label.getPixel(x,y);label.setPixel(x,y,(Color.red(v)*30+Color.green(v)*59+Color.blue(v)*11)<100*threshold?Color.BLACK:WHITE);
  }
  preview.setImageBitmap(label);
 }
 void confirm(String question,Runnable yes){
  new AlertDialog.Builder(this).setMessage(question).setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->yes.run()).show();
 }
 void settings(){
  String[] options={"Check printer","Wi-Fi address","Darkness","Calibrate selected roll","Feed one sticker","Retract 3 mm"};
  new AlertDialog.Builder(this).setTitle("Printer settings").setItems(options,(d,i)->{
   if(i==0)job("Check");
   if(i==1)manual();
   if(i==2){
    SeekBar s=new SeekBar(this);s.setMax(225);s.setProgress(threshold-20);
    new AlertDialog.Builder(this).setTitle("Darkness").setView(s).setPositiveButton("Apply",(a,b)->{threshold=s.getProgress()+20;fit();}).show();
   }
   if(i==3)confirm("Calibrate "+(small?"edge marks":"full stripe")+"? Several stickers may feed.",()->job("Calibrate"));
   if(i==4)confirm("Feed one sticker?",()->job("Feed"));
   if(i==5)confirm("Pull paper back 3 mm?",()->job("Retract"));
  }).show();
 }
 void manual(){
  EditText e=new EditText(this);e.setSingleLine();e.setText(host);e.setHint("Printer IP address");
  new AlertDialog.Builder(this).setTitle("Wi-Fi printer").setView(e).setPositiveButton("Check",(d,i)->connect(e.getText().toString().trim())).setNegativeButton("Cancel",null).show();
 }
 void connect(String ip){wireless=true;host=ip;refresh();job("Check");}
 void find(){
  busy=true;wireless=true;refresh();message("Finding printers…");
  new Thread(()->{
   Set<String> found=new LinkedHashSet<>();
   try{found.addAll(Printer.discover());}catch(Exception ignored){}
   main.post(()->{
    busy=false;if(isDestroyed()||isFinishing())return;
    if(found.isEmpty()){
     if(!host.isEmpty()){connect(host);return;}
     message("No Wi-Fi reply. Enter the printer address.");manual();return;
    }
    String[] ips=found.toArray(new String[0]);
    if(ips.length==1)connect(ips[0]);
    else new AlertDialog.Builder(this).setTitle("Select a printer").setItems(ips,(d,i)->connect(ips[i])).show();
   });
  }).start();
 }
 protected boolean allowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0;}
 public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
  super.onRequestPermissionsResult(request,permissions,results);
  if(request==3&&allowed())paired();else message("Allow nearby devices to use Bluetooth.");
 }
 void paired(){
  if(!allowed()){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},3);return;}
  BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
  if(a==null||!a.isEnabled()){message("Turn Bluetooth on first.");return;}
  ArrayList<BluetoothDevice> list=new ArrayList<>(a.getBondedDevices());
  if(list.isEmpty()){message("Pair the Zebra in Android Bluetooth settings first.");return;}
  String[] names=new String[list.size()];
  for(int i=0;i<list.size();i++)names[i]=list.get(i).getName()+"  "+list.get(i).getAddress();
  new AlertDialog.Builder(this).setTitle("Select your paired Zebra").setItems(names,(d,i)->{
   wireless=false;mac=list.get(i).getAddress();refresh();job("Check");
  }).show();
 }
 Printer open()throws Exception{
  if(wireless)return Printer.wifi(host);
  BluetoothSocket socket=BluetoothAdapter.getDefaultAdapter().getRemoteDevice(mac).createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
  Runnable timeout=()->{try{socket.close();}catch(Exception ignored){}};
  main.postDelayed(timeout,15000);
  try{socket.connect();return new Printer(socket,socket.getInputStream(),socket.getOutputStream());}
  catch(Exception e){timeout.run();throw e;}finally{main.removeCallbacks(timeout);}
 }
 void job(String task){
  if(busy)return;
  if(wireless&&host.isEmpty()){find();return;}
  if(!wireless&&(!allowed()||mac.isEmpty())){paired();return;}
  busy=true;stop=false;message("Checking printer…");
  if(task.equals("Print"))print.setText("Stop after current sticker");else print.setEnabled(false);
  new Thread(()->{
   int done=0;
   try(Printer p=open()){
    Runnable timeout=()->{try{p.close();}catch(Exception ignored){}};
    main.postDelayed(timeout,20000);
    try{
     p.identify();
     prefs.edit().putBoolean("wifi",wireless).putString(wireless?"ip":"bt",wireless?host:mac).apply();
     if(task.equals("Calibrate")){message("Calibrating…");p.calibrate(small);message("Roll calibrated.");}
     else if(task.equals("Retract")){p.ready(small,true);p.send("! U1 REVERSE 24");message("Check the paper edge.");}
     else if(task.equals("Feed")){p.ready(small,false);p.send("~PH");message("Check that one sticker moved.");}
     else if(task.equals("Print")){
      int w=label.getWidth(),h=label.getHeight();int[] pixels=new int[w*h];
      label.getPixels(pixels,0,w,0,0,w,h);String zpl=Printer.format(pixels,w,h);
      while(done<count&&!stop){
       main.removeCallbacks(timeout);main.postDelayed(timeout,20000);
       message("Printing "+(done+1)+" of "+count+"…");p.print(zpl,small);done++;
      }
      message("Printed "+done+" of "+count+".");
     }else{p.ready(small,false);message("✓  Printer ready");}
    }finally{main.removeCallbacks(timeout);}
   }catch(Exception e){message((task.equals("Print")?"Confirmed "+done+" of "+count+". Check stickers before retrying. ":"")+(e.getClass()==IOException.class?e.getMessage():"Check the printer connection."));}
   finally{main.post(()->{busy=false;print.setEnabled(true);refresh();});}
  }).start();
 }
 protected void onDestroy(){stop=true;super.onDestroy();}
}
