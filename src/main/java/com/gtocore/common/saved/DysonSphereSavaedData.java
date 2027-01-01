package com.gtocore.common.saved;

import com.gtocore.common.data.StarMapDysonSync;
import com.gtocore.integration.Mods;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.data.Galaxy;
import com.gtolib.api.scope.TeamSignal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;

import static com.gtolib.api.GTOValues.*;

public final class DysonSphereSavaedData extends SavedData {

    public static DysonSphereSavaedData INSTANCE = new DysonSphereSavaedData();

    private final Reference2ObjectOpenHashMap<Galaxy, GalaxyData> galaxies = new Reference2ObjectOpenHashMap<>();

    public static void init() {
        if (Mods.FTBTEAMS.isLoaded()) Teams.register();
    }

    private static final class Teams {

        static void register() {
            TeamEvent.DELETED.register(event -> {
                if (event.getTeam().isPartyTeam()) INSTANCE.archive(event.getTeam().getId());
            });
        }

        static boolean disbanded(UUID team) {
            var api = FTBTeamsAPI.api();
            return api.isManagerLoaded() && api.getManager().getTeamByID(team).isEmpty();
        }
    }

    @Nullable
    public static UUID team(@Nullable UUID owner) {
        return TeamSignal.teamOf(owner);
    }

    @Nullable
    public static Sphere find(@Nullable UUID team, @Nullable Galaxy galaxy) {
        var data = INSTANCE.galaxies.get(galaxy);
        return data == null || team == null ? null : data.active.get(team);
    }

    private GalaxyData data(Galaxy galaxy) {
        return galaxies.computeIfAbsent(Objects.requireNonNull(galaxy), g -> new GalaxyData());
    }

    public static Sphere getOrCreate(UUID team, Galaxy galaxy) {
        return INSTANCE.data(galaxy).getOrCreate(Objects.requireNonNull(team));
    }

    /** 按开工时的队伍结算，未认领的旧档发射归入待分配进度。 */
    public static void finishLaunch(@Nullable UUID team, @Nullable Galaxy galaxy, long launches, boolean party) {
        if (galaxy == null || launches <= 0) return;
        var data = INSTANCE.data(galaxy);
        // 区块可能在认领、恢复甚至再次解散后才加载。只沿已完成的转移结算，不能重新生成可分配的进度。
        UUID recipient = team == null ? data.legacyRecipient : data.recipients.get(team);
        Sphere sphere;
        if (recipient != null) {
            sphere = data.archived.get(recipient);
            if (sphere == null) sphere = data.getOrCreate(recipient);
        } else if (team == null) {
            if (data.legacy == null) data.legacy = INSTANCE.new Sphere(data, false);
            sphere = data.legacy;
        } else if (party && (data.archived.containsKey(team) || disbandedParty(team))) {
            sphere = data.archived.computeIfAbsent(team, t -> INSTANCE.new Sphere(data, false));
        } else {
            sphere = data.getOrCreate(team);
        }
        if (sphere.count >= StarMapDysonSync.COMPLETE) return;
        int damage = sphere.damage;
        if (damage > 60) {
            damage = 0;
            launches--;
        }
        sphere.setData(sphere.count + (int) Math.min(StarMapDysonSync.COMPLETE - sphere.count, launches), damage);
    }

    public static int deployed(@Nullable UUID team, ResourceKey<Level> dimension) {
        var sphere = find(team, GTODimensions.getGalaxy(dimension));
        return sphere == null ? 0 : sphere.deployed();
    }

    public static int worldDeployed(ResourceKey<Level> dimension) {
        var data = INSTANCE.galaxies.get(GTODimensions.getGalaxy(dimension));
        return data == null ? 0 : data.maximum;
    }

    @Nullable
    public static Sphere legacy(Galaxy galaxy) {
        var data = INSTANCE.galaxies.get(galaxy);
        return data == null ? null : data.legacy;
    }

    public static boolean assign(Galaxy galaxy, UUID team) {
        var data = INSTANCE.galaxies.get(galaxy);
        if (data == null || !data.transfer(data.legacy, team)) return false;
        data.legacyRecipient = team;
        data.legacy = null;
        return true;
    }

