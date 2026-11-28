import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Логотип мода: лист монстеры на глубоком зелёном, 128x128.
 * Рисуется формулами — силуэт листа с прорезями и центральной жилкой.
 */
public final class Logo {
    public static void main(String[] args) throws IOException {
        int s = 128;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        // фон: вертикальный градиент глубоких джунглей
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                float f = (float) y / s;
                int r = (int) (14 + 10 * f), g = (int) (46 + 22 * f), b = (int) (22 + 10 * f);
                img.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
        // лист монстеры: центр (64,66), ось вертикальная, широкое сердце с прорезями
        int cx = 64, cy = 66;
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                double nx = (x - cx) / 46.0, ny = (y - cy) / 52.0;
                // сердцевидная форма: шире внизу, сужается к носику вверху
                double w = 1.0 - 0.28 * ny;
                double d = (nx * nx) / (w * w) + ny * ny;
                if (d > 1.0) continue;
                // прорези монстеры: поперечные щели от края к центру
                double ang = Math.atan2(ny, nx);
                double slots = Math.sin(ang * 6.5);
                boolean slit = slots > 0.72 && d > 0.28 && Math.abs(nx) > 0.18;
                // округлые окна вдоль жилки
                boolean hole = false;
                for (int k = -1; k <= 1; k++) {
                    double hx = k * 0.34, hy = 0.1 + 0.18 * Math.abs(k);
                    if ((nx - hx) * (nx - hx) / 0.012 + (ny - hy) * (ny - hy) / 0.03 < 1) hole = true;
                }
                if (slit || hole) continue;
                // освещение: светлее к жилке и верху
                float lit = (float) (0.55 + 0.45 * (1.0 - d) - 0.18 * ny);
                int r = (int) (30 * lit + 12), g = (int) (135 * lit + 30), b = (int) (38 * lit + 12);
                img.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
        // центральная жилка
        for (int y = cy - 50; y < cy + 52; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = cx + dx;
                if (y >= 0 && y < s) {
                    int argb = img.getRGB(x, y);
                    if ((argb & 0x00FF00) > 0x003000) {
                        int r = 20, g = 96, b = 24;
                        img.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
                    }
                }
            }
        }
        File out = new File("src/main/resources/logo.png");
        ImageIO.write(img, "png", out);
        System.out.println("logo.png written");
    }
}
