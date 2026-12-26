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
 static void Verify(bool ok){if(!ok)throw new Exception("Unexpected saved label search result");}
 [STAThread] static void Main(){
  Application.EnableVisualStyles();
  const BindingFlags flags=BindingFlags.Instance|BindingFlags.NonPublic;
  var type=Assembly.LoadFrom("ZebraLabelPrint.exe").GetType("Sticker",true);
  string dir=Path.Combine(Path.GetTempPath(),Guid.NewGuid().ToString("N"));
  string labels=Path.Combine(dir,"Labels");
  Directory.CreateDirectory(labels);
  try{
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
     Verify(rows.Length==9);
     ((Panel)rows[0].Parent).AutoScrollPosition=new Point(0,200);
     input.Text=" rOwN ";f.Refresh();
     Verify(rows.Count(c=>c.Visible)==1&&rows.Single(c=>c.Visible).Top==0&&clear.Visible);
     using(var pic=new Bitmap(f.Width,f.Height)){
      f.DrawToBitmap(pic,new Rectangle(0,0,f.Width,f.Height));
      pic.Save("preview-search.png",System.Drawing.Imaging.ImageFormat.Png);
     }
     input.Text="no-such-label";
     Verify(!rows.Any(c=>c.Visible));
     clear.PerformClick();
     Verify(rows.All(c=>c.Visible)&&input.Text==""&&!clear.Visible);
    }
   }
  }finally{Directory.Delete(dir,true);}
 }
}
