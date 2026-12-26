package app.zebralabelprint.mobile;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

final class Printer implements Closeable {
 final Closeable link;
 final InputStream in;
 final OutputStream out;
 Printer(Closeable c,InputStream i,OutputStream o){link=c;in=i;out=o;}
 public void close() throws IOException{link.close();}
 static void check(boolean ok,String message)throws IOException{if(!ok)throw new IOException(message);}
 static Printer wifi(String ip,Socket socket)throws IOException{
  try{
   check(ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"),"Enter a Wi-Fi address.");

   socket.connect(new InetSocketAddress(ip,9100),3500);socket.setSoTimeout(5000);
   return new Printer(socket,socket.getInputStream(),socket.getOutputStream());
  }catch(IOException e){socket.close();throw e;}
 }
 static int ipv4(InetAddress a){
  return java.nio.ByteBuffer.wrap(a.getAddress()).getInt();
 }
 static boolean isHost(InetAddress self,int prefix,InetAddress other){
  if(!(self instanceof Inet4Address)||!(other instanceof Inet4Address)||prefix<1||prefix>30)return false;
  int mask=-1<<(32-prefix),net=ipv4(self)&mask,v=ipv4(other);
  return (v&mask)==net&&v!=net&&v!=(net|~mask)&&!other.equals(self);
 }
 // Same bounded Zebra-only discovery as the desktop app. Try the saved printer first.
 static List<InetAddress> destinations(InetAddress self,int prefix,String saved)throws IOException{
  Set<InetAddress> targets=new LinkedHashSet<>();
  if(!(self instanceof Inet4Address)||prefix<1||prefix>30||self.isLinkLocalAddress())return new ArrayList<>();
  if(saved.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")){
   try{
    InetAddress prior=InetAddress.getByName(saved);
    if(isHost(self,prefix,prior))targets.add(prior);
   }catch(UnknownHostException ignored){}
  }
  int mask=-1<< (32-Math.max(prefix,24));
  int net=ipv4(self)&mask,last=(net|~mask)-1;
  for(int value=last;value>net;value--){
   InetAddress target=InetAddress.getByAddress(java.nio.ByteBuffer.allocate(4).putInt(value).array());
   if(!target.equals(self))targets.add(target);
  }
  return new ArrayList<>(targets);
 }
 static boolean zebraReply(DatagramPacket p){
  byte[] b=p.getData();int i=p.getOffset();
  return p.getPort()==4201&&p.getLength()>=12&&b[i]==58&&b[i+1]==44&&b[i+2]==46
    &&new String(b,i,p.getLength(),US_ASCII).toUpperCase(Locale.ROOT).contains("ZQ610");
 }
 void send(String text)throws IOException{out.write((text+"\r\n").getBytes(US_ASCII));out.flush();}
 String ask(String text)throws IOException{
  send(text);StringBuilder b=new StringBuilder();int parts=0;
  while(b.length()<4096){
   int c=in.read();if(c<0)break;
   if(c==13||c==10)continue;
   b.append((char)c);
   if(text.equals("~HS")){if(c==3&&++parts==3)return b.toString();}
   else if(c=='"'&&b.length()>1)return b.toString().replace("\"","").trim();
  }
  throw new IOException("Printer did not reply.");
 }
 String get(String k)throws IOException{return ask("! U1 getvar \""+k+"\"");}
 void set(String k,String v)throws IOException{
  send("! U1 setvar \""+k+"\" \""+v+"\"");
  check(v.equals(get(k)),"Could not apply printer settings.");
 }
 void identify()throws IOException{check("ZQ610 Plus".equals(get("device.product_name")),"Choose a ZQ610 Plus.");}
 // Use the same spacing limits for calibration, status and printing.
 static void checkSpacing(boolean small,int length)throws PaperIssue{
  if(Math.abs(length-(small?199:226))>(small?6:12))
   throw new PaperIssue("Check the roll, then tap Settings → Calibrate selected roll.");
 }
 static final class PrintUncertain extends IOException{
  PrintUncertain(Exception cause){super("Check whether the sticker printed before trying again.",cause);}
 }
 static String printError(Exception error,int done,int total){
  String reason=error instanceof PaperIssue||error.getClass()==IOException.class
    ?error.getMessage():"Check the printer connection.";
  if(done==total)return total==1?"Sticker printed.":"Printed "+total+" stickers.";
  String prefix=done>0?"Printed "+done+" of "+total+". ":"";
  if(error instanceof PrintUncertain)return prefix+error.getMessage();
  return (done==0?"Nothing sent. ":prefix)+reason;
 }
 static final class PaperIssue extends IOException{PaperIssue(String s){super(s);}}
 static void requirePaper(boolean ok,String message)throws IOException{if(!ok)throw new PaperIssue(message);}
 int customHeight,customPitch;
 void spacing(boolean gap,int length)throws IOException{
  if(customHeight==0){checkSpacing(gap,length);return;}
  requirePaper(length>=customHeight&&length<=customHeight+96&&
   (customPitch==0||Math.abs(length-customPitch)<=8),"Check the custom roll size and calibrate it.");
 }
 int ready(boolean small,boolean calibrating)throws IOException{
  String[] status=ask("~HS").split("\u0002");
  String[] a=status[1].split(","),b=status[2].split(",");
  requirePaper(b[2].equals("0"),"Close the printer lid.");
  requirePaper(Integer.parseInt(a[4])==0,"Wait for the current print job.");
  int length=Integer.parseInt(a[3]);
  if(!calibrating){
   requirePaper(a[1].equals("0")&&a[2].equals("0"),"Check paper and resume the printer.");
   String sensor=get("media.sense_mode");
   requirePaper(sensor.equals(small?"gap":"bar"),"Select the matching roll. The printer is set for "+(sensor.equals("bar")?"black marks.":"gaps."));
   spacing(small,length);
  }
  return length;
 }
 void calibrate(boolean small)throws Exception{
  ready(small,true);
  set("ezpl.label_length_max",customHeight>0?String.valueOf(1+(customHeight+32+202)/203):small?"2":"3");
  set("media.type","label");set("media.sense_mode",small?"gap":"bar");
  send("~JC");Thread.sleep(7000);
  if(customHeight>0)customPitch=0;
  int measured=ready(small,false);
  if(customHeight>0)customPitch=measured;
  requirePaper("label".equals(get("media.type")),"Check the roll.");
  send("^XA^JUS^XZ");
 }
 void print(String zpl,boolean small)throws Exception{
  ready(small,false);
  int count=Integer.parseInt(get("odometer.total_label_count"));
  // After a write begins the link can fail even if the printer received the job.
  try{
   send(zpl);
   for(int n=0;n<8;n++){
    Thread.sleep(850);
    int after=Integer.parseInt(get("odometer.total_label_count"));
    if(after==count+1)return;
    if(after!=count)break;
   }
   throw new IOException("Unexpected printer count");
  }catch(Exception e){
   if(e instanceof InterruptedException)Thread.currentThread().interrupt();
   throw new PrintUncertain(e);
  }
 }
 static String format(int[] pixels,int width,int height)throws IOException{
  int stride=(width+7)/8,total=0;byte[] data=new byte[stride*height];
  for(int i=0;i<pixels.length;i++)if(pixels[i]==0xff000000){
   int x=i%width;data[i/width*stride+x/8]|=128>>(x%8);total++;
  }
  check(total>0&&total<pixels.length*.85,"Choose a different image or adjust darkness.");
  StringBuilder b=new StringBuilder("^XA^PON^PW384^LH0,0^LS0^FO"+(384-width)/2+",0^GFA,"+data.length+","+data.length+","+stride+",");
  String hex="0123456789ABCDEF";
  for(byte v:data)b.append(hex.charAt((v&255)>>4)).append(hex.charAt(v&15));
  return b.append("^FS^PQ1^XZ").toString();
 }
}
