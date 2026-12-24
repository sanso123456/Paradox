package com.example.paradox.client;

import com.example.paradox.Paradox;
import com.example.paradox.ParadoxBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Paradox.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Paradox.BODY.get(), Nothing::new);
    }

    static class Nothing extends EntityRenderer<ParadoxBody> {
        Nothing(EntityRendererProvider.Context c) { super(c); }
        @Override public ResourceLocation getTextureLocation(ParadoxBody e) {
            return new ResourceLocation(Paradox.MODID, "textures/item/paradox_spawn_egg.png");
        }
        @Override public void render(ParadoxBody e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {}
    }
}
