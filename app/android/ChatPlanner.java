package ai.savi4;
import java.util.*;
/**
 * Rule-based first line of the MEILIS Photo Agent AI assistant.
 * It knows the real state of the app, answers app questions immediately with concrete steps
 * and action buttons, and leaves open-ended conversation to an API or the local Qwen model.
 */
final class ChatPlanner {
 static boolean portraitRequest(String raw){
  String q=raw.toLowerCase(Locale.ROOT);
  return !q.matches("(?s).*(не удаляй|не убирай|do not remove|замен.*фон).*")&&q.matches("(?s).*((убер|убра|удал|выреж|отдел|прозрачн).{0,45}фон|без фона|фон.{0,20}прозрачн|remove.*background|background removal|transparent background).*");
 }
 static final class Context {
  boolean ru=true,sd,rv,ds,qwen,api,hasPhoto;
  String apiModel="";
  boolean gen(){return sd||rv||ds;}
  String installedGenerators(){
   ArrayList<String> a=new ArrayList<>();
   if(sd)a.add("Stable Diffusion 1.5");if(rv)a.add("Realistic Vision");if(ds)a.add("DreamShaper SD 1.5");
   return String.join(", ",a);
  }
 }
 static final class Reply {
  String text,kind="guide",prompt="",format="",mode="";
  final ArrayList<String> actions=new ArrayList<>();
  Reply(String text){this.text=text;}
  Reply act(String... codes){actions.addAll(Arrays.asList(codes));return this;}
  Reply studio(String mode,String prompt,String format){this.mode=mode;this.prompt=prompt;this.format=format==null?"":format;actions.add("studio");return this;}
 }
 static final String[] GEN_NAMES={"Stable Diffusion 1.5","Realistic Vision 5.1","DreamShaper SD 1.5"};
 static final int[] GEN_IDS={18,31,34};
 static String modelSize(int id){return id==18?"4.27 GB":id==143?"0.64 GB":id==31||id==34?"2.13 GB":"";}
 static Reply general(){Reply r=new Reply(null);r.kind="general";return r;}
 static Reply plan(String q,Context c){
  String s=q.toLowerCase(Locale.ROOT).replace('ё','е').replaceAll("\\s+"," ").trim();
  String t=c.ru?"":"";
  // ---------- Greeting / general help about the app ----------
  if(s.matches("(?s).*(привет|здравств|добрый день|добрый вечер|хай|hello|^hi\\b|what can you do|что ты умеешь|что умеешь|чем поможешь|как начать|с чего начать|помощь|help).*")&&s.length()<220){
   StringBuilder b=new StringBuilder(c.ru?"Привет! Я помощник MEILIS Photo Agent AI. Опишите задачу обычными словами — я скажу, что можно сделать сразу, какую модель скачать (если она нужна) и что нажать.\n\n":"Hi! I am the MEILIS Photo Agent AI assistant. Describe your task in plain words and I will tell you what works right now, which model to download if any, and what to press.\n\n");
   b.append(status(c));
   b.append(c.ru?"\n\nПопробуйте написать: «Сделай реалистичный портрет», «Как сделать GIF из фото?», «Убери фон», «Какую модель скачать?». Для разных дел создавайте новые чаты кнопкой «＋ Новый».":"\n\nTry: “make a realistic portrait”, “how do I make a GIF from a photo?”, “remove the background”, “which model should I download?”. Use “＋ New” to start a separate chat for another task.");
   return new Reply(b.toString()).act("capabilities",c.gen()?"models:photo":"models:photo","api_settings");
  }
  // ---------- API configuration questions ----------
  if(s.matches("(?s).*(api|апи|openai|open router|openrouter|deepseek|chatgpt|gpt-|api[- ]ключ|ключ.*(модел|чат|помощ)|подключ.*(ии|чат|помощник)|настро.*(ии|чат|помощник)).*")){
   String text=c.ru?
    (c.api?"API уже настроен: модель "+c.apiModel+". Свободные вопросы в этом чате идут через него; история диалога передаётся как контекст. Команды о фото и моделях я по-прежнему разбираю сама, чтобы не тратить запросы.\n\nНажмите «API», чтобы сменить адрес, модель или ключ.":
     "Для живого диалога можно подключить OpenAI-совместимый API. Нажмите кнопку «API» ниже или вверху чата и заполните:\n• Адрес API — например https://api.openai.com/v1, https://openrouter.ai/api/v1 или адрес своего совместимого сервера;\n• Модель — имя, которое требует выбранный сервис;\n• Ключ — ваш секретный API-ключ.\n\nКлюч хранится только в приватных настройках приложения на этом устройстве и не попадает в исходники и переписку. Без ключа и без Qwen я отвечаю встроенными подсказками. Альтернатива API — локальная Qwen3 0.6B · 0.64 GB, но она слабее и работает только с текстом.")
    :(c.api?"API is configured: "+c.apiModel+". Open-ended questions in this chat use it with conversation history. Photo/model commands are handled locally.\n\nPress API to change the endpoint, model or key.":
     "For open conversation connect an OpenAI-compatible API. Press API and enter your endpoint (for example https://api.openai.com/v1), model name and secret key. The key is kept only in this app's private settings on your device. Alternatively download local Qwen3 0.6B · 0.64 GB; it is smaller and text-only.");
   Reply r=new Reply(text).act("api_settings");if(!c.qwen&&!c.api)r.act("download:143");return r;
  }
  if(portraitRequest(s)){
   if(c.hasPhoto)return new Reply(c.ru?"Уберу фон у прикреплённого портрета и сохраню прозрачный PNG.":"I can remove the background from the attached portrait and save a transparent PNG.").act("cutout");
    return new Reply(c.ru?"Встроенная MODNet отделит человека от фона. Получится PNG с прозрачностью. Выберите портрет для обработки. Догружать модели не нужно.":"Built-in MODNet creates a transparent PNG of a person. Choose a portrait to process. No download needed.").act("cutout");
  }
  // ---------- Future / unsupported engines ----------
  if(s.matches("(?s).*(?:(убери|удал).*(фон|объект)|замен.*фон|inpaint| inpaint|erase|remove.*background|background removal|увелич.*разреш|апскейл|upscal|улучш.*качеств.*(фото|сним)|восстанов.*(лиц|фото|стар)|раскрас|coloriz|оживи|animate.*portrait|анимац.*портрет|видео.*(по описанию|из текста|из изображения|сгенерир)|сгенерир.*видео|text to video|image to video|сдела.*видео по|генерац.*видео|музык|мелоди|озвуч|text to speech|звуков.*эффект|sound effect|сдела.*3d|созда.*3d|3д.*модел|3d.*модел|трехмерн.*(модел|объект)|апскейл).*")&&!s.matches("(?s).*(гиф|gif|mp4).*из фото.*")&&!s.matches("(?s).*(не.*нужн|нужно ли|надо ли|зачем скачивать).*")){
   String text=c.ru?
    "Честно: этот движок в MEILIS Photo Agent AI пока не подключён. Его модели есть в каталоге как отдельные веса, но скачивание само по себе ничего не запустит — не тратьте место и трафик.\n\nСейчас без дополнительных движков работают: обрезка, ч/б, сепия, зеркало, поворот и экспорт PNG/JPG/WebP/BMP/PDF, а также GIF и MP4 с плавным приближением одного фото. Для новых изображений по описанию или перерисовки фото нужна одна из трёх экспериментальных моделей Stable Diffusion."
    :"Honestly, this engine is not wired into MEILIS Photo Agent AI yet. Related weights are listed in the catalog, but downloading them alone will not enable the feature. Working now with no extra engines: crop, monochrome, sepia, mirror, rotate and export to PNG/JPG/WebP/BMP/PDF, plus zooming GIF/MP4 from one photo. AI images or photo restyling need one of the three experimental generators.";
   return new Reply(text).act("capabilities");
  }
  // ---------- GIF / MP4 from one photo ----------
  if(s.matches("(?s).*(гиф|gif|mp4|видео из фото|видео из одного|ролик из|анимац.*(фото|сним)|приближен|zoom).*")){
   boolean mp4=s.contains("mp4")||s.contains("видео")||s.contains("ролик");
   String fmt=mp4?"MP4":"GIF";
   String text=c.ru?
    ("Это делается без нейросети и без загрузок — из одного фото. Как: 1) в студии нажмите «＋ Фото» и выберите снимок; 2) выберите формат "+(mp4?"MP4 (H.264, до 720 px по длинной стороне)":"GIF (до 416 px по длинной стороне)")+" и при желании пропорцию кадра; 3) нажмите «Создать». Получится короткая зацикленная анимация плавного приближения на 2,4 секунды (для MP4 — видеофайл). Это не оживление персонажа и не генерация видео по тексту.\n\nМожно сразу набрать в поле: «ч/б» или «сепия», чтобы применить эффект к кадру.")
    :("No AI model or download is needed: this works from one photo. Steps: 1) in the studio tap “＋ Photo” and choose a picture; 2) select "+(mp4?"MP4 (H.264, up to 720 px on the long side)":"GIF (up to 416 px on the long side)")+" and optionally an aspect ratio; 3) tap Create. You get a 2.4-second looping smooth zoom (MP4 for video). This is not character animation or text-to-video.\n\nYou may type “monochrome” or “sepia” to apply an effect.");
   if(c.hasPhoto)text=c.ru?"Из прикреплённого снимка получится ролик с плавным приближением на 2,4 секунды.":"The attached image will become a 2.4-second zoom.";
   Reply r=new Reply(text).studio("local",mp4?"Экспорт MP4":"Экспорт GIF",fmt);
   if(mp4)r.act("capabilities");return r;
  }
  // ---------- Local only photo tools ----------
  if(s.matches("(?s).*(ч/б|чб|черно-бел|монохром|monochrome|black and white|сепия|sepia|зеркал|mirror|отражен|поворот|поверн|rotate|обреж|обрез|кадрир|crop|пропорц|aspect|png|jpg|jpeg|webp|bmp|pdf|экспорт|сохран.*(фото|сним|картин|pdf|png|jpg)|какие формат|список формат|\\d{1,2}\\s*[:xх×]\\s*\\d{1,2}).*")){
   if(s.matches("(?s).*(какие формат|список формат|во что можно сохран|что можно сделать с фото|какие есть формат|what formats|which formats).*")){
    String text=c.ru?"Без загрузок доступны 7 форматов результата: PNG (без потерь), JPG (компактнее), WebP (для сайта), BMP (несжатый, большой), PDF (одна страница с фото), GIF (зацикленное приближение) и MP4 (H.264-видео с приближением).\n\nДля PNG/JPG/WebP/BMP можно применить обработку: обрезка по пропорции, чёрно-белое, сепия, зеркало, поворот. Модель для этого не нужна.":"No downloads needed. Seven result formats: PNG (lossless), JPG (compact), WebP (for web), BMP (uncompressed, large), PDF (single page), GIF (looping zoom) and MP4 (H.264 zoom video).\n\nFor PNG/JPG/WebP/BMP you can apply crop, monochrome, sepia, mirror or rotate with no model.";
    return new Reply(text).act("capabilities");
   }
   String fmt="PNG",cmd="ч/б",desc=c.ru?"чёрно-белое":"monochrome";
   String rt=ratio(s);
   if(s.matches("(?s).*(сепия|sepia|тепл).*")){cmd="сепия";desc=c.ru?"сепию":"sepia";}
   else if(s.matches("(?s).*(зеркал|mirror|отражен).*")){cmd="зеркально";desc=c.ru?"зеркальное отражение":"mirror";}
   else if(s.matches("(?s).*(поворот|поверн|rotate).*")){cmd="поворот 90";desc=c.ru?"поворот на 90°":"rotate 90";}
   else if(s.matches("(?s).*(png).*")){cmd="Экспорт PNG";fmt="PNG";desc="PNG";}
   else if(s.matches("(?s).*(jpe?g).*")){cmd="Экспорт JPG";fmt="JPG";desc="JPG";}
   else if(s.matches("(?s).*(webp).*")){cmd="Экспорт WebP";fmt="WEBP";desc="WebP";}
   else if(s.matches("(?s).*(bmp).*")){cmd="Экспорт BMP";fmt="BMP";desc="BMP";}
   else if(s.matches("(?s).*(pdf).*")){cmd="Экспорт PDF";fmt="PDF";desc="PDF";}
   if(!rt.isEmpty()){
     boolean explicitMono=s.matches("(?s).*(ч/б|чб|черно-бел|монохром|monochrome|black and white).*");
     if(cmd.equals("ч/б")&&!explicitMono)cmd="Кадр "+rt;else cmd=cmd+" "+rt;
   }
   String text=c.ru?
    ("Это локальная обработка, нейросеть и загрузки не нужны. Как: 1) прикрепите фото кнопкой «＋ Фото»; 2) выберите пропорцию кадра, если нужно обрезать по центру; 3) выберите формат PNG/JPG/WebP/BMP/PDF; 4) в поле описания напишите «"+cmd+"» и нажмите «Создать». Результат появится в «Файлах», откуда его можно экспортировать.\n\nДля GIF и MP4 из фото тоже ничего скачивать не нужно — это плавное приближение 2,4 с.")
    :("This is local processing; no neural network or downloads. Steps: 1) attach a photo with “＋ Photo”; 2) choose an aspect ratio for center crop if needed; 3) choose PNG/JPG/WebP/BMP/PDF; 4) type “"+cmd+"” in the description and tap Create. The result appears in Files for export.\n\nGIF and MP4 need no downloads either: they are a 2.4-second smooth zoom.");
   if(c.hasPhoto){
     if(s.matches("(?s).*jpe?g.*"))fmt="JPG";else if(s.contains("webp"))fmt="WEBP";else if(s.contains("pdf"))fmt="PDF";else if(s.contains("bmp"))fmt="BMP";
     if(s.contains("ч/б")||s.contains("monochrome")||s.contains("black and white"))cmd+=" ч/б";
     text=(c.ru?"Фото прикреплено. Применю команду к текущему снимку. Формат файла — ":"Photo attached. I can process the current image as ")+fmt+".";
   }
   return new Reply(text).studio("local",cmd,fmt);
  }
  // ---------- AI editing of an attached photo ----------
  if(s.matches("(?s).*(перерис|передела.*фото|редакт.*фото|стилиз|акварел|раскрасить.*иначе|ии по фото|ai from photo|restyle|img2img|преврат.*(фото|сним).*(рисун|картин|иллюстр|аниме)).*")){
   boolean art=s.matches("(?s).*(акварел|иллюстр|фэнтези|аниме|рисун|сказоч|watercolor|illustration|anime|fantasy).*");
   int id=art?34:(c.gen()?(c.rv?31:c.sd?18:34):31);
   boolean ready=c.gen();
   String name=ready?c.installedGenerators():GEN_NAMES[id==18?0:id==31?1:2];
   String text;
   if(!ready){
    text=(c.ru?"Перерисовка фото ИИ требует генератор. Для "+(art?"иллюстрации подойдёт DreamShaper SD 1.5 · 2.13 GB":"реалистичного результата подойдёт Realistic Vision · 2.13 GB")+", но можно взять и Stable Diffusion 1.5. Сейчас генератор не установлен. Нажмите кнопку загрузки, дождитесь проверки SHA-256, затем «Начнём» в быстром старте.\n\nПорядок работы: прикрепите фото → переключите режим на «ИИ по фото» → опишите изменение (например, «акварельный рисунок, мягкие цвета») → «Создать». Без Qwen лучше писать описание по-английски. Это экспериментальный CPU-режим; результат на телефоне не гарантирован.":"AI photo restyling needs a generator. For "+(art?"an illustration, DreamShaper SD 1.5 · 2.13 GB fits":"a realistic look, Realistic Vision · 2.13 GB fits")+", with Stable Diffusion 1.5 as another option. No generator is installed yet. Tap the download button, wait for SHA-256 verification, then open Quick start.\n\nWorkflow: attach a photo → switch to “AI from photo” → describe the change (for example “watercolor painting, soft colors”) → Create. This is an experimental CPU mode; phone output is not yet verified.");
    return new Reply(text).act("download:"+id);
   }
   text=(c.ru?"Генератор уже есть: "+name+". Как перерисовать фото: 1) прикрепите снимок в студии; 2) в строке режима выберите «ИИ по фото» (сила изменения 55%); 3) опишите желаемый стиль"+(c.qwen?" — Qwen переведёт русский запрос на английский":" по-английски, например watercolor painting, soft colors — без Qwen русский текст генератору не переводится")+"; 4) выберите пропорцию и нажмите «Создать». Результат сохранится в PNG/JPG/WebP/BMP/PDF.":"Generator ready: "+name+". To restyle a photo: 1) attach it in the studio; 2) choose “AI from photo” (strength 55%); 3) describe the style"+(c.qwen?" — Qwen translates Russian prompts":" — preferably in English, for example watercolor painting, soft colors")+"; 4) choose aspect ratio and tap Create.");
   Reply r=new Reply(text);
   r.act("studio").mode="edit";r.prompt=art?"watercolor painting, soft colors":"fantasy illustration, painterly";return r;
  }
  // ---------- Text-to-image ----------
  if(s.matches("(?s).*(нарису|созда.*(картин|изображен|фото|портрет|иллюстр|пейзаж)|сгенерир|сдела.*(картин|изображен|портрет|иллюстр|пейзаж|фото)|хочу (картин|изображен|портрет|иллюстр|фэнтези|пейзаж)|текст.*в изображен|text to image|draw|generate.*(image|picture|portrait)|make.*(image|picture|portrait)).*")){
   boolean art=s.matches("(?s).*(иллюстр|фэнтези|сказоч|аниме|рисун|персонаж|fantasy|illustration|anime|artwork).*");
   boolean portrait=s.matches("(?s).*(портрет|реалист|фотограф|portrait|realistic|photo).*");
   int id=art?34:portrait?31:18;
   String chosen=c.gen()?c.installedGenerators()+" уже установлена — можно работать сейчас.":(id==34?"Для иллюстраций и фэнтези подойдёт DreamShaper SD 1.5 · 2.13 GB.":id==31?"Для реалистичных портретов подойдёт Realistic Vision 5.1 · 2.13 GB.":"Для универсальных изображений подойдёт Stable Diffusion 1.5 · 4.27 GB.")+" Это одна модель; две другие скачивать не обязательно.";
   String text=c.ru?
    ("Это генерация нового изображения по описанию. "+chosen+"\n\nКак сделать: 1) "+(c.gen()?"откройте студию":"нажмите кнопку загрузки ниже и дождитесь проверки контрольной суммы")+"; 2) выберите формат результата (PNG/JPG/WebP/BMP/PDF) и пропорцию кадра; 3) напишите сюжет "+(c.qwen?"по-русски — установленная Qwen переведёт его генератору":"по-английски: без Qwen генератор не переведёт русский запрос")+"; 4) нажмите «Создать» и дождитесь результата. В простом режиме используется около 12–20 шагов, в PRO можно задать Seed и шаги 4–40. Генерация идёт на CPU и экспериментальна; на Galaxy S24 Ultra скорость ещё не проверена.")
    :("This generates a new image from text. "+(c.gen()?c.installedGenerators()+" is installed and ready.":(id==34?"DreamShaper SD 1.5 · 2.13 GB suits illustrations.":id==31?"Realistic Vision 5.1 · 2.13 GB suits realistic portraits.":"Stable Diffusion 1.5 · 4.27 GB is a general starter.")+" Only one generator is needed.")+"\n\nSteps: 1) "+(c.gen()?"open the studio":"tap the download button below and wait for checksum verification")+"; 2) choose output format and aspect ratio; 3) describe the scene"+(c.qwen?" — installed Qwen translates Russian":" — preferably in English")+"; 4) tap Create. CPU generation is experimental and phone speed is not yet verified.");
   Reply r=new Reply(text);
   if(!c.gen())r.act("download:"+id);
   boolean latin=s.matches("(?s).*[a-zA-Z]{3,}.*")&&!s.matches("(?s).*[а-яА-Я].*");
   String prompt=latin?q:art?"fantasy castle in the clouds, illustration":portrait?"realistic portrait in soft window light":"calm mountain lake at dawn, mist over water";
   r.act("studio").mode="draw";r.prompt=prompt;r.format="PNG";return r;
  }
  // ---------- Which model / download guidance ----------
  if(s.matches("(?s).*(какую модель|какие модел|что скачать|что нужно скачать|нужно ли скачивать|надо ли скачивать|зачем (эта|модель|скачивать)|что установлено|какая модель лучше|выбрать модель|модель для|which model|what.*download|need.*download).*")){
   String text=status(c)+(c.ru?
    "\n\nМинимальный набор: одна модель-генератор (если хотите ИИ-картинки) и, по желанию, Qwen для русского ввода и короткого чата либо свой API-ключ для полноценного диалога. Для обработки готового фото, GIF/MP4-приближения и экспорта форматов не скачивайте ничего."
    :"\n\nMinimum: one generator if you want AI images, plus optional Qwen for Russian prompts/short chat or your own API key for a full conversation. Editing a ready photo, GIF/MP4 zoom and format export need no downloads.");
   Reply r=new Reply(text);if(!c.gen())r.act("download:18","download:31","download:34");r.act("models:photo","capabilities");return r;
  }
  // ---------- Open-ended conversation ----------
  if(!c.api&&!c.qwen&&!c.gen()){
   // A small built-in guide when no conversational backend exists. Still try to be useful for creative requests.
   if(s.matches("(?s).*(иде[ия]|придумай|предложи|посоветуй|что подарить|расскажи|объясни|переведи|translate|suggest|ideas|advice).*")){
    return new Reply(c.ru?
     "Для свободных просьб — придумать идеи, рассказать, перевести или обсудить — мне нужен речевой движок. Самый простой способ: нажмите «API», вставьте адрес OpenAI-совместимого сервиса, название модели и свой ключ. Тогда этот чат станет обычным диалогом с историей. Без ключа можно скачать локальную Qwen3 0.6B · 0.64 GB, но она маленькая и отвечает коротко.\n\nА конкретные задачи по фото я уже понимаю без загрузок: «сделай портрет», «перерисую фото в акварель», «как сделать GIF», «какую модель скачать»."
     :"Free-form requests such as ideas, explanations or translation need a conversational engine. Easiest: press API and enter your OpenAI-compatible endpoint, model and key. Without a key you can download local Qwen3 0.6B · 0.64 GB, but it is small and brief.\n\nI already understand concrete photo tasks offline: “make a portrait”, “restyle my photo as watercolour”, “how do I make a GIF?”, “which model should I download?”.");
   }
   return new Reply(c.ru?
    "Пока я понимаю конкретные задачи по приложению и отвечаю на них пошагово. Свободный разговор включится, если нажать «API» и указать OpenAI-совместимый сервис, модель и ключ, либо скачать локальную Qwen3 0.6B · 0.64 GB.\n\nНапишите, например: «Сделай реалистичный портрет», «Как обработать фото без загрузок?», «Как сделать GIF из фото?», «Какая модель нужна для иллюстрации?»."
    :"Right now I handle concrete app tasks with step-by-step guidance. For open conversation, press API and connect an OpenAI-compatible service with your model and key, or download local Qwen3 0.6B · 0.64 GB.\n\nTry: “make a realistic portrait”, “what can I do without downloads?”, “how do I make a GIF from a photo?”, “which model do I need for illustration?”.");
  }
  return general();
 }
 static String ratio(String s){
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("(\\d{1,2})\\s*[:xх×]\\s*(\\d{1,2})").matcher(s);
   return m.find()?m.group(1)+":"+m.group(2):"";
 }
 static String status(Context c){
  StringBuilder b=new StringBuilder();
  b.append(c.ru?"Сейчас на устройстве:\n":"On this device now:\n");
  b.append(c.gen()?"✓ Генератор фото: "+c.installedGenerators()+"\n":"• Генератор фото не установлен — для ИИ-картинок нужна одна модель: Stable Diffusion 1.5 · 4.27 GB или альтернатива (Realistic Vision / DreamShaper, по 2.13 GB).\n");
  b.append(c.qwen?"✓ Локальный помощник Qwen3 0.6B готов.\n":"• Локальный помощник Qwen3 0.6B не скачан (0.64 GB), это не обязательно.\n");
  b.append(c.api?"✓ Подключён API: "+c.apiModel+".\n":"• API не настроен — можно добавить свой совместимый сервис и ключ.\n");
  b.append(c.ru?"✓ Без загрузок: обработка фото, GIF/MP4-приближение, экспорт 7 форматов.":"✓ No downloads needed: photo edits, zoom GIF/MP4, export in 7 formats.");
  return b.toString();
 }
}
