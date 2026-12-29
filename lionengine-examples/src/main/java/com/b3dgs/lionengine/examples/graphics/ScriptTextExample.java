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

import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.TextPictures;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a menu in Arabic, in Hebrew and in Hindi, and a line of help with the pictures of two buttons, a heart and a
 * face (REQ-TEXT-007, REQ-TEXT-008, ADR-0607, ADR-0608).
 *
 * <p>
 * The game draws these texts as any other: each font, loaded from its file with the characters of its language, joins
 * the letters, places the marks and orders the line from right to left by itself. Only the alignment is the choice of
 * the game: a menu read from right to left stands at the right of its box. The pictures are the cells of a sheet, each
 * given the characters it stands for: a character of the private use area for a button, the character of an emoji for
 * the others.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScriptTextExample
{
    /** Folder of the packaged files in the class path. */
    public static final String ROOT = TrueTypeFontExample.ROOT;
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 180;
    /** Width of the box of a menu, in pixels. */
    public static final int BOX_WIDTH = 104;
    /** Height of the box of a menu, in pixels. */
    public static final int BOX_HEIGHT = 120;
    /** Margin from the frame edges, in pixels. */
    public static final int MARGIN = 4;
    /** Size of the letters of the menus, in pixels per em. */
    public static final int SIZE = 16;
    /** Size of a picture, in pixels. */
    public static final int PICTURE = 14;
    /** Top of the line of help, in pixels. */
    public static final int HELP_Y = 152;
    /** Menu in Arabic: new game, options, exit. */
    public static final String ARABIC = "لعبة جديدة\nخيارات\nخروج";
    /** Menu in Hebrew. */
    public static final String HEBREW = "משחק חדש\nאפשרויות\nיציאה";
    /** Menu in Hindi. */
    public static final String HINDI = "नया खेल शुरू करें\nविकल्प\nबाहर निकलें";
    /** Characters of the button that jumps, chosen by the game in the private use area. */
    public static final String JUMP = String.valueOf((char) 0xE000);
    /** Characters of the button that fires. */
    public static final String FIRE = String.valueOf((char) 0xE001);
    /** Heart. */
    public static final String HEART = String.valueOf((char) 0x2764);
    /** Smiling face. */
    public static final String SMILE = Character.toString(0x1F642);
    /** Line of help. */
    public static final String HELP = JUMP + " Jump   " + FIRE + " Fire   " + HEART + " x3 " + SMILE;

    /** Key of the font of Arabic. */
    private static final ResourceKey ARABIC_FONT = new ResourceKey("fonts/noto-sans-arabic.ttf");
    /** Key of the font of Hebrew. */
    private static final ResourceKey HEBREW_FONT = new ResourceKey("fonts/noto-sans-hebrew.ttf");
    /** Key of the font of Hindi. */
    private static final ResourceKey HINDI_FONT = new ResourceKey("fonts/noto-sans-devanagari.ttf");
    /** Key of the pictures. */
    private static final ResourceKey ICONS = new ResourceKey("fonts/icons.png");
    /** Most lines of a menu. */
    private static final int LINES = 3;

    /**
     * Private constructor.
     */
    private ScriptTextExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the font of a language with the characters of its texts.
     *
     * @param loader The loader.
     * @param sheets The group of the images.
     * @param font The key of the font file.
     * @param text The texts of the language.
     * @return The font.
     */
    private static BitmapFont load(TrueTypeLoader loader, SheetGroup sheets, ResourceKey font, String text)
    {
        return loader.load(sheets, font, font, new TrueTypeSettings(SIZE, text));
    }

    /**
     * Draws a menu in a box.
     *
     * @param commands The command buffer of the frame.
     * @param font The font of the language.
     * @param text The menu.
     * @param align The alignment.
     * @param x The left edge of the box.
     */
    private static void drawMenu(CommandBuffer commands, BitmapFont font, String text, TextAlign align, int x)
    {
        final TextBox box = new TextBox(font, BOX_WIDTH, BOX_HEIGHT, LINES);
        box.setAlign(align);
        box.draw(commands, text, 0, x, MARGIN);
    }

    /**
     * Loads the fonts and the pictures, draws one frame of text and releases them.
     *
     * @param resources The resources holding the folder {@code fonts}.
     * @param images The image cache of the game.
     * @param commands The command buffer of the frame.
     */
    public static void run(Resources resources, ImageCache images, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(images);
        final TrueTypeLoader loader = new TrueTypeLoader(resources);
        // #region scripts
        final BitmapFont arabic = load(loader, sheets, ARABIC_FONT, ARABIC);
        final BitmapFont hebrew = load(loader, sheets, HEBREW_FONT, HEBREW);
        final BitmapFont hindi = load(loader, sheets, HINDI_FONT, HINDI);
        drawMenu(commands, hindi, HINDI, TextAlign.LEFT, MARGIN);
        drawMenu(commands, hebrew, HEBREW, TextAlign.RIGHT, MARGIN + BOX_WIDTH);
        drawMenu(commands, arabic, ARABIC, TextAlign.RIGHT, MARGIN + 2 * BOX_WIDTH);
        // #endregion scripts
        // #region pictures
        final TextPictures pictures = new TextPictures(sheets.add(ICONS, ICONS, new SheetGrid(PICTURE, PICTURE)),
                                                       List.of(JUMP, FIRE, HEART, SMILE));
        final BitmapFont latin = load(loader, sheets, TrueTypeFontExample.FONT, TrueTypeSettings.LATIN);
        final TextBox help = new TextBox(latin.withPictures(pictures), WIDTH, HEIGHT - HELP_Y, 1);
        help.setAlign(TextAlign.CENTER);
        help.draw(commands, HELP, 0, 0.0, HELP_Y);
        // #endregion pictures
        sheets.release();
    }
}
