package ai.savi4;
public class AgentCheck {
 public static void main(String[] a){
  assert Agent.choose("портрет в стиле фэнтези")==34;
  assert Agent.choose("реалистичная фотография")==31;
  assert Agent.choose("ночной город")==18;
  assert Agent.choose("photographic portrait")==31;
  assert Agent.choose("forest illustration")==34;
  for(int i=1;i<143;i++)assert !ModelGuide.help(i).isEmpty();
  for(int i=1;i<=143;i++){assert !ModelGuide.need(i,"weights",true).isEmpty();assert !ModelGuide.need(i,"weights",false).isEmpty();}
  int active=0;
  assert Capabilities.rows.length==55;
  for(String raw:Capabilities.rows){String[] p=raw.split("\\|",-1);assert p.length>=5;int g=Integer.parseInt(p[0]);assert g>=0&&g<6;assert !p[3].isEmpty()&&!p[4].isEmpty();if(!p[2].equals("future")){active++;assert p.length==7;assert !p[5].isEmpty()&&!p[6].isEmpty();}}
  assert active==23;
  System.out.println("OK");
 }
}
