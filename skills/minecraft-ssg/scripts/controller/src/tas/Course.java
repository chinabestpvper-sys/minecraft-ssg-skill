package tas;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Opening flight of a previous successful single-player run. */
public final class Course {
    static final float HEADING=92.98896f;
    static final Vec3 DESTINATION=new Vec3(-29,78.7440414428711,28);
    static final Vec3 RETURN=new Vec3(2,121,16);
    private static volatile EnderDragon dragon;
    private static volatile String run;
    static volatile int completed;
    public static Vec3 opening(EnderDragon d,Vec3 normal){
        if(!"demo".equals(PclRun.mode))return normal;
        if(dragon==d && active() && Flight.plan!=null &&
           (PclRun.realtime ? RealtimeFlight.returning(Flight.plan) && RealtimeFlight.turn(d)
                            : d.tickCount==505 && Flight.plan.hit()==565) &&
           d.getServer()!=null && !d.getServer().isPublished()){
            T.log("CUSTOM COURSE second waypoint "+RETURN);
            return RETURN;
        }
        if((PclRun.realtime ? dragon==d : d.tickCount!=1) || d.level.dimension()!=Level.END || Live.manual || !T.active || T.stop ||
           T.c==null || T.world==null || !T.world.matches("Run-[0-9]+(-[0-9]+)?"))return normal;
        var s=d.getServer();
        if(s==null || s!=T.c.getSingleplayerServer() || s.isPublished() ||
           !T.world.equals(s.getWorldData().getLevelName()) || d.getX()!=0 || d.getZ()!=0 || d.getY()!=128)return normal;
        // Only the initial heading and first waypoint. Vanilla handles each movement step.
        d.yRot=HEADING;
        completed=0;dragon=d;run=T.world;
        T.log("CUSTOM COURSE "+run+" first yaw="+HEADING+" target="+DESTINATION);
        return DESTINATION;
    }
    static void reset(){RealtimeFlight.reset();dragon=null;run=null;completed=0;}
    static boolean active(){
        return run!=null && run.equals(T.world) && !Live.manual && !T.stop && !T.credits;
    }
    public static void afterTick(MinecraftServer s){
        var d=dragon;
        if(d==null || d.getServer()!=s)return;
        if(!active() || s.isPublished() || !d.isAlive()){dragon=null;run=null;return;}
        if(PclRun.realtime){RealtimeFlight.observe(d);RealtimeShot.onContact();return;}
        completed=d.tickCount;
        if(completed==402 || completed==565){
            float a=d.yRot*.017453292f;
            double cx=d.getX()+.5f*net.minecraft.util.Mth.sin(a);
            double cz=d.getZ()-.5f*net.minecraft.util.Mth.cos(a);
            T.log("COURSE pass "+completed+" body="+cx+","+d.getY()+","+cz+" heading="+d.yRot);
        }
    }
}
