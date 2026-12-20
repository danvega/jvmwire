package dev.jvmwire.web;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.core.io.ClassPathResource;

/** Give each revision a distinct browser cache key, computed once from the packaged files. */
public final class Assets {
    public static final String SCRIPT = versioned("/js/jvmwire.js");
    public static final String STYLES = versioned("/css/jvmwire.css");
    public static final String EDITIONS = versioned("/css/editions.css");

    private Assets() {}

    private static String versioned(String path) {
        try {
            byte[] content = new ClassPathResource("static" + path).getContentAsByteArray();
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
            return path + "?v=" + HexFormat.of().formatHex(hash, 0, 8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read static asset " + path, e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
