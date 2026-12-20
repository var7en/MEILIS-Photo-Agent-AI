package ai.savi4;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
/**
 * Minimal OpenAI-compatible chat completions client (HTTPS).
 * Works with services exposing POST {base}/chat/completions and Bearer authentication,
 * for example OpenAI, OpenRouter, DeepSeek or a self-hosted compatible gateway.
 * The API key is supplied by the user, kept only in app-private SharedPreferences and never logged here.
 */
final class ApiClient {
 static String endpoint(String base){
  String b=base.trim();
  while(b.endsWith("/"))b=b.substring(0,b.length()-1);
  if(b.endsWith("/chat/completions"))return b;
  return b+"/chat/completions";
 }
 static String ask(String base,String key,String model,String system,List<String[]> history,int maxTokens)throws Exception{
  String url=endpoint(base);
  URI uri=null;
  try{uri=new URI(url);}catch(Exception e){throw new IOException("Некорректный адрес API");}
  if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null)throw new IOException("API: нужен адрес https://…");
  JSONArray messages=new JSONArray();
  if(system!=null&&!system.trim().isEmpty())messages.put(new JSONObject().put("role","system").put("content",system));
  for(String[] msg:history){
   String role=msg[0],content=msg[1];if(content==null||content.trim().isEmpty())continue;
   messages.put(new JSONObject().put("role",role).put("content",content));
  }
  JSONObject payload=new JSONObject().put("model",model.trim()).put("messages",messages).put("temperature",0.7).put("max_tokens",Math.max(64,Math.min(1024,maxTokens))).put("stream",false);
  byte[] body=payload.toString().getBytes(StandardCharsets.UTF_8);
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
  try{
   c.setConnectTimeout(15000);c.setReadTimeout(120000);c.setRequestMethod("POST");c.setDoOutput(true);c.setUseCaches(false);
   c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","application/json");
   if(key!=null&&!key.trim().isEmpty())c.setRequestProperty("Authorization","Bearer "+key.trim());
   c.setFixedLengthStreamingMode(body.length);
   try(OutputStream out=c.getOutputStream()){out.write(body);}
   int code=c.getResponseCode();
   InputStream stream=code>=200&&code<400?c.getInputStream():c.getErrorStream();
   StringBuilder raw=new StringBuilder();
   if(stream!=null)try(BufferedReader rd=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
    char[] buf=new char[2048];int n;while((n=rd.read(buf))!=-1)raw.append(buf,0,n);
   }
   String text=raw.toString();
   if(code<200||code>=300){
    String detail=text;
    try{
     JSONObject err=new JSONObject(text).optJSONObject("error");
     if(err!=null)detail=err.optString("message",text);
    }catch(Exception ignored){}
    if(detail.length()>240)detail=detail.substring(0,240)+"…";
    String hint=code==401||code==403?" — проверьте API-ключ":code==404?" — проверьте адрес и имя модели":code==429?" — лимит или баланс сервиса":"";
    throw new IOException("API HTTP "+code+hint+(detail.isEmpty()?"":": "+detail));
   }
   JSONObject root=new JSONObject(text);
   JSONArray choices=root.optJSONArray("choices");
   if(choices==null||choices.length()==0)throw new IOException("API вернул пустой ответ");
   JSONObject message=choices.getJSONObject(0).optJSONObject("message");
   String answer=message==null?"":message.optString("content","").trim();
   if(answer.isEmpty()){
    Object content=message==null?null:message.opt("content");
    if(content instanceof JSONArray){
     StringBuilder parts=new StringBuilder();JSONArray arr=(JSONArray)content;
     for(int i=0;i<arr.length();i++){JSONObject part=arr.optJSONObject(i);if(part!=null)parts.append(part.optString("text",""));}
     answer=parts.toString().trim();
    }
   }
   if(answer.isEmpty())throw new IOException("API не вернул текст ответа");
   return answer;
  }finally{c.disconnect();}
 }
}
