package rsync;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.zip.Adler32;
import java.util.zip.CheckedInputStream;

public class Checksums {
    public static String sha1(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) {
                md.update(buf, 0, r);
            }
            return toHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-1 not available", e);
        }
    }

    public static long adler32(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             CheckedInputStream cin = new CheckedInputStream(in, new Adler32())) {
            byte[] buf = new byte[8192];
            while (cin.read(buf) != -1) {
                // consume
            }
            return cin.getChecksum().getValue();
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}

