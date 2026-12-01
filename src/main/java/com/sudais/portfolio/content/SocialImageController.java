package com.sudais.portfolio.content;

import com.sudais.portfolio.SiteProfile;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.time.Duration;

@RestController
public class SocialImageController {
    private static final String COLOR_SCHEME_HEADER = "Sec-CH-Prefers-Color-Scheme";

    private final byte[] lightImage;
    private final byte[] darkImage;

    public SocialImageController(SiteProfile profile, ResourceLoader resources) throws IOException, FontFormatException {
        var resource = resources.getResource("classpath:/static/fonts/Inter-SemiBold.ttf");
        try (var input = resource.getInputStream()) {
            Font font = Font.createFont(Font.TRUETYPE_FONT, input);
            lightImage = SocialImage.render(font, profile.name(), profile.description(), true);
            darkImage = SocialImage.render(font, profile.name(), profile.description(), false);
        }
    }

    @GetMapping(value = "/og", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> socialImage(@RequestHeader(value = COLOR_SCHEME_HEADER, required = false)
                                              String colorScheme) {
        boolean light = "light".equalsIgnoreCase(colorScheme) || "\"light\"".equalsIgnoreCase(colorScheme);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .varyBy(COLOR_SCHEME_HEADER)
                .contentType(MediaType.IMAGE_PNG)
                .body(light ? lightImage : darkImage);
    }
}
