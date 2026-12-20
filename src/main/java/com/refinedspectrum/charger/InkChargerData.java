package com.refinedspectrum.charger;

import de.dafuqs.spectrum.api.ink.color.InkColor;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record InkChargerData(
    Map<InkColor, Long> storedInk,
    long totalCapacity,
    Optional<InkColor> selectedColor,
    int transferMode
) {
    public static final StreamCodec<RegistryFriendlyByteBuf, InkChargerData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.map(HashMap::new, InkColor.PACKET_CODEC, ByteBufCodecs.VAR_LONG),
        InkChargerData::storedInk,
        ByteBufCodecs.VAR_LONG,
        InkChargerData::totalCapacity,
        ByteBufCodecs.optional(InkColor.PACKET_CODEC),
        InkChargerData::selectedColor,
        ByteBufCodecs.VAR_INT,
        InkChargerData::transferMode,
        InkChargerData::new
    );
}
