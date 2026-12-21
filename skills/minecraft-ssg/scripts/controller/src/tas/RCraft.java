package tas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.inventory.ClickType.*;
import static net.minecraft.world.item.Items.*;
import static tas.T.*;

/** Tick-driven survival crafting. All inventory operations go through ordinary menu clicks. */
public final class RCraft {
    private static final Item[] boards={OAK_PLANKS,SPRUCE_PLANKS,BIRCH_PLANKS,JUNGLE_PLANKS,ACACIA_PLANKS,DARK_OAK_PLANKS,CRIMSON_PLANKS,WARPED_PLANKS};
    private static final Item[][] timber={
        {OAK_LOG,SPRUCE_LOG,BIRCH_LOG,JUNGLE_LOG,ACACIA_LOG,DARK_OAK_LOG,CRIMSON_STEM,WARPED_STEM},
        {STRIPPED_OAK_LOG,STRIPPED_SPRUCE_LOG,STRIPPED_BIRCH_LOG,STRIPPED_JUNGLE_LOG,STRIPPED_ACACIA_LOG,STRIPPED_DARK_OAK_LOG,STRIPPED_CRIMSON_STEM,STRIPPED_WARPED_STEM},
        {OAK_WOOD,SPRUCE_WOOD,BIRCH_WOOD,JUNGLE_WOOD,ACACIA_WOOD,DARK_OAK_WOOD,CRIMSON_HYPHAE,WARPED_HYPHAE},
        {STRIPPED_OAK_WOOD,STRIPPED_SPRUCE_WOOD,STRIPPED_BIRCH_WOOD,STRIPPED_JUNGLE_WOOD,STRIPPED_ACACIA_WOOD,STRIPPED_DARK_OAK_WOOD,STRIPPED_CRIMSON_HYPHAE,STRIPPED_WARPED_HYPHAE}
    };
    private static final Item[] boats={OAK_BOAT,SPRUCE_BOAT,BIRCH_BOAT,JUNGLE_BOAT,ACACIA_BOAT,DARK_OAK_BOAT};
    private static final Item[] beds={WHITE_BED,ORANGE_BED,MAGENTA_BED,LIGHT_BLUE_BED,YELLOW_BED,LIME_BED,PINK_BED,GRAY_BED,LIGHT_GRAY_BED,CYAN_BED,PURPLE_BED,BLUE_BED,BROWN_BED,GREEN_BED,RED_BED,BLACK_BED};
    private static final Item[] wool={WHITE_WOOL,ORANGE_WOOL,MAGENTA_WOOL,LIGHT_BLUE_WOOL,YELLOW_WOOL,LIME_WOOL,PINK_WOOL,GRAY_WOOL,LIGHT_GRAY_WOOL,CYAN_WOOL,PURPLE_WOOL,BLUE_WOOL,BROWN_WOOL,GREEN_WOOL,RED_WOOL,BLACK_WOOL};
    public static String missing="";
    public static BlockPos table;
    private static int due,filled,tries;
    private static Item pending;
    private static Object owner;
    public static void reset(){
        due=filled=tries=0;pending=null;missing="";table=null;owner=w;
    }
    public static int planks(){int n=0;for(Item i:boards)n+=count(i);return n;}
    private static int logs(int k){int n=0;for(Item[] a:timber)n+=count(a[k]);return n;}
    public static int logs(){int n=0;for(int k=0;k<boards.length;k++)n+=logs(k);return n;}
    private static boolean lack(String s){
        missing=s;
        if(tick%40==0)log("craft needs "+s);
        return false;
    }
    private static boolean crafting(){return p.containerMenu instanceof CraftingMenu;}
    private static boolean update(){
        if(owner!=w)reset();
        missing="";
        if(tick<due)return false;
        if(!crafting()&&p.containerMenu!=p.inventoryMenu)return lack("close container");
        if(!p.inventory.getCarried().isEmpty())return lack("empty cursor");
        if(pending==null)return true;
        var m=p.containerMenu;
        if(m.getSlot(0).getItem().getItem()==pending){
            click(0,0,QUICK_MOVE);pending=null;due=tick+2;
        }else if(tick-filled>=15){
            pending=null;close();due=tick+3;return lack("recipe interrupted");
        }
        return false;
    }
    private static boolean done(){
        if(c.screen!=null)close();
        return true;
    }
    /** Total plank count of all species. */
    public static boolean makePlanks(int total){
        if(!update())return false;
        if(planks()>=total)return done();
        return convert(-1,total-planks());
    }
    private static boolean convert(int k,int needed){
        if(k<0){
            int best=0;
            for(int i=0;i<boards.length;i++)if(logs(i)>best){k=i;best=logs(i);}
            if(k<0)return lack("logs");
        }
        for(Item[] a:timber)if(count(a[k])>0)
            return shape(boards[k],Math.min(count(a[k]),(needed+3)/4),"1",a[k]);
        return lack("logs for "+boards[k]);
    }
    public static boolean boat(){
        if(!update())return false;
        for(Item i:boats)if(count(i)>0)return done();
        int k=-1,most=0;
        for(int i=0;i<boats.length;i++){
            int n=count(boards[i])+4*logs(i);
            if(n>most){k=i;most=n;}
        }
        return k<0?lack("boat wood"):plan(boats[k],1);
    }
    public static boolean bench(){return update()&&openTable();}
    public static boolean make(Item result,int total){
        if(!update())return false;
        int deficit=total-count(result);
        if(deficit<=0)return done();
        return plan(result,deficit);
    }
    private static boolean plan(Item r,int n){
        for(int i=0;i<boards.length;i++)if(r==boards[i])return convert(i,n);
        if(r==CRAFTING_TABLE)return shape(r,n,"pp pp");
        if(r==STICK)return shape(r,(n+3)/4,"p  p");
        if(r==WHEAT)return shape(r,(n+8)/9,"1",HAY_BLOCK);
        if(r==BREAD)return shape(r,n,"111",WHEAT);
        if(r==FLINT_AND_STEEL)return shape(r,1,"12",IRON_INGOT,FLINT);
        if(r==WHITE_WOOL)return shape(r,n,"11 11",STRING);
        if(r==BLAZE_POWDER)return shape(r,(n+1)/2,"1",BLAZE_ROD);
        if(r==ENDER_EYE)return shape(r,n,"12",ENDER_PEARL,BLAZE_POWDER);
        if(r==TORCH)return shape(r,(n+3)/4,"1  s",count(COAL)>0?COAL:CHARCOAL);
        if(r==FIRE_CHARGE)return shape(r,(n+2)/3,"12 3",GUNPOWDER,BLAZE_POWDER,count(COAL)>0?COAL:CHARCOAL);
        if(r==GOLD_INGOT&&count(GOLD_BLOCK)>0)return shape(r,Math.min(count(GOLD_BLOCK),(n+8)/9),"1",GOLD_BLOCK);
        if(r==IRON_INGOT&&count(IRON_BLOCK)>0)return shape(r,Math.min(count(IRON_BLOCK),(n+8)/9),"1",IRON_BLOCK);
        if(r==GOLD_INGOT||r==IRON_INGOT)return shape(r,n,"111111111",r==GOLD_INGOT?GOLD_NUGGET:IRON_NUGGET);
        if(r==FURNACE)return shape(r,1,"rrrr rrrr");
        if(r==BUCKET)return shape(r,1,"1 1 1",IRON_INGOT);
        if(r==SHIELD)return shape(r,1,"p1pppp p",IRON_INGOT);
        if(r==BOW)return shape(r,1," s1s 1 s1",STRING);
        if(r==ARROW)return shape(r,(n+3)/4,"1  s  2",FLINT,FEATHER);
        if(r==LADDER)return shape(r,(n+2)/3,"s sssss s");
        if(r==GOLDEN_HELMET||r==IRON_HELMET)return shape(r,1,"1111 1",r==GOLDEN_HELMET?GOLD_INGOT:IRON_INGOT);
        if(r==GOLDEN_BOOTS||r==IRON_BOOTS)return shape(r,1,"1 11 1",r==GOLDEN_BOOTS?GOLD_INGOT:IRON_INGOT);
        if(r==IRON_CHESTPLATE||r==GOLDEN_CHESTPLATE)return shape(r,1,"1 1111111",r==IRON_CHESTPLATE?IRON_INGOT:GOLD_INGOT);
        if(r==IRON_LEGGINGS||r==GOLDEN_LEGGINGS)return shape(r,1,"1111 11 1",r==IRON_LEGGINGS?IRON_INGOT:GOLD_INGOT);
        for(int i=0;i<boats.length;i++)if(boats[i]==r)return shape(r,1,"1 1111",boards[i]);
        for(int i=0;i<beds.length;i++)if(beds[i]==r)return shape(r,1,"111ppp",wool[i]);
        Item[] tools={WOODEN_PICKAXE,STONE_PICKAXE,IRON_PICKAXE,GOLDEN_PICKAXE,DIAMOND_PICKAXE,
            WOODEN_AXE,STONE_AXE,IRON_AXE,GOLDEN_AXE,DIAMOND_AXE,WOODEN_SHOVEL,STONE_SHOVEL,IRON_SHOVEL,GOLDEN_SHOVEL,DIAMOND_SHOVEL,
            WOODEN_SWORD,STONE_SWORD,IRON_SWORD,GOLDEN_SWORD,DIAMOND_SWORD,WOODEN_HOE,STONE_HOE,IRON_HOE,GOLDEN_HOE,DIAMOND_HOE};
        String[] patterns={"111 s  s","11 1s  s","1  s  s","1  1  s","11  s  s"};
        for(int i=0;i<tools.length;i++)if(tools[i]==r){
            String a=patterns[i/5];
            return switch(i%5){
                case 0 -> shape(r,1,a.replace('1','p'));
                case 1 -> shape(r,1,a.replace('1','r'));
                default -> shape(r,1,a,i%5==2?IRON_INGOT:i%5==3?GOLD_INGOT:DIAMOND);
            };
        }
        return lack("unsupported "+r);
    }
    private static boolean openTable(){
        if(crafting())return true;
        int X=(int)Math.floor(x),Y=(int)Math.floor(y),Z=(int)Math.floor(z);
        for(int h=Y+2;h>=Y-2;h--)for(int i=X-4;i<=X+4;i++)for(int j=Z-4;j<=Z+4;j++){
            if(block(i,h,j)==Blocks.CRAFTING_TABLE&&canDig(i,h,j)){
                if(c.screen!=null){close();due=tick+1;return false;}
                if(visibleUse(i,h,j,null)){table=new BlockPos(i,h,j);due=tick+3;}
                return false;
            }
        }
        if(count(CRAFTING_TABLE)==0)return plan(CRAFTING_TABLE,1);
        if(c.screen!=null){close();due=tick+1;return false;}
        if(!p.isOnGround()||p.isUsingItem())return false;
        select(CRAFTING_TABLE);
        int[][] spots={{1,0},{0,1},{-1,0},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1},{2,0},{-2,0},{0,2},{0,-2}};
        for(int dh:new int[]{0,-1,1})for(int n=0;n<spots.length;n++){
            int[] off=spots[(n+tries)%spots.length];
            BlockPos pos=new BlockPos(X+off[0],Y+dh,Z+off[1]);
            if(!w.isEmptyBlock(pos)||p.getBoundingBox().intersects(new AABB(pos)))continue;
            var below=pos.below();var floor=w.getBlockState(below);
            if(!floor.isFaceSturdy(w,below,Direction.UP)||floor.getBlock()==Blocks.CHEST||
                floor.getBlock()==Blocks.FURNACE||floor.getBlock()==Blocks.BARREL)continue;
            if(visibleUse(below.getX(),below.getY(),below.getZ(),Direction.UP)){
                table=pos;due=tick+3;tries=(n+tries+1)%spots.length;return false;
            }
        }
        return lack("place for workbench");
    }
    // Recipe strings are row-major at width three, including spaces for empty cells.
    private static boolean shape(Item result,int batch,String layout,Item... exact){
        batch=Math.min(5,batch);
        boolean big=false;
        int sticks=0,wood=0,stone=0;
        int[] need=new int[exact.length];
        for(int i=0;i<layout.length();i++){
            char a=layout.charAt(i);
            if(a==' ')continue;
            if(i%3==2||i>=6)big=true;
            if(a=='p')wood++;
            else if(a=='s')sticks++;
            else if(a=='r')stone++;
            else need[a-'1']++;
        }
        if(big&&!openTable())return false;
        if(count(STICK)<sticks*batch)return plan(STICK,sticks*batch-count(STICK));
        if(planks()<wood*batch)return convert(-1,wood*batch-planks());
        if(count(COBBLESTONE)+count(BLACKSTONE)<stone*batch)return lack("cobblestone");
        for(int i=0;i<exact.length;i++){
            Item ingredient=exact[i];
            int deficit=need[i]*batch-count(ingredient);
            if(deficit<=0)continue;
            for(Item plank:boards)if(plank==ingredient)return plan(plank,deficit);
            if(ingredient==WHEAT||ingredient==BLAZE_POWDER||ingredient==WHITE_WOOL)return plan(ingredient,deficit);
            if(ingredient==GOLD_INGOT&&(count(GOLD_BLOCK)>0||count(GOLD_NUGGET)>=9*deficit))return plan(ingredient,deficit);
            if(ingredient==IRON_INGOT&&(count(IRON_BLOCK)>0||count(IRON_NUGGET)>=9*deficit))return plan(ingredient,deficit);
            return lack(deficit+" "+ingredient);
        }
        if(p.inventory.getFreeSlot()<0&&p.inventory.getSlotWithRemainingSpace(result.getDefaultInstance())<0)return lack("inventory space");
        if(c.screen==null){openInv();due=tick+1;return false;}
        int width=crafting()?3:2;
        for(int i=1;i<=width*width;i++)if(p.containerMenu.getSlot(i).hasItem()){
            click(i,0,QUICK_MOVE);due=tick+2;return false;
        }
        if(stone>0||wood>0)batch=1;
        for(int i=0;i<layout.length();i++){
            char a=layout.charAt(i);
            if(a==' ')continue;
            Item item;
            if(a=='p'){
                item=boards[0];for(Item b:boards)if(count(b)>count(item))item=b;
            }else if(a=='s')item=STICK;
            else if(a=='r')item=count(COBBLESTONE)>0?COBBLESTONE:BLACKSTONE;
            else item=exact[a-'1'];
            int grid=1+(i/3)*width+i%3;
            int rest=batch;
            while(rest>0){
                int n=slot(item);
                if(n<0){close();due=tick+3;return lack("refresh "+item);}
                int src=(n<9?36+n:n)+(crafting()?1:0);
                int take=Math.min(rest,p.inventory.getItem(n).getCount());
                click(src,0,PICKUP);
                for(int j=0;j<take;j++)click(grid,1,PICKUP);
                if(!p.inventory.getCarried().isEmpty())click(src,0,PICKUP);
                rest-=take;
            }
        }
        pending=result;filled=tick;due=tick+1;
        return false;
    }
}
