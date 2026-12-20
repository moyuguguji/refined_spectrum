package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceContainer;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.autocrafting.SpectrumRecipeRecognizer;
import com.refinedspectrum.content.ModDataComponents;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.registries.SpectrumDataComponentTypes;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PatternGridBlockEntity.class, remap = false)
public abstract class PatternGridBlockEntityMixin implements PatternGridSpectrumAccess {
    @Unique
    private static final String TAG_SPECTRUM_MODE = "refined_spectrum_mode";

    @Unique
    @Nullable
    private static Field refinedSpectrum$processingInputField;

    @Shadow
    @Final
    private ResourceContainer processingOutput;

    @Shadow
    abstract void setPatternType(PatternType patternType);

    @Unique
    private SpectrumPatternMode refinedSpectrum$mode = SpectrumPatternMode.NONE;

    @Unique
    private boolean refinedSpectrum$matched = false;

    @Unique
    private boolean refinedSpectrum$recognizing = false;

    @Unique
    @Nullable
    private ResourceContainer refinedSpectrum$getProcessingInputContainer() {
        try {
            if (refinedSpectrum$processingInputField == null) {
                Field f = PatternGridBlockEntity.class.getDeclaredField("processingInput");
                f.setAccessible(true);
                refinedSpectrum$processingInputField = f;
            }
            Object value = refinedSpectrum$processingInputField.get(this);
            return value instanceof ResourceContainer container ? container : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    @Unique
    private static boolean refinedSpectrum$isEmiXpDisplayItem(@Nullable ResourceAmount ra) {
        if (ra == null || !(ra.resource() instanceof ItemResource itemRes)) {
            return false;
        }
        if (!(itemRes.item() instanceof ExperienceStorageItem)) {
            return false;
        }
        return itemRes.toItemStack().has(SpectrumDataComponentTypes.HIDE_USAGE_TOOLTIP);
    }

    @Unique
    private static boolean refinedSpectrum$isExperienceStorageItem(@Nullable ResourceAmount ra) {
        return ra != null
            && ra.resource() instanceof ItemResource itemRes
            && itemRes.item() instanceof ExperienceStorageItem;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void refinedSpectrum$hookProcessingInputListener(BlockPos pos, BlockState state, CallbackInfo ci) {
        PatternGridBlockEntity self = (PatternGridBlockEntity) (Object) this;
        ResourceContainer input = this.refinedSpectrum$getProcessingInputContainer();
        if (input != null) {
            input.setListener(() -> {
                self.setChanged();
                this.refinedSpectrum$updateRecognizedRecipe();
            });
        }
    }

    @Override
    public SpectrumPatternMode refinedSpectrum$getSpectrumMode() {
        return this.refinedSpectrum$mode;
    }

    @Override
    public void refinedSpectrum$setSpectrumMode(SpectrumPatternMode mode) {
        PatternGridBlockEntity self = (PatternGridBlockEntity) (Object) this;
        SpectrumPatternMode next = mode == null ? SpectrumPatternMode.NONE : mode;
        this.refinedSpectrum$mode = next;
        if (next.isActive()) {
            this.setPatternType(PatternType.PROCESSING);
            if (next == SpectrumPatternMode.ENCHANTER) {
                this.refinedSpectrum$stripExperienceStorageInputs();
            } else if (next == SpectrumPatternMode.FUSION_SHRINE) {
                this.refinedSpectrum$normalizeFusionShrineInputs(false);
            }
            this.refinedSpectrum$updateRecognizedRecipe();
        } else {
            this.refinedSpectrum$matched = false;
        }
        self.setChanged();
    }

    @Override
    public boolean refinedSpectrum$isSpectrumRecipeMatched() {
        return this.refinedSpectrum$matched;
    }

    @Unique
    private void refinedSpectrum$stripExperienceStorageInputs() {
        ResourceContainer input = this.refinedSpectrum$getProcessingInputContainer();
        if (input == null) {
            return;
        }
        for (int i = 0; i < input.size(); i++) {
            ResourceAmount ra = input.get(i);
            if (refinedSpectrum$isExperienceStorageItem(ra)) {
                input.remove(i);
            }
        }
    }

    /**
     * Ensures Fusion Shrine's fluid input always sits in slot 8 (the dedicated bottom fluid slot
     * next to the Fusion Shrine icon) while item ingredients occupy the top row (slots 0..7).
     */
    @Unique
    private void refinedSpectrum$normalizeFusionShrineInputs(boolean onlyRelocateMisplacedFluid) {
        ResourceContainer input = this.refinedSpectrum$getProcessingInputContainer();
        if (input == null) {
            return;
        }
        if (onlyRelocateMisplacedFluid) {
            // During interactive editing, move any FluidResource placed in top slots 0..7 down to slot 8 if slot 8 is free,
            // and normalize Fusion Shrine fluid amount to 1,000 mB (1 bucket = Fusion Shrine tank capacity).
            if (input.get(8) == null) {
                for (int i = 0; i < 8; i++) {
                    ResourceAmount ra = input.get(i);
                    if (ra != null && ra.resource() instanceof FluidResource) {
                        ResourceAmount normalized = ra.amount() < 1_000L ? new ResourceAmount(ra.resource(), 1_000L) : ra;
                        input.set(8, normalized);
                        input.remove(i);
                        break;
                    }
                }
            } else {
                ResourceAmount existingFluid = input.get(8);
                if (existingFluid != null && existingFluid.resource() instanceof FluidResource && existingFluid.amount() < 1_000L) {
                    input.set(8, new ResourceAmount(existingFluid.resource(), 1_000L));
                }
            }
            return;
        }
        List<ResourceAmount> items = new ArrayList<>();
        ResourceAmount fluid = null;
        for (int i = 0; i < input.size(); i++) {
            ResourceAmount ra = input.get(i);
            if (ra == null) {
                continue;
            }
            if (ra.resource() instanceof FluidResource) {
                if (fluid == null) {
                    fluid = ra.amount() < 1_000L ? new ResourceAmount(ra.resource(), 1_000L) : ra;
                }
            } else if (items.size() < 8) {
                items.add(ra);
            }
        }
        // Check if already normalized to avoid unnecessary container churn
        boolean alreadyNormalized = Objects.equals(input.get(8), fluid);
        if (alreadyNormalized) {
            for (int i = 0; i < 8; i++) {
                ResourceAmount want = i < items.size() ? items.get(i) : null;
                if (!Objects.equals(input.get(i), want)) {
                    alreadyNormalized = false;
                    break;
                }
            }
        }
        if (alreadyNormalized) {
            for (int i = 9; i < input.size(); i++) {
                if (input.get(i) != null) {
                    alreadyNormalized = false;
                    break;
                }
            }
        }
        if (alreadyNormalized) {
            return;
        }
        boolean prevRec = this.refinedSpectrum$recognizing;
        this.refinedSpectrum$recognizing = true;
        try {
            input.clear();
            for (int i = 0; i < items.size(); i++) {
                input.set(i, items.get(i));
            }
            if (fluid != null) {
                input.set(8, fluid);
            }
        } finally {
            this.refinedSpectrum$recognizing = prevRec;
        }
    }

    @Unique
    private void refinedSpectrum$updateRecognizedRecipe() {
        if (this.refinedSpectrum$recognizing) {
            return;
        }
        PatternGridBlockEntity self = (PatternGridBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null || level.isClientSide() || !this.refinedSpectrum$mode.isActive()) {
            this.refinedSpectrum$matched = false;
            return;
        }
        ResourceContainer input = this.refinedSpectrum$getProcessingInputContainer();
        if (input == null) {
            this.refinedSpectrum$matched = false;
            return;
        }
        this.refinedSpectrum$recognizing = true;
        try {
            if (this.refinedSpectrum$mode == SpectrumPatternMode.FUSION_SHRINE) {
                this.refinedSpectrum$normalizeFusionShrineInputs(true);
            }
            Optional<List<ResourceAmount>> recognized = SpectrumRecipeRecognizer.recognize(level, this.refinedSpectrum$mode, input);
            if (recognized.isPresent()) {
                this.refinedSpectrum$matched = true;
                List<ResourceAmount> outputs = recognized.get();
                if (!this.refinedSpectrum$outputsEqual(outputs)) {
                    this.processingOutput.clear();
                    for (int i = 0; i < outputs.size() && i < this.processingOutput.size(); i++) {
                        this.processingOutput.set(i, outputs.get(i));
                    }
                }
            } else {
                this.refinedSpectrum$matched = false;
                if (input.isEmpty() && !this.processingOutput.isEmpty()) {
                    this.processingOutput.clear();
                }
            }
        } finally {
            this.refinedSpectrum$recognizing = false;
        }
    }

    @Unique
    private boolean refinedSpectrum$outputsEqual(List<ResourceAmount> expected) {
        int nonNullCount = 0;
        for (int i = 0; i < this.processingOutput.size(); i++) {
            ResourceAmount current = this.processingOutput.get(i);
            if (current != null) {
                nonNullCount++;
            }
            ResourceAmount want = i < expected.size() ? expected.get(i) : null;
            if (!Objects.equals(current, want)) {
                return false;
            }
        }
        return nonNullCount == expected.size();
    }

    /**
     * When RS2's own EMI/JEI handler transfers a Spectrum Enchanter recipe, EMI includes a fake
     * {@code KnowledgeGem} display stack (tagged with {@code HIDE_USAGE_TOOLTIP}) for the XP requirement.
     * Strip it automatically and switch Pattern Grid to {@link SpectrumPatternMode#ENCHANTER} so the
     * encoded Enchanter pattern never asks for a Knowledge Gem in RS autocrafting!
     */
    @Inject(method = "transferProcessingRecipe(Lnet/minecraft/world/entity/player/Player;Ljava/util/List;Ljava/util/List;)V", at = @At("TAIL"))
    private void refinedSpectrum$stripEmiKnowledgeGemOnTransfer(
        Player player,
        List<List<ResourceAmount>> inputs,
        List<List<ResourceAmount>> outputs,
        CallbackInfo ci
    ) {
        ResourceContainer inputContainer = this.refinedSpectrum$getProcessingInputContainer();
        if (inputContainer == null) {
            return;
        }
        boolean strippedEmiXpGem = false;
        for (int i = 0; i < inputContainer.size(); i++) {
            ResourceAmount ra = inputContainer.get(i);
            if (refinedSpectrum$isEmiXpDisplayItem(ra)
                || (this.refinedSpectrum$mode == SpectrumPatternMode.ENCHANTER && refinedSpectrum$isExperienceStorageItem(ra))) {
                inputContainer.remove(i);
                strippedEmiXpGem = true;
            }
        }
        if (strippedEmiXpGem) {
            this.refinedSpectrum$mode = SpectrumPatternMode.ENCHANTER;
            this.refinedSpectrum$updateRecognizedRecipe();
            ((PatternGridBlockEntity) (Object) this).setChanged();
            return;
        }
        // Detect Fusion Shrine recipes transferred by RS2's own EMI handler (where EMI puts Fluid first in slot 0,
        // and output-less rituals like sync_spectrum_once / weather have empty outputs).
        PatternGridBlockEntity self = (PatternGridBlockEntity) (Object) this;
        Level level = self.getLevel();
        boolean isFusionTransfer = this.refinedSpectrum$mode == SpectrumPatternMode.FUSION_SHRINE
            || (level != null && !level.isClientSide()
                && SpectrumRecipeRecognizer.recognizeFusionShrine(level, inputContainer).isPresent());
        if (isFusionTransfer) {
            this.refinedSpectrum$mode = SpectrumPatternMode.FUSION_SHRINE;
            this.refinedSpectrum$normalizeFusionShrineInputs(false);
            this.refinedSpectrum$updateRecognizedRecipe();
            self.setChanged();
        }
    }

    @Inject(method = "setPatternType", at = @At("HEAD"))
    private void refinedSpectrum$resetModeOnNonProcessingType(PatternType patternType, CallbackInfo ci) {
        if (patternType != PatternType.PROCESSING) {
            this.refinedSpectrum$mode = SpectrumPatternMode.NONE;
            this.refinedSpectrum$matched = false;
        }
    }

    @Inject(method = "clear", at = @At("TAIL"))
    private void refinedSpectrum$onClear(CallbackInfo ci) {
        this.refinedSpectrum$matched = false;
    }

    @Inject(method = "createProcessingPattern", at = @At("HEAD"))
    private void refinedSpectrum$ensureNoKnowledgeGemInEnchanterPattern(CallbackInfoReturnable<ItemStack> cir) {
        if (this.refinedSpectrum$mode == SpectrumPatternMode.ENCHANTER) {
            this.refinedSpectrum$stripExperienceStorageInputs();
        } else {
            // Also strip Spectrum EMI's fake KnowledgeGem XP display item if created via vanilla Processing
            ResourceContainer input = this.refinedSpectrum$getProcessingInputContainer();
            if (input != null) {
                for (int i = 0; i < input.size(); i++) {
                    if (refinedSpectrum$isEmiXpDisplayItem(input.get(i))) {
                        input.remove(i);
                    }
                }
            }
        }
    }

    @Inject(method = "createProcessingPattern", at = @At("RETURN"))
    private void refinedSpectrum$tagSpectrumPattern(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack stack = cir.getReturnValue();
        if (stack != null && !stack.isEmpty() && this.refinedSpectrum$mode.isActive()) {
            stack.set(ModDataComponents.getSpectrumPatternMode(), this.refinedSpectrum$mode.serializedName());
        }
    }

    @Inject(method = "copyPattern", at = @At("TAIL"))
    private void refinedSpectrum$restoreModeFromPattern(ItemStack stack, CallbackInfo ci) {
        String saved = stack.get(ModDataComponents.getSpectrumPatternMode());
        this.refinedSpectrum$mode = SpectrumPatternMode.byName(saved);
        if (this.refinedSpectrum$mode == SpectrumPatternMode.ENCHANTER) {
            this.refinedSpectrum$stripExperienceStorageInputs();
        } else if (this.refinedSpectrum$mode == SpectrumPatternMode.FUSION_SHRINE) {
            this.refinedSpectrum$normalizeFusionShrineInputs(false);
        }
        this.refinedSpectrum$updateRecognizedRecipe();
    }

    @Inject(method = "setLevel", at = @At("TAIL"))
    private void refinedSpectrum$onSetLevel(Level level, CallbackInfo ci) {
        this.refinedSpectrum$updateRecognizedRecipe();
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void refinedSpectrum$saveSpectrumMode(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        if (this.refinedSpectrum$mode.isActive()) {
            tag.putString(TAG_SPECTRUM_MODE, this.refinedSpectrum$mode.serializedName());
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void refinedSpectrum$loadSpectrumMode(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        if (tag.contains(TAG_SPECTRUM_MODE)) {
            this.refinedSpectrum$mode = SpectrumPatternMode.byName(tag.getString(TAG_SPECTRUM_MODE));
        } else {
            this.refinedSpectrum$mode = SpectrumPatternMode.NONE;
        }
    }
}
