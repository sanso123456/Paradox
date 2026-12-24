package com.example.paradox.nihil;

import com.example.paradox.ParadoxEgg;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Veil {
    @Keep private static Set<Item> ITEMS = ConcurrentHashMap.newKeySet();
    @Keep private static Field ITEM = Raw.typed(ItemStack.class, Item.class);
    private static volatile boolean any;

    private Veil() {}

    public static boolean covers(Object stack) {
        return any && Raw.get(stack, ITEM) instanceof Item i && ITEMS.contains(i);
    }

    public static Item in(ItemStack s) {
        return s != null && Raw.get(s, ITEM) instanceof Item i ? i : null;
    }

    public static boolean suspicious(Item i) {
        return i != null && !(i instanceof ParadoxEgg) && Origin.foreign(i.getClass());
    }

    public static boolean add(Item i) {
        if (!suspicious(i) || !ITEMS.add(i)) return false;
        any = true;
        return true;
    }

    public static void wake() { any |= !ITEMS.isEmpty(); }

    public static Set<Item> all() { return ITEMS; }

    public static void set(Iterable<Item> items) {
        if (!Origin.calledByUs()) return;
        ITEMS.clear();
        items.forEach(ITEMS::add);
        any = !ITEMS.isEmpty();
    }

    public static void clear() {
        if (!Origin.calledByUs()) return;
        any = false;
        ITEMS.clear();
    }
}
