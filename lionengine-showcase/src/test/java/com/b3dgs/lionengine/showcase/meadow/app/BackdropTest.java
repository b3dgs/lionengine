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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.meadow.Tiles;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the background (REQ-FLOOR-001, REQ-DOC-001, ADR-0301): the sky, the mountains, the hills and the
 * far trees in parallax, the clouds and the plain drawn in perspective, each row at its own speed, the drift of the
 * clouds, and the ground of the parade of the menu.
 */
final class BackdropTest
{
    /** Screen row of the horizon: the far edge of the plain. */
    private static final int HORIZON = 216;
    /** Names of the images of the background, from the farthest. */
    private static final String[] IMAGES =
    {
        "sky", "mountains", "hills", "grove", "clouds", "plain"
    };
    /** Index of the far trees in the images of the background. */
    private static final int GROVE = 3;
    /** Index of the clouds. */
    private static final int CLOUDS = 4;
    /** Index of the plain. */
    private static final int PLAIN = 5;
    /** Scale of the far edge of a plane. */
    private static final double FAR = 0.5;
    /** Scale of the near edge of a plane. */
    private static final double NEAR = 2.0;
    /** Layer of the parade. */
    private static final int PARADE_LAYER = 8;
    /** Top of the ground of the parade, in pixels. */
    private static final float PARADE_Y = 318.0F;

    /**
     * Loads an image of the background once more, from the cache it is shared through.
     *
     * @param assets The images of the game, whose cache the background loads its images with.
     * @param index The index of the image, from the farthest: {@code 5} for the plain.
     * @return The image, of the texture the background draws.
     */
    static Image layer(Assets assets, int index)
    {
        return assets.getCache().load(new ResourceKey("images/" + IMAGES[index] + ".png"));
    }

    /** The renderer. */
    private RecordingBackend renderer;
    /** The images. */
    private Assets assets;
    /** The commands. */
    private CommandBuffer commands;
    /** The background. */
    private Backdrop backdrop;

    /**
     * Creates the test.
     */
    BackdropTest()
    {
        super();
    }

