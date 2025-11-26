package rsync;
import java.util.*;

public class SyncReport {
    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_BLUE = "\u001B[34m";

    public static class Entry {
        public final String action;
        public final String path;
        public final String detail;
        public final boolean success;

        public Entry(String action, String path, String detail, boolean success) {
            this.action = action;
            this.path = path;
            this.detail = detail;
            this.success = success;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public void add(String action, String path, String detail, boolean success) {
        entries.add(new Entry(action, path, detail, success));
    }

    public boolean hasFailures() {
        for (Entry e : entries) {
            if (!e.success) return true;
        }
        return false;
    }

    public String toMultilineString() {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            String status = e.success ? ANSI_GREEN + "[OK]" + ANSI_RESET : ANSI_RED + "[ERR]" + ANSI_RESET;
            sb.append(status).append(" ");

            // Action in yellow
            if (e.action != null && !e.action.isEmpty()) {
                sb.append(ANSI_YELLOW).append(e.action).append(ANSI_RESET).append(" ");
            }

            // Path plain
            sb.append(e.path);

            // Detail (after arrow) in blue
            if (e.detail != null && !e.detail.isEmpty()) {
                sb.append(" -> ")
                  .append(ANSI_BLUE)
                  .append(e.detail)
                  .append(ANSI_RESET);
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}

