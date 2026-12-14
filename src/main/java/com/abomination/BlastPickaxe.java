package com.abomination;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.minecraftforge.common.TierSortingRegistry;
import org.slf4j.Logger;

/**
 * Netherite-tier pickaxe that mines a 3x3x3 volume: a 3x3 face, three blocks deep into whatever you hit
 * (sneak to mine one block). The extra blocks go through the normal break path, so Fortune, Silk Touch and
 * drops all apply. The "blast" is only particles and sound.
 */
public class BlastPickaxe extends PickaxeItem {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean mining; // stops the extra blocks from triggering another 3x3x3

    public BlastPickaxe() {
        super(Tiers.NETHERITE, 1, -2.8F, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    // Unbreakable: never takes tool damage.
    @Override public boolean canBeDepleted() { return false; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }

    /** Same check vanilla uses for "can this tool harvest the block": pickaxe tag plus tier. */
    private boolean canMine(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) && TierSortingRegistry.isCorrectTierForDrops(getTier(), state);
    }

    /**
     * Forge calls this from inside ServerPlayerGameMode.destroyBlock. Apoli (Origins) wraps that method and keeps its
     * state in thread-locals, so breaking more blocks from in here (a nested destroyBlock) wipes that state and the
     * outer call then crashes with a NullPointerException in HarvestContext.getCanHarvest(). So we only pick the
     * blocks here and break them a moment later, after the outer break has fully finished.
     */
    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, Player player) {
        Level level = player.level();
        if (level.isClientSide() || mining || player.isShiftKeyDown() || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) return false;

        Direction face = hit.getDirection();
        Direction.Axis axis = face.getAxis();
        Direction inward = face.getOpposite();
        List<BlockPos> targets = new ArrayList<>();
        for (int depth = 0; depth <= 2; depth++) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (depth == 0 && a == 0 && b == 0) continue; // the clicked block breaks normally
                    BlockPos layer = pos.relative(inward, depth);
                    targets.add(switch (axis) {
                        case X -> layer.offset(0, a, b);
                        case Y -> layer.offset(a, 0, b);
                        case Z -> layer.offset(a, b, 0);
                    });
                }
            }
        }
        ServerLevel serverLevel = (ServerLevel) level;
        MinecraftServer server = serverPlayer.server;
        server.tell(new TickTask(server.getTickCount(), () -> breakExtras(serverPlayer, serverLevel, pos, targets)));
        return false; // the block that was actually clicked breaks normally
    }

    /** Runs after the clicked block's own break has finished, so it is never nested inside another destroyBlock. */
    private void breakExtras(ServerPlayer player, ServerLevel level, BlockPos origin, List<BlockPos> targets) {
        if (mining || player.hasDisconnected() || !player.isAlive() || player.serverLevel() != level) return;
        int broken = 0;
        mining = true; // stops the extra blocks from triggering another 3x3x3
        try {
            for (BlockPos target : targets) {
                if (!(player.getMainHandItem().getItem() instanceof BlastPickaxe)) break;
                try {
                    BlockState state = level.getBlockState(target);
                    if (state.isAir() || state.getDestroySpeed(level, target) < 0 || !state.getFluidState().isEmpty()
                            || !canMine(state)) continue;
                    if (player.gameMode.destroyBlock(target)) {
                        broken++;
                        blastEffect(level, target);
                    }
                } catch (RuntimeException e) {
                    // Another mod choked on this block; skip it instead of crashing the server.
                    LOGGER.warn("Blast Pickaxe skipped block at {}: {}", target, e.toString());
                }
            }
        } finally {
            mining = false;
        }
        if (broken > 0) {
            level.playSound(null, origin, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.5F, 1.5F);
        }
    }

    /** Visual only: no explosion, so nothing is damaged. */
    private static void blastEffect(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.04);
    }
}
