package rsync;
import java.util.*;

public class SyncOptions {
    public final boolean dryRun;
    public final boolean verbose;
    public final boolean deleteExtraneous;
    public final boolean checksum;
    public final boolean copyLinks; // true = dereference symlinks, false = preserve symlinks (default)
    public final List<String> excludePatterns;

    public SyncOptions(boolean dryRun, boolean verbose, boolean deleteExtraneous, boolean checksum, boolean copyLinks, List<String> excludePatterns) {
        this.dryRun = dryRun;
        this.verbose = verbose;
        this.deleteExtraneous = deleteExtraneous;
        this.checksum = checksum;
        this.copyLinks = copyLinks;
        this.excludePatterns = excludePatterns == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(excludePatterns));
    }

    public static SyncOptions fromArgs(List<String> args) {
        boolean dryRun = false;
        boolean verbose = true;
        boolean deleteExtraneous = false;
        boolean checksum = false;
        boolean copyLinks = false; // default: preserve symlinks
        List<String> excludePatterns = new ArrayList<>();

        for (int i = 0; i < args.size(); i++) {
            String a = args.get(i);
            switch (a) {
                case "-n":
                case "--dry-run":
                    dryRun = true;
                    break;
                case "-q":
                case "--quiet":
                    verbose = false;
                    break;
                case "-del":
                case "--delete":
                    deleteExtraneous = true;
                    break;
                case "-L":
                case "--copy-links":
                    copyLinks = true;
                    break;
                case "--checksum":
                    checksum = true;
                    break;
                default:
                    if (a.startsWith("--exclude=")) {
                        String pat = a.substring("--exclude=".length());
                        if (!pat.isEmpty()) excludePatterns.add(pat);
                    } else if (a.equals("--exclude") && i + 1 < args.size()) {
                        String pat = args.get(++i);
                        if (!pat.startsWith("-")) excludePatterns.add(pat);
                    }
                    break;
            }
        }

        return new SyncOptions(dryRun, verbose, deleteExtraneous, checksum, copyLinks, excludePatterns);
    }
}

