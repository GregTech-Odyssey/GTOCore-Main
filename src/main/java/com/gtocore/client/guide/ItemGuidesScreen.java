package com.gtocore.client.guide;

import com.gtocore.client.website.WebsitePopupScreen;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.ButtonGroup;
import com.gregtechceu.gtceu.uipro.elements.Label;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.render.UIDraw;
import com.gregtechceu.gtceu.uipro.render.UIText;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.Popup;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 物品攻略选择列表：下凹托盘与极简凸起卡片，展示分类、电压、版本、作者、阅读量与发布日期，支持点击或数字键 1~9 打开。
 */
@OnlyIn(Dist.CLIENT)
@DataGeneratorScanned
public final class ItemGuidesScreen {

    @RegisterLanguage(cn = "%s的相关攻略", en = "Guides about %s")
    static final String CHOOSER_TITLE = "gtocore.item_guides.chooser.title";
    @RegisterLanguage(cn = "打开", en = "Open")
    static final String OPEN = "gtocore.item_guides.chooser.open";
    @RegisterLanguage(cn = "用%s显示标题并打开攻略", en = "Show titles and open guides in %s")
    static final String LANGUAGE_TIP = "gtocore.item_guides.chooser.language";
    @RegisterLanguage(cn = "仅有%s版", en = "%s only")
    static final String ONLY_IN = "gtocore.item_guides.chooser.only_in";
    @RegisterLanguage(cn = "点击在浏览器中打开gtodyssey.com", en = "Click to open on gtodyssey.com in your browser")
    static final String FOOTER = "gtocore.item_guides.chooser.footer";
    @RegisterLanguage(cn = "目录更新于 %s", en = "Catalogue updated %s")
    static final String CATALOGUE_TIME = "gtocore.item_guides.chooser.catalogue_time";
    @RegisterLanguage(cn = "无法连接gtodyssey.com，使用%s的目录", en = "Could not reach gtodyssey.com; using the catalogue from %s")
    static final String FOOTER_OFFLINE = "gtocore.item_guides.chooser.footer.offline";
    @RegisterLanguage(cn = "官方文档", en = "Official")
    static final String BADGE_DOCS = "gtocore.item_guides.chooser.badge.docs";
    @RegisterLanguage(cn = "精选", en = "Pinned")
    static final String BADGE_PINNED = "gtocore.item_guides.chooser.badge.pinned";
    @RegisterLanguage(cn = "%s 阅读", en = "%s reads")
    static final String READS = "gtocore.item_guides.chooser.reads";

    private static final int CONTENT_WIDTH = 2 * UISizes.CONTENT_WIDTH;
    private static final int PAD_X = 8;
    private static final int PAD_Y = 6;
    private static final int LINE_H = 10;
    private static final int ROW_GAP = 4;
    private static final int CARD_HEIGHT = PAD_Y + LINE_H + ROW_GAP + LINE_H + PAD_Y;
    private static final int MAX_VISIBLE_CARDS = 5;
    private static final int TAG_H = 10;
    private static final int TAG_PAD_X = 3;
    private static final int ITEM_GAP = 6;
    private static final int META_GAP = 10;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    static void openChooser(Screen previous, ItemStack icon, Component name, ItemGuides.Guide[] guides) {
        Runnable reopen = () -> Minecraft.getInstance().tell(() -> openChooser(previous, icon, name, guides));
        WebsitePopupScreen.open("item_guides", previous, close -> Popup.of(() -> icon, () -> Component.translatable(CHOOSER_TITLE, name), content -> chooser(content, guides, close, reopen))
                .setContentWidth(CONTENT_WIDTH), keyCode -> {
                    if (keyCode < GLFW.GLFW_KEY_1 || keyCode > GLFW.GLFW_KEY_9) return false;
                    int chosen = keyCode - GLFW.GLFW_KEY_1;
                    if (chosen >= guides.length) return false;
                    ItemGuides.openPage(guides[chosen]);
                    return true;
                });
    }

