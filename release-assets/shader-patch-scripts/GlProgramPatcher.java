import org.objectweb.asm.*;
import java.nio.file.*;

public class GlProgramPatcher {
    static final String NAME = "bindUniform";
    static final String DESC = "(Ljava/lang/String;Ljava/util/function/IntFunction;)Lnet/caffeinemc/mods/sodium/client/gl/shader/uniform/GlUniform;";

    public static void main(String[] args) throws Exception {
        byte[] in = Files.readAllBytes(Paths.get(args[0]));
        ClassReader cr = new ClassReader(in);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
        final boolean[] done = {false};
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(acc, name, desc, sig, ex);
                if (name.equals(NAME) && desc.equals(DESC)) {
                    // Generate a branchless body: return factory.apply(glGetUniformLocation(handle(), name));
                    // When the uniform is missing, glGetUniformLocation returns -1 and the factory
                    // produces a uniform whose GL location is -1; all glUniform*(-1, ...) calls are
                    // guaranteed no-ops by the OpenGL spec. This mirrors Sodium 0.9.2 behavior
                    // (graceful degradation instead of NullPointerException).
                    mv.visitCode();
                    mv.visitVarInsn(Opcodes.ALOAD, 2); // factory
                    mv.visitVarInsn(Opcodes.ALOAD, 0); // this
                    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL,
                            "net/caffeinemc/mods/sodium/client/gl/shader/GlProgram", "handle", "()I", false);
                    mv.visitVarInsn(Opcodes.ALOAD, 1); // name
                    mv.visitMethodInsn(Opcodes.INVOKESTATIC,
                            "org/lwjgl/opengl/GL20C", "glGetUniformLocation", "(ILjava/lang/CharSequence;)I", false);
                    mv.visitMethodInsn(Opcodes.INVOKEINTERFACE,
                            "java/util/function/IntFunction", "apply", "(I)Ljava/lang/Object;", true);
                    mv.visitTypeInsn(Opcodes.CHECKCAST,
                            "net/caffeinemc/mods/sodium/client/gl/shader/uniform/GlUniform");
                    mv.visitInsn(Opcodes.ARETURN);
                    mv.visitMaxs(0, 0);
                    mv.visitEnd();
                    done[0] = true;
                    // Swallow the original method body so only our generated body remains.
                    return new MethodVisitor(Opcodes.ASM9, null) {};
                }
                return mv;
            }
        };
        cr.accept(cv, 0);
        if (!done[0]) throw new IllegalStateException("bindUniform not found!");
        Files.write(Paths.get(args[1]), cw.toByteArray());
        System.out.println("patched bindUniform -> " + args[1]);
    }
}
