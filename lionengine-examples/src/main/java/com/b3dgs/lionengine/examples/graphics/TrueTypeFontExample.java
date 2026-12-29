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
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a title and a paragraph with a TrueType font read while the game runs (REQ-TEXT-005, ADR-0606).
 *
 * <p>
 * The font file {@code fonts/free-sans.ttf} is packaged with the classes, under the folder {@link #ROOT}, which the
 * game serves as its resources. A {@link TrueTypeLoader} draws it twice, once per size, each time into an image added
 * to a {@link SheetGroup} under an id of its own: the title with the characters of its text only, the paragraph with
 * the Latin letters of every language of Europe. Both are a {@link BitmapFont}, drawn as any other; the images are
 * released with their group.
 * </p>
 *
 * @since 11.0.0
 */
public final class TrueTypeFontExample
{
    /** Folder of the packaged files in the class path. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/graphics";
    /** Key of the font file, in the game data. */
    public static final ResourceKey FONT = new ResourceKey("fonts/free-sans.ttf");
    /** Id of the font of the title. */
    public static final ResourceKey TITLE_ID = new ResourceKey("fonts/title");
    /** Id of the font of the paragraph. */
    public static final ResourceKey TEXT_ID = new ResourceKey("fonts/text");
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 180;
    /** Title, centered. */
    public static final String TITLE = "Tomb of VALOR";
    /** Size of the title, in pixels per em. */
    public static final int TITLE_SIZE = 32;
    /** Top of the title, in pixels. */
    public static final int TITLE_Y = 16;
    /** Paragraph, wrapped. */
    public static final String TEXT = "Any size, any language of Europe: Straße, Ångström, Łódź, façade.";
    /** Size of the paragraph, in pixels per em. */
    public static final int TEXT_SIZE = 14;
    /** Top of the paragraph, in pixels. */
    public static final int TEXT_Y = 72;
    /** Margin from the frame edges, in pixels. */
    public static final int MARGIN = 16;

    /** Gold, packed ARGB. */
    private static final int GOLD = 0xFFFFD34D;
    /** Most lines of the paragraph. */
    private static final int LINES = 4;

    /**
     * Private constructor.
     */
    private TrueTypeFontExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the fonts, draws one frame of text and releases the fonts.
     *
     * @param resources The resources holding {@link #FONT}.
     * @param images The image cache of the game.
     * @param commands The command buffer of the frame.
     * @return The number of lines of the paragraph.
     */
    public static int run(Resources resources, ImageCache images, CommandBuffer commands)
    {
        // #region load
        final SheetGroup sheets = new SheetGroup(images);
        final TrueTypeLoader loader = new TrueTypeLoader(resources);
        final BitmapFont title = loader.load(sheets, TITLE_ID, FONT, new TrueTypeSettings(TITLE_SIZE, TITLE));
        final BitmapFont text = loader.load(sheets,
                                            TEXT_ID,
                                            FONT,
                                            new TrueTypeSettings(TEXT_SIZE, TrueTypeSettings.LATIN));
        // #endregion load
        title.draw(commands, TITLE, WIDTH / 2.0, TITLE_Y, new TextStyle().align(TextAlign.CENTER).tint(GOLD));
        final TextBox box = new TextBox(text, WIDTH - 2 * MARGIN, HEIGHT - TEXT_Y, LINES);
        box.draw(commands, TEXT, 0, MARGIN, TEXT_Y);

        final int lines = box.getLineCount();
        sheets.release();
        return lines;
    }
}
