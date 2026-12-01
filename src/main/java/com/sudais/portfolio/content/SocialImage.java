package com.sudais.portfolio.content;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.List;

final class SocialImage {
    static final int WIDTH = 1200;
    static final int HEIGHT = 630;

    private SocialImage() {}

    static byte[] render(Font font, String title, String description, boolean light) throws IOException {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            drawBackground(graphics, light);
            graphics.setColor(light ? Color.BLACK : Color.WHITE);
            drawCentered(graphics, font.deriveFont(48f), title, 315f);
            drawCentered(graphics, font.deriveFont(20f), description, 365f);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static void drawBackground(Graphics2D graphics, boolean light) {
        Color background = light ? Color.WHITE : Color.BLACK;
        graphics.setColor(background);
        graphics.fillRect(0, 0, WIDTH, HEIGHT);

        graphics.setColor(light ? new Color(0x999999) : new Color(0x333333));
        graphics.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                1f, new float[]{4.5f, 4.5f}, 0f));
        for (double x = 57; x <= WIDTH; x += 67.8) {
            graphics.draw(new Line2D.Double(x, 6, x, 438));
        }
        for (double y = 13; y <= 288; y += 68.5) {
            graphics.draw(new Line2D.Double(0, y, WIDTH, y));
        }

        Color transparentBackground = new Color(background.getRed(), background.getGreen(), background.getBlue(), 0);
        graphics.setPaint(ellipse(593, -55, 914, 480, transparentBackground, background));
        graphics.fillRect(0, 0, WIDTH, HEIGHT);

        Color glow = light ? new Color(126, 126, 126, 35) : new Color(1, 65, 255, 65);
        Color transparentGlow = new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 0);
        graphics.setPaint(ellipse(603, 295, 340, 355, glow, transparentGlow));
        graphics.fillRect(0, 0, WIDTH, HEIGHT);
    }

    private static RadialGradientPaint ellipse(double x, double y, double width, double height,
                                                Color center, Color edge) {
        var transform = AffineTransform.getTranslateInstance(x, y);
        transform.scale(width, height);
        var origin = new Point2D.Double();
        return new RadialGradientPaint(origin, 1f, origin, new float[]{0f, 1f},
                new Color[]{center, edge}, MultipleGradientPaint.CycleMethod.NO_CYCLE,
                MultipleGradientPaint.ColorSpaceType.SRGB, transform);
    }

    private static void drawCentered(Graphics2D graphics, Font font, String text, float midpoint) {
        if (text.isBlank()) {
            return;
        }
        var attributed = new AttributedString(text);
        attributed.addAttribute(TextAttribute.FONT, font);
        var measurer = new LineBreakMeasurer(attributed.getIterator(), graphics.getFontRenderContext());
        List<TextLayout> lines = new ArrayList<>();
        float height = 0;
        while (measurer.getPosition() < text.length()) {
            TextLayout layout = measurer.nextLayout(750f);
            lines.add(layout);
            height += layout.getAscent() + layout.getDescent() + layout.getLeading();
        }
        float baseline = midpoint - height / 2;
        for (TextLayout layout : lines) {
            baseline += layout.getAscent();
            layout.draw(graphics, (WIDTH - layout.getAdvance()) / 2, baseline);
            baseline += layout.getDescent() + layout.getLeading();
        }
    }
}
