package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.util.Fonts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;

/** Antialiased UI surfaces and text. All texture work runs on the render thread. */
final class GuiRaster {
    private static final Font REGULAR = loadFont("regular", Font.PLAIN);
    private static final Font MEDIUM = loadFont("medium", Font.BOLD);
    private static final FontRenderContext METRICS = new FontRenderContext(null, true, true);
    private static final int TEXT_SCALE = 4;
    private static final int SHAPE_SCALE = 2;
    private static final int MAX_TEXTURES = 384;
    private static final int MAX_PIXELS = 5_000_000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final LinkedHashMap<Object, CachedTexture> TEXTURES = new LinkedHashMap<>(64, 0.75f, true);
    private static final LinkedHashMap<TextKey, TextMetrics> LAYOUTS = new LinkedHashMap<>(64, 0.75f, true);
    private static int nextTextureId;
    private static int totalPixels;

    private GuiRaster() {}

    private record TextKey(String text, boolean bold) {}
    private record TextMetrics(TextLayout layout, int advance, int left, int width) {}
    private record ShapeKey(int width, int height, int radius, boolean outline, int top, int bottom) {}

    private record CachedTexture(Identifier id, int width, int height) {
        void draw(DrawContext ctx, int x, int y, int w, int h, int tint) {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, w, h, width, height, width, height, tint);
        }
    }

    /** Retire least-recently-used textures before queuing this frame's draws. */
    static void beginFrame() {
        Iterator<CachedTexture> oldest = TEXTURES.values().iterator();
        while ((totalPixels > MAX_PIXELS || TEXTURES.size() > MAX_TEXTURES) && oldest.hasNext()) {
            CachedTexture texture = oldest.next();
            MinecraftClient.getInstance().getTextureManager().destroyTexture(texture.id);
            totalPixels -= texture.width * texture.height;
            oldest.remove();
        }
    }

    static boolean bold(Style style) {
        return style.isBold() || Fonts.UI_BOLD.equals(style.getFont());
    }

    static int width(String text, boolean bold) {
        return text.isEmpty() ? 0 : metrics(new TextKey(text, bold)).advance;
    }

    static int width(OrderedText text) {
        return width(plain(text), false);
    }

    static String trim(String text, int width, boolean bold) {
        if (width(text, bold) <= width) return text;
        String ellipsis = "\u2026";
        if (width(ellipsis, bold) > width) return "";
        int end = text.length();
        do {
            end = text.offsetByCodePoints(end, -1);
        } while (width(text.substring(0, end) + ellipsis, bold) > width);
        return text.substring(0, end) + ellipsis;
    }

    static List<OrderedText> wrap(String text, int maxWidth) {
        List<OrderedText> result = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                result.add(OrderedText.EMPTY);
                continue;
            }
            AttributedString attributed = new AttributedString(paragraph);
            attributed.addAttribute(TextAttribute.FONT, font(paragraph, false));
            LineBreakMeasurer measure = new LineBreakMeasurer(attributed.getIterator(), METRICS);
            while (measure.getPosition() < paragraph.length()) {
                int start = measure.getPosition();
                measure.nextLayout(Math.max(1, maxWidth));
                int end = measure.getPosition();
                if (end <= start) {
                    end = paragraph.offsetByCodePoints(start, 1);
                    measure.setPosition(end);
                }
                result.add(Text.literal(paragraph.substring(start, end).stripTrailing()).asOrderedText());
            }
        }
        return result;
    }

    static void text(DrawContext ctx, String text, boolean bold, int x, int y, int tint) {
        if (text.isBlank() || (tint >>> 24) == 0) return;
        TextKey key = new TextKey(text, bold);
        TextMetrics metrics = metrics(key);
        int w = metrics.width;
        int h = 15;
        CachedTexture texture = texture(key, () -> {
            BufferedImage image = new BufferedImage(w * TEXT_SCALE, h * TEXT_SCALE, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = graphics(image, TEXT_SCALE);
            try {
                metrics.layout.draw(g, -metrics.left, 9f);
            } finally {
                g.dispose();
            }
            return image;
        }, true);
        texture.draw(ctx, x + metrics.left, y - 1, w, h, tint);
    }

    static void line(DrawContext ctx, OrderedText line, int x, int y, int tint) {
        text(ctx, plain(line), false, x, y, tint);
    }

    static void rounded(DrawContext ctx, int x, int y, int w, int h, int radius, int top, int bottom, boolean outline) {
        boolean mask = top == bottom;
        int tint = Paint.a(mask ? top : WHITE);
        if ((tint >>> 24) == 0) return;
        ShapeKey key = new ShapeKey(w, h, radius, outline, mask ? WHITE : top, mask ? WHITE : bottom);
        CachedTexture texture = texture(key, () -> rasterShape(key), mask);
        texture.draw(ctx, x - 1, y - 1, w + 2, h + 2, tint);
    }

    private static BufferedImage rasterShape(ShapeKey shape) {
        BufferedImage image = new BufferedImage((shape.width + 2) * SHAPE_SCALE,
            (shape.height + 2) * SHAPE_SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = graphics(image, SHAPE_SCALE);
        try {
            g.setPaint(new GradientPaint(0, 1, new Color(shape.top, true),
                0, 1 + shape.height, new Color(shape.bottom, true)));
            int diameter = shape.radius * 2;
            g.fill(new RoundRectangle2D.Float(1, 1, shape.width, shape.height, diameter, diameter));
            if (shape.outline && shape.width > 2 && shape.height > 2) {
                g.setComposite(AlphaComposite.Clear);
                int innerDiameter = Math.max(0, diameter - 2);
                g.fill(new RoundRectangle2D.Float(2, 2, shape.width - 2, shape.height - 2, innerDiameter, innerDiameter));
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private static Graphics2D graphics(BufferedImage image, int scale) {
        Graphics2D g = image.createGraphics();
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(Color.WHITE);
        return g;
    }

    private static CachedTexture texture(Object key, Supplier<BufferedImage> raster, boolean mask) {
        CachedTexture cached = TEXTURES.get(key);
        if (cached != null) return cached;
        BufferedImage image = raster.get();
        int w = image.getWidth(), h = image.getHeight();
        int[] pixels = image.getRGB(0, 0, w, h, null, 0, w);
        NativeImage nativeImage = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = pixels[y * w + x];
                nativeImage.setColorArgb(x, y, mask ? argb | 0x00FFFFFF : argb);
            }
        }

        Identifier id = Identifier.of("vetmos", "gui/raster_" + nextTextureId++);
        NativeImageBackedTexture texture = new NativeImageBackedTexture(id::toString, nativeImage);
        texture.setFilter(true, false);
        texture.setImage(null); // Uploaded; the cache only needs the GPU copy.
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        cached = new CachedTexture(id, w, h);
        TEXTURES.put(key, cached);
        totalPixels += w * h;
        return cached;
    }

    private static TextMetrics metrics(TextKey key) {
        TextMetrics metrics = LAYOUTS.get(key);
        if (metrics != null) return metrics;
        if (LAYOUTS.size() >= 768) LAYOUTS.pollFirstEntry();
        TextLayout layout = new TextLayout(key.text, font(key.text, key.bold), METRICS);
        var bounds = layout.getBounds();
        int advance = (int) Math.ceil(layout.getAdvance());
        int left = Math.min(-1, (int) Math.floor(bounds.getMinX()) - 1);
        int right = (int) Math.ceil(Math.max(advance, bounds.getMaxX())) + 1;
        metrics = new TextMetrics(layout, advance, left, right - left);
        LAYOUTS.put(key, metrics);
        return metrics;
    }

    private static String plain(OrderedText text) {
        StringBuilder result = new StringBuilder();
        text.accept((index, style, cp) -> {
            result.appendCodePoint(cp);
            return true;
        });
        return result.toString();
    }

    private static Font font(String text, boolean bold) {
        Font face = bold ? MEDIUM : REGULAR;
        return face.canDisplayUpTo(text) < 0 ? face : new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 11);
    }

    private static Font loadFont(String name, int fallbackStyle) {
        String path = "/assets/vetmos/font/fira_sans_" + name + ".ttf";
        try (InputStream file = GuiRaster.class.getResourceAsStream(path)) {
            if (file != null) return Font.createFont(Font.TRUETYPE_FONT, file).deriveFont(10.5f);
        } catch (IOException | FontFormatException ignored) {
            // Fall back to the JVM's sans-serif font if the bundled face cannot be loaded.
        }
        return new Font(Font.SANS_SERIF, fallbackStyle, 11);
    }
}
