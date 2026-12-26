using System;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Reflection;

// Product labels packaged with the app, named CODE-Product-Name.png.
// They are 208 × 156 dots, which fits Roll 2 at 100% without resampling the bars.
static class BuiltInLabels {
 const string Folder="premio/";
 static readonly Assembly App=typeof(BuiltInLabels).Assembly;
 public static string[] Files(){
  return App.GetManifestResourceNames().Where(n=>n.StartsWith(Folder,StringComparison.Ordinal))
   .Select(n=>n.Substring(Folder.Length)).OrderBy(n=>n,StringComparer.Ordinal).ToArray();
 }
 public static string Title(string file){
  int split=file.IndexOf('-');
  return Path.GetFileNameWithoutExtension(file).Substring(split+1).Replace('-',' ')+" · "+file.Substring(0,split);
 }
 public static Bitmap Image(string file){
  using(var stream=App.GetManifestResourceStream(Folder+file)){
   if(stream==null)throw new IOException("Missing label "+file);
   using(var image=new Bitmap(stream))return new Bitmap(image);
  }
 }
}
