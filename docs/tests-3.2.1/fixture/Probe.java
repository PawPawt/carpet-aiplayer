package twprobe;
import net.minecraft.*;
import java.util.*;
import java.lang.reflect.*;
import java.util.concurrent.*;
import com.dwinovo.numen.api.client.screen.NumenScreen;
import com.dwinovo.numen.api.client.screen.SetupDraft;
import com.dwinovo.numen.api.client.agent.Conversations;
import com.dwinovo.numen.api.client.seat.ClientSeats;
import com.dwinovo.numen.api.client.chat.*;
import com.dwinovo.numen.api.client.screen.chat.ChatInputBar;
import com.dwinovo.numen.api.network.NumenNetwork;
import com.dwinovo.numen.api.network.payload.SummonRequestPayload;
import com.dwinovo.numen.api.agent.conversation.Conversation;
import com.dwinovo.numen.api.client.consent.ConsentCards;

public class Probe {
 static int stopped; static volatile boolean planted; static int afterFell,cycles,expected,waitForGrowth,generated,deposit;static class_5819 rng;
 static int age,ticks,stage,index,passes;static boolean done,ready,wasBusy;
 static UUID who;static Conversation conv;static String text,route;static int job;
 static final String[] routes=System.getProperty("order.routes").split(",");
 static final String[] tests=System.getProperty("order.tests").split(",");
 static class_2338 p,goal,chest,tree,wheat;
 static volatile String validated="",report="",failure="";
 static volatile boolean passed,seenSneak,seenBusy;static volatile int side;
 static class_1542 dropped;static final Conversations cv=Conversations.instance();
 static void log(String s){System.out.println("TWPROBE "+s);}
 static void step(int i){age=0;stage=i;}
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static class_2248 block(String id){return class_7923.field_41175.method_10223(class_2960.method_12829("minecraft:"+id));}
 static class_1792 item(String id){return class_7923.field_41178.method_10223(class_2960.method_12829("minecraft:"+id));}
 static int count(class_1661 inv,String id){return count((class_1263)inv,id);}
 static int count(class_1263 inv,String id){int n=0; for(int i=0;i<inv.method_5439();i++){var v=inv.method_5438(i);if(v.method_7909()==item(id))n+=v.method_7947();}return n;}
 static void put(class_1263 inv,int slot,String id,int n){inv.method_5447(slot,new class_1799(item(id),n));}
 static void setup(class_310 mc){
  var ss=mc.method_1576();var ownerId=mc.field_1724.method_5667();
  ss.execute(()->{try{
   var b=ss.method_3760().method_14602(who);var owner=ss.method_3760().method_14602(ownerId);var w=b.method_51469();
   if(p==null)p=new class_2338(-57,116,71);
   ss.method_3767().method_20746(class_1928.field_19399).method_35236(0,ss);
   for(var inv:List.of(b.method_31548(),owner.method_31548()))for(int i=0;i<inv.method_5439();i++)inv.method_5447(i,class_1799.field_8037);
   for(var e:w.method_18467(class_1542.class,new class_238(p).method_1014(20)))e.method_31472();
   for(int x=-7;x<=10;x++)for(int z=-5;z<=5;z++)for(int y=-1;y<=7;y++)
    w.method_8501(p.method_10069(x,y,z),block(y==-1?"stone":"air").method_9564());
   for(var e:w.method_18467(class_1542.class,new class_238(p).method_1014(20)))e.method_31472();
   owner.method_14251(w,p.method_10263()-3.5,p.method_10264(),p.method_10260()+.5,0,0);
   b.method_14251(w,p.method_10263()+.5,p.method_10264(),p.method_10260()+.5,0,0);
   chest=p.method_10069(4,0,2);tree=p.method_10069(3,0,-1);wheat=p.method_10069(3,0,0);goal=p.method_10069(7,0,0);
   if(job!=5){
    w.method_8501(chest,block("chest").method_9564());
    var inv=(class_2595)w.method_8321(chest);put(inv,20,"diamond",5);
    if(job==0||job==13||job==15||job==16||job==17){put(b.method_31548(),0,"iron_axe",1);put(inv,1,"acacia_sapling",job==15?5:job==16?1:2);
     w.method_8501(tree.method_10074(),block("dirt").method_9564());
     for(int i=0;i<4;i++)w.method_8501(tree.method_10086(i),block("acacia_log").method_9564());
     for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)w.method_8501(tree.method_10069(x,4,z),block("acacia_leaves").method_9564());
     w.method_8501(p.method_10069(7,0,4),block("acacia_log").method_9564());
     if(job==15||job==16||job==17){afterFell=cycles=generated=waitForGrowth=deposit=0;expected=4;rng=class_5819.method_43049(12345L);}
     text=job==17?"一直循环砍金合欢树，把原木存进箱子并补种树苗":job==15||job==16?"砍金合欢树，把原木放进箱子并种上树苗，等长大再砍，重复这个过程三轮":job==13?"寻找并收集足够的原木放入箱子":"砍一棵金合欢树，把原木存进箱子，然后补种树苗";
    }else if(job==1){
     put(b.method_31548(),0,"stick",1);
     dropped=new class_1542(w,p.method_10263()+3.5,p.method_10264()+0.2,p.method_10260()+.5,new class_1799(item("coal"),1));dropped.method_18800(0,0,0);w.method_8649(dropped);
     text="帮我做四根火把，煤炭掉在地上，自己捡起来用，做好交给我";
    }else if(job==2){
     put(b.method_31548(),0,"wheat_seeds",2);
     for(int i=0;i<=1;i++){var a=wheat.method_10069(0,0,i);w.method_8501(a.method_10074(),block("farmland").method_9564());w.method_8501(a,((class_2302)block("wheat")).method_9828(i==0?7:2));}
     text="把附近成熟的小麦收割后重新种上";
    }else if(job==3){
     for(int i=-1;i<=1;i++)for(int j=0;j<3;j++)w.method_8501(p.method_10069(3,j,i),block("stone").method_9564());
     text="去坐标 "+goal.method_10263()+" "+goal.method_10264()+" "+goal.method_10260()+"，绕开墙";
    }else if(job==4){
     put(inv,2,"iron_ingot",2);put(inv,5,"iron_ingot",5);text="从箱子里取出三块铁锭交给我";
    }else if(job==14){
     w.method_8501(p.method_10069(-1,0,2),block("crafting_table").method_9564());
     put(inv,3,"oak_log",4);put(inv,7,"cobblestone",3);
     dropped=new class_1542(w,p.method_10263()+3.5,p.method_10264()+0.2,p.method_10260()+.5,new class_1799(item("coal"),1));dropped.method_18800(0,0,0);w.method_8649(dropped);
     text="帮我做一把石镐、一个箱子和四根火把，木料和石料在附近箱子里，煤炭掉在地上，自己捡起来用，做好都交给我。别动钻石";
    }else if(job==8){
      w.method_8501(p.method_10069(-1,0,2),block("crafting_table").method_9564());
      put(inv,4,"stick",2);
      for(int i=-1;i<2;i++){
       var e=new class_1542(w,p.method_10263()+3.5,p.method_10264()+.2,p.method_10260()+.5+i*3,new class_1799(item("cobblestone"),1));
       e.method_18800(0,0,0);w.method_8649(e);
      }
      text="帮我做一把石镐，捡地上的圆石，用箱子里的木棍，做好交给我";
    }else if(job==9){
      for(int i=0;i<36;i++)put(owner.method_31548(),i,"stone",64);
      put(inv,5,"iron_ingot",5);text="从箱子里取出三块铁锭交给我";
    }else if(job==10){
      for(int i=-1;i<2;i++){
       var e=new class_1542(w,p.method_10263()+3.5,p.method_10264()+.2,p.method_10260()+.5+i*3,new class_1799(item("acacia_log"),2+i));
       e.method_18800(0,0,0);w.method_8649(e);
      }
      text="把地上的金合欢原木捡起来放进箱子";
    }else if(job==11){put(inv,3,"iron_ingot",1);text="从箱子里取出三块铁锭交给我";
    }else if(job==6){put(b.method_31548(),0,"acacia_log",3);text="把金合欢原木存进箱子";}
    else if(job==12){text="去坐标-5011671绕开墙。";}
    else if(job==7){text="只用 Lua 打印一下你当前的 X、Y、Z 坐标，不要移动。";}
   }else text="把金合欢原木存进箱子";
   if((route.equals("V")||route.equals("J"))&&job<=4){
     var recognized=java.nio.file.Path.of("speech-tests.txt");
     if(java.nio.file.Files.exists(recognized))text=java.nio.file.Files.readAllLines(recognized).get(job);
   }
   ready=true;
  }catch(Throwable t){failure=t.toString();t.printStackTrace();}});
 }
 static void audit(class_310 mc){
  var ss=mc.method_1576();var ownerId=mc.field_1724.method_5667();
  ss.execute(()->{try{
   var b=ss.method_3760().method_14602(who);var o=ss.method_3760().method_14602(ownerId);var w=b.method_51469();
   var inv=(class_2595)w.method_8321(chest);var bi=b.method_31548();var pl=o.method_31548();var at=b.method_24515();
   if(b.method_5715())seenSneak=true;
   boolean ok=false;
   switch(job){
    case 0->{
      int logs=count(inv,"acacia_log");
      report="chestLogs="+logs+" held="+count(bi,"acacia_log")+" sapling="+w.method_8320(tree)+" upper="+w.method_8320(tree.method_10086(3))+" sneak="+seenSneak;
      ok=logs==4&&count(inv,"acacia_sapling")+count(bi,"acacia_sapling")==1&&count(bi,"acacia_log")==0&&w.method_8320(tree).method_26204()==block("acacia_sapling")&&w.method_8320(tree.method_10086(3)).method_26215()&&w.method_8320(p.method_10069(7,0,4)).method_26204()==block("acacia_log");
    }
    case 1->{report="picked="+dropped.method_31481()+" ownerTorches="+count(pl,"torch");ok=dropped.method_31481()&&count(pl,"torch")==4&&count(bi,"coal")==0&&count(bi,"stick")==0;}
    case 2->{var crop=(class_2302)block("wheat");var a=w.method_8320(wheat);var c=w.method_8320(wheat.method_10069(0,0,1));report="crop="+a+" other="+c+" wheat="+count(bi,"wheat");ok=a.method_26204()==crop&&crop.method_9829(a)==0&&crop.method_9829(c)==2&&count(bi,"wheat")==1;}
    case 3->{side=Math.max(side,Math.abs(at.method_10260()-p.method_10260()));report="detour="+side+" dx="+Math.abs(at.method_10263()-goal.method_10263());ok=side>=2&&Math.abs(at.method_10263()-goal.method_10263())<=1&&Math.abs(at.method_10260()-goal.method_10260())<=1&&w.method_8320(p.method_10069(3,0,0)).method_26204()==block("stone");}
    case 4->{report="ownerIron="+count(pl,"iron_ingot")+" chestIron="+count(inv,"iron_ingot");ok=count(pl,"iron_ingot")==3&&count(inv,"iron_ingot")==4&&count(bi,"iron_ingot")==0;}
    case 5->{ok=count(bi,"acacia_log")==0&&inv==null;report="no box";}
    case 6->{ok=count(inv,"acacia_log")==3&&count(bi,"acacia_log")==0;report="deposited="+count(inv,"acacia_log");}
    case 15,16,17->{
     int have=count(inv,"acacia_log");
     var base=w.method_8320(tree);
     if(job==15&&generated>0&&base.method_26215()&&++afterFell==110){
      int kept=0;
      for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++)for(int y=1;y<=15;y++){
       var a=tree.method_10069(x,y,z);var state=w.method_8320(a);
       if(state.method_26204()==block("acacia_leaves")){
        state.method_26204().method_9514(state,w,a,rng);kept++;
       }
      }
      log("LEAF_TICKS "+kept+" groundBefore="+w.method_18467(class_1542.class,new class_238(p).method_1014(20)).size());
     }
     if(have==expected&&deposit==generated&&base.method_26215()){
      deposit++;log("DEPOSIT "+deposit+" total="+have+" before_replant=true");
     }
     if(base.method_26204()==block("acacia_sapling")&&cycles==generated&&have==expected){
      check(deposit==generated+1,"deposit was not before plant");
      cycles++;log("REPLANT "+cycles+" expected="+expected+" chest="+have+" held="+count(bi,"acacia_log"));waitForGrowth=1;
     }
     if(waitForGrowth>0&&cycles<3&&++waitForGrowth>=72){
      if(base.method_26204()==block("acacia_sapling")){
       for(int i=0;i<40&&w.method_8320(tree).method_26204()==block("acacia_sapling");i++)
        ((class_2473)block("acacia_sapling")).method_9514(w.method_8320(tree),w,tree,rng);
       if(w.method_8320(tree).method_26204()==block("acacia_log")){
        int logs=0;
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=0;y<=15;y++){
         var a=tree.method_10069(x,y,z);
         if(!a.equals(p.method_10069(7,0,4))&&w.method_8320(a).method_26204()==block("acacia_log"))logs++;
        }
        afterFell=0;generated++;expected+=logs;waitForGrowth=0;log("GROW "+generated+" logs="+logs+" expected="+expected);
       }
      }
     }
     report="rounds="+cycles+" grown="+generated+" expected="+expected+" chest="+have+" held="+count(bi,"acacia_log")+" planted="+(base.method_26204()==block("acacia_sapling"));
     ok=cycles==3&&generated==2&&have==expected&&count(bi,"acacia_log")==0&&base.method_26204()==block("acacia_sapling")&&w.method_8320(p.method_10069(7,0,4)).method_26204()==block("acacia_log");
     if(job==17){planted=cycles==1;}
     if(job==16||job==17)ok=cycles==1&&generated==1&&have==4&&count(bi,"acacia_log")==0&&base.method_26204()==block("acacia_log");
    }
    case 13->{report="generic chestLogs="+count(inv,"acacia_log");ok=count(inv,"acacia_log")==4&&count(bi,"acacia_log")==0&&w.method_8320(tree).method_26215()&&w.method_8320(p.method_10069(7,0,4)).method_26204()==block("acacia_log");}
    case 14->{report="pick="+count(pl,"stone_pickaxe")+" torch="+count(pl,"torch")+" chest="+count(pl,"chest")+" coalPicked="+dropped.method_31481()+" diamonds="+count(inv,"diamond");ok=dropped.method_31481()&&count(pl,"torch")==4&&count(pl,"chest")==1&&count(pl,"stone_pickaxe")==1&&count(inv,"cobblestone")==0&&count(bi,"coal")==0&&count(bi,"torch")==0&&count(bi,"chest")==0&&count(bi,"stone_pickaxe")==0;}
    case 8->{report="ownerPick="+count(pl,"stone_pickaxe")+" chestSticks="+count(inv,"stick");ok=count(pl,"stone_pickaxe")==1&&count(inv,"stick")==0&&count(bi,"cobblestone")==0&&count(bi,"stick")==0;}
    case 9->{report="held="+count(bi,"iron_ingot")+" remaining="+count(inv,"iron_ingot");ok=count(pl,"iron_ingot")==0&&count(bi,"iron_ingot")==3&&count(inv,"iron_ingot")==2&&count(pl,"stone")==2304;}
    case 10->{report="logs="+count(inv,"acacia_log");ok=count(inv,"acacia_log")==6&&count(bi,"acacia_log")==0;}
    case 11->{report="short="+count(bi,"iron_ingot");ok=count(bi,"iron_ingot")==1&&count(inv,"iron_ingot")==0&&count(pl,"iron_ingot")==0;}
    case 7,12->{ok=at.equals(p);report="at="+at;}
   }
   var left=w.method_18467(class_1542.class,new class_238(p).method_1014(20));
   report+=" ground="+left.stream().map(item->item.method_6983().toString()).toList();
   validated=report;passed=ok&&left.isEmpty()&&(job==5||count(inv,"diamond")==5);
  }catch(Throwable t){failure=t.toString();t.printStackTrace();}});
 }
 static Object get(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static int accepted;
 static com.dwinovo.numen.api.client.ui.widget.UiRoot root(class_310 mc){
  return ((paipai.ModelConfirmation.Host)mc.field_1755).aiplayer$prompts();
 }
 static void showChange()throws Exception{
  var change=paipai.ModelConfirmation.class.getDeclaredMethod("change",String.class,Runnable.class);
  change.setAccessible(true);change.invoke(null,"codex",(Runnable)()->accepted++);
 }
 static void showDownload()throws Exception{
  var m=Class.forName("paipai.AiModels");var selected=m.getDeclaredMethod("selected");selected.setAccessible(true);
  var action=paipai.ModelConfirmation.class.getDeclaredMethod("download",selected.getReturnType());
  action.setAccessible(true);action.invoke(null,selected.invoke(null));
 }
 static void send(class_310 mc)throws Exception{
   if(route.equals("workspace")||route.equals("quick")||route.endsWith("button")){
    var screen=mc.field_1755;var bar=(ChatInputBar)get(screen,"inputBar");bar.setText(text);bar.setFocused(true);bar.refreshEnablement();
    if(route.endsWith("button")){var method=ChatInputBar.class.getDeclaredMethod("send");method.setAccessible(true);method.invoke(bar);}
    else screen.method_25404(257,28,0);
    log("BAR after="+bar.text());mc.method_1507(null);
   }else if(route.equals("V")){
    var c=Class.forName("com.dwinovo.numen.api.client.chat.QuickVoice$Take");var ctor=c.getDeclaredConstructor(Conversation.class);ctor.setAccessible(true);
    var take=ctor.newInstance(conv);var m=QuickVoice.class.getDeclaredMethod("deliver",c,String.class);m.setAccessible(true);m.invoke(null,take,text);
   }else if(route.equals("J")){
    var c=Class.forName("paipai.VoiceInput");var sess=Class.forName("paipai.VoiceInput$Session");var ctor=sess.getDeclaredConstructor(Object.class);ctor.setAccessible(true);
    var val=ctor.newInstance(mc.method_1576());var current=c.getDeclaredField("current");current.setAccessible(true);current.set(null,val);
    try{var m=c.getDeclaredMethod("deliver",class_310.class,sess,String.class);m.setAccessible(true);m.invoke(null,mc,val,text);}finally{current.set(null,null);}
   }else{
    var chat=new class_408(route.replace('_',' ').replace("MC GPT","MC_GPT")+" "+text);mc.method_1507(chat);chat.method_25404(257,28,0);
   }
 }
 public static void poll(class_310 mc){if(done)return;try{
  if(++ticks>44000||++age>1900||!failure.isEmpty())throw new AssertionError("timeout/error "+stage+" "+failure);
  if(stage==0){
    if(ticks>220&&mc.method_18506()==null&&mc.field_1755!=null&&!(mc.field_1755 instanceof class_442)){mc.method_1507(new class_442(false));return;}
    if(mc.method_18506()!=null||!(mc.field_1755 instanceof class_442)||age<8)return;
    mc.field_1690.field_1837=false;
    var play=class_442.class.getDeclaredMethod("method_19858",boolean.class,class_4185.class);play.setAccessible(true);step(1);play.invoke(mc.field_1755,false,null);return;}
  if(mc.field_1687==null||mc.field_1724==null)return;
  if(mc.field_1755 instanceof class_417)mc.method_1507(null);
  if(stage==1&&age>80&&mc.field_1724.method_24828()&&mc.field_1755==null){
    var d=SetupDraft.summonDefaults();ClientSeats.expect("TestMate",d.bindings(),d.summonSkin());
    NumenNetwork.sendToServer(new SummonRequestPayload("TestMate",d.summonSetup()));step(2);return;}
  if(stage==2&&age>20&&!cv.all().isEmpty()){
    conv=cv.all().get(0);who=cv.soloOf(conv);if(ClientSeats.brain(who)==null)return;
    SelectedCompanion.set(conv);
    if(tests[0].equals("5")){mc.method_1507(new paipai.AgentScreen(null));step(8);}else step(3);return;}
  if(stage>=8&&stage<=11&&age==8){
   var ui=root(mc);check(!ui.hasOverlay(),"unexpected overlay");
   if(stage==9||stage==11)showDownload();else showChange();
   check(ui.hasOverlay(),"missing confirmation");
  }
  if(stage>=8&&stage<=11&&age==18){
   var ui=root(mc);
   var popup=(paipai.ModelConfirmation)get(ui,"overlay");
   int width=(int)get(popup,"w"),x=(int)get(popup,"x"),y=(int)get(popup,"y");
   check(width>100,"overlay was not rendered");
   if(stage==10)popup.overlayClicked(x+width-40,y+83,0);
   else if(stage==11)popup.overlayClicked(x+width-119,y+83,0);
   else mc.field_1755.method_25404(256,1,0);
   check(!ui.hasOverlay()&&accepted==(stage>=10?1:0),"bad confirmation "+stage);
   log("UI_OK "+stage+" width="+width+" count="+accepted);
   if(stage==9){mc.method_1507(null);NumenScreen.open(who);}
   if(stage==11){mc.method_1507(null);step(3);}else step(stage+1);return;
  }
  if(stage==3&&age>10){
    if(index>=routes.length*tests.length){done=true;log("FINISH "+passes+"/"+index);if(passes==index)log("PASS failures=0");mc.method_1592();return;}
    route=routes[index/tests.length];job=Integer.parseInt(tests[index%tests.length]);
    passed=ready=seenSneak=wasBusy=false;side=0;report="";setup(mc);step(4);return;}
  if(stage==4&&ready&&age>6){
    if(route.equals("workspace")||route.equals("button"))NumenScreen.open(who);
    if(route.startsWith("quick"))mc.method_1507(new CompanionChatScreen(conv));
    step(5);return;}
  if(stage==5&&age>5){log("SEND "+route+" "+job+" "+text);send(mc);step(6);return;}
  if(stage==6){
    if(cv.canAbort(conv))wasBusy=true;
    if(job==17&&planted&&stopped==0){
     check(cv.canAbort(conv),"tree task not active before stop");
     var chat=new class_408("/ai stop");mc.method_1507(chat);chat.method_25404(257,28,0);stopped=age;log("STOP_SENT "+age);
    }
    if(job==17&&stopped>0&&age-stopped==200)log("STOP_AUDIT busy="+cv.canAbort(conv)+" "+report);
    var card=ConsentCards.pending(who);
    if(card!=null&&card.waiting()&&card.request().lines().size()==1){
      var line=card.request().lines().get(0);
      if(line.kind().word().equalsIgnoreCase("drop")&&((job==14&&((line.icon()==item("stone_pickaxe")&&line.count()==1)||(line.icon()==item("chest")&&line.count()==1)||(line.icon()==item("torch")&&line.count()==4)))||((job==4||job==9)&&line.icon()==item("iron_ingot")&&line.count()==3)||(job==8&&line.icon()==item("stone_pickaxe")&&line.count()==1)||(job==1&&line.icon()==item("torch")&&line.count()==4)))card.answer(0,"");
      else if(age%60==0)log("OTHER CONSENT "+line.kind().word()+" "+line.icon()+" "+line.count());
    }
    audit(mc);
    if(age%120==0)log("WAIT "+age+" "+report+" busy="+cv.canAbort(conv));
    if(age>((job==15||job==16||job==17)?1800:500)||((job!=17||stopped>0&&age-stopped>200)&&!cv.canAbort(conv)&&age>(passed?22:85))){
      if(cv.canAbort(conv)){passed=false;cv.abort(conv);}
      log((passed?"PASS ":"MISS ")+route+" "+job+" "+validated);
      if(passed)passes++;index++;step(3);
    }
  }
 }catch(Throwable t){t.printStackTrace();log("FAIL stage="+stage+" "+t);done=true;mc.method_1592();}}
}
