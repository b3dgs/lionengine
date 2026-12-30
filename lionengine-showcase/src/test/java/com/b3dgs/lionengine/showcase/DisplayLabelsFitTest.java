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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Regression test of the display rows of the menus: in every language and in the font and the row width of every game,
 * the label of the screen mode and of the resolution, the longest value and the markers around it fit in the row, the
 * resolution with a refresh rate of three digits included (ADR-0378).
 */
final class DisplayLabelsFitTest
{
    /** Start of the folders of the showcase in the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/showcase/";
    /** The font of a game. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Scale of the text of the menus. */
    private static final int SCALE = 2;
    /** Room of the markers around a chosen value: the gap and the marker before it, and a space after the label. */
    private static final String MARKER = "< ";
    /** The longest resolutions offered: a large display mode at a fast refresh rate. */
    private static final List<String> RESOLUTIONS = List.of("2560X1440@144", "3840X2160@240", "1920X1080@60");

    /**
     * Reads the common strings of a language.
     *
     * @param language The language.
     * @return The table.
     */
    private static StringTable read(Language language)
    {
        final ClassLoader classes = DisplayLabelsFitTest.class.getClassLoader();
        final StringTableLoader loader = new StringTableLoader(new Resources(new ClassPathProvider(classes,
                                                                                                    ROOT + "common")));
        return loader.load(new ResourceKey(GameStrings.FOLDER
                                           + GameStrings.COMMON
                                           + language.getTag()
                                           + GameStrings.EXTENSION));
    }

    /**
     * Creates the test.
     */
    DisplayLabelsFitTest()
    {
        super();
    }

    /**
     * The display rows fit in the row width of a game, the value column minus the label column of its layout.
     *
     * @param game The package of the game.
     * @param width The width of a row of its menu, in pixels.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "rally, 368", "reef, 340", "meadow, 320", "nebula, 310", "hollow, 320", "bog, 320", "coast, 320", "fell, 340",
        "ridge, 340"
    })
    void testDisplayRowsFit(String game, int width)
    {
        final Resources resources = new Resources(new ClassPathProvider(getClass().getClassLoader(), ROOT + game));
        final BitmapFont font = new FontLoader(resources).load(new SheetGroup(new ImageCache(resources,
                                                                                              new RecordingBackend())),
                                                               FONT);
        final int markers = font.getWidth(MARKER, SCALE) + 5 * SCALE;
        for (final Language language : Language.EVERY_GAME)
        {
            final StringTable strings = read(language);
            final int screen = font.getWidth(strings.get("option.display"), SCALE);
            for (final String mode : List.of("display.windowed", "display.full_window", "display.full_screen"))
            {
                final String value = strings.get(mode);
                assertTrue(screen + markers + font.getWidth(value, SCALE) <= width,
                           game + ' ' + language + ' ' + value);
            }
            final int resolution = font.getWidth(strings.get("option.resolution"), SCALE);
            final String desktop = strings.get(DisplayOptions.KEY_DESKTOP);
            assertTrue(resolution + markers + font.getWidth(desktop, SCALE) <= width, game + ' ' + language + ' ' + desktop);
            for (final String value : RESOLUTIONS)
            {
                assertTrue(resolution + markers + font.getWidth(value, SCALE) <= width,
                           game + ' ' + language + ' ' + value);
            }
        }
    }
}
