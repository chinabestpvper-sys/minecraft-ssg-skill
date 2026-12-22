package tas;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** One newly created world only. Never look for other worlds to clean up. */
record FailedSave(Path path, String session, int attempt, Object key) {
    private static final String MARK = ".ssg-attempt";

    static FailedSave claim(Path path, String session, int attempt) throws IOException {
        FailedSave save = new FailedSave(path, session, attempt, attrs(path).fileKey());
        Files.writeString(path.resolve(MARK), save.tag(), StandardOpenOption.CREATE_NEW);
        return save;
    }

    private static BasicFileAttributes attrs(Path p) throws IOException {
        return Files.readAttributes(p, BasicFileAttributes.class, NOFOLLOW_LINKS);
    }

    private String tag() { return session + "/" + attempt + "/" + path.getFileName(); }

    boolean matches(Path root, String name, String token, int number) throws IOException {
        if (!session.equals(token) || number != attempt || !name.matches("Run-[0-9]+") ||
                !root.resolve(name).equals(path) || !path.toRealPath().equals(path)) return false;
        var dir = attrs(path);
        if (!dir.isDirectory() || dir.isOther() || dir.isSymbolicLink() ||
                (key != null && !key.equals(dir.fileKey()))) return false;
        var marker = path.resolve(MARK);
        return Files.isRegularFile(marker, NOFOLLOW_LINKS) && Files.size(marker) < 128 &&
                Files.readString(marker).equals(tag());
    }

    boolean remove(LevelStorageSource saves) throws IOException {
        Path root = saves.getBaseDir().toAbsolutePath().normalize();
        if (!root.equals(PclRun.dir.resolve("saves")) ||
                !Files.isRegularFile(path.resolve("session.lock"), NOFOLLOW_LINKS) ||
                !matches(root, T.world, PclRun.session, PclRun.attempt)) return false;
        // Acquire the game's session lock after the integrated server has stopped.
        try (var world = saves.createAccess(T.world)) {
            if (!path.equals(world.getLevelPath(LevelResource.ROOT).toAbsolutePath().normalize()) ||
                    !matches(root, T.world, PclRun.session, PclRun.attempt)) return false;
            try (var paths = Files.walk(path)) {
                for (var it = paths.iterator(); it.hasNext();) {
                    var a = attrs(it.next());
                    if (a.isOther() || a.isSymbolicLink()) return false;
                }
            }
            if (PclRun.stopped() || Live.protectedRun()) return false;
            world.deleteLevel();
        }
        return Files.notExists(path, NOFOLLOW_LINKS);
    }
}
