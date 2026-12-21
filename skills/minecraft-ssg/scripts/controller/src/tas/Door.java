package tas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import static net.minecraft.world.item.Items.*;
import static tas.T.*;

/** Survival return gate for seed -6405782700478242821. Start at (-98.5,90,182.43). */
public final class Door {
    static Object owner;
    static int phase,age,lastUse;
    public static void reset(){owner=null;phase=age=0;lastUse=-10;}
    static void stage(int next){
        log("Door "+phase+" -> "+next+" age="+age+" obsidian="+count(OBSIDIAN));
        phase=next;age=0;lastUse=-10;
    }
    static void filler(){
        for(var a:new net.minecraft.world.item.Item[]{GILDED_BLACKSTONE,BLACKSTONE,NETHERRACK,COBBLESTONE,DIRT,SOUL_SOIL,OAK_PLANKS,CRYING_OBSIDIAN,BONE_BLOCK})if(count(a)>0){select(a);return;}
        fail("no corner or pillar material");
    }
    static boolean up(int i,int h,boolean obsidian){
        if(!air(i,h,183)){
            if(obsidian&&block(i,h,183)!=Blocks.OBSIDIAN){
                if(canDig(i,h,183))dig(i,h,183);
                return false;
            }
            return true;
        }
        if(p.getEyeY()<=h+.006){if(p.isOnGround())keys("jump");return false;}
        if(obsidian&&count(OBSIDIAN)<1)return false; if(obsidian)select(OBSIDIAN);else filler();
        if(!visibleUse(i,h-1,183,Direction.UP)&&age%6==1)log("Door up blocked "+i+" "+h+" "+p.position());
        return false;
    }
    static boolean pillar(int h){
        if(!air(-99,h,182))return true;
        if(y>=h+1.002){filler();visibleUse(-99,h-1,182,Direction.UP);}
        else if(p.isOnGround())keys("jump");
        return false;
    }
    static void gate(){
        if(age>(phase==4?225:180))fail("surface gate stalled "+phase);
        if(age%22==1)log("surface gate "+phase+" age="+age+" obs="+count(OBSIDIAN));
        if(phase==0){
            if(!p.isOnGround()||Math.abs(y-90)>.10){go(-98.5,182.42,.07,false,p.horizontalCollision);return;}
            if(!center(-98.50,182.43,.16))return;
            if(age<5)return; if(age-lastUse<4)return; if(slot(OBSIDIAN)<0||count(OBSIDIAN)<10)return; if(slot(OBSIDIAN)>=9){click(slot(OBSIDIAN),6,net.minecraft.world.inventory.ClickType.SWAP);lastUse=age;return;} if(slot(GILDED_BLACKSTONE)>=9){click(slot(GILDED_BLACKSTONE),7,net.minecraft.world.inventory.ClickType.SWAP);lastUse=age;return;} log("Door supplied "+bag());stage(1);
        }
        if(phase==1){
            // Clear the three plants with a ray-picked attack.
            for(int[] q:new int[][]{{-100,90,182},{-100,90,183},{-101,91,183}}){
                var b=block(q[0],q[1],q[2]);
                if(b==Blocks.WARPED_ROOTS||b==Blocks.WARPED_FUNGUS){
                    if(canDig(q[0],q[1],q[2])){dig(q[0],q[1],q[2]);return;}
                }
            }
            if(!up(-100,90,true)||!up(-99,90,true)||!up(-98,90,false))return;
            if(!up(-101,91,true)||!up(-98,91,true))return;
            for(int h=92;h<=93;h++){
                if(!up(-101,h,true)||!up(-98,h,true)||!pillar(h-2))return;
            }
            if(!up(-101,94,false))return;
            for(int i=-100;i<=-99;i++)if(block(i,94,183)!=Blocks.OBSIDIAN){
                if(count(OBSIDIAN)==0)return;select(OBSIDIAN);
                if(!visibleUse(i-1,94,183,Direction.EAST)&&age%5==1)log("cap blocked "+i);
                return;
            }
            stage(3);
        }
        if(phase==3){
            if(block(-100,91,183)==Blocks.NETHER_PORTAL){stage(4);}
            else {
                if(age-lastUse<4)return;
                if(count(FLINT_AND_STEEL)>0)select(FLINT_AND_STEEL);
                else if(count(FIRE_CHARGE)>0)select(FIRE_CHARGE);
                else fail("nothing to light gate");
                if(visibleUse(-99,90,183,Direction.UP)||visibleUse(-100,90,183,Direction.UP))lastUse=age;
                return;
            }
        }
        if(phase==4){
            if(center(-99.00,183.50,.10))look(-90,65);else if(!p.isUsingItem())look(p.yRot,65);
            if(age>12 && age<72){
                if(p.isUsingItem()) keys("right");
                else if(age<38 && p.getFoodData().needsFood() && count(COOKED_PORKCHOP)>0 && (p.getHealth()<14.5 || count(COOKED_PORKCHOP)>1)){
                    log("Gate meal food="+p.getFoodData().getFoodLevel()+" pork="+count(COOKED_PORKCHOP));select(COOKED_PORKCHOP);look(-90,-50);use();keys("right");
                }
            }
            if(age==32||age==70)log("Door transit "+p.position());
        }
    }
    static void room(){
        if(z<1400||x>-750||x< -815||y<15)return;
        if(age>200)fail("return room stalled "+phase);
        if(phase==0){
            log("Door exit "+p.position());
            stage(x>-779?10:20);
        }
        // Alternate entry if the gate instead linked to the eastern gallery.
        if(phase==10){
            if(!center(-773.48,1461.52,.16))return;
            stage(11);
        }
        if(phase==11){
            if(!center(-773.48,1459.50,.16))return;
            stage(12);
        }
        if(phase==12){
            BlockPos door=new BlockPos(-782,24,1459);
            var state=w.getBlockState(door);
            if(x< -778&&state.getBlock()==Blocks.OAK_DOOR&&!state.getValue(DoorBlock.OPEN)){
                if(age-lastUse>=4&&visibleUse(-782,25,1459,null))lastUse=age;
                return;
            }
            if(!center(-784.50,1459.50,.13))return;
            stage(13);
        }
        if(phase==13){
            if(!center(-784.50,1465.32,.13))return;
            stage(20);
        }
        if(phase==20){
            if(!center(-783.50,1465.52,.14)||!p.isOnGround())return;
            log("Door end strip "+block(-784,26,1472));
            stage(21);
        }
        if(phase==21){
            // Only the eastern column of the 3x3 is active. Keep east of the spawner.
            if(z<1472.40)go(-783.50,1473.52,.12,true,p.horizontalCollision&&y<26.9);
            else look(90,5);
        }
    }
    public static void run(){
        if(w!=owner){reset();owner=w;}
        age++;
        if(w.dimension()==Level.NETHER)gate();
        else if(w.dimension()==Level.OVERWORLD)room();
    }
}
