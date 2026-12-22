package tas;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.*;
import java.lang.invoke.*;


import java.util.*;import java.io.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
public class T{
 public static Minecraft c;public static LocalPlayer p;public static ClientLevel w;
 public static double x,y,z,vx,vy,vz;
 public static int tick,time;
 public static boolean cross;
 static volatile String world;
 static volatile boolean active,opened,stop,credits;
 static long start;static int tail,prev=-1,scene,delay=0,load;
 static double sec(){return start==0?0:((Live.pauseStart!=0?Live.pauseStart:System.nanoTime())-start)*1e-9;}
 public static void log(Object s){PclRun.journal.printf(Locale.ROOT,"SSG %d:%d/%d %.3f %.3f %.3f %.3f %.1fh %s%n",scene,time,tick,sec(),x,y,z,p==null?0:p.getHealth(),s);}
 static final class RouteFailure extends IllegalStateException {
   RouteFailure(String message){super(message);}
 }
 public static void fail(String msg){throw new RouteFailure(msg);}
 public static String bag(){String s="";for(int i=0;i<36;i++){var a=p.inventory.getItem(i);if(!a.isEmpty())s+=i+"="+a+(a.isDamageableItem()?"@"+a.getDamageValue():"")+",";}return s;}
 public static void look(double yaw,double pitch){p.yRot+=(float)Math.IEEEremainder(yaw-p.yRot,360);p.xRot=(float)Math.min(90,Math.max(-90,pitch));}
 public static void aim(double X,double Y,double Z){look(Math.toDegrees(Math.atan2(x-X,Z-z)),Math.toDegrees(Math.atan2(p.getEyeY()-Y,dist(X,Z))));}
 public static double dist(double X,double Z){return Math.hypot(x-X,z-Z);}
 static boolean wasAttack,wasUse,digging;
 static void clear(){
   var o=c.options;wasAttack=o.keyAttack.isDown();wasUse=o.keyUse.isDown();
   for(var k:new KeyMapping[]{o.keyUp,o.keyDown,o.keyLeft,o.keyRight,o.keyJump,o.keyShift,o.keySprint,o.keyAttack,o.keyUse})k.setDown(false);
   digging=false;
 }
 public static void keys(String s){
  var o=c.options;
  for(String k:s.split(" "))switch(k){
   case "w"->o.keyUp.setDown(true);case "s"->o.keyDown.setDown(true);case "a"->o.keyLeft.setDown(true);case "d"->o.keyRight.setDown(true);
   case "jump","space"->o.keyJump.setDown(true);case "sprint","ctrl"->o.keySprint.setDown(true);case "shift"->o.keyShift.setDown(true);
   case "left"->{if(!wasAttack&&!o.keyAttack.isDown())KeyMapping.click(o.keyAttack.getDefaultKey());o.keyAttack.setDown(true);}
   case "right"->{
     if(p.getMainHandItem().getItem()==Items.GOLDEN_APPLE &&
        (w.dimension()!=Level.END || End.step!=4 || !p.isOnGround() || Math.abs(y-88)>.02 || dist(-14.5,37.5)>.20))break;
     if(!wasUse&&!o.keyUse.isDown()&&!p.isUsingItem())KeyMapping.click(o.keyUse.getDefaultKey());o.keyUse.setDown(true);
   }
   case "","walk","lane"->{}default->fail("Unknown key "+k);
  }
  if(o.keyDown.isDown() || o.keyShift.isDown() || s.contains("walk"))o.keySprint.setDown(false);
  else if(o.keyUp.isDown())o.keySprint.setDown(true);
  // Pulse jump at ground contact in a two-block corridor. Never override precise controls.
  if(s.contains(" lane")&&scene!=3&&o.keySprint.isDown()&&o.keyUp.isDown()&&!o.keyShift.isDown()&&!o.keyDown.isDown()
    &&!o.keyUse.isDown()&&!o.keyAttack.isDown()&&c.screen==null&&!p.isUsingItem()&&!p.isPassenger()&&!p.isInWater()&&!p.isInLava()){
    var box=p.getBoundingBox();
    double rad=Math.toRadians(p.yRot),ax=-Math.sin(rad),az=Math.cos(rad),speed=Math.hypot(vx,vz);
    if(!w.noCollision(p,new AABB(box.minX,y+1.84,box.minZ,box.maxX,y+2.07,box.maxZ))){
       if(!p.isOnGround())o.keyJump.setDown(false);
       else if(p.isSprinting() && !p.horizontalCollision && speed>.105 && ax*vx+az*vz>.935*speed && p.getFoodData().getFoodLevel()>6){
         boolean clear=true;
         for(int i=1;i<=5;i++){
           double dx=.38*i*ax,dz=.38*i*az;
           BlockPos f=new BlockPos(x+dx,y-.04,z+dz);
           Block b=w.getBlockState(f).getBlock();
           Block a=w.getBlockState(f.above()).getBlock();
           if(!w.hasChunkAt(f)||b==Blocks.MAGMA_BLOCK||b==Blocks.CAMPFIRE||b==Blocks.SOUL_CAMPFIRE||a==Blocks.FIRE||a==Blocks.SOUL_FIRE||a==Blocks.NETHER_PORTAL||a==Blocks.END_PORTAL||
             !w.getFluidState(f.above()).isEmpty()||!w.getBlockState(f).isFaceSturdy(w,f,Direction.UP)||
             !w.noCollision(p,box.move(dx,.009,dz))){clear=false;break;}
         }
         if(clear){o.keyJump.setDown(true);log("Tunnel sprint-jump "+String.format(Locale.ROOT,"%.2f",Math.hypot(p.getX()-p.xOld,p.getZ()-p.zOld)*20)+" b/s entering");}
       }
    }
  }
 }
 public static boolean go(double X,double Z,double radius,boolean sprint,boolean jump){
   if(dist(X,Z)<radius)return true;
   look(Math.toDegrees(Math.atan2(x-X,Z-z)),13);
   keys("w"+(sprint?" sprint":" walk")+(jump?" jump":"")+(sprint&&dist(X,Z)>2.1?" lane":""));return false;
 }
 public static boolean center(double X,double Z,double tol){
   double ax=X-x,az=Z-z,d=Math.hypot(ax,az);
   if(d<tol&&Math.hypot(vx,vz)<Math.max(.003,tol*.46))return true;
   if(d>1.2)return go(X,Z,tol,true,false);
   double bx=ax-vx*2.16,bz=az-vz*2.16,b=Math.hypot(bx,bz);
   if(b<Math.max(tol*.65,.025))return false;
   double yaw=Math.toDegrees(Math.atan2(-bx,bz));
   int q=scene==1 && d<.85 && Math.hypot(vx,vz)<.12
       ?(int)Math.rint(Math.IEEEremainder(yaw-p.yRot,360)/90):0;
   // Choose an equivalent WASD vector for short corrections.
   String move=switch(q){case 1->"d";case -1->"a";case 0->"w";default->"s";};
   look(yaw-90*q,p.xRot);
   keys(move+(b<.14?" shift":" walk"));
   return false;
 }
 // Invoke the ordinary client controls. No fabricated hits or movement packets.
 static MethodHandle action(Class<?> type,String method){
   try{return MethodHandles.privateLookupIn(type,MethodHandles.lookup()).findVirtual(type,method,MethodType.methodType(void.class));}
   catch(Exception e){throw new IllegalStateException(e);}
 }
 static final MethodHandle submitView=action(LocalPlayer.class,"sendPosition");
 static final MethodHandle rightClick=action(Minecraft.class,"startUseItem");
 static void sync(){try{submitView.invokeExact(p);}catch(Throwable e){throw new IllegalStateException(e);}}
 static boolean clickUse(){
   if(p.getMainHandItem().getItem()==Items.GOLDEN_APPLE &&
      (w.dimension()!=Level.END || End.step!=4 || !p.isOnGround() || Math.abs(y-88)>.02 || dist(-14.5,37.5)>.20))return false;
   if(c.screen!=null||p.isUsingItem()||p.isHandsBusy()||c.gameMode.isDestroying())return false;
   interpolate=false;sync();
   try{rightClick.invokeExact(c);}catch(Throwable e){throw new IllegalStateException(e);}
   return true;
 }
 public static void use(){
   c.gameRenderer.pick(1f);
   if(p.getMainHandItem().isEdible() && c.hitResult instanceof BlockHitResult h &&
      (w.getBlockState(h.getBlockPos()).getBlock()==Blocks.CRAFTING_TABLE || w.getBlockState(h.getBlockPos()).getBlock()==Blocks.CHEST)){
       look(p.yRot,-70);c.gameRenderer.pick(1f);
   }
   clickUse();
 }
 static boolean target(BlockPos b,Direction face,double X,double Y,double Z){
   aim(X,Y,Z);c.gameRenderer.pick(1f);
   return c.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK &&
      b.equals(hit.getBlockPos()) && (face==null||face==hit.getDirection()) &&
      hit.getLocation().distanceTo(p.getEyePosition(1f))<=c.gameMode.getPickRange();
 }
 static final double[] grid={.5,.16,.84,.04,.96,.33,.67};
 static boolean findFace(BlockPos b,Direction face){
   if(w.isEmptyBlock(b))return false;
   int X=b.getX(),Y=b.getY(),Z=b.getZ();
   if(face==null){
     if(target(b,null,X+.5,Y+.5,Z+.5))return true;
     for(double u:grid)for(double v:grid)
       if(target(b,null,X+u,Y+v,Z+.08)||target(b,null,X+u,Y+v,Z+.92)||
          target(b,null,X+.92,Y+u,Z+v)||target(b,null,X+.08,Y+u,Z+v))return true;
     return false;
   }
   int dx=face.getStepX(),dy=face.getStepY(),dz=face.getStepZ();
   for(double u:grid)for(double v:grid){
     double a=dx==0?u:.5+.5*dx,h=dy==0?v:.5+.5*dy,k=dz==0?(dx!=0?u:v):.5+.5*dz;
     if(target(b,face,X+a,Y+h,Z+k))return true;
   }
   return false;
 }
 static boolean entityUse(net.minecraft.world.entity.Entity e){
   if(!p.canSee(e)||p.distanceTo(e)>3.0)return false;
   c.gameRenderer.pick(1f);
   return c.hitResult instanceof EntityHitResult r && r.getEntity()==e && clickUse();
 }
 public static boolean visibleUse(int X,int Y,int Z,Direction f){
    return findFace(new BlockPos(X,Y,Z),f)&&clickUse();
 }
 public static boolean use(int X,int Y,int Z,Direction f){
   var type=block(X,Y,Z);
   if(type==Blocks.CHEST||type==Blocks.CRAFTING_TABLE)f=null;
   boolean ok=visibleUse(X,Y,Z,f);
   if(!ok&&time%5==0)log("no click "+X+","+Y+","+Z+" "+f+" "+type+" "+c.hitResult);
   return ok;
 }
 static BlockPos lastDig,preAim;
 static int preAimTick,hitCount;
 static Vec3 visiblePoint(int X,int Y,int Z){
    if(air(X,Y,Z))return null;
    var eye=p.getEyePosition(1f);
    var b=new BlockPos(X,Y,Z);
    double reach=Math.min(4.45,c.gameMode.getPickRange()-.02);
    double[] f={.50,.16,.84};
    for(double j:new double[]{.5,.16,.84,.025})for(double i:f)for(double k:f){
       var dst=new Vec3(X+i,Y+j,Z+k);
       var r=w.clip(new ClipContext(eye,dst,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
       if(r.getType()==HitResult.Type.BLOCK&&b.equals(r.getBlockPos())&&r.getLocation().distanceTo(eye)<reach)return dst;
    }
    return null;
 }
 public static boolean canDig(int X,int Y,int Z){return visiblePoint(X,Y,Z)!=null;}
 public static boolean dig(int X,int Y,int Z){
   Vec3 dst=visiblePoint(X,Y,Z);
   var b=new BlockPos(X,Y,Z);
   if(dst==null){
     if(time%12==1)log("occluded "+b+" "+block(X,Y,Z));
     return false;
   }
   aim(dst.x,dst.y,dst.z);
   c.gameRenderer.pick(1f);
   if(!(c.hitResult instanceof BlockHitResult r)||r.getType()!=HitResult.Type.BLOCK||!r.getBlockPos().equals(b)){
      if(time%12==1)log("not in crosshair "+b+" hit="+c.hitResult);
      return false;
   }
   double reach=r.getLocation().distanceTo(p.getEyePosition(1f));
   if(reach>c.gameMode.getPickRange()-.01||air(X,Y,Z))return false;
   if(scene==0 && (!b.equals(preAim)||tick-preAimTick>1)){
     preAim=b;preAimTick=tick;
     return true;
   }
   preAimTick=tick;
   var targetBlock=block(X,Y,Z);
   Direction d=r.getDirection();
   digging=true;
   boolean first=!b.equals(lastDig)||!wasAttack;
   if(first)log("mine ray "+b+" "+d+" range="+String.format(Locale.ROOT,"%.2f",reach)+" "+targetBlock);
   lastDig=b;hitCount++;
   keys("left");
   return true;
 }
 public static Block block(int X,int Y,int Z){return w.getBlockState(new BlockPos(X,Y,Z)).getBlock();}
 public static boolean air(int X,int Y,int Z){return w.isEmptyBlock(new BlockPos(X,Y,Z));}
 public static int slot(Item i){for(int n=0;n<36;n++)if(p.inventory.getItem(n).getItem()==i)return n;return -1;}
 public static int count(Item i){int s=0;for(int n=0;n<36;n++)if(p.inventory.getItem(n).getItem()==i)s+=p.inventory.getItem(n).getCount();return s;}
 public static void click(int n,int b,ClickType t){c.gameMode.handleInventoryMouseClick(p.containerMenu.containerId,n,b,t,p);}
 public static void openInv(){if(c.screen==null)c.setScreen(new InventoryScreen(p));}
 public static void close(){if(c.screen!=null)p.closeContainer();}
 public static void select(Item i){
    if(p.getMainHandItem().getItem()==i)return;
    int n=slot(i);if(n<0)fail("need "+i);
    if(n>=9){
      if(p.containerMenu!=p.inventoryMenu)fail("swap while container open "+i);
      int h=8;for(int j=0;j<9;j++)if(p.inventory.getItem(j).isEmpty()){h=j;break;}
      click(n,h,ClickType.SWAP);n=h;
    }
    p.inventory.selected=n;c.gameMode.tick();
 }
 public static void drop(){p.drop(false);}
 static double finalRta;
 // Smooth only the rendered view. Picking and movement use the actual player rotation.
 static LocalPlayer cameraOwner;
 static ClientLevel cameraWorld;
 static int cameraTick, cameraMode;
 static float startYaw,startPitch;
 static boolean interpolate;
 static void sampleCamera(){
   interpolate=cameraOwner==p && cameraWorld==w && cameraMode==c.options.thirdPersonView && cameraTick+1==tick && c.screen==null;
   cameraOwner=p;cameraWorld=w;cameraMode=c.options.thirdPersonView;cameraTick=tick;
   startYaw=p.yRot;startPitch=p.xRot;
    if(interpolate && cameraMode==0 && scene<3 && c.gameRenderer!=null){
     var view=c.gameRenderer.getMainCamera();
     if(view.getEntity()==p){startYaw=view.getYRot();startPitch=view.getXRot();}
   }
 }
 static float blend(float a){
   if(!interpolate || digging || !active || credits || c.options.thirdPersonView!=cameraMode || c.screen!=null)return 1;
   if(scene==3 && End.step>=7 && End.step<=10)return 1;
   return Math.min(1f,Math.max(0f,a));
 }
 public static float getViewYRot(net.minecraft.world.entity.Entity e,float a){
   float target=e.getViewYRot(a);
   if(e!=cameraOwner)return target;
   float t=blend(a);
   float dy=(float)Math.IEEEremainder(target-startYaw,360);
    if(t<1 && scene<3 && cameraMode==0 && preAimTick!=tick && !c.options.keyUse.isDown() && !c.options.keyAttack.isDown())
      return startYaw+t*Math.max(-38f,Math.min(38f,dy));
   return target-(1-t)*dy;
 }
 public static float getViewXRot(net.minecraft.world.entity.Entity e,float a){
   float target=e.getViewXRot(a);
   if(e!=cameraOwner)return target;
   float t=blend(a);
   float dx=target-startPitch;
    if(t<1 && scene<3 && cameraMode==0 && preAimTick!=tick && !c.options.keyUse.isDown() && !c.options.keyAttack.isDown())
      return startPitch+t*Math.max(-30f,Math.min(30f,dx));
   return target-(1-t)*dx;
 }
 public static void timer(){var m=new com.mojang.blaze3d.vertex.PoseStack();
    if((Live.manual&&finalRta==0)||start==0||c==null||c.font==null)return;
    double clock=finalRta>0?finalRta:sec();
    String s=String.format(Locale.ROOT,"%02d:%06.3f",(int)(clock/60),clock%60);
     int right=c.getWindow().getGuiScaledWidth()-6-(c.player==null?0:25*c.player.getActiveEffects().size());
 
    c.font.drawShadow(m,s,right-c.font.width(s),6,finalRta>0?0xffca56:0x68ff9c);
 }

 public static void run(Minecraft mc){
   c=mc;
   try{
    if(!Live.tick(mc))return;
    if(!opened){
      if(c.screen instanceof TitleScreen&&c.getOverlay()==null){
       var pack=PclRun.prepareWorld();
       opened=true;
       log("CREATE "+world+" mode="+PclRun.mode+" seed="+-6405782700478242821L);
       c.createLevel(world,new LevelSettings(world,GameType.SURVIVAL,false,Difficulty.EASY,false,new GameRules(),pack),RegistryAccess.builtin(),WorldGenSettings.makeDefault().withSeed(false,OptionalLong.of(-6405782700478242821L)));
      }
      return;
    }
    if(++load%300==0&&tick==0)log("load "+c.screen+" / "+c.getOverlay());
    if(c.screen instanceof WinScreen){
      if(!credits){if(End.proof==0)fail("no rocket"); c.options.thirdPersonView=0;credits=true;finalRta=sec();log("FINISHED: WinScreen");clear();}
      if(++tail>=21){c.screen.onClose();tail=0;}return;
    }
    if(c.player==null||c.level==null||c.getOverlay()!=null||c.screen instanceof ReceivingLevelScreen)return;
    if(active && p==c.player && w==c.level && scene!=3 && p.isSprinting() && c.options.keyUp.isDown()){
       var bx=p.getBoundingBox();
       if(!w.noCollision(p,new AABB(bx.minX,p.getY()+1.84,bx.minZ,bx.maxX,p.getY()+2.07,bx.maxZ)))
         log(String.format(Locale.ROOT,"Low roof stride %.2f b/s, dy=%.3f jump=%s",20*dist(p.getX(),p.getZ()),p.getY()-y,c.options.keyJump.isDown()));
    }
    p=c.player;w=c.level;
    x=p.getX();y=p.getY();z=p.getZ();vx=p.getDeltaMovement().x;vy=p.getDeltaMovement().y;vz=p.getDeltaMovement().z;
    if(c.screen instanceof DeathScreen||p.isDeadOrDying())fail("dead: no respawn");
    if(!w.hasChunkAt(p.blockPosition()))return;
    if(credits){
     if(w.dimension()==Level.OVERWORLD&&++tail>=43){log("HOME alive");Live.finish("finished","home alive");}return;
    }
    if(tick==0){
     if(y<5||c.screen!=null)return;
     active=true;
     start=System.nanoTime();c.getEntityRenderDispatcher().setRenderHitBoxes(false);
     log("language "+net.minecraft.client.resources.language.I18n.get("entity.minecraft.ender_dragon")); log("start: survival, client automation, packs "+c.getSingleplayerServer().getWorldData().getDataPackConfig().getEnabled());
    }
    tick++;clear();sampleCamera();
    scene=w.dimension()==Level.END?3:w.dimension()==Level.NETHER?1:z>1000?2:0;
    if(prev!=scene){prev=scene;time=0;log("ENTER "+bag());}
    time++;
    if(tick%25==1)log("pos "+p.getMainHandItem()+" "+c.screen+" "+p.isSprinting()+" grab="+c.mouseHandler.isMouseGrabbed());
    if(tick>16700)fail("time");
    if(scene==3)End.run();else Driver.run();
   }catch(Exception e){
     e.printStackTrace(PclRun.journal);
     log("FAIL "+e);
     if(stop || tick==0 || Live.protectedRun() || !(e instanceof RouteFailure)){
        Live.finish("failed", e.toString());return;
     }
     stop=true;
     clear();
     Live.failed(e.toString());
   }
 }
}