    private static void chooser(UIElement content, ItemGuides.Guide[] guides, Runnable close, Runnable reopen) {
        var languages = languages(reopen);
        if (languages != null) content.addChild(languages);
        long synced = ItemGuides.syncedAt();
        var catalogue = Component.literal(synced > 0 ? MINUTE.format(Instant.ofEpochMilli(synced)) : "-");
        if (ItemGuides.offline()) {
            content.addChild(Label.of(CONTENT_WIDTH, () -> Component.translatable(FOOTER_OFFLINE, catalogue)).bindClientColor(() -> UITheme.STATUS_TEXT_WARNING));
        }

        var cards = new GuideCardList(guides, catalogue, close);
        int maxTrayHeight = GuideCardList.heightFor(MAX_VISIBLE_CARDS) + 2 * UISizes.GAP + 2;

        var tray = ScrollerView.page("item_guides.list", CONTENT_WIDTH).setAdaptiveHeight(maxTrayHeight);
        tray.setBackground(UITheme.TRAY);
        tray.setViewportInset(1);
        var inner = UIElement.column(LayoutStyle.AUTO).layout(l -> l.paddingAll(UISizes.GAP));
        inner.addChild(cards);
        tray.addScrollViewChild(inner);
        content.addChild(tray);
    }

    @Nullable
    private static UIElement languages(Runnable reopen) {
        var locales = ItemGuides.locales();
        if (locales.size() < 2) return null;
        int current = Math.max(0, ItemGuideCatalogue.indexOf(locales, ItemGuides.siteLocale()));
        var languages = ButtonGroup.single(locales.size(), i -> Component.literal(locales.get(i).name()), () -> current, i -> {
            ItemGuides.chooseLocale(locales.get(i).id());
            reopen.run();
        }).compact().optionTooltips(i -> Collections.singletonList(Component.translatable(LANGUAGE_TIP, locales.get(i).name())));
        languages.layout(l -> l.flexGrow(1));
        int index = 0;
        for (var option : languages.widgets) {
            if (option instanceof Button button) {
                int width = UIText.width(locales.get(index++).name()) + 2 * UISizes.TEXT_PADDING;
                button.layout(l -> l.minWidth(width).flex(1));
            }
        }
        return UIElement.centeredRow(UISizes.CONTROL_HEIGHT).addChild(languages);
    }

    private static String formatReads(int reads) {
        if (reads >= 10_000) return String.format(Locale.ROOT, "%.1fw", reads / 10_000.0);
        if (reads >= 1_000) return String.format(Locale.ROOT, "%.1fk", reads / 1_000.0);
        return Integer.toString(reads);
    }

    private static int voltageTextColor(String voltage) {
        return switch (voltage.toUpperCase(Locale.ROOT)) {
            case "ULV" -> 0xFF52525B;
            case "LV" -> 0xFF475569;
            case "MV" -> 0xFF0E7490;
            case "HV" -> 0xFFB45309;
            case "EV" -> 0xFF7E22CE;
            case "IV" -> 0xFF1D4ED8;
            case "LUV" -> 0xFFA21CAF;
            case "ZPM" -> 0xFFBE123C;
            case "UV" -> 0xFF0F766E;
            case "UHV" -> 0xFF991B1B;
            case "UEV" -> 0xFF15803D;
            case "UIV" -> 0xFF166534;
            case "UXV" -> 0xFFA16207;
            case "OPV" -> 0xFF1E40AF;
            case "MAX" -> 0xFFB91C1C;
            default -> 0xFF52525B;
        };
    }

    private record Tag(String text, int width, int bg, int textColor) {}

    private record CardEntry(ItemGuides.Guide guide, int top, @Nullable String keyLabel, int keyWidth,
                             List<Tag> titleTags, String title, int titleXOffset,
                             @Nullable Tag voltageTag, String versionText, int versionWidth,
                             @Nullable String foreignText, @Nullable String author, int authorWidth,
                             @Nullable String readsText, int readsWidth, String dateText, int dateWidth,
                             List<Component> tooltip) {}

    private static final class GuideCardList extends UIElement {

        private final ItemGuides.Guide[] guides;
        private final Component catalogueTime;
        private final Runnable close;
        private List<CardEntry> entries = Collections.emptyList();
        private int laidOutWidth = -1;

        private GuideCardList(ItemGuides.Guide[] guides, Component catalogueTime, Runnable close) {
            this.guides = guides;
            this.catalogueTime = catalogueTime;
            this.close = close;
            layout(l -> l.width(LayoutStyle.AUTO).height(heightFor(guides.length)));
        }

