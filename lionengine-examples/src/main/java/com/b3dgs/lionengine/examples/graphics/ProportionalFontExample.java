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
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a title, a line of text and a score with a proportional font read from its BMFont file (REQ-TEXT-002,
 * ADR-0195).
 *
 * <p>
 * The font file {@code fonts/proportional.fnt} and its page image {@code fonts/proportional.png} are packaged with the
 * classes, under the folder {@link #ROOT} ({@link #createResources()}). A {@link FontLoader} reads the file, adds the
 * page image to a {@link SheetGroup} under the key of the file, and returns a {@link BitmapFont} whose glyphs have
 * their own widths: {@code i} and {@code l} are 1 pixel wide, {@code m} and {@code w} 5, each advancing by its width
 * plus 1. The pairs {@code To} and {@code VA} of the title move closer by their kerning amount. The score is appended
 * to a {@link StringBuilder} created once and drawn without copying it, so a frame allocates nothing; the sheet is
 * released with its group.
 * </p>
 *
 * @since 11.0.0
 */
public final class ProportionalFontExample
{
    /** Folder of the packaged files in the class path. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/graphics";
    /** Key of the font file, in the game data. */
    public static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Layer of the text, above the game. */
    public static final int LAYER = 10;
    /** Title, centered. */
    public static final String TITLE = "Tomb of VALOR";
    /** Line of text, from the left margin. */
    public static final String LINE = "Each glyph has its own width: il and mw.";
    /** Score label, at the left margin. */
    public static final String LABEL = "Score";
    /** Score drawn by the example, at the right margin. */
    public static final int SCORE = 1250;
    /** Scale of the title. */
    public static final int TITLE_SCALE = 2;
    /** Top of the title, in pixels. */
    public static final int TITLE_Y = 40;
    /** Top of the line of text, in pixels. */
    public static final int LINE_Y = 80;
    /** Margin from the frame edges, in pixels. */
    public static final int MARGIN = 4;

    /** Gold, packed ARGB. */
    private static final int GOLD = 0xFFFFD34D;
    /** White, packed ARGB: the colors of the glyphs. */
    private static final int WHITE = CommandBuffer.NO_TINT;
    /** Capacity of the score buffer. */
    private static final int DIGITS = 8;

    /**
     * Private constructor.
     */
    private ProportionalFontExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the resources of the example: the files of {@link #ROOT}, packaged with the classes.
     *
     * @return The resources holding {@link #FONT} and its page image.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(ProportionalFontExample.class.getClassLoader(), ROOT));
    }

    /**
     * Loads the font, draws one frame of text and releases the font.
     *
     * @param resources The resources holding {@link #FONT} and its page image.
     * @param textures The texture store of the render backend.
     * @param commands The command buffer of the frame.
     * @return The width of the title in pixels, at its scale.
     */
    public static int run(Resources resources, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, textures));
        final BitmapFont font = new FontLoader(resources).load(sheets, FONT);
        final TextStyle style = new TextStyle().layer(LAYER);
        final StringBuilder score = new StringBuilder(DIGITS);

        font.draw(commands, TITLE, WIDTH / 2.0, TITLE_Y, style.align(TextAlign.CENTER).scale(TITLE_SCALE).tint(GOLD));
        font.draw(commands, LINE, MARGIN, LINE_Y, style.align(TextAlign.LEFT).scale(1).tint(WHITE));
        font.draw(commands, LABEL, MARGIN, MARGIN, style);
        score.setLength(0);
        score.append(SCORE);
        font.draw(commands, score, (double) WIDTH - MARGIN, MARGIN, style.align(TextAlign.RIGHT));

        final int titleWidth = font.getWidth(TITLE, TITLE_SCALE);
        sheets.release();
        return titleWidth;
    }
}
