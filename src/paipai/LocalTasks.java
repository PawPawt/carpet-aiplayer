package paipai;

import com.dwinovo.numen.api.agent.llm.ConvoState.Msg;
import com.dwinovo.numen.api.agent.loop.ModelRequest;
import com.dwinovo.numen.api.agent.provider.*;
import com.google.gson.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** Local single-player orders. All game actions still go through the permissioned Lua tool. */
public final class LocalTasks {
    static final String HEADER="-- aiplayer/order-v1\n";
    private static final Map<UUID,Long> trees=new ConcurrentHashMap<>();
    private record Cycle(String callId,int target,int round,int total,String anchor,String species,long since) {}
    private static final Map<UUID,Cycle> cycles=new ConcurrentHashMap<>();
    public static void clear(){trees.clear();cycles.clear();ForestPlan.clear();SkillPlan.clear();}
    public static void end(UUID id){trees.remove(id);cycles.remove(id);}
    public static boolean cutting(UUID id){return trees.getOrDefault(id,0L)>System.nanoTime()&&AiModels.route.equals("local");}
    private static final Pattern QUERY=Pattern.compile("(?s)<query [^>]*>(.*?)</query>");
    private static final Pattern XYZ=Pattern.compile("(?:请|帮我)?(?:走到|去|前往|移动到|走去|跑到)(?:坐标)?\\s*[（(]?\\s*(-?\\d{1,8})[，,、\\s]+(-?\\d{1,4})[，,、\\s]+(-?\\d{1,8})\\s*[)）]?(?:[，, ]*(?:绕开障碍|绕开墙|自己绕路|绕过墙|避开障碍物))?[。！!]*");
    private static final Pattern NUM=Pattern.compile("([一二三四五六七八九十两百零0-9]+)(?:个|根|块|枚|颗|把)?");
    private static final Map<String,String> WOOD=Map.of("金合欢","acacia","橡木","oak","白桦","birch","云杉","spruce","丛林","jungle","深色橡木","dark_oak","樱花","cherry","红树","mangrove");
    static String query(String text){
        Matcher m=QUERY.matcher(text.strip());
        String q="";while(m.find())q=m.group(1).strip();return q;
    }
    private static final String LIB="""
        local m=minecraft
        local function boxcount(p,id)
          local info=m.block(p)
          if not info or not info.inventories then return nil end
          local n=0
          for _,inv in ipairs(info.inventories) do
            for _,slot in ipairs(inv.items or {}) do
              if slot.item==id then n=n+slot.count end
            end
          end
          return n
        end
        local function remaining(id)
          for _,e in ipairs(m.entities("item",{radius=16})) do
            if e.item==id then return true end
          end
          return false
        end
        local failedWalks=0
        local function pickup(id,limit)
          local all=limit==9999
          for attempt=1,3 do
          if not all and m.count(id)>=limit then break end
          local any=false
          for _,e in ipairs(m.entities("item",{radius=16})) do
            if e.item==id and (all or m.count(id)<limit) then
              any=true
              local ok=pcall(m.walk,e)
              if ok then m.wait(0.45) else failedWalks=failedWalks+1 end
            end
          end
          if not any then break end
          end
          return
        end
        """;
    private static final String GROUND_LOGS="""
        local wood=SPECIES
        local box=nil
        for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
          if boxcount(b.pos,'minecraft:oak_log')~=nil then box=b.pos break end
        end
        if not box then print('AP_NO_BOX') return end
        local ids,stock={},{}
        local initial=INITIAL
        if initial then
          for _,entry in ipairs(m.items()) do
            local id=entry.item
            if id and id:match('^minecraft:[a-z_]+_log$') and (wood=='' or id=='minecraft:'..wood..'_log') and not stock[id] then
              stock[id]=initial[id] or 0
              ids[#ids+1]=id
            end
          end
        end
        for _,e in ipairs(m.entities("item",{radius=16})) do
          local id=e.item
          if id and id:match('^minecraft:[a-z_]+_log$') and (wood=='' or id=='minecraft:'..wood..'_log') and not stock[id] then
            stock[id]=initial and (initial[id] or 0) or m.count(id)
            ids[#ids+1]=id
          end
        end
        for _,id in ipairs(ids) do pickup(id,9999) end
        local sum,partial=0,false
        for _,id in ipairs(ids) do
          if remaining(id) then partial=true end
          local amount=m.count(id)-stock[id]
          if amount>0 then
            local before=boxcount(box,id)
            if not before then print('AP_NO_BOX') return end
            local moved=m.put(box,id,amount)
            if moved~=amount or m.count(id)~=stock[id] or boxcount(box,id)~=before+amount then print('AP_CHANGED') return end
            sum=sum+amount
          end
        end
        if partial then print('AP_PARTIAL') end
        print('AP_LOG:'..sum..':0:0:0')
        """;
    private static final String TREE_HEAD="""
        local wood=SPECIES
        local limit=LIMIT
        local plant=PLANT
        local chop=CHOP
        local function id(s) return 'minecraft:'..wood..'_'..s end
        local function pos(p,dy) return {x=p.x,y=p.y+dy,z=p.z} end
        local function block(p) return m.block(p).name end
        local function rooted(b)
          local p=b.pos
          local soil=block(pos(p,-1))
          if soil~='minecraft:dirt' and soil~='minecraft:grass_block' and soil~='minecraft:podzol' and soil~='minecraft:rooted_dirt' then return false end
          if block(pos(p,1))~=b.name then return false end
          local leaves=b.name:gsub('_log$','_leaves')
          for _,leaf in ipairs(m.find_blocks(leaves,{radius=20,count=192})) do
            local l=leaf.pos
            if l.y>=p.y+2 and l.y<=p.y+12 and math.abs(p.x-l.x)<=3 and math.abs(p.z-l.z)<=3 then return true end
          end
          return false
        end
        """;
    private static final String TREE_START=TREE_HEAD+"""
        local tree=nil
        if chop then
          local logs
          if wood=='' then
            logs=m.find_blocks('oak_log','spruce_log','birch_log','acacia_log','cherry_log','dark_oak_log','jungle_log','mangrove_log',{radius=16,count=96})
          else logs=m.find_blocks(id('log'),{radius=16,count=96}) end
          for _,b in ipairs(logs) do
            if rooted(b) then
              tree=b
              wood=b.name:match('minecraft:(.+)_log')
              break
            end
          end
        end
        if not tree and ALLOW_SAPLING then
          for _,b in ipairs(m.find_blocks('oak_sapling','acacia_sapling','birch_sapling','spruce_sapling','jungle_sapling','cherry_sapling',{radius=16,count=48})) do
            local kind=b.name:match('minecraft:(.+)_sapling')
            if kind and (wood=='' or wood==kind) then
              wood=kind
              tree={pos=b.pos,name=id('log')}
              break
            end
          end
        end
        if not wood or wood=='' then print('AP_NO_TREE') return end
        local log=id('log')
        local sap=wood=='mangrove' and id('propagule') or id('sapling')
        local box=nil
        local supply=nil
        for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
          local n=boxcount(b.pos,log)
          if n~=nil then
            if not box or n>0 and box.n==0 then box={p=b.pos,n=n} end
            if not supply and (boxcount(b.pos,sap) or 0)>0 then supply=b.pos end
          end
        end
        if not box and not STORE and tree then box={p=tree.pos,n=0} end
        if not box then print('AP_NO_BOX') return end
        """;
    private static final String LOGS=TREE_START.replace("ALLOW_SAPLING","false").replace("STORE","true")+"""
        local function need() return limit==0 or m.count(log)<limit end
        if need() then pickup(log,limit==0 and 9999 or limit) end
        local replanted=0
        if tree and need() and block(tree.pos)==log then
          if plant and wood=='dark_oak' then print('AP_GROUP') return end
          if plant and m.count(sap)==0 and not supply then print('AP_SAPLING') return end
          local axe=nil
          for _,it in ipairs(m.items()) do if it.item and it.item:match('_axe$') then axe=it break end end
          if axe then m.hold(axe) end
          m.dig({tree})
          m.wait(0.55)
          if block(tree.pos)==log then print('AP_BLOCKED') return end
          for dy=1,12 do
            local nextpos=pos(tree.pos,dy)
            if block(nextpos)~=log then break end
            local ok=pcall(m.dig,{nextpos})
            if not ok then break end
          end
          pickup(log,9999)
          if plant then
            pickup(sap,9999)
            if m.count(sap)==0 and supply then m.take(supply,sap,1) end
            if m.count(sap)>0 and block(tree.pos)=='minecraft:air' then
              local ok=pcall(m.use_block,pos(tree.pos,-1),{item=sap})
              if ok and block(tree.pos)==sap then replanted=1 end
            end
          end
        end
        if tree then
          pickup(log,9999)
          pickup(sap,9999)
        end
        local missed=remaining(log) or (plant and remaining(sap))
        if tree then
          for dy=1,12 do
            if block(pos(tree.pos,dy))==log then missed=true break end
          end
        end
        local amount=m.count(log)
        if limit>0 then amount=math.min(amount,limit) end
        if amount<1 then print('AP_NO_TREE') return end
        local before=boxcount(box.p,log)
        if before==nil then print('AP_NO_BOX') return end
        local held=m.count(log)
        local moved=m.put(box.p,log,amount)
        local after=boxcount(box.p,log)
        if after==nil or moved~=amount or after-before~=amount or held-m.count(log)~=amount then print('AP_CHANGED') return end
        if missed then print('AP_PARTIAL') end
        print('AP_LOG:'..amount..':'..replanted..':'..limit..':'..(plant and 1 or 0))
        """;
    // Reuse the same permissioned actions. The anchor and chest never change during a cycle.
    private static final String ORCHARD="""
        if not tree then print('AP_NO_TREE') return end
        if wood=='dark_oak' then print('AP_GROUP') return end
        local root=tree.pos
        local goal=ROUNDS
        local rounds,total=DONE,TOTAL
        print('AP_PIN:'..wood..':'..root.x..':'..root.y..':'..root.z..':'..box.p.x..':'..box.p.y..':'..box.p.z)
        local function halt(reason)
          if reason=='PIN' or reason=='WAIT' or reason=='NEXT' then
            print('AP_BASE:'..m.count(log)..':'..(STORE and (boxcount(box.p,log) or -1) or 0))
          end
          print('AP_ORCHARD:'..rounds..':'..total..':'..reason)
        end
        local function tidy()
          pickup(log,9999)
          pickup(sap,9999)
          pickup('minecraft:stick',9999)
          if wood=='oak' then pickup('minecraft:apple',9999) end
        end
        do
          local function inventory()
            local n=0
            for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
              local a=m.block(b.pos)
              for _,inv in ipairs(a.inventories or {}) do
                for _,slot in ipairs(inv.items or {}) do
                  if slot.item:match('^minecraft:[a-z_]+_log$') then n=n+slot.count end
                end
              end
            end
            return n
          end
          if ACQUIRE then halt('PIN') return end
          if WATCH then
            for i=1,6 do
              local state=block(root)
              if state~=sap and state~=log then halt('ROOT') return end
              m.wait(5)
            end
            halt('WAIT') return
          end
          local review=CHECKPOINT
          -- A disconnect can happen between the dig, the deposit and the next receipt.
          if RECOVERING and BASEHAND>=0 then
            local state=block(root)
            local deposited=0
            if STORE then
              local stock=boxcount(box.p,log)
              if not stock or BASESTOCK<0 or stock<BASESTOCK then halt('BOX') return end
              deposited=stock - (BASESTOCK)
            end
            if state=='minecraft:air' then
              if m.count(sap)<1 or m.count(log)<BASEHAND then halt('ROOT') return end
              for dy=1,12 do
                local a=pos(root,dy)
                if block(a)~=log then break end
                if not pcall(m.dig,{a}) then halt('ROOT') return end
              end
              review={start=BASEHAND,expected=math.max(0,(review and review.expected or 1)-deposited),choice='SEARCH'}
              total=total+deposited
            elseif state==sap and (review or deposited>0) then
              total=total+(STORE and deposited or math.max(0,m.count(log) - (BASEHAND)))
              rounds=rounds+1
              halt(goal>0 and rounds>=goal and 'OK' or 'NEXT') return
            elseif state==log then review=nil end
          end
          local start,before,expected
          if not review then
            if QUOTA>0 and inventory()>=QUOTA then halt('STOCK') return end
            if block(root)==sap then
              local waited=0
              while block(root)==sap do
                if waited>=80 then halt('WAIT') return end
                m.wait(4)
                waited=waited+4
                if waited%40==0 then tidy() end
              end
            end
            if block(root)~=log or not rooted(tree) then halt('ROOT') return end
            local axe=nil
            for _,it in ipairs(m.items()) do if it.item and it.item:match('_axe$') then axe=it break end end
            if not axe then halt('AXE') return end
            before=STORE and boxcount(box.p,log) or 0
            if STORE and boxcount(box.p,log)==nil then halt('BOX') return end
            if m.count(sap)==0 then pickup(sap,1) end
            if m.count(sap)==0 then
              if not supply or (boxcount(supply,sap) or 0)<1 then halt('SAP') return end
              m.take(supply,sap,1)
            end
            if m.count(sap)<1 then halt('SAP') return end
            start=m.count(log)
            m.hold(axe)
            m.dig({root})
            -- Keep the high-water mark even if a drop falls out of the search volume.
            local function observed()
              local n=m.count(log)-start
              for _,e in ipairs(m.entities("item",{radius=16})) do
                if e.item==log then n=n+(tonumber(e.count) or 1) end
              end
              return n
            end
            expected=observed()
            m.wait(0.65)
            if block(root)==log then halt('ROOT') return end
            for dy=1,12 do
              local p=pos(root,dy)
              if block(p)~=log then break end
              if not pcall(m.dig,{p}) then break end
            end
            expected=math.max(1,expected,observed())
            tidy()
            local visible,above=0,0
            local here=m.self().pos
            for _,e in ipairs(m.entities("item",{radius=16})) do
              if e.item==log then
                local amount=tonumber(e.count) or 1
                visible=visible+amount
                if e.pos and e.pos.y and e.pos.y>here.y+2 then above=above+amount end
              end
            end
            local picked=m.count(log)-start
            if picked<0 then halt('BOX') return end
            print('AP_REVIEW:'..start..':'..expected..':'..picked..':'..visible..':'..failedWalks..':'..above)
            halt('REVIEW') return
          end
          -- Resume the same cut, never dig a second tree while handling feedback.
          start=review.start
          expected=review.expected
          if block(root)~='minecraft:air' then halt('ROOT') return end
          before=STORE and boxcount(box.p,log) or 0
          if STORE and boxcount(box.p,log)==nil then halt('BOX') return end
          if review.choice=='WAIT' then m.wait(8) end
          if review.choice~='FINISH' then tidy() end
          local held=m.count(log)-start
          if held<0 then halt('BOX') return end
          local after=STORE and before or m.count(log)
          if STORE and held>0 then
            local moved=m.put(box.p,log,held)
            after=boxcount(box.p,log)
            if not after or moved~=held or after-before~=held or m.count(log)~=start then halt('BOX') return end
          end
          total=total+held
          if block(root)~='minecraft:air' then halt('ROOT') return end
          m.use_block(pos(root,-1),{item=sap})
          if block(root)~=sap then halt('SEED') return end
          if remaining(sap) or remaining('minecraft:stick') then pickup(sap,9999) pickup('minecraft:stick',9999) end
          -- Late drops collected while replanting also belong to this round.
          local late=m.count(log)-start-(STORE and 0 or held)
          if late>0 then
            if STORE then
              local moved=m.put(box.p,log,late)
              local check=boxcount(box.p,log)
              if not check or moved~=late or check-after~=late or m.count(log)~=start then halt('BOX') return end
              after=check
            else after=m.count(log) end
            held=held+late
            total=total+late
          end
          if held<expected then print('AP_MISSING:'..expected..':'..held) end
          for dy=1,12 do if block(pos(root,dy))==log then halt('ROOT') return end end
          rounds=rounds+1
          print('AP_ROUND:'..rounds..':'..held..':'..after)
          if QUOTA>0 and inventory()>=QUOTA then halt('STOCK') return end
        end
        halt(goal>0 and rounds>=goal and 'OK' or 'NEXT')
        """;
    private static final String CROP="""
        local crop='minecraft:CROP'
        local seed='minecraft:SEED'
        local done=0
        local harvested=0
        for _,b in ipairs(m.find_blocks(crop,{radius=12,count=48})) do
          local p=b.pos
          local info=m.block(p)
          if info.name==crop and tonumber(info.properties.age)==AGE then
            if done>=LIMIT then break end
            m.dig({b})
            m.wait(0.45)
            if m.block(p).name=='minecraft:air' then
              harvested=harvested+1
              pickup('minecraft:ITEM',9999)
              pickup(seed,9999)
              if m.count(seed)<1 then break end
              m.use_block({x=p.x,y=p.y-1,z=p.z},{item=seed})
              if m.block(p).name==crop then done=done+1 else break end
            end
          end
        end
        if remaining('minecraft:ITEM') or remaining(seed) then print('AP_PARTIAL') end
        print('AP_CROP:'..done..':'..harvested)
        """;
    private static final String FETCH="""
        local id='minecraft:ITEM'
        local n=LIMIT
        local moved=0
        for _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do
          local have=boxcount(b.pos,id) or 0
          if have>0 and moved<n then
            local amount=math.min(n-moved,have)
            local before=m.count(id)
            m.take(b.pos,id,amount)
            moved=moved+math.min(amount,math.max(0,m.count(id)-before))
          end
        end
        if moved<n then print('AP_SHORT:'..moved..':'..n) return end
        local owner=m.owner()
        if not owner.online then print('AP_OFFLINE') return end
        m.walk(owner.pos,1)
        local count=m.give(owner,id,n)
        print('AP_GIVE:'..count..':'..n)
        """;
    static AssistantTurn run(UUID who,ModelRequest req) throws Exception {
        if(req.tools().stream().noneMatch(t->t.name().equals("Lua")))return null;
        String q="",last="",receipt="",callId="",prior="";
        boolean resume=false;
        for(int i=req.messages().size()-1;i>=0;i--){
            Msg m=req.messages().get(i);
            if(m instanceof Msg.User u){
                String value=query(u.content());
                if(value.isEmpty())continue;
                if(q.isEmpty()){
                    q=value;resume=q.matches("(?:请)?继续(?:刚才的任务|干活|执行)?[。！!]*");
                    if(!resume)break;
                }else break;
            }else if(m instanceof Msg.Tool t&&q.isEmpty()&&receipt.isEmpty()){
                receipt=t.content();callId=t.toolCallId();
            }else if(m instanceof Msg.Assistant a){
                if(!q.isEmpty()&&resume){
                    for(var c:a.turn().toolCalls())if(c.name().equals("Lua")&&prior.isEmpty())prior=c.arguments();
                }else if(q.isEmpty()){
                    if(a.turn().toolCalls().isEmpty())return null;
                    var call=a.turn().toolCalls().get(0);
                    if(!call.id().equals(callId)||!call.name().equals("Lua"))return null;
                    last=JsonParser.parseString(call.arguments()).getAsJsonObject().get("code").getAsString();
                    if(!last.startsWith(HEADER))return null;
                    var farm=ForestPlan.get(who);
                    if(farm!=null&&callId.equals(farm.repairCall)){
                        farm.repairCall=null;
                        if(receipt.contains("CRAFT_DONE")&&receipt.contains("\"success\":true")&&!farm.paused)return restart(who,farm);
                        farm.paused=true;
                        return DeliveryPlan.reply("木斧没有做成，已暂停。请检查背包材料和附近工作台。");
                    }
                    Cycle state=cycles.get(who);
                    if(state!=null&&state.callId.equals(callId)&&last.contains("AP_ORCHARD:")){
                        var next=advance(who,state,receipt);
                        if(next!=null)return next;
                        if(farm!=null&&!farm.paused&&!farm.interrupted&&!Thread.currentThread().isInterrupted()){
                            farm.paused=true;TaskMemory.save(who,null,farm);
                        }
                    }
                    end(who);
                    return SkillPlan.feedback(who,callId,receipt,report(who,last,receipt));
                }
            }
        }
        if(q.isEmpty())return null;
        var saved=TaskMemory.resume(who,q);
        if(saved!=null)return saved;
        ForestPlan.remember(who,q);
        var planned=SkillPlan.start(who,q);
        if(planned!=null)return planned;
        var control=ForestPlan.command(who,q);
        if(control!=null)return control;
        if(resume){
            if(prior.isEmpty())return null;
            var args=JsonParser.parseString(prior).getAsJsonObject();
            String code=args.get("code").getAsString();
            if(code.startsWith(HEADER))return null;
            if(!args.has("description")||!args.get("description").getAsString().matches(".*原木.*(?:放|存).*箱.*")||!code.contains("find_blocks")||!code.contains("inventories[1]"))return null;
            Matcher species=Pattern.compile("minecraft:([a-z_]+)_log").matcher(code);
            if(!species.find()||!WOOD.containsValue(species.group(1)))return null;
            return logs(who,species.group(1),0,false,false);
        }
        return single(who,q);
    }
    static AssistantTurn single(UUID who,String q)throws Exception{
        var spoken=SpokenTasks.parse(q,true);
        String wood=WOOD.getOrDefault(spoken.wood(),"");
        switch(spoken.kind()){
            case ASK: return DeliveryPlan.reply(spoken.reason());
            case TREE: return restart(who,ForestPlan.start(who,spoken.times(),wood,true,false));
            case PICKUP: return pickup(wood);
            case FETCH, CROP: q=spoken.canonical();break;
            default: break;
        }
        String text=q.replaceAll("[\\s，,。！!]","");
        if(text.matches(".*(?:不|禁止|仅|只许|别|取消|停止|能否|如何|怎么|如果|假如|[？?吗]|说明|测试代码|告诉我|教我|不要|除非|或者|先等|等等|你会|你能|为何|是否|例子|之前|上次|刚才).*"))return null;
        String coordinates=q.strip().replace('−','-').replace("负","-")
                .replaceAll("(?i)(横坐标|[xX])\\s*[:：]?\\s*(?=-?\\d)","")
                .replaceAll("(?i)[，,\\s]*(?:高度|纵坐标|逗号|空格|[yz])\\s*[:：]?\\s*(?=-?\\d)"," ")
                .replaceAll("(?<=\\d)(?=绕开墙|绕开障碍|绕过墙|自己绕路|避开障碍物)"," ");
        Matcher xyz=XYZ.matcher(coordinates);
        if(xyz.matches()){
            int x=Integer.parseInt(xyz.group(1)),y=Integer.parseInt(xyz.group(2)),z=Integer.parseInt(xyz.group(3));
            if(Math.abs(x)>30000000||Math.abs(z)>30000000||y < -64|| y>319)return DeliveryPlan.reply("目标坐标超出范围。");
            return DeliveryPlan.lua(HEADER+"local p={x="+x+",y="+y+",z="+z+"}\nminecraft.walk(p,1)\nlocal a=minecraft.self().pos\nif math.abs(a.x-p.x)<=1.6 and math.abs(a.y-p.y)<=1 and math.abs(a.z-p.z)<=1.6 then print('AP_ARRIVE') else print('AP_BLOCKED') end","寻路并核对落脚位置");
        }
        if(text.matches("^(?:请|帮我)?(?:去|走到|前往|移动到|跑到)坐标.*[0-9].*"))
            return DeliveryPlan.reply("坐标没有分清，未移动。请分别说横坐标、高度、纵坐标，或用空格隔开三个数。");
        Matcher num=NUM.matcher(text);
        int n=0;
        if(num.find()){n=Planner.number(num.group(1));if(n<1||n>64||num.find()||text.contains("组"))return null;}
        if(!text.matches(".*(?:所有树|全部树|循环|一直|每次|持续|取出|拿出|拆|挖|盖|建造|木棍|石头|小麦|铁锭).*")&&text.matches(".*(?:砍|伐|采集|收集|捡|拾取|存|放).*")&&text.matches(".*(?:原木|砍树|伐木|金合欢树).*")&&text.matches(".*(?:放|存|装).*箱.*")&&!text.matches(".*(?:坐标|左边|右边|指定|合成|制作|去做|扔|交给|送给|骨粉|等到|第|[上下]面|斧头放|木板).*")){
            String species=WOOD.entrySet().stream().filter(e->text.contains(e.getKey())).max(Comparator.comparingInt(e->e.getKey().length())).map(Map.Entry::getValue).orElse("");
            boolean chop=text.matches(".*(?:砍|伐|采集|收集).*")&&!text.contains("地上");
            if(species.isEmpty()&&!chop)return null;
            if(text.contains("棵")&&n!=1)return null;
            return logs(who,species,text.contains("棵")?0:n,text.contains("种")||text.contains("栽"),chop);
        }
        if(text.matches("(?:请|麻烦|帮我|把|将|去|附近|的|已经|长好|成熟|了|收获|收割|收|采收|小麦|胡萝卜|马铃薯|土豆|甜菜根|并|再|然后|后|补种|重新种上|种回去|种上|好|一下|和|完|[0-9一二三四五六七八九十两株棵])+")&&text.contains("收")&&text.contains("种")){
            String[] spec=null;
            for(String[] c:new String[][]{{"小麦","wheat","wheat_seeds","wheat","7"},{"胡萝卜","carrots","carrot","carrot","7"},{"马铃薯","potatoes","potato","potato","7"},{"土豆","potatoes","potato","potato","7"},{"甜菜根","beetroots","beetroot_seeds","beetroot","3"}})
                if(text.contains(c[0])){if(spec!=null)return null;spec=c;}
            if(spec!=null)return DeliveryPlan.lua(HEADER+LIB+CROP.replace("CROP'",spec[1]+"'").replace("SEED",spec[2]).replace("ITEM",spec[3]).replace("AGE",spec[4]).replace("LIMIT",""+(n==0?48:n)),"只收成熟"+spec[0]+"并原地补种");
        }
        var fetch=Pattern.compile("(?:请|帮我|去|从|附近|的|把|将)*(?:箱子|木桶|箱)(?:里面|里|中)?(?:拿|取|带)(?:出|来)?[0-9一二三四五六七八九十两]+(?:个|块|根|枚|颗)?([\\p{IsHan}]+?)(?:交给我|给我|送给我|送过来|拿给我|带给我)").matcher(text);
        if(n>0&&fetch.matches()){
            String id=Planner.id(fetch.group(1));
            if(id!=null){id=id.replaceFirst("^minecraft:","");if(id.matches("[a-z0-9_]+"))return fetch(who,id,n);}
        }
        return null;
    }
    static String species(String text){
        return WOOD.entrySet().stream().filter(e->text.contains(e.getKey())).max(Comparator.comparingInt(e->e.getKey().length())).map(Map.Entry::getValue).orElse("");
    }
    static AssistantTurn pickup(String wood){return pickup(wood,null);}
    static AssistantTurn pickup(String wood,Map<String,Integer> original){
        String initial=original==null?"nil":"{"+String.join(",",original.entrySet().stream()
            .map(e->"['"+e.getKey()+"']="+e.getValue()).toList())+"}";
        return DeliveryPlan.lua(HEADER+LIB+GROUND_LOGS.replace("INITIAL",initial).replace("SPECIES","'"+wood+"'"),"只捡地面原木并核对存入量，不砍树");
    }
    static AssistantTurn gather(UUID who,String wood){return logs(who,wood,0,false,true);}
    static AssistantTurn restart(UUID who,ForestPlan.State s){
        return cycle(who,null,s.rounds,s.done,s.total,s.anchor,s.wood,System.nanoTime());
    }
    static String checkedWood(String w){
        if(w==null||(!w.isEmpty()&&!WOOD.containsValue(w)))throw new IllegalArgumentException("无效树种");
        return w;
    }
    private static String makeAnchor(String root,String boxPos){
        return "local log=id('log')\nlocal sap=wood=='mangrove' and id('propagule') or id('sapling')\n"
            +"local tree={pos="+root+",name=log}\nlocal box={p="+boxPos+"}\n"
            +"if not WATCH then local a=m.self().pos if math.abs(a.x-tree.pos.x)>6 or math.abs(a.z-tree.pos.z)>6 then m.walk(tree.pos,2) end end\n"
            +"local supply=nil\nfor _,b in ipairs(m.find_blocks('chest','barrel',{radius=16,count=16})) do "
            +"if (boxcount(b.pos,sap) or 0)>0 then supply=b.pos break end end\n";
    }
    static AssistantTurn restoreTree(UUID id,ForestPlan.State s,boolean run)throws Exception{
        checkedWood(s.wood);
        int[] p=s.coords;
        if(p!=null){
            if(p.length!=6||s.wood.isEmpty())throw new IllegalArgumentException();
            s.anchor=makeAnchor("{x="+p[0]+",y="+p[1]+",z="+p[2]+"}","{x="+p[3]+",y="+p[4]+",z="+p[5]+"}");
        }
        s.interrupted=false;s.recovering=true;
        ForestPlan.restore(id,s);
        return run?restart(id,s):null;
    }
    private static String point(Matcher m,int i){
        return "{x="+m.group(i)+",y="+m.group(i+1)+",z="+m.group(i+2)+"}";
    }
    private static AssistantTurn cycle(UUID who,Cycle previous,int goal,int done,int total,String anchor,String wood,long since){
        var farm=ForestPlan.get(who);
        if(farm==null||farm.paused||farm.interrupted)return DeliveryPlan.reply("已暂停树场。");
        String start=anchor==null?TREE_START:TREE_HEAD+anchor;
        var decision=farm.decision;
        String program=(start+ORCHARD).replace("CHECKPOINT",decision==null?"nil":decision.lua()).replace("SPECIES","'"+wood+"'").replace("LIMIT","0")
            .replace("PLANT","true").replace("CHOP","true").replace("ROUNDS",""+goal)
            .replace("RECOVERING",""+farm.recovering).replace("BASEHAND",""+farm.carried).replace("BASESTOCK",""+farm.stored)
            .replace("DONE",""+done).replace("TOTAL",""+total)
            .replace("ACQUIRE",""+(anchor==null)).replace("ALLOW_SAPLING","true").replace("WATCH",""+farm.watch)
            .replace("STORE",""+farm.store).replace("QUOTA",""+farm.limit);
        var turn=DeliveryPlan.lua(HEADER+LIB+program,decision!=null?decision.label():(farm.model?"本地模型规划 · ":"")+(farm.watch?"原地观察树木，不采伐":(farm.store?"固定树位砍树、存箱、补种，第 ":"原地砍树、收集、补种，第 ")+(done+1)+" 轮"+(goal==0?"，可用 /ai stop 停止":"，共 "+goal+" 轮")));
        var next=new Cycle(turn.toolCalls().get(0).id(),goal,done,total,anchor,wood,since);
        if(previous==null)cycles.put(who,next);
        else if(!cycles.replace(who,previous,next))return DeliveryPlan.reply("树场已停止。");
        trees.put(who,System.nanoTime()+TimeUnit.MINUTES.toNanos(5));
        TaskMemory.save(who,null,farm);
        return turn;
    }
    private static AssistantTurn advance(UUID who,Cycle c,String receipt)throws Exception{
        var result=JsonParser.parseString(receipt).getAsJsonObject();
        if(!result.has("success")||!result.get("success").getAsBoolean())return null;
        String msg=result.get("message").getAsString();
        var pin=Pattern.compile("AP_PIN:([a-z_]+):(-?\\d+):(-?\\d+):(-?\\d+):(-?\\d+):(-?\\d+):(-?\\d+)").matcher(msg);
        var step=Pattern.compile("AP_ORCHARD:(\\d+):(\\d+):([A-Z]+)").matcher(msg);
        if(!step.find()||!pin.find()||!WOOD.containsValue(pin.group(1)))return null;
        var farm=ForestPlan.get(who);
        if(farm==null||farm.paused||farm.interrupted)return null;
        int count=Integer.parseInt(step.group(1)),total=Integer.parseInt(step.group(2));
        String status=step.group(3);
        boolean waiting=status.equals("WAIT")||status.equals("PIN");
        String anchor=makeAnchor(point(pin,2),point(pin,5));
        if(c.anchor!=null&&(!anchor.equals(c.anchor)||!pin.group(1).equals(c.species)))return null;
        farm.coords=java.util.stream.IntStream.rangeClosed(2,7).map(i->Integer.parseInt(pin.group(i))).toArray();
        farm.anchor=anchor;farm.wood=pin.group(1);
        farm.done=count;farm.total=total;farm.recovering=false;
        var base=Pattern.compile("AP_BASE:(\\d+):(-?\\d+)").matcher(msg);
        if(base.find()){farm.carried=Integer.parseInt(base.group(1));farm.stored=Integer.parseInt(base.group(2));}
        if(status.equals("REVIEW")){
            var data=Pattern.compile("AP_REVIEW:(\\d+):(\\d+):(\\d+):(\\d+):(\\d+):(\\d+)").matcher(msg);
            if(!data.find()||count!=c.round||total!=c.total||farm.decision!=null)
                return DeliveryPlan.reply("无法核对本轮的拾取记录，没有重复砍树。");
            var seen=new ForestDecision.Observation(Integer.parseInt(data.group(1)),Integer.parseInt(data.group(2)),
                Integer.parseInt(data.group(3)),Integer.parseInt(data.group(4)),Integer.parseInt(data.group(5)),Integer.parseInt(data.group(6)));
            farm.decision=new ForestDecision.Decision(seen,ForestDecision.Action.SEARCH,false);
            TaskMemory.save(who,null,farm);
            var next=ForestDecision.choose(farm,seen);
            if(Thread.currentThread().isInterrupted()||cycles.get(who)!=c||farm.paused||farm.interrupted)
                throw new InterruptedException();
            farm.decision=next;
            return cycle(who,c,c.target,count,total,anchor,pin.group(1),c.since);
        }
        farm.decision=null;
        var shortage=Pattern.compile("AP_MISSING:([0-9]+):([0-9]+)").matcher(msg);
        if(shortage.find()){
            int seen=Integer.parseInt(shortage.group(1)),got=Integer.parseInt(shortage.group(2));
            String note="本轮确认收集 "+got+" 根，另有 "+(seen-got)+" 根未核实。已补种。"+
                (status.equals("NEXT")?"继续下一轮。":"");
            net.minecraft.class_310.method_1551().execute(()->Companion.info(note));
        }
        farm.missingAxe=status.equals("AXE");
        if(farm.missingAxe&&farm.autoAxe){
            end(who);
            farm.missingAxe=false;return ForestPlan.repair(who,farm);
        }
        if(!waiting&&!status.equals("NEXT")){
            farm.paused=true;
            if(status.equals("OK")||status.equals("STOCK"))TaskMemory.erase(who);
            else TaskMemory.save(who,null,farm);
            if(status.equals("STOCK")){
                end(who);
                return DeliveryPlan.reply("树场附近已存原木达到 "+farm.limit+" 根，已停。完成 "+count+" 轮。");
            }
            if(status.equals("OK")&&!farm.store){
                end(who);
                return DeliveryPlan.reply("已采集 "+total+" 根原木放在背包里，完成 "+count+" 轮补种。");
            }
            return null;
        }
        if(count!=c.round+(waiting?0:1)||(waiting?total!=c.total:total<c.total)||c.target!=0&&count>=c.target)return null;
        return cycle(who,c,c.target,count,total,anchor,pin.group(1),waiting?c.since:System.nanoTime());
    }
    private static AssistantTurn fetch(UUID who,String id,int n) throws Exception {
        return fetch(who,id,n,0,false);
    }
    static AssistantTurn fetch(UUID who,String id,int n,int credit,boolean wide) throws Exception {
        var server=net.minecraft.class_310.method_1551().method_1576();
        if(server==null)return null;
        var ready=new CompletableFuture<Boolean>();
        server.execute(()->{
            var bot=server.method_3760().method_14602(who);
            if(bot!=null)Handoff.start(bot,Map.of("minecraft:"+id,n));
            ready.complete(bot!=null);
        });
        if(!ready.get(4,TimeUnit.SECONDS))return DeliveryPlan.reply("伙伴不在线，未取物。");
        return DeliveryPlan.lua(HEADER+LIB+FETCH.replace("ITEM",id).replace("LIMIT",""+n)
            .replace("local moved=0","local moved="+credit).replace("radius=16,count=16",wide?"radius=32,count=64":"radius=16,count=16"),"从容器取出指定物品交给主人");
    }
    private static AssistantTurn logs(UUID who,String species,int n,boolean plant,boolean chop){
        if(chop)trees.put(who,System.nanoTime()+TimeUnit.MINUTES.toNanos(2));
        return DeliveryPlan.lua(HEADER+LIB+LOGS.replace("SPECIES","'"+species+"'").replace("LIMIT",""+n).replace("PLANT",""+plant).replace("CHOP",""+chop),"核对原木、拾取并存箱"+(plant?"，原地补种":""));
    }
    private static AssistantTurn report(UUID who,String code,String raw){
        boolean received=code.contains("AP_GIVE:")&&Handoff.received(who);
        JsonObject result=JsonParser.parseString(raw).getAsJsonObject();
        String msg=result.has("message")?result.get("message").getAsString():"";
        if(!result.has("success")||!result.get("success").getAsBoolean())return DeliveryPlan.reply("执行中断，未确认完成。"+AgentBridge.clip(msg,185));
        Matcher orchard=Pattern.compile("AP_ORCHARD:([0-9]+):([0-9]+):([A-Z]+)").matcher(msg);
        if(orchard.find()){
            String why=switch(orchard.group(3)){
                case "OK"->"已完成，最后一株也已补种。";
                case "AXE"->"缺斧头，已停。";
                case "SAP"->"树苗不足，保留原树。";
                case "BOX"->"无法核实存箱数量，已停。";
                case "SEED"->"没有确认补种成功，已停。";
                case "DROP"->"有原木或树苗未收齐，已停。";
                default->"原树位发生变化或有残余树干，已停。";
            };
            return DeliveryPlan.reply("确认完成 "+orchard.group(1)+" 轮，累计存入 "+orchard.group(2)+" 根原木。"+why);
        }
        if(msg.contains("AP_NEAR"))return DeliveryPlan.reply("我过来了。说「接着干」就能恢复已暂停的树场任务。");
        if(msg.contains("AP_NO_BOX"))return DeliveryPlan.reply("附近没有可读取的箱子或木桶，没改动物品。");
        if(msg.contains("AP_NO_TREE"))return DeliveryPlan.reply("没找到可存的原木或符合条件的树，这一轮没有存入。");
        if(msg.contains("AP_GROUP"))return DeliveryPlan.reply("深色橡木需要四棵树苗，未开始单株补种。");
        if(msg.contains("AP_SAPLING"))return DeliveryPlan.reply("没有对应的树苗，已保留原树。");
        if(msg.contains("AP_ARRIVE"))return DeliveryPlan.reply("已绕行到目标附近并核对位置。");
        if(msg.contains("AP_BLOCKED"))return DeliveryPlan.reply("没有到达目标或方块仍在，已停止。");
        if(msg.contains("AP_CHANGED"))return DeliveryPlan.reply("存入前后数量不一致，请检查箱子和背包。");
        if(msg.contains("AP_OFFLINE"))return DeliveryPlan.reply("主人已离线，物品留在背包里。");
        Matcher mark=Pattern.compile("AP_(LOG|CROP|GIVE|SHORT):(\\d+):(\\d+)(?::(\\d+):(\\d+))?").matcher(msg);
        if(!mark.find())return DeliveryPlan.reply("未收到可核对的结果，已停止。");
        int a=Integer.parseInt(mark.group(2)),b=Integer.parseInt(mark.group(3));
        String leftover=msg.contains("AP_PARTIAL")?"附近仍有目标方块或掉落物，未全部完成。":"";
        return DeliveryPlan.reply(switch(mark.group(1)){
            case "LOG"->a==0?"没有找到可入箱的新原木。":"本轮已存入 "+a+" 根原木。"+(b==1?"已补种。":"1".equals(mark.group(5))?"未确认补种。":"")+(Integer.parseInt(mark.group(4))>a?"还没凑够需要的数量。":"")+leftover;
            case "CROP"->"收获 "+b+" 株，成功补种 "+a+" 株。"+leftover;
            case "GIVE"->received&&a==b?"已交到你背包里，共 "+a+" 件。":"没有确认全部交到你背包，请检查空间和附近掉落物。";
            default->"只取到 "+a+" 件，目标 "+b+" 件，暂存在背包。";
        });
    }
}
