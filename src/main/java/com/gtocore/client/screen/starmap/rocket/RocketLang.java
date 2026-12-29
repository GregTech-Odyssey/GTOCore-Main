package com.gtocore.client.screen.starmap.rocket;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import net.minecraft.network.chat.Component;

@DataGeneratorScanned
public final class RocketLang {

    @RegisterLanguage(cn = "T%s", en = "T%s")
    public static final String TIER_VALUE = "gtocore.starmap.tier_value";
    @RegisterLanguage(cn = "未乘坐火箭", en = "Not in a rocket")
    public static final Component NO_ROCKET = Component.translatable("gtocore.starmap.no_rocket");
    @RegisterLanguage(cn = "可前往 %s / %s", en = "%s / %s reachable")
    public static final String REACHABLE = "gtocore.starmap.reachable";
    @RegisterLanguage(cn = "当前位置", en = "You are here")
    public static final Component CURRENT = Component.translatable("gtocore.starmap.current");
    @RegisterLanguage(cn = "已解锁", en = "Unlocked")
    public static final Component UNLOCKED = Component.translatable("gtocore.starmap.unlocked");
    @RegisterLanguage(cn = "先用行星扫描卫星获取星球数据。", en = "Use a Planet Scan Satellite to gather data first.")
    public static final Component LOCKED = Component.translatable("gtocore.starmap.locked");
    @RegisterLanguage(cn = "点击查看详情", en = "Click for details")
    public static final Component CLICK_FOR_DETAILS = Component.translatable("gtocore.starmap.click_for_details");
    @RegisterLanguage(cn = "宇宙", en = "Universe")
    public static final Component UNIVERSE = Component.translatable("gtocore.starmap.universe");
    @RegisterLanguage(cn = "银河系", en = "Milky Way")
    public static final Component GALAXY = Component.translatable("gtocore.starmap.galaxy");
    @RegisterLanguage(cn = "左键拖动旋转，右键拖动平移，滚轮缩放", en = "Left-drag to orbit, right-drag to pan, scroll to zoom")
    public static final Component ORBIT = Component.translatable("gtocore.starmap.orbit");
    @RegisterLanguage(cn = "点击恒星进入星系，点击星球查看详情", en = "Click a star to enter its system or a planet for details")
    public static final Component HELP = Component.translatable("gtocore.starmap.help");
    @RegisterLanguage(cn = "前往", en = "Travel")
    public static final Component LAND = Component.translatable("gtocore.starmap.land");
    @RegisterLanguage(cn = "空间站", en = "Space Stations")
    public static final Component STATIONS = Component.translatable("gtocore.starmap.stations");
    @RegisterLanguage(cn = "该星球轨道上暂无空间站", en = "No space station in this orbit")
    public static final Component NO_STATION = Component.translatable("gtocore.starmap.no_station");
    @RegisterLanguage(cn = "建造空间站", en = "Build Space Station")
    public static final Component CONSTRUCT = Component.translatable("gtocore.starmap.construct");
    @RegisterLanguage(cn = "材料不足或该位置已有空间站", en = "Missing materials, or a station already occupies this spot")
    public static final Component CONSTRUCT_UNAVAILABLE = Component.translatable("gtocore.starmap.construct_unavailable");
    @RegisterLanguage(cn = "未解锁", en = "Locked")
    public static final Component LOCKED_SHORT = Component.translatable("gtocore.starmap.locked_short");
    @RegisterLanguage(cn = "所需火箭", en = "Rocket needed")
    public static final Component LABEL_TIER = Component.translatable("gtocore.starmap.label.tier");
    @RegisterLanguage(cn = "重力", en = "Gravity")
    public static final Component LABEL_GRAVITY = Component.translatable("gtocore.starmap.label.gravity");
    @RegisterLanguage(cn = "大气", en = "Atmosphere")
    public static final Component LABEL_ATMOSPHERE = Component.translatable("gtocore.starmap.label.atmosphere");
    @RegisterLanguage(cn = "温度", en = "Temperature")
    public static final Component LABEL_TEMPERATURE = Component.translatable("gtocore.starmap.label.temperature");
    @RegisterLanguage(cn = "太阳能", en = "Solar power")
    public static final Component LABEL_SOLAR = Component.translatable("gtocore.starmap.label.solar");
    @RegisterLanguage(cn = "地表群系", en = "Surface biome")
    public static final Component LABEL_SURFACE = Component.translatable("gtocore.starmap.label.surface");
    @RegisterLanguage(cn = "%s行星", en = "Planet in the %s")
    public static final String PLANET_IN = "gtocore.starmap.planet_in";
    @RegisterLanguage(cn = "发射的戴森球总数", en = "Total Dyson spheres launched")
    public static final Component LABEL_DYSON_LAUNCHED = Component.translatable("gtocore.starmap.label.dyson_launched");
    @RegisterLanguage(cn = "%s/%s（%s%%）", en = "%s/%s (%s%%)")
    public static final String DYSON_LAUNCHED_VALUE = "gtocore.starmap.dyson_launched_value";
    @RegisterLanguage(cn = "%s m/s²", en = "%s m/s²")
    public static final String GRAVITY_VALUE = "gtocore.starmap.gravity_value";
    @RegisterLanguage(cn = "%s ℃", en = "%s °C")
    public static final String TEMPERATURE_VALUE = "gtocore.starmap.temperature_value";
    @RegisterLanguage(cn = "可呼吸", en = "Breathable")
    public static final Component BREATHABLE = Component.translatable("gtocore.starmap.breathable");
    @RegisterLanguage(cn = "无氧", en = "No oxygen")
    public static final Component NO_OXYGEN = Component.translatable("gtocore.starmap.no_oxygen");
    @RegisterLanguage(cn = "%s的卫星", en = "Moon of %s")
    public static final String SATELLITE_OF = "gtocore.starmap.satellite_of";
    @RegisterLanguage(cn = "不可前往，可前往它的卫星", en = "Cannot land here; its moons can be visited")
    public static final Component MOONS_ONLY = Component.translatable("gtocore.starmap.moons_only");
    @RegisterLanguage(cn = "WASD 或方向键平移地图，按住 Shift 加速", en = "WASD or arrow keys pan the map; hold Shift to go faster")
    public static final Component HELP_KEYS = Component.translatable("gtocore.starmap.help_keys");
    @RegisterLanguage(cn = "需要 T%s 火箭", en = "Needs a T%s rocket")
    public static final String REQUIRED_ROCKET = "gtocore.starmap.required_rocket";
    @RegisterLanguage(cn = "当前使用 T%s 火箭", en = "You have a T%s rocket.")
    public static final String CURRENT_ROCKET = "gtocore.starmap.current_rocket";
    @RegisterLanguage(cn = "当前火箭", en = "Your rocket")
    public static final Component LABEL_CURRENT_ROCKET = Component.translatable("gtocore.starmap.label.current_rocket");
    @RegisterLanguage(cn = "火箭等级不够，换更高阶的火箭才能前往", en = "Your rocket tier is too low for this destination")
    public static final Component ROCKET_TOO_LOW = Component.translatable("gtocore.starmap.rocket_too_low");

