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
 static Printer wifi(String ip)throws IOException{
  check(ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"),"Enter a Wi-Fi address.");
  Socket socket=new Socket();
  try{
   socket.connect(new InetSocketAddress(ip,9100),3500);socket.setSoTimeout(5000);
   return new Printer(socket,socket.getInputStream(),socket.getOutputStream());
  }catch(IOException e){socket.close();throw e;}
 }
 static Set<String> discover()throws IOException{
  Set<String> found=new LinkedHashSet<>();
  try(DatagramSocket s=new DatagramSocket()){
   s.setBroadcast(true);s.setSoTimeout(300);
   byte[] query={46,44,58,1,0,0};
   s.send(new DatagramPacket(query,query.length,InetAddress.getByName("255.255.255.255"),4201));
   long end=System.nanoTime()+2300000000L;
   while(System.nanoTime()<end){
    byte[] b=new byte[2048];DatagramPacket p=new DatagramPacket(b,b.length);
    try{s.receive(p);}catch(SocketTimeoutException e){continue;}
    if(p.getPort()==4201&&p.getLength()>=12&&b[0]==58&&b[1]==44&&b[2]==46&&new String(b,US_ASCII).contains("ZQ610"))found.add(p.getAddress().getHostAddress());
   }
  }
  return found;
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
 int ready(boolean small,boolean calibrating)throws IOException{
  String[] status=ask("~HS").split("\u0002");
  String[] a=status[1].split(","),b=status[2].split(",");
  check(b[2].equals("0"),"Close the printer lid.");
  check(Integer.parseInt(a[4])==0,"Wait for the current print job.");
  int length=Integer.parseInt(a[3]);
  if(!calibrating){
   check(a[1].equals("0")&&a[2].equals("0"),"Check paper and resume the printer.");
   check(get("media.sense_mode").equals(small?"gap":"bar")&&Math.abs(length-(small?199:226))<=5,"Check the roll and calibrate if needed.");
  }
  return length;
 }
 void calibrate(boolean small)throws Exception{
  ready(small,true);
  set("ezpl.label_length_max",small?"2":"3");
  set("media.type","label");set("media.sense_mode",small?"gap":"bar");
  send("~JC");Thread.sleep(7000);ready(small,false);
  check("label".equals(get("media.type")),"Check the roll.");
  send("^XA^JUS^XZ");
 }
 void print(String zpl,boolean small)throws Exception{
  ready(small,false);
  int count=Integer.parseInt(get("odometer.total_label_count"));
  send(zpl);
  for(int n=0;n<8;n++){
   Thread.sleep(850);
   int after=Integer.parseInt(get("odometer.total_label_count"));
   if(after==count+1)return;
   check(count==after,"Unexpected feed. Check the stickers.");
  }
  throw new IOException("Print unconfirmed. Check the stickers before retrying.");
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
