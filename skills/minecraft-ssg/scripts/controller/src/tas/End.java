package tas;

import static tas.T.*;
import static net.minecraft.world.item.Items.*;
import static java.lang.Math.*;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

public final class End {
    static volatile boolean corner;

    static int TOWER=-15;
    static final double FX=22.666, FZ=.876;
    static int step, start, top=97, edge=TOWER, drawn, rescue, release, lined, previous=-1;
    static boolean thrown, jumping, pass, crystalSide, meal, landed;
    static Item eating;
    static int age(){ return time-start; }
    static void stage(int next,String label){
        step=next; start=time;
        log("End "+next+" "+label+" "+p.position()+" v="+p.getDeltaMovement());
    }
    static double yaw(double dx,double dz){ return toDegrees(atan2(-dx,dz)); }
    static boolean ready(){ return !p.getCooldowns().isOnCooldown(ENDER_PEARL); }
    static void pearl(double direction,double pitch){
        select(ENDER_PEARL); look(direction,pitch); use();
        log("pearl "+direction+" "+pitch+" velocity "+p.getDeltaMovement()+" from "+p.position());
    }
    static boolean snack(boolean apple){
        if(p.isUsingItem()){
            if(p.getUseItem().isEdible()){ keys("right"); return true; }
            return false;
        }
        if(meal)return false;
        if(apple && step==4 && count(GOLDEN_APPLE)>0)eating=GOLDEN_APPLE;
        else if(p.getFoodData().needsFood()){
            eating=null;
            for(Item a:new Item[]{COOKED_PORKCHOP,COOKED_BEEF,COOKED_MUTTON,COOKED_CHICKEN,COOKED_SALMON,COOKED_COD,COOKED_RABBIT,BREAD,BAKED_POTATO,GOLDEN_CARROT,APPLE,CARROT,PORKCHOP,BEEF,MUTTON,RABBIT,COD,SALMON})if(count(a)>0){eating=a;break;}
            if(eating==null)return false;
        }
        else return false;
        meal=true;
        if(eating==GOLDEN_APPLE)log("PILLAR apple start grounded="+p.isOnGround()+" health="+p.getHealth());
        select(eating); use(); keys("right"); return true;
    }
    static int recovering,spawnDelay;
    static boolean safety(double hp){
        double health=p.getHealth()+p.getAbsorptionAmount();
        if(health>=hp && !(p.isUsingItem()&&p.getUseItem().isEdible())){recovering=0;return false;}
        if(++recovering>560)fail("not enough health for End pearl "+health);
        if((recovering-1)%40==0)log("heal before End "+step+" hp="+health+" goal="+hp+" food="+p.getFoodData().getFoodLevel());
        if(p.isUsingItem()&&p.getUseItem().isEdible())keys("right");
        else if(p.getFoodData().needsFood()){
            meal=false;
            if(!snack(false) && p.getFoodData().getFoodLevel()<18){
                if(health>hp-1.0)return false;
                fail("insufficient food to heal before End pearl");
            }
        }
        start++;
        if(step==0)spawnDelay++;
        return true;
    }
    static void blocks(boolean tower){
        if(corner){
            if(tower&&count(GRAVEL)>0){select(GRAVEL);return;}
            for(Item a:new Item[]{NETHERRACK,BONE_BLOCK,WHITE_WOOL,COBBLESTONE,OAK_PLANKS,STONE_BRICKS,MOSSY_STONE_BRICKS,CRACKED_STONE_BRICKS,BLACKSTONE,SOUL_SOIL})
                if(count(a)>0){select(a);return;}
        }
        for(Item b : tower?new Item[]{GRAVEL,BONE_BLOCK,WHITE_WOOL,OBSIDIAN,COBBLESTONE,OAK_PLANKS,NETHERRACK,END_STONE,CRYING_OBSIDIAN,BLACKSTONE,SOUL_SOIL}:
                new Item[]{NETHERRACK,BONE_BLOCK,WHITE_WOOL,OBSIDIAN,COBBLESTONE,OAK_PLANKS,END_STONE,CRYING_OBSIDIAN,BLACKSTONE,SOUL_SOIL})
            if(count(b)>0){ select(b); return; }
        fail("no building blocks for End");
    }
    // Solve backwards for launch angles to hit the pillar on the descending arc.
    // The client predicts the normal momentum of a standing jump.
    static boolean arc(double X,double Y,double Z){
        Vec3 v=p.getDeltaMovement();
        double a=0,b=0,error=1e9;
        double dx=X-x,dy=Y-p.getEyeY()+.1,dz=Z-z;
        if(step==-1){
            double d=hypot(dx,dz);
            for(int k=2250;k<=3000;k++){
                double t=k*.02, f=100*(1-pow(.99,t));
                double u=d/f-.170, q=(dy+3*(t-f))/f-.3332;
                if(hypot(u,q)<=1.5){pearl(yaw(dx,dz),-toDegrees(atan2(q,u)));return true;}
            }
            double r=.174/d;v=new Vec3(dx*r,v.y,dz*r);
        }
        for(int n=920;n>=200;n--){
            double t=n*.1,f=(1-pow(.99,t))*100;
            double ax=dx/f-v.x,az=dz/f-v.z,ay=(dy+3*(t-f))/f-v.y;
            double e=abs(sqrt(ax*ax+ay*ay+az*az)-1.5);
            if((ay+v.y+3)*pow(.99,t)-3>-.2)continue;
            if(e<error){error=e;a=yaw(ax,az);b=-toDegrees(atan2(ay,hypot(ax,az)));}
        }
        if(error>.002)return false;
        pearl(a,b);return true;
    }
    static void landing(){
        if(age()>17&&remain()<=-12&&!Flight.won)fail("missed single arrow"); if(age()>125||y<42)fail("missed landing");
        look(yaw(-x,-z),58);
        if(age()%8==0)log("descent "+age()+" "+p.getDeltaMovement());
        if(!p.isOnGround()||y>72||abs(y-rint(y))>.001)return;
        stage(11,"alive after shot");meal=false;
    }
    static int roof,placedAt,lastAction,show;
    static Item base;
    static Item[] trim;
    static int proof;
    static boolean settled;
    static void hold(double X,double Z){
        if(!center(X,Z,.105)||hypot(vx,vz)>.028)return;
        settled=true;
    }
    static void putModel(int X,int Y,int Z,Item piece){
        select(piece);
        if(!visibleUse(X,Y-1,Z,Direction.UP)){
            if(age()%5==0)log("blocked model "+roof+" "+x+" "+y+" "+z);
            return;
        }
        if(!air(X,Y,Z)){
            log("ROCKET "+roof+" "+block(X,Y,Z)+" "+X+","+Y+","+Z+" deathTick="+Flight.death());
            roof++;lastAction=time;
        }
    }
    static Item foot(){
        for(Item i:new Item[]{CRYING_OBSIDIAN,OBSIDIAN,NETHERRACK,BLACKSTONE,COBBLESTONE})if(count(i)>=2)return i;
        for(Item i:usable)if(count(i)>=2)return i;
        fail("need two matching blocks for rocket");return null;
    }
    static void planRocket(){
        // Two dark feet, four trim blocks, one block of ground and two temporary steps.
        base=foot();trim=new Item[7];
        for(int i=0;i<trim.length;i++){
            Item[] preferred=i<4?new Item[]{WHITE_WOOL,BONE_BLOCK,NETHERRACK,END_STONE}:
                i==4?new Item[]{END_STONE,BONE_BLOCK,SANDSTONE,NETHERRACK}:new Item[]{NETHERRACK,DIRT,COBBLESTONE};
            for(Item[] options:new Item[][]{preferred,usable}){
                for(Item a:options)if(count(a)>reserve(a)){trim[i]=a;break;}
                if(trim[i]!=null)break;
            }
            if(trim[i]==null)fail("rocket needs nine blocks including steps");
        }
        log("model plan "+base+" "+java.util.Arrays.toString(trim)+" extra="+materials());
    }
    static void checkRocket(){
        if(block(-1,64,4).asItem()!=base||block(0,64,4).asItem()!=base||block(1,64,4).asItem()!=trim[0])fail("rocket base incomplete");
        for(int i=1;i<=3;i++)if(block(0,64+i,4).asItem()!=trim[i])fail("rocket shaft incomplete "+i);
    }
    static void finish(){
        if(time-release>38 && !Flight.won && Flight.death()==0)fail("missed arrow after landing");
        if(age()>670)fail("portal timeout");
        if(age()==1){
            log("FOUNTAIN first landing "+p.position()+" after="+(time-release)+" ticks "+bag());
            if(y>=63.99 || dist(.5,.5)>3.45)log("Fountain rim: walk into basin");
            planRocket();
        }
        int death=Flight.death();
        if(roof<8&&death>=190)fail("late rocket "+roof);
        if(!settled){
            if(y>63.04||!p.isOnGround()){if(y<=65.5){go(.50,2.22,.07,false,p.horizontalCollision && y<63.1);}return;}
            if(z<1.31&&x>.1&&x<.9){go(-.75,1.6,.15,false,false);return;}
            hold(.50,2.54);
            if(age()>110 && !Flight.won && Flight.death()==0)fail("not in position");
            return;
        }
        if(!PclRun.realtime && roof==0&&death<62){
            if(age()<38){c.options.thirdPersonView=1;look(6,80);}
            else{
                c.options.thirdPersonView=0;
                var d=Flight.observed;
                if(d!=null)look(yaw(d.getX()-x,d.getZ()-z),-min(86,max(12,toDegrees(atan2(d.getY()-p.getEyeY(),dist(d.getX(),d.getZ()))))));
                if(age()>42&&death<50)snack(false);
            }
            return;
        }
        if(roof==0&&p.isUsingItem()&&snack(false))return;
        if(time-lastAction<3)return;
        // At z=4 the right wing has no floor at y=63. Peek over the rim at the top of the jump.
        if(roof==0 && air(1,63,4)){
            c.options.thirdPersonView=0;
            if(y>=64.01){
                select(trim[4]);
                if(visibleUse(1,62,4,Direction.UP)&&!air(1,63,4)){
                    log("ROCKET right foundation "+block(1,63,4));lastAction=time;
                }
            }else if(p.isOnGround())keys("jump");
            return;
        }
        switch(roof){
            // Place both wings before the centre so neither click is obstructed.
            case 0: c.options.thirdPersonView=0;putModel(-1,64,4,base);return;
            case 1: putModel(1,64,4,trim[0]);return;
            case 2: putModel(0,64,4,base);return;
            case 3: case 4:
                // Pillar up inside the fountain, leaving the rim free.
                int support=60+roof;
                look(0,90);
                if(y>=support+1.001)putModel(0,support,2,trim[roof+2]);
                else if(p.isOnGround())keys("jump");
                return;
            case 5: case 6: case 7:
                int targetY=60+roof;
                if(p.getEyeY()>targetY+.05)putModel(0,targetY,4,trim[roof-4]);
                else if(p.isOnGround())keys("jump");
                return;
            default:
                if(proof==0){
                    checkRocket();
                    // Only the two temporary steps inside the fountain clear on opening.
                    if(!p.isOnGround())return;
                    log("ROCKET complete height=4 z=4 "+p.position()+" deathTick="+death);proof=time;
                }
                if(block(1,63,0)==Blocks.END_PORTAL){
                    if(lined==0){checkRocket();lined=time;log("exit portal active, rocket intact");}
                    if(time-lined>3){look(0,82);keys("s walk");}
                    return;
                }
                if(PclRun.realtime){look(0,20);return;}
                int d=time-proof;
                c.options.thirdPersonView=1;
                if(d<=12)look(-38,18);
                else if(d<=42)look(-38+(d-12)*2.6,18+(d-12)*.4);
                else if(d<=62)look(40,30+(d-42)*2.5);
                else look(40,80);
        }
    }

