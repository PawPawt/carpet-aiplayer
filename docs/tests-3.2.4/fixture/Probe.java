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
 static int phase,mark;static volatile boolean near,ripe,back,doneCrop;static volatile int grownLogs,logCount;
 static void say(String line){log("FOLLOW "+job+" "+line);check(cv.say(conv,line),"rejected continuation");phase++;mark=age;}
 static void stopPlan(class_310 mc){var ch=new class_408("/ai stop");mc.method_1507(ch);ch.method_25404(257,28,0);}
 static String[] items={"iron_ingot","gold_ingot","copper_ingot","apple","bread","stick"};
 static int stopped; static volatile boolean planted; static int afterFell,cycles,expected,waitForGrowth,generated,deposit;static class_5819 rng;
 static int idleTicks,age,ticks,stage,index,passes;static boolean done,ready,wasBusy;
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
     if(java.nio.file.Files.exists(java.nio.file.Path.of("config/carpet-aiplayer/allow-all-companion-actions.enabled"))){
        var perms=com.dwinovo.numen.api.permission.PermissionStore.of(ss,ownerId).settingsOf(who);
        for(var v:com.dwinovo.numen.permission.Verb.values())
            check(perms.tier(v)==com.dwinovo.numen.permission.Tier.ALLOW,"not allowed "+v);
        check(!paipai.OwnerPermissions.enabled(who),"not the owner");
        log("OWNER_ALLOW "+com.dwinovo.numen.permission.Verb.values().length);
     }
   ss.method_3767().method_20746(class_1928.field_19399).method_35236(0,ss);
   for(var inv:List.of(b.method_31548(),owner.method_31548()))for(int i=0;i<inv.method_5439();i++)inv.method_5447(i,class_1799.field_8037);
   for(var e:w.method_18467(class_1542.class,new class_238(p).method_1014(20)))e.method_31472();
   for(int x=-12;x<=25;x++)for(int z=-13;z<=13;z++)for(int y=-1;y<=7;y++)
    w.method_8501(p.method_10069(x,y,z),block(y==-1?"stone":"air").method_9564());
   for(var e:w.method_18467(class_1542.class,new class_238(p).method_1014(20)))e.method_31472();
   owner.method_14251(w,p.method_10263()-3.5,p.method_10264(),p.method_10260()+.5,0,0);
   b.method_14251(w,p.method_10263()+.5,p.method_10264(),p.method_10260()+.5,0,0);
   chest=p.method_10069(4,0,2);tree=p.method_10069(3,0,-1);wheat=p.method_10069(3,0,0);goal=p.method_10069(7,0,0);
   if(job!=5){
    w.method_8501(chest,block("chest").method_9564());
    var inv=(class_2595)w.method_8321(chest);put(inv,20,"diamond",5);
    if(job>=20&&job<=29||job==0||job==13||job==15||job==16||job==17||job==18||job==19||job==36){put(b.method_31548(),0,"iron_axe",1);put(inv,1,"acacia_sapling",(job==15||job==18)?5:job==16?1:2);
     w.method_8501(tree.method_10074(),block("dirt").method_9564());
     for(int i=0;i<4;i++)w.method_8501(tree.method_10086(i),block("acacia_log").method_9564());
     for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)w.method_8501(tree.method_10069(x,4,z),block("acacia_leaves").method_9564());
     w.method_8501(p.method_10069(7,0,4),block("acacia_log").method_9564());
     if(job==15||job==16||job==17||job==18||job==19||job==36){planted=false;mark=stopped=afterFell=cycles=generated=waitForGrowth=deposit=0;expected=4;rng=class_5819.method_43049(12345L);}
     text=job==18?"那你就去收集原木然后收集到箱子中 然后再重新种上 一直循环":job==19?"林场麻烦你打理一下，木头归到箱子，树苗栽回去，周而复始":job==17?"一直循环砍金合欢树，把原木存进箱子并补种树苗":job==15||job==16?"砍金合欢树，把原木放进箱子并种上树苗，等长大再砍，重复这个过程三轮":job==13?"寻找并收集足够的原木放入箱子":"砍一棵金合欢树，把原木存进箱子，然后补种树苗";
     if(job==36){
       text="砍金合欢树，把原木存箱后重新种上，重复两轮";
       dropped=new class_1542(w,p.method_10263()+8.5,p.method_10264()+.2,p.method_10260()+.5,new class_1799(item("acacia_log"),1));
       dropped.method_18800(0,0,0);w.method_8649(dropped);
      }else if(job>=20){
      mark=phase=stopped=logCount=grownLogs=afterFell=0;near=ripe=back=doneCrop=false;rng=class_5819.method_43049(12345L);
      text=switch(job){
       case 20->"帮我一直砍树";case 21->"你就在这里守着这些树";
       case 22->"帮我搞点木头存起来";case 23->"以后这片林子就交给你了";
       case 24,27->"帮我一直砍树";
       case 25->"你就在这里守着这些树";
       case 29->"长出来就砍掉，再种上";case 26,28->"砍金合欢树，把原木存箱后重新种上，一直循环";
       default->"帮我一直砍树";
      };
      if(job==21||job==25){
       for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int j=0;j<5;j++)w.method_8501(tree.method_10069(x,j,z),block("air").method_9564());
       w.method_8501(tree,block("acacia_sapling").method_9564());
      }
      if(job==24||job==27){
       b.method_31548().method_5447(0,class_1799.field_8037);
       if(job==24){put(b.method_31548(),2,"oak_planks",3);put(b.method_31548(),3,"stick",2);}
       w.method_8501(p.method_10069(-1,0,2),block("crafting_table").method_9564());
      }
      if(job==25){
       for(int k=0;k<2;k++){var a=p.method_10069(-2,0,3-k*5);w.method_8501(a,block("chest").method_9564());
        var store=(class_2595)w.method_8321(a);for(int j=0;j<27;j++)put(store,j,"oak_log",64);
       }
      }
     }
    }else if(job==50||job==51){
       put(inv,0,"iron_ingot",11);put(inv,1,"gold_ingot",job==50?3:7);
       text="看一下旁边箱子里有几个金锭，从这个箱子里取出同样数量的铁锭，留在你自己的背包里。别取金锭。";
    }else if(job==52){
       put(inv,0,"iron_ingot",7);put(inv,1,"gold_ingot",5);
       text="从旁边箱子取出4个铁锭到你自己背包，等20秒后再从箱子取2个金锭。最后你身上要有4铁2金，不要交给别人。";
    }else if(job==54){
       put(inv,0,"apple",10);put(inv,1,"stick",4);
       text="把箱子里的苹果拿一半放你背包里，顺便把箱子里的木棍全部拿出来。";
    }else if(job==44){put(inv,0,"iron_ingot",64);put(inv,1,"iron_ingot",6);text="从箱子里取70块铁锭交给我";}else if(job==40){
     for(int i=0;i<items.length;i++)put(inv,i,items[i],9);
     text="从箱子里拿一块铁锭、两块金锭、三块铜锭、四个苹果、五个面包、六根木棍，全部交给我";
    }else if(job==41||job==42){
     put(inv,7,"iron_ingot",1);
     if(job==41){
       var far=p.method_10069(22,0,2);
       w.method_8501(far,block("chest").method_9564());
       put((class_2595)w.method_8321(far),0,"iron_ingot",2);
       text="从箱子里捎三块铁锭给我";
     }else{put(inv,6,"apple",4);text="先把箱子里一个苹果给我，再取三块铁锭给我";}
    }else if(job>=30){
     put(b.method_31548(),0,"wheat_seeds",2);
     put(inv,7,"iron_ingot",job==32?1:5);
     for(int i=0;i<=1;i++){var a=wheat.method_10069(0,0,i);w.method_8501(a.method_10074(),block("farmland").method_9564());w.method_8501(a,((class_2302)block("wheat")).method_9828(i==0&&job!=33?7:2));}
     text=job==30||job==33?"先把熟了的小麦收了补种，再从箱子里捎三块铁锭给我":"先去箱子里拿三块铁锭给我，然后把小麦收了重新种上";
     if(job==34||job==35){
        text="麦田里金黄的那批先入袋，空出来的地接着播小麦。接下来把散落的原木拾掇进箱，最后劳驾从储物箱给我递三块铁锭";
        if(job==34)for(int i=-1;i<2;i++){
          var e=new class_1542(w,p.method_10263()+3.5,p.method_10264()+.2,p.method_10260()+.5+i*3,new class_1799(item("acacia_log"),2+i));
          e.method_18800(0,0,0);w.method_8649(e);
        }
       }
      }else if(job==1){
     put(b.method_31548(),0,"stick",1);
     dropped=new class_1542(w,p.method_10263()+3.5,p.method_10264()+0.2,p.method_10260()+.5,new class_1799(item("coal"),1));dropped.method_18800(0,0,0);w.method_8649(dropped);
     text="帮我做四根火把，煤炭掉在地上，自己捡起来用，做好交给我";
    }else if(job==2){
     put(b.method_31548(),0,"wheat_seeds",2);
     for(int i=0;i<=1;i++){var a=wheat.method_10069(0,0,i);w.method_8501(a.method_10074(),block("farmland").method_9564());w.method_8501(a,((class_2302)block("wheat")).method_9828(i==0?7:2));}
     text="田里熟透的小麦麻烦收一收，原地再播种";
    }else if(job==3){
     for(int i=-1;i<=1;i++)for(int j=0;j<3;j++)w.method_8501(p.method_10069(3,j,i),block("stone").method_9564());
     text="去坐标 "+goal.method_10263()+" "+goal.method_10264()+" "+goal.method_10260()+"，绕开墙";
    }else if(job==4){
     put(inv,2,"iron_ingot",2);put(inv,5,"iron_ingot",5);text="给我从箱子里捎三块铁锭过来";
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
      put(inv,5,"iron_ingot",5);text="给我从箱子里捎三块铁锭过来";
    }else if(job==10){
      for(int i=-1;i<2;i++){
       var e=new class_1542(w,p.method_10263()+3.5,p.method_10264()+.2,p.method_10260()+.5+i*3,new class_1799(item("acacia_log"),2+i));
       e.method_18800(0,0,0);w.method_8649(e);
      }
      w.method_8501(tree,block("acacia_log").method_9564());
     put(b.method_31548(),0,"acacia_log",2);
     text="只捡地上的原木放进箱子，别砍树";
    }else if(job==11){put(inv,3,"iron_ingot",1);text="给我从箱子里捎三块铁锭过来";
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
    case 50,51,52,53,54->{
       int n=job==50?3:7;
       int iron=count(bi,"iron_ingot"),gold=count(bi,"gold_ingot");
       report="bot="+iron+"/"+gold+" chest="+count(inv,"iron_ingot")+"/"+count(inv,"gold_ingot")+" apples="+count(bi,"apple")+" sticks="+count(bi,"stick");
       ok=job==54?count(inv,"apple")==5&&count(bi,"apple")==5&&count(bi,"stick")==4&&count(inv,"stick")==0:
          job==52||job==53?iron==4&&gold==(job==52?0:2)&&count(inv,"iron_ingot")==3&&count(inv,"gold_ingot")== (job==52?5:3):
          iron==n&&gold==0&&count(inv,"iron_ingot")==11-n&&count(inv,"gold_ingot")==n;
    }
    case 44->{report="iron="+count(pl,"iron_ingot")+" held="+count(bi,"iron_ingot")+" left="+count(inv,"iron_ingot");ok=count(pl,"iron_ingot")==70&&count(inv,"iron_ingot")==0&&count(bi,"iron_ingot")==0;} case 40->{
      ok=true;report="";
      for(int i=0;i<items.length;i++){
        String it=items[i];report+=it+"="+count(pl,it)+"/"+count(inv,it)+"/"+count(bi,it)+" ";
        ok&=count(pl,it)==i+1&&count(inv,it)==8-i&&count(bi,it)==0;
      }
    }
    case 41,42,43->{
      int far=job==41?count((class_2595)w.method_8321(p.method_10069(22,0,2)),"iron_ingot"):0;
      report="iron="+count(pl,"iron_ingot")+" held="+count(bi,"iron_ingot")+" near="+count(inv,"iron_ingot")+" far="+far+" apples="+count(pl,"apple")+"/"+count(inv,"apple");
      ok=far==0&&count(inv,"iron_ingot")==0&&count(pl,"iron_ingot")== (job==42?0:3)&&count(bi,"iron_ingot")== (job==42?1:0)
        &&(job==41||count(pl,"apple")==1&&count(inv,"apple")==3);
    }
    case 30,31,32,33,34,35->{
     var crop=(class_2302)block("wheat");var state=w.method_8320(wheat);
     int stage=state.method_26204()==crop?crop.method_9829(state):-1;
     int iron=count(pl,"iron_ingot"),stock=count(inv,"iron_ingot"),held=count(bi,"iron_ingot");
     report="crop="+stage+" wheat="+count(bi,"wheat")+" ownerIron="+iron+" stock="+stock+" held="+held;
     ok=job==33?stage==2&&iron==0&&stock==5:job==32?stage==7&&iron==0&&held==1&&stock==0:stage==0&&iron==3&&stock==2&&count(bi,"wheat")==1;
       if(job>=34){
         int logs=count(inv,"acacia_log");report+=" logs="+logs;
         ok=stage==0&&count(bi,"wheat")==1&&held==0&&count(bi,"acacia_log")==0&&
             (job==34?logs==6&&iron==3&&stock==2:logs==0&&iron==0&&stock==5);
       }
    }
    case 20,21,22,23,24,25,26,27,28,29->{
     var base=w.method_8320(tree);
     boolean sap=base.method_26204()==block("acacia_sapling");
     int chestLogs=count(inv,"acacia_log"),held=count(bi,"acacia_log");
     back=sap;ripe=base.method_26204()==block("acacia_log");
     near=b.method_5858(o)<9;logCount=chestLogs+held;
     if(((job==21&&phase==1)||(job==26||job==28)&&phase==2)&&age-mark>=45&&sap&&grownLogs==0){
      for(int i=0;i<40&&w.method_8320(tree).method_26204()==block("acacia_sapling");i++)
       ((class_2473)block("acacia_sapling")).method_9514(w.method_8320(tree),w,tree,rng);
      if(w.method_8320(tree).method_26204()==block("acacia_log")){
       int logs=0;for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=0;y<=15;y++){
         var a=tree.method_10069(x,y,z);if(!a.equals(p.method_10069(7,0,4))&&w.method_8320(a).method_26204()==block("acacia_log"))logs++;
       }
       grownLogs=logs;log("GROWN job="+job+" logs="+grownLogs);
      }
     }
     if(grownLogs>0&&base.method_26215()&&++afterFell==65){
      for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++)for(int y=1;y<=15;y++){
       var a=tree.method_10069(x,y,z);var state=w.method_8320(a);
       if(state.method_26204()==block("acacia_leaves"))state.method_26204().method_9514(state,w,a,rng);
      }
     }
     int axes=count(bi,"wooden_axe");
     report="job="+job+" phase="+phase+" held="+held+" chest="+chestLogs+" sap="+sap+" near="+near+" woodAxes="+axes+" liveTree="+ripe;
     ok=switch(job){
      case 29 ->phase==1&&held==4&&sap&&chestLogs==0;
      case 20 ->held==4&&sap&&chestLogs==0;
      case 21 ->phase>=1&&grownLogs>0&&held==grownLogs&&sap&&chestLogs==0;
      case 22 ->chestLogs==4&&held==0;
      case 23 ->phase==1&&chestLogs==4&&sap;
      case 24 ->phase>=1&&held==4&&axes==1&&sap&&count(bi,"oak_planks")==0&&count(bi,"stick")==0;
      case 25 ->phase==3&&held==0&&chestLogs==0&&sap;
      case 26,28 ->phase==2&&grownLogs>0&&held==0&&chestLogs==4+grownLogs&&sap;
      case 27 ->phase==1&&held==0&&axes==0&&ripe;
      default->false;
     };
    }
    case 36->{
      var base=w.method_8320(tree);
      if(base.method_26215()&&count(bi,"acacia_log")>=1&&afterFell==0){
         afterFell=20;dropped.method_31472();log("REMOVE_DROP tracked=1 after_first_pickup");
      }
      int n=count(inv,"acacia_log");
      if(n==4&&base.method_26204()==block("acacia_sapling")&&++waitForGrowth==65){
          for(int i=0;i<4;i++)w.method_8501(tree.method_10069(0,i,0),block("acacia_log").method_9564());
          log("SECOND_TRUNK 4");
        }
        ok=afterFell>=20&&n==8&&count(bi,"acacia_log")==0&&base.method_26204()==block("acacia_sapling");
      report="removed=1 chest="+n+" planted="+(base.method_26204()==block("acacia_sapling"));
    }
    case 15,16,17,18,19->{
     int have=count(inv,"acacia_log");
     var base=w.method_8320(tree);
     if((job==15||job==18)&&generated>0&&base.method_26215()&&++afterFell==110){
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
     if(job==17||job==18||job==19){planted=cycles==(job==18?3:1);}
     if(job==16||job==17||job==19)ok=cycles==1&&generated==1&&have==4&&count(bi,"acacia_log")==0&&base.method_26204()==block("acacia_log");
    }
    case 13->{report="generic chestLogs="+count(inv,"acacia_log");ok=count(inv,"acacia_log")==4&&count(bi,"acacia_log")==0&&w.method_8320(tree).method_26215()&&w.method_8320(p.method_10069(7,0,4)).method_26204()==block("acacia_log");}
    case 14->{report="pick="+count(pl,"stone_pickaxe")+" torch="+count(pl,"torch")+" chest="+count(pl,"chest")+" coalPicked="+dropped.method_31481()+" diamonds="+count(inv,"diamond");ok=dropped.method_31481()&&count(pl,"torch")==4&&count(pl,"chest")==1&&count(pl,"stone_pickaxe")==1&&count(inv,"cobblestone")==0&&count(bi,"coal")==0&&count(bi,"torch")==0&&count(bi,"chest")==0&&count(bi,"stone_pickaxe")==0;}
    case 8->{report="ownerPick="+count(pl,"stone_pickaxe")+" chestSticks="+count(inv,"stick");ok=count(pl,"stone_pickaxe")==1&&count(inv,"stick")==0&&count(bi,"cobblestone")==0&&count(bi,"stick")==0;}
    case 9->{report="held="+count(bi,"iron_ingot")+" remaining="+count(inv,"iron_ingot");ok=count(pl,"iron_ingot")==0&&count(bi,"iron_ingot")==3&&count(inv,"iron_ingot")==2&&count(pl,"stone")==2304;}
    case 10->{report="logs="+count(inv,"acacia_log");ok=count(inv,"acacia_log")==6&&count(bi,"acacia_log")==2&&w.method_8320(tree).method_26204()==block("acacia_log");}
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
 static void storageTest()throws Exception{
    Class<?> tasks=Class.forName("paipai.OpenTasks"),models=Class.forName("paipai.AiModels");
    var routeField=models.getDeclaredField("route");routeField.setAccessible(true);
    var before=routeField.get(null);
    var make=tasks.getDeclaredMethod("prepare",UUID.class,com.dwinovo.numen.api.agent.loop.ModelRequest.class);
    var queue=tasks.getDeclaredMethod("queue",UUID.class);
    var cancel=tasks.getDeclaredMethod("clear",UUID.class);
    var exists=tasks.getDeclaredMethod("exists",UUID.class);
    for(var m:List.of(make,queue,cancel,exists))m.setAccessible(true);
    Class<?> spec=com.dwinovo.numen.api.agent.provider.IToolSpec.class;
    var tool=(com.dwinovo.numen.api.agent.provider.IToolSpec)java.lang.reflect.Proxy.newProxyInstance(spec.getClassLoader(),new Class[]{spec},(obj,m,a)->m.getName().equals("name")?"Lua":null);
    var testId=UUID.randomUUID();
    try{
      for(String name:List.of("local","codex","numen")){
        routeField.set(null,name);
        String msg="随访"+name;
        var first=new com.dwinovo.numen.api.agent.loop.ModelRequest(List.of(new com.dwinovo.numen.api.agent.llm.ConvoState.Msg.User("<query test>"+msg+"</query>")),List.of(tool),"fixture");
        var next=new com.dwinovo.numen.api.agent.loop.ModelRequest(List.of(new com.dwinovo.numen.api.agent.llm.ConvoState.Msg.User("<query test>继续本存档中未完成的伙伴工作</query>")),List.of(tool),"fixture");
        make.invoke(null,testId,first);
        check((boolean)exists.invoke(null,testId),"not stored "+name);
        check((boolean)queue.invoke(null,testId),"not queued "+name);
        var frame=make.invoke(null,testId,next);
        var read=frame.getClass().getDeclaredMethod("request");read.setAccessible(true);
        var restored=(com.dwinovo.numen.api.agent.loop.ModelRequest)read.invoke(frame);
        check(restored.messages().toString().contains(msg),"question lost "+name);
        if(name.equals("numen"))check(restored.systemPrompt().contains("重进世界"),"context lost");
        cancel.invoke(null,testId);check(!(boolean)exists.invoke(null,testId),"not erased "+name);
        log("JOURNAL "+name+" write=ok reload=ok stop=ok");
      }
    }finally{routeField.set(null,before);cancel.invoke(null,testId);}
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

    if(tests[0].matches("43|46|53")||Boolean.getBoolean("warm")){step(2);return;}
    var d=SetupDraft.summonDefaults();ClientSeats.expect("TestMate",d.bindings(),d.summonSkin());
    NumenNetwork.sendToServer(new SummonRequestPayload("TestMate",d.summonSetup()));step(2);return;}
  if(stage==2&&age>20&&!cv.all().isEmpty()){
    conv=cv.all().get(0);who=cv.soloOf(conv);if(ClientSeats.brain(who)==null)return;
    SelectedCompanion.set(conv);
    storageTest();
    if(tests[0].equals("53")){
      job=53;route="reopen";p=new class_2338(-57,116,71);chest=p.method_10069(4,0,2);
      log("REOPEN no chat");step(6);return;
    }
    if(tests[0].equals("46")){
      job=18;route="treeReopen";p=new class_2338(-57,116,71);chest=p.method_10069(4,0,2);
      tree=p.method_10069(3,0,-1);rng=class_5819.method_43049(12345L);expected=4;
      log("REOPEN tree no chat");step(6);return;
    }
    if(tests[0].equals("43")){
      job=43;route="reopen";p=new class_2338(-57,116,71);chest=p.method_10069(4,0,2);
      var server=mc.method_1576();
      server.execute(()->{
        var b=server.method_3760().method_14602(who);
        var inv=(class_2595)b.method_51469().method_8321(chest);
        check(count(b.method_31548(),"iron_ingot")==1&&count(inv,"iron_ingot")==0,"not a resumed task");
        put(inv,7,"iron_ingot",2);log("REOPEN restored one iron, supplied two, no chat");
      });
      step(6);return;
    }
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
    stopPlan(mc);route=routes[index/tests.length];job=Integer.parseInt(tests[index%tests.length]);if(job==45)job=18;
    if(route.equals("mixed"))route=switch(job){
      case 40->"workspace";case 34->"quick";case 44->"button";case 41->"quickbutton";
      case 14->"@AI";case 4->"V";case 2->"J";default->"workspace";
    };
    idleTicks=0;passed=ready=seenSneak=wasBusy=false;side=0;report="";setup(mc);step(4);return;}
  if(stage==4&&ready&&age>6){
    if(route.equals("workspace")||route.equals("button"))NumenScreen.open(who);
    if(route.startsWith("quick"))mc.method_1507(new CompanionChatScreen(conv));
    step(5);return;}
  if(stage==5&&age>5){log("SEND "+route+" "+job+" "+text);send(mc);step(6);return;}
  if(stage==6){
    if(job==18&&tests[tests.length-1].equals("45")&&validated.contains("held=4 planted=false")&&validated.contains("chest=0")){
      done=true;log("EXIT tree before storage "+validated);log("PASS failures=0");mc.method_1592();return;
    }
    if((job==52||job==42)&&passed){
      done=true;log("EXIT mid-task "+validated);log("PASS failures=0");mc.method_1592();return;
    }
    if(cv.canAbort(conv))wasBusy=true;
    if(job==18&&planted&&mark==0)mark=age;
   if((job==17||job==18&&age-mark>=140||job==19)&&planted&&stopped==0){
     check(cv.canAbort(conv),"tree task not active before stop");
     var chat=new class_408("/ai stop");mc.method_1507(chat);chat.method_25404(257,28,0);stopped=age;log("STOP_SENT "+age);
    }
    if((job==17||job==18||job==19)&&stopped>0&&age-stopped==200)log("STOP_AUDIT busy="+cv.canAbort(conv)+" "+report);
    var card=ConsentCards.pending(who);
    if(card!=null&&card.waiting()&&java.nio.file.Files.exists(java.nio.file.Path.of("config/carpet-aiplayer/allow-all-companion-actions.enabled")))
        throw new AssertionError("unexpected permission prompt");
     if(card!=null&&card.waiting()&&card.request().lines().size()==1){
      var line=card.request().lines().get(0);
      if(line.kind().word().equalsIgnoreCase("drop")&&((job==14&&((line.icon()==item("stone_pickaxe")&&line.count()==1)||(line.icon()==item("chest")&&line.count()==1)||(line.icon()==item("torch")&&line.count()==4)))||((job==4||job==9||job==30||job==31||job==34)&&line.icon()==item("iron_ingot")&&line.count()==3)||(job==8&&line.icon()==item("stone_pickaxe")&&line.count()==1)||(job==1&&line.icon()==item("torch")&&line.count()==4)))card.answer(0,"");
      else if(age%60==0)log("OTHER CONSENT "+line.kind().word()+" "+line.icon()+" "+line.count());
    }
    audit(mc);
    if(age%120==0)log("WAIT "+age+" "+report+" busy="+cv.canAbort(conv));
    if(job>=20&&job<=29){
     boolean idle=!cv.canAbort(conv);
     if(job==21&&phase==0&&age>100&&!idle&&back&&logCount==0)say("长出来就砍掉，再种上");
     if(job==29&&phase==0&&age>45&&idle&&ripe&&logCount==0)say("树");
     if(job==23&&phase==0&&age>45&&idle&&ripe&&logCount==0)say("第二种");
     if((job==24||job==27)&&phase==0&&age>55&&idle&&ripe)say("没斧头就自己做");
     if(job==25){
      if(phase==0&&age>60&&!idle)say("木头够两箱就停");
      if(phase==1&&age-mark>35&&idle)say("单箱");
      if(phase==2&&age-mark>35&&idle)say("长出来就砍掉，再种上");
     }
     if(job==26||job==28){
      if(phase==0&&back&&logCount==4&&age>20&&!idle){
       if(++afterFell>=20){afterFell=0;say("先别砍了，过来一下");}
      }
      if(phase==1&&age-mark>50&&idle&&near){log("ARRIVED after pause "+report);say(job==26?"行了，你接着干吧":"把刚才的事情继续干");}
     }
     if(passed&&stopped==0&&age-mark>40&&age>50){
      if(job==25||job==27||job==22){if(idle)stopped=age;}
      else if(age%40==0){stopPlan(mc);stopped=age;}
     }
     if(age<2100&&(stopped==0||!idle||age-stopped<30))return;
     if(stopped==0||!idle)passed=false;
     if(age>=2100){log("MISS "+route+" "+job+" "+validated);index++;step(3);return;}
    }
    if(job==4&&wasBusy&&!cv.canAbort(conv)&&++idleTicks<=85){if(idleTicks%20==1)log("SETTLE "+idleTicks+" "+validated);return;}
    if(age>((job==15||job==16||job==17||job==18||job==19)?3400:job>=30?2000:1600)||((job!=17&&job!=18&&job!=19||stopped>0&&age-stopped>200)&&!cv.canAbort(conv)&&age>(passed?22:job==43||job==53?500:85))){
      if(cv.canAbort(conv)){passed=false;cv.abort(conv);}
      log((passed?"PASS ":"MISS ")+route+" "+job+" "+validated);
      if(passed)passes++;index++;step(3);
    }
  }
 }catch(Throwable t){t.printStackTrace();log("FAIL stage="+stage+" "+t);done=true;mc.method_1592();}}
}
