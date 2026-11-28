import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Random;

/**
 * Текстуры носимой брони (64x32, формат layer_1/layer_2).
 * Цвета финальные, без тонировки. Прозрачность повторяет разметку ванили:
 * лицо и шея открыты, иначе броня выглядит чулком на голове.
 */
public final class Armor {
    private Armor() {
    }

    // Палитры — финальные цвета.
    static final int F_BASE = Art.rgb(0xA3, 0xA8, 0x61), F_LIGHT = Art.rgb(0xBC, 0xBD, 0x7A),
            F_DARK = Art.rgb(0x70, 0x7A, 0x3D), F_LASH = Art.rgb(0x4E, 0x57, 0x27);
    static final int H_BASE = Art.rgb(0x7A, 0x52, 0x30), H_LIGHT = Art.rgb(0x8F, 0x68, 0x40),
            H_DARK = Art.rgb(0x54, 0x34, 0x1A), H_FUR = Art.rgb(0xC9, 0xB1, 0x8A), H_STITCH = Art.rgb(0x3A, 0x24, 0x12);
    static final int R_BASE = Art.rgb(0x3A, 0x3F, 0x3A), R_STRAP = Art.rgb(0x2A, 0x2E, 0x28),
            R_FILTER = Art.rgb(0x6B, 0x70, 0x66), R_RING = Art.rgb(0x8A, 0x8F, 0x84);

    static void all() throws IOException {
        fiber(1);
        fiber(2);
        hide(1);
        hide(2);
        respirator();
    }

