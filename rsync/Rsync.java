package rsync;
import java.nio.file.*;
import java.util.*;

public class Rsync {
    public static void main(String[] args) {
        if (args == null || args.length == 0) {
            printHelp();
            return;
        }

        List<String> argList = Arrays.asList(args);
        if (argList.contains("-h") || argList.contains("--help")) {
            printHelp();
            return;
        }

        SyncOptions options = SyncOptions.fromArgs(argList);
        List<String> paths = new ArrayList<>();
        for (String a : argList) {
            if (!a.startsWith("-")) {
                paths.add(a);
            }
        }

        if (paths.size() != 2) {
            System.err.println("Error: require <source> and <destination> paths.");
            printHelp();
            System.exit(2);
            return;
        }

        Path source = Paths.get(paths.get(0));
        Path destination = Paths.get(paths.get(1));

        try {
            SyncReport report = Synchronizer.sync(source, destination, options);
            if (options.verbose) {
                System.out.println(report.toMultilineString());
            }
            if (report.hasFailures()) {
                System.exit(1);
            }
        } catch (Exception e) {
            System.err.println("\u001B[31mSync failed: " + e.getMessage() + "\u001B[0m");
            System.exit(1);
        }
	}
    private static void printHelp() {
        System.out.println("rsync-java: synchronize local files and local directories");
        System.out.println("Usage: rsync [options] <source> <destination>");
        System.out.println("Options:");
        System.out.println("  -n, --dry-run        Show what would be done without making changes");
        System.out.println("  -q, --quiet          Suppress output (non-verbose)");
        System.out.println("  -del, --delete       Delete extraneous files from dest");
        System.out.println("  -L, --copy-links     Dereference symlinks (default: preserve symlinks)");
        System.out.println("  --checksum           Skip based on checksum, not mod-time & size");
		System.out.println("  --exclude=PATTERN    Exclude files matching glob pattern (repeatable)");
		System.out.println("  --exclude PATTERN    Alternate form of exclude");
		System.out.println();
		System.out.println("Examples:");
		System.out.println("  rsync . ./out --delete");
		System.out.println("  rsync src/ build/ --exclude=*.tmp --exclude jpm_dependencies/**");
		System.out.println("  rsync . ./backup -n --checksum --exclude .git/**");
        System.out.println("  rsync -h, --help           Show this help");
    }
}