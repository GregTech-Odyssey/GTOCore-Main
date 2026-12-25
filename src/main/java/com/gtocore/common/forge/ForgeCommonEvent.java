package com.gtocore.common.forge;

import com.gtocore.api.electrochemistry.ElectrochemistryMigration;
import com.gtocore.api.research.TeamDataCenterSavedData;
import com.gtocore.api.research.TeamResearchSavedData;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.common.block.ChargeBomb;
import com.gtocore.common.data.*;
import com.gtocore.common.item.ItemMap;
import com.gtocore.common.item.armor.HeatInsulationArmorItem;
import com.gtocore.common.item.misc.OverseerCoke;
import com.gtocore.common.machine.multiblock.electric.voidseries.VoidTransporterMachine;
import com.gtocore.common.saved.*;
import com.gtocore.common.wireless.energy.GridRegistryEvents;
import com.gtocore.config.GTOConfig;
import com.gtocore.data.techtree.BaseNodes;
import com.gtocore.integration.Mods;
import com.gtocore.integration.ae.SpeedCards;
import com.gtocore.integration.ae.TieredInterfaces;
import com.gtocore.integration.ae.wireless.WirelessEvents;
import com.gtocore.integration.ae.wireless.WirelessNetworks;
import com.gtocore.integration.ae.wireless.WirelessSync;
import com.gtocore.integration.ftbquests.AdditionalTeamData;
import com.gtocore.utils.GTOWebsite;

import com.gtolib.GTOCore;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.data.Dimension;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.data.storage.MEHatchMigration;
import com.gtolib.api.data.storage.SuperStorageMigration;
import com.gtolib.api.dimension.save.DimensionChunkEdits;
import com.gtolib.api.item.tool.VajraItem;
import com.gtolib.api.machine.feature.IVacuumMachine;
import com.gtolib.api.migration.botania.BotaniaDev36Migration;
import com.gtolib.api.misc.FastSavedData;
import com.gtolib.api.player.IEnhancedPlayer;
import com.gtolib.api.player.OrganEffects;
import com.gtolib.api.player.attribute.PlayerAttributes;
import com.gtolib.api.scope.GTOScopes;
import com.gtolib.api.wireless.PartProxyConnections;
import com.gtolib.quest.QuestServer;
import com.gtolib.utils.RLUtils;
import com.gtolib.utils.RegistriesUtils;
import com.gtolib.utils.ServerUtils;
import com.gtolib.utils.register.BlockRegisterUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.item.tool.GTToolItem;
import com.gregtechceu.gtceu.api.item.tool.ToolHelper;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.utils.memoization.GTMemoizer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.registries.MissingMappingsEvent;

import appeng.api.parts.IPartHost;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.parts.crafting.PatternProviderPart;

import com.glodblock.github.extendedae.common.EPPItemAndBlock;
import com.glodblock.github.extendedae.common.parts.PartExPatternProvider;
import com.glodblock.github.extendedae.common.tileentities.TileExPatternProvider;
import com.google.common.collect.ImmutableMap;
import com.hepdd.gtmthings.data.CustomItems;
import com.suried.gtoutils.schedule.SchedulerRegistry;
import earth.terrarium.adastra.common.entities.mob.GlacianRam;
import org.apache.logging.log4j.core.config.Configurator;
import org.jetbrains.annotations.ApiStatus;

import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

