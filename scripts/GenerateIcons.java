import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

// Rasterizes the existing FinControl vector mark for Android's manifest icons.
class GenerateIcons {
    public static void main(String[] args) throws Exception {
        for (int size : new int[]{192, 512}) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setColor(new Color(0x101d30));
            graphics.fillRect(0, 0, size, size);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.scale(size / 64.0, size / 64.0);
            Path2D mark = new Path2D.Double();
            mark.moveTo(22,49); mark.lineTo(22,24); mark.curveTo(22,14,28,10,39,12);
            mark.lineTo(39,20); mark.curveTo(32,19,31,21,31,26);
            mark.lineTo(41,26); mark.lineTo(41,34); mark.lineTo(31,34); mark.lineTo(31,49); mark.closePath();
            graphics.setColor(new Color(0xc7f36b));
            graphics.fill(mark);
            graphics.dispose();
            ImageIO.write(image,"png",Path.of("src/main/resources/static/icon-"+size+".png").toFile());
        }
    }
}
