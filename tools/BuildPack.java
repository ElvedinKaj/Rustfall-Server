import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Merge the hand-edited pack with the matching BetterModel export. */
public class BuildPack {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Supply BetterModel/build.zip");
        Path root = Path.of("resource-pack");
        Path out = Files.createDirectories(Path.of("target")).resolve("Rustfall-Assets.zip");
        if (out.toAbsolutePath().normalize().equals(Path.of(args[0]).toAbsolutePath().normalize()))
            throw new IllegalArgumentException("Input and output must differ");
        var entries = new TreeMap<String, Input>();
        try (var models = new ZipFile(args[0]); var paths = Files.walk(root)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                String name = root.relativize(file).toString().replace('\\', '/');
                if (!name.matches("pack[.](mcmeta|png)|[a-zA-Z0-9.-]+[.]txt|assets/(minecraft|rustfall)/[a-z0-9_./-]+"))
                    throw new IOException("Unexpected asset: " + name);
                entries.put(name, () -> Files.newInputStream(file));
            }
            for (var entry : Collections.list(models.entries())) {
                String name = entry.getName();
                if (entry.isDirectory() || name.equals("pack.mcmeta") || name.equals("pack.png")) continue;
                if (!name.matches("(assets/bettermodel|bettermodel_(modern|legacy)/assets)/[a-z0-9_./-]+") ||
                    name.contains("..") || entries.putIfAbsent(name, () -> models.getInputStream(entry)) != null)
                    throw new IOException("Unexpected or duplicate generated asset: " + name);
            }
            for (String prefix : List.of("pack.mcmeta", "assets/rustfall/", "assets/bettermodel/", "bettermodel_modern/", "bettermodel_legacy/"))
                if (entries.keySet().stream().noneMatch(n -> n.startsWith(prefix)))
                    throw new IOException("Missing " + prefix);
            try (var zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(out)))) {
                for (var item : entries.entrySet()) {
                    var entry = new ZipEntry(item.getKey());
                    entry.setTimeLocal(java.time.LocalDateTime.of(2000,1,1,0,0));
                    zip.putNextEntry(entry);
                    try (var input = item.getValue().open()) { input.transferTo(zip); }
                    zip.closeEntry();
                }
            }
        }
        var hash = MessageDigest.getInstance("SHA-1");
        try (var in = new DigestInputStream(Files.newInputStream(out), hash)) {
            in.transferTo(OutputStream.nullOutputStream());
        }
        System.out.println(out + " (" + entries.size() + " files)");
        System.out.println("resource-pack-sha1=" + HexFormat.of().formatHex(hash.digest()));
    }

    interface Input { InputStream open() throws IOException; }
}
