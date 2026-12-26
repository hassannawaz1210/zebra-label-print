package app.zebralabelprint.mobile;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

/** Line icons drawn on a 24 unit grid, so they share one weight and stay sharp at any density. */
final class Icon extends Drawable {
 static final int PRINTER=0,WIFI=1,BLUETOOTH=2,GEAR=3,IMAGE=5,ROTATE=6,DARKNESS=7,CHECK=8,ALERT=9,
  MINUS=10,PLUS=11,FEED=12,RETRACT=13,CALIBRATE=14,EDIT=15,CHEVRON=16,CENTER=19,
  UNDO=20,REDO=21,INVERT=22,BARCODE=23,SAVE=24,FOLDER=25,LEFT=26,RIGHT=27,UP=28,DOWN=29,
  CLOSE=30,BATTERY=31,DOWNLOAD=32,INFO=33;
 final int kind,size;
 /** Battery charge from 0 to 100. Used only by the battery icon. */
 int charge;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 Icon(int kind,int size,int color){
  this.kind=kind;this.size=size;p.setColor(color);p.setStrokeWidth(1.7f);
  p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
 }
 void path(Canvas c,float... xy){
  Path s=new Path();s.moveTo(xy[0],xy[1]);
  for(int i=2;i<xy.length;i+=2)s.lineTo(xy[i],xy[i+1]);
  c.drawPath(s,p);
 }
 void dot(Canvas c,float x,float y,float r){p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,r,p);p.setStyle(Paint.Style.STROKE);}
 @Override public void draw(Canvas c){
  Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
  switch(kind){
   case PRINTER:
    path(c,7,8,7,3,17,3,17,8);path(c,7,17,5,17,3,15,3,10,5,8,19,8,21,10,21,15,19,17,17,17);
    c.drawRect(7,14,17,21,p);dot(c,17.5f,11.2f,.9f);break;
   case WIFI:
    for(float r=4.7f;r<14.5f;r+=4.6f)c.drawArc(12-r,19-r,12+r,19+r,225,90,false,p);
    dot(c,12,18.6f,1.5f);break;
   case BLUETOOTH:path(c,7,7,17,17,12,22,12,2,17,7,7,17);break;
   case GEAR:
    // Eight teeth: two points on the outer edge, then two at the base, for each tooth.
    Path gear=new Path();
    for(int i=0;i<32;i++){
     double angle=Math.toRadians(i/4*45+new float[]{-15,-9,9,15}[i%4]);
     float radius=i%4==1||i%4==2?9.6f:7.2f;
     float x=12+radius*(float)Math.sin(angle),y=12-radius*(float)Math.cos(angle);
     if(i==0)gear.moveTo(x,y);else gear.lineTo(x,y);
    }
    gear.close();c.drawPath(gear,p);c.drawCircle(12,12,2.9f,p);break;
   case DOWNLOAD:path(c,12,4,12,15);path(c,7,10.5f,12,15.5f,17,10.5f);path(c,4,17,4,20,20,20,20,17);break;
   case CLOSE:path(c,6.5f,6.5f,17.5f,17.5f);path(c,17.5f,6.5f,6.5f,17.5f);break;
   case INFO:c.drawCircle(12,12,9,p);path(c,12,11.5f,12,17);dot(c,12,7.8f,1.2f);break;
   case BATTERY:
    c.drawRoundRect(2,7,19,17,2.5f,2.5f,p);path(c,22,10.8f,22,13.2f);p.setStyle(Paint.Style.FILL);
    c.drawRect(4.5f,9.5f,4.5f+12*Math.max(0,Math.min(100,charge))/100f,14.5f,p);p.setStyle(Paint.Style.STROKE);break;
   case IMAGE:c.drawRoundRect(3,4,21,20,2.5f,2.5f,p);dot(c,8.5f,9.3f,1.5f);path(c,4,18,9.5f,13,13,16,16.5f,12,20.5f,16);break;
   case ROTATE:c.drawArc(4,4,20,20,30,305,false,p);path(c,19.6f,3.8f,19.6f,8.6f,14.8f,8.6f);break;
   case DARKNESS:
    c.drawCircle(12,12,8.5f,p);p.setStyle(Paint.Style.FILL);c.drawArc(3.5f,3.5f,20.5f,20.5f,-90,180,true,p);
    p.setStyle(Paint.Style.STROKE);break;
   case CHECK:path(c,5,12.5f,10,17.5f,19.5f,7);break;
   case ALERT:c.drawCircle(12,12,9,p);path(c,12,7,12,13);dot(c,12,16.6f,1.2f);break;
   case MINUS:path(c,6,12,18,12);break;
   case PLUS:path(c,6,12,18,12);path(c,12,6,12,18);break;
   case FEED:c.drawRoundRect(5,3,19,9,1.5f,1.5f,p);path(c,12,12.5f,12,21);path(c,8,17,12,21,16,17);break;
   case RETRACT:c.drawRoundRect(5,3,19,9,1.5f,1.5f,p);path(c,12,21,12,12.5f);path(c,8,16.5f,12,12.5f,16,16.5f);break;
   case CALIBRATE:
    // One sticker between two marks, which is what calibration measures.
    c.drawRoundRect(5,8,19,16,1.5f,1.5f,p);path(c,3,4,21,4);path(c,3,20,21,20);break;
   case EDIT:path(c,4,20,5,16,16,5,19,8,8,19,4,20);break;
   case CHEVRON:path(c,9,6,15,12,9,18);break;
   case CENTER:
    c.drawCircle(12,12,7,p);dot(c,12,12,2);
    path(c,12,2,12,6);path(c,12,18,12,22);path(c,2,12,6,12);path(c,18,12,22,12);break;
   case UNDO:case REDO:
    if(kind==REDO)c.scale(-1,1,12,12);
    path(c,8,5,4,9,8,13);path(c,4,9,14.5f,9);c.drawArc(9.5f,9,19.5f,19,-90,180,false,p);path(c,14.5f,19,9,19);break;
   case INVERT:
    c.drawRect(4,4,20,20,p);p.setStyle(Paint.Style.FILL);path(c,4,20,20,4,20,20);p.setStyle(Paint.Style.STROKE);break;
   case BARCODE:
    path(c,3,8,3,4,7,4);path(c,17,4,21,4,21,8);path(c,21,16,21,20,17,20);path(c,7,20,3,20,3,16);
    for(float x=7.5f;x<17;x+=3)c.drawLine(x,8.5f,x,15.5f,p);
    break;
   case SAVE:
    path(c,4,4,16,4,20,8,20,20,4,20,4,4);path(c,8,4,8,8.5f,15,8.5f,15,4);path(c,8,20,8,14,16,14,16,20);break;
   case LEFT:case RIGHT:case UP:case DOWN:
    c.rotate(kind==RIGHT?0:kind==DOWN?90:kind==LEFT?180:270,12,12);
    path(c,5,12,19,12);path(c,13,6,19,12,13,18);break;
   case FOLDER:path(c,3,19,3,5,9,5,11.5f,8,21,8,21,19,3,19);break;
  }
  c.restore();
 }
 @Override public int getIntrinsicWidth(){return size;}
 @Override public int getIntrinsicHeight(){return size;}
 @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
 @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

