package com.refinedspectrum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedspectrum.autocrafting.AutocraftingTaskContext;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.autocrafting.client.SpectrumPatternGridLayout;
import com.refinedspectrum.charger.InkChargerBlockEntity;
import com.refinedspectrum.ink.InkAmountFormatter;
import com.refinedspectrum.ink.InkStorageUtil;
import com.refinedspectrum.ink.RsNetworkInkCapability.TransferMode;
import com.refinedspectrum.ink.storage.InkStorageVariant;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

class RefinedSpectrumIntegrationTest {
    private static final Path RESOURCES_ROOT = Path.of("src", "main", "resources");

    @Test
    void inkStorageVariantsHaveExpectedCapacitiesAndIds() {
        assertEquals(64_000L, InkStorageVariant.SIXTY_FOUR_K.getCapacity());
        assertEquals(256_000L, InkStorageVariant.TWO_HUNDRED_FIFTY_SIX_K.getCapacity());
        assertEquals(1_024_000L, InkStorageVariant.THOUSAND_TWENTY_FOUR_K.getCapacity());
        assertEquals(4_096_000L, InkStorageVariant.FOUR_THOUSAND_NINETY_SIX_K.getCapacity());
        assertNull(InkStorageVariant.CREATIVE.getCapacity());
        assertNull(InkStorageVariant.CREATIVE.getStoragePartId());
        assertEquals("64,000", InkAmountFormatter.format(64_000L));
    }

    @Test
    void inkStorageUtilRespectsSpectrumOverflowSemantics() {
        // Spectrum InkStorage.addEnergy returns OVERFLOW (0 when 100% inserted!)
        InkStorage mock = new InkStorage() {
            private long stored = 0L;
            private final long capacity = 1_000L;

            @Override
            public boolean accepts(InkColor color) {
                return color != null;
            }

            @Override
            public long addEnergy(InkColor color, long amount) {
                long canFit = Math.min(amount, this.capacity - this.stored);
                this.stored += canFit;
                return amount - canFit; // overflow!
            }

            @Override
            public long drainEnergy(InkColor color, long amount) {
                long drained = Math.min(amount, this.stored);
                this.stored -= drained;
                return drained;
            }

            @Override
            public long getEnergy(InkColor color) {
                return this.stored;
            }

            @Override
            public Map<InkColor, Long> getEnergy() {
                return new HashMap<>();
            }

            @Override
            public void setEnergy(Map<InkColor, Long> energy, long total) {
            }

            @Override
            public long getMaxPerColor() {
                return this.capacity;
            }

            @Override
            public long getMaxTotal() {
                return this.capacity;
            }

            @Override
            public long getCurrentTotal() {
                return this.stored;
            }

            @Override
            public boolean isEmpty() {
                return this.stored == 0L;
            }

            @Override
            public boolean isFull() {
                return this.stored >= this.capacity;
            }

            @Override
            public void fillCompletely() {
                this.stored = this.capacity;
            }

            @Override
            public List<Component> getTooltip() {
                return List.of();
            }

            @Override
            public long getRoom(InkColor color) {
                if (color == null) {
                    throw new NullPointerException("Must not call getRoom when accepts() is false");
                }
                return this.capacity - this.stored;
            }

            @Override
            public void clearContent() {
                this.stored = 0L;
            }
        };

        // Guard against NPE when accepts(null) is false
        assertEquals(0L, InkStorageUtil.getSafeRoom(mock, null));
        assertEquals(0L, InkStorageUtil.addInk(mock, null, 500L));

        // Verify partial & full insertion with a dummy non-null InkColor
        InkColor dummy = new InkColor(net.minecraft.world.item.DyeColor.CYAN, 0xFF00FFFF, null);
        assertEquals(600L, InkStorageUtil.addInk(mock, dummy, 600L));
        assertEquals(600L, mock.getEnergy(dummy));
        assertEquals(400L, InkStorageUtil.addInk(mock, dummy, 900L));
        assertEquals(1_000L, mock.getEnergy(dummy));
        assertEquals(0L, InkStorageUtil.addInk(mock, dummy, 100L));
        assertEquals(300L, InkStorageUtil.drainInk(mock, dummy, 300L));
        assertEquals(700L, mock.getEnergy(dummy));
    }