        private static int heightFor(int count) {
            if (count <= 0) return 0;
            return count * CARD_HEIGHT + (count - 1) * UISizes.GAP;
        }

        private List<CardEntry> entries() {
            int width = getSizeWidth();
            if (width <= 0) return Collections.emptyList();
            if (width != laidOutWidth) {
                entries = buildEntries(width);
                laidOutWidth = width;
            }
            return entries;
        }

        private List<CardEntry> buildEntries(int width) {
            var out = new ObjectArrayList<CardEntry>(guides.length);
            String siteLocale = ItemGuides.siteLocale();
            String docsLabel = Component.translatable(BADGE_DOCS).getString();
            String pinnedLabel = Component.translatable(BADGE_PINNED).getString();
            Component openHint = Component.translatable(FOOTER);
            Component updatedHint = Component.translatable(CATALOGUE_TIME, catalogueTime);
            int contentWidth = Math.max(40, width - 2 * PAD_X);

            for (int i = 0; i < guides.length; i++) {
                var guide = guides[i];
                var article = guide.article();
                int top = i * (CARD_HEIGHT + UISizes.GAP);
                String keyLabel = i < 9 ? Integer.toString(i + 1) : null;
                int keyWidth = keyLabel != null ? UIText.width(keyLabel) : 0;

                var titleTags = new ObjectArrayList<Tag>(2);
                int titleOffset = 0;
                if (article.pinned()) {
                    Tag tag = makeTag(pinnedLabel, 0x26B45309, 0xFF854D0E);
                    titleTags.add(tag);
                    titleOffset += tag.width + ITEM_GAP;
                }
                if (article.isOfficialDoc()) {
                    Tag tag = makeTag(docsLabel, 0x220F766E, 0xFF115E59);
                    titleTags.add(tag);
                    titleOffset += tag.width + ITEM_GAP;
                }

                String fullTitle = ItemGuides.title(guide);
                int titleBudget = Math.max(24, contentWidth - titleOffset - (keyWidth > 0 ? keyWidth + ITEM_GAP : 0));
                String fittedTitle = UIText.fit(fullTitle, titleBudget);

                Tag voltageTag = null;
                int leftUsed = 0;
                if (article.voltage() != null) {
                    int tc = voltageTextColor(article.voltage());
                    voltageTag = makeTag(article.voltage(), 0x18000000 | (tc & 0x00FFFFFF), tc);
                    leftUsed += voltageTag.width + ITEM_GAP;
                }

                String versionText = guide.version();
                int versionWidth = UIText.width(versionText);
                leftUsed += versionWidth + ITEM_GAP;

                String foreignText = null;
                if (!article.hasLocale(siteLocale)) {
                    String localeName = ItemGuides.localeName(article.sourceLocale());
                    foreignText = Component.translatable(ONLY_IN, localeName != null ? localeName : article.sourceLocale()).getString();
                    leftUsed += UIText.width(foreignText) + ITEM_GAP;
                }

                String dateText = DAY.format(Instant.ofEpochMilli(article.published()));
                int dateWidth = UIText.width(dateText);
                String readsText = article.reads() > 0 ? Component.translatable(READS, formatReads(article.reads())).getString() : null;
                int readsWidth = readsText != null ? UIText.width(readsText) : 0;

                int rightFixed = dateWidth + (readsText != null ? readsWidth + META_GAP : 0);
                int authorBudget = contentWidth - leftUsed - rightFixed - META_GAP;
                String fittedAuthor = null;
                int authorWidth = 0;
                if (article.author() != null && authorBudget >= 24) {
                    fittedAuthor = UIText.fit(article.author(), authorBudget);
                    authorWidth = UIText.width(fittedAuthor);
                }

                var tooltip = new ObjectArrayList<Component>(4);
                tooltip.add(Component.literal(fullTitle).withStyle(ChatFormatting.WHITE));
                if (article.author() != null || readsText != null) {
                    var metaLine = Component.empty();
                    if (article.author() != null) metaLine.append(Component.literal(article.author()).withStyle(ChatFormatting.GRAY));
                    if (readsText != null) {
                        if (article.author() != null) metaLine.append(Component.literal("   "));
                        metaLine.append(Component.literal(readsText).withStyle(ChatFormatting.GRAY));
                    }
                    tooltip.add(metaLine);
                }
                tooltip.add(openHint.copy().withStyle(ChatFormatting.GREEN));
                tooltip.add(updatedHint.copy().withStyle(ChatFormatting.DARK_GRAY));

                out.add(new CardEntry(guide, top, keyLabel, keyWidth, titleTags, fittedTitle, titleOffset,
                        voltageTag, versionText, versionWidth, foreignText, fittedAuthor, authorWidth,
                        readsText, readsWidth, dateText, dateWidth, tooltip));
            }
            return out;
        }