/** Shows the exact dots sent to the printer, on a sticker shaped like the chosen roll. */
final class LabelView extends View {
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG),dots=new Paint();
 final float d;
 Bitmap label;
 Placement artwork;
 boolean axes;
 /** Offset in dots, shown by the blue markers on the rulers. */
 int markX,markY;
 final Paint guide=new Paint(Paint.ANTI_ALIAS_FLAG);
 LabelView(Context c){super(c);d=getResources().getDisplayMetrics().density;}
 void show(Bitmap b){label=b;invalidate();}
 float dotScale(){
  if(label==null)return 0;
  float scale=Math.min((getWidth()-32*d)/label.getWidth(),(getHeight()-32*d)/label.getHeight());
  return scale;
 }
 RectF sticker(float scale){
  float w=label.getWidth()*scale,h=label.getHeight()*scale;
  float x=Math.round((getWidth()-w)/2),y=Math.round((getHeight()-h)/2);
  return new RectF(x,y,x+w,y+h);
 }
 @Override protected void onDraw(Canvas c){
  float s=dotScale();
  if(s<=0)return;
  dots.setFilterBitmap(s<1);
  RectF box=sticker(s);
  float r=Math.min(6*d,Placement.MARGIN*s*2);
  paint.setColor(0x0c000000);
  for(int i=1;i<4;i++)c.drawRoundRect(box.left-i*d,box.top,box.right+i*d,box.bottom+1.5f*i*d,r+i*d,r+i*d,paint);
  paint.setColor(Color.WHITE);c.drawRoundRect(box,r,r,paint);
  int m=axes?0:Placement.MARGIN;
  RectF ink=new RectF(box);ink.inset(m*s,m*s);
  Path outside=new Path();outside.addRoundRect(box,r,r,Path.Direction.CW);
  c.save();c.clipPath(outside);
  c.drawBitmap(label,new Rect(m,m,label.getWidth()-m,label.getHeight()-m),ink,dots);
  c.restore();
  // Draw guides only on the screen canvas. Never add them to the print raster.
  guide.setStyle(Paint.Style.STROKE);guide.setStrokeWidth(d);
  guide.setColor(0xff8c908c);guide.setPathEffect(null);
  c.drawRoundRect(box,r,r,guide);
  if(axes){
   guide.setStrokeWidth(d);guide.setColor(0xba008a85);
   guide.setPathEffect(new DashPathEffect(new float[]{4*d,3*d},0));
   c.drawLine(box.centerX(),box.top,box.centerX(),box.bottom,guide);
   c.drawLine(box.left,box.centerY(),box.right,box.centerY(),guide);
   guide.setPathEffect(null);
   rulers(c,box,s);
  }
  Placement a=artwork;
  if(a==null||a.right<=a.left)return;
  RectF outline=new RectF(box.left+(a.left+a.x)*s,box.top+(a.top+a.y)*s,
    box.left+(a.right+a.x)*s,box.top+(a.bottom+a.y)*s);
  float padding=Math.min(3*d,Placement.MARGIN*s/2);
  outline.inset(-padding,-padding);
  guide.setColor(Main.BLUE);guide.setStrokeWidth(1.25f*d);
  guide.setPathEffect(new DashPathEffect(new float[]{5*d,3*d},0));
  c.drawRect(outline,guide);
  guide.setPathEffect(null);guide.setStrokeWidth(2*d);
  float len=Math.min(9*d,Math.min(outline.width(),outline.height())/3);
  for(int i=0;i<4;i++){
   float x=i%2==0?outline.left:outline.right,y=i<2?outline.top:outline.bottom;
   c.drawLine(x,y,x+(i%2==0?len:-len),y,guide);
   c.drawLine(x,y,x,y+(i<2?len:-len),guide);
  }
 }
 /** Millimeter ticks along the top and left, with a marker at the current offset. */
 void rulers(Canvas c,RectF box,float s){
  float mm=8*s;
  int every=mm<3*d?5:1;
  guide.setColor(Main.OFF);guide.setStrokeWidth(d);
  for(int axis=0;axis<2;axis++){
   float middle=axis==0?box.centerX():box.centerY(),edge=(axis==0?box.top:box.left)-3*d;
   int count=(int)((axis==0?box.width():box.height())/2/mm);
   for(int i=-(count/every)*every;i<=count;i+=every){
    float at=middle+i*mm,length=(i%5==0?7:4)*d;
    if(axis==0)c.drawLine(at,edge,at,edge-length,guide);else c.drawLine(edge,at,edge-length,at,guide);
   }
  }
  marker(c,box.centerX()+markX*s,box.top-8*d,markX==0);
  marker(c,box.left-8*d,box.centerY()+markY*s,markY==0);
 }
 void marker(Canvas c,float x,float y,boolean zero){
  paint.setColor(Color.WHITE);c.drawCircle(x,y,7*d,paint);
  paint.setColor(zero?0xff008a85:Main.BLUE);c.drawCircle(x,y,5*d,paint);
 }
}