    @Test
    void spectrumPatternModesAndTransferModesRoundTripCleanly() {
        assertEquals(7, SpectrumPatternMode.SPECTRUM_MODES.length);
        for (SpectrumPatternMode mode : SpectrumPatternMode.values()) {
            assertEquals(mode, SpectrumPatternMode.byId(mode.id()));
            assertEquals(mode, SpectrumPatternMode.byName(mode.serializedName()));
            if (mode.isActive()) {
                assertTrue(mode.translationKey().startsWith("block.spectrum."),
                    "Active mode must use official Spectrum translation key: " + mode);
            }
        }
        assertEquals(SpectrumPatternMode.NONE, SpectrumPatternMode.byName(null));
        assertEquals(SpectrumPatternMode.NONE, SpectrumPatternMode.byId(999));

        for (TransferMode tm : TransferMode.values()) {
            assertEquals(tm, TransferMode.byId(tm.id()));
        }
        assertEquals(TransferMode.IMPORT_DRAIN, TransferMode.EXPORT_CHARGE.next());
        assertEquals(TransferMode.BALANCE, TransferMode.IMPORT_DRAIN.next());
        assertEquals(TransferMode.EXPORT_CHARGE, TransferMode.BALANCE.next());
    }

    @Test
    void balanceModeFollowsColorPickerHalfRule() {
        // Empty item takes at most half of RS's stored ink per color
        assertEquals(5_000L, InkChargerBlockEntity.computeBalanceTransfer(10_000L, 0L, 6_400L, 10_000L));
        // Capped by item remaining capacity when RS has plenty
        assertEquals(6_400L, InkChargerBlockEntity.computeBalanceTransfer(100_000L, 0L, 6_400L, 10_000L));
        // Partially filled item balances to midpoint (1000 + 500) / 2 = 750 -> +250
        assertEquals(250L, InkChargerBlockEntity.computeBalanceTransfer(1_000L, 500L, 5_900L, 4_096L));
        // Item holding more than RS drains back to midpoint (0 + 6400) / 2 = 3200 -> -3200
        assertEquals(-3_200L, InkChargerBlockEntity.computeBalanceTransfer(0L, 6_400L, 0L, 4_096L));
        // Already balanced -> 0 transfer
        assertEquals(0L, InkChargerBlockEntity.computeBalanceTransfer(500L, 500L, 5_900L, 4_096L));
    }

    @Test
    void spectrumPatternGridLayoutsFitInsideInsetWithoutOverlap() {
        for (SpectrumPatternMode mode : SpectrumPatternMode.SPECTRUM_MODES) {
            SpectrumPatternGridLayout.ModeLayout layout = SpectrumPatternGridLayout.getLayout(mode);
            assertNotNull(layout, "Missing layout for " + mode);
            boolean hasInput = false;
            boolean hasOutput = false;
            for (int i = 0; i < layout.slots().size(); i++) {
                var s = layout.slots().get(i);
                if (s.input()) {
                    hasInput = true;
                } else {
                    hasOutput = true;
                }
                assertTrue(s.rx() >= 1 && s.rx() + 16 <= SpectrumPatternGridLayout.INSET_WIDTH - 1,
                    "Slot X out of inset bounds for " + mode + ": " + s);
                assertTrue(s.ry() >= 0 && s.ry() + 16 <= SpectrumPatternGridLayout.INSET_HEIGHT - 1,
                    "Slot Y out of inset bounds for " + mode + ": " + s);
                for (int j = i + 1; j < layout.slots().size(); j++) {
                    var o = layout.slots().get(j);
                    boolean overlaps = Math.abs(s.rx() - o.rx()) < 16 && Math.abs(s.ry() - o.ry()) < 16;
                    assertFalse(overlaps, "Overlapping slots in " + mode + ": " + s + " vs " + o);
                }
            }
            assertTrue(hasInput && hasOutput, "Layout must have input and output slots for " + mode);
        }
        // Fusion Shrine: 8 top item slots (0..7) + 1 bottom fluid slot (8) + 1 output slot (0)
        SpectrumPatternGridLayout.ModeLayout fusion = SpectrumPatternGridLayout.getLayout(SpectrumPatternMode.FUSION_SHRINE);
        long fusionInputs = fusion.slots().stream().filter(SpectrumPatternGridLayout.SlotSpec::input).count();
        assertEquals(9, fusionInputs, "Fusion Shrine must expose 8 item slots (0..7) + 1 bottom fluid slot (8)");
        SpectrumPatternGridLayout.SlotSpec fluidSlot = fusion.slots().stream()
            .filter(s -> s.input() && s.containerSlot() == 8)
            .findFirst()
            .orElseThrow();
        assertTrue(fluidSlot.ry() >= 30, "Fusion Shrine fluid slot (index 8) must be positioned on the bottom row");
    }

