package tas;

import net.minecraft.world.item.BowItem;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static net.minecraft.world.item.Items.*;
import static tas.T.*;

/** React to the current body position, bow tension and riding state. */
final class RealtimeShot {
    private static volatile CountDownLatch contact;

    // The integrated server signals the observed collision. All input stays on the client.
    static void onContact() {
        var signal=contact;
        if(signal!=null && RealtimeFlight.nearImpact(Flight.plan))signal.countDown();
    }

    private static void listen(Flight.Target goal) {
        var signal=new CountDownLatch(1);
        contact=signal;
        try {
            // At point-blank range a queued client task can run after knockback
            // has moved the player several blocks. Only the observed pose can fire.
            if(!RealtimeFlight.nearImpact(goal))signal.await(60,TimeUnit.MILLISECONDS);
        } catch(InterruptedException e){
            Thread.currentThread().interrupt();
        } finally {contact=null;}
    }

    static void update(Flight.Target goal) {
        if(RealtimeFlight.eta(goal)<0)fail("missed live contact");
        select(BOW);
        look(goal.angle(),-4);
        boolean back=RealtimeFlight.returning(goal);
        double distance=RealtimeFlight.distance(goal);
        // The return pass is faster and needs more room.
        if(!p.isUsingItem()){
            if(p.isPassenger() && distance<=(back?14.5:7.14))keys("right");
            return;
        }
        if(p.getUseItem().getItem()!=BOW)fail("live bow unavailable");
        double tension=BowItem.getPowerForTime(p.getTicksUsingItem());
        if(p.isPassenger()){
            keys("right");
            if(tension>=.25 && distance<=(back?7.13:4.07))keys("shift");
            return;
        }
        if(p.isOnGround() && distance<=(back?5.30:3.12))keys("jump");
        if(distance<=(back?1.48:.92) && !RealtimeFlight.nearImpact(goal))listen(goal);
        if(!RealtimeFlight.nearImpact(goal)){keys("right");return;}
        if(!c.isWindowActive() || Live.stopped(c.getWindow().getWindow()) || Flight.won || !p.isAlive())return;
        log("REALTIME FIRE after boat hp="+Flight.hp+" pose="+p.position()+" arrows="+count(ARROW));
        c.options.keyUse.setDown(false);
        c.gameMode.releaseUsingItem(p);
        End.release=time;
        End.stage(9,"live body overlap");
    }
}
