package com.gtocore.integration.emi;

import com.gtocore.api.data.material.GTOMaterialFlags;
import com.gtocore.api.research.ExResearchManager;
import com.gtocore.api.research.STCDataItemHelper;
import com.gtocore.api.research.techtree.TechTreeManager;
import com.gtocore.common.CommonProxy;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.GTORecipeTypes;
import com.gtocore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineV2;
import com.gtocore.config.GTOConfig;
import com.gtocore.config.GTORules;
import com.gtocore.data.techtree.BaseNodes;
import com.gtocore.integration.Mods;
import com.gtocore.integration.chisel.ChiselRecipe;
import com.gtocore.integration.emi.apotheosis.ApotheosisEmi;
import com.gtocore.integration.emi.arsnouveau.ArsNouveauEmi;
import com.gtocore.integration.emi.electrochemistry.IonEmiStack;
import com.gtocore.integration.emi.electrochemistry.IonEmiStackSerializer;
import com.gtocore.integration.emi.farmersrespite.FarmersRespiteEmi;
import com.gtocore.integration.emi.jer.JerEmi;
import com.gtocore.integration.emi.multipage.MultiblockInfoEmiRecipe;
import com.gtocore.integration.emi.mythicbotany.MythicBotanyEmi;
import com.gtocore.integration.emi.oreprocessing.OreProcessingEmiCategory;
import com.gtocore.integration.emi.primordial_reconstructor.PrimordialReconstructorDisassemblyEmiCategory;
import com.gtocore.integration.emi.research.DataScanningEmiRecipe;
import com.gtocore.integration.emi.research.PlanetarySamplingEmiRecipe;
import com.gtocore.integration.emi.research.ResearchTagEmiStack;
import com.gtocore.integration.emi.research.ResearchTagEmiStackSerializer;
import com.gtocore.integration.emi.research.TechNodeEmiStack;
import com.gtocore.integration.emi.research.TechNodeEmiStackSerializer;
import com.gtocore.integration.emi.research.TechTreeEmiRecipe;
import com.gtocore.integration.emi.space.SatelliteEmiCategory;
import com.gtocore.integration.ftbquests.emi.QuestEmiPlugin;

import com.gtolib.GTOCore;
import com.gtolib.api.GTOApi;
import com.gtolib.api.ae2.me2in1.ME2in1Helper;
import com.gtolib.api.ae2.me2in1.Me2in1Menu;
import com.gtolib.api.ae2.me2in1.Wireless;
import com.gtolib.api.ae2.me2in1.emi.CategoryMappingSubMenu;
import com.gtolib.api.data.Dimension;
import com.gtolib.api.emi.stack.EmiSearchTextStack;
import com.gtolib.api.emi.stack.EmiSearchTextStackSerializer;
import com.gtolib.api.emi.stack.EmiTagprefixStack;
import com.gtolib.api.emi.stack.EmiTagprefixStackSerializer;
import com.gtolib.emi.CraftingStationEmiHooks;
import com.gtolib.gtm.recipe.editor.CraftAction;
import com.gtolib.gtm.recipe.editor.GTEmiRecipeHandler;
import com.gtolib.monitor.MonitorControlFactory;
import com.gtolib.monitor.MonitorEditorFactory;
import com.gtolib.monitor.MonitorHudEditorFactory;
import com.gtolib.utils.GTOUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.ui.RecipeTierPreview;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTFluids;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.fluid.potion.PotionFluid;
import com.gregtechceu.gtceu.integration.emi.circuit.GTProgrammedCircuitCategory;
import com.gregtechceu.gtceu.integration.emi.orevein.GTBedrockFluidEmiCategory;
import com.gregtechceu.gtceu.integration.emi.orevein.GTBedrockOreEmiCategory;
import com.gregtechceu.gtceu.integration.emi.orevein.GTOreVeinEmiCategory;
import com.gregtechceu.gtceu.integration.emi.recipe.FrontLitEmiStack;
import com.gregtechceu.gtceu.integration.emi.recipe.GTRecipeEMICategory;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.material.Fluid;