/** Sticker drawn on its roll. Drag the blue corner to change its width and height. */
final class StickerSizer extends View {
 static final int MIN_W=96,MAX_W=384,MIN_H=80,MAX_H=800;
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 final float d,band;
 int w=320,h=240;
 boolean gaps=true,known,dragging;
 Runnable changed=()->{};
 float scale,grabX,grabY;
 StickerSizer(Context c){
  super(c);d=getResources().getDisplayMetrics().density;
  p.setTextSize(12*getResources().getDisplayMetrics().scaledDensity);
  p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  band=p.getTextSize()+14*d;
 }
 static int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
 float centerX(){return getWidth()/2f;}
 float centerY(){return band+(getHeight()-band)/2;}
 void fitScale(){
  // Leave room to drag outward. The scale stays fixed until the finger lifts.
  if(!dragging)scale=Math.min(getWidth()*.5f/w,(getHeight()-band)*.6f/h);
 }
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    fitScale();
    float x=centerX()+w*scale/2,y=centerY()+h*scale/2;
    grabX=x-e.getX();grabY=y-e.getY();
    if(scale<=0||Math.abs(grabX)>32*d||Math.abs(grabY)>32*d)return false;
    dragging=true;getParent().requestDisallowInterceptTouchEvent(true);invalidate();return true;
   case MotionEvent.ACTION_MOVE:
    if(!dragging)return false;
    // Half millimeter steps while dragging. The fields accept eighths.
    int nextW=clamp(Math.round((e.getX()+grabX-centerX())*2/scale/4)*4,MIN_W,MAX_W);
    int nextH=clamp(Math.round((e.getY()+grabY-centerY())*2/scale/4)*4,MIN_H,MAX_H);
    if(nextW!=w||nextH!=h){w=nextW;h=nextH;known=true;changed.run();invalidate();}
    return true;
   case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:
    dragging=false;getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
   default:return dragging;
  }
 }
 @Override protected void onDraw(Canvas c){
  fitScale();
  if(scale<=0)return;
  float sw=w*scale,sh=h*scale,x=centerX()-sw/2,y=centerY()-sh/2,gap=9*d,r=Math.min(5*d,sh/4);
  c.save();c.clipRect(0,band,getWidth(),getHeight()-2*d);
  p.setStyle(Paint.Style.FILL);p.setColor(0xffeadbbc);c.drawRect(x-5*d,band,x+sw+5*d,getHeight(),p);
  for(int i=-1;i<2;i++){
   float top=y+i*(sh+gap);
   p.setColor(i==0?Color.WHITE:0xfffaf4e6);c.drawRoundRect(x,top,x+sw,top+sh,r,r,p);
  }
  if(!gaps){
   p.setColor(0xff111111);
   for(float top:new float[]{y-gap,y+sh})c.drawRect(x-5*d,top+3*d,x+sw+5*d,top+gap-3*d,p);
  }
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2*d);p.setColor(known?Main.BLUE:Main.OFF);
  c.drawRoundRect(x,y,x+sw,y+sh,r,r,p);p.setStyle(Paint.Style.FILL);
  c.restore();
  p.setColor(Main.INK);
  String wide=known?Alignment.mm(w)+" mm":"Width",tall=known?Alignment.mm(h)+" mm":"Height";
  c.drawText(wide,centerX()-p.measureText(wide)/2,band-7*d,p);
  c.drawText(tall,Math.max(6*d,x-13*d-p.measureText(tall)),centerY()+p.getTextSize()/3,p);
  p.setColor(Color.WHITE);c.drawCircle(x+sw,y+sh,12*d,p);
  p.setColor(Main.BLUE);c.drawCircle(x+sw,y+sh,10*d,p);
  p.setColor(Color.WHITE);p.setStrokeWidth(2*d);
  c.drawLine(x+sw-4*d,y+sh-4*d,x+sw+4*d,y+sh+4*d,p);
  for(int i=-1;i<2;i+=2){
   float tipX=x+sw+i*4.5f*d,tipY=y+sh+i*4.5f*d;
   c.drawLine(tipX,tipY,tipX-i*5*d,tipY,p);c.drawLine(tipX,tipY,tipX,tipY-i*5*d,p);
  }
 }
}

