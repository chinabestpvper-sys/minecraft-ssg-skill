import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import net.fabricmc.loader.impl.lib.tinyremapper.IMappingProvider;
import net.fabricmc.loader.impl.lib.tinyremapper.TinyRemapper;

/** Build-only adapter for the TinyRemapper bundled in Fabric Loader 0.16.14. */
public final class MapGame {
    private static IMappingProvider mappings(Path table) throws IOException {
        var rows = Files.readAllLines(table);
        return out -> {
            for (String row : rows) {
                String[] f = row.split(" ");
                if (f[0].equals("C")) {
                    out.acceptClass(f[1], f[2]);
                    continue;
                }
                var member = new IMappingProvider.Member(f[1], f[2], f[3]);
                switch (f[0]) {
                    case "M" -> out.acceptMethod(member, f[4]);
                    case "F" -> out.acceptField(member, f[4]);
                    default -> throw new IllegalArgumentException("Unknown mapping row");
                }
            }
        };
    }

    public static void main(String[] args) throws IOException {
        Path input = Path.of(args[1]);
        TinyRemapper remapper = TinyRemapper.newRemapper((level, msg) -> System.err.println(msg))
                .withMappings(mappings(Path.of(args[0]))).build();
        try (JarFile source = new JarFile(input.toFile());
             JarOutputStream out = new JarOutputStream(Files.newOutputStream(Path.of(args[2])))) {
            remapper.readInputsAsync(null, input).join();
            remapper.apply((name, bytes) -> {
                synchronized (out) {
                    try {
                        out.putNextEntry(new JarEntry(name + ".class"));
                        out.write(bytes);
                        out.closeEntry();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            });
            // Signatures describe the unmodified archive and cannot be copied.
            var entries = source.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.endsWith(".class") || name.startsWith("META-INF/")) continue;
                out.putNextEntry(new JarEntry(name));
                try (var data = source.getInputStream(entry)) {
                    data.transferTo(out);
                }
                out.closeEntry();
            }
        } finally {
            remapper.finish();
        }
    }
}
