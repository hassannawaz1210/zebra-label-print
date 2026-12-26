using System;
using System.IO;
class TestUpdate {
 static void Main(string[] args){
  if(args.Length==0){string result=Updates.CheckAsync().Result;Console.WriteLine(result);if(result!="You’re up to date.")throw new Exception("Manual check failed");}
  var data=args.Length==0?Updates.Download():File.ReadAllBytes(args[0]);
  string dir=Path.Combine(Path.GetTempPath(),Guid.NewGuid().ToString());
  Directory.CreateDirectory(dir);
  string file=Path.Combine(dir,"test.exe"),pkg=file+".update";
  try{
   File.WriteAllText(file,"old"); File.WriteAllBytes(pkg,data);
   if(!Updates.Install(pkg,file,new Version(0,0)))throw new Exception("Upgrade failed");
   if(File.ReadAllText(file+".previous")!="old")throw new Exception("Backup failed");
   if(Updates.Install(pkg,file,new Version(99,0)))throw new Exception("Downgrade allowed");
   data[data.Length-1]^=1;
   try{Updates.Verify(data);throw new Exception("Tampered data accepted");}catch(InvalidDataException){}
   Console.WriteLine("Update signature, upgrade, backup, downgrade and tamper checks passed");
  }finally{Directory.Delete(dir,true);}
 }
}
