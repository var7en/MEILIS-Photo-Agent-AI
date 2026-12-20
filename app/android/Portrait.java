package ai.savi4;
import ai.onnxruntime.*;
import android.graphics.Bitmap;
import java.nio.FloatBuffer;
import java.util.Collections;

/** Local MODNet portrait matting. Never load arbitrary user-supplied ONNX graphs. */
final class Portrait {
 static Bitmap cut(Bitmap source,byte[] weights)throws Exception{
   OrtEnvironment env=OrtEnvironment.getEnvironment();
   try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
     opts.setIntraOpNumThreads(2);opts.setInterOpNumThreads(1);
     try(OrtSession session=env.createSession(weights,opts)){
       String input=session.getInputNames().iterator().next();
       long[] shape=((TensorInfo)session.getInputInfo().get(input).getInfo()).getShape();
       int sw=source.getWidth(),sh=source.getHeight();
       double scale=Math.min(512.0/Math.min(sw,sh),896.0/Math.max(sw,sh));
       int w=shape[3]>0?(int)shape[3]:Math.max(64,32*(int)Math.round(sw*scale/32));
       int h=shape[2]>0?(int)shape[2]:Math.max(64,32*(int)Math.round(sh*scale/32));
       Bitmap small=Bitmap.createScaledBitmap(source,w,h,true);
       int n=w*h;int[] px=new int[n];small.getPixels(px,0,w,0,0,w,h);
       float[] rgb=new float[n*3];
       for(int i=0;i<n;i++){
         int c=px[i];rgb[i]=((c>>16)&255)/127.5f-1;rgb[n+i]=((c>>8)&255)/127.5f-1;rgb[2*n+i]=(c&255)/127.5f-1;
       }
       try(OnnxTensor tensor=OnnxTensor.createTensor(env,FloatBuffer.wrap(rgb),new long[]{1,3,h,w});
           OrtSession.Result result=session.run(Collections.singletonMap(input,tensor))){
         FloatBuffer matte=((OnnxTensor)result.get(0)).getFloatBuffer();
         if(matte.remaining()!=n)throw new IllegalStateException("MODNet mask shape");
         int solid=0;
         for(int i=0;i<n;i++){
           int alpha=Math.max(0,Math.min(255,Math.round(matte.get()*255)));
           if(alpha>100)solid++;
           px[i]=alpha<<24;
         }
         if(solid==0)throw new IllegalArgumentException("No portrait / Портрет не найден");
         Bitmap mask=Bitmap.createScaledBitmap(Bitmap.createBitmap(px,w,h,Bitmap.Config.ARGB_8888),sw,sh,true);
         Bitmap out=Bitmap.createBitmap(sw,sh,Bitmap.Config.ARGB_8888);
         int[] row=new int[sw],a=new int[sw];
         for(int y=0;y<sh;y++){
           source.getPixels(row,0,sw,0,y,sw,1);mask.getPixels(a,0,sw,0,y,sw,1);
           for(int x=0;x<sw;x++)row[x]=(row[x]&0xffffff)|(((row[x]>>>24)*(a[x]>>>24)/255)<<24);
           out.setPixels(row,0,sw,0,y,sw,1);
         }
         return out;
       }
     }
   }
 }
}
