package tas;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import static net.minecraft.world.item.Items.*;
import static tas.T.*;

/** Rescue a failed north-side barter on the existing west ledge and south passage. */
final class LowerTrade {
    private enum Step { LEDGE, WEST, RISE, CORNER, ACROSS, PASSAGE, RETURN }
    private Step step=Step.PASSAGE;
    private int age, idle, lastBusy, deadline, lastOffer, lastDrop, floorWait;
    private int tried=-1;
    private boolean baited;

    boolean offerAhead() {
        if(baited || count(GOLD_INGOT)<2 || z<11.5 || z>14.5 || y<70)return false;
        // Keep the approach clear by landing a single ingot on the far side.
        select(GOLD_INGOT);
        double d=dist(9.60,16.25);
        aim(9.60,70,16.25);
        look(p.yRot,clip(78-d*14,5,60));
        T.sync();drop();baited=true;
        log("Lower passage bait");
        return true;
    }

    static boolean leaveUpper(int age,int idle,int adults,int busy,boolean pearl,int gold) {
        if(gold<1) return false;
        if(pearl && age<440) return false;
        // Allow a just-thrown item to appear after a piglin clears its off hand.
        if(age>=440) return true;
        if(busy>0) return false;
        if(adults==0) return idle>=12;
        return idle>=45 || (idle>=10 && (gold<=Fort.RESERVE || age>=260));
    }

    private void next(Step to) {
        log("Lower "+step+" -> "+to+" age="+age+" gold="+count(GOLD_INGOT)+" pearls="+count(ENDER_PEARL));
        step=to;
        age=idle=lastBusy=deadline=lastOffer=lastDrop=floorWait=0;
        tried=-1;
    }

    private static boolean area(boolean west,double a,double h,double b) {
        return west ? h>=68.65 && h<70.4 && a>=4.65 && a<6.95 && b>=9 && b<13
                    : h>=68.7 && h<71.6 && a>=4 && a<12.6 && b>=14.5 && b<18.8;
    }

    // Below the first chest, fallen merchants often still have gold in hand.
    static LowerTrade fromWest() {
        LowerTrade route=new LowerTrade();
        route.next(Step.WEST);
        return route;
    }

    boolean west() {
        for(var e:w.entitiesForRendering()) {
            if(!e.isAlive() || !area(true,e.getX(),e.getY(),e.getZ()))continue;
            if(e instanceof Piglin pig && pig.isAdult() ||
               e instanceof ItemEntity item && item.getItem().getItem()==ENDER_PEARL) {
                next(Step.LEDGE);return true;
            }
        }
        return false;
    }

    private static double clip(double a,double lo,double hi){return Math.max(lo,Math.min(hi,a));}

    // Keep both the player and discarded gold on the dry side of the ledge.
    private void approach(boolean west,double a,double b) {
        if(west)center(5.56,clip(b,9.54,12.34),.24);
        else center(clip(a,4.55,11.43),clip(b,15.48,16.72),.25);
    }

