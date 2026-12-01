package com.sudais.portfolio.content;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class SocialImageTest {
    @Test
    void rendersBothShareImageThemesAsPng() throws IOException {
        var font = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
        var dark = ImageIO.read(new ByteArrayInputStream(SocialImage.render(font, "Portfolio", "Site description", false)));
        var light = ImageIO.read(new ByteArrayInputStream(SocialImage.render(font, "Portfolio", "Site description", true)));

        assertThat(dark.getWidth()).isEqualTo(1200);
        assertThat(dark.getHeight()).isEqualTo(630);
        assertThat(light.getWidth()).isEqualTo(1200);
        assertThat(light.getHeight()).isEqualTo(630);
        assertThat(dark.getRGB(0, 629)).isEqualTo(Color.BLACK.getRGB());
        assertThat(light.getRGB(0, 629)).isEqualTo(Color.WHITE.getRGB());
    }
}
