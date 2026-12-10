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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test that the images and the sounds packaged with the game are the ones {@link TicTacToeAssets} generates: the
 * pixels of each image and the bytes of each sound.
 *
 * <p>
 * To make the files again after a change of the generator, run this test with the system property
 * {@value TicTacToeAssets#PROPERTY} set to the folder of the files:
 * {@code mvn -B -pl lionengine-examples -am verify -Dtest=TicTacToeAssetsTest -Dsurefire.failIfNoSpecifiedTests=false
 * -Dlionengine.tutorial.assets=$PWD/lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples/tutorial/tictactoe}.
 * The test then writes the files first and compares them with what it wrote.
 * </p>
 */
final class TicTacToeAssetsTest
{
    /** The folder the files are written into, {@code null} to read them from the class path. */
    private static Path folder;

    /**
     * Writes the files when the system property {@value TicTacToeAssets#PROPERTY} names their folder.
     *
     * @throws IOException If a file cannot be written.
     */
    @BeforeAll
    static void writeIfAsked() throws IOException
    {
        final String property = System.getProperty(TicTacToeAssets.PROPERTY);
        if (property != null)
        {
            folder = Path.of(property);
            TicTacToeAssets.write(folder);
        }
    }

    /**
     * Opens a packaged file.
     *
     * @param key The key of the file.
     * @return The stream, owned by the caller.
     * @throws IOException If the file cannot be opened.
     */
    private static InputStream open(ResourceKey key) throws IOException
    {
        final InputStream input;
        if (folder == null)
        {
            input = TicTacToeAssetsTest.class.getClassLoader()
                                             .getResourceAsStream(TicTacToeScene.FOLDER + "/" + key.path());
        }
        else
        {
            input = Files.newInputStream(folder.resolve(key.path()));
        }
        assertNotNull(input, key::path);
        return input;
    }

    /**
     * Checks that a packaged image has the pixels of a generated one.
     *
     * @param key The key of the image.
     * @param expected The generated image.
     * @throws IOException If the image cannot be read.
     */
    private static void assertImage(ResourceKey key, PixelBuffer expected) throws IOException
    {
        try (InputStream input = open(key))
        {
            final PixelBuffer image = new PngDecoder().decode(input);
            assertEquals(expected.getWidth(), image.getWidth(), key::path);
            assertEquals(expected.getHeight(), image.getHeight(), key::path);
            assertArrayEquals(expected.copyPixels(), image.copyPixels(), key::path);
        }
    }

    /**
     * Checks that a packaged sound has the bytes of a generated one.
     *
     * @param key The key of the sound.
     * @param expected The generated file.
     * @throws IOException If the sound cannot be read.
     */
    private static void assertSound(ResourceKey key, byte[] expected) throws IOException
    {
        try (InputStream input = open(key))
        {
            assertArrayEquals(expected, input.readAllBytes(), key::path);
        }
    }

    /**
     * Creates the test.
     */
    TicTacToeAssetsTest()
    {
        // Created by JUnit.
    }

    /**
     * The packaged images are the generated ones, at the sizes the view cuts them.
     *
     * @throws IOException If an image cannot be read.
     */
    @Test
    void testImages() throws IOException
    {
        assertImage(BoardView.BACKGROUND_IMAGE, TicTacToeAssets.background());
        assertImage(BoardView.PIECES_IMAGE, TicTacToeAssets.pieces());
        assertImage(BoardView.FONT_IMAGE, TicTacToeAssets.font());

        assertEquals(BoardView.WIDTH, TicTacToeAssets.background().getWidth());
        assertEquals(BoardView.CELL * (BoardView.FRAME_WIN + 1), TicTacToeAssets.pieces().getWidth());
    }

    /**
     * The packaged sounds are the generated ones.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testSounds() throws IOException
    {
        assertSound(GameSounds.PLACE, TicTacToeAssets.placeSound());
        assertSound(GameSounds.WIN, TicTacToeAssets.winSound());
        assertSound(GameSounds.DRAW, TicTacToeAssets.drawSound());
    }
}
