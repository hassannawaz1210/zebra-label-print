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
 Button undo,redo,invert;
 readonly Stack<int[]> past=new Stack<int[]>(),future=new Stack<int[]>();
 int[] last;
 int[] Snapshot(){return new[]{style,size.Value,tone.Value,turns,inverted?1:0};}
 void HistoryButtons(){
  if(undo==null)return;
  undo.Enabled=past.Count>0;redo.Enabled=future.Count>0;
  invert.Enabled=source!=null;invert.Text=inverted?"✓ Invert":"Invert";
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
  turns=values[3];inverted=values[4]!=0;Style(values[0]);size.Value=values[1];tone.Value=values[2];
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
 bool Barcode(bool manual){
  if(label==null){Status("Open a label first.");return false;}
  string original=null,result=null;
  try{original=Decode(source);result=Decode(label);}
  catch(Exception){Status("Barcode check unavailable. Check a test sticker.",true);return !manual;}
  if(result!=null&&(original==null||result==original)){
   Status("Barcode readable in preview. Test the printed sticker with a scanner.");return true;
  }
  if(!manual&&original==null)return true;
  const string msg="Could not verify the barcode in this preview. Try enlarging it or adjusting darkness.";
  if(manual){Status(msg,true);return false;}
  return MessageBox.Show(this,msg+" Print anyway?","Check barcode",MessageBoxButtons.YesNo,MessageBoxIcon.Warning,MessageBoxDefaultButton.Button2)==DialogResult.Yes;
 }
 string Library{get{return Path.Combine(Path.GetDirectoryName(config),"Labels");}}
 void SaveLabel(){
  if(source==null)return;
  Directory.CreateDirectory(Library);
  string path=Path.Combine(Library,DateTime.UtcNow.Ticks.ToString());
  source.Save(path+".png",System.Drawing.Imaging.ImageFormat.Png);
  label.Save(path+".thumb",System.Drawing.Imaging.ImageFormat.Png);
  File.WriteAllLines(path+".txt",new[]{fileName.Text,current.ToString(),W.ToString(),H.ToString(),Active.sensor,style.ToString(),size.Value.ToString(),tone.Value.ToString(),inverted.ToString()});
 }
 void LibraryDialog(){
  if(busy)return;
  try{using(var f=new Form{Text="Saved labels",ClientSize=new Size(490,410),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false}){
   Btn(f,"Save current label",14,12,218,40,delegate{try{SaveLabel();f.Close();Status("Label saved on this PC.");}catch(Exception){MessageBox.Show(f,"Could not save this label.");}},true).Enabled=source!=null;
   Btn(f,"Check barcode",246,12,226,40,delegate{f.Close();Barcode(true);}).Enabled=source!=null;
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
     Btn(list,title,105,y,252,60,delegate{
      try{
       Roll roll=rolls[index];
       if(roll.w.ToString()!=a[2]||roll.h.ToString()!=a[3]||roll.sensor!=a[4]){MessageBox.Show(f,"Restore this roll in Roll setup first.");return;}
       using(var image=new Bitmap(path+".png")){
        StoreRoll(index,roll);SetImage(new Bitmap(image),a[0]);
       }
       Restore(new[]{int.Parse(a[5]),int.Parse(a[6]),int.Parse(a[7]),0,bool.Parse(a[8])?1:0});
       ResetHistory();f.Close();Status("Loaded "+roll.name+". Check the roll before printing.");
      }catch(Exception){MessageBox.Show(f,"Could not open this label.");}
     });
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
