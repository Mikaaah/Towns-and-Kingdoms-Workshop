import java.awt.image.BufferedImage;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

public class Verify {
    static final String path = "assets/tnkcore/textures/gui/cleanlook/";
    static final String[] art = {"slot.png"};

    static void require(boolean valid, String msg) {
        if (!valid) throw new AssertionError(msg);
    }
    static void checkWell(BufferedImage screen, BufferedImage brush, int x, int y) {
        for(int i=0;i<16;i++) for(int j=0;j<16;j++) {
            int c = screen.getRGB(8+x+i,16+y+j);
            require((c>>>24)==255 && (c>>16&255)>(c&255), "Non-warm pixel at "+x+","+y+" + "+i+","+j);
            if((brush.getRGB(2+i,2+j)>>>24)>0)
                require(c == brush.getRGB(2+i,2+j), "Slot origin mismatch at "+x+","+y);
        }
    }
    static void check(String original, String updated, boolean isBrush) throws Exception {
        String mode = isBrush ? "brush" : "satchel";
        var before = Render.preview(original,mode);
        var after = Render.preview(updated,mode);
        try(var z=new ZipFile(updated)) {
            var brush=ImageIO.read(z.getInputStream(z.getEntry(path+art[0])));
            for (int y=0;y<22;y++) for(int x=0;x<21;x++)
                if (y<2||y>=18||x<2||x>=18) require((brush.getRGB(x,y)>>>24)==0,"Opaque brush margin");
            boolean[][] affected=new boolean[320][240];
            if (isBrush) for(int i=0;i<9;i++) {
                int x = 16+56*(i%3), y = 36+24*(i/3);
                checkWell(after,brush,x,y);
                require(before.getRGB(8+x+8,16+y+8)!=after.getRGB(8+x+8,16+y+8),"Brush slot unchanged");
                for(int a=-2;a<19;a++) for(int b=-2;b<20;b++) affected[8+x+a][16+y+b]=true;
            }
            int changed=0;
            for(int x=0;x<320;x++)for(int y=0;y<240;y++){
                if (before.getRGB(x,y)!=after.getRGB(x,y)) {
                    require(affected[x][y],"Change outside Brush palette at "+x+","+y);
                    changed++;
                }
            }
            System.out.printf("%s verified %d changed pixels, all within the Brush material slots%n",mode,changed);
        }
    }
    public static void main(String[] args) throws Exception {
        try(var a=new ZipFile(args[0]);var b=new ZipFile(args[1])){
            Set<String> allowed=new HashSet<>(Set.of("META-INF/neoforge.mods.toml"));
            for(var name:art) allowed.add(path+name);
            require(a.size()==b.size(),"Entry count");
            for(var e:Collections.list(a.entries())){
                var dst=Objects.requireNonNull(b.getEntry(e.getName()));
                try(var in=a.getInputStream(e);var out=b.getInputStream(dst)){
                    require(allowed.remove(e.getName()) != Arrays.equals(in.readAllBytes(),out.readAllBytes()),"Unexpected diff for "+e.getName());
                }
            }
            require(allowed.isEmpty(),"Missing replacement");
        }
        check(args[0],args[1],true);check(args[0],args[1],false);
    }
}