    public static void forEachArchived(Galaxy galaxy, BiConsumer<UUID, Sphere> action) {
        var data = INSTANCE.galaxies.get(galaxy);
        if (data != null) data.archived.forEach(action);
    }

    public static boolean restore(Galaxy galaxy, UUID archivedTeam, UUID team) {
        var data = INSTANCE.galaxies.get(galaxy);
        if (data == null || !data.transfer(data.archived.get(archivedTeam), team)) return false;
        data.archived.remove(archivedTeam);
        if (archivedTeam.equals(data.legacyRecipient)) data.legacyRecipient = team;
        data.recipients.replaceAll((source, target) -> archivedTeam.equals(target) ? team : target);
        data.recipients.put(archivedTeam, team);
        return true;
    }

    /** 只供已开工的配方找回原球。恢复归档时所有旧队伍的指向已更新为最终接收者。 */
    @Nullable
    public static Sphere findForResume(UUID team, Galaxy galaxy) {
        var data = INSTANCE.galaxies.get(galaxy);
        if (data == null) return null;
        var recipient = data.recipients.get(team);
        if (recipient != null) team = recipient;
        var sphere = data.active.get(team);
        return sphere == null ? data.archived.get(team) : sphere;
    }

    public static boolean disbandedParty(UUID team) {
        return Mods.FTBTEAMS.isLoaded() && Teams.disbanded(team);
    }

    public static boolean wasArchived(UUID team, Galaxy galaxy) {
        var data = INSTANCE.galaxies.get(galaxy);
        return data != null && (data.archived.containsKey(team) || data.recipients.containsKey(team));
    }

    private void archive(UUID team) {
        for (var data : galaxies.values()) {
            var sphere = data.active.remove(team);
            if (sphere == null) continue;
            // 归档与恢复沿用同一个球。运行中的机器仍须结算损耗并自行释放占用。
            data.updateMaximum(sphere.deployed(), 0);
            sphere.active = false;
            if (sphere.count == 0 && !data.receivesLaunches(team)) continue;
            data.archived.put(team, sphere);
            setDirty();
        }
    }

    private final class GalaxyData {

        private final O2OOpenCacheHashMap<UUID, Sphere> active = new O2OOpenCacheHashMap<>();
        private final O2OOpenCacheHashMap<UUID, Sphere> archived = new O2OOpenCacheHashMap<>();
        private Sphere legacy;
        private UUID legacyRecipient;
        private final O2OOpenCacheHashMap<UUID, UUID> recipients = new O2OOpenCacheHashMap<>();
        private int maximum;

        // 即使清空模块也要保留接收队伍，以便在其解散后把迟到的发射计入归档。
        private boolean receivesLaunches(UUID team) {
            return team.equals(legacyRecipient) || recipients.containsValue(team);
        }

        private Sphere getOrCreate(UUID team) {
            return active.computeIfAbsent(team, t -> new Sphere(this, true));
        }

        // 只有最大的一组模块减少时才重算，昼夜查询和单纯的耐久变化都不遍历队伍。
        private void updateMaximum(int before, int after) {
            if (after > maximum) {
                maximum = after;
            } else if (before == maximum && after < before) {
                maximum = 0;
                for (var sphere : active.values()) {
                    maximum = Math.max(maximum, sphere.deployed());
                    if (maximum == before) break;
                }
            }
        }

        private boolean transfer(@Nullable Sphere source, UUID team) {
            if (source == null) return false;
            var target = active.get(team);
            if (target != null && (target.count > 0 || target.inUse())) return false;
            source.active = true;
            active.put(team, source);
            updateMaximum(0, source.deployed());
            setDirty();
            return true;
        }
    }

    public final class Sphere {

        private final GalaxyData data;
        private int count;
        private int damage;
        private boolean folded;
        private boolean active;
        // 机器实例只在运行中持有占用。读档后由实际续跑的机器重新获取。
        private Object holder;

        private Sphere(GalaxyData data, boolean active) {
            this.data = data;
            this.active = active;
        }

        public int count() {
            return count;
        }

        public int damage() {
            return damage;
        }

        public boolean folded() {
            return folded;
        }

