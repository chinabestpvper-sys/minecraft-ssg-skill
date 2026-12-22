package tas;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.DataPackConfig;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

/** File commands in this dedicated, version-isolated profile only. */
final class PclRun {
    static final String PROFILE = "1.16.1-SSG";
    static final String PACK = "SSG-barter.zip";
    static PrintStream journal = System.out;
    static FileChannel channel;
    static FileLock lock;
    static Path dir;
    static boolean initialized;
    static volatile String mode = "natural";
    static int attempts, attempt, next, removed;
    static boolean clean;
    static volatile boolean realtime;
    static String cleanup = "none";
    static FailedSave owned;
    static String session = "";
    static long lastWrite;
    static String lastState = "";

    static boolean bind(Minecraft c) throws IOException {
        if (initialized) return lock != null;
        initialized = true;
        Path root = c.gameDirectory.toPath().toAbsolutePath().normalize();
        if (!PROFILE.equals(root.getFileName().toString()) || Files.isSymbolicLink(root)) return false;
        Path marker = root.resolve(".ssg-profile");
        if (!Files.isRegularFile(marker) || !Files.readString(marker).trim().equals("minecraft-ssg/v1")) return false;
        channel = FileChannel.open(root.resolve(".ssg.lock"), CREATE, WRITE);
        lock = channel.tryLock();
        if (lock == null) return false;
        dir = root;
        journal = new PrintStream(new BufferedOutputStream(
            Files.newOutputStream(dir.resolve("speedrun.log"), CREATE, APPEND)), true, StandardCharsets.UTF_8);
        return true;
    }

    static boolean accept() throws IOException {
        var request = dir.resolve("run.request");
        if (!Files.isRegularFile(request, LinkOption.NOFOLLOW_LINKS)) return false;
        var consumed = dir.resolve("last.request");
        Files.move(request, consumed, REPLACE_EXISTING);
        if (Files.size(consumed) > 128) throw new IOException("Bad request length");
        String[] a = Files.readString(consumed).trim().split(" ");
        if ((a.length < 4 || a.length > 6) || (a.length == 6 && (!a[5].equals("realtime") || !a[1].equals("demo"))) || (a.length >= 5 && !a[4].matches("clean|keep"))
                || !a[0].matches("[a-f0-9]{32}") || !a[1].matches("demo|natural")
                || !a[2].matches("[1-9][0-9]?|100") || !a[3].matches("[0-9]{10,12}"))
            throw new IOException("Invalid run request");
        // Old requests did not authorize cleanup.
        realtime = a.length == 6;
        clean = a.length >= 5 && a[4].equals("clean");
        session = a[0];
        mode = a[1];
        attempts = Integer.parseInt(a[2]);
        attempt = 0;
        long age = System.currentTimeMillis()/1000 - Long.parseLong(a[3]);
        if (age < -10 || age > 600 || stopped()) {
            publish("stopped", "request expired or cancelled");
            return false;
        }
        return true;
    }

    static boolean stopped() {
        return Files.exists(dir.resolve("stop-" + session));
    }

    static String newName() {
        String name;
        do { name = "Run-" + (++next); }
        while (Files.exists(dir.resolve("saves").resolve(name), LinkOption.NOFOLLOW_LINKS));
        attempt++;
        cleanup = "none";
        owned = null;
        return name;
    }

    static DataPackConfig prepareWorld() throws IOException {
        var saves = dir.resolve("saves");
        if (Files.isSymbolicLink(saves) || !T.world.matches("Run-[0-9]+"))
            throw new IOException("Invalid world location");
        Files.createDirectories(saves);
        var world = Files.createDirectory(saves.resolve(T.world));
        if (clean) owned = FailedSave.claim(world, session, attempt);
        if (!mode.equals("demo")) return new DataPackConfig(List.of("vanilla"), List.of());
        byte[] data = Files.readAllBytes(dir.resolve(PACK));
        if (!java.util.Arrays.equals(java.util.HexFormat.of().parseHex(BuildInfo.PACK_HASH), digest(data)))
            throw new IOException("Rebuild the demo barter pack");
        Files.write(Files.createDirectory(world.resolve("datapacks")).resolve(PACK), data, CREATE_NEW);
        T.log("DEMO pearls and string each 200/783, preset opening flight");
        return new DataPackConfig(List.of("vanilla","file/" + PACK), List.of());
    }

    private static byte[] digest(byte[] data) {
        try { return java.security.MessageDigest.getInstance("SHA-256").digest(data); }
        catch (java.security.NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static void publish(String state, String reason) throws IOException {
        long now = System.currentTimeMillis();
        if (lastState.equals(state) && now - lastWrite < 500 && reason.isEmpty()) return;
        JsonObject out = new JsonObject();
        out.addProperty("state", state);
        out.addProperty("updated_ms", now);
        out.addProperty("session", session);
        out.addProperty("mode", mode);
        out.addProperty("realtime", realtime);
        out.addProperty("attempt", attempt);
        out.addProperty("limit", attempts);
        out.addProperty("world", T.world);
        out.addProperty("cleanup", cleanup);
        out.addProperty("deleted_failed", removed);
        out.addProperty("tick", T.tick);
        out.addProperty("elapsed", Math.round(T.sec()*1000)/1000.0);
        out.addProperty("stage", T.tick == 0 ? "loading" : T.credits ? "credits" : T.scene == 3 ?
            "end-" + End.step : T.scene == 2 ? "stronghold" : T.scene == 1 ? "nether" : "opening");
        out.addProperty("rocket", End.proof != 0);
        out.addProperty("credits", T.credits);
        out.addProperty("dragon_death_observed", Flight.won);
        if (T.p != null) {
            out.addProperty("hp", T.p.getHealth());
            out.addProperty("x", T.x);
            out.addProperty("y", T.y);
            out.addProperty("z", T.z);
        }
        out.addProperty("reason", reason);
        var tmp = dir.resolve("status.tmp");
        var path = dir.resolve("status.json");
        Files.writeString(tmp, out.toString());
        // A Windows reader may briefly hold the old status file without delete sharing.
        for (int i=0;;i++) {
            try {
                try { Files.move(tmp, path, ATOMIC_MOVE, REPLACE_EXISTING); }
                catch (AtomicMoveNotSupportedException e) { Files.move(tmp, path, REPLACE_EXISTING); }
                break;
            } catch (FileSystemException e) {
                if (i>=2 && !Live.manual) return; // refresh on the next update
                if (i>=20) throw e;
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
            }
        }
        lastWrite = now;
        lastState = state;
    }
}