    static int jump=0;
    static void readyThrow(int next){
        if(!p.isOnGround() && jump==0)return; if(jump==0&&abs(y-rint(y))>.001)return;
        if(p.isOnGround()){
            jump=time; select(ENDER_PEARL);look(next==1?80.25:next==2?78:36,-25);keys(next==1?"w sprint jump":"jump");return;
        }
        if(time-jump>6){jump=0;return;}
        if(p.getDeltaMovement().y<.22||p.isOnGround())return;
        if(next==1)pearl(80.25,-40.5);
        if(next==2)pearl(78,-21.5);
        if(next==3&&!arc(-12.85,88.04,37.12)){
            jump=0;log("need closer");return;
        }
        jump=0;meal=false;stage(next,"approach");
    }
    static void approach(){
        if(age()>250)fail("approach "+step);
        boolean food=false;
        for(Item a:new Item[]{COOKED_PORKCHOP,COOKED_BEEF,COOKED_MUTTON,COOKED_CHICKEN,COOKED_SALMON,COOKED_COD,COOKED_RABBIT,BREAD,BAKED_POTATO,GOLDEN_CARROT,APPLE,CARROT,PORKCHOP,BEEF,MUTTON,RABBIT,COD,SALMON})if(count(a)>0){food=true;break;}
        if(step==0){
            if((PclRun.realtime ? !p.isOnGround() && jump==0 : age()<9)||!ready()||x<97||x>104)return;
            boolean boat=false;
            for(Item a:new Item[]{OAK_BOAT,BIRCH_BOAT,SPRUCE_BOAT,DARK_OAK_BOAT,JUNGLE_BOAT,ACACIA_BOAT})if(count(a)>0){boat=true;break;}
            if(count(ENDER_PEARL)<3||count(BOW)<1||count(ARROW)<1||!boat)fail("insufficient for new route");
            if(jump==0 && safety(10.5))return;
            if(x>99.68 && jump==0 && p.isOnGround()){look(80.25,-35);keys("w sprint");return;}
            readyThrow(1);
            if(step==1)stage(-1,"sprint crossing");
            return;
        }
        if(step==-1){
            if(x>72 && age()<82){
                if(age()>2)look(77,58);
                if(age()>3 && age()<56)snack(false);
                return;
            }
            if(p.isUsingItem()&&snack(false))return;
            double d=dist(-13.06,37.30);
            if(jump!=0){
                if((PclRun.realtime || time-jump==1) && vy>.315 && arc(-13.06,88.04,37.30)){
                    jump=0;meal=false;stage(3,"running arc");return;
                }
                jump=0;
            }
            if(d>43.5 && p.getHealth()>6 && ready()){
                look(yaw(-13.06-x,37.30-z),53);
                if(d<(y>=61.99?49.95:48.70) && p.isOnGround() && p.isSprinting() && y>=60.99){
                    select(ENDER_PEARL);jump=time;keys("w sprint jump");log("running launch d="+d);
                }else keys(p.horizontalCollision?"w sprint jump":"w sprint");
                return;
            }
            if(dist(22.2,20.5)>1.8){go(22.2,20.5,.1,true,dist(22.2,20.5)>4 || p.horizontalCollision);look(p.yRot,56); }
            else if(p.isOnGround()&&center(22.2,20.5,.20)&&hypot(vx,vz)<.012)stage(2,"running approach");
            return;
        }
        if(step<=3){
            if(age()>3)look(step==1?78:step==2?40:22,56);
            boolean incoming=step==1?x>75:step==2?x>26:y<80;
            if(step==3 && incoming && age()>86 && x<0 && p.isOnGround())fail("top missed on arc");
            if(incoming){
                if(age()>3 && age()<56)snack(false);
                return;
            }
            if(p.isUsingItem()&&snack(false))return;
            if(!ready())return;
            if(step==3){
                if(!p.isOnGround())return;
                if(abs(y-rint(y))>.001)return; if(abs(y-88)>.02)fail("top missed");
                meal=false;eating=null;
                height=88;
                stage(4,"south pillar");return;
            }
            if(step==2&&dist(-14.75,37.55)>41.5&&jump==0){
                go(-14.75,37.55,28,true,false);return;
            }
            // No long idle at the foot of the tower. If a meal is available now,
            // use it and let the rest of the healing happen during the high arc.
            if(jump==0 && safety(step==2?(!food?5.65:8.75):6.5))return;
            readyThrow(step+1);return;
        }
        if(step==4){
            if(!p.isOnGround() || abs(y-88)>.02)return;
            if(!center(-14.5,37.5,.12)||hypot(vx,vz)>.01)return;
            if(count(GOLDEN_APPLE)>0 || p.isUsingItem()){
                look(55,10);
                if(!p.isUsingItem())meal=false;
                snack(true);return;
            }
            if(eating==GOLDEN_APPLE)log("PILLAR apple finished grounded="+p.isOnGround()+" absorption="+p.getAbsorptionAmount());
            eating=null;
            // The shorter spike needs eight blocks up and eight out on the second pass.
            // Let the planner see the budget on the return pass, when the deck is y=96.
            int stock=count(BONE_BLOCK)+count(CRYING_OBSIDIAN)+count(OAK_PLANKS)+count(GILDED_BLACKSTONE)+count(OBSIDIAN)+count(NETHERRACK)+count(WHITE_WOOL);
            boolean wait=PclRun.realtime ? RealtimeFlight.waitForReturn(stock-9,p.getHealth()) :
                Course.active() && Course.completed<342 && (Course.completed>211 || stock<29 || p.getHealth()<10.0);
            if(wait){
                look(10,58);
                if(!p.isUsingItem() && p.getHealth()<18 && p.getFoodData().needsFood()){
                    meal=false;snack(false);
                }
                return;
            }
            usable=new Item[]{NETHERRACK,GILDED_BLACKSTONE,COBBLESTONE,DIRT,GRASS_BLOCK,STONE,GRANITE,DIORITE,ANDESITE,BLACKSTONE,SOUL_SOIL,
                    STONE_BRICKS,MOSSY_STONE_BRICKS,CRACKED_STONE_BRICKS,NETHER_BRICKS,SANDSTONE,
                    OAK_PLANKS,BIRCH_PLANKS,SPRUCE_PLANKS,JUNGLE_PLANKS,ACACIA_PLANKS,DARK_OAK_PLANKS,
                    CRIMSON_PLANKS,WARPED_PLANKS,END_STONE,BONE_BLOCK,WHITE_WOOL,OBSIDIAN,CRYING_OBSIDIAN};
            planRocket();
            meal=false;Flight.budget=materials();
            if(Flight.budget<16)fail("not enough for south tower and bridge "+Flight.budget);
            stage(5,"tower "+bag());return;
        }
        if(Flight.plan!=null){goal=Flight.plan;gx=(int)floor(goal.x());gz=(int)floor(goal.z());stage(6,"build "+remain());return;}
        if(age()>45)fail(Course.active()?"missed course window":"no natural approach");
        look(55,10);
    }

