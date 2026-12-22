package tas;
import static tas.T.*;
import static net.minecraft.world.item.Items.*;

/** Catwalk to gate. Normal sprint jumps and right clicks only. */
public class Road {
    static int phase,age,start,steps,first,since;
    static boolean triple,launched;
    static double fromX,fromZ;
    static final double GX=-98.50,GZ=182.43;
    static void reset() {
        phase=age=start=steps=first=since=0;
        triple=launched=false;
        fromX=fromZ=0;
    }
    static void st(int n) {
        log("Road "+phase+" -> "+n+" dt="+age+" total="+(tick-start)+" pearls="+count(ENDER_PEARL)+" pork="+count(COOKED_PORKCHOP)+" food="+p.getFoodData().getFoodLevel());
        phase=n;age=steps=0;launched=false;
    }
    static boolean eat(boolean allow) {
        if(p.isUsingItem()){keys("right");return true;}
        if(!allow || !p.getFoodData().needsFood() || count(COOKED_PORKCHOP)+count(PORKCHOP)==0)return false;
        select(count(COOKED_PORKCHOP)>0?COOKED_PORKCHOP:PORKCHOP);use();keys("right");return true;
    }
    static boolean waiting(){
        if(p.isUsingItem()){keys("right");return true;}
        if(p.getHealth()<=6){
            if(!eat(true) && (age>170 || p.getFoodData().getFoodLevel()<18))fail("Road insufficient health");
            return true;
        }
        return p.getCooldowns().isOnCooldown(ENDER_PEARL);
    }
    static double to(double tx,double tz){return Math.toDegrees(Math.atan2(x-tx,tz-z));}
    static void throwAt(double yaw,double pitch,int next) {
        if(waiting())return;
        if(count(ENDER_PEARL)<4)fail("Road reserve three for end");
        select(ENDER_PEARL);look(yaw,pitch);
        if(launched && vy>.315){
            fromX=x;fromZ=z;since=tick;
            log("Road throw "+yaw+" "+pitch+" sprint="+p.isSprinting()+" vel="+p.getDeltaMovement());
            use();st(next);return;
        }
        if(!p.isOnGround())return;
        // A wall can cancel sprint forever. Allow a jump from rest at the third throw.
        boolean blocked = phase==5 && p.horizontalCollision && Math.hypot(vx,vz)<.06;
        if(PclRun.realtime ? (p.isSprinting() && Math.hypot(vx,vz)>.11) || blocked :
                ++steps>=3 && (p.isSprinting() || steps>5)){
            keys("w sprint jump");launched=true;
        }else keys("w sprint");
    }
    static boolean flight(int n) {
        int dt=tick-since;
        if(dist(fromX,fromZ)>10 && dt>=12){
            if(p.isUsingItem()){keys("right");return true;}
            return !p.isOnGround();
        }
        if(dt>96)fail("Road short throw "+n+" "+bag());
        // Eat during the flight. Leave one cooked porkchop for the End.
        if(dt>=3)eat(dt<=(triple&&n==1?9:19) && (count(COOKED_PORKCHOP)+count(PORKCHOP)>1 || p.getHealth()<11.5));
        return true;
    }
    static boolean west(double limit) {
        if(x<=limit)return true;
        if(z<17.6 || z>20.75 || age>74)RPath.go(limit-.35,19.38,.32);
        else go(-8.63,19.38,.14,true,p.horizontalCollision || (!triple && x<-.38 && x>-5.60));
        return false;
    }
    public static boolean run(){
        if(start==0){
            start=tick;first=count(ENDER_PEARL);
            triple=first>=6 && (count(COOKED_PORKCHOP)>=2 || (count(COOKED_PORKCHOP)==1 && (count(PORKCHOP)>=2 || p.getHealth()>=18 && p.getFoodData().getSaturationLevel()>6)));
            log("Road begin triple="+triple+" "+bag());
        }
        if(++age>340)fail("Road stalled "+phase);
        if(age%32==1)log("Road phase="+phase+" t="+age+" food="+p.getFoodData().getFoodLevel());
        switch(phase){
            case 0 -> {
                if(!west(triple?-1.17:.85))return false;
                if(triple){st(1);throwAt(28.5,-9.35,2);}
                else {st(9);go(-8.1,27.0,.15,true,false);}
            }
            case 1 -> throwAt(28.5,-9.35,2);
            case 2 -> {
                if(flight(1))return false;
                if(z<48){triple=false;st(10);return false;}
                st(3);
            }
            case 3 -> {
                // Clear the ridge at Z=90 and land east of the lip at X=-65.
                if(!launched && z>75.35 && y<69.1){
                    RPath.go(-30.50,73.20,.65);return false;
                }
                throwAt(to(-59.8,135.0),-37.75,4);
            }
            case 4 -> {
                if(flight(2))return false;
                if(z<109){st(13);return false;}
                st(5);
            }
            case 5 -> {
                // Back away from the adjacent wall before the third jump.
                if(!launched && (x<-62.25 || z>137.45 || (PclRun.realtime && z<131 && y<75 && p.horizontalCollision))){
                    RPath.go(-60.45,135.35,.72);return false;
                }
                double pitch=Math.max(-36.0,Math.min(-26.5,-35.5+Math.max(0,y-75.42)*1.2));
                throwAt(to(GX,GZ),pitch,6);
            }
            case 6 -> {
                if(flight(3))return false;
                st(20);
            }
            case 9 -> {
                // Turn diagonally after the last blackstone pillar.
                if(x>-7.16 && z<27.8) {
                    if(age>50 || p.horizontalCollision)RPath.go(-8.35,27.25,.52);
                    else go(-8.10,27.0,.12,true,true);
                }else {st(10);go(-9.45,31.55,.12,true,p.horizontalCollision);}
            }
            case 10 -> {
                // Two-pearl route. Keep west of the lava at X=-7 Z=31.
                if(z<41.55 || !p.isOnGround()){
                    if(z<29.4)go(-9.45,31.55,.12,true,true);
                    else if(age>100 || x<-12.14 || x>-7.48)RPath.go(-9.5,Math.min(z+8,45.5),.44);
                    else go(-9.5,46.5,.12,true,z<37.4 || p.horizontalCollision);
                    return false;
                }
                st(11);throwAt(28.75,-36.8,12);
            }
            case 11 -> throwAt(28.75,-36.8,12);
            case 12 -> {
                if(flight(1))return false;
                st(13);
            }
            case 13 -> {
                if(!launched && (z<96.25 || y<80.9 || x>-39.1 && z>100.3)){
                    RPath.go(-42.50,99.50,.75);return false;
                }
                throwAt(to(-83.75,151.5),-26.75,14);
            }
            case 14 -> {
                if(flight(2))return false;
                st(20);
            }
            case 20 -> {
                if(dist(GX,GZ)<.52 && p.isOnGround() && !p.isUsingItem()){st(21);return true;}
                if(z<177.3 && x<-72 && age<124){
                    if(z<156 && x>-85.15)go(-87.15,157.2,.25,true,true);
                    else go(GX,GZ,.25,true,z<176.2 || p.horizontalCollision);
                }else RPath.go(GX,GZ,.52);
                look(p.yRot,53);
                if(p.isUsingItem())keys("right");
            }
            case 21 -> {return true;}
        }
        return false;
    }
}
