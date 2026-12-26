package app.zebralabelprint.mobile;
import android.graphics.Bitmap;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import java.util.Collections;

final class Barcode {
 static String read(Bitmap bitmap){
  int w=bitmap.getWidth(),h=bitmap.getHeight();
  int[] pixels=new int[w*h];
  bitmap.getPixels(pixels,0,w,0,0,w,h);
  for(int i=0;i<pixels.length;i++)if((pixels[i]>>>24)<128)pixels[i]=-1;
  BinaryBitmap image=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)));
  try{
   Result code=new MultiFormatReader().decode(image,Collections.singletonMap(DecodeHintType.TRY_HARDER,true));
   return code.getBarcodeFormat()+" "+code.getText();
  }catch(NotFoundException e){return null;}
 }
}
