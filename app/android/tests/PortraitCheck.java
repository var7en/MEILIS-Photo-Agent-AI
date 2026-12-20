package ai.savi4;
import android.graphics.*;
import java.io.*;
public class PortraitCheck{
 public static void main(String[] args)throws Exception{
   String root="/data/local/tmp/savi411/";
   Bitmap ref=BitmapFactory.decodeFile(root+"reference.png");
   Bitmap src=Bitmap.createBitmap(ref,129,169,692,922);
   Bitmap out=Portrait.cut(src,java.nio.file.Files.readAllBytes(new File(root+"modnet.onnx").toPath()));
   Media.write(out,new File(root+"cut.png"),"png",0,"",()->false,i->{});
   Bitmap decoded=BitmapFactory.decodeFile(root+"cut.png");
   int transparent=0,opaque=0;
   for(int y=0;y<922;y++)for(int x=0;x<692;x++){
    int alpha=decoded.getPixel(x,y)>>>24;if(alpha<16)transparent++;if(alpha>240)opaque++;
   }
   System.out.println("PNG "+decoded.getWidth()+"x"+decoded.getHeight()+" transparent="+transparent+" opaque="+opaque);
   if(transparent<100||opaque<100)throw new AssertionError();
 }
}
