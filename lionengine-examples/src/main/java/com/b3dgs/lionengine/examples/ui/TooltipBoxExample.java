/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.examples.ui;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.TooltipBox;
import com.b3dgs.lionengine.ui.TooltipLines;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * A box of the game in the look of its menus: the name of a town in gold and what is known of it, drawn above a point
 * of a map (REQ-UI-007, REQ-DOC-001, ADR-0477).
 *
 * <p>
 * The widgets of a screen and the items of an inventory show their tooltips by themselves; a game that has something
 * else to describe, a town, a unit, a tile, gives its {@link TooltipLines} to a {@link TooltipBox} over its
 * {@link UiTheme}, asks the size of the box and places it, here centered above the point. The font and the theme are
 * those of {@link MenuExample}. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class TooltipBoxExample
{
    /** Layer of the box; the lines are drawn on the layer above. */
    public static final int LAYER = 20;
    /** Horizontal position of the town, in pixels of the frame. */
    public static final int TOWN_X = 160;
    /** Vertical position of the town, in pixels of the frame. */
    public static final int TOWN_Y = 90;
    /** Color of what is known of the town. */
    public static final int GRAY = 0xFFC0C0C0;

    /** The lines of the town. */
    private static final TooltipLines TOWN = new TownLines(List.of("NORTH TOWN", "2 SHOPS", "THE GATE IS CLOSED"));

    /**
     * Private constructor.
     */
    private TooltipBoxExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Draws the box of the town in one frame, then releases the font and closes the shapes.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the fill of the box.
     * @param commands The command buffer of the frame.
     * @return The height of the box, in pixels.
     */
    public static int run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final UiTheme theme = TitleMenu.createTheme(sheets);
        final int height;
        try (Shapes shapes = new Shapes(textures);
             TooltipBox box = new TooltipBox(theme, cache, shapes))
        {
            height = box.getHeight(TOWN);
            final int left = TOWN_X - box.getWidth(TOWN) / 2;
            box.draw(commands, TOWN, left, TOWN_Y - height, LAYER, LAYER + 1);
        }
        sheets.release();
        return height;
    }

    /**
     * The lines of a town: its name in gold, then what is known of it.
     *
     * @param texts The texts, the name first.
     */
    private record TownLines(List<String> texts) implements TooltipLines
    {
        @Override
        public int size()
        {
            return texts.size();
        }

        @Override
        public CharSequence getText(int index)
        {
            return texts.get(index);
        }

        @Override
        public int getColor(int index)
        {
            return index == 0 ? MenuExample.GOLD : GRAY;
        }
    }
}
