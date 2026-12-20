package ai.savi4;
public class Check {
 public static void main(String[] args){
  Agent a=new Agent("portrait",5000000000L,false,0,5);
  assert a.width==384 && a.height==512 && a.steps==20;
  Agent b=new Agent("landscape",3000000000L,true,9,42);
  assert b.height==288 && b.width==384 && b.steps==9 && b.seed==42;
  assert !Agent.valid(null,2) && !Agent.valid(new int[]{1,1},2);
  assert Agent.valid(new int[]{1,2},2);
  System.out.println("OK");
 }
}