import appeng.core.AppEng;
import appeng.integration.modules.emi.AppEngEmiPlugin;
import appeng.integration.modules.emi.EmiEncodePatternHandler;
import appeng.integration.modules.emi.EmiUseCraftingRecipeHandler;
import appeng.integration.modules.emi.IStackInteractionScreen;
import appeng.menu.me.items.PatternEncodingTermMenu;

import com.gto.datasynclib.util.ByteBufCodecExtends;

import com.arsmeteorites.arsmeteorites.ArsMeteorites;
import com.arsmeteorites.arsmeteorites.emi.MeteoritesEmiPlugin;
import com.glodblock.github.extendedae.xmod.emi.ExtendedAEEmiPlugin;
import com.lowdragmc.lowdraglib.LDLib;
import com.lowdragmc.lowdraglib.emi.EMIPlugin;
import com.lowdragmc.lowdraglib.gui.modular.ModularUIContainer;
import com.lowdragmc.lowdraglib.gui.modular.ModularUIGuiContainer;
import de.mari_023.ae2wtlib.wct.WCTMenu;
import de.mari_023.ae2wtlib.wet.WETMenu;
import dev.emi.emi.VanillaPlugin;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.registry.EmiPluginContainer;
import dev.emi.emi.runtime.EmiReloadLog;
import dev.emi.emi.screen.EmiScreenManager;
import io.github.prismwork.emitrades.EMITradesPlugin;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.client.integration.emi.BotaniaEmiPlugin;
import vazkii.botania.extrabotany.api.ExtraBotanyAPI;
import vazkii.botania.extrabotany.client.integration.emi.EmiExtrabotanyPlugin;
import vectorwing.farmersdelight.FarmersDelight;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Consumer;

public final class GTEMIPlugin implements EmiPlugin {

    public static void init() {
        RecipeTierPreview.register(ManaTierPreview::of);
        GTOApi.EMI_PLUGIN_EVENT.addListener(CommonProxy.class, GTEMIPlugin::addEMIPlugin);
        if (GTOConfig.INSTANCE.misc.enableEmiJeiExternalPlugins.length > 0) {
            var emi = new ReferenceOpenHashSet<Class<? extends EmiPlugin>>();
            for (var name : GTOConfig.INSTANCE.misc.enableEmiJeiExternalPlugins) {
                try {
                    var clazz = Class.forName(name);
                    if (EmiPlugin.class.isAssignableFrom(clazz)) {
                        emi.add(clazz.asSubclass(EmiPlugin.class));
                    }
                } catch (Throwable ignored) {}
            }
            if (!emi.isEmpty()) {
                GTOApi.EMI_PLUGIN_EVENT.addListener(GTOConfig.class, c -> emi.forEach(clazz -> {
                    try {
                        c.accept(new EmiPluginContainer(clazz.getDeclaredConstructor().newInstance(), clazz.getName()));
                    } catch (Throwable ignored) {}
                }));
            }
        }
        GTOApi.EMI_HIDE_ITEM_EVENT.addListener(HiddenItems.class, HiddenItems::registerHiddenItems);
        if (GTCEu.isClientSide()) {
            GTOApi.EMI_ADD_STACK_EVENT.addListener(IonEmiStack.class, IonEmiStack::registerIonEmiStacks);
            GTOApi.EMI_ADD_STACK_EVENT.addListener(TechNodeEmiStack.class, TechNodeEmiStack::registerTechNodeEmiStack);
            GTOApi.EMI_ADD_STACK_EVENT.addListener(ResearchTagEmiStack.class, ResearchTagEmiStack::registerResearchTagEmiStack);
        }
    }

