package tas;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import static java.lang.Math.*;
public final class Flight {
    // Use the known opening course when active, otherwise estimate from client samples.
    public record Target(int hit,int deck,double x,double z,double angle,double dragonY,double bx,double bz){}
    static volatile Target plan;
    static volatile int clock, budget, last;
    static volatile double hp;
    static volatile EnderDragon observed;
    static int death(){return observed==null?0:observed.dragonDeathTime;}
    static volatile boolean won;
    static volatile Vec3 body;
    static int wait,stamp;
    static Orbit orbit;
    static void choose(int now){
        if(Course.active()){
            int hit=now<=269?402:565;
            if(hit-now<109 || budget<(hit==402?20:16))return;
            var guided=new Forecast(T.w,Course.HEADING,Course.DESTINATION);
            while(guided.t<hit){
                if(guided.t==504)guided.target=Course.RETURN;
                if(!guided.advance())return;
            }
            double dir=atan2(guided.neckZ-guided.bz,guided.neckX-guided.bx);
            int deck=(int)round(guided.p.y-1.67);
            if(floor(guided.bx)!=-15 || floor(guided.bz)!=29 || deck<96 || deck>102)return;
            plan=new Target(hit,deck,guided.bx+.0087*cos(dir),guided.bz+.0087*sin(dir),guided.yaw,guided.p.y,guided.bx,guided.bz);
            T.log("COURSE plan at "+now+" "+plan);
            return;
        }
        Forecast f=orbit.forecast(T.w);
        if(f==null)return;
        while(f.t<now)if(!f.advance())return;
        double cost=1e6;
        Target best=null;
        while(f.t<now+360 && f.advance()){
            if(f.t-now<80)continue;
            int sx=(int)floor(f.bx),sz=(int)floor(f.bz),deck=(int)round(f.p.y-1.67);
            int dx=abs(-15-sx),dz=abs(37-sz),len=dx+dz;
            if(deck<96||deck>110||len<3||len+deck-88>budget||len>23)continue;
            int turn=(dx>0&&dz>0)?13:0;
            int demand=(deck-88)*10+len*5+turn+49;
            if(f.t-now<demand)continue;
            double offset=min(min(f.bx-sx,1+sx-f.bx),min(f.bz-sz,1+sz-f.bz));
            if(offset<.035)continue;
            double score=f.t+.8*len+turn*.45+max(0,.17-offset)*42;
            if(score>=cost)continue;
            double a=atan2(f.neckZ-f.bz,f.neckX-f.bx);
            cost=score;
            best=new Target(f.t,deck,f.bx+.0087*cos(a),f.bz+.0087*sin(a),f.yaw,f.p.y,f.bx,f.bz);
        }
        if(best!=null){plan=best;T.log("plan t="+now+" "+best);}
    }
    static Target refine(Target saved){
        if(Course.active())return saved;
        if(orbit==null || orbit.frames<20)return saved;
        var f=orbit.forecast(T.w);
        while(f.t<saved.hit())if(!f.advance())return saved;
        if(floor(f.bx)!=floor(saved.bx())||floor(f.bz)!=floor(saved.bz())||
                abs(f.p.y-1.67-saved.deck())>.52)return saved;
        double a=atan2(f.neckZ-f.bz,f.neckX-f.bx);
        double correction=hypot(f.bx-saved.bx(),f.bz-saved.bz());
        T.log("Final visual refinement dxz="+correction+" fit="+orbit.error()+" last="+orbit.t);
        return new Target(f.t,saved.deck(),f.bx+.0087*cos(a),f.bz+.0087*sin(a),f.yaw,f.p.y,f.bx,f.bz);
    }
    public static void done(){
        if(T.w==null||T.w.dimension()!=Level.END)return;
        for(var e:T.w.entitiesForRendering()){
            if(!(e instanceof EnderDragon d))continue;
            if(d!=observed){
                observed=d; orbit=new Orbit();stamp=T.time;
                T.log("Client dragon first position "+d.position());
            }
            hp=d.getHealth();
            if(d.dragonDeathTime>0||hp<=1.0f||d.getPhaseManager().getCurrentPhase() instanceof net.minecraft.world.entity.boss.enderdragon.phases.DragonDeathPhase)won=true;
            if(PclRun.realtime) {
                if(!won && plan==null && budget>0) {
                    plan=RealtimeFlight.choose(budget,T.p.getHealth());
                    if(plan!=null)T.log("LIVE geometry "+plan);
                }
                break;
            }
            if(Course.active()){
                clock=Course.completed;
                if(!won && plan==null && budget>0 && clock>=wait){choose(clock);wait=clock+8;}
                break;
            }
            if(!won&&orbit.sample(d.xp,d.yp,d.zp)){
               stamp=T.time;
               if(orbit.frames%20==1){
                   var a=orbit.forecast(null);
                   T.log("Visual flight tick="+orbit.t+" error="+orbit.error()+" aim="+a.target);
               }
            }
            clock=orbit.t+1+Math.max(0,T.time-stamp);
            if(plan==null && budget>0 && clock>=wait && orbit.frames>=15){
                choose(clock);wait=clock+8;
            }
            if(plan!=null && Math.abs(plan.hit()-clock)<=6)
                T.log("Client aim remaining="+(plan.hit()-clock)+" v="+T.p.getDeltaMovement()+" hp="+hp);
            break;
        }
    }
}