    private void barter(boolean west) {
        int gold=count(GOLD_INGOT), pearls=count(ENDER_PEARL);
        if(pearls>=5) {
            if(p.isUsingItem() && Fort.eat())return;
            next(west?Step.RISE:Step.RETURN);return;
        }
        Piglin seller=null;
        ItemEntity drop=null;
        int adults=0,busy=0,ground=0;
        for(var e:w.entitiesForRendering()) {
            if(!e.isAlive() || !area(west,e.getX(),e.getY(),e.getZ()))continue;
            if(e instanceof Piglin pig && pig.isAdult()) {
                adults++;
                if(pig.getOffhandItem().getItem()==GOLD_INGOT) {
                    busy++;
                    if(tried==pig.getId() || lastBusy==0)log("Lower "+step+" accepted "+pig.position());
                    if(tried==pig.getId())tried=-1;
                } else if(p.canSee(pig) && (seller==null || p.distanceTo(pig)<p.distanceTo(seller)))seller=pig;
            } else if(e instanceof ItemEntity item) {
                if(item.getItem().getItem()==GOLD_INGOT)ground+=item.getItem().getCount();
                if(item.getItem().getItem()==ENDER_PEARL && (drop==null || p.distanceTo(item)<p.distanceTo(drop)))drop=item;
            }
        }
        if(age%30==1)log("Lower "+step+" busy="+busy+"/"+adults+" gold="+gold+" floor="+ground+" pearls="+pearls);
        if(busy>0)lastBusy=age;
        idle=(busy>0 || drop!=null)?0:idle+1;
        if(drop!=null) {
            if(lastDrop!=drop.getId())log("Lower "+step+" pearl "+drop.getItem()+" at "+drop.position());
            lastDrop=drop.getId();
            approach(west,drop.getX(),drop.getZ());
            return;
        }
        // Step away from loose gold instead of collecting our own offer.
        if(ground>0 && adults>0 && busy==0 && ++floorWait<=28){
            if(west)center(5.60,12.23,.19);
            else center(9.58,16.30,.22);
            Fort.eat();return;
        }
        if(ground==0 || busy>0)floorWait=0;
        boolean waiting=age<deadline || (lastBusy>0 && age-lastBusy<12);
        if(busy==0 && (idle>=146 || (!waiting && idle>44 && (adults==0 || gold+ground==0 || idle>94 && ground==0)))) {
            if(p.isUsingItem() && Fort.eat())return;
            if(west && gold>0){next(Step.RISE);return;}
            fail("Lower "+step+" no remaining trade");
        }
        if(p.isUsingItem()) {Fort.eat();return;}
        if(seller!=null && gold>0 && age-lastOffer>=5 && tick>=Fort.due &&
                (busy>0 || lastBusy==0 || age-lastBusy>=8)) {
            double d=p.distanceTo(seller);
            if(d<=2.95 && (tried!=seller.getId() || age-lastOffer>=24)) {
                select(GOLD_INGOT);
                aim(seller.getX(),seller.getY()+1.12,seller.getZ());
                if(T.entityUse(seller)) {
                    tried=seller.getId();
                    log("Lower "+step+" hand offer "+seller.position());
                    deadline=age+12;lastOffer=age;Fort.due=tick+3;return;
                }
            }
            if(d>2.45) {
                approach(west,seller.getX(),seller.getZ());return;
            }
            // A provoked piglin may only collect a dropped ingot.
            if(ground==0 && idle<96 && age-lastOffer>=12 && p.isOnGround()) {
                select(GOLD_INGOT);
                aim(seller.getX(),seller.getY(),seller.getZ());
                look(p.yRot,65);
                T.sync();drop();lastOffer=age;tried=-1;deadline=age+12;
                log("Lower "+step+" drop one near "+seller.position());
                return;
            }
        }
        if(west)center(5.57,11.54,.30);
        else center(adults==0?6.4:8.45,16.03,.28);
        Fort.eat();
    }

    private boolean walkTo(double a,double b) {
        if(center(a,b,.25) && p.isOnGround())return true;
        if(p.horizontalCollision && p.isOnGround())keys("jump");
        return false;
    }

    boolean tickTrade(){
        age++;
        if(age>(step==Step.PASSAGE||step==Step.WEST?760:120))fail("Lower timeout "+step);
        // All waypoints use existing floors. Never mine through the bastion.
        switch(step) {
            case LEDGE -> {
                if(y<70.4 || walkTo(7.30,11.65))next(Step.WEST);
            }
            case WEST -> {
                if(y>69.4 && x>6.20){walkTo(5.53,11.61);break;}
                barter(true);
            }
            case RISE -> {
                if(walkTo(5.43,13.54))next(Step.CORNER);
            }
            case CORNER -> {
                if(walkTo(4.49,13.61))next(Step.ACROSS);
            }
            case ACROSS -> {
                if(walkTo(4.55,15.91))next(count(ENDER_PEARL)>=5?Step.RETURN:Step.PASSAGE);
            }
            case PASSAGE -> barter(false);
            case RETURN -> {
                if(walkTo(9.45,16.18) && y>69.9) {
                    log("Lower rejoin pearls="+count(ENDER_PEARL)+" gold="+count(GOLD_INGOT));
                    return true;
                }
            }
        }
        return false;
    }
}
