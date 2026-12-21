package paipai;

import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import carpet.helpers.EntityPlayerActionPack.Action;
import carpet.helpers.EntityPlayerActionPack.ActionType;
import net.minecraft.*;

import java.util.*;

/** Server-thread navigation. All movement is ordinary Carpet player input. */
final class Navigator {
    private static final int RANGE=44, MAX_NODES=5000;
    private static final int[][] DIRECTIONS={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private static final int[] LEVELS={0,1,-1,-2};
    private static final Set<String> UNSAFE=Set.of("lava","magma_block","fire","soul_fire","powder_snow",
            "campfire","soul_campfire","cactus","sweet_berry_bush","wither_rose","pointed_dripstone",
            "nether_portal","end_portal","end_gateway","cobweb","bubble_column","scaffolding","tripwire",
            "tnt","slime_block","honey_block","ice","frosted_ice","packed_ice","blue_ice","moving_piston");
    private final class_3222 bot;
    private final class_3218 world;
    private final EntityPlayerActionPack pack;
    private final boolean initialSneak;
    private final Deque<Foot> route=new ArrayDeque<>();
    private final Set<class_2338> blocked=new HashSet<>();
    private Search search;
    private class_2338 target;
    private double radius;
    private Foot from;
    private int stalls, retries, airborne, submerged, age, lastPlan;
    private double closest=Double.MAX_VALUE;
    private boolean swimming, jumping, finalLeg, leaping, runUp;
    private String reason="";

    Navigator(class_3222 bot){
        this.bot=bot;
        world=bot.method_51469();
        pack=((ServerPlayerInterface)bot).getActionPack();
        initialSneak=bot.method_5715();
    }

    String reason(){return reason;}

    void stop(){
        releaseJump();
        pack.stopMovement().setSneaking(initialSneak);
        clearPlan();
        blocked.clear();
        target=null;
        submerged=airborne=retries=0;
    }

    private int fail(String why){reason=why;stop();return -1;}
    private void clearPlan(){
        search=null;route.clear();from=null;finalLeg=leaping=runUp=false;
        stalls=0;closest=Double.MAX_VALUE;
    }
    private void releaseJump(){
        if(swimming||jumping)pack.start(ActionType.JUMP,null);
        swimming=jumping=false;
    }
    private void floatUp(){
        // Carpet's single jump only runs on the ground. Holding jump also swims.
        if(!swimming)pack.start(ActionType.JUMP,Action.continuous());
        swimming=true;
    }
    private static int x(class_2338 p){return p.method_10263();}
    private static int y(class_2338 p){return p.method_10264();}
    private static int z(class_2338 p){return p.method_10260();}
    private static double horizontal(class_2338 a,class_2338 b){return Math.hypot(x(a)-x(b),z(a)-z(b));}
    private double flat(class_2338 p){return Math.hypot(x(p)+.5-bot.method_23317(),z(p)+.5-bot.method_23321());}
    private double distance(class_2338 p){return Math.hypot(flat(p),bot.method_23318()-y(p));}
    private boolean loaded(class_2338 p){
        return world.method_24794(p)&&world.method_22340(p)&&world.method_8621().method_11952(p);
    }
    private static String name(class_2680 state){
        var id=class_7923.field_41175.method_10221(state.method_26204());
        return id.method_12836().equals("minecraft")?id.method_12832():"";
    }
    private static boolean hazard(String id){
        return id.isEmpty()||UNSAFE.contains(id)||id.endsWith("_pressure_plate")||id.endsWith("_trapdoor");
    }
    private static boolean door(class_2680 s){
        return s.method_26204() instanceof class_2323 && class_2323.method_24796(s)
                ||s.method_26204() instanceof class_2349;
    }
    private boolean clear(class_2338 p){
        if(!loaded(p))return false;
        var s=world.method_8320(p);
        return s.method_26215()||(!hazard(name(s)) && s.method_26227().method_15769()
                && s.method_26220(world,p).method_1110());
    }

    // A node represents the block containing the player's feet. Keep the actual
    // floor height separately for slabs, paths and other fractional surfaces.
    private record Foot(class_2338 pos,double height,boolean water,boolean door){}
    private Foot inspect(class_2338 p){
        if(!loaded(p)||!loaded(p.method_10084()))return null;
        var s=world.method_8320(p);
        String id=name(s);
        if(hazard(id))return null;
        boolean door=door(s);
        var head=p.method_10084();
        if(!(door && world.method_8320(head).method_26204()==s.method_26204())&&!clear(head))return null;
        var fluid=s.method_26227();
        if(!fluid.method_15769()){
            // Never plan a dive, a crossing of flowing water, or a waterlogged obstacle.
            if(!fluid.method_15767(class_3486.field_15517)||!fluid.method_15771()||
                    !s.method_26220(world,p).method_1110())return null;
            return new Foot(p,y(p),true,false);
        }
        if(!door&&!s.method_26220(world,p).method_1110()){
            if(!(id.endsWith("_slab")||id.endsWith("_carpet")||id.equals("snow")||
                    id.equals("farmland")||id.equals("dirt_path")||id.equals("soul_sand")))return null;
            double top=s.method_26220(world,p).method_1105(class_2350.class_2351.field_11052);
            if(top>=1||top>.19&&!clear(p.method_10086(2)))return null;
            return new Foot(p,y(p)+top,false,false);
        }
        var below=p.method_10074();
        if(!loaded(below))return null;
        var base=world.method_8320(below);
        String floor=name(base);
        if(hazard(floor)||floor.equals("soul_sand")||floor.equals("farmland")||floor.equals("dirt_path")||
                !base.method_26227().method_15769()||
                !(base.method_26206(world,below,class_2350.field_11036)||floor.endsWith("_stairs")))return null;
        return new Foot(p,y(p),false,door);
    }
    // Straight-line controls sample all four footprint corners against the
    // same collision surfaces as A*. Every sample needs support and clearance.
    double surface(double x,double z,double reference){
        var p=class_2338.method_49637(x,reference+1e-6,z);
        for(int dy=0;dy<3;dy++){
            var q=dy==0?p:dy==1?p.method_10084():p.method_10074();
            var f=inspect(q);
            if(f!=null&&!f.water&&!f.door&&Math.abs(f.height-reference)<=.60001){
                String floor=name(world.method_8320(f.height>y(q)+1e-6?q:q.method_10074()));
                if(floor.isEmpty()||floor.endsWith("_concrete_powder")||floor.equals("sand")||
                        floor.equals("red_sand")||floor.equals("gravel")||floor.startsWith("suspicious_"))continue;
                return f.height;
            }
        }
        return Double.NaN;
    }
    private Foot standing(){
        var p=bot.method_24515();
        var here=inspect(p);
        if(here!=null)return here;
        if(bot.method_5799()){
            var above=inspect(p.method_10084());
            if(above!=null&&above.water)return above;
            var below=inspect(p.method_10074());
            if(below!=null&&below.water)return below;
        }
        if(bot.method_24828()&&name(world.method_8320(p)).endsWith("_stairs"))return inspect(p.method_10084());
        return null;
    }
    private boolean jumpFloor(class_2338 p){
        if(!loaded(p))return false;
        var s=world.method_8320(p);
        var id=name(s);
        return !hazard(id)&&!id.endsWith("_concrete_powder")&&!s.method_31709()
                &&s.method_26227().method_15769()&&s.method_26234(world,p)
                &&Math.abs(s.method_26204().method_9499()-.6)<.01;
    }
    // Only jump straight over one or two dry cells. Even a missed jump
    // must have a solid, damage-free landing, never a drop into the void.
    private boolean jumpable(Foot a,Foot b){
        if(b==null||a.water||b.water||a.door||b.door||a.height!=b.height||
                a.height!=y(a.pos)||b.height!=y(b.pos)||bot.method_7344().method_7586()<8||
                !bot.method_6026().isEmpty()||bot.method_6115()||
                Math.abs(bot.method_26826(class_5134.field_23719)-.1)>.001)return false;
        int xDiff=x(b.pos)-x(a.pos),zDiff=z(b.pos)-z(a.pos);
        int dx=Integer.signum(xDiff),dz=Integer.signum(zDiff),span=Math.abs(xDiff)+Math.abs(zDiff);
        if(dx*dz!=0||span<2||span>3)return false;
        for(int i=0;i<=span+1;i++){
            var p=a.pos.method_10069(i*dx,0,i*dz);
            for(int h=0;h<4;h++){
                var q=p.method_10086(h);
                if(!loaded(q)||!world.method_8320(q).method_26215())return false;
            }
            var floor=p.method_10074();
            if(i==0||i>=span){
                if(!jumpFloor(floor))return false;
            }else{
                if(!loaded(floor)||!world.method_8320(floor).method_26215())return false;
                floor=floor.method_10074();
                if(!jumpFloor(floor)&&(!loaded(floor)||!world.method_8320(floor).method_26215()||
                        !jumpFloor(floor.method_10074())))return false;
            }
        }
        return true;
    }
    private boolean traversable(Foot a,Foot b,Search cache){
        if(b==null)return false;
        double rise=b.height-a.height;
        if(rise>1.001||rise< -2.001)return false;
        int dx=x(b.pos)-x(a.pos),dz=z(b.pos)-z(a.pos);
        if(dx!=0&&dz!=0){
            if(a.door||b.door||Math.abs(rise)>.01)return false;
            // No diagonal corner cutting, even at an exposed ledge.
            var u=a.pos.method_10069(dx,0,0);var v=a.pos.method_10069(0,0,dz);
            var left=cache==null?inspect(u):cache.cell(u);
            var right=cache==null?inspect(v):cache.cell(v);
            if(left==null||right==null||left.door||right.door||
                    Math.abs(left.height-a.height)>.01||Math.abs(right.height-a.height)>.01)return false;
        }
        if(rise>.6&&!clear(a.pos.method_10086(2)))return false;
        if(rise<-.6){
            for(int h=y(b.pos)+2;h<=y(a.pos)+1;h++)
                if(!clear(b.pos.method_10086(h-y(b.pos))))return false;
        }
        return true;
    }
    private record Node(Foot foot,Node prev,double cost,double score){}

    /** Incremental weighted A*. Cache terrain for this search only. Each step
     * is rechecked against the live world immediately before movement. */
    private final class Search {
        final PriorityQueue<Node> queue=new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        final Map<class_2338,Double> costs=new HashMap<>();
        final Map<class_2338,Foot> cells=new HashMap<>();
        final class_2338 start,goal;
        final double tolerance;
        final boolean distant;
        Node best;
        int visited;
        Search(Foot origin){
            start=origin.pos;goal=target;tolerance=radius;
            distant=horizontal(start,goal)>RANGE;
            best=new Node(origin,null,0,0);
            queue.add(best);costs.put(start,0d);
        }
        Foot cell(class_2338 p){
            if(!cells.containsKey(p))cells.put(p,blocked.contains(p)?null:inspect(p));
            return cells.get(p);
        }
        double heuristic(Foot f){
            return Math.hypot(horizontal(f.pos,goal),f.height-y(goal));
        }
        int advance(){
            long until=System.nanoTime()+2_500_000L;
            for(int i=0;i<128;i++){
                if(queue.isEmpty()||visited>=MAX_NODES){
                    // A partially explored route is useful only for a distant
                    // goal. Never walk into a known dead end near a local one.
                    if(distant&&!queue.isEmpty()&&heuristic(best.foot)+2<heuristic(from))return path(best);
                    return -1;
                }
                if(i>0&&System.nanoTime()>=until)return 0;
                var at=queue.remove();
                var f=at.foot;
                if(at.cost>costs.get(f.pos))continue;
                visited++;
                if(heuristic(f)<heuristic(best.foot))best=at;
                if((tolerance==0?f.pos.equals(goal):heuristic(f)<=tolerance)||
                        distant&&horizontal(start,f.pos)>=RANGE&&heuristic(f)+2<heuristic(from))return path(at);
                if(horizontal(start,f.pos)>=RANGE)continue;
                for(int[] d:DIRECTIONS){
                    boolean diagonal=d[0]!=0&&d[1]!=0;
                    if(!diagonal&&cell(f.pos.method_10069(d[0],0,d[1]))==null){
                        for(int n=2;n<=3;n++){
                            var p=f.pos.method_10069(d[0]*n,0,d[1]*n);
                            var next=cell(p);
                            double g=at.cost+n+1.75;
                            if(next!=null&&g<costs.getOrDefault(p,Double.MAX_VALUE)&&jumpable(f,next)){
                                costs.put(p,g);
                                queue.add(new Node(next,at,g,g+1.16*heuristic(next)));
                            }
                        }
                    }
                    for(int dy:LEVELS){
                        if(diagonal&&dy!=0)break;
                        var p=f.pos.method_10069(d[0],dy,d[1]);
                        var next=cell(p);
                        if(!traversable(f,next,this))continue;
                        double g=at.cost+(diagonal?1.414214:1)+Math.abs(next.height-f.height)*.75
                                +(next.water?2:0)+(next.door?1:0);
                        if(g<costs.getOrDefault(p,Double.MAX_VALUE)){
                            costs.put(p,g);
                            queue.add(new Node(next,at,g,g+1.16*heuristic(next)));
                        }
                        break;
                    }
                }
            }
            return 0;
        }
        int path(Node at){
            finalLeg=tolerance==0?at.foot.pos.equals(goal):heuristic(at.foot)<=tolerance;
            do{route.addFirst(at.foot);at=at.prev;}while(at!=null&&at.prev!=null);
            return 1;
        }
    }

    private boolean open(Foot next){
        var p=next.pos;
        var s=world.method_8320(p);
        if(!door(s))return false;
        if(s.method_11654(class_2741.field_12537))return true;
        var eye=bot.method_33571();
        var shape=s.method_26218(world,p);
        if(shape.method_1110())return false;
        var aim=shape.method_1107().method_1005().method_1031(x(p),y(p),z(p));
        var hit=world.method_17742(new class_3959(eye,aim,class_3959.class_3960.field_17559,class_3959.class_242.field_1348,bot));
        var at=hit.method_17777();
        if(hit.method_17783()!=class_239.class_240.field_1332||eye.method_1025(hit.method_17784())>20.25||
                !(at.equals(p)||at.equals(p.method_10084())&&world.method_8320(at).method_26204()==s.method_26204()))return false;
        pack.stopMovement().lookAt(hit.method_17784());
        var r=bot.field_13974.method_14262(bot,world,bot.method_6047(),class_1268.field_5808,hit);
        if(r.method_23666())bot.method_6104(class_1268.field_5808);
        return r.method_23665();
    }

    private int replan(String why,boolean avoid){
        if(avoid&&!route.isEmpty())blocked.add(route.peek().pos);
        pack.stopMovement();
        clearPlan();
        if(++retries>5)return fail(why);
        return 0;
    }

    private int leap(Foot next,boolean ground){
        double dx=x(next.pos)+.5-bot.method_23317(),dz=z(next.pos)+.5-bot.method_23321();
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        if(!leaping){
            if(!ground||!jumpable(from,next)||++stalls>35)
                return replan("沟壑不再适合安全跨跳。",true);
            boolean far=horizontal(from.pos,next.pos)>2.5;
            if(!runUp){
                double fx=x(from.pos)+.5-bot.method_23317(),fz=z(from.pos)+.5-bot.method_23321();
                if(Math.hypot(fx,fz)>.09||bot.method_18798().method_37267()>.06){
                    pack.look((float)Math.toDegrees(Math.atan2(-fx,fz)),0).setSneaking(true)
                            .setStrafing(0).setForward((float)Math.min(1,6*Math.hypot(fx,fz)));
                    return 0;
                }
            }
            pack.look(yaw,0).setSneaking(false).setSprinting(true).setStrafing(0).setForward(1);
            if(far&&!runUp){runUp=true;return 0;}
            pack.start(ActionType.JUMP,Action.once());
            leaping=jumping=true;runUp=false;return 0;
        }
        if(ground){
            releaseJump();pack.stopMovement().setSneaking(true);
            leaping=false;stalls=0;
            if(Math.abs(bot.method_23318()-next.height)>.1||flat(next.pos)>1.2)
                return replan("跨跳落点偏离路线。",true);
            from=route.removeFirst();closest=Double.MAX_VALUE;
            return 0;
        }
        double dist=Math.hypot(dx,dz);
        var v=bot.method_18798();
        double toward=(v.field_1352*dx+v.field_1350*dz)/Math.max(.01,dist);
        float input=(float)Math.max(-1,Math.min(1,4*(dist-4*toward)));
        pack.look(yaw,0).setForward(input);
        return 0;
    }

    int tick(class_2338 goal,double tolerance){
        age++;
        if(goal==null||!Double.isFinite(tolerance)||tolerance<0||!world.method_24794(goal)||
                !world.method_8621().method_11952(goal))return fail("目标超出世界边界或高度限制。");
        if(bot.method_51469()!=world||!bot.method_5805()||bot.method_5765()||bot.method_6113()||
                bot.method_6128()||bot.method_5771()||bot.method_5809())return fail("当前状态不适合继续行走。");
        boolean wet=bot.method_5799(),ground=bot.method_24828();
        if(wet){
            pack.setSneaking(false);
            floatUp();
            if(bot.method_5869()){
                pack.setForward(0).setStrafing(0);
                if(++submerged>120)return fail("水下没有找到可换气的出口。");
                return 0;
            }
        }else if(swimming)releaseJump();
        submerged=0;
        boolean stable=ground||wet;
        if(stable)airborne=0;
        else if(++airborne>50)return fail("长时间没有落地，已停止导航。");
        if(stable&&(tolerance==0?bot.method_24515().equals(goal):distance(goal)<=tolerance)){
            reason="";stop();return 1;
        }
        // Finish a jump before taking a new bearing, including while following a player.
        if(target==null||stable&&(!goal.equals(target)||radius!=tolerance)&&
                (route.isEmpty()&&search==null||age-lastPlan>=8||horizontal(goal,target)>4)){
            clearPlan();blocked.clear();retries=0;
            target=goal.method_10062();radius=tolerance;lastPlan=age;reason="";
        }
        if(route.isEmpty()){
            pack.stopMovement();
            if(!stable)return 0;
            if(search==null){
                from=standing();
                if(from==null){
                    if(wet&&++stalls<60)return 0;
                    return fail("脚下没有可确认的安全落点。");
                }
                search=new Search(from);
            }
            int state=search.advance();
            if(state==0)return 0;
            if(state<0)return fail("在已加载的地形中找不到安全路线。");
            search=null;
        }
        Foot next=route.peek();
        double dist=flat(next.pos);
        boolean finishHere=route.size()==1&&finalLeg&&goal.equals(target)&&radius==tolerance;
        if(!leaping&&!finishHere&&stable&&dist<.225&&Math.abs(bot.method_23318()-next.height)<(next.water?1.1:.56)){
            from=route.removeFirst();closest=Double.MAX_VALUE;stalls=0;
            if(route.isEmpty()){pack.stopMovement();return 0;}
            next=route.peek();dist=flat(next.pos);
            finishHere=route.size()==1&&finalLeg&&goal.equals(target)&&radius==tolerance;
        }
        if(horizontal(from.pos,next.pos)>1.5)return leap(next,ground);
        if(dist>2.1||Math.abs(bot.method_23318()-next.height)>3.2)return replan("偏离原路线，无法继续。",false);
        var live=inspect(next.pos);
        if(!next.equals(live)||!traversable(from,live,null))return replan("前方地形发生变化。",false);
        if(next.door&&!open(next))return replan("门被挡住或无法打开。",true);

        double error=dist+Math.abs(bot.method_23318()-next.height)*.35;
        if(error<closest-.035){closest=error;stalls=0;}
        else if(++stalls>38)return replan("前方受阻，重新规划后仍无法通过。",true);
        double dx=x(next.pos)+.5-bot.method_23317(),dz=z(next.pos)+.5-bot.method_23321();
        // A spherical tolerance can touch just one point of a candidate cell.
        // Aim slightly inside that sphere to avoid stopping outside its boundary.
        if(finishHere&&radius>0&&dist<.28&&!next.pos.equals(goal)){
            double h=Math.max(1,horizontal(next.pos,goal));
            dx+=.10*(x(goal)-x(next.pos))/h;
            dz+=.10*(z(goal)-z(next.pos))/h;
            dist=Math.hypot(dx,dz);
        }
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
        boolean up=next.height-bot.method_23318()>.6;
        boolean down=next.height<from.height-.6;
        if(up&&ground&&!wet&&dist<1.28){
            pack.start(ActionType.JUMP,Action.once());
            jumping=true;
        }
        boolean careful=ground&&!wet&&!down&&!up&&
                (dist<.56&&route.size()==1||next.door||from.door);
        float speed=1;
        if(!ground||wet||down){
            var vel=bot.method_18798();
            double approach=(vel.field_1352*dx+vel.field_1350*dz)/Math.max(.01,dist);
            // Brake before a landing. Air drag is much lower than walking friction.
            speed=(float)Math.max(-1,Math.min(1,3.6*(dist-approach*(wet?3.4:4.0))));
        }
        if(dist<.035)speed=finishHere&&radius>0?(float)(dist*6):0;
        pack.look(yaw,0).setSprinting(false).setSneaking(careful).setStrafing(0).setForward(speed);
        return 0;
    }
}