    /**
     * Loads the images and creates the background.
     */
    @BeforeEach
    void load()
    {
        renderer = new RecordingBackend();
        assets = new Assets(Assets.createResources(), renderer.getTextureStore());
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 64);
        backdrop = new Backdrop(Assets.createResources(), assets, commands);
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        backdrop.close();
        assets.release();
    }

    /**
     * Draws the background at a scroll and presents it.
     *
     * @param scroll The scroll, in pixels.
     * @return The commands of the frame.
     */
    private List<RecordedCommand> frame(double scroll)
    {
        commands.clear();
        backdrop.render(scroll);
        renderer.present(commands);
        return renderer.getLastFrame();
    }

    /**
     * Returns a plane in perspective of the background.
     *
     * @param name Its name in the background file.
     * @return The plane.
     */
    private PerspectiveLayer plane(String name)
    {
        return backdrop.getBackground().getPerspective(name);
    }

    /**
     * Returns the position in its image of the pixel of the middle of a row of a plane, the vanishing point.
     *
     * @param plane The plane, rendered.
     * @param row The row.
     * @param texels The width of its image.
     * @return The position, in texels.
     */
    private static double middle(PerspectiveLayer plane, int row, int texels)
    {
        final double position = (plane.getRowStart(row) + Game.WIDTH / 2.0 * plane.getRowStep(row)) / LineTable.ONE;
        return position % texels;
    }

    /**
     * The frame holds six entries: the sky, the mountains, the hills and the far trees as they are, the trees
     * standing on the horizon, then the clouds from the top of the frame and the plain from the horizon, each drawn
     * through a table of rows, its image repeated.
     */
    @Test
    void testFrame()
    {
        final List<RecordedCommand> frame = frame(0.0);
        final Image trees = layer(assets, GROVE);
        final Image clouds = layer(assets, CLOUDS);
        final Image plain = layer(assets, PLAIN);

        assertEquals(6, frame.size());
        for (int i = 0; i < 4; i++)
        {
            assertNull(frame.get(i).getLineTable());
            assertEquals(layer(assets, i).getTexture(), frame.get(i).getTexture());
        }
        assertEquals((float) HORIZON, frame.get(GROVE).getY() + trees.getHeight());
        assertEquals(clouds.getTexture(), frame.get(4).getTexture());
        assertEquals(0.0F, frame.get(4).getY());
        assertEquals(clouds.getHeight(), frame.get(4).getLineTable().getLineCount());
        assertEquals(Game.WIDTH, frame.get(4).getLineWidth());
        assertEquals(WrapMode.REPEAT, frame.get(4).getLineWrap());
        assertEquals(plain.getTexture(), frame.get(5).getTexture());
        assertEquals((float) HORIZON, frame.get(5).getY());
        assertEquals(Game.HEIGHT - HORIZON, plain.getHeight());
        assertEquals(plain.getHeight(), frame.get(5).getLineTable().getLineCount());
        assertEquals(Game.WIDTH, frame.get(5).getLineWidth());
        assertEquals(WrapMode.REPEAT, frame.get(5).getLineWrap());
        assertTrue(frame.get(5).getLayer() > frame.get(4).getLayer());
        assertTrue(frame.get(5).getLayer() < View.TILE_LAYER);
    }

    /**
     * Once the view has scrolled, the mountains, the hills and the far trees are drawn twice, side by side, each
     * faster than the one behind it: 0.06, 0.12 and 0.2 times the scroll, the trees as the far edge of the plain;
     * their tops are 150, 100 and 30 rows above the horizon at row 216.
     */
    @Test
    void testScrolled()
    {
        final List<RecordedCommand> frame = frame(0.0);
        final float[] lefts =
        {
            -60.0F, -120.0F, -200.0F
        };
        final float[] tops =
        {
            66.0F, 116.0F, 186.0F
        };

        final List<RecordedCommand> scrolled = frame(1000.0);

        assertEquals(9, scrolled.size());
        for (int i = 1; i < 4; i++)
        {
            assertEquals(frame.get(i).getTexture(), scrolled.get(2 * i - 1).getTexture());
            assertEquals(frame.get(i).getTexture(), scrolled.get(2 * i).getTexture());
            assertEquals(lefts[i - 1], scrolled.get(2 * i - 1).getX());
            assertEquals(lefts[i - 1] + Game.WIDTH, scrolled.get(2 * i).getX());
            assertEquals(tops[i - 1], scrolled.get(2 * i - 1).getY());
            assertEquals(tops[i - 1], frame.get(i).getY());
        }
        assertEquals(layer(assets, PLAIN).getTexture(), scrolled.get(8).getTexture());
    }

    /**
     * The plain goes away to the horizon: its rows are scaled from 0.5 at the horizon to 2 at the bottom of the frame,
     * and when the view scrolls each row moves on screen by its own part of the scroll, from 0.2 times at the horizon
     * to 0.8 times at the bottom, slower than the level; the clouds are the same plane upside down, their near edge at
     * the top of the frame following 0.3 times the scroll.
     */
    @Test
    void testPerspective()
    {
        final PerspectiveLayer plain = plane("plain");
        final PerspectiveLayer clouds = plane("clouds");
        final int rows = layer(assets, PLAIN).getHeight();
        final int texels = layer(assets, PLAIN).getWidth();
        final int ceiling = layer(assets, CLOUDS).getHeight();
        final double scroll = 100.0;

        frame(0.0);
        final double[] before = new double[rows];
        final double[] above = new double[ceiling];
        for (int row = 0; row < rows; row++)
        {
            before[row] = middle(plain, row, texels);
        }
        for (int row = 0; row < ceiling; row++)
        {
            above[row] = middle(clouds, row, texels);
        }
        final List<RecordedCommand> frame = frame(scroll);

        assertEquals(FAR, plain.getRowScale(0), 0.01);
        assertEquals(NEAR, plain.getRowScale(rows - 1), 0.01);
        assertEquals(0.2 * scroll, moved(plain, 0, texels, before[0]), 0.25);
        assertEquals(0.8 * scroll, moved(plain, rows - 1, texels, before[rows - 1]), 0.25);
        for (int row = 0; row < rows; row++)
        {
            final double part = 0.8 * plain.getRowScale(row) / NEAR;
            assertEquals(scroll * part, moved(plain, row, texels, before[row]), 0.01, "Row " + row);
            assertTrue(part < 1.0 && part >= 0.2);
        }
        assertEquals(0.3 * scroll, moved(clouds, ceiling - 1, texels, above[ceiling - 1]), 0.25);
        for (int row = 0; row < ceiling; row++)
        {
            final double part = 0.3 * clouds.getRowScale(row) / NEAR;
            assertEquals(scroll * part, moved(clouds, row, texels, above[row]), 0.01, "Cloud row " + row);
        }
        final RecordedCommand floor = frame.get(frame.size() - 1);
        assertEquals(0, floor.getLineTable().getSourceRow(0));
        assertEquals(rows - 1, floor.getLineTable().getSourceRow(rows - 1));
        assertEquals(FAR, clouds.getRowScale(0), 0.01);
        final RecordedCommand sky = frame.get(frame.size() - 2);
        assertEquals(ceiling - 1, sky.getLineTable().getSourceRow(0));
        assertEquals(0, sky.getLineTable().getSourceRow(ceiling - 1));
        assertTrue(sky.getLineTable().getStep(0) < sky.getLineTable().getStep(ceiling - 1));
    }

    /**
     * Returns how far a row of a plane moved on screen to the left since a position of its middle.
     *
     * @param plane The plane, rendered.
     * @param row The row.
     * @param texels The width of its image.
     * @param before The position in its image of the pixel of the middle of the row, earlier.
     * @return The move, in pixels.
     */
    private static double moved(PerspectiveLayer plane, int row, int texels, double before)
    {
        return (middle(plane, row, texels) - before + texels) % texels * plane.getRowScale(row);
    }

    /**
     * The clouds drift by themselves with the time of the frames, 7 pixels per second to the left at their near edge
     * and each row by its own part, as a scroll would move them; the plain does not; the time gives the frames of the
     * animations.
     */
    @Test
    void testDrift()
    {
        final PerspectiveLayer clouds = plane("clouds");
        final int rows = layer(assets, CLOUDS).getHeight();
        final int texels = layer(assets, CLOUDS).getWidth();
        frame(0.0);
        final double[] before = new double[rows];
        for (int row = 0; row < rows; row++)
        {
            before[row] = middle(clouds, row, texels);
        }
        final int plain = plane("plain").getRowStart(rows - 1);

        backdrop.advance(1.0);
        frame(0.0);

        assertEquals(7.0, moved(clouds, rows - 1, texels, before[rows - 1]), 0.05);
        for (int row = 0; row < rows; row++)
        {
            assertEquals(7.0 * clouds.getRowScale(row) / NEAR, moved(clouds, row, texels, before[row]), 0.01);
        }
        assertEquals(plain, plane("plain").getRowStart(rows - 1));
        assertEquals(1.0, backdrop.getTime());
        assertEquals(2, backdrop.getFrame(0));
        assertEquals(3, backdrop.getFrame(1));
    }

    /**
     * The parade of the menu runs on a strip of the ground of the level along the bottom of the frame, grass over
     * earth, that moves with the scroll, also a negative one, and always covers the width of the frame; the fox comes
     * last but one, and the hedgehog last, mirrored, 70 pixels behind it.
     */
    @Test
    void testParade()
    {
        final int tiles = assets.getTiles().getImage().getTexture();
        for (final double scroll : new double[]
        {
            0.0, 7.5, 31.0, 32.0, 1000.25, -7.5, -64.0
        })
        {
            commands.clear();
            backdrop.renderParade(scroll);
            renderer.present(commands);

            final List<RecordedCommand> frame = renderer.getLastFrame();
            final int strip = frame.size() - 2;
            final int shift = Math.floorMod((int) Math.floor(scroll), Assets.CELL);
            final float left = (float) -shift;
            assertEquals(shift == 0 ? 40 : 42, strip);
            for (int i = 0; i < strip; i++)
            {
                final RecordedCommand tile = frame.get(i);
                final boolean grass = i % 2 == 0;
                assertEquals(tiles, tile.getTexture());
                assertEquals(PARADE_LAYER, tile.getLayer());
                assertEquals(left + i / 2 * Assets.CELL, tile.getX());
                assertEquals(grass ? PARADE_Y : PARADE_Y + Assets.CELL, tile.getY());
                assertEquals(assets.getTiles().getCellX(grass ? Tiles.GROUND : Tiles.GROUND + 4), tile.getSourceX());
                assertEquals(CommandBuffer.NO_RASTER, tile.getLinePalette());
            }
            assertEquals(assets.getFox().getImage().getTexture(), frame.get(strip).getTexture());
            assertEquals(assets.getMonsters().getImage().getTexture(), frame.get(strip + 1).getTexture());
            assertEquals(PARADE_Y - Assets.CELL / 2.0F, frame.get(strip).getY());
            assertEquals(1.0F, frame.get(strip).getScaleX());
            assertEquals(-1.0F, frame.get(strip + 1).getScaleX());
            assertEquals(frame.get(strip).getX() - 70.0F, frame.get(strip + 1).getX());
        }
    }
}
