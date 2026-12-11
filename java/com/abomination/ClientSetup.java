package com.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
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

    private static final ModelLayerLocation ELITE_LAYER =
            new ModelLayerLocation(new ResourceLocation(AbominationMod.ID, "elite_ally_zombie"), "main");

    /** Zombie body plus horns, bone jaw, rib plate, orb core, back spikes and spiked shoulder guards. */
    private static LayerDefinition eliteLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("horns", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-6F, -10F, -1F, 2, 4, 2)
                .texOffs(64, 0).addBox(4F, -10F, -1F, 2, 4, 2), PartPose.ZERO);
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(64, 8).addBox(-4F, -2F, -4.6F, 8, 2, 1), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("ribs", CubeListBuilder.create()
                .texOffs(64, 12).addBox(-4.5F, 0F, -2.8F, 9, 6, 1), PartPose.ZERO);
        body.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-1.5F, 1.5F, -3.4F, 3, 3, 1), PartPose.ZERO);
        body.addOrReplaceChild("spikes", CubeListBuilder.create()
                .texOffs(98, 0).addBox(-0.5F, 1F, 2F, 1, 2, 3)
                .texOffs(98, 0).addBox(-0.5F, 4.5F, 2F, 1, 2, 3)
                .texOffs(98, 0).addBox(-0.5F, 8F, 2F, 1, 2, 3), PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("guard", CubeListBuilder.create()
                .texOffs(64, 20).addBox(-3.5F, -2.8F, -2.5F, 5, 4, 5)
                .texOffs(110, 0).addBox(-2F, -5.8F, -0.5F, 1, 3, 1), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("guard", CubeListBuilder.create()
                .texOffs(64, 20).addBox(-1.5F, -2.8F, -2.5F, 5, 4, 5)
                .texOffs(110, 0).addBox(1F, -5.8F, -0.5F, 1, 3, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static class EliteEyes extends EyesLayer<AllyZombie, AllyModel> {
        private static final RenderType EYES = RenderType.eyes(new ResourceLocation(AbominationMod.ID, "textures/entity/elite_ally_zombie_eyes.png"));

        EliteEyes(RenderLayerParent<AllyZombie, AllyModel> parent) { super(parent); }

        @Override
        public RenderType renderType() { return EYES; }
    }

    private static class EliteRenderer extends HumanoidMobRenderer<AllyZombie, AllyModel> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(AbominationMod.ID, "textures/entity/elite_ally_zombie.png");

        EliteRenderer(EntityRendererProvider.Context context) {
            super(context, new AllyModel(context.bakeLayer(ELITE_LAYER)), 0.55F);
            addLayer(new EliteEyes(this));
        }

        @Override
        protected void scale(AllyZombie zombie, PoseStack pose, float partialTick) { pose.scale(1.1F, 1.1F, 1.1F); }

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
        event.registerLayerDefinition(ELITE_LAYER, ClientSetup::eliteLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbominationMod.ABOMINATION.get(), context ->
                new Renderer(context));
        event.registerEntityRenderer(AbominationMod.ALLY_ZOMBIE.get(), AllyRenderer::new);
        event.registerEntityRenderer(AbominationMod.ELITE_ALLY_ZOMBIE.get(), context -> new EliteRenderer(context));
        event.registerEntityRenderer(AbominationMod.SCION_SPITTER.get(), context -> new ScionRenderer<>(context));
        event.registerEntityRenderer(AbominationMod.SCION_BRUTE.get(), context -> new ScionRenderer<>(context));
        event.registerEntityRenderer(AbominationMod.SCION_HORDE.get(), context -> new ScionRenderer<>(context));
        // The bolt is drawn entirely with particles (see AbominationBolt), so it needs no model.
        event.registerEntityRenderer(AbominationMod.BOLT.get(), NoopRenderer::new);
    }
}
