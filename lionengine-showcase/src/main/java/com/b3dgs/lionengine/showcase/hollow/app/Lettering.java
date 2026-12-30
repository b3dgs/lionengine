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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The fonts of the game. The large messages of a hunt are drawn from a TrueType file when the game starts, at the size
 * they are shown at (ADR-0619).
 *
 * @param text The font of the texts.
 * @param message The font of the large messages of a hunt.
 */
record Lettering(BitmapFont text, BitmapFont message)
{
    /** The font of the texts, a proportional BMFont (ADR-0195). */
    private static final ResourceKey PIXEL_FONT = new ResourceKey("fonts/proportional.fnt");
    /** The font file of the messages. */
    private static final ResourceKey FILE = new ResourceKey("fonts/cinzel-bold.ttf");
    /** Id of the sheet of the letters of the messages. */
    private static final ResourceKey ID = new ResourceKey("fonts/message");
    /** Size of the letters of the messages, in pixels per em. */
    private static final int SIZE = 34;

    /**
     * Loads the font of the texts and draws the letters of the messages.
     *
     * @param resources The resources of the game.
     * @param sheets The sheet group the fonts join, which releases them.
     * @return The fonts, with the characters of the texts of the game.
     */
    static Lettering load(Resources resources, SheetGroup sheets)
    {
        final TrueTypeSettings settings = new TrueTypeSettings(SIZE, GameText.CHARACTERS);
        return new Lettering(new FontLoader(resources).load(sheets, PIXEL_FONT),
                             new TrueTypeLoader(resources).load(sheets, ID, FILE, settings));
    }
}
