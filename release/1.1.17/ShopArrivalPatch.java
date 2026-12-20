import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import jdk.internal.org.objectweb.asm.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/**
 * Targeted patch for the Workshop 1.1.16 release. ASM is a build tool only.
 * All other methods, including Waystones access checks and safeDestination,
 * are copied from the verified release.
 */
public final class ShopArrivalPatch {
    static final String PKG = "nl/townsandkingdoms/core/market/";
    static final String STONE = PKG + "TradeStoneEntity";
    static final String TARGET = PKG + "TradeService$1";
    static final String WAYSTONE = "net/blay09/mods/waystones/api/Waystone";
    static final String TAG = "net/minecraft/nbt/CompoundTag";
    static final String LEVEL = "net/minecraft/server/level/ServerLevel";
    static final String UUID = "Ljava/util/UUID;";
    static final String POS = "Lnet/minecraft/core/BlockPos;";
    static final String PENDING = "loadingShopId";

    // Capture only when deserializing a new entity from a chunk. A tag applied
    // to an entity already in the world must never enable the fallback.
    static void remember(MethodVisitor m) {
        clear(m);
        Label done = new Label();
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKEVIRTUAL, STONE, "hasLevel", "()Z", false);
        m.visitJumpInsn(IFNE, done);
        m.visitVarInsn(ALOAD, 1);
        m.visitLdcInsn("UUID");
        m.visitMethodInsn(INVOKEVIRTUAL, TAG, "hasUUID", "(Ljava/lang/String;)Z", false);
        m.visitJumpInsn(IFEQ, done);
        m.visitVarInsn(ALOAD, 0);
        m.visitVarInsn(ALOAD, 1);
        m.visitLdcInsn("UUID");
        m.visitMethodInsn(INVOKEVIRTUAL, TAG, "getUUID", "(Ljava/lang/String;)" + UUID, false);
        m.visitFieldInsn(PUTFIELD, STONE, PENDING, UUID);
        m.visitLabel(done);
    }

    static void clear(MethodVisitor m) {
        m.visitVarInsn(ALOAD, 0);
        m.visitInsn(ACONST_NULL);
        m.visitFieldInsn(PUTFIELD, STONE, PENDING, UUID);
    }

    // Reject removed entities. A valid live Waystone is always authoritative.
    // The pending UUID exists only between loadAdditional and onLoad.
    static void matcher(ClassVisitor cv) {
        MethodVisitor m = cv.visitMethod(0, "matchesShopId", "(" + UUID + ")Z", null, null);
        m.visitCode();
        Label reject = new Label(), loading = new Label(), compare = new Label();
        m.visitVarInsn(ALOAD, 1);
        m.visitJumpInsn(IFNULL, reject);
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKEVIRTUAL, STONE, "isRemoved", "()Z", false);
        m.visitJumpInsn(IFNE, reject);
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKEVIRTUAL, STONE, "getWaystone", "()L" + WAYSTONE + ";", false);
        m.visitVarInsn(ASTORE, 2);
        m.visitVarInsn(ALOAD, 1);
        m.visitVarInsn(ALOAD, 2);
        m.visitMethodInsn(INVOKEINTERFACE, WAYSTONE, "isValid", "()Z", true);
        m.visitJumpInsn(IFEQ, loading);
        m.visitVarInsn(ALOAD, 2);
        m.visitMethodInsn(INVOKEINTERFACE, WAYSTONE, "getWaystoneUid", "()" + UUID, true);
        m.visitJumpInsn(GOTO, compare);
        m.visitLabel(loading);
        m.visitVarInsn(ALOAD, 0);
        m.visitFieldInsn(GETFIELD, STONE, PENDING, UUID);
        m.visitLabel(compare);
        m.visitMethodInsn(INVOKEVIRTUAL, "java/util/UUID", "equals", "(Ljava/lang/Object;)Z", false);
        m.visitInsn(IRETURN);
        m.visitLabel(reject);
        m.visitInsn(ICONST_0);
        m.visitInsn(IRETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
    }

    static void validateTarget(MethodVisitor m) {
        m.visitCode();
        Label start = new Label(), reject = new Label();
        m.visitLabel(start);
        m.visitLineNumber(92, start);
        m.visitVarInsn(ALOAD, 1);
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKEVIRTUAL, TARGET, "getPos", "()" + POS, false);
        m.visitMethodInsn(INVOKEVIRTUAL, LEVEL, "getBlockEntity",
                "(" + POS + ")Lnet/minecraft/world/level/block/entity/BlockEntity;", false);
        m.visitVarInsn(ASTORE, 2);
        m.visitVarInsn(ALOAD, 2);
        m.visitTypeInsn(INSTANCEOF, STONE);
        m.visitJumpInsn(IFEQ, reject);
        m.visitVarInsn(ALOAD, 2);
        m.visitTypeInsn(CHECKCAST, STONE);
        m.visitVarInsn(ALOAD, 0);
        m.visitFieldInsn(GETFIELD, TARGET, "val$targetId", UUID);
        m.visitMethodInsn(INVOKEVIRTUAL, STONE, "matchesShopId", "(" + UUID + ")Z", false);
        m.visitInsn(IRETURN);
        m.visitLabel(reject);
        m.visitInsn(ICONST_0);
        m.visitInsn(IRETURN);
        m.visitMaxs(0, 0);
        m.visitEnd();
    }

    static byte[] patch(String owner, byte[] input) {
        ClassReader reader = new ClassReader(input);
        if (!reader.getClassName().equals(owner)) throw new IllegalStateException(owner);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES);
        List<String> changed = new ArrayList<>();
        reader.accept(new ClassVisitor(ASM8, writer) {
            @Override public MethodVisitor visitMethod(int flags, String name, String desc, String sig, String[] errors) {
                MethodVisitor out = super.visitMethod(flags, name, desc, sig, errors);
                if (owner.equals(TARGET) && name.equals("isValidInLevel") && desc.equals("(L" + LEVEL + ";)Z")) {
                    changed.add(name);
                    validateTarget(out);
                    return null;
                }
                if (!owner.equals(STONE)) return out;
                if (name.equals("loadAdditional") && desc.equals("(L" + TAG + ";Lnet/minecraft/core/HolderLookup$Provider;)V")) {
                    return new MethodVisitor(ASM8, out) {
                        @Override public void visitInsn(int opcode) {
                            if (opcode == RETURN) {
                                changed.add(name);
                                remember(mv);
                            }
                            super.visitInsn(opcode);
                        }
                    };
                }
                if (name.equals("onLoad") && desc.equals("()V")) {
                    return new MethodVisitor(ASM8, out) {
                        @Override public void visitCode() {
                            super.visitCode();
                            changed.add(name);
                            clear(mv);
                        }
                    };
                }
                return out;
            }
            @Override public void visitEnd() {
                if (owner.equals(STONE)) {
                    super.visitField(ACC_PRIVATE | ACC_TRANSIENT, PENDING, UUID, null, null).visitEnd();
                    matcher(cv);
                }
                super.visitEnd();
            }
        }, 0);
        if (!changed.equals(owner.equals(STONE) ? List.of("onLoad", "loadAdditional") : List.of("isValidInLevel")))
            throw new IllegalStateException("Unexpected methods " + changed);
        return writer.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile jar = new ZipFile(args[0])) {
            for (String owner : List.of(STONE, TARGET)) {
                String entry = owner + ".class";
                byte[] original = jar.getInputStream(jar.getEntry(entry)).readAllBytes();
                Path result = Path.of(args[1]).resolve(entry);
                Files.createDirectories(result.getParent());
                Files.write(result, patch(owner, original));
            }
        }
    }
}
