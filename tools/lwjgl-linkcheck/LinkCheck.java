import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Static link check: finds every reference to org/lwjgl/** made by the "target" jars
 * (e.g. the Minecraft client) and reports the ones that the "provider" jars (e.g. the
 * LWJGL shipped inside the MineQuest APK) cannot satisfy.
 *
 * Usage: java LinkCheck.java --target a.jar [b.jar ...] --provider x.jar [y.jar ...] [--prefix org/lwjgl/]
 * Needs JDK 24+ (java.lang.classfile).
 */
public class LinkCheck {
    record Member(String name, String desc) {}

    static final class Info {
        String superName;
        List<String> interfaces = new ArrayList<>();
        Set<Member> methods = new HashSet<>();
        Set<Member> fields = new HashSet<>();
    }

    static final Map<String, Info> provided = new HashMap<>();
    static final Map<String, Set<String>> used = new TreeMap<>();
    static boolean dump = false;

    // Usage: --dump lists every member referenced under --prefix (instead of the missing ones).

    public static void main(String[] args) throws IOException {
        List<Path> targets = new ArrayList<>(), providers = new ArrayList<>();
        String prefix = "org/lwjgl/";
        List<Path> cur = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--target" -> cur = targets;
                case "--provider" -> cur = providers;
                case "--prefix" -> prefix = args[++i];
                case "--dump" -> dump = true;
                default -> cur.add(Path.of(args[i]));
            }
        }
        for (Path p : providers) readProvider(p);

        // missing class -> referencing classes; missing member -> referencing classes
        Map<String, Set<String>> missingClasses = new TreeMap<>();
        Map<String, Set<String>> missingMembers = new TreeMap<>();
        int refs = 0;

        for (Path p : targets) {
            try (ZipFile zf = new ZipFile(p.toFile())) {
                for (ZipEntry e : Collections.list(zf.entries())) {
                    if (!e.getName().endsWith(".class") || e.getName().startsWith("META-INF/")) continue;
                    ClassModel cm = ClassFile.of().parse(zf.getInputStream(e).readAllBytes());
                    String self = cm.thisClass().asInternalName();
                    for (PoolEntry pe : cm.constantPool()) {
                        if (pe instanceof ClassEntry ce) {
                            String n = ce.asInternalName();
                            while (n.startsWith("[")) n = n.substring(1);
                            if (n.startsWith("L") && n.endsWith(";")) n = n.substring(1, n.length() - 1);
                            if (n.startsWith(prefix)) {
                                refs++;
                                if (!provided.containsKey(n))
                                    missingClasses.computeIfAbsent(n, k -> new TreeSet<>()).add(self);
                            }
                        } else if (pe instanceof MemberRefEntry mr) {
                            String owner = mr.owner().asInternalName();
                            if (dump && owner.startsWith(prefix))
                                used.computeIfAbsent(owner + (pe.tag() == PoolEntry.TAG_FIELDREF ? "." : "#")
                                    + mr.name().stringValue() + mr.type().stringValue(), k -> new TreeSet<>()).add(self);
                            if (!owner.startsWith(prefix) || !provided.containsKey(owner)) continue;
                            refs++;
                            boolean isField = pe.tag() == PoolEntry.TAG_FIELDREF;
                            Member m = new Member(mr.name().stringValue(), mr.type().stringValue());
                            if (!resolve(owner, m, isField))
                                missingMembers.computeIfAbsent(owner + (isField ? "." : "#") + m.name + m.desc,
                                    k -> new TreeSet<>()).add(self);
                        }
                    }
                }
            }
        }

        if (dump) {
            System.out.println("=== USED MEMBERS under " + prefix + " (" + used.size() + ") ===");
            used.forEach((k, v) -> System.out.println(k + "   <- " + sample(v)));
            return;
        }
        System.out.println("Checked " + refs + " references to " + prefix + "**");
        System.out.println("\n=== MISSING CLASSES (" + missingClasses.size() + ") ===");
        missingClasses.forEach((k, v) -> System.out.println(k + "   <- " + sample(v)));
        System.out.println("\n=== MISSING MEMBERS (" + missingMembers.size() + ") ===");
        missingMembers.forEach((k, v) -> System.out.println(k + "   <- " + sample(v)));
    }

    static String sample(Set<String> s) {
        return s.size() <= 3 ? String.join(", ", s) : String.join(", ", new ArrayList<>(s).subList(0, 3)) + " (+" + (s.size() - 3) + ")";
    }

    static boolean resolve(String owner, Member m, boolean field) {
        Deque<String> todo = new ArrayDeque<>(List.of(owner));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String c = todo.pop();
            if (!seen.add(c)) continue;
            Info i = provided.get(c);
            if (i == null) {
                // superclass/interface outside the provider (e.g. java/lang/Object): check the JDK class for real
                if (c.startsWith("java/") && jdkHas(c, m, field)) return true;
                continue;
            }
            if ((field ? i.fields : i.methods).contains(m)) return true;
            if (i.superName != null) todo.add(i.superName);
            todo.addAll(i.interfaces);
        }
        return false;
    }

    /** does the JDK class (or its supertypes) declare this member with exactly this descriptor? */
    static boolean jdkHas(String internalName, Member m, boolean field) {
        try {
            Class<?> k = Class.forName(internalName.replace('/', '.'), false, ClassLoader.getPlatformClassLoader());
            for (Class<?> c = k; c != null; c = c.getSuperclass()) {
                if (field) {
                    for (var f : c.getDeclaredFields())
                        if (f.getName().equals(m.name) && f.getType().descriptorString().equals(m.desc)) return true;
                } else {
                    for (var mm : c.getDeclaredMethods()) {
                        if (!mm.getName().equals(m.name)) continue;
                        StringBuilder d = new StringBuilder("(");
                        for (Class<?> pt : mm.getParameterTypes()) d.append(pt.descriptorString());
                        d.append(')').append(mm.getReturnType().descriptorString());
                        if (d.toString().equals(m.desc)) return true;
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {}
        return false;
    }

    static void readProvider(Path p) throws IOException {
        try (ZipFile zf = new ZipFile(p.toFile())) {
            for (ZipEntry e : Collections.list(zf.entries())) {
                if (!e.getName().endsWith(".class") || e.getName().startsWith("META-INF/")) continue;
                ClassModel cm = ClassFile.of().parse(zf.getInputStream(e).readAllBytes());
                Info i = new Info();
                i.superName = cm.superclass().map(ClassEntry::asInternalName).orElse(null);
                cm.interfaces().forEach(x -> i.interfaces.add(x.asInternalName()));
                for (MethodModel mm : cm.methods())
                    i.methods.add(new Member(mm.methodName().stringValue(), mm.methodType().stringValue()));
                for (FieldModel fm : cm.fields())
                    i.fields.add(new Member(fm.fieldName().stringValue(), fm.fieldType().stringValue()));
                provided.put(cm.thisClass().asInternalName(), i);
            }
        }
    }
}
