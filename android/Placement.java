package app.zebralabelprint.mobile;

import java.util.Arrays;

/** Translate the original ink by whole printer dots, without scaling or cropping it. */
final class Placement {
 static final int MARGIN=6;
 final int width,height;
 final int[] original,pixels;
 int left,top,right,bottom,x,y;

 Placement(int[] source,int width,int height){
  this.width=width;this.height=height;
  original=source;pixels=new int[source.length];
  left=width;top=height;
  for(int i=0;i<source.length;i++){
   if(source[i]!=0xff000000)continue;
   int col=i%width,row=i/width;
   left=Math.min(left,col);right=Math.max(right,col+1);
   top=Math.min(top,row);bottom=Math.max(bottom,row+1);
  }
  move(0,0);
 }

 void move(int dx,int dy){
  Arrays.fill(pixels,0xffffffff);
  if(left>=right){x=y=0;return;}
  x=Math.max(MARGIN-left,Math.min(dx,width-MARGIN-right));
  y=Math.max(MARGIN-top,Math.min(dy,height-MARGIN-bottom));
  for(int row=top;row<bottom;row++){
   System.arraycopy(original,row*width+left,pixels,(row+y)*width+left+x,right-left);
  }
 }
}
