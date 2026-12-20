package ai.savi4;
import java.util.Locale;
final class Agent {
    final int width,height,steps,seed;
    final String prompt;
    Agent(String input,long free,boolean pro,int count,int key){this(input,free,pro,count,key,0);}
    Agent(String input,long free,boolean pro,int count,int key,double ratio){
        String s=input.toLowerCase(Locale.ROOT);
        boolean portrait=s.contains("портрет")||s.contains("portrait");
        boolean landscape=s.contains("пейзаж")||s.contains("landscape");
        int side=free<4000000000L?384:512;
        width=ratio>0?Math.max(64,64*(int)Math.round(side*Math.min(1,ratio)/64)):portrait?side*3/4:side;
        height=ratio>0?Math.max(64,64*(int)Math.round(side*Math.min(1,1/ratio)/64)):!portrait&&landscape?side*3/4:side;
        steps=pro?count:(side==384?12:20);
        seed=key;
        prompt=pro?input:choose(input)==34?"illustration, "+input:"photograph, natural lighting, "+(portrait?"portrait, ":landscape?"landscape, ":"")+input;
    }
    static int choose(String request){
        String q=request.toLowerCase(Locale.ROOT);
        if(q.matches("(?s).*(арт |рисунок|иллюстрац|фэнтези|аниме|сказоч|anime|fantasy|illustrat|painting|sketch).*"))return 34;
        if(q.matches("(?s).*(реалист|портрет|фотограф|реализм|portrait|photo|realistic).*"))return 31;
        return 18;
    }
    static boolean valid(int[] rgb,int size){
        if(rgb==null||rgb.length!=size||size==0)return false;
        for(int x:rgb)if(x!=rgb[0])return true;
        return false;
    }
}
