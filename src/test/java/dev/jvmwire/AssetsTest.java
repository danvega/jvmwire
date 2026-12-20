package dev.jvmwire;

import dev.jvmwire.web.Assets;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetsTest {
    @Test
    void layoutUsesTheCurrentScriptAndStylesInsteadOfUnversionedCacheEntries()
            throws IOException, NoSuchAlgorithmException {
        String layout = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/jte/layout/page.jte"));
        assertTrue(layout.contains("src=\"${Assets.SCRIPT}\""));
        assertTrue(layout.contains("href=\"${Assets.STYLES}\""));
        assertTrue(layout.contains("href=\"${Assets.EDITIONS}\""));
        checkVersion("/js/jvmwire.js", Assets.SCRIPT);
        checkVersion("/css/jvmwire.css", Assets.STYLES);
        checkVersion("/css/editions.css", Assets.EDITIONS);
    }

    private void checkVersion(String path, String url) throws IOException, NoSuchAlgorithmException {
        byte[] bytes = new ClassPathResource("static" + path).getContentAsByteArray();
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        assertEquals(path + "?v=" + digest.substring(0, 16), url);
    }
}
