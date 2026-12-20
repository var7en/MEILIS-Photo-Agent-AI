package ai.savi4;
import java.nio.charset.StandardCharsets;
final class Language {
 static {System.loadLibrary("saviagent");}
 static native byte[] infer(String path,byte[] query,int limit);
 static native void stop();
 static String ask(String path,String system,String input,int limit){
   String chat="<|im_start|>system\n"+system+"<|im_end|>\n<|im_start|>user\n"+input.replace("<|","")+" /no_think<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n";
   byte[] response=infer(path,chat.getBytes(StandardCharsets.UTF_8),limit);
   return response==null?"":new String(response,StandardCharsets.UTF_8).trim();
 }
 static String translate(String path,String input){
   return ask(path,"Translate the visual description into English for image generation. Return only the English description, no introduction.",input,96);
 }
}