/**
 * Flat drawing of the back of the paper: a line right across, a short mark at the edge, or a custom size.
 * The selected roll gets an outline and a check mark, so the choice does not depend on color alone.
 */
final class RollArt extends View {
 final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 final boolean edge;
 boolean inGapMode;
 float aspect;
 final float d;
 RollArt(Context c,boolean edge){super(c);this.edge=edge;d=getResources().getDisplayMetrics().density;}
 @Override protected void onDraw(Canvas c){
  float w=getWidth(),h=getHeight(),r=8*d;
  Path frame=new Path();frame.addRoundRect(new RectF(0,0,w,h),r,r,Path.Direction.CW);
  c.save();c.clipPath(frame);c.drawColor(Main.PALE);
  p.setStyle(Paint.Style.FILL);drawPaper(c,w,h);c.restore();
  if(!isSelected())return;
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2*d);p.setColor(Main.BLUE);
  c.drawRoundRect(d,d,w-d,h-d,r-d,r-d,p);p.setStyle(Paint.Style.FILL);
  float x=14*d,y=14*d;
  c.drawCircle(x,y,8*d,p);
  p.setColor(Color.WHITE);p.setStrokeWidth(1.8f*d);p.setStrokeCap(Paint.Cap.ROUND);
  c.drawLine(x-3.5f*d,y+.3f*d,x-d,y+2.8f*d,p);c.drawLine(x-d,y+2.8f*d,x+3.7f*d,y-2.5f*d,p);
 }
 void drawPaper(Canvas c,float w,float h){
  if(aspect>0){
   float sw=Math.min(w*.86f,h*.62f*aspect),sh=sw/aspect;
   float x=(w-sw)/2,y=(h-sh)/2;
   p.setColor(0xffeadbbc);c.drawRect(x-2*d,0,x+sw+2*d,h,p);
   for(float t=y;t<h;t+=sh+5*d){p.setColor(0xfffffaf0);c.drawRoundRect(x,t,x+sw,t+sh,2*d,2*d,p);
    if(!inGapMode){p.setColor(Color.BLACK);c.drawRect(x-2*d,t+sh+d,x+sw+2*d,t+sh+4*d,p);}
   }
   for(float t=y-5*d;t>0;t-=sh+5*d){p.setColor(0xfffffaf0);c.drawRoundRect(x,t-sh,x+sw,t,2*d,2*d,p);
    if(!inGapMode){p.setColor(Color.BLACK);c.drawRect(x-2*d,t+d,x+sw+2*d,t+4*d,p);}
   }
   return;
  }
  float wide=Math.min(w*.8f,h*1.35f),left=(w-wide)/2,right=left+wide,bar=5*d,first=h*.2f,second=h*.8f;
  p.setColor(0xffeadbbc);c.drawRect(left,0,right,h,p);
  p.setColor(0xfffffaf0);
  float gap=bar/2+2.5f*d,inset=5*d,round=3*d;
  c.drawRoundRect(left+inset,first+gap,right-inset,second-gap,round,round,p);
  c.drawRoundRect(left+inset,-h,right-inset,first-gap,round,round,p);
  c.drawRoundRect(left+inset,second+gap,right-inset,h*2,round,round,p);
  p.setColor(0xff111111);
  for(float y:new float[]{first,second})c.drawRect(edge?right-wide*.26f:left,y-bar/2,right,y+bar/2,p);
 }
}
