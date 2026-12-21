package tas;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL11.*;

public final class LiveView {
    static boolean configured, reloaded;
    static int last=-1;
    static long poll;
    static boolean update(Minecraft mc){
        if(mc.getOverlay()!=null){last=-1;return true;}
        boolean between=mc.screen instanceof TitleScreen || mc.screen instanceof PauseScreen;
        if(!configured && (between||mc.level!=null)){
            configured=true;
            var w=mc.getWindow();
            mc.getEntityRenderDispatcher().setRenderHitBoxes(false);
            mc.options.enableVsync=false;
            mc.options.framerateLimit=120;
            w.setFramerateLimit(120);
            w.updateVsync(false);
            mc.options.save();
        }
        if(between && mc.options.mipmapLevels<4 && !reloaded){
            reloaded=true;
            mc.options.mipmapLevels=4;
            mc.updateMaxMipLevel(4);
            mc.options.save();
            last=-1;
            mc.delayTextureReload();
            return false;
        }
        long now=System.nanoTime();
        if(!configured || (last!=-1 && poll>now))return true;
        poll=now+1_000_000_000L;
        if(T.active && !Live.manual && mc.level!=null){
            var ft=mc.getFrameTimer();
            long[] frames=ft.getLog();
            long total=0, worst=0;int count=0,late=0,stalls=0;
            for(int i=1;i<=frames.length && total<950000000L;i++){
                long ns=frames[Math.floorMod(ft.getLogEnd()-i,frames.length)];
                if(ns<1)continue;
                total+=ns;worst=Math.max(worst,ns);count++;
                if(ns>17_000_000L)late++;
                if(ns>33_400_000L)stalls++;
            }
            if(total>0)T.log("FRAMES fps="+Math.round(count*1e9/total)+" longestMs="+(worst/1000000L)+" over17="+late+" over33="+stalls+" active="+mc.isWindowActive()+" vsync="+mc.options.enableVsync+" cap="+mc.options.framerateLimit);
        }
        var tex=mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
        if(tex==null || tex.getId()==last)return true;
        var caps=GL.getCapabilities();
        if(caps.GL_EXT_texture_filter_anisotropic||caps.GL_ARB_texture_filter_anisotropic){
            int before=glGetInteger(GL_TEXTURE_BINDING_2D);
            try{
                glBindTexture(GL_TEXTURE_2D,tex.getId());
                glTexParameterf(GL_TEXTURE_2D,0x84FE,Math.min(8f,glGetFloat(0x84FF)));
                System.out.println("LIVE filtering mip="+glGetTexParameteri(GL_TEXTURE_2D,0x813D)+" AF="+glGetTexParameterf(GL_TEXTURE_2D,0x84FE));
            }finally{glBindTexture(GL_TEXTURE_2D,before);}
        }
        last=tex.getId();
        return true;
    }
}
