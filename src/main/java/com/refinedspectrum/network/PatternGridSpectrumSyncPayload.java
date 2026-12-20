package com.refinedspectrum.network;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PatternGridSpectrumSyncPayload(int containerId, int modeId, boolean matched) implements CustomPacketPayload {
    public static final Type<PatternGridSpectrumSyncPayload> TYPE = new Type<>(RefinedSpectrumMod.id("pattern_grid_spectrum_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternGridSpectrumSyncPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        PatternGridSpectrumSyncPayload::containerId,
        ByteBufCodecs.VAR_INT,
        PatternGridSpectrumSyncPayload::modeId,
        ByteBufCodecs.BOOL,
        PatternGridSpectrumSyncPayload::matched,
        PatternGridSpectrumSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternGridSpectrumSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = Minecraft.getInstance().player;
            if (player != null && player.containerMenu instanceof PatternGridContainerMenu menu
                && menu.containerId == payload.containerId()
                && menu instanceof PatternGridSpectrumAccess access) {
                access.refinedSpectrum$applyClientSync(SpectrumPatternMode.byId(payload.modeId()), payload.matched());
            }
        });
    }
}
