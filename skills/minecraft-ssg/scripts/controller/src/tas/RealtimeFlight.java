package tas;

import java.util.ArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Read-only sensor for the demo flight. The sampled curve contains no player inputs. */
final class RealtimeFlight {
    private record Pose(Vec3 pos, float yaw) {}
    private record Crossing(int index, Flight.Target goal, double error) {
        int blocks(){return goal.deck()-88+8;}
        int lead(){return (goal.deck()-88)*10+8*5+31;}
    }
    private record Reading(int nearest, double x, double y, double z, float yaw) {}
    private static volatile Reading live;

    // The south turn is a spatial gate on the optional demo route.
    private static boolean gate(Vec3 p) {
        return p.distanceToSqr(new Vec3(-21,95,40)) < .45*.45;
    }
    static boolean turn(EnderDragon d){return gate(d.position());}

    // Match the continuous flight geometry to the bridge tip. Reject body passes
    // too close to a block edge to leave room for dismounting.
    private static final class Curve {
        static final ArrayList<Pose> sample = new ArrayList<>();
        static Crossing outward, back;
        static {
            var f = new Forecast(null,Course.HEADING,Course.DESTINATION);
            boolean returning = false;
            while(sample.size()<900) {
                sample.add(new Pose(f.p,f.yaw));
                if(!returning && gate(f.p)) {
                    f.target=Course.RETURN;
                    returning=true;
                }
                if(!f.advance())break;
                if(floor(f.bx)!=-15 || floor(f.bz)!=29)continue;
                int deck=(int)round(f.p.y-1.67);
                if(deck<96 || deck>102 || abs(f.bx+14.5)>.45 || abs(f.bz-29.5)>.45)continue;
                double dir=atan2(f.neckZ-f.bz,f.neckX-f.bx);
                var goal=new Flight.Target(0,deck,f.bx+.0087*cos(dir),f.bz+.0087*sin(dir),
                    f.yaw,f.p.y,f.bx,f.bz);
                var pass=new Crossing(sample.size(),goal,hypot(f.bx+14.5,f.bz-29.5));
                if(returning) {
                    if(back==null || pass.error<back.error)back=pass;
                } else if(outward==null || pass.error<outward.error)outward=pass;
            }
        }
    }

    // Read each pose as it arrives, including after pauses or skipped observations.
    // A desynchronised flight must not drive the player from stale predictions.
    static void observe(EnderDragon d){observe(d.position(),d.yRot);}
    private static void observe(Vec3 p,float yaw) {
        int nearest=-1;
        double best=.25*.25;
        for(int i=0;i<Curve.sample.size();i++) {
            Pose pose=Curve.sample.get(i);
            double score=pose.pos.distanceToSqr(p);
            if(score>=best)continue;
            double angle=Mth.wrapDegrees(pose.yaw-yaw);
            score+=.0025*angle*angle;
            if(score<best){best=score;nearest=i;}
        }
        float a=yaw*.017453292f;
        live=nearest<0?null:new Reading(nearest,p.x+.5f*Mth.sin(a),p.y,p.z-.5f*Mth.cos(a),yaw);
    }
    static void reset(){live=null;}

    private static boolean feasible(Crossing pass,Reading r,int budget) {
        return pass!=null && r!=null && budget>=pass.blocks() && pass.index-r.nearest>=pass.lead();
    }
    static Flight.Target choose(int budget,double hp) {
        Reading r=live;
        if(hp>=10 && feasible(Curve.outward,r,budget))return Curve.outward.goal;
        if(feasible(Curve.back,r,budget))return Curve.back.goal;
        return null;
    }
    static boolean waitForReturn(int budget,double hp) {
        Reading r=live;
        if(r==null || r.y<=106)return false;
        return !(hp>=10 && feasible(Curve.outward,r,budget)) && feasible(Curve.back,r,budget);
    }
    static boolean returning(Flight.Target goal) {
        return goal!=null && Curve.back!=null && goal.equals(Curve.back.goal);
    }
    static int eta(Flight.Target goal) {
        Reading r=live;
        Crossing pass=returning(goal)?Curve.back:Curve.outward;
        if(r==null || pass==null || !pass.goal.equals(goal))return -1000;
        return pass.index-r.nearest;
    }
    // Release only on a measured body overlap, never on the estimate alone.
    static boolean nearImpact(Flight.Target goal) {
        Reading r=live;
        return r!=null && goal!=null && abs(r.y-goal.dragonY())<.045 &&
            hypot(r.x-goal.bx(),r.z-goal.bz())<.002 &&
            abs(Mth.wrapDegrees(r.yaw-goal.angle()))<1;
    }
    static double distance(Flight.Target goal) {
        Reading r=live;
        return r==null?Double.POSITIVE_INFINITY:
            hypot(hypot(r.x-goal.bx(),r.z-goal.bz()),r.y-goal.dragonY());
    }
}
