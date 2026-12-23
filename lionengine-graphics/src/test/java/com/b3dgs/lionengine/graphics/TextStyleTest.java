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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link TextStyle}: its default values, its setters and the drawing of one font with several styles (ADR-0461).
 */
final class TextStyleTest
{
    /** Tint of the test. */
    private static final int TINT = 0x80FF0040;

    /** The style tested. */
    private final TextStyle style = new TextStyle();

    /**
     * Creates the test.
     */
    TextStyleTest()
    {
        super();
    }

    /**
     * The default style draws from the left edge, at scale 1, in the colors of the glyphs, in the layer 0.
     */
    @Test
    void testDefault()
    {
        assertSame(TextAlign.LEFT, style.getAlign());
        assertEquals(1, style.getScale());
        assertEquals(CommandBuffer.NO_TINT, style.getTint());
        assertEquals(0, style.getLayer());
    }

    /**
     * Each setter changes its value and returns the style.
     */
    @Test
    void testSet()
    {
        assertSame(style, style.align(TextAlign.RIGHT));
        assertSame(style, style.scale(3));
        assertSame(style, style.tint(TINT));
        assertSame(style, style.layer(-2));

        assertSame(TextAlign.RIGHT, style.getAlign());
        assertEquals(3, style.getScale());
        assertEquals(TINT, style.getTint());
        assertEquals(-2, style.getLayer());
    }

    /**
     * An invalid value changes nothing.
     */
    @Test
    void testInvalid()
    {
        style.align(TextAlign.CENTER).scale(2);

        assertThrows(IllegalArgumentException.class, () -> style.align(null));
        assertThrows(IllegalArgumentException.class, () -> style.scale(0));
        assertSame(TextAlign.CENTER, style.getAlign());
        assertEquals(2, style.getScale());
    }

    /**
     * Two drawers of one font draw on their own layers, whatever the order of their texts: a text drawn with a style
     * changes nothing for the next one.
     */
    @Test
    void testSharedFont()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey key = new ResourceKey("font.png");
        provider.put(key, PngWriter.rgba(8, 4, new int[8 * 4]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        final BitmapFont font = new BitmapFont(group.add(new ResourceKey("font"), key, new SheetGrid(4, 4)), "AB", 5);
        final CommandBuffer commands = new CommandBuffer(320, 180, 8);
        final TextBox box = new TextBox(font, 100, 10, 1);
        box.setLayer(4);
        style.layer(7).scale(2).tint(TINT);

        font.draw(commands, "A", 0.0, 0.0, style);
        box.draw(commands, "B", 0, 0.0, 0.0);
        font.draw(commands, "A", 0.0, 0.0, new TextStyle());

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(7, command.getLayer());
        assertEquals(TINT, command.getTint());
        commands.readEntry(1, command);
        assertEquals(4, command.getLayer());
        assertEquals(1.0F, command.getScaleX());
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        commands.readEntry(2, command);
        assertEquals(0, command.getLayer());
        group.release();
    }
}
