import java.util.*;
import java.util.zip.*;
import java.io.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import static org.objectweb.asm.Opcodes.*;

/** Static audit. No registration of launch services or instantiation of mod classes. */
class Verify {
    static final String PKG="nl/townsandkingdoms/core/compat/xp/";
    static final List<ZipFile> files=new ArrayList<>();
    static final Map<String,ClassNode> cache=new HashMap<>();
    static final Set<String> links=new HashSet<>();
    static final Map<String,Integer> expected=Map.ofEntries(
        Map.entry("tnk$fluid",2), Map.entry("tnk$bottle",2), Map.entry("tnk$cook",2),
        Map.entry("tnk$simulate",1), Map.entry("tnk$absorb",1), Map.entry("tnk$deposit",1),
        Map.entry("tnk$withdraw",1), Map.entry("tnk$mend",1), Map.entry("tnk$convert",1),
        Map.entry("tnk$xp",1), Map.entry("tnk$levels",1));
    static int redirects,injects,calls,shadow;
    static final Set<String> found=new HashSet<>();
    static void check(boolean ok,String msg){ if(!ok) throw new AssertionError(msg); }
    static ClassNode read(String name) throws Exception {
        if(cache.containsKey(name))return cache.get(name);
        String path=name+".class"; InputStream in=null;
        if(name.startsWith("java/"))in=ClassLoader.getPlatformClassLoader().getResourceAsStream(path);
        else if(name.startsWith("org/objectweb/asm/"))in=ClassLoader.getSystemResourceAsStream(path);
        else for(ZipFile jar:files){var e=jar.getEntry(path); if(e!=null){in=jar.getInputStream(e);break;}}
        check(in!=null,"Missing link "+name);
        ClassNode c=new ClassNode();
        try(InputStream s=in){new ClassReader(s).accept(c,ClassReader.SKIP_DEBUG|(name.startsWith(PKG)||name.startsWith("net/p3pp3rf1y/")?0:ClassReader.SKIP_CODE));}
        check(c.name.equals(name),"Wrong class name "+name); cache.put(name,c); return c;
    }
    static boolean stat(int a){return(a&ACC_STATIC)!=0;}
    static Integer access(String owner,String name,String desc,boolean method,Set<String> seen) throws Exception{
        if(owner==null || !seen.add(owner))return null;
        ClassNode c=read(owner);
        if(method){for(var m:c.methods)if(m.name.equals(name)&&m.desc.equals(desc))return m.access;}
        else{for(var f:c.fields)if(f.name.equals(name)&&f.desc.equals(desc))return f.access;}
        if(name.equals("<init>"))return null;
        Integer n=access(c.superName,name,desc,method,seen);
        if(n!=null)return n;
        for(var i:c.interfaces){ n=access(i,name,desc,method,seen);if(n!=null)return n;}
        return null;
    }
    static void checkLink(String owner,String name,String desc,boolean method,boolean isStatic) throws Exception{
        if(owner.startsWith("["))return;
        String link=owner+"."+name+desc;
        Integer acc=access(owner,name,desc,method,new HashSet<>());
        check(acc!=null,"Unresolved member: "+link);
        check(stat(acc)==isStatic,"Wrong static access: "+link);
        links.add(link);
    }
    static void checkType(Type x)throws Exception{
        switch(x.getSort()){
            case Type.METHOD -> {for(Type a:x.getArgumentTypes())checkType(a);checkType(x.getReturnType());}
            case Type.ARRAY -> checkType(x.getElementType());
            case Type.OBJECT -> read(x.getInternalName());
        }
    }
    static void checkHandle(Handle h)throws Exception{
        checkLink(h.getOwner(),h.getName(),h.getDesc(),h.getTag()>=H_INVOKEVIRTUAL,h.getTag()==H_INVOKESTATIC||h.getTag()==H_GETSTATIC||h.getTag()==H_PUTSTATIC);
    }
    static void verifyCode(ClassNode c)throws Exception{
        check(c.version<=V21,"Requires Java newer than 21: "+c.name);
        read(c.superName);for(String i:c.interfaces)read(i);
        for(FieldNode f:c.fields)checkType(Type.getType(f.desc));
        for(MethodNode m:c.methods){
            checkType(Type.getMethodType(m.desc));
            new Analyzer<>(new BasicVerifier()).analyze(c.name,m);
            for(AbstractInsnNode ins:m.instructions){
                if(ins instanceof MethodInsnNode q)checkLink(q.owner,q.name,q.desc,true,q.getOpcode()==INVOKESTATIC);
                if(ins instanceof FieldInsnNode q)checkLink(q.owner,q.name,q.desc,false,q.getOpcode()==GETSTATIC||q.getOpcode()==PUTSTATIC);
                if(ins instanceof TypeInsnNode q)checkType(Type.getObjectType(q.desc));
                if(ins instanceof LdcInsnNode q && q.cst instanceof Type t)checkType(t);
                if(ins instanceof InvokeDynamicInsnNode q){
                    checkHandle(q.bsm);
                    for(Object v:q.bsmArgs)if(v instanceof Handle h)checkHandle(h);
                }
            }
        }
    }
    @SuppressWarnings("unchecked")
    static <T> T prop(AnnotationNode a,String n,T def){
        if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(n))return(T)a.values.get(i+1);
        return def;
    }
    static boolean shadowed(List<AnnotationNode> ann){return ann!=null&&ann.stream().anyMatch(a->a.desc.endsWith("/Shadow;"));}
    static void inspectMixin(ClassNode c)throws Exception{
        var mix=c.invisibleAnnotations.stream().filter(z->z.desc.endsWith("/Mixin;")).findFirst().orElseThrow();
        var type=prop(mix,"value",List.<Type>of()).getFirst();
        var t=read(type.getInternalName());
        check(t.name.startsWith("net/p3pp3rf1y/sophisticatedcore/"),"Unexpected mixin target "+t.name);
        for(FieldNode f:c.fields)if(shadowed(f.visibleAnnotations)||shadowed(f.invisibleAnnotations)){checkLink(t.name,f.name,f.desc,false,stat(f.access));shadow++;}
        for(MethodNode m:c.methods){
            if(shadowed(m.visibleAnnotations)||shadowed(m.invisibleAnnotations)){checkLink(t.name,m.name,m.desc,true,stat(m.access));shadow++;}
            if(m.visibleAnnotations==null)continue;
            for(var ann:m.visibleAnnotations){
                boolean redirect=ann.desc.endsWith("/Redirect;");
                if(!redirect&&!ann.desc.endsWith("/Inject;"))continue;
                List<String> methods=prop(ann,"method",List.<String>of());int need=prop(ann,"require",1);
                Object at=prop(ann,"at",(Object)null);if(at instanceof List<?> list)at=list.getFirst();
                String target=prop((AnnotationNode)at,"target","");int count=0;
                Set<String> matched=new HashSet<>();
                for(var tm:t.methods){
                    if(!methods.contains(tm.name)&&!methods.contains(tm.name+tm.desc))continue;
                    check(stat(m.access)==stat(tm.access),"Static context mismatch "+m.name);
                    if(!redirect){
                        check("HEAD".equals(prop((AnnotationNode)at,"value","")),"Unknown injection point");
                        String callback=tm.desc.endsWith(")V")?"CallbackInfo":"CallbackInfoReturnable";
                        String signature=tm.desc.substring(0,tm.desc.indexOf(')'))+"Lorg/spongepowered/asm/mixin/injection/callback/"+callback+";)V";
                        check(m.desc.equals(signature),"Wrong callback descriptor "+m.name+": "+signature);
                        count++; matched.add(tm.name); continue;
                    }
                    for(AbstractInsnNode ins:tm.instructions){
                        String id=null,signature=null;
                        if(ins instanceof MethodInsnNode mi){
                            id="L"+mi.owner+";"+mi.name+mi.desc;
                            signature=mi.getOpcode()==INVOKESTATIC?mi.desc:"(L"+mi.owner+";"+mi.desc.substring(1);
                        }
                        if(ins instanceof FieldInsnNode fi){
                            id="L"+fi.owner+";"+fi.name+":"+fi.desc;
                            if(fi.getOpcode()==GETSTATIC)signature="()"+fi.desc;
                        }
                        if(target.equals(id)){
                            check(m.desc.equals(signature),"Wrong redirect descriptor "+m.name+": "+signature);
                            count++;matched.add(tm.name);
                        }
                    }
                }
                check(count==need&&count==expected.getOrDefault(m.name,-1)&&matched.size()==methods.size(),"Mixin target mismatch "+m.name+": count="+count+", required="+need);
                check(found.add(m.name),"Duplicate injection "+m.name);
                if(redirect){redirects++;calls+=count;}else injects++;
                System.out.printf("  %-23s %-15s %s x%d%n",t.name.substring(t.name.lastIndexOf('/')+1),m.name,redirect?"redirect":"HEAD",count);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        for(String a:args)files.add(new ZipFile(a));
        var classes=files.getFirst().stream().map(ZipEntry::getName).filter(q->q.startsWith(PKG)&&q.endsWith(".class")).sorted().toList();
        for(String n:classes){ClassNode c=read(n.substring(0,n.length()-6));verifyCode(c);if(n.endsWith("Mixin.class"))inspectMixin(c);}
        check(found.equals(expected.keySet())&&redirects==8&&calls==11&&injects==3&&shadow==2,"Missing mixin sites");
        System.out.printf("Bytecode OK. %d integration classes, %d distinct member links, %d redirects at %d sites, %d HEAD callbacks, %d shadows.%n",classes.size(),links.size(),redirects,calls,injects,shadow);
    }
}
