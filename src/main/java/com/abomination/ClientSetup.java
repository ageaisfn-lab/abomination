package com.abomination;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = AbominationMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static class Model extends DefaultedEntityGeoModel<AbominationEntity> {
        private static final ResourceLocation P3_MODEL = new ResourceLocation(AbominationMod.ID, "geo/entity/abomination_p3.geo.json");
        private static final ResourceLocation P3_TEXTURE = new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_p3.png");

        Model() { super(new ResourceLocation(AbominationMod.ID, "abomination")); }

        @Override
        public ResourceLocation getModelResource(AbominationEntity e) {
            return e.isMutated() ? P3_MODEL : super.getModelResource(e);
        }

        @Override
        public ResourceLocation getTextureResource(AbominationEntity e) {
            return e.isMutated() ? P3_TEXTURE : super.getTextureResource(e);
        }
    }

    private static class Renderer extends GeoEntityRenderer<AbominationEntity> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new Model());
            withScale(1.5F);
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(AbominationEntity entity) { return 0; }
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbominationMod.ABOMINATION.get(), context ->
                new Renderer(context));
        // The bolt is drawn entirely with particles (see AbominationBolt), so it needs no model.
        event.registerEntityRenderer(AbominationMod.BOLT.get(), NoopRenderer::new);
    }
}
