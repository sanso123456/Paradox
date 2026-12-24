package com.example.paradox.client;

import com.example.paradox.Paradox;
import com.example.paradox.ParadoxEgg;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class Tip {
    private Tip() {}

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List lines(List in, Object stack) {
        if (in == null || !(stack instanceof ItemStack s) || !(s.getItem() instanceof ParadoxEgg)) return in;
        List out = new ArrayList();
        for (Object o : in) {
            if (o instanceof Component c && c.getString().equals(Paradox.TITLE) && !out.isEmpty()) continue;
            out.add(o);
        }
        return out;
    }
}
