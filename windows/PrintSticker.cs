using System;
using System.IO;
using System.Runtime.InteropServices;
using Microsoft.Win32.SafeHandles;
using System.Net.Sockets;
using System.Text;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using System.Threading.Tasks;
public static class Device {
 static readonly string Local=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"PrintSticker","printer.txt");
 public static bool Configured{get{try{Read();return true;}catch{return false;}}}
 public static void Save(string[] a){
  if(!System.Text.RegularExpressions.Regex.IsMatch(a[0],"^[a-zA-Z0-9_-]{3,64}$"))throw new IOException();
  for(int i=1;i<3;i++){
   string v=a[i].Replace("-","").Replace(":","").ToUpperInvariant();
   if(!System.Text.RegularExpressions.Regex.IsMatch(v,"^[A-F0-9]{12}$"))throw new IOException();
   a[i]=v.Substring(0,2)+":"+v.Substring(2,2)+":"+v.Substring(4,2)+":"+v.Substring(6,2)+":"+v.Substring(8,2)+":"+v.Substring(10);
  }
  Directory.CreateDirectory(Path.GetDirectoryName(Local));File.WriteAllLines(Local,a);
 }
 static string[] Read(){
  string path=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData),"PrintSticker","zebra.txt");
  string[] a=File.ReadAllLines(File.Exists(Local)?Local:path);
  if(a.Length!=3||!System.Text.RegularExpressions.Regex.IsMatch(a[1],"^[0-9A-Fa-f:-]{17}$"))throw new IOException("Check printer settings.");
  return a;
 }
 public static string Serial{get{return Read()[0];}}
 public static string Mac{get{return Read()[1].Replace(":","-").ToUpperInvariant();}}
 public static byte[] Bluetooth(){string[] parts=Read()[2].Split(':');byte[] b=new byte[6];for(int i=0;i<6;i++)b[i]=Convert.ToByte(parts[5-i],16);return b;}
}
public class ZebraAddress : System.Net.EndPoint {
 public override System.Net.Sockets.AddressFamily AddressFamily {get{return (System.Net.Sockets.AddressFamily)32;}}
 public override System.Net.SocketAddress Serialize(){var a=new System.Net.SocketAddress(AddressFamily,30);byte[] mac=Device.Bluetooth();for(int i=0;i<6;i++)a[2+i]=mac[i];a[26]=1;return a;}
 public override System.Net.EndPoint Create(System.Net.SocketAddress a){return this;}
 public static System.Net.Sockets.Socket Open(){var s=new System.Net.Sockets.Socket((System.Net.Sockets.AddressFamily)32,System.Net.Sockets.SocketType.Stream,(System.Net.Sockets.ProtocolType)3);try{s.Connect(new ZebraAddress());s.ReceiveTimeout=5000;s.SendTimeout=8000;return s;}catch{s.Dispose();throw;}}
}
partial class Sticker : Form {

