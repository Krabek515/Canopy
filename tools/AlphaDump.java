import javax.imageio.ImageIO;
import java.io.File;

public class AlphaDump {
    public static void main(String[] args) throws Exception {
        for (String f : args) {
            var img = ImageIO.read(new File(f));
            System.out.println("== " + f + " " + img.getWidth() + "x" + img.getHeight());
            for (int y = 0; y < img.getHeight(); y++) {
                StringBuilder sb = new StringBuilder();
                for (int x = 0; x < img.getWidth(); x++) {
                    int a = (img.getRGB(x, y) >>> 24) & 0xFF;
                    sb.append(a > 0 ? (a > 128 ? '#' : '+') : '.');
                }
                System.out.println(sb);
            }
        }
    }
}
