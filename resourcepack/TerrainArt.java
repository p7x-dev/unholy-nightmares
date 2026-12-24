import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

public class TerrainArt {
    static Path folder;
    static int seed;
    static double hash(int x,int y) {
        int n=(x*0x1f1f1f1f)^(y*0x5f356495)^seed;
        n=(n^(n>>>16))*0x7feb352d;
        n=(n^(n>>>15))*0x846ca68b;
        return (n^(n>>>16))/(double)Integer.MAX_VALUE;
    }
    static double mix(double a,double b,double t){ return a+(b-a)*t*t*(3-2*t); }
    static double noise(double x,double y,int sx,int sy) {
        x=x*sx/128; y=y*sy/128;
        int i=(int)Math.floor(x),j=(int)Math.floor(y);
        int a=Math.floorMod(i,sx),b=Math.floorMod(j,sy);
        int c=(a+1)%sx,d=(b+1)%sy;
        return mix(mix(hash(a,b),hash(c,b),x-i),mix(hash(a,d),hash(c,d),x-i),y-j);
    }
    static int tint(int rgb,double light) {
        int color=0xff000000;
        for(int i=0;i<24;i+=8) color|=Math.clamp((int)(((rgb>>i)&255)*light),0,255)<<i;
        return color;
    }
    static BufferedImage surface(String name,int base,String kind) {
        seed=name.hashCode();
        var tile=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<128;y++) for(int x=0;x<128;x++) {
            double grain=hash(x,y), mid=noise(x,y,24,24), wave=noise(x,y,4,4);
            double shade=1+.057*grain+.095*mid+.12*wave+.07*noise(x,y,8,8);
            switch(kind) {
                case "planks" -> {
                    int board=y/32;
                    double v=y+3*noise(x,y,3,7)+1.4*noise(x,y,5,4);
                    shade=1+.04*grain+.11*noise(x,v,4,50)+.075*noise(x,v,4,17)+.09*hash(0,board);
                    double knot=Math.hypot((x-20-(board*43)%78)*.42,y%32-15);
                    if(knot<8) shade-=(8-knot)*(.05+.032*Math.sin(knot*3));
                    int seam=Math.floorMod(x+board*47,128);
                    if(y%32==31||seam==0)shade*=.49;
                    else if(y%32==0||seam==1)shade*=1.24;
                }
                case "brick","cobble" -> {
                    int h=kind.equals("brick")?32:22;
                    int w=kind.equals("brick")?64:32;
                    double v=y* (h==22?132.0/128:1)+noise(x,y,8,8)*(h==22?5:1);
                    int row=(int)Math.floor(v/h);
                    double u=x+row*w*.5+noise(x,y,7,9)*(h==22?7:1.5);
                    int col=(int)Math.floor(u/w);
                    double a=u-col*w,b=v-row*h;
                    shade+=.12*hash(Math.floorMod(col,128/w),Math.floorMod(row,132/h));
                    if(Math.min(Math.min(a,b),Math.min(w-a,h-b))<1.3)shade*=.45;
                    else if(a<3||b<3)shade*=1.26;
                    else if(a>w-4||b>h-4)shade*=.78;
                }
                case "wool" -> shade=1+.10*wave+.075*mid+.06*grain+.09*Math.sin((x+y%4)*Math.PI/2);
                case "earth" -> shade+=.19*noise(x,y,42,45)+.1*grain;
                default -> {
                    double fault=Math.abs(noise(x+mid,y+wave*5,4,6)+.19*noise(x,y,9,10));
                    shade+=.08*noise(x+wave*8,y,3,14);
                    if(fault<.025 && mid>-.4)shade*=.76;
                    else if(fault<.06)shade*=1.12;
                }
            }
            tile.setRGB(x,y,tint(base,shade));
        }
        return tile;
    }
    static void tile(String name,int rgb,String type) throws Exception {
        ImageIO.write(surface(name,rgb,type),"png",folder.resolve(name+".png").toFile());
    }
    static void vein(String name,int color,int base) throws Exception {
        var tile=surface(name,base,"rock");
        var rng=new Random(name.hashCode());
        var g=tile.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(int i=0;i<9;i++){
            int cx=21+(i%3)*42+rng.nextInt(9)-4,cy=21+i/3*42+rng.nextInt(9)-4;
            if(i%3==rng.nextInt(3) && i>4) continue;
            for(int k=0;k<3;k++){
                var old=g.getTransform();
                g.translate(cx+(k==0?0:rng.nextInt(25)-12),cy+(k==0?0:rng.nextInt(25)-12));
                g.rotate(rng.nextDouble()-.5);
                int r=k==0?8+rng.nextInt(5):3+rng.nextInt(4);
                int[] x={-r,-r/3,r,r*3/4,0,-r};
                int[] y={0,-r,r/-2,r/2,r,r/2};
                g.setColor(new Color(tint(base,.41)));
                g.setStroke(new BasicStroke(4));
                g.drawPolygon(x,y,6);
                double[] light={1.45,1.22,.84,.59,.78,1.1};
                for(int f=0;f<6;f++){
                    int j=(f+1)%6;
                    g.setColor(new Color(tint(color,light[f])));
                    g.fillPolygon(new int[]{-1,x[f],x[j]},new int[]{-1,y[f],y[j]},3);
                }
                g.setColor(new Color(255,255,243,156));
                g.setStroke(new BasicStroke(1.3f));
                g.drawLine(-r,0,-r/3,-r+1);
                g.setTransform(old);
            }
        }
        g.dispose();
        ImageIO.write(tile,"png",folder.resolve(name+".png").toFile());
    }
    public static void main(String[] args) throws Exception {
        folder=Files.createDirectories(Path.of(args[0]));
        String[] woods={"oak","birch","spruce","dark_oak","jungle","cherry","mangrove","acacia","crimson","warped","bamboo"};
        int[] timber={0xb38b58,0xe2cc95,0x805939,0x4e3121,0xaf7756,0xeab4ab,0x8c4037,0xb85e3b,0x81384e,0x2a766d,0xc1ac52};
        for(int i=0;i<woods.length;i++)tile(woods[i]+"_planks",timber[i],"planks");
        tile("stone",0x818082,"rock"); tile("andesite",0x808183,"rock"); tile("tuff",0x656964,"rock");
        tile("granite",0x996953,"rock"); tile("diorite",0xb9b8b2,"rock");
        tile("cobblestone",0x777676,"cobble"); tile("stone_bricks",0x858488,"brick");
        tile("cobbled_deepslate",0x44424c,"cobble"); tile("deepslate_bricks",0x484650,"brick");
        tile("deepslate_tiles",0x35323e,"brick"); tile("deepslate",0x4a4850,"rock");
        tile("bricks",0xa35848,"brick"); tile("sand",0xe4d096,"earth"); tile("gravel",0x897d77,"earth");
        tile("dirt",0x8a5e41,"earth"); tile("netherrack",0x70342e,"cobble"); tile("end_stone",0xe5e6ae,"earth");
        tile("obsidian",0x282039,"rock"); tile("snow",0xf4faff,"rock");
        String[] dyes={"white","orange","magenta","light_blue","yellow","lime","pink","gray","light_gray","cyan","purple","blue","brown","green","red","black"};
        int[] wool={0xe4e9e9,0xf27825,0xba43ac,0x41b5dd,0xf7cb38,0x79b624,0xed8caf,0x454954,0x969493,0x16888e,0x8440b9,0x4141a3,0x72482c,0x587123,0xac3022,0x211f29};
        for(int i=0;i<dyes.length;i++)tile(dyes[i]+"_wool",wool[i],"wool");
        String[] minerals={"coal","iron","copper","gold","redstone","lapis","diamond","emerald"};
        int[] colors={0x24212a,0xe6b78b,0xd17c49,0xebaa26,0xe33542,0x3157c2,0x39dfde,0x2fc37c};
        for(int i=0;i<minerals.length;i++){
            vein(minerals[i]+"_ore",colors[i],0x818082);
            vein("deepslate_"+minerals[i]+"_ore",colors[i],0x4a4850);
        }
        vein("nether_gold_ore",0xf7bf34,0x70342e);vein("nether_quartz_ore",0xeae3d9,0x70342e);
        folder=Files.createDirectories(Path.of(args[1]));
        for(int i=2;i<args.length;i++){
            var row=args[i].split(":");
            vein(row[0]+"_ore",Integer.parseInt(row[1],16),Integer.parseInt(row[2],16));
        }
    }
}
