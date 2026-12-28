package com.gtocore.data.lang;

import com.gtocore.api.electrochemistry.Ions;
import com.gtocore.api.lang.TipKeys;
import com.gtocore.api.machine.part.GTOPartAbility;
import com.gtocore.api.research.ResearchTag;
import com.gtocore.api.research.techtree.TechTreeManager;
import com.gtocore.client.Tooltips;
import com.gtocore.common.block.LaurerilManaPools;
import com.gtocore.common.data.*;
import com.gtocore.common.data.translation.GTOItemTooltips;
import com.gtocore.common.item.misc.OrganType;
import com.gtocore.common.machine.noenergy.PlatformDeployment.PlatformTemplateStorage;
import com.gtocore.data.quest.QuestBookContents;
import com.gtocore.data.techtree.BaseNodes;
import com.gtocore.data.transaction.data.GTOTrade;
import com.gtocore.data.transaction.data.TradeLang;

import com.gtolib.GTOCore;
import com.gtolib.api.adastra.TravelSource;
import com.gtolib.api.data.CelestialBody;
import com.gtolib.api.data.Dimension;
import com.gtolib.api.data.Galaxy;
import com.gtolib.api.lang.CNEN;
import com.gtolib.api.lang.GTOAttributes;
import com.gtolib.api.lang.SimplifiedChineseLanguageProvider;
import com.gtolib.api.lang.TraditionalChineseLanguageProvider;
import com.gtolib.api.player.OrganTier;
import com.gtolib.api.player.attribute.PlayerAttributes;
import com.gtolib.api.quest.QuestBook;
import com.gtolib.api.quest.QuestDetailLang;
import com.gtolib.api.quest.QuestScreenLang;
import com.gtolib.api.recipe.IdleReason;
import com.gtolib.api.registries.GTOMachineBuilder;
import com.gtolib.api.registries.MultiblockBuilder;
import com.gtolib.api.registries.ScanningClass;
import com.gtolib.api.rule.RuleRegistry;
import com.gtolib.api.weather.WeatherTypes;
import com.gtolib.quest.QuestServerLang;
import com.gtolib.utils.ChineseConverter;
import com.gtolib.utils.register.BlockRegisterUtils;
import com.gtolib.utils.register.ItemRegisterUtils;
import com.gtolib.utils.register.RecipeTypeRegisterUtils;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraftforge.common.data.LanguageProvider;

import com.gto.ae.core.localization.ExtendedLangs;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

import java.util.Map;

public final class LangHandler {

    private static final Map<String, CNEN> LANGS = new O2OOpenCacheHashMap<>();

    private static void initMaterialLang() {
        var seen = new ObjectOpenHashSet<CNEN>();
        for (Material material : GTRegistries.MATERIALS) {
            var cn = material.getChineseName();
            if (cn == null || !material.getModid().equals(GTOCore.MOD_ID)) continue;
            var lang = new CNEN(cn, material.getEnglishName());
            if (!seen.add(lang)) throw new IllegalStateException("Repetitive material name " + lang + " of " + material);
            addCNEN(material.getUnlocalizedName(), lang);
        }
    }

    private static void addCNEN(String key, CNEN CNEN) {
        if (LANGS.containsKey(key)) throw new IllegalArgumentException("Duplicate key: " + key);
        LANGS.put(key, CNEN);
    }

    public static void addCNEN(String key, String cn, String en) {
        addCNEN(key, new CNEN(cn, en));
    }

    public static void addCN(String key, String cn) {
        addCNEN(key, cn, null);
    }

