package app.zebralabelprint.mobile;
import java.io.*;
import static java.nio.charset.StandardCharsets.US_ASCII;
public class PrinterTest {
 static void verify(boolean condition){if(!condition)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  java.net.InetAddress phone=java.net.InetAddress.getByName("192.0.2.4");
  java.util.List<java.net.InetAddress> targets=Printer.destinations(phone,24,"192.0.2.9");
  verify(targets.size()==253&&targets.get(0).getHostAddress().equals("192.0.2.9")&&targets.contains(java.net.InetAddress.getByName("192.0.2.254")));
  verify(Printer.destinations(phone,25,"192.0.2.200").contains(java.net.InetAddress.getByName("192.0.2.126")));
  verify(Printer.destinations(phone,25,"192.0.2.200").size()==125);
  verify(Printer.destinations(phone,31,"").isEmpty());
  verify(!Printer.isHost(phone,24,java.net.InetAddress.getByName("192.0.2.255")));
  verify(!Printer.isHost(phone,24,phone));
  verify(Printer.destinations(phone,16,"").size()==253);
  verify(!targets.contains(phone));
  verify(Printer.destinations(phone,25,"").contains(java.net.InetAddress.getByName("192.0.2.42")));
  byte[] reply=":,.Zebra ZQ610 Plus".getBytes(US_ASCII);
  java.net.DatagramPacket packet=new java.net.DatagramPacket(reply,reply.length,phone,4201);
  verify(Printer.zebraReply(packet));
  packet.setPort(9100);verify(!Printer.zebraReply(packet));
  for(boolean small:new boolean[]{true,false}){
   int w=small?240:384,h=small?180:203;
   int[] artwork=new int[w*h];
   java.util.Arrays.fill(artwork,0xffffffff);
   int x=w/2,y=h/2;
   artwork[y*w+x]=artwork[(y+1)*w+x+1]=0xff000000;
   Placement pos=new Placement(artwork,w,h);
   for(int[] shift:new int[][]{{16,-8},{-9,7},{999,999},{-999,-999},{0,0}}){
    pos.move(shift[0],shift[1]);
    int tx=Math.max(6,Math.min(w-8,x+shift[0]));
    int ty=Math.max(6,Math.min(h-8,y+shift[1]));
    int[] expected=new int[w*h];java.util.Arrays.fill(expected,0xffffffff);
    expected[ty*w+tx]=expected[(ty+1)*w+tx+1]=0xff000000;
    verify(java.util.Arrays.equals(expected,pos.pixels));
    String encoded=Printer.format(pos.pixels,w,h).split("\\^GFA,")[1].split(",")[3];
    int byteOffset=2*(ty*(w/8)+tx/8);
    verify(Integer.parseInt(encoded.substring(byteOffset,byteOffset+2),16)==(128>>(tx%8)));
   }
   int[] pixels=new int[w*h];pixels[0]=0xff000000;
   String job=Printer.format(pixels,w,h);
   verify(job.contains(small?"^FO72,0^GFA,5400,5400,30,80":"^FO0,0^GFA,9744,9744,48,80"));
   verify(job.endsWith("^FS^PQ1^XZ"));
   String words="\"ZQ610 Plus\"\r\n\002000,0,0,"+(small?199:226)+",000,0\003\0020,0,0,0\003\0020\003\r\n\""+(small?"gap":"bar")+"\"";
   ByteArrayOutputStream out=new ByteArrayOutputStream();
   try(Printer p=new Printer(out,new ByteArrayInputStream(words.getBytes(US_ASCII)),out)){
    p.identify();p.ready(small,false);
    verify(!out.toString("US-ASCII").contains("~JC"));
   }
   try(Printer p=new Printer(out,new ByteArrayInputStream(words.getBytes(US_ASCII)),out)){
    p.identify();p.ready(!small,false);throw new AssertionError();
   }catch(IOException expected){verify(expected.getMessage().contains("roll"));}
  }
  // The wide stock on a ZQ610 Plus can report 235 dots even after calibration.
  String report="\002000,0,0,0235,000,0\003\0020,0,0,0\003\0020\003\r\n\"bar\"\r\n\"42\"\r\n";
  for(String outcome:new String[]{"success","mismatch","lost reply"}){
   boolean mismatch=outcome.equals("mismatch");
   String input=mismatch?report.replace("0235","0199"):report;
   if(outcome.equals("success"))input+="\"43\"";
   ByteArrayOutputStream output=new ByteArrayOutputStream();
   try(Printer p=new Printer(output,new ByteArrayInputStream(input.getBytes(US_ASCII)),output)){
    p.print("^XA^FO10,10^FDTEST^FS^XZ",false);
    verify(outcome.equals("success"));
   }catch(Printer.PaperIssue e){
    verify(mismatch);
    String message=Printer.printError(e,0,1);
    verify(message.startsWith("Nothing sent.")&&!message.contains("0 of 1"));
    verify(Printer.printError(e,2,4).startsWith("Printed 2 of 4."));
   }catch(Printer.PrintUncertain e){
    verify(outcome.equals("lost reply"));
    String message=Printer.printError(e,0,1);
    verify(!message.contains("Nothing sent")&&message.contains("whether the sticker printed"));
   }
   String sent=output.toString("US-ASCII");
   verify(!sent.contains("~JC")&&sent.contains("^XA")==!mismatch);
   verify(sent.indexOf("^XA")==sent.lastIndexOf("^XA"));
  }
  Printer custom=new Printer(null,null,null);
  custom.customHeight=240;custom.customPitch=260;
  custom.spacing(true,260);
  for(int length:new int[]{199,226,239,269,500}){
   try{custom.spacing(true,length);throw new AssertionError();}catch(Printer.PaperIssue expected){}
  }
  for(int length:new int[]{214,226,235,238})Printer.checkSpacing(false,length);
  for(int length:new int[]{193,199,205})Printer.checkSpacing(true,length);
  for(int length:new int[]{0,199,213,239}){
   try{Printer.checkSpacing(false,length);throw new AssertionError();}catch(Printer.PaperIssue expected){}
  }
  System.out.println("235-dot print, preflight, lost reply, both roll sizes, readiness, mismatch and ZPL tests passed");
 }
}
