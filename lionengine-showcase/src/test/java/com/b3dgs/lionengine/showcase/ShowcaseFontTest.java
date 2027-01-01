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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the proportional font packaged with each showcase game (ADR-0195 decision 8): it has a glyph for every character
 * of {@link GameText#CHARACTERS}, accented capitals and inverted marks included, so that no localized text is drawn
 * with a missing glyph.
 */
final class ShowcaseFontTest
{
    /** Folder of the games, in the resources. */
    private static final String ROOT = "com/b3dgs/lionengine/showcase/";
    /** Key of the font file of every game. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");

    /**
     * Every character of the games has a glyph in the font of each game, and an accented capital is drawn with its mark
     * above the line of its capital.
     *
     * @param game The game folder.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "rally", "reef", "meadow", "nebula", "hollow", "bog", "coast", "fell", "ridge", "launcher"
    })
    void testCharacters(String game)
    {
        final Resources resources = new Resources(new ClassPathProvider(getClass().getClassLoader(), ROOT + game));
        final ImageCache cache = new ImageCache(resources, new RecordingBackend());
        final BitmapFont font = new FontLoader(resources).load(new SheetGroup(cache), FONT);

        // The space has no glyph: it only advances
        for (int i = 1; i < GameText.CHARACTERS.length(); i++)
        {
            assertNotEquals(BitmapFont.NO_GLYPH, font.getGlyph(GameText.CHARACTERS.charAt(i)), game);
        }
        final CommandBuffer commands = new CommandBuffer(64, 64, 4);
        font.draw(commands, "E" + (char) 0xC9, 10, 20, new TextStyle());
        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(7, command.getSourceHeight());
        assertEquals(21.0F, command.getY());
        commands.readEntry(1, command);
        assertEquals(9, command.getSourceHeight());
        assertEquals(19.0F, command.getY());
    }
}
