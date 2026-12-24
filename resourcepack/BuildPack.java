import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Rebuild the optional art pack from the project's own Fabric assets. */
public class BuildPack {
    static final String PREFIX="assets/lycanitesreborn/textures/";
    static int TARGET=128;
    static void put(ZipOutputStream zip,String path,byte[] bytes) throws IOException {
        var entry=new ZipEntry(path);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }
    static byte[] encode(BufferedImage image) throws IOException {
        var bytes=new ByteArrayOutputStream();
        ImageIO.write(image,"png",bytes);
        return bytes.toByteArray();
    }
    static int light(int pixel,int amount) {
        int c=pixel&0xff000000;
        for(int shift=0;shift<=16;shift+=8)
            c|=Math.clamp(((pixel>>shift)&255)+amount,0,255)<<shift;
        return c;
    }
    static BufferedImage engrave(BufferedImage input,int width,int height,boolean rock) {
        var out=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        var g=out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(input,0,0,width,height,null);
        g.dispose();
        // A restrained material bevel keeps large textures readable without a per-pixel CPU pass.
        var bevel=out.createGraphics();
        bevel.setComposite(AlphaComposite.SrcAtop);
        bevel.setPaint(new GradientPaint(0,0,new Color(255,255,255,rock?8:12),width,height,new Color(0,0,0,rock?14:20)));
        bevel.fillRect(0,0,width,height);
        bevel.dispose();
        return out;
    }
    static BufferedImage seal(boolean book) {
        var canvas=new BufferedImage(TARGET,TARGET,BufferedImage.TYPE_INT_ARGB);
        var g=canvas.createGraphics();
        g.scale(TARGET/128.0,TARGET/128.0);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.rotate(book?.16:-.16,64,64);
        g.setColor(new Color(0x190f25));
        g.fillRoundRect(19,10,89,108,14,14);
        g.setPaint(new GradientPaint(0,12,new Color(0xffe6a0),0,116,new Color(0xa76735)));
        g.fillRoundRect(23,16,81,98,10,10);
        for(int y=105;y<=112;y+=3) g.drawLine(31,y,100,y);
        if(book) {
            g.setPaint(new GradientPaint(20,14,new Color(0x524061),92,98,new Color(0x120e22)));
            g.fillRoundRect(22,12,84,92,9,9);
            g.setColor(new Color(0xc69655));
            g.drawRect(34,19,65,78);
            g.drawRect(37,22,59,72);
            for(int i=0;i<4;i++) g.fillRect(22,24+21*i,10,5);
            g.setStroke(new BasicStroke(3));
            g.drawOval(46,37,40,40);
            for(int i=0;i<8;i++) {
                g.drawLine(66,29,66,42);
                g.rotate(Math.PI/4,66,57);
            }
            g.setColor(new Color(0x70ffe7));
            g.fillPolygon(new int[]{66,74,66,58},new int[]{39,57,75,57},4);
        } else {
            g.setColor(new Color(0x854330));
            g.drawRect(29,23,68,80);
            g.drawRect(32,26,62,74);
            g.setStroke(new BasicStroke(2));
            for(int y=40;y<82;y+=6) {
                g.drawLine(39,y,49,y);
                g.drawLine(53,y,83-y%5*4,y);
            }
            for(int x:new int[]{21,103}) {
                g.setColor(new Color(0x30162a));
                g.fillRoundRect(x-7,7,14,108,8,8);
                g.setPaint(new GradientPaint(x-5,0,new Color(0xffcf72),x+6,0,new Color(0x9e4426)));
                g.fillRoundRect(x-5,10,10,102,6,6);
            }
            g.setColor(new Color(0x88192b));
            g.fillPolygon(new int[]{66,89,97,83,78,67,61},new int[]{78,78,125,117,125,113,119},7);
            g.setColor(new Color(0x430f23));g.fillOval(54,63,46,46);
            g.setPaint(new GradientPaint(60,64,new Color(0xff6138),85,106,new Color(0x830026)));
            g.fillOval(56,64,42,42);
            g.setColor(new Color(0xffbb60));g.drawOval(60,68,34,34);
            g.fillOval(70,84,14,10);
            for(int i=0;i<4;i++) g.fillOval(66+6*i,i==1||i==2?74:78,5,7);
        }
        g.dispose();
        return canvas;
    }
    public static void main(String[] args) throws Exception {
        TARGET=Integer.parseInt(args[2]);
        if(TARGET<64||TARGET>2048||(TARGET&(TARGET-1))!=0) throw new IllegalArgumentException("resolution must be 64..2048 power of two");
        ImageIO.setUseCache(false);
        int count=0;
        try(var jar=new ZipFile(args[0]);var zip=new ZipOutputStream(Files.newOutputStream(Path.of(args[1])))) {
            zip.setLevel(1);
            put(zip,"pack.mcmeta",("{\"pack\":{\"pack_format\":34,\"description\":\"Unholy Nightmares • HD "+TARGET+"px | Minecraft 1.21.1\"}}").getBytes(UTF_8));
            put(zip,"pack.png",encode(seal(true)));
            var entries=jar.stream().filter(e->e.getName().startsWith(PREFIX)).toList();
            var highDetail=entries.stream().map(ZipEntry::getName).filter(name->name.endsWith("_hd.png")).collect(java.util.stream.Collectors.toSet());
            for(var e:entries) {
                String path=e.getName(),name=path.substring(PREFIX.length());
                if(!name.endsWith(".png")) continue;
                boolean authoredHd=name.endsWith("_hd.png");
                if(!authoredHd && highDetail.contains(PREFIX+name.substring(0,name.length()-4)+"_hd.png")) continue;
                if(authoredHd) { name=name.substring(0,name.length()-7)+".png"; path=PREFIX+name; }
                byte[] original;
                try(var in=jar.getInputStream(e)){original=in.readAllBytes();}
                var image=ImageIO.read(new ByteArrayInputStream(original));
                if(image==null) throw new IOException(path);
                int width=image.getWidth(),height=image.getHeight();
                var meta=jar.getEntry(path+".mcmeta");
                int edge=meta!=null?Math.min(width,height):Math.max(width,height);
                double ratio=(double)TARGET/edge;
                int outputWidth=Math.max(1,(int)Math.round(width*ratio));
                int outputHeight=Math.max(1,(int)Math.round(height*ratio));
                if(authoredHd) put(zip,path,original);
                else if(name.equals("item/closed_vessel.png")||name.equals("item/black_book.png"))
                    put(zip,path,encode(seal(name.contains("book"))));
                else if((outputWidth!=width||outputHeight!=height)
                        && !name.startsWith("font/") && !name.startsWith("guis/") && !name.startsWith("gui/")) {
                    put(zip,path,encode(engrave(image,outputWidth,outputHeight,name.startsWith("block/"))));
                } else continue;
                if(meta!=null) try(var in=jar.getInputStream(meta)){put(zip,path+".mcmeta",in.readAllBytes());}
                count++;
            }
        }
        System.out.println(count+" texture overrides");
    }
}