    @RegisterLanguage(cn = "异界维度", en = "Other Realms")
    public static final Component REALMS = Component.translatable("gtocore.starmap.realms");
    @RegisterLanguage(cn = "收藏夹", en = "Favorites")
    public static final Component FAVORITES = Component.translatable("gtocore.starmap.favorites");
    @RegisterLanguage(cn = "全部目的地", en = "All destinations")
    public static final Component DESTINATIONS = Component.translatable("gtocore.starmap.destinations");
    @RegisterLanguage(cn = "加入收藏", en = "Add to favorites")
    public static final Component ADD_FAVORITE = Component.translatable("gtocore.starmap.add_favorite");
    @RegisterLanguage(cn = "取消收藏", en = "Remove from favorites")
    public static final Component REMOVE_FAVORITE = Component.translatable("gtocore.starmap.remove_favorite");
    @RegisterLanguage(cn = "点击地球返回太阳系", en = "Click Earth to return to the Solar System")
    public static final Component RETURN_TO_SOL = Component.translatable("gtocore.starmap.return_to_sol");
    @RegisterLanguage(cn = "实例 %s", en = "Instance %s")
    public static final String INSTANCE = "gtocore.starmap.instance";
    @RegisterLanguage(cn = "无法乘火箭前往", en = "Cannot be reached by rocket")
    public static final Component NOT_TRAVELABLE = Component.translatable("gtocore.starmap.not_travelable");
    @RegisterLanguage(cn = "%s K", en = "%s K")
    public static final String KELVIN_VALUE = "gtocore.starmap.kelvin_value";

    private RocketLang() {}
}
