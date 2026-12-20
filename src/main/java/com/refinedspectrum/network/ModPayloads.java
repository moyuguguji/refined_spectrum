package com.refinedspectrum.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModPayloads {
    private ModPayloads() {
    }

    public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
            InkChargerSyncPayload.TYPE,
            InkChargerSyncPayload.STREAM_CODEC,
            InkChargerSyncPayload::handle
        );
        registrar.playToServer(
            InkChargerConfigPayload.TYPE,
            InkChargerConfigPayload.STREAM_CODEC,
            InkChargerConfigPayload::handle
        );
        registrar.playToServer(
            PatternGridSpectrumModePayload.TYPE,
            PatternGridSpectrumModePayload.STREAM_CODEC,
            PatternGridSpectrumModePayload::handle
        );
        registrar.playToClient(
            PatternGridSpectrumSyncPayload.TYPE,
            PatternGridSpectrumSyncPayload.STREAM_CODEC,
            PatternGridSpectrumSyncPayload::handle
        );
    }
}
