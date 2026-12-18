import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.stream.*;
import javax.tools.*;

/** Offline build against libraries from an existing Paper installation. */
public class LocalBuild {
    static List<Path> files(Path dir, String pattern) throws IOException {
        try (var paths = Files.walk(dir)) {
            return paths.filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().matches(pattern)).sorted().toList();
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Supply the Paper server folder");
        Path server = Path.of(args[0]);
        var deps = new ArrayList<>(files(server.resolve("libraries"),
            "(paper-api|bungeecord-chat|adventure|guava|joml|jspecify|examination|annotations|snakeyaml|gson|slf4j-api)-.*[.]jar"));
        try (var plugins = Files.list(server.resolve("plugins"))) {
            plugins.filter(p -> p.getFileName().toString().matches("world(edit|guard)-bukkit-.*[.]jar")).forEach(deps::add);
        }
        Path output = Files.createDirectories(Path.of("target"));
        Path classes = Files.createTempDirectory(output, "compiled-");
        Path resources = Path.of("src/main/resources");
        var sources = new ArrayList<>(files(Path.of("src/main/java"), ".*[.]java"));
        sources.addAll(files(Path.of("src/test/java"), ".*[.]java"));
        String cp = deps.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("Use a full JDK 21");
        var manager = compiler.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8);
        var opts = List.of("--release", "21", "-proc:none", "-classpath", cp, "-d", classes.toString());
        if (!compiler.getTask(null, manager, null, opts, null, manager.getJavaFileObjectsFromPaths(sources)).call())
            throw new IllegalStateException("Compilation failed");
        manager.flush();
        String java = ProcessHandle.current().info().command().orElseThrow();
        if (new ProcessBuilder(java, "-cp", classes + File.pathSeparator + cp, "rustfall.GameplayChecks")
                .inheritIO().start().waitFor() != 0) throw new IllegalStateException("Gameplay checks failed");

        String version = Files.readAllLines(resources.resolve("plugin.yml")).stream()
            .filter(s -> s.startsWith("version: ")).findFirst().orElseThrow().substring(9).trim();
        if (!version.matches("[a-zA-Z0-9._-]+")) throw new IllegalArgumentException("Invalid plugin version");
        Path artifact = output.resolve("RustfallCore-" + version + "-local.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(artifact))) {
            for (Path root : List.of(classes, resources)) {
                for (Path file : files(root, ".*")) {
                    String name = root.relativize(file).toString().replace('\\', '/');
                    if (name.matches("rustfall/GameplayChecks(\\$.*)?[.]class")) continue;
                    jar.putNextEntry(new JarEntry(name));
                    Files.copy(file, jar);
                    jar.closeEntry();
                }
            }
        }
        System.out.println("Built " + artifact);
    }
}
