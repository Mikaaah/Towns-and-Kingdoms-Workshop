import static org.objectweb.asm.Opcodes.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.io.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

// Test-only adapter. Load the JAR's existing rendering code and substitute a CPU drawing target.
public class Render extends ClassLoader {
    static final String core="nl.townsandkingdoms.core.";
    static final String style=core+"client.WorkshopStyle";
    static final String screen=core+"construction.client.KitScreen";
    static final String layout=core+"construction.KitLayout";
    static final int left=8,top=16;
    static final Map<String,BufferedImage> textures=new HashMap<>();
    static ZipFile jar;
    static final Set<String> paint=Set.of("texture","frame","makeFrame","at","inner","near",
        "nine","inventory","workbench","satchelStorage","slot","selectedSlot","inset","loomPanel",
        "control","panel","<clinit>","lambda$frame$1");

    protected Class<?> findClass(String name) throws ClassNotFoundException {
        if(!Set.of(screen,style,layout,style+"$Frame").contains(name)) throw new ClassNotFoundException(name);
        try(var in=jar.getInputStream(jar.getEntry(name.replace('.','/')+".class"))){
            var out=new ClassWriter(0);
            var remap=new ClassRemapper(out,new Remapper(){
                @Override public String map(String n){
                    if (n.startsWith("net/minecraft/")||n.startsWith("com/mojang/")||n.endsWith("/KitMenu"))
                        return "Render$"+n.substring(n.lastIndexOf('/')+1);
                    return n;
                }
            });
            new ClassReader(in).accept(new ClassVisitor(ASM9,remap){
                @Override public FieldVisitor visitField(int a,String n,String d,String s,Object v){
                    if(name.equals(screen)) return null;
                    return super.visitField(a,n,d,s,v);
                }
                @Override public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){
                    if(name.equals(screen)&&!n.equals("<init>")&&!n.equals("renderBg"))return null;
                    if(name.equals(style)&&n.equals("title")){
                        var m=super.visitMethod(a,n,d,s,e);
                        m.visitCode();m.visitInsn(RETURN);m.visitMaxs(0,5);m.visitEnd();
                        return null;
                    }
                    if(name.equals(style)&&!paint.contains(n))return null;
                    return super.visitMethod(a,n,d,s,e);
                }
            },ClassReader.SKIP_DEBUG);
            byte[] cls=out.toByteArray();
            return defineClass(name,cls,0,cls.length);
        } catch(IOException e){throw new ClassNotFoundException(name,e);}
    }
    public record ResourceLocation(String id){
        public static ResourceLocation parse(String id){return new ResourceLocation(id);}
    }
    public static class NativeImage {
        BufferedImage pixels;
        public NativeImage(int w,int h,boolean clear){pixels=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);}
        public void setPixelRGBA(int x,int y,int c){
            pixels.setRGB(x,y,(c&0xff00ff00)|((c&255)<<16)|((c>>16)&255));
        }
    }
    public record DynamicTexture(NativeImage img){}
    public static class TextureManager{
        public ResourceLocation register(String id,DynamicTexture tex){
            textures.put(id,tex.img.pixels);return new ResourceLocation(id);
        }
    }
    public static class Minecraft{
        public static Minecraft getInstance(){return new Minecraft();}
        public TextureManager getTextureManager(){return new TextureManager();}
    }
    public static class Font{}
    public static class Component{}
    public static class GuiGraphics{
        final BufferedImage pixels=new BufferedImage(320,240,BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g=pixels.createGraphics();
        public void blit(ResourceLocation where,int x,int y,float u,float v,int w,int h,int tw,int th){
            blit(where,x,y,w,h,u,v,w,h,tw,th);
        }
        public void blit(ResourceLocation where,int x,int y,int w,int h,float u,float v,int sw,int sh,int tw,int th){
            var tex=textures.computeIfAbsent(where.id,id->{
                String file="assets/"+id.replace(':','/');
                try(var in=jar.getInputStream(Objects.requireNonNull(jar.getEntry(file),file))){
                    return ImageIO.read(in);
                }catch(IOException ex){throw new UncheckedIOException(ex);}
            });
            if(tex.getWidth()!=tw||tex.getHeight()!=th)throw new IllegalArgumentException(where+" must be "+tw+"x"+th);
            g.drawImage(tex,x,y,x+w,y+h,(int)u,(int)v,(int)u+sw,(int)v+sh,null);
        }
        public void fill(int x,int y,int x2,int y2,int color){g.setColor(new java.awt.Color(color,true));g.fillRect(x,y,x2-x,y2-y);}
        public int drawString(Font f,String s,int x,int y,int color,boolean shadow){return 0;}
    }
    public static class AbstractContainerMenu{}
    public static class AbstractContainerScreen{
        public AbstractContainerMenu menu;
        public int leftPos=left,topPos=top,imageWidth,imageHeight,inventoryLabelY;
        public Component title;
        public Font font=new Font();
        public AbstractContainerScreen(AbstractContainerMenu menu,Inventory inv,Component title){this.menu=menu;this.title=title;}
    }
    public static class Container{}
    public static class Inventory extends Container{}
    public static class NonNullList extends ArrayList<Slot>{}
    public interface ContainerData { int get(int index); }
    public static class ItemStack{public boolean isEmpty(){return true;}}
    public static class Slot{
        public int x,y;
        public Container container;
        public Slot(int x,int y,Container c){this.x=x;this.y=y;this.container=c;}
        public ItemStack getItem(){return new ItemStack();}
    }
    public static class KitMenu extends AbstractContainerMenu{
        public boolean brush;
        public ContainerData values=i->1;
        public ItemStack owner=new ItemStack();
        public NonNullList slots=new NonNullList();
        public Slot getSlot(int i){return slots.get(i);}
    }
    public static void main(String[] args) throws Exception {
        ImageIO.write(run(args),"png",new File(args[2]));
    }
    public static BufferedImage preview(String jar, String which) throws Exception {
        return run(new String[]{jar,which,"-","widgets"});
    }
    private static BufferedImage run(String[] args) throws Exception {
        textures.clear();
        if(args.length<3||!Set.of("brush","satchel").contains(args[1]))throw new IllegalArgumentException("release.jar brush|satchel output.png [widgets]");
        try(var zip=new ZipFile(args[0])){
            jar=zip;
            var loader=new Render();
            var xy=loader.loadClass(layout);
            var sx=xy.getMethod("storageX",boolean.class,int.class);
            var sy=xy.getMethod("storageY",boolean.class,int.class);
            var menu=new KitMenu();
            menu.brush=args[1].equals("brush");
            var inv=new Inventory();var bag=new Container();
            for(int i=0;i<(menu.brush?9:27);i++) menu.slots.add(new Slot((int)sx.invoke(null,menu.brush,i),(int)sy.invoke(null,menu.brush,i),bag));
            for(int i=0;i<36;i++) menu.slots.add(new Slot(16+18*(i%9),i<27?130+18*(i/9):188,inv));
            var kit=loader.loadClass(screen);
            var instance=kit.getConstructor(KitMenu.class,Inventory.class,Component.class).newInstance(menu,inv,new Component());
            var bg=kit.getDeclaredMethod("renderBg",GuiGraphics.class,float.class,int.class,int.class);bg.setAccessible(true);
            var gui=new GuiGraphics();
            bg.invoke(instance,gui,0f,-1,-1);
            if(args.length>3&&args[3].equals("widgets")){
                var btn=loader.loadClass(style).getDeclaredMethod("control",GuiGraphics.class,int.class,int.class,int.class,int.class,boolean.class,boolean.class);
                if(menu.brush)for(int i=0;i<9;i++){
                    var slot=menu.getSlot(i);
                    for(int offset:new int[]{24,38})btn.invoke(null,gui,left+slot.x+offset,top+slot.y+10,11,11,false,true);
                }
                for(int y=menu.brush?38:86;y<=86;y+=24)btn.invoke(null,gui,left+198,top+y,92,18,false,true);
                btn.invoke(null,gui,left+246,top-4,14,14,false,true);
            }
            gui.g.dispose();
            return gui.pixels;
        }
    }
}
