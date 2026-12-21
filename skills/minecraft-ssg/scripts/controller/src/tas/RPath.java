package tas;

import static tas.T.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;

/** Receding-horizon walk over colliders already loaded by the client.
 * A node is either free space at the player's feet, or the upper water cell.
 * All movement goes through T.look and T.keys. No placing or mining. */
public class RPath {
    private static final int AIR=1, WATER=2, FLOOR=3, BAD=4, LOW=5;
    private static final int[] DX={1,0,-1,0,1,-1,-1,1}, DZ={0,1,0,-1,1,1,-1,-1};
    private static final Long2ByteOpenHashMap cells=new Long2ByteOpenHashMap(2400);
    private static final Long2DoubleOpenHashMap scores=new Long2DoubleOpenHashMap(1100);
    private static final ArrayDeque<BlockPos> route=new ArrayDeque<>();
    private static int worldID,last=-1000,planned,checked,stalls;
    private static double gx,gz,px,pz;
    private static long bad,oldBad;
    private static int avoidUntil;
    private final BlockPos pos;
    private final RPath prev;
    private final double cost,dist,score;

    private RPath(BlockPos b,RPath parent,double g){
        pos=b; prev=parent; cost=g;
        dist=Math.hypot(b.getX()+.5-gx,b.getZ()+.5-gz);
        score=g+1.33*dist;
    }

    static void newWorld(){
        reset();
        worldID=planned=checked=0;
        gx=gz=px=pz=0;
        bad=oldBad=0;
    }
    public static void reset(){
        last=-1000; stalls=0; avoidUntil=-1;
        route.clear(); cells.clear(); scores.clear();
    }

    private static int cell(int a,int h,int b){
        if(h<1||h>=256)return BAD;
        long key=BlockPos.asLong(a,h,b);
        int known=cells.get(key);
        if(known!=0)return known;
        BlockPos bp=new BlockPos(a,h,b);
        int value=BAD;
        if(w.hasChunkAt(bp)){
            var s=w.getBlockState(bp);
            var block=s.getBlock();
            if(s.isAir())value=AIR;
            else if(block!=Blocks.FIRE && block!=Blocks.SOUL_FIRE && block!=Blocks.MAGMA_BLOCK &&
                    block!=Blocks.CACTUS && block!=Blocks.CAMPFIRE && block!=Blocks.SOUL_CAMPFIRE &&
                    block!=Blocks.SWEET_BERRY_BUSH && block!=Blocks.WITHER_ROSE && block!=Blocks.COBWEB &&
                    block!=Blocks.NETHER_PORTAL && block!=Blocks.END_PORTAL && !s.getFluidState().is(FluidTags.LAVA)){
                var shape=s.getCollisionShape(w,bp);
                if(shape.isEmpty())value=s.getFluidState().is(FluidTags.WATER)?WATER:AIR;
                else{
                    double top=shape.max(Direction.Axis.Y);
                    if(top<=.125)value=AIR;
                    else if(top<=1)value=top<.8?LOW:FLOOR;
                }
            }
        }
        cells.put(key,(byte)value);
        return value;
    }

    private static boolean floor(int i){return i==FLOOR||i==LOW;}
    // Geometric extent of either orthogonal half of a diagonal move.
    private static boolean clear(int a,int b,int lo,int hi){
        for(int h=lo;h<=hi;h++)if(cell(a,h,b)>WATER)return false;
        return true;
    }

    private static int land(int a,int h,int b){
        int head=cell(a,h+1,b), foot=cell(a,h,b);
        if(head>WATER)return -1;
        if(floor(foot)||head==WATER){
            if(cell(a,h+2,b)!=AIR)return -1;
            return h+1;
        }
        if(foot==BAD)return -1;
        for(int j=0;j<=2;j++){
            if(foot==WATER)return h-j;
            int below=cell(a,h-j-1,b);
            if(floor(below))return h-j;
            if(below==BAD)return -1;
            foot=below;
        }
        return -1;
    }

