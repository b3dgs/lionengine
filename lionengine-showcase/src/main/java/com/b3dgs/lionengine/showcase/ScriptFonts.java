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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The fonts of the languages whose letters the bitmap fonts of the games lack: Arabic, Hebrew and Hindi, drawn from a
 * TrueType file when the game starts, once for each size of its texts, so that their fine letters are never scaled
 * (REQ-TEXT-007, ADR-0621).
 *
 * <p>
 * The engine joins the letters, places the marks and orders a line from right to left; the screens keep the places they
 * have in the other languages.
 * </p>
 *
 * @param small The font of the texts of scale 1.
 * @param middle The font of the texts of scale 2.
 * @param large The font of the texts of scale 3 or more.
 * @since 11.0.0
 */
public record ScriptFonts(BitmapFont small, BitmapFont middle, BitmapFont large)
{
    /** The characters: ASCII, then the letters and marks of Arabic, Hebrew and Hindi. */
    public static final String CHARACTERS = TrueTypeSettings.ASCII
                                            + TrueTypeSettings.range((char) 0x0621, (char) 0x063A)
                                            + TrueTypeSettings.range((char) 0x0641, (char) 0x0652)
                                            + TrueTypeSettings.range((char) 0x05D0, (char) 0x05EA)
                                            + TrueTypeSettings.range((char) 0x0901, (char) 0x0939)
                                            + TrueTypeSettings.range((char) 0x093C, (char) 0x094D)
                                            + (char) 0x060C
                                            + (char) 0x061F;
    /** Size of the letters of scale 1, in pixels per em. */
    private static final int SMALL_SIZE = 13;
    /** Size of the letters of scale 2, in pixels per em. */
    private static final int MIDDLE_SIZE = 18;
    /** Size of the letters of the largest texts, in pixels per em. */
    private static final int LARGE_SIZE = 34;

    /**
     * Draws the letters of the three fonts.
     *
     * @param resources The resources of the game.
     * @param sheets The sheet group the fonts join, which releases them.
     * @param file The TrueType file.
     * @return The fonts.
     */
    public static ScriptFonts load(Resources resources, SheetGroup sheets, ResourceKey file)
    {
        final TrueTypeLoader loader = new TrueTypeLoader(resources);
        return new ScriptFonts(load(loader, sheets, file, SMALL_SIZE),
                               load(loader, sheets, file, MIDDLE_SIZE),
                               load(loader, sheets, file, LARGE_SIZE));
    }

    /**
     * Draws the letters of a font.
     *
     * @param loader The loader.
     * @param sheets The sheet group.
     * @param file The TrueType file.
     * @param size The size of the letters, in pixels per em.
     * @return The font.
     */
    private static BitmapFont load(TrueTypeLoader loader, SheetGroup sheets, ResourceKey file, int size)
    {
        final ResourceKey id = new ResourceKey("fonts/script-" + size);
        return loader.load(sheets, id, file, new TrueTypeSettings(size, CHARACTERS));
    }

    /**
     * Returns the font of the texts of a scale.
     *
     * @param scale The scale of the bitmap font.
     * @return The font.
     */
    public BitmapFont get(int scale)
    {
        return switch (scale)
        {
            case 1 -> small;
            case 2 -> middle;
            default -> large;
        };
    }
}
