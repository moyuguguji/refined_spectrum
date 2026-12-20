package com.refinedspectrum.network;

import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.charger.InkChargerContainerMenu;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record InkChargerConfigPayload(
    int containerId,
    boolean updateColor,
    Optional<InkColor> selectedColor,
    boolean updateMode,
    int transferMode
) implements CustomPacketPayload {
    public static final Type<InkChargerConfigPayload> TYPE = new Type<>(RefinedSpectrumMod.id("ink_charger_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, InkChargerConfigPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        InkChargerConfigPayload::containerId,
        ByteBufCodecs.BOOL,
        InkChargerConfigPayload::updateColor,
        ByteBufCodecs.optional(InkColor.PACKET_CODEC),
        InkChargerConfigPayload::selectedColor,
        ByteBufCodecs.BOOL,
        InkChargerConfigPayload::updateMode,
        ByteBufCodecs.VAR_INT,
        InkChargerConfigPayload::transferMode,
        InkChargerConfigPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(InkChargerConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof InkChargerContainerMenu menu
                && menu.containerId == payload.containerId()) {
                if (payload.updateColor()) {
                    menu.setSelectedColorFromClient(payload.selectedColor());
                }
                if (payload.updateMode()) {
                    menu.setTransferModeFromClient(payload.transferMode());
                }
            }
        });
    }
}