    private static int feet(){
        int a=(int)Math.floor(x), b=(int)Math.floor(z), h=(int)Math.floor(y+.15);
        if(p.isInWater()){
            if(cell(a,h,b)!=WATER && cell(a,h-1,b)==WATER)h--;
            for(int k=0;k<4&&cell(a,h+1,b)==WATER;k++)h++;
        }else if(cell(a,h,b)==LOW)h++;
        return h;
    }

    private static void plan(double radius){
        planned=tick;
        route.clear(); cells.clear(); scores.clear();
        scores.defaultReturnValue(Double.POSITIVE_INFINITY);
        PriorityQueue<RPath> open=new PriorityQueue<>(Comparator.comparingDouble(r->r.score));
        int ax=(int)Math.floor(x), az=(int)Math.floor(z), ay=feet();
        RPath start=new RPath(new BlockPos(ax,ay,az),null,0), best=start;
        open.add(start);
        scores.put(start.pos.asLong(),0);
        double merit=Double.POSITIVE_INFINITY;
        long end=System.nanoTime()+2_800_000;
        for(int n=0;n<540&&!open.isEmpty();n++){
            if(n>=40&&n%16==0&&System.nanoTime()>end)break;
            RPath r=open.poll();
            if(r.cost>scores.get(r.pos.asLong()))continue;
            int a=r.pos.getX(), b=r.pos.getZ(), h=r.pos.getY();
            if(r.dist<=radius || (a==(int)Math.floor(gx)&&b==(int)Math.floor(gz))){best=r;break;}
            double value=r.dist+r.cost*.076;
            if(r!=start && value<merit){best=r;merit=value;}
            if(Math.max(Math.abs(a-ax),Math.abs(b-az))>=34)break;
            boolean wet=cell(a,h,b)==WATER;
            for(int k=0;k<8;k++){
                int u=a+DX[k], v=b+DZ[k], j=land(u,h,v);
                if(j<0)continue;
                boolean swim=cell(u,j,v)==WATER;
                if(j>h && (cell(a,h+2,b)!=AIR || (!wet&&cell(a,h-1,b)==LOW&&cell(u,h,v)==FLOOR)))continue;
                if(k>=4){
                    int top=Math.max(h,j)+1;
                    if(!clear(a,v,h,top)||!clear(u,b,h,top))continue;
                }
                long key=BlockPos.asLong(u,j,v);
                double g=r.cost+(k<4?1:1.4142)*(swim?1.55:1);
                if(j>h)g+=.56;
                else if(j<h)g+=(h-j)*.22;
                if(wet&&!swim)g+=.65;
                if(tick<avoidUntil && (key==bad || key==oldBad))g+=16;
                if(g+.0001>=scores.get(key))continue;
                scores.put(key,g);
                open.add(new RPath(new BlockPos(u,j,v),r,g));
            }
        }
        for(RPath r=best;r!=null&&r.prev!=null;r=r.prev)route.addFirst(r.pos);
    }

    private static double range(BlockPos b){return T.dist(b.getX()+.5,b.getZ()+.5);}

