package com.gtocore.api.machine;

import com.gregtechceu.gtceu.api.gui.factory.MachineSubWindowFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IDropSaveMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineSubWindows;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import com.glodblock.github.extendedae.xmod.gregtech.TagEditor;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;

import java.util.function.Supplier;

public interface ITagFilterMachine extends IDropSaveMachine, IMachineSubWindows {

    String getTagWhite();

    String getTagBlack();

    boolean isItemFilter();

    void setTagFilters(String white, String black);

    TagEditor.Mode filterMode();

    default boolean filterPulling() {
        return true;
    }

    @Override
    default ModularUI createSubWindow(String key, Player player) {
        if (!"tag.white".equals(key) && !"tag.black".equals(key)) return null;
        var target = new EditorTarget(this, player);
        if (!player.level().isClientSide && !target.editable()) return null;
        return TagEditor.create(target, key.equals("tag.white"), this, player);
    }

    @Override
    default boolean saveBreak() {
        return !getTagWhite().isBlank() || !getTagBlack().isBlank();
    }

    @Override
    default void saveToItem(CompoundTag tag) {
        IDropSaveMachine.super.saveToItem(tag);
        tag.putString("TagWhite", getTagWhite());
        tag.putString("TagBlack", getTagBlack());
    }

    @Override
    default void loadFromItem(CompoundTag tag) {
        IDropSaveMachine.super.loadFromItem(tag);
        if (tag.contains("TagWhite") || tag.contains("TagBlack")) {
            setTagFilters(tag.contains("TagWhite") ? tag.getString("TagWhite") : getTagWhite(),
                    tag.contains("TagBlack") ? tag.getString("TagBlack") : getTagBlack());
        }
    }

    record EditorTarget(ITagFilterMachine machine, Player player) implements TagEditor.Target {

        @Override
        public boolean editable() {
            var m = machine.self();
            return player instanceof ServerPlayer && player.isAlive() && !player.isSpectator() && !m.isRemoved() && m.getLevel() == player.level() && player.blockPosition().closerThan(m.getPos(), 9) && MetaMachine.getMachine(player.level(), m.getPos()) == m && MachineOwner.canOpenOwnerMachine(player, m);
        }

        @Override
        public String read(boolean white) {
            return player instanceof ServerPlayer ? white ? machine.getTagWhite() : machine.getTagBlack() : "";
        }

        @Override
        public void write(String white, String black) {
            machine.setTagFilters(white, black);
        }

        @Override
        public int limit() {
            return Short.MAX_VALUE;
        }

        @Override
        public boolean accepts(AEKey key) {
            return machine.isItemFilter() ? key instanceof AEItemKey : key instanceof AEFluidKey;
        }

        @Override
        public boolean pulling() {
            return !(player instanceof ServerPlayer) || machine.filterPulling();
        }

        @Override
        public TagEditor.Mode mode() {
            return machine.filterMode();
        }

        @Override
        public void back() {
            MachineSubWindowFactory.openMachine((ServerPlayer) player, machine.self());
        }
    }

    final class TagFilterUI {

        private static final Component EDIT = Component.translatable("gui.expatternprovider.tag_editor.edit");
        private static final Component EMPTY = Component.translatable("gui.expatternprovider.tag_editor.unset");

        private TagFilterUI() {}

        public static UIElement create(ITagFilterMachine machine) {
            var status = new StatusPanel();
            status.addLine(Component.translatable("gui.expatternprovider.tag_editor.white"), summary(machine::getTagWhite))
                    .setOnServerClick(EDIT, () -> true, p -> open(machine, p, "tag.white"));
            status.addLine(Component.translatable("gui.expatternprovider.tag_editor.black"), summary(machine::getTagBlack))
                    .setOnServerClick(EDIT, () -> true, p -> open(machine, p, "tag.black"));
            return status;
        }

        private static void open(ITagFilterMachine machine, Player player, String key) {
            if (player instanceof ServerPlayer server && new EditorTarget(machine, player).editable())
                MachineSubWindowFactory.open(server, machine.self(), key);
        }

        private static Supplier<Component> summary(Supplier<String> getter) {
            return new Supplier<>() {

                private String last;
                private Component text;

                @Override
                public Component get() {
                    String current = getter.get();
                    if (last != current) {
                        last = current;
                        text = current.isBlank() ? EMPTY : Component.literal(current.replace('\n', ' '));
                    }
                    return text;
                }
            };
        }
    }
}
