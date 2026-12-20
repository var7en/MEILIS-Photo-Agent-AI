package ai.savi4;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
public class TransferCheck {
 static class Mock extends HttpURLConnection{
  byte[] bytes;String range;int status;
  Mock(URL u,int code,byte[] b,String r){super(u);bytes=b;range=r;status=code;}
  public void disconnect(){} public void connect(){} public boolean usingProxy(){return false;}
  public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}
  public String getHeaderField(String name){return range;}
  public int getResponseCode(){return status;}
 }
 public static void main(String[] args)throws Exception{
  File f=File.createTempFile("savi","part",new File("../../work"));String url="https://example.invalid/test";
  byte[] data=new byte[990000];new Random(42).nextBytes(data);
  String hash=String.format("%064x",new java.math.BigInteger(1,MessageDigest.getInstance("SHA-256").digest(data)));
  boolean[] stop={false};
  assert !Transfer.receive(url,data.length,hash,f,()->stop[0],(done,s)->stop[0]=true,u->new Mock(u,200,data,null));
  int offset=(int)f.length();assert offset>0&&offset<data.length;
  Mock partial=new Mock(new URL(url),206,Arrays.copyOfRange(data,offset,data.length),"bytes "+offset+"-989999/990000");
  Transfer.receive(url,data.length,hash,f,()->false,(done,s)->{},u->partial);
  assert ("bytes="+offset+"-").equals(partial.getRequestProperty("Range"));
  assert Arrays.equals(Files.readAllBytes(f.toPath()),data);
  Files.write(f.toPath(),new byte[120]);
  try{Transfer.receive(url,data.length,hash,f,()->false,(done,s)->{},u->partial);throw new AssertionError();}catch(IOException expected){assert expected.getMessage().equals("Content-Range");}
  Transfer.receive(url,data.length,hash,f,()->false,(done,s)->{},u->new Mock(u,200,data,null));
  assert Arrays.equals(Files.readAllBytes(f.toPath()),data);
  Files.write(f.toPath(),new byte[data.length]);
  try{Transfer.receive(url,data.length,hash,f,()->false,(done,s)->{},u->partial);throw new AssertionError();}catch(IOException expected){assert expected.getMessage().equals("SHA-256");}
  assert !f.exists();System.out.println("Resume / restart / invalid range / hash OK");
 }
}