    /** Call once per movement tick. True means the horizontal goal radius was reached. */
    public static boolean go(double tx,double tz,double radius){
        radius=Math.max(.045,radius);
        if(T.dist(tx,tz)<=radius){reset();return true;}
        int id=System.identityHashCode(w);
        if(last<tick-3 || tick<last || id!=worldID || Math.hypot(tx-gx,tz-gz)>1.2){
            reset();worldID=id;checked=tick;px=x;pz=z;
        }
        last=tick;gx=tx;gz=tz;
        boolean water=p.isInWater(), ground=p.isOnGround();
        if(water&&p.isEyeInFluid(FluidTags.WATER)){
            // First regain air, then steer along the surface.
            look(Math.toDegrees(Math.atan2(x-tx,tz-z)),-30);
            keys(p.horizontalCollision?"jump":"w jump walk");
            route.clear();return false;
        }
        if(tick-checked>=13){
            if(Math.hypot(px-x,pz-z)<.38){
                stalls++;
                BlockPos blocked=route.peek();
                if(blocked!=null){oldBad=bad;bad=blocked.asLong();avoidUntil=tick+76;}
                if(stalls==1||stalls%6==0)log("path retry "+blocked+" goal="+tx+","+tz);
                route.clear();
            }else stalls=0;
            px=x;pz=z;checked=tick;
        }
        cells.clear();
        int a=(int)Math.floor(x),b=(int)Math.floor(z);
        if(a==(int)Math.floor(tx)&&b==(int)Math.floor(tz)){
            T.center(tx,tz,radius);
            if(water)keys("jump");
            return false;
        }
        while(!route.isEmpty()){
            BlockPos next=route.peek();
            if(next.getY()>y+.8&&!water)break;
            if(range(next)>.41 && !(next.getX()==a&&next.getZ()==b&&route.size()>1))break;
            route.removeFirst();
        }
        if((ground||water) && (route.isEmpty()||range(route.peek())>2.15||tick-planned>=56||
                (tick-planned>=9&&p.horizontalCollision&&route.peek().getY()<=y+.1)))plan(radius);
        if(route.isEmpty()){
            if(water)keys("jump");
            else if(ground&&stalls>0&&stalls%3==1)keys("jump");
            return false;
        }
        BlockPos next=route.peek(), focus=next;
        int dx=next.getX()-a, dz=next.getZ()-b;
        // Extend forward only across a straight, verified run. Keep turns on block centres.
        int strip=1;
        boolean overhead=cell(a,feet()+2,b)==AIR && cell(a,feet()+3,b)==AIR;
        for(BlockPos step:route){
            if(step==next)continue;
            if(step.getX()-focus.getX()!=dx || step.getZ()-focus.getZ()!=dz || step.getY()!=next.getY())break;
            focus=step;strip++;
            if(cell(step.getX(),step.getY()+2,step.getZ())!=AIR||cell(step.getX(),step.getY()+3,step.getZ())!=AIR)overhead=false;
            if(strip>=6)break;
        }
        double fx=focus.getX()+.5, fz=focus.getZ()+.5;
        if(focus.getX()==(int)Math.floor(tx)&&focus.getZ()==(int)Math.floor(tz)){fx=tx;fz=tz;}
        double speed=Math.hypot(vx,vz);
        double turn=(vx*(fx-x)+vz*(fz-z))/Math.max(.00001,speed*T.dist(fx,fz));
        double yaw=Math.toDegrees(Math.atan2(x-fx,fz-z));
        boolean ascend=next.getY()>y+.56;
        boolean sprint=!water && T.dist(tx,tz)>1.55 && (strip>1 || turn>.55 || speed<.13) && stalls==0;
        boolean jump=water || ground && (ascend || p.horizontalCollision ||
                (strip>=6 && overhead && (dx==0||dz==0) && turn>.97 && sprint && Math.abs(next.getY()-y)<.08 &&
                 cell(next.getX(),next.getY()+2,next.getZ())==AIR && cell(next.getX(),next.getY()+3,next.getZ())==AIR));
        look(yaw,water?-6:ascend?4:12);
        // A diagonal final node can shorten the straight strip to one block
        // while there is still room for another low-ceiling jump. T.keys
        // checks the actual floor and clearance along the current heading.
        double remaining=T.dist(tx,tz);
        double forward=((tx-x)*(fx-x)+(tz-z)*(fz-z))/Math.max(.00001,remaining*T.dist(fx,fz));
        boolean aligned=strip>=2 || (remaining>2.55 && turn>.975 && forward>.92 && Math.abs(next.getY()-y)<.08);
        boolean lane=sprint && aligned && remaining>2.1 && turn>.94 && !ascend;
        keys("w"+(sprint?" sprint":" walk")+(jump?" jump":"")+(lane?" lane":""));
        return false;
    }
}
