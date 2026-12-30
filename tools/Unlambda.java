import java.nio.file.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.GeneratorAdapter;
import org.objectweb.asm.commons.Method;

/**
 * Turns every "invokedynamic" lambda in the given class folders into an ordinary class. Android has no LambdaMetafactory:
 * dx passes such code through without a word and the app dies when it gets there. The Kotlin library is full of it.
 * Stops the build at anything of that kind it doesn't know. Classes for a newer Java than 8 (ONNX Runtime) are made Java 8 ones,
 * which is all dx reads: there a class can't use the private parts of the one it sits in, so they lose the word. Usage: java -cp asm.jar:asm-commons.jar Unlambda.java folder...
 */
class Unlambda {
    public static void main(String[] dirs) throws Exception {
        int n = 0;
        for (String d : dirs) {
            List<Path> all;
            try (var s = Files.walk(Path.of(d))) { all = s.filter(p -> p.toString().endsWith(".class")).toList(); }
            for (Path p : all) n += new Unlambda().fix(p);
        }
        System.out.println("unlambda: " + n + " lambdas written out");
    }

    private int made = 0;

    private int fix(Path file) throws Exception {
        ClassReader in = new ClassReader(java8(file));
        String me = in.getClassName();
        // The bodies are private methods, which another class can't call
        Set<String> open = new HashSet<>();
        ClassWriter out = new ClassWriter(0);
        ClassVisitor lambdas = new ClassVisitor(Opcodes.ASM9, out) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, desc, sig, ex)) {
                    @Override public void visitInvokeDynamicInsn(String sam, String make, Handle by, Object... a) {
                        if (!by.getOwner().equals("java/lang/invoke/LambdaMetafactory") || !by.getName().equals("metafactory"))
                            throw new IllegalStateException(me + "." + name + " uses " + by.getOwner() + "." + by.getName());
                        String type = me + "$$Lambda" + made++;
                        Handle body = (Handle) a[1];
                        if (body.getOwner().equals(me)) open.add(body.getName() + body.getDesc());
                        try { Files.write(file.resolveSibling(type.substring(type.lastIndexOf('/') + 1) + ".class"), lambda(type, sam, make, (Type) a[0], body, (Type) a[2])); }
                        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, type, "make", make, false);
                    }
                };
            }
        };
        in.accept(lambdas, 0);
        if (made == 0) return 0;
        ClassWriter last = new ClassWriter(0);
        new ClassReader(out.toByteArray()).accept(new ClassVisitor(Opcodes.ASM9, last) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                if (open.contains(name + desc) && (access & Opcodes.ACC_PRIVATE) != 0) {
                    if ((access & Opcodes.ACC_STATIC) == 0) throw new IllegalStateException(me + "." + name + ": private body with a this");
                    access &= ~Opcodes.ACC_PRIVATE;
                }
                return super.visitMethod(access, name, desc, sig, ex);
            }
        }, 0);
        Files.write(file, last.toByteArray());
        return made;
    }

    private static byte[] java8(Path file) throws Exception {
        byte[] b = Files.readAllBytes(file); ClassReader in = new ClassReader(b);
        if (in.readUnsignedShort(6) <= Opcodes.V1_8) return b;
        ClassWriter w = new ClassWriter(0);
        in.accept(new ClassVisitor(Opcodes.ASM9, w) {
            @Override public void visit(int version, int access, String name, String sig, String up, String[] faces) { super.visit(Opcodes.V1_8, access, name, sig, up, faces); }
            @Override public void visitNestHost(String host) { }
            @Override public void visitNestMember(String member) { }
            @Override public RecordComponentVisitor visitRecordComponent(String name, String desc, String sig) { throw new IllegalStateException(file + " is a record"); }
            @Override public FieldVisitor visitField(int access, String name, String desc, String sig, Object value) { return super.visitField(access & ~Opcodes.ACC_PRIVATE, name, desc, sig, value); }
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) { return super.visitMethod(access & ~Opcodes.ACC_PRIVATE, name, desc, sig, ex); }
        }, 0);
        Files.write(file, w.toByteArray());
        return w.toByteArray();
    }

    /** A class with the captured values as fields, a static make(captured...), and the one method, which calls body. */
    private static byte[] lambda(String name, String sam, String make, Type erased, Handle body, Type real) {
        Type self = Type.getObjectType(name); Type[] held = Type.getArgumentTypes(make);
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(Opcodes.V1_8, Opcodes.ACC_FINAL | Opcodes.ACC_SUPER | Opcodes.ACC_SYNTHETIC, name, null, "java/lang/Object", new String[] { Type.getReturnType(make).getInternalName() });
        for (int i = 0; i < held.length; i++) w.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "f" + i, held[i].getDescriptor(), null, null);

        Method init = new Method("<init>", Type.VOID_TYPE, held);
        GeneratorAdapter g = new GeneratorAdapter(0, init, null, null, w);
        g.loadThis(); g.invokeConstructor(Type.getType(Object.class), new Method("<init>", "()V"));
        for (int i = 0; i < held.length; i++) { g.loadThis(); g.loadArg(i); g.putField(self, "f" + i, held[i]); }
        g.returnValue(); g.endMethod();

        g = new GeneratorAdapter(Opcodes.ACC_STATIC, new Method("make", make), null, null, w);
        g.newInstance(self); g.dup(); g.loadArgs(); g.invokeConstructor(self, init); g.returnValue(); g.endMethod();

        g = new GeneratorAdapter(Opcodes.ACC_PUBLIC, new Method(sam, erased.getDescriptor()), null, null, w);
        Type owner = Type.getObjectType(body.getOwner()); int tag = body.getTag();
        if (tag == Opcodes.H_NEWINVOKESPECIAL) { g.newInstance(owner); g.dup(); }
        List<Type> wants = new ArrayList<>(List.of(Type.getArgumentTypes(body.getDesc())));
        if (tag == Opcodes.H_INVOKEVIRTUAL || tag == Opcodes.H_INVOKEINTERFACE) wants.add(0, owner);
        else if (tag != Opcodes.H_INVOKESTATIC && tag != Opcodes.H_NEWINVOKESPECIAL) throw new IllegalStateException(name + ": handle kind " + tag);
        for (int i = 0; i < held.length; i++) { g.loadThis(); g.getField(self, "f" + i, held[i]); }
        for (int i = 0; i < erased.getArgumentTypes().length; i++) { g.loadArg(i); turn(g, erased.getArgumentTypes()[i], real.getArgumentTypes()[i]); turn(g, real.getArgumentTypes()[i], wants.get(held.length + i)); }
        int op = tag == Opcodes.H_INVOKESTATIC ? Opcodes.INVOKESTATIC : tag == Opcodes.H_INVOKEVIRTUAL ? Opcodes.INVOKEVIRTUAL : tag == Opcodes.H_INVOKEINTERFACE ? Opcodes.INVOKEINTERFACE : Opcodes.INVOKESPECIAL;
        g.visitMethodInsn(op, body.getOwner(), body.getName(), body.getDesc(), body.isInterface());
        Type got = tag == Opcodes.H_NEWINVOKESPECIAL ? owner : Type.getReturnType(body.getDesc()), due = erased.getReturnType();
        if (due.getSort() == Type.VOID) { if (got.getSize() == 2) g.pop2(); else if (got.getSize() == 1) g.pop(); } else turn(g, got, due);
        g.returnValue(); g.endMethod(); w.visitEnd();
        return w.toByteArray();
    }

    private static boolean plain(Type t) { return t.getSort() < Type.ARRAY; }
    private static void turn(GeneratorAdapter g, Type from, Type to) {
        if (from.equals(to)) return;
        if (from.getSort() == Type.VOID) throw new IllegalStateException("nothing to return as " + to);
        if (plain(from) && plain(to)) g.cast(from, to);
        else if (plain(from)) g.valueOf(from);
        else if (plain(to)) g.unbox(to);
        else if (!to.getInternalName().equals("java/lang/Object")) g.checkCast(to);
    }
}
