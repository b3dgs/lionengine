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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.hollow.app.Game;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link Draw}.
 */
final class DrawTest
{
    /** An image of a game. */
    private static final ResourceKey PICTURE = new ResourceKey("images/gauge.png");

    /** The images. */
    private final ImageCache cache = new ImageCache(PackagedResources.create(Game.class),
                                                    new RecordingBackend().getTextureStore());
    /** The image drawn. */
    private final Image image = cache.load(PICTURE);
    /** The render commands. */
    private final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 1);

    /**
     * Creates the test.
     */
    DrawTest()
    {
        super();
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        image.release();
    }

    /**
     * Checks the source of the command added.
     *
     * @param x The left edge, in pixels of the texture.
     * @param width The width, in pixels.
     */
    private void assertSource(int x, int width)
    {
        assertEquals(1, commands.size());
        assertEquals(image.getTexture(), commands.getTexture(0));
        assertEquals(x, commands.getSourceX(0));
        assertEquals(image.getTextureY(), commands.getSourceY(0));
        assertEquals(width, commands.getSourceWidth(0));
        assertEquals(image.getHeight(), commands.getSourceHeight(0));
    }

    /**
     * An image is drawn whole.
     */
    @Test
    void testImage()
    {
        Draw.image(commands, image).layer(2);

        assertSource(image.getTextureX(), image.getWidth());
        assertEquals(2, commands.getLayer(0));
    }

    /**
     * A cell of a sheet is drawn from its place in the image.
     */
    @Test
    void testCell()
    {
        final int width = image.getWidth() / 2;
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = group.add(new ResourceKey("sheet"), PICTURE, new SheetGrid(width, image.getHeight()));

        Draw.cell(commands, sheet, 1);

        assertSource(image.getTextureX() + width, width);
        group.release();
    }

    /**
     * A bar is the white image stretched to its size.
     */
    @Test
    void testBar()
    {
        Draw.bar(commands, image, 5.0, 6.0, image.getWidth() * 2.0, image.getHeight() / 2.0);

        assertSource(image.getTextureX(), image.getWidth());
        assertEquals(5.0F, commands.getX(0));
        assertEquals(6.0F, commands.getY(0));
        assertEquals(2.0F, commands.getScaleX(0));
        assertEquals(0.5F, commands.getScaleY(0));
    }
}
