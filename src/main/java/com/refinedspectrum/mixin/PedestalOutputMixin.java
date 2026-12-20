package com.refinedspectrum.mixin;

import com.refinedspectrum.autocrafting.PedestalAutoStartAccess;
import com.refinedspectrum.autocrafting.SpectrumMachineOutputRouter;
import de.dafuqs.spectrum.api.block.MultiblockCrafter;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlock;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.networking.s2c_payloads.PlayPedestalCraftingFinishedParticlePayload;
import de.dafuqs.spectrum.networking.s2c_payloads.PlayPedestalStartCraftingParticlePayload;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PedestalBlockEntity.class, remap = false)
public abstract class PedestalOutputMixin implements PedestalAutoStartAccess {
    @Unique
    private static final String TAG_TEMP_POWER = "refined_spectrum_temp_power";

    @Shadow
    protected float storedXP;

    @Shadow
    protected boolean shouldCraft;

    @Shadow
    @Nullable
    protected RecipeHolder<?> currentRecipe;

    @Unique
    private boolean refinedSpectrum$autoStart = false;

    @Unique
    private boolean refinedSpectrum$temporaryPower = false;

    @Override
    public void refinedSpectrum$activateForAutocraft() {
        this.refinedSpectrum$autoStart = true;
        this.shouldCraft = true;
        PedestalBlockEntity self = (PedestalBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level != null && !level.isClientSide()) {
            BlockPos pos = self.getBlockPos();
            BlockState state = self.getBlockState();
            if (state.getBlock() instanceof PedestalBlock && !state.getValue(BlockStateProperties.POWERED)) {
                this.refinedSpectrum$temporaryPower = true;
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.POWERED, true));
            }
        }
    }

    @Override
    public boolean refinedSpectrum$isTemporarilyPowered() {
        return this.refinedSpectrum$temporaryPower;
    }

    @Unique
    private static boolean refinedSpectrum$hasAnyItems(PedestalBlockEntity pedestal) {
        for (int i = 0; i <= 13; i++) {
            if (!pedestal.getItem(i).isEmpty()) {
                return true;
            }
        }
        return !pedestal.getItem(PedestalBlockEntity.OUTPUT_SLOT_ID).isEmpty();
    }

    @Unique
    private static void refinedSpectrum$restorePowerIfIdle(Level level, BlockPos pos, BlockState state, PedestalBlockEntity pedestal) {
        PedestalOutputMixin mixin = (PedestalOutputMixin) (Object) pedestal;
        if (!mixin.refinedSpectrum$temporaryPower) {
            return;
        }
        if (mixin.currentRecipe == null && !refinedSpectrum$hasAnyItems(pedestal)) {
            mixin.refinedSpectrum$temporaryPower = false;
            mixin.refinedSpectrum$autoStart = false;
            mixin.shouldCraft = false;
            pedestal.setChanged();
            if (state.getBlock() instanceof PedestalBlock
                && state.getValue(BlockStateProperties.POWERED)
                && !level.hasNeighborSignal(pos)) {
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.POWERED, false));
            }
        }
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void refinedSpectrum$manageAutoStartAndTempPower(
        Level level,
        BlockPos pos,
        BlockState state,
        PedestalBlockEntity pedestal,
        CallbackInfo ci
    ) {
        PedestalOutputMixin mixin = (PedestalOutputMixin) (Object) pedestal;
        if (mixin.refinedSpectrum$autoStart) {
            if (mixin.currentRecipe != null) {
                mixin.shouldCraft = true;
                mixin.refinedSpectrum$autoStart = false;
                pedestal.setChanged();
                pedestal.updateInClientWorld();
                PlayPedestalStartCraftingParticlePayload.spawnPedestalStartCraftingParticles(pedestal);
            } else if (!refinedSpectrum$hasAnyItems(pedestal)) {
                mixin.refinedSpectrum$autoStart = false;
            }
        }
        if (mixin.refinedSpectrum$temporaryPower) {
            if (mixin.currentRecipe != null && state.getBlock() instanceof PedestalBlock && !state.getValue(BlockStateProperties.POWERED)) {
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.POWERED, true));
            } else {
                refinedSpectrum$restorePowerIfIdle(level, pos, state, pedestal);
            }
        }
    }

    @Inject(method = "spawnOutputAsItemEntity", at = @At("HEAD"), cancellable = true)
    private static void refinedSpectrum$routePedestalOutputToNetwork(
        ServerLevel world,
        BlockPos blockPos,
        PedestalBlockEntity pedestalBlockEntity,
        ItemStack outputItemStack,
        CallbackInfo ci
    ) {
        if (SpectrumMachineOutputRouter.findConnectedNetwork(world, blockPos).isEmpty()) {
            return;
        }
        ItemStack snapshot = outputItemStack.copy();
        ItemStack remainder = SpectrumMachineOutputRouter.insertOutputIntoNetwork(world, blockPos, snapshot);
        if (remainder.getCount() == snapshot.getCount()) {
            return;
        }
        pedestalBlockEntity.setItem(PedestalBlockEntity.OUTPUT_SLOT_ID, remainder);
        MultiblockCrafter.spawnExperience(world, blockPos, ((PedestalOutputMixin) (Object) pedestalBlockEntity).storedXP, world.getRandom());
        ((PedestalOutputMixin) (Object) pedestalBlockEntity).storedXP = 0.0F;
        PlayPedestalCraftingFinishedParticlePayload.sendPlayPedestalCraftingFinishedParticle(world, blockPos, snapshot);
        if (remainder.isEmpty()) {
            boolean inputsEmpty = true;
            for (int i = 0; i <= 13; i++) {
                if (!pedestalBlockEntity.getItem(i).isEmpty()) {
                    inputsEmpty = false;
                    break;
                }
            }
            if (inputsEmpty) {
                PedestalOutputMixin mixin = (PedestalOutputMixin) (Object) pedestalBlockEntity;
                if (mixin.refinedSpectrum$temporaryPower) {
                    mixin.refinedSpectrum$temporaryPower = false;
                    mixin.refinedSpectrum$autoStart = false;
                    mixin.shouldCraft = false;
                    BlockState state = world.getBlockState(blockPos);
                    if (state.getBlock() instanceof PedestalBlock
                        && state.getValue(BlockStateProperties.POWERED)
                        && !world.hasNeighborSignal(blockPos)) {
                        world.setBlockAndUpdate(blockPos, state.setValue(BlockStateProperties.POWERED, false));
                    }
                }
            }
        }
        ci.cancel();
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void refinedSpectrum$saveTempPower(CompoundTag nbt, HolderLookup.Provider registryLookup, CallbackInfo ci) {
        if (this.refinedSpectrum$temporaryPower) {
            nbt.putBoolean(TAG_TEMP_POWER, true);
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void refinedSpectrum$loadTempPower(CompoundTag nbt, HolderLookup.Provider registryLookup, CallbackInfo ci) {
        this.refinedSpectrum$temporaryPower = nbt.getBoolean(TAG_TEMP_POWER);
    }
}
