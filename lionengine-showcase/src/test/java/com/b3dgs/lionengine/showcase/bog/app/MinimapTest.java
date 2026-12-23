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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.tilemap.TileMapOverview;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the minimap (real-time-strategy.md, "Display"; ADR-0285), through the whole game: a felled tree in
 * the overview after the next update and not before, the marks of the units, buildings, mines and the view, the alert
 * ring and its pause, a left click and a drag centering the view, a right click ordering a move of the units selected.
 */
final class MinimapTest
{
    /** Tolerance of a position, in meters. */
    private static final double EPSILON = 0.01;

    /** The game. */
    private Harness harness;
    /** The match shown. */
    private PlayScene scene;
    /** The match. */
    private Match match;
    /** The minimap. */
    private Minimap minimap;

    /**
     * Starts a match on Mire Crossing.
     */
    @BeforeEach
    void start()
    {
        harness = new Harness(false);
        harness.getGame().getSettings().changeFog(1);
        scene = harness.startMatch();
        match = scene.getMatch();
        minimap = scene.getView().getMinimap();
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        harness.close();
    }

    /**
     * Returns the point of the frame over the middle of a cell of the minimap.
     *
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The point, {@code x, y} in pixels of the frame.
     */
    private static double[] cell(int x, int y)
    {
        return new double[]
        {
            Minimap.X + x * Minimap.SCALE + 1.0, Minimap.Y + (Level.SIZE - 1 - y) * Minimap.SCALE + 1.0
        };
    }

    /**
     * Returns the middle of the view, in meters.
     *
     * @return The point, {@code x, y}.
     */
    private double[] center()
    {
        final Lens lens = scene.getView().getLens();
        return new double[]
        {
            lens.toWorldX(Lens.X + Lens.WIDTH / 2.0), lens.toWorldY(Lens.Y + Lens.HEIGHT / 2.0)
        };
    }

    /**
     * Returns the pixel of a cell in the texture of the overview.
     *
     * @param overview The overview.
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The pixel, {@code 0xAARRGGBB}.
     */
    private int pixel(TileMapOverview overview, int x, int y)
    {
        final int[] pixels = harness.getRenderer().getPixels(overview.getTexture());
        return pixels[(Level.SIZE - 1 - y) * Level.SIZE + x];
    }

