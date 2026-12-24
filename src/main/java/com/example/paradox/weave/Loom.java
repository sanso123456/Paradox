package com.example.paradox.weave;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class Loom {
    private static final String OUR = "com/example/paradox/core/Threshold", GLASS = "com/example/paradox/client/Glass";
    private static final String ENTITY = "Lnet/minecraft/world/entity/Entity;";
    private static final String ACCESS = "Lnet/minecraft/world/level/entity/EntityAccess;";
    private static final String SOURCE = "Lnet/minecraft/world/damagesource/DamageSource;";
    private static final String EACH = "Ljava/util/function/Consumer;";
    private static final String UNTIL = "Lnet/minecraft/util/AbortableIterationConsumer;";

    private interface Pattern {
        boolean weave(Piece p);
    }

    private static final class Piece {
        final ClassNode node;
        final MethodNode old;
        final InsnList code = new InsnList();
        final Type[] args;
        final Type ret;
        String inner;

        Piece(ClassNode node, MethodNode old) {
            this.node = node;
            this.old = old;
            args = Type.getArgumentTypes(old.desc);
            ret = Type.getReturnType(old.desc);
        }

        boolean is(String desc, String... names) {
            if (!old.desc.equals(desc)) return false;
            for (String n : names) if (old.name.equals(n)) return true;
            return names.length == 0;
        }

        void load(int slot) { code.add(new VarInsnNode(Opcodes.ALOAD, slot)); }

        void ask(String owner, String name, String desc) {
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false));
        }

        void call() {
            load(0);
            int slot = 1;
            for (Type t : args) {
                code.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), slot));
                slot += t.getSize();
            }
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, inner, old.desc, false));
        }

        final List<TryCatchBlockNode> nets = new ArrayList<>();

        void safely() {
            LabelNode from = new LabelNode(), to = new LabelNode(), caught = new LabelNode(), fine = new LabelNode(), done = new LabelNode();
            code.add(from);
            call();
            code.add(to);
            code.add(new JumpInsnNode(Opcodes.GOTO, done));
            code.add(caught);
            code.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Throwable"}));
            code.add(new InsnNode(Opcodes.DUP));
            ask(OUR, "spare", "(Ljava/lang/Throwable;)Z");
            code.add(new JumpInsnNode(Opcodes.IFNE, fine));
            code.add(new InsnNode(Opcodes.ATHROW));
            code.add(fine);
            code.add(new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/lang/Throwable"}));
            code.add(new InsnNode(Opcodes.POP));
            code.add(done);
            code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            nets.add(new TryCatchBlockNode(from, to, caught, "java/lang/Throwable"));
        }

        void back() { code.add(new InsnNode(ret.getOpcode(Opcodes.IRETURN))); }

        void unless(String question, String desc, int value, int... slots) {
            for (int s : slots) load(s);
            ask(OUR, question, desc);
            LabelNode go = new LabelNode();
            code.add(new JumpInsnNode(Opcodes.IFEQ, go));
            switch (ret.getSort()) {
                case Type.VOID -> {}
                case Type.FLOAT -> code.add(new InsnNode(value == 0 ? Opcodes.FCONST_0 : Opcodes.FCONST_1));
                case Type.BOOLEAN, Type.INT -> code.add(new InsnNode(value == 0 ? Opcodes.ICONST_0 : Opcodes.ICONST_1));
                default -> throw new IllegalStateException(old.name + old.desc);
            }
            back();
            code.add(go);
            code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        }

        boolean guard(String question, int value, int slot) {
            unless(question, "(Ljava/lang/Object;)Z", value, slot);
            call();
            back();
            return true;
        }

        boolean filter(int slot, String name, String type) {
            load(slot);
            ask(OUR, name, "(" + type + ")" + type);
            code.add(new VarInsnNode(Opcodes.ASTORE, slot));
            call();
            back();
            return true;
        }

        int slots() { return Type.getArgumentsAndReturnSizes(old.desc) >> 2; }
    }

    private static final Map<String, Pattern> TABLE = Map.ofEntries(
            Map.entry("Lookup", Loom::lookup),
            Map.entry("TickList", p -> p.is("(" + EACH + ")V") && p.filter(1, "each", EACH)),
            Map.entry("Section", p -> p.is("(" + ACCESS + "Z)Z") && section(p)),
            Map.entry("World", Loom::world),
            Map.entry("Existence", Loom::existence),
            Map.entry("Harm", p -> p.is("(" + SOURCE + "F)Z", "hurt", "m_6469_") && harm(p)),
            Map.entry("Clock", p -> p.is("(Ljava/util/function/BooleanSupplier;)V", "tickServer", "m_5705_") && after(p, OUR, "tick", 0)),
            Map.entry("Hand", Loom::hand),
            Map.entry("Stack", p -> p.is("()Z", "isEmpty", "m_41619_") && p.guard("veiled", 1, 0)),
            Map.entry("Frame", Loom::frame),
            Map.entry("Scenery", Loom::scenery),
            Map.entry("Tooltip", p -> {
                if (!p.is("(Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;")) return false;
                p.call();
                p.load(1);
                p.ask(GLASS, "tooltip", "(Ljava/util/List;Ljava/lang/Object;)Ljava/util/List;");
                p.back();
                return true;
            }),
            Map.entry("ClientClock", p -> {
                if (!p.is("()V", "tick", "m_91398_")) return false;
                p.ask(GLASS, "beforeTick", "()V");
                p.call();
                p.ask(GLASS, "afterTick", "()V");
                p.back();
                return true;
            }));

    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        String kind = mixin.substring(mixin.lastIndexOf('.') + 1).replace("Mark", "");
        if (kind.equals("Clock")) people(node);
        if (weave(node, kind) == 0) System.err.println("[Paradox] nothing to weave in " + target + " (" + kind + ")");
    }

    public static int weave(ClassNode node, String kind) {
        Pattern pattern = TABLE.get(kind);
        if (pattern == null) return -1;
        List<MethodNode> added = new ArrayList<>();
        for (MethodNode m : node.methods) {
            if (m.name.indexOf('$') >= 0 || m.name.startsWith("<") || (m.access
                    & (Opcodes.ACC_STATIC | Opcodes.ACC_BRIDGE | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
            Piece p = new Piece(node, m);
            p.inner = free(node, m.name + "$paradox$" + node.name.substring(node.name.lastIndexOf('/') + 1), m.desc);
            if (!pattern.weave(p)) continue;
            MethodNode out = new MethodNode(m.access, m.name, m.desc, m.signature,
                    m.exceptions == null ? null : m.exceptions.toArray(new String[0]));
            out.instructions = p.code;
            out.tryCatchBlocks.addAll(p.nets);
            out.maxLocals = p.slots();
            out.maxStack = p.slots() + 4;
            m.name = p.inner;
            m.access |= Opcodes.ACC_SYNTHETIC;
            added.add(out);
        }
        node.methods.addAll(added);
        if (kind.equals("Existence") && node.name.equals("net/minecraft/world/entity/Entity")) {
            for (MethodNode m : node.methods) {
                if (!m.name.equals("<init>")) continue;
                for (org.objectweb.asm.tree.AbstractInsnNode i : m.instructions.toArray()) {
                    if (i.getOpcode() != Opcodes.RETURN) continue;
                    m.instructions.insertBefore(i, new VarInsnNode(Opcodes.ALOAD, 0));
                    m.instructions.insertBefore(i, new MethodInsnNode(Opcodes.INVOKESTATIC, OUR, "born", "(Ljava/lang/Object;)V", false));
                }
            }
        }
        if (kind.equals("Clock")) node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_VOLATILE | Opcodes.ACC_SYNTHETIC, "paradox$kept", "Ljava/lang/Object;", null, null));
        return added.size();
    }

    private static String free(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) if (m.name.equals(name) && m.desc.equals(desc)) return free(node, name + "_", desc);
        return name;
    }

    private static boolean after(Piece p, String owner, String name, int... slots) {
        if (owner.equals(OUR)) p.safely();
        else p.call();
        for (int s : slots) p.load(s);
        p.ask(owner, name, "(" + "Ljava/lang/Object;".repeat(slots.length) + ")V");
        p.back();
        return true;
    }

    private static boolean lookup(Piece p) {
        if (p.is("(I)" + ACCESS) || p.is("(Ljava/util/UUID;)" + ACCESS)) {
            p.call();
            p.ask(OUR, "one", "(Ljava/lang/Object;)Ljava/lang/Object;");
            p.code.add(new TypeInsnNode(Opcodes.CHECKCAST, "net/minecraft/world/level/entity/EntityAccess"));
            p.back();
            return true;
        }
        if (p.is("()Ljava/lang/Iterable;")) {
            p.call();
            p.ask(OUR, "all", "(Ljava/lang/Iterable;)Ljava/lang/Iterable;");
            p.back();
            return true;
        }
        if (p.ret.getSort() != Type.VOID || p.args.length < 2) return false;
        String last = p.args[p.args.length - 1].getDescriptor();
        int slot = p.slots() - 1;
        return last.equals(UNTIL) ? p.filter(slot, "until", UNTIL) : last.equals(EACH) && p.filter(slot, "each", EACH);
    }

    private static void people(ClassNode node) {
        String type = "Lnet/minecraft/server/players/PlayerList;";
        for (org.objectweb.asm.tree.MethodNode m : node.methods) {
            if ((m.access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0 || m.name.startsWith("<")) continue;
            for (org.objectweb.asm.tree.AbstractInsnNode n : m.instructions.toArray()) {
                if (n.getOpcode() != org.objectweb.asm.Opcodes.GETFIELD || !(n instanceof org.objectweb.asm.tree.FieldInsnNode f) || !f.desc.equals(type) || !f.owner.equals(node.name)) continue;
                org.objectweb.asm.tree.InsnList l = new org.objectweb.asm.tree.InsnList();
                l.add(new org.objectweb.asm.tree.MethodInsnNode(org.objectweb.asm.Opcodes.INVOKESTATIC, OUR, "people", "(Ljava/lang/Object;)Ljava/lang/Object;", false));
                l.add(new org.objectweb.asm.tree.TypeInsnNode(org.objectweb.asm.Opcodes.CHECKCAST, "net/minecraft/server/players/PlayerList"));
                m.instructions.insert(n, l);
            }
        }
    }

    private static boolean harm(Piece p) {
        p.unless("watching", "(Ljava/lang/Object;Ljava/lang/Object;)Z", 0, 0, 1);
        p.call();
        p.back();
        return true;
    }

    private static boolean section(Piece p) {
        p.load(1);
        p.code.add(new VarInsnNode(Opcodes.ILOAD, 2));
        p.ask(OUR, "refused", "(Ljava/lang/Object;Z)Z");
        LabelNode go = new LabelNode();
        p.code.add(new JumpInsnNode(Opcodes.IFEQ, go));
        p.code.add(new InsnNode(Opcodes.ICONST_0));
        p.back();
        p.code.add(go);
        p.code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        p.call();
        p.back();
        return true;
    }

    private static boolean world(Piece p) {
        if (p.is("(Ljava/util/function/BooleanSupplier;)V") && p.node.name.equals("net/minecraft/server/level/ServerLevel")) {
            p.load(0);
            p.ask(OUR, "before", "(Ljava/lang/Object;)V");
            return after(p, OUR, "level", 0);
        }
        int sort = p.ret.getSort();
        if (sort != Type.VOID && sort != Type.BOOLEAN) return false;
        int slot = 1;
        for (int i = 0; i < p.args.length && i < 2; i++) {
            if (p.args[i].getDescriptor().equals(ENTITY)) {
                boolean door = sort == Type.BOOLEAN && p.node.name.equals("net/minecraft/server/level/ServerLevel");
                return p.guard(door ? "refused" : "gone", 0, slot);
            }
            slot += p.args[i].getSize();
        }
        return false;
    }

    private static boolean existence(Piece p) {
        if (p.is("()Z", "isRemoved", "m_213877_", "isDeadOrDying", "m_21224_")) return p.guard("gone", 1, 0);
        if (p.is("()Z", "isAlive", "m_6084_", "shouldBeSaved", "m_142391_") || p.is("()F", "getHealth", "m_21223_")
                || p.is("(Lnet/minecraft/nbt/CompoundTag;)Z", "save", "m_20223_", "saveAsPassenger", "m_20086_")) {
            return p.guard("gone", 0, 0);
        }
        if (p.is("(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", "setRemoved", "m_142467_")) {
            p.unless("stays", "(Ljava/lang/Object;Ljava/lang/Object;)Z", 0, 0, 1);
            p.call();
            p.back();
            return true;
        }
        return false;
    }

    private static boolean hand(Piece p) {
        if (p.args.length != 1 || p.ret.getSort() != Type.VOID || p.args[0].getSort() != Type.OBJECT) return false;
        String n = p.args[0].getInternalName();
        return switch (n.substring(n.lastIndexOf('/') + 1)) {
            case "ServerboundUseItemPacket", "ServerboundUseItemOnPacket", "ServerboundInteractPacket",
                 "ServerboundSwingPacket", "ServerboundPlayerActionPacket" -> p.guard("acts", 0, 0);
            case "ServerboundChatCommandPacket" -> {
                p.unless("typed", "(Ljava/lang/Object;Ljava/lang/Object;)Z", 0, 0, 1);
                p.call();
                p.back();
                yield true;
            }
            default -> false;
        };
    }

    private static boolean frame(Piece p) {
        if (p.is("(FJLcom/mojang/blaze3d/vertex/PoseStack;)V", "renderLevel", "m_109089_")) return after(p, GLASS, "afterWorld");
        return p.is("(FJZ)V", "render", "m_109093_") && after(p, GLASS, "afterAll");
    }

    private static boolean scenery(Piece p) {
        if (!p.old.desc.startsWith("(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;")
                || !p.old.desc.endsWith("Lorg/joml/Matrix4f;)V")) return false;
        return after(p, GLASS, "scenery", 1, 6, p.slots() - 1);
    }

    public void onLoad(String mixinPackage) {}
    public String getRefMapperConfig() { return null; }
    public boolean shouldApplyMixin(String target, String mixin) { return true; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