        public int deployed() {
            // 旧版管理员指令可超量添加。保留实际库存，但只让上限内的模块生效。
            return folded || !active ? 0 : Math.min(count, StarMapDysonSync.COMPLETE);
        }

        public void setData(int count, int damage) {
            if (this.count == count && this.damage == damage) return;
            int before = deployed();
            this.count = count;
            this.damage = damage;
            data.updateMaximum(before, deployed());
            setDirty();
        }

        public void setFolded(boolean folded) {
            if (this.folded == folded || inUse()) return;
            int before = deployed();
            this.folded = folded;
            data.updateMaximum(before, deployed());
            setDirty();
        }

        public boolean inUse() {
            return holder != null;
        }

        public boolean acquire(Object machine) {
            return active && acquireForResume(machine, 1);
        }

        public boolean archived() {
            return !active;
        }

        /** 归档只允许结清在途配方，和恢复后的新配方共用同一个占用。 */
        public boolean acquireForResume(Object machine, int requiredModules) {
            if (folded || requiredModules <= 0 || count < requiredModules || (holder != null && holder != machine)) return false;
            holder = machine;
            return true;
        }

        public void release(Object machine) {
            if (holder == machine) holder = null;
        }

        public boolean heldBy(Object machine) {
            return holder == machine;
        }

        private void save(ListTag list, Galaxy galaxy, @Nullable UUID team) {
            if (active && count == 0 && !folded && !data.receivesLaunches(team)) return;
            var tag = new CompoundTag();
            tag.putString(GALAXY, galaxy.getName());
            if (team != null) {
                tag.putUUID("team", team);
                if (!active) tag.putBoolean("archived", true);
            }
            tag.putInt(DYSON_COUNT, count);
            tag.putInt(DYSON_DAMAGE, damage);
            if (folded) tag.putBoolean("folded", true);
            list.add(tag);
        }
    }

    public DysonSphereSavaedData() {}

    public DysonSphereSavaedData(CompoundTag compoundTag) {
        ListTag list = compoundTag.getList(DYSON_LIST, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            var tag = list.getCompound(i);
            var galaxy = Galaxy.get(tag.getString(GALAXY));
            if (galaxy == null) continue;
            var data = data(galaxy);
            var team = tag.hasUUID("team") ? tag.getUUID("team") : null;
            if (tag.hasUUID("recipient")) {
                var recipient = tag.getUUID("recipient");
                if (team == null) data.legacyRecipient = recipient;
                else data.recipients.put(team, recipient);
                continue;
            }
            var sphere = new Sphere(data, team != null && !tag.getBoolean("archived"));
            sphere.count = Math.max(0, tag.getInt(DYSON_COUNT));
            sphere.damage = tag.getInt(DYSON_DAMAGE);
            sphere.folded = tag.getBoolean("folded");
            if (team == null) {
                // 旧档仅有全服共享的进度，不能从占用标记推断建设者。
                if (sphere.count > 0) data.legacy = sphere;
            } else if (!sphere.active) {
                data.archived.put(team, sphere);
            } else {
                data.active.put(team, sphere);
                data.updateMaximum(0, sphere.deployed());
            }
        }
    }

    private static void saveRecipient(ListTag list, Galaxy galaxy, @Nullable UUID source, UUID recipient) {
        var tag = new CompoundTag();
        tag.putString(GALAXY, galaxy.getName());
        if (source != null) tag.putUUID("team", source);
        tag.putUUID("recipient", recipient);
        list.add(tag);
    }

    @Override
    @NotNull
    public CompoundTag save(@NotNull CompoundTag compoundTag) {
        var list = new ListTag();
        galaxies.forEach((galaxy, data) -> {
            if (data.legacyRecipient != null) saveRecipient(list, galaxy, null, data.legacyRecipient);
            data.recipients.forEach((source, recipient) -> saveRecipient(list, galaxy, source, recipient));
            if (data.legacy != null) data.legacy.save(list, galaxy, null);
            data.active.forEach((team, sphere) -> sphere.save(list, galaxy, team));
            data.archived.forEach((team, sphere) -> sphere.save(list, galaxy, team));
        });
        compoundTag.put(DYSON_LIST, list);
        return compoundTag;
    }
}