    private static void addEMIPlugin(Consumer<EmiPluginContainer> list) {
        list.accept(new EmiPluginContainer(new VanillaPlugin(), "emi"));
        list.accept(new EmiPluginContainer(new EMITradesPlugin(), "emitrades"));
        if (Mods.SOPHISTICATEDBACKPACKS.isLoaded()) {
            list.accept(new EmiPluginContainer(new net.p3pp3rf1y.sophisticatedbackpacks.compat.recipeviewers.emi.BackpackEmiPlugin(), "backpack"));
        }
        if (Mods.SOPHISTICATEDSTORAGE.isLoaded()) {
            list.accept(new EmiPluginContainer(new net.p3pp3rf1y.sophisticatedstorage.compat.recipeviewers.emi.StorageEmiPlugin(), "sophisticatedstorage"));
        }
        list.accept(new EmiPluginContainer(new BotaniaEmiPlugin(), BotaniaAPI.MODID));
        list.accept(new EmiPluginContainer(new EmiExtrabotanyPlugin(), ExtraBotanyAPI.MODID));
        list.accept(new EmiPluginContainer(new EMIPlugin(), LDLib.MOD_ID));
        list.accept(new EmiPluginContainer(new GTEMIPlugin(), GTCEu.MOD_ID));
        list.accept(new EmiPluginContainer(new MeteoritesEmiPlugin(), ArsMeteorites.MOD_ID));
        list.accept(new EmiPluginContainer(new AppEngEmiPlugin(), AppEng.MOD_ID));
        list.accept(new EmiPluginContainer(new ExtendedAEEmiPlugin(), "expatternprovider"));
        list.accept(new EmiPluginContainer(new vectorwing.farmersdelight.integration.emi.EMIPlugin(), FarmersDelight.MODID));
        list.accept(new EmiPluginContainer(new ApotheosisEmi(), "apotheosis"));
        list.accept(new EmiPluginContainer(new ArsNouveauEmi(), "ars_nouveau"));
        list.accept(new EmiPluginContainer(new MythicBotanyEmi(), "mythicbotany"));
        list.accept(new EmiPluginContainer(new FarmersRespiteEmi(), "farmersrespite"));
        list.accept(new EmiPluginContainer(new JerEmi(), "jeresources"));
        if (Mods.FTBQUESTS.isLoaded() && Mods.FTB_XMOD_COMPAT.isLoaded()) {
            list.accept(new EmiPluginContainer(new QuestEmiPlugin(), "ftbquests"));
        }
        try {
            list.accept(new EmiPluginContainer(new fzzyhmstrs.emi_loot.emi.EmiClientPlugin(), fzzyhmstrs.emi_loot.EMILoot.MOD_ID));
        } catch (Throwable ignored) {

        }
    }

    @Nullable
    private static MachineWindow getMachineWindow(ModularUIGuiContainer screen) {
        var widgets = screen.modularUI.mainGroup.widgets;
        if (!widgets.isEmpty() && widgets.getFirst() instanceof MachineWindow window) return window;
        return MachineWindow.find(screen.modularUI);
    }

    @Nullable
    private static Bounds modularWindowBounds(ModularUIGuiContainer screen) {
        var window = getMachineWindow(screen);
        if (window != null) {
            var bounds = window.getMainPanelBounds();
            return new Bounds(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight());
        }
        var holder = screen.modularUI.holder;
        if (!(holder instanceof MonitorEditorFactory.Target) && !(holder instanceof MonitorControlFactory.Target) && !(holder instanceof MonitorHudEditorFactory.Target)) return null;
        return new Bounds(screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize());
    }

    private static void addModularWindowExclusionAreas(ModularUIGuiContainer screen, Consumer<Bounds> exclusion) {
        var window = getMachineWindow(screen);
        if (window != null) window.forEachSidePanelBounds(bounds -> exclusion.accept(new Bounds(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight())));
    }

    // 用于在 EMI 中注册维度数据的变体
    private static void registerDimensionDataVariants(EmiRegistry registry) {
        var previousDimensionData = EmiStack.of(GTOItems.DIMENSION_DATA.asItem());
        for (ResourceLocation layer : Dimension.all().stream().filter(Dimension::canGenerate).map(Dimension::getLocation).toList()) {
            var dimensionData = EmiStack.of(GTOItems.DIMENSION_DATA.get().getDimensionData(layer));
            registry.addEmiStackAfter(dimensionData, previousDimensionData);
            previousDimensionData = dimensionData;
        }
    }

