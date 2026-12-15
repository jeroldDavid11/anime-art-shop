package com.animeartshop.service.image;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;

/** Draws simple original chibi characters for the sample data (all drawn by this code). */
@Component
public class SampleArt {

    public record Style(String title, String bg1, String bg2, String hair, String eyes, String accent,
                        boolean animalEars) {}

    public void writePng(Style s, int w, int h, boolean transparent, boolean withText, Path out) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            draw(g, s, w, h, transparent, withText);
        } finally {
            g.dispose();
        }
        ImageIO.write(img, "png", out.toFile());
    }

    private void draw(Graphics2D g, Style s, int w, int h, boolean transparent, boolean withText) {
        double cx = w / 2.0, cy = h * 0.46, r = Math.min(w, h) * 0.24;

        if (!transparent) {
            g.setPaint(new GradientPaint(0, 0, color(s.bg1()), w, h, color(s.bg2())));
            g.fillRect(0, 0, w, h);
            g.setColor(withAlpha(color(s.accent()), 190));
            for (int i = 0; i < 14; i++) {
                double x = (Math.sin(i * 12.9) * 0.5 + 0.5) * w, y = (Math.cos(i * 7.3) * 0.5 + 0.5) * h;
                var old = g.getTransform();
                g.rotate(Math.toRadians(i * 37), x, y);
                g.fill(new Ellipse2D.Double(x - r * 0.09, y - r * 0.05, r * 0.18, r * 0.10));
                g.setTransform(old);
            }
        }

        Color hair = color(s.hair());
        g.setColor(hair);
        if (s.animalEars()) {
            g.fill(new Ellipse2D.Double(cx - r * 1.02, cy - r * 1.15, r * 2.04, r * 1.2));
            g.fill(triangle(cx - r * 0.95, cy - r * 0.35, cx - r * 0.55, cy - r * 1.45, cx - r * 0.15, cy - r * 0.8));
            g.fill(triangle(cx + r * 0.95, cy - r * 0.35, cx + r * 0.55, cy - r * 1.45, cx + r * 0.15, cy - r * 0.8));
        } else {
            g.fill(new Ellipse2D.Double(cx - r * 1.2, cy - r * 1.3, r * 2.4, r * 2.1));
            g.fill(new RoundRectangle2D.Double(cx - r * 1.2, cy - r * 0.2, r * 0.45, r * 1.5, r * 0.4, r * 0.4));
            g.fill(new RoundRectangle2D.Double(cx + r * 0.75, cy - r * 0.2, r * 0.45, r * 1.5, r * 0.4, r * 0.4));
        }

        g.setColor(new Color(0xFFF1E6)); // face
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        Path2D bangs = new Path2D.Double(); // fringe
        bangs.moveTo(cx - r, cy - r * 0.1);
        bangs.quadTo(cx, cy - r * 1.25, cx + r, cy - r * 0.1);
        bangs.quadTo(cx, cy - r * 0.55, cx - r, cy - r * 0.1);
        bangs.closePath();
        g.setColor(hair);
        g.fill(bangs);

        g.setColor(color(s.eyes()));
        g.fill(new Ellipse2D.Double(cx - r * 0.54, cy - r * 0.07, r * 0.32, r * 0.44));
        g.fill(new Ellipse2D.Double(cx + r * 0.22, cy - r * 0.07, r * 0.32, r * 0.44));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(cx - r * 0.39, cy + r * 0.01, r * 0.12, r * 0.12));
        g.fill(new Ellipse2D.Double(cx + r * 0.37, cy + r * 0.01, r * 0.12, r * 0.12));
        g.setColor(new Color(255, 155, 179, 180)); // blush
        g.fill(new Ellipse2D.Double(cx - r * 0.74, cy + r * 0.38, r * 0.28, r * 0.14));
        g.fill(new Ellipse2D.Double(cx + r * 0.46, cy + r * 0.38, r * 0.28, r * 0.14));

        Path2D mouth = new Path2D.Double();
        mouth.moveTo(cx - r * 0.12, cy + r * 0.5);
        mouth.quadTo(cx, cy + r * 0.62, cx + r * 0.12, cy + r * 0.5);
        g.setColor(new Color(0x7A3B3B));
        g.setStroke(new BasicStroke((float) (r * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(mouth);

        if (withText) {
            String label = s.title().replace(" (hidden)", "").toUpperCase(Locale.ROOT);
            Font font = new Font(Font.SANS_SERIF, Font.BOLD, (int) (r * 0.32));
            g.setFont(font);
            int tw = g.getFontMetrics().stringWidth(label);
            g.setColor(Color.WHITE);
            g.drawString(label, (float) (cx - tw / 2.0), (float) (cy + r * 1.75));
        }
    }

    /** Same character as an editable SVG (the editable layered file in the PSD add-on). */
    public String svg(Style s, int w, int h) {
        double cx = w / 2.0, cy = h * 0.46, r = Math.min(w, h) * 0.24;
        String ears = s.animalEars()
            ? poly(s.hair(), cx - r * 0.95, cy - r * 0.35, cx - r * 0.55, cy - r * 1.45, cx - r * 0.15, cy - r * 0.8)
              + poly(s.hair(), cx + r * 0.95, cy - r * 0.35, cx + r * 0.55, cy - r * 1.45, cx + r * 0.15, cy - r * 0.8)
            : "";
        return String.format(Locale.ROOT, """
            <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d">
              <ellipse cx="%.1f" cy="%.1f" rx="%.1f" ry="%.1f" fill="%s"/>%s
              <circle cx="%.1f" cy="%.1f" r="%.1f" fill="#fff1e6"/>
              <path d="M %.1f %.1f Q %.1f %.1f %.1f %.1f Q %.1f %.1f %.1f %.1f" fill="%s"/>
              <ellipse cx="%.1f" cy="%.1f" rx="%.1f" ry="%.1f" fill="%s"/>
              <ellipse cx="%.1f" cy="%.1f" rx="%.1f" ry="%.1f" fill="%s"/>
            </svg>
            """, w, h, w, h,
            cx, cy - r * 0.4, r * 1.15, r * 1.0, s.hair(), ears,
            cx, cy, r,
            cx - r, cy - r * 0.1, cx, cy - r * 1.25, cx + r, cy - r * 0.1, cx, cy - r * 0.55, cx - r, cy - r * 0.1, s.hair(),
            cx - r * 0.38, cy + r * 0.15, r * 0.16, r * 0.22, s.eyes(),
            cx + r * 0.38, cy + r * 0.15, r * 0.16, r * 0.22, s.eyes());
    }

    private static String poly(String fill, double... p) {
        return String.format(Locale.ROOT, "%n  <polygon points=\"%.1f,%.1f %.1f,%.1f %.1f,%.1f\" fill=\"%s\"/>",
            p[0], p[1], p[2], p[3], p[4], p[5], fill);
    }

    private static Shape triangle(double x1, double y1, double x2, double y2, double x3, double y3) {
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1); p.lineTo(x2, y2); p.lineTo(x3, y3); p.closePath();
        return p;
    }

    private static Color color(String hex) { return Color.decode(hex); }
    private static Color withAlpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), a); }
}
