package tas;

import net.minecraft.client.MouseHandler;
import net.minecraft.world.phys.HitResult;

public final class AutoMouse {
    public static boolean holding(MouseHandler mouse) {
        if (mouse.isMouseGrabbed()) return true;
        var c = T.c;
        return T.active && T.digging && !T.stop && !Live.manual && c != null &&
            c.screen == null && !c.isPaused() && c.options.keyAttack.isDown() &&
            c.hitResult != null && c.hitResult.getType() == HitResult.Type.BLOCK;
    }
}