    private static void registerTechStcVariants(EmiRegistry registry) {
        for (var carrier : BaseNodes.TierItems) {
            registry.setDefaultComparison(carrier.asItem(), Comparison.COMPARE_STACK_KEY);
        }
        registry.setDefaultComparison(GTOItems.OPTICAL_DATA_STICK.asItem(), Comparison.COMPARE_STACK_KEY);
        var lastByCarrier = new Reference2ObjectOpenHashMap<Item, EmiStack>();
        for (var carrier : BaseNodes.TierItems) {
            var item = carrier.asItem();
            lastByCarrier.put(item, EmiStack.of(item));
        }
        for (var manager : TechTreeManager.managersById()) {
            for (var node : manager.getLayout().orderedNodes()) {
                if (node.getRecipes().isEmpty()) continue;
                var recipes = new ArrayList<>(node.getRecipes());
                recipes.sort(Comparator.comparing(r -> r.id));
                for (var recipe : recipes) {
                    if (!ExResearchManager.hasRenderableMainOutput(recipe)) continue;
                    var stack = STCDataItemHelper.createStcStack(node, recipe);
                    if (stack.isEmpty()) continue;
                    var item = stack.getItem();
                    var emiStack = EmiStack.of(stack);
                    var prev = lastByCarrier.getOrDefault(item, EmiStack.of(item));
                    registry.addEmiStackAfter(emiStack, prev);
                    lastByCarrier.put(item, emiStack);
                }
            }
        }
    }

    private static void registerSection(String name, Runnable action) {
        try {
            action.run();
        } catch (Throwable e) {
            EmiReloadLog.warn("Exception loading gtceu EMI section " + name, e);
            GTOCore.LOGGER.error("Exception loading gtceu EMI section {}", name, e);
        }
    }

    private static void registerRecipeHandlers(EmiRegistry registry) {
        CraftAction.startReloadRegistration();
        registry.addScreenBoundsProvider(ModularUIGuiContainer.class, GTEMIPlugin::modularWindowBounds);
        registry.addExclusionArea(ModularUIGuiContainer.class, GTEMIPlugin::addModularWindowExclusionAreas);
        registry.addRecipeHandler(ModularUIContainer.MENUTYPE, new GTPatternEditorRecipeHandler());
        registry.addRecipeHandler(ModularUIContainer.MENUTYPE, CraftingStationEmiHooks.createRecipeHandler());
        registry.addRecipeHandler(ModularUIContainer.MENUTYPE, new GTEmiRecipeHandler());
        registry.addRecipeHandler(Me2in1Menu.TYPE, ME2in1Helper.createEMI2in1());
        registry.addRecipeHandler(Wireless.TYPE, ME2in1Helper.createEMIWireless());
        registry.addRecipeHandler(CategoryMappingSubMenu.TYPE, new CategoryMappingSubMenu.EmiHandler());
        registry.addRecipeHandler(PatternEncodingTermMenu.TYPE, new GTAe2PatternTerminalHandler<>());
        registry.addRecipeHandler(WETMenu.TYPE, new GTAe2PatternTerminalHandler<>());
        registry.addRecipeHandler(WCTMenu.TYPE, new EmiUseCraftingRecipeHandler<>(WCTMenu.class));
        registry.addRecipeHandler(WETMenu.TYPE, new EmiEncodePatternHandler<>(WETMenu.class));
        registry.addRecipeHandler(PatternEncodingTermMenu.TYPE, new EmiEncodePatternHandler<>(PatternEncodingTermMenu.class));
        CraftAction.registerCanCraftOverride(
                (recipe, context, simulate) -> {
                    if (context.getScreenHandler().getModularUI().holder instanceof MEPatternBufferPartMachineV2 patternBuffer) {
                        if (simulate) {
                            return true;
                        }
                        if (recipe.getId() != null) {
                            var window = MachineWindow.find(context.getScreenHandler().getModularUI());
                            int currentSlot = window == null ? -1 : window.getPopupArgument(MEPatternBufferPartMachineV2.SLOT_CONFIG_POPUP);
                            if (currentSlot < 0) return true;
                            MEPatternBufferPartMachineV2.SET_ID_CHANNEL
                                    .send(buf -> {
                                        buf.writeBlockPos(patternBuffer.getPos());
                                        buf.writeVarInt(currentSlot);
                                        ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.encode(buf, recipe.getId());
                                    });
                            return true;
                        }
                    }
                    return false;
                });
    }

