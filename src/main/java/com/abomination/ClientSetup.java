package com.abomination;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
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
        private static final ResourceLocation P4_MODEL = new ResourceLocation(AbominationMod.ID, "geo/entity/abomination_p4.geo.json");
        private static final ResourceLocation P4_TEXTURE = new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_p4.png");
        private static final ResourceLocation P3_TEXTURE = new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_p3.png");

        Model() { super(new ResourceLocation(AbominationMod.ID, "abomination")); }

        @Override
        public ResourceLocation getModelResource(AbominationEntity e) {
            return e.isWinged() ? P4_MODEL : e.isMutated() ? P3_MODEL : super.getModelResource(e);
        }

        @Override
        public ResourceLocation getTextureResource(AbominationEntity e) {
            return e.isWinged() ? P4_TEXTURE : e.isMutated() ? P3_TEXTURE : super.getTextureResource(e);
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

    /** Scions reuse the Abomination's model and animations; only the texture differs. */
    private static class ScionModel<T extends ScionEntity> extends DefaultedEntityGeoModel<T> {
        ScionModel() { super(new ResourceLocation(AbominationMod.ID, "abomination")); }

        @Override
        public ResourceLocation getModelResource(T e) { return e.model(); }

        @Override
        public ResourceLocation getTextureResource(T e) { return e.texture(); }
    }

    private static class ScionRenderer<T extends ScionEntity> extends GeoEntityRenderer<T> {
        ScionRenderer(EntityRendererProvider.Context context) {
            super(context, new ScionModel<>());
            withScale(1.4F);
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(T entity) { return 0; }
    }

    /** Zombie model that raises its arms while attacking, like the vanilla one. */
    private static class AllyModel extends HumanoidModel<AllyZombie> {
        AllyModel(ModelPart root) { super(root); }

        @Override
        public void setupAnim(AllyZombie zombie, float limbSwing, float limbSwingAmount, float age,
                float headYaw, float headPitch) {
            super.setupAnim(zombie, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            AnimationUtils.animateZombieArms(leftArm, rightArm, zombie.isAggressive(), attackTime, age);
        }
    }

    /** Glowing cyan eyes, so allies can be told apart from the hostile zombies. */
    private static class AllyEyes extends EyesLayer<AllyZombie, AllyModel> {
        private static final RenderType EYES = RenderType.eyes(new ResourceLocation(AbominationMod.ID, "textures/entity/ally_zombie_eyes.png"));

        AllyEyes(RenderLayerParent<AllyZombie, AllyModel> parent) { super(parent); }

        @Override
        public RenderType renderType() { return EYES; }
    }

    private static class AllyRenderer extends HumanoidMobRenderer<AllyZombie, AllyModel> {
        private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/zombie/zombie.png");

        AllyRenderer(EntityRendererProvider.Context context) {
            super(context, new AllyModel(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
            addLayer(new HumanoidArmorLayer<>(this,
                    new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
                    new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)),
                    context.getModelManager()));
            addLayer(new AllyEyes(this));
        }

        @Override
        public ResourceLocation getTextureLocation(AllyZombie zombie) { return TEXTURE; }
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        // Lets the shield model switch to its raised pose while blocking, like the vanilla shield does.
        event.enqueueWork(() -> ItemProperties.register(AbominationMod.SHIELD.get(), new ResourceLocation("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ShieldRenderer.LAYER, ShieldRenderer::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbominationMod.ABOMINATION.get(), context ->
                new Renderer(context));
        event.registerEntityRenderer(AbominationMod.ALLY_ZOMBIE.get(), AllyRenderer::new);
        event.registerEntityRenderer(AbominationMod.SCION_SPITTER.get(), context -> new ScionRenderer<>(context));
        event.registerEntityRenderer(AbominationMod.SCION_BRUTE.get(), context -> new ScionRenderer<>(context));
        event.registerEntityRenderer(AbominationMod.SCION_HORDE.get(), context -> new ScionRenderer<>(context));
        // The bolt is drawn entirely with particles (see AbominationBolt), so it needs no model.
        event.registerEntityRenderer(AbominationMod.BOLT.get(), NoopRenderer::new);
    }
}
