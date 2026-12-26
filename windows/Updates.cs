using System;
using System.IO;
using System.Net;
using System.Reflection;
using System.Security.Cryptography;
using System.Windows.Forms;
using System.Threading.Tasks;

[assembly: AssemblyVersion("1.2.0.0")]
[assembly: AssemblyTitle("Zebra Label Print")]
[assembly: AssemblyProduct("Zebra Label Print")]

internal static class Updates {
 const string Source="https://github.com/hassannawaz1210/zebra-label-print/releases/latest/download/ZebraLabelPrint.update";
 const int SignatureLength=384, MaxSize=8388608;
 static readonly Version Current=Assembly.GetExecutingAssembly().GetName().Version;
 public static string VersionText {get{return Current.ToString(3);}}
 static readonly string Folder=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"PrintSticker");
 static readonly string Pending=Path.Combine(Folder,"next.update");
 static System.Threading.Timer timer;

 internal static byte[] Verify(byte[] data){
  if(data.Length<=SignatureLength||data.Length>MaxSize)throw new InvalidDataException();
  var exe=new byte[data.Length-SignatureLength];var sig=new byte[SignatureLength];
  Buffer.BlockCopy(data,0,sig,0,sig.Length);
  Buffer.BlockCopy(data,sig.Length,exe,0,exe.Length);
  using(var reader=new StreamReader(typeof(Updates).Assembly.GetManifestResourceStream("modulus.txt")))
  using(var rsa=new RSACryptoServiceProvider(new CspParameters(24))){
   rsa.PersistKeyInCsp=false;
   rsa.ImportParameters(new RSAParameters{Modulus=Convert.FromBase64String(reader.ReadToEnd()),Exponent=new byte[]{1,0,1}});
   if(!rsa.VerifyData(exe,CryptoConfig.MapNameToOID("SHA256"),sig))throw new InvalidDataException("Untrusted update");
  }
  return exe;
 }
 internal static byte[] Download(){
  ServicePointManager.SecurityProtocol|=SecurityProtocolType.Tls12;
  var req=(HttpWebRequest)WebRequest.Create(Source);
  req.Timeout=req.ReadWriteTimeout=15000;req.UserAgent="ZebraLabelPrint/"+VersionText;
  using(var response=req.GetResponse())
  using(var input=response.GetResponseStream())
  using(var output=new MemoryStream()){
   byte[] buf=new byte[16384];int n;
   while((n=input.Read(buf,0,buf.Length))>0){
    if(output.Length+n>MaxSize)throw new InvalidDataException();
    output.Write(buf,0,n);
   }
   return output.ToArray();
  }
 }
 static Version WriteCandidate(byte[] package,string path){
  var bytes=Verify(package);
  using(var file=new FileStream(path,FileMode.CreateNew,FileAccess.Write,FileShare.None))file.Write(bytes,0,bytes.Length);
  var id=AssemblyName.GetAssemblyName(path);
  if(id.Name!="ZebraLabelPrint")throw new InvalidDataException();
  return id.Version;
 }
 static readonly object Sync=new object();
 static Task<string> checking;
 public static Task<string> CheckAsync(){
  lock(Sync){
   if(checking==null||checking.IsCompleted)checking=Task.Run<string>(()=>Check());
   return checking;
  }
 }
 static string Check(){
  string temp=Path.Combine(Folder,Guid.NewGuid()+".tmp");
  try{
   Directory.CreateDirectory(Folder);
   byte[] package=Download();
   var candidate=WriteCandidate(package,temp);
   if(candidate<=Current)return "You’re up to date.";
   File.WriteAllBytes(temp,package);
   if(File.Exists(Pending))File.Replace(temp,Pending,null);else File.Move(temp,Pending);
   return "Version "+candidate.ToString(3)+" downloaded. Close and reopen the app to update.";
  }catch(WebException){return "Can’t reach GitHub. Check your internet connection and try again.";}
  catch(InvalidDataException){return "The update could not be verified. Nothing was installed.";}
  catch(Exception ex){System.Diagnostics.Trace.WriteLine(ex.Message);return "Could not prepare the update. Try again later.";}
  finally{try{File.Delete(temp);}catch{}}
 }
 public static void Start(){
  timer=new System.Threading.Timer(delegate{CheckAsync();},null,0,4*60*60*1000);
 }
 internal static bool Install(string package,string target,Version installed){
  if(!File.Exists(package)||new FileInfo(package).Length>MaxSize)return false;
  string temp=target+"."+Guid.NewGuid()+".tmp",old=target+".previous";
  try{
   if(WriteCandidate(File.ReadAllBytes(package),temp)<=installed)return false;
   if(File.Exists(old))File.Delete(old);
   File.Move(target,old);
   try{File.Move(temp,target);}catch{File.Move(old,target);throw;}
   return true;
  }finally{File.Delete(temp);}
 }
 public static void InstallOnExit(){
  if(timer!=null)timer.Dispose();
  try{if(Install(Pending,Application.ExecutablePath,Current))File.Delete(Pending);}
  catch(Exception ex){System.Diagnostics.Trace.WriteLine(ex.Message);}
 }
}