        private static Tag makeTag(String text, int bg, int textColor) {
            return new Tag(text, UIText.width(text) + 2 * TAG_PAD_X, bg, textColor);
        }

        @Nullable
        private CardEntry entryAt(double mouseX, double mouseY) {
            int x = getPositionX(), top = getPositionY(), width = getSizeWidth();
            if (mouseX < x || mouseX >= x + width) return null;
            int localY = (int) mouseY - top;
            for (var entry : entries()) {
                if (localY >= entry.top && localY < entry.top + CARD_HEIGHT) return entry;
            }
            return null;
        }

        @Override
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
            int x = getPositionX(), top = getPositionY(), width = getSizeWidth();
            var hovered = entryAt(mouseX, mouseY);
            int primary = UITheme.text();
            int secondary = UITheme.textSecondary();

            for (var entry : entries()) {
                int y = top + entry.top;
                boolean isHovered = entry == hovered;
                UITheme.CARD.draw(graphics, mouseX, mouseY, x, y, width, CARD_HEIGHT);
                if (isHovered) {
                    UIDraw.fillRect(graphics, x + 2, y + 2, width - 4, CARD_HEIGHT - 4, UITheme.SEGMENT_HOVER);
                }

                int left = x + PAD_X;
                int right = x + width - PAD_X;
                int row1Top = y + PAD_Y;
                int row1Y = UIText.centerY(row1Top, LINE_H);

                int tx = left;
                for (var tag : entry.titleTags) {
                    drawTag(graphics, tag, tx, row1Top);
                    tx += tag.width + ITEM_GAP;
                }
                UIText.drawLeft(graphics, entry.title, left + entry.titleXOffset, row1Y, primary);
                if (entry.keyLabel != null) {
                    UIText.drawRight(graphics, entry.keyLabel, right, row1Y, isHovered ? primary : secondary);
                }

                int row2Top = row1Top + LINE_H + ROW_GAP;
                int row2Y = UIText.centerY(row2Top, LINE_H);
                int mx = left;
                if (entry.voltageTag != null) {
                    drawTag(graphics, entry.voltageTag, mx, row2Top);
                    mx += entry.voltageTag.width + ITEM_GAP;
                }
                UIText.drawLeft(graphics, entry.versionText, mx, row2Y, secondary);
                mx += entry.versionWidth + ITEM_GAP;
                if (entry.foreignText != null) {
                    UIText.drawLeft(graphics, entry.foreignText, mx, row2Y, UITheme.STATUS_TEXT_WARNING);
                }

                int rx = right;
                UIText.drawRight(graphics, entry.dateText, rx, row2Y, secondary);
                rx -= entry.dateWidth;
                if (entry.readsText != null) {
                    rx -= META_GAP;
                    UIText.drawRight(graphics, entry.readsText, rx, row2Y, secondary);
                    rx -= entry.readsWidth;
                }
                if (entry.author != null) {
                    rx -= META_GAP;
                    UIText.drawRight(graphics, entry.author, rx, row2Y, secondary);
                }
            }
        }

        private static void drawTag(GuiGraphics graphics, Tag tag, int x, int y) {
            UIDraw.fillRect(graphics, x, y, tag.width, TAG_H, tag.bg);
            UIText.drawLeft(graphics, tag.text, x + TAG_PAD_X, UIText.centerY(y, TAG_H), tag.textColor);
        }

        @Override
        public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            var entry = entryAt(mouseX, mouseY);
            if (entry == null || gui == null || gui.getModularUIGui() == null) return;
            gui.getModularUIGui().setHoverTooltip(entry.tooltip, ItemStack.EMPTY, null, null);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            var entry = button == 0 ? entryAt(mouseX, mouseY) : null;
            if (entry != null) {
                playButtonClickSound();
                ItemGuides.openPage(entry.guide);
                close.run();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }
}
