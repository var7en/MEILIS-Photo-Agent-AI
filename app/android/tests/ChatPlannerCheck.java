package ai.savi4;
public class ChatPlannerCheck {
 public static void main(String[] args)throws Exception{
  ChatPlanner.Context none=new ChatPlanner.Context();none.ru=true;
  ChatPlanner.Reply r=ChatPlanner.plan("Какую модель скачать?",none);
  assert r.text!=null&&r.text.contains("Stable Diffusion 1.5")&&r.actions.contains("download:18");
  r=ChatPlanner.plan("Сделай реалистичный портрет",none);
  assert r.text.contains("Realistic Vision")&&r.actions.contains("download:31")&&r.actions.contains("studio")&&"draw".equals(r.mode);
  r=ChatPlanner.plan("Как сделать GIF из фото?",none);
  assert "GIF".equals(r.format)&&r.actions.contains("studio");
  r=ChatPlanner.plan("Убери фон",none);
  assert r.actions.contains("cutout")&&r.text.contains("MODNet");
  assert !ChatPlanner.portraitRequest("не удаляй фон");
  r=ChatPlanner.plan("привет",none);
  assert r.text!=null;
  ChatPlanner.Context api=new ChatPlanner.Context();api.ru=true;api.api=true;api.apiModel="test";
  r=ChatPlanner.plan("расскажи анекдот",api);
  assert r.text==null&&"general".equals(r.kind);
  ChatPlanner.Context ready=new ChatPlanner.Context();ready.ru=true;ready.sd=true;
  r=ChatPlanner.plan("Сделай реалистичный портрет",ready);
  assert !r.actions.contains("download:31")&&r.actions.contains("studio");
  String[] qs={"Как сделать GIF из фото?","Сделай портрет","Переведи слово рассвет","Какие форматы?","API","Настрой API","Что умеешь?","Привет","Убери фон","Увеличь разрешение","Создай 3D","Сгенерируй видео","Музыка","Сепия","Поворот 90","Что установлено?","Что скачать?","открой студию","перерисуй фото в акварель","сделай видео из фото","4:5","jpg","pdf","расскажи историю","africa api test"};
  for(String q:qs){
   ChatPlanner.Context c1=new ChatPlanner.Context();c1.ru=true;
   ChatPlanner.Context c2=new ChatPlanner.Context();c2.ru=true;c2.api=true;c2.apiModel="m";
   ChatPlanner.Context c3=new ChatPlanner.Context();c3.ru=true;c3.sd=true;c3.qwen=true;
   ChatPlanner.plan(q,c1);ChatPlanner.plan(q,c2);ChatPlanner.plan(q,c3);
  }
  r=ChatPlanner.plan("сделай 4:5",none);
  assert "Кадр 4:5".equals(r.prompt)&&"PNG".equals(r.format)&&r.actions.contains("studio")&&r.text.contains("Кадр 4:5");
  r=ChatPlanner.plan("ч/б 9:16",none);
  assert r.prompt.startsWith("ч/б")&&r.prompt.contains("9:16");
  none.hasPhoto=true;
  r=ChatPlanner.plan("Ч/б 4:5 PNG",none);
  assert r.mode.equals("local")&&r.prompt.contains("4:5")&&r.prompt.contains("ч/б")&&r.format.equals("PNG");
  r=ChatPlanner.plan("Зеркально JPG",none);
  assert r.mode.equals("local")&&r.prompt.contains("зеркально")&&r.format.equals("JPG");
  assert ChatPlanner.plan("Убери фон",none).actions.contains("cutout");
  System.out.println("ChatPlanner OK");
 }
}
