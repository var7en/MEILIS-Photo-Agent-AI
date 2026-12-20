package ai.savi4;
import java.util.*;
import java.util.regex.*;
/** Host-side sanity check: every catalog ID exists and every capability row has an explicit runtime class. */
public class CapabilitiesCheck {
 public static void main(String[] args)throws Exception{
  String json=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("assets/catalog.json")),"UTF-8");
  Set<Integer> ids=new HashSet<>();
  Matcher m=Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);while(m.find())ids.add(Integer.parseInt(m.group(1)));
  int readyLocal=0,genRows=0,assistantRows=0,future=0;
  for(String raw:Capabilities.rows){
   String[] p=raw.split("\\|",-1);if(p.length<5||(!("future".equals(p[2]))&&p.length!=7))throw new Exception("bad columns: "+raw);
   int g=Integer.parseInt(p[0]),id=Integer.parseInt(p[1]);String op=p[2];
   if(id>0&&!ids.contains(id))throw new Exception("missing model "+id+" for "+p[3]);
   if("future".equals(op)){future++;continue;}
   if(g==4&&"chat".equals(op)){if(id!=143)throw new Exception("unexpected assistant model");assistantRows++;continue;}
   if(g==0&&(op.equals("draw")||op.equals("edit"))){if(id!=18&&id!=31&&id!=34)throw new Exception("unexpected generator");genRows++;continue;}
   if(id==78&&op.equals("cutout")){readyLocal++;continue;}
   if(id==0&&java.util.Arrays.asList("PNG","JPG","WEBP","BMP","PDF","GIF","MP4").contains(op)){readyLocal++;continue;}
   throw new Exception("unclassified runnable row: "+raw);
  }
  if(readyLocal<10||genRows!=5||assistantRows!=3||future<20)throw new Exception("unexpected counts "+readyLocal+","+genRows+","+assistantRows+","+future);
  System.out.println("capabilities OK: local="+readyLocal+" generator="+genRows+" assistant="+assistantRows+" future="+future+" total="+Capabilities.rows.length);
 }
}