    /** Прозрачный холст: Art.canvas заливает фон — тут нужен чистый альфа-ноль. */
    static BufferedImage clearCanvas() {
        BufferedImage img = Art.canvas(64, 32);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                img.setRGB(x, y, 0);
            }
        }
        return img;
    }

    interface Painter {
        int color(int x, int y, Random rng);
    }

    /** Заливка одной грани бокса с вариацией по краям. */
    static void face(BufferedImage img, int x0, int y0, int w, int h, Painter p, Random rng) {
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                if (x >= 0 && x < 64 && y >= 0 && y < 32) {
                    img.setRGB(x, y, p.color(x, y, rng));
                }
            }
        }
    }

    /** Шлем: бокс 8x8x8 в (0,0). Лицо (перед, нижняя половина) прозрачное. */
    static void helmet(BufferedImage img, Painter p, Random rng) {
        // верх: x8-16 y0-8, низ: x16-24 y0-8
        face(img, 8, 0, 8, 8, p, rng);   // верх
        face(img, 16, 0, 8, 8, p, rng);  // низ
        // грани y8-16: правый x0-8, перед x8-16, левый x16-24, зад x24-32
        face(img, 0, 8, 8, 8, p, rng);
        face(img, 8, 8, 8, 8, p, rng);
        face(img, 16, 8, 8, 8, p, rng);
        face(img, 24, 8, 8, 8, p, rng);
        // лицевой вырез: передняя грань x8-16, строки y10-15 — прозрачно
        for (int y = 10; y < 16; y++) {
            for (int x = 9; x < 16; x++) {
                img.setRGB(x, y, 0);
            }
        }
    }

    /** Ободок вокруг лицевого выреза (мех у шкуры, стежки у волокна). */
    static void faceRim(BufferedImage img, int color) {
        for (int x = 8; x < 16; x++) {
            Art.put(img, x, 9, color);
        }
        Art.put(img, 8, 10, color);
        Art.put(img, 8, 11, color);
        Art.put(img, 8, 12, color);
        Art.put(img, 8, 13, color);
        Art.put(img, 8, 14, color);
        Art.put(img, 8, 15, color);
    }

    /** Куртка: бокс 8x12x4 в (16,16). Вырез горловины сверху передней грани. */
    static void chest(BufferedImage img, Painter p, Random rng) {
        face(img, 20, 16, 8, 4, p, rng);  // верх
        face(img, 28, 16, 8, 4, p, rng);  // низ
        face(img, 16, 20, 4, 12, p, rng); // правый бок
        face(img, 20, 20, 8, 12, p, rng); // перед
        face(img, 28, 20, 4, 12, p, rng); // левый бок
        face(img, 32, 20, 8, 12, p, rng); // зад
        // горловина: верхние 2 строки переда по центру прозрачны
        for (int y = 20; y < 22; y++) {
            for (int x = 22; x < 26; x++) {
                img.setRGB(x, y, 0);
            }
        }
    }

    /** Рукава 4x12x4 в (40,16). */
    static void arms(BufferedImage img, Painter p, Random rng) {
        face(img, 44, 16, 4, 4, p, rng);
        face(img, 48, 16, 4, 4, p, rng);
        face(img, 40, 20, 16, 12, p, rng);
    }

    /** Сапоги 4x12x4 в (0,16). */
    static void boots(BufferedImage img, Painter p, Random rng, boolean tall) {
        face(img, 4, 16, 4, 4, p, rng);
        face(img, 8, 16, 4, 4, p, rng);
        face(img, 0, 20, 16, 12, p, rng);
    }

    /** Штаны layer_2: пояс 8x12x4 как куртка в (16,0)? Нет — штаны: две штанины 4x12x4 в (0,0) и (0,16), пояс-часть в (16,0). */
    static void leggings(BufferedImage img, Painter p, Random rng) {
        // пояс/бёдра (верх штанов): перед/зад/бока бокса 8x12x4 уменьшенного до y~6 — ваниль рисует только верхние строки
        face(img, 20, 0, 8, 4, p, rng);
        face(img, 28, 0, 8, 4, p, rng);
        face(img, 16, 4, 4, 8, p, rng);
        face(img, 20, 4, 8, 8, p, rng);
        face(img, 28, 4, 4, 8, p, rng);
        face(img, 32, 4, 8, 8, p, rng);
        // правая штанина 4x12x4 в (0,0)
        face(img, 4, 0, 4, 4, p, rng);
        face(img, 8, 0, 4, 4, p, rng);
        face(img, 0, 4, 16, 12, p, rng);
        // левая штанина в (0,16)
        face(img, 4, 16, 4, 4, p, rng);
        face(img, 8, 16, 4, 4, p, rng);
        face(img, 0, 20, 16, 12, p, rng);
    }

    // --- фактуры ---

    static Painter weave(int base, int light, int dark) {
        return (x, y, rng) -> {
            boolean over = ((x / 2) + (y / 2)) % 2 == 0;
            int c = over ? light : base;
            if (!over && y % 2 == 1) c = Art.mix(c, dark, 0.35f);
            if (rng.nextInt(16) == 0) c = Art.mix(c, dark, 0.5f);
            return c;
        };
    }

    static Painter leather(int base, int light, int dark) {
        return (x, y, rng) -> {
            int c = rng.nextInt(4) == 0 ? light : base;
            if (rng.nextInt(9) == 0) c = Art.mix(c, dark, 0.3f);
            if (rng.nextInt(23) == 0) c = Art.mix(c, light, 0.5f);
            return c;
        };
    }

    /** Шов вдоль линии — пунктир из тёмных стежков. */
    static void stitch(BufferedImage img, int x0, int y0, int x1, int y1, int color) {
        int dx = Integer.signum(x1 - x0), dy = Integer.signum(y1 - y0);
        int x = x0, y = y0, i = 0;
        while (x != x1 || y != y1) {
            if (i % 2 == 0 && (img.getRGB(x, y) >>> 24) != 0) {
                img.setRGB(x, y, color);
            }
            if (x != x1) x += dx;
            if (y != y1) y += dy;
            i++;
        }
    }

    /** Бахрома: прозрачные зубцы по нижнему краю зоны. */
    static void fringe(BufferedImage img, int x0, int x1, int y, Random rng) {
        for (int x = x0; x <= x1; x++) {
            if ((x + rng.nextInt(2)) % 2 == 0) {
                img.setRGB(x, y, 0);
            }
        }
    }

    static void fiber(int layer) throws IOException {
        BufferedImage img = clearCanvas();
        Random rng = new Random(11 + layer);
        Painter w = weave(F_BASE, F_LIGHT, F_DARK);
        if (layer == 1) {
            helmet(img, w, rng);
            chest(img, w, rng);
            arms(img, w, rng);
            boots(img, w, rng, false);
            faceRim(img, F_LASH);
            // перевязи-ремешки: горизонтальные строчки на куртке и шлеме
            stitch(img, 20, 25, 27, 25, F_LASH);
            stitch(img, 20, 28, 27, 28, F_LASH);
            stitch(img, 8, 8, 15, 8, F_LASH);
            // бахрома по низу куртки и рукавов
            fringe(img, 20, 27, 31, rng);
            fringe(img, 32, 39, 31, rng);
            fringe(img, 40, 55, 31, rng);
        } else {
            leggings(img, w, rng);
            stitch(img, 20, 5, 27, 5, F_LASH);
            fringe(img, 0, 15, 15, rng);
            fringe(img, 0, 15, 31, rng);
        }
        Art.write("models/armor/fiber_layer_" + layer, img);
    }

    static void hide(int layer) throws IOException {
        BufferedImage img = clearCanvas();
        Random rng = new Random(23 + layer);
        Painter l = leather(H_BASE, H_LIGHT, H_DARK);
        if (layer == 1) {
            helmet(img, l, rng);
            chest(img, l, rng);
            arms(img, l, rng);
            boots(img, l, rng, true);
            faceRim(img, H_FUR);
            // меховой воротник вокруг горловины
            for (int x = 21; x < 27; x++) {
                if ((img.getRGB(x, 20) >>> 24) != 0) Art.put(img, x, 20, H_FUR);
                if ((img.getRGB(x, 21) >>> 24) != 0) Art.put(img, x, 21, H_FUR);
            }
            Art.put(img, 21, 20, H_FUR);
            Art.put(img, 26, 20, H_FUR);
            // швы по краям переда куртки
            stitch(img, 20, 22, 20, 31, H_STITCH);
            stitch(img, 27, 22, 27, 31, H_STITCH);
            // мех на манжетах рукавов и сапог
            for (int x = 40; x < 56; x++) {
                if ((img.getRGB(x, 29) >>> 24) != 0) Art.put(img, x, 29, H_FUR);
                if ((img.getRGB(x, 30) >>> 24) != 0) Art.put(img, x, 30, H_FUR);
            }
            for (int x = 0; x < 16; x++) {
                if ((img.getRGB(x, 21) >>> 24) != 0) Art.put(img, x, 21, H_FUR);
            }
        } else {
            leggings(img, l, rng);
            stitch(img, 20, 5, 27, 5, H_STITCH);
            for (int x = 0; x < 16; x++) {
                if ((img.getRGB(x, 5) >>> 24) != 0) Art.put(img, x, 5, H_FUR);
                if ((img.getRGB(x, 21) >>> 24) != 0) Art.put(img, x, 21, H_FUR);
            }
        }
        Art.write("models/armor/hide_layer_" + layer, img);
    }

    static void respirator() throws IOException {
        BufferedImage img = clearCanvas();
        Random rng = new Random(31);
        Painter strap = (x, y, r) -> r.nextInt(6) == 0 ? Art.mix(R_STRAP, R_BASE, 0.5f) : R_STRAP;
        Painter rubber = (x, y, r) -> r.nextInt(7) == 0 ? Art.mix(R_BASE, R_STRAP, 0.4f) : R_BASE;

        // --- маска: маленькая, только нос-рот. Глаза (y8-11 передней грани) полностью открыты.
        // передняя грань x8-15: маска x10-13, y12-15
        face(img, 10, 12, 4, 4, rubber, rng);
        // фильтр-клапан в центре маски
        for (int y = 13; y <= 15; y++) {
            for (int x = 11; x <= 12; x++) {
                img.setRGB(x, y, R_FILTER);
            }
        }
        Art.put(img, 11, 13, R_RING);
        Art.put(img, 12, 13, R_RING);
        Art.put(img, 11, 15, R_RING);
        Art.put(img, 12, 15, R_RING);

        // --- ремни: горизонтальная лента на уровне маски вокруг всей головы, соединённая с маской.
        // передняя грань: перемычки от краёв маски к бокам (x8-9 и x14-15 на y13-14)
        for (int y = 13; y <= 14; y++) {
            Art.put(img, 8, y, R_STRAP);
            Art.put(img, 9, y, R_STRAP);
            Art.put(img, 14, y, R_STRAP);
            Art.put(img, 15, y, R_STRAP);
        }
        // боковые грани: лента y13-14 непрерывно (правый x0-8, левый x16-24)
        face(img, 0, 13, 8, 2, strap, rng);
        face(img, 16, 13, 8, 2, strap, rng);
        // затылок: лента замыкается сзади (x24-32, y13-14)
        face(img, 24, 13, 8, 2, strap, rng);
        // верхний ремень через макушку: полоса x11-12 по верхней грани и вниз по затылку
        face(img, 11, 0, 2, 8, strap, rng);
        for (int y = 8; y <= 12; y++) {
            Art.put(img, 27, y, R_STRAP);
            Art.put(img, 28, y, R_STRAP);
        }
        Art.write("models/armor/respirator_layer_1", img);
    }
}
