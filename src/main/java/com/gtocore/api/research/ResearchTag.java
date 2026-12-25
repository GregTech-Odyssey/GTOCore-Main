package com.gtocore.api.research;

import com.gtolib.GTOCore;
import com.gtolib.api.lang.CNEN;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

import appeng.api.identity.IdentityKey;

import com.gto.datasynclib.datastream.codec.ValueCodec;
import com.gto.datasynclib.util.Registry;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import lombok.Getter;

import java.util.Map;

@Getter
public final class ResearchTag extends IdentityKey {

    private final String name;
    private final String translationKey;
    private final ResourceLocation icon;
    private final int color;
    private final long bytePerPoint;

    public static final Map<String, CNEN> LNAG = GTCEu.isDataGen() ? new O2OOpenCacheHashMap<>() : null;
    /**
     * DataSyncLib 注册器：注册的全部 ResearchTag 以 name 为 key。freeze 后按 name 排序分配稳定整数 id，
     * 供网络流用紧凑 id 编解码（registry.streamCodec()）；持久化走 name key（registry.valueCodec()）。
     */
    public static final Registry<String, ResearchTag> TAGS = createRegistry();

    private static Registry<String, ResearchTag> createRegistry() {
        var registry = new Registry<String, ResearchTag>("research_tag", ValueCodec.STRING, t -> t.name);
        registry.unfreeze();
        return registry;
    }

    private ResearchTag(String name, String cn, String en, long bytePerPoint, int color) {
        this.name = name;
        this.translationKey = "gtocore.research.tag." + name;
        this.icon = GTOCore.id("textures/gui/researchtags/" + name + ".png");
        this.bytePerPoint = bytePerPoint;
        this.color = color;
        if (LNAG != null) LNAG.put(translationKey, new CNEN(cn, en));
        TAGS.register(name, this);
    }

    public MutableComponent getDisplayName() {
        return Component.translatable(translationKey);
    }

    public static final ResearchTag MATERIAL = new ResearchTag("material", "材料", "Material", 16, 0xFFDF9E88);
    public static final ResearchTag DATA_STORAGE = new ResearchTag("data_storage", "数据存储", "Data Storage", 64, 0xFF9EC1CA);
    public static final ResearchTag COMPUTATION = new ResearchTag("computation", "计算", "Computation", 128, 0xFF9F7F83);
    public static final ResearchTag THERMODYNAMICS = new ResearchTag("thermodynamics", "热力学", "Thermodynamics", 128, 0xFFEAA6FA);
    public static final ResearchTag ENERGY = new ResearchTag("energy", "能源", "Energy", 128, 0xFFC989A4);
    public static final ResearchTag ASSEMBLY = new ResearchTag("assembly", "组装", "Assembly", 128, 0xFFAB9CA8);
    public static final ResearchTag ALFHEIMY = new ResearchTag("alfheimy", "精灵", "Alfheimy", 256, 0xFF9AF2BA);
    public static final ResearchTag CATALYSIS = new ResearchTag("catalysis", "催化", "Catalysis", 256, 0xFFA1E7E7);
    public static final ResearchTag INTERSTELLAR_ENGINEERING = new ResearchTag("interstellar_engineering", "星际工程", "Interstellar Engineering", 512, 0xFFE9DBC0);
    public static final ResearchTag MECHANICS = new ResearchTag("mechanics", "机械", "Mechanics", 1024, 0xFFD4ABA9);
    public static final ResearchTag PARTICLE = new ResearchTag("particle", "粒子", "Particle", 4096, 0xFFC8C7C6);
    public static final ResearchTag BIOLOGY = new ResearchTag("biology", "生物", "Biology", 4096, 0xFFF8DEBA);
    public static final ResearchTag OPTICS = new ResearchTag("optics", "光学", "Optics", 2L << 15, 0xFFD7BBC1);
    public static final ResearchTag QUANTUM = new ResearchTag("quantum", "量子", "Quantum", 2L << 20, 0xFF968FB6);
    public static final ResearchTag EXOTIC = new ResearchTag("exotic", "奇异", "Exotic", 2L << 25, 0xFF88D0BF);
    public static final ResearchTag SUPRACAUSAL = new ResearchTag("supracausal", "超因果", "Supracausal", 2L << 30, 0xFFD87FA6);

    static {
        TAGS.freeze();
    }
}
