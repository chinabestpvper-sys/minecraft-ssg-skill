package tas;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.storage.LevelResource;
import static org.lwjgl.glfw.GLFW.*;

/** Runs exclusively in a fresh world owned by the local controller. */
public final class Live {
    static volatile boolean manual = true;
    static boolean started;
    static long pauseStart, ready, poll;
    static String failure = "";
    static final Map<Field,Object> defaults = new LinkedHashMap<>();

    static void remember() throws Exception {
        // Driver resets all four early route stages at tick 1.
        for (Class<?> type : new Class<?>[]{T.class, End.class, Flight.class}) {
            for (Field f : type.getDeclaredFields()) {
                int m = f.getModifiers();
                if (!Modifier.isStatic(m) || Modifier.isFinal(m) || f.isSynthetic()) continue;
                if (type == T.class && (f.getName().equals("c") || f.getName().equals("world"))) continue;
                f.setAccessible(true);
                defaults.put(f, f.get(null));
            }
        }
    }

    public static void mouseTurn(LocalPlayer player, double dx, double dy) {
        if (manual || !T.active || T.c.screen != null) player.turn(dx,dy);
    }

    static void finish(String state, String reason) {
        manual = true;
        T.active = T.digging = T.interpolate = false;
        KeyMapping.releaseAll();
        Minecraft c = T.c;
        c.options.pauseOnLostFocus = true;
        c.options.thirdPersonView = 0;
        T.log("LIVE " + state + " " + reason);
        try { if (PclRun.dir != null) PclRun.publish(state, reason); }
        catch (Exception e) { e.printStackTrace(PclRun.journal); }
        if (c.player != null && c.screen == null && c.getSingleplayerServer() != null) c.pauseGame(false);
    }

    static void failed(String reason) {
        failure = reason;
        T.active = false;
        KeyMapping.releaseAll();
    }

    static boolean protectedRun() {
        var dragon = Flight.observed;
        if (dragon != null && (dragon.dragonDeathTime > 0 || dragon.getHealth() <= 1 ||
                dragon.getPhaseManager().getCurrentPhase() instanceof
                    net.minecraft.world.entity.boss.enderdragon.phases.DragonDeathPhase)) Flight.won = true;
        return Flight.won || End.proof > 0 || T.credits || T.c.screen instanceof WinScreen;
    }

    static boolean stopped(long h) {
        return glfwWindowShouldClose(h) || glfwGetKey(h, GLFW_KEY_F8) == GLFW_PRESS || PclRun.stopped();
    }

    static void restart(Minecraft c) throws Exception {
        KeyMapping.releaseAll();
        c.options.thirdPersonView = 0;
        var server = c.getSingleplayerServer();
        var owned = PclRun.owned;
        boolean last = PclRun.attempt >= PclRun.attempts;
        if (protectedRun() || server == null || server.isPublished() || c.level == null ||
                !T.world.equals(server.getWorldData().getLevelName())) {
            finish("failed", failure); return;
        }
        if (last && !PclRun.clean) { finish("failed", failure); return; }
        boolean eligible = PclRun.clean && owned != null && owned.path().equals(
            server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
        c.level.disconnect();
        c.clearLevel();
        c.setScreen(new TitleScreen());
        if (stopped(c.getWindow().getWindow())) { finish("stopped", "player or CLI"); return; }
        if (protectedRun()) { finish("failed", failure); return; }
        PclRun.cleanup = "kept";
        if (eligible && server.isShutdown()) {
            try {
                if (owned.remove(c.getLevelSource())) {
                    PclRun.cleanup = "deleted";
                    PclRun.removed++;
                }
            } catch (Exception ex) {
                PclRun.cleanup = "error";
                T.log("Cleanup error " + ex);
            }
        }
        T.log("Failed save " + T.world + " " + PclRun.cleanup);
        if (last) { finish("failed", failure); return; }
        Course.reset();
        for (var e : defaults.entrySet()) e.getKey().set(null, e.getValue());
        T.world = PclRun.newName();
        ready = System.nanoTime() + 750_000_000L;
        T.log("LIVE fresh world " + T.world);
    }

    static boolean tick(Minecraft c) throws Exception {
        if (!PclRun.bind(c)) return false;
        long now = System.nanoTime();
        if (manual) {
            if (started || now < poll || !(c.screen instanceof TitleScreen) ||
                    c.level != null || c.getOverlay() != null) return false;
            poll = now + 500_000_000L;
            if (!PclRun.accept()) return false;
            started = true;
            remember();
            T.world = PclRun.newName();
            ready = now + 4_000_000_000L;
            manual = false;
            c.options.pauseOnLostFocus = true;
        }
        long h = c.getWindow().getWindow();
        if (stopped(h)) {
            finish("stopped", "player or CLI"); return false;
        }
        if (!T.opened && !(c.screen instanceof TitleScreen)) {
            finish("stopped","left title screen"); return false;
        }
        var server = c.getSingleplayerServer();
        if ((server != null && (server.isPublished() || !T.world.equals(server.getWorldData().getLevelName()))) ||
                (c.level != null && server == null) || (T.opened && c.screen instanceof TitleScreen && c.level == null)) {
            finish("stopped","outside the selected single-player world"); return false;
        }
        if (!c.isWindowActive() || c.screen instanceof PauseScreen ||
                (c.isPaused() && !(c.screen instanceof WinScreen))) {
            if (pauseStart == 0) {
                pauseStart = now;
                KeyMapping.releaseAll();
                T.digging = false;
            }
            PclRun.publish("paused", "");
            return false;
        }
        if (pauseStart != 0) {
            if (T.start > 0) T.start += now - pauseStart;
            if (!T.opened) ready += now - pauseStart;
            pauseStart = 0;
        }
        if (T.stop) {
            if (protectedRun()) { finish("failed", failure); return false; }
            PclRun.publish("retrying", failure);
            if (++T.delay >= 18) restart(c);
            return false;
        }
        if (!LiveView.update(c)) return false;
        if (!T.opened) {
            PclRun.publish("countdown", "");
            if (c.getOverlay() != null || now < ready) {
                glfwSetWindowTitle(h,"我的世界速通Skill | " + PclRun.mode + " | " +
                    Math.max(0, 1 + (ready-now)/1_000_000_000L) + " 秒后开始 | F8 接手");
                return false;
            }
            glfwSetWindowTitle(h,"我的世界速通Skill | " + PclRun.mode + " | Esc 暂停 | F8 接手");
        } else {
            PclRun.publish(T.tick == 0 ? "loading" : "running", "");
        }
        return true;
    }
}
