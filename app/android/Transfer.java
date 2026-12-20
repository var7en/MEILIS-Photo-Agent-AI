package ai.savi4;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** Pinned model downloads. Only the verified file is ever published to a runtime. */
final class Transfer {
 interface Progress{void show(long done,long bytesPerSecond);}
 interface Opener{HttpURLConnection open(URL u)throws IOException;}
 static boolean receive(String address,long total,String sha,File partial,BooleanSupplier stop,Progress progress,Opener opener)throws Exception{
   if(total<1||!sha.matches("[0-9a-f]{64}"))throw new IOException("Model metadata");
   if(partial.length()>total&&!partial.delete())throw new IOException("Storage");
   long offset=partial.length();
   HttpURLConnection conn=null;
   try{
     if(offset<total){
       URL url=new URL(address);
       for(int i=0;i<7;i++){
         if(stop.getAsBoolean())return false;
         if(!url.getProtocol().equals("https"))throw new IOException("HTTPS");
         conn=opener.open(url);conn.setInstanceFollowRedirects(false);
         conn.setConnectTimeout(15000);conn.setReadTimeout(30000);
         conn.setRequestProperty("Accept-Encoding","identity");
         if(offset>0)conn.setRequestProperty("Range","bytes="+offset+"-");
         int code=conn.getResponseCode();
         if(code==200){offset=0;break;}
         if(code==206){
           if(!("bytes "+offset+"-"+(total-1)+"/"+total).equals(conn.getHeaderField("Content-Range")))throw new IOException("Content-Range");
           break;
         }
         String loc=conn.getHeaderField("Location");
         if(code<300||code>=400||loc==null||i==6)throw new IOException("HTTP "+code);
         url=new URL(url,loc);conn.disconnect();conn=null;
       }
     }
     MessageDigest md=MessageDigest.getInstance("SHA-256");
     byte[] buf=new byte[262144];int n;
     if(offset>0)try(InputStream prior=new FileInputStream(partial)){
       progress.show(offset,0);
       while((n=prior.read(buf))!=-1){if(stop.getAsBoolean())return false;md.update(buf,0,n);}
     }
     long done=offset,start=System.nanoTime(),last=0;
     if(conn!=null)try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(partial,offset>0)){
       while((n=in.read(buf))!=-1){
         if(stop.getAsBoolean())return false;
         if(n>total-done)throw new IOException("Size");
         out.write(buf,0,n);md.update(buf,0,n);done+=n;
         long now=System.nanoTime();
         if(now-last>400000000L||done==total){
           long speed=(long)((done-offset)*1e9/Math.max(now-start,100000000L));
           progress.show(done,speed);last=now;
         }
       }
     }
     if(stop.getAsBoolean())return false;
     if(done!=total)throw new EOFException("Incomplete download");
     if(!String.format(Locale.US,"%064x",new java.math.BigInteger(1,md.digest())).equals(sha)){
       partial.delete();throw new IOException("SHA-256");
     }
     return true;
   }finally{if(conn!=null)conn.disconnect();}
 }
}
