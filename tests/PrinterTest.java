package app.zebralabelprint.mobile;
import java.io.*;
import static java.nio.charset.StandardCharsets.US_ASCII;
public class PrinterTest {
 static void verify(boolean condition){if(!condition)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  for(boolean small:new boolean[]{true,false}){
   int w=small?240:384,h=small?180:203;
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
  System.out.println("Both roll sizes, readiness, mismatch and ZPL tests passed");
 }
}
