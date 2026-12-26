using System;
using System.IO;
using System.Drawing;
using System.Linq;
using System.Windows.Forms;
using System.Reflection;
using System.Collections.Generic;

class SavedLabelsTest {
 static IEnumerable<Control> All(Control root){
  foreach(Control view in root.Controls){
   yield return view;
   foreach(Control child in All(view))yield return child;
  }
 }
 static void Verify(bool ok){if(!ok)throw new Exception("Unexpected save, reopen or search result");}
 static void ClickDialog(Form ui,Button button,Action<Form> act){
  bool seen=false;
  ui.BeginInvoke(new Action(delegate{
   var dialog=Application.OpenForms.Cast<Form>().Single(f=>f!=ui);
   seen=true;
   try{act(dialog);}finally{if(dialog.Visible)dialog.Close();}
  }));
  button.PerformClick();
  Verify(seen);
 }
 static void SaveAndOpen(Form ui,Type type,string labels){
  const BindingFlags flags=BindingFlags.Instance|BindingFlags.NonPublic;
  ui.Show();ui.Refresh();
  var save=All(ui).OfType<Button>().Single(c=>c.Text=="Save label");
  Verify(!save.Enabled);
  type.GetMethod("Choose",flags).Invoke(ui,new object[]{"../android/res/drawable-nodpi/printer.png"});
  Verify(save.Enabled);
  Directory.Delete(labels);
  File.WriteAllText(labels,"blocked");
  ClickDialog(ui,save,delegate(Form f){
   f.AcceptButton.PerformClick();
   Verify(f.Visible&&All(f).Any(c=>c.Text.StartsWith("Not saved.")));
  });
  File.Delete(labels);
  Directory.CreateDirectory(labels);
  int[] state={0,72,130,0,1,2,3};
  type.GetMethod("Restore",flags).Invoke(ui,new object[]{state});
  ClickDialog(ui,save,delegate(Form f){
   All(f).OfType<Button>().Single(c=>c.Text=="Cancel").PerformClick();
  });
  Verify(Directory.GetFiles(labels).Length==0);
  ClickDialog(ui,save,delegate(Form f){
   var name=All(f).OfType<TextBox>().Single();
   Verify(name.Text.Length>0);
   name.Text="   ";f.AcceptButton.PerformClick();Verify(f.Visible);
   name.Text="Crown test";
   Verify(!All(f).Any(c=>c.Text=="Enter a name for this label."));
   f.Refresh();
   using(var pic=new Bitmap(f.Width,f.Height)){
    f.DrawToBitmap(pic,new Rectangle(0,0,f.Width,f.Height));
    pic.Save("preview-save.png",System.Drawing.Imaging.ImageFormat.Png);
   }
   All(f).OfType<Button>().Single(c=>c.Text=="Save label").PerformClick();
  });
  Verify(File.ReadAllLines(Directory.GetFiles(labels,"*.txt").Single())[0]=="Crown test");
  type.GetMethod("Choose",flags).Invoke(ui,new object[]{"../android/res/drawable-nodpi/printer.png"});
  File.WriteAllText(Path.Combine(labels,"duplicate.txt"),"CROWN TEST");
  ClickDialog(ui,save,delegate(Form f){
   All(f).OfType<TextBox>().Single().Text="crown test";
   f.AcceptButton.PerformClick();
   Verify(f.Visible&&All(f).Any(c=>c.Text.StartsWith("Several saved")));
  });
  File.Delete(Path.Combine(labels,"duplicate.txt"));
  var library=All(ui).OfType<Button>().Single(c=>c.Text=="Saved labels");
  ClickDialog(ui,library,delegate(Form f){
   All(f).OfType<Button>().Single(c=>c.Text.StartsWith("Crown test")).PerformClick();
  });
  Verify(state.SequenceEqual((int[])type.GetMethod("Snapshot",flags).Invoke(ui,null)));
  foreach(string file in Directory.GetFiles(labels))File.Delete(file);
 }
 // Every built-in label must reach the printer dot for dot, readable, and only on the roll it was drawn for.
 static void BuiltIn(Form ui,Type type,BindingFlags flags){
  var rolls=(Array)type.GetField("rolls",flags).GetValue(ui);
  var height=rolls.GetValue(1).GetType().GetField("h");
  var open=type.GetMethod("OpenBuiltIn",flags);
  var decode=type.GetMethod("Decode",BindingFlags.Static|BindingFlags.NonPublic);
  string[] files=Directory.GetFiles("../labels/premio","*.png");
  Verify(files.Length==9);
  foreach(string path in files){
   string name=Path.GetFileName(path);
   Verify((bool)open.Invoke(ui,new object[]{name}));
   var label=(Bitmap)type.GetField("label",flags).GetValue(ui);
   Verify(label.Width==240&&label.Height==180);
   using(var art=new Bitmap(path))
    for(int y=0;y<180;y++)for(int x=0;x<240;x++){
     bool inside=x>=16&&x<224&&y>=12&&y<168;
     Verify((label.GetPixel(x,y).R==0)==(inside&&art.GetPixel(x-16,y-12).R==0));
    }
   Verify((string)decode.Invoke(null,new object[]{label})=="CODE_128 "+name.Split('-')[0]);
  }
  height.SetValue(rolls.GetValue(1),200);
  Verify(!(bool)open.Invoke(ui,new object[]{Path.GetFileName(files[0])}));
  height.SetValue(rolls.GetValue(1),180);
 }
 [STAThread] static void Main(){
  Application.EnableVisualStyles();
  const BindingFlags flags=BindingFlags.Instance|BindingFlags.NonPublic;
  var app=Assembly.LoadFrom("ZebraLabelPrint.exe");
  // The app's Main normally loads the packaged barcode reader, but this test skips Main.
  AppDomain.CurrentDomain.AssemblyResolve+=delegate(object sender,ResolveEventArgs e){
   if(new AssemblyName(e.Name).Name!="zxing")return null;
   using(var stream=app.GetManifestResourceStream("zxing.dll"))
   using(var bytes=new MemoryStream()){stream.CopyTo(bytes);return Assembly.Load(bytes.ToArray());}
  };
  var type=app.GetType("Sticker",true);
  string dir=Path.Combine(Path.GetTempPath(),Guid.NewGuid().ToString("N"));
  string labels=Path.Combine(dir,"Labels");
  Directory.CreateDirectory(labels);
  try{
   using(var editor=(Form)Activator.CreateInstance(type,new object[]{null})){
    type.GetField("config",flags).SetValue(editor,Path.Combine(dir,"connection.txt"));
    SaveAndOpen(editor,type,labels);
   }
   for(int i=0;i<9;i++){
    string path=Path.Combine(labels,i.ToString());
    File.WriteAllLines(path+".txt",new[]{i==0?"Premio Crown":i==8?"Twin Cup":"Sticker "+i,"0","384","203","bar","0","100","155","False"});
    File.Copy("../android/res/drawable-nodpi/printer.png",path+".thumb");
   }
   using(var ui=(Form)Activator.CreateInstance(type,new object[]{null})){
    type.GetField("config",flags).SetValue(ui,Path.Combine(dir,"connection.txt"));
    using(var f=(Form)type.GetMethod("CreateLibraryDialog",flags).Invoke(ui,null)){
     f.Show();f.Refresh();
     var views=All(f).ToList();
     var input=(TextBox)views.Single(c=>c.AccessibleName=="Search labels");
     var clear=(Button)views.Single(c=>c.AccessibleName=="Clear search");
     var rows=views.OfType<Panel>().Where(c=>c.Tag is string).ToArray();
     Verify(rows.Length==18);
     ((Panel)rows[0].Parent).AutoScrollPosition=new Point(0,200);
     input.Text=" rOwN ";f.Refresh();
     // "Premio Crown" plus the built-in Alpha Brown and Crown Baby hangers.
     Verify(rows.Count(c=>c.Visible)==3&&rows.First(c=>c.Visible).Top==0&&clear.Visible);
     using(var pic=new Bitmap(f.Width,f.Height)){
      f.DrawToBitmap(pic,new Rectangle(0,0,f.Width,f.Height));
      pic.Save("preview-search.png",System.Drawing.Imaging.ImageFormat.Png);
     }
     input.Text="no-such-label";
     Verify(!rows.Any(c=>c.Visible));
     clear.PerformClick();
     Verify(rows.All(c=>c.Visible)&&input.Text==""&&!clear.Visible);
    }
    BuiltIn(ui,type,flags);
   }
  }finally{Directory.Delete(dir,true);}
 }
}
