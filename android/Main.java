package app.zebralabelprint.mobile;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class Main extends Activity {
 // Neutral surfaces. Blue is kept for Print and for whatever is selected. PALE is the mat behind stickers.
 static final int INK=0xff1b1d1f,BLUE=0xff1257c9,PALE=0xffe9eae7,WHITE=Color.WHITE,
  BACK=0xfff3f4f2,LINE=0xffdcdeda,MUTED=0xff5b605e,OFF=0xff858a87,GREEN=0xff067247,RED=0xffb3261e;
 /** INFO and OK are short toasts. WORKING shows progress. PROBLEM and NOTICE stay until dismissed. */
 static final int INFO=0,WORKING=1,OK=2,PROBLEM=3,NOTICE=4;
 LinearLayout history;
 LinearLayout root,wifi,bt,wide,edge,tools,stepper;
 FrameLayout stage;
 View empty;
 LabelView preview;
 TextView status,copies,caption;
 ImageView statusIcon,minus,plus;
 ProgressBar spinner;
 Button print,halt;
 Dialog sheet;
 final List<View> controls=new ArrayList<>();
 Bitmap source,label;
 SharedPreferences prefs;
 boolean small,busy,batch,wireless=true;
 volatile boolean stop;
 int count=1,threshold=155;
 String host="",mac="";
 final Handler main=new Handler(Looper.getMainLooper());

 // ---- Building blocks ----
 int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 int size(int x){return x>0?dp(x):x;}
 GradientDrawable shape(int fill,int stroke,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));
  if(stroke!=0)g.setStroke(dp(1),stroke);
  return g;
 }
 Drawable touch(Drawable shape,int ripple){return new RippleDrawable(ColorStateList.valueOf(ripple),shape,null);}
 Drawable touch(int fill,int stroke,int radius){return touch(shape(fill,stroke,radius),0x1f1b1d1f);}
 /** Flat tab with a line under it. The line is thicker and blue for the connection in use. */
 Drawable tab(boolean selected){
  LayerDrawable layers=new LayerDrawable(new Drawable[]{shape(WHITE,0,0),shape(selected?BLUE:LINE,0,0)});
  layers.setLayerGravity(1,Gravity.BOTTOM|Gravity.FILL_HORIZONTAL);layers.setLayerHeight(1,dp(selected?2:1));
  return touch(layers,0x1f1b1d1f);
 }
 View rule(){View v=new View(this);v.setBackgroundColor(LINE);return v;}
 <T extends View> T put(LinearLayout parent,T v,int w,int h,float weight,int l,int t,int r,int b){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(size(w),size(h),weight);
  p.setMargins(dp(l),dp(t),dp(r),dp(b));parent.addView(v,p);return v;
 }
 LinearLayout box(boolean vertical){
  LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
  if(!vertical)l.setGravity(Gravity.CENTER_VERTICAL);
  return l;
 }
 TextView text(String s,int sp,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);
  if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  return t;
 }
 ImageView icon(int kind,int dp,int color){
  ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.CENTER);
  v.setImageDrawable(new Icon(kind,dp(dp),color));return v;
 }
 ImageView iconButton(int kind,int color,String description,Runnable action){
  ImageView v=icon(kind,24,color);v.setContentDescription(description);
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1f1b1d1f),null,shape(WHITE,0,24)));
  tap(v,action);return v;
 }
 ImageView stepButton(int kind,String description,Runnable action){
  ImageView v=iconButton(kind,INK,description,action);v.setBackground(touch(WHITE,LINE,8));
  repeat(v,action);return v;
 }
 void styleValue(EditText field){
  field.setSingleLine();field.setSelectAllOnFocus(true);field.setGravity(Gravity.CENTER);
  field.setTextColor(INK);field.setPadding(dp(2),0,dp(2),0);field.setBackground(shape(WHITE,OFF,8));
 }
 /** One line of text to type, such as a label name or an address. */
 void styleField(EditText field){
  field.setSingleLine();field.setTextSize(17);field.setTextColor(INK);field.setHintTextColor(MUTED);
  field.setBackground(shape(WHITE,OFF,8));field.setPadding(dp(14),0,dp(14),0);
 }
 /** A named value to type, or change with two buttons. Holding a button repeats it. */
 EditText valueRow(LinearLayout parent,String title,String description,int type,int lessIcon,String less,
   int moreIcon,String more,java.util.function.BiConsumer<EditText,Integer> change){
  LinearLayout row=box(false);row.setPadding(dp(12),dp(4),dp(4),dp(4));row.setBackground(shape(BACK,0,10));
  put(row,text(title,14,INK,true),0,-2,1,0,0,4,0);
  EditText field=new EditText(this);field.setInputType(type);styleValue(field);
  field.setTextSize(16);field.setContentDescription(description);
  put(row,stepButton(lessIcon,less,()->change.accept(field,-1)),48,48,0,0,0,0,0);
  put(row,field,72,48,0,4,0,4,0);
  put(row,stepButton(moreIcon,more,()->change.accept(field,1)),48,48,0,0,0,0,0);
  put(parent,row,-1,-2,0,0,0,0,8);return field;
 }
 void tap(View v,Runnable action){v.setOnClickListener(x->{if(!busy)action.run();});}
 Button button(String s,boolean primary){
  Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(16);b.setStateListAnimator(null);
  b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(10),dp(6),dp(10),dp(6));
  b.setTextColor(primary?WHITE:INK);
  b.setBackground(primary?touch(shape(BLUE,0,10),0x40ffffff):touch(WHITE,LINE,10));
  return b;
 }
 /** Flat toolbar button: an icon with its name, either stacked or side by side. */
 LinearLayout tool(int kind,String s,boolean stacked,Runnable action){
  LinearLayout l=box(stacked);l.setGravity(Gravity.CENTER);l.setPadding(0,dp(6),0,dp(6));
  put(l,icon(kind,24,INK),24,24,0,0,0,0,0);
  TextView t=text(s,stacked?12:14,INK,true);t.setGravity(Gravity.CENTER);t.setSingleLine();
  put(l,t,-2,-2,0,stacked?0:8,stacked?4:0,0,0);
  l.setBackground(touch(WHITE,0,10));l.setContentDescription(s);
  tap(l,action);controls.add(l);return l;
 }
 /** Picture of a roll above its name and sticker size. The picture shows whether it is selected. */
 LinearLayout roll(RollArt art,TextView name,TextView dimensions,Runnable action){
  LinearLayout l=box(true);l.setBackground(touch(WHITE,0,8));
  FrameLayout picture=new FrameLayout(this);picture.addView(art,new FrameLayout.LayoutParams(-1,-1));
  put(l,picture,-1,68,0,0,0,0,6);
  put(l,name,-1,-2,0,2,0,0,0);put(l,dimensions,-1,-2,0,2,1,0,4);
  tap(l,action);controls.add(l);return l;
 }
 LinearLayout roll(String name,String dimensions,String hint,boolean marks){
  LinearLayout l=roll(new RollArt(this,marks),text(name,13,INK,true),text(dimensions,12,MUTED,false),()->select(marks));
  l.setContentDescription(name+", "+dimensions+", "+hint);return l;
 }
 void mark(View v,boolean selected){
  v.setSelected(selected);v.setBackground(touch(selected?PALE:WHITE,selected?BLUE:LINE,10));
 }
 void enable(View v,boolean on){v.setEnabled(on);v.setAlpha(on?1f:.45f);}

 // ---- Status ----
 LinearLayout notice;
 ImageView dismiss;
 Toast toast;
 int noticeKind=INFO;
 void message(String s){message(s,INFO);}
 void message(String s,int kind){
  main.post(()->{
   if(isDestroyed()||isFinishing())return;
   if(kind==INFO||kind==OK){
    // A short confirmation ends the progress row, but never hides a problem nobody has dismissed.
    if(noticeKind==WORKING)hideNotice();
    if(noticeKind==INFO)status.setText(s);
    showToast(s);return;
   }
   noticeKind=kind;status.setText(s);
   boolean working=kind==WORKING,problem=kind==PROBLEM;
   notice.setBackgroundColor(problem?0xfffcebe9:BACK);status.setTextColor(problem?0xff8c1d18:INK);
   spinner.setVisibility(working?View.VISIBLE:View.GONE);
   statusIcon.setVisibility(working?View.GONE:View.VISIBLE);
   statusIcon.setImageDrawable(new Icon(problem?Icon.ALERT:Icon.INFO,dp(20),problem?RED:MUTED));
   dismiss.setVisibility(working?View.GONE:View.VISIBLE);
   notice.setVisibility(View.VISIBLE);
  });
 }
 /** Ends the progress row without a message, for example when a sheet opens with the result. */
 void endProgress(){main.post(()->{if(noticeKind==WORKING)hideNotice();});}
 void hideNotice(){noticeKind=INFO;notice.setVisibility(View.GONE);}
 void showToast(String s){
  if(toast!=null)toast.cancel();
  toast=Toast.makeText(this,s,s.length()>32?Toast.LENGTH_LONG:Toast.LENGTH_SHORT);toast.show();
 }
 /** Row above the Print button. Hidden unless there is progress, a problem or an unfinished batch. */
 View noticeRow(){
  notice=box(false);notice.setPadding(dp(16),0,dp(4),0);notice.setMinimumHeight(dp(48));notice.setVisibility(View.GONE);
  spinner=new ProgressBar(this);spinner.setIndeterminateTintList(ColorStateList.valueOf(BLUE));
  put(notice,spinner,20,20,0,0,0,12,0);
  statusIcon=icon(Icon.ALERT,20,RED);put(notice,statusIcon,20,20,0,0,0,12,0);
  status=text("",14,INK,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  put(notice,status,0,-2,1,0,10,8,10);
  dismiss=iconButton(Icon.CLOSE,INK,"Dismiss message",this::hideNotice);
  // Works while busy too, unlike the other controls.
  dismiss.setOnClickListener(v->hideNotice());put(notice,dismiss,48,48,0,0,0,0,0);
  return notice;
 }
 TextView wifiState,btState,wifiBattery,btBattery;
 final int[] linkStates={INFO,INFO};
 final String[] charges={"",""},hints={"",""};
 final Runnable[] expire={()->setLink(0,INFO,"",""),()->setLink(1,INFO,"","")};
 StartupChecks startup;
 void setLink(int i,int state,String power,String hint){
  main.removeCallbacks(expire[i]);
  linkStates[i]=state;hints[i]=hint;
  charges[i]=power.matches("[0-9]{1,2}|100")?power:"";
  refreshLink();
  if(state==OK)main.postDelayed(expire[i],60000);
 }
 void showLink(int state){setLink(wireless?0:1,state,"","");}
 void startChecks(){
  startup=new StartupChecks(this);
  setLink(0,WORKING,"","");setLink(1,WORKING,"","");
  startup.start(host,mac);
 }
 void checked(boolean wifi,String address,String power,String hint){
  int i=wifi?0:1;
  if(!address.isEmpty()){
   if(wifi)host=address;else mac=address;
   prefs.edit().putString(wifi?"ip":"bt",address).apply();
   setLink(i,OK,power,"");
  }else setLink(i,PROBLEM,"",hint);
  if(linkStates[wireless?0:1]==PROBLEM&&linkStates[wireless?1:0]==OK){
   wireless=!wireless;refreshLink();
  }
  if(linkStates[0]!=WORKING&&linkStates[1]!=WORKING)startup=null;
 }
 void stopChecks(){
  if(startup==null)return;
  startup.cancel();startup=null;
  for(int i=0;i<2;i++)if(linkStates[i]==WORKING)setLink(i,INFO,"","");
 }
 LinearLayout connectionTile(boolean isWifi,Runnable action){
  LinearLayout tile=box(false);
  tile.setPadding(dp(16),dp(5),dp(4),dp(7));
  put(tile,icon(isWifi?Icon.WIFI:Icon.BLUETOOTH,22,INK),22,22,0,0,0,10,0);
  LinearLayout labels=box(true),line=box(false);
  put(labels,text(isWifi?"Wi-Fi":"Bluetooth",14,INK,true),-2,-2,0,0,0,0,0);
  TextView detail=text("",12,MUTED,true),charge=text("",12,INK,false);
  detail.setSingleLine();charge.setSingleLine();
  charge.setGravity(Gravity.CENTER_VERTICAL);charge.setCompoundDrawablePadding(dp(3));
  if(isWifi){wifiState=detail;wifiBattery=charge;}else{btState=detail;btBattery=charge;}
  put(line,detail,-2,-2,0,0,0,0,0);put(line,charge,-2,-2,0,7,0,0,0);
  put(labels,line,-2,-2,0,0,1,0,0);
  put(tile,labels,0,-2,1,0,0,0,0);
  tap(tile,action);controls.add(tile);return tile;
 }
 /** Battery icon and percentage from the last printer check. Hidden when the printer did not report it. */
 void showBattery(TextView view,boolean connected,String battery){
  boolean known=connected&&!battery.isEmpty();
  view.setVisibility(known?View.VISIBLE:View.GONE);
  if(!known)return;
  int charge=Integer.parseInt(battery);boolean low=charge<=15;
  Icon icon=new Icon(Icon.BATTERY,dp(16),low?RED:INK);icon.charge=charge;
  view.setText(charge+"%");view.setTextColor(low?RED:INK);
  view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon,null,null,null);
 }
 void refreshLink(){
  for(int i=0;i<2;i++){
   boolean isWifi=i==0,selected=wireless==isWifi;
   int state=linkStates[i];String battery=charges[i];
   TextView text=isWifi?wifiState:btState;
   LinearLayout view=isWifi?wifi:bt;
   String detail=state==OK?"Connected":state==PROBLEM?(hints[i].isEmpty()?"Not connected":hints[i]):state==WORKING?"Checking…":selected?"Tap to check":"Tap to connect";
   text.setText(detail);text.setTextColor(state==OK?GREEN:state==PROBLEM?RED:MUTED);
   showBattery(isWifi?wifiBattery:btBattery,state==OK,battery);
   view.setContentDescription((isWifi?"Wi-Fi":"Bluetooth")+", "+detail
    +(state==OK&&!battery.isEmpty()?", battery "+battery+"%":""));
   view.setSelected(selected);view.setBackground(tab(selected));
  }
 }
 void refresh(){
  refreshLink();wide.setSelected(!custom&&!small);edge.setSelected(!custom&&small);customButton.setSelected(custom);
  // The + makes the one custom roll. After that its picture, with a pencil, takes over.
  boolean defined=prefs.contains("cw");
  addRoll.setVisibility(defined?View.GONE:View.VISIBLE);customButton.setVisibility(defined?View.VISIBLE:View.GONE);
  if(defined){
   int across=prefs.getInt("cw",1),along=prefs.getInt("ch",1);
   customArt.inGapMode=prefs.getBoolean("gap",true);customArt.aspect=across/(float)along;customArt.invalidate();
   customSize.setText(dimensions(across,along));
   customButton.setContentDescription("Custom roll, "+customSize.getText()+", "+(customArt.inGapMode?"Gaps between stickers":"Full black stripes"));
  }
  history.setVisibility(label==null?View.GONE:View.VISIBLE);buttons();
  for(View v:controls)enable(v,!busy);
  // Keep the connection status easy to read while it is checking.
  wifi.setAlpha(1f);bt.setAlpha(1f);
  enable(minus,!busy&&count>1);enable(plus,!busy&&count<99);
  copies.setText(String.valueOf(count));copies.setContentDescription(count+(count==1?" sticker":" stickers"));
  stepper.setVisibility(batch?View.GONE:View.VISIBLE);halt.setVisibility(batch?View.VISIBLE:View.GONE);
  boolean ready=label!=null&&!busy;
  print.setEnabled(ready);print.setTextColor(ready?WHITE:MUTED);
  print.setBackground(touch(shape(ready?BLUE:LINE,0,10),0x40ffffff));
  empty.setVisibility(label==null?View.VISIBLE:View.GONE);
  sizing.setVisibility(label==null?View.GONE:View.VISIBLE);
  tools.setVisibility(label==null?View.GONE:View.VISIBLE);
  describePosition();
  stage.setBackground(label==null?touch(PALE,0,0):shape(PALE,0,0));
  stage.setContentDescription(label==null?"Add label image":"Drag to position the image on the sticker");
 }

 // ---- Screen ----
 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setStatusBarColor(WHITE);getWindow().setNavigationBarColor(WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  prefs=getSharedPreferences("label",0);host=prefs.getString("ip","");mac=prefs.getString("bt","");
  custom=prefs.getBoolean("custom",false);small=prefs.getBoolean("small",true);wireless=prefs.getBoolean("wifi",true);

  LinearLayout page=box(true);page.setBackgroundColor(WHITE);
  put(page,header(),-1,-2,0,0,0,0,0);
  ScrollView scroll=new ScrollView(this);
  root=box(true);root.setPadding(0,0,0,dp(16));scroll.addView(root);
  put(page,scroll,-1,0,1,0,0,0,0);
  put(page,noticeRow(),-1,-2,0,0,0,0,0);
  put(page,footer(),-1,-2,0,0,0,0,0);

  // The preview sits on an edge-to-edge mat and takes the most room on the screen.
  stage=new FrameLayout(this);preview=new LabelView(this);stage.addView(preview,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout prompt=box(true);prompt.setGravity(Gravity.CENTER);prompt.setPadding(dp(16),dp(12),dp(16),dp(12));
  GradientDrawable blank=shape(WHITE,0,6);blank.setStroke(dp(1.5f),OFF,dp(6),dp(4));prompt.setBackground(blank);
  put(prompt,icon(Icon.IMAGE,32,BLUE),32,32,0,0,0,0,10);
  TextView add=text("Add label image",18,INK,true);add.setGravity(Gravity.CENTER);put(prompt,add,-2,-2,0,0,0,0,0);
  TextView help=text("Tap to choose a picture",13,MUTED,false);help.setGravity(Gravity.CENTER);
  put(prompt,help,-2,-2,0,0,3,0,0);
  FrameLayout.LayoutParams middle=new FrameLayout.LayoutParams(dp(256),-1,Gravity.CENTER_HORIZONTAL);
  middle.topMargin=middle.bottomMargin=dp(24);empty=prompt;stage.addView(prompt,middle);
  tap(stage,()->{if(label==null)choose();});stage.setOnTouchListener(new ImageDrag());controls.add(stage);
  int tall=Math.max(200,Math.min(340,getResources().getConfiguration().screenHeightDp*35/100));
  put(root,stage,-1,tall,0,0,0,0,0);

  // Sticker size and position, with undo and redo next to the preview they change.
  history=box(false);history.setPadding(dp(6),0,dp(4),0);
  caption=text("",14,INK,true);put(history,caption,0,-2,1,0,0,4,0);
  caption.setBackground(touch(WHITE,0,8));caption.setPadding(dp(10),dp(4),dp(10),dp(4));
  caption.setGravity(Gravity.CENTER_VERTICAL);caption.setMinimumHeight(dp(48));caption.setCompoundDrawablePadding(dp(10));
  caption.setCompoundDrawablesRelativeWithIntrinsicBounds(new Icon(Icon.EDIT,dp(18),BLUE),null,null,null);
  tap(caption,this::editPosition);
  undo=put(history,iconButton(Icon.UNDO,INK,"Undo",()->travel(false)),48,48,0,0,0,0,0);
  redo=put(history,iconButton(Icon.REDO,INK,"Redo",()->travel(true)),48,48,0,0,0,0,0);
  put(root,history,-1,-2,0,0,0,0,0);

  sizing=box(false);sizing.setPadding(dp(16),0,dp(16),0);
  put(sizing,text("Size",14,INK,true),-2,-2,0,0,0,0,0);
  sizeBar=new SeekBar(this);sizeBar.setContentDescription("Image size");
  sizeBar.setProgressTintList(ColorStateList.valueOf(BLUE));sizeBar.setThumbTintList(ColorStateList.valueOf(BLUE));
  sizeBar.setMin(20);controls.add(sizeBar);
  sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int value,boolean user){if(user){resize(value);if(!bar.isPressed())record();}}
   public void onStartTrackingTouch(SeekBar bar){}
   public void onStopTrackingTouch(SeekBar bar){record();}
  });
  put(sizing,sizeBar,0,48,1,0,0,0,0);
  percentage=text("",14,INK,true);percentage.setGravity(Gravity.CENTER);percentage.setSingleLine();
  percentage.setContentDescription("Enter image size percentage");
  // Looks 34 high but can be tapped anywhere in its 48.
  percentage.setBackground(touch(new InsetDrawable(shape(BACK,LINE,8),0,dp(7),0,dp(7)),0x1f1b1d1f));percentage.setPadding(0,0,0,0);
  tap(percentage,()->exact("Image size (%)",zoom,20,maxZoom,100,value->{resize(value);record();},value->picture(threshold,value)));controls.add(percentage);
  put(sizing,percentage,60,48,0,0,0,0,0);
  put(root,sizing,-1,-2,0,0,0,0,0);
  // Five edits in one row, then the two actions for a finished design.
  tools=box(true);tools.setPadding(dp(12),0,dp(12),0);
  LinearLayout edits=box(false);
  put(edits,tool(Icon.IMAGE,"Replace",true,this::choose),0,-1,1,0,0,0,0);
  put(edits,tool(Icon.ROTATE,"Rotate",true,this::rotate),0,-1,1,0,0,0,0);
  put(edits,tool(Icon.CENTER,"Center",true,()->{position(shift("x"),shift("y"));record();}),0,-1,1,0,0,0,0);
  put(edits,tool(Icon.DARKNESS,"Darkness",true,this::darkness),0,-1,1,0,0,0,0);
  invert=put(edits,tool(Icon.INVERT,"Invert",true,this::flip),0,-1,1,0,0,0,0);
  put(tools,edits,-1,-2,0,0,0,0,0);
  LinearLayout finish=box(false);
  saveButton=put(finish,tool(Icon.SAVE,"Save label",false,this::saveLabel),0,48,1,0,0,0,0);
  put(finish,rule(),1,20,0,0,0,0,0);
  put(finish,tool(Icon.BARCODE,"Check barcode",false,()->barcode()),0,48,1,0,0,0,0);
  put(tools,finish,-1,-2,0,0,2,0,0);put(tools,rule(),-1,1,0,4,4,4,0);
  put(root,tools,-1,-2,0,0,0,0,0);

  LinearLayout heading=box(false);heading.setPadding(dp(16),0,dp(4),0);heading.setMinimumHeight(dp(48));
  LinearLayout words=box(true);
  put(words,text("Loaded roll",15,INK,true),-1,-2,0,0,0,0,0);
  put(words,text("Match the back of your paper",12,MUTED,false),-1,-2,0,0,1,0,0);
  put(heading,words,0,-2,1,0,0,0,0);
  addRoll=iconButton(Icon.PLUS,BLUE,"Add custom roll",this::customRoll);controls.add(addRoll);
  put(heading,addRoll,48,48,0,0,0,0,0);put(root,heading,-1,-2,0,0,6,0,4);

  LinearLayout rolls=box(false);rolls.setPadding(dp(12),0,dp(12),0);
  wide=put(rolls,roll("Full stripe","48 × 25.4 mm","Line goes right across",false),0,-2,1,4,0,4,0);
  edge=put(rolls,roll("Edge marks","30 × 22.5 mm","Short marks on one side",true),0,-2,1,4,0,4,0);
  customArt=new RollArt(this,false);customTitle=text("Custom roll",13,INK,true);customSize=text("",12,MUTED,false);
  customButton=put(rolls,roll(customArt,customTitle,customSize,()->{
   if(custom)return;
   setRoll(2);promptCalibration();
  }),0,-2,1,4,0,4,0);
  // The pencil sits on the picture of the roll it changes.
  ImageView editRoll=iconButton(Icon.EDIT,BLUE,"Edit custom roll",this::customRoll);controls.add(editRoll);
  editRoll.setImageDrawable(new Icon(Icon.EDIT,dp(18),BLUE));
  editRoll.setBackground(touch(new InsetDrawable(shape(WHITE,LINE,16),dp(8)),0x1f1b1d1f));
  ((FrameLayout)customButton.getChildAt(0)).addView(editRoll,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.BOTTOM|Gravity.END));
  put(root,rolls,-1,-2,0,0,0,0,0);
  updates=new Updates(this);
  setContentView(page);refresh();
 }
 /** App name with saved labels and settings, above the two ways to connect. */
 View header(){
  LinearLayout h=box(true);h.setBackgroundColor(WHITE);
  LinearLayout top=box(false);top.setPadding(dp(16),dp(2),dp(4),0);
  TextView name=text("Zebra Label Print",19,INK,true);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
  put(top,name,0,-2,1,0,0,8,0);
  ImageView folder=iconButton(Icon.FOLDER,INK,"Saved labels",this::library);controls.add(folder);put(top,folder,48,48,0,0,0,0,0);
  ImageView gear=iconButton(Icon.GEAR,INK,"Printer settings",this::settings);controls.add(gear);put(top,gear,48,48,0,0,0,0,0);
  put(h,top,-1,-2,0,0,0,0,0);
  LinearLayout modes=box(false);
  wifi=put(modes,connectionTile(true,this::find),0,-1,1,0,0,0,0);wifi.setMinimumHeight(dp(50));
  bt=put(modes,connectionTile(false,this::paired),0,-1,1,0,0,0,0);bt.setMinimumHeight(dp(50));
  put(h,modes,-1,-2,0,0,0,0,0);
  return h;
 }
 View footer(){
  LinearLayout all=box(true);all.setBackgroundColor(WHITE);put(all,rule(),-1,1,0,0,0,0,0);
  LinearLayout bar=box(false);bar.setPadding(dp(16),dp(8),dp(16),dp(8));
  stepper=box(false);stepper.setBackground(shape(BACK,0,10));
  minus=put(stepper,iconButton(Icon.MINUS,INK,"Fewer stickers",()->step(-1)),48,52,0,0,0,0,0);
  copies=text("1",19,INK,true);copies.setGravity(Gravity.CENTER);
  copies.setBackground(touch(BACK,0,8));tap(copies,()->exact("Copies",count,1,99,1,value->{count=value;refresh();}));
  copies.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);put(stepper,copies,44,52,0,0,0,0,0);
  plus=put(stepper,iconButton(Icon.PLUS,INK,"More stickers",()->step(1)),48,52,0,0,0,0,0);
  repeat(minus,-1);repeat(plus,1);put(bar,stepper,-2,-2,0,0,0,12,0);
  halt=put(bar,button("Stop",false),140,52,0,0,0,12,0);halt.setTextColor(RED);
  halt.setOnClickListener(v->{
   stop=true;enable(halt,false);halt.setText("Stopping…");message("Stopping after this sticker…",WORKING);
  });
  print=put(bar,button("Print",true),0,52,1,0,0,0,0);print.setTextSize(18);
  tap(print,()->{
   if(label==null)return;
   printOptions();
  });
  put(all,bar,-1,-2,0,0,0,0,0);return all;
 }
 void step(int by){count=Math.max(1,Math.min(99,count+by));refresh();}
 void repeat(View v,int by){repeat(v,()->step(by));}
 void repeat(View v,Runnable action){
  v.setOnLongClickListener(x->{
   main.post(new Runnable(){public void run(){
    if(busy||!v.isPressed()||!v.isEnabled()||!v.isAttachedToWindow())return;
    action.run();main.postDelayed(this,110);
   }});
   return true;
  });
 }

 // ---- Image ----
 void select(boolean value){
  if(!custom&&value==small)return;
  setRoll(value?1:0);
  promptCalibration();
 }
 void promptCalibration(){
  String name=rollName();
  String hint=custom?"Check "+dimensions()+" and "+(small?"gaps.":"black stripes."):small?"Check for short marks at the edge.":"Check for a stripe across the entire roll.";
  confirm("Calibrate "+name+"?",hint+" Several stickers may feed. Cancel to keep the selection without moving paper.","Calibrate now",()->job("Calibrate"));
 }
 void choose(){
  try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),1);}
  catch(ActivityNotFoundException e){message("No file picker is available on this phone.",PROBLEM);}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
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
   count=1;turns=0;inverted=false;fit();resetHistory();
  }catch(Exception e){message("Could not open that image.",PROBLEM);}
 }
 void rotate(){
  if(source==null)return;
  turn(1);fit();record();
 }
 void turn(int steps){
  if(steps==0)return;
  turns=(turns+steps)%4;
  Matrix m=new Matrix();m.postRotate(90*steps);
  source=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),m,true);
 }
 Placement placement;
 LinearLayout sizing;
 SeekBar sizeBar;
 TextView percentage;
 Rect bounds;
 float baseScale;
 int zoom=100,maxZoom;
 void resize(int value){
  if(busy||source==null)return;
  int next=Math.max(20,Math.min(maxZoom,value));
  if(next==zoom)return;
  zoom=next;fit(true);
 }
 // Trim only matching blank margins. Preserve the original center and aspect ratio.
 Rect imageBounds(){
  int w=source.getWidth(),h=source.getHeight(),mx=w/2,my=h/2;
  int[] row=new int[w];
  boolean found=false;
  for(int y=0;y<h;y++){
   source.getPixels(row,0,w,0,y,w,1);
   for(int x=0;x<w;x++){
    int pixel=row[x];
    if((pixel>>>24)==0||(pixel&0xffffff)==0xffffff)continue;
    found=true;
    mx=Math.min(mx,Math.min(x,w-1-x));
    my=Math.min(my,Math.min(y,h-1-y));
    if(mx==0&&my==0)return new Rect(0,0,w,h);
   }
  }
  return found?new Rect(mx,my,w-mx,h-my):new Rect(0,0,w,h);
 }
 void position(int x,int y){
  if(placement==null||busy)return;
  placement.move(x,y);
  label.setPixels(placement.pixels,0,placement.width,0,0,placement.width,placement.height);
  preview.artwork=placement;preview.show(label);
  describePosition();
 }
 void describePosition(){
  if(placement==null)return;
  String size=dimensions();
  String hint="Drag or pinch image";
  int x=placement.x-shift("x"),y=placement.y-shift("y");
  if(x!=0||y!=0){
   hint=String.format(Locale.getDefault(),"%s %s mm   %s %s mm",
     x<0?"←":"→",Alignment.mm(Math.abs(x)),y<0?"↑":"↓",Alignment.mm(Math.abs(y)));
  }
  // Sticker size on the first line. Below it, how far the image has moved from the center.
  android.text.SpannableString lines=new android.text.SpannableString(size+"\n"+hint);
  int second=size.length()+1,plain=android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;
  lines.setSpan(new android.text.style.ForegroundColorSpan(MUTED),second,lines.length(),plain);
  lines.setSpan(new android.text.style.RelativeSizeSpan(12/14f),second,lines.length(),plain);
  caption.setText(lines);caption.setContentDescription("Edit image position, "+size+", "+hint);
 }
 final class ImageDrag implements View.OnTouchListener {
  float downX,downY,scale;
  int startX,startY;
  boolean tracking,moved,pinching;
  final ScaleGestureDetector pinch=new ScaleGestureDetector(Main.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   float percent;
   @Override public boolean onScaleBegin(ScaleGestureDetector detector){percent=zoom;return true;}
   @Override public boolean onScale(ScaleGestureDetector detector){
    percent=Math.max(20,Math.min(maxZoom,percent*detector.getScaleFactor()));
    resize(Math.round(percent));return true;
   }
  });
  {pinch.setQuickScaleEnabled(false);}
  final int slop=ViewConfiguration.get(Main.this).getScaledTouchSlop();
  @Override public boolean onTouch(View v,MotionEvent e){
   if(busy||placement==null)return false;
   float x=e.getX(),y=e.getY();
   if(tracking&&e.getActionMasked()!=MotionEvent.ACTION_DOWN){
    if(e.getPointerCount()>1)pinching=true;
    pinch.onTouchEvent(e);
    if(pinching){
     if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
      record();tracking=false;v.getParent().requestDisallowInterceptTouchEvent(false);
     }
     return true;
    }
   }
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:
     scale=preview.dotScale();
     if(scale<=0||!preview.sticker(scale).contains(x,y))return false;
     downX=x;downY=y;startX=placement.x;startY=placement.y;
     tracking=true;moved=pinching=false;pinch.onTouchEvent(e);
     v.getParent().requestDisallowInterceptTouchEvent(true);
     return true;
    case MotionEvent.ACTION_MOVE:
    case MotionEvent.ACTION_UP:
     if(!tracking)return false;
     float dx=x-downX,dy=y-downY;
     if(!moved&&dx*dx+dy*dy>slop*slop)moved=true;
     if(moved)position(startX+Math.round(dx/scale),startY+Math.round(dy/scale));
     if(e.getActionMasked()==MotionEvent.ACTION_UP){
      record();tracking=false;v.getParent().requestDisallowInterceptTouchEvent(false);
      if(!moved)v.performClick();
     }
     return true;
    case MotionEvent.ACTION_CANCEL:
     record();tracking=false;v.getParent().requestDisallowInterceptTouchEvent(false);
     return true;
    default:return tracking;
   }
  }
 }
 void fit(){fit(false);}
 void fit(boolean keepPosition){
  if(source==null)return;
  int w=widthDots(),h=heightDots();
  if(!keepPosition){
   label=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   bounds=inverted?new Rect(0,0,source.getWidth(),source.getHeight()):imageBounds();zoom=100;
   baseScale=Math.min((w-32f)/source.getWidth(),(h-24f)/source.getHeight());
   float limit=Math.min((w-16f)/bounds.width(),(h-16f)/bounds.height());
   maxZoom=Math.max(100,Math.min(300,(int)(100*limit/baseScale)));
   sizeBar.setMax(maxZoom);
  }
  sizeBar.setProgress(zoom);percentage.setText(zoom+"%");
  Placement old=placement;
  placement=new Placement(render(threshold,zoom),w,h);
  if(keepPosition&&old!=null)position(old.x,old.y);
  else position(shift("x"),shift("y"));
  if(!keepPosition)refresh();
 }
 /** Centered black and white dots for a darkness and size. Does not change the label. */
 int[] render(int darkness,int percent){
  int w=widthDots(),h=heightDots();
  float scale=baseScale*percent/100f;
  float x=bounds.width()*scale/2,y=bounds.height()*scale/2;
  Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  Canvas c=new Canvas(page);c.drawColor(WHITE);
  RectF image=new RectF(w/2f-x,h/2f-y,w/2f+x,h/2f+y);
  c.drawBitmap(source,bounds,image,new Paint(Paint.FILTER_BITMAP_FLAG));
  int[] px=new int[w*h];page.getPixels(px,0,w,0,0,w,h);page.recycle();
  for(int i=0;i<px.length;i++){
   int v=px[i];boolean black=(Color.red(v)*30+Color.green(v)*59+Color.blue(v)*11)<100*darkness;
   if(inverted&&image.contains(i%w+.5f,i/w+.5f))black=!black;
   px[i]=black?Color.BLACK:WHITE;
  }
  return px;
 }
 /** Preview of a change at the current position, kept separate from the label until applied. */
 Bitmap picture(int darkness,int percent){
  int w=widthDots(),h=heightDots();
  Placement copy=new Placement(render(darkness,percent),w,h);copy.move(placement.x,placement.y);
  Bitmap image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  image.setPixels(copy.pixels,0,w,0,0,w,h);return image;
 }
 int parseDarkness(EditText t){
  try{return Integer.parseInt(t.getText().toString());}catch(NumberFormatException e){return -1;}
 }
 void darkness(){
  if(label==null){message("Add an image first, then adjust darkness.");return;}
  LinearLayout body=sheet("Darkness","Slide until text and lines look clear.");
  LabelView sample=new LabelView(this);sample.setBackground(shape(PALE,LINE,16));sample.show(label);
  put(body,sample,-1,170,0,0,4,0,8);
  SeekBar s=new SeekBar(this);s.setMax(225);s.setProgress(threshold-20);s.setContentDescription("Darkness");
  s.setProgressTintList(ColorStateList.valueOf(BLUE));s.setThumbTintList(ColorStateList.valueOf(BLUE));
  put(body,s,-1,48,0,0,0,0,0);
  LinearLayout ends=box(false);put(ends,text("Lighter",13,MUTED,false),0,-2,1,12,0,0,0);
  put(ends,text("Darker",13,MUTED,false),-2,-2,0,0,0,12,0);put(body,ends,-1,-2,0,0,0,0,10);
  EditText strength=valueRow(body,"20 to 245","Darkness value",InputType.TYPE_CLASS_NUMBER,Icon.MINUS,"Lighter",Icon.PLUS,"Darker",
   (field,sign)->field.setText(String.valueOf(Math.max(20,Math.min(245,s.getProgress()+20+sign*5)))));
  strength.setText(String.valueOf(threshold));
  s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar bar,int value,boolean user){
    if(parseDarkness(strength)!=value+20)strength.setText(String.valueOf(value+20));
   }
   public void onStartTrackingTouch(SeekBar bar){}
   public void onStopTrackingTouch(SeekBar bar){}
  });
  watch(strength,()->{
   int value=parseDarkness(strength);
   if(value>=20&&value<=245){strength.setError(null);s.setProgress(value-20);sample.show(picture(value,zoom));}
  });
  LinearLayout row=box(false);Button reset=button("Reset",false),cancel=button("Cancel",false),done=button("Done",true);
  reset.setOnClickListener(v->strength.setText("155"));cancel.setOnClickListener(v->close());
  done.setOnClickListener(v->{
   int value=parseDarkness(strength);
   if(value<20||value>245){strength.setError("Enter 20 to 245");strength.requestFocus();return;}
   threshold=value;fit(true);record();close();
  });
  put(row,reset,0,52,1,0,0,8,0);put(row,cancel,0,52,1,0,0,8,0);put(row,done,0,52,1,0,0,0,0);
  put(body,row,-1,-2,0,0,4,0,0);
 }

 // ---- Sheets ----
 void close(){if(sheet!=null){sheet.dismiss();sheet=null;}}
 LinearLayout sheet(String title,String detail){
  close();
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  ScrollView scroll=new ScrollView(this);GradientDrawable g=new GradientDrawable();g.setColor(WHITE);
  float r=dp(16);g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});scroll.setBackground(g);
  LinearLayout body=box(true);body.setPadding(dp(20),dp(20),dp(20),dp(20));scroll.addView(body);
  put(body,text(title,19,INK,true),-1,-2,0,0,0,0,detail.isEmpty()?8:3);
  if(!detail.isEmpty())put(body,text(detail,14,MUTED,false),-1,-2,0,0,0,0,14);
  d.setContentView(scroll);Window w=d.getWindow();
  w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);w.setLayout(-1,-2);
  w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  w.setWindowAnimations(android.R.style.Animation_InputMethod);
  sheet=d;d.show();return body;
 }
 void option(LinearLayout body,int kind,String title,String detail,Runnable action){
  LinearLayout l=box(false);l.setMinimumHeight(dp(60));l.setPadding(0,dp(8),0,dp(8));
  l.setBackground(touch(WHITE,0,8));put(l,icon(kind,24,INK),24,24,0,0,0,16,0);
  LinearLayout words=box(true);put(words,text(title,16,INK,true),-1,-2,0,0,0,0,0);
  if(!detail.isEmpty())put(words,text(detail,13,MUTED,false),-1,-2,0,0,2,0,0);
  put(l,words,0,-2,1,0,0,8,0);put(l,icon(Icon.CHEVRON,18,OFF),20,20,0,0,0,0,0);
  l.setContentDescription(detail.isEmpty()?title:title+", "+detail);
  l.setOnClickListener(v->{close();if(!busy)action.run();});put(body,l,-1,-2,0,0,0,0,0);
 }
 /** One-line settings row, with its current value on the right when it has one. */
 TextView setting(LinearLayout body,int kind,String title,String value,Runnable action){
  LinearLayout l=box(false);l.setMinimumHeight(dp(48));l.setBackground(touch(WHITE,0,8));
  put(l,icon(kind,22,INK),24,24,0,0,0,16,0);
  put(l,text(title,16,INK,false),0,-2,1,0,6,8,6);
  TextView current=text(value,14,MUTED,false);current.setSingleLine();put(l,current,-2,-2,0,0,0,0,0);
  l.setContentDescription(value.isEmpty()?title:title+", "+value);
  l.setOnClickListener(v->{close();if(!busy)action.run();});put(body,l,-1,-2,0,0,0,0,0);return current;
 }
 void settingGroup(LinearLayout body,String title){
  put(body,rule(),-1,1,0,0,8,0,12);put(body,text(title,13,MUTED,true),-1,-2,0,0,0,0,2);
 }
 /** Cancel plus one clear action. The caller decides when the sheet closes. */
 void actions(LinearLayout body,String yes,Runnable action){
  LinearLayout row=box(false);Button no=button("Cancel",false),go=button(yes,true);
  no.setOnClickListener(v->close());go.setOnClickListener(v->{if(!busy)action.run();});
  put(row,no,0,52,1,0,0,5,0);put(row,go,0,52,1,5,0,0,0);put(body,row,-1,-2,0,0,4,0,0);
 }
 void confirm(String question,String detail,String yes,Runnable action){
  actions(sheet(question,detail),yes,()->{close();action.run();});
 }
 Updates updates;
 boolean checking,manualCheck;
 long lastCheck;
 @Override protected void onStart(){
  super.onStart();
  long now=SystemClock.elapsedRealtime();
  if(!busy&&startup==null&&(lastCheck==0||now-lastCheck>=60000)){
   lastCheck=now;
   startChecks();
  }
 }
 @Override protected void onResume(){
  super.onResume();
  long elapsed=System.currentTimeMillis()-prefs.getLong("lastUpdateCheck",0);
  if(elapsed<0||elapsed>=86400000L)checkUpdates(false);
 }
 void checkUpdates(boolean manual){
  if(manual){manualCheck=true;message("Checking for updates…",WORKING);}
  if(checking)return;
  checking=true;
  new Thread(()->{
   try{
    String next=updates.check();
    prefs.edit().putLong("lastUpdateCheck",System.currentTimeMillis()).putString("availableUpdate",next).apply();
    main.post(()->finishCheck(next,false));
   }catch(Exception e){main.post(()->finishCheck(null,true));}
  }).start();
 }
 void finishCheck(String next,boolean failed){
  checking=false;
  boolean requested=manualCheck;manualCheck=false;
  if(isDestroyed()||isFinishing()||busy)return;
  if(failed){
   if(requested)message("Can’t reach GitHub. Check your internet connection.",PROBLEM);
   return;
  }
  if(next==null){
   if(requested)message("Up to date  ·  v"+updates.installed,OK);
   return;
  }
  if(!hasWindowFocus()||(sheet!=null&&sheet.isShowing())){
   if(requested)message("Update available in Settings.");
   return;
  }
  if(requested)endProgress();
  confirm("Update to version "+next+"?","Download the signed Android app from GitHub. Open the download and choose Update to keep your settings.","Download",()->{
   try{
    android.net.Uri url=android.net.Uri.parse(Updates.RELEASES+"download/v"+next+"/ZebraLabelPrint.apk");
    startActivity(new Intent(Intent.ACTION_VIEW,url));
   }catch(ActivityNotFoundException e){message("Open GitHub in your browser to download the update.",PROBLEM);}
  });
 }
 void settings(){
  String name=rollName();
  LinearLayout b=sheet("Printer settings","");
  setting(b,Icon.PRINTER,"Check printer","",()->job("Check"));
  setting(b,Icon.WIFI,"Wi-Fi address",host.isEmpty()?"Not set":host,this::manual);
  settingGroup(b,"Loaded roll  ·  "+name);
  setting(b,Icon.CENTER,"Align this roll","",this::align);
  setting(b,Icon.CALIBRATE,"Calibrate selected roll","",this::promptCalibration);
  setting(b,Icon.FEED,"Feed one sticker","",
   ()->confirm("Feed one sticker?","One blank sticker will come out.","Feed",()->job("Feed")));
  setting(b,Icon.RETRACT,"Retract 3 mm","",
   ()->confirm("Pull paper back 3 mm?","Make sure nothing is holding the paper.","Retract",()->job("Retract")));
  settingGroup(b,"App");
  String latest=prefs.getString("availableUpdate",null);
  TextView version=setting(b,Icon.DOWNLOAD,"Check for updates",latest==null?"v"+updates.installed:"v"+latest+" ready",()->checkUpdates(true));
  if(latest!=null)version.setTextColor(BLUE);
 }

 // ---- Connection ----
 void manual(){
  LinearLayout body=sheet("Wi-Fi address","Enter the IP address shown on the printer.");
  EditText e=new EditText(this);e.setSingleLine();e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
  e.setText(host);e.setSelection(e.length());e.setHint("192.168.1.50");styleField(e);put(body,e,-1,56,0,0,0,0,14);
  actions(body,"Connect",()->{
   String ip=e.getText().toString().trim();
   if(!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")){e.setError("Use four numbers, like 192.168.1.50");return;}
   close();connect(ip);
  });
  sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
  e.requestFocus();
 }
 void connect(String ip){wireless=true;host=ip;refresh();job("Check");}
 void find(){
  if(busy)return;
  stopChecks();busy=true;wireless=true;showLink(WORKING);refresh();message("Finding printers…",WORKING);
  new Thread(()->{
   Set<String> found=new LinkedHashSet<>();
   try{found.addAll(new WifiPrinter(this).discover(host));}catch(Exception ignored){}
   main.post(()->{
    busy=false;if(isDestroyed()||isFinishing())return;
    refresh();
    if(found.isEmpty()){
     if(!host.isEmpty()){connect(host);return;}
     showLink(PROBLEM);message("No Wi-Fi printer found. Enter its address.",PROBLEM);manual();return;
    }
    if(found.size()==1){connect(found.iterator().next());return;}
    showLink(INFO);endProgress();
    LinearLayout body=sheet("Choose your printer",found.size()+" printers found on Wi-Fi.");
    for(String ip:found)option(body,Icon.PRINTER,"Zebra ZQ610",ip.equals(host)?ip+" · last used":ip,()->connect(ip));
   });
  }).start();
 }
 protected boolean allowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0;}
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
  super.onRequestPermissionsResult(request,permissions,results);
  if(request==3&&allowed())paired();else message("Allow nearby devices to use Bluetooth.",PROBLEM);
 }
 void paired(){
  if(busy)return;stopChecks();
  if(!allowed()){requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},3);return;}
  BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
  if(a==null){message("This phone does not have Bluetooth.",PROBLEM);return;}
  if(!a.isEnabled()){setLink(1,PROBLEM,"","Bluetooth off");bluetoothHelp("Turn on Bluetooth","Turn it on in phone settings, then come back.");return;}
  Set<BluetoothDevice> devices=a.getBondedDevices();
  if(devices==null||devices.isEmpty()){bluetoothHelp("Pair your Zebra first","Pair the printer in phone settings, then come back.");return;}
  LinearLayout body=sheet("Choose your Zebra","Printers and devices paired with this phone.");
  for(BluetoothDevice device:devices){
   String address=device.getAddress(),name=device.getName();
   option(body,Icon.BLUETOOTH,name==null?"Unnamed device":name,address.equals(mac)?address+" · last used":address,()->{
    wireless=false;mac=address;refresh();job("Check");
   });
  }
 }
 void bluetoothHelp(String title,String detail){
  confirm(title,detail,"Open settings",()->{
   try{startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));}
   catch(ActivityNotFoundException e){message("Open Bluetooth in your phone settings.",PROBLEM);}
  });
 }
 BluetoothSocket bluetoothSocket(String address)throws IOException{
  return BluetoothAdapter.getDefaultAdapter().getRemoteDevice(address).createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));
 }
 Printer open()throws Exception{
  if(wireless)return new WifiPrinter(this).connect(host);
  BluetoothSocket socket=bluetoothSocket(mac);
  Runnable timeout=()->{try{socket.close();}catch(Exception ignored){}};
  main.postDelayed(timeout,15000);
  try{socket.connect();return new Printer(socket,socket.getInputStream(),socket.getOutputStream());}
  catch(Exception e){timeout.run();throw e;}finally{main.removeCallbacks(timeout);}
 }

 boolean custom,inverted;
 int turns;
 LinearLayout customButton;
 ImageView addRoll;
 RollArt customArt;
 TextView customTitle,customSize;
 ImageView undo,redo;
 LinearLayout invert,saveButton;
 final Deque<int[]> past=new ArrayDeque<>(),future=new ArrayDeque<>();
 int[] last;
 int rollIndex(){return custom?2:small?1:0;}
 String rollName(){return custom?"Custom roll":small?"Edge marks":"Full stripe";}
 int widthDots(){return custom?prefs.getInt("cw",0):small?240:384;}
 int heightDots(){return custom?prefs.getInt("ch",0):small?180:203;}
 String dimensions(){return dimensions(widthDots(),heightDots());}
 static String dimensions(int across,int along){
  return String.format(Locale.US,"%.1f × %.1f mm",across/8f,along/8f).replace(".0 "," ");
 }
 String rollKey(){return "roll"+rollIndex()+"."+widthDots()+"."+heightDots()+"."+small;}
 int shift(String axis){return prefs.getInt(rollKey()+axis,0);}
 void setRoll(int index){
  custom=index==2;small=custom?prefs.getBoolean("gap",true):index==1;
  prefs.edit().putBoolean("custom",custom).putBoolean("small",small).apply();
  fit();resetHistory();refresh();
 }
 int dots(EditText field){
  try{return Math.round(Float.parseFloat(field.getText().toString().replace(',','.'))*8);}
  catch(Exception e){return 0;}
 }
 void customRoll(){
  LinearLayout b=sheet("Custom roll","Measure the white sticker only, not the backing paper.");
  StickerSizer drawing=new StickerSizer(this);drawing.setBackground(shape(PALE,LINE,16));
  drawing.setContentDescription("Drag the blue corner to resize the sticker");
  // On short screens, keep Cancel and Save roll visible without scrolling.
  int screen=getResources().getConfiguration().screenHeightDp;boolean compact=screen<=720;
  put(b,drawing,-1,compact?136:Math.max(176,Math.min(240,screen*28/100)),0,0,0,0,compact?4:6);
  TextView spec=put(b,text("",13,MUTED,true),-1,-2,0,0,0,0,compact?4:8);spec.setGravity(Gravity.CENTER);
  int decimal=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
  EditText width=valueRow(b,"Width (mm)","Width across the roll (12–48 mm)",decimal,Icon.MINUS,"Narrower",Icon.PLUS,"Wider",
   (field,sign)->field.setText(Alignment.mm(StickerSizer.clamp(drawing.w+sign*4,StickerSizer.MIN_W,StickerSizer.MAX_W))));
  EditText height=valueRow(b,"Height (mm)","Height along the feed (10–100 mm)",decimal,Icon.MINUS,"Shorter",Icon.PLUS,"Taller",
   (field,sign)->field.setText(Alignment.mm(StickerSizer.clamp(drawing.h+sign*4,StickerSizer.MIN_H,StickerSizer.MAX_H))));
  if(prefs.contains("cw")){width.setText(Alignment.mm(prefs.getInt("cw",0)));height.setText(Alignment.mm(prefs.getInt("ch",0)));}
  put(b,text("Between stickers, on the back",14,INK,true),-1,-2,0,0,4,0,0);
  RadioGroup type=new RadioGroup(this);
  for(String name:new String[]{"Gaps between stickers","Full black stripes"}){
   RadioButton button=new RadioButton(this);button.setText(name);button.setId(View.generateViewId());
   button.setTextSize(15);button.setTextColor(INK);button.setMinHeight(dp(48));button.setButtonTintList(ColorStateList.valueOf(BLUE));
   type.addView(button,new RadioGroup.LayoutParams(-1,-2));
  }
  type.check(type.getChildAt(prefs.getBoolean("gap",true)?0:1).getId());put(b,type,-1,-2,0,0,0,0,compact?2:10);
  Runnable render=()->{
   int w=dots(width),h=dots(height);
   boolean goodWidth=w>=96&&w<=384,goodHeight=h>=80&&h<=800;
   if(goodWidth)drawing.w=w;
   if(goodHeight)drawing.h=h;
   drawing.known=goodWidth&&goodHeight;
   drawing.gaps=type.getCheckedRadioButtonId()==type.getChildAt(0).getId();drawing.invalidate();
   boolean wrong=(!goodWidth&&width.length()>0)||(!goodHeight&&height.length()>0);
   spec.setTextColor(wrong?RED:MUTED);
   spec.setText(wrong?"Width 12 to 48 mm, height 10 to 100 mm":"Drag the blue corner or type exact sizes");
  };
  drawing.changed=()->{
   // Read both first. Setting one field redraws from the other field's old value.
   String w=Alignment.mm(drawing.w),h=Alignment.mm(drawing.h);
   width.setText(w);height.setText(h);
  };
  watch(width,render);watch(height,render);type.setOnCheckedChangeListener((group,id)->render.run());render.run();
  actions(b,"Save roll",()->{
   int w=dots(width),h=dots(height);
   if(w<96||w>384){width.setError("Enter 12 to 48 mm");return;}
   if(h<80||h>800){height.setError("Enter 10 to 100 mm");return;}
   boolean gap=type.getCheckedRadioButtonId()==type.getChildAt(0).getId();
   SharedPreferences.Editor edit=prefs.edit();
   if(w!=prefs.getInt("cw",0)||h!=prefs.getInt("ch",0)||gap!=prefs.getBoolean("gap",true))edit.remove("pitch");
   edit.putInt("cw",w).putInt("ch",h).putBoolean("gap",gap).apply();
   close();setRoll(2);message("Custom roll selected. Calibrate after loading.");
  });
 }
 void align(){align(new int[]{shift("x"),shift("y")});}
 int[] pendingGuide;
 void align(int[] offset){new Alignment(this,true,offset);}
 void editPosition(){
  if(placement!=null)new Alignment(this,false,new int[]{placement.x-shift("x"),placement.y-shift("y")});
 }
 static void watch(EditText field,Runnable changed){
  field.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(android.text.Editable s){changed.run();}
  });
 }
 void exact(String title,int current,int min,int max,int reset,java.util.function.IntConsumer apply){
  exact(title,current,min,max,reset,apply,null);
 }
 /** Exact value entry. When a picture is supplied, it previews each value before Apply. */
 void exact(String title,int current,int min,int max,int reset,java.util.function.IntConsumer apply,
   java.util.function.IntFunction<Bitmap> picture){
  LinearLayout body=sheet(title,"Enter a value from "+min+" to "+max+".");
  LabelView sample=picture==null?null:new LabelView(this);
  if(sample!=null){
   sample.setBackground(shape(PALE,LINE,16));sample.show(picture.apply(current));put(body,sample,-1,150,0,0,0,0,10);
  }
  EditText input=new EditText(this);input.setInputType(InputType.TYPE_CLASS_NUMBER);
  styleValue(input);input.setTextSize(23);input.setContentDescription(title);
  int[] shown={current};
  int amount=picture==null?1:5;
  LinearLayout line=box(false);
  put(line,stepButton(Icon.MINUS,"Decrease",()->input.setText(String.valueOf(Math.max(min,shown[0]-amount)))),56,56,0,0,0,8,0);
  put(line,input,0,56,1,0,0,0,0);
  put(line,stepButton(Icon.PLUS,"Increase",()->input.setText(String.valueOf(Math.min(max,shown[0]+amount)))),56,56,0,8,0,0,0);
  put(body,line,-1,-2,0,0,0,0,10);
  LinearLayout options=box(false);
  int[] values=picture==null?new int[]{1,5,10,25}:max==reset?new int[]{min,reset}:new int[]{min,reset,max};
  for(int value:values){
   Button choice=button(value+(picture==null?"":"%"),false);
   choice.setOnClickListener(v->{input.setText(String.valueOf(value));input.selectAll();});
   put(options,choice,0,48,1,2,0,2,0);
  }
  put(body,options,-1,-2,0,0,0,0,10);
  watch(input,()->{
   int value;
   try{value=Integer.parseInt(input.getText().toString());}catch(NumberFormatException e){value=min-1;}
   for(int i=0;i<values.length;i++)mark(options.getChildAt(i),values[i]==value);
   if(value<min||value>max)return;
   input.setError(null);
   if(sample!=null&&value!=shown[0])sample.show(picture.apply(value));
   shown[0]=value;
  });
  input.setText(String.valueOf(current));
  actions(body,"Apply",()->{
   int value;
   try{value=Integer.parseInt(input.getText().toString());}catch(NumberFormatException e){value=min-1;}
   if(value<min||value>max){input.setError("Enter "+min+" to "+max);return;}
   close();apply.accept(value);
  });
  // Keep the keyboard closed so Apply stays visible. Tapping the value selects it all.
  sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  body.setFocusableInTouchMode(true);body.requestFocus();
 }
 int[] snapshot(){return new int[]{threshold,zoom,turns,inverted?1:0,placement.x,placement.y};}
 void buttons(){
  if(undo==null)return;
  enable(undo,!busy&&!past.isEmpty());enable(redo,!busy&&!future.isEmpty());
  invert.setSelected(inverted);invert.setBackground(touch(inverted?PALE:WHITE,0,10));
 }
 void resetHistory(){past.clear();future.clear();last=placement==null?null:snapshot();buttons();}
 void record(){
  if(placement==null)return;
  int[] next=snapshot();
  if(last!=null&&!Arrays.equals(last,next)){past.push(last);if(past.size()>50)past.removeLast();future.clear();}
  last=next;buttons();
 }
 void travel(boolean forward){
  Deque<int[]> from=forward?future:past;
  if(from.isEmpty())return;
  (forward?past:future).push(last);int[] state=from.pop();
  turn((state[2]-turns+4)%4);threshold=state[0];inverted=state[3]==1;
  fit();resize(state[1]);position(state[4],state[5]);last=snapshot();buttons();
 }
 void flip(){
  int x=placement.x,y=placement.y,z=zoom;
  inverted=!inverted;fit();resize(z);position(x,y);record();
 }
 void barcode(){
  if(label==null)return;
  busy=true;refresh();message("Checking image…",WORKING);
  new Thread(()->{
   String original=null,result=null;

   try{original=Barcode.read(source);result=Barcode.read(label);}catch(RuntimeException e){result=null;}
   boolean ok=result!=null&&(original==null||original.equals(result));
   main.post(()->{
    if(isDestroyed()||isFinishing())return;
    busy=false;refresh();
    String problem="Could not verify the barcode. Try enlarging it or adjusting darkness.";
    message(ok?"Barcode readable in preview. Scan a test sticker to confirm.":problem,ok?OK:PROBLEM);
   });
  }).start();
 }
 void printOptions(){
  if(count==1){job("Print");return;}
  int copies=count;
  LinearLayout b=sheet("Print "+copies+" stickers?","Print one first to check it, or print them all now. You can stop between stickers.");
  Button first=button("Print one first",true),all=button("Print all",false),cancel=button("Cancel",false);
  tap(first,()->{close();job("Print",1,copies-1,label);});
  tap(all,()->{close();job("Print");});
  cancel.setOnClickListener(v->close());cancel.setTextColor(MUTED);cancel.setBackground(touch(WHITE,0,14));
  put(b,first,-1,54,0,0,0,0,8);put(b,all,-1,54,0,0,0,0,4);put(b,cancel,-1,48,0,0,0,0,0);
 }
 void library(){
  LinearLayout b=sheet("Saved labels","Tap a label to open it. Labels you save are stored on this phone.");
  File[] files=getFilesDir().listFiles((dir,name)->name.matches("label[0-9]+[.]preview"));
  if(files==null)files=new File[0];
  Arrays.sort(files,Collections.reverseOrder());
  EditText search=new EditText(this);
  ImageView clear=iconButton(Icon.PLUS,MUTED,"Clear search",()->{search.setText("");search.requestFocus();});
  addSearch(b,search,clear);
  ScrollView results=pinHeader(b);
  LinearLayout list=box(true);results.addView(list);
  TextView noMatch=put(list,text("",16,INK,true),-1,-2,0,0,8,0,0);
  noMatch.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);noMatch.setVisibility(View.GONE);
  TextView noMatchHelp=put(list,text("Try another name or clear the search.",14,MUTED,false),-1,-2,0,0,4,0,12);
  noMatchHelp.setVisibility(View.GONE);
  List<View> rows=new ArrayList<>();List<String> names=new ArrayList<>();
  for(File file:files){
   String id=file.getName().split("[.]")[0];
   String title=prefs.getString(id,"Label");
   LinearLayout row=labelRow(BitmapFactory.decodeFile(file.getPath()),title,()->loadLabel(id));
   Button remove=button("Delete",false);remove.setTextSize(14);remove.setTextColor(RED);
   remove.setBackground(touch(WHITE,0,8));remove.setContentDescription("Delete "+title);
   tap(remove,()->confirm("Delete saved label?","The original image stays on your phone.","Delete",()->{
    file.delete();deleteFile(id+".png");prefs.edit().remove(id).remove(id+".state").apply();library();
   }));
   put(row,remove,-2,48,0,0,0,0,0);put(list,row,-1,-2,0,0,0,0,0);
   rows.add(row);names.add(title.toLowerCase(Locale.ROOT));
  }
  try{
   BuiltInLabels builtIn=new BuiltInLabels(getAssets());
   for(String file:builtIn.files()){
    String title=BuiltInLabels.title(file);
    LinearLayout row=labelRow(builtIn.image(file),title,()->loadBuiltIn(file));
    put(row,text("Built in",14,MUTED,false),-2,-2,0,0,0,8,0);put(list,row,-1,-2,0,0,0,0,0);
    rows.add(row);names.add(title.toLowerCase(Locale.ROOT));
   }
  }catch(IOException e){message("Could not open the built-in labels. Reinstall the app.",PROBLEM);}
  // Rows keep their decoded thumbnails. Searching only shows or hides them.
  watch(search,()->{
   String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
   boolean found=false;
   for(int i=0;i<rows.size();i++){
    boolean match=names.get(i).contains(query);found|=match;
    rows.get(i).setVisibility(match?View.VISIBLE:View.GONE);
   }
   clear.setVisibility(search.length()==0?View.INVISIBLE:View.VISIBLE);
   noMatch.setVisibility(found?View.GONE:View.VISIBLE);noMatchHelp.setVisibility(found?View.GONE:View.VISIBLE);
   if(!found)noMatch.setText("No matching labels");
   results.scrollTo(0,0);
  });
  // Keep the opening height so the search field does not move as results change.
  results.post(()->results.setMinimumHeight(results.getHeight()));
  // Open the keyboard only when the search field is tapped.
  sheet.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  b.setFocusableInTouchMode(true);b.requestFocus();
 }
 LinearLayout labelRow(Bitmap picture,String title,Runnable open){
  LinearLayout row=box(false);row.setPadding(0,dp(6),0,dp(6));row.setBackground(touch(WHITE,0,8));
  ImageView img=new ImageView(this);img.setImageBitmap(picture);
  img.setBackground(shape(WHITE,LINE,4));img.setPadding(dp(3),dp(3),dp(3),dp(3));
  put(row,img,76,52,0,0,0,14,0);
  TextView name=text(title,15,INK,true);
  name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
  put(row,name,0,-2,1,0,0,4,0);
  row.setContentDescription("Open "+title);tap(row,open);return row;
 }
 void addSearch(LinearLayout body,EditText search,ImageView clear){
  LinearLayout field=box(false);field.setBackground(shape(BACK,LINE,14));
  search.setSingleLine();search.setInputType(InputType.TYPE_CLASS_TEXT);
  search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
  search.setHint("Search labels");search.setContentDescription("Search labels");
  search.setTextSize(16);search.setTextColor(INK);search.setHintTextColor(MUTED);
  search.setBackground(null);search.setPadding(dp(16),0,dp(4),0);
  clear.setRotation(45);clear.setVisibility(View.INVISIBLE); // A plus turned 45 degrees is a cross.
  put(field,search,0,48,1,0,0,0,0);put(field,clear,48,48,0,0,0,0,0);
  put(body,field,-1,-2,0,0,0,0,12);
 }
 /** Keeps the current sheet content fixed at the top and returns a scrolling area below it. */
 ScrollView pinHeader(LinearLayout body){
  ScrollView outer=(ScrollView)body.getParent();Drawable background=outer.getBackground();
  outer.setBackground(null);outer.removeView(body);
  body.setBackground(background);sheet.setContentView(body);
  return put(body,new ScrollView(this),-1,0,1,0,0,0,0);
 }
 void saveLabel(){
  LinearLayout b=sheet("Save label","Give this design a name.");
  EditText name=new EditText(this);name.setHint("Label name");styleField(name);
  put(b,name,-1,52,0,0,0,0,12);
  actions(b,"Save",()->{
   String title=name.getText().toString().trim();
   if(title.isEmpty()){name.setError("Enter a name");return;}
   writeLabel(name,title);
  });
 }
 void writeLabel(EditText name,String title){
   String id="label"+System.currentTimeMillis();
   try(FileOutputStream image=openFileOutput(id+".png",0);FileOutputStream thumb=openFileOutput(id+".preview",0)){
    if(!source.compress(Bitmap.CompressFormat.PNG,100,image)||!label.compress(Bitmap.CompressFormat.PNG,100,thumb))throw new IOException();
    String state=rollKey()+","+threshold+","+zoom+","+inverted+","+(placement.x-shift("x"))+","+(placement.y-shift("y"));
    prefs.edit().putString(id,title).putString(id+".state",state).apply();close();message("Label saved.",OK);
   }catch(IOException e){deleteFile(id+".png");deleteFile(id+".preview");name.setError("Could not save label");}
 }
 void loadLabel(String id){
  close();
  try{
   String[] a=prefs.getString(id+".state","").split(",");
   int index=a[0].charAt(4)-'0';
   if(index==2&&!a[0].equals("roll2."+prefs.getInt("cw",0)+"."+prefs.getInt("ch",0)+"."+prefs.getBoolean("gap",true))){
    message("Restore this label’s custom roll size first.",PROBLEM);return;
   }
   Bitmap next=BitmapFactory.decodeFile(getFileStreamPath(id+".png").getPath());
   if(next==null)throw new IOException();
   source=next;turns=0;count=1;threshold=Integer.parseInt(a[1]);inverted=Boolean.parseBoolean(a[3]);
   setRoll(index);resize(Integer.parseInt(a[2]));position(Integer.parseInt(a[4])+shift("x"),Integer.parseInt(a[5])+shift("y"));
   resetHistory();message("Check that "+rollName()+" is loaded.");
  }catch(Exception e){message("Could not open saved label.",PROBLEM);}
 }
 void loadBuiltIn(String file){
  close();
  try{
   source=new BuiltInLabels(getAssets()).image(file);
   turns=0;count=1;threshold=155;inverted=false;
   setRoll(1);message("Check that "+rollName()+" is loaded.");
  }catch(IOException e){message("Could not open this label. Reinstall the app.",PROBLEM);}
 }

 // ---- Printer jobs ----
 void job(String task){job(task,count,0,label);}
 void job(String task,int total,int rest,Bitmap art){
  if(busy)return;
  stopChecks();
  boolean guide=task.equals("Guide"),printing=guide||task.equals("Print");
  if((printing||task.equals("Feed"))&&custom&&!prefs.contains("pitch")){promptCalibration();return;}
  if(task.equals("Check")&&custom&&!prefs.contains("pitch")){message("Calibrate the custom roll after loading.",PROBLEM);return;}
  if(printing&&art==null)return;
  if(wireless&&host.isEmpty()){find();return;}
  if(!wireless&&(!allowed()||mac.isEmpty())){paired();return;}
  boolean marks=small;
  busy=true;stop=false;batch=printing&&total>1;
  showLink(WORKING);halt.setText("Stop");enable(halt,true);refresh();message("Checking printer…",WORKING);
  new Thread(()->{
   int done=0;
   try(Printer p=open()){
    Runnable timeout=()->{try{p.close();}catch(Exception ignored){}};
    main.postDelayed(timeout,20000);
    try{
     p.identify();
     if(custom){p.customHeight=heightDots();p.customPitch=prefs.getInt("pitch",0);}
     String power=p.get("power.relative_state_of_charge");
     main.post(()->setLink(wireless?0:1,OK,power,""));
     prefs.edit().putBoolean("wifi",wireless).putString(wireless?"ip":"bt",wireless?host:mac).apply();
     if(task.equals("Calibrate")){message("Calibrating…",WORKING);p.calibrate(marks);if(custom)prefs.edit().putInt("pitch",p.customPitch).apply();message("Roll calibrated",OK);}
     else if(task.equals("Retract")){p.ready(marks,true);p.send("! U1 REVERSE 24");message("Check the paper edge.");}
     else if(task.equals("Feed")){p.ready(marks,false);p.send("~PH");message("Check that one sticker moved.");}
     else if(printing){
      int w=art.getWidth(),h=art.getHeight();int[] pixels=new int[w*h];
      art.getPixels(pixels,0,w,0,0,w,h);String zpl=Printer.format(pixels,w,h);
      while(done<total&&!stop){
       main.removeCallbacks(timeout);main.postDelayed(timeout,20000);
       message(total==1?"Printing…":"Printing "+(done+1)+" of "+total+"…",WORKING);p.print(zpl,marks);done++;
      }
      message(done<total?"Stopped. Printed "+done+" of "+total+".":total==1?"Sticker printed.":"Printed "+done+" stickers.",done<total?NOTICE:OK);
     }else{p.ready(marks,false);message("Printer ready",OK);}
    }finally{main.removeCallbacks(timeout);}
   }catch(Exception e){
    if(!(e instanceof Printer.PaperIssue))main.post(()->showLink(PROBLEM));
    String reason=e instanceof Printer.PaperIssue||e.getClass()==IOException.class?e.getMessage():"Check the printer connection.";
    // If the link drops after the last sticker, the text says it printed, so do not show it as a problem.
    message(printing?Printer.printError(e,done,total):reason,printing&&done==total?OK:PROBLEM);
   }finally{
    int printed=done;
    main.post(()->{
     if(isDestroyed()||isFinishing())return;
     busy=false;batch=false;if(printing&&!guide)count=1;refresh();
     if(guide&&printed==1)align(pendingGuide);
     if(printed==1&&rest>0&&!stop)confirm("Does it look right?","Print the remaining "+rest+" stickers?","Print "+rest,()->job("Print",rest,0,art));
    });
   }
  }).start();
 }
 @Override protected void onDestroy(){stopChecks();for(Runnable task:expire)main.removeCallbacks(task);stop=true;close();super.onDestroy();}
}
