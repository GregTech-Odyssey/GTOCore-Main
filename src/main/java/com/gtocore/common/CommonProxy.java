package com.gtocore.common;

import com.gtocore.api.data.Algae;
import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.api.gui.HeatThermometer;
import com.gtocore.api.machine.part.GTOPartAbility;
import com.gtocore.api.research.TeamResearchSavedData;
import com.gtocore.api.research.techtree.TechTreeCommands;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.api.research.techtree.ui.TechTreeBrowser;
import com.gtocore.client.Message;
import com.gtocore.common.block.BlockMap;
import com.gtocore.common.data.*;
import com.gtocore.common.data.translation.GTOItemTooltips;
import com.gtocore.common.forge.ForgeCommonEvent;
import com.gtocore.common.forge.MemoryLeakFixes;
import com.gtocore.common.item.TesseractTargetMarker;
import com.gtocore.common.item.misc.OrganFood;
import com.gtocore.common.item.misc.OrganType;
import com.gtocore.common.machine.noenergy.game.GameLeaderboardBrowser;
import com.gtocore.common.machine.tesseract.TesseractDirectedTarget;
import com.gtocore.common.website.BugReportServer;
import com.gtocore.common.wireless.energy.map.GridMapUIFactory;
import com.gtocore.config.GTOConfig;
import com.gtocore.config.GTORules;
import com.gtocore.config.SparkRange;
import com.gtocore.data.Data;
import com.gtocore.data.Datagen;
import com.gtocore.data.IdleReason;
import com.gtocore.data.lootTables.tool.GTONumberProviders;
import com.gtocore.eio_travel.TravelEvents;
import com.gtocore.eio_travel.api.TravelRegistry;
import com.gtocore.eio_travel.client.travel.TravelAnchorRenderers;
import com.gtocore.eio_travel.implementations.AnchorTravelTarget;
import com.gtocore.eio_travel.implementations.PatternTravelTarget;
import com.gtocore.integration.Mods;
import com.gtocore.integration.ae.PatternContentAccessTerminalMenu;
import com.gtocore.integration.ae.SolarStormHandler;
import com.gtocore.integration.ae.hooks.IPushResultsHandler;
import com.gtocore.integration.ae.wtlib.WFTMenu;
import com.gtocore.integration.ae.wtlib.WRTMenu;
import com.gtocore.integration.apotheosis.OreByproductGemBonus;
import com.gtocore.integration.construction_wand.ConstructionWandRegistrar;
import com.gtocore.integration.emi.GTEMIPlugin;
import com.gtocore.integration.ftbquests.GTOQuestTypes;
import com.gtocore.integration.ftbquests.PendingItemRewardDelivery;
import com.gtocore.integration.ftbu.AreaShape;
import com.gtocore.utils.AdvMathExpParser;

import com.gtolib.GTOCore;
import com.gtolib.api.ae2.me2in1.Me2in1Menu;
import com.gtolib.api.ae2.me2in1.Wireless;
import com.gtolib.api.ae2.me2in1.emi.CategoryMappingSubMenu;
import com.gtolib.api.ae2.stacks.TagPrefixKeyType;
import com.gtolib.api.capability.IWirelessChargerInteraction;
import com.gtolib.api.data.storage.SuperStorageMigration;
import com.gtolib.api.item.IItem;
import com.gtolib.api.item.terminal.UnifiedTerminal;
import com.gtolib.api.machine.trait.MEStorageCapacityPanel;
import com.gtolib.api.player.IEnhancedPlayer;
import com.gtolib.api.player.attribute.PlayerAttributes;
import com.gtolib.api.registries.GTORegistration;
import com.gtolib.api.scope.GTOScopes;
import com.gtolib.drone.DroneServer;
import com.gtolib.gtm.recipe.editor.RecipeEditorUIFactory;
import com.gtolib.monitor.MonitorControlFactory;
import com.gtolib.monitor.MonitorEditorFactory;
import com.gtolib.monitor.MonitorHudEditorFactory;
import com.gtolib.quest.QuestNetwork;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.tooltip.TipSpec;
import com.gregtechceu.gtceu.common.data.GTMaterialBlocks;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine;
import com.gregtechceu.gtceu.uipro.utils.NumberExpressions;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;

import appeng.api.features.GridLinkables;
import appeng.api.networking.pathing.ChannelMode;
import appeng.api.stacks.*;
import appeng.core.AEConfig;
import appeng.items.tools.powered.WirelessTerminalItem;

import com.gto.datasynclib.DataSyncCodec;

import com.suried.gtoutils.schedule.Cadence;
import de.mari_023.ae2wtlib.terminal.IUniversalWirelessTerminalItem;
import de.mari_023.ae2wtlib.wut.WTDefinition;
import de.mari_023.ae2wtlib.wut.WUTHandler;
import earth.terrarium.adastra.api.events.AdAstraEvents;
import org.embeddedt.modernfix.spark.SparkLaunchProfiler;

