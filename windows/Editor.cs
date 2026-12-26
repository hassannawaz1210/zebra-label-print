using System;
using System.IO;
using System.Drawing;
using System.Windows.Forms;
using System.Threading.Tasks;
using System.Collections.Generic;

partial class Sticker {
 bool inverted;
 int turns;
 string charge="";
 Button undo,redo,invert,checkBarcode;
 readonly Stack<int[]> past=new Stack<int[]>(),future=new Stack<int[]>();
 int[] last;
 int[] Snapshot(){return new[]{style,size.Value,tone.Value,turns,inverted?1:0,moveX,moveY};}
 void HistoryButtons(){
  if(undo==null)return;
  undo.Enabled=past.Count>0;redo.Enabled=future.Count>0;
  invert.Enabled=checkBarcode.Enabled=source!=null;
  invert.AccessibleName=inverted?"Invert, on":"Invert, off";
  Highlight(invert,inverted);
 }
 static void Highlight(Button button,bool on){
  button.BackColor=on?blue:pale;button.ForeColor=on?Color.White:navy;
  button.FlatAppearance.MouseOverBackColor=on?Color.FromArgb(9,78,170):Color.FromArgb(211,226,246);
 }
 // Yes = primary action, No = second action. Escape and the close button never start printing.
 DialogResult ChoosePrint(string title,string message,string primary,string second,bool canCancel){
  using(var f=new Form{Text=title,ClientSize=new Size(440,164),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,Font=Font,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,ShowInTaskbar=false}){
   Put(f,new PictureBox{Image=label,SizeMode=PictureBoxSizeMode.Zoom,BackColor=Color.White,BorderStyle=BorderStyle.FixedSingle},20,15,112,68);
   Txt(f,message,146,8,278,84,10,navy);
   var yes=Btn(f,primary,20,100,190,42,null,true);yes.DialogResult=DialogResult.Yes;
   var no=Btn(f,second,218,100,canCancel?116:202,42,null);no.DialogResult=DialogResult.No;
   if(canCancel){
    var cancel=Btn(f,"Cancel",342,100,78,42,null);cancel.DialogResult=DialogResult.Cancel;
    f.CancelButton=cancel;f.ActiveControl=yes;
   }else{f.CancelButton=no;f.ActiveControl=no;}
   return f.ShowDialog(this);
  }
 }
 void ResetHistory(){past.Clear();future.Clear();last=Snapshot();HistoryButtons();}
 void Record(){
  if(loading||source==null)return;
  int[] next=Snapshot();
  if(last!=null&&!System.Linq.Enumerable.SequenceEqual(last,next)){past.Push(last);future.Clear();}
  last=next;HistoryButtons();
 }
 void Restore(int[] values){
  loading=true;
  int diff=(values[3]-turns+4)%4;
  if(diff!=0)source.RotateFlip((RotateFlipType)diff);
  moveX=values[5];moveY=values[6];turns=values[3];inverted=values[4]!=0;Style(values[0]);size.Value=values[1];tone.Value=values[2];
  last=values;loading=false;RefreshImage();
 }
 void Travel(bool forward){
  if(busy)return;
  var from=forward?future:past;if(from.Count==0)return;
  (forward?past:future).Push(last);Restore(from.Pop());
 }
 static string Decode(Bitmap b){
  var reader=new ZXing.BarcodeReader{AutoRotate=true};
  reader.Options.TryHarder=true;
  var code=reader.Decode(b);
  return code==null?null:code.BarcodeFormat+" "+code.Text;
 }
 void Barcode(){
  if(label==null){Status("Open a label first.");return;}
  try{
   string original=Decode(source),result=Decode(label);
   if(result!=null&&(original==null||original==result))
    Status("Barcode readable in preview. Scan a test sticker to confirm.");
   else Status("Could not verify the barcode. Try enlarging it or adjusting darkness.",true);
  }catch(Exception){Status("Barcode check unavailable. Check a test sticker.",true);}
 }
 string Library{get{return Path.Combine(Path.GetDirectoryName(config),"Labels");}}
 void SaveLabel(){
  if(source==null)return;
  Directory.CreateDirectory(Library);
  string path=Path.Combine(Library,DateTime.UtcNow.Ticks.ToString());
  source.Save(path+".png",System.Drawing.Imaging.ImageFormat.Png);
  label.Save(path+".thumb",System.Drawing.Imaging.ImageFormat.Png);
  File.WriteAllLines(path+".txt",new[]{fileName.Text,current.ToString(),W.ToString(),H.ToString(),Active.sensor,style.ToString(),size.Value.ToString(),tone.Value.ToString(),inverted.ToString(),moveX.ToString(),moveY.ToString()});
 }
 void LibraryDialog(){
  if(busy)return;
  try{using(var f=new Form{Text="Saved labels",ClientSize=new Size(490,410),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false}){
   Btn(f,"Save current label",12,12,190,40,delegate{try{SaveLabel();f.Close();Status("Label saved on this PC.");}catch(Exception){MessageBox.Show(f,"Could not save this label.");}},source!=null).Enabled=source!=null;
   Txt(f,source==null?"Open an image to save it here.":"Click a saved label to reopen it.",216,12,258,40,10,muted);
   var list=Put(f,new Panel{AutoScroll=true},12,64,466,332);
   string[] files=Directory.Exists(Library)?Directory.GetFiles(Library,"*.txt"):new string[0];
   Array.Sort(files);Array.Reverse(files);
   int y=0;
   foreach(string file in files){
    try{
     string path=Path.ChangeExtension(file,null);
     string[] a=File.ReadAllLines(file);
     int index=int.Parse(a[1]);
     string title=a[0]+"   ·   "+(int.Parse(a[2])/8.0).ToString("0.#")+" × "+(int.Parse(a[3])/8.0).ToString("0.#")+" mm";
     using(var thumb=new Bitmap(path+".thumb")){
      var pic=Put(list,new PictureBox{Image=new Bitmap(thumb),SizeMode=PictureBoxSizeMode.Zoom},0,y,98,60);
      pic.Disposed+=delegate{pic.Image.Dispose();};
     }
     var reopen=Btn(list,title,105,y,252,60,delegate{
      try{
       Roll roll=rolls[index];
       if(roll.w.ToString()!=a[2]||roll.h.ToString()!=a[3]||roll.sensor!=a[4]){MessageBox.Show(f,"Restore this roll in Roll setup first.");return;}
       using(var image=new Bitmap(path+".png")){
        StoreRoll(index,roll);SetImage(new Bitmap(image),a[0]);
       }
       Restore(new[]{int.Parse(a[5]),int.Parse(a[6]),int.Parse(a[7]),0,bool.Parse(a[8])?1:0,a.Length>10?int.Parse(a[9]):0,a.Length>10?int.Parse(a[10]):0});
       ResetHistory();f.Close();Status("Loaded "+roll.name+". Check the roll before printing.");
      }catch(Exception){MessageBox.Show(f,"Could not open this label.");}
     });
     reopen.TextAlign=ContentAlignment.MiddleLeft;reopen.UseMnemonic=false;reopen.AutoEllipsis=true;
     Btn(list,"Delete",364,y,76,60,delegate{
      if(MessageBox.Show(f,"Delete this saved label?","Saved labels",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
      try{File.Delete(file);File.Delete(path+".png");File.Delete(path+".thumb");f.Close();}catch(IOException){MessageBox.Show(f,"Could not delete label.");}
     });y+=68;
    }catch(Exception){continue;}
   }
   if(y==0)Txt(list,"Save a label to reuse its image and adjustments.",6,12,430,48,10,muted);
   f.ShowDialog(this);
  }}catch(Exception){Status("Could not open saved labels.",true);}
 }
 async void Setup(){
  if(busy)return;
  if(MessageBox.Show(this,"Connect your ZQ610 Plus with a USB data cable and turn it on. Read its printer details now?","Set up printer",MessageBoxButtons.OKCancel)!=DialogResult.OK)return;
  busy=true;Enabled=false;
  try{
   string[] profile=await Task.Run(()=>{
    using(var s=OpenUsb(true)){
     return new[]{Get(s,"device.unique_id"),Get(s,"wlan.mac_addr"),Get(s,"bluetooth.address")};
    }
   });
   Enabled=true;
   if(MessageBox.Show(this,"Use ZQ610 Plus "+profile[0]+" on this PC?","Set up printer",MessageBoxButtons.YesNo)!=DialogResult.Yes)return;
   Device.Save(profile);SelectConnection(usb);address.Clear();SaveConnection();Status("Printer saved. Choose USB, Wi-Fi or paired Bluetooth.");
  }catch(Exception){Status("Setup failed. Connect a ZQ610 Plus with a USB data cable and try again.",true);}
  finally{Enabled=true;busy=false;}
 }
}
