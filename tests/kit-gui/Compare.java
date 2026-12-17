import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

// A GUI-scale swatch board. The JAR renders the backgrounds into in-memory targets.
public class Compare {
    static BufferedImage glyphs;
    static final Color cream = new Color(0xf4ebe5);
    static void label(Graphics2D g,String name,int x,int y) {
        g.setColor(cream);
        for (char c : name.toCharArray()) {
            if(c==' ') { x += 3; continue; }
            int id=c=='×'?94:c-33;
            int u=(id%16)*10,v=(id/16)*8,w=0;
            for(int i=0;i<10;i++) for(int j=0;j<8;j++)
                if((glyphs.getRGB(u+i,v+j)>>>24) > 0) {g.fillRect(x+i,y+j,1,1);w=i+1;}
            x+=w+1;
        }
    }
    static void view(Graphics2D g, BufferedImage a,int y,int h,int base) {
        g.drawImage(a,0,base,184,base+h,12,16+y,196,16+y+h,null);
    }
    static void controls(Graphics2D g, int x,int y) {
        label(g,"×1",x+24,y+1);
        g.setColor(cream);
        g.fillRect(x+27,y+16,5,1);
        g.fillRect(x+41,y+16,5,1);
        g.fillRect(x+43,y+14,1,5);
    }
    static void pane(Graphics2D parent, String jar, int x, String title) throws Exception {
        try(var z=new ZipFile(jar)){glyphs=ImageIO.read(z.getInputStream(z.getEntry("assets/tnkcore/textures/font/menu.png")));}
        var brush = Render.preview(jar, "brush");
        var satchel = Render.preview(jar, "satchel");
        Graphics2D g=(Graphics2D)parent.create();
        g.translate(x,0);
        g.setColor(cream);
        g.setFont(new Font("SansSerif",Font.BOLD,26));
        g.drawString(title,0,40);
        g.translate(0,60);g.scale(3,3);
        view(g,brush,16,96,0);
        label(g,"Material Palette",8,4);
        for(int i=0;i<9;i++)controls(g,12+i%3*56,20+i/3*24);
        g.translate(0,100);
        view(g,satchel,16,96,0);
        label(g,"Building Materials",8,4);
        g.translate(0,100);
        view(g,satchel,110,98,0);
        label(g,"Inventory",12,7);
        g.dispose();
    }
    public static void main(String[] args) throws Exception {
        BufferedImage board=new BufferedImage(1176,978,BufferedImage.TYPE_INT_RGB);
        var g=board.createGraphics();
        g.setColor(new Color(0x191821));g.fillRect(0,0,1176,978);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        pane(g,args[0],24,"Workshop 1.1.15");
        pane(g,args[1],600,"Workshop 1.1.16");
        g.dispose();
        ImageIO.write(board,"png",new File(args[2]));
    }
}
