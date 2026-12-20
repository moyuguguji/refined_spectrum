package com.refinedspectrum.xp;

import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Resolves liquid XP fluids (e.g. {@code kibe:liquid_xp}, {@code sophisticatedcore:xp_still},
 * and any fluid tagged {@code #c:experience}) and computes exact, overflow-safe XP/mB conversions.
 */
public final class LiquidXpHelper {
    public static final TagKey<Fluid> EXPERIENCE_FLUID_TAG =
        TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "experience"));
    public static final ResourceLocation KIBE_LIQUID_XP_ID =
        ResourceLocation.fromNamespaceAndPath("kibe", "liquid_xp");
    public static final ResourceLocation SOPHISTICATED_XP_ID =
        ResourceLocation.fromNamespaceAndPath("sophisticatedcore", "xp_still");

    public static final int KIBE_MB_PER_XP = 10;
    public static final int DEFAULT_MB_PER_XP = 20;
    public static final int BUCKET_MB = 1_000;

    private LiquidXpHelper() {
    }

    /**
     * Returns how many mB correspond to 1 XP point for the given fluid, or {@code 0} if it is not liquid XP.
     */
    public static int getMbPerXp(@Nullable Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return 0;
        }
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        boolean inTag = fluid.builtInRegistryHolder().is(EXPERIENCE_FLUID_TAG);
        return getMbPerXp(id, inTag);
    }

    public static int getMbPerXp(@Nullable ResourceLocation fluidId, boolean inExperienceTag) {
        if (KIBE_LIQUID_XP_ID.equals(fluidId)) {
            return KIBE_MB_PER_XP;
        }
        if (SOPHISTICATED_XP_ID.equals(fluidId) || inExperienceTag) {
            return DEFAULT_MB_PER_XP;
        }
        return 0;
    }

    /**
     * Computes the largest multiple of {@code mbPerXp} that fits within both {@code availableMb}
     * and {@code remainingXpRoom} without risking integer overflow on high-Efficiency Knowledge Gems.
     */
    public static int computeDrainableMb(int availableMb, int remainingXpRoom, int mbPerXp) {
        if (availableMb <= 0 || remainingXpRoom <= 0 || mbPerXp <= 0) {
            return 0;
        }
        long maxByRoom = (long) remainingXpRoom * (long) mbPerXp;
        long usable = Math.min((long) availableMb, maxByRoom);
        long xpPoints = usable / mbPerXp;
        return (int) (xpPoints * mbPerXp);
    }
}
