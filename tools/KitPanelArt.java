import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Build-time pixel renderer for the Workshop builder tools. No client or runtime dependencies. */
public final class KitPanelArt {
    private static final int[] MATERIAL = {0x4c2b30, 0x71423a, 0x321f26, 0xb87e59};

    private final BufferedImage canvas;
    private KitPanelArt(int w, int h) {
        canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    private void dot(int x, int y, int color) { canvas.setRGB(x, y, 0xff000000 | color); }
    private void line(int x, int y, int count, int color) {
        for (int i = 0; i < count; ++i) dot(x + i, y, color);
    }
    private static int shade(int a, int b, int pos, int end) {
        int c = 0;
        for (int bit = 0; bit <= 16; bit += 8)
            c |= (((a >> bit & 255) * (end - pos) + (b >> bit & 255) * pos + end / 2) / end) << bit;
        return c;
    }

    // The 16px slot begins at (2,2). Leave every margin transparent.
    private void well(int x, int y, int[] p) {
        for (int j = 0; j < 16; j++) {
            int radius = j == 0 || j == 15 ? 1 : 0;
            int color = j == 0 ? p[2] : j == 15 ? p[3] : shade(p[0], p[1], j - 1, 13);
            line(x + radius, y + j, 16 - radius * 2, color);
            if (radius == 0) {
                dot(x, y + j, shade(p[2], p[0], j, 16));
                dot(x + 15, y + j, shade(p[1], p[3], j, 24));
            }
        }
        dot(x + 1, y + 1, p[2]);
        dot(x + 14, y + 14, p[3]);
    }

    private void save(Path folder, String name) throws Exception {
        if (!ImageIO.write(canvas, "PNG", folder.resolve(name + ".png").toFile()))
            throw new IllegalStateException("PNG writer unavailable");
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        KitPanelArt brush = new KitPanelArt(21, 22);
        brush.well(2, 2, MATERIAL);
        brush.save(dir, "slot");
    }
}
