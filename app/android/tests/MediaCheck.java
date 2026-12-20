package ai.savi4;
import android.graphics.*;
import android.media.*;
import java.io.*;
public class MediaCheck {
 public static void main(String[] args)throws Exception{
   Bitmap b=Bitmap.createBitmap(720,800,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint();p.setColor(Color.RED);c.drawCircle(360,400,210,p);
   for(String type:new String[]{"png","jpg","webp","bmp","pdf","gif","mp4"}){
    File f=new File("/data/local/tmp/savi4-test."+type);
    Bitmap z=Media.write(b,f,type,Media.ratio("Auto","кадр 9:16"),"ч/б",()->false,i->{});
    System.out.println(type+" "+f.length()+" "+z.getWidth()+"x"+z.getHeight());
    if(type.equals("mp4")){if(f.length()<1000)throw new IOException("mp4");}
    else if(type.equals("gif")){if(Movie.decodeFile(f.getPath()).duration()!=2400)throw new IOException("gif");}
    else if(type.equals("pdf")){
     try(FileInputStream stream=new FileInputStream(f)){if(stream.read()!=37||stream.read()!=80||stream.read()!=68||stream.read()!=70)throw new IOException("pdf");}
    }else{Bitmap decoded=BitmapFactory.decodeFile(f.getPath());if(decoded==null||decoded.getWidth()!=450||decoded.getHeight()!=800)throw new IOException(type);}

   }
   if(!Media.type("Auto","сделай JPG").equals("jpg")||!Media.type("Auto","webp").equals("webp")||!Media.type("Auto","pdf").equals("pdf")||!Media.type("Auto","bmp").equals("bmp"))throw new IOException("type");
   Bitmap split=Bitmap.createBitmap(720,800,Bitmap.Config.ARGB_8888);Canvas sc=new Canvas(split);Paint q=new Paint();q.setColor(Color.RED);sc.drawRect(0,0,360,800,q);q.setColor(Color.BLUE);sc.drawRect(360,0,720,800,q);
   File mf=new File("/data/local/tmp/savi4-test-mirror.png");
   Media.write(split,mf,"png",1.0,"зеркально",()->false,i->{});
   Bitmap mirrored=BitmapFactory.decodeFile(mf.getPath());
   if(mirrored==null||mirrored.getWidth()!=720||mirrored.getHeight()!=720||Color.blue(mirrored.getPixel(20,360))<200||Color.red(mirrored.getPixel(700,360))<200)throw new IOException("mirror");
   File sf=new File("/data/local/tmp/savi4-test-sepia.png");
   Media.write(split,sf,"png",1.0,"сепия",()->false,i->{});
   Bitmap sepia=BitmapFactory.decodeFile(sf.getPath());
   if(sepia==null||Color.green(sepia.getPixel(100,360))<40)throw new IOException("sepia");
   File rf=new File("/data/local/tmp/savi4-test-rotate.png");
   Media.write(split,rf,"png",Media.ratio("Auto","9:16"),"поворот 90",()->false,i->{});
   Bitmap rotated=BitmapFactory.decodeFile(rf.getPath());
   if(rotated==null||rotated.getWidth()!=405||rotated.getHeight()!=720||Color.red(rotated.getPixel(200,40))<200||Color.blue(rotated.getPixel(200,rotated.getHeight()-40))<200)throw new IOException("rotate");
   System.out.println("effects OK");
 }
}
