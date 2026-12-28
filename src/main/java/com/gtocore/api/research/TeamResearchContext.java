package com.gtocore.api.research;

import com.gtocore.api.research.scanning.DataScanningManager;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.api.research.techtree.TechTreeManager;
import com.gtocore.data.techtree.BaseNodes;

import com.gtolib.api.data.GTODimensions;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.transfer.key.KeyCodecs;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import appeng.api.identity.IdentityKeyLongMap;
import appeng.api.stacks.AEKey;

import com.gto.datasynclib.datastream.codec.ByteBufCodecs;
import com.gto.datasynclib.datastream.codec.StreamCodec;

import io.netty.buffer.ByteBufInputStream;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Set;

public record TeamResearchContext(ResearchPoints researchPoints, Set<AEKey> scannedItems,
                                  Set<Material> scannedMaterials, IdentityKeyLongMap<TechNode> techNodeAccCWU, IntOpenHashSet unlockedDimensions) {

    private static final int TECH_NODE_MANAGER_ID_FORMAT_MARKER = -1;
    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static final byte LEGACY_CUSTOM_DATA_ID = 15;
    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static final int LEGACY_COMPOUND_TAG_TYPE_ID = 1;

    /**
     * An {@link AEKey} as the self-describing tag it writes — the disk half of the codec
     * {@code KeyCodecs} registers for {@link AEKey}, taken from the single registry instead of being
     * rebuilt here (it used to be a {@code Data} encoded to a {@code byte[]}, which copied the payload
     * twice). A registry-keyed codec would be the alternative, but AE2's own tag carries the key type
     * and the item/fluid key, and it is what {@code AEKey.fromTagGeneric} reads back.
     */
    private static final StreamCodec<FriendlyByteBuf, AEKey> AE_KEY_WRITE_CODEC = ByteBufCodecs.fromValueCodec(0, KeyCodecs.AE_KEY_DATA_CODEC).cast();

    public TeamResearchContext() {
        this(new ResearchPoints(), new ObjectOpenCustomHashSet<>(ResearchRequirements.AE_KEY_STRATEGY), new ReferenceOpenHashSet<>(), new IdentityKeyLongMap<>(), new IntOpenHashSet());
    }

    static void writeContext(FriendlyByteBuf buf, TeamResearchContext context) {
        writeResearchPoints(buf, context.researchPoints());
        writeScannedItems(buf, context.scannedItems());
        writeScannedMaterials(buf, context.scannedMaterials());
        writeTechNodeAccCWU(buf, context.techNodeAccCWU());
        writeUnlockedDimensions(buf, context.unlockedDimensions());
    }

    static int checkedCount(int count) {
        if (count < 0) throw new DecoderException("Negative research record count " + count);
        return count;
    }

    static TeamResearchContext readContext(FriendlyByteBuf buf) {
        return new TeamResearchContext(
                readResearchPoints(buf),
                readScannedItems(buf),
                readScannedMaterials(buf),
                readTechNodeAccCWU(buf),
                readUnlockedDimensions(buf));
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    static TeamResearchContext readLegacyContext(FriendlyByteBuf buf) {
        return new TeamResearchContext(
                readLegacyResearchPoints(buf),
                readLegacyScannedItems(buf),
                readLegacyScannedMaterials(buf),
                readLegacyTechNodeAccCWU(buf),
                readLegacyUnlockedDimensions(buf));
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static ResearchPoints readLegacyResearchPoints(FriendlyByteBuf buf) {
        int researchCount = checkedCount(buf.readInt());
        ResearchPoints researchPoints = new ResearchPoints();
        for (int i = 0; i < researchCount; i++) {
            ResearchTag tag = ResearchTag.TAGS.get(LegacyResearchIO.readUtf(buf));
            long points = buf.readLong();
            if (tag != null) {
                researchPoints.put(tag, points);
            }
        }
        return researchPoints;
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static Set<AEKey> readLegacyScannedItems(FriendlyByteBuf buf) {
        int scannedItemCount = checkedCount(buf.readInt());
        Set<AEKey> scannedItems = new ObjectOpenCustomHashSet<>(ResearchRequirements.AE_KEY_STRATEGY);
        for (int i = 0; i < scannedItemCount; i++) {
            AEKey item = readLegacyAEKey(new FriendlyByteBuf(buf.readSlice(buf.readVarInt())));
            if (item != null) {
                scannedItems.add(item);
            }
        }
        return scannedItems;
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    @Nullable
    private static AEKey readLegacyAEKey(FriendlyByteBuf data) {
        if (data.readByte() != LEGACY_CUSTOM_DATA_ID || data.readVarInt() != LEGACY_COMPOUND_TAG_TYPE_ID) return null;
        try {
            return AEKey.fromTagGeneric(CompoundTag.TYPE.load(new ByteBufInputStream(data), 0, NbtAccounter.UNLIMITED));
        } catch (IOException e) {
            throw new DecoderException(e);
        }
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static Set<Material> readLegacyScannedMaterials(FriendlyByteBuf buf) {
        int scannedMaterialCount = checkedCount(buf.readInt());
        Set<Material> scannedMaterials = new ReferenceOpenHashSet<>();
        for (int i = 0; i < scannedMaterialCount; i++) {
            Material material = GTRegistries.MATERIALS.parse(LegacyResearchIO.readUtf(buf));
            if (material != null) {
                scannedMaterials.add(material);
            }
        }
        return scannedMaterials;
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static IdentityKeyLongMap<TechNode> readLegacyTechNodeAccCWU(FriendlyByteBuf buf) {
        int header = buf.readInt();
        boolean hasManagerIds = header == TECH_NODE_MANAGER_ID_FORMAT_MARKER;
        int techNodeCount = checkedCount(hasManagerIds ? buf.readInt() : header);
        IdentityKeyLongMap<TechNode> techNodeAccCWU = new IdentityKeyLongMap<>();
        for (int i = 0; i < techNodeCount; i++) {
            TechTreeManager manager = hasManagerIds ? TechTreeManager.getManager(LegacyResearchIO.readUtf(buf)) : BaseNodes.MainTree;
            String nodeName = LegacyResearchIO.readUtf(buf);
            long accCWU = buf.readLong();
            TechNode node = manager == null ? null : manager.getNode(nodeName);
            if (node != null) {
                techNodeAccCWU.put(node, accCWU);
            }
        }
        return techNodeAccCWU;
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static IntOpenHashSet readLegacyUnlockedDimensions(FriendlyByteBuf buf) {
        int unlockedDimensionCount = checkedCount(buf.readInt());
        if (unlockedDimensionCount > buf.readableBytes() / Integer.BYTES) throw new DecoderException("Truncated legacy dimension list");
        IntOpenHashSet unlockedDimensions = new IntOpenHashSet(unlockedDimensionCount);
        for (int i = 0; i < unlockedDimensionCount; i++) {
            unlockedDimensions.add(buf.readInt());
        }
        return unlockedDimensions;
    }

    static void writeResearchPoints(FriendlyByteBuf buf, ResearchPoints researchPoints) {
        buf.writeInt(researchPoints.size());
        for (var researchEntry : researchPoints) {
            buf.writeUtf(researchEntry.getKey().getName());
            buf.writeLong(researchEntry.getLongValue());
        }
    }

    static ResearchPoints readResearchPoints(FriendlyByteBuf buf) {
        int researchCount = checkedCount(buf.readInt());
        ResearchPoints researchPoints = new ResearchPoints();
        for (int i = 0; i < researchCount; i++) {
            String tagName = buf.readUtf();
            long points = buf.readLong();
            ResearchTag tag = ResearchTag.TAGS.get(tagName);
            if (tag != null) {
                researchPoints.put(tag, points);
            }
        }
        return researchPoints;
    }

    static void writeScannedItems(FriendlyByteBuf buf, Set<AEKey> scannedItems) {
        buf.writeInt(scannedItems.size());
        for (AEKey item : scannedItems) {
            AE_KEY_WRITE_CODEC.encode(buf, item);
        }
    }

    static Set<AEKey> readScannedItems(FriendlyByteBuf buf) {
        int scannedItemCount = checkedCount(buf.readInt());
        Set<AEKey> scannedItems = new ObjectOpenCustomHashSet<>(ResearchRequirements.AE_KEY_STRATEGY);
        for (int i = 0; i < scannedItemCount; i++) {
            AEKey item = AE_KEY_WRITE_CODEC.decode(buf);
            if (item != null) {
                scannedItems.add(item);
            }
        }
        return scannedItems;
    }

    static void writeTechNodeAccCWU(FriendlyByteBuf buf, IdentityKeyLongMap<TechNode> techNodeAccCWU) {
        buf.writeInt(TECH_NODE_MANAGER_ID_FORMAT_MARKER);
        buf.writeInt(techNodeAccCWU.size());
        for (var techNodeEntry : techNodeAccCWU) {
            buf.writeUtf(techNodeEntry.getKey().getManager().getId());
            buf.writeUtf(techNodeEntry.getKey().name);
            buf.writeLong(techNodeEntry.getLongValue());
        }
    }

    static IdentityKeyLongMap<TechNode> readTechNodeAccCWU(FriendlyByteBuf buf) {
        int header = buf.readInt();
        boolean hasManagerIds = header == TECH_NODE_MANAGER_ID_FORMAT_MARKER;
        int techNodeCount = checkedCount(hasManagerIds ? buf.readInt() : header);
        IdentityKeyLongMap<TechNode> techNodeAccCWU = new IdentityKeyLongMap<>();
        for (int i = 0; i < techNodeCount; i++) {
            TechTreeManager manager = hasManagerIds ? TechTreeManager.getManager(buf.readUtf()) : BaseNodes.MainTree;
            // todo remove datafix in future
            String nodeName = buf.readUtf();
            long accCWU = buf.readLong();
            TechNode node = manager == null ? null : manager.getNode(nodeName);
            if (node != null) {
                techNodeAccCWU.put(node, accCWU);
            }
        }
        return techNodeAccCWU;
    }

    static void writeScannedMaterials(FriendlyByteBuf buf, Set<Material> scannedMaterials) {
        buf.writeInt(scannedMaterials.size());
        for (Material material : scannedMaterials) {
            buf.writeUtf(material.getResourceLocation().toString());
        }
    }

    static Set<Material> readScannedMaterials(FriendlyByteBuf buf) {
        int scannedMaterialCount = checkedCount(buf.readInt());
        Set<Material> scannedMaterials = new ReferenceOpenHashSet<>();
        for (int i = 0; i < scannedMaterialCount; i++) {
            String materialName = buf.readUtf();
            Material material = GTRegistries.MATERIALS.parse(materialName);
            if (material != null) {
                scannedMaterials.add(material);
            }
        }
        return scannedMaterials;
    }

    static void writeUnlockedDimensions(FriendlyByteBuf buf, IntOpenHashSet unlockedDimensions) {
        ByteBufCodecs.INT_SET.encode(buf, unlockedDimensions);
    }

    static IntOpenHashSet readUnlockedDimensions(FriendlyByteBuf buf) {
        return new IntOpenHashSet(ByteBufCodecs.INT_SET.decode(buf));
    }

    public boolean isEmpty() {
        return researchPoints.isEmpty() && scannedItems.isEmpty() && scannedMaterials.isEmpty() && techNodeAccCWU.isEmpty();
    }

    public void addTechNodeAccCWU(TechNode selectedNode, long cwuBuffer) {
        techNodeAccCWU.merge(selectedNode, cwuBuffer, Long::sum);
        TeamResearchSavedData.INSTANCE.setDirty(true);
    }

    public void addResearchPoints(ResearchPoints researchPoints) {
        for (var entry : researchPoints) {
            this.researchPoints.addTo(entry.getKey(), entry.getLongValue());
        }
        TeamResearchSavedData.INSTANCE.setDirty(true);
    }

    public void addResearchPoints(ResearchTag tag, long points) {
        this.researchPoints.addTo(tag, points);
        TeamResearchSavedData.INSTANCE.setDirty(true);
    }

    public boolean addScannedItem(AEKey item) {
        if (!scannedItems.add(item)) return false;
        TeamResearchSavedData.INSTANCE.setDirty(true);
        return true;
    }

    public boolean addScannedMaterial(Material material) {
        if (!scannedMaterials.add(material)) return false;
        TeamResearchSavedData.INSTANCE.setDirty(true);
        return true;
    }

    public boolean hasScanned(AEKey key) {
        return scannedItems.contains(key) || scannedMaterials.contains(DataScanningManager.getScanningMaterial(key));
    }

    public boolean hasScanned(@Nullable ResearchRequirements.Eureka eureka) {
        if (eureka == null) return false;
        return eureka.material() != null ? scannedMaterials.contains(eureka.material()) : scannedItems.contains(eureka.key());
    }

    public boolean addUnlockedDimension(ResourceKey<Level> dimensionId) {
        var dim = GTODimensions.getDimensionIncludingOrbits(dimensionId);
        if (dim == null) return false;
        var r = unlockedDimensions.add(dim.getId());
        if (r) TeamResearchSavedData.INSTANCE.setDirty(true);
        return r;
    }

    public boolean hasUnlockedDimension(ResourceKey<Level> dimensionId) {
        var dim = GTODimensions.getDimensionIncludingOrbits(dimensionId);
        if (dim == null) return false;
        return unlockedDimensions.contains(dim.getId());
    }
}