    /**
     * A felled tree shows at the next update of the overview, every {@value Minimap#UPDATE_STEPS} steps, and not before.
     */
    @Test
    void testFelledTree()
    {
        final TileMapOverview overview = minimap.getOverview();
        int tree = -1;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE && tree < 0; cell++)
        {
            if (match.getRealm().getWoods().isTree(cell % Level.SIZE, cell / Level.SIZE))
            {
                tree = cell;
            }
        }
        final int x = tree % Level.SIZE;
        final int y = tree / Level.SIZE;
        final int before = pixel(overview, x, y);
        final int texture = overview.getTexture();
        match.getLevel().getMap(Level.FOREST_LAYER).destroy(x, y);
        int steps = 0;
        while (overview.getTexture() == texture && steps <= Minimap.UPDATE_STEPS)
        {
            assertEquals(before, pixel(overview, x, y));
            harness.frames(1);
            steps++;
        }
        assertTrue(steps <= Minimap.UPDATE_STEPS, Integer.toString(steps));
        assertNotEquals(texture, overview.getTexture());
        assertNotEquals(before, pixel(overview, x, y));
        assertEquals(0xFF, pixel(overview, x, y) >>> 24);
    }

    /**
     * Counts the entries of the last frame on a layer with a tint.
     *
     * @param layer The layer.
     * @param tint The tint.
     * @return The count.
     */
    private long count(int layer, int tint)
    {
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        return frame.stream().filter(entry -> entry.getLayer() == layer && entry.getTint() == tint).count();
    }

    /**
     * The overview drawn on its layer at its place and scale, the units of both sides in their colors at their
     * places, the buildings and the mines, and the view as a white frame.
     */
    @Test
    void testMarks()
    {
        harness.frames(1);
        final List<RecordedCommand> frame = harness.getRenderer().getLastFrame();
        final int texture = minimap.getOverview().getTexture();
        assertTrue(frame.stream()
                        .anyMatch(entry -> entry.getTexture() == texture
                                           && entry.getLayer() == Paint.MINIMAP_LAYER
                                           && entry.getX() == Minimap.X
                                           && entry.getY() == Minimap.Y));
        final Query units = match.getBoard().getUnits();
        int own = 0;
        int other = 0;
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = match.getBoard().getPosition(id);
            final float left = Minimap.toFrameX(position.getX()) - 1;
            final float top = Minimap.toFrameY(position.getY()) - 1;
            final int tint = Paint.sideColor(match.getBoard().getUnit(id).getSide());
            assertTrue(frame.stream()
                            .anyMatch(entry -> entry.getLayer() == Paint.MINIMAP_MARK_LAYER
                                               && entry.getTint() == tint
                                               && entry.getX() == left
                                               && entry.getY() == top));
            own += match.getBoard().getUnit(id).getSide() == Match.PLAYER ? 1 : 0;
            other += match.getBoard().getUnit(id).getSide() == Match.COMPUTER ? 1 : 0;
        }
        assertEquals(Fixtures.WORKERS, own);
        assertEquals(Fixtures.WORKERS, other);
        assertTrue(count(Paint.MINIMAP_MARK_LAYER, Paint.CRIMSON) >= own + 1L);
        assertTrue(count(Paint.MINIMAP_MARK_LAYER, Paint.AZURE) >= other + 1L);
        assertEquals(match.getBoard().getMines().getCount(), count(Paint.MINIMAP_MARK_LAYER, Minimap.GOLD));
        assertTrue(count(Paint.MINIMAP_MARK_LAYER, Minimap.VIEW) > 0);
        assertEquals(0L, count(Paint.MINIMAP_MARK_LAYER, Minimap.ALERT_COLOR));
    }

    /**
     * An alert rings for {@value Minimap#ALERT_TIME} s where told, then waits {@value Minimap#ALERT_PAUSE} s before the
     * next one.
     */
    @Test
    void testAlert()
    {
        assertTrue(minimap.alert(30.0, 30.0));
        assertFalse(minimap.alert(20.0, 20.0));
        harness.frames(1);
        assertTrue(minimap.isAlerting());
        assertTrue(count(Paint.MINIMAP_MARK_LAYER, Minimap.ALERT_COLOR) > 0);
        harness.frames(Harness.SECOND);
        assertFalse(minimap.isAlerting());
        assertEquals(0L, count(Paint.MINIMAP_MARK_LAYER, Minimap.ALERT_COLOR));
        assertFalse(minimap.alert(20.0, 20.0));
        harness.frames(Harness.SECOND * 9);
        assertTrue(minimap.alert(20.0, 20.0));
    }

    /**
     * A left click centers the view on the cell under the pointer, a drag that started on the minimap follows the
     * pointer, beside it on its nearest cell (the view bounded by the map), and ends at the release.
     */
    @Test
    void testClickAndDrag()
    {
        final double[] at = cell(32, 32);
        harness.click(PointerButton.LEFT, at[0], at[1]);
        harness.frames(1);
        assertEquals(32.5, center()[0], EPSILON);
        assertEquals(32.5, center()[1], EPSILON);

        final double[] from = cell(20, 30);
        final double[] to = cell(40, 30);
        harness.point(from[0], from[1]);
        harness.getGame().getInput().press(PointerButton.LEFT);
        harness.frames(2);
        assertEquals(20.5, center()[0], EPSILON);
        harness.point(to[0], to[1]);
        harness.frames(1);
        assertEquals(40.5, center()[0], EPSILON);
        assertEquals(30.5, center()[1], EPSILON);
        harness.point(Lens.X + Lens.WIDTH / 2.0, to[1]);
        harness.frames(1);
        assertEquals(Level.SIZE - Lens.VIEW / 2.0, center()[0], EPSILON);
        harness.getGame().getInput().release(PointerButton.LEFT);
        harness.frames(1);
        final double kept = center()[0];
        harness.point(from[0], from[1]);
        harness.frames(1);
        assertEquals(kept, center()[0], EPSILON);
        assertFalse(scene.getSelection().isDragging());
    }

    /**
     * A right click on the minimap gives the own units selected a move to the middle of the cell under the pointer;
     * without own units selected it gives nothing.
     */
    @Test
    void testRightClick()
    {
        final double[] target = cell(20, 14);
        harness.click(PointerButton.RIGHT, target[0], target[1]);
        harness.frames(2);
        final Query units = match.getBoard().getUnits();
        long worker = Board.NONE;
        for (int i = 0; i < units.getCount() && worker == Board.NONE; i++)
        {
            if (match.getBoard().getUnit(units.getId(i)).getSide() == Match.PLAYER)
            {
                worker = units.getId(i);
            }
        }
        assertEquals(MatchProbe.IDLE, MatchProbe.mindOf(match, worker));
        scene.getSelection().only(match, worker);
        harness.click(PointerButton.RIGHT, target[0], target[1]);
        harness.frames(2);
        assertEquals(MatchProbe.MOVE, MatchProbe.mindOf(match, worker));
        assertEquals(20.5, MatchProbe.destinationX(match, worker), EPSILON);
        assertEquals(14.5, MatchProbe.destinationY(match, worker), EPSILON);
        assertEquals(1, scene.getSelection().size());
    }
}
