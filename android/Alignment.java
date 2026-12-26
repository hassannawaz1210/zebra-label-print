package app.zebralabelprint.mobile;

import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import static app.zebralabelprint.mobile.Main.*;

/** Edit a private copy until Save. The test print uses exactly the guide raster. */
final class Alignment {
 final Main app;
 final boolean roll;
 final int w,h;
 final int[] offset,base;
 final EditText[] fields=new EditText[2];
 final Placement art;
 final Bitmap paper;
 final LabelView preview;
 final TextView hint;
 final Button save,test,mode,reset;
 boolean updating,showArt;
 float startX,startY;
 int oldX,oldY;

 Alignment(Main a,boolean forRoll,int[] initial){
  app=a;roll=forRoll;offset=initial.clone();w=a.widthDots();h=a.heightDots();
  Placement current=a.placement;
  art=current==null?null:new Placement(current.original,w,h);
  base=roll?(art==null?new int[2]:new int[]{current.x-a.shift("x"),current.y-a.shift("y")}):new int[]{a.shift("x"),a.shift("y")};
  showArt=!roll||art!=null;
  paper=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  LinearLayout body=a.sheet(roll?"Align "+a.rollName():"Image position",
   a.dimensions()+"  ·  "+(roll?"Applies to this roll":"Only this image"));
  mode=a.button("",false);mode.setTextSize(15);
  mode.setOnClickListener(v->{showArt=!showArt;update();});
  preview=new LabelView(a);preview.axes=true;preview.setBackground(a.shape(PALE,LINE,16));
  preview.setContentDescription("Drag to adjust position");
  preview.setOnTouchListener(this::drag);
  a.put(body,preview,-1,Math.max(170,Math.min(250,a.getResources().getConfiguration().screenHeightDp*27/100)),0,0,0,0,4);
  LinearLayout summary=a.box(false);
  hint=a.put(summary,a.text("",14,MUTED,true),0,-2,1,4,0,4,0);
  hint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  reset=a.button("Reset to zero",false);reset.setTextSize(14);reset.setTextColor(BLUE);
  reset.setBackground(a.touch(WHITE,0,12));reset.setOnClickListener(v->set(0,0));
  a.put(summary,reset,-2,48,0,0,0,0,0);a.put(body,summary,-1,-2,0,0,0,0,4);
  int type=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL;
  // Each tap moves a quarter millimeter. Typed values are accurate to an eighth.
  fields[0]=a.valueRow(body,"Left / right (mm)","Horizontal offset",type,Icon.LEFT,"Move left",Icon.RIGHT,"Move right",
   (field,sign)->set(offset[0]+sign*2,offset[1]));
  fields[1]=a.valueRow(body,"Up / down (mm)","Vertical offset",type,Icon.UP,"Move up",Icon.DOWN,"Move down",
   (field,sign)->set(offset[0],offset[1]+sign*2));
  for(EditText input:fields)watch(input,()->{if(!updating)update();});
  test=a.button("Print one guide",false);test.setTextSize(15);
  test.setOnClickListener(v->{
   if(showArt){showArt=false;update();return;}
   a.close();a.pendingGuide=offset.clone();a.job("Guide",1,0,paper);
  });
  if(roll){
   LinearLayout guide=a.box(false);
   if(art!=null)a.put(guide,mode,0,48,1,0,0,0,0);
   a.put(guide,test,0,48,1,art==null?0:8,0,0,0);a.put(body,guide,-1,-2,0,0,0,0,8);
  }
  LinearLayout actions=a.box(false);
  Button cancel=a.button("Cancel",false);cancel.setOnClickListener(v->a.close());
  save=a.button(roll?"Save":"Apply",true);save.setOnClickListener(v->apply());
  a.put(actions,cancel,0,50,1,0,0,4,0);a.put(actions,save,0,50,1,4,0,0,0);
  a.put(body,actions,-1,-2,0,0,0,0,0);set(initial[0],initial[1]);
 }
 void apply(){
  if(roll){
   app.prefs.edit().putInt(app.rollKey()+"x",offset[0]).putInt(app.rollKey()+"y",offset[1]).apply();
   app.position(base[0]+offset[0],base[1]+offset[1]);app.resetHistory();
   app.message("Alignment saved for "+app.rollName()+".");
  }else{app.position(base[0]+offset[0],base[1]+offset[1]);app.record();}
  app.close();
 }
 boolean drag(View v,MotionEvent e){
  float scale=preview.dotScale();if(scale<=0)return false;
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    startX=e.getX();startY=e.getY();oldX=offset[0];oldY=offset[1];
    v.getParent().requestDisallowInterceptTouchEvent(true);return true;
   case MotionEvent.ACTION_MOVE:
    int lastX=offset[0],lastY=offset[1];
    set(oldX+Math.round((e.getX()-startX)/scale),oldY+Math.round((e.getY()-startY)/scale));
    // A light tick makes the zero position easy to find by touch.
    if((lastX!=0&&offset[0]==0)||(lastY!=0&&offset[1]==0))v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    return true;
   case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
    v.getParent().requestDisallowInterceptTouchEvent(false);return true;
   default:return true;
  }
 }
 int clamp(int axis,int value){
  if(roll)return Math.max(-32,Math.min(32,value));
  if(art.left>=art.right)return -base[axis];
  int min=Placement.MARGIN-(axis==0?art.left:art.top);
  int max=(axis==0?w-art.right:h-art.bottom)-Placement.MARGIN;
  return Math.max(min-base[axis],Math.min(max-base[axis],value));
 }
 static String mm(int dots){return dots%8==0?String.valueOf(dots/8):String.valueOf(dots/8f);}
 void set(int x,int y){
  updating=true;
  fields[0].setText(mm(clamp(0,x)));fields[1].setText(mm(clamp(1,y)));
  updating=false;update();
 }
 void update(){
  int[] next=new int[2];boolean valid=true,rounded=false;
  for(int i=0;i<2;i++){
   try{
    float value=Float.parseFloat(fields[i].getText().toString().replace(',','.'))*8;
    next[i]=Math.round(value);
    if(value<clamp(i,-10000)||value>clamp(i,10000))valid=false;
    if(value!=next[i])rounded=true;
   }catch(NumberFormatException ex){valid=false;}
  }
  app.enable(save,valid);app.enable(test,valid);
  mode.setText(showArt?"Show guide":"Show image");
  // Printing is offered only while the guide itself is on screen.
  test.setVisibility(showArt?View.GONE:View.VISIBLE);
  hint.setTextColor(valid?MUTED:0xffad351c);
  app.enable(reset,!valid||next[0]!=0||next[1]!=0);
  if(!valid){hint.setText(roll?"Enter values from −4 to 4 mm.":"Enter a position inside the sticker.");return;}
  offset[0]=next[0];offset[1]=next[1];
  boolean limited=false;
  if(showArt){
   int dx=base[0]+offset[0],dy=base[1]+offset[1];art.move(dx,dy);
   limited=art.x!=dx||art.y!=dy;
   paper.setPixels(art.pixels,0,w,0,0,w,h);preview.artwork=art;
  }else{
   drawGuide(paper,offset[0],offset[1]);preview.artwork=null;
  }
  preview.markX=offset[0];preview.markY=offset[1];preview.show(paper);
  String across=next[0]==0?"":mm(Math.abs(next[0]))+" mm "+(next[0]<0?"left":"right");
  String along=next[1]==0?"":mm(Math.abs(next[1]))+" mm "+(next[1]<0?"up":"down");
  String pos=across+(across.isEmpty()||along.isEmpty()?"":"  ·  ")+along;
  hint.setText(limited?"At the edge. Shrink the image to move farther.":rounded?"Rounds to "+(pos.isEmpty()?"0 mm":pos):
   next[0]==0&&next[1]==0?"Centered  ·  Drag to adjust":pos);
 }
 static void drawGuide(Bitmap image,int dx,int dy){
  int w=image.getWidth(),h=image.getHeight();
  Canvas canvas=new Canvas(image);canvas.drawColor(WHITE);
  Paint ink=new Paint();ink.setStrokeWidth(2);ink.setStyle(Paint.Style.STROKE);
  canvas.translate(dx,dy);
  canvas.drawRect(34,34,w-34,h-34,ink);
  canvas.drawLine(w/2-10,h/2,w/2+10,h/2,ink);canvas.drawLine(w/2,h/2-10,w/2,h/2+10,ink);
 }
}
