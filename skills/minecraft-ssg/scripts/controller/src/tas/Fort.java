package tas;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.inventory.ClickType.*;
import static tas.T.*;

public class Fort {
 static boolean sticksMade;
 static final int RESERVE=3;
 static LowerTrade lower;
 static final java.util.HashMap<Integer,Integer> offers=new java.util.HashMap<>();
 static int step,age,tx,tz,ty,due,tossed,start,first,probe,late;
 static void reset(){
   sticksMade=false;
   lower=null;
   offers.clear();
   step=age=tx=tz=ty=due=tossed=start=first=probe=late=0;
 }
 static void stage(int n){log("Fort "+step+" -> "+n+" took "+age);step=n;age=0;}
 static int index(Item it){int i=slot(it);if(i<0)fail("missing "+it);return (i<9?36+i:i)+(p.containerMenu instanceof CraftingMenu?1:0);}
 static void fill(Item it,int... cells){
   int n=index(it);
   click(n,0,PICKUP);
   for(int k:cells)click(k,1,PICKUP);
   if(!p.inventory.getCarried().isEmpty())click(n,0,PICKUP);
 }
 static boolean craft(Item item,int target,Runnable task){
   if(tick<due)return false;
   if(count(item)>=target)return true;
   var m=p.containerMenu;
   if(m.getSlot(0).getItem().getItem()==item){click(0,0,QUICK_MOVE);due=tick+2;}
   else{
     for(int i=1;i<=(m instanceof CraftingMenu?9:4);i++)if(m.getSlot(i).hasItem())return false;
     task.run();
   }
   return false;
 }
 static boolean chest(int i,int k,Item marker,Item... want){
   if(!(p.containerMenu instanceof ChestMenu m)){
     if(age%4==1){
       // A pearl drop may fill the hotbar slot emptied by the final ingot.
       // Right-click chests with a non-usable item so a miss cannot spend it.
       if(p.getMainHandItem().getItem()==ENDER_PEARL)select(count(STICK)>0?STICK:WOODEN_AXE);
       if(!use(i,72,k,null)&&age%12==1)log("Fort chest blocked "+i+","+k+" "+c.hitResult);
     }
     return false;
   }
   int n=m.getItems().size()-36;
   boolean ready=false;
   for(int j=0;j<n;j++)if(m.getSlot(j).getItem().getItem()==marker)ready=true;
   if(!ready){if(age%8==7)close();return false;}
   for(int j=0;j<n;j++){
     Item here=m.getSlot(j).getItem().getItem();
     for(Item a:want)if(here==a){click(j,0,QUICK_MOVE);break;}
   }
   close();
   log("Fort loot "+i+","+k+" "+bag());
   return true;
 }
 static boolean eat(){
   if(p.isUsingItem()){keys("right");return true;}
   if(p.getFoodData().needsFood()&&p.getHealth()<14){
     for(Item food:new Item[]{COOKED_PORKCHOP,COOKED_BEEF,COOKED_MUTTON,BREAD,PORKCHOP,BEEF,MUTTON})if(count(food)>0){
       select(food);look(p.yRot,-58);use();keys("right");return true;
     }
   }
   return false;
 }
 static void toss(){
   select(GOLD_INGOT);
   double a=7.52+.46*Math.cos(tossed*2.5), b=9.34+.89*Math.sin(tossed*1.71);
   double d=dist(a,b);
   look(Math.toDegrees(Math.atan2(x-a,b-z)),Math.max(18,88-d*32));
   T.sync();drop();tossed++;
 }
 // Give a nearby adult the first bar on the same pass as the initial toss.
 // Waiting for the whole stack to hit the floor loses part of the first 6 s trade.
 static boolean give(){
   if(count(GOLD_INGOT)==0 || p.isUsingItem() || c.screen!=null)return false;
   Piglin best=null;
   for(var e:w.entitiesForRendering()){
     if(!(e instanceof Piglin pig)||!e.isAlive()||!pig.isAdult()||p.distanceTo(pig)>2.85||
        pig.getOffhandItem().getItem()==GOLD_INGOT||tick-offers.getOrDefault(e.getId(),-200)<5||!p.canSee(pig))continue;
     if(best==null||p.distanceTo(pig)<p.distanceTo(best))best=pig;
   }
   if(best==null)return false;
   select(GOLD_INGOT);aim(best.getX(),best.getY()+1.15,best.getZ());
   if(!T.entityUse(best))return false;
   // The server confirms a right-click on a later tick. Do not also drop a bar.
   due=tick+3;
   offers.put(best.getId(),tick);
   if(start==0){start=time;log("Fort first hand offer t="+time+" at "+best.position());}
   return true;
 }
 static void bench(){
   if(!(p.containerMenu instanceof CraftingMenu)){
     if(ty==0){
       select(CRAFTING_TABLE);
       for(int[] spot:new int[][]{{6,10},{7,7},{6,9},{6,8},{7,10},{7,8},{8,11},{6,11}}){
         int i=spot[0],k=spot[1],h=air(i,71,k)?71:72;
         if(dist(i+.5,k+.5)>3.6||!air(i,h,k)||air(i,h-1,k))continue;
         if(visibleUse(i,h-1,k,Direction.UP)&&block(i,h,k)==Blocks.CRAFTING_TABLE){
           tx=i;ty=h;tz=k;log("Fort bench "+tx+","+ty+","+tz);return;
         }
       }
     }else if(age%4==1)use(tx,ty,tz,null);
     if(age>12)center(7.38,9.5,.21);
     return;
   }
   if(!craft(OAK_BOAT,1,()->fill(OAK_PLANKS,1,3,4,5,6)))return;
   if(!sticksMade&&p.containerMenu.getSlot(0).getItem().getItem()!=BOW&&!craft(STICK,3,()->fill(OAK_PLANKS,1,4)))return;
   sticksMade=true;
   if(!craft(BOW,1,()->{fill(STICK,2,4,8);fill(STRING,3,6,9);}))return;
   close();log("Fort crafted "+bag());stage(9);
 }
 static void trade(){
   int busy=0,ground=0,nearby=0;
   Piglin merchant=null;
   ItemEntity pearl=null;
   double best=12;
   for(var e:w.entitiesForRendering()){
     if(!e.isAlive()||e.getY()<70.4||e.getY()>74.3||e.getZ()<2||e.getZ()>15||e.getX()<3||e.getX()>15)continue;
     if(e instanceof Piglin pg&&pg.isAdult()){
       nearby++;
       if(pg.getOffhandItem().getItem()==GOLD_INGOT)busy++;
       else if(p.distanceTo(pg)<2.9&&p.canSee(pg)&&(merchant==null||p.distanceTo(pg)<p.distanceTo(merchant)))merchant=pg;
     }else if(e instanceof ItemEntity it){
       Item i=it.getItem().getItem();
       if(i==GOLD_INGOT)ground+=it.getItem().getCount();
       if(i==ENDER_PEARL&&dist(it.getX(),it.getZ())<best){pearl=it;best=dist(it.getX(),it.getZ());}
     }
   }
   int pearls=count(ENDER_PEARL);
   if(pearl!=null&&first==0){first=tick;log("Fort first pearl @ "+time+" gain="+pearl.getItem());}
   if(age%30==1)log("Fort barter busy="+busy+"/"+nearby+" gold="+ground+"/"+count(GOLD_INGOT)+" pearls="+pearls+" drop="+(pearl==null?"-":pearl.position()));
   if(pearls>=5){
      if(p.isUsingItem()&&eat())return;
      stage(10);walk(7.76,10.6);return;
   }
   // The first trade takes about 120 ticks. Never charge time spent in the
   // overworld against an in-progress offer, or forget a pearl still in flight.
   late=busy==0 && pearl==null ? late+1 : 0;
   if(LowerTrade.leaveUpper(age,late,nearby,busy,pearl!=null,count(GOLD_INGOT))){
      if(p.isUsingItem()&&eat())return;
      log("Fort fallback upper="+nearby+" busy="+busy+" gold="+count(GOLD_INGOT)+" pearls="+pearls);
      lower=new LowerTrade();
      if(lower.west())stage(18);
      else {stage(10);walk(7.76,10.6);}
      return;
   }
   if(age>655||age>152&&pearl==null&&ground+busy+count(GOLD_INGOT)==0)fail("no pearl trade");
   if(nearby>0&&count(GOLD_INGOT)>RESERVE&&!p.isUsingItem()&&tick>=due&&pearl==null){
     if(merchant!=null&&give())return;
     // Keep enough recovered ingots to serve a piglin when its offhand clears.
     if(ground<Math.max(1,nearby-busy)){
       due=tick+2;toss();return;
     }
   }
   if(pearl!=null){
     double a=Math.max(6.55,Math.min(8.64,pearl.getX())),b=Math.max(6.65,Math.min(10.72,pearl.getZ()));
     if(pearl.getX()>8.6&&b>9.7)a=Math.min(9.52,pearl.getX());
     if(pearl.getY()<71.6 && pearl.getZ()>10.86 && pearl.getZ()<13.8 && pearl.getX()>5.5 && pearl.getX()<8.85){
        a=Math.max(6.34,Math.min(7.63,pearl.getX()));b=Math.max(11.48,Math.min(12.18,pearl.getZ()));
        if(p.horizontalCollision && z<11.4) keys("jump");
     }
     center(a,b,.16);
   }else{
     center(7.50,9.72+.52*Math.sin(age*.085),.52);
   }
   if(x>=8&&z<=10.95)keys("shift");
   eat();
 }
 static void walk(double a,double b){go(a,b,.13,true,p.horizontalCollision);}
 public static boolean run(){
   age++;
   if(age%35==1)log("Fort step="+step+" t="+age+" y="+y+" slot="+p.getMainHandItem()+" "+p.containerMenu+" health="+p.getHealth());
   if(age>190&&step!=9&&step!=18)fail("Fort stuck "+step+" "+bag());
   if(p.isInLava()){go(7.53,z>15?19.5:9.5,.18,true,true);return false;}
   if((step==10||step==11) && x<=5.99 && y<71 && z>=9 && z<12.99){
     lower=LowerTrade.fromWest();
     stage(18);
   }
   switch(step){
     case 0->{
       if(x>18||y<30)return false;
       if(age<=3)log("Fort entry "+bag());
       if(x>6.1&&y>=70.9){stage(1);go(7.72,8.28,.08,false,p.isOnGround()&&y<71.95);}
       else go(7.74,8.38,.1,true,p.isOnGround()||p.horizontalCollision);
     }
     case 1->{
       if(y<71.98){go(7.58,8.45,.08,false,p.isOnGround());return false;}
       if(dist(7.76,8.28)<.36&&y<=72.21&&Math.hypot(vx,vz)<.168){stage(2);return false;}
       if(center(7.79,8.22,.16))stage(2);
     }
     case 2->{
       if(chest(11,5,GOLD_BLOCK,GOLD_BLOCK,BONE_BLOCK,GILDED_BLACKSTONE)){stage(3);openInv();}
       else if(c.screen==null&&age>4)center(7.91,8.36,.14);
     }
     case 3->{
       if(p.containerMenu!=p.inventoryMenu){close();return false;}
       if(count(GOLD_INGOT)>=9){close();stage(4);return false;}
       if(c.screen==null){openInv();return false;}
       if(p.containerMenu.getSlot(0).getItem().getItem()==GOLD_INGOT){click(0,0,QUICK_MOVE);close();stage(4);}
       else if(!p.containerMenu.getSlot(1).hasItem()&&count(GOLD_BLOCK)>0)fill(GOLD_BLOCK,1);
     }
     case 4->{
       if(tick<due)break;
       if(count(GOLD_INGOT)>RESERVE&&age<=15){
          if(!give())toss();
          if(age==1||age==5||age==9)log("Fort give "+age+" left="+count(GOLD_INGOT)+" tossed="+tossed);
       }else if(age>1)stage(5);
     }
     case 5->{
       if(chest(11,8,IRON_INGOT,ARROW,STRING,GOLDEN_LEGGINGS,BONE_BLOCK,CRYING_OBSIDIAN,GILDED_BLACKSTONE))stage(6);
       else if(c.screen==null&&age>4)center(7.78,age%26<14?8.55:9.22,.13);
     }
     case 6->{
       if(count(GOLDEN_LEGGINGS)>0){select(GOLDEN_LEGGINGS);look(115,-55);use();}
       stage(7);
     }
     case 7->{if(center(7.45,9.4,.32)||age>15)stage(8);}
     case 8->bench();
     case 9->trade();
     case 10->{if(z>10.12&&x<8.55)stage(11);else walk(7.76,10.6);}
     case 11->{if(z>=11.45&&x>=8.75)stage(12);else walk(9.45,11.95);}
     case 12->{
       if(lower==null && age<5 && count(GOLD_INGOT)>2){select(GOLD_INGOT);look(135,56);T.sync();drop();}
       if(lower!=null && lower.offerAhead())break;
       if(z>=15.3)stage(lower==null?13:18);else walk(lower==null?9.45:10.26,16.3);
     }
     case 18->{if(lower.tickTrade()){lower=null;stage(13);}}
     case 13->{if(z>16.6&&count(GOLD_INGOT)>0){select(GOLD_INGOT);look(age%2==0?43:0,17);T.sync();drop();}if(y>=71.95&&z>18.6)stage(14);else walk(6.63,19.34);}
     case 14->{if(count(GOLD_INGOT)>0){select(GOLD_INGOT);look(-48,45);T.sync();drop();}if(center(6.80,21.08,.18))stage(15);if(z>=20.8)keys("shift");}
     case 15->{
       if(chest(9,24,OBSIDIAN,OBSIDIAN,STRING,BONE_BLOCK,ARROW))stage(16);
       else if(age>4&&c.screen==null)center(6.78,21.34,.14);
     }
     case 16->{
       if(chest(9,21,OBSIDIAN,OBSIDIAN,GOLDEN_BOOTS,ARROW,CRYING_OBSIDIAN))stage(17);
       else if(age>4&&c.screen==null)center(6.58,20.5,.22);
     }
     case 17->{
       if(age==1&&count(GOLDEN_BOOTS)>0){select(GOLDEN_BOOTS);look(120,-60);use();}
       if((count(STRING)>=4 || c.screen!=null) && age<22 && count(WHITE_WOOL)==0){
           if(!RCraft.make(WHITE_WOOL,1))return false;
         }
         if(c.screen!=null){close();return false;}
         if(center(6.5,19.33,.25)){
         if(count(OBSIDIAN)<10||count(ENDER_PEARL)<5||count(BOW)==0||count(OAK_BOAT)==0||count(ARROW)==0)fail("Fort incomplete "+bag());
         return true;
       }
     }
   }
   return false;
 }
}
