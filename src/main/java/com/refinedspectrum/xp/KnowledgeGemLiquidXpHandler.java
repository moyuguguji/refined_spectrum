package com.refinedspectrum.xp;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.storagemonitor.StorageMonitorBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.items.magic_items.KnowledgeGemItem;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Allows right-clicking stored liquid XP containers (any {@link IFluidHandler} block or RS
 * {@link StorageMonitorBlockEntity} displaying {@code kibe:liquid_xp}, {@code sophisticatedcore:xp_still},
 * or any {@code #c:experience} fluid) with Spectrum's {@link KnowledgeGemItem} to fill stored XP silently.
 * <p>
 * Intentionally does NOT interact with in-world placed liquid XP blocks (players often stand/soak in them).
 */
public final class KnowledgeGemLiquidXpHandler {
    private KnowledgeGemLiquidXpHandler() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof KnowledgeGemItem gem) || stack.getCount() != 1) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getEntity();

        // 1. RS Storage Monitor displaying a liquid XP fluid
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof StorageMonitorBlockEntity storageMonitor) {
            handleStorageMonitor(event, level, pos, player, stack, gem, storageMonitor);
            return;
        }

        // 2. Any stored fluid container/tank exposing Capabilities.FluidHandler.BLOCK
        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, event.getFace());
        if (handler == null && event.getFace() != null) {
            handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        }
        if (handler == null) {
            return;
        }

        int matchedTank = -1;
        int mbPerXp = 0;
        FluidStack inTank = FluidStack.EMPTY;
        for (int i = 0; i < handler.getTanks(); i++) {
            FluidStack candidate = handler.getFluidInTank(i);
            if (!candidate.isEmpty()) {
                int ratio = LiquidXpHelper.getMbPerXp(candidate.getFluid());
                if (ratio > 0) {
                    matchedTank = i;
                    mbPerXp = ratio;
                    inTank = candidate;
                    break;
                }
            }
        }
        if (matchedTank < 0) {
            return;
        }

        if (level.isClientSide()) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (!level.mayInteract(player, pos)) {
            return;
        }

        int maxStored = gem.getMaxStoredExperience(level.registryAccess(), stack);
        int currentStored = ExperienceStorageItem.getStoredExperience(stack);
        int remainingRoom = maxStored - currentStored;
        if (remainingRoom <= 0) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        int maxRequestMb = player.isShiftKeyDown() ? Integer.MAX_VALUE : LiquidXpHelper.BUCKET_MB;
        int requestMb = Math.min(inTank.getAmount(), maxRequestMb);
        FluidStack simDrained = handler.drain(inTank.copyWithAmount(requestMb), IFluidHandler.FluidAction.SIMULATE);
        int usableMb = LiquidXpHelper.computeDrainableMb(simDrained.getAmount(), remainingRoom, mbPerXp);
        if (usableMb > 0) {
            FluidStack drained = handler.drain(inTank.copyWithAmount(usableMb), IFluidHandler.FluidAction.EXECUTE);
            int xpToAdd = drained.getAmount() / mbPerXp;
            if (xpToAdd > 0) {
                ExperienceStorageItem.addStoredExperience(level.registryAccess(), stack, xpToAdd);
                playFillSound(level, player);
                player.awardStat(Stats.ITEM_USED.get(gem));
            }
        }

        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void handleStorageMonitor(
        PlayerInteractEvent.RightClickBlock event,
        Level level,
        BlockPos pos,
        Player player,
        ItemStack stack,
        KnowledgeGemItem gem,
        StorageMonitorBlockEntity storageMonitor
    ) {
        if (!(storageMonitor.getConfiguredResource() instanceof FluidResource fluidRes)) {
            return;
        }
        int mbPerXp = LiquidXpHelper.getMbPerXp(fluidRes.fluid());
        if (mbPerXp <= 0) {
            return;
        }
        if (level.isClientSide()) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (!level.mayInteract(player, pos)) {
            return;
        }

        Network network = storageMonitor.getContainerProvider().getContainers().stream()
            .map(c -> c.getNode().getNetwork())
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
        if (network == null) {
            return;
        }

        int maxStored = gem.getMaxStoredExperience(level.registryAccess(), stack);
        int currentStored = ExperienceStorageItem.getStoredExperience(stack);
        int remainingRoom = maxStored - currentStored;
        if (remainingRoom > 0) {
            RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
            long maxRequestMb = player.isShiftKeyDown() ? Integer.MAX_VALUE : LiquidXpHelper.BUCKET_MB;
            PlayerActor actor = new PlayerActor(player);
            long simAvail = rootStorage.extract(fluidRes, maxRequestMb, Action.SIMULATE, actor);
            int usableMb = LiquidXpHelper.computeDrainableMb((int) Math.min(Integer.MAX_VALUE, simAvail), remainingRoom, mbPerXp);
            if (usableMb > 0) {
                long extracted = rootStorage.extract(fluidRes, usableMb, Action.EXECUTE, actor);
                int xpToAdd = (int) (extracted / mbPerXp);
                if (xpToAdd > 0) {
                    ExperienceStorageItem.addStoredExperience(level.registryAccess(), stack, xpToAdd);
                    playFillSound(level, player);
                    player.awardStat(Stats.ITEM_USED.get(gem));
                }
            }
        }

        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void playFillSound(Level level, Player player) {
        level.playSound(
            null,
            player.blockPosition(),
            SoundEvents.EXPERIENCE_ORB_PICKUP,
            SoundSource.PLAYERS,
            0.4F,
            0.85F + level.getRandom().nextFloat() * 0.3F
        );
    }
}
