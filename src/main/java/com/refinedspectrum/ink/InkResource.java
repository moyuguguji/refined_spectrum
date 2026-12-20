package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceTag;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceType;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.registries.SpectrumRegistries;
import java.util.List;

public record InkResource(InkColor color) implements PlatformResourceKey {
    public static final long INTERFACE_EXPORT_LIMIT = 1_000_000L;
    public static final long PROCESSING_PATTERN_LIMIT = 10_000_000L;

    @Override
    public long getInterfaceExportLimit() {
        return INTERFACE_EXPORT_LIMIT;
    }

    @Override
    public long getProcessingPatternLimit() {
        return PROCESSING_PATTERN_LIMIT;
    }

    @Override
    public List<ResourceTag> getTags() {
        return SpectrumRegistries.INK_COLOR
            .wrapAsHolder(this.color)
            .tags()
            .flatMap(tagKey -> SpectrumRegistries.INK_COLOR.getTag(tagKey).stream())
            .map(tag -> new ResourceTag(
                tag.key(),
                tag.stream().<PlatformResourceKey>map(holder -> new InkResource(holder.value())).toList()
            ))
            .toList();
    }

    @Override
    public ResourceType getResourceType() {
        return InkResourceType.INSTANCE;
    }
}
