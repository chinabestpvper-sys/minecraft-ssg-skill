package tas;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;

// Read only. No world ticks, entity construction, AI calls or random number consumption.
public final class Forecast {
    public int t;
    public Vec3 p,v,target;
    public float yaw,turn,speed;
    public boolean wall;
    public double bx,bz,sx,sz,neckX,neckY,neckZ,headX,headY,headZ;
    private final double[] ys=new double[64];
    private final Level world;
    private AABB box;
    private static final float RAD=.017453292f;
    private final BlockPos.MutableBlockPos block=new BlockPos.MutableBlockPos();
    // Local replay of a hypothesized launch. Only the player's rendered world
    // can be supplied for checking visible obstacles. No game entity or RNG is touched.
    public Forecast(Level world,float heading,Vec3 aim){
        this.world=world;speed=.6f;
        target=aim;
        p=new Vec3(0,128,0);box=new AABB(-8,128,-8,8,136,8);v=Vec3.ZERO;yaw=heading;
        java.util.Arrays.fill(ys,128);
        parts();
    }
    private void parts(){
        float a=yaw*RAD;
        bx=p.x+.5f*Mth.sin(a);bz=p.z-.5f*Mth.cos(a);
        double old=ys[(t-5)&63];
        float pitch=(float)(old-ys[(t-10)&63])*10f*RAD;
        float dy=(float)(old-ys[t&63]);
        float cp=Mth.cos(pitch),sp=Mth.sin(pitch);
        float nx=Mth.sin(a-turn*.01f),nz=-Mth.cos(a-turn*.01f);
        neckX=p.x+nx*5.5f*cp;neckZ=p.z+nz*5.5f*cp;neckY=p.y+(dy+5.5f*sp);
        headX=p.x+nx*6.5f*cp;headZ=p.z+nz*6.5f*cp;headY=p.y+(dy+6.5f*sp);
        double k=.012/Math.max(.01,Math.hypot(neckX-bx,neckZ-bz));
        sx=bx+k*(neckX-bx);sz=bz+k*(neckZ-bz);
    }
    private boolean solid(double x,double y,double z,double half,int h){
        int xl=Mth.floor(x-half),xr=Mth.floor(x+half),zl=Mth.floor(z-half),zr=Mth.floor(z+half),yl=Mth.floor(y),yr=yl+h;
        for(int i=xl;i<=xr;i++)for(int k=zl;k<=zr;k++){
            if(!world.hasChunk(i>>4,k>>4))continue;
            for(int j=yl;j<=yr;j++){
                var b=world.getBlockState(block.set(i,j,k));
                if(!b.isAir()&&b.getMaterial()!=Material.FIRE&&BlockTags.DRAGON_IMMUNE.contains(b.getBlock()))return true;
            }
        }
        return false;
    }
    public boolean advance(){
        if(target==null)return false;
        var off=target.subtract(p);double d2=off.lengthSqr();
        if(d2<100||d2>22500)return false;
        step(off,d2);
        return true;
    }
    public void step(Vec3 off,double d2){
        double h=Mth.sqrt(off.x*off.x+off.z*off.z);
        double slope=h>0?Mth.clamp(off.y/h,-(double)speed,(double)speed):off.y;
        v=v.add(0,slope*.01,0);
        yaw=Mth.wrapDegrees(yaw);
        double diff=Mth.clamp(Mth.wrapDegrees(180.-Mth.atan2(off.x,off.z)*57.2957763671875-yaw),-50.,50.);
        Vec3 look=new Vec3(Mth.sin(yaw*RAD),v.y,-Mth.cos(yaw*RAD)).normalize();
        float dot=Math.max(((float)look.dot(off.normalize())+.5f)/1.5f,0f);
        float q=Mth.sqrt(v.x*v.x+v.z*v.z)+1f;
        turn=(float)(turn*.8f+diff*(.7f/Math.min(q,40f)/q));
        yaw+=turn*.1f;
        float k=(float)(2./(d2+1.)),a=.06f*(dot*k+(1f-k));
        v=v.add((double)a*Mth.sin(yaw*RAD),0,-(double)a*Mth.cos(yaw*RAD));
        ys[(++t)&63]=p.y;
        box=box.move(wall?v.scale((double).8f):v);
        p=new Vec3((box.minX+box.maxX)*.5,box.minY,(box.minZ+box.maxZ)*.5);
        double drag=.8+.15*(v.normalize().dot(look)+1.)*.5;
        v=v.multiply(drag,(double).91f,drag);
        parts();
        wall=world!=null && (solid(bx,p.y,bz,2.5,3)||solid(neckX,neckY,neckZ,1.5,3)||solid(headX,headY,headZ,.5,1));
    }
}

