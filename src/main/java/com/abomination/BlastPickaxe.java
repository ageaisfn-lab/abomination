package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Netherite-tier pickaxe that mines a 3x3 area (sneak to mine one block). The extra blocks go through the
 * normal break path, so Fortune, Silk Touch and tool damage all apply. The "blast" is only particles and sound.
 */
public class BlastPickaxe extends PickaxeItem {
    private static boolean mining; // stops the extra blocks from triggering another 3x3

    public BlastPickaxe() {
        super(Tiers.NETHERITE, 1, -2.8F, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    // Unbreakable: never takes tool damage.
    @Override public boolean canBeDepleted() { return false; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, Player player) {
        Level level = player.level();
        if (level.isClientSide() || mining || player.isShiftKeyDown() || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) return false;

        Direction.Axis axis = hit.getDirection().getAxis();
        int broken = 0;
        mining = true;
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    if (player.getMainHandItem().isEmpty()) return false; // the pickaxe broke
                    BlockPos target = switch (axis) {
                        case X -> pos.offset(0, a, b);
                        case Y -> pos.offset(a, 0, b);
                        case Z -> pos.offset(a, b, 0);
                    };
                    BlockState state = level.getBlockState(target);
                    if (state.isAir() || state.getDestroySpeed(level, target) < 0 || !state.getFluidState().isEmpty()
                            || !stack.isCorrectToolForDrops(state)) continue;
                    if (serverPlayer.gameMode.destroyBlock(target)) {
                        broken++;
                        blastEffect((ServerLevel) level, target);
                    }
                }
            }
        } finally {
            mining = false;
        }
        if (broken > 0) {
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.5F, 1.5F);
        }
        return false; // the block that was actually clicked breaks normally
    }

    /** Visual only: no explosion, so nothing is damaged. */
    private static void blastEffect(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.04);
    }
}