    private static void init() {
        GTOItemTooltips.initLanguage();
        for (var weather : WeatherTypes.REGISTRY) addCNEN(weather.translationKey(), weather.cn(), weather.en());
        addCNEN("gtocore.weather.unsupported", "本维度不支持该天气", "This dimension does not support that weather");
        addCNEN("gtocore.weather.changed", "本维度天气已设为：%s", "Local weather set to: %s");
        addCNEN("gtocore.weather.stellar_override", "已设置%s，恒星活动当前强制为%s", "Set %s; stellar activity currently forces %s");
        addCNEN("gtocore.weather.forecast_tooltip", "右键查看所有已解锁星球未来三个游戏日的天气", "Right-click to view the next three days of weather on all unlocked planets");
        addCNEN("gtocore.weather.forecast_time", "+%s时%s分", "+%sh %sm");
        addCNEN("gtocore.weather.forecast_current", "当前天气", "Current weather");
        addCNEN("gtocore.weather.forecast_next", "下一天气", "Next weather");
        addCNEN("gtocore.weather.forecast_change_in", "距天气变化", "Weather changes in");
        addCNEN("gtocore.weather.forecast_cycle", "天气循环", "Weather cycle");
        addCNEN("gtocore.weather.forecast_no_change", "预报期内无变化", "No change within forecast");
        addCNEN("gtocore.weather.forecast_running", "正常推进", "Running");
        addCNEN("gtocore.weather.forecast_paused", "已暂停", "Paused");
        addCNEN("gtocore.weather.forecast_now", "现在", "Now");
        addCNEN("gtocore.weather.forecast_range", "%s至%s", "%s to %s");
        addCNEN("gtocore.weather.forecast_bar_hint", "天气条按持续时间着色；悬停查看天气与时段", "Colors show weather duration; hover for weather and times");
        addCNEN("gtocore.weather.forecast_scale_hint", "短刻度3小时，长刻度12小时；上箭头为日出，下箭头为日落", "Ticks: 3h / 12h; up arrow: sunrise; down arrow: sunset");
        addCNEN("gtocore.weather.forecast_sunrise", "日出", "Sunrise");
        addCNEN("gtocore.weather.forecast_sunset", "日落", "Sunset");
        GTOFluids.LANG.forEach((k, v) -> {
            addCN("fluid.gtocore." + k, v);
            addCN("item.gtocore." + k + "_bucket", v + "桶");
            addCN("block.gtocore." + k, v);
        });
        initMaterialLang();
        RecipeTypeRegisterUtils.LANG.forEach((k, v) -> addCNEN("gtceu." + k, v));
        GTOBedrockFluids.LANG.forEach((k, v) -> addCNEN("gtceu.jei.bedrock_fluid." + k, v));
        ItemRegisterUtils.LANG.forEach((k, v) -> addCN("item.gtocore." + k, v));
        BlockRegisterUtils.LANG.forEach((k, v) -> addCN("block.gtocore." + k, v));
        GTORecipeCategories.LANG.forEach((k, v) -> addCNEN("gtceu.recipe.category." + k, v));
        GTOFluidStorageKey.initLang();
        LaurerilManaPools.initLang();
        Ions.NAME_TO_transkey.forEach(LangHandler::addCNEN);
        for (var type : OrganType.VALUES) addCNEN(type.translationKey, type.cn, type.en);
        for (var tier : OrganTier.all()) addCNEN(tier.getTranslationKey(), tier.getCn(), tier.getEn());
        GTOMachineBuilder.LANG.forEach(LangHandler::addCNEN);
        MultiblockBuilder.LANG.forEach(LangHandler::addCNEN);
        Tooltips.LANG.forEach(LangHandler::addCNEN);
        PlatformTemplateStorage.LANG.forEach((k, v) -> addCNEN("gtocore.platform." + k, v));
        BaseNodes.init();
        BaseNodes.langMap.forEach((k, v) -> addCNEN("gtocore.data." + k, v));
        QuestBookContents.init();
        QuestServerLang.init();
        QuestScreenLang.init();
        QuestDetailLang.init();
        QuestBook.collectLang(LangHandler::addCN);
        addCNEN("tag.item.forge.tools.hammers", "锻造锤", "Hammers");
        addCNEN("tag.item.forge.tools.mortars", "研钵", "Mortars");
        addCNEN("tag.item.forge.tools.wrenches", "扳手", "Wrenches");
        addCNEN("tag.item.forge.tools.files", "锉", "Files");
        addCNEN("tag.item.forge.tools.screwdrivers", "螺丝刀", "Screwdrivers");
        addCNEN("tag.item.forge.tools.wire_cutters", "剪线钳", "Wire Cutters");
        QuestTagLangCheck.run(LANGS.keySet());
        ResearchTag.LNAG.forEach(LangHandler::addCNEN);
        GTOPartAbility.LANG.forEach(LangHandler::addCNEN);
        ScanningClass.LANG.forEach(LangHandler::addCNEN);
        RuleRegistry.LANG.forEach(LangHandler::addCNEN);
        TipKeys.LANG.forEach(LangHandler::addCNEN);
        GTOAttributes.LANG.forEach(LangHandler::addCNEN);
        PlayerAttributes.NAMES.forEach((k, v) -> addCNEN(k.getLangKey(), v));
        GTOTrade.init();
        TradeLang.LANG.forEach(LangHandler::addCNEN);
        TechTreeManager.NODE_LANG.forEach(LangHandler::addCNEN);
        TechTreeManager.TREE_LANG.forEach(LangHandler::addCNEN);
        GTOTickTimeMonitors.LANG.forEach(LangHandler::addCNEN);
        for (var reason : IdleReason.values()) {
            if (reason.getEn() != null) addCNEN(reason.getKey(), reason.getCn(), reason.getEn());
            if (reason.getDescEn() != null) addCNEN(reason.getDescKey(), reason.getDescCn(), reason.getDescEn());
        }

        addCN("entity.gtocore.task_entity", "任务执行实体");
        addCN("itemGroup.gtocore.block", "GTO | 方块");
        addCN("itemGroup.gtocore.item", "GTO | 物品");
        addCN("itemGroup.gtocore.machine", "GTO | 机器");
        addCN("itemGroup.gtocore.material_block", "GTO | 材料方块");
        addCN("itemGroup.gtocore.material_fluid", "GTO | 材料流体");
        addCN("itemGroup.gtocore.material_item", "GTO | 材料物品");
        addCN("itemGroup.gtocore.material_pipe", "GTO | 材料管道");

        for (int tier = GTValues.UHV; tier < 17; tier++) {
            int a = (1 << (2 * (tier - 4)));
            addCNEN("gtceu.machine.parallel_hatch_mk" + tier + ".tooltip", "允许同时处理至多" + a + "个配方。", "Allows to run up to " + a + " recipes in parallel.");
        }
        addCNEN("gtceu.machine.available_recipe_map_5.tooltip", "可用配方类型：%s，%s，%s，%s，%s", "Available Recipe Types: %s, %s, %s, %s, %s");
        addCNEN("gtceu.machine.available_recipe_map_6.tooltip", "可用配方类型：%s，%s，%s，%s，%s，%s", "Available Recipe Types: %s, %s, %s, %s, %s, %s");

        addCN("item.ae2.facility_terminal", "IO设施管理终端");
        addCNEN("key.gtocore.flyingspeed", "飞行速度调节", "Flight Speed Adjustment");
        addCNEN("key.gtocore.nightvision", "夜视开关", "Night Vision Toggle");
        addCNEN("key.gtocore.drift", "飞行惯性", "Flight Inertia");
        addCNEN("key.gtocore.debug_inspect", "调试检查GUI槽位", "Debug Inspect GUI Slot");
        addCNEN("key.gtocore.drone_toggle", "切换无人机模式", "Toggle Drone Mode");
        addCNEN("curios.identifier.drone", "无人机", "Drone");
        addCNEN("key.keybinding.gtocore", "GTO按键绑定", "GTO Key Bindings");

        addCNEN("selectWorld.self_restraint_mode.enabled", "自我约束模式开！", "Self-restraint mode enabled!");
        addCNEN("selectWorld.gto_difficulty", "GTO难度：%s", "GTO Difficulty: %s");
        addCNEN("selectWorld.gto_difficulty.no_suffix", "GTO难度", "GTO Difficulty");
        addCNEN("selectWorld.dev_mode", "开发者模式已启用", "Developer Mode Enabled");
        addCNEN("selectWorld.gto_difficulty.current", "与当前游戏难度匹配", "Matches current game difficulty");
        addCNEN("selectWorld.gto_difficulty.not_current", "与当前游戏难度不匹配", "Does not match current game difficulty");
        addCNEN("message.gtocore.custom_recipe.mismatch", "服务器的自定义配方脚本(hash=%s)启用情况与当前客户端不符，无法加入游戏！请确保双方的自定义配方脚本启用情况一致。", "The server's custom recipe script (hash=%s) enabled status does not match the current client and cannot join the game! Please ensure that both parties have the same custom recipe script enabled status.");
        addCNEN("message.gtocore.ftbq_editmode", "请勿直接编辑已经json格式化的聊天组件任务！", "Please do not directly edit the chat component task that has been formatted in JSON!");
        addCNEN("message.gtocore.ftbq_editmode.1", "如需编辑，请从github上下载原始任务文件，并放入config/ftbquests/下进行编辑。", "If you need to edit, please download the original task file from GitHub and place it in config/ftbquests/ for editing.");
        addCNEN("message.gtocore.ftbq_editmode.2", "欢迎向我们提交任何pull request或issue！", "Welcome to submit any pull request or issue to us!");

        addCNEN("selectWorld.gto_difficulty.tooltip.easy", "简单模式：游戏流程的各环节（资源获取，制作，自动化等）均有大量简化，游戏难度低。", "Easy Mode: All aspects of the game process (resource acquisition, crafting, automation, etc.) are greatly simplified, making the game easier. ");
        addCNEN("selectWorld.gto_difficulty.tooltip.normal", "普通模式：标准的GTO体验，机制玩法均为默认设定。", "Normal Mode: Standard GTO experience, with all mechanics and gameplay set to default. ");
        addCNEN("selectWorld.gto_difficulty.tooltip.expert", "专家模式：具有更难的游戏机制和更复杂的配方，适合寻求挑战的玩家。", "Expert Mode: Features more difficult game mechanics and complex recipes, suitable for players seeking a challenge. ");
        addCNEN("selectWorld.gto_difficulty.tooltip.custom", "自定义模式：每一项规则都可以单独修改，未修改的规则使用普通模式的数值。", "Custom Mode: Every rule can be changed individually; unchanged rules use the Normal mode values. ");
        addCNEN("selectWorld.gto_difficulty.tooltip.generic", "具体机制可在GTO Wiki上查看。", "Specific mechanics can be found on the GTO Wiki.");

        addCNEN("gtocore.pattern.blocking_mode", "容器有任何内容时阻止插入", "Block insertion when the container has any content");
        addCNEN("gtocore.pattern.blocking_reverse", "非同一样板时阻止插入", "Prevent insertion when not using the same pattern");
        addCNEN("gtocore.pattern.blocking_parallel", "并行发配后容器内存在合成材料时暂停发送", "Prevent insertion after parallel allocation if container has synthetic materials");
        addCNEN("gtocore.pattern.multiply", "样板配方 x %s", "Pattern Recipe x %s");
        addCNEN("gtocore.pattern.tooltip.multiply", "将样板材料数量 x %s", "Multiply Pattern materials amount by %s");
        addCNEN("gtocore.pattern.divide", "样板配方 ÷ %s", "Pattern Recipe ÷ %s");
        addCNEN("gtocore.pattern.tooltip.divide", "将样板材料数量 ÷ %s", "Divide Pattern materials amount by %s");
        addCNEN("gtocore.pattern.clearSecOutput", "清除样板副产物", "Clear pattern byproducts");
        addCNEN("gtocore.pattern.tooltip.clearSecOutput", "清除样板副产物", "Clear pattern byproducts");
        addCNEN("gtocore.pattern_encoder_stats.button", "样板编码者统计", "Pattern Encoder Stats");
        addCNEN("gtocore.pattern_encoder_stats.title", "样板编码者统计", "Pattern Encoder Stats");
        addCNEN("gtocore.pattern_encoder_stats.empty", "没有可统计的已编码样板", "No encoded patterns to count");
        addCNEN("gtocore.pattern_encoder_stats.no_encoder", "未找到编码者信息", "No encoder information found");
        addCNEN("gtocore.pattern_encoder_stats.total", "样板总数：%s", "Total Patterns: %s");
        addCNEN("gtocore.pattern_encoder_stats.encoder_line", "%s 编码样板：%s 个", "%s encoded patterns: %s");
        addCNEN("gtocore.pattern_encoder_stats.non_processing", "合成/非处理样板：%s 个", "Crafting/non-processing patterns: %s");
        addCNEN("gtocore.pattern_encoder_stats.without_encoder", "无编码者信息处理样板：%s 个", "Processing patterns without encoder: %s");
        addCNEN("gtocore.pattern_encoder_stats.hidden", "还有 %s 行未显示", "%s more lines hidden");

        addCNEN("gtocore.login.dev_tag", "开发测试版", "Dev Build");
        addCNEN("gtocore.login.unofficial_label", "非官方版：", "Modified: ");
        addCNEN("gtocore.login.unofficial_mods", "GregTech Modern、AE2、ExtendedAE、EMI、植物魔法、新生魔艺", "GregTech Modern, AE2, ExtendedAE, EMI, Botania, Ars Nouveau");
        addCNEN("gtocore.login.feedback", "问题反馈：%s%s%s（请勿提交至模组官方渠道）", "Feedback: %s%s%s (do not report to upstream mod channels)");
        addCNEN("gtocore.login.link.github", "GitHub Issues", "GitHub Issues");
        addCNEN("gtocore.login.link.website", "官方网站", "Official Website");
        addCNEN("gtocore.login.link.hover", "点击打开：%s", "Click to open: %s");
        addCNEN("gtocore.login.hotkeys", "常用按键：%s\u00A0连锁挖掘%s%s\u00A0任务书%s%s\u00A0地图", "Hotkeys:  %s Ultimine%s%s Quest Book%s%s Map");
        addCNEN("gtocore.login.sponsor_line1", "感谢您游玩 GregTech Odyssey，整合包的持续开发与维护离不开大家的支持。", "Thank you for playing GregTech Odyssey. Ongoing development relies on community support.");
        addCNEN("gtocore.login.sponsor_line2", "如果您喜欢本整合包，恳请赞助支持我们的开发，您的名字将展示在官网感谢名单中：", "If you enjoy this modpack, please consider sponsoring us. Sponsors are listed on our website:");
        addCNEN("gtocore.login.link.afdian", "爱发电", "Afdian");
        addCNEN("gtocore.login.link.afdian_region", "(中国大陆)", "(China)");
        addCNEN("gtocore.login.link.kofi", "Ko-fi", "Ko-fi");
        addCNEN("gtocore.login.link.kofi_region", "(海外/全球)", "(Global)");
        addCNEN("gtodyssey.com", "GTOdyssey 官方维基网站", "GTOdyssey Official Wiki Website");
        addCNEN("gtocore.spacetime.element", "熔炼为流体的时空", "Spacetime, Smelted into Fluid");
        addCNEN("gtocore.fly_speed_reset", "飞行速度已重置", "fly Speed Reset");
        addCNEN("gtocore.fly_speed", "飞行速度 x%s", "fly Speed x%s");
        addCNEN("gtocore.reach_limit", "达到极限", "Reach Limit");
        addCNEN("gtocore.me_any", "ME仓允许任意面连接", "ME hatch allows connection from any side.");
        addCNEN("gtocore.me_front", "ME仓只允许正面连接", "ME hatch only allows connection from the front side.");
        addCNEN("gtocore.unlocked", "解锁的", "Unlocked");
        addCNEN("gtocore.ununlocked", "未解锁", "Ununlocked");
        addCNEN("gtocore.build", "构建", "Build");

        addCNEN("gtocore.patternModifierPro.0", "设置完成后，潜行右击样板供应器以应用", "After setup,shift + right-click template provider to apply");

        addCNEN("gtceu.jei.ore_vein.bauxite_vein", "铝土矿脉", "Bauxite Vein");
        addCNEN("gtceu.jei.ore_vein.sky_stone_vein", "陨石矿脉", "Sky Stone Vein");
        addCNEN("gtceu.jei.ore_vein.moon_cheese_vein", "月球奶酪矿脉", "Moon Cheese Vein");
        addCNEN("gtceu.jei.ore_vein.chromite_vein", "铬铁矿脉", "Chromite Vein");
        addCNEN("gtceu.jei.ore_vein.pitchblende_vein", "沥青铀矿脉", "Pitchblende Vein");
        addCNEN("gtceu.jei.ore_vein.magnetite_vein", "磁铁矿脉", "Magnetite Vein");
        addCNEN("gtceu.jei.ore_vein.titanium_vein", "钛矿脉", "Titanium Vein");
        addCNEN("gtceu.jei.ore_vein.calorite_vein", "耐热矿脉", "Calorite Vein");
        addCNEN("gtceu.jei.ore_vein.celestine_vein", "天青石矿脉", "Celestine Vein");
        addCNEN("gtceu.jei.ore_vein.desh_vein", "戴斯矿脉", "Desh Vein");
        addCNEN("gtceu.jei.ore_vein.ostrum_vein", "紫金矿脉", "Ostrum Vein");
        addCNEN("gtceu.jei.ore_vein.zircon_vein", "锆石矿脉", "Zircon Vein");
        addCNEN("gtceu.jei.ore_vein.borax_vein", "硼砂矿脉", "Borax Vein");
        addCNEN("gtceu.jei.ore_vein.crystal_vein_water_fire", "魔晶矿脉(水-火)", "Crystal Vein(Water-Fire)");
        addCNEN("gtceu.jei.ore_vein.crystal_vein_earth_wind", "魔晶矿脉(地-风)", "Crystal Vein(Earth-Wind)");
        addCNEN("gtceu.jei.ore_vein.mana_steel_vein", "魔力钢矿脉", "Mana Steel Vein");
        addCNEN("gtceu.jei.ore_vein.elementium_vein", "源质钢矿脉", "Elementium Vein");
        addCNEN("gtceu.jei.ore_vein.gaia_core_vein", "盖亚之核矿脉", "Gaia Core Vein");
        addCNEN("gtceu.jei.ore_vein.anima_tree_leyline", "命树灵脉", "Anima Tree Leyline");

        addCNEN("gtocore.recipe.ev_max", "最大中子动能：%s MeV", "Maximum Neutron Energy: %s MeV");
        addCNEN("gtocore.recipe.ev_min", "最小中子动能：%s MeV", "Minimum Neutron Energy: %s MeV");
        addCNEN("gtocore.recipe.evt", "每刻中子动能消耗：%s KeV", "Energy Consumption per Tick: %s KeV");
        addCNEN("gtocore.recipe.frheat", "配方基础产热：%s K/s", "Base Recipe Heat: %s K/s");
        addCNEN("gtocore.recipe.grindball", "研磨球材质：%s", "macerator Ball Material: %s");
        addCNEN("gtocore.recipe.spool", "线轴类型：%s", "Spool Type: %s");
        addCNEN("gtocore.emi.recipe_detail.recipe_data", "配方数据：%s", "Recipe Data: %s");
        addCNEN("gtocore.emi.recipe_detail.research_node", "科技节点：%s", "Tech Node: %s");
        addCNEN("gtocore.emi.recipe_detail.catalysts", "所需催化剂", "Required Catalysts");
        addCNEN("gtocore.emi.recipe_detail.galaxy", "星系：%s", "Galaxy: %s");
        addCNEN("gtocore.emi.recipe_detail.spool", "所需线轴：%s", "Spool: %s");
        addCNEN("gtocore.emi.recipe_detail.resonance", "共鸣消耗：%s / %s t", "Resonance Cost: %s / %s t");
        addCNEN("gtceu.recipe.cleanroom.3", "绝对超净间", "Absolute Clean");
        addCNEN("gtocore.recipe.nano_forge_tier", "纳米锻炉等级：%s", "Nano Forge Tier: %s");
        addCNEN("gtocore.recipe.simulation_tier", "模拟等级", "Simulation Tier");
        addCNEN("gtocore.recipe.tier", "等级", "Tier");
        addCNEN("gtocore.recipe.radioactivity", "辐射剂量：%s Sv", "Radiation Dose: %s Sv");
        addCNEN("gtocore.recipe.radioactivity_end", "运行结束时辐射剂量：%s Sv", "Radiation Dose at the End of Operation: %s Sv");
        addCNEN("gtocore.recipe.ray_requirement.1", "需要%snm~%snm波长,%sa.u.以上强度,%s°偏振的光束", "Requires a beam with wavelength %snm~%snm, intensity above %sa.u., and polarization of %s°");
        addCNEN("gtocore.recipe.ray_requirement.2", "需要%snm~%snm波长,%sa.u.以上强度的光束", "Requires a beam with wavelength %snm~%snm and intensity above %sa.u.");
        addCNEN("gtocore.recipe.ray_requirement.wavelength", "光束波长：%s nm~%s nm", "Ray Wavelength: %s nm~%s nm");
        addCNEN("gtocore.recipe.ray_requirement.intensity", "光束强度：>%s a.u.", "Ray Intensity: >%s a.u.");
        addCNEN("gtocore.recipe.ray_requirement.polarization", "光束偏振：%s°", "Ray Polarization: %s°");
        addCNEN("gtocore.recipe.vacuum.tier", "真空等级：%s", "Vacuum Tier: %s");
        addCNEN("gtocore.recipe.restricted_machine", "只能运行在：%s", "Only runnable on: %s");
        addCNEN("gtocore.recipe.heat.temperature", "需要外部热源：%s K", "External heat source is required: %s K");
        addCNEN("gtocore.recipe.heat.temperature.reverse", "外部热源温度不能超过：%s K", "External heat source temperature cannot exceed: %s K");
        addCNEN("gtocore.recipe.runlimit.count", "运行次数限制：%s", "Run Limit: %s times");
        addCNEN("gtocore.recipe.info.radiation", "辐射剂量", "Radiation");
        addCNEN("gtocore.recipe.info.radiation_end", "结束剂量", "End Dose");
        addCNEN("gtocore.recipe.info.sievert", "%s Sv", "%s Sv");
        addCNEN("gtocore.recipe.info.ev_min", "最小动能", "Min Energy");
        addCNEN("gtocore.recipe.info.ev_max", "最大动能", "Max Energy");
        addCNEN("gtocore.recipe.info.mev", "%s MeV", "%s MeV");
        addCNEN("gtocore.recipe.info.kev", "%s keV", "%s keV");
        addCNEN("gtocore.recipe.info.evt", "中子动能", "Neutron Energy");
        addCNEN("gtocore.recipe.info.kev_per_tick", "%s keV/t", "%s keV/t");
        addCNEN("gtocore.recipe.info.kev_per_second", "%s keV/s", "%s keV/s");
        addCNEN("gtocore.recipe.info.base_heat", "基础产热", "Base Heat");
        addCNEN("gtocore.recipe.info.kelvin_per_second", "%s K/s", "%s K/s");
        addCNEN("gtocore.recipe.info.containment", "容器等级", "Containment");
        addCNEN("gtocore.recipe.info.casing", "外壳等级", "Casing");
        addCNEN("gtocore.recipe.info.power_module", "模块等级", "Module Tier");
        addCNEN("gtocore.recipe.info.drone_tier", "无人机", "Drone Tier");
        addCNEN("gtocore.recipe.info.factory_tier", "工厂等级", "Factory Tier");
        addCNEN("gtocore.recipe.info.forge_tier", "锻炉等级", "Forge Tier");
        addCNEN("gtocore.recipe.info.grind_ball", "研磨球", "Grinding Ball");
        addCNEN("gtocore.recipe.info.neutron_flux", "中子通量", "Neutron Flux");
        addCNEN("gtocore.recipe.info.flux_change", "通量变化", "Flux Change");
        addCNEN("gtocore.recipe.info.heat_change", "产热", "Heat");
        addCNEN("gtocore.recipe.info.convertible", "可转换", "Convertible");
        addCNEN("gtocore.recipe.info.data_capacity", "数据容量", "Data Capacity");
        addCNEN("gtocore.recipe.info.bytes", "%s 字节", "%s bytes");
        addCNEN("gtocore.recipe.info.ray_intensity", "光束强度", "Intensity");
        addCNEN("gtocore.recipe.info.ray_wavelength", "光束波长", "Wavelength");
        addCNEN("gtocore.recipe.info.ray_polarization", "光束偏振", "Polarization");
        addCNEN("gtocore.recipe.info.au", "%s a.u.", "%s a.u.");
        addCNEN("gtocore.recipe.info.au_above", "> %s a.u.", "> %s a.u.");
        addCNEN("gtocore.recipe.info.nm", "%s nm", "%s nm");
        addCNEN("gtocore.recipe.info.nm_range", "%s ~ %s nm", "%s ~ %s nm");
        addCNEN("gtocore.recipe.info.degree", "%s°", "%s°");
        addCNEN("gtocore.recipe.info.galaxy", "星系", "Galaxy");
        addCNEN("gtocore.recipe.info.gravity", "重力", "Gravity");
        addCNEN("gtocore.recipe.info.zero_gravity", "无重力", "Zero");
        addCNEN("gtocore.recipe.info.strong_gravity", "强重力", "Strong");
        addCNEN("gtocore.recipe.info.external_heat", "外部热源", "External Heat");
        addCNEN("gtocore.recipe.info.kelvin_at_least", "≥ %s K", "≥ %s K");
        addCNEN("gtocore.recipe.info.kelvin_below", "< %s K", "< %s K");
        addCNEN("gtocore.recipe.info.machine", "限定机器", "Machine");
        addCNEN("gtocore.recipe.info.run_limit", "运行次数", "Run Limit");
        addCNEN("gtocore.recipe.info.vacuum", "真空等级", "Vacuum");
        addCNEN("gtocore.recipe.info.space_workspace", "太空工作区", "Space Workspace");
        addCNEN("gtocore.recipe.info.solaris", "曦煌", "Solaris");
        addCNEN("gtocore.recipe.info.lunara", "胧华", "Lunara");
        addCNEN("gtocore.recipe.info.voidflux", "虚湮", "Voidflux");
        addCNEN("gtocore.recipe.info.stellarm", "星髓", "Stellarm");
        addCNEN("gtocore.recipe.info.any_element", "任意元素", "Any");
        addCNEN("gtocore.recipe.info.resonance", "共鸣消耗", "Resonance");
        addCNEN("gtocore.recipe.info.per_ticks", "%s / %s t", "%s / %s t");
        addCNEN("gtocore.recipe.info.charge", "总电荷", "Charge");
        addCNEN("gtocore.recipe.info.electrolyte", "电解体系", "Electrolyte");
        addCNEN("gtocore.recipe.info.hu_in", "耗热", "Heat In");
        addCNEN("gtocore.recipe.info.hu_out", "产热", "Heat Out");
        addCNEN("gtocore.recipe.info.hu_total", "总热量", "Total Heat");
        addCNEN("gtocore.recipe.info.hu", "%s HU", "%s HU");
        addCNEN("gtocore.recipe.info.hu_per_tick", "%s HU/t", "%s HU/t");
        addCNEN("gtocore.recipe.info.mana", "%s", "%s");
        addCNEN("gtocore.recipe.info.mana_per_tick", "%s /t", "%s /t");
        addCNEN("gtocore.recipe.mana_consumption", "魔力消耗", "Mana Consumption");
        addCNEN("gtocore.recipe.mana_production", "魔力产出", "Mana Production");
        addCNEN("gtocore.recipe.ray_intensity", "光束强度：%s a.u.", "Ray Intensity: %s a.u.");
        addCNEN("gtocore.recipe.ray_wavelength", "光束波长：%s nm", "Ray Wavelength: %s nm");
        addCNEN("gtocore.recipe.ray_polarization", "光束偏振：%s°", "Ray Polarization: %s°");
        addCNEN("gtocore.recipe.efficiency", "总耗能乘数：%s", "Total Energy Cost Multiplier: %s");
        addCNEN("gtocore.recipe.efficiency.o", "总产能乘数：%s", "Total Energy Cost Multiplier: %s");
        addCNEN("gtocore.recipe.mana_efficiency", "总耗魔乘数：%s", "Total Mana Cost Multiplier: %s");
        addCNEN("gtocore.recipe.mana_efficiency.o", "总产魔乘数：%s", "Total Mana Cost Multiplier: %s");
        addCNEN("gtocore.recipe.time_cost_multiplier", "总耗时乘数：%s", "Total Time Cost Multiplier: %s");
        addCNEN("gtceu.multiblock.batch_parallel_multiplier", "(批处理/超频补偿 %s)", "(Batch/OC Compensation %s)");
        addCNEN("gtocore.condition.gravity", "需要强重力环境", "Requires Strong Gravity Environment");
        addCNEN("gtocore.condition.zero_gravity", "需要无重力环境", "Requires Zero Gravity Environment");
        addCNEN("gtocore.condition.within_galaxy", "需要在%s内", "Requires within Galaxy: %s");

        addCNEN("gtocore.tier.advanced", "高级", "Advanced");
        addCNEN("gtocore.tier.base", "基础", "Basic");
        addCNEN("gtocore.tier.ultimate", "终极", "Ultimate");
        addCNEN("gtocore.tier.hermetic_casing", "密封机械方块等级：%s", "Hermetic Casing Tier: %s");
        addCNEN("gtocore.tier.value", "等级：%s", "Tier: %s");

        addCNEN("config.jade.plugin_gtocore.accelerate_provider", "[GTOCore] 加速条", "[GTOCore] Accelerated Bar");
        addCNEN("config.jade.plugin_gtocore.wireless_data_hatch_provider", "[GTOCore] 无线数据", "[GTOCore] Wireless Data");
        addCNEN("config.jade.plugin_gtocore.mana_container_provider", "[GTOCore] 魔力容器", "[GTOCore] Mana Container");
        addCNEN("config.jade.plugin_gtocore.vacuum_tier_provider", "[GTOCore] 真空等级", "[GTOCore] Vacuum Tier");
        addCNEN("config.jade.plugin_gtocore.temperature_provider", "[GTOCore] 机器温度", "[GTOCore] Machine Temperature");
        addCNEN("config.jade.plugin_gtocore.ae_grid_provider", "[GTOCore] ME网络信息", "[GTOCore] ME Grid Info");
        addCNEN("config.jade.plugin_gtocore.ae_item_amount", "[GTOCore] ME物品数量", "[GTOCore] ME Item Amount");
        addCNEN("config.jade.plugin_gtocore.tick_time_provider", "[GTOCore] Tick时间", "[GTOCore] Tick Time");
        addCNEN("config.jade.plugin_gtocore.wireless_interactor_provider", "[GTOCore] 无线交互机器信息", "[GTOCore] Wireless Interactive Machine Info");
        addCNEN("config.jade.plugin_gtocore.upgrade_module_provider", "[GTOCore] 升级模块信息", "[GTOCore] Upgrade Module Info");
        addCNEN("config.jade.plugin_gtocore.destroy_time_provider", "[GTOCore] 硬度信息", "[GTOCore] Destroy Time Info");
        addCNEN("config.jade.plugin_gtocore.wireless_grid_provider", "[GTOCore] 无线ME网络信息", "[GTOCore] Wireless ME Network Info");
        addCNEN("config.jade.plugin_gtocore.wireless_port_provider", "[GTOCore] 无线电网接入状态", "[GTOCore] Wireless Grid Connection");
        addCNEN("config.jade.plugin_gtocore.maintenance_hatch_provider", "[GTOCore] 维护仓耗时信息", "[GTOCore] Maintenance Hatch Duration Info");
        addCNEN("config.jade.plugin_gtocore.maintenance_param_provider", "[GTOCore] 维护仓损坏信息", "[GTOCore] Maintenance Hatch Damage Info");

        addCNEN("gtocore.applicable_modules", "安装附属模块后可解锁的仓室类型 : %s",
                "Hatch types unlocked by installing auxiliary modules : %s");
        addCNEN("gtocore.applicable_recipes", "安装附属模块后可解锁的配方类型 : %s",
                "Recipe types unlocked by installing auxiliary modules : %s");

        addCNEN("fluid.gtocore.gelid_cryotheum", "极寒之凛冰", "Gelid Cryotheum");
        addCNEN("fluid.gtocore.blazing_pyrotheum", "烈焰之炽焱", "Blazing Pyrotheum");

        addCNEN("biome.gtocore.ancient_world_biome", "远古世界", "Ancient World");
        addCNEN("biome.gtocore.barnarda_c_biome", "巴纳德 C", "Barnarda C");
        addCNEN("biome.gtocore.ceres_biome", "谷神星", "Ceres");
        addCNEN("biome.gtocore.enceladus_biome", "土卫二", "Enceladus");
        addCNEN("biome.gtocore.ganymede_biome", "木卫三", "Ganymede");
        addCNEN("biome.gtocore.io_biome", "木卫一", "Io");
        addCNEN("biome.gtocore.lunar_highlands", "月球高地", "Lunar Highlands");
        addCNEN("gtocore.extrasolar.red", "红色恒星 X-%s", "Red Star X-%s");
        addCNEN("gtocore.extrasolar.blue", "蓝色恒星 X-%s", "Blue Star X-%s");
        addCNEN("gtocore.extrasolar.frozen", "冰冻恒星 X-%s", "Frozen Star X-%s");
        addCNEN("gtocore.extrasolar.remote", "仅限远程观测", "Remote observation only");
        addCNEN("biome.gtocore.extrasolar.chromatic", "炫彩星", "Chromatic");
        addCNEN("biome.gtocore.extrasolar.penumbra", "半影星", "Penumbra");
        addCNEN("biome.gtocore.extrasolar.icewaste", "冰冻荒原", "Ice Wastes");
        addCNEN("biome.gtocore.extrasolar.desertwastes", "红色荒漠", "Red Desert");
        addCNEN("biome.gtocore.extrasolar.dryriverbed", "干涸河床", "Dry Riverbed");
        addCNEN("biome.gtocore.extrasolar.cactiplace", "仙人掌地", "Cactus Patch");
        addCNEN("biome.gtocore.extrasolar.calichefield", "钙结矿带", "Caliche Field");
        addCNEN("biome.gtocore.extrasolar.crystaldesert", "结晶沙漠", "Crystal Desert");
        addCNEN("biome.gtocore.extrasolar.moon_stone", "岩质卫星", "Rocky Moon");
        addCNEN("biome.gtocore.extrasolar.supermatterzonemoon", "卫星晶原", "Lunar Crystal Field");
        addCNEN("biome.gtocore.extrasolar.wastelandminimoon", "卫星荒地", "Lunar Wasteland");
        addCNEN("biome.gtocore.extrasolar.moonstoneunderground", "月岩层", "Lunar Strata");
        addCNEN("biome.gtocore.extrasolar.moon_desert", "沙漠卫星", "Desert Moon");
        addCNEN("biome.gtocore.extrasolar.moondesertunderground", "沙漠卫星岩层", "Desert Moon Strata");
        addCNEN("biome.gtocore.extrasolar.crystalmoon", "结晶世界", "Crystalline");
        addCNEN("biome.gtocore.extrasolar.crystalswamp", "结晶沼泽", "Crystalline Swamp");
        addCNEN("biome.gtocore.extrasolar.crystalplain", "结晶火山区", "Crystalline Volcanic");
        addCNEN("biome.gtocore.extrasolar.crystalmoonunderground", "结晶星地下区", "Crystalline Underground");
        addCNEN("biome.gtocore.extrasolar.aethersea", "以太海", "Aether Sea");
        addCNEN("biome.gtocore.extrasolar.estuaryaether", "以太河口", "Aether Estuary");
        addCNEN("biome.gtocore.extrasolar.aetherbreakwater", "以太防波堤", "Aether Breakwater");
        addCNEN("biome.gtocore.extrasolar.aetherseafloor", "以太海床", "Aether Seafloor");
        addCNEN("biome.gtocore.extrasolar.frozenvolcanic", "冰冻火山", "Frozen Volcanic");
        addCNEN("biome.gtocore.extrasolar.sulphuricplain", "硫磺坑群", "Sulfur Fields");
        addCNEN("biome.gtocore.extrasolar.sulphuricmagma", "硫化火山区", "Sulfuric Vents");
        addCNEN("biome.gtocore.extrasolar.fugasgiant", "气态巨行星", "Gas Giant");
        addCNEN("biome.gtocore.extrasolar.fugasgiantunderground", "巨行星深层", "Gas Giant Depths");
        addCNEN("biome.gtocore.extrasolar.icemoon", "冰冻卫星", "Frozen Moon");
        addCNEN("biome.gtocore.extrasolar.supermatterzone", "厄尔吉斯晶原", "Erchius Crystal Field");
        addCNEN("biome.gtocore.extrasolar.icecloudsmoonunderground", "冰云岩层", "Ice Cloud Strata");
        addCNEN("biome.gtocore.extrasolar.icemoonunderground", "冰封月岩层", "Frozen Lunar Strata");
        addCNEN("biome.gtocore.extrasolar.fungus", "真菌世界", "Fungal");
        addCNEN("biome.gtocore.extrasolar.fieldofbracken", "蕨类荒野", "Bracken Field");
        addCNEN("biome.gtocore.extrasolar.wartfield", "疣状荒野", "Wart Field");
        addCNEN("biome.gtocore.extrasolar.shroomcave", "蘑菇洞穴", "Mushroom Cave");
        addCNEN("biome.gtocore.extrasolar.astral", "以太陆地", "Aetheric Highlands");
        addCNEN("biome.gtocore.extrasolar.aetherseaunderground", "以太地下", "Aether Underground");
        addCNEN("biome.gtocore.extrasolar.infernus", "炼狱星球", "Infernus");
        addCNEN("biome.gtocore.extrasolar.wastelandmini", "灰烬荒地", "Ash Wastes");
        addCNEN("biome.gtocore.extrasolar.infernusunderground", "炼狱地下区", "Infernus Underground");
        addCNEN("biome.gtocore.extrasolar.fugasgiant2", "原生质巨行星", "Proto Giant");
        addCNEN("biome.gtocore.extrasolar.fugasgiantunderground2", "原生质巨行星深层", "Proto Giant Depths");
        addCNEN("biome.gtocore.extrasolar.moon_volcanic", "火山卫星", "Volcanic Moon");
        addCNEN("biome.gtocore.extrasolar.moonvolcanicunderground", "火山月岩层", "Volcanic Lunar Strata");
        addCNEN("biome.gtocore.extrasolar.bog", "沼泽", "Bog");
        addCNEN("biome.gtocore.extrasolar.murkyswamp", "浑浊沼泽", "Murky Swamp");
        addCNEN("biome.gtocore.extrasolar.deadwood", "枯木林", "Deadwood");
        addCNEN("biome.gtocore.extrasolar.bogunderground", "沼泽地下区", "Bog Underground");
        addCNEN("block.gtocore.liquid_nitrogen", "液态氮", "Liquid Nitrogen");
        addCNEN("block.gtocore.raw_aether", "以太原液", "Raw Aether");
        addCNEN("biome.gtocore.extrasolar.nitrogensea", "液氮海", "Nitrogen Sea");
        addCNEN("biome.gtocore.extrasolar.magicsnowland", "魔法雪原", "Enchanted Snowfield");
        addCNEN("biome.gtocore.extrasolar.nitrogenseafloor", "液氮海床", "Nitrogen Seafloor");
        addCNEN("biome.gtocore.extrasolar.infernusdark", "暗色炼狱星", "Dark Infernus");
        addCNEN("biome.gtocore.extrasolar.fugasgiant3", "火焰巨行星", "Flame Giant");
        addCNEN("biome.gtocore.extrasolar.fugasgiantunderground3", "火焰巨行星深层", "Flame Giant Depths");
        addCNEN("biome.gtocore.extrasolar.moon_toxic", "剧毒卫星", "Toxic Moon");
        addCNEN("biome.gtocore.extrasolar.moontoxicunderground", "剧毒卫星岩层", "Toxic Lunar Strata");
        addCNEN("biome.gtocore.extrasolar.arboreal", "原始森林", "Primeval Forest");
        addCNEN("biome.gtocore.extrasolar.birchforest", "桦树林", "Birch Forest");
        addCNEN("biome.gtocore.extrasolar.pineforest", "针叶林", "Coniferous Forest");
        addCNEN("biome.gtocore.extrasolar.arborealunderground", "原始林地下", "Primeval Underground");
        addCNEN("biome.gtocore.extrasolar.strangesea", "奇异海", "Strange Sea");
        addCNEN("biome.gtocore.extrasolar.cellfieldstrange", "奇异细胞原野", "Strange Cell Fields");
        addCNEN("biome.gtocore.extrasolar.strangeseafloor", "奇异海床", "Strange Seafloor");
        addCNEN("biome.gtocore.extrasolar.icewastedark", "暗色冰冻荒原", "Dark Ice Waste");
        addCNEN("biome.gtocore.extrasolar.icewasteunderground", "冰原地下区", "Ice Waste Underground");
        addCNEN("biome.gtocore.extrasolar.fugasgiant4", "冰巨行星", "Ice Giant");
        addCNEN("biome.gtocore.extrasolar.fugasgiantunderground4", "冰巨行星深层", "Ice Giant Depths");
        addCNEN("biome.gtocore.extrasolar.moon_shadow", "暗影卫星", "Shadow Moon");
        addCNEN("biome.gtocore.extrasolar.cellfield", "细胞荒原", "Cellular Expanse");
        addCNEN("biome.gtocore.extrasolar.corruptmoon", "腐化卫星", "Corrupted Moon");
        addCNEN("biome.gtocore.extrasolar.moonshadowunderground", "暗影卫星岩层", "Shadow Lunar Strata");
        addCNEN("biome.gtocore.extrasolar.arboreal2", "火山原始林", "Volcanic Primeval");
        addCNEN("biome.gtocore.extrasolar.arboreal2underground", "火山原始林地下层", "Volcanic Primeval Underground");
        addCNEN("biome.gtocore.extrasolar.bloodstonesea", "血肉海洋", "Atropus Sea");
        addCNEN("biome.gtocore.extrasolar.bloodstoneseafloor", "血石海底", "Bloodstone Seafloor");
        addCNEN("biome.gtocore.extrasolar.deepseaventblood", "血液海深海喷口", "Deep Blood Vents");
        addCNEN("biome.gtocore.extrasolar.arcticdark", "暗影极地", "Dark Arctic");
        addCNEN("biome.gtocore.extrasolar.fugasgiant5", "剧毒巨行星", "Toxic Giant");
        addCNEN("biome.gtocore.extrasolar.fugasgiantunderground5", "剧毒巨行星深层", "Toxic Giant Depths");
        addCNEN("biome.gtocore.extrasolar.desertwastesdark", "暗红沙漠", "Dark Red Desert");
        addCNEN("biome.gtocore.extrasolar.finesand", "细沙地", "Fine Sands");
        addCNEN("biome.gtocore.extrasolar.aliendesert", "异星荒漠", "Alien Desert");
        addCNEN("biome.gtocore.extrasolar.badlands", "恶地", "Badlands");
        addCNEN("biome.gtocore.extrasolar.arborealdark", "暗影原始森林", "Dark Primeval");
        addCNEN("biome.gtocore.extrasolar.furuinsunderground", "地下遗迹区", "Underground Ruins");
        addCNEN("biome.gtocore.extrasolar.tidewater", "暗水海星", "Tidewater");
        addCNEN("biome.gtocore.extrasolar.estuarydark", "暗水河口", "Dark Estuary");
        addCNEN("biome.gtocore.extrasolar.breakwater", "防波海堤", "Breakwater");
        addCNEN("biome.gtocore.extrasolar.deepseaventdark", "暗水深海热液喷口", "Dark Hydrothermal Vents");
        addCNEN("biome.gtocore.extrasolar.kelpforestdark", "暗水海藻林", "Dark Kelp Forest");
        addCNEN("biome.gtocore.extrasolar.tidewaterfloor", "暗水海海底", "Tidewater Seafloor");
        addCNEN("biome.gtocore.extrasolar.coralreefdark", "暗色珊瑚礁", "Dark Coral Reef");
        addCNEN("biome.gtocore.extrasolar.irradiated", "辐照星", "Irradiated");
        addCNEN("biome.gtocore.extrasolar.biowastes", "生物废料区", "Bio Wastes");
        addCNEN("biome.gtocore.extrasolar.irradiatedunderground", "辐照地下层", "Irradiated Underground");
        addCNEN("biome.gtocore.extrasolar.lightless", "无光星球", "Lightless");
        addCNEN("biome.gtocore.extrasolar.bloodgulch", "鲜血峡谷", "Blood Gulch");
        addCNEN("biome.gtocore.extrasolar.lightlessunderground", "无光岩层", "Lightless Strata");
        addCNEN("biome.gtocore.extrasolar.tabularasa", "空白世界", "Tabula Rasa");
        addCNEN("biome.gtocore.extrasolar.thickjungle", "雨林", "Rainforest");
        addCNEN("biome.gtocore.extrasolar.fieldofbamboo", "竹林", "Bamboo Forest");
        addCNEN("biome.gtocore.extrasolar.thickjungleunderground", "雨林地下区", "Rainforest Underground");
        addCNEN("biome.gtocore.extrasolar.slimeworld", "胶质世界", "Gelatinous");
        addCNEN("biome.gtocore.extrasolar.blisterbushfield", "疱灌木原野", "Blister Bush Field");
        addCNEN("biome.gtocore.extrasolar.slimeworldunderground", "胶质星地下", "Gelatinous Underground");
        addCNEN("biome.gtocore.extrasolar.magmadark", "暗影熔岩区", "Dark Magma");
        addCNEN("biome.gtocore.extrasolar.atropus", "血肉星球", "Atropus");
        addCNEN("biome.gtocore.extrasolar.atropusrot", "血肉星腐败区", "Atropus Rot");
        addCNEN("biome.gtocore.extrasolar.atropusbone", "血肉星骨骼区", "Atropus Bone Ridges");
        addCNEN("biome.gtocore.extrasolar.atropusunderground", "血肉星岩层", "Atropus Strata");
        addCNEN("gtocore.planet_scan.unlocked", "星球已解锁", "Planet unlocked");
        addCNEN("gtocore.sample_tube.collect", "主手持管瞄准查看条件，长按右键一秒取样", "Aim with the tube in your main hand to check conditions. Hold right-click for 1 s.");
        addCNEN("gtocore.crystal.profile", "晶体生长程序", "Crystal Growth Program");
        addCNEN("gtocore.crystal.cut", "剖面", "Cut");
        addCNEN("gtocore.crystal.shell", "外观", "Shell");
        addCNEN("gtocore.crystal.parts", "分解", "Parts");
        addCNEN("gtocore.crystal.view", "拖动旋转模型。滚轮缩放。", "Drag to rotate. Scroll to zoom.");
        addCNEN("gtocore.crystal.linked", "已连接空间站核心舱", "Connected to station core");
        addCNEN("gtocore.crystal.standalone", "未连接空间站核心舱", "No station core connected");
        addCNEN("gtocore.crystal.structure", "结构未成型", "Incomplete");
        addCNEN("gtocore.crystal.pause", "暂停", "Pause");
        addCNEN("gtocore.crystal.paused", "已暂停", "Paused");
        addCNEN("gtocore.crystal.resume", "继续", "Resume");
        addCNEN("gtocore.crystal.demo", "演示", "Demo");
        addCNEN("gtocore.crystal.exit", "退出", "Exit");
        addCNEN("gtocore.crystal.practice", "演示不消耗晶种和电力。点击倍率调速。", "The demo uses no seed or power. Click the speed to change it.");
        addCNEN("gtocore.crystal.hold", "稳定 %s/3 秒", "Lock %s/3 s");
        addCNEN("gtocore.crystal.seeding", "引晶", "Seed");
        addCNEN("gtocore.crystal.neck", "缩颈", "Neck");
        addCNEN("gtocore.crystal.shoulder", "放肩", "Shoulder");
        addCNEN("gtocore.crystal.body", "等径", "Body");
        addCNEN("gtocore.crystal.taper", "收尾", "Taper");
        addCNEN("gtocore.crystal.anneal", "退火", "Anneal");
        addCNEN("gtocore.crystal.heat", "加热", "Heat");
        addCNEN("gtocore.crystal.pull", "提拉", "Pull");
        addCNEN("gtocore.crystal.spin", "旋转", "Spin");
        addCNEN("gtocore.crystal.orbit", "请移至地球轨道", "Earth orbit only");
        addCNEN("gtocore.crystal.power", "等待供电", "Waiting for power");
        addCNEN("gtocore.crystal.seed", "放入密封晶种", "Insert sealed seed");
        addCNEN("gtocore.crystal.ready", "就绪", "Ready to grow");
        addCNEN("gtocore.crystal.growing", "手动生长", "Manual growth");
        addCNEN("gtocore.crystal.playing", "自动复现", "Replaying run");
        addCNEN("gtocore.crystal.retry", "失稳，可取回重试", "Unstable · retry");
        addCNEN("gtocore.crystal.ordinary", "合格晶体", "Standard crystal");
        addCNEN("gtocore.crystal.high", "高纯晶体", "High purity");
        addCNEN("gtocore.crystal.perfect", "完美单晶 ×2", "Perfect crystal ×2");
        addCNEN("gtocore.crystal.take", "请取走产物", "Collect output");
        addCNEN("gtocore.crystal.waiting", "自动模式待料", "Auto · awaiting seed");
        addCNEN("gtocore.crystal.phase", "阶段 %s/6   稳定 %s/3", "Stage %s/6   Lock %s/3");
        addCNEN("gtocore.crystal.purity", "纯度 %s.%s%%", "Purity %s.%s%%");
        addCNEN("gtocore.crystal.available", "冷却就绪", "Coolant ready");
        addCNEN("gtocore.crystal.queued", "即将喷冷", "Cooling queued");
        addCNEN("gtocore.crystal.delay", "冷却还需 %s 秒", "Coolant in %ss");
        addCNEN("gtocore.crystal.run", "开始", "Start");
        addCNEN("gtocore.crystal.cool", "喷冷", "Cool");
        addCNEN("gtocore.crystal.auto", "自动", "Auto");
        addCNEN("gtocore.crystal.guide", "拖动滑条或点击加减键，让指针留在绿区。", "Drag the sliders or use + and − to keep the markers in green.");
        addCNEN("gtocore.crystal.next_band", "虚线框标出下一阶段的目标区间。", "Dashed outlines show the next target ranges.");
        addCNEN("gtocore.crystal.lock", "每阶段连续稳定 3 秒。错过一次损失 12% 纯度。", "Hold all three for 3 seconds per stage. Missing a lock costs 12% purity.");
        addCNEN("gtocore.crystal.grade", "70% 合格，90% 可录制，98% 双份产出。", "70% yields a sample, 90% records a program, 98% yields two samples.");
        addCNEN("gtocore.crystal.thermal", "蓝线表示目标温度。实际温度会缓慢跟随。", "The cyan line shows where the temperature will settle.");
        addCNEN("gtocore.crystal.speed", "提拉越快，生长越快。过快会开裂。", "Faster pulling speeds up growth but can cause cracks.");
        addCNEN("gtocore.crystal.rotation", "加快旋转会升温。", "Faster rotation adds heat.");
        addCNEN("gtocore.crystal.shock", "降温 16 格，间隔 8 秒。低于绿区会损失 3% 纯度。", "Drops heat by 16. Allow 8 seconds to recharge. Undershooting costs 3% purity.");
        addCNEN("gtocore.crystal.record", "放入空白闪存。手动生长达到 90% 纯度时自动写入。", "Insert a blank data stick. Manual runs at 90% purity or higher record automatically.");
        addCNEN("gtocore.crystal.repeat", "插入已录制的闪存，自动消耗晶种复现操作。", "Insert a recorded stick to repeat the run with each new seed.");
        addCNEN("emi.category.gtocore.planetary_sampling", "星球取样", "Planetary Sampling");
        addCNEN("gtocore.sampling.open", "露天", "Open sky");
        addCNEN("gtocore.sampling.sheltered", "有遮挡", "Sheltered");
        addCNEN("gtocore.sampling.storm", "沙尘暴", "Dust storm");
        addCNEN("gtocore.sampling.surface", "地表取样", "Surface");
        addCNEN("gtocore.sampling.or_buried", "或挖开沙层", "OR dig into the sand");
        addCNEN("gtocore.sampling.sand", "上方连续同种沙 ≥ %s 层", "Same sand above ≥ %s layers");
        addCNEN("gtocore.sampling.neighbors", "相邻同种岩石 ≥ %s 块", "Adjacent matching rock ≥ %s");
        addCNEN("gtocore.sampling.cold", "温度 < %s K", "Temperature < %s K");
        addCNEN("gtocore.sampling.hot", "温度 ≥ %s K", "Temperature ≥ %s K");
        addCNEN("gtocore.sampling.lava", "熔岩距离 %s–%s 格", "Lava %s–%s blocks away");
        addCNEN("gtocore.sampling.none", "未找到", "None");
        addCNEN("gtocore.sampling.bauxite", "%2$s 格内铝土矿 ≥ %1$s 块", "Bauxite ≥ %1$s within %2$s blocks");
        addCNEN("gtocore.sampling.scheelite", "%2$s 格内白钨矿 ≥ %1$s 块", "Scheelite ≥ %1$s within %2$s blocks");
        addCNEN("gtocore.sampling.below", "Y < %s", "Y < %s");
        addCNEN("gtocore.sampling.band", "Y %s–%s", "Y %s–%s");
        addCNEN("gtocore.sampling.cover", "埋深 ≥ %s 格", "Depth ≥ %s blocks");
        addCNEN("gtocore.sampling.ready", "可以取样", "Ready to collect");
        addCNEN("gtocore.earth.survey", "用采样管对草方块取样。", "Use a Sample Tube on a Grass Block.");
        addCNEN("gtocore.lunar.survey", "在高地找铝土矿和深板岩，在荒原找低温月沙。", "Seek highland bauxite and deepslate, or cold sand in the wastelands.");
        addCNEN("gtocore.mars.survey", "寻找荒原沙层、河谷白钨矿和极冠低温雪块。", "Look for sand beds, canyon scheelite and cold polar snow.");
        addCNEN("gtocore.io.survey", "在熔岩旁寻找高温的木卫一岩层。", "Look for hot Io Stone near lava.");
        addCNEN("biome.gtocore.pluto_biome", "冥王星", "Pluto");
        addCNEN("biome.gtocore.titan_biome", "土卫六", "Titan");
        addCNEN("biome.gtocore.saturn_ring_biome", "土星环", "Saturn Ring");
        addCNEN("biome.gtocore.solar_surface_biome", "太阳表面", "Solar Surface");
        addCNEN("biome.gtocore.solar_surface_tartarite_biome", "熔火之渊", "Tartarite Blob");
        addCNEN("biome.gtocore.create", "创造", "Create");
        addCNEN("biome.gtocore.void", "虚空", "Void");
        addCNEN("biome.gtocore.flat", "超平坦", "Superflat");
        for (var galaxy : Galaxy.all()) {
            addCNEN(galaxy.getTranslationKey(), galaxy.getCn(), galaxy.getEn());
            if (galaxy == Galaxy.NONE) continue;
            var solarSystem = galaxy.getSolarSystem();
            addCNEN("solar_system." + solarSystem.getNamespace() + "." + solarSystem.getPath(), galaxy.getCn(), galaxy.getEn());
        }
        for (var source : TravelSource.all()) addCNEN(source.getTranslationKey(), source.getCn(), source.getEn());
        for (var body : CelestialBody.all()) {
            if (body.getTranslationKey() != null) addCNEN(body.getTranslationKey(), body.getCn(), body.getEn());
        }
        for (var dim : Dimension.all()) {
            var location = dim.getLocation();
            addCNEN(dim.getKey(), dim.getCn(), dim.getEn());
            addCNEN(location.getPath() + "." + location.getNamespace() + ".name", dim.getCn(), dim.getEn());
            var orbit = dim.hasOrbitDimension() ? dim.getOrbit().location() : null;
            if (orbit != null) addCNEN(orbit.getPath() + "." + orbit.getNamespace() + ".name", dim.getOrbitCn(), dim.getOrbitEn());
            if (dim.getEnvironment() == null || !GTOCore.MOD_ID.equals(location.getNamespace())) continue;
            addCNEN("planet." + location.getNamespace() + "." + location.getPath(), dim.getCn(), dim.getEn());
            if (orbit != null) addCNEN("planet." + orbit.getNamespace() + "." + orbit.getPath(), dim.getOrbitCn(), dim.getOrbitEn());
        }

        addCNEN("gtocore.tooltip.fluid.electrolyte_energy_density", "§d电解液能量密度：§r%s/mB", "§dElectrolyte Energy Density:§r %s/mB");
        addCNEN("gtocore.tooltip.fluid.electrolyte_energy_density.va", "§d相当于：§r%s/mB", "§dEquivalent to§r %s/mB");

        addCNEN("gtocore.lang.power_substation.tooltip.2", "内部必须填满电容，可用空电容填补空隙。", "All internal slots must be filled with capacitors; empty capacitors can be used to fill any gaps.");

        addCNEN("key.ae2.me2in1_wireless_locating_service", "打开ME2合1无线终端", "Open ME2in1 Wireless Terminal");
        addCNEN("key.ae2.requester_wt_menu_locating_service", "打开请求器无线终端", "Open Requester Wireless Terminal");
        addCNEN("key.ae2.wft_menu_locating_service", "打开ME无线设施终端", "Open Wireless Facility Terminal");

        addCNEN("gtocore.player_exp_status.mysterious_boost_potion.success", "你似乎被赋予了某种神秘能力...", "You seem to be granted with some mysterious ability ......");

        addCNEN("gtocore.gui.encoding_desc", "§o[Shift + 左击] 将样板存入背包/清空所有已编码样板", "§o[Shift + Click] insert encoding pattern into player inventory / clear all encoded patterns");

        addCNEN("gtocore.xaero_waypoint_set", "矿脉", "Ore Vein");

        addCNEN("ftbquests.task.gtocore.technode", "科技节点", "Tech Node");
        addCNEN("ftbquests.task.gtocore.technode.structure", "设置科技节点", "Set Tech Node");
        addCNEN("ftbquests.task.gtocore.gtodifficulty", "GTO难度", "GTO Difficulty");
        addCNEN("ftbquests.task.gtocore.gtodifficulty.difficulty", "难度设置（0=通用，1=简单，2=普通，3=专家）", "Difficulty Setting (0=Generic, 1=Easy, 2=Normal, 3=Expert)");
        addCNEN("ftbquests.task.gtocore.mod", "模组加载", "Mod Loaded");
        addCNEN("ftbquests.task.gtocore.mod.modid", "模组ID", "Mod ID");
        addCNEN("ftbquests.task.gtocore.scheduled", "定时任务", "Scheduled Task");
        addCNEN("ftbquests.task.gtocore.scheduled.intervalInSeconds", "时间（以秒为单位）", "Time (in seconds)");
        addCNEN("ftbquests.task.gtocore.scheduled.isInGame", "游戏内时间（设为false则为现实时间）", "In-game time (set to false for real time)");
        addCNEN("ftbquests.task.gtocore.scheduled.refreshInFixedTime", "以固定时间刷新（例如当时间设为180，即每个3分钟时间间隔仅判定一次完成）", "Refresh in fixed time (for example, when the time is set to 180, it is only judged once every fixed 3-minute time interval)");

        addCNEN("affix.apotheosis:ftbu", "连锁", "Chainbound");
        addCNEN("affix.apotheosis:ftbu.suffix", "矿脉爆破", "the Veinseeker");
        addCNEN("affix.apotheosis:bedrock_ore", "勘探", "Prospecting");
        addCNEN("affix.apotheosis:bedrock_ore.suffix", "基岩透视者", "the Bedrock Seer");
        addCNEN("affix.apotheosis:bedrock_fluid_ore", "寻流", "Flowseeking");
        addCNEN("affix.apotheosis:bedrock_fluid_ore.suffix", "石油之眼", "the Oil Penetrator");
        addCNEN("affix.apotheosis:stress", "应力", "Stress");
        addCNEN("affix.apotheosis:stress.suffix", "千钧一发", "the Brinkbreaker");
        addCNEN("affix.apotheosis:kinetic", "动能", "Kinetic");
        addCNEN("affix.apotheosis:kinetic.suffix", "势如破竹", "the Momentum Master");

        addCNEN("gtocore.bar.distillation.1", "产出，消耗水", "Output , Consumption water");
        addCNEN("gtocore.bar.heat", "温度", "Heat");
        addCNEN("gtocore.bar.occupancy", "占用率", "Occupancy");

        addCNEN("gtocore.player.organ.you_wing_is_broken", "你的翅膀已损坏", "Your wing is broken");

        addCNEN("gtocore.satellite_control_center.emi.launch_satellite", "发射卫星", "Launch Satellite");

        addCNEN("effect.gtocore.mysterious_boost", "机械之神附身", "Possession of the Machine God");
        addCNEN("gtocore.death.attack.turbulence_of_another_star", "%s死于异星乱流，%s级别的星球需要%s器官改造", "%s died in the turbulence of another star, and a planet of %s level requires %s organ modification");

        addCNEN("gtocore.not_safe", "现在不安全", "It's not safe now");

        addCNEN("gtocore.ae.appeng.crafting.cycle_error.main", "检测到循环依赖，自动合成无法进行", "Cyclic dependency detected, automatic crafting cannot proceed");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.count", "\n发现 %s 个环:", "\nFound %s cycles:");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.more_cycles", "\n    ... 还有 %s 个环未显示", "\n    ... and %s more cycles not shown");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.cycle_number", "\n    环 %s：", "\n    Cycle %s:");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.indent", "\n          ", "\n          ");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.footer", "\n\n请处理所有循环依赖后才可以进行自动合成", "\n\nPlease resolve all cyclic dependencies before automatic crafting");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.click_instruction", "\n点击物品ID可复制到剪贴板", "\nClick on item ID to copy to clipboard");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.item_prefix", "- ", "- ");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.bracket_open", " (", " (");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.bracket_close", ")", ")");
        addCNEN("gtocore.ae.appeng.crafting.cycle_error.click_to_copy", "点击复制: %s", "Click to copy: %s");
        addCNEN("gtocore.ae.appeng.crafting.show_molecular_assembler_only", "只显示合成样板", "Show crafting pattern only");
        addCNEN("gtocore.ae.appeng.crafting.show_molecular_assembler_expect", "不显示合成样板", "Expect crafting pattern");
        addCNEN("gtocore.ae.appeng.crafting.show_molecular_assembler_all", "默认", "Default");
        addCNEN("gtocore.ae.appeng.me2in1.shift_transfer_to", "Shift + 左键将样板转移到", "Shift + Left Click to transfer pattern to");
        addCNEN("gtocore.ae.appeng.me2in1.shift_transfer_to.inventory_or_buffer", "背包或缓冲区", "Inventory or buffer");
        addCNEN("gtocore.ae.appeng.me2in1.shift_transfer_to.accessor", "当前页面中空白的样板管理终端", "Blank slots on the current page of the Pattern Terminal");
        addCNEN("gtocore.ae.appeng.me2in1.encode_to.accessor.title", "编码到样板管理终端", "Encode to Pattern Terminal");
        addCNEN("gtocore.ae.appeng.me2in1.encode_to.accessor", "直接编码到当前页面中的空白部分", "Encode directly to the blank slots on the current page of terminal");
        addCNEN("gtocore.ae.appeng.me2in1.draggable_mark.tooltip", "按住并拖动以调整该面板位置", "Hold and drag to adjust the position of this panel");
        addCNEN("gtocore.ae.appeng.me2in1.draggable_mark.tooltip.1", "拖动到屏幕顶部以自动隐藏", "Drag to the top of the screen to auto-hide");
        addCNEN("gtocore.ae.appeng.me2in1.material_slot", "材料槽", "Material Slot");
        addCNEN("gtocore.ae.appeng.me2in1.material_slot.1", "将带有材料类型的物品（如xx板，xx杆等）放入此槽位", "Place items with materials (such as xx plate, xx rod, etc.) in this slot");
        addCNEN("gtocore.ae.appeng.me2in1.material_slot.2", "编码时将自动应用材料类型到可替换的物品上", "The material type will be automatically applied to replaceable items when encoding");
        addCNEN("gtocore.ae.appeng.me2in1.auto_encode_rename_pattern", "自动编码重命名样板", "Auto Encode Renaming Pattern");
        addCNEN("gtocore.ae.appeng.me2in1.auto_encode_rename_pattern.1", "启用后，所有重命名后的物品将额外编码一份样板，数量与原样板中设置的一致。", "When enabled, all renamed items will encode an additional pattern, with the same quantity as set in the original pattern.");
        addCNEN("gtocore.ae.appeng.me2in1.emi.catalyst", "编码默认不填充催化剂", "Catalysts are skipped by default");
        addCNEN("gtocore.ae.appeng.me2in1.emi.catalyst.fill", "Shift + 左击：将催化剂填充至样板", "Shift + Click: Fill catalysts into the pattern");
        addCNEN("gtocore.ae.appeng.me2in1.emi.catalyst.virtual", "Ctrl + 左击：将催化剂编码为虚拟成分", "Ctrl + Click: Encode catalysts as virtual ingredients");
        addCNEN("gtocore.ae.appeng.me2in1.emi.no_merge", "Alt + 左击：配方中相同的物品不合并，每项各占一个槽位", "Alt + Click: Do not merge identical items, each recipe entry takes its own slot");
        addCNEN("gtocore.ae.appeng.me2in1.emi.gt_batch_encode", "Alt + 左击：批量编码，试图替换的材料用黄色标记", "Batch encoding is available while holding Alt, materials to be replaced are marked in yellow");
        addCNEN("gtocore.ae.appeng.me2in1.emi.gt_batch_encode.1", "替换失败的材料（如该材料不存在这种物品）将在编码时保持原样板的状态", "Materials that fail to replace (e.g., the material does not exist for this item) will retain the original state of the pattern during encoding");
        addCNEN("gtocore.ae.appeng.me2in1.save_default_rename_pattern", "保存默认重命名样板，将可以在自动填充时使用！", "Save the default renaming pattern, which can be used for auto-filling!");
        addCNEN("gtocore.ae.appeng.me2in1.auto_search", "使用EMI填充配方时，", "When using EMI to fill recipes,");
        addCNEN("gtocore.ae.appeng.me2in1.auto_search.on", "自动填充配方的目录名称到样板搜索栏中", "automatically fills the directory name of the recipe into the pattern search bar");
        addCNEN("gtocore.ae.appeng.me2in1.auto_search.off", "不自动在样板终端中搜索", "does not automatically search in the pattern terminal");
        addCNEN("gtocore.ae.appeng.me2in1.auto_search.config", "中键点击以配置自定义目录名称搜索映射", "Middle-click to configure custom directory name search mapping");
        addCNEN("gtocore.ae.appeng.me2in1.vanilla_craft_station", "分子装配", "Molecular Assembl");
        addCNEN("gtocore.ae.appeng.pattern_content_access_terminal", "样板内容管理终端", "Pattern Content Access Terminal");
        addCNEN("gtocore.ae.appeng.me2in1.wireless", "无线2合1终端", "Wireless 2-in-1 Terminal");
        addCNEN("gtocore.ae.appeng.me2in1", "ME2合1终端", "ME 2-in-1 Terminal");
        addCNEN("gtocore.ae.appeng.me2in1.search_in", "按样板输入搜索。", "Search by pattern input.");
        addCNEN("gtocore.ae.appeng.me2in1.search_out", "按样板输出搜索。", "Search by pattern output.");
        addCNEN("gtocore.ae.appeng.me2in1.search_provider", "按样板供应器名称搜索。", "Search by pattern provider name.");
        addCNEN("gtocore.ae.appeng.me2in1.collapse_or_expand_toolbar", "折叠/展开 工具栏", "Collapse/Expand Toolbar");
        addCNEN("gtocore.ae.appeng.me2in1.collapse_or_expand_toolbar.desc", "折叠或展开显示元件与网络工具槽", "Collapse or expand the display components and network tool slots");
        addCNEN("gtocore.ae.appeng.me2in1.reset_panel_position", "重置面板位置", "Reset Panel Position");
        addCNEN("gtocore.ae.appeng.me2in1.reset_panel_position.1", "重置所有面板位置到默认位置", "Reset all panel positions to default");
        addCNEN("gtocore.ae.appeng.me2in1.quick_remove_pattern", "点击移除以此为主产物的处理样板至缓冲槽", "Click to remove patterns with this main product to the buffer slot");
        addCNEN("gtocore.ae.appeng.me2in1.quick_remove_pattern.1", "shift + 点击以额外移除其合成树中不参与其他样板的处理样板", "Shift + Click to additionally remove patterns in its crafting tree that are not involved in other patterns");
        addCNEN("gtocore.ae.appeng.me2in1.quantum_bridge", "安装纠缠奇点", "Install Quantum Entangled Singularity");
        addCNEN("gtocore.ae.appeng.me2in1.quantum_bridge.info", "该终端已内置量子环，无需额外插件即可实现远程访问ME网络", "This terminal has a built-in quantum ring, allowing remote access to the ME network without additional plugins");
        addCNEN("gtocore.ae.appeng.me2in1.add_mapping", "添加配方搜索映射", "Add Recipe Search Mapping");
        addCNEN("gtocore.ae.appeng.me2in1.add_mapping.desc", "单击打开EMI中的配方，然后点击想要自定义映射的目录中配方的\"+\"按钮以添加映射。自定义的配方映射保存于config/me2in1category.json中。", "Click to open the recipe in EMI, then click the \"+\" button of the recipe in the directory you want to customize the mapping for to add the mapping. The custom recipe mappings are saved in config/me2in1category.json.");
        addCNEN("gtocore.ae.appeng.me2in1.config_mapping", "配置配方搜索映射", "Configure Recipe Search Mapping");
        addCNEN("gtocore.ae.appeng.me2in1.panel.bufferPanel", "样板缓存面板", "Pattern Output Panel");
        addCNEN("gtocore.ae.appeng.me2in1.panel.mePanel", "ME存储面板", "ME Storage Panel");
        addCNEN("gtocore.ae.appeng.me2in1.panel.exPatternTerminalPanel", "样板管理面板", "Pattern Access Panel");
        addCNEN("gtocore.ae.appeng.me2in1.panel.encodingModePanel", "编码面板", "Encoding Panel");
        addCNEN("gtocore.ae.appeng.craft.add_missing_to_emi", "收藏缺失", "Bookmark Missing");
        addCNEN("gtocore.ae.appeng.craft.add_missing_to_emi.desc", "将缺失的物品添加到EMI书签页", "Add missing items to EMI bookmark page");
        addCNEN("gtocore.ae.appeng.craft.missing_start", "缺失合成", "Missing Crafting");
        addCNEN("gtocore.ae.appeng.craft.missing_start.desc", "在材料不足的情况下仍然开始合成，缺失的原料将被等待", "Start crafting even when materials are insufficient, missing ingredients will be waited for");
        addCNEN("gtocore.ae.appeng.craft.used_percent", "已使用 %s%%", "Used %s%%");
        addCNEN("gtocore.ae.appeng.fetching_items", "取得信息中...", "Fetching items...");
        addCNEN("gtocore.ae.appeng.me_storage_amount", "ME网络存储数量", "ME Network Stored Amount");
        addCNEN("gtocore.ae.appeng.pick_craft.all_right", "已启动合成！", "Crafting started!");
        addCNEN("gtocore.ae.appeng.pick_craft.error.1", "计算合成路径时发生错误。", "An error occurred while calculating the crafting path.");
        addCNEN("gtocore.ae.appeng.pick_craft.error.2", "没有足够的材料/CPU来合成所需物品。", "Insufficient materials/No available CPU to craft the desired item.");
        addCNEN("gtocore.ae.appeng.pick_craft.error.3", "创建的任务数已达上限。", "The number of created tasks has reached the limit.");
        addCNEN("gtocore.ae.appeng.highlight_button.try_open_ui", "右键以试图打开其界面", "R-click to try to open its UI");
        addCNEN("gtocore.ae.appeng.craft.pause_job", "暂停", "Pause");
        addCNEN("gtocore.ae.appeng.craft.resume_job", "继续", "Resume");
        addCNEN("gtocore.ae.appeng.craft.pause_job.desc", "暂停正在进行中的发配；已推送的样板不会被撤回", "Pause the ongoing crafting; pushed patterns will not be withdrawn");
        addCNEN("gtocore.ae.appeng.craft.resume_job.desc", "继续已暂停的发配", "Resume the paused crafting");
        addCNEN("gtocore.ae.appeng.craft.temp_order", "中键点击以创建临时合成订单，下单一份该配方的原材料", "Middle-click: order one set of materials for this recipe");
        addCNEN("gtocore.ae.appeng.craft.highlight_pending_provider", "Shift + 左键：在世界中高亮其所在样板供应器", "Shift + Left-Click: Highlight pattern provider in the world");
        addCNEN("gtocore.ae.appeng.craft.encode_send", "§a§o[右键点击] 编码并发送样板§r", "§a§o[Right Click] Encode and send pattern§r");
        addCNEN("gtocore.ae.appeng.craft.encode_send.desc", "点击将样板发送至该目的地", "Click to send the pattern to this destination");
        addCNEN("gtocore.ae.appeng.craft.encode_send.ready", "可发送", "Ready");
        addCNEN("gtocore.ae.appeng.craft.encode_send.full", "已满", "Full");
        addCNEN("gtocore.ae.appeng.craft.encode_send.full.desc", "该目的地样板槽已满", "This destination has no empty pattern slot");
        addCNEN("gtocore.ae.appeng.craft.encode_send.same_pattern", "已有相同样板", "Already has the same pattern");
        addCNEN("gtocore.ae.appeng.craft.encode_send.same_pattern.short", "已有样板", "Already present");
        addCNEN("gtocore.ae.appeng.craft.encode_send.title", "发送样板至", "Send Pattern To");
        addCNEN("gtocore.ae.appeng.craft.encode_send.destinations", "%s / %s 个目的地", "%s / %s destinations");
        addCNEN("gtocore.ae.appeng.craft.encode_send.empty", "没有可用的目的地", "No destinations available");
        addCNEN("gtocore.ae.appeng.craft.encode_send.no_results", "没有匹配的目的地", "No matching destinations");
        addCNEN("gtocore.ae.appeng.craft.encode_send.no_results.hint", "试试其他名称或开启产物匹配", "Try another name or match outputs");
        addCNEN("gtocore.ae.appeng.craft.encode_send.loading", "正在加载样板产物…", "Loading pattern outputs…");
        addCNEN("gtocore.ae.appeng.craft.encode_send.close", "关闭", "Close");
        addCNEN("gtocore.ae.appeng.craft.encode_send.search", "搜索名称或样板产物", "Name or pattern output");
        addCNEN("gtocore.ae.appeng.craft.encode_send.search.desc", "搜索供应器或机器名称", "Search provider or machine names");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match", "产物匹配：", "Output match: ");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_provider", "供应器名称匹配", "Provider name match");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_provider.short", "供应器", "Provider");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_provider.desc", "样板供应器改过的名称与搜索词匹配", "The provider's custom name matches the search");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_machine", "机器名称匹配", "Machine name match");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_machine.short", "机器", "Machine");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_machine.desc", "对接机器的名称与搜索词匹配", "The connected machine's name matches the search");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_outputs.on", "匹配产物：开", "Match outputs: On");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_outputs.off", "匹配产物：关", "Match outputs: Off");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_outputs.short", "产物", "Outputs");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match_outputs.desc", "同时搜索已有样板的产物", "Also search existing pattern outputs");
        addCNEN("gtocore.ae.appeng.craft.encode_send.search.clear", "清除搜索", "Clear search");
        addCNEN("gtocore.ae.appeng.craft.encode_send.search.names", "搜索供应器或机器名称", "Provider or machine name");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match.desc", "以下是该目的地已有样板中与搜索词匹配的产物：", "Outputs of patterns already in this destination that match the search:");
        addCNEN("gtocore.ae.appeng.craft.encode_send.match.more", "……以及另外 %s 项", "...and %s more");
        addCNEN("gtocore.ae.appeng.craft.encode_send.resize", "拖动以调整面板大小", "Drag to resize the panel");
        addCNEN("gtocore.ae.appeng.wft.wireless", "无线设施管理终端", "Wireless Facility Management Terminal");
        addCNEN("gtocore.ae.appeng.wrt.wireless", "无线请求器终端", "Wireless Requester Terminal");

        addCNEN("gtocore.travel.missing_block", "[未设置方块]", "[No block set]");

        addCNEN("ftbultimine.shape.area", "不定形 (不连续)", "Shapeless (Area)");

        addCNEN("gtocore.source", "结构来源：%s", "Structure From: %s");

        addCNEN("gtocore.multiblock.invalid.message", "多方块%s位于(%s)未成型！运行 /" + GTOCore.MOD_ID + "c multiblock on 查看详情。", "Multiblock %s at (%s) is not formed! Run /" + GTOCore.MOD_ID + "c multiblock on for details.");

        addCNEN("gtocore.celestial_condenser.solaris", "曦煌：%s", "Solaris: %s");
        addCNEN("gtocore.celestial_condenser.lunara", "胧华：%s", "Lunara: %s");
        addCNEN("gtocore.celestial_condenser.voidflux", "虚湮：%s", "Voidflux: %s");
        addCNEN("gtocore.celestial_condenser.stellarm", "星髓：%s", "Stellarm: %s");
        addCNEN("gtocore.celestial_condenser.any", "任意：%s", "Any: %s");

        addCNEN("gtocore.elemental_resonance.0", "共鸣消耗: %s/%st", "Resonance consumption: %s/%st");
        addCNEN("gtocore.elemental_resonance.1", "共鸣消耗: %s×%s/%st", "Resonance consumption: %s×%s/%st");

        addCNEN("tooltip.gtocore.hold_for_more", "按住 %s 显示更多信息。", "Hold %s for more info.");

        addCNEN("gtocore.pattern.recipe", "样板配方已识别", "Pattern recipe recognized");
        addCNEN("gtocore.pattern.type", "机器模式：%s", "Machine recipe type:%s");
        addCNEN("gtocore.pattern.machine", "机器：%s", "Machine: %s");
        addCNEN("gtocore.pattern.voltage", "电压：%s · %s", "Voltage: %s · %s");

        // 配方信息按钮翻译
        addCNEN("gtocore.pattern.recipeInfoButton.title.enabled", "配方信息已启用", "Recipe Info Recording");
        addCNEN("gtocore.pattern.recipeInfoButton.title.disabled", "配方信息已禁用", "Recipe Info Not Recorded");
        addCNEN("gtocore.pattern.recipeInfoButton.clickToEnable", "点击启用配方信息写入", "Click to start recording recipe info");
        addCNEN("gtocore.pattern.recipeInfoButton.clickToDisable", "点击禁用配方信息写入", "Click to stop recording recipe info");
        addCNEN("gtocore.pattern.recipeInfoButton.clickToClear", "点击清除已记录的配方信息", "Click to clear recorded recipe info");

        addCNEN("gtocore.recipe.recycler.random_output", "随机物品", "Random Item");
        addCNEN("gtocore.recipe.coil.uruium", "超级热熔", "Uruium");
        addCNEN("gtocore.recipe.require_research_data", "需在数据访问仓中放入[%s]对应的配方数据载体", "Requires the recipe data carrier from [%s] in a Data Access Hatch");
        addCNEN("gtocore.recipe.require_technode", "可通过科技节点[%s]解锁", "Unlockable through [%s]");
        addCNEN("gtocore.machine.spacestation.research_locked_hatches", "解锁[%2$s]前，请拆除%1$s。使用普通能源仓供电。", "Remove %1$s to run before researching %2$s. Use a standard Energy Input Hatch.");
        addCNEN("gtocore.recipe.data_form_density_testing.density", "数据密度容量: %s字节", "Data Density Capacity: %s bytes");

        addCNEN("gtocore.emi.search_text", "已保存的搜索: %s", "Saved Search: %s");
        addCNEN("gtocore.emi.search_text.how_to_use", "将它拖拽至文本框以快速填入搜索栏", "Drag it to the text box to quickly fill in the search bar");
        addCNEN("gtocore.emi.insert_item_into_ae", "§a将光标上的物品置入已有的ME网络中§r", "Insert the item on the cursor into the existing ME network");

        addCNEN("gtocore.gem.royalty.ore_byproduct", "挖掘矿石时有 %s%% 的概率掉落副产物。", "Mining ore has a %s%% chance to drop one of its processing byproducts instead.");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.title", "源初重构仪拆解模式", "Reconstructor Disassembly");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.note_1", "主物品可替换为任意同类物品", "Main inputs can be replaced by any matching item type");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.note_2", "输出包含书/布/宝石时需输入对应的额外物品", "When outputs include books/canvases/gems, input the matching extra item");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.note_3", "输入装备会被消耗，附魔书和铭刻之布会返回普通书/布", "Equipment inputs are consumed; enchanted books and affix canvases return normal books/canvases");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.input_group", "输入", "Input");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.output_group", "输出", "Output");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.circuit", "电路", "Circuit");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.input", "主物品", "Main");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.extra", "额外物品", "Extra");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.enchantment", "附魔", "Enchant.");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.affix", "刻印", "Affix");
        addCNEN("gtocore.emi.primordial_reconstructor.disassembly.gem", "宝石", "Gem");
        addCNEN("gtocore.emi.tagprefix.tooltip", "材料标签类型", "Material Tag Prefix");
        addCNEN("gtocore.emi.tagprefix.tooltip.1", "在编码样板时将它们拖入终端，可以制作通配符样板", "When encoding patterns, drag them into the terminal to create wildcard patterns.");
        addCNEN("gtocore.emi.tagprefix.tooltip.2", "在通配符样板总成中，将自动匹配所有符合标签的物品或流体", "In wildcard pattern assemblies, all items or fluids that match the tag will be automatically matched.");
        addCNEN("gtocore.tooltip.space_resource.type.mining", "太空采矿", "Space Mining");
        addCNEN("gtocore.tooltip.space_resource.type.drilling", "太空钻井", "Space Drilling");
        addCNEN("gtocore.tooltip.space_resource.type.debris", "太空浮游物质收集", "Space Debris Collection");
        addCNEN("gtocore.tooltip.space_resource.type.planetary_gas", "行星气体抽取", "Planetary Gas Extraction");
        addCNEN("gtocore.tooltip.space_resource.type.void_gas", "虚空集气", "Void Gas Collection");
        addCNEN("gtocore.tooltip.space_resource.hold_ctrl", "按 CTRL 查看%s", "Hold CTRL for %s");
        addCNEN("gtocore.tooltip.space_resource.title", "%s：", "%s:");
        addCNEN("gtocore.tooltip.space_resource.title_secondary", "其原矿可通过%s获得：", "Its ore can be obtained via %s:");
        addCNEN("gtocore.tooltip.space_resource.drone", " · %s 及以上 + 电路 [%s]", " · %s or higher + Circuit [%s]");
        addCNEN("gtocore.tooltip.space_resource.circuit", " · 电路 [%s]", " · Circuit [%s]");
        addCNEN("gtocore.tooltip.space_resource.no_circuit", " · 无需电路", " · No circuit needed");
        addCNEN("gtocore.tooltip.space_resource.fuel", "     燃料：%s", "     Fuel: %s");
        addCNEN("gtocore.tooltip.space_resource.galaxy", "     星系：%s", "     Galaxy: %s");
        addCNEN("gtocore.tooltip.space_resource.dimension", "     维度：%s", "     Dimension: %s");
        addCNEN("gtocore.tooltip.space_resource.chance", "     产出概率：%s%%", "     Output Chance: %s%%");
        addCNEN("gtocore.tooltip.space_resource.chance_boost", "     产出概率：%s%%（每次超频提高%s个百分点）", "     Output Chance: %s%% (+%s%% per overclock)");

        addCNEN("gtocore.emi.space_elevator.min_drone_tier", "最低无人机等级: %s", "Minimum Drone Tier: %s");
        addCNEN("gtocore.emi.space_elevator.next_drone", "查看下一级无人机配方", "View next tier drone recipe");
        addCNEN("gtocore.emi.space_elevator.prev_drone", "查看上一级无人机配方", "View previous tier drone recipe");
        addCNEN("gtocore.emi.space_elevator.next_fuel", "查看下一级燃料配方", "View next tier fuel recipe");
        addCNEN("gtocore.emi.space_elevator.prev_fuel", "查看上一级燃料配方", "View previous tier fuel recipe");
        addCNEN("gtocore.emi.space_elevator.wheel_drone", "滚轮切换无人机等级（%s/%s）", "Scroll to switch drone tier (%s/%s)");
        addCNEN("gtocore.emi.space_elevator.wheel_fuel", "滚轮切换燃料（%s/%s）", "Scroll to switch fuel (%s/%s)");

        addCNEN("emi.category.gtocore.alfheim_entry_requirements", "亚尔夫海姆准入条件", "Alfheim Access Requirements");
        addCNEN("gtocore.entry_alfheim.0.c", "§a你已完全满足进入亚尔夫海姆的条件", "§aYou have fully met the requirements to enter Alfheim");
        addCNEN("gtocore.entry_alfheim.1", "你需要饮下诗之蜜酒", "You must drink Kvasir’s Mead");
        addCNEN("gtocore.entry_alfheim.1.c", "§a你已饮下诗之蜜酒", "§aYou have drunk Kvasir’s Mead");
        addCNEN("gtocore.entry_alfheim.2", "你需要携带十二遗物", "You must bear the Twelve Relics");
        addCNEN("gtocore.entry_alfheim.2.c", "§a你已携带了这件遗物", "§aYou bear this relic");
        addCNEN("gtocore.entry_alfheim.3",
                "夫迷雾蔽境，亚尔夫海姆启门之期将至。新章既降，唯饮诗泉之醴、聚十二古器者，可涉此秘域。凡欲绕法偷渡之徒，皆不为乾坤所容——寰宇律令自临，未符契而擅闯者，神魂俱殒。",
                "The mists enshroud the realm, and the hour of Alfheim’s gate-opening draws nigh. A new chapter unfolds—only those who quaff the mead of the Kvasir’s Mead and gather the Twelve Ancient Relics may tread this secret domain. All who seek to trespass by craft or ruse shall not be borne by heaven and earth. For the Law of the Cosmos descends: whosoever dares to breach these halls without the sacred covenant shall perish, body and soul alike.");
        addCNEN("message.mythicbotany.alfheim_overworld_only", "§c你只能在主世界进入亚尔夫海姆！", "§cYou can only enter Alfheim in the Overworld!");

        addCNEN("spatial_storage.ae2.name", "封闭空间", "Spatial Storage");

        addCNEN("tag.fluid.gtocore.purify_water", "净化水", "Purify Water");
        addCNEN("tag.item.gtocore.enchantment_essence", "附魔精粹", "Enchantment Essence");
        addCNEN("tag.item.gtocore.affix_essence", "刻印精粹", "Affix Essence");

        addCNEN("gtocore.message.otherside_pass_required", "你感受到来自幽冥的隔绝感...", "You feel a sense of isolation from the Other Side...");
        addCNEN("gtocore.message.otherside_pass_required.1", "似乎需要伪装成幽冥中最强大的生物之一，才能通过这里。", "It seems you need to disguise yourself as one of the most powerful beings in the Other Side to pass through here.");
        addCNEN("key.gtocore.hud_interact", "GTO HUD操作模式", "GTO HUD Interaction Mode");
        addCNEN("key.gtocore.hud_layout", "GTO HUD设置", "GTO HUD Settings");
    }

    public static void enInitialize(LanguageProvider provider) {
        init();
        MachineLang.init();
        MonitorLang.init();
        ImplantLang.init();
        BlockLang.init();
        ItemLang.init();
        LANGS.forEach((k, v) -> {
            if (v.en() == null) return;
            provider.add(k, v.en());
        });
    }

    public static void cnInitialize(SimplifiedChineseLanguageProvider provider) {
        LANGS.forEach((k, v) -> {
            if (v.cn() == null) return;
            provider.add(k, v.cn());
        });
    }

    public static void twInitialize(TraditionalChineseLanguageProvider provider) {
        for (var l : ExtendedLangs.values()) {
            provider.add(l.getTranslationKey(), ChineseConverter.convert(l.getChineseText()));
        }
        LANGS.forEach((k, v) -> {
            if (v.cn() == null) return;
            provider.add(k, ChineseConverter.convert(v.cn()));
        });
    }
}