@DataGeneratorScanned
public final class ForgeCommonEvent {

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onDropsEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onPortalSpawnEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onEntityTravelToDimension);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onLivingDeathEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onLivingJumpEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onRightClickItem);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onPlayerLoggedInEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onServerTickEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onLevelLoad);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onServerStoppedEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onCommandRegister);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::onGTToolRightClickBlock);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::serverStarting);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::harvestCheck);
        MinecraftForge.EVENT_BUS.addListener(ForgeCommonEvent::remapIds);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ForgeCommonEvent::onEntityDeath);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ForgeCommonEvent::onEntityHurt);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ForgeCommonEvent::onLivingAttack);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ForgeCommonEvent::onLivingDamage);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, HeatInsulationArmorItem::onLivingAttack);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, HeatInsulationArmorItem::onLivingHurt);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ForgeCommonEvent::onBlockPlace);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ForgeCommonEvent::onBlockBreak);
        AnimalsRevengeEvent.init();
        WirelessEvents.init();
        GridRegistryEvents.init();
        PartProxyConnections.init();
        QuestServer.init();
        BotaniaDev36Migration.init();
    }

    public static void onDropsEvent(LivingDropsEvent e) {
        dev.shadowsoffire.apotheosis.Apoth.Enchantments.CAPTURING.get().handleCapturing(e);
    }

    public static void onPortalSpawnEvent(BlockEvent.PortalSpawnEvent event) {
        event.setCanceled(true);
    }

    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel serverLevel)) return;
        var entity = event.getEntity();
        if (entity != null && !(entity instanceof Player)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) {
                DimensionChunkEdits.includeEditedChunk(serverLevel, snapshot.getPos());
            }
        } else {
            DimensionChunkEdits.includeEditedChunk(serverLevel, event.getPos());
        }
    }

    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel serverLevel)) return;
        DimensionChunkEdits.includeEditedChunk(serverLevel, event.getPos());
    }

    public static void onEntityTravelToDimension(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof FallingBlockEntity fallingBlock) {
            fallingBlock.discard();
        }
        if (event.getEntity() instanceof Player player && event.getDimension() == Dimension.OTHERSIDE.getResourceKey()) {
            boolean othersidePass = IEnhancedPlayer.of(player).getPlayerData().getPlayerAttributes().getBooleanCurrent(PlayerAttributes.WARDEN_STATE) || player.getAbilities().instabuild;
            if (!othersidePass) {
                event.setCanceled(true);
                player.sendSystemMessage(Component.translatable("gtocore.message.otherside_pass_required").withStyle(ChatFormatting.DARK_GRAY));
                player.sendSystemMessage(Component.translatable("gtocore.message.otherside_pass_required.1").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    public static void onLivingDeathEvent(LivingDeathEvent event) {
        if (event.getEntity() instanceof GlacianRam glacianRam) {
            var level = glacianRam.level();
            var server = level.getServer();
            if (server != null && glacianRam.getRandom().nextInt(20) == 1) {
                level.addFreshEntity(new ItemEntity(level, glacianRam.getX(), glacianRam.getY(), glacianRam.getZ(), GTOItems.GLACIO_SPIRIT.asStack()));
            }
        }
    }

    public static void onLivingJumpEvent(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel serverLevel) {
            OverseerCoke.onJump(player, serverLevel);
        }
    }

    @SuppressWarnings("all")
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level == null) return;
        BlockPos pos = event.getPos();
        Player player = event.getEntity();
        InteractionHand hand = event.getHand();
        ItemStack itemStack = player.getItemInHand(hand);
        Item item = itemStack.getItem();

        if (!level.isClientSide && player.isShiftKeyDown() && level instanceof ServerLevel serverLevel) {
            Direction clickedFace = event.getFace();
            if (isPatternProviderItem(item) && MetaMachine.getMachine(level, pos) instanceof SimpleTieredMachine) {
                SchedulerRegistry.of(serverLevel).schedule(() -> configureMachineForPatternProvider(serverLevel, pos, clickedFace));
            } else if (item instanceof MetaMachineItem && isPatternProviderAt(level, pos, clickedFace)) {
                BlockPos machinePos = pos.relative(clickedFace);
                SchedulerRegistry.of(serverLevel).schedule(() -> configureMachineForPatternProvider(serverLevel, machinePos, clickedFace.getOpposite()));
            }
        }

        if (item == GTOItems.RAW_VACUUM_TUBE.get() && player.isShiftKeyDown() && MetaMachine.getMachine(level, pos) instanceof IVacuumMachine vacuumMachine && vacuumMachine.getVacuumTier() > 0) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            if (!level.isClientSide) {
                player.setItemInHand(hand, itemStack.getCount() <= 1 ? ItemStack.EMPTY : itemStack.copyWithCount(itemStack.getCount() - 1));
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, GTItems.VACUUM_TUBE.asStack()));
            }
            return;
        }

        if (!GTOConfig.INSTANCE.gamePlay.disableChargeBomb && ChargeBomb.tryDetonate(level, pos, item)) return;

        if (player.isShiftKeyDown()) {
            if (item == GTOItems.COMMAND_WAND.get()) {
                Block block = level.getBlockState(pos).getBlock();
                if (block == Blocks.COMMAND_BLOCK) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    level.addFreshEntity(new ItemEntity(level, pos.getX(), pos.getY() + 1, pos.getZ(), Blocks.COMMAND_BLOCK.asItem().getDefaultInstance()));
                    return;
                }
                if (block == Blocks.CHAIN_COMMAND_BLOCK) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    level.addFreshEntity(new ItemEntity(level, pos.getX(), pos.getY() + 1, pos.getZ(), Blocks.CHAIN_COMMAND_BLOCK.asItem().getDefaultInstance()));
                    return;
                }
                if (block == Blocks.REPEATING_COMMAND_BLOCK) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    level.addFreshEntity(new ItemEntity(level, pos.getX(), pos.getY() + 1, pos.getZ(), Blocks.REPEATING_COMMAND_BLOCK.asItem().getDefaultInstance()));
                    return;
                }
            }
        }

        if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            Block block = level.getBlockState(pos).getBlock();
            MinecraftServer server = level.getServer();
            if (server == null) return;
            String dim = level.dimension().location().toString();
            CompoundTag data = player.getPersistentData();
            if (block == Blocks.CRYING_OBSIDIAN) {
                if (!Objects.equals(dim, "gtocore:flat")) {
                    if (VoidTransporterMachine.checkTransporter(pos, level, 0, player)) return;
                    ServerLevel serverLevel = server.getLevel(GTODimensions.FLAT);
                    if (serverLevel != null) {
                        int value = Objects.equals(dim, "gtocore:void") ? 1 : 10;
                        data.putDouble("y_f", player.getY() + 1);
                        data.putString("dim_f", dim);
                        BlockPos blockPos = new BlockPos(pos.getX() * value, 64, pos.getZ() * value);
                        serverLevel.setBlockAndUpdate(blockPos.offset(0, -1, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState());
                        ServerUtils.teleportToDimension(serverLevel, player, blockPos.getCenter());
                    }
                } else {
                    String dima = data.getString("dim_f");
                    int value = "gtocore:void".equals(dima) ? 1 : 10;
                    ServerUtils.teleportToDimension(server.getLevel(GTODimensions.getDimensionKey(RLUtils.parse(dima))), player, new Vec3((double) pos.getX() / value, data.getDouble("y_f"), (double) pos.getZ() / value));
                }
                return;
            }

            if (block == Blocks.OBSIDIAN) {
                if (!Objects.equals(dim, "gtocore:void")) {
                    if (VoidTransporterMachine.checkTransporter(pos, level, 0, player)) return;
                    ServerLevel serverLevel = server.getLevel(GTODimensions.VOID);
                    if (serverLevel != null) {
                        int value = Objects.equals(dim, "gtocore:flat") ? 1 : 10;
                        data.putDouble("y_v", player.getY() + 1);
                        data.putString("dim_v", dim);
                        BlockPos blockPos = new BlockPos(pos.getX() * value, 64, pos.getZ() * value);
                        serverLevel.setBlockAndUpdate(blockPos.offset(0, -1, 0), Blocks.OBSIDIAN.defaultBlockState());
                        ServerUtils.teleportToDimension(serverLevel, player, blockPos.getCenter());
                    }
                } else {
                    String dima = data.getString("dim_v");
                    int value = "gtocore:flat".equals(dima) ? 1 : 10;
                    ServerUtils.teleportToDimension(server.getLevel(GTODimensions.getDimensionKey(RLUtils.parse(dima))), player, new Vec3((double) pos.getX() / value, data.getDouble("y_v"), (double) pos.getZ() / value));
                }
                return;
            }

            if (block == BlockRegisterUtils.REACTOR_CORE.get()) {
                if ("gtocore:ancient_world".equals(dim) || "minecraft:the_nether".equals(dim)) {
                    int dimdata = "gtocore:ancient_world".equals(dim) ? 1 : 2;
                    ServerUtils.teleportToDimension(server, player, GTODimensions.getDimensionKey(RLUtils.parse(data.getString("dim_" + dimdata))), new Vec3(data.getDouble("pos_x_" + dimdata), data.getDouble("pos_y_" + dimdata), data.getDouble("pos_z_" + dimdata)));
                }
            }
        }
    }

    private static boolean isPatternProviderItem(Item item) {
        return item == AEBlocks.PATTERN_PROVIDER.asItem() || item == AEParts.PATTERN_PROVIDER.asItem() ||
                item == EPPItemAndBlock.EX_PATTERN_PROVIDER.asItem() || item == EPPItemAndBlock.EX_PATTERN_PROVIDER_PART;
    }

    private static boolean isPatternProviderAt(Level level, BlockPos pos, Direction side) {
        var blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof PatternProviderBlockEntity || blockEntity instanceof TileExPatternProvider) return true;
        if (!(blockEntity instanceof IPartHost partHost)) return false;
        var part = partHost.getPart(side);
        return part instanceof PatternProviderPart || part instanceof PartExPatternProvider;
    }

    private static void configureMachineForPatternProvider(ServerLevel level, BlockPos machinePos, Direction outputSide) {
        if (!(MetaMachine.getMachine(level, machinePos) instanceof SimpleTieredMachine machine) ||
                !isPatternProviderAt(level, machinePos.relative(outputSide), outputSide.getOpposite())) {
            return;
        }
        machine.setOutputFacingItems(outputSide);
        machine.setOutputFacingFluids(outputSide);
        machine.setAutoOutputItems(true);
        machine.setAutoOutputFluids(true);
        machine.setAllowInputFromOutputSideItems(true);
        machine.setAllowInputFromOutputSideFluids(true);
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Level level = event.getLevel();
        if (level == null) return;
        ItemStack itemStack = event.getItemStack();
        Item item = itemStack.getItem();
        Player player = event.getEntity();
        if (item == GTOItems.SCRAP_BOX.asItem()) {
            int count = itemStack.getCount();
            if (player.isShiftKeyDown()) {
                for (int i = 0; i < count; i++) {
                    level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), ItemMap.getScrapItem().getDefaultInstance()));
                }
                player.setItemInHand(event.getHand(), ItemStack.EMPTY);
            } else {
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY(), player.getZ(), ItemMap.getScrapItem().getDefaultInstance()));
                player.setItemInHand(event.getHand(), itemStack.copyWithCount(count - 1));
            }
        }
    }

    public static void onPlayerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!GTCEu.isDev()) {
                player.displayClientMessage(buildLoginMessage(), false);
                Configurator.setRootLevel(org.apache.logging.log4j.Level.INFO);
            }
            WirelessSync.pushTo(player);
            TeamResearchSavedData.sync(player);
            TechTreeSavedData.sync(player);
            CelestialSavedData.sync(player);
        }
    }

    private static Component buildLoginMessage() {
        Component divider = Component.literal("───────────────────────────────────────").withStyle(ChatFormatting.DARK_GRAY);
        Component slash = Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY);
        Component keySep = Component.literal("  /  ").withStyle(ChatFormatting.DARK_GRAY);
        Component githubLink = clickableLink("gtocore.login.link.github",
                "https://github.com/GregTech-Odyssey/GregTech-Odyssey/issues",
                ChatFormatting.AQUA, false);
        Component websiteLink = clickableLink("gtocore.login.link.website",
                GTOWebsite.SITE,
                ChatFormatting.AQUA, false);
        Component afdianLink = sponsorLink("gtocore.login.link.afdian", "gtocore.login.link.afdian_region",
                "https://afdian.com/a/suried");
        Component kofiLink = sponsorLink("gtocore.login.link.kofi", "gtocore.login.link.kofi_region",
                "https://ko-fi.com/suried");

        return Component.empty()
                .append(divider)
                .append("\n")
                .append(Component.literal("GregTech Odyssey").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("  "))
                .append(Component.translatable("gtocore.login.dev_tag").withStyle(ChatFormatting.GRAY))
                .append("\n")
                .append(Component.translatable("gtocore.login.unofficial_label").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable("gtocore.login.unofficial_mods").withStyle(ChatFormatting.WHITE))
                .append("\n")
                .append(Component.translatable("gtocore.login.feedback", githubLink, slash, websiteLink).withStyle(ChatFormatting.GRAY))
                .append("\n")
                .append(Component.translatable("gtocore.login.hotkeys",
                        keycap("~"), keySep, keycap("Tab"), keySep, keycap("M")).withStyle(ChatFormatting.GRAY))
                .append("\n\n")
                .append(Component.translatable("gtocore.login.sponsor_line1").withStyle(ChatFormatting.GRAY))
                .append("\n")
                .append(Component.translatable("gtocore.login.sponsor_line2").withStyle(ChatFormatting.GRAY))
                .append("\n")
                .append(afdianLink)
                .append(Component.literal("     "))
                .append(kofiLink)
                .append("\n")
                .append(divider);
    }

    private static Component clickableLink(String labelKey, String url, ChatFormatting color, boolean bold) {
        Style style = Style.EMPTY
                .withColor(color)
                .withBold(bold)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("gtocore.login.link.hover", url).withStyle(ChatFormatting.GRAY)));
        return Component.translatable(labelKey).withStyle(style);
    }

    private static Component sponsorLink(String nameKey, String regionKey, String url) {
        ClickEvent click = new ClickEvent(ClickEvent.Action.OPEN_URL, url);
        HoverEvent hover = new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                Component.translatable("gtocore.login.link.hover", url).withStyle(ChatFormatting.GRAY));
        return Component.empty()
                .append(Component.literal("→ ").withStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withClickEvent(click).withHoverEvent(hover)))
                .append(Component.translatable(nameKey).withStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withBold(true).withUnderlined(true).withClickEvent(click).withHoverEvent(hover)))
                .append(Component.literal(" "))
                .append(Component.translatable(regionKey).withStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withClickEvent(click).withHoverEvent(hover)));
    }

    private static Component keycap(String key) {
        return Component.literal(key).withStyle(ChatFormatting.WHITE);
    }

    public static void onServerTickEvent(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            TeamResearchSavedData.syncIfNeeded(event.getServer());
            TechTreeSavedData.syncIfNeeded(event.getServer());
        }
    }

    public static void install() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.Clone.class, ForgeCommonEvent::keepVoidTimeHint);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerEvent.PlayerChangedDimensionEvent.class, ForgeCommonEvent::resyncTimeAfterTravel);
        GTOScopes.PRESENCE.install("void_time", (scope, player) -> {
            showVoidTimeHint(player);
            syncPlayerTime(player);
        });
        GTOScopes.PRESENCE.install("pattern_buffer_connections", (scope, player) -> {
            PartProxyConnections.PATTERN_BUFFERS.syncToPlayer(player);
            PartProxyConnections.MIRROR_HATCHES.syncToPlayer(player);
        });
    }

    private static void resyncTimeAfterTravel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncPlayerTime(player);
    }

    private static void keepVoidTimeHint(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().getBoolean("gtocore_void_time_hint_shown")) event.getEntity().getPersistentData().putBoolean("gtocore_void_time_hint_shown", true);
    }

    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ServerLevel serverLevel = level.getServer().getLevel(Level.OVERWORLD);
            if (serverLevel == null) return;
            var dataStorage = serverLevel.getDataStorage();
            TechTreeSavedData.INSTANCE = FastSavedData.getFromFile(TechTreeSavedData.DATA_NAME, dataStorage, TechTreeSavedData::load, TechTreeSavedData::loadLegacy);
            TeamResearchSavedData.INSTANCE = FastSavedData.getFromFile(TeamResearchSavedData.DATA_NAME, dataStorage, TeamResearchSavedData::load, TeamResearchSavedData::loadLegacy);
            TeamDataCenterSavedData.INSTANCE = FastSavedData.getFromFile(TeamDataCenterSavedData.DATA_NAME, dataStorage, TeamDataCenterSavedData::load, null);
            if (TechTreeSavedData.INSTANCE == null) {
                TechTreeSavedData.INSTANCE = new TechTreeSavedData();
                dataStorage.cache.put(TechTreeSavedData.DATA_NAME, TechTreeSavedData.INSTANCE);
            }
            if (TeamResearchSavedData.INSTANCE == null) {
                TeamResearchSavedData.INSTANCE = new TeamResearchSavedData();
                dataStorage.cache.put(TeamResearchSavedData.DATA_NAME, TeamResearchSavedData.INSTANCE);
            }
            if (TeamDataCenterSavedData.INSTANCE == null) {
                TeamDataCenterSavedData.reset();
                dataStorage.cache.put(TeamDataCenterSavedData.DATA_NAME, TeamDataCenterSavedData.INSTANCE);
            }
            DysonSphereSavaedData.INSTANCE = serverLevel.getDataStorage().computeIfAbsent(DysonSphereSavaedData::new, DysonSphereSavaedData::new, "dyson_sphere_data");
            RecipeRunLimitSavaedData.INSTANCE = serverLevel.getDataStorage().computeIfAbsent(RecipeRunLimitSavaedData::new, RecipeRunLimitSavaedData::new, "recipe_run_limit_data");
            VoidWorldTimeSavedData.INSTANCE = serverLevel.getDataStorage().computeIfAbsent(VoidWorldTimeSavedData::initialize, VoidWorldTimeSavedData::new, VoidWorldTimeSavedData.DATA_NAME);
            VirtualCoinSavedData.INSTANCE = serverLevel.getDataStorage().computeIfAbsent(VirtualCoinSavedData::new, VirtualCoinSavedData::new, "virtual_coin_data");
            WirelessNetworks.get(level.getServer());
            if (Mods.FTBQUESTS.isLoaded()) {
                AdditionalTeamData.instance = serverLevel.getDataStorage().computeIfAbsent(AdditionalTeamData::new, AdditionalTeamData::new, "ftb_quests_additional_team_data");
            }
        }
    }

    public static void onServerStoppedEvent(ServerStoppedEvent event) {
        TechTreeSavedData.INSTANCE = new TechTreeSavedData();
        TeamResearchSavedData.INSTANCE = new TeamResearchSavedData();
        TeamDataCenterSavedData.reset();
        DysonSphereSavaedData.INSTANCE = new DysonSphereSavaedData();
        RecipeRunLimitSavaedData.INSTANCE = new RecipeRunLimitSavaedData();
        VoidWorldTimeSavedData.INSTANCE = new VoidWorldTimeSavedData();
        VirtualCoinSavedData.INSTANCE = new VirtualCoinSavedData();
        com.gtocore.common.website.BugReportServer.clearCooldowns();
        if (Mods.FTBQUESTS.isLoaded()) {
            AdditionalTeamData.instance = new AdditionalTeamData();
        }
    }

    public static void syncVoidWorldTime(MinecraftServer server) {
        server.getPlayerList().getPlayers().stream()
                .filter(player -> GTODimensions.isVoid(player.serverLevel().dimension()))
                .forEach(ForgeCommonEvent::syncPlayerTime);
    }

    @SuppressWarnings("resource")
    private static void syncPlayerTime(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        boolean fixedTime = VoidWorldTimeSavedData.INSTANCE.isFixedTime() && GTODimensions.isVoid(level.dimension());
        long dayTime = fixedTime ? 1000L : level.getDayTime();
        boolean daylightCycle = !fixedTime && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), dayTime, daylightCycle));
    }

    @RegisterLanguage(valuePrefix = "gtocore.lang", en = "Channel mode command banned in expert", cn = "在专家模式下，频道模式命令被禁止")
    private static final String CHANNEL_MODE_COMMAND_BANNED = "banned";

    @RegisterLanguage(valuePrefix = "gtocore.lang", en = "Use /gtocore void time to toggle whether the void world stays fixed at 1000.", cn = "使用 /gtocore void time 切换虚空世界是否固定在 1000。")
    public static final String VOID_WORLD_TIME_HINT = "void_world_time_hint";

    @RegisterLanguage(valuePrefix = "gtocore.lang", en = "Void world time is now fixed at 1000.", cn = "虚空世界时间已固定在 1000。")
    public static final String VOID_WORLD_TIME_LOCKED = "void_world_time_locked";

    @RegisterLanguage(valuePrefix = "gtocore.lang", en = "Void world time is no longer fixed at 1000.", cn = "虚空世界时间已不再固定在 1000。")
    public static final String VOID_WORLD_TIME_UNLOCKED = "void_world_time_unlocked";

    @RegisterLanguage(valuePrefix = "gtocore.lang", en = "This command can only be used in the void world.", cn = "此命令只能在虚空世界中使用。")
    public static final String VOID_WORLD_TIME_ONLY_IN_VOID = "void_world_time_only_in_void";

    private static void showVoidTimeHint(ServerPlayer player) {
        if (!GTODimensions.isVoid(player.serverLevel().dimension())) {
            return;
        }
        CompoundTag data = player.getPersistentData();
        // 用玩家持久数据记录提示是否展示过，保证每人只显示一次。
        if (data.getBoolean("gtocore_void_time_hint_shown")) {
            return;
        }
        data.putBoolean("gtocore_void_time_hint_shown", true);
        player.displayClientMessage(Component.translatable("gtocore.lang." + VOID_WORLD_TIME_HINT).withStyle(ChatFormatting.AQUA), false);
    }

    public static void onCommandRegister(RegisterCommandsEvent event) {
        GTOCommands.init(event.getDispatcher());
    }

    public static void onGTToolRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        var item = event.getEntity().getMainHandItem().getItem();
        if (item instanceof GTToolItem) event.setUseBlock(Event.Result.ALLOW);
    }

    public static void serverStarting(ServerStartingEvent event) {
        DistExecutor.unsafeRunWhenOn(Dist.DEDICATED_SERVER, () -> () -> ServerLangHook.reload(event.getServer()));
    }

    public static void harvestCheck(PlayerEvent.HarvestCheck harvestCheck) {
        ItemStack stack = harvestCheck.getEntity().getMainHandItem();
        if (stack.getItem() instanceof VajraItem tool) {
            int tier = tool.getTier().getLevel();
            if (tier >= 6) harvestCheck.setCanHarvest(true);
            else harvestCheck.setCanHarvest(ToolHelper.isCorrectTierForDrops(harvestCheck.getTargetBlock(), tier));
        }
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static void remapAdvancedTerminal(MissingMappingsEvent event) {
        event.getMappings(Registries.ITEM, "gtmthings").forEach(mapping -> {
            if (mapping.getKey().getPath().equals("advanced_terminal")) mapping.remap(GTItems.TERMINAL.get());
        });
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static void remapStructureDetect(MissingMappingsEvent event) {
        event.getMappings(Registries.ITEM, GTOCore.MOD_ID).forEach(mapping -> {
            if (mapping.getKey().getPath().equals("structure_detect")) mapping.remap(GTItems.TERMINAL.get());
        });
    }

    public static void remapIds(MissingMappingsEvent event) {
        MEHatchMigration.remap(event);
        SuperStorageMigration.remap(event);
        BotaniaDev36Migration.remap(event);
        ElectrochemistryMigration.remap(event);
        SpeedCards.remap(event);
        TieredInterfaces.remap(event);
        remapAdvancedTerminal(event);
        remapStructureDetect(event);
        event.getMappings(Registries.BLOCK_ENTITY_TYPE, GTOCore.MOD_ID).forEach(mapping -> {
            if (mapping.getKey().equals(GTOCore.id("directed_tesseract_generator"))) mapping.remap(GTOMachines.ADVANCED_TESSERACT_GENERATOR.getBlockEntityType());
        });
        event.getMappings(Registries.BLOCK, GTOCore.MOD_ID).forEach(mapping -> {
            if (mapping.getKey().equals(GTOCore.id("directed_tesseract_generator"))) {
                mapping.remap(GTOMachines.ADVANCED_TESSERACT_GENERATOR.get());
            } else if (mapping.getKey().equals(GTOCore.id("abs_rad_casing"))) {
                mapping.remap(GTOBlocks.ABS_RED_CASING.get());
            } else if (mapping.getKey().equals(GTOCore.id("spacetimecontinuumripper"))) {
                mapping.remap(GTOBlocks.SPACETIME_CONTINUUM_RIPPER.get());
            } else if (mapping.getKey().equals(GTOCore.id("spacetimebendingcore"))) {
                mapping.remap(GTOBlocks.SPACETIME_BENDING_CORE.get());
            } else if (mapping.getKey().equals(GTOCore.id("titanium_alloy_frame_internal"))) {
                mapping.remap(GTOBlocks.TITANIUM_ALLOY_FRAME_INTERNAL.get());
            }
        });
        event.getMappings(Registries.ITEM, GTOCore.MOD_ID).forEach(mapping -> {
            if (mapping.getKey().equals(GTOCore.id("directed_tesseract_generator"))) {
                mapping.remap(GTOMachines.ADVANCED_TESSERACT_GENERATOR.asItem());
            } else if (mapping.getKey().equals(GTOCore.id("abs_rad_casing"))) {
                mapping.remap(GTOBlocks.ABS_RED_CASING.asItem());
            } else if (mapping.getKey().equals(GTOCore.id("spacetimecontinuumripper"))) {
                mapping.remap(GTOBlocks.SPACETIME_CONTINUUM_RIPPER.asItem());
            } else if (mapping.getKey().equals(GTOCore.id("spacetimebendingcore"))) {
                mapping.remap(GTOBlocks.SPACETIME_BENDING_CORE.asItem());
            } else if (mapping.getKey().equals(GTOCore.id("titanium_alloy_internal_frame"))) {
                mapping.remap(GTOBlocks.TITANIUM_ALLOY_FRAME_INTERNAL.asItem());
            }
        });
        event.getMappings(Registries.ITEM, GTCEu.MOD_ID).forEach(mapping -> {
            if (mapping.getKey().equals(GTCEu.id("ender_pearl_dust"))) {
                mapping.remap(AEItems.ENDER_DUST.asItem());
            }
        });
        event.getMappings(Registries.BLOCK, "avaritia").forEach(mapping -> {
            if (AvaritiaBlocks.get().containsKey(mapping.getKey().getPath())) {
                mapping.remap(AvaritiaBlocks.get().get(mapping.getKey().getPath()));
            }
        });
        event.getMappings(Registries.BLOCK, "enderio").forEach(mapping -> {
            if (mapping.getKey().getNamespace().equals("enderio")) {
                var block = RegistriesUtils.getBlock(GTOCore.id(mapping.getKey().getPath()).toString());
                if (block != null && block != Blocks.AIR) {
                    mapping.remap(block);
                }
            }
        });
        event.getMappings(Registries.ITEM, "avaritia").forEach(mapping -> {
            if (AvaritiaItems.get().containsKey(mapping.getKey().getPath())) {
                mapping.remap(AvaritiaItems.get().get(mapping.getKey().getPath()));
            }
        });
        event.getMappings(Registries.ITEM, "enderio").forEach(mapping -> {
            if (mapping.getKey().getNamespace().equals("enderio")) {
                var item = RegistriesUtils.getItem(GTOCore.id(mapping.getKey().getPath()));
                if (mapping.getKey().getPath().startsWith("powdered_")) {
                    var mat = GTRegistries.MATERIALS.parse(mapping.getKey().getPath().replace("powdered_", ""));
                    if (mat == null) return;
                    item = ChemicalHelper.getItem(TagPrefix.dust, mat);
                }
                if (item != Items.AIR && item != Items.BARRIER) {
                    mapping.remap(item);
                }
            }
        });
        event.getMappings(Registries.FLUID, "enderio").forEach(mapping -> {
            if (mapping.getKey().getNamespace().equals("enderio")) {
                var fluid = RegistriesUtils.getFluid(GTOCore.id(mapping.getKey().getPath()));
                if (fluid != null && fluid != Fluids.EMPTY) {
                    mapping.remap(fluid);
                }
                if (mapping.getKey().equals(ResourceLocation.parse("enderio:rocket_fuel"))) {
                    mapping.remap(GTMaterials.RocketFuel.getFluid());
                }
            }
        });
        remapBindingTool(event);
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static void remapBindingTool(MissingMappingsEvent event) {
        event.getMappings(Registries.ITEM, "gtmthings").forEach(mapping -> {
            if (mapping.getKey().getPath().equals("wireless_energy_binding_tool")) mapping.remap(CustomItems.WIRELESS_ENERGY_TERMINAL.asItem());
        });
    }

    private static final Supplier<Map<String, Item>> AvaritiaItems = GTMemoizer.memoize(() -> ImmutableMap.<String, Item>builder()
            .put("neutron_ingot", ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Neutron))
            .put("crystal_matrix_ingot", ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.CrystalMatrix))
            .put("infinity_ingot", ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Infinity))
            .put("neutron_nugget", ChemicalHelper.getItem(TagPrefix.nugget, GTOMaterials.Neutron))
            .put("singularity", GTOItems.INFINITY_SINGULARITY.asItem())
            .put("eternal_singularity", GTOItems.COSMIC_SINGULARITY.asItem())
            .put("infinity_catalyst", GTOItems.INFINITY_CATALYST.asItem())
            .build());
    @SuppressWarnings("ConstantConditions")
    private static final Supplier<Map<String, Block>> AvaritiaBlocks = GTMemoizer.memoize(() -> ImmutableMap.<String, Block>builder()
            .put("infinity", ChemicalHelper.getBlock(TagPrefix.block, GTOMaterials.Infinity))
            .put("crystal_matrix", ChemicalHelper.getBlock(TagPrefix.block, GTOMaterials.CrystalMatrix))
            .put("neutron", ChemicalHelper.getBlock(TagPrefix.block, GTOMaterials.Neutron))
            .build());

    public static void onEntityDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isPlayerInvincible(player)) {
                event.setCanceled(true);
            }
        }
    }

    public static void onEntityHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isPlayerInvincible(player)) {
                event.setCanceled(true);
            }
        }
    }

    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isPlayerInvincible(player)) {
                event.setCanceled(true);
            }
        }
    }

    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isPlayerInvincible(player)) {
                event.setCanceled(true);
            }
        }
    }

    private static boolean isPlayerInvincible(ServerPlayer player) {
        if (player.getAbilities().invulnerable || player.isCreative()) return true;
        if (TechTreeSavedData.isUnlocked(player, BaseNodes.CyberneticExoskeleton)) {
            return OrganEffects.INVINCIBILITY.isActive(IEnhancedPlayer.of(player).getPlayerData().organs);
        }
        return false;
    }
}