 class Roll {
  public string name,sensor;
  public int w,h,pitch,x,y;
  public Roll(string n,string s,int width,int height,int p){name=n;sensor=s;w=width;h=height;pitch=p;}
  public override string ToString(){return name;}
  public string Describe(){return (w/8.0).ToString("0.#")+" × "+(h/8.0).ToString("0.#")+" mm";}
 }
 Roll[] rolls={new Roll("Roll 1 – Wide Black Stripe","bar",384,203,226),new Roll("Roll 2 – Short Edge Marks","gap",240,180,199),new Roll("Roll 3 – Not set up","",0,0,0)};
 int current;
 Roll Active{get{return rolls[current];}}
 int W{get{return Active.w;}} int H{get{return Active.h;}}
 Label dimension;
 string RollFile{get{return Path.Combine(Path.GetDirectoryName(config),"rolls.txt");}}
 void LoadRolls(){
  try{
   if(!File.Exists(RollFile))return;
   var a=File.ReadAllLines(RollFile);
   for(int i=0;i<3;i++){
    var v=a[i+1].Split('|');var r=new Roll(v[0],v[1],int.Parse(v[2]),int.Parse(v[3]),int.Parse(v[4]));
    r.x=int.Parse(v[5]);r.y=int.Parse(v[6]);
    if(i==0&&r.w==384&&r.h==203&&r.sensor=="bar"&&r.pitch<203)r.pitch=226;
    if(r.w>=96&&r.w<=384&&r.h>=80&&r.h<=800&&Math.Abs(r.x)<=32&&Math.Abs(r.y)<=32&&(r.sensor=="bar"||r.sensor=="gap"))rolls[i]=r;
   }
   int n=int.Parse(a[0]);if(n>=0&&n<3&&rolls[n].w>0)current=n;
  }catch{current=0;}
 }
 void StoreRoll(int index,Roll r){
  string[] lines=new string[4];lines[0]=index.ToString();
  for(int i=0;i<3;i++){var a=i==index?r:rolls[i];lines[i+1]=String.Join("|",a.name,a.sensor,a.w,a.h,a.pitch,a.x,a.y);}
  Directory.CreateDirectory(Path.GetDirectoryName(config));File.WriteAllLines(RollFile,lines);
  ApplyRoll(index,r);
 }
 static void Sensor(Stream s,Roll r){
  if(Get(s,"media.sense_mode")!=r.sensor)throw new Attention("Different roll detected. Choose the matching roll and calibrate.");
 }
 static string DescribePitch(int pitch){return (pitch/8.0).ToString("0.0")+" mm between labels";}
 static int SearchInches(Roll r){
  int pitch=r.pitch>=r.h?r.pitch:r.h+32;
  return Math.Max(2,1+(pitch+202)/203);
 }
 static bool MatchesRoll(Roll r,int length){
  return length>=r.h&&length<=r.h+96&&(r.pitch==0||Math.Abs(length-r.pitch)<=8);
 }
 static void LimitSearch(Stream s,Roll r){
  int inches=SearchInches(r);
  Send(s,"! U1 setvar \"ezpl.label_length_max\" \""+inches+"\"");
  if(Get(s,"ezpl.label_length_max")!=inches.ToString())throw new Attention("Could not set the feed limit. Calibration skipped.");
 }
 static string Tool(string host,string action,Roll r,int distance){
  using(var s=Connect(host)){
   if(Get(s,"device.product_name")!="ZQ610 Plus")throw new Attention("Check the printer model.");
   if(action=="Read settings"){
    string sensor=Get(s,"media.sense_mode");
    return (sensor=="bar"?"Black marks":sensor=="gap"?"Gaps":"Other paper")+"   •   "+DescribePitch(int.Parse(Get(s,"zpl.label_length")));
   }
   if(action=="Calibrate"){
    Ready(s,0,true);
    LimitSearch(s,r);
    Send(s,"! U1 setvar \"media.type\" \"label\"");
    Send(s,"! U1 setvar \"media.sense_mode\" \""+r.sensor+"\"");
    System.Threading.Thread.Sleep(500);Sensor(s,r);
    Send(s,"~JC");System.Threading.Thread.Sleep(7000);
    Sensor(s,r);int measured=Ready(s,0);
    if(!MatchesRoll(r,measured)||Get(s,"media.type")!="label")throw new Attention("Roll does not match. Check the picture and reload the correct roll.");
    Send(s,"^XA^JUS^XZ");
    r.pitch=measured;return "Calibrated. "+DescribePitch(measured)+".";
   }
   Ready(s,0);
   if(action=="Retract"){
    Send(s,"! U1 REVERSE "+distance);System.Threading.Thread.Sleep(1400);
    return "Reverse sent. Check the edge before printing.";
   }
   Sensor(s,r);Ready(s,r.pitch);
   if(action=="Feed one"){Send(s,"~PH");System.Threading.Thread.Sleep(1800);Ready(s,r.pitch);return "Feed sent. Check that one label moved.";}
   if(action!="Test print")throw new Attention("Unknown action.");
   using(var image=new Bitmap(r.w,r.h)){
    using(var g=Graphics.FromImage(image)){
     g.Clear(Color.White);DrawGuide(g,r,Color.Black,2);
    }
    long before=long.Parse(Get(s,"odometer.total_label_count"));
    Send(s,Zpl(image));System.Threading.Thread.Sleep(3200);
    if(long.Parse(Get(s,"odometer.total_label_count"))!=before+1)throw new Attention("Check the test sticker before retrying.");
    return "Look for even margins and a centered + on one sticker.";
   }
  }
 }
 static NumericUpDown Number(Control p,int x,int y,int width,int min,int max,int initial){
  var n=new NumericUpDown{BackColor=pale,BorderStyle=BorderStyle.FixedSingle,Minimum=min,Maximum=max,DecimalPlaces=1,Increment=0.5M,Value=initial};
  return Put(p,n,x,y,width,30);
 }
 // Reads text while it is being typed. Reading Value here would reformat the unfinished number.
 static int TypedDots(NumericUpDown input,int previous){
  decimal mm;
  return decimal.TryParse(input.Text,out mm)?(int)Math.Round(Math.Max(input.Minimum,Math.Min(input.Maximum,mm))*8):previous;
 }
 readonly ToolTip tips=new ToolTip();
 Panel choices,edits;
 Button gear;
 void DrawRolls(){
  while(choices.Controls.Count>0)choices.Controls[0].Dispose();
  Txt(choices,"Sticker roll",18,4,140,36,13,navy,true);
  Btn(choices,"Calibrate",164,6,107,33,delegate{CalibrateRoll(current);});
  Txt(choices,"Match the back of the roll. Calibrate\nonly when changing roll types.",20,39,260,42,9,muted);
  for(int j=0;j<3;j++){
   int i=j;Roll r=rolls[i];if(r.w==0)continue;
   string title=i==0&&r.name.EndsWith("Wide Black Stripe")?"Full stripe":i==1&&r.name.EndsWith("Short Edge Marks")?"Edge marks":r.name;
   bool third=rolls[2].w!=0;
   int width=third?86:124;
   var b=Btn(choices,"",(third?11:16)+i*(width+8),85,width,151,delegate{SelectRoll(i);});
   b.AccessibleName=title+" "+r.Describe();tips.SetToolTip(b,"Fit the image to "+r.name+" without feeding stickers");
   b.FlatAppearance.BorderSize=i==current?2:1;b.FlatAppearance.BorderColor=i==current?blue:Color.LightSteelBlue;
   b.BackColor=i==current?pale:Color.White;
   b.Paint+=delegate(object sender,PaintEventArgs e){
    var g=e.Graphics;
    int w=third?56:r.sensor=="bar"?82:62,x=(width-w)/2;
    using(var backing=new SolidBrush(Color.FromArgb(224,208,164)))
    using(var paper=new SolidBrush(Color.FromArgb(255,250,231)))
    using(var ink=new SolidBrush(Color.FromArgb(27,30,35))){
     g.FillRectangle(Brushes.LightSteelBlue,x+2,13,w,82);
     g.FillRectangle(backing,x,11,w,82);
     if(i==2){
      var clip=g.Save();g.SetClip(new Rectangle(x,11,w,82));
      int faceW=Math.Max(4,Math.Min(w-6,60*r.w/r.h)),faceH=Math.Max(4,faceW*r.h/r.w);
      int x0=x+(w-faceW)/2;
      using(var panelBrush=new SolidBrush(b.BackColor))g.FillRectangle(panelBrush,x,11,w,82);
      g.FillRectangle(backing,x0-3,11,faceW+6,82);
      for(int row=-10;row<=10;row++){
       int y=52-faceH/2+row*(faceH+6);
       g.FillRectangle(paper,x0,y,faceW,faceH);
       if(r.sensor=="bar")g.FillRectangle(ink,x0-3,y+faceH+1,faceW+6,4);
      }
      g.Restore(clip);
     }else for(int k=0;k<3;k++){
      int y=12+k*29;
      g.FillRectangle(paper,x+3,y,w-6,22);
      if(k<2){
       int mark=r.sensor=="bar"?w:w/4;
       g.FillRectangle(ink,x+w-mark,y+23,mark,5);
      }
     }
    }
    var flags=TextFormatFlags.HorizontalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine|TextFormatFlags.VerticalCenter;
    TextRenderer.DrawText(g,title,b.Font,new Rectangle(3,98,width-6,24),i==current?blue:navy,flags);
    using(var small=Face(third?8:9,false))TextRenderer.DrawText(g,r.Describe(),small,new Rectangle(2,120,width-4,22),muted,flags);
    if(i==current){
     g.SmoothingMode=SmoothingMode.AntiAlias;
     using(var brush=new SolidBrush(blue))g.FillEllipse(brush,width-26,5,21,21);
     using(var pen=new Pen(Color.White,2))g.DrawLines(pen,new[]{new Point(width-21,15),new Point(width-17,19),new Point(width-10,11)});
    }
   };
  }
 }
 void ApplyRoll(int i,Roll r){
  bool sameSize=i==current&&r.w==W&&r.h==H;
  rolls[i]=r;current=i;dimension.Text=r.Describe();DrawRolls();
  // Alignment changes keep the image size, position and undo history.
  if(sameSize)RefreshImage();
  else{moveX=moveY=0;loading=true;size.Value=100;loading=false;RefreshImage();ResetHistory();}
  canvas.Invalidate();Light("Not checked",muted);
 }
 void SelectRoll(int i){
  if(busy)return;
  try{StoreRoll(i,rolls[i]);Status("Image size set. If you changed roll types, choose Calibrate.");}
  catch(IOException){Status("Could not save this roll.",true);}
  catch(UnauthorizedAccessException){Status("Could not save this roll.",true);}
 }
 static string ConfirmRoll(Roll r){
  return "Calibrate "+r.name+"?\n\nCheck the back of the roll first. Paper will feed and may advance several stickers.";
 }
 async void CalibrateRoll(int i){
  if(busy||MessageBox.Show(this,ConfirmRoll(rolls[i]),"Calibrate",MessageBoxButtons.YesNo,MessageBoxIcon.Question,MessageBoxDefaultButton.Button2)!=DialogResult.Yes)return;
  if(busy)return;
  Roll a=rolls[i],r=new Roll(a.name,a.sensor,a.w,a.h,a.pitch){x=a.x,y=a.y};
  busy=true;gear.Enabled=actions.Enabled=settings.Enabled=canvas.Enabled=test.Enabled=wifi.Enabled=usb.Enabled=bluetooth.Enabled=print.Enabled=false;
  Status("Calibrating… Keep the lid closed.");Light("Calibrating",muted);
  try{
   string host=(connection==usb)?UsbHost:null;
   if((connection==wifi)){string hint=address.Text.Trim();host=await Task.Run(()=>Discover(hint));address.Text=host;SaveConnection();}
   await Task.Run(()=>Tool(host,"Calibrate",r,0));
   StoreRoll(i,r);Success();Status(source==null?"Roll calibrated. Choose an image.":"Roll calibrated. Check the preview before printing.");
  }catch(Exception ex){Failure(ex);}
  finally{busy=false;gear.Enabled=actions.Enabled=settings.Enabled=canvas.Enabled=test.Enabled=wifi.Enabled=usb.Enabled=bluetooth.Enabled=true;print.Enabled=label!=null;}
 }
 Func<Task<string>> checkUpdates=Updates.CheckAsync;
 void Tools(string proof=null){
  if(busy)return;
  using(var f=new Form{Text="Printer settings",ClientSize=new Size(556,536),StartPosition=FormStartPosition.CenterParent,BackColor=Color.White,Font=Font,FormBorderStyle=FormBorderStyle.FixedDialog,MaximizeBox=false,MinimizeBox=false}){
   var panel=Put(f,new Panel(),0,0,556,476);
   var tabs=Put(panel,new Panel{BackColor=pale},22,18,512,44);
   var tools=Put(panel,new Panel(),0,76,556,400);
   var roll=Put(panel,new Panel(),0,76,556,400);
   var network=Put(panel,new Panel(),0,76,556,400);
   var pages=new[]{tools,roll,network};
   var nav=new Button[3];
   var note=Txt(f,"",24,478,508,52,10,navy);
   Action<int> page=selected=>{
    note.Text="";
    for(int k=0;k<3;k++){
     pages[k].Visible=k==selected;
     nav[k].BackColor=k==selected?blue:pale;
     nav[k].ForeColor=k==selected?Color.White:navy;
     nav[k].FlatAppearance.MouseOverBackColor=k==selected?blue:Color.FromArgb(211,226,246);
    }
   };
   for(int j=0;j<3;j++){
    int n=j;
    nav[j]=Btn(tabs,new[]{"Printer tools","Roll setup","Wi-Fi"}[j],4+j*168,4,168,36,delegate{page(n);});
   }
   Txt(network,"Wi-Fi printer",24,0,310,40,15,navy,true);
   Txt(network,"Find your Zebra on this network or enter its address below.",24,45,510,26,10,muted);
   Txt(network,"Printer IP address",24,102,490,26,10,navy,true);
   var clear=Btn(network,"Forget address",24,240,168,40,delegate{
    try{File.Delete(config);address.Clear();SelectConnection(wifi);Light("Not checked",muted);Status("Wi-Fi address cleared.");f.Close();}
    catch(IOException){Status("Could not clear the address.",true);}
    catch(UnauthorizedAccessException){Status("Could not clear the address.",true);}
   });
   var ip=Put(network,new TextBox{Text=address.Text,MaxLength=15,Font=Face(13,false),BackColor=pale,BorderStyle=BorderStyle.FixedSingle},24,139,314,34);
   var manual=Btn(network,"Use address",358,134,174,40,delegate{
    string value=ip.Text.Trim();
    if(!LocalAddress(value)){note.Text="Enter a printer IP on this network.";return;}
    SelectConnection(wifi);address.Text=value;Light("Not checked",muted);SaveConnection();f.Close();
   },true);
   Btn(network,"Set up printer via USB",24,286,260,40,delegate{if(panel.Enabled){f.Close();BeginInvoke(new Action(Setup));}});
   Txt(roll,"Roll",24,0,245,24,10,navy,true);
   Txt(roll,"Detect stickers by",290,0,242,24,10,navy,true);
   var pick=Put(roll,new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList},24,26,250,32);
   var sense=Put(roll,new ComboBox{DropDownStyle=ComboBoxStyle.DropDownList},290,26,242,32);
   sense.Items.AddRange(new object[]{"Black marks on the back","Gaps between stickers"});
   Txt(roll,"Name",24,60,245,24,10,navy);Txt(roll,"Width (mm)",290,60,114,24,10,navy);Txt(roll,"Height (mm)",418,60,114,24,10,navy);
   var name=Put(roll,new TextBox{MaxLength=32,BackColor=pale,BorderStyle=BorderStyle.FixedSingle},24,86,250,28);
   var width=Number(roll,290,86,114,0,48,0);var height=Number(roll,418,86,114,0,100,0);
   var alignment=Put(roll,new AlignmentPreview{AccessibleName="Print alignment preview"},24,132,290,208);
   Txt(roll,"Print alignment",328,128,204,26,11,navy,true);
   Txt(roll,"Print a test. If it is off center, drag the guide the other way and test again.",328,154,204,66,9,muted);
   Txt(roll,"Right (mm)",328,222,96,24,10,navy);Txt(roll,"Down (mm)",436,222,96,24,10,navy);
   var dx=Number(roll,328,248,96,-4,4,0);var dy=Number(roll,436,248,96,-4,4,0);
   dx.DecimalPlaces=dy.DecimalPlaces=2;dx.Increment=dy.Increment=0.25M;
   dx.AccessibleName="Move right in millimeters";dy.AccessibleName="Move down in millimeters";
   Txt(roll,"Use minus for left or up.",328,277,204,24,9,muted);
   Btn(roll,"Reset to center",328,306,204,34,delegate{dx.Value=dy.Value=0;});
   EventHandler updateAlignment=delegate{
    var draft=alignment.Draft;
    alignment.UpdateDraft(TypedDots(width,draft.w),TypedDots(height,draft.h),TypedDots(dx,draft.x),TypedDots(dy,draft.y));
   };
   foreach(var input in new[]{width,height,dx,dy})input.TextChanged+=updateAlignment;
   alignment.Dragged+=delegate{
    // Reading Value first finishes any typed edit, so it cannot replace the dragged position.
    decimal right=alignment.Draft.x/8M,down=alignment.Draft.y/8M;
    if(dx.Value!=right)dx.Value=right;
    if(dy.Value!=down)dy.Value=down;
   };
   bool working=false;
   var find=Btn(network,"Auto-detect",358,0,174,40,async delegate{
    if(working||busy)return;
    working=true;panel.Enabled=false;
    note.Text="Looking for your Zebra on Wi-Fi…";
    try{
     await searchWifi();
     ip.Text=address.Text;
     note.Text=info.Text.Length==0?"✓  Printer ready":info.Text;
    }finally{working=false;panel.Enabled=true;}
   },true);
   pick.SelectedIndexChanged+=delegate{
    if(pick.SelectedIndex<0)return;Roll a=rolls[pick.SelectedIndex];name.Text=a.w==0?"Roll 3":a.name;sense.SelectedIndex=a.sensor=="bar"?0:a.sensor=="gap"?1:-1;
    width.Value=Math.Round(a.w/8M,1);height.Value=Math.Round(a.h/8M,1);dx.Value=a.x/8M;dy.Value=a.y/8M;
    note.Text=a.w==0?"Measure the sticker without the gap (up to 48 mm wide). Choose how to detect it, then calibrate.":(a.pitch>0?DescribePitch(a.pitch)+". ":"")+(pick.SelectedIndex==1?"Check the estimated size before printing.":"Save to use this roll.");
   };
   pick.Items.AddRange(rolls);pick.SelectedIndex=current;
   var back=Number(tools,244,235,93,1,10,3);
   var activeRoll=Txt(tools,Active.name,24,0,510,38,14,navy,true);
   Action<string> act=async action=>{
    if(working)return;
    bool editing=roll.Visible;
    int i=editing?pick.SelectedIndex:current;
    Roll a=rolls[i];string sensor=sense.SelectedIndex==0?"bar":"gap";
    int w=(int)Math.Round(width.Value*8),h=(int)Math.Round(height.Value*8);
    Roll r=new Roll(name.Text.Trim().Replace("|"," "),sensor,w,h,(sensor==a.sensor&&h==a.h)?a.pitch:0);
    r.x=(int)Math.Round(dx.Value*8);r.y=(int)Math.Round(dy.Value*8);
    if(!editing)r=Active;
    if(action!="Read settings"&&action!="Retract"){
     if(r.name.Length==0||r.w<96||r.h<80||(editing&&sense.SelectedIndex<0)){note.Text="Enter a name, sensor and size (at least 12 × 10 mm).";return;}
     if(action!="Calibrate"&&action!="Save roll"&&r.pitch==0){note.Text="Calibrate this new size or sensor before using it.";return;}
    }
    string prompt=action=="Calibrate"?ConfirmRoll(r):action=="Retract"?"Pull back "+back.Value+" mm? Leave enough paper outside the lid.":action=="Test print"?"Print one alignment test using these settings?":"";
    if(prompt!=""&&MessageBox.Show(f,prompt,action,MessageBoxButtons.YesNo,MessageBoxIcon.Question,MessageBoxDefaultButton.Button2)!=DialogResult.Yes)return;
    working=true;ip.Enabled=manual.Enabled=clear.Enabled=panel.Enabled=false;
    try{
     string result=r.pitch==0?"Roll saved. Calibrate once you load it.":"Roll saved.";
     if(action!="Save roll"){
      note.Text=action+"…";int distance=(int)Math.Round(back.Value*8);
      string host=(connection==wifi)?address.Text.Trim():(connection==usb)?UsbHost:null;
      if((connection==wifi)){string hint=host;host=await Task.Run(()=>Discover(hint));address.Text=host;ip.Text=host;SaveConnection();}
      result=await Task.Run(()=>Tool(host,action,r,distance));
     }
     if(action=="Calibrate"||action=="Save roll"){StoreRoll(i,r);pick.Items[i]=r;pick.SelectedIndex=i;activeRoll.Text=Active.name;}
     note.Text=result;Status(result);
    }catch(Attention ex){note.Text=ex.Message;}
    catch(Exception){note.Text=action=="Save roll"?"Could not save this roll.":"Check the connection and printer before trying again.";}
    finally{working=false;ip.Enabled=manual.Enabled=clear.Enabled=panel.Enabled=true;}
   };
   Txt(tools,"Check the sensor and sticker spacing",24,46,320,40,10,navy);
   Btn(tools,"Read settings",354,46,178,40,delegate{act("Read settings");});
   Txt(tools,"Advance one blank sticker",24,106,320,40,10,navy);
   Btn(tools,"Feed one",354,106,178,40,delegate{act("Feed one");});
   Txt(tools,"Print an alignment guide",24,166,320,40,10,navy);
   Btn(tools,"Test print",354,166,178,40,delegate{act("Test print");});
   Txt(tools,"Pull paper back (mm)",24,226,212,40,10,navy);
   Btn(tools,"Retract",354,226,178,40,delegate{act("Retract");});
   tools.Paint+=delegate(object sender,PaintEventArgs e){
    using(var pen=new Pen(pale))for(int y=96;y<=276;y+=60)e.Graphics.DrawLine(pen,24,y,532,y);
   };
   Btn(roll,"Calibrate",24,352,138,42,delegate{act("Calibrate");});
   Btn(roll,"Test print",176,352,138,42,delegate{act("Test print");});
   Btn(roll,"Save roll",328,352,204,42,delegate{act("Save roll");},true);
   Txt(tools,"Zebra Label Print   ·   v"+Updates.VersionText,24,286,316,40,10,muted);
   var update=Btn(tools,"Check for updates",354,286,178,40,null);
   update.Click+=async delegate{
    if(working||busy)return;
    update.Enabled=false;
    update.Text="Checking…";
    note.Text="";
    string result=await checkUpdates();
    if(f.IsDisposed||f.Disposing)return;
    update.Enabled=true;
    update.Text="Check for updates";
    if(tools.Visible)note.Text=result;
   };
   page(0);
   f.FormClosing+=delegate(object sender,FormClosingEventArgs e){e.Cancel=working;};
   if(proof!=null){
    f.Show();
    for(int p=0;p<3;p++){
     nav[p].PerformClick();f.Refresh();
     for(int j=0;j<3;j++)if(pages[j].Visible!=(j==p))throw new Exception("Settings tab");
     using(var snap=new Bitmap(f.Width,f.Height)){f.DrawToBitmap(snap,new Rectangle(0,0,f.Width,f.Height));snap.Save(proof+"-setup"+p+".png",System.Drawing.Imaging.ImageFormat.Png);}
    }
     nav[1].PerformClick();
     dx.Value=1.25M;dy.Value=-0.75M;
     if(alignment.Draft.x!=10||alignment.Draft.y!=-6)throw new Exception("Guide input sync");
     var mouse=typeof(AlignmentPreview);
     var flags=System.Reflection.BindingFlags.NonPublic|System.Reflection.BindingFlags.Instance;
     foreach(string nameOfEvent in new[]{"OnMouseDown","OnMouseMove","OnMouseUp"}){
      int x=nameOfEvent=="OnMouseDown"?145:240;
      mouse.GetMethod(nameOfEvent,flags).Invoke(alignment,new object[]{new MouseEventArgs(MouseButtons.Left,1,x,96,0)});
     }
     if(dx.Value!=4M||dy.Value!=-0.75M)throw new Exception("Guide drag bounds");
     mouse.GetMethod("OnMouseDown",flags).Invoke(alignment,new object[]{new MouseEventArgs(MouseButtons.Left,2,145,96,0)});
     if(dx.Value!=0||dy.Value!=0)throw new Exception("Guide reset");
     nav[0].PerformClick();
     update.PerformClick();
     if(note.Text!="Update test"||!update.Enabled)throw new Exception("Update button");
     nav[2].PerformClick();
     find.PerformClick();
     pick.SelectedIndex=1;if(width.Value!=30||height.Value!=22.5M)throw new Exception("Small roll size");
     pick.SelectedIndex=2;if(width.Value!=0||sense.SelectedIndex!=-1)throw new Exception("Third roll");
     f.Close();return;
   }
   f.ShowDialog(this);
  }
 }

 Bitmap source, label;

 Label info=new Label();
 Button print=new Button(),open=new Button(),rotate=new Button();

 TrackBar tone=new TrackBar();
 bool busy;
 readonly Button usb=new Button(),wifi=new Button(),bluetooth=new Button();
 Button connection;
 void SelectConnection(Button selected){
  connection=selected;
  foreach(var mode in new[]{usb,bluetooth,wifi}){
   mode.BackColor=selected==mode?blue:Color.FromArgb(40,59,83);
   mode.FlatAppearance.MouseOverBackColor=selected==mode?blue:Color.FromArgb(52,82,120);
  }
  ConnectionChanged();
 }
 readonly TextBox address=new TextBox();
 readonly string config=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"PrintSticker","connection.txt");
 Func<Task> searchWifi;
 Action checkPrinter;
 Label indicator;
 string LinkName(){return (connection==wifi)?"Wi-Fi":(connection==usb)?"USB":"Bluetooth";}
 void Light(string state,Color color){
  if(test!=null)test.Text=(color==muted||color==Color.Firebrick||charge=="")?"Check printer":"Check   ▰ "+charge;
  if(indicator==null)return;
  indicator.Text=color==muted?"":color==Color.Firebrick?"!":"✓";
  tips.SetToolTip(indicator,LinkName()+" • "+state);
  indicator.ForeColor=color==muted?Color.LightSteelBlue:color==Color.Firebrick?Color.LightSalmon:Color.LightGreen;
 }
 void Success(){
  Light("Ready at "+DateTime.Now.ToString("h:mm tt"),Color.FromArgb(19,116,64));
 }
 class Attention:IOException{public Attention(string text):base(text){}}
 void Failure(Exception ex,bool checking=false){
  if(ex is Attention){Light("Check printer",Color.Firebrick);Status(ex.Message,true);}
  else{Light("Not connected",Color.Firebrick);Status((connection==wifi)?"Wake the printer and check that it’s on the same Wi-Fi.":(connection==usb)?(checking?"Connect the Zebra with a USB data cable and turn it on.":"Check the USB cable and printer. Check the last sticker before retrying."):"Wake the printer and check Bluetooth pairing.",true);}
 }
 static byte[] Question(string service){
  using(var m=new MemoryStream()){
   m.Write(new byte[]{0x50,0x53,0,0,0,1,0,0,0,0,0,0},0,12);
   foreach(var part in (service+"._tcp.local").Split('.')){
    var bytes=Encoding.ASCII.GetBytes(part);m.WriteByte((byte)bytes.Length);m.Write(bytes,0,bytes.Length);
   }
   m.Write(new byte[]{0,0,12,0,1},0,5);return m.ToArray();
  }
 }
 static bool PrinterReply(byte[] reply){
  if(reply.Length<12||(reply[2]&128)==0)return false;
  string ad=Encoding.ASCII.GetString(reply).ToUpperInvariant();
  return ad.Contains(Device.Serial)||ad.Contains("ZQ610")||ad.Contains("ZEBRA");
 }
 static string Verify(string ip){
  try{using(var s=Connect(ip)){return ip;}}catch(Exception){return null;}
 }
 static bool LocalAddress(string host){
  System.Net.IPAddress remote;
  if(!System.Net.IPAddress.TryParse(host,out remote)||remote.AddressFamily!=AddressFamily.InterNetwork)return false;
  var target=remote.GetAddressBytes();
  foreach(var adapter in System.Net.NetworkInformation.NetworkInterface.GetAllNetworkInterfaces()){
   if(adapter.OperationalStatus!=System.Net.NetworkInformation.OperationalStatus.Up)continue;
   foreach(var addr in adapter.GetIPProperties().UnicastAddresses){
    if(addr.Address.AddressFamily!=AddressFamily.InterNetwork||addr.IPv4Mask==null)continue;
    var mask=addr.IPv4Mask.GetAddressBytes();var local=addr.Address.GetAddressBytes();bool match=true;
    for(int i=0;i<4;i++)if((target[i]&mask[i])!=(local[i]&mask[i]))match=false;
    if(match&&!addr.Address.Equals(remote)&&mask[0]!=0)return true;
   }
  }
  return false;
 }
 static readonly byte[] ZebraRequest={46,44,58,1,0,0};
 static bool ZebraResponse(byte[] packet){
  // Zebra discovery replies have their own signature, not a DNS response flag.
  if(packet.Length<12||packet[0]!=58||packet[1]!=44||packet[2]!=46)return false;
  string text=Encoding.ASCII.GetString(packet);
  return text.IndexOf(Device.Serial,StringComparison.OrdinalIgnoreCase)>=0||
         text.IndexOf("ZQ610",StringComparison.OrdinalIgnoreCase)>=0;
 }
 static string DirectDiscovery(){
  var clock=System.Diagnostics.Stopwatch.StartNew();
  foreach(var nic in System.Net.NetworkInformation.NetworkInterface.GetAllNetworkInterfaces()){
   if(nic.OperationalStatus!=System.Net.NetworkInformation.OperationalStatus.Up||
      nic.NetworkInterfaceType!=System.Net.NetworkInformation.NetworkInterfaceType.Wireless80211)continue;
   foreach(var local in nic.GetIPProperties().UnicastAddresses){
    if(local.Address.AddressFamily!=AddressFamily.InterNetwork||local.IPv4Mask==null)continue;
    var bytes=local.Address.GetAddressBytes();
    if(bytes[0]==169&&bytes[1]==254)continue;
    // Only hosts in this interface's subnet, capped at the local /24.
    int mask=local.IPv4Mask.GetAddressBytes()[3];
    int self=bytes[3],first=(self&mask)+1,last=(self|(~mask&255))-1;
    if(first>last)continue;
    try{
     using(var udp=new UdpClient(new System.Net.IPEndPoint(local.Address,0))){
      udp.Client.ReceiveTimeout=100;
      udp.Client.SendTimeout=100;
      for(int pass=0;pass<2&&clock.ElapsedMilliseconds<7000;pass++){
       int next=first;
       long finish=long.MaxValue;
       while(clock.ElapsedMilliseconds<Math.Min(finish,7000L)){
        // Send small groups to allow time for Wi-Fi neighbor resolution.
        for(int sent=0;sent<8&&next<=last;next++){
         if(next==self)continue;
         bytes[3]=(byte)next;
         var target=new System.Net.IPEndPoint(new System.Net.IPAddress(bytes),4201);
         try{udp.Send(ZebraRequest,ZebraRequest.Length,target);}catch(SocketException){}
         sent++;
        }
        if(next>last&&finish==long.MaxValue)finish=clock.ElapsedMilliseconds+950;
        System.Threading.Thread.Sleep(55);
        for(int n=0;n<16;n++){
         var from=new System.Net.IPEndPoint(System.Net.IPAddress.Any,0);
         byte[] reply;
         try{if(udp.Available==0)break;reply=udp.Receive(ref from);}catch(SocketException){continue;}
         var ip=from.Address.GetAddressBytes();
         if(from.Port!=4201||ip[0]!=bytes[0]||ip[1]!=bytes[1]||ip[2]!=bytes[2]||
            ip[3]<first||ip[3]>last||ip[3]==self||!ZebraResponse(reply))continue;
         // Never select or print to a device based on its advertisement alone.
         string verified=Verify(from.Address.ToString());
         if(verified!=null)return verified;
         if(clock.ElapsedMilliseconds>=7000)return null;
        }
       }
      }
     }
    }catch(SocketException){}
   }
  }
  return null;
 }
 static string Broadcast(){
  foreach(var nic in System.Net.NetworkInformation.NetworkInterface.GetAllNetworkInterfaces()){
   if(nic.OperationalStatus!=System.Net.NetworkInformation.OperationalStatus.Up||
    (nic.NetworkInterfaceType!=System.Net.NetworkInformation.NetworkInterfaceType.Wireless80211&&nic.NetworkInterfaceType!=System.Net.NetworkInformation.NetworkInterfaceType.Ethernet))continue;
   var props=nic.GetIPProperties();if(props.GatewayAddresses.Count==0)continue;
   foreach(var local in props.UnicastAddresses){
    if(local.Address.AddressFamily!=AddressFamily.InterNetwork||local.IPv4Mask==null)continue;
    var b=local.Address.GetAddressBytes();var mask=local.IPv4Mask.GetAddressBytes();
    if(mask[3]>=254)continue;
    for(int i=0;i<4;i++)b[i]|=(byte)~mask[i];
    var target=new System.Net.IPEndPoint(new System.Net.IPAddress(b),4201);
    for(int pass=0;pass<2;pass++)try{
     using(var u=new UdpClient(new System.Net.IPEndPoint(local.Address,0))){
      u.EnableBroadcast=true;u.Client.ReceiveTimeout=250;
      byte[] ask=ZebraRequest;
      for(int k=0;k<3;k++)u.Send(ask,ask.Length,target);
      var timer=System.Diagnostics.Stopwatch.StartNew();
      while(timer.ElapsedMilliseconds<1000){
       var from=new System.Net.IPEndPoint(System.Net.IPAddress.Any,0);
       byte[] reply;try{reply=u.Receive(ref from);}catch(SocketException){continue;}
       if(from.Port==4201&&ZebraResponse(reply)){
        string found=Verify(from.Address.ToString());if(found!=null)return found;
       }
      }
     }
    }catch(SocketException){}
   }
  }
  return null;
 }
 static string Discover(string cached,bool fresh=false){
  if(fresh){string direct=DirectDiscovery();if(direct!=null)return direct;}
  if(!String.IsNullOrWhiteSpace(cached)&&LocalAddress(cached)&&Verify(cached)!=null)return cached;
  // Ask Windows only for this Zebra's Wi-Fi adapter, then verify its serial number.
  try{
   using(var query=new System.Management.ManagementObjectSearcher(@"root\StandardCimv2",
       "SELECT IPAddress FROM MSFT_NetNeighbor WHERE LinkLayerAddress='"+Device.Mac+"'"))
   using(var records=query.Get()){
    foreach(System.Management.ManagementObject item in records){
     string known=item["IPAddress"] as string;
     if(!String.IsNullOrEmpty(known)&&LocalAddress(known)&&Verify(known)!=null)return known;
    }
   }
  }catch(System.Management.ManagementException){}catch(UnauthorizedAccessException){}catch(System.Runtime.InteropServices.COMException){}
  string found=fresh?null:DirectDiscovery();if(found!=null)return found;
  found=Broadcast();if(found!=null)return found;
  var candidates=new System.Collections.Generic.HashSet<string>();
  var checks=new System.Collections.Generic.List<Task<string>>();
  try{
   using(var udp=new UdpClient(AddressFamily.InterNetwork)){
    udp.Client.ReceiveTimeout=250;
    var target=new System.Net.IPEndPoint(System.Net.IPAddress.Parse("224.0.0.251"),5353);
    for(int pass=0;pass<2;pass++){
     foreach(var name in new[]{"_pdl-datastream","_printer","_ipp","_ipps"}){
      byte[] question=Question(name);udp.Send(question,question.Length,target);
     }
     var timer=System.Diagnostics.Stopwatch.StartNew();
     while(timer.ElapsedMilliseconds<1200){
      foreach(var check in checks)if(check.IsCompleted&&check.Result!=null)return check.Result;
      var from=new System.Net.IPEndPoint(System.Net.IPAddress.Any,0);
      byte[] packet;
      try{packet=udp.Receive(ref from);}catch(SocketException){continue;}
      if(from.Port!=5353||!PrinterReply(packet))continue;
      string ip=from.Address.ToString();
      if(candidates.Count<8&&candidates.Add(ip))checks.Add(Task.Run(()=>Verify(ip)));
     }
    }
   }
  }catch(SocketException){}
  foreach(var check in checks)if(check.Result!=null)return check.Result;
  try{string ip=FindIP();if(Verify(ip)!=null)return ip;}catch(Exception){}
  throw new IOException("Zebra not found. Wake the printer and check that it is on this Wi-Fi network. You can also type its WLAN IP.");
 }
 async Task Detect(){
  if(busy)return;
  SelectConnection(wifi);busy=true;
  gear.Enabled=actions.Enabled=settings.Enabled=canvas.Enabled=test.Enabled=wifi.Enabled=usb.Enabled=bluetooth.Enabled=address.Enabled=print.Enabled=false;
  Light("Searching…",muted);Status("Looking for your Zebra on Wi-Fi…");
  try{
   string found=await Task.Run(()=>Discover(null,true));
   address.Text=found;SaveConnection();
   await Task.Run(()=>Run(null,0,null,null,found));Success();Status("");
  }catch(Exception ex){Failure(ex);}
  finally{busy=false;gear.Enabled=actions.Enabled=settings.Enabled=canvas.Enabled=test.Enabled=wifi.Enabled=usb.Enabled=bluetooth.Enabled=address.Enabled=true;print.Enabled=label!=null;}
 }
 void ConnectionChanged(){
  Light("Not checked",muted);
  if(info!=null)Status("");
 }
 void SaveConnection(){
  try{Directory.CreateDirectory(Path.GetDirectoryName(config));File.WriteAllLines(config,new[]{(connection==wifi)?"wifi":(connection==usb)?"usb":"bt",address.Text.Trim()});}
  catch(IOException){Status("Connected. Could not save preferences.",true);}
  catch(UnauthorizedAccessException){Status("Connected. Could not save preferences.",true);}
 }
 const string UsbHost="usb";
 [DllImport("cfgmgr32.dll",CharSet=CharSet.Unicode)]
 static extern int CM_Get_Device_Interface_List_SizeW(out int length,ref Guid type,string id,int flags);
 [DllImport("cfgmgr32.dll",CharSet=CharSet.Unicode)]
 static extern int CM_Get_Device_Interface_ListW(ref Guid type,string id,[Out] char[] buffer,int length,int flags);
 [DllImport("kernel32.dll",CharSet=CharSet.Unicode,SetLastError=true)]
 static extern SafeFileHandle CreateFileW(string name,uint access,uint share,IntPtr security,uint creation,uint flags,IntPtr template);
 [DllImport("kernel32.dll")]
 static extern bool CancelIoEx(SafeFileHandle handle,IntPtr request);
 static string[] UsbPaths(){
  Guid type=new Guid("28d78fad-5a12-11d1-ae5b-0000f803a8c2");
  for(int attempt=0;attempt<3;attempt++){
   int length;
   if(CM_Get_Device_Interface_List_SizeW(out length,ref type,null,0)!=0)break;
   var buffer=new char[length];
   if(CM_Get_Device_Interface_ListW(ref type,null,buffer,length,0)==0)
    return new string(buffer).Split(new char[]{'\0'},StringSplitOptions.RemoveEmptyEntries);
  }
  throw new Attention("Windows could not list USB printers. Reconnect the cable.");
 }
 static Stream OpenUsb(bool setup=false){
  string error="Plug the Zebra into this PC with a USB data cable and switch it on.";
  foreach(string path in UsbPaths()){
   if(path.IndexOf("#VID_0A5F&",StringComparison.OrdinalIgnoreCase)<0)continue;
   error="Cannot open the USB Zebra. Close other printer apps and reconnect the cable.";
   var handle=CreateFileW(path,0xC0000000,3,IntPtr.Zero,3,0x40000000,IntPtr.Zero);
   if(handle.IsInvalid){handle.Dispose();continue;}
   FileStream stream=null;
   try{
    stream=new FileStream(handle,FileAccess.ReadWrite,1,true);
    if(setup?Get(stream,"device.product_name")=="ZQ610 Plus":String.Equals(Get(stream,"device.unique_id"),Device.Serial,StringComparison.OrdinalIgnoreCase))return stream;
    error="Another Zebra is plugged in. Connect your ZQ610 Plus.";
   }catch(IOException){error="USB printer did not respond. Check the cable and try again.";}
   catch(Exception){handle.Dispose();throw;}
   if(stream!=null)stream.Dispose();else handle.Dispose();
  }
  throw new Attention(error);
 }
 static int Transfer(Stream stream,byte[] bytes,bool write){
  var file=stream as FileStream;
  if(file==null){
   if(!write)return stream.Read(bytes,0,bytes.Length);
   stream.Write(bytes,0,bytes.Length);return bytes.Length;
  }
  var op=write?file.BeginWrite(bytes,0,bytes.Length,null,null):file.BeginRead(bytes,0,bytes.Length,null,null);
  using(var wait=op.AsyncWaitHandle){
   if(!wait.WaitOne(write?8000:5000)){
    CancelIoEx(file.SafeFileHandle,IntPtr.Zero);
    try{if(write)file.EndWrite(op);else file.EndRead(op);}catch(IOException){}
    throw new IOException("USB timeout.");
   }
   if(!write)return file.EndRead(op);
   file.EndWrite(op);return bytes.Length;
  }
 }
 static Stream Connect(string host){
  if(host==UsbHost)return OpenUsb();
  if(host==null)return new NetworkStream(ZebraAddress.Open(),true);
  System.Net.IPAddress ip;
  if(!System.Net.IPAddress.TryParse(host,out ip)||ip.AddressFamily!=AddressFamily.InterNetwork||host!=ip.ToString()||ip.GetAddressBytes()[0]==0||ip.GetAddressBytes()[0]>=224)
   throw new IOException("Enter the printer's WLAN IPv4 address from its Network menu.");
  var socket=new Socket(AddressFamily.InterNetwork,SocketType.Stream,ProtocolType.Tcp);
  try{
   var ar=socket.BeginConnect(ip,9100,null,null);
   using(var wait=ar.AsyncWaitHandle){
    if(!wait.WaitOne(4500))throw new IOException("Printer timed out. Check the IP and Wi-Fi connection.");
    socket.EndConnect(ar);
   }
   socket.SendTimeout=8000;socket.ReceiveTimeout=5000;
   var link=new NetworkStream(socket,true);
   if(!String.Equals(Get(link,"device.unique_id"),Device.Serial,StringComparison.OrdinalIgnoreCase))
    throw new IOException("This IP did not identify as your Zebra. Nothing sent to print.");
   return link;
  }catch{socket.Dispose();throw;}
 }
 static string FindIP(){
  try{using(var s=Connect(null)){
   string ip=Get(s,"wlan.ip.addr");
   if(ip=="?"||ip=="0.0.0.0"||ip.Length==0)throw new IOException("No WLAN address reported. Check Wi-Fi on the printer.");
   return ip;
  }}catch(SocketException){throw new IOException("Bluetooth lookup unavailable. Enter the WLAN IP shown on the printer.");}
 }
 static void Send(Stream s,string text){
  byte[] b=Encoding.ASCII.GetBytes(text+"\r\n");
  Transfer(s,b,true);
 }
 static string Ask(Stream s,string cmd){
  Send(s,cmd); string result="";byte[] b=new byte[512];
  while(result.Length<4096){int n=Transfer(s,b,false); if(n==0)break;result+=Encoding.ASCII.GetString(b,0,n);
   result=result.Trim(); if(cmd=="~HS"?result.Split('\x03').Length>=4:result.Length>1 && result.EndsWith("\""))return result.Trim('"');}
  throw new IOException("Incomplete printer response.");
 }
 static string Get(Stream s,string k){return Ask(s,"! U1 getvar \""+k+"\"");}
 static int Ready(Stream s,int pitch,bool calibrating=false){
  var status=Ask(s,"~HS").Split('\x02');var a=status[1].Split(',');var b=status[2].Split(',');
  if(b[2]!="0")throw new Attention("Close the printer lid.");
  if(!calibrating&&a[1]!="0")throw new Attention("Check the roll and close the lid. If loaded, select the roll picture.");
  if(!calibrating&&a[2]!="0")throw new Attention("Printing is paused. Resume on the printer.");
  if(a[4]!="000")throw new Attention("Printer busy. Wait for the current job to finish.");
  int measured=int.Parse(a[3]);if(pitch>0&&Math.Abs(measured-pitch)>3)throw new Attention("Check the label size before printing.");return measured;
 }
 string Run(string job,int copies,Func<bool> stop,Action<int> progress,string host=null){
  using(var s=Connect(host)){
   if(Get(s,"device.product_name")!="ZQ610 Plus")throw new Attention("Check the printer model.");
   int percent;
   charge=int.TryParse(Get(s,"power.relative_state_of_charge"),out percent)&&percent>=0&&percent<=100?percent+"%":"";
   if(Active.pitch==0)throw new Attention("Calibrate this roll before printing.");
   Sensor(s,Active);Ready(s,Active.pitch);
   if(job==null)return "Printer is ready.";
   long before=long.Parse(Get(s,"odometer.total_label_count"));
   progress(0);int done=0;
   try{
    while(done<copies){
     if(stop())return "Stopped after "+done+" of "+copies+".";
     Send(s,job);
     bool advanced=false;
    for(int i=0;i<8;i++){System.Threading.Thread.Sleep(850);long after=long.Parse(Get(s,"odometer.total_label_count"));
     if(after>before){if(after-before!=1)throw new IOException("Unexpected feed count.");before=after;done++;progress(done);advanced=true;break;}}
    if(!advanced)throw new IOException("Counter unchanged.");
     Ready(s,Active.pitch);
    }
    return "Printed "+done+" of "+copies+".";
   }catch(Exception){throw new Attention("Printing interrupted. Count the stickers before trying again.");}
  }
 }
 static string Zpl(Bitmap map){
  int W=map.Width,H=map.Height,stride=(W+7)/8;var data=new byte[stride*H];int total=0;
  for(int i=0;i<W*H;i++)if(map.GetPixel(i%W,i/W).R==0){data[(i/W)*stride+(i%W)/8]|=(byte)(128>>(i%W%8));total++;}
  if(total==0||total>W*H*0.85)throw new Attention("Adjust the image so the sticker isn’t blank or too dark.");
  return "^XA^PON^PW384^LH0,0^LS0^FO"+((384-W)/2)+",0^GFA,"+data.Length+","+data.Length+","+stride+","+BitConverter.ToString(data).Replace("-","")+"^FS^PQ1^XZ";
 }
 Bitmap Fit(Bitmap src,int mode,int threshold,int size){
  var map=new Bitmap(W,H);
  double scale=Math.Min((W-32.0)/src.Width,(H-24.0)/src.Height)*size/100.0;
  int w=Math.Max(1,(int)Math.Round(scale*src.Width)),h=Math.Max(1,(int)Math.Round(scale*src.Height));
  using(var g=Graphics.FromImage(map)){
   g.Clear(Color.Transparent);g.InterpolationMode=InterpolationMode.HighQualityBicubic;g.PixelOffsetMode=PixelOffsetMode.HighQuality;
   g.DrawImage(src,new Rectangle((W-w)/2,(H-h)/2,w,h),0,0,src.Width,src.Height,GraphicsUnit.Pixel);
  }
  int left=W,top=H,right=0,bottom=0;
  double[] error=new double[W*(H+1)+1];
  for(int y=0;y<H;y++)for(int x=0;x<W;x++){
   Color c=map.GetPixel(x,y);int light=mode==1?0:(299*c.R+587*c.G+114*c.B)/1000;
   int n=y*W+x;
   double value=255-(255-light)*c.A/255;
   if(mode==2 && value<255){
    value=Math.Min(255,Math.Max(0,value+threshold*-1+128))+error[n];
    double e=(value<128?value:value-255)/16;
    if(x<W-1){error[n+1]+=7*e;error[n+W+1]+=e;}
    if(x>0)error[n+W-1]+=3*e;
    error[n+W]+=5*e;
   }
   bool black=value<(mode==2?128:threshold);
   if(inverted&&x>=(W-w)/2&&x<(W-w)/2+w&&y>=(H-h)/2&&y<(H-h)/2+h)black=!black;
   if(black){left=Math.Min(x,left);right=Math.Max(x+1,right);top=Math.Min(y,top);bottom=Math.Max(y+1,bottom);}
   map.SetPixel(x,y,black?Color.Black:Color.White);
  }
  ink=right>left?Rectangle.FromLTRB(left,top,right,bottom):Rectangle.Empty;
  return map;
 }
 static Bitmap LoadImage(string file){
  using(var im=Image.FromFile(file)){
   if(Array.IndexOf(im.PropertyIdList,274)>=0){
    int o=im.GetPropertyItem(274).Value[0];
    int[] r={0,0,4,2,6,5,1,7,3}; if(o<9)im.RotateFlip((RotateFlipType)r[o]);}
   return new Bitmap(im);
  }
 }
 static bool SolidSilhouette(Bitmap img){
  if(img.GetPixel(0,0).A>=10||img.GetPixel(img.Width-1,img.Height-1).A>=10)return false;
  // Solid turns all opaque pixels black, including lettering inside a logo.
  for(int y=0;y<img.Height;y+=Math.Max(1,img.Height/150))
   for(int x=0;x<img.Width;x+=Math.Max(1,img.Width/150)){
    Color c=img.GetPixel(x,y);
    if(c.A>=128&&c.R>220&&c.G>220&&c.B>220)return false;
   }
  return true;
 }

 static readonly Color navy=Color.FromArgb(20,36,58),blue=Color.FromArgb(16,99,207),muted=Color.FromArgb(78,96,119),pale=Color.FromArgb(234,240,248);
 Panel canvas,settings,actions;
 NumericUpDown count=new NumericUpDown();
 int style;
 Button[] styles=new Button[3];
 void Style(int i){
  style=i;
  for(int j=0;j<3;j++){styles[j].BackColor=i==j?blue:pale;styles[j].ForeColor=i==j?Color.White:navy;styles[j].FlatAppearance.MouseOverBackColor=i==j?blue:Color.LightSteelBlue;}
  RefreshImage();
 }
 TrackBar size=new TrackBar();
 Label fileName;
 NumericUpDown toneInput,sizeInput;
 Button test;
 volatile bool stopping;
 bool loading;
 static Font Face(float pt,bool bold){return new Font(bold?"Segoe UI Semibold":"Segoe UI",pt);}
 static T Put<T>(Control parent,T c,int x,int y,int w,int h) where T:Control{
  parent.Controls.Add(c);c.SetBounds(x,y,w,h);return c;
 }
 static Label Txt(Control p,string t,int x,int y,int w,int h,float pt,Color color,bool bold=false){
  return Put(p,new Label{Text=t,Font=Face(pt,bold),ForeColor=color,TextAlign=ContentAlignment.MiddleLeft,AutoEllipsis=true,UseMnemonic=false},x,y,w,h);
 }
 static Button Btn(Control p,string t,int x,int y,int w,int h,EventHandler click,bool primary=false){
  var b=Put(p,new Button{Text=t,FlatStyle=FlatStyle.Flat,BackColor=primary?blue:pale,ForeColor=primary?Color.White:navy,Font=Face(primary?12:10,true),Cursor=Cursors.Hand},x,y,w,h);
  b.FlatAppearance.BorderSize=0;b.FlatAppearance.MouseOverBackColor=primary?Color.FromArgb(9,78,170):Color.FromArgb(211,226,246);b.Click+=click;return b;
 }
 void DrawPreview(object sender,PaintEventArgs e){
  Graphics g=e.Graphics;
  for(int i=12;i<canvas.Width;i+=16)for(int j=12;j<canvas.Height;j+=16)g.FillRectangle(Brushes.LightSteelBlue,i,j,1,1);
  Rectangle rect=StickerBox();int rw=rect.Width,rh=rect.Height;
  using(var shadow=new SolidBrush(Color.FromArgb(26,20,48,79)))g.FillRectangle(shadow,rect.X+4,rect.Y+5,rw,rh);
  g.FillRectangle(Brushes.White,rect);g.DrawRectangle(Pens.LightSteelBlue,rect.X-1,rect.Y-1,rw+1,rh+1);
  if(label!=null){g.InterpolationMode=InterpolationMode.NearestNeighbor;g.PixelOffsetMode=PixelOffsetMode.Half;g.DrawImage(label,rect,0,0,W,H,GraphicsUnit.Pixel);Guides(g,rect);}
  else{
   using(var head=Face(15,true))TextRenderer.DrawText(g,"Drop an image here",head,new Rectangle(26,110,480,44),navy,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter);
   TextRenderer.DrawText(g,"Click to browse or paste with Ctrl+V",Font,new Rectangle(26,157,480,32),muted,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter);
  }
 }
 void Status(string text,bool failed=false){info.ForeColor=failed?Color.Firebrick:navy;info.Text=text;}
 void RefreshImage(){
  if(toneInput.Value!=tone.Value)toneInput.Value=tone.Value;
  if(sizeInput.Value!=size.Value)sizeInput.Value=size.Value;
  if(loading||source==null)return;
  if(centered!=null)centered.Dispose();
  centered=Fit(source,style,tone.Value,size.Value);
  if(label==null||label.Width!=W||label.Height!=H){
   if(label!=null)label.Dispose();label=new Bitmap(W,H);
  }
  Place(moveX+Active.x,moveY+Active.y,true);Record();
  Status("");print.Enabled=true;
 }
 void SetImage(Bitmap im,string title){
  moveX=moveY=0;turns=0;inverted=false;last=null;if(source!=null)source.Dispose();source=im;loading=true;
  fileName.Text=title;Style(SolidSilhouette(im)?1:0);size.Value=100;tone.Value=155;count.Value=1;
  loading=false;rotate.Enabled=true;RefreshImage();ResetHistory();
 }
 void Choose(string path){
  if(busy)return;
  try{SetImage(LoadImage(path),Path.GetFileName(path));}
  catch(Exception){Status("Could not open image. Choose a PNG, JPEG, BMP, GIF or TIFF.",true);}
 }
 void Browse(object sender,EventArgs e){
  if(busy)return;
  using(var dlg=new OpenFileDialog{Filter="Images|*.png;*.jpg;*.jpeg;*.bmp;*.gif;*.tif;*.tiff"})if(dlg.ShowDialog()==DialogResult.OK)Choose(dlg.FileName);
 }
 void Paste(object sender,EventArgs e){
  if(busy)return;
  try{if(Clipboard.ContainsFileDropList()){Choose(Clipboard.GetFileDropList()[0]);return;}
   using(var im=Clipboard.GetImage()){if(im==null){Status("Copy an image first.",true);return;}SetImage(new Bitmap(im),"Clipboard image");}}
  catch(Exception){Status("Clipboard unavailable. Try again.",true);}
 }
 async void StartJob(bool check,bool remaining=false){
  if(busy){stopping=true;print.Enabled=false;print.Text="Stopping…";return;}
  if(!check&&label==null)return;
  int n=(int)count.Value;
  if(!Device.Configured){Setup();return;}
  int rest=0;bool printed=false;
  if(!check&&!remaining&&n>1){
   var choice=ChoosePrint("Print "+n+" stickers","Print one sticker first to check it?\nYou can then print the remaining "+(n-1)+".","Print one first","Print all "+n,true);
   if(choice==DialogResult.Cancel)return;
   if(choice==DialogResult.Yes){rest=n-1;n=1;}
  }
  wifi.Enabled=usb.Enabled=bluetooth.Enabled=address.Enabled=false;
  busy=true;stopping=false;gear.Enabled=actions.Enabled=settings.Enabled=test.Enabled=canvas.Enabled=false;
  print.Enabled=!check;print.Text=check?"Checking…":"Stop batch";Light("Checking…",muted);Status("Checking the printer…");
  try{
   string job=check?null:Zpl(label);
   if((connection==wifi)){
    string cached=address.Text.Trim();
    if(check||cached.Length==0||!LocalAddress(cached))address.Text=await Task.Run(()=>Discover(cached));
   }
   string host=(connection==wifi)?address.Text.Trim():(connection==usb)?UsbHost:null;
   var result=await Task.Run(()=>Run(job,n,()=>stopping,done=>BeginInvoke(new Action(()=>{Light("Connected",Color.SeaGreen);Status("Printing… "+done+" of "+n+" complete");})),host));
   Success();Status(check?"":result);SaveConnection();printed=result.StartsWith("Printed ");
  }catch(Exception ex){Failure(ex,check);}
  finally{wifi.Enabled=usb.Enabled=bluetooth.Enabled=true;address.Enabled=(connection==wifi);busy=false;gear.Enabled=actions.Enabled=settings.Enabled=test.Enabled=canvas.Enabled=true;print.Enabled=label!=null;print.Text="Print";if(!check)count.Value=1;}
  if(printed&&rest>0&&ChoosePrint("Check first sticker","Does the sticker look right?\nCheck the size and position.","Print remaining "+rest,"Stop here",false)==DialogResult.Yes){
   count.Value=rest;StartJob(false,true);
  }
 }
 void Slider(TrackBar t,int min,int max,int start,int top){
  t.AutoSize=false;t.Minimum=min;t.Maximum=max;t.Value=start;t.TickStyle=TickStyle.None;t.BackColor=Color.White;Put(edits,t,15,top,262,31);t.ValueChanged+=delegate{RefreshImage();};
 }
 NumericUpDown SliderInput(TrackBar slider,string title,int min,int max,int initial,int top){
  var input=Number(edits,196,top,72,min,max,initial);
  input.DecimalPlaces=0;input.Increment=1;input.TextAlign=HorizontalAlignment.Right;input.AccessibleName=title;
  input.ValueChanged+=delegate{if(!loading)slider.Value=(int)input.Value;};
  return input;
 }
 public Sticker(string file){
  LoadRolls();Icon=System.Drawing.Icon.ExtractAssociatedIcon(Application.ExecutablePath);Text="Zebra Label Print   |   ZQ610 Plus";Font=Face(10,false);AutoScaleMode=AutoScaleMode.None;ClientSize=new Size(912,566);
  StartPosition=FormStartPosition.CenterScreen;FormBorderStyle=FormBorderStyle.FixedSingle;MaximizeBox=false;BackColor=Color.FromArgb(241,245,250);ForeColor=navy;
  var header=Put(this,new Panel{BackColor=navy},0,0,912,68);
  header.Paint+=delegate(object sender,PaintEventArgs e){e.Graphics.DrawIcon(Icon,new Rectangle(20,14,40,40));};
  Txt(header,"Zebra Label Print",70,9,212,50,15,Color.White,true);
  Color slate=Color.FromArgb(40,59,83);
  var modes=Put(header,new Panel{BackColor=slate},287,12,338,44);
  usb.Text="USB";bluetooth.Text="Bluetooth";wifi.Text="Wi-Fi";
  Put(modes,usb,3,3,96,38);Put(modes,bluetooth,100,3,137,38);Put(modes,wifi,238,3,97,38);
  checkPrinter=()=>StartJob(true);
  searchWifi=Detect;
  foreach(var mode in new[]{usb,bluetooth,wifi}){
   mode.TextAlign=ContentAlignment.MiddleCenter;
   mode.Cursor=Cursors.Hand;mode.FlatStyle=FlatStyle.Flat;mode.FlatAppearance.BorderSize=0;
   mode.BackColor=slate;mode.ForeColor=Color.White;mode.Font=Face(10,true);
   mode.Click+=async delegate{
    if(busy)return;
    SelectConnection(mode);
    if(mode==wifi)await searchWifi();
    else checkPrinter();
   };
  }
  tips.SetToolTip(usb,"Check the Zebra connected by USB");
  tips.SetToolTip(bluetooth,"Check the paired Zebra over Bluetooth");
  tips.SetToolTip(wifi,"Click to find your Zebra on Wi-Fi");
  test=Btn(header,"Check printer",682,15,151,38,delegate{checkPrinter();});
  indicator=Txt(header,"",656,15,26,38,14,muted,true);indicator.TextAlign=ContentAlignment.MiddleCenter;
  tips.SetToolTip(test,"Check the selected connection and roll without printing");
  gear=Btn(header,"⚙",849,15,43,38,delegate{Tools();});
  gear.Font=new Font("Segoe UI Symbol",17);gear.AccessibleName="Settings";tips.SetToolTip(gear,"Printer settings and tools");
  foreach(var action in new[]{test,gear}){
   action.BackColor=slate;action.ForeColor=Color.White;action.FlatAppearance.MouseOverBackColor=blue;
  }
  SelectConnection(wifi);
  try{if(File.Exists(config)){var lines=File.ReadAllLines(config);if(lines.Length==2){address.Text=lines[1];if(lines[0]=="wifi")SelectConnection(wifi);else if(lines[0]=="usb")SelectConnection(usb);else SelectConnection(bluetooth);}}}catch(IOException){}catch(UnauthorizedAccessException){}
  ConnectionChanged();
  var left=Put(this,new Panel{BackColor=Color.White},20,86,568,424);
  fileName=Txt(left,"Sticker preview",18,4,295,45,11,navy,true);
  dimension=Txt(left,Active.Describe(),315,6,234,42,10,muted);dimension.TextAlign=ContentAlignment.MiddleRight;
  canvas=Put(left,new PreviewPanel{BackColor=pale,Cursor=Cursors.Hand},18,52,532,318);canvas.Paint+=DrawPreview;EnableMovement();
  actions=Put(left,new Panel(),18,378,532,40);
  open=Btn(actions,"Open image",0,0,96,36,Browse);
  Btn(actions,"Paste",102,0,60,36,Paste);
  saveLabel=Btn(actions,"Save label",168,0,90,36,delegate{SaveLabelDialog();});
  tips.SetToolTip(saveLabel,"Name this label and save it on this PC (Ctrl+S)");
  rotate=Btn(actions,"Rotate 90°",374,0,88,36,delegate{turns=(turns+1)%4;source.RotateFlip(RotateFlipType.Rotate90FlipNone);RefreshImage();});rotate.Enabled=false;
  tips.SetToolTip(Btn(actions,"Saved labels",264,0,96,36,delegate{LibraryDialog();}),"Find and reopen a saved label");
  Btn(actions,"Export",468,0,64,36,delegate{if(label==null){Status("Choose an image first.");return;}using(var dlg=new SaveFileDialog{Filter="PNG image|*.png",FileName="Sticker.png"})if(dlg.ShowDialog()==DialogResult.OK)try{label.Save(dlg.FileName,System.Drawing.Imaging.ImageFormat.Png);Status("Preview saved.");}catch(Exception ex){Status(ex.Message,true);}});
  var right=Put(this,new Panel{BackColor=Color.White},604,86,288,424);
  settings=Put(right,new Panel(),0,0,288,344);
  choices=Put(settings,new Panel(),0,0,288,242);DrawRolls();
  edits=Put(settings,new Panel{Visible=false},0,0,288,242);
  checkBarcode=Btn(left,"Check barcode",320,9,124,34,delegate{if(!busy)Barcode();});
  tips.SetToolTip(checkBarcode,"Check whether the barcode in the preview can be read");
  var adjust=Btn(left,"Adjust",452,9,98,34,null);
  tips.SetToolTip(adjust,"Change style, darkness and size, or undo changes");
  adjust.Click+=delegate{
   if(busy)return;
   bool editing=!edits.Visible;
   edits.Visible=editing;choices.Visible=!editing;
   adjust.Text=editing?"Done":"Adjust";
   Highlight(adjust,editing);
  };
  dimension.SetBounds(204,6,108,42);fileName.Width=182;
  fileName.TextChanged+=delegate{tips.SetToolTip(fileName,fileName.Text);};
  Txt(edits,"Adjust image",18,4,120,36,13,navy,true);
  undo=Btn(edits,"Undo",142,6,60,33,delegate{Travel(false);});
  redo=Btn(edits,"Redo",208,6,60,33,delegate{Travel(true);});

  styles[0]=Btn(edits,"B && W",20,47,56,61,delegate{Style(0);});
  styles[1]=Btn(edits,"Solid",80,47,56,61,delegate{Style(1);});
  styles[2]=Btn(edits,"Photo",140,47,56,61,delegate{Style(2);});
  invert=Btn(edits,"Invert",204,47,64,61,delegate{inverted=!inverted;RefreshImage();});
  for(int i=0;i<4;i++){
   int kind=i;Button choice=i==3?invert:styles[i];
   choice.TextAlign=ContentAlignment.BottomCenter;choice.Padding=new Padding(0,0,0,4);
   choice.Paint+=delegate(object sender,PaintEventArgs e){
    var g=e.Graphics;int x=choice.Width/2-14;
    using(var brush=new SolidBrush(choice.ForeColor)){
     if(kind==0||kind==1){
      g.FillEllipse(brush,x+2,8,24,24);
      if(kind==0)using(var cut=new SolidBrush(choice.BackColor))g.FillEllipse(cut,x+8,14,12,12);
     }else if(kind==2){
      for(int col=0;col<6;col++)for(int row=0;row<5;row++){
       int side=1+(col+1)/2;g.FillRectangle(brush,x+col*5,9+row*5,side,side);
      }
     }else{
      using(var pen=new Pen(choice.ForeColor,2))g.DrawEllipse(pen,x+3,9,22,22);
      g.FillPie(brush,x+3,9,22,22,inverted?90:-90,180);
     }
    }
   };
  }
  tips.SetToolTip(invert,"Swap black and white");HistoryButtons();

  tips.SetToolTip(Txt(edits,"Darkness",20,113,170,24,10,navy,true),"Drag the slider or type 20 to 245. Higher is darker.");
  tips.SetToolTip(Txt(edits,"Image size (%)",20,178,170,24,10,navy,true),"Drag the slider or type 25 to 100");
  toneInput=SliderInput(tone,"Darkness",20,245,155,112);
  sizeInput=SliderInput(size,"Image size percent",25,100,100,177);
  Slider(tone,20,245,155,140);Slider(size,25,100,100,205);Style(0);
  Txt(settings,"Copies",20,244,100,26,11,navy,true);Txt(settings,"1 – 99",184,244,84,26,9,muted).TextAlign=ContentAlignment.MiddleRight;
  count.Minimum=1;count.Maximum=99;count.Font=Face(15,true);count.TextAlign=HorizontalAlignment.Center;
  Btn(settings,"−",20,278,48,38,delegate{if(count.Value>1)count.Value--;});Put(settings,count,78,280,131,36);
  Btn(settings,"+",220,278,48,38,delegate{if(count.Value<99)count.Value++;});
  print=Btn(right,"Print",20,350,248,52,delegate{StartJob(false);},true);
  print.Enabled=false;
  // WinForms otherwise substitutes gray text on disabled buttons.
  print.Paint+=delegate(object sender,PaintEventArgs e){
   if(print.Enabled)return;
   e.Graphics.Clear(Color.FromArgb(84,108,138));
   TextRenderer.DrawText(e.Graphics,print.Text,print.Font,print.ClientRectangle,Color.White,
    TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.SingleLine);
  };
  info=Txt(this,"",24,513,866,46,10,navy);
  Light("Not checked",muted);
  KeyPreview=true;KeyDown+=delegate(object s,KeyEventArgs e){if(e.Control&&(e.KeyCode==Keys.V||e.KeyCode==Keys.O)){e.SuppressKeyPress=true;if(e.KeyCode==Keys.V)Paste(s,e);else Browse(s,e);}
   else if(e.KeyData==(Keys.Control|Keys.S)){e.SuppressKeyPress=true;SaveLabelDialog();}};
  AllowDrop=true;DragEnter+=delegate(object s,DragEventArgs e){if(!busy&&e.Data.GetDataPresent(DataFormats.FileDrop))e.Effect=DragDropEffects.Copy;};
  DragDrop+=delegate(object s,DragEventArgs e){Choose(((string[])e.Data.GetData(DataFormats.FileDrop))[0]);};
  FormClosing+=delegate(object s,FormClosingEventArgs e){if(busy){stopping=true;e.Cancel=true;}};
  if(file!=null)Choose(file);
 }

 [STAThread]static void Main(string[] args){
  AppDomain.CurrentDomain.AssemblyResolve+=delegate(object sender,ResolveEventArgs e){
   if(new System.Reflection.AssemblyName(e.Name).Name!="zxing")return null;
   using(var stream=typeof(Sticker).Assembly.GetManifestResourceStream("zxing.dll"))
   using(var bytes=new MemoryStream()){stream.CopyTo(bytes);return System.Reflection.Assembly.Load(bytes.ToArray());}
  };
  Application.EnableVisualStyles();
  if(args.Length==2&&args[0]=="--usb-check"){try{using(var link=OpenUsb())File.WriteAllText(args[1],Get(link,"device.product_name"));}catch(Exception ex){File.WriteAllText(args[1],ex.Message);}return;}
  if(args.Length==3&&(args[0]=="--check"||args[0]=="--layout")){
   try{using(var ui=new Sticker(args[1])){
    int searches=0;
    var checks=new System.Collections.Generic.List<string>();
    if(args[0]=="--layout"){
     ui.searchWifi=delegate{searches++;return Task.FromResult(0);};
     ui.checkPrinter=delegate{checks.Add(ui.LinkName());};
    }
    ui.Show();if(searches!=0)throw new Exception("Search on startup");ui.SelectConnection(ui.wifi);ui.address.Text=args[0]=="--layout"?"":Discover(null);ui.Refresh();
    foreach(int copies in new[]{1,12,99}){
     ui.count.Value=copies;
     if(ui.print.Text!="Print"||ui.print.ForeColor!=Color.White||ui.count.Value!=copies)throw new Exception("Print button");
    }
    for(int i=0;i<3;i++){ui.Style(i);Zpl(ui.label);}
    using(var logo=new Bitmap(8,8)){logo.SetPixel(3,3,Color.White);if(SolidSilhouette(logo))throw new Exception("White detail lost");}
    Decode(ui.label);
    string initial=Zpl(ui.label);ui.Place(6,5);ui.Record();
    if(initial==Zpl(ui.label)||ui.moveX!=6||ui.moveY!=5)throw new Exception("Position");
    ui.Travel(false);if(Zpl(ui.label)!=initial)throw new Exception("Undo move");
    ui.Travel(true);if(ui.moveX!=6)throw new Exception("Redo move");
    ui.Place(999,-999);
    if(ui.ink.Right+ui.moveX!=ui.W-6||ui.ink.Top+ui.moveY!=6)throw new Exception("Limit");
    ui.Place(0,0);ui.ResetHistory();
    int before=ui.label.GetPixel(192,101).R;ui.inverted=true;ui.RefreshImage();
    if(ui.label.GetPixel(192,101).R==before||ui.label.GetPixel(0,0).R!=255)throw new Exception("Invert");
    ui.Travel(false);if(ui.inverted)throw new Exception("Undo");
    ui.Travel(true);if(!ui.inverted)throw new Exception("Redo");ui.Travel(false);
    ui.rotate.PerformClick();ui.size.Value=65;ui.Choose(args[1]);ui.count.Value=3;
    string result="Layout passed";
    if(args[0]=="--layout"){
     if(SearchInches(ui.rolls[1])!=2||SearchInches(ui.rolls[0])!=3||MatchesRoll(ui.rolls[0],199)||!MatchesRoll(ui.rolls[1],198))throw new Exception("Roll limits");

     ui.sizeInput.Value=73;ui.toneInput.Value=125;
     if(ui.size.Value!=73||ui.tone.Value!=125)throw new Exception("Edit inputs");
     ui.ApplyRoll(0,new Roll("Aligned","bar",384,203,226){x=4,y=-2});
     if(ui.size.Value!=73||ui.placed.X!=4||ui.placed.Y!=-2)throw new Exception("Alignment reset edits");
     ui.ApplyRoll(0,new Roll("Roll 1 – Wide Black Stripe","bar",384,203,226));
     ui.size.Value=100;ui.tone.Value=155;
     ui.checkUpdates=()=>Task.FromResult("Update test");
     ui.Tools(args[2]);if(searches!=1)throw new Exception("Settings search");ui.ApplyRoll(1,ui.rolls[1]);if(!Zpl(ui.label).Contains("^FO72,0^GFA,5400,5400,30,"))throw new Exception("Small size");
     ui.ApplyRoll(0,ui.rolls[0]);if(!Zpl(ui.label).Contains("^FO0,0^GFA,9744,9744,48,"))throw new Exception("Large size");
     ui.ApplyRoll(1,ui.rolls[1]);ui.SelectConnection(ui.usb);if(ui.LinkName()!="USB")throw new Exception("USB mode");
     ui.SelectConnection(ui.bluetooth);ui.SelectConnection(ui.wifi);
     if(searches!=1||checks.Count!=0||ui.count.Value!=3)throw new Exception("Unexpected automatic search");
     ui.usb.PerformClick();ui.usb.PerformClick();
     ui.bluetooth.PerformClick();ui.bluetooth.PerformClick();
     ui.busy=true;ui.usb.PerformClick();ui.busy=false;
     if(ui.connection!=ui.bluetooth||String.Join(",",checks)!="USB,USB,Bluetooth,Bluetooth"||searches!=1)throw new Exception("USB or Bluetooth selection");
     ui.wifi.PerformClick();ui.wifi.PerformClick();
     if(searches!=3||checks.Count!=4||ui.connection!=ui.wifi)throw new Exception("Wi-Fi click and retry");
     ui.edits.Visible=true;ui.choices.Visible=false;ui.Refresh();
     using(var proof=new Bitmap(ui.Width,ui.Height)){ui.DrawToBitmap(proof,ui.BoundsForTest());proof.Save(args[2]+"-edit.png",System.Drawing.Imaging.ImageFormat.Png);}
     ui.edits.Visible=false;ui.choices.Visible=true;
     result+=" | USB, Bluetooth, Wi-Fi clicks, retries, busy guard and settings passed";ui.Refresh();
    }else{result=ui.Run(null,0,null,null,ui.address.Text);ui.Status(result);ui.Success();}
    using(var pic=new Bitmap(ui.Width,ui.Height)){ui.DrawToBitmap(pic,ui.BoundsForTest());pic.Save(args[2]+".png",System.Drawing.Imaging.ImageFormat.Png);}
    File.WriteAllText(args[2]+".txt",result+" "+ui.indicator.Text);}}
   catch(Exception ex){File.WriteAllText(args[2]+".txt",ex.ToString());}return;
  }
  using(var ui=new Sticker(args.Length==0?null:args[0])){
   ui.Shown+=delegate{Updates.Start();if(!Device.Configured)ui.Setup();};
   Application.Run(ui);
   Updates.InstallOnExit();
  }
 }
 Rectangle BoundsForTest(){return new Rectangle(0,0,Width,Height);}
}
