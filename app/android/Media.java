package ai.savi4;
import android.graphics.*;
import android.media.*;
import java.util.*;
import java.io.*;
import java.util.function.*;
import java.nio.ByteBuffer;
final class Media {
 static String type(String f,String s){
   s=s.toLowerCase(Locale.ROOT);
   if(!f.equals("Auto"))return f.toLowerCase(Locale.ROOT);
   if(s.contains("pdf")||s.contains("пдф"))return "pdf";
   if(s.contains("webp"))return "webp";
   if(s.contains("jpeg")||s.contains("jpg"))return "jpg";
   if(s.contains("bmp"))return "bmp";
   return s.matches("(?s).*(gif|гиф).*")?"gif":s.matches("(?s).*(видео|video|mp4).*")?"mp4":"png";
 }
 static double ratio(String f,String text){
   if(f.equals("Auto")){
     java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d{1,4})\\s*[:xх×]\\s*(\\d{1,4})").matcher(text);
     if(!m.find())return 0;
     f=m.group(1)+":"+m.group(2);
   }
   String[] v=f.split(":");double r=Double.parseDouble(v[0])/Double.parseDouble(v[1]);
   return r>=.2&&r<=5?r:0;
 }
 static Bitmap write(Bitmap src,File file,String type,double r,String text,BooleanSupplier cancel,IntConsumer percent)throws Exception{
   boolean png=!type.equals("mp4")&&!type.equals("gif"),gif=type.equals("gif");
   String cmd=text.toLowerCase(Locale.ROOT);
   Matrix matrix=new Matrix();
   if(cmd.contains("зеркал")||cmd.contains("mirror"))matrix.postScale(-1,1);
   if(cmd.contains("поверни на 90")||cmd.contains("поворот 90")||cmd.contains("rotate 90"))matrix.postRotate(90);
   if(!matrix.isIdentity())src=Bitmap.createBitmap(src,0,0,src.getWidth(),src.getHeight(),matrix,true);
   int sw=src.getWidth(),sh=src.getHeight();
   if(r==0)r=(double)sw/sh;
   double cw=Math.min(sw,sh*r),ch=cw/r;
   double scale=Math.min(1,(png?2048:gif?416:720)/Math.max(cw,ch));
   int unit=png?1:2;
   int w=unit*(int)Math.round(cw*scale/unit),h=unit*(int)Math.round(ch*scale/unit);
   if(w<unit||h<unit)throw new IOException("Image too small");
   Bitmap dst=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(dst);Paint paint=new Paint(3);
   if(text.toLowerCase(Locale.ROOT).matches("(?s).*(ч/б|черно-бел|чёрно-бел|монохром|monochrome|black and white).*")){
     ColorMatrix mat=new ColorMatrix();mat.setSaturation(0);paint.setColorFilter(new ColorMatrixColorFilter(mat));
   }
   if(cmd.contains("сепия")||cmd.contains("sepia"))paint.setColorFilter(new ColorMatrixColorFilter(new float[]{.393f,.769f,.189f,0,0,.349f,.686f,.168f,0,0,.272f,.534f,.131f,0,0,0,0,0,1,0}));
   int frames=png?1:gif?24:48;
   Movie movie=null;
   try(OutputStream out=type.equals("mp4")?null:new BufferedOutputStream(new FileOutputStream(file))){
     if(out==null)movie=new Movie(file,w,h);
     if(gif)header(out,w,h);
     for(int i=0;i<frames;i++){
       if(cancel.getAsBoolean())throw new IOException("Cancelled");
       double z=png?1:1+.08*(1-Math.cos(2*Math.PI*i/frames));
       int x=(int)((sw-cw/z)/2),y=(int)((sh-ch/z)/2);
       canvas.drawColor(type.equals("png")?Color.TRANSPARENT:Color.BLACK,PorterDuff.Mode.SRC);canvas.drawBitmap(src,new Rect(x,y,sw-x,sh-y),new Rect(0,0,w,h),paint);
       if(png)still(dst,type,out);
       else if(gif)frame(out,dst,w,h);
       else movie.put(dst,i);
       percent.accept(100*(i+1)/frames);
     }
     if(gif)out.write(59);
     if(movie!=null)movie.finish(frames);
   }finally{if(movie!=null)movie.close();}
   return dst;
 }
 static String mime(String type){
    switch(type){case "pdf":return "application/pdf";case "mp4":return "video/mp4";case "jpg":return "image/jpeg";default:return "image/"+type;}
 }
 static void dword(OutputStream out,int v)throws IOException{word(out,v);word(out,v>>>16);}
 static void still(Bitmap bm,String type,OutputStream out)throws IOException{
   int w=bm.getWidth(),h=bm.getHeight();
   if(type.equals("pdf")){
     android.graphics.pdf.PdfDocument doc=new android.graphics.pdf.PdfDocument();
     try{
       android.graphics.pdf.PdfDocument.Page page=doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(w,h,1).create());
       page.getCanvas().drawBitmap(bm,null,new Rect(0,0,w,h),null);doc.finishPage(page);doc.writeTo(out);
     }finally{doc.close();}
     return;
   }
   if(type.equals("bmp")){
     int stride=(w*3+3)&~3;out.write(66);out.write(77);
     for(int v:new int[]{54+stride*h,0,54,40,w,h})dword(out,v);
     word(out,1);word(out,24);for(int v:new int[]{0,stride*h,2835,2835,0,0})dword(out,v);
     int[] line=new int[w];byte[] row=new byte[stride];
     for(int y=h-1;y>=0;y--){bm.getPixels(line,0,w,0,y,w,1);
        for(int i=0;i<w;i++){row[3*i]=(byte)line[i];row[3*i+1]=(byte)(line[i]>>8);row[3*i+2]=(byte)(line[i]>>16);}
        out.write(row);
     }return;
   }
   Bitmap.CompressFormat fmt=type.equals("jpg")?Bitmap.CompressFormat.JPEG:type.equals("webp")?Bitmap.CompressFormat.WEBP:Bitmap.CompressFormat.PNG;
   if(!bm.compress(fmt,94,out))throw new IOException(type);
 }
 static void word(OutputStream out,int v)throws IOException{out.write(v);out.write(v>>8);}
 static void header(OutputStream out,int w,int h)throws IOException{
   out.write("GIF89a".getBytes("US-ASCII"));word(out,w);word(out,h);out.write(247);word(out,0);
   for(int i=0;i<256;i++){out.write((i>>5)*255/7);out.write(((i>>2)&7)*255/7);out.write((i&3)*85);}
   out.write(new byte[]{33,-1,11});out.write("NETSCAPE2.0".getBytes("US-ASCII"));out.write(new byte[]{3,1,0,0,0});
 }
 static void frame(OutputStream out,Bitmap bm,int w,int h)throws IOException{
   out.write(new byte[]{33,-7,4,0,10,0,0,0,44,0,0,0,0});word(out,w);word(out,h);out.write(0);out.write(8);
   int[] pixels=new int[w*h];bm.getPixels(pixels,0,w,0,0,w,h);
   ByteArrayOutputStream buf=new ByteArrayOutputStream();
   int bits=0,len=0;
   for(int i=0;i<=pixels.length;i++){
     if(i%250==0){bits|=256<<len;len+=9;while(len>=8){buf.write(bits);bits>>>=8;len-=8;}}
     int c=i==pixels.length?0:pixels[i];
     int code=i==pixels.length?257:((c>>16)&224)|((c>>11)&28)|((c>>6)&3);
     bits|=code<<len;len+=9;while(len>=8){buf.write(bits);bits>>>=8;len-=8;}
   }
   if(len>0)buf.write(bits);
   byte[] bytes=buf.toByteArray();for(int i=0;i<bytes.length;i+=255){int n=Math.min(255,bytes.length-i);out.write(n);out.write(bytes,i,n);}out.write(0);
 }
 static final class Movie {
   MediaCodec codec;MediaMuxer mux;int track=-1;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
   Movie(File file,int w,int h)throws Exception{
    try{
     MediaFormat fmt=MediaFormat.createVideoFormat("video/avc",w,h);
     fmt.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
     fmt.setInteger(MediaFormat.KEY_FRAME_RATE,20);fmt.setInteger(MediaFormat.KEY_BIT_RATE,2400000);fmt.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
     codec=MediaCodec.createEncoderByType("video/avc");codec.configure(fmt,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);codec.start();
     mux=new MediaMuxer(file.getPath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
    }catch(Exception e){close();throw e;}
   }
   int input()throws IOException{
    for(int i=0;i<100;i++){drain(false);int n=codec.dequeueInputBuffer(30000);if(n>=0)return n;}throw new IOException("Encoder timeout");
   }
   void put(Bitmap bm,int index)throws Exception{
    int n=input(),w=bm.getWidth(),h=bm.getHeight();Image image=codec.getInputImage(n);
    Image.Plane[] planes=image.getPlanes();int[] pixels=new int[w*h];bm.getPixels(pixels,0,w,0,0,w,h);
    for(int k=0;k<3;k++){
      ByteBuffer buf=planes[k].getBuffer();int stride=planes[k].getRowStride(),step=planes[k].getPixelStride(),d=k==0?1:2;
      for(int y=0;y<h;y+=d)for(int x=0;x<w;x+=d){
       int c=pixels[y*w+x],r=(c>>16)&255,g=(c>>8)&255,b=c&255;
       int v=k==0?16+((66*r+129*g+25*b+128)>>8):128+((k==1?-38*r-74*g+112*b+128:112*r-94*g-18*b+128)>>8);
       buf.put(y/d*stride+x/d*step,(byte)v);
      }
    }
    codec.queueInputBuffer(n,0,w*h*3/2,index*50000L,0);
   }
   void finish(int frames)throws IOException{codec.queueInputBuffer(input(),0,0,frames*50000L,MediaCodec.BUFFER_FLAG_END_OF_STREAM);drain(true);mux.stop();}
   void drain(boolean end)throws IOException{
    for(int i=0;i<500;i++){
      int n=codec.dequeueOutputBuffer(info,end?20000:0);
      if(n==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(codec.getOutputFormat());mux.start();}
      else if(n>=0){
       if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0)mux.writeSampleData(track,codec.getOutputBuffer(n),info);
       codec.releaseOutputBuffer(n,false);if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)return;
      }else if(!end)return;
    }throw new IOException("MP4 timeout");
   }
   void close(){if(codec!=null)codec.release();if(mux!=null)mux.release();}
 }
}