// Fit the first natural orbit to dragon positions already delivered to the
// renderer. The search varies the initial heading and a waypoint on the three
// standard orbit rings. It does not inspect the dragon's private navigation.
final class Orbit {
    static final int LIMIT=900;
    final Vec3[] view=new Vec3[LIMIT];
    int t, frames;
    private static final double STEP=1./4096;
    private static final double EPS=STEP/2;
    private static final class Trial {
        double angle, height=83, cost=1e30;
        int X,Z;
        Trial(int x,int z,double a){X=x;Z=z;angle=a;}
        Forecast newFlight(Level world){
            return new Forecast(world,(float)angle,new Vec3(X,height,Z));
        }
    }
    private final java.util.ArrayList<Trial> trials=new java.util.ArrayList<>();
    private static double wrap(double a){return a<0?a+360:a>=360?a-360:a;}
    private double dyAt(Trial c,double height){
        Forecast f=new Forecast(null,(float)c.angle,new Vec3(c.X,height,c.Z));
        while(f.t<t)if(!f.advance())return 1000;
        return f.p.y-view[t].y;
    }
    private void fitHeight(Trial c){
        if(Math.abs(dyAt(c,c.height))<=EPS*1.01)return;
        double lo=73,hi=110;
        double lowError=dyAt(c,lo);
        if(lowError>=-EPS){c.height=lo;return;}
        for(int i=0;i<21;i++){
            double mid=(lo+hi)*.5;
            if(dyAt(c,mid)>0)hi=mid;else lo=mid;
        }
        c.height=(float)((lo+hi)*.5);
    }
    private double evaluate(Trial c,double a){
        Forecast f=new Forecast(null,(float)a,new Vec3(c.X,c.height,c.Z));
        double cost=0;
        while(f.t<t){
            if(!f.advance())return 1e20;
            var q=view[f.t];
            if(q==null)continue;
            double dx=Math.abs(f.p.x-q.x),dz=Math.abs(f.p.z-q.z);
            double dy=Math.abs(f.p.y-q.y);
            // Every packet's true location is inside a 1/4096-block bin.
            cost+=sq(dx)+sq(dz)+sq(dy);
        }
        return cost;
    }
    private static double sq(double e){
        double d=Math.max(0,e-EPS);
        return d*d+e*e*.005;
    }
    private void fit(Trial c,double span,int passes){
        c.cost=evaluate(c,c.angle);
        for(int j=0;j<passes;j++){
            double a=c.angle;
            int n=(frames==1 && j==0)?20:4;
            double step=span/n;
            for(int k=-n;k<=n;k++)if(k!=0){
                double theta=(float)wrap(a+k*step); double value=evaluate(c,theta);
                if(value<c.cost){c.cost=value;c.angle=theta;}
            }
            span=step*1.4;
        }
    }
    private void refineY(Trial c){
        // When descent is rate-limited, the height still affects the horizontal arc.
        double bestY=c.height,bestA=c.angle,best=c.cost;
        for(int i=0;i<=16;i++){
            double trialY=73+i*2.0;
            c.height=trialY;
            c.angle=bestA;
            fit(c,.09,3);
            if(c.cost<best){best=c.cost;bestY=c.height;bestA=c.angle;}
        }
        for(double scale:new double[]{1,.25,.0625,.015625,.00390625}){
            double y0=bestY;
            for(int i=-4;i<=4;i++){
                c.height=(float)(y0+scale*i);
                c.angle=bestA;
                fit(c,.012*scale,2);
                if(c.cost<best){best=c.cost;bestY=c.height;bestA=c.angle;}
            }
        }
        c.height=bestY;c.angle=bestA;c.cost=best;
    }
    private void polish(Trial c){
        // Spread a fine joint search over several drops of visual samples.
        double cost=c.cost,y=c.height,a=c.angle;
        int phase=(frames>>1)%9;
        double scale=new double[]{.38,.23,.131,.077,.041,.019,.009,.003,.001}[phase];
        double delta=new double[]{.019,.014,.008,.005,.0024,.0012,.00067,.00030,.00014}[phase];
        for(int i=-3;i<=3;i++)for(int j=-4;j<=4;j++){
            c.height=(float)(y+scale*i/3);
            c.angle=(float)wrap(a+delta*j/4);
            double e=evaluate(c,c.angle);
            if(e<cost){cost=e;y=c.height;a=c.angle;}
        }
        c.height=y;c.angle=a;c.cost=cost;
    }
    private void fitAll(){
        if(frames==1){
            double dir=Math.toDegrees(Math.atan2(view[t].x,-view[t].z));
            for(int ring:new int[]{8,4,12})for(int j=0;j<ring;j++){
                float a=2*(-(float)Math.PI+((float)Math.PI/ring)*j);
                trials.add(new Trial(Mth.floor(5*ring*Mth.cos(a)),Mth.floor(5*ring*Mth.sin(a)),wrap(dir)));
            }
        }
        for(Trial c:trials){
            if(frames==1)fit(c,Math.min(150,9*t),7);
            else{
                if(t>=9 && frames<13)fitHeight(c);
                fit(c,t<16?.5:t<31?.09:.008,t<46?5:4);
                if(c.cost>1e-8){
                    fitHeight(c); fit(c,t<20?.04:.002,4);
                }
            }
        }
        trials.sort(java.util.Comparator.comparingDouble(a->a.cost));
        int keep=t<14?24:t<26?10:t<44?4:t<80?2:1;
        if(trials.size()>keep)trials.subList(keep,trials.size()).clear();
        if(t>=60 && t<118 && frames%10==0 && error()>.00003)refineY(trials.get(0));
        if(t>65 && frames%2==0 && error()>.000009)polish(trials.get(0));
    }
    static int earlyTick(Vec3 p){
        double r=Math.hypot(p.x,p.z),a=0,v=0,best=1e100;
        int k=0;
        for(int i=1;i<=16;i++){
            v=v*.95+.06;a+=v;
            double cost=Math.abs(a-r);if(cost<best){k=i;best=cost;}
        }
        return k;
    }
    Forecast forecast(Level level){
        return trials.isEmpty()?null:trials.get(0).newFlight(level);
    }
    private int nextTime(Vec3 p){
        if(frames==0)return earlyTick(p);
        int tick=t+3;
        var f=forecast(null);
        double best=1e20;
        while(f.t<=t+12 && f.advance()){
            if(f.t<=t)continue;
            double e=f.p.distanceToSqr(p);
            if(e<best){best=e;tick=f.t;}
        }
        return tick;
    }
    double error(){return trials.size()==0?1e10:Math.sqrt(trials.get(0).cost/frames);}
    boolean sample(long x,long y,long z){
        if(x==0&&z==0||y<1||t>=LIMIT-15)return false;
        var q=new Vec3((x+.5)*STEP,(y+.5)*STEP,(z+.5)*STEP);
        if(view[t]!=null&&q.equals(view[t]))return false;
        int k=nextTime(q);
        view[k]=q;t=k;frames++;
        if(t<65||frames%2==0)fitAll();
        return true;
    }
}