    @Override
    public void register(EmiRegistry registry) {
        registerSection("fluid_tier_filter", () -> {
            if (!GTORules.FLUID_TIER.isExpert()) {
                registry.removeEmiStacks(stack -> switch (stack.getKey()) {
                    case BucketItem bucket -> {
                        var material = ChemicalHelper.getMaterial(bucket.getFluid());
                        yield material != null && material.hasFlag(GTOMaterialFlags.FLUID_TIER_EXCLUSIVE);
                    }
                    case Item item -> {
                        var entry = ChemicalHelper.getMaterialEntry(item);
                        yield entry != null && entry.material().hasFlag(GTOMaterialFlags.FLUID_TIER_EXCLUSIVE);
                    }
                    case Fluid fluid -> {
                        var material = ChemicalHelper.getMaterial(fluid);
                        yield material != null && material.hasFlag(GTOMaterialFlags.FLUID_TIER_EXCLUSIVE);
                    }
                    default -> false;
                });
            }
        });
        registerSection("handlers", () -> registerRecipeHandlers(registry));
        registerSection("categories", () -> {
            registry.addCategory(OreProcessingEmiCategory.CATEGORY);
            registry.addCategory(GTOreVeinEmiCategory.CATEGORY);
            registry.addCategory(GTBedrockFluidEmiCategory.CATEGORY);
            registry.addCategory(GTBedrockOreEmiCategory.CATEGORY);
            registry.addCategory(NanitesIntegratedProcessingEmiCategory.ORE_EXTRACTION_MODULE);
            registry.addCategory(NanitesIntegratedProcessingEmiCategory.BIOENGINEERING_MODULE);
            registry.addCategory(NanitesIntegratedProcessingEmiCategory.POLYMER_TWISTING_MODULE);
            GTRegistries.RECIPE_CATEGORIES.forEachKeyValue((id, category) -> {
                if (category.getRecipeType() == GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES) return;
                if (GTCEu.isDev() || category.isXEIVisible()) {
                    registry.addCategory(GTRecipeEMICategory.CATEGORIES.apply(category));
                }
            });
            registry.addCategory(MultiblockInfoEmiRecipe.CATEGORY);
            registry.addCategory(GTProgrammedCircuitCategory.CATEGORY);
        });
        registerSection("workstations", () -> {
            GTRecipeEMICategory.registerWorkStations(registry);
            registry.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, new FrontLitEmiStack(GTOMachines.CRAFTING_STATION.asStack()));
            GTOreVeinEmiCategory.registerWorkStations(registry);
            GTBedrockFluidEmiCategory.registerWorkStations(registry);
            GTBedrockOreEmiCategory.registerWorkStations(registry);
            NanitesIntegratedProcessingEmiCategory.registerWorkstations(registry);
        });
        registerSection("serializers_and_interactions", () -> {
            registry.setDefaultComparison(GTItems.PROGRAMMED_CIRCUIT.asItem(), Comparison.COMPARE_STACK_KEY);
            registry.setDefaultComparison(GTOItems.DIMENSION_DATA.asItem(), Comparison.COMPARE_STACK_KEY);
            Comparison potionComparison = Comparison.compareData(stack -> PotionUtils.getPotion(stack.getNbt()));
            PotionFluid potionFluid = GTFluids.POTION.get();
            registry.setDefaultComparison(potionFluid.getSource(), potionComparison);
            registry.setDefaultComparison(potionFluid.getFlowing(), potionComparison);
            for (var material : GTRegistries.MATERIALS.values()) {
                if (GTOUtils.isGeneration(TagPrefix.turbineBlade, material)) {
                    registry.setDefaultComparison(ChemicalHelper.get(TagPrefix.turbineRotorCoated, material), Comparison.COMPARE_STACK_KEY);
                }
            }
            registry.addGenericDragDropHandler(new EmiDragDropHandler<>() {

                @Override
                public boolean dropStack(Screen screen, EmiIngredient stack, int x, int y) {
                    if (stack.isEmpty()) {
                        return false;
                    }
                    var firstStack = stack.getEmiStacks().getFirst();
                    if (firstStack instanceof EmiSearchTextStack searchTextStack) {
                        for (var widget : screen.renderables) {
                            if (widget instanceof EditBox editBox && editBox.isMouseOver(x, y)) {
                                editBox.setValue(ChatFormatting.stripFormatting(searchTextStack.getText()));
                                return true;
                            }
                        }
                    }
                    if (EmiScreenManager.search.isMouseOver(x, y)) {
                        EmiScreenManager.search.setValue(ChatFormatting.stripFormatting(firstStack.getName().getString()));
                        return true;
                    }
                    return false;
                }

                @Override
                public void render(Screen screen, EmiIngredient dragged, GuiGraphics draw, int mouseX, int mouseY, float delta) {
                    EmiDragDropHandler.super.render(screen, dragged, draw, mouseX, mouseY, delta);

                    if (!dragged.isEmpty() &&
                            dragged.getEmiStacks().getFirst() instanceof EmiSearchTextStack) {
                        for (var widget : screen.renderables) {
                            if (widget instanceof EditBox editBox) {
                                var area = editBox.getRectangle();
                                draw.fill(
                                        area.left(),
                                        area.top(),
                                        area.right(),
                                        area.bottom(),
                                        0x8822BB33);
                            }
                        }
                    }
                    var area = EmiScreenManager.search.getRectangle();
                    draw.fill(
                            area.left(),
                            area.top(),
                            area.right(),
                            area.bottom(),
                            0x8822BB33);
                }
            });
            registry.addIngredientSerializer(EmiSearchTextStack.class, new EmiSearchTextStackSerializer());
            registry.addIngredientSerializer(EmiTagprefixStack.class, new EmiTagprefixStackSerializer());
            registry.addIngredientSerializer(ResearchTagEmiStack.class, new ResearchTagEmiStackSerializer());
            registry.addIngredientSerializer(TechNodeEmiStack.class, new TechNodeEmiStackSerializer());
            registry.addIngredientSerializer(IonEmiStack.class, new IonEmiStackSerializer());
            registry.addIngredientSerializer(FrontLitEmiStack.class, new FrontLitEmiStack.Serializer());
            registry.addGenericStackProvider((Screen screen, int x, int y) -> {
                for (var widget : screen.renderables) {
                    if (widget instanceof EditBox editBox && !editBox.isFocused() && editBox.isMouseOver(x, y)) {
                        String text = editBox.getValue();
                        if (!text.isEmpty()) {
                            return new EmiStackInteraction(new EmiSearchTextStack(text), null, screen instanceof IStackInteractionScreen);
                        }
                    }
                }
                if (EmiScreenManager.search.isMouseOver(x, y)) {
                    String text = EmiScreenManager.search.getValue();
                    if (!text.isEmpty()) {
                        return new EmiStackInteraction(new EmiSearchTextStack(text), null, screen instanceof IStackInteractionScreen);
                    }
                }
                return EmiStackInteraction.EMPTY;
            });
        });
        if (Mods.CHISEL.isLoaded()) registerSection("chisel", () -> ChiselRecipe.register(registry));
        registerSection("ore_processing", () -> OreProcessingEmiCategory.registerDisplays(registry));
        registerSection("ore_vein", () -> GTOreVeinEmiCategory.registerDisplays(registry, PagedVeinEmiRecipe::new));
        registerSection("bedrock_fluid", () -> GTBedrockFluidEmiCategory.registerDisplays(registry, PagedVeinEmiRecipe::new));
        registerSection("bedrock_ore", () -> GTBedrockOreEmiCategory.registerDisplays(registry, PagedVeinEmiRecipe::new));
        registerSection("programmed_circuit", () -> GTProgrammedCircuitCategory.registerDisplays(registry));
        registerSection("primordial_reconstructor", () -> PrimordialReconstructorDisassemblyEmiCategory.register(registry));
        registerSection("data_scanning", () -> DataScanningEmiRecipe.register(registry));
        registerSection("planetary_sampling", () -> PlanetarySamplingEmiRecipe.register(registry));
        registerSection("tech_tree", () -> TechTreeEmiRecipe.register(registry));
        registerSection("satellite", () -> SatelliteEmiCategory.register(registry));
        registerSection("dimension_data_variants", () -> registerDimensionDataVariants(registry));
        registerSection("tech_stc_variants", () -> registerTechStcVariants(registry));
        registerSection("alfheim_entry_requirements", () -> {
            registry.addCategory(AlfheimEntryRequirements.CATEGORY);
            registry.addRecipe(new AlfheimEntryRequirements());
        });
    }
}