import static com.gtolib.api.registries.GTORegistration.GTO;

public class CommonProxy {

    public CommonProxy() {
        init();
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        GTO.registerEventListeners(eventBus);
        GTORegistration.MYTHICBOTANY.registerEventListeners(eventBus);
        GTORegistration.BOTANIA.registerEventListeners(eventBus);
        GTORegistration.EXTRABOTANY.registerEventListeners(eventBus);
        var botaniaTab = ResourceKey.create(Registries.CREATIVE_MODE_TAB, RLUtils.bot("gto_botania"));
        GTORegistration.BOTANIA.defaultCreativeTab(botaniaTab);
        GTORegistration.EXTRABOTANY.defaultCreativeTab(botaniaTab);
        GTOFluids.FLUID_TYPE.register(eventBus);
        GTOFluids.FLUID.register(eventBus);
        GTOEffects.init(eventBus);
        OrganFood.init(eventBus);
        GTOFeatures.init(eventBus);
        GTONumberProviders.NUMBER_PROVIDERS.register(eventBus);
        eventBus.addListener(EventPriority.HIGHEST, CommonProxy::commonSetup);
        eventBus.addListener(CommonProxy::initMenu);
        eventBus.addListener(SuperStorageMigration::aliases);
        eventBus.addListener(Datagen::onGatherData);
        eventBus.addListener(CommonProxy::registerJumboFurnacePack);
        eventBus.addListener(CommonProxy::modConstruct);
        ForgeCommonEvent.init();
        MemoryLeakFixes.init(eventBus);
    }

    public static void earlyStartup() {
        GTEMIPlugin.init();
    }

