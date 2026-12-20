package com.refinedspectrum.network;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PatternGridSpectrumModePayload(int containerId, int modeId) implements CustomPacketPayload {
    public static final Type<PatternGridSpectrumModePayload> TYPE = new Type<>(RefinedSpectrumMod.id("pattern_grid_spectrum_mode"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternGridSpectrumModePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        PatternGridSpectrumModePayload::containerId,
        ByteBufCodecs.VAR_INT,
        PatternGridSpectrumModePayload::modeId,
        PatternGridSpectrumModePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternGridSpectrumModePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PatternGridContainerMenu menu
                && menu.containerId == payload.containerId()
                && menu instanceof PatternGridSpectrumAccess access) {
                access.refinedSpectrum$setSpectrumMode(SpectrumPatternMode.byId(payload.modeId()));
            }
        });
    }
}
