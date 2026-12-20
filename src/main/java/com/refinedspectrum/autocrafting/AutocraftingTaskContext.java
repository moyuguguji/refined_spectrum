package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Tracks the active RS2 autocrafting {@link Actor} during {@code TaskImpl.step(...)} (so Spectrum
 * crafting machines bind their {@code PlayerOwned} owner to the requesting player) and records any
 * fuzzy equipment substitutions during {@code TaskImpl.beforeInsert(...)} so downstream steps in
 * the same crafting tree stay synchronized with the real inserted item NBT.
 */
public final class AutocraftingTaskContext {
    private static final ThreadLocal<Deque<Actor>> ACTOR_STACK = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Deque<List<FuzzySubstitution>>> SUBSTITUTION_STACK =
        ThreadLocal.withInitial(ArrayDeque::new);

    public record FuzzySubstitution(ResourceKey expected, ResourceKey actual, long amount) {
    }

    private AutocraftingTaskContext() {
    }

    public static void push(@Nullable Actor actor) {
        ACTOR_STACK.get().push(actor == null ? Actor.EMPTY : actor);
    }

    public static void pop() {
        Deque<Actor> stack = ACTOR_STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            ACTOR_STACK.remove();
        }
    }

    @Nullable
    public static Actor getCurrentActor() {
        Deque<Actor> stack = ACTOR_STACK.get();
        return stack.isEmpty() ? null : stack.peek();
    }

    @Nullable
    public static String getCurrentPlayerName() {
        Actor actor = getCurrentActor();
        if (actor instanceof PlayerActor playerActor && !playerActor.name().isEmpty()) {
            return playerActor.name();
        }
        return null;
    }

    public static void beginBeforeInsert() {
        SUBSTITUTION_STACK.get().push(new ArrayList<>());
    }

    public static void recordFuzzySubstitution(ResourceKey expected, ResourceKey actual, long amount) {
        if (amount <= 0L || expected.equals(actual)) {
            return;
        }
        Deque<List<FuzzySubstitution>> stack = SUBSTITUTION_STACK.get();
        if (!stack.isEmpty()) {
            stack.peek().add(new FuzzySubstitution(expected, actual, amount));
        }
    }

    public static List<FuzzySubstitution> endBeforeInsert() {
        Deque<List<FuzzySubstitution>> stack = SUBSTITUTION_STACK.get();
        if (stack.isEmpty()) {
            return List.of();
        }
        List<FuzzySubstitution> recorded = stack.pop();
        if (stack.isEmpty()) {
            SUBSTITUTION_STACK.remove();
        }
        return recorded;
    }
}
