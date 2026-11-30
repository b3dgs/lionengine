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
package com.b3dgs.lionengine.showcase.rally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link Court}: conversion of the court coordinates to the frame in both views, and the drawing of an image.
 */
final class CourtTest
{
    /** Precision of the conversions. */
    private static final double DELTA = 1.0e-9;
    /** Width of the test image. */
    private static final int IMAGE_WIDTH = 16;
    /** Height of the test image. */
    private static final int IMAGE_HEIGHT = 8;
    /** Tint of the drawing. */
    private static final int TINT = 0xFF336699;
    /** Layer of the drawing. */
    private static final int LAYER = 3;

    /** The command buffer. */
    private CommandBuffer commands;
    /** The court. */
    private Court court;

    /**
     * Creates the court of each test.
     */
    @BeforeEach
    void prepare()
    {
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 16);
        court = new Court(commands);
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

        @Override
        public boolean isWritable()
        {
            return false;
        }

        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            throw new UnsupportedOperationException();
        }
    }

    /**
     * The default view is horizontal and the center of the court is the center of the frame.
     */
    @Test
    void testHorizontal()
    {
        final double centerX = Tuning.LENGTH / 2.0;
        final double centerY = Tuning.WIDTH / 2.0;

        assertEquals(View.HORIZONTAL, court.getView());
        assertEquals(Game.WIDTH / 2.0, court.toFrameX(centerX, centerY), DELTA);
        assertEquals(Game.HEIGHT / 2.0, court.toFrameY(centerX, centerY), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0) + 10.0, court.toFrameX(10.0, 0.0), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0) + 10.0, court.toFrameY(0.0, 10.0), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0), court.toFrameY(10.0, 0.0), DELTA);
    }

    /**
     * In the vertical view, x goes up and y goes right: player 1 is at the bottom.
     */
    @Test
    void testVertical()
    {
        final double centerX = Tuning.LENGTH / 2.0;
        final double centerY = Tuning.WIDTH / 2.0;
        court.setView(View.VERTICAL);

        assertEquals(View.VERTICAL, court.getView());
        assertEquals(Game.WIDTH / 2.0, court.toFrameX(centerX, centerY), DELTA);
        assertEquals(Game.HEIGHT / 2.0, court.toFrameY(centerX, centerY), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0) - 10.0, court.toFrameY(10.0, 0.0), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0) + 10.0, court.toFrameX(0.0, 10.0), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0), court.toFrameX(10.0, 0.0), DELTA);
        assertTrue(court.toFrameY(0.0, centerY) > court.toFrameY(Tuning.LENGTH, centerY));
    }

    /**
     * The conversion from the frame gives back the position across the court in both views.
     */
    @Test
    void testToCourtY()
    {
        final double x = 73.0;
        final double y = 41.5;

        assertEquals(y, court.toCourtY(court.toFrameX(x, y), court.toFrameY(x, y)), DELTA);
        court.setView(View.VERTICAL);
        assertEquals(y, court.toCourtY(court.toFrameX(x, y), court.toFrameY(x, y)), DELTA);
    }

    /**
     * Draws an image with its pivot at its center, the rotation of the view and the position of the court.
     */
    @Test
    void testDraw()
    {
        final ImageCache cache = new ImageCache(new Resources(new StubProvider()), new RecordingBackend());
        cache.setDecoder("png", input -> new PixelBuffer(IMAGE_WIDTH, IMAGE_HEIGHT));
        final Image image = cache.load(new ResourceKey("image.png"));

        court.draw(image, 10.0, 20.0, 2.0, TINT, LAYER);
        court.setView(View.VERTICAL);
        court.draw(image, 10.0, 20.0, 2.0, TINT, LAYER);

        assertEquals(2, commands.size());
        final int horizontal = commands.getEntry(0);
        final int vertical = commands.getEntry(1);
        assertEquals(IMAGE_WIDTH / 2.0F, commands.getPivotX(horizontal), 0.0F);
        assertEquals(IMAGE_HEIGHT / 2.0F, commands.getPivotY(horizontal), 0.0F);
        assertEquals(0.0F, commands.getRotation(horizontal), 0.0F);
        assertEquals(90.0F, commands.getRotation(vertical), 0.0F);
        assertEquals(1.0F, commands.getScaleX(horizontal), 0.0F);
        assertEquals(2.0F, commands.getScaleY(horizontal), 0.0F);
        assertEquals(TINT, commands.getTint(horizontal));
        assertEquals(LAYER, commands.getLayer(horizontal));
        assertEquals(IMAGE_WIDTH, commands.getSourceWidth(horizontal));
        assertEquals(IMAGE_HEIGHT, commands.getSourceHeight(horizontal));
        assertEquals(170.0F, commands.getX(horizontal), 0.0F);
        assertEquals(80.0F, commands.getY(horizontal), 0.0F);
        assertEquals(court.toFrameX(10.0, 20.0), commands.getX(vertical), 0.0F);
        assertEquals(court.toFrameY(10.0, 20.0), commands.getY(vertical), 0.0F);
    }
}
