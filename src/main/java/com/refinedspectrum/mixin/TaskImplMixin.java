package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSinkProvider;
import com.refinedmods.refinedstorage.api.autocrafting.task.StepBehavior;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskListener;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedspectrum.autocrafting.AutocraftingTaskContext;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TaskImpl.class, remap = false)
public abstract class TaskImplMixin {
    @Shadow
    @Final
    private Map<?, ?> patterns;

    @Shadow
    public abstract Actor getActor();

    @Inject(method = "step", at = @At("HEAD"))
    private void refinedSpectrum$pushTaskActor(
        RootStorage rootStorage,
        ExternalPatternSinkProvider sinkProvider,
        StepBehavior stepBehavior,
        TaskListener listener,
        CallbackInfoReturnable<Boolean> cir
    ) {
        AutocraftingTaskContext.push(this.getActor());
    }

    @Inject(method = "step", at = @At("RETURN"))
    private void refinedSpectrum$popTaskActor(
        RootStorage rootStorage,
        ExternalPatternSinkProvider sinkProvider,
        StepBehavior stepBehavior,
        TaskListener listener,
        CallbackInfoReturnable<Boolean> cir
    ) {
        AutocraftingTaskContext.pop();
    }

    @Inject(method = "beforeInsert", at = @At("HEAD"))
    private void refinedSpectrum$beginTrackFuzzyInsert(
        ResourceKey insertedResource,
        long insertedAmount,
        CallbackInfoReturnable<Long> cir
    ) {
        AutocraftingTaskContext.beginBeforeInsert();
    }

    @Inject(method = "beforeInsert", at = @At("RETURN"))
    private void refinedSpectrum$applyFuzzyInsertRemap(
        ResourceKey insertedResource,
        long insertedAmount,
        CallbackInfoReturnable<Long> cir
    ) {
        List<AutocraftingTaskContext.FuzzySubstitution> subs = AutocraftingTaskContext.endBeforeInsert();
        if (subs.isEmpty()) {
            return;
        }
        for (AutocraftingTaskContext.FuzzySubstitution sub : subs) {
            this.refinedSpectrum$remapDownstreamIngredient(sub.expected(), sub.actual(), sub.amount());
        }
    }

    @Unique
    private void refinedSpectrum$remapDownstreamIngredient(ResourceKey expected, ResourceKey actual, long amount) {
        long remaining = amount;
        for (Object patternObj : this.patterns.values()) {
            if (remaining <= 0L) {
                break;
            }
            if (!(patternObj instanceof AbstractTaskPatternAccessor accessor)) {
                continue;
            }
            Map<Integer, Map<ResourceKey, Long>> ingredients = accessor.refinedSpectrum$getIngredients();
            for (Map<ResourceKey, Long> possibilities : ingredients.values()) {
                if (remaining <= 0L) {
                    break;
                }
                Long available = possibilities.get(expected);
                if (available == null || available <= 0L) {
                    continue;
                }
                long move = Math.min(available, remaining);
                long left = available - move;
                if (left <= 0L) {
                    possibilities.remove(expected);
                } else {
                    possibilities.put(expected, left);
                }
                possibilities.merge(actual, move, Long::sum);
                remaining -= move;
            }
        }
    }
}
