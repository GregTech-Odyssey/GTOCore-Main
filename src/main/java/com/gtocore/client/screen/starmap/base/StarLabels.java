package com.gtocore.client.screen.starmap.base;

import com.gregtechceu.gtceu.uipro.render.UIText;

import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;

@OnlyIn(Dist.CLIENT)
public final class StarLabels {

    private static final int MAX_ENTRIES = 4096;

    private final Reference2IntOpenHashMap<Component> widths = new Reference2IntOpenHashMap<>();
    private int generation = Integer.MIN_VALUE;

    public StarLabels() {
        widths.defaultReturnValue(-1);
    }

    public int width(Component text) {
        if (generation != UIText.generation() || widths.size() >= MAX_ENTRIES) {
            widths.clear();
            generation = UIText.generation();
        }
        int width = widths.getInt(text);
        if (width < 0) {
            width = UIText.width(text);
            widths.put(text, width);
        }
        return width;
    }

    /** One row per label, in priority order. */
    static final class Placement {

        private final int[] bounds;
        private int used;

        Placement(int capacity) {
            bounds = new int[capacity * 3];
        }

        void clear() {
            used = 0;
        }

        boolean draw(PixelPen pen, Component name, int x, int top, int color) {
            int half = pen.width(name) / 2 + 3;
            for (int i = 0; i < used; i += 3) {
                if (Math.abs(top - bounds[i + 2]) < 12 && x + half > bounds[i] && x - half < bounds[i + 1]) return false;
            }
            bounds[used++] = x - half;
            bounds[used++] = x + half;
            bounds[used++] = top;
            pen.label(name, pen.x(x), pen.y(top), color);
            return true;
        }
    }
}
