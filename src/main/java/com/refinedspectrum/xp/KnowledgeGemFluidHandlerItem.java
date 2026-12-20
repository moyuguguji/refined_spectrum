package com.refinedspectrum.xp;

import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.items.magic_items.KnowledgeGemItem;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Exposes a fill-only {@link IFluidHandlerItem} capability on Spectrum's {@link KnowledgeGemItem}.
 * <p>
 * This enables native RS2 Grid interaction (holding a Knowledge Gem and clicking {@code kibe:liquid_xp},
 * {@code sophisticatedcore:xp_still}, or any {@code #c:experience} fluid fills the gem directly with
 * exact per-fluid ratios) as well as compatibility with modded fluid tanks/pipes, while keeping
 * shift-clicking/inserting the gem into RS as a normal item.
 */
public final class KnowledgeGemFluidHandlerItem implements IFluidHandlerItem {
    private final ItemStack container;
    private final KnowledgeGemItem gem;

    public KnowledgeGemFluidHandlerItem(ItemStack container, KnowledgeGemItem gem) {
        this.container = container;
        this.gem = gem;
    }

    @Override
    public ItemStack getContainer() {
        return this.container;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        int maxStored = getMaxStoredExperience(this.gem, this.container);
        return (int) Math.min(Integer.MAX_VALUE, (long) maxStored * (long) LiquidXpHelper.DEFAULT_MB_PER_XP);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && LiquidXpHelper.getMbPerXp(stack.getFluid()) > 0;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || this.container.getCount() != 1) {
            return 0;
        }
        int mbPerXp = LiquidXpHelper.getMbPerXp(resource.getFluid());
        if (mbPerXp <= 0) {
            return 0;
        }
        HolderLookup.Provider provider = getRegistryAccess();
        int maxStored = getMaxStoredExperience(this.gem, this.container, provider);
        int currentStored = ExperienceStorageItem.getStoredExperience(this.container);
        int remainingRoom = maxStored - currentStored;
        int usableMb = LiquidXpHelper.computeDrainableMb(resource.getAmount(), remainingRoom, mbPerXp);
        if (usableMb <= 0) {
            return 0;
        }
        if (action.execute()) {
            int xpToAdd = usableMb / mbPerXp;
            if (provider != null) {
                ExperienceStorageItem.addStoredExperience(provider, this.container, xpToAdd);
            } else {
                // Fallback when registry access is unavailable (e.g. client simulation): clamp using component-based max
                int clamped = Math.min(maxStored, currentStored + xpToAdd);
                this.container.set(de.dafuqs.spectrum.registries.SpectrumDataComponentTypes.STORED_EXPERIENCE, clamped);
            }
        }
        return usableMb;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return FluidStack.EMPTY;
    }

    static HolderLookup.Provider getRegistryAccess() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null ? server.registryAccess() : null;
    }

    static int getMaxStoredExperience(KnowledgeGemItem gem, ItemStack stack) {
        return getMaxStoredExperience(gem, stack, getRegistryAccess());
    }

    static int getMaxStoredExperience(KnowledgeGemItem gem, ItemStack stack, HolderLookup.Provider provider) {
        if (provider != null) {
            return gem.getMaxStoredExperience(provider, stack);
        }
        // Fallback: compute Efficiency multiplier directly from the stack's enchantments component
        int baseMax = gem.getMaxStoredExperience(null, stack);
        int efficiency = 0;
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            if (holder.is(Enchantments.EFFICIENCY)) {
                efficiency = Math.max(efficiency, entry.getIntValue());
            }
        }
        return baseMax * (int) Math.pow(10.0, Math.min(5, efficiency));
    }
}
