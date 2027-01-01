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
package com.b3dgs.lionengine.showcase.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the catalog of the launcher: every game of the showcase is in it, with its picture and its description.
 */
final class CatalogGameTest
{
    /** The folders of the files of the showcase, from the folder of the module. */
    private static final File FILES = new File("src/main/resources/com/b3dgs/lionengine/showcase");
    /** The folders that are of no game. */
    private static final List<String> SHARED = List.of("common", "launcher");

    /** The files of the launcher. */
    private final Resources resources = PackagedResources.create(CatalogGame.class);

    /**
     * Creates the test.
     */
    CatalogGameTest()
    {
        super();
    }

    /**
     * The catalog has a game for each folder of the showcase, and no other: a game added without the launcher fails
     * here.
     */
    @Test
    void testEveryGame()
    {
        final Set<String> folders = new TreeSet<>(Arrays.asList(FILES.list()));
        folders.removeAll(SHARED);
        final Set<String> catalog = new TreeSet<>();
        for (final CatalogGame game : CatalogGame.values())
        {
            catalog.add(game.getFolder());
        }
        assertEquals(folders, catalog);
    }

    /**
     * A game has a picture of the size of the frame.
     *
     * @param game The game.
     */
    @ParameterizedTest
    @EnumSource
    void testCover(CatalogGame game)
    {
        final Image cover = new ImageCache(resources, new RecordingBackend()).load(game.getCover());
        assertEquals(640, cover.getWidth());
        assertEquals(360, cover.getHeight());
    }

    /**
     * A game has a description and the name of its kind in every language.
     *
     * @param game The game.
     */
    @ParameterizedTest
    @EnumSource
    void testDescription(CatalogGame game)
    {
        final GameStrings strings = new GameStrings(resources);
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            assertTrue(strings.getTable().getKeys().contains(game.getDescriptionKey()), language + " " + game);
            assertTrue(strings.getTable().getKeys().contains(game.getKind().getKey()), language + " " + game);
        }
    }

    /**
     * The colored words of a title make the whole title, and a game without them has a picture of its title.
     *
     * @param game The game.
     */
    @ParameterizedTest
    @EnumSource
    void testTitle(CatalogGame game)
    {
        if (game.getTitleWords().isEmpty())
        {
            final Image title = new ImageCache(resources, new RecordingBackend()).load(game.getTitlePicture());
            assertTrue(title.getWidth() <= 576, () -> game + " " + title.getWidth());
        }
        else
        {
            final StringBuilder whole = new StringBuilder();
            game.getTitleWords().forEach(word -> whole.append(word.text()));
            assertEquals(game.getLabel(), whole.toString());
        }
    }

    /**
     * A game is found by its identifier, its title in small letters with dashes.
     */
    @Test
    void testFind()
    {
        assertEquals("bog-and-bone", CatalogGame.BOG_AND_BONE.getIdentifier());
        assertEquals("BOG AND BONE", CatalogGame.BOG_AND_BONE.getLabel());
        for (final CatalogGame game : CatalogGame.values())
        {
            assertSame(game, CatalogGame.find(game.getIdentifier()));
        }
        assertNull(CatalogGame.find("no-game"));
    }
}
