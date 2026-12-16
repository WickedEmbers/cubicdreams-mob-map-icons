package cubicdreams.mobmapicons;

import com.mojang.blaze3d.platform.NativeImage;

/** Pixel work on NativeImage (ABGR ints, as NativeImage.getPixelRGBA returns them). */
final class IconImage {
    private IconImage() {}

    static int a(int c) { return c >>> 24; }

    /** Bounding box of pixels with alpha above 8, as {x0, y0, x1, y1} (inclusive), or null when empty. */
    static int[] bounds(NativeImage img) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = -1, y1 = -1;
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++)
                if (a(img.getPixelRGBA(x, y)) > 8) {
                    if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
                }
        return x1 < 0 ? null : new int[]{x0, y0, x1, y1};
    }

    /**
     * Crops to the given box, shrinks to size x size by area averaging (premultiplied alpha), then makes alpha
     * fully on or off so the icon stays crisp. The content is centred and keeps its aspect ratio.
     */
    static NativeImage shrink(NativeImage src, int[] b, int size) {
        int w = b[2] - b[0] + 1, h = b[3] - b[1] + 1, m = Math.max(w, h);
        double ox = b[0] - (m - w) / 2.0, oy = b[1] - (m - h) / 2.0, cell = (double) m / size;
        NativeImage out = new NativeImage(size, size, true);
        for (int ty = 0; ty < size; ty++)
            for (int tx = 0; tx < size; tx++) {
                double r = 0, g = 0, bl = 0, al = 0, n = 0;
                int sx0 = (int) Math.floor(ox + tx * cell), sx1 = (int) Math.ceil(ox + (tx + 1) * cell);
                int sy0 = (int) Math.floor(oy + ty * cell), sy1 = (int) Math.ceil(oy + (ty + 1) * cell);
                for (int sy = sy0; sy < sy1; sy++)
                    for (int sx = sx0; sx < sx1; sx++) {
                        n++;
                        if (sx < 0 || sy < 0 || sx >= src.getWidth() || sy >= src.getHeight()) continue;
                        int c = src.getPixelRGBA(sx, sy);
                        double pa = a(c) / 255.0;
                        al += pa; r += (c & 0xFF) * pa; g += ((c >> 8) & 0xFF) * pa; bl += ((c >> 16) & 0xFF) * pa;
                    }
                int px = 0;
                if (n > 0 && al / n >= 0.4) {
                    px = 0xFF000000 | (clamp(bl / al) << 16) | (clamp(g / al) << 8) | clamp(r / al);
                }
                out.setPixelRGBA(tx, ty, px);
            }
        return out;
    }

    /** Puts a 1-pixel outline around the shape, red for hostile mobs and white for others. Output is 2 pixels larger. */
    static NativeImage outlined(NativeImage inner, boolean hostile) {
        int s = inner.getWidth() + 2;
        NativeImage out = new NativeImage(s, s, true);
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) out.setPixelRGBA(x, y, 0);
        for (int y = 0; y < inner.getHeight(); y++)
            for (int x = 0; x < inner.getWidth(); x++) out.setPixelRGBA(x + 1, y + 1, inner.getPixelRGBA(x, y));
        int edgeColour = abgr(hostile ? HOSTILE_EDGE : OTHER_EDGE);
        boolean[] solid = new boolean[s * s];
        for (int y = 0; y < s; y++) for (int x = 0; x < s; x++) solid[y * s + x] = a(out.getPixelRGBA(x, y)) > 0;
        for (int y = 0; y < s; y++)
            for (int x = 0; x < s; x++) {
                if (solid[y * s + x]) continue;
                boolean edge = false;
                for (int dy = -1; dy <= 1 && !edge; dy++)
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, ny = y + dy;
                        if (nx >= 0 && ny >= 0 && nx < s && ny < s && solid[ny * s + nx]) { edge = true; break; }
                    }
                if (edge) out.setPixelRGBA(x, y, edgeColour);
            }
        return out;
    }

    /** Last resort: a round badge in the spawn egg's two colours (RGB ints); the outline is added later. */
    static NativeImage eggBadge(int base, int spots, int size) {
        NativeImage out = new NativeImage(size, size, true);
        double c = (size - 1) / 2.0, r = size / 2.0 - 0.5;
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                double d = Math.hypot(x - c, y - c);
                int px = 0;
                if (d <= r) {
                    boolean spot = ((x / 3) + (y / 3)) % 3 == 0 && d < r - 1.5;
                    px = abgr(spot ? spots : base);
                }
                out.setPixelRGBA(x, y, px);
            }
        return out;
    }

    /** Outline colours (RGB): red for hostile mobs (FTB's own rule: mob category MONSTER), white for all others. */
    static final int HOSTILE_EDGE = 0xDC2828, OTHER_EDGE = 0xF5F5F5;

    /** A see-through size x size square with a 1-pixel frame (red for hostile, white for others) and the icon centred inside. */
    static NativeImage ring(NativeImage icon, int size, boolean hostile) {
        int edge = abgr(hostile ? HOSTILE_EDGE : OTHER_EDGE);
        NativeImage out = new NativeImage(size, size, true);
        for (int i = 0; i < size; i++) {
            out.setPixelRGBA(i, 0, edge); out.setPixelRGBA(i, size - 1, edge);
            out.setPixelRGBA(0, i, edge); out.setPixelRGBA(size - 1, i, edge);
        }
        int off = (size - icon.getWidth()) / 2;
        for (int y = 0; y < icon.getHeight(); y++)
            for (int x = 0; x < icon.getWidth(); x++) {
                int c = icon.getPixelRGBA(x, y);
                if (a(c) > 0) out.setPixelRGBA(x + off, y + off, c);
            }
        return out;
    }

    static int abgrOf(int rgb) { return abgr(rgb); }

    private static int abgr(int rgb) {
        return 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
    }

    private static int clamp(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }
}
