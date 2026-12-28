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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.PlatformRequirement;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Test of {@link AwtPresenter} drawing on an accelerated image of the screen, the kind of image the buffer strategy of
 * the AWT window draws into, with the Java2D pipeline of the screen (platform test, REQ-FILTER-004, ADR-0063).
 */
@Tag(AwtRenderFixtures.PLATFORM)
final class AwtPresenterScreenTest
{
    /** Logical frame width. */
    private static final int WIDTH = 96;
    /** Logical frame height. */
    private static final int HEIGHT = 64;
    /** Surface width: the frame at a scale of 2 with bars of 4 pixels. */
    private static final int SURFACE_WIDTH = 200;
    /** Surface height: the frame at a scale of 2 with bars of 6 pixels. */
    private static final int SURFACE_HEIGHT = 140;
    /** Width of the image drawn before the frame, larger than the frame. */
    private static final int LARGE_WIDTH = 320;
    /** Height of the image drawn before the frame, larger than the frame. */
    private static final int LARGE_HEIGHT = 240;
    /** Color of the image drawn before the frame. */
    private static final int LARGE_COLOR = 0xFF3060C0;
    /** Color of the frame. */
    private static final int BLACK = 0xFF000000;
    /** Frames drawn, each changed before it is drawn, as the logical frame of a game. */
    private static final int FRAMES = 3;

    /**
     * Draws an image, changed before each draw so that Java2D uploads it again, scaled on a surface.
     *
     * @param surface The surface.
     * @param image The image.
     * @param width The width drawn.
     * @param height The height drawn.
     */
    private static void drawChanged(VolatileImage surface, BufferedImage image, int width, int height)
    {
        image.setRGB(0, 0, image.getRGB(0, 0));
        final Graphics2D graphics = surface.createGraphics();
        graphics.drawImage(image, 0, 0, width, height, 0, 0, image.getWidth(), image.getHeight(), null);
        graphics.dispose();
    }

    /**
     * With bilinear filtering, the last column and the last row of the geometry are drawn from the frame alone: a
     * larger image drawn before, which the XRender pipeline of Linux leaves in the scratch surface it uploads images
     * into, does not show beyond the right and bottom edges of a black frame. Every pixel of the surface stays black.
     */
    @Test
    void testBilinearEdges()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display: headless graphics environment");
        final GraphicsConfiguration configuration = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                                       .getDefaultScreenDevice()
                                                                       .getDefaultConfiguration();
        final VolatileImage surface = configuration.createCompatibleVolatileImage(SURFACE_WIDTH, SURFACE_HEIGHT);
        final BufferedImage large = new BufferedImage(LARGE_WIDTH, LARGE_HEIGHT, BufferedImage.TYPE_INT_RGB);
        final Graphics2D fill = large.createGraphics();
        fill.setColor(new Color(LARGE_COLOR, true));
        fill.fillRect(0, 0, LARGE_WIDTH, LARGE_HEIGHT);
        fill.dispose();
        for (int i = 0; i < FRAMES; i++)
        {
            drawChanged(surface, large, 2 * LARGE_WIDTH, 2 * LARGE_HEIGHT);
        }

        final BufferedImage frame = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        final AwtPresenter presenter = new AwtPresenter(WIDTH, HEIGHT, AwtPresenterTest.SCALERS);
        final PresentationGeometry geometry = new PresentationGeometry(4, 6, 2 * WIDTH, 2 * HEIGHT, 2.0, 2.0);
        for (int i = 0; i < FRAMES; i++)
        {
            frame.setRGB(0, 0, BLACK);
            final Graphics2D graphics = surface.createGraphics();
            graphics.setColor(new Color(BLACK, true));
            graphics.fillRect(0, 0, SURFACE_WIDTH, SURFACE_HEIGHT);
            presenter.draw(graphics, frame, geometry, OutputFilter.BILINEAR);
            graphics.dispose();
        }

        final BufferedImage snapshot = surface.getSnapshot();
        final List<String> colored = new ArrayList<>();
        for (int y = 0; y < SURFACE_HEIGHT; y++)
        {
            for (int x = 0; x < SURFACE_WIDTH; x++)
            {
                if (snapshot.getRGB(x, y) != BLACK && colored.size() < 10)
                {
                    colored.add(x + "," + y + ": " + Integer.toHexString(snapshot.getRGB(x, y)));
                }
            }
        }
        assertEquals(List.of(), colored);
    }
}
