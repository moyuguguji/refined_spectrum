package com.refinedspectrum.network;

import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.charger.InkChargerContainerMenu;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record InkChargerSyncPayload(
    int containerId,
    Map<InkColor, Long> storedInk,
    long totalCapacity,
    Optional<InkColor> selectedColor,
    int transferMode
) implements CustomPacketPayload {
    public static final Type<InkChargerSyncPayload> TYPE = new Type<>(RefinedSpectrumMod.id("ink_charger_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, InkChargerSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        InkChargerSyncPayload::containerId,
        ByteBufCodecs.map(HashMap::new, InkColor.PACKET_CODEC, ByteBufCodecs.VAR_LONG),
        InkChargerSyncPayload::storedInk,
        ByteBufCodecs.VAR_LONG,
        InkChargerSyncPayload::totalCapacity,
        ByteBufCodecs.optional(InkColor.PACKET_CODEC),
        InkChargerSyncPayload::selectedColor,
        ByteBufCodecs.VAR_INT,
        InkChargerSyncPayload::transferMode,
        InkChargerSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InkChargerSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = Minecraft.getInstance().player;
            if (player != null && player.containerMenu instanceof InkChargerContainerMenu menu
                && menu.containerId == payload.containerId()) {
                menu.applyClientSync(payload.storedInk(), payload.totalCapacity(), payload.selectedColor(), payload.transferMode());
            }
        });
    }
}
