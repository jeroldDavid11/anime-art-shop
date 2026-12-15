package com.animeartshop.service.image;

import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/** Makes the small, watermarked JPG preview that the public shop shows. The full file stays private. */
@Component
public class PreviewGenerator {
    private static final int MAX_SIZE = 900;
    private static final Color BACKGROUND = new Color(0xF4F1FB); // for transparent PNGs

    public void makePreview(Path input, Path output, String watermarkText) throws IOException {
        BufferedImage src = ImageIO.read(input.toFile());
        if (src == null) throw new IOException("Unsupported image format");

        double scale = Math.min(1.0, Math.min((double) MAX_SIZE / src.getWidth(), (double) MAX_SIZE / src.getHeight()));
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, w, h);
            g.drawImage(src, 0, 0, w, h, null);
            drawWatermark(g, w, h, watermarkText);
        } finally {
            g.dispose();
        }
        writeJpeg(img, output, 0.72f);
    }

    /** Repeating, rotated text in a brick pattern, spaced by text length so copies never overlap. */
    private void drawWatermark(Graphics2D g, int w, int h, String text) {
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, 30);
        GlyphVector glyphs = font.createGlyphVector(g.getFontRenderContext(), text);
        int textWidth = (int) Math.ceil(glyphs.getLogicalBounds().getWidth());
        int stepX = Math.max(320, textWidth + 80);

        AffineTransform original = g.getTransform();
        g.rotate(Math.toRadians(-30), w / 2.0, h / 2.0);
        g.setStroke(new BasicStroke(1f));
        Color fill = new Color(255, 255, 255, 92);
        Color outline = new Color(0, 0, 0, 64);
        int row = 0;
        for (int y = -h; y < h * 2; y += 140, row++) {
            int offset = (row % 2 == 1) ? stepX / 2 : 0;
            for (int x = -w - offset; x < w * 2; x += stepX) {
                Shape s = glyphs.getOutline(x, y);
                g.setColor(fill);
                g.fill(s);
                g.setColor(outline);
                g.draw(s);
            }
        }
        g.setTransform(original);
    }

    private void writeJpeg(BufferedImage img, Path output, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(quality);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(output.toFile())) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