    @Test
    void allResourceJsonFilesParseCleanly() throws IOException {
        try (Stream<Path> walk = Files.walk(RESOURCES_ROOT)) {
            List<Path> jsonFiles = walk.filter(p -> p.toString().endsWith(".json")).toList();
            assertFalse(jsonFiles.isEmpty(), "Expected resource JSON files");
            for (Path file : jsonFiles) {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                JsonElement parsed = JsonParser.parseString(content);
                assertTrue(parsed.isJsonObject(), "Expected JSON object in " + file);
            }
        }
    }

    @Test
    void localizationKeysMatchBetweenEnglishAndChinese() throws IOException {
        JsonObject en = JsonParser.parseString(
            Files.readString(RESOURCES_ROOT.resolve("assets/refined_spectrum/lang/en_us.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();
        JsonObject zh = JsonParser.parseString(
            Files.readString(RESOURCES_ROOT.resolve("assets/refined_spectrum/lang/zh_cn.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();
        assertEquals(en.keySet(), zh.keySet(), "en_us.json and zh_cn.json must define identical translation keys");
        for (SpectrumPatternMode mode : SpectrumPatternMode.SPECTRUM_MODES) {
            String patternKey = "misc.refined_spectrum.pattern." + mode.serializedName();
            assertTrue(en.has(patternKey), "Missing English pattern translation: " + patternKey);
            assertTrue(zh.has(patternKey), "Missing Chinese pattern translation: " + patternKey);
        }
    }

    @Test
    void allMixinsListedInConfigExistAndMatchTargetShadows() throws Exception {
        JsonObject mixinCfg = JsonParser.parseString(
            Files.readString(RESOURCES_ROOT.resolve("refined_spectrum.mixins.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();
        String pkg = mixinCfg.get("package").getAsString();
        ClassLoader cl = this.getClass().getClassLoader();
        for (String section : List.of("mixins", "client")) {
            for (JsonElement el : mixinCfg.getAsJsonArray(section)) {
                String className = pkg + "." + el.getAsString();
                ClassNode mixinNode = readClassNode(cl, className);
                String targetInternalName = resolveMixinTargetInternalName(mixinNode, className);
                ClassNode targetNode = readClassNode(cl, targetInternalName.replace('/', '.'));

                // Verify every @Shadow field exists with exact JVM descriptor on target class
                for (FieldNode f : mixinNode.fields) {
                    if (hasAnnotation(f.visibleAnnotations, f.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;")) {
                        boolean found = targetNode.fields.stream()
                            .anyMatch(tf -> tf.name.equals(f.name) && tf.desc.equals(f.desc));
                        assertTrue(
                            found,
                            "@Shadow field " + f.name + " " + f.desc + " in " + className
                                + " not found on target " + targetNode.name
                        );
                    }
                }
                // Verify every @Shadow method exists with exact JVM descriptor on target class
                for (MethodNode m : mixinNode.methods) {
                    if (hasAnnotation(m.visibleAnnotations, m.invisibleAnnotations, "Lorg/spongepowered/asm/mixin/Shadow;")) {
                        boolean found = targetNode.methods.stream()
                            .anyMatch(tm -> tm.name.equals(m.name) && tm.desc.equals(m.desc));
                        assertTrue(
                            found,
                            "@Shadow method " + m.name + m.desc + " in " + className
                                + " not found on target " + targetNode.name
                        );
                    }
                }
            }
        }
    }

    private static ClassNode readClassNode(ClassLoader cl, String className) throws IOException {
        String res = className.replace('.', '/') + ".class";
        try (InputStream is = cl.getResourceAsStream(res)) {
            assertNotNull(is, "Could not load class bytecode for " + className);
            ClassNode node = new ClassNode();
            new ClassReader(is).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
            return node;
        }
    }

    private static boolean hasAnnotation(List<AnnotationNode> vis, List<AnnotationNode> invis, String desc) {
        if (vis != null && vis.stream().anyMatch(a -> desc.equals(a.desc))) {
            return true;
        }
        return invis != null && invis.stream().anyMatch(a -> desc.equals(a.desc));
    }

    private static String resolveMixinTargetInternalName(ClassNode mixinNode, String className) {
        List<AnnotationNode> all = new java.util.ArrayList<>();
        if (mixinNode.invisibleAnnotations != null) {
            all.addAll(mixinNode.invisibleAnnotations);
        }
        if (mixinNode.visibleAnnotations != null) {
            all.addAll(mixinNode.visibleAnnotations);
        }
        for (AnnotationNode ann : all) {
            if ("Lorg/spongepowered/asm/mixin/Mixin;".equals(ann.desc) && ann.values != null) {
                for (int i = 0; i < ann.values.size(); i += 2) {
                    String key = (String) ann.values.get(i);
                    Object val = ann.values.get(i + 1);
                    if ("value".equals(key) && val instanceof List<?> list && !list.isEmpty()) {
                        return ((Type) list.getFirst()).getInternalName();
                    }
                    if ("targets".equals(key) && val instanceof List<?> list && !list.isEmpty()) {
                        return ((String) list.getFirst()).replace('.', '/');
                    }
                }
            }
        }
        throw new AssertionError("No @Mixin target found on " + className);
    }

    @Test
    void allModelTexturesResolveToExistingPngFilesAndInkIconIsSolidSquare() throws IOException {
        Path modelsDir = RESOURCES_ROOT.resolve("assets/refined_spectrum/models");
        try (Stream<Path> walk = Files.walk(modelsDir)) {
            List<Path> models = walk.filter(p -> p.toString().endsWith(".json")).toList();
            assertFalse(models.isEmpty());
            for (Path modelFile : models) {
                JsonObject obj = JsonParser.parseString(Files.readString(modelFile, StandardCharsets.UTF_8)).getAsJsonObject();
                if (obj.has("textures")) {
                    JsonObject textures = obj.getAsJsonObject("textures");
                    for (Map.Entry<String, JsonElement> entry : textures.entrySet()) {
                        String texRef = entry.getValue().getAsString();
                        if (texRef.startsWith("refined_spectrum:")) {
                            String relPath = texRef.substring("refined_spectrum:".length());
                            Path png = RESOURCES_ROOT.resolve("assets/refined_spectrum/textures/" + relPath + ".png");
                            assertTrue(Files.exists(png), "Missing texture PNG " + png + " referenced by " + modelFile);
                        }
                    }
                }
            }
        }
        Path inkIcon = RESOURCES_ROOT.resolve("assets/refined_spectrum/textures/types/ink.png");
        assertTrue(Files.exists(inkIcon));
        BufferedImage img = ImageIO.read(inkIcon.toFile());
        assertEquals(16, img.getWidth());
        assertEquals(16, img.getHeight());
        assertEquals(0xFFFFFFFF, img.getRGB(0, 0), "Ink texture must be a solid opaque white square");
        assertEquals(0xFFFFFFFF, img.getRGB(15, 15), "Ink texture must be a solid opaque white square");
        assertTrue(Files.exists(RESOURCES_ROOT.resolve("assets/refined_spectrum/textures/gui/sprites/ink_resource_type.png")));
    }

    @Test
    void resonanceUpgradeRecipeTargetsSpectrumResonanceEnchantment() throws IOException {
        JsonObject recipe = JsonParser.parseString(
            Files.readString(RESOURCES_ROOT.resolve("data/refined_spectrum/recipe/resonance_upgrade.json"), StandardCharsets.UTF_8)
        ).getAsJsonObject();
        assertEquals("refinedstorage:upgrade_with_enchanted_book", recipe.get("type").getAsString());
        assertEquals("spectrum:resonance", recipe.get("enchantment").getAsString());
        assertEquals(1, recipe.get("level").getAsInt());
        assertEquals("refined_spectrum:resonance_upgrade", recipe.getAsJsonObject("result").get("id").getAsString());
    }

    @Test
    void autocraftingTaskContextTracksPlayerActorAcrossNestedSteps() {
        assertNull(AutocraftingTaskContext.getCurrentPlayerName());
        AutocraftingTaskContext.push(new PlayerActor("Alice"));
        assertEquals("Alice", AutocraftingTaskContext.getCurrentPlayerName());
        AutocraftingTaskContext.push(Actor.EMPTY);
        assertNull(AutocraftingTaskContext.getCurrentPlayerName());
        AutocraftingTaskContext.pop();
        assertEquals("Alice", AutocraftingTaskContext.getCurrentPlayerName());
        AutocraftingTaskContext.pop();
        assertNull(AutocraftingTaskContext.getCurrentPlayerName());
    }

    @Test
    void pastelNodeMixinsMatchTargetMethodsAndAccessorFields() throws Exception {
        ClassLoader cl = this.getClass().getClassLoader();
        ClassNode pastelNodeBlock = readClassNode(cl, "de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlock");
        assertTrue(
            pastelNodeBlock.methods.stream().anyMatch(m -> m.name.equals("canSurvive")),
            "PastelNodeBlock must declare canSurvive for PastelNodeBlockMixin"
        );

        ClassNode pastelNodeBe = readClassNode(cl, "de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity");
        assertTrue(
            pastelNodeBe.methods.stream().anyMatch(m -> m.name.equals("tick")),
            "PastelNodeBlockEntity must declare tick for PastelNodeCableMixin"
        );
        assertTrue(
            pastelNodeBe.methods.stream().anyMatch(m -> m.name.equals("setRemoved") && m.desc.equals("()V")),
            "PastelNodeBlockEntity must declare setRemoved()V for PastelNodeCableMixin"
        );
        assertTrue(
            pastelNodeBe.fields.stream().anyMatch(f -> f.name.equals("lastTransferTick") && f.desc.equals("J")),
            "PastelNodeBlockEntity must declare long lastTransferTick for PastelNodeBlockEntityAccessor"
        );
    }

    @Test
    void pastelNodeRsNetworkNodeSetActiveIsIdempotent() {
        var node = new com.refinedspectrum.pastel.PastelNodeRsNetworkNode(null);
        assertFalse(node.isActive());
        node.setActive(true);
        assertTrue(node.isActive());
        // Calling setActive(true) again must NOT throw "The current delegate is still set"
        node.setActive(true);
        assertTrue(node.isActive());
        node.setActive(false);
        assertFalse(node.isActive());
        node.setActive(false);
        assertFalse(node.isActive());
    }

    @Test
    void autocraftingTaskContextRecordsFuzzySubstitutionsSafely() {
        record DummyKey(String id) implements com.refinedmods.refinedstorage.api.resource.ResourceKey {
        }
        var expected = new DummyKey("expected");
        var actual = new DummyKey("actual");
        // Outside beginBeforeInsert, recording is a safe no-op
        AutocraftingTaskContext.recordFuzzySubstitution(expected, actual, 1L);
        assertTrue(AutocraftingTaskContext.endBeforeInsert().isEmpty());

        AutocraftingTaskContext.beginBeforeInsert();
        AutocraftingTaskContext.recordFuzzySubstitution(expected, expected, 1L); // ignored (equal)
        AutocraftingTaskContext.recordFuzzySubstitution(expected, actual, 2L);
        var subs = AutocraftingTaskContext.endBeforeInsert();
        assertEquals(1, subs.size());
        assertEquals(expected, subs.getFirst().expected());
        assertEquals(actual, subs.getFirst().actual());
        assertEquals(2L, subs.getFirst().amount());
    }

    @Test
    void monitorFixMixinsAndAccessorsMatchTargetBytecode() throws Exception {
        ClassLoader cl = this.getClass().getClassLoader();
        ClassNode abstractTaskPattern = readClassNode(cl, "com.refinedmods.refinedstorage.api.autocrafting.task.AbstractTaskPattern");
        assertTrue(
            abstractTaskPattern.fields.stream().anyMatch(f -> f.name.equals("ingredients") && f.desc.equals("Ljava/util/Map;")),
            "AbstractTaskPattern must declare Map ingredients"
        );

        ClassNode autocraftingComp = readClassNode(cl, "com.refinedmods.refinedstorage.api.network.impl.autocrafting.AutocraftingNetworkComponentImpl");
        assertTrue(
            autocraftingComp.fields.stream().anyMatch(f -> f.name.equals("providers") && f.desc.equals("Ljava/util/Set;")),
            "AutocraftingNetworkComponentImpl must declare Set providers"
        );

        ClassNode taskImpl = readClassNode(cl, "com.refinedmods.refinedstorage.api.autocrafting.task.TaskImpl");
        assertTrue(
            taskImpl.methods.stream().anyMatch(m -> m.name.equals("beforeInsert")),
            "TaskImpl must declare beforeInsert"
        );

        ClassNode autocrafter = readClassNode(cl, "com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity");
        assertTrue(
            autocrafter.methods.stream().anyMatch(m -> m.name.equals("getKey")),
            "AutocrafterBlockEntity must declare getKey"
        );
    }

    @Test
    void liquidXpHelperResolvesRatiosAndAlignsDrainAmounts() {
        var kibe = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("kibe", "liquid_xp");
        var soph = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sophisticatedcore", "xp_still");
        var other = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("othermod", "essence");
        var water = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", "water");

        assertEquals(10, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(kibe, true));
        assertEquals(10, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(kibe, false));
        assertEquals(20, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(soph, true));
        assertEquals(20, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(soph, false));
        assertEquals(20, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(other, true));
        assertEquals(0, com.refinedspectrum.xp.LiquidXpHelper.getMbPerXp(water, false));

        // Exact alignment (no wasted partial mB)
        assertEquals(100, com.refinedspectrum.xp.LiquidXpHelper.computeDrainableMb(105, 50, 10));
        assertEquals(100, com.refinedspectrum.xp.LiquidXpHelper.computeDrainableMb(1000, 10, 10));
        assertEquals(980, com.refinedspectrum.xp.LiquidXpHelper.computeDrainableMb(999, 100, 20));
        assertEquals(0, com.refinedspectrum.xp.LiquidXpHelper.computeDrainableMb(15, 100, 20));
        // Overflow safety on high-Efficiency Knowledge Gem (e.g. 200M room * 20 mB/XP > Integer.MAX_VALUE)
        assertEquals(1000, com.refinedspectrum.xp.LiquidXpHelper.computeDrainableMb(1000, 200_000_000, 20));
    }
}
