import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import javax.imageio.ImageIO;

/** Map the cold metal of the authored sprites to each material, retaining leather and gold. */
class InventoryArt {
    static int tint(int pixel, float[] metal) {
        if ((pixel >>> 24) == 0) return 0;
        float[] p = Color.RGBtoHSB((pixel>>16)&255, (pixel>>8)&255, pixel&255, null);
        if (p[0] < .39f || p[0] > .82f || p[1] < .13f) return pixel;
        boolean trim = p[0] > .66f;
        float hue = metal[0] + (trim ? .12f : (.5f-p[0])*.25f);
        float saturation = p[1] * (.30f + .70f*metal[1]);
        float brightness = Math.min(1f, p[2]*(.95f+.14f*metal[2]) + .06f*p[1]);
        return Color.HSBtoRGB(hue, saturation, brightness);
    }

    public static void main(String[] args) throws Exception {
        var templates = new HashMap<String, BufferedImage>();
        var input = new BufferedReader(new InputStreamReader(System.in, java.nio.charset.StandardCharsets.UTF_8));
        for (String line; (line=input.readLine())!=null;) {
            var fields = line.split("\\t",3);
            var file = Path.of(fields[2]);
            var sprite = templates.get(fields[0]);
            if (sprite==null) {
                sprite=ImageIO.read(Path.of("tools/icons",fields[0]+".png").toFile());
                if (sprite.getWidth()!=64 || sprite.getHeight()!=64) throw new IllegalArgumentException(fields[0]);
                templates.put(fields[0],sprite);
            }
            var c=new Color(Integer.parseInt(fields[1],16));
            var metal=Color.RGBtoHSB(c.getRed(),c.getGreen(),c.getBlue(),null);
            var icon=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
            for (int y=0;y<64;y++) for (int x=0;x<64;x++)
                icon.setRGB(x,y,tint(sprite.getRGB(x,y),metal));
            Files.createDirectories(file.getParent());
            ImageIO.write(icon,"png",file.toFile());
        }
    }
}
