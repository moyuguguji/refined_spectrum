package com.refinedspectrum.ink.grid;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.resource.repository.ResourceRepositoryMapper;
import com.refinedmods.refinedstorage.common.api.grid.GridResourceAttributeKeys;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResourceAttributeKey;
import com.refinedspectrum.ink.InkResource;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.registries.SpectrumRegistries;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class InkGridResourceRepositoryMapper implements ResourceRepositoryMapper<GridResource> {
    @Override
    public GridResource apply(ResourceKey resource) {
        InkResource inkResource = (InkResource) resource;
        String name = inkResource.color().getColoredInkName().getString();
        ResourceLocation id = SpectrumRegistries.INK_COLOR.getKey(inkResource.color());
        String modId = id != null ? id.getNamespace() : "spectrum";
        String modName = ModList.get()
            .getModContainerById(modId)
            .map(container -> container.getModInfo().getDisplayName())
            .orElse("Spectrum");
        Set<String> tags = getTags(inkResource.color());
        Map<GridResourceAttributeKey, Supplier<Set<String>>> attributes = Map.of(
            GridResourceAttributeKeys.MOD_ID, Suppliers.ofInstance(Set.of(modId)),
            GridResourceAttributeKeys.MOD_NAME, Suppliers.ofInstance(Set.of(modName)),
            GridResourceAttributeKeys.TAGS, Suppliers.ofInstance(tags),
            GridResourceAttributeKeys.TOOLTIP, Suppliers.ofInstance(Set.of(name))
        );
        return new InkGridResource(inkResource, name, k -> attributes.getOrDefault(k, Collections::emptySet).get());
    }

    private static Set<String> getTags(InkColor color) {
        return SpectrumRegistries.INK_COLOR
            .getResourceKey(color)
            .flatMap(SpectrumRegistries.INK_COLOR::getHolder)
            .stream()
            .flatMap(Holder::tags)
            .map(tagKey -> tagKey.location().getPath())
            .collect(Collectors.toSet());
    }
}
