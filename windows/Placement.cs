using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

partial class Sticker {
 sealed class PreviewPanel:Panel {
  public PreviewPanel(){DoubleBuffered=true;ResizeRedraw=true;}
 }
 Bitmap centered;
 Rectangle ink;
 int moveX,moveY;
 bool moving;
 Point origin,start;
 Rectangle StickerBox(){
  double ratio=Math.Min((canvas.Width-52.0)/W,(canvas.Height-64.0)/H);
  int w=(int)Math.Round(ratio*W),h=(int)Math.Round(ratio*H);
  return new Rectangle((canvas.Width-w)/2,(canvas.Height-h)/2,w,h);
 }
 // Translate the original monochrome dots. Never resample the previous preview.
 void Place(int x,int y){
  if(centered==null)return;
  if(ink.IsEmpty)x=y=0;
  else{
   x=Math.Max(6-ink.Left,Math.Min(x,W-6-ink.Right));
   y=Math.Max(6-ink.Top,Math.Min(y,H-6-ink.Bottom));
  }
  moveX=x-Active.x;moveY=y-Active.y;
  using(var g=Graphics.FromImage(label)){
   g.Clear(Color.White);g.DrawImageUnscaled(centered,x,y);
  }
  canvas.Invalidate();
 }
 void Guides(Graphics g,Rectangle box){
  using(var pen=new Pen(navy,2))g.DrawRectangle(pen,box.X-1,box.Y-1,box.Width+2,box.Height+2);
  if(ink.IsEmpty)return;
  float sx=box.Width/(float)W,sy=box.Height/(float)H;
  var outline=new RectangleF(box.X+(ink.X+moveX+Active.x)*sx,box.Y+(ink.Y+moveY+Active.y)*sy,ink.Width*sx,ink.Height*sy);
  outline.Inflate(Math.Min(3,sx*3),Math.Min(3,sy*3));
  using(var pen=new Pen(blue,1.5f)){
   pen.DashStyle=DashStyle.Dash;
   g.DrawRectangle(pen,outline.X,outline.Y,outline.Width,outline.Height);
  }
  string hint=moving?String.Format("Horizontal {0:0.##} mm    Vertical {1:0.##} mm",moveX/8.0,moveY/8.0):"Drag to move    ·    Double-click to center";
  using(var font=Face(9,true))TextRenderer.DrawText(g,hint,font,new Rectangle(0,canvas.Height-26,canvas.Width,24),navy,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter);
 }
 void EnableMovement(){
  canvas.MouseDown+=delegate(object sender,MouseEventArgs e){
   if(busy||e.Button!=MouseButtons.Left||source==null||!StickerBox().Contains(e.Location))return;
   if(e.Clicks==2){Place(Active.x,Active.y);Record();return;}
   moving=true;origin=e.Location;start=new Point(moveX,moveY);canvas.Capture=true;
  };
  canvas.MouseMove+=delegate(object sender,MouseEventArgs e){
   var box=StickerBox();
   canvas.Cursor=source==null?Cursors.Hand:moving||box.Contains(e.Location)?Cursors.SizeAll:Cursors.Default;
   if(!moving||busy)return;
   Place(start.X+Active.x+(int)Math.Round((e.X-origin.X)*W/(double)box.Width),
         start.Y+Active.y+(int)Math.Round((e.Y-origin.Y)*H/(double)box.Height));
  };
  canvas.MouseUp+=delegate(object sender,MouseEventArgs e){
   if(moving){moving=false;canvas.Capture=false;Record();canvas.Invalidate();}
   else if(source==null&&e.Button==MouseButtons.Left)Browse(sender,e);
  };
  canvas.MouseCaptureChanged+=delegate{if(moving&&!canvas.Capture){moving=false;Record();canvas.Invalidate();}};
  Disposed+=delegate{if(centered!=null)centered.Dispose();};
 }
}