    static Flight.Target goal;
    static int gx,gz,bx=-15,bz=37,height=88,axis,boarded;
    static Item[] usable={NETHERRACK,BONE_BLOCK,WHITE_WOOL,OAK_PLANKS,COBBLESTONE,MOSSY_STONE_BRICKS,CRACKED_STONE_BRICKS,STONE_BRICKS,BLACKSTONE,OBSIDIAN,END_STONE};
    static int materials(){int n=0;for(var b:usable)n+=max(0,count(b)-reserve(b));return n;}
    static int reserve(Item i){
        int n=base==i?2:0;
        if(trim!=null)for(Item slot:trim)if(i==slot)n++;
        return n;
    }
    static void pick(){for(var b:usable)if(count(b)>reserve(b)){select(b);return;}fail("no blocks");}
    static int remain(){if(PclRun.realtime)return RealtimeFlight.eta(goal);return goal.hit()-(Course.active()?Course.completed:Flight.clock);}
    static void build(){
        if(y<87.95||remain()<30)fail("lost tower");
        if(p.isUsingItem()&&p.getUseItem().isEdible()){keys("right");return;}
        look(90,90);
        while(height<goal.deck()&&!air(bx,height,bz))height++;
        while(height>88&&air(bx,height-1,bz))height--;
        if(height==goal.deck()){
            if(!p.isOnGround()||abs(y-height)>.01)return;
            axis=abs(gx-bx)>abs(gz-bz)?2:1;
            stage(7,"bridge "+bx+" "+bz+" to "+gx+" "+gz+" in "+remain());
            return;
        }
        if(y>=height+1.001){
            pick();use(bx,height-1,bz,Direction.UP);
        }
        keys("jump");
    }
    static boolean turn;
    static void bridge(){
        if(y<height-.01||remain()<22)fail("lost bridge "+remain());
        if(turn){
            if(!center(bx+.5,bz+.5,.1)||hypot(vx,vz)>.02)return;
            turn=false;
        }
        if(axis==1&&gx==bx)axis=2;else if(axis==2&&gz==bz)axis=1;
        int dx=axis==1?Integer.signum(gx-bx):0,dz=axis==2?Integer.signum(gz-bz):0;
        double dir=yaw(-dx,-dz);
        look(dir,80);
        if(dx*(x-bx-.5)+dz*(z-bz-.5)>.50){
            Direction side=dx==1?Direction.EAST:dx==-1?Direction.WEST:dz==1?Direction.SOUTH:Direction.NORTH;
            if(air(bx+dx,height-1,bz+dz)){
                pick();use(bx,height-1,bz,side);look(dir,80);
                if(air(bx+dx,height-1,bz+dz)){keys("shift");return;}
            }
            bx+=dx;bz+=dz;
            if(gx==bx&&gz==bz){keys("shift");stage(40,"boat bridge tip "+remain());return;}
            if((axis==1&&gx==bx)||(axis==2&&gz==bz)){keys("shift");turn=true;return;}
        }
        keys("s walk");
        if(c.options.keySprint.isDown()||p.isSprinting())fail("unexpected sprint while bridging backwards");
        if(age()%8==1)log("bridge backward sprintKey=false sprinting=false");
    }
    static void deck(){
        int n=remain();
        if(y<height-.01||n<19)fail("late at deck "+n);
        // Aim across the bridge on the return pass. Facing back along the bridge
        // lets the boat dismount onto a neighbouring block instead of its top.
        boolean returning=PclRun.realtime?RealtimeFlight.returning(goal):Course.active() && goal.hit()==565;
        double footX=returning?goal.x()+.23:gx+.5;
        double footZ=returning?goal.z()-.045:gz+.5;
        if(!center(footX,footZ,returning?.070:.13)||hypot(vx,vz)>.007)return;
        if(p.isUsingItem() && p.getUseItem().isEdible()){keys("right");return;}
        if(n>80 && p.getHealth()<18 && snack(false))return;
        look(goal.angle(),0);
        double dx=.5-x,dz=.5-z,D=hypot(dx,dz)-1.21,dy=63.-p.getEyeY()+.1;
        double lo=0,hi=65;
        for(int j=0;j<32;j++){
            double t=(lo+hi)/2.,f=100*(1-pow(.99,t)),ay=(dy+3*(t-f))/f;
            if(hypot(D/f,ay)>1.5)lo=t;else hi=t;
        }
        if(n>max(21,(int)ceil(hi)-3))return;
        if(n<hi-12)fail("late arrival pearl");
        double f=100*(1-pow(.99,hi)),ay=(dy+3*(hi-f))/f;
        pearl(yaw(dx,dz),-toDegrees(atan2(ay,D/f)));rescue=time;stage(41,"fountain pearl t="+hi+" remaining="+n);
    }
    static int placed;
    static void mount(){
        if(remain()<8||y<height-.7)fail("cannot board");
        if(p.getVehicle() instanceof net.minecraft.world.entity.vehicle.Boat b){
            var sb=b;
            boarded=time;select(BOW);look(goal.angle(),7);
            stage(8,"boat seated "+sb.position()+" error="+hypot(sb.getX()-goal.x(),sb.getZ()-goal.z())+" t="+remain());
            return;
        }
        for(var e:w.entitiesForRendering()){
            if(e instanceof net.minecraft.world.entity.vehicle.Boat b&&e.isAlive()&&p.distanceTo(e)<3){
                select(BOW);aim(b.getX(),b.getY()+.34,b.getZ());
                T.entityUse(b);
                return;
            }
        }
        Item boat=null;
        for(Item a:new Item[]{OAK_BOAT,BIRCH_BOAT,SPRUCE_BOAT,DARK_OAK_BOAT,JUNGLE_BOAT,ACACIA_BOAT})if(count(a)>0){boat=a;break;}
        if(boat==null)return;
        if(!PclRun.realtime && age()==1)goal=Flight.refine(goal);
        select(boat);aim(goal.x(),height,goal.z());
        if(PclRun.realtime?p.isOnGround():(age()==1||age()==13))keys("jump");
        if(y>=height+.99&&(PclRun.realtime ? placed==0||p.getDeltaMovement().y<0 : placed==0||time-placed>=2)){use();placed=time;log("place boat "+p.position());}
    }
    static void shot(){
        int n=remain();
        if(PclRun.realtime){RealtimeShot.update(goal);return;}
        if(Course.active() && n==1){
            long limit=System.nanoTime()+60000000L;
            while(remain()==1 && System.nanoTime()<limit)
                java.util.concurrent.locks.LockSupport.parkNanos(150000L);
            n=remain();
        }
        if(n<0)fail("missed release "+n);
        select(BOW);look(goal.angle(),n>4?8:-4);
        if(n==0){
            Vec3 v=p.getDeltaMovement();
            if(!p.isUsingItem()||p.isPassenger())fail("no launch "+v+" seat="+p.isPassenger());
            log("FIRE after boat hp="+Flight.hp+" velocity="+v+" arrows="+count(ARROW));
            c.gameMode.releaseUsingItem(p);
            release=time;stage(9,"shot "+(time-drawn));
            return;
        }
        if(n>15)return; if(drawn==0){use();drawn=time;}
        if(n>7)keys("right");
        else if(p.isPassenger())keys("shift right");
        else if(n<=5)keys("jump right");else keys("right");
    }
    static void descend(){
        if(age()>110||y<43)fail("failed recovery");
        if(PclRun.realtime)look(yaw(.5-x,.5-z),45);
        else look(goal.angle(),max(-39,4-age()*3));
        if(age()>17&&remain()<=-12&&!Flight.won)fail("missed one shot");
        if(y<80||dist(goal.x(),goal.z())>9)stage(10,"pearl");
    }
    public static void run(){
        Flight.done();
        if(step<=5)approach();
        else if(step==6)build();
        else if(step==7)bridge();
        else if(step==40)deck();
        else if(step==41)mount();
        else if(step==8)shot();
        else if(step==9)descend();
        else if(step==10)landing();
        else if(step==11)finish();
    }
}
