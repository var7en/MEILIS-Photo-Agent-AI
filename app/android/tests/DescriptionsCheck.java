package ai.savi4;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Host-side check: all 143 catalog models have human-readable RU and EN "what it does" text. */
public class DescriptionsCheck {
 public static void main(String[] args)throws Exception{
  String s=new String(Files.readAllBytes(Paths.get(args.length>0?args[0]:"assets/catalog.json")),"UTF-8");
  Set<Integer> ids=new TreeSet<>();
  Matcher im=Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(s);while(im.find())ids.add(Integer.parseInt(im.group(1)));
  if(ids.size()!=143||!ids.contains(1)||!ids.contains(143))throw new Exception("model ids: "+ids.size());
  String[] keys={"what","whatEn"};
  for(String k:keys){
   Matcher m=Pattern.compile("\""+k+"\"\\s*:\\s*\"([^\"]+)\"").matcher(s);int n=0;
   while(m.find()){String v=m.group(1);if(v.length()<15)throw new Exception("too short "+k+": "+v);n++;}
   if(n!=143)throw new Exception(k+" count "+n);
  }
  System.out.println("descriptions OK: 143 models, what + whatEn, all non-empty");
 }
}
