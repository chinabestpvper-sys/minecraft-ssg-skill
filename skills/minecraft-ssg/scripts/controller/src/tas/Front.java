package tas;
import static tas.T.*;
import static net.minecraft.world.item.Items.*;
import net.minecraft.core.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Pig;
public class Front {
 static int s,t,target,lit,done,attempt;
 static void reset(){s=t=target=lit=done=attempt=0;}
 static void step(int n){s=n;t=0;log("Front "+s+" "+bag());}
 static boolean collect(net.minecraft.world.item.Item a,double rad){
  ItemEntity it=null;for(var e:w.entitiesForRendering())if(e instanceof ItemEntity i && i.isAlive()&&i.getItem().getItem()==a&&p.distanceTo(i)<rad&&(it==null||p.distanceTo(i)<p.distanceTo(it)))it=i;
  if(it==null)return false;go(it.getX(),it.getZ(),.32,false,p.horizontalCollision);return true;
 }
 public static void run(){
  t++;if(t>840)fail("opening stalled "+s);if(t%30==1)log("F"+s+" t="+t+" "+bag()+" "+RCraft.missing);
  final int minCookedPork = 3;
  // Recheck the inventory on the way back, at ignition and during portal transit.
  if(s>=14 && s<=16 && count(COOKED_PORKCHOP)<minCookedPork)fail("not enough cooked pork for Nether");
  switch(s){
   case 0->{if(t>220 && x<65)fail("opening blocked by tree");if(RPath.go(72.62,100.5,.51)&&p.isOnGround())step(1);}
   case 1,2->{
    int i=73,b=68;
    for(int h:s==1?new int[]{b+1,b,b+2}:new int[]{b+3,b+4})if(block(i,h,100)==Blocks.OAK_LOG){
      if(count(OAK_LOG)>=3)break; if(s==2&&t<32&&collect(OAK_LOG,3.2))return;
      if(canDig(i,h,100)){dig(i,h,100);if(h==b+2&&dist(73.5,100.5)>1.05)keys("w walk");}else if(dist(i+.5,100.5)>.7)RPath.go(i+.5,100.5,.55);else if(t%40==1)log("blocked "+h);
      return;
    }
    if(count(OAK_LOG)<3&&t<(s==1?318:245)&&collect(OAK_LOG,6))return;
    if(count(OAK_LOG)<3&&s==1){if(t>250)step(2);}else if(count(OAK_LOG)>=3)step(3);else if(t>450)fail("wood dropped above");
   }
   case 3->{if(RCraft.makePlanks(12))step(4);}
   case 4->{if(RCraft.make(STICK,4))step(5);}
   case 5->{if(RCraft.make(WOODEN_AXE,1))step(6);}
   case 6->{
     if(count(OAK_LOG)==0 && (block(73,71,100)==Blocks.OAK_LOG || count(CRAFTING_TABLE)>0)){
       select(WOODEN_AXE);
       if(collect(OAK_LOG,5))return;
       if(block(73,71,100)==Blocks.OAK_LOG && canDig(73,71,100)){dig(73,71,100);return;}
       if(t>49 && block(73,72,100)==Blocks.OAK_LOG && canDig(73,72,100)){dig(73,72,100);return;}
       if(t>110)fail("upper log inaccessible");return;
     }
     if(count(CRAFTING_TABLE)>0){step(17);return;}
     if(collect(CRAFTING_TABLE,5))return;
     BlockPos b=RCraft.table;
     if(b!=null && block(b.getX(),b.getY(),b.getZ())==Blocks.CRAFTING_TABLE){select(WOODEN_AXE);dig(b.getX(),b.getY(),b.getZ());}
   }
   case 17->{if(RCraft.makePlanks(7))step(18);}
   case 18->{if(RCraft.make(STICK,4))step(7);}
   case 7->{if(RPath.go(82.55,100.50,.89))step(8);}
   case 8->{
    if(p.containerMenu instanceof ChestMenu m){
     if(m.getItems().subList(0,27).stream().anyMatch(a->a.getItem()==GOLDEN_HELMET)){
      for(int i=0;i<27;i++)if(!m.getSlot(i).getItem().isEmpty())click(i,0,ClickType.QUICK_MOVE);
      close();step(9);
     }
    }else if(t%5==1&&!visibleUse(84,72,100,null))RPath.go(82.5,100.5,.33);
   }
   case 9->{
     if(PclRun.realtime){
        for(var gear:new Item[]{GOLDEN_CHESTPLATE,GOLDEN_HELMET}){
          if(count(gear)>0){select(gear);look(60,-62);use();return;}
        }
        step(10);return;
     }
     if(t==1||t==5){select(t==1?GOLDEN_CHESTPLATE:GOLDEN_HELMET);look(60,-62);use();return;}
     if(t>6) step(10);
   }
   case 10->{
     if(x<82.74||z<100.72||y<72.8){go(83.7,101.48,.14,false,p.isOnGround());return;}
     if(p.isOnGround()&&center(84.25,101.48,.19))step(11);
   }
   case 11->{
     if(count(OBSIDIAN)>0)select(OBSIDIAN);
     for(int h=73;h<=75;h++)if(block(83,h,102)!=Blocks.OBSIDIAN){
       if(!visibleUse(83,h-1,102,Direction.UP)&&p.isOnGround())keys("jump");return;
     }
     for(int i=85;i>=84;i--)if(block(i,76,102)!=Blocks.OBSIDIAN){
       if(!visibleUse(i+1,76,102,Direction.WEST)&&p.isOnGround())keys("jump");return;
     }
     step(12);
   }
   case 12->{if(t>8&&x>85.2&&z>103.5||RPath.go(99.5,119.5,10.5))step(13);}
   case 13->{if(t%26==0)attempt=0;
    if(collect(COOKED_PORKCHOP,8))return;
    if(collect(PORKCHOP,4))return;
    Pig pig=null;
    for(var e:w.entitiesForRendering())if(e instanceof Pig a&&a.isAlive()&&!a.isBaby()&&(!PclRun.realtime || a.getY()>=y-2.4 || p.canSee(a) && a.getY()>68)&&p.distanceTo(a)<36&&(pig==null||a.getId()==target||p.distanceTo(pig)>p.distanceTo(a)&&pig.getId()!=target))pig=a;
    if(t%30==1)log("pig "+(pig==null?"none":pig.position()+" hp="+pig.getHealth()+" fire="+pig.isOnFire()));
    if(PclRun.realtime){
      if(t>370 && count(COOKED_PORKCHOP)==0)fail("no accessible cooked food");
    }else if(tick>840 && count(COOKED_PORKCHOP)==0)fail("pace: no cooked food after 42s");
    if(count(COOKED_PORKCHOP)>=minCookedPork){if(t-done>2)step(14);return;}
    if(t>670)fail("not enough cooked pork for Nether");
    if(pig==null){RPath.go(101.5,121.5,1.2);return;}
    target=pig.getId();double xx=pig.getX(),zz=pig.getZ(),d=dist(xx,zz);
    if(d>2.6){RPath.go(xx,zz,1.9);return;}
    if(d<1.15){look(Math.toDegrees(Math.atan2(x-xx,zz-z)),35);keys("s walk");return;}
    BlockPos b=pig.blockPosition();
    if(!pig.isOnFire() && tick-lit>6 && pig.getHealth()>2 && attempt<5 && pig.isOnGround()){
     select(FLINT_AND_STEEL);
     for(double dx:new double[]{0,-.39,.39})for(double dz:new double[]{0,-.39,.39}){
        BlockPos j=new BlockPos(xx+dx,pig.getY(),zz+dz);
        if(!j.equals(b) && dx==0 && dz==0)continue;
        if(air(j.getX(),j.getY(),j.getZ()) && visibleUse(j.getX(),j.getY()-1,j.getZ(),Direction.UP)){
            lit=tick;attempt++;return;
        }
     }
     attempt++;
     if(attempt<5){if(canDig(b.getX(),b.getY(),b.getZ())&&block(b.getX(),b.getY(),b.getZ())==Blocks.GRASS)dig(b.getX(),b.getY(),b.getZ());
        else {aim(xx,pig.getY()+.48,zz);keys("d walk");}return;}
    }
    select(WOODEN_AXE);aim(xx,pig.getY()+.48,zz);c.gameRenderer.pick(1);
    if(d>2.12)keys("w walk");
    if(p.getAttackStrengthScale(0f)<.965||tick-lit<3)return;
    if(pig.getHealth()>7&&p.isOnGround()){keys("jump");return;}
    if(pig.getHealth()>7&&vy>=0)return;
    if(c.hitResult instanceof net.minecraft.world.phys.EntityHitResult q && q.getEntity()==pig){
      keys("left");done=t;attempt=0;
    }else if(t%10<5)keys("d walk");
   }
   case 14->{if(RPath.go(85.52,103.57,.76))step(15);}
   case 15->{if(p.isUsingItem()){keys("right");return;}if(y<73){go(85.5,102.55,.2,false,p.isOnGround());return;}
    if(!p.isOnGround()||!center(85.35,102.42,.17))return;
    select(FLINT_AND_STEEL);if(visibleUse(84,72,102,Direction.UP))step(16);}
   case 16->{if(p.isUsingItem()){keys("right");return;}if(t%20==3)log("portal "+block(84,73,102));if(t<30)center(85.05,102.46,.13);else look(-60,12);}
  }
 }
}
