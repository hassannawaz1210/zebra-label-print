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
 Button undo,redo,invert,checkBarcode,saveLabel;
 readonly Stack<int[]> past=new Stack<int[]>(),future=new Stack<int[]>();
 int[] last;
 int[] Snapshot(){return new[]{style,size.Value,tone.Value,turns,inverted?1:0,moveX,moveY};}
 void HistoryButtons(){
  if(undo==null)return;
  undo.Enabled=past.Count>0;redo.Enabled=future.Count>0;
  invert.Enabled=checkBarcode.Enabled=saveLabel.Enabled=source!=null;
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
 // Sends error details to an attached debugger. Operators see a plain message instead.
 static void LogError(Exception ex){System.Diagnostics.Debugger.Log(0,"Saved labels",ex+Environment.NewLine);}
 static bool TryDelete(string file){
  try{File.Delete(file);return true;}
  catch(IOException ex){LogError(ex);}
  catch(UnauthorizedAccessException ex){LogError(ex);}
  return false;
 }
 // The text file lists the label, so the label is deleted once that file is gone.
 static bool DeleteLabel(string path){
  if(!TryDelete(path+".txt"))return false;
  TryDelete(path+".png");TryDelete(path+".thumb");return true;
 }
 // Always writes new files, so a failed save cannot damage a label saved earlier.
 void SaveLabel(string title){
  Directory.CreateDirectory(Library);
  long id=DateTime.UtcNow.Ticks;
  while(File.Exists(Path.Combine(Library,id+".txt")))id++;
  string path=Path.Combine(Library,id.ToString());
  try{
   source.Save(path+".png",System.Drawing.Imaging.ImageFormat.Png);
   label.Save(path+".thumb",System.Drawing.Imaging.ImageFormat.Png);
   File.WriteAllLines(path+".txt",new[]{title,current.ToString(),W.ToString(),H.ToString(),Active.sensor,style.ToString(),size.Value.ToString(),tone.Value.ToString(),inverted.ToString(),moveX.ToString(),moveY.ToString()});
  }catch(Exception){DeleteLabel(path);throw;}
 }
 List<string> FindLabels(string title){
  var found=new List<string>();
  if(!Directory.Exists(Library))return found;
  foreach(string file in Directory.GetFiles(Library,"*.txt")){
   try{
    string[] lines=File.ReadAllLines(file);
    if(lines.Length>0&&String.Equals(lines[0].Trim(),title,StringComparison.OrdinalIgnoreCase))found.Add(Path.ChangeExtension(file,null));
   }catch(IOException ex){LogError(ex);}
   catch(UnauthorizedAccessException ex){LogError(ex);}
  }
  return found;
 }
 string DefaultLabelName(){
  string title=fileName.Text.Trim();
  // Remove image extensions only. Saved label names can contain dots, such as "Cup 2.5".
  foreach(string extension in new[]{".png",".jpg",".jpeg",".bmp",".gif",".tif",".tiff"})
   if(title.EndsWith(extension,StringComparison.OrdinalIgnoreCase)){title=title.Substring(0,title.Length-extension.Length).Trim();break;}
  if(title.Length==0||title=="Clipboard image")title="Label "+DateTime.Now.ToString("yyyy-MM-dd HH.mm");
  return title.Length>60?title.Substring(0,60).Trim():title;
 }
 void SaveLabelDialog(){
  if(busy)return;
  if(source==null||label==null){Status("Open an image before saving a label.",true);return;}
  try{
   // Reading these inputs finishes any number still being typed when Ctrl+S is pressed.
   size.Value=(int)sizeInput.Value;tone.Value=(int)toneInput.Value;
   using(var f=CreateSaveDialog())f.ShowDialog(this);
  }catch(Exception ex){LogError(ex);Status("Could not open the save window. Try again.",true);}
 }
 Form CreateSaveDialog(){
  var f=new Form{Text="Save label",ClientSize=new Size(440,180),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,Font=Font,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false,ShowInTaskbar=false};
  try{
   Put(f,new PictureBox{Image=label,SizeMode=PictureBoxSizeMode.Zoom,BackColor=Color.White,BorderStyle=BorderStyle.FixedSingle},20,18,112,84);
   Txt(f,"Label name",146,12,274,24,10,navy,true);
   var name=Put(f,new TextBox{Text=DefaultLabelName(),MaxLength=60,Font=Face(11,false),BackColor=pale,ForeColor=navy,BorderStyle=BorderStyle.FixedSingle,AccessibleName="Label name"},146,38,274,28);
   var note=Txt(f,"Saves the image, sticker size and adjustments on this PC.",146,70,274,42,9,muted);
   string hint=note.Text;
   name.TextChanged+=delegate{note.Text=hint;note.ForeColor=muted;};
   Action<string> retry=message=>{note.ForeColor=Color.Firebrick;note.Text=message;name.Focus();name.SelectAll();};
   var save=Btn(f,"Save label",146,122,150,42,delegate{
    string title=name.Text.Trim();
    if(title.Length==0){retry("Enter a name for this label.");return;}
    try{
     var matches=FindLabels(title);
     if(matches.Count>1){retry("Several saved labels use this name. Enter a different name.");return;}
     if(matches.Count==1&&MessageBox.Show(f,"\""+title+"\" is already saved. Replace it with this label?\n\nChoose No to enter a different name.","Replace saved label?",MessageBoxButtons.YesNo,MessageBoxIcon.Warning,MessageBoxDefaultButton.Button2)!=DialogResult.Yes){
      retry("Enter a different name to keep both labels.");return;
     }
     SaveLabel(title);
     // Remove the earlier version only after the new one is completely saved.
     bool replaced=matches.Count==0||DeleteLabel(matches[0]);
     fileName.Text=title;
     if(replaced)Status("Saved \""+title+"\". Reopen it from Saved labels.");
     else Status("Saved \""+title+"\", but the earlier version could not be removed. Delete it in Saved labels.",true);
     f.Close();
    }catch(UnauthorizedAccessException ex){LogError(ex);retry("Not saved. Windows blocked access to the saved labels folder.");}
    catch(Exception ex){LogError(ex);retry("Not saved. Check for free disk space and try again.");}
   },true);
   var cancel=Btn(f,"Cancel",304,122,116,42,delegate{f.Close();});
   f.AcceptButton=save;f.CancelButton=cancel;f.ActiveControl=name;name.SelectAll();
   return f;
  }catch(Exception){f.Dispose();throw;}
 }
 [System.Runtime.InteropServices.DllImport("user32.dll",EntryPoint="SendMessageW",CharSet=System.Runtime.InteropServices.CharSet.Unicode)]
 static extern IntPtr SendTextMessage(IntPtr window,int message,IntPtr option,string text);
 // Gray hint shown while the text box is empty, even when it has focus.
 static void Hint(TextBox input,string text){
  const int setCueBanner=0x1501;
  input.HandleCreated+=delegate{SendTextMessage(input.Handle,setCueBanner,new IntPtr(1),text);};
 }
 void LibraryDialog(){
  if(busy)return;
  try{using(var f=CreateLibraryDialog())f.ShowDialog(this);}
  catch(Exception ex){LogError(ex);Status("Could not open saved labels.",true);}
 }
 Form CreateLibraryDialog(){
  var f=new Form{Text="Saved labels",ClientSize=new Size(490,450),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false};
  try{
   f.KeyPreview=true;
   f.KeyDown+=delegate(object sender,KeyEventArgs e){if(e.KeyData==Keys.Escape){e.SuppressKeyPress=true;f.Close();}};
   var help=Txt(f,"Click a label to open it. Product labels are listed after your own.",12,8,466,26,10,muted);
   var field=Put(f,new Panel{BackColor=pale,Cursor=Cursors.IBeam},12,40,466,34);
   var search=Put(field,new TextBox{BorderStyle=BorderStyle.None,BackColor=pale,ForeColor=navy,Font=Face(11,false),AccessibleName="Search labels",AccessibleDescription="Search labels"},10,7,416,20);
   Hint(search,"Search labels");field.Click+=delegate{search.Focus();};
   var clear=Btn(field,"×",432,0,34,34,delegate{search.Focus();search.Clear();});
   clear.Font=Face(14,false);clear.AccessibleName="Clear search";clear.Visible=false;
   var list=Put(f,new Panel{AutoScroll=true},12,84,466,354);
   int unreadable=0;Action arrange=null;
   string[] files=Directory.Exists(Library)?Directory.GetFiles(Library,"*.txt"):new string[0];
   Array.Sort(files);Array.Reverse(files);
   var rows=new List<Panel>(); // Each Tag holds the label name to search.
   foreach(string file in files){
    try{
     string path=Path.ChangeExtension(file,null);
     string[] a=File.ReadAllLines(file);
     int index=int.Parse(a[1]);
     string title=a[0]+"   ·   "+(int.Parse(a[2])/8.0).ToString("0.#")+" × "+(int.Parse(a[3])/8.0).ToString("0.#")+" mm";
     Bitmap picture;
     using(var thumb=new Bitmap(path+".thumb"))picture=new Bitmap(thumb);
     var row=LabelRow(list,rows,picture,a[0],title,252,delegate{
      try{
       Roll roll=rolls[index];
       if(roll.w.ToString()!=a[2]||roll.h.ToString()!=a[3]||roll.sensor!=a[4]){
        MessageBox.Show(f,"This label was saved for a different sticker roll:\n"+title+", "+(a[4]=="bar"?"black marks on the back":"gaps between stickers")+".\n\nOpen Settings > Roll setup, choose "+(index==0?"the first roll":index==1?"the second roll":"the third roll")+" and enter these details. Then open this label again.","Different sticker roll");return;
       }
       using(var image=new Bitmap(path+".png")){
        StoreRoll(index,roll);SetImage(new Bitmap(image),a[0]);
       }
       Restore(new[]{int.Parse(a[5]),int.Parse(a[6]),int.Parse(a[7]),0,bool.Parse(a[8])?1:0,a.Length>10?int.Parse(a[9]):0,a.Length>10?int.Parse(a[10]):0});
       ResetHistory();f.Close();Status("Loaded "+roll.name+". Check the roll before printing.");
      }catch(Exception ex){LogError(ex);MessageBox.Show(f,"Could not open this label.");}
     });
     Btn(row,"Delete",364,0,76,60,delegate{
      if(MessageBox.Show(f,"Delete \""+a[0]+"\"? This cannot be undone.","Delete saved label?",MessageBoxButtons.YesNo,MessageBoxIcon.Warning,MessageBoxDefaultButton.Button2)!=DialogResult.Yes)return;
      if(!DeleteLabel(path)){MessageBox.Show(f,"Could not delete this label. Close other programs using it and try again.");return;}
      rows.Remove(row);row.Visible=false;arrange();search.Focus();
      // Wait until this button's click has finished before disposing its row.
      f.BeginInvoke(new Action(row.Dispose));
     });
    }catch(Exception ex){LogError(ex);unreadable++;}
   }
   if(unreadable>0){help.ForeColor=Color.Firebrick;help.Text=unreadable==1?"1 saved label could not be read and is not shown.":unreadable+" saved labels could not be read and are not shown.";}
   foreach(string file in BuiltInLabels.Files()){
    string title=BuiltInLabels.Title(file);
    LabelRow(list,rows,BuiltInLabels.Image(file),title,title+"   ·   30 × 22.5 mm",335,delegate{
     try{
      if(OpenBuiltIn(file))f.Close();
      else MessageBox.Show(f,"This label needs the 30 × 22.5 mm roll with gaps between stickers.\n\nOpen Settings > Roll setup, choose the second roll and enter these details. Then open this label again.","Different sticker roll");
     }catch(Exception ex){LogError(ex);MessageBox.Show(f,"Could not open this label.");}
    });
   }
   var noMatch=Txt(list,"No matching labels.\nTry another name or clear the search.",6,12,430,48,10,muted);
   noMatch.Visible=false;
   // Rows keep their loaded thumbnails. Searching only shows, hides and moves them.
   arrange=delegate{
    string query=search.Text.Trim();
    clear.Visible=search.TextLength>0;
    // Row positions are relative to the scroll offset, so return to the top first.
    list.AutoScrollPosition=Point.Empty;
    list.SuspendLayout();
    int y=0;
    foreach(var row in rows){
     bool match=((string)row.Tag).IndexOf(query,StringComparison.OrdinalIgnoreCase)>=0;
     if(match){row.Location=new Point(0,y);y+=68;}
     row.Visible=match;
    }
    noMatch.Location=new Point(6,12);noMatch.Visible=y==0;
    list.ResumeLayout(true);
   };
   search.TextChanged+=delegate{arrange();};
   // Enter opens the label when the search leaves exactly one match.
   search.KeyDown+=delegate(object sender,KeyEventArgs e){
    if(e.KeyData!=Keys.Enter)return;
    e.SuppressKeyPress=true;
    var matches=rows.FindAll(item=>item.Visible);
    if(search.Text.Trim().Length>0&&matches.Count==1)((Button)matches[0].Controls["open"]).PerformClick();
   };
   f.ActiveControl=search;
   return f;
  }catch(Exception){f.Dispose();throw;}
 }
 // Adds a label picture and its open button below the existing rows.
 static Panel LabelRow(Panel list,List<Panel> rows,Bitmap picture,string search,string title,int width,EventHandler open){
  var row=Put(list,new Panel{Tag=search},0,rows.Count*68,440,60);rows.Add(row);
  var pic=Put(row,new PictureBox{Image=picture,SizeMode=PictureBoxSizeMode.Zoom},0,0,98,60);
  pic.Disposed+=delegate{picture.Dispose();};
  var button=Btn(row,title,105,0,width,60,open);
  button.Name="open";button.TextAlign=ContentAlignment.MiddleLeft;button.UseMnemonic=false;button.AutoEllipsis=true;
  return row;
 }
 // Returns false if the second roll no longer has the size these labels were drawn for.
 bool OpenBuiltIn(string file){
  Roll roll=rolls[1];
  if(roll.w!=240||roll.h!=180||roll.sensor!="gap")return false;
  var image=BuiltInLabels.Image(file);
  StoreRoll(1,roll);SetImage(image,BuiltInLabels.Title(file));
  Status("Loaded "+roll.name+". Check the roll before printing.");
  return true;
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
