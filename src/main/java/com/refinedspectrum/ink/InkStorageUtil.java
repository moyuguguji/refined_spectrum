package com.refinedspectrum.ink;

import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;

/**
 * Safe helpers around Spectrum's {@link InkStorage} contract.
 *
 * <p>Important Spectrum API semantics:
 * <ul>
 *   <li>{@link InkStorage#addEnergy(InkColor, long)} returns the <b>overflow / leftover</b>
 *       amount that could NOT be inserted (so {@code 0L} means 100% was inserted).</li>
 *   <li>{@link InkStorage#drainEnergy(InkColor, long)} returns the actual amount drained.</li>
 *   <li>{@link InkStorage#getRoom(InkColor)} can throw NPE on {@code IndividualCappedInkStorage}
 *       if {@link InkStorage#accepts(InkColor)} is {@code false}, so always guard with {@code accepts}.</li>
 * </ul>
 */
public final class InkStorageUtil {
    private InkStorageUtil() {
    }

    public static long getSafeRoom(InkStorage storage, InkColor color) {
        if (!storage.accepts(color)) {
            return 0L;
        }
        return Math.max(0L, storage.getRoom(color));
    }

    /**
     * Inserts up to {@code amount} of {@code color} into {@code storage} and returns the
     * <b>actual amount inserted</b> (NOT the overflow returned by Spectrum's {@code addEnergy}).
     */
    public static long addInk(InkStorage storage, InkColor color, long amount) {
        if (amount <= 0L || !storage.accepts(color)) {
            return 0L;
        }
        long room = getSafeRoom(storage, color);
        long toAdd = Math.min(amount, room);
        if (toAdd <= 0L) {
            return 0L;
        }
        long overflow = storage.addEnergy(color, toAdd);
        return Math.max(0L, toAdd - Math.max(0L, overflow));
    }

    /**
     * Drains up to {@code amount} of {@code color} from {@code storage} and returns the actual amount drained.
     */
    public static long drainInk(InkStorage storage, InkColor color, long amount) {
        if (amount <= 0L) {
            return 0L;
        }
        long available = storage.getEnergy(color);
        long toDrain = Math.min(amount, available);
        if (toDrain <= 0L) {
            return 0L;
        }
        return Math.max(0L, storage.drainEnergy(color, toDrain));
    }
}
