package ai.savi4;
import android.graphics.*;
import android.view.View;
import android.content.Context;
import java.util.Random;
final class Sky extends View {
 Sky(Context context){super(context);}
 protected void onDraw(Canvas c){
  float w=getWidth(),h=getHeight();
  Paint p=new Paint(3);
  Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),w*.055f,w*.055f,Path.Direction.CW);c.clipPath(clip);
  p.setShader(new LinearGradient(0,0,0,h,new int[]{0xff282468,0xff865cda,0xfffc9d91,0xffffcf97,0xff6750b3},new float[]{0,.36f,.58f,.71f,1},Shader.TileMode.CLAMP));
  c.drawPaint(p);p.setShader(null);Random rand=new Random(42);
  p.setColor(0xaffffbfe);
  for(int i=0;i<135;i++)c.drawCircle(rand.nextFloat()*w,rand.nextFloat()*h*.5f,w*(.0005f+rand.nextFloat()*.0014f),p);
  p.setColor(0xffffe6ba);c.drawCircle(w*.72f,h*.39f,h*.235f,p);
  for(int j=0;j<4;j++){
   p.setColor(new int[]{0xffae629f,0xff78519d,0xff423877,0xff211e49}[j]);
   Path path=new Path();path.moveTo(0,h);double noise=0;
   for(int i=0;i<=250;i++){
    double x=i/250.,v=.65+.074*j-.27*Math.abs(Math.sin((x-.71)*(5+j)+.12*j));
    noise=noise*.91+(rand.nextDouble()-.5)*.032;
    path.lineTo((float)x*w,(float)(v+noise)*h);
   }
   path.lineTo(w,h);path.close();c.drawPath(path,p);
  }
  p.setShader(new LinearGradient(0,h*.78f,0,h,0xffb287d9,0xff272153,Shader.TileMode.CLAMP));c.drawRect(0,h*.78f,w,h,p);p.setShader(null);
  for(int i=0;i<155;i++){float y=rand.nextFloat();float x=w*(.72f+(rand.nextFloat()-.5f)*(.12f+y*.38f));p.setColor(0x65ffd1ab);c.drawRect(x,(.78f+.22f*y)*h,x+rand.nextFloat()*w*.066f,(.785f+.22f*y)*h,p);}
  p.setColor(0xff15132f);
  for(int i=0;i<125;i++){float x=rand.nextFloat();float a=Math.max(0,.46f-Math.min(x,1-x));float b=h*a*(.3f+rand.nextFloat());for(int k=0;k<4;k++){float y=h-b*(1-k*.2f);Path f=new Path();f.moveTo(x*w,y);f.lineTo(x*w-b*.12f,y+b*.46f);f.lineTo(x*w+b*.12f,y+b*.46f);f.close();c.drawPath(f,p);}}
 }
}
