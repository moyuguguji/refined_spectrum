package com.refinedspectrum.compat.jei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.dafuqs.spectrum.api.ink.color.InkColor;

public record InkStack(InkColor color, long amount) {
    public static final Codec<InkStack> CODEC = RecordCodecBuilder.create(
        ins -> ins.group(
            InkColor.CODEC.fieldOf("color").forGetter(InkStack::color),
            Codec.LONG.optionalFieldOf("amount", 100L).forGetter(InkStack::amount)
        ).apply(ins, InkStack::new)
    );
}
