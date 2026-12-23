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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * A {@link ParallaxLayer} draws a packed image as it draws it with its own texture: the same copies, each reading the
 * same pixels at its place in the page (ADR-0228, REQ-ATLAS-002).
 */
final class ParallaxLayerAtlasTest
{
    /** Key of a tall image packed first, so the other is away from the corner of the page. */
    private static final ResourceKey FILLER = new ResourceKey("sprites/filler.png");
    /** Key of the image of the layer. */
    private static final ResourceKey PROP = new ResourceKey("sprites/prop.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;

    /**
     * Returns pixels that differ from each other and from those of the other image.
     *
     * @param count The number of pixels.
     * @param base The value of the first pixel.
     * @return The pixels.
     */
    private static int[] pixels(int count, int base)
    {
        final int[] pixels = new int[count];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = 0xFF000000 | base + i;
        }
        return pixels;
    }

    /**
     * Returns the pixel read by the corner of an entry the farthest from the origin of its texture.
     *
     * @param backend The texture store.
     * @param commands The commands.
     * @param entry The entry.
     * @return The pixel.
     */
    private static int lastPixel(RecordingBackend backend, CommandBuffer commands, int entry)
    {
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        final int texture = command.getTexture();
        final int x = command.getSourceX() + command.getSourceWidth() - 1;
        final int y = command.getSourceY() + command.getSourceHeight() - 1;
        return backend.getPixels(texture)[y * backend.getTextureWidth(texture) + x];
    }

    /**
     * Draws the layer.
     *
     * @param backend The texture store.
     * @param packed {@code true} to pack the images first, {@code false} to give each its own texture.
     * @return The commands.
     */
    private static CommandBuffer draw(RecordingBackend backend, boolean packed)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FILLER, PngWriter.rgba(3, 12, pixels(3 * 12, 0x1000)).write());
        provider.put(PROP, PngWriter.rgba(5, 3, pixels(5 * 3, 0x4000)).write());
        final ImageCache cache = new ImageCache(new Resources(provider), backend);
        if (packed)
        {
            assertEquals(1, cache.pack(List.of(FILLER, PROP)).getPageCount());
        }
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        new ParallaxLayer(cache.load(PROP)).render(commands, 3.0, 0.0, WIDTH, HEIGHT);
        return commands;
    }

    /**
     * Creates the test.
     */
    ParallaxLayerAtlasTest()
    {
        super();
    }

    /**
     * The copies of a parallax layer read the image in the page.
     */
    @Test
    void testParallax()
    {
        final RecordingBackend plain = new RecordingBackend();
        final RecordingBackend page = new RecordingBackend();
        final CommandBuffer expected = draw(plain, false);
        final CommandBuffer actual = draw(page, true);

        assertTrue(expected.size() > 0);
        assertEquals(expected.size(), actual.size());
        final RenderCommand command = new RenderCommand();
        final RenderCommand other = new RenderCommand();
        for (int i = 0; i < expected.size(); i++)
        {
            expected.readEntry(i, command);
            actual.readEntry(i, other);
            assertEquals(command.getX(), other.getX());
            assertEquals(command.getY(), other.getY());
            assertEquals(5, other.getSourceWidth());
            assertEquals(3, other.getSourceHeight());
            assertEquals(0xFF000000 | 0x4000 + 5 * 3 - 1, lastPixel(plain, expected, i));
            assertEquals(0xFF000000 | 0x4000 + 5 * 3 - 1, lastPixel(page, actual, i));
        }
    }
}