    private static void registerJumboFurnacePack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !GTORules.JUMBO_FURNACE_FIREBRICKS.get()) return;

        var file = ModList.get().getModFileById(GTOCore.MOD_ID).getFile();
        var root = file.findResource("datapacks", "jumbo_furnace_firebricks");
        event.addRepositorySource(packs -> {
            var pack = Pack.readMetaAndCreate("gtocore:jumbo_furnace_firebricks", GTORules.JUMBO_FURNACE_FIREBRICKS.displayName(), true,
                    id -> new PathPackResources(id, root, true), PackType.SERVER_DATA, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) packs.accept(pack);
        });
    }

    private static void init() {
        GTOBlockEntityIndexes.init();
        IdleReason.init();
        GTOCodecs.init();
        GTOCreativeModeTabs.init();
        GTOEntityTypes.init();
        IPushResultsHandler.init();
        SolarStormHandler.init();
        TechTreeCommands.init();
        TechTreeBrowser.init();
        GameLeaderboardBrowser.init();
        GridMapUIFactory.init();
        MonitorEditorFactory.init();
        MonitorControlFactory.init();
        GTOScopes.init();
        installImplantCharger();
        MonitorHudEditorFactory.init();
        RecipeEditorUIFactory.init();
        TesseractTargetMarker.init();
        UnifiedTerminal.init();
        DroneServer.init();
        TravelEvents.init();
        BugReportServer.init();
        PendingItemRewardDelivery.Events.init();
        if (!GTCEu.isDataGen() && Mods.FTBQUESTS.isLoaded()) {
            GTOQuestTypes.init();
        }
    }

    private static void installImplantCharger() {
        GTOScopes.PLAYER.install("implant_wireless_charger", (scope, player) -> {
            var data = IEnhancedPlayer.of(player).getPlayerData();
            scope.repeat(Cadence.every(20), () -> {
                var machine = data.getNetMachine();
                if (machine == null) return;
                var organs = data.organs;
                int first = OrganType.IMPLANT.firstSlot();
                for (int i = 0; i < OrganType.IMPLANT.slotCount; i++) {
                    int slot = first + i;
                    var stack = organs.getStackInSlot(slot);
                    if (stack.isEmpty()) continue;
                    var electric = GTCapabilityHelper.getElectricItem(stack);
                    if (electric == null || !electric.chargeable() || electric.getCharge() >= electric.getMaxCharge()) continue;
                    long before = electric.getCharge();
                    IWirelessChargerInteraction.charge(machine, stack);
                    if (electric.getCharge() != before) organs.markStackUpdated(slot);
                }
            });
        });
    }

    private static void modConstruct(FMLConstructModEvent event) {
        Datagen.init();
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        Data.init();
        BlockMap.build();
        GTOPartAbility.init();
        Algae.init();
        AEConfig.instance().setChannelModel(ChannelMode.INFINITE);
        PlayerAttributes.init();
        OreByproductGemBonus.init();
        // 调节器（数值输入）的简写与算式：两端都要注册，解析在服务端做（解析器自带位数、指数、位移上限）
        NumberExpressions.setEvaluator(AdvMathExpParser::parse);
        event.enqueueWork(() -> {
            MachineWindow.registerRightAccessory(GTOCore.id("heat_thermometer"), HeatThermometer::new);
            MEStorageCapacityPanel.init();
        });

        FusionReactorMachine.registerFusionTier(GTValues.UHV, " (MKIV)");
        FusionReactorMachine.registerFusionTier(GTValues.UEV, " (MKV)");

        AdAstraEvents.OxygenTickEvent.register(IEnhancedPlayer::spaceTick);
        AdAstraEvents.AcidRainTickEvent.register(IEnhancedPlayer::spaceTick);
        AdAstraEvents.TemperatureTickEvent.register(IEnhancedPlayer::spaceTick);
        AdAstraEvents.EntityGravityEvent.register(IEnhancedPlayer::gravity);

        if (Mods.CONSTRUCTION_WAND.isLoaded()) {
            ConstructionWandRegistrar.register();
        }
        TravelRegistry.addTravelEntry(AnchorTravelTarget.SERIALIZED_NAME, AnchorTravelTarget::load, () -> TravelAnchorRenderers::getRenderer);
        TravelRegistry.addTravelEntry(PatternTravelTarget.SERIALIZED_NAME, PatternTravelTarget::loadClientTarget, () -> TravelAnchorRenderers::getRenderer);

        AreaShape.register();

        if (GTCEu.isClientSide()) {
            TipSpec tips = TipSpec.builder().lines(l -> l.plain(Component.translatable(GTOTagPrefix.PIPE_TOOLTIP))).build();
            GTMaterialBlocks.ITEM_PIPE_BLOCKS.values().forEach(e -> ((IItem) e.get().asItem()).gtolib$setTips(tips));
            GTMaterialBlocks.FLUID_PIPE_BLOCKS.values().forEach(e -> ((IItem) e.get().asItem()).gtolib$setTips(tips));
        }
        Message.init();
        QuestNetwork.init();
        TeamResearchSavedData.init();
        TechTreeSavedData.init();
        GTOItemTooltips.initLanguage();
        DataSyncCodec.register(TesseractDirectedTarget.class, TesseractDirectedTarget.STREAM_CODEC, TesseractDirectedTarget.CODEC);
    }

    public static void afterStartup() {
        ModList.get().getAllScanData().clear();
        if (GTOConfig.INSTANCE.devMode.startSpark == SparkRange.MAIN_MENU) {
            SparkLaunchProfiler.stop("all");
        }
    }

    private static void initWTLib() {
        initWTFor(GTOItems.WIRELESS_ME2IN1, Wireless.ID, Wireless.Host::new, Wireless.TYPE, "gtocore.ae.appeng.me2in1.wireless");
        initWTFor(GTOItems.WIRELESS_WFT, WFTMenu.ID, WFTMenu.WFTHost::new, WFTMenu.TYPE, "gtocore.ae.appeng.wft.wireless");
        initWTFor(GTOItems.WIRELESS_WRT, WRTMenu.ID, WRTMenu.WRTHost::new, WRTMenu.TYPE, "gtocore.ae.appeng.wrt.wireless");
    }

    private static void initWTFor(ItemLike item, String id, WTDefinition.WTMenuHostFactory hostFactory, MenuType<?> menuType, String translationKey) {
        GridLinkables.register(item, WirelessTerminalItem.LINKABLE_HANDLER);
        IUniversalWirelessTerminalItem wirelessTerminalItem = (IUniversalWirelessTerminalItem) item.asItem();
        WUTHandler.addTerminal(id, wirelessTerminalItem::tryOpen, hostFactory, menuType, wirelessTerminalItem,
                id + "_locating_service", translationKey);
    }

    private static void initMenu(RegisterEvent event) {
        // Initialize the menu registry
        if (event.getRegistryKey() == Registries.MENU) {
            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id("me2in1").toString(), Me2in1Menu.TYPE);
            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id("pattern_content_access_terminal").toString(), PatternContentAccessTerminalMenu.TYPE);
            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id("me2in1wireless").toString(), Wireless.TYPE);
            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id("category_mapping_sub_menu").toString(), CategoryMappingSubMenu.TYPE);

            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id(WRTMenu.ID).toString(), WRTMenu.TYPE);
            Registry.<MenuType<?>>register(BuiltInRegistries.MENU, GTOCore.id(WFTMenu.ID).toString(), WFTMenu.TYPE);

            // Forge has registered the terminal items, and AE2 has not yet finalized its key mappings.
            initWTLib();
        }
        if (event.getRegistryKey() == Registries.BLOCK) {
            AEKeyTypes.register(TagPrefixKeyType.TYPE);
        }
    }
}
