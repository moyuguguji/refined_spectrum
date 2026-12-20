package com.refinedspectrum.ink;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.refinedmods.refinedstorage.api.network.impl.node.grid.GridOperationsImpl;
import com.refinedmods.refinedstorage.api.network.node.grid.GridOperations;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.storage.StorageType;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceType;
import com.refinedmods.refinedstorage.common.storage.SameTypeStorageType;
import com.refinedspectrum.RefinedSpectrumMod;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public enum InkResourceType implements ResourceType {
    INSTANCE;

    public static final long DEFAULT_FLASK_AMOUNT = 6_400L;

    public static final MapCodec<InkResource> INK_MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            InkColor.CODEC.fieldOf("color").forGetter(InkResource::color)
        ).apply(instance, InkResource::new)
    );

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final MapCodec<PlatformResourceKey> MAP_CODEC = (MapCodec) INK_MAP_CODEC;

    public static final Codec<InkResource> CODEC = INK_MAP_CODEC.codec();

    public static final StreamCodec<RegistryFriendlyByteBuf, InkResource> INK_STREAM_CODEC = StreamCodec.of(
        (buf, resource) -> InkColor.PACKET_CODEC.encode(buf, resource.color()),
        buf -> new InkResource(InkColor.PACKET_CODEC.decode(buf))
    );

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final StreamCodec<RegistryFriendlyByteBuf, PlatformResourceKey> STREAM_CODEC = (StreamCodec) INK_STREAM_CODEC;

    public static final StorageType STORAGE_TYPE = new SameTypeStorageType<>(
        CODEC,
        resource -> resource instanceof InkResource,
        InkResource.class::cast,
        100L,
        DEFAULT_FLASK_AMOUNT
    );

    private static final MutableComponent TITLE = Component.translatable("misc.refined_spectrum.resource_type.ink");
    private static final ResourceLocation SPRITE = RefinedSpectrumMod.id("ink_resource_type");

    @Override
    public MapCodec<PlatformResourceKey> getMapCodec() {
        return MAP_CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, PlatformResourceKey> getStreamCodec() {
        return STREAM_CODEC;
    }

    @Override
    public MutableComponent getTitle() {
        return TITLE;
    }

    @Override
    public ResourceLocation getSprite() {
        return SPRITE;
    }

    @Override
    public long normalizeAmount(double amount) {
        return Math.max(0L, Math.round(amount));
    }

    @Override
    public double getDisplayAmount(long amount) {
        return (double) amount;
    }

    @Override
    public long getInterfaceExportLimit() {
        return InkResource.INTERFACE_EXPORT_LIMIT;
    }

    @Override
    public GridOperations createGridOperations(RootStorage rootStorage, Actor actor) {
        return new GridOperationsImpl(rootStorage, actor, resource -> Long.MAX_VALUE, DEFAULT_FLASK_AMOUNT);
    }
}
