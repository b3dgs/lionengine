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
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.VerticalAlign;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a dialogue box that pages through a long text, a centered title and a right-aligned label with
 * {@link TextBox}es over the proportional font of {@link ProportionalFontExample} (REQ-TEXT-003, ADR-0195).
 *
 * <p>
 * The dialogue box wraps {@link #DIALOGUE} at its spaces to {@link #BOX_WIDTH} pixels, and lays out as many lines as
 * fit {@link #BOX_HEIGHT} pixels with a spacing of {@link #SPACING} pixel: a page. The game remembers where the page
 * starts; the next page starts at {@link TextBox#getEnd()}, and the last page ends at the length of the text. The
 * title box centers its line in the width of the frame at scale 2; the label box writes {@link #MORE} or {@link #DONE}
 * against its right edge, under the dialogue. A game creates its boxes once with the font; each call lays the text out
 * again into the line arrays of the box, so a frame allocates nothing. The sheet of the font is released with its
 * group.
 * </p>
 *
 * @since 11.0.0
 */
public final class TextBoxExample
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Layer of the text, above the game. */
    public static final int LAYER = 10;
    /** Title, centered in the frame. */
    public static final String TITLE = "The Lighthouse";
    /** Text of the dialogue, longer than one page. */
    public static final String DIALOGUE = """
            The lamp on the cliff has burned for a hundred winters.
            Every night the keeper climbs the stairs, counts the ships and writes their names in a book that \
            nobody reads. Tonight the sea is calm, and a small boat with no name waits below the rocks.

            Will you go down to meet it?""";
    /** Label of a page followed by another. */
    public static final String MORE = "More...";
    /** Label of the last page. */
    public static final String DONE = "End";
    /** Left edge of the dialogue box, in pixels. */
    public static final int BOX_X = 60;
    /** Top edge of the dialogue box, in pixels. */
    public static final int BOX_Y = 100;
    /** Width of the dialogue box, in pixels. */
    public static final int BOX_WIDTH = 200;
    /** Height of the dialogue box, in pixels: four lines of 10 pixels and three spacings. */
    public static final int BOX_HEIGHT = 43;
    /** Extra pixels between two lines of the dialogue. */
    public static final int SPACING = 1;
    /** Top edge of the title box, in pixels. */
    public static final int TITLE_Y = 16;
    /** Height of the title box, in pixels. */
    public static final int TITLE_HEIGHT = 30;
    /** Scale of the title. */
    public static final int TITLE_SCALE = 2;
    /** Top edge of the label box, under the dialogue box, in pixels. */
    public static final int LABEL_Y = 148;

    /** Gold, packed ARGB. */
    private static final int GOLD = 0xFFFFD34D;
    /** Pale blue, packed ARGB. */
    private static final int BLUE = 0xFF9AD0FF;
    /** Most lines of the dialogue box. */
    private static final int DIALOGUE_LINES = 4;
    /** Height of a box of one line, in pixels. */
    private static final int LINE_HEIGHT = 10;

    /**
     * Private constructor.
     */
    private TextBoxExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the font and draws one frame: the title, the page of the dialogue starting at an index, and its label; then
     * releases the font.
     *
     * @param resources The resources holding the font of {@link ProportionalFontExample#FONT} and its page image
     *            ({@link ProportionalFontExample#createResources()}).
     * @param textures The texture store of the render backend.
     * @param commands The command buffer of the frame.
     * @param start The index where the page starts in {@link #DIALOGUE}: {@code 0}, then the value returned for the
     *            previous page.
     * @return The index where the next page starts, the length of {@link #DIALOGUE} after the last page.
     */
    public static int run(Resources resources, TextureStore textures, CommandBuffer commands, int start)
    {
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, textures));
        final BitmapFont font = new FontLoader(resources).load(sheets, ProportionalFontExample.FONT);

        final TextBox title = new TextBox(font, WIDTH, TITLE_HEIGHT, 1);
        title.setAlign(TextAlign.CENTER);
        title.setVerticalAlign(VerticalAlign.MIDDLE);
        title.setScale(TITLE_SCALE);
        title.setTint(GOLD);
        title.setLayer(LAYER);
        final TextBox dialogue = new TextBox(font, BOX_WIDTH, BOX_HEIGHT, DIALOGUE_LINES);
        dialogue.setSpacing(SPACING);
        dialogue.setLayer(LAYER);
        final TextBox label = new TextBox(font, BOX_WIDTH, LINE_HEIGHT, 1);
        label.setAlign(TextAlign.RIGHT);
        label.setTint(BLUE);
        label.setLayer(LAYER);

        title.draw(commands, TITLE, 0, 0.0, TITLE_Y);
        dialogue.draw(commands, DIALOGUE, start, BOX_X, BOX_Y);
        final int end = dialogue.getEnd();
        final String next;
        if (end < DIALOGUE.length())
        {
            next = MORE;
        }
        else
        {
            next = DONE;
        }
        label.draw(commands, next, 0, BOX_X, LABEL_Y);

        sheets.release();
        return end;
    }
}
