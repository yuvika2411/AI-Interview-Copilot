package com.aiinterview.copilot.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ProfilePhoto {
    private static final String PREFIX = "data:image/jpeg;base64,";

    private ProfilePhoto() {}

    static String validated(String value) {
        if (value.isEmpty()) return null;
        if (!value.startsWith(PREFIX)) throw invalid();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(value.substring(PREFIX.length()))))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid();
            var reader = readers.next();
            try {
                reader.setInput(input);
                if (!"JPEG".equalsIgnoreCase(reader.getFormatName()) || reader.getWidth(0) > 320
                        || reader.getHeight(0) > 320) throw invalid();
                var image = reader.read(0);
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(image, "jpeg", output)) throw invalid();
                return PREFIX + Base64.getEncoder().encodeToString(output.toByteArray());
            } finally {
                reader.dispose();
            }
        } catch (IllegalArgumentException | IOException ex) {
            throw invalid();
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid profile photo");
    }
}
