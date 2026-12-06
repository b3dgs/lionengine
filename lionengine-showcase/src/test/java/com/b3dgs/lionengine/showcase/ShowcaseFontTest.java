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

import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the proportional fonts of the showcase games (ADR-0204 decision 5, ADR-0195): the font each game draws its
 * texts with has a glyph of its own for every character of {@link GameText#CHARACTERS}, so that no accented capital
 * of the six languages is drawn as the glyph of a missing character.
 */
final class ShowcaseFontTest
{
    /** Start of the folders of the showcase in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/showcase/";
    /** The font file of a game. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** The character drawn for a missing one. */
    private static final char MISSING = '?';

    /**
     * Every character of the texts but the space and the question mark has a glyph other than the one of the question
     * mark.
     *
     * @param folder The folder of the game, under the showcase package.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "reef", "meadow", "nebula", "hollow"
    })
    void testCharacters(String folder)
    {
        final Resources resources = new Resources(new ClassPathProvider(ShowcaseFontTest.class.getClassLoader(),
                                                                        ROOT + folder));
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        final BitmapFont font = new FontLoader(resources).load(sheets, FONT);
        final int missing = font.getGlyph(MISSING);

        for (final char character : GameText.CHARACTERS.toCharArray())
        {
            if (character != ' ' && character != MISSING)
            {
                assertNotEquals(missing, font.getGlyph(character), folder + " " + character);
                assertNotEquals(BitmapFont.NO_GLYPH, font.getGlyph(character), folder + " " + character);
            }
        }
    }
}
