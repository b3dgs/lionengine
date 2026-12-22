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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws the heads-up display of a game with a bitmap font: a title centered, a label on the left and a score on the
 * right, written each frame into a reused buffer (REQ-SPRITE-011, ADR-0111).
 *
 * <p>
 * The font image is a grid of 8 by 8 pixel glyphs, one per character, here the space, the upper-case letters and the
 * digits, in that order: a {@link SheetGroup} cuts it into a sheet, and a {@link BitmapFont} names the character of
 * each cell and the advance of a character (6 pixels). The font draws one render command per character, scaled by a
 * whole factor and tinted; the position of a text is its top edge and its left edge, center or right edge
 * ({@link TextAlign}). Lower-case letters are drawn upper case, since the font has no lower-case glyph. The score is
 * appended to a {@link StringBuilder} created once, and drawn without copying it, so a frame allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class BitmapFontExample
{
    /** Key of the font image, in the game data: 16 by 3 cells of 8 by 8 pixels. */
    public static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/hud.png");
    /** Id of the font sheet. */
    public static final ResourceKey FONT = new ResourceKey("sheets/hud");
    /** Characters of the font cells, in cell order. */
    public static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Layer of the heads-up display, above the game. */
    public static final int LAYER = 10;
    /** Score drawn by the example. */
    public static final int SCORE = 1250;

    /** Size of a glyph cell in pixels. */
    private static final int CELL = 8;
    /** Horizontal advance of a character in pixels. */
    private static final int ADVANCE = 6;
    /** Title. */
    private static final String TITLE = "Pearl Run";
    /** Score label. */
    private static final String LABEL = "SCORE";
    /** Margin from the frame edges, in pixels. */
    private static final int MARGIN = 4;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 3;
    /** Top of the title, in pixels. */
    private static final int TITLE_Y = 40;
    /** Gold, packed ARGB. */
    private static final int GOLD = 0xFFFFD34D;
    /** White, packed ARGB: the colors of the glyphs. */
    private static final int WHITE = CommandBuffer.NO_TINT;

    /**
     * Private constructor.
     */
    private BitmapFontExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Draws one frame of the display and releases the font.
     *
     * @param resources The resources holding {@link #FONT_IMAGE}.
     * @param textures The texture store of the render backend.
     * @param commands The command buffer of the frame.
     * @return The width of the title in pixels, at its scale.
     */
    public static int run(Resources resources, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, textures));
        final BitmapFont font = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(CELL, CELL)),
                                               CHARACTERS,
                                               ADVANCE);
        final TextStyle style = new TextStyle().layer(LAYER);
        final StringBuilder score = new StringBuilder(8);

        font.draw(commands, TITLE, WIDTH / 2.0, TITLE_Y, style.align(TextAlign.CENTER).scale(TITLE_SCALE).tint(GOLD));
        font.draw(commands, LABEL, MARGIN, MARGIN, style.align(TextAlign.LEFT).scale(1).tint(WHITE));
        score.setLength(0);
        score.append(SCORE);
        font.draw(commands, score, (double) WIDTH - MARGIN, MARGIN, style.align(TextAlign.RIGHT).scale(2));

        final int titleWidth = font.getWidth(TITLE, TITLE_SCALE);
        sheets.release();
        return titleWidth;
    }
}
