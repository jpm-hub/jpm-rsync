package rsync;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public class Synchronizer {
    public static SyncReport sync(Path source, Path destination, SyncOptions options) throws IOException {
        SyncReport report = new SyncReport();

        if (!Files.exists(source)) {
            throw new IOException("Source does not exist: " + source);
        }
        Path normSource = source.toAbsolutePath().normalize();
        Path normDest = destination.toAbsolutePath().normalize();
        if (Files.isRegularFile(source)) {
            Path destFile = destination;
            if (Files.isDirectory(destination)) {
                destFile = destination.resolve(source.getFileName());
            }
            ensureParentDirectory(destFile, options, report);
            copyIfNeeded(source, destFile, options, report);
            return report;
        }

        // Source is directory
        if (!Files.exists(destination)) {
            if (!options.dryRun) Files.createDirectories(destination);
            report.add("mkdir", destination.toString(), "", true);
        }

        Map<Path, Path> sourceFiles = new HashMap<>();
        final Path excludedRootInsideSource = normDest.startsWith(normSource) ? normDest : null;
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path abs = dir.toAbsolutePath().normalize();
                if (excludedRootInsideSource != null && abs.startsWith(excludedRootInsideSource)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Path rel = source.relativize(dir);
                if (isExcluded(rel, options)) return FileVisitResult.SKIP_SUBTREE;
                Path destDir = destination.resolve(rel);
                if (!Files.exists(destDir)) {
                    if (!options.dryRun) Files.createDirectories(destDir);
                    report.add("mkdir", destDir.toString(), "", true);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path rel = source.relativize(file);
                if (isExcluded(rel, options)) return FileVisitResult.CONTINUE;
                Path abs = file.toAbsolutePath().normalize();
                if (excludedRootInsideSource != null && abs.startsWith(excludedRootInsideSource)) {
                    return FileVisitResult.CONTINUE;
                }
                sourceFiles.put(rel, file);
                Path destFile = destination.resolve(rel);
                ensureParentDirectory(destFile, options, report);
                copyIfNeeded(file, destFile, options, report);
                return FileVisitResult.CONTINUE;
            }
        });

        if (options.deleteExtraneous) {
            // Walk destination and delete anything not present in sourceFiles
            List<Path> toDelete = new ArrayList<>();
            Files.walkFileTree(destination, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path rel = destination.relativize(file);
                    if (isExcluded(rel, options)) return FileVisitResult.CONTINUE;
                    if (!sourceFiles.containsKey(rel)) {
                        toDelete.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Path rel = destination.relativize(dir);
                    if (!rel.toString().isEmpty() && !Files.exists(source.resolve(rel)) && !isExcluded(rel, options)) {
                        toDelete.add(dir);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });

            // Delete files first, then directories bottom-up
            toDelete.sort((a, b) -> b.getNameCount() - a.getNameCount());
            for (Path p : toDelete) {
                if (!options.dryRun) Files.deleteIfExists(p);
                report.add("delete", p.toString(), "", true);
            }
        }

        return report;
    }

    private static boolean isExcluded(Path relativePath, SyncOptions options) {
        if (options.excludePatterns == null || options.excludePatterns.isEmpty()) return false;
        String rel = relativePath.toString().replace('\\', '/');
        for (String pat : options.excludePatterns) {
            String norm = pat.replace('\\', '/');
            // simple glob using java PathMatcher
            PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + norm);
            // Try match on path segments; use a synthetic path
            if (matcher.matches(Paths.get(rel))) return true;
            // Also try with leading "./" compatibility
            if (matcher.matches(Paths.get("./" + rel))) return true;
        }
        return false;
    }

    private static void copyIfNeeded(Path source, Path dest, SyncOptions options, SyncReport report) throws IOException {
        boolean shouldCopy = false;
        String reason = "";
        String detail = "";
        boolean isSymlink = Files.isSymbolicLink(source);

        if (isSymlink && !options.copyLinks) {
            // Preserve symlink: compare symlink targets
            if (!Files.exists(dest) || !Files.isSymbolicLink(dest)) {
                shouldCopy = true;
                reason = "new";
            } else {
                Path sourceTarget = Files.readSymbolicLink(source);
                Path destTarget = Files.readSymbolicLink(dest);
                if (!sourceTarget.equals(destTarget)) {
                    shouldCopy = true;
                    reason = "";
                    detail = "target";
                }
            }

            if (shouldCopy && !options.dryRun) {
                Files.createDirectories(dest.getParent());
                if (Files.exists(dest)) {
                    Files.delete(dest);
                }
                Path sourceTarget = Files.readSymbolicLink(source);
                // Preserve symlink target as-is (absolute stays absolute, relative stays relative)
                Files.createSymbolicLink(dest, sourceTarget);
            }
        } else {
            // Regular file or dereference symlink
            Path actualSource = isSymlink && options.copyLinks ? source.toRealPath() : source;
            if (!Files.exists(dest)) {
                shouldCopy = true;
                reason = "new";
            } else {
                BasicFileAttributes s = Files.readAttributes(actualSource, BasicFileAttributes.class);
                BasicFileAttributes d = Files.readAttributes(dest, BasicFileAttributes.class);
                if (options.checksum) {
                    String ss = Checksums.sha1(actualSource);
                    String sd = Checksums.sha1(dest);
                    if (!ss.equals(sd)) {
                        shouldCopy = true;
                        reason = "";
                        detail = "checksum";
                    }
                } else {
                    if (s.size() != d.size() || s.lastModifiedTime().toMillis() > d.lastModifiedTime().toMillis()) {
                        shouldCopy = true;
                        reason = "was changed";
                        if (s.size() != d.size()) {
                            detail = s.size() + "B->" + d.size() + "B";
                        } else {
                            // time-based change: do not print time detail
                            detail = "";
                        }
                    }
                }
            }

            if (shouldCopy && !options.dryRun) {
                Files.createDirectories(dest.getParent());
                Files.copy(actualSource, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            }
        }

        if (shouldCopy) {
            String combinedDetail = (detail != null && !detail.isEmpty()) ? detail : ((reason != null && !reason.isEmpty()) ? reason : "");
            report.add("copy", dest.toString(), combinedDetail, true);
        } else if (options.verbose) {
            report.add("skip", dest.toString(), "up-to-date", true);
        }
    }

    private static void ensureParentDirectory(Path p, SyncOptions options, SyncReport report) throws IOException {
        Path parent = p.getParent();
        if (parent != null && !Files.exists(parent)) {
            if (!options.dryRun) Files.createDirectories(parent);
            report.add("mkdir", parent.toString(), "", true);
        }
    }
}

