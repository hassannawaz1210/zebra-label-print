using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

partial class Sticker {
 sealed class PreviewPanel:Panel {
  public PreviewPanel(){DoubleBuffered=true;ResizeRedraw=true;}
 }
 const int MaxOffset=32; // 4 mm at 8 dots per mm
 // The same guide is used for the test print and the on-screen preview.
 // The margin leaves room for the full offset in every direction.
 static void DrawGuide(Graphics g,Roll r,Color color,float stroke){
  const int margin=MaxOffset+2;
  int w=r.w-2*margin-1,h=r.h-2*margin-1,x=r.x+r.w/2,y=r.y+r.h/2;
  int arm=Math.Max(2,Math.Min(11,Math.Min(w,h)/2-3));
  using(var pen=new Pen(color,stroke)){
   g.DrawRectangle(pen,margin+r.x,margin+r.y,w,h);
   g.DrawLine(pen,x-arm,y,x+arm,y);g.DrawLine(pen,x,y-arm,x,y+arm);
  }
 }
 // Shows where the test guide will print on a sticker and lets staff drag it.
 sealed class AlignmentPreview:Panel {
  public readonly Roll Draft=new Roll("","",0,0,0);
  public event EventHandler Dragged;
  bool dragging;
  Point origin,start;
  public AlignmentPreview(){DoubleBuffered=true;BackColor=pale;}
  bool HasSize{get{return Draft.w>=96&&Draft.h>=80;}}
  Rectangle StickerArea(){
   double scale=Math.Min((Width-40.0)/Draft.w,(Height-44.0)/Draft.h);
   int w=(int)Math.Round(scale*Draft.w),h=(int)Math.Round(scale*Draft.h);
   return new Rectangle((Width-w)/2,14+(Height-44-h)/2,w,h);
  }
  public void UpdateDraft(int w,int h,int x,int y){
   Draft.w=w;Draft.h=h;Draft.x=x;Draft.y=y;Invalidate();
  }
  void MoveGuide(int x,int y){
   Draft.x=Math.Max(-MaxOffset,Math.Min(MaxOffset,x));
   Draft.y=Math.Max(-MaxOffset,Math.Min(MaxOffset,y));
   Invalidate();
   if(Dragged!=null)Dragged(this,EventArgs.Empty);
  }
  protected override void OnMouseDown(MouseEventArgs e){
   base.OnMouseDown(e);
   if(e.Button!=MouseButtons.Left||!HasSize||!StickerArea().Contains(e.Location))return;
   if(e.Clicks==2){MoveGuide(0,0);return;}
   dragging=true;origin=e.Location;start=new Point(Draft.x,Draft.y);Capture=true;
  }
  protected override void OnMouseMove(MouseEventArgs e){
   base.OnMouseMove(e);
   if(!HasSize){Cursor=Cursors.Default;return;}
   var box=StickerArea();
   Cursor=dragging||box.Contains(e.Location)?Cursors.SizeAll:Cursors.Default;
   if(dragging)MoveGuide(start.X+(int)Math.Round((e.X-origin.X)*Draft.w/(double)box.Width),
                         start.Y+(int)Math.Round((e.Y-origin.Y)*Draft.h/(double)box.Height));
  }
  protected override void OnMouseUp(MouseEventArgs e){base.OnMouseUp(e);dragging=false;}
  protected override void OnMouseCaptureChanged(EventArgs e){base.OnMouseCaptureChanged(e);if(!Capture)dragging=false;}
  protected override void OnPaint(PaintEventArgs e){
   base.OnPaint(e);
   var g=e.Graphics;
   var flags=TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter;
   using(var font=Face(9,true)){
    if(!HasSize){
     TextRenderer.DrawText(g,"Enter the sticker width and height",font,ClientRectangle,muted,flags);
     return;
    }
    var box=StickerArea();
    using(var shadow=new SolidBrush(Color.FromArgb(26,20,48,79)))g.FillRectangle(shadow,box.X+3,box.Y+4,box.Width,box.Height);
    g.FillRectangle(Brushes.White,box);
    using(var pen=new Pen(Color.LightSteelBlue)){
     pen.DashStyle=DashStyle.Dash;
     g.DrawLine(pen,box.X+box.Width/2,box.Y,box.X+box.Width/2,box.Bottom);
     g.DrawLine(pen,box.X,box.Y+box.Height/2,box.Right,box.Y+box.Height/2);
    }
    float scale=box.Width/(float)Draft.w;
    var saved=g.Save();
    g.SmoothingMode=SmoothingMode.AntiAlias;
    g.TranslateTransform(box.X,box.Y);g.ScaleTransform(scale,box.Height/(float)Draft.h);
    DrawGuide(g,Draft,blue,Math.Max(2,1.5f/scale));
    g.Restore(saved);
    using(var pen=new Pen(navy))g.DrawRectangle(pen,box.X-1,box.Y-1,box.Width+1,box.Height+1);
    TextRenderer.DrawText(g,"Drag to move    ·    Double-click to center",font,new Rectangle(0,Height-27,Width,24),navy,flags);
   }
  }
 }
 Bitmap centered;
 Rectangle ink;
 int moveX,moveY;
 bool moving;
 Point origin,start,placed;
 Rectangle StickerBox(){
  double ratio=Math.Min((canvas.Width-52.0)/W,(canvas.Height-64.0)/H);
  int w=(int)Math.Round(ratio*W),h=(int)Math.Round(ratio*H);
  return new Rectangle((canvas.Width-w)/2,(canvas.Height-h)/2,w,h);
 }
 // Translate the original monochrome dots. Never resample the previous preview.
 // keepMove retains the chosen position when only the size or roll alignment limits it.
 void Place(int x,int y,bool keepMove=false){
  if(centered==null)return;
  if(ink.IsEmpty)x=y=0;
  else{
   x=Math.Max(6-ink.Left,Math.Min(x,W-6-ink.Right));
   y=Math.Max(6-ink.Top,Math.Min(y,H-6-ink.Bottom));
  }
  placed=new Point(x,y);
  if(!keepMove){moveX=x-Active.x;moveY=y-Active.y;}
  using(var g=Graphics.FromImage(label)){
   g.Clear(Color.White);g.DrawImageUnscaled(centered,x,y);
  }
  canvas.Invalidate();
 }
 void Guides(Graphics g,Rectangle box){
  using(var pen=new Pen(navy,2))g.DrawRectangle(pen,box.X-1,box.Y-1,box.Width+2,box.Height+2);
  if(ink.IsEmpty)return;
  float sx=box.Width/(float)W,sy=box.Height/(float)H;
  var outline=new RectangleF(box.X+(ink.X+placed.X)*sx,box.Y+(ink.Y+placed.Y)*sy,ink.Width*sx,ink.Height*sy);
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
   moving=true;origin=e.Location;start=placed;canvas.Capture=true;
  };
  canvas.MouseMove+=delegate(object sender,MouseEventArgs e){
   var box=StickerBox();
   canvas.Cursor=source==null?Cursors.Hand:moving||box.Contains(e.Location)?Cursors.SizeAll:Cursors.Default;
   if(!moving||busy)return;
   Place(start.X+(int)Math.Round((e.X-origin.X)*W/(double)box.Width),
         start.Y+(int)Math.Round((e.Y-origin.Y)*H/(double)box.Height));
  };
  canvas.MouseUp+=delegate(object sender,MouseEventArgs e){
   if(moving){moving=false;canvas.Capture=false;Record();canvas.Invalidate();}
   else if(source==null&&e.Button==MouseButtons.Left)Browse(sender,e);
  };
  canvas.MouseCaptureChanged+=delegate{if(moving&&!canvas.Capture){moving=false;Record();canvas.Invalidate();}};
  Disposed+=delegate{if(centered!=null)centered.Dispose();};
 }
}
