package com.refinedspectrum.ink.grid;

import com.refinedmods.refinedstorage.api.network.node.grid.GridExtractMode;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.repository.ResourceRepository;
import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import com.refinedmods.refinedstorage.common.api.grid.GridScrollMode;
import com.refinedmods.refinedstorage.common.api.grid.strategy.GridExtractionStrategy;
import com.refinedmods.refinedstorage.common.api.grid.strategy.GridScrollingStrategy;
import com.refinedmods.refinedstorage.common.api.grid.view.AbstractGridResource;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResource;
import com.refinedmods.refinedstorage.common.api.grid.view.GridResourceAttributeKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceRendering;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceType;
import com.refinedmods.refinedstorage.common.support.tooltip.MouseClientTooltipComponent;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkResourceType;
import com.refinedspectrum.ink.client.InkRenderer;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.registries.SpectrumRegistries;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public final class InkGridResource extends AbstractGridResource<InkResource> {
    private final int id;
    private final ResourceRendering rendering;
    private final List<Component> tooltip;

    public InkGridResource(
        InkResource resource,
        String name,
        Function<GridResourceAttributeKey, Set<String>> attributes
    ) {
        super(resource, name, attributes);
        this.id = SpectrumRegistries.INK_COLOR.getId(resource.color());
        this.rendering = RefinedStorageClientApi.INSTANCE.getResourceRendering(InkResource.class);
        this.tooltip = List.of(resource.color().getColoredInkName());
    }

    @Override
    public int getRegistryId() {
        return this.id;
    }

    @Override
    public List<ClientTooltipComponent> getExtractionHints(ItemStack carriedStack, ResourceRepository<GridResource> repository) {
        if (carriedStack.isEmpty() || carriedStack.getCount() != 1) {
            return List.of();
        }
        ItemStack modified = carriedStack.copy();
        InkCapability cap = modified.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canFill()) {
            return List.of();
        }
        InkStorage storage = cap.getStorage();
        if (!storage.accepts(this.resource.color()) || storage.getRoom(this.resource.color()) <= 0L) {
            return List.of();
        }
        long avail = repository.getAmount(this.resource);
        long toAdd = Math.min(avail > 0L ? avail : InkResourceType.DEFAULT_FLASK_AMOUNT, storage.getRoom(this.resource.color()));
        if (toAdd <= 0L) {
            return List.of();
        }
        storage.addEnergy(this.resource.color(), toAdd);
        cap.markDirty();
        return List.of(MouseClientTooltipComponent.item(MouseClientTooltipComponent.Type.LEFT, modified, null));
    }

    @Nullable
    @Override
    public ResourceAmount getAutocraftingRequest() {
        return new ResourceAmount(this.resource, 100L);
    }

    @Override
    public boolean canExtract(ItemStack carriedStack, ResourceRepository<GridResource> repository) {
        if (this.getAmount(repository) == 0L) {
            return false;
        }
        if (carriedStack.isEmpty()) {
            return true;
        }
        if (carriedStack.getCount() != 1) {
            return false;
        }
        InkCapability cap = carriedStack.getCapability(InkCapabilities.ITEM, null);
        return cap != null
            && cap.canFill()
            && cap.getStorage().accepts(this.resource.color())
            && cap.getStorage().getRoom(this.resource.color()) > 0L;
    }

    @Override
    public void onExtract(GridExtractMode extractMode, boolean cursor, GridExtractionStrategy extractionStrategy) {
        extractionStrategy.onExtract(this.resource, extractMode, cursor);
    }

    @Override
    public void onScroll(GridScrollMode scrollMode, GridScrollingStrategy scrollingStrategy) {
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        InkRenderer.render(graphics.pose(), x, y, this.resource.color());
    }

    @Override
    public String getDisplayedAmount(ResourceRepository<GridResource> repository) {
        return this.rendering.formatAmount(this.getAmount(repository), true);
    }

    @Override
    public String getAmountInTooltip(ResourceRepository<GridResource> repository) {
        return this.rendering.formatAmount(this.getAmount(repository));
    }

    @Override
    public boolean belongsToResourceType(ResourceType resourceType) {
        return resourceType == InkResourceType.INSTANCE;
    }

    @Override
    public List<Component> getTooltip() {
        return this.tooltip;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage() {
        return Optional.empty();
    }
}
