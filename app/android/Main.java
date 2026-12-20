package ai.savi4;
import android.app.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.security.MessageDigest;
import org.json.*;

public class Main extends Activity {
 static { System.loadLibrary("savi"); }
 native int[] render(String file,String prompt,int w,int h,int steps,int seed,int[] init);
 native int tick(boolean cancel);
 static final String URL="https://huggingface.co/stable-diffusion-v1-5/stable-diffusion-v1-5/";
 static final String HASH="6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa";
 File model,selected;
 SharedPreferences prefs;
 LinearLayout box;
 ScrollView scroll;
 TextView status;
 EditText prompt,steps,seed;
 ProgressBar bar;
 boolean ru,pro,busy;
 ArrayList<JSONObject> catalog=new ArrayList<>();
 File local(JSONObject m){if(!engine(m))return new File(getFilesDir(),m.optString("sha")+".weights");return new File(getFilesDir(),m.optInt("id")==18?"sd15.safetensors":m.optInt("id")+".safetensors");}
 JSONObject active;
 String name(){return active.optString("name");}
 String gb(long bytes){if(bytes<100000000L)return String.format(Locale.US,"%.1f MB",bytes/1e6);return String.format(Locale.US,"%.2f GB",bytes/1e9);}
 String frame="Auto",format="Auto";
 boolean aiEdit;
 Uri photo;
 Bitmap preview;
 int iw,ih;
 void select(JSONObject m){active=m;model=local(m);prefs.edit().putInt("active",m.optInt("id")).apply();}
 GradientDrawable tile(int color,int r){GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(r));d.setColor(color);return d;}
 LinearLayout row(){LinearLayout v=new LinearLayout(this);add(v);return v;}
 void chip(LinearLayout v,String title,boolean on,Runnable tap){
   Button b=new Button(this);b.setAllCaps(false);b.setTextSize(13);b.setText(title);b.setPadding(0,0,0,0);b.setMinWidth(0);
   b.setTextColor(on?0xff171329:0xffd8d6f0);b.setBackground(tile(on?0xffc6b2ff:0xff30313c,14));
   b.setOnClickListener(x->{if(!busy)tap.run();});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.setMargins(dp(2),0,dp(2),0);v.addView(b,lp);
 }
 void options(String[] names,boolean ratio){
   LinearLayout line=row();for(String key:names)chip(line,key,(ratio?frame:format).equals(key),()->{if(ratio)frame=key;else format=key;int pos=scroll.getScrollY();show(0);scroll.post(()->scroll.scrollTo(0,pos));});
 }
 
 volatile boolean cancel,taskPause;
 int page;
 JSONArray chats=new JSONArray();
 String chatId=null;
 Bitmap attachment;
 String attachmentOwner="",inputDraft="",draftOwner="";
 boolean hasAttachment(){return attachment!=null&&attachmentOwner.equals(chatId);}
 void openPhoto(int code){
   startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),code);
 }
 void editInChat(JSONObject m){
   if(!hasAttachment())return;
   String op=m.optString("prompt",""),ext=m.optString("format","PNG"),owner=chatId;
   Bitmap src=attachment;
   runTask(()->saveMedia(src,op,false,owner,ext));
 }
 void chatResult(JSONObject msg){
   String file=msg.optString("file","");
   if(!file.matches("[0-9]+[.](png|jpg|bmp|webp|gif|mp4|pdf)"))return;
   File result=new File(getFilesDir(),file);if(!result.isFile())return;
   String ext=file.substring(file.lastIndexOf('.')+1);
   ImageView im=new ImageView(this);im.setAdjustViewBounds(true);
   BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=4;
   im.setImageBitmap(BitmapFactory.decodeFile(result.getPath()+(ext.equals("png")?"":".thumb"),opt));
   im.setMaxHeight(dp(260));add(im);
   btn(t("Сохранить ","Export ")+ext.toUpperCase(),()->{selected=result;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(Media.mime(ext)).putExtra(Intent.EXTRA_TITLE,result.getName()),2);});
 }
 String t(String a,String b){return ru?a:b;}
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 void add(View v){
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
   p.bottomMargin=dp(10);box.addView(v,p);
 }
 TextView label(String s,int size){
   TextView v=new TextView(this);v.setText(s);v.setTextSize(size);
   v.setTextColor(size>=20?0xfffaf8ff:0xffbbbad1);add(v);return v;
 }
 void button(String s,Runnable action,boolean main){
   Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(16);
   b.setTextColor(main?0xffffffff:0xffeeeaff);
   GradientDrawable d=new GradientDrawable();d.setColor(main?0xff6954b5:0xff25253b);d.setCornerRadius(dp(15));
   b.setBackground(d);b.setOnClickListener(v->{if(!busy)action.run();});add(b);
 }
 void btn(String s,Runnable r){button(s,r,false);}
 EditText input(String hint,String value){
   EditText e=new EditText(this);e.setHint(hint);e.setText(value);e.setTextSize(16);e.setBackground(tile(0xff2e303a,16));e.setPadding(dp(15),dp(12),dp(15),dp(12));add(e);return e;
 }
 public void onCreate(Bundle b){
   super.onCreate(b);prefs=getSharedPreferences("local",0);
   ru=prefs.getBoolean("ru",true);pro=prefs.getBoolean("pro",false);
   try(BufferedReader rd=new BufferedReader(new InputStreamReader(getAssets().open("catalog.json")))){
    StringBuilder raw=new StringBuilder();String line;while((line=rd.readLine())!=null)raw.append(line);
    JSONArray arr=new JSONObject(raw.toString()).getJSONArray("models");
    for(int i=0;i<arr.length();i++)if(arr.getJSONObject(i).has("url"))catalog.add(arr.getJSONObject(i));
    for(String k:prefs.getAll().keySet())if(k.startsWith("extra_"))catalog.add(new JSONObject(prefs.getString(k,"")));
    catalog.sort((x,y)->Boolean.compare(usable(y),usable(x)));
    Collections.sort(catalog,(x,y)->Boolean.compare(y.has("url"),x.has("url")));
    for(JSONObject m:catalog)if(engine(m)&&m.optInt("id")==prefs.getInt("active",18))select(m);
    if(active==null)select(catalog.get(0));
   }catch(Exception ex){throw new RuntimeException(ex);}
   new File(getFilesDir(),"import.part").delete();
   chats=loadChats();chatId=prefs.getString("chat_active",null);
   scroll=new ScrollView(this);scroll.setBackgroundColor(0xff1c1c1c);
   scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
   box=new LinearLayout(this);box.setOrientation(1);int p=dp(20);box.setPadding(p,p,p,p);
   scroll.addView(box);setContentView(scroll);show(7);
 }
 void remember(){
   if(prompt!=null)prefs.edit().putString("draft",prompt.getText().toString()).apply();
 }
 protected void onPause(){remember();super.onPause();}
 void show(int n){
   if(n==0)prefs.edit().putBoolean("guided",true).apply();
   remember();prompt=null;page=n;box.removeAllViews();scroll.scrollTo(0,0);
   LinearLayout header=row();
   header.setGravity(Gravity.CENTER_VERTICAL);
   ImageView mark=new ImageView(this);mark.setBackground(tile(0xffADA0FF,10));mark.setClipToOutline(true);mark.setImageResource(R.drawable.brand);mark.setScaleType(ImageView.ScaleType.FIT_XY);header.addView(mark,dp(38),dp(38));
   TextView logo=new TextView(this);logo.setPadding(dp(10),0,0,0);logo.setText("MEILIS Photo Agent AI");logo.setTextSize(19);logo.setMaxLines(2);logo.setTypeface(Typeface.DEFAULT_BOLD);logo.setTextColor(0xffefebff);header.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
   Button menu=new Button(this);menu.setText("☰");menu.setTextSize(21);menu.setBackgroundColor(0);menu.setContentDescription(t("Меню","Menu"));header.addView(menu,dp(48),dp(42));
   menu.setOnClickListener(v->{if(!busy)new AlertDialog.Builder(this).setItems(new String[]{t("Чаты","Chats"),t("Студия","Studio"),t("Модели","Models"),t("Файлы","Files"),t("Настройки","Settings"),pro?t("Простой режим","Simple mode"):"MEILIS Photo Agent AI PRO",t("Быстрый старт","Quick start"),t("Что умеет","What it can do")},(d,i)->{if(i==0)chatsMenu();else if(i==1)show(0);else if(i==2)show(1);else if(i==3)show(2);else if(i==4)show(3);else if(i==5){pro=!pro;prefs.edit().putBoolean("pro",pro).apply();show(0);}else if(i==6)show(4);else if(i==7)show(6);}).show();});
   if((n!=0&&n!=4&&n!=5&&n!=6&&n!=7)||pro){
    LinearLayout nav=row();
    chip(nav,t("Студия","Studio"),n==0,()->show(0));
    chip(nav,t("Модели","Models"),n==1,()->show(1));
    chip(nav,t("Файлы","Files"),n==2,()->show(2));
    chip(nav,t("Настройки","Settings"),n==3,()->show(3));
   }
   status=label("",15);bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
   add(bar);bar.setVisibility(8);
   Button stop=new Button(this);stop.setText(t("Отменить","Cancel"));stop.setOnClickListener(v->{cancel=true;tick(true);Language.stop();});add(stop);stop.setVisibility(8);bar.setTag(stop);
   if(n==4){setup();return;}
   if(n==5){show(7);return;}
   if(n==6){capabilities();return;}
   if(n==7){chatScreen();return;}
   if(n==3){settings();return;}
   if(n==1){models();return;}
   if(n==2){history();return;}
   status.setText(!pro?t("Простой режим","Simple mode"):(pro?"PRO":"MEILIS Photo Agent AI")+"    /    "+name()+"   •   "+(model.exists()?t("готово","ready"):t("нужны веса","weights required")));
   if(preview!=null){ImageView im=new ImageView(this);im.setImageBitmap(preview);im.setScaleType(ImageView.ScaleType.FIT_CENTER);add(im);im.getLayoutParams().height=dp(155);}
   else if(!pro){
     try(InputStream stream=getAssets().open("reference.png")){
       Bitmap ref=BitmapFactory.decodeStream(stream);
       ImageView art=new ImageView(this);art.setImageBitmap(Bitmap.createBitmap(ref,129,169,692,922));
       art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(tile(0xff1c1c1c,18));art.setClipToOutline(true);add(art);
       int h=getResources().getDisplayMetrics().heightPixels;
       art.getLayoutParams().height=Math.max(dp(190),Math.min((int)((getResources().getDisplayMetrics().widthPixels-dp(40))*1.333),h-dp(420)));
     }catch(IOException absent){
       ImageView art=new ImageView(this);art.setBackgroundResource(R.drawable.spectrum);art.setImageResource(R.drawable.meilis);art.setScaleType(ImageView.ScaleType.FIT_CENTER);art.setPadding(0,dp(22),0,dp(22));add(art);art.getLayoutParams().height=dp(210);
     }
   }
   if(pro)label(t("Что будем создавать?","What shall we create?"),20);
   prompt=input(photo==null||aiEdit?t("Что будем создавать?\nВведите команду…","What shall we create?\nEnter a command…"):t("Например, ч/б, приближение, GIF","Try monochrome, zoom, GIF"),prefs.getString("draft",""));prompt.setMinLines(2);prompt.setGravity(Gravity.TOP);
   LinearLayout actions=row();
   chip(actions,t("Камера","Camera"),false,()->{
     try{startActivityForResult(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE),5);}catch(Exception e){status.setText(t("Камера недоступна","Camera unavailable"));}
   });
   chip(actions,photo==null?t("＋  Фото","+ Photo"):iw+" × "+ih+"  ×",false,()->{
     if(photo!=null){photo=null;aiEdit=false;preview=null;show(0);}else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),3);
   });
   chip(actions,t("Голос","Voice"),false,()->{
     try{startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,"free_form").putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true),6);}catch(Exception e){status.setText(t("Нет системного распознавания","Speech recognition unavailable"));}
   });
   if(!pro&&preview==null){
     if(best("",true)==null&&brain()!=null){
       button(t("Обсудить с агентом","Ask the agent"),()->show(5),true);
       btn(t("Создать изображение","Create image"),this::generate);
     }else button(t("Создать","Create"),this::generate,true);
   }
   LinearLayout quick=row();
   chip(quick,t("Чаты","Chats"),true,()->chatsMenu());
   chip(quick,t("Модели","Models"),false,()->show(1));
   chip(quick,pro?t("Простой","Simple"):"PRO",false,()->{pro=!pro;prefs.edit().putBoolean("pro",pro).apply();show(0);});
   chip(quick,t("Настройки","Settings"),false,()->show(3));
   JSONObject recommended=best(prompt.getText().toString(),true);
   if(recommended!=null){
     btn((prefs.getBoolean("fixed",false)||pro?t("Вручную","Manual"):t("Авто","Auto"))+"  •  "+recommended.optString("name"),this::choosePhoto);
   }
   options(new String[]{"Auto","1:1","4:5","9:16","16:9"},true);
   options(new String[]{"Auto","PNG","JPG","WEBP","BMP","PDF","GIF","MP4"},false);
   if(photo!=null){
     LinearLayout mode=row();
     chip(mode,t("Обработка","Edit"),!aiEdit,()->{aiEdit=false;show(0);});
     chip(mode,t("ИИ по фото","AI from photo"),aiEdit,()->{aiEdit=true;show(0);});
   }
   if(photo!=null)btn(t("Убрать фон портрета • PNG","Remove portrait background • PNG"),()->cutout(preview));
   if(photo!=null&&aiEdit)label(t("Сила изменения 55%","Strength 55%"),14);
   if(photo!=null&&!aiEdit)label(t("Фото • кадрирование по центру, ч/б, приближение. Без нейросети.","Photo • center crop, monochrome, zoom. No AI editing."),14);
   if(pro)label("CPU    /    Euler    /    "+name(),15);
   if(pro){
     label(t("Шаги  •  4–40","Steps  •  4–40"),15);steps=input("20","20");
     seed=input(t("Seed  •  пусто = случайный","Seed  •  blank = random"),"");
   }
   if(pro||preview!=null)button(t("Создать","Create"),this::generate,true);

 }
 JSONObject byId(int id){for(JSONObject m:catalog)if(m.optInt("id")==id)return m;throw new IllegalStateException();}
 boolean language(JSONObject m){return "language".equals(m.optString("status"));}
 boolean usable(JSONObject m){return m.optInt("id")==78||language(m)||engine(m);}
 JSONObject brain(){for(JSONObject m:catalog)if(language(m)&&installed(m))return m;return null;}
 JSONObject best(String input,boolean onlyInstalled){
   int id=Agent.choose(input);
   if(onlyInstalled&&installed(active)&&(pro||prefs.getBoolean("fixed",false)||id==18))return active;
   for(int candidate:new int[]{id,18,31,34}){
     JSONObject m=byId(candidate);
     if(!onlyInstalled||installed(m))return m;
   }
   return null;
 }
 String purpose(JSONObject m){
   switch(m.optInt("id")){
    case 78:return t("Встроенная MODNet. Выберите портрет человека, получите прозрачный PNG. Для предметов результат не гарантирован.","Built-in MODNet. Use a portrait to create a transparent PNG. Not intended for arbitrary objects.");
    case 18:return t("Универсальный генератор. Начните с него для предметов, пейзажей и разных стилей. Можно заменить любой из двух альтернатив.","General generator for objects, landscapes and varied styles. Either alternative can replace it.");
    case 31:return t("Realistic Vision 5.1 • фотореализм, портреты, естественный свет. Самостоятельная альтернатива SD 1.5.","Realistic Vision 5.1 • realistic portraits and natural light. An alternative to SD 1.5.");
    case 34:return t("DreamShaper 8 • иллюстрации, персонажи и фэнтези. Отдельно скачивать SD 1.5 не нужно.","DreamShaper 8 • illustration, characters and fantasy. No separate SD 1.5 download required.");
    case 143:return t("Читает короткие команды, предлагает описание сцены и переводит его для генератора. Работает с текстом, фотографии не анализирует.","Understands short commands, drafts scenes and translates prompts. Text only, no photo analysis.");
    default:
     String what=ru?m.optString("what",m.optString("description",m.optString("name"))):m.optString("whatEn",m.optString("description",m.optString("name")));
     return what+"\n\n"+ModelGuide.need(m.optInt("id"),m.optString("status"),ru);
   }
 }
 void explain(JSONObject m){
   String body=purpose(m)+"\n\n"+(installed(m)?t("На устройстве","On device"):t("Размер","Size"))+" • "+gb(m.optLong("size"))+"\n"+title(m)+"\n"+Uri.parse(m.optString("url")).getPathSegments().get(0);
   new AlertDialog.Builder(this).setTitle(m.optString("name")).setMessage(body).setPositiveButton("OK",null).setNeutralButton(t("Условия","Terms"),(d,i)->browse(m.optString("url").split("/resolve/")[0])).show();
 }
 void note(String text){
   TextView v=label(text,15);v.setPadding(dp(14),dp(12),dp(14),dp(12));v.setBackground(tile(0xff2c293b,16));v.setTextColor(0xffeeeafa);
 }
 void enterStudio(){prefs.edit().putBoolean("guided",true).apply();show(0);}
 void choosePhoto(){
   ArrayList<JSONObject> choices=new ArrayList<>();ArrayList<String> names=new ArrayList<>();names.add(t("Подбирать по задаче","Auto by task"));
   for(JSONObject m:catalog)if(engine(m)&&installed(m)){choices.add(m);names.add(m.optString("name"));}
   new AlertDialog.Builder(this).setTitle(t("Выбор генератора","Generator")).setItems(names.toArray(new String[0]),(d,i)->{
     if(i>0)select(choices.get(i-1));else{pro=false;prefs.edit().putBoolean("pro",false).apply();}
     prefs.edit().putBoolean("fixed",i>0).apply();show(0);
   }).show();
 }
 void setup(){
   JSONObject llm=brain(),img=best(prefs.getString("draft",""),true);
   JSONObject pick=img==null?byId(prefs.getInt("pickPhoto",18)):img;
   JSONObject base=byId(143);
   status.setText(t("Первый запуск   /   Свободно ","Get started   /   Free ")+gb(getFilesDir().getUsableSpace()));
   label(t("С чего начнём?","Where shall we start?"),25).setTypeface(Typeface.DEFAULT_BOLD);
   label(t("Я проверил установленные модели. Для работы на русском и создания фото достаточно двух файлов.","I checked your models. One language model and one generator cover Russian prompts and images."),15);
   label(t("01    Помощник","01    Assistant"),19);
   note((llm==null?"Qwen3 0.6B  ·  "+gb(base.optLong("size")):"✓  "+llm.optString("name"))+"\n"+purpose(base));
   if(llm==null)btn(t("Только помощник","Assistant only"),()->confirm(Collections.singletonList(base)));
   else btn(t("Спросить помощника","Ask assistant"),()->show(5));
   label(t("02    Генератор фото","02    Image generator"),19);
   if(img==null){
     LinearLayout styles=row();
     for(int id:new int[]{18,31,34})chip(styles,id==18?t("Универсал","General"):id==31?t("Реализм","Realistic"):t("Рисунок","Artwork"),pick.optInt("id")==id,()->{prefs.edit().putInt("pickPhoto",id).apply();show(4);});
   }
   note((img!=null?"✓  ":"")+pick.optString("name")+"  ·  "+gb(pick.optLong("size"))+"\n"+purpose(pick));
   ArrayList<JSONObject> list=new ArrayList<>();if(llm==null)list.add(base);if(img==null)list.add(pick);
   long bytes=0;for(JSONObject item:list)bytes+=item.optLong("size");
   if(!list.isEmpty())button(t("Скачать недостающее • ","Download missing • ")+gb(bytes),()->confirm(list),true);
   else button(t("Перейти к созданию","Open studio"),this::enterStudio,true);
   if(img==null&&llm==null)btn(t("Только генератор • ","Generator only • ")+gb(pick.optLong("size")),()->confirm(Collections.singletonList(pick)));
   if(!list.isEmpty())btn(t("В студию без загрузок","Studio without downloads"),this::enterStudio);
   label(t("Уже можно обрезать фото, сделать ч/б или сепию, отразить и повернуть. Экспорт: PNG, JPG, WebP, BMP, PDF, GIF и MP4. Выбор папок — в настройках.","Crop, monochrome, sepia, flip and rotate are ready. Export: PNG, JPG, WebP, BMP, PDF, GIF and MP4. Choose folders in Settings."),14);
 }
 JSONArray loadChats(){
   try{String raw=prefs.getString("chats","");if(!raw.isEmpty()){JSONArray a=new JSONArray(raw);if(a.length()>0)return a;}}catch(Exception ignored){}
   JSONArray a=new JSONArray();
   String q0=prefs.getString("question",""),a0=prefs.getString("answer","");
   if(!a0.isEmpty()){
     try{
       JSONObject c=new JSONObject();c.put("id","legacy");c.put("created",System.currentTimeMillis());
       c.put("title",q0.isEmpty()?t("Прошлый диалог","Previous chat"):cut(q0,44));
       JSONArray mm=new JSONArray();
       if(!q0.isEmpty())mm.put(new JSONObject().put("role","user").put("text",q0));
       mm.put(new JSONObject().put("role","assistant").put("text",a0).put("kind","qwen"));
       c.put("messages",mm);a.put(c);
       prefs.edit().remove("question").remove("answer").apply();
     }catch(Exception ignored){}
   }
   return a;
 }
 void saveChats(){prefs.edit().putString("chats",chats.toString()).putString("chat_active",chatId==null?"":chatId).apply();}
 String cut(String s,int n){s=s==null?"":s.replaceAll("\\s+"," ").trim();return s.length()<=n?s:s.substring(0,n-1)+"…";}
 JSONObject findChat(String id){if(id==null)return null;for(int i=0;i<chats.length();i++){JSONObject c=chats.optJSONObject(i);if(c!=null&&id.equals(c.optString("id")))return c;}return null;}
 JSONObject newChat(){
   try{
     JSONObject c=new JSONObject();c.put("id","c"+System.currentTimeMillis()+(int)(Math.random()*1000));c.put("created",System.currentTimeMillis());
     c.put("title",t("Новый чат","New chat"));c.put("messages",new JSONArray());chats.put(c);chatId=c.optString("id");saveChats();return c;
   }catch(Exception e){throw new RuntimeException(e);}
 }
 void removeChat(String id){for(int i=0;i<chats.length();i++){JSONObject c=chats.optJSONObject(i);if(c!=null&&id.equals(c.optString("id"))){chats.remove(i);break;}}if(id.equals(chatId))chatId=null;saveChats();}
 boolean apiReady(){return !prefs.getString("api_url","").trim().isEmpty()&&!prefs.getString("api_model","").trim().isEmpty();}
 ChatPlanner.Context chatContext(){
   ChatPlanner.Context c=new ChatPlanner.Context();
   c.ru=ru;c.sd=installed(byId(18));c.rv=installed(byId(31));c.ds=installed(byId(34));c.qwen=brain()!=null;c.api=apiReady();c.hasPhoto=hasAttachment();c.apiModel=prefs.getString("api_model","");
   return c;
 }
 void apiDialog(){
   LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setPadding(dp(20),dp(8),dp(20),0);
   TextView hint=new TextView(this);hint.setText(t("OpenAI-совместимый сервис. Примеры: https://api.openai.com/v1 · https://openrouter.ai/api/v1 · https://api.deepseek.com/v1. Нужен https. Ключ хранится только в приватных настройках приложения; сообщения чата уходят на указанный сервер.","OpenAI-compatible service. Examples: https://api.openai.com/v1 · https://openrouter.ai/api/v1 · https://api.deepseek.com/v1. HTTPS required. The key is kept only in app-private settings; chat messages are sent to the chosen server."));
   hint.setTextSize(13);hint.setTextColor(0xffbbbad1);v.addView(hint);
   TextView l1=new TextView(this);l1.setText(t("Адрес API","API address"));l1.setTextColor(0xffe7dcff);l1.setPadding(0,dp(10),0,dp(2));v.addView(l1);
   EditText u=new EditText(this);u.setHint("https://api.openai.com/v1");u.setText(prefs.getString("api_url",""));u.setTextSize(15);u.setTextColor(0xfffaf8ff);u.setBackground(tile(0xff2e303a,12));u.setPadding(dp(12),dp(10),dp(12),dp(10));u.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);v.addView(u,new LinearLayout.LayoutParams(-1,-2));
   TextView l2=new TextView(this);l2.setText(t("Модель","Model"));l2.setTextColor(0xffe7dcff);l2.setPadding(0,dp(10),0,dp(2));v.addView(l2);
   EditText m=new EditText(this);m.setHint("gpt-4o-mini / deepseek-chat / openai/gpt-4o-mini");m.setText(prefs.getString("api_model",""));m.setTextSize(15);m.setTextColor(0xfffaf8ff);m.setBackground(tile(0xff2e303a,12));m.setPadding(dp(12),dp(10),dp(12),dp(10));v.addView(m,new LinearLayout.LayoutParams(-1,-2));
   TextView l3=new TextView(this);l3.setText(t("Ключ API  (необязателен для локального сервера)","API key  (optional for a local server)"));l3.setTextColor(0xffe7dcff);l3.setPadding(0,dp(10),0,dp(2));v.addView(l3);
   EditText k=new EditText(this);k.setHint("sk-…");k.setText(prefs.getString("api_key",""));k.setTextSize(15);k.setTextColor(0xfffaf8ff);k.setBackground(tile(0xff2e303a,12));k.setPadding(dp(12),dp(10),dp(12),dp(10));k.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);v.addView(k,new LinearLayout.LayoutParams(-1,-2));
   new AlertDialog.Builder(this).setTitle(t("API для чата","Chat API")).setView(v)
     .setPositiveButton(t("Сохранить","Save"),(d,i)->{prefs.edit().putString("api_url",u.getText().toString().trim()).putString("api_model",m.getText().toString().trim()).putString("api_key",k.getText().toString().trim()).apply();show(page);})
     .setNeutralButton(t("Отключить","Disable"),(d,i)->{prefs.edit().remove("api_url").remove("api_model").remove("api_key").apply();show(page);})
     .setNegativeButton(android.R.string.cancel,null).show();
 }
 void chatsMenu(){
   final AlertDialog[] dlg=new AlertDialog[1];
   ScrollView sv=new ScrollView(this);
   LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);int p=dp(18);v.setPadding(p,dp(8),p,dp(8));
   Button nw=new Button(this);nw.setAllCaps(false);nw.setText(t("＋ Новый чат","＋ New chat"));nw.setTextSize(15);nw.setTextColor(0xffffffff);nw.setBackground(tile(0xff6954b5,12));
   nw.setOnClickListener(x->{if(dlg[0]!=null)dlg[0].dismiss();newChat();show(7);});
   v.addView(nw,new LinearLayout.LayoutParams(-1,dp(48)));
   TextView hint=new TextView(this);hint.setText(t("Нажмите на название, чтобы открыть чат. ✎ — переименовать, ✕ — удалить.","Tap a name to open the chat. ✎ — rename, ✕ — delete."));
   hint.setTextSize(12);hint.setTextColor(0xff9fa0b8);hint.setPadding(dp(2),dp(8),dp(2),dp(4));v.addView(hint);
   for(int i=chats.length()-1;i>=0;i--){
     JSONObject c=chats.optJSONObject(i);if(c==null)continue;
     final String cid=c.optString("id");final JSONObject fc=c;
     String title=c.optString("title",t("Новый чат","New chat"));
     boolean cur=cid.equals(chatId);
     LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(0,dp(5),0,0);
     Button open=new Button(this);open.setText((cur?"● ":"")+title);open.setAllCaps(false);open.setTextSize(15);open.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
     open.setTextColor(0xffffffff);open.setBackground(tile(cur?0xff3d3560:0xff2c293b,12));open.setSingleLine(true);open.setEllipsize(android.text.TextUtils.TruncateAt.END);
     open.setOnClickListener(x->{dlg[0].dismiss();chatId=cid;prefs.edit().putString("chat_active",cid).apply();show(7);});
     row.addView(open,new LinearLayout.LayoutParams(0,dp(46),1));
     Button ren=new Button(this);ren.setText("✎");ren.setContentDescription(t("Переименовать чат","Rename chat"));ren.setTextColor(0xffc6b2ff);ren.setTextSize(18);ren.setBackground(tile(0xff2c293b,12));
     ren.setOnClickListener(x->{dlg[0].dismiss();renameChat(fc);});
     LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(48),dp(46));rp.leftMargin=dp(4);row.addView(ren,rp);
     Button del=new Button(this);del.setText("✕");del.setContentDescription(t("Удалить чат","Delete chat"));del.setTextColor(0xffffb3b3);del.setTextSize(15);del.setBackground(tile(0xff2c293b,12));
     del.setOnClickListener(x->{dlg[0].dismiss();deleteChatConfirm(fc);});
     LinearLayout.LayoutParams dp1=new LinearLayout.LayoutParams(dp(48),dp(46));dp1.leftMargin=dp(4);row.addView(del,dp1);
     v.addView(row);
   }
   if(chats.length()==0)hint.setText(t("Чатов пока нет. Нажмите «＋ Новый чат».","No chats yet. Tap “＋ New chat”."));
   sv.addView(v);
   AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(t("Чаты","Chats")).setView(sv).setNegativeButton(t("Закрыть","Close"),null);
   dlg[0]=b.create();dlg[0].show();
 }
 void renameChat(JSONObject c){
   EditText e=new EditText(this);e.setText(c.optString("title",""));e.setSelectAllOnFocus(true);e.setTextSize(16);e.setTextColor(0xfffaf8ff);
   e.setBackground(tile(0xff2e303a,12));e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setSingleLine(true);
   LinearLayout v=new LinearLayout(this);v.setPadding(dp(20),dp(8),dp(20),0);v.addView(e,new LinearLayout.LayoutParams(-1,-2));
   new AlertDialog.Builder(this).setTitle(t("Переименовать чат","Rename chat")).setView(v)
     .setPositiveButton(t("Сохранить","Save"),(d,i)->{String nm=e.getText().toString().trim();if(nm.isEmpty())nm=t("Новый чат","New chat");try{c.put("title",cut(nm,60));}catch(Exception ignored){}saveChats();show(page);})
     .setNegativeButton(android.R.string.cancel,null).show();
 }
 void deleteChatConfirm(JSONObject c){
   final String cid=c.optString("id");String title=c.optString("title",t("Новый чат","New chat"));
   new AlertDialog.Builder(this).setTitle(t("Удалить чат?","Delete chat?")).setMessage(title)
     .setPositiveButton(t("Удалить","Delete"),(d,x)->{removeChat(cid);if(page==7)show(7);else show(page);})
     .setNegativeButton(android.R.string.cancel,null).show();
 }
 void chatBubble(String text,boolean me){
   if(text==null||text.isEmpty())return;
   LinearLayout holder=new LinearLayout(this);holder.setOrientation(LinearLayout.VERTICAL);holder.setGravity(me?Gravity.END:Gravity.START);
   TextView who=new TextView(this);who.setText(me?t("Вы","You"):"MEILIS Photo Agent AI");who.setTextSize(11);who.setTextColor(0xff8f8da4);who.setPadding(dp(4),0,dp(4),dp(2));holder.addView(who);
   TextView v=new TextView(this);v.setText(text);v.setTextSize(15);v.setTextIsSelectable(true);v.setTextColor(me?0xff171329:0xfff2eefe);
   v.setPadding(dp(14),dp(10),dp(14),dp(10));v.setBackground(tile(me?0xffc6b2ff:0xff2c293b,16));v.setLineSpacing(0,1.12f);
   v.setMaxWidth((int)(getResources().getDisplayMetrics().widthPixels-2*dp(62)));
   holder.addView(v);add(holder);
 }
 void cutoutMenu(){
   ArrayList<String> items=new ArrayList<>();
   boolean hasCover=false;
   try{hasCover=Arrays.asList(getAssets().list("")).contains("reference.png");}catch(IOException ignored){}
   final boolean demo=hasCover;
   items.add(t("Выбрать портрет","Choose portrait"));if(demo)items.add(t("Попробовать на обложке","Try the cover"));
   if(preview!=null)items.add(t("Обработать открытое фото","Use current photo"));
   new AlertDialog.Builder(this).setTitle(t("Удалить фон • MODNet","Remove background • MODNet")).setItems(items.toArray(new String[0]),(d,i)->{
     if(i==0)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),8);
     else if(i==1&&demo){
       try(InputStream in=getAssets().open("reference.png")){
         Bitmap ref=BitmapFactory.decodeStream(in);cutout(Bitmap.createBitmap(ref,129,169,692,922));
       }catch(Exception e){status.setText(e.toString());}
     }else cutout(preview);
   }).show();
 }
 void cutout(Bitmap src){
   String owner=page==7?chatId:null;
   runTask(()->{
     if(src.getWidth()<32||src.getHeight()<32)throw new IOException(t("Нужен снимок крупнее 32 пикселей","Photo too small"));
     byte[] weights=new byte[(int)byId(78).optLong("size")];
     try(DataInputStream in=new DataInputStream(getAssets().open("modnet.onnx"))){in.readFully(weights);}
     if(cancel)return "";
     Bitmap result=Portrait.cut(src,weights);
     if(cancel)return "";
     return saveMedia(result,t("Портрет без фона • MODNet","Portrait cutout • MODNet"),true,owner,"PNG");
   });
 }
 String chatActionLabel(String code,JSONObject msg){
   if("cutout".equals(code))return t("Убрать фон → PNG","Remove background → PNG");
   if(code.startsWith("download:")){try{JSONObject mm=byId(Integer.parseInt(code.substring(9)));if(installed(mm))return "";return "↓ "+t("Скачать","Download")+" "+mm.optString("name")+" · "+gb(mm.optLong("size"));}catch(Exception e){return "";}}
   if("studio".equals(code))return "edit".equals(msg.optString("mode"))?t("Открыть студию: ИИ по фото →","Open studio: AI from photo →"):t("Открыть студию →","Open studio →");
   if("capabilities".equals(code))return t("Что умеет MEILIS Photo Agent AI →","What MEILIS Photo Agent AI can do →");
   if("api_settings".equals(code))return t("Подключить API…","Configure API…");
   if(code.startsWith("models"))return t("Модели →","Models →");
   return "";
 }
 void chatActions(JSONObject m){
   if("local".equals(m.optString("mode"))&&hasAttachment())button(t("Создать из вложения • ","Create from attachment • ")+m.optString("format","PNG"),()->editInChat(m),true);
   JSONArray a=m.optJSONArray("actions");if(a==null)return;
   for(int i=0;i<a.length();i++){
     final String code=a.optString(i,"");String label=chatActionLabel(code,m);if(label.isEmpty())continue;
     btn(label,()->doChatAction(code,m));
   }
 }
 void doChatAction(String code,JSONObject msg){
   if("cutout".equals(code)){if(hasAttachment())cutout(attachment);else cutoutMenu();return;}
   if("studio".equals(code)){
     String p=msg.optString("prompt",""),mode=msg.optString("mode",""),fmt=msg.optString("format","");
     if(!fmt.isEmpty())format=fmt;
     if(hasAttachment()&&!"draw".equals(mode)){preview=attachment;photo=Uri.EMPTY;iw=preview.getWidth();ih=preview.getHeight();}
     if("draw".equals(mode)){photo=null;preview=null;aiEdit=false;}
     else if("edit".equals(mode))aiEdit=true;
     else aiEdit=false;
     prefs.edit().putString("draft",p).apply();enterStudio();
   }else if(code.startsWith("download:")){
     try{confirm(Collections.singletonList(byId(Integer.parseInt(code.substring(9)))));}catch(Exception e){status.setText(code);}
   }else if("capabilities".equals(code))show(6);
   else if("api_settings".equals(code))apiDialog();
   else if(code.startsWith("models")){if(code.contains("photo"))section="photo";show(1);}
 }
 String chatSystem(ChatPlanner.Context c){
   return t("Ты — MEILIS Photo Agent AI, встроенный помощник в Android-приложении для работы с фото. Отвечай кратко и по делу на языке пользователя. Ты знаешь состояние приложения из блока ниже. Не утверждай, что выполнил действие, которого не выполнял: вместо этого предложи конкретный следующий шаг и кнопку в приложении. Не выдумывай модели, цены и характеристики. Статус устройства:\n","You are MEILIS Photo Agent AI, the built-in assistant in an Android photo app. Answer briefly and to the point in the user's language. You know the app state from the block below. Never claim to have performed an action you did not perform: suggest the concrete next step and button instead. Do not invent models, prices or specs. Device status:\n")+ChatPlanner.status(c)+t("\n\nВ приложении есть: Студия (создать картинку или обработать фото), Модели (скачать одну из трёх моделей-генераторов), «Что умеет» (список возможностей), «API…» (настройки этого сервиса). Без загрузок работают обрезка, ч/б, сепия, зеркало, поворот, PNG/JPG/WebP/BMP/PDF и GIF/MP4-приближение из фото.","\n\nThe app has: Studio (create an image or edit a photo), Models (download one of the three generators), What it can do (capability list), API… (this service's settings). Crop, monochrome, sepia, mirror, rotate, PNG/JPG/WebP/BMP/PDF and zooming GIF/MP4 from a photo work with no downloads.");
 }
 String apiReply(JSONObject c,ChatPlanner.Context ctx)throws Exception{
   JSONArray ms=c.optJSONArray("messages");ArrayList<String[]> hist=new ArrayList<>();
   if(ms!=null)for(int i=Math.max(0,ms.length()-24);i<ms.length();i++){
     JSONObject mm=ms.optJSONObject(i);if(mm==null)continue;String role=mm.optString("role",""),text=mm.optString("text","");
     if(("user".equals(role)||"assistant".equals(role))&&!text.isEmpty())hist.add(new String[]{role,text});
   }
   return ApiClient.ask(prefs.getString("api_url",""),prefs.getString("api_key",""),prefs.getString("api_model",""),chatSystem(ctx),hist,600);
 }
 String qwenReply(JSONObject c,ChatPlanner.Context ctx,String q)throws Exception{
   JSONObject llm=brain();if(llm==null)return "";
   StringBuilder log=new StringBuilder();JSONArray ms=c.optJSONArray("messages");
   if(ms!=null)for(int i=Math.max(0,ms.length()-5);i<ms.length()-1;i++){
     JSONObject mm=ms.optJSONObject(i);if(mm==null)continue;String role=mm.optString("role",""),text=cut(mm.optString("text",""),350);
     if(text.isEmpty())continue;log.append("user".equals(role)?"Пользователь: ":"Помощник: ").append(text).append("\n");
   }
   String prompt=(ru?"Недавний диалог:\n":"Recent dialogue:\n")+log+(ru?"\nВопрос: ":"\nQuestion: ")+q;
   String ans=Language.ask(local(llm).getPath(),chatSystem(ctx),prompt,160);
   return ans==null?"":ans.trim();
 }
 String chatFallback(ChatPlanner.Context ctx){
   return t("Без языковой модели я понимаю только конкретные задачи по фото и приложению. Для свободного разговора нажмите «API…» или скачайте Qwen3 0.6B · 0.64 GB в «Быстром старте».\n\n","Without a language model I only understand concrete photo and app tasks. For open conversation press “API…” or download Qwen3 0.6B · 0.64 GB in Quick start.\n\n")+ChatPlanner.status(ctx)+t("\n\nПопробуйте: «Какую модель скачать?», «Сделай реалистичный портрет», «Как сделать GIF из фото?», «Убери фон».","\n\nTry: “which model should I download?”, “make a realistic portrait”, “how do I make a GIF from a photo?”, “remove the background”.");
 }
 void chatSend(String q){
   final String query=q==null?"":q.trim();if(query.isEmpty())return;
   JSONObject c=findChat(chatId);if(c==null)c=newChat();
   final String cid=chatId;inputDraft="";
   try{
     JSONArray ms=c.optJSONArray("messages");if(ms==null){ms=new JSONArray();c.put("messages",ms);}
     ms.put(new JSONObject().put("role","user").put("text",query));
     String title=c.optString("title","");
     if(title.isEmpty()||title.equals(t("Новый чат","New chat")))c.put("title",cut(query,44));
     saveChats();
   }catch(Exception e){status.setText(e.toString());return;}
   show(7);
   runTask(()->{
     try{
       ChatPlanner.Context ctx=chatContext();
       ChatPlanner.Reply r=ChatPlanner.plan(query,ctx);
       String answer=r.text,kind=r.kind==null?"guide":r.kind;
       if(answer==null||answer.isEmpty()){
         if(apiReady()){
           try{answer=apiReply(findChat(cid),ctx);kind="api";}
           catch(Exception ex){answer=t("API не ответил: ","API request failed: ")+ex.getMessage();kind="api_error";}
         }else if(brain()!=null){
           try{answer=qwenReply(findChat(cid),ctx,query);kind="qwen";}catch(Exception ex){answer="";}
           if(answer==null||answer.isEmpty()){answer=chatFallback(ctx);kind="guide";}
         }else answer=chatFallback(ctx);
       }
       JSONObject m=new JSONObject().put("role","assistant").put("text",answer).put("kind",kind);
       if(r.prompt!=null&&!r.prompt.isEmpty())m.put("prompt",r.prompt);
       if(r.format!=null&&!r.format.isEmpty())m.put("format",r.format);
       if(r.mode!=null&&!r.mode.isEmpty())m.put("mode",r.mode);
       if(!r.actions.isEmpty()){JSONArray aa=new JSONArray();for(String a:r.actions)aa.put(a);m.put("actions",aa);}
       if("api_error".equals(kind)){m.put("actions",new JSONArray().put("api_settings"));}
       JSONObject cc=findChat(cid);if(cc!=null){JSONArray mm=cc.optJSONArray("messages");mm.put(m);saveChats();}
       return t("Ответ готов","Reply ready");
     }catch(Exception ex){
       try{JSONObject cc=findChat(cid);if(cc!=null){JSONArray mm=cc.optJSONArray("messages");mm.put(new JSONObject().put("role","assistant").put("text",t("Ошибка: ","Error: ")+ex.getMessage()));saveChats();}}catch(Exception ignored){}
       throw ex;
     }
   });
 }
 void chatScreen(){
   JSONObject c=findChat(chatId);
   if(c==null){if(chats.length()>0){c=chats.optJSONObject(chats.length()-1);chatId=c.optString("id");}else c=newChat();}
   if(!hasAttachment())attachment=null;
   String title=c.optString("title",t("Новый чат","New chat"));
   status.setText(t("Чат   /   ","Chat   /   ")+title);
   LinearLayout top=row();
   chip(top,t("Чаты ▾","Chats ▾"),false,this::chatsMenu);
   chip(top,t("＋ Новый","＋ New"),false,()->{newChat();show(7);});
   chip(top,t("API…","API…"),false,this::apiDialog);
   chip(top,t("Студия","Studio"),false,()->show(0));
   TextView th=label(title,21);th.setTypeface(Typeface.DEFAULT_BOLD);
   JSONArray ms=c.optJSONArray("messages");if(ms==null){ms=new JSONArray();try{c.put("messages",ms);}catch(Exception ignored){}}
   final JSONObject fc=c;
   th.setOnClickListener(v->renameChat(fc));
   if(apiReady()||brain()!=null)label((apiReady()?t("API: ","API: ")+prefs.getString("api_model",""):"")+(brain()!=null?(apiReady()?"   •   ":""):"")+(brain()!=null?"Qwen3 0.6B "+t("локально","offline"):""),13);
   if(ms.length()==0)note(t("Напишите задачу: что нужно сделать, что загрузить или как обработать фото. Я отвечу пошагово и дам кнопки действий.","Write a task: what to make, what to download or how to process a photo. I will answer step by step and give action buttons."));
   for(int i=0;i<ms.length();i++){
     JSONObject m=ms.optJSONObject(i);if(m==null)continue;
     String role=m.optString("role",""),text=m.optString("text","");
     chatBubble(text,"user".equals(role));
     if("assistant".equals(role)){chatResult(m);chatActions(m);}
   }
   if(ms.length()==0)btn(t("Быстрый старт • что установить","Quick start • what to install"),()->show(4));
   if(hasAttachment()){
     ImageView im=new ImageView(this);im.setImageBitmap(attachment);im.setScaleType(ImageView.ScaleType.FIT_CENTER);add(im);im.getLayoutParams().height=dp(116);
     label(t("Фото обрабатывается на устройстве. В чат API отправляется только текст.","The photo stays on this device. Only chat text is sent to a configured API."),13);
   }
   EditText e=input(t("Напишите задачу…","Write a task…"),draftOwner.equals(chatId)?inputDraft:"");e.setMinLines(2);
   LinearLayout files=row();
   chip(files,hasAttachment()?attachment.getWidth()+" × "+attachment.getHeight()+"  ×":t("＋ Фото","+ Photo"),false,()->{
     draftOwner=chatId;inputDraft=e.getText().toString();
     if(hasAttachment()){attachment=null;show(7);}else openPhoto(9);
   });
   chip(files,t("Что умеет","Tools"),false,()->show(6));
   button(t("Отправить","Send"),()->{String q=e.getText().toString().trim();if(q.isEmpty()){e.setError(t("Введите сообщение","Enter a message"));return;}chatSend(q);},true);
   LinearLayout qq=row();
   String[] prompts=ru?new String[]{"Что скачать?","Сделай реалистичный портрет","Как сделать GIF из фото?","Убери фон"}:new String[]{"What to download?","Make a realistic portrait","How do I make a GIF from a photo?","Remove the background"};
   String[] labels=ru?new String[]{"Что скачать?","Портрет","GIF из фото","Убери фон"}:new String[]{"What to download?","Portrait","GIF from photo","Remove background"};
   if(hasAttachment()){
     prompts=ru?new String[]{"Ч/б 4:5 PNG","Зеркально JPG","GIF из фото","Убери фон"}:new String[]{"Monochrome 4:5 PNG","Mirror JPG","GIF from photo","Remove background"};
     labels=ru?new String[]{"Ч/б 4:5","Зеркало","GIF","Убери фон"}:new String[]{"B&W 4:5","Mirror","GIF","Cutout"};
   }
   for(int i=0;i<prompts.length;i++){final String qq1=prompts[i];chip(qq,labels[i],false,()->chatSend(qq1));}
   LinearLayout ends=row();
   chip(ends,t("Очистить диалог","Clear chat"),false,()->{try{fc.remove("messages");fc.put("messages",new JSONArray());}catch(Exception ignored){}saveChats();show(7);});
   chip(ends,t("Удалить чат","Delete chat"),false,()->new AlertDialog.Builder(this).setTitle(t("Удалить чат?","Delete chat?")).setMessage(title).setPositiveButton(t("Удалить","Delete"),(d,x)->{removeChat(chatId);show(5);}).setNegativeButton(android.R.string.cancel,null).show());
   scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
 }
 String section="photo";
 void models(){
   String[] keys={"photo","video","audio","3d","agent","all"};
   String[] labels={t("Фото","Photo"),t("Видео","Video"),t("Аудио","Audio"),"3D",t("Агент","Agent"),t("Все","All")};
   boolean has=catalog.stream().anyMatch(x->engine(x)&&installed(x));
   status.setText(t("Модели   /   ","Models   /   ")+(catalog.size()-1)+t(" загрузок + MODNet в комплекте"," downloads + built-in MODNet"));
   LinearLayout line=null;
   for(int i=0;i<keys.length;i++){
     if(i%3==0)line=row();String key=keys[i];
     chip(line,labels[i],section.equals(key),()->{section=key;show(1);});
   }
   String note;
   switch(section){
    case "photo":
      note=(has?t("✓ Модель уже есть. Остальные необязательны.","✓ Model installed. Others are optional."):t("Для генерации нужна одна модель. Для начала попробуйте Stable Diffusion 1.5.","Choose one model for generation. Start with Stable Diffusion 1.5."))+
      t("\nКадрирование, ч/б, сепия, поворот и экспорт работают без загрузок.","\nCrop, monochrome, sepia, rotate and export need no downloads.");break;
    case "video":note=t("Для GIF и MP4 из фото ничего скачивать не нужно. Генерация видео по тексту пока недоступна.","Photo to GIF or MP4 requires no downloads. Text to video is unavailable.");break;
    case "audio":note=t("Скачивать ничего не нужно. Генерация музыки и звука пока недоступна. Диктовка использует службу Android.","No downloads needed. Audio generation is unavailable. Dictation uses Android.");break;
    case "3d":note=t("Создание 3D пока недоступно. Эти веса можно пропустить.","3D generation is unavailable. Skip these files.");break;
    case "agent":note=brain()==null?t("Для коротких вопросов и перевода достаточно Qwen3 0.6B. Остальные языковые модели пока не подключены.","Only Qwen3 0.6B is enabled for questions and translation."):t("Qwen3 готова. Другие модели не нужны.","Qwen3 is ready. No additional downloads required.");break;
    default:note=t("Полный архив не нужен для работы студии. Скачивание весов не добавляет отсутствующий движок.","The complete archive is optional. Weights alone do not add engines.");
   }
   TextView hint=label(note,15);hint.setPadding(dp(13),dp(11),dp(13),dp(11));hint.setBackground(tile(0xff292636,15));hint.setTextColor(0xffe3dcff);
   if(section.equals("all")){
    ArrayList<JSONObject> ready=new ArrayList<>();long total=0;
    for(JSONObject m:catalog)if(!installed(m)){ready.add(m);total+=remaining(m);}
    if(total>0)btn(t("↓ Скачать все","↓ Download all")+"   ·   "+gb(total),()->confirm(ready));
   }
   EditText search=input(t("Поиск моделей","Search models"),"");
   LinearLayout filters=row();
   LinearLayout cards=new LinearLayout(this);cards.setOrientation(1);add(cards);
   final int[] filter={section.equals("photo")?1:0};
   Runnable refresh=()->{
    cards.removeAllViews();LinearLayout root=box;
    for(JSONObject m:catalog){
      if(!section.equals("all")&&!section.equals(m.optString("group")))continue;
      String n=m.optString("name");boolean ok=m.has("url"),installed=ok&&installed(m);
      if(filter[0]==1&&search.length()==0&&!engine(m)&&m.optInt("id")!=78||filter[0]==2&&!installed)continue;
      if(!(n+" "+m.optString("category")+" "+m.optString("description")+" "+m.optString("what")+" "+m.optString("whatEn")).toLowerCase(Locale.ROOT).contains(search.getText().toString().toLowerCase(Locale.ROOT)))continue;
      LinearLayout card=new LinearLayout(this);card.setOrientation(1);int p=dp(14);card.setPadding(p,p,p,0);card.setBackground(tile(0xff282831,20));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);cards.addView(card,lp);box=card;
      label(n,20).setTypeface(Typeface.DEFAULT_BOLD);
      label(gb(m.optLong("size"))+"   •   "+(m.optInt("id")==78?t("Встроена","Included"):language(m)?t("Помощник","Assistant"):engine(m)?t("Для студии • тест","Studio • test"):t("Только веса • нет движка","Weights only • no engine")),14);
      if(engine(m)){
        String use=m.optInt("id")==18?t("Базовая • универсальные изображения","Starter • general images"):m.optInt("id")==31?t("Альтернатива • реализм","Alternative • realism"):t("Альтернатива • иллюстрации","Alternative • illustration");
        label(use,14);
      }else label(language(m)?purpose(m):(ru?m.optString("what",m.optString("description",title(m))):m.optString("whatEn",m.optString("description",title(m)))),14);
      TextView details=label(t("Что умеет модель и что скачать?   ›","What it does and what to download   ›"),15);
      details.setTextColor(0xffc9b6ff);details.setPadding(0,dp(5),0,dp(8));details.setOnClickListener(v->{if(!busy)explain(m);});
      LinearLayout actions=row();
      if(ok){
        if(installed){
          if(language(m))chip(actions,t("Спросить","Ask"),true,()->show(5));
          if(engine(m))chip(actions,m==active&&prefs.getBoolean("fixed",false)?"✓ "+t("Выбрано","Selected"):t("Выбрать","Select"),true,()->{select(m);prefs.edit().putBoolean("fixed",true).apply();show(0);});
          if(m.optInt("id")==78)chip(actions,t("Убрать фон","Remove background"),true,this::cutoutMenu);else chip(actions,t("Удалить","Delete"),false,()->new AlertDialog.Builder(this).setMessage(t("Удалить ","Delete ")+n+"?").setPositiveButton("OK",(d,i)->{for(JSONObject item:parts(m))local(item).delete();show(1);}).setNegativeButton(android.R.string.cancel,null).show());
        }else{
          chip(actions,remaining(m)<m.optLong("size")?t("Продолжить","Resume"):t("↓ Скачать","↓ Download"),true,()->confirm(Collections.singletonList(m)));
          if(!m.has("parts"))chip(actions,t("Импорт","Import"),false,()->{pending=m;startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),1);});
        }
        chip(actions,t("Условия","Terms"),false,()->browse(m.optString("url").split("/resolve/")[0]));
      }
      if(!installed&&remaining(m)<m.optLong("size")){
         label(t("Осталось • ","Remaining • ")+gb(remaining(m)),13);
         btn(t("Удалить недокачанные части","Discard partial files"),()->new AlertDialog.Builder(this).setMessage(t("Удалить недокачанные части?","Discard partial files?")).setPositiveButton("OK",(d,i)->{for(JSONObject item:parts(m))partial(item).delete();show(1);}).setNegativeButton(android.R.string.cancel,null).show());
      }
      box=root;
    }
    if(cards.getChildCount()==0){box=cards;label(t("Ничего не найдено","No matches"),16);box=root;}
   };
   String[] names={t("Все","All"),t("Для студии","Studio"),t("На устройстве","Installed")};
   for(int i=0;i<3;i++){if(i==1&&!section.equals("photo")&&!section.equals("all")){View spacer=new View(this);filters.addView(spacer,0,0);continue;}int ix=i;chip(filters,names[i],i==filter[0],()->{filter[0]=ix;for(int j=0;j<3;j++){if(!(filters.getChildAt(j) instanceof Button))continue;Button b=(Button)filters.getChildAt(j);b.setBackground(tile(j==ix?0xffc6b2ff:0xff30313c,14));b.setTextColor(j==ix?0xff171329:0xffd8d6f0);}refresh.run();});}
   search.addTextChangedListener(new android.text.TextWatcher(){
    public void beforeTextChanged(CharSequence s,int a,int b,int c){}
    public void afterTextChanged(android.text.Editable e){refresh.run();}
    public void onTextChanged(CharSequence s,int a,int b,int c){}
   });refresh.run();
 }
 File partial(JSONObject m){return new File(getFilesDir(),m.optString("sha")+".part");}
 long remaining(JSONObject m){
   long size=0;for(JSONObject x:parts(m))if(!local(x).exists())size+=Math.max(0,x.optLong("size")-partial(x).length());return size;
 }
 void confirm(List<JSONObject> queue){
   long size=0;long copies=0;StringBuilder lines=new StringBuilder();
   for(JSONObject m:queue){size+=remaining(m);copies+=m.optLong("size");lines.append(m.optString("name")).append("   ").append(gb(m.optLong("size"))).append("\n");}
   if(queue.size()<=2)for(JSONObject m:queue)lines.append("\n").append(purpose(m)).append("\n");
   if(queue.stream().anyMatch(x->!usable(x)))lines.insert(0,t("Есть веса без движка. Для работы студии они не нужны.\n\n","Includes unsupported weights. Studio does not require these.\n\n"));
   long free=getFilesDir().getUsableSpace();
   AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(t("Загрузка • ","Download • ")+gb(size)).setNegativeButton(android.R.string.cancel,null);
   lines.append(t("\nСвободно ","\nFree ")).append(gb(free));
   if(prefs.contains("weights"))lines.append(t("\nС учётом копии • ","\nIncluding copy • ")).append(gb(size+copies));
   if(free<size+(prefs.contains("weights")?copies:0)+300000000L)lines.append(t("\nНедостаточно места","\nInsufficient storage"));
   else d.setPositiveButton(size<copies?t("Продолжить","Resume"):t("Скачать","Download"),(x,y)->{
     runTask(()->download(queue));taskPause=true;((Button)bar.getTag()).setText(t("Пауза","Pause"));
   });
   d.setMessage(lines.toString()+t("\n\nПроверьте условия по кнопке «Условия». Оставьте приложение открытым.","\n\nCheck terms under Terms. Keep app open.")).show();
 }
 String download(List<JSONObject> selection)throws Exception{
   List<JSONObject> queue=new ArrayList<>();
   for(JSONObject m:selection)for(JSONObject item:parts(m))if(!local(item).exists())queue.add(item);
   int index=0;
   for(JSONObject m:queue){
     int k=++index;long size=m.optLong("size");
     File tmp=partial(m);
     try{
       boolean complete=Transfer.receive(m.getString("url"),size,m.getString("sha"),tmp,()->cancel,(done,speed)->{
         int pc=(int)(done*100/size);
         String remaining=gb(size-done);
         String details=speed==0?t("Проверяю сохранённую часть","Checking partial file"):String.format(Locale.US,"%.1f MB/s   •   ~%d s",speed/1e6,(size-done)/speed);
         runOnUiThread(()->{status.setText(k+"/"+queue.size()+"   "+m.optString("name")+"   "+pc+"%\n"+details+"   •   "+remaining);bar.setProgress(pc);});
       },u->(java.net.HttpURLConnection)u.openConnection());
       if(!complete||cancel)return "";
       if(!tmp.renameTo(local(m)))throw new IOException("Storage");
       addWeight(m);
       if(engine(m)&&!model.exists())select(m);
       String warn=copyToFolder("weights",local(m),m.optString("name").replaceAll("[^a-zA-Z0-9._-]","_")+"-"+title(m),"application/octet-stream");
       if(!warn.isEmpty())return t("Вес сохранён в приложении","Stored in app")+warn;
     }catch(IOException e){
       return m.optString("name")+" • "+e.getMessage()+(tmp.exists()?t(". Нажмите «Продолжить» в моделях.",". Resume under Models."):"");
     }
   }
   return t("Установлено • ","Installed • ")+index;
 }
 void browse(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){status.setText(url);}}
 void working(boolean on){
   busy=on;bar.setVisibility(on?0:8);((View)bar.getTag()).setVisibility(on?0:8);
   if(on){taskPause=false;status.setText(t("Подготовка…","Preparing…"));cancel=false;bar.setProgress(0);scroll.scrollTo(0,0);}
   if(on)getWindow().addFlags(128);else getWindow().clearFlags(128);
 }
 interface Task{String run() throws Exception;}
 void runTask(Task task){
   working(true);
   new Thread(()->{
     String result;
     try{result=task.run();}catch(Exception e){result=e.getMessage();}
     String msg=cancel?(taskPause?t("Пауза. Продолжите загрузку в моделях.","Paused. Resume under Models."):t("Отменено","Cancelled")):result;
     runOnUiThread(()->{working(false);show(page);status.setText(msg);});
   }).start();
 }
 protected void onActivityResult(int code,int result,Intent data){
   super.onActivityResult(code,result,data);if(result!=RESULT_OK||data==null)return;
   if(code==5){Bitmap bm=data.getParcelableExtra("data");if(bm!=null){preview=bm;iw=bm.getWidth();ih=bm.getHeight();photo=Uri.EMPTY;show(0);}return;}
   if(code==6){ArrayList<String> words=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(words!=null&&!words.isEmpty())prompt.setText(words.get(0));return;}
   Uri uri=data.getData();
   if(code==4){
    try{getContentResolver().takePersistableUriPermission(uri,data.getFlags()&3);prefs.edit().putString(prefs.getString("pick","results"),uri.toString()).apply();scanned.clear();show(3);}
    catch(Exception e){status.setText(e.toString());}return;
   }
   if(code==9){
     try{
       ImageDecoder.Source src=ImageDecoder.createSource(getContentResolver(),uri);
       attachment=ImageDecoder.decodeBitmap(src,(d,info,source)->{
         int w=info.getSize().getWidth(),h=info.getSize().getHeight();
         double scale=Math.min(1,2048.0/Math.max(w,h));d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
         d.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(h*scale)));
       });
       attachmentOwner=chatId;show(7);
     }catch(Exception ex){status.setText(ex.toString());}return;
   }
   if(code==3||code==8){
     boolean fromChat=page==7;
     try{
       BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
       try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}
       if(opt.outWidth<1)throw new IOException("Image");
       ImageDecoder.Source src=ImageDecoder.createSource(getContentResolver(),uri);
       preview=ImageDecoder.decodeBitmap(src,(d,info,source)->{
          iw=info.getSize().getWidth();ih=info.getSize().getHeight();d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
          double k=Math.min(1,2048.0/Math.max(iw,ih));d.setTargetSize(Math.max(1,(int)(iw*k)),Math.max(1,(int)(ih*k)));
       });photo=uri;if(!fromChat)show(0);if(code==8)cutout(preview);
     }catch(Exception e){status.setText(e.toString());}return;
   }
   if(code==2){File src=selected;runTask(()->{
     try(InputStream in=new FileInputStream(src);OutputStream out=getContentResolver().openOutputStream(uri)){
       byte[] b=new byte[65536];int n;while((n=in.read(b))>0)out.write(b,0,n);
     }return t("Сохранено","Saved");});return;}
   importFile(uri);
 }
 JSONObject pending;
 ArrayList<JSONObject> found=new ArrayList<>();
 LinkedHashMap<Uri,String> scanned=new LinkedHashMap<>();
 boolean engine(JSONObject m){return "experimental".equals(m.optString("status"));}
 List<JSONObject> parts(JSONObject m){
   if(!m.has("parts"))return Collections.singletonList(m);
   ArrayList<JSONObject> items=new ArrayList<>();JSONArray a=m.optJSONArray("parts");
   for(int i=0;i<a.length();i++)items.add(a.optJSONObject(i));
   return items;
 }
 boolean installed(JSONObject m){if(m.optInt("id")==78)return true;for(JSONObject item:parts(m))if(!local(item).isFile())return false;return true;}
 String title(JSONObject m){
   if(m.has("parts"))return t("Набор весов • файлов ","Weight set • files ")+parts(m).size();
   return Uri.parse(m.optString("url")).getLastPathSegment();
 }
 void settings(){
   status.setText(t("Настройки   /   Свободно ","Settings   /   Free ")+gb(getFilesDir().getUsableSpace()));
   btn(t("Быстрый старт","Quick start"),()->show(4));
   btn(t("Чаты с агентом","Chats with the agent"),()->chatsMenu());
   btn(apiReady()?t("API для чата • подключён","Chat API • connected"):t("API для чата • настроить","Chat API • configure"),this::apiDialog);
   btn(t("Что умеет приложение","What the app can do"),()->show(6));
   for(String key:new String[]{"results","weights"}){
     label(key.equals("weights")?t("Папка моделей","Model folder"):t("Готовые файлы","Results"),20);
     if(prefs.contains(key))label(android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(prefs.getString(key,""))),14);
     else label(t("Хранилище приложения","App storage"),14);
     LinearLayout l=row();chip(l,t("Выбрать папку","Choose folder"),true,()->{
       prefs.edit().putString("pick",key).apply();
       startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(67),4);
     });
     if(prefs.contains(key))chip(l,t("Сбросить","Reset"),false,()->{prefs.edit().remove(key).apply();scanned.clear();show(3);});
   }
   label(t("В выбранные папки сохраняются копии. Рабочие файлы остаются в приложении.","Selected folders receive copies. Working files stay in the app."),14);
   btn(t("Сканировать папку моделей","Scan model folder"),()->{
     if(!prefs.contains("weights")){status.setText(t("Сначала выберите папку моделей","Choose a model folder first"));return;}
     runTask(()->{scanned.clear();Uri tree=Uri.parse(prefs.getString("weights",""));
       Uri list=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,android.provider.DocumentsContract.getTreeDocumentId(tree));
       try(android.database.Cursor c=getContentResolver().query(list,new String[]{"document_id","_display_name"},null,null,null)){
         while(c!=null&&c.moveToNext()&&!cancel){
           String n=c.getString(1);if(n!=null&&n.toLowerCase(Locale.ROOT).matches(".*[.](gguf|bin|safetensors|tflite|pth|pt|ckpt|onnx|task)"))scanned.put(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0)),n);
         }
       }return t("Найдено файлов • ","Files found • ")+scanned.size();});
   });
   for(Map.Entry<Uri,String> pair:scanned.entrySet()){
    btn(pair.getValue(),()->{pending=null;importFile(pair.getKey());});
   }
   label(t("Новые модели","New models"),20);
   EditText term=input(t("Название или автор/репозиторий","Name or owner/repository"),prefs.getString("term",""));
   button(t("Найти новые модели","Discover models"),()->{
     String q=term.getText().toString().trim();prefs.edit().putString("term",q).apply();
     runTask(()->{
       found.clear();JSONArray hits=new JSONArray(request("https://huggingface.co/api/models?limit=12&sort="+(q.isEmpty()?"lastModified":"downloads")+"&search="+Uri.encode(q)));
       for(int i=0;i<hits.length()&&!cancel;i++){
         JSONObject m=hits.getJSONObject(i);if(!m.optBoolean("private")&&!m.optBoolean("gated"))found.add(m);
       }
       return t("Репозитории • ","Repositories • ")+found.size();
     });
   },true);
   for(JSONObject hit:found){
     String repo=hit.optString("id");
     if(hit.has("sha256"))btn("↓ "+hit.optString("name")+"   "+gb(hit.optLong("size")),()->confirm(Collections.singletonList(hit)));
     else btn(repo,()->runTask(()->{
       JSONObject data=new JSONObject(request("https://huggingface.co/api/models/"+Uri.encode(repo,"/")+"?blobs=true"));
       if(!"false".equals(data.optString("gated","false")))throw new IOException(t("Доступ ограничен","Restricted"));
       String rev=data.getString("sha");JSONArray files=data.getJSONArray("siblings");found.clear();
       for(int i=0;i<files.length();i++){
         JSONObject f=files.getJSONObject(i),l=f.optJSONObject("lfs");String n=f.optString("rfilename");
         if(l==null||!n.toLowerCase(Locale.ROOT).matches(".*[.](gguf|safetensors|onnx|tflite|bin)")||!l.optString("sha256").matches("[a-f0-9]{64}"))continue;
         String hash=l.getString("sha256");
         found.add(new JSONObject().put("name",n).put("url","https://huggingface.co/"+repo+"/resolve/"+rev+"/"+Uri.encode(n,"/")).put("sha",hash).put("sha256",hash).put("size",l.getLong("size")).put("status","weights").put("description",repo));
       }return t("Файлы весов без движка • ","Weights only • ")+found.size();
     }));
   }
   btn(ru?"English":"Русский",()->{ru=!ru;prefs.edit().putBoolean("ru",ru).apply();show(3);});
 }
 String request(String url)throws Exception{
   java.net.URLConnection c=new java.net.URL(url).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(20000);
   try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream()))){
    StringBuilder b=new StringBuilder();String l;while((l=r.readLine())!=null){if(b.length()+l.length()>12000000)throw new IOException("Metadata too large");b.append(l);}return b.toString();
   }
 }
 String copyToFolder(String key,File f,String filename,String mime){
   if(!prefs.contains(key))return "";
   Uri doc=null;
   try{
    Uri tree=Uri.parse(prefs.getString(key,""));
    Uri parent=android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,android.provider.DocumentsContract.getTreeDocumentId(tree));
    doc=android.provider.DocumentsContract.createDocument(getContentResolver(),parent,mime,filename);
    if(doc==null)throw new IOException("Folder");
    try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(doc)){
     byte[] buf=new byte[262144];int n;while((n=in.read(buf))!=-1){if(cancel)throw new IOException();out.write(buf,0,n);}
    }return "";
   }catch(Exception ex){
    if(doc!=null)try{android.provider.DocumentsContract.deleteDocument(getContentResolver(),doc);}catch(Exception ignored){}
    return t(" • копия в папку не записана"," • folder copy failed");
   }
 }
 void addWeight(JSONObject m){
   if(m.has("sha256")&&catalog.stream().noneMatch(x->x.optString("sha").equals(m.optString("sha")))){
     catalog.add(m);prefs.edit().putString("extra_"+m.optString("sha"),m.toString()).apply();
   }
 }
 void importFile(Uri uri){
   runTask(()->{
    File tmp=new File(getFilesDir(),"import.part");
    try{
     MessageDigest md=MessageDigest.getInstance("SHA-256");long bytes=0,limit=getFilesDir().getUsableSpace()-300000000L;
     try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
       byte[] buf=new byte[262144];int n;
       while((n=in.read(buf))!=-1){
         bytes+=n;if(cancel||bytes>limit)throw new IOException(t("Недостаточно места","Storage full"));
         md.update(buf,0,n);out.write(buf,0,n);
         if(pending!=null)bar.setProgress((int)(bytes*100/pending.optLong("size")));
       }
     }
     String hash=String.format("%064x",new java.math.BigInteger(1,md.digest()));
     for(JSONObject entry:catalog)for(JSONObject m:parts(entry))if(hash.equals(m.optString("sha"))&&(pending==null||m==pending)){
       if(!local(m).exists()&&!tmp.renameTo(local(m)))throw new IOException("Storage");
       if(engine(m)&&!model.exists())select(m);return m.optString("name")+" ✓";
     }
     throw new IOException(t("Файл не опознан по SHA-256","Unknown SHA-256"));
    }finally{tmp.delete();}
   });
 }
 void generate(){
   remember();
   String text=prompt.getText().toString().trim();
   if(ChatPlanner.portraitRequest(text)){if(preview==null)cutoutMenu();else cutout(preview);return;}
   if(preview!=null&&!aiEdit){runTask(()->saveMedia(preview,text));return;}
   if(text.isEmpty()){prompt.setError(t("Введите описание","Enter a prompt"));return;}
   JSONObject target=best(text,true);
   if(target==null){
     JSONObject proposal=best(text,false);
     prefs.edit().putInt("pickPhoto",proposal.optInt("id")).apply();
     String message=t("Я сохраню описание. Для этой задачи подходит ","Your prompt is saved. I suggest ")+proposal.optString("name")+" ("+gb(proposal.optLong("size"))+").\n\n"+purpose(proposal);
     if(brain()==null&&text.matches("(?s).*[А-Яа-яЁё].*"))message+=t("\n\nДля перевода русского описания добавьте Qwen в быстром старте.","\n\nAdd Qwen for Russian translation in Quick start.");
     new AlertDialog.Builder(this).setTitle(t("План создания","Creation plan")).setMessage(message).setPositiveButton(t("Подобрать набор","Setup"),(d,i)->show(4)).setNeutralButton(t("Только генератор","Only generator"),(d,i)->confirm(Collections.singletonList(proposal))).setNegativeButton(t("Вернуться","Back"),null).show();return;
   }
   select(target);
   ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();
   getSystemService(ActivityManager.class).getMemoryInfo(mem);
   if(mem.lowMemory||mem.availMem<2800000000L){status.setText(t("Недостаточно ОЗУ","Low memory"));return;}
   Agent a;
   try{
     int count=pro?Integer.parseInt(steps.getText().toString()):20;
     int key=pro&&seed.length()>0?Integer.parseInt(seed.getText().toString()):new Random().nextInt(Integer.MAX_VALUE);
     if(count<4||count>40||key<0)throw new NumberFormatException();
     double ratio=Media.ratio(frame,text);
     if(ratio==0&&preview!=null)ratio=(double)iw/ih;
     a=new Agent(text,mem.availMem,pro,count,key,ratio);
   }catch(NumberFormatException e){status.setText("4 ≤ steps ≤ 40   •   0 ≤ seed ≤ 2147483647");return;}
   String info=a.width+" × "+a.height+"   /   Seed "+a.seed;
   long start=SystemClock.elapsedRealtime();
   runTask(()->{
     int[] source=null;
     if(preview!=null){
       Bitmap fit=android.media.ThumbnailUtils.extractThumbnail(preview,a.width,a.height);
       source=new int[a.width*a.height];
       fit.getPixels(source,0,a.width,0,0,a.width,a.height);
     }
     String desc=a.prompt;
     JSONObject lang=brain();
     if(lang!=null&&text.matches("(?s).*[А-Яа-яЁё].*")){
       String translated=Language.translate(local(lang).getPath(),text);
       if(cancel)return "";
       if(translated.isEmpty())throw new IOException(t("Не удалось перевести. Попробуйте более короткое описание.","Try a shorter prompt."));
       desc=translated;
     }
     if(cancel)return "";
     int[] pixels=render(model.getPath(),desc,a.width,a.height,a.steps,a.seed,source);
     if(cancel)return "";
     if(!Agent.valid(pixels,a.width*a.height))throw new IOException(t("Движок не вернул корректный кадр","Engine returned no valid image"));
     Bitmap bm=Bitmap.createBitmap(pixels,a.width,a.height,Bitmap.Config.ARGB_8888);
     return saveMedia(bm,text+"  /  "+info+"   /   "+a.steps+"   /   "+name());
   });
   new Runnable(){public void run(){
     if(!busy||page!=0)return;
     int i=tick(false);bar.setProgress(i*100/a.steps);
     status.setText(name()+" • "+info+"\n"+i+" / "+a.steps+"   •   "+(SystemClock.elapsedRealtime()-start)/1000+" s");
     scroll.postDelayed(this,500);
   }}.run();
 }
 String saveMedia(Bitmap bm,String text)throws Exception{return saveMedia(bm,text,false,null,format);}
 String saveMedia(Bitmap bm,String text,boolean transparent,String owner,String chosen)throws Exception{
   String type=transparent?"png":Media.type(chosen,text);
   File f=new File(getFilesDir(),System.currentTimeMillis()+"."+type);
   File tmp=new File(getFilesDir(),"render.tmp");
   try{
    Bitmap first=Media.write(bm,tmp,type,transparent?0:owner!=null?Media.ratio("Auto",text):Media.ratio(frame,prefs.getString("draft","")),text,()->cancel,i->bar.setProgress(i));
    if(cancel||!tmp.renameTo(f))throw new IOException("Export");
    if(!type.equals("png"))try(OutputStream stream=new FileOutputStream(f+".thumb")){first.compress(Bitmap.CompressFormat.JPEG,85,stream);}
    prefs.edit().putString(f.getName(),type.toUpperCase()+"  •  "+first.getWidth()+" × "+first.getHeight()+"    "+text).apply();
    JSONObject chat=owner==null?null:findChat(owner);
    if(chat!=null){
      chat.getJSONArray("messages").put(new JSONObject().put("role","assistant").put("text",t("Готово • ","Done • ")+type.toUpperCase()+" · "+first.getWidth()+" × "+first.getHeight()).put("file",f.getName()));
      saveChats();page=7;
    }else page=2;
    return t("Готово","Done")+copyToFolder("results",f,f.getName(),Media.mime(type));
   }finally{tmp.delete();}
 }
 TextView capText(String s,int size,int color,boolean bold){
   TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setLineSpacing(0,1.12f);
   if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);return v;
 }
 Button capButton(String s,Runnable r){
   Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xffffffff);b.setPadding(dp(14),0,dp(14),0);
   b.setBackground(tile(0xff6954b5,13));b.setOnClickListener(v->{if(!busy)r.run();});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(46));lp.topMargin=dp(10);b.setLayoutParams(lp);return b;
 }
 String capDesc(int g,String op,JSONObject m){
   switch(op){
    case "cutout":return purpose(m);
    case "draw":return t("Текст → новая картинка. Подходит для предметов, пейзажей, персонажей, портретов и иллюстраций. Готовый кадр затем экспортируется в PNG, JPG, WebP, BMP или PDF.","Text → a new image. Works for objects, landscapes, characters, portraits and illustrations. Export the result as PNG, JPG, WebP, BMP or PDF.");
    case "edit":return t("Ваше фото + описание → перерисованный кадр. В студии прикрепите снимок и включите режим «ИИ по фото». Без установленного генератора эта функция не запустится.","Your photo + description → restyled image. Attach a photo and switch on AI from photo in the studio. Requires an installed generator.");
    case "chat":return t("Текст → ответ помощника. Понимает короткие команды на русском, помогает составить описание сцены и переводит запрос для генератора. Не анализирует фотографии.","Text → assistant reply. Handles short Russian commands, helps draft a scene and translates prompts for the generator. Does not analyse photos.");
    case "PNG":return g==0?t("Обработка прикреплённого фото без нейросети: обрезка по пропорции, чёрно-белое, сепия, зеркало, поворот. Результат сохраняется как PNG без потерь.","Local photo tools, no AI: aspect crop, monochrome, sepia, mirror, rotate. Saved as lossless PNG."):t("Экспорт в PNG без потерь сжатия. Подходит для дальнейшего редактирования.","Lossless PNG export. Good for further editing.");
    case "JPG":return t("Экспорт в JPEG: компактный фотографический файл с небольшими потерями качества.","JPEG export: a compact photographic file with slight quality loss.");
    case "WEBP":return t("Экспорт в WebP: компактная картинка для сайта, мессенджера или экономии места.","WebP export: a compact image for websites, messengers or saving space.");
    case "BMP":return t("Экспорт в BMP: несжатая растровая картинка. Файл заметно больше остальных форматов.","BMP export: an uncompressed bitmap. Much larger than other formats.");
    case "PDF":return t("Экспорт в PDF: одна страница с вашим изображением. Удобно для печати и отправки как документ.","PDF export: a single page with your image. Convenient for printing or sending as a document.");
    case "GIF":return t("Из одного прикреплённого фото → зацикленная GIF-анимация с плавным приближением, 2,4 секунды. Это движение картинки, а не нейросетевое видео.","One attached photo → a looping GIF with a smooth zoom, 2.4 seconds. It animates the picture; it is not neural video.");
    case "MP4":return t("Из одного прикреплённого фото → короткий ролик H.264 с плавным приближением. Готовый видеофайл для телефона и компьютера.","One attached photo → a short H.264 clip with a smooth zoom. A ready video file for phone and desktop.");
    default:return "";
   }
 }
 String capExample(int g,String op,String command){
   if(command.isEmpty()||"future".equals(op)||"chat".equals(op))return "";
   if(g==5||g==1)return t("Что выбрать в студии: ","Choose in the studio: ")+command;
   return t("Пример для студии: «","Example for the studio: «")+command+"»";
 }
 void capabilities(){
   status.setText(t("Возможности   /   каталог: ","Capabilities   /   catalog: ")+catalog.size()+t(" моделей"," models"));
   label(t("Что умеет MEILIS Photo Agent AI","What MEILIS Photo Agent AI can do"),24).setTypeface(Typeface.DEFAULT_BOLD);
   label(t("Здесь каждая строка отвечает на три вопроса: что получится, какая модель для этого нужна и что уже работает. Нажмите на пример — он откроется в студии.","Each row answers three questions: what you get, which model is needed and what already works. Tap an example to open it in the studio."),14);
   note(t("Уже работает без загрузок: обработка одного фото (обрезка, ч/б, сепия, зеркало, поворот) и экспорт PNG, JPG, WebP, BMP, PDF, GIF, MP4. Для генерации изображения по тексту или фото нужна ОДНА из трёх моделей ниже. Помощник — отдельная текстовая модель.","Works with no downloads: single-photo edits (crop, monochrome, sepia, mirror, rotate) and export to PNG, JPG, WebP, BMP, PDF, GIF, MP4. Text-to-image or AI photo restyle needs ONE of the three generators below. The assistant is a separate text model."));
   String[] groups={t("Фото","Photo"),t("Видео","Video"),t("Аудио","Audio"),"3D",t("Помощник","Assistant"),t("Экспорт","Export")};
   for(int g=0;g<groups.length;g++){
     boolean head=false;
     for(int pass=0;pass<2;pass++){
       for(String raw:Capabilities.rows){
         String[] p=raw.split("\\|",-1);if(Integer.parseInt(p[0])!=g)continue;
         String op=p[2];boolean future="future".equals(op);
         if((pass==0)==future)continue;
         if(!head){TextView gh=new TextView(this);gh.setText(groups[g]);gh.setTextSize(20);gh.setTypeface(Typeface.DEFAULT_BOLD);gh.setTextColor(0xffe7dcff);gh.setPadding(dp(2),dp(14),dp(2),dp(6));box.addView(gh);head=true;}
         int id=Integer.parseInt(p[1]);JSONObject m=id>0?byId(id):null;
         String title=ru?p[3]:p[4];String command=p.length>5?(ru?p[5]:p[6]):"";
         boolean needs=m!=null&&usable(m);boolean present=needs&&installed(m);
         LinearLayout card=new LinearLayout(this);card.setOrientation(1);int pad=dp(14);card.setPadding(pad,dp(12),pad,dp(12));
         card.setBackground(tile(future?0xff23232c:0xff2a2a38,18));
         card.addView(capText(title,18,future?0xffc8c6d4:0xfffaf8ff,true));
         String desc=capDesc(g,op,m);
         if(future&&m!=null){
           String md=ru?m.optString("what",m.optString("description","работа с изображениями")):m.optString("whatEn",m.optString("description","image processing"));
           desc=(ru?"Модель: "+m.optString("name")+" · "+gb(m.optLong("size"))+" — "+md+"\n":"Model: "+m.optString("name")+" · "+gb(m.optLong("size"))+" — "+md+"\n")+t("Эта возможность в MEILIS Photo Agent AI пока не подключена: скачивание весов само по себе её не запустит.","This capability is not wired in MEILIS Photo Agent AI yet: downloading the weights alone will not enable it.");
         }
         if(!desc.isEmpty()){TextView dv=capText(desc,14,future?0xffa9a7b8:0xffcbc7de,false);dv.setPadding(0,dp(5),0,0);card.addView(dv);}
         String st; int color;
         if(future){st=t("Движок пока не подключён  •  скачивать не нужно","Runtime not connected yet  •  no download needed");color=0xff9290a6;}
         else if(needs&&!present){st=language(m)?t("Нужно скачать: ","Download needed: ")+m.optString("name")+" · "+gb(m.optLong("size"))+t(". Это отдельная текстовая модель для помощника.",". A separate text model for the assistant."):t("Нужно скачать одну модель: ","Download one model: ")+m.optString("name")+" · "+gb(m.optLong("size"))+t(". Она создаёт изображения; после установки заработает вся эта категория.",". It generates images; installing it enables this category.");color=0xffffcf87;}
         else if(present){st=t("✓ ","✓ ")+(language(m)?m.optString("name")+t(" установлена — можно пользоваться."," is installed and ready."):m.optString("name")+t(" установлена — можно создавать."," is installed and ready."));color=0xffa7e8bd;}
         else {st=t("✓ Работает уже сейчас  •  ни модель, ни движок не нужны","✓ Works right now  •  no model or engine required");color=0xffa7e8bd;}
         TextView sv=capText(st,14,color,true);sv.setPadding(0,dp(8),0,0);card.addView(sv);
         String ex=capExample(g,op,command);
         if(!ex.isEmpty()){TextView ev=capText(ex,13,0xffb5a5ee,false);ev.setPadding(0,dp(7),0,0);card.addView(ev);}
         if(!future&&(!needs||present)){
           String label=g==4?t("Спросить помощника →","Ask assistant →"):needs?t("Открыть в студии →","Open in studio →"):t("Попробовать →","Try it →");
           String finalCommand=command;String finalOp=op;JSONObject fm=m;final int fg=g;
           card.addView(capButton(label,()->{
             if("cutout".equals(finalOp)){cutoutMenu();return;}
             prefs.edit().putString("draft",finalCommand).apply();
             if(fg==4){newChat();chatSend(finalCommand);return;}
             if("draw".equals(finalOp)){photo=null;preview=null;aiEdit=false;}
             if("edit".equals(finalOp))aiEdit=true;
             if("PNG".equals(finalOp)||fg==5||fg==1)aiEdit=false;
             if(fg==5||fg==1){format=finalOp;}
             if("PNG".equals(finalOp)&&fg==0)format="PNG";
             enterStudio();
           }));
         }else if(!future&&needs&&!present){
           final JSONObject fm=m;
           card.addView(capButton((language(m)?t("↓ Скачать помощника Qwen3 0.6B · ","↓ Download assistant Qwen3 0.6B · "):"↓ "+t("Скачать ","Download ")+m.optString("name")+" · ")+gb(m.optLong("size")),()->confirm(Collections.singletonList(fm))));
         }
         add(card);
       }
     }
   }
 }
 void history(){
   File[] files=getFilesDir().listFiles((d,name)->name.matches(".*\\.(png|gif|mp4|jpg|webp|bmp|pdf)$"));
   if(files==null||files.length==0){status.setText(t("Пока нет изображений","No images yet"));return;}
   Arrays.sort(files,Collections.reverseOrder());
   for(int i=0;i<Math.min(20,files.length);i++){
     File f=files[i];ImageView img=new ImageView(this);img.setAdjustViewBounds(true);String ext=f.getName().substring(f.getName().lastIndexOf('.')+1);BitmapFactory.Options op=new BitmapFactory.Options();op.inSampleSize=2;img.setImageBitmap(BitmapFactory.decodeFile(f.getPath()+(ext.equals("png")?"":".thumb"),op));add(img);
     label(prefs.getString(f.getName(),f.getName()),15);
     btn(t("Экспорт ","Export ")+ext.toUpperCase(),()->{selected=f;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(Media.mime(ext)).putExtra(Intent.EXTRA_TITLE,f.getName()),2);});
   }
 }
 public void onBackPressed(){if(!busy){if(page!=0)show(0);else super.onBackPressed();}}
}
