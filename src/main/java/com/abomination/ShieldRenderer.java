package com.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the Abomination Shield: a phase III style purple plate with a mouth, a glowing blue core and spikes.
 * Same plate and handle as the vanilla shield, plus extra spike boxes and a separate full-bright core.
 */
public class ShieldRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(AbominationMod.ID, "abomination_shield"), "main");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_shield.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    // texture patches: spikes (0,24), teeth (16,24), core (32,24)
    private static final int SPIKE_U = 0, SPIKE_V = 24;
    private static final int TOOTH_U = 16, TOOTH_V = 24;
    private static final int CORE_U = 32, CORE_V = 24;

    private ModelPart body;
    private ModelPart core;

    public ShieldRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    /** Builds the shield model: vanilla plate + handle, spikes around the edge and in front, fangs and the core. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder b = CubeListBuilder.create()
                // vanilla plate and handle
                .texOffs(0, 0).addBox(-6F, -11F, -2F, 12F, 22F, 1F)
                .texOffs(26, 0).addBox(-1F, -3F, -1F, 2F, 6F, 6F);

        b.texOffs(SPIKE_U, SPIKE_V);
        // top edge: three spikes, the middle one tallest
        spike(b, -4F, -13F, 3F, 2F, 2F, 2F, 1F);
        spike(b, 4F, -13F, 3F, 2F, 2F, 2F, 1F);
        b.addBox(-1.5F, -13F, -3F, 3F, 2F, 2F).addBox(-0.5F, -15F, -2.5F, 1F, 2F, 1F).addBox(-0.5F, -17F, -2.5F, 1F, 2F, 1F);
        // bottom edge: two spikes and a long chin spike
        spike(b, -3F, 11F, 3F, 2F, 2F, 2F, 1F);
        spike(b, 3F, 11F, 3F, 2F, 2F, 2F, 1F);
        b.addBox(-1.5F, 11F, -3F, 3F, 2F, 2F).addBox(-1F, 13F, -2.5F, 2F, 2F, 1F).addBox(-0.5F, 15F, -2.5F, 1F, 2F, 1F);
        // left / right edges: three spikes each, pointing outwards
        for (float y : new float[] {-9F, -1.5F, 6F}) {
            b.addBox(-8F, y, -3F, 2F, 3F, 2F).addBox(-10F, y + 0.75F, -2.5F, 2F, 1.5F, 1F);
            b.addBox(6F, y, -3F, 2F, 3F, 2F).addBox(8F, y + 0.75F, -2.5F, 2F, 1.5F, 1F);
        }
        // four forward horns on the corners of the face
        for (float sx : new float[] {-1F, 1F}) {
            for (float sy : new float[] {-1F, 1F}) {
                float x = sx * 4.5F - 1F, y = sy * 9.5F - 1F;
                b.addBox(x, y, -5F, 2F, 2F, 3F).addBox(x + 0.5F, y + 0.5F, -7F, 1F, 1F, 2F);
            }
        }
        // fangs around the mouth
        b.texOffs(TOOTH_U, TOOTH_V);
        b.addBox(-5.5F, -2F, -3.5F, 1F, 3F, 1.5F).addBox(4.5F, -2F, -3.5F, 1F, 3F, 1.5F);   // upper fangs
        b.addBox(-5.5F, 1F, -3.5F, 1F, 3F, 1.5F).addBox(4.5F, 1F, -3.5F, 1F, 3F, 1.5F);     // lower fangs

        root.addOrReplaceChild("body", b, PartPose.ZERO);
        // the blue core sits in the mouth and is drawn full-bright, so it is its own part
        root.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(CORE_U, CORE_V).addBox(-2F, -1F, -4F, 4F, 4F, 2F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** A two-step spike on the top or bottom edge: a wide base plus a narrower tip (points up when y < 0, down otherwise). */
    private static void spike(CubeListBuilder b, float cx, float y, float w, float baseH, float baseD, float tipH, float tipW) {
        boolean up = y < 0;
        b.addBox(cx - w / 2F, y, -3F, w, baseH, baseD);
        float tipY = up ? y - tipH : y + baseH;
        b.addBox(cx - tipW / 2F, tipY, -2.5F, tipW, tipH, 1F);
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(LAYER);
        body = root.getChild("body");
        core = root.getChild("core");
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (body == null) onResourceManagerReload(null);
        pose.pushPose();
        pose.scale(1.0F, -1.0F, -1.0F);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffer, RenderType.entitySolid(TEXTURE), true, stack.hasFoil());
        body.render(pose, consumer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        core.render(pose, consumer, FULL_BRIGHT, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        pose.popPose();
    }
}
