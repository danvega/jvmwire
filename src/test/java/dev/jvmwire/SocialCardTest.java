package dev.jvmwire;

import dev.jvmwire.web.SocialCard;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

class SocialCardTest {
    @Test
    void publicPreviewsHaveAbsoluteUrlsAndWidePngImages() throws IOException {
        for (var path : List.of("/", "/security", "/jdk", "/champions", "/jeps", "/community", "/agents",
                "/?topic=release", "/sources", "/sources/suggest")) {
            var card = SocialCard.section(path);
            assertThat(card.url()).isEqualTo("https://jvmwire.dev" + path);
            assertThat(card.imageUrl()).startsWith("https://jvmwire.dev/social/").endsWith(".png");
            assertThat(card.alt()).isNotBlank();
            assertThat(card.description()).isNotBlank();
            var image = new ClassPathResource("static" + java.net.URI.create(card.imageUrl()).getPath());
            try (var data = new DataInputStream(image.getInputStream())) {
                assertThat(data.readLong()).isEqualTo(0x89504E470D0A1A0AL);
                data.skipNBytes(8);
                assertThat(data.readInt()).isEqualTo(1200);
                assertThat(data.readInt()).isEqualTo(630);
            }
        }
    }
}
