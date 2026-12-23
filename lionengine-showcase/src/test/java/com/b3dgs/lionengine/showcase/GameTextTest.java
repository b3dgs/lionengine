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

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link GameText}: the width of a text and the commands of the drawing with a font made in memory, through the
 * bitmap font of the engine (ADR-0112).
 */
final class GameTextTest
{
    /** Size of a character cell. */
    private static final int CELL = 8;
    /** Number of cells per side of the font image. */
    private static final int CELLS = 8;
    /** Tint of the drawings. */
    private static final int TINT = 0xFFFFFFFF;
    /** Advance of a character. */
    private static final int ADVANCE = 6;
    /** Layer of the text. */
    private static final int LAYER = 10;
    /** Width of the logical frame. */
    private static final int WIDTH = 640;
    /** Height of the logical frame. */
    private static final int HEIGHT = 360;
    /** Characters of the font: 32 to 95. */
    private static final String CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_";

    /** The command buffer. */
    private CommandBuffer commands;
    /** The text drawer. */
    private GameText text;

    /**
     * Creates the font, the command buffer and the text drawer of each test.
     */
    @BeforeEach
    void prepare()
    {
        final ImageCache cache = new ImageCache(new Resources(new StubProvider()), new RecordingBackend());
        cache.setDecoder("png", input -> new PixelBuffer(CELL * CELLS, CELL * CELLS));
        final SpriteSheet font = new SheetGroup(cache).add(new ResourceKey("font"),
                                                           new ResourceKey("font.png"),
                                                           new SheetGrid(CELL, CELL));
        commands = new CommandBuffer(WIDTH, HEIGHT, 64);
        final BitmapFont bitmap = new BitmapFont(font, CHARACTERS, ADVANCE);
        text = new GameText(bitmap, LAYER, commands);
    }

    /**
     * Provider that holds every resource as one byte, whatever its key.
     */
    private static final class StubProvider implements ResourceProvider
    {
        /**
         * Creates the provider.
         */
        StubProvider()
        {
            super();
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return true;
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return new ByteArrayInputStream(new byte[1]);
        }
    }

    /**
     * The width counts the advance of each character, times the scale.
     */
    @Test
    void testWidth()
    {
        assertEquals(0, text.width("", 1));
        assertEquals(ADVANCE, text.width("A", 1));
        assertEquals(3 * ADVANCE, text.width("ABC", 1));
        assertEquals(2 * 3 * ADVANCE, text.width("ABC", 2));
    }

    /**
     * A drawing adds one command per visible character, spaced by the advance, and none for a space.
     */
    @Test
    void testDraw()
    {
        text.draw("A b", 10.0, 20.0, 2, TINT);

        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        assertEquals(10.0F, command.getX(), 0.0F);
        commands.read(1, command);
        assertEquals(10.0F + 2 * 2 * ADVANCE, command.getX(), 0.0F);
        commands.read(0, command);
        assertEquals(20.0F, command.getY(), 0.0F);
        assertEquals(2.0F, command.getScaleX(), 0.0F);
        assertEquals(LAYER, command.getLayer());
        assertEquals(CELL, command.getSourceWidth());
    }

    /**
     * Lower case is drawn as upper case: both give the same cell.
     */
    @Test
    void testCase()
    {
        text.draw("a", 0.0, 0.0, 1, TINT);
        text.draw("A", 0.0, 0.0, 1, TINT);

        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        final RenderCommand other = new RenderCommand();
        commands.read(1, other);
        assertEquals(command.getSourceX(), other.getSourceX());
        assertEquals(command.getSourceY(), other.getSourceY());
    }

    /**
     * A character out of the font is drawn as a question mark.
     */
    @Test
    void testUnknown()
    {
        text.draw("~", 0.0, 0.0, 1, TINT);
        text.draw("?", 0.0, 0.0, 1, TINT);

        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        final RenderCommand other = new RenderCommand();
        commands.read(1, other);
        assertEquals(command.getSourceX(), other.getSourceX());
        assertEquals(command.getSourceY(), other.getSourceY());
    }

    /**
     * A centered text is centered on the position and a right-aligned text ends on it.
     */
    @Test
    void testAlign()
    {
        text.drawCentered("ABC", 100.0, 0.0, 1, TINT);
        text.drawRight("ABC", 100.0, 0.0, 1, TINT);

        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        assertEquals(100.0F - text.width("ABC", 1) / 2, command.getX(), 0.0F);
        commands.read(3, command);
        assertEquals(100.0F - text.width("ABC", 1), command.getX(), 0.0F);
    }

    /**
     * A number is drawn with one command per digit.
     */
    @Test
    void testNumber()
    {
        text.drawNumber(407, 100.0, 0.0, 1, TINT);

        assertEquals(3, commands.size());
    }

    /**
     * A time is drawn as minutes, a colon and two digits of seconds: 75 seconds give four characters.
     */
    @Test
    void testTime()
    {
        text.drawTime(75.0, 100.0, 0.0, 1, TINT);
        assertEquals(4, commands.size());

        text.drawTime(5.0, 100.0, 0.0, 1, TINT);
        assertEquals(8, commands.size());
    }
}
