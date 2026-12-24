package com.example.paradox;

import com.example.paradox.nihil.Keep;
import com.example.paradox.net.Wire;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Paradox.MODID)
public class Paradox {
    public static final String MODID = "paradox";
    public static final String TITLE = "Paradox";

    @Keep public static DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    @Keep public static DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    @Keep public static RegistryObject<EntityType<ParadoxBody>> BODY = TYPES.register("paradox",
            () -> EntityType.Builder.<ParadoxBody>of(ParadoxBody::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).noSave().fireImmune().clientTrackingRange(10).updateInterval(1).build("paradox"));

    @Keep public static RegistryObject<Item> EGG = ITEMS.register("paradox_spawn_egg",
            () -> new ParadoxEgg(new Item.Properties().stacksTo(16).fireResistant()));

    @Keep public static DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    @Keep public static RegistryObject<CreativeModeTab> TAB = TABS.register("paradox", () -> CreativeModeTab.builder()
            .title(Component.literal(TITLE))
            .icon(() -> new ItemStack(EGG.get()))
            .displayItems((params, out) -> out.accept(new ItemStack(EGG.get())))
            .build());

    public Paradox() {
        Settings.load();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        TYPES.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(this::attributes);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(Wire::register);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(BODY.get(), Mob.createMobAttributes().build());
    }
}
