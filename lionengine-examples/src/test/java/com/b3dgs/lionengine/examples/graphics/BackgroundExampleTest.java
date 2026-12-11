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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.examples.floor.FloorArt;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link BackgroundExample} on the files packaged with the examples, through a recording backend: the layers of
 * the file at their places and in their layers, the mountains following the far edge of the floor, the deeper floor
 * kept in place at the scroll of the last frame, and the images released (REQ-DOC-001, REQ-EDIT-002, REQ-FLOOR-001,
 * ADR-0355).
 */
final class BackgroundExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = BackgroundExample.WIDTH;
    /** Step: 64 steps make one second, so that the sums are exact. */
    private static final double STEP = 1.0 / 64.0;
    /** Width of the images, in texels. */
    private static final int TEXELS = 256;
    /** Rows of the floor and of the clouds. */
    private static final int ROWS = 96;
    /** Height of the mountains. */
    private static final int MOUNTAINS_HEIGHT = 168;
    /** Horizon of the file. */
    private static final int HORIZON = 264;

    /** The backend that records the textures and the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, BackgroundExample.HEIGHT, 16);
    /** The image cache. */
    private ImageCache cache;
    /** The example. */
    private BackgroundExample example;

    /**
     * Creates the test.
     */
    BackgroundExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the files of the class path.
     */
    @BeforeEach
    void prepare()
    {
        final Resources resources = new Resources(new ClassPathProvider(BackgroundExample.class.getClassLoader(),
                                                                        FloorArt.ROOT));
        cache = new ImageCache(resources, backend);
        example = new BackgroundExample(resources, cache);
    }

    /**
     * Closes the example.
     */
    @AfterEach
    void release()
    {
        example.close();
    }

    /**
     * Plays steps.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            example.update(STEP);
        }
    }

    /**
     * Renders and presents a frame, and returns its entries.
     *
     * @return The entries, in presentation order: the clouds, the mountains, the floor.
     */
    private List<RecordedCommand> present()
    {
        commands.clear();
        example.render(commands);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Returns the position of the floor image under the vanishing point, the center of the frame, on each row of the
     * last frame.
     *
     * @return The positions, in texels, in {@code [0, 256)}.
     */
    private double[] underVanishingPoint()
    {
        final PerspectiveLayer floor = example.getBackground().getPerspective("floor");
        final double[] positions = new double[ROWS];
        for (int row = 0; row < ROWS; row++)
        {
            final double position = floor.getRowStart(row) / (double) LineTable.ONE
                                    + (WIDTH * 0.5 - 0.5) / floor.getRowScale(row);
            positions[row] = position - TEXELS * Math.floor(position / TEXELS);
        }
        return positions;
    }

    /**
     * The frame holds the clouds at the top in layer 0, the mountains standing on the horizon in layer 1 and covering
     * the width, and the floor from the horizon in layer 2, both planes drawn line by line over the width of the
     * frame.
     */
    @Test
    void testFrame()
    {
        final List<RecordedCommand> frame = present();

        final RecordedCommand clouds = frame.get(0);
        final RecordedCommand floor = frame.get(frame.size() - 1);
        assertEquals(0, clouds.getLayer());
        assertEquals(0.0F, clouds.getY());
        assertEquals(WIDTH, clouds.getLineWidth());
        assertEquals(ROWS, clouds.getLineTable().getLineCount());
        assertEquals(2, floor.getLayer());
        assertEquals(HORIZON, floor.getY());
        assertEquals(WIDTH, floor.getLineWidth());
        assertEquals(WrapMode.REPEAT, floor.getLineWrap());
        assertEquals(3, frame.size() - 2);
        for (final RecordedCommand mountains : frame.subList(1, frame.size() - 1))
        {
            assertEquals(1, mountains.getLayer());
            assertEquals(HORIZON - MOUNTAINS_HEIGHT, mountains.getY());
            assertEquals(MOUNTAINS_HEIGHT, mountains.getSourceHeight());
        }
        assertEquals(0.5 + 1.5 * (ROWS - 0.5) / ROWS,
                     example.getBackground().getPerspective("floor").getRowScale(ROWS - 1),
                     1.0e-12);
    }

    /**
     * The mountains follow the far edge of the floor, a quarter of the scroll, then a sixth of it once the floor is
     * deeper.
     */
    @Test
    void testMountainsFollowFloor()
    {
        run(64);
        assertEquals(64.0, example.getScroll());

        assertEquals(-16.0F, present().get(1).getX());

        example.deepen();

        assertEquals(-11.0F, present().get(1).getX());
    }

    /**
     * The deeper floor keeps its place at the scroll of the last frame: every row shows the same position of its image
     * under the vanishing point, and spreads from it by its new scales; the floor then moves on from there.
     */
    @Test
    void testDeeperFloorKeepsPlace()
    {
        run(200);
        present();
        final double[] before = underVanishingPoint();

        example.deepen();
        present();

        final double[] after = underVanishingPoint();
        for (int row = 0; row < ROWS; row++)
        {
            final double moved = Math.abs(after[row] - before[row]);
            assertTrue(Math.min(moved, TEXELS - moved) < 2.0 / LineTable.ONE, "Row " + row + ": " + moved);
        }
        final PerspectiveLayer floor = example.getBackground().getPerspective("floor");
        assertEquals(0.5 + 2.5 * (ROWS - 0.5) / ROWS, floor.getRowScale(ROWS - 1), 1.0e-12);
        run(64);
        present();
        final double moved = underVanishingPoint()[ROWS - 1] - after[ROWS - 1];
        assertEquals(BackgroundExample.SCROLL_SPEED / 3.0, moved - TEXELS * Math.floor(moved / TEXELS), 1.0e-3);
    }

    /**
     * The close releases the images, once.
     */
    @Test
    void testClose()
    {
        final int texture = present().get(0).getTexture();
        assertTrue(backend.isAlive(texture));

        example.close();
        example.close();

        assertTrue(example.getBackground().isClosed());
        assertEquals(0, cache.size());
        assertFalse(backend.isAlive(texture));
    }
}
