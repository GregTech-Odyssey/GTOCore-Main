package com.gtocore.common.machine.multiblock.electric;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;

/** 与 WidgetIconAtlas 的 16 像素配置按钮共用留白和开关色约定。 */
enum AqueousReactorIcon implements IGuiTexture {

    VENT_OFF(0xFF495158, 0xFF939CA1),
    VENT_ON(0xFF854117, 0xFFFFAB35),
    WATER_OFF(0xFF495158, 0xFF939CA1),
    WATER_ON(0xFF125789, 0xFF36CCFF),
    WATER_EMPTY(0xFF6A7074, 0xFFB1B7BC);

    private final int edge, fill;

    AqueousReactorIcon(int edge, int fill) {
        this.edge = edge;
        this.fill = fill;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void draw(GuiGraphics graphics, int mouseX, int mouseY, float left, float top, int width, int height) {
        int x = (int) left + width / 2, y = (int) top + (height - 12) / 2;
        if (this == VENT_ON || this == VENT_OFF) {
            // 管路中央向上排气。
            graphics.fill(x - 6, y + 8, x + 6, y + 12, edge);
            graphics.fill(x - 5, y + 9, x + 5, y + 11, fill);
            graphics.fill(x - 3, y + 7, x + 3, y + 12, edge);
            graphics.fill(x - 2, y + 8, x + 2, y + 11, fill);
            graphics.fill(x - 2, y + 3, x + 2, y + 7, edge);
            for (int i = 0; i < 4; i++) graphics.fill(x - i - 1, y + i, x + i + 1, y + i + 1, edge);
            graphics.fill(x - 1, y + 1, x + 1, y + 6, fill);
            graphics.fill(x - 2, y + 2, x + 2, y + 3, fill);
        } else {
            // 水滴。红色斜线表示缺水锁定，和手动关闭的灰色水滴分开。
            graphics.fill(x - 1, y, x + 1, y + 12, edge);
            graphics.fill(x - 2, y + 2, x + 2, y + 12, edge);
            graphics.fill(x - 3, y + 4, x + 3, y + 11, edge);
            graphics.fill(x - 4, y + 5, x + 4, y + 10, edge);
            graphics.fill(x - 5, y + 6, x + 5, y + 9, edge);
            graphics.fill(x - 1, y + 3, x + 1, y + 11, fill);
            graphics.fill(x - 2, y + 5, x + 2, y + 10, fill);
            graphics.fill(x - 3, y + 6, x + 3, y + 9, fill);
            graphics.fill(x - 4, y + 7, x + 4, y + 8, fill);
            if (this == WATER_EMPTY) {
                for (int i = 0; i < 10; i++) graphics.fill(x + 4 - i, y + i + 1, x + 6 - i, y + i + 3, 0xFFC23F37);
            }
        }
    }
}
