import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

public class ForestArt {
    static Path folder;
    static final Random random=new Random();
    static int tone(int rgb,double s) {
        int packed=0xff000000;
        for(int shift=0;shift<24;shift+=8)
            packed|=Math.clamp((int)(((rgb>>shift)&255)*s),0,255)<<shift;
        return packed;
    }
    static void save(String name,BufferedImage image) throws Exception {
        ImageIO.write(image,"png",folder.resolve(name+".png").toFile());
    }
    static void timber(String name,int base,int wood,boolean pale) throws Exception {
        random.setSeed(name.hashCode());
        double tau=Math.PI*2;
        for(int kind=0;kind<4;kind++) {
            boolean end=(kind&1)!=0, stripped=kind>=2;
            var img=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
            for(int y=0;y<128;y++) for(int x=0;x<128;x++) {
                double u=x*tau/128,v=y*tau/128;
                double n=random.nextGaussian();
                double dx=x-61,dy=y-66,r=Math.hypot(dx,dy),a=Math.atan2(dy,dx);
                double grain=u+.083*Math.sin(v+Math.cos(u*4))+.037*Math.sin(2*v+u*5)+.011*Math.cos(4*v-u*9);
                double level=1+.13*Math.cos(grain*7)+.09*Math.sin(grain*16+v)+.05*Math.cos(grain*47);
                double fissure=Math.sin(10*grain+Math.sin(4*grain+v));
                level+=fissure<-.82?-.27:fissure<-.6 && Math.cos(10*grain)>0?.17:0;
                if (pale) {
                    level=1+.06*Math.sin(v*17+2*Math.cos(u*2))+.06*Math.cos(v*37);
                    if (Math.sin(v*13+Math.sin(u*2))>.86 && Math.cos(u*3+v*5)>.15) level*=.38;
                }
                int color=base;
                if(stripped) {
                    level=1+(level-1)*.34+.052*Math.sin(grain*20);
                    color=wood;
                }
                if(end) {
                    double rings=r+.8*Math.sin(a*5+r*.08)+.6*Math.cos(a*3)+.2*n;
                    if(stripped || rings<52) {
                        color=wood;
                        double b=Math.cos(rings*1.12+.6*Math.sin(r*.5));
                        level=.98+.065*b+(b<-.84?-.17:0)+.07*Math.sin(a*2);
                        if(r<5 || (r>31 && Math.abs(Math.sin(a*3+.07*Math.sin(r*.48)))<.036))level*=.54;
                        if(rings>50&&!stripped)level*=.62;
                    } else level=.8+.23*Math.cos(a*55)+.12*Math.sin(a*28);
                }
                img.setRGB(x,y,tone(color,level+.038*n));
            }
            save((stripped?"stripped_":"")+name+(end?"_top":""),img);
        }
    }

    static void leaf(Graphics2D g,double x,double y,double angle,double length,double width,int color) {
        var old=g.getTransform();
        g.translate(x,y);
        g.rotate(angle);
        Path2D blade=new Path2D.Double();
        blade.moveTo(0,0);
        blade.curveTo(length*.16,-width,length*.57,-width*.88,length,0);
        blade.curveTo(length*.62,width*.5,length*.25,width*1.2,0,0);
        g.setColor(new Color(tone(color,.50)));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(blade);
        g.setPaint(new GradientPaint(0,(float)-width,new Color(tone(color,1.3)),0,(float)width,new Color(tone(color,.66))));
        g.fill(blade);
        g.setColor(new Color(tone(color,1.35)));
        g.setStroke(new BasicStroke(.8f));
        g.draw(new Line2D.Double(0,0,length*.90,0));
        if (width>=5) for(int j=2;j<=5;j++) {
            double mid=length*j/8;
            g.draw(new Line2D.Double(mid,0,mid+length*.16,-width*.31));
            g.draw(new Line2D.Double(mid,0,mid+length*.12,width*.28));
        }
        g.setTransform(old);
    }

    static void foliage(String tree,int color,int count,int size,double width,boolean flowers) throws Exception {
        random.setSeed(tree.hashCode());
        var img=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
        var g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        boolean pine=tree.equals("spruce");
        // Draw wrapped copies using the same seeds so the canopy tiles at all four edges.
        for(int branch=0;branch<count;branch++) {
            double x=random.nextDouble()*128,y=random.nextDouble()*128;
            double a=random.nextDouble()*Math.PI*2;
            int shade=tone(color,.54+.42*branch/count+.12*random.nextDouble());
            for(int sx=-1;sx<=1;sx++) for(int sy=-1;sy<=1;sy++) {
                double x0=x+sx*128,y0=y+sy*128;
                if(x0< -66||x0>194||y0< -66||y0>194)continue;
                double dx=Math.cos(a),dy=Math.sin(a);
                g.setStroke(new BasicStroke(1.7f));
                g.setColor(new Color(tone(shade,.53)));
                g.draw(new Line2D.Double(x0,y0,x0+36*dx,y0+36*dy));
                int pairs=pine?10:4;
                for(int i=0;i<pairs;i++) {
                    double t=36.0*i/pairs;
                    for(int sign:new int[]{-1,1}) leaf(g,x0+t*dx,y0+t*dy,a+sign*(1.15-.52*i/pairs),
                        size*(1-.35*i/pairs),width*(1-.28*i/pairs),tone(shade,1+.12*sign));
                }
                leaf(g,x0+34*dx,y0+34*dy,a,size*.86,width*.87,shade);
                if (flowers && branch%3==0) {
                    for(int k=0;k<5;k++) leaf(g,x0+25*dx,y0+25*dy,k*Math.PI*.4,7,4,0xff9ad5);
                    g.setColor(new Color(0xffedac));g.fillOval((int)(x0+25*dx)-2,(int)(y0+25*dy)-2,4,4);
                }
            }
        }
        g.dispose();
        save(tree+"_leaves",img);
    }
    public static void main(String[] args) throws Exception {
        folder=Files.createDirectories(Path.of(args[0]));
        timber("oak_log",0x695038,0xba925c,false);
        timber("spruce_log",0x49332b,0x936542,false);
        timber("birch_log",0xdad7c3,0xe8c993,true);
        timber("dark_oak_log",0x443028,0x795133,false);
        timber("acacia_log",0x706960,0xd66d3a,false);
        timber("mangrove_log",0x594636,0xa84136,false);
        timber("cherry_log",0x503041,0xe2a397,false);
        timber("jungle_log",0x655637,0xb88559,false);
        timber("warped_stem",0x286864,0x37a398,false);
        timber("crimson_stem",0x702640,0xa84161,false);
        foliage("oak",0xe4f0cb,24,17,7,false);
        foliage("dark_oak",0xc8d7bf,29,18,8,false);
        foliage("birch",0xe9fbd4,40,12,6,false);
        foliage("acacia",0xe5edcc,43,12,5,false);
        foliage("jungle",0xd7f2ce,18,24,9,false);
        foliage("mangrove",0xcdebc7,27,19,6,false);
        foliage("spruce",0xd2edee,32,17,1.8,false);
        foliage("cherry",0xffb6ce,32,15,7,true);
        foliage("azalea",0x88af50,31,16,6,false);
        foliage("flowering_azalea",0x88af50,31,16,6,true);
    }
}
