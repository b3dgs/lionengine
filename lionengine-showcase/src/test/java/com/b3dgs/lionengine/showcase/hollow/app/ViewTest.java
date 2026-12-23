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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the order the view draws the hollow in: a low prop of the tiles sorts with the walkers by its base,
 * so that it hides the feet of the soldier standing just behind it and is hidden by the soldier standing just before
 * it (ADR-0313); the low props are listed by their base.
 */
final class ViewTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Gap between the box of the soldier and the base of the stump, in meters. */
    private static final double GAP = 0.05;
    /** Half of a pixel. */
    private static final float HALF_PIXEL = 0.5F;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    ViewTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Starts a hunt in the hollow of the game, waits for the end of the ready pause and removes the monsters, so that
     * the soldier stands alone.
     *
     * @return The scene of the hunt.
     */
    private PlayScene play()
    {
        game.getInput().press(Key.ENTER);
        frames(1);
        game.getInput().release(Key.ENTER);
        frames(1);
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        final Query query = scene.getStage().getRealm().getMonsterQuery();
        for (int i = query.getCount() - 1; i >= 0; i--)
        {
            scene.getStage().getRealm().remove(query.getId(i));
        }
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        return scene;
    }

    /**
     * Puts the soldier somewhere, still, and lets the camera and the frame follow.
     *
     * @param scene The scene of the hunt.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void teleport(PlayScene scene, double x, double y)
    {
        final Realm realm = scene.getStage().getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        soldier.setPosition(x, y);
        soldier.setPreviousPosition(x, y);
        scene.getCamera().snap();
        frames(2);
    }

    /**
     * Finds a stump of the level with open cells to its south and to its north, the soldier stands in.
     *
     * @param level The level.
     * @return The column and the row of the stump.
     */
    private static int[] stump(Level level)
    {
        final TileMap things = level.getThings();
        for (int y = 1; y < level.getHeight() - 1; y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                final boolean stump = !things.isEmpty(x, y) && things.get(x, y) == Tiles.STUMP;
                if (stump && level.isFree(x, y - 1) && level.isFree(x, y + 1))
                {
                    return new int[]
                    {
                        x, y
                    };
                }
            }
        }
        return null;
    }

    /**
     * Returns the place in the last frame of the command of the layer of the walkers that reads a cell of a sheet with
     * its left edge at a place of the frame.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param left The left edge of the cell drawn, in pixels of the frame.
     * @return The place of the command in the frame, {@code -1} if none.
     */
    private int indexOf(SpriteSheet sheet, int cell, float left)
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        for (int i = 0; i < frame.size(); i++)
        {
            final RecordedCommand command = frame.get(i);
            final boolean source = command.getSourceX() == sheet.getCellX(cell)
                                   && command.getSourceY() == sheet.getCellY(cell);
            final boolean texture = command.getTexture() == sheet.getImage().getTexture();
            if (command.getLayer() == View.ACTOR_LAYER && texture && source && Math.abs(command.getX() - left) < HALF_PIXEL)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the place in the last frame of the first command of the layer of the walkers that reads an image.
     *
     * @param image The image.
     * @return The place of the command in the frame, {@code -1} if none.
     */
    private int indexOf(Image image)
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        for (int i = 0; i < frame.size(); i++)
        {
            final RecordedCommand command = frame.get(i);
            final int left = command.getSourceX() - image.getTextureX();
            final int top = command.getSourceY() - image.getTextureY();
            final boolean inside = left >= 0 && left < image.getWidth() && top >= 0 && top < image.getHeight();
            if (command.getLayer() == View.ACTOR_LAYER && command.getTexture() == image.getTexture() && inside)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the left edge of the cell of a tile under the middle of a sprite of the last frame.
     *
     * @param index The place of the sprite in the frame, drawn from the middle of a cell.
     * @param tiles The sheet of the tiles.
     * @return The left edge of the cell of the tile, in pixels of the frame.
     */
    private float left(int index, SpriteSheet tiles)
    {
        return renderer.getLastFrame().get(index).getX() - tiles.getCellWidth() / 2.0F;
    }

    /**
     * The soldier standing just behind a stump, its box a little north of the base of the stump, is drawn before the
     * upright part of the stump, which hides its feet; standing just before it, the soldier is drawn after it and
     * covers it. The tile of the stump stays drawn under everyone.
     */
    @Test
    void testStumpOrder()
    {
        final PlayScene scene = play();
        final Level level = scene.getStage().getLevel();
        final int[] cell = stump(level);
        assertNotNull(cell);
        final SpriteSheet tiles = level.getThings().getTileset().getSheet();
        final int upright = Tiles.getUpright(Tiles.STUMP);
        final Image soldier = game.getAssets().getSoldier().getImage();
        final double x = cell[0] + 0.5;
        final double half = Tuning.BODY_HEIGHT / 2.0;

        teleport(scene, x, cell[1] + Tiles.getFootprintHeight(Tiles.STUMP) + half + GAP);
        final int behindSoldier = indexOf(soldier);
        final int behindStump = indexOf(tiles, upright, left(behindSoldier, tiles));
        teleport(scene, x, cell[1] - half - GAP);
        final int beforeSoldier = indexOf(soldier);
        final int beforeStump = indexOf(tiles, upright, left(beforeSoldier, tiles));

        assertTrue(behindSoldier >= 0 && behindStump >= 0);
        assertTrue(behindSoldier < behindStump, "Behind: " + behindSoldier + " " + behindStump);
        assertTrue(beforeSoldier >= 0 && beforeStump >= 0);
        assertTrue(beforeStump < beforeSoldier, "Before: " + beforeStump + " " + beforeSoldier);
    }

    /**
     * The low props of a level are the cells of its things layer with an upright part, listed from the farthest to the
     * nearest by the middle of their base.
     */
    @Test
    void testLows()
    {
        final Level level = game.getAssets().getLevel();
        final TileMap things = level.getThings();
        int count = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                count += !things.isEmpty(x, y) && Tiles.getUpright(things.get(x, y)) >= 0 ? 1 : 0;
            }
        }
        final List<Level.Low> lows = level.getLows();

        assertTrue(count > 0);
        assertEquals(count, lows.size());
        for (int i = 1; i < lows.size(); i++)
        {
            assertTrue(lows.get(i - 1).getBase() >= lows.get(i).getBase());
        }
        final Level.Low first = lows.get(0);
        assertEquals(first.tile(), things.get(first.column(), first.row()));
        assertEquals(first.row() + Tiles.getFootprintHeight(first.tile()) / 2.0, first.getBase(), 1.0e-9);
    }
}
