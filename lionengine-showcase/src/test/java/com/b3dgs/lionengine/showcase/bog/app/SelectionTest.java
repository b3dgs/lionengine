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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MineSpot;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the selection of the player (real-time-strategy.md, "Selection and orders"): a click, a box, {@code SHIFT},
 * a double click, another side's unit, a building and a mine, the groups on the digits, a unit that leaves the match.
 */
final class SelectionTest
{
    /** Middle of the view, in meters. */
    private static final double MIDDLE = 20.0;

    /** The maps. */
    private final Fixtures fixtures = new Fixtures();
    /** The input. */
    private final Controls controls = new Controls(new Settings());
    /** The selection of side 1. */
    private final Selection selection = new Selection();
    /** The world as the frame shows it. */
    private final Lens lens = new Lens();
    /** The match. */
    private Match match;

    /**
     * Creates a match on Mire Crossing, the view on the middle of its bottom-left quarter.
     */
    @BeforeEach
    void start()
    {
        match = new Match(fixtures.getMaps().getCrossing(), Faction.GOBLINS, Faction.SKELETONS, 1L);
        final Camera camera = new Scroll().getCamera();
        camera.setPosition(MIDDLE, MIDDLE);
        camera.snap();
        lens.aim(camera, 1.0);
    }

    /**
     * Releases the maps.
     */
    @AfterEach
    void close()
    {
        fixtures.close();
    }

    /**
     * Adds a unit and lets it join the match.
     *
     * @param kind Its kind.
     * @param side Its side.
     * @param x Its horizontal coordinate, in meters.
     * @param y Its vertical coordinate, in meters.
     * @return Its id.
     */
    private long add(Kind kind, int side, double x, double y)
    {
        final long id = match.addUnit(kind, side, x, y);
        match.getBoard().flush();
        return id;
    }

    /**
     * Returns the horizontal place of the frame of a world coordinate.
     *
     * @param x The coordinate, in meters.
     * @return The place, in pixels of the frame.
     */
    private double frameX(double x)
    {
        return Lens.X + lens.toViewX(x) + 0.5;
    }

    /**
     * Returns the vertical place of the frame of a world coordinate.
     *
     * @param y The coordinate, in meters.
     * @return The place, in pixels of the frame.
     */
    private double frameY(double y)
    {
        return Lens.Y + lens.toViewY(y) + 0.5;
    }

    /**
     * Runs a step of the selection.
     */
    private void step()
    {
        controls.advance();
        selection.update(match, controls, lens, Fixtures.STEP, true);
    }

    /**
     * Moves the pointer, then runs a step.
     *
     * @param x The horizontal place, in pixels of the frame.
     * @param y The vertical place, in pixels of the frame.
     */
    private void point(double x, double y)
    {
        controls.getInput().getState().setPointer(0, x, y, true);
        step();
    }

    /**
     * Clicks the left button at the middle of the body of a unit.
     *
     * @param id The unit.
     */
    private void click(long id)
    {
        final Transformable position = match.getBoard().getPosition(id);
        click(frameX(position.getX()), frameY(position.getY() + Picking.BODY));
    }

    /**
     * Clicks the left button at a place of the frame.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     */
    private void click(double x, double y)
    {
        final InputState state = controls.getInput().getState();
        state.setPointer(0, x, y, true);
        state.press(PointerButton.LEFT);
        step();
        state.release(PointerButton.LEFT);
        step();
    }

    /**
     * Drags a box with the left button between two points of the world.
     *
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters.
     * @param right The right edge, in meters.
     * @param top The top edge, in meters.
     */
    private void drag(double left, double bottom, double right, double top)
    {
        final InputState state = controls.getInput().getState();
        state.setPointer(0, frameX(left), frameY(top), true);
        state.press(PointerButton.LEFT);
        step();
        point(frameX(right), frameY(bottom));
        assertTrue(selection.isDragging());
        state.release(PointerButton.LEFT);
        step();
    }

    /**
     * Runs a step with a key held.
     *
     * @param code The key.
     * @param action What is done while it is held.
     */
    private void holding(int code, Runnable action)
    {
        controls.getInput().getState().press(code);
        action.run();
        controls.getInput().getState().release(code);
        step();
    }

    /**
     * A click selects the unit under the pointer and asks for its voice; a click on the ground empties the selection.
     */
    @Test
    void testClick()
    {
        final long digger = add(Kind.GOBLIN_DIGGER, 1, 18.5, 18.5);
        click(digger);
        assertEquals(1, selection.size());
        assertEquals(digger, selection.get(0));
        assertTrue(selection.isCommanding());
        assertEquals(Kind.GOBLIN_DIGGER, selection.takeVoice());
        assertNull(selection.takeVoice());
        assertEquals(digger, selection.getHovered());
        click(frameX(MIDDLE + 3.0), frameY(MIDDLE + 3.0));
        assertEquals(0, selection.size());
        assertFalse(selection.isCommanding());
        assertEquals(Board.NONE, selection.getHovered());
    }

    /**
     * A box selects the own units in it, not the other side's; {@code SHIFT} with a click adds a unit or removes it,
     * with a box adds the units in it.
     */
    @Test
    void testBoxAndShift()
    {
        final long first = add(Kind.GOBLIN_RAIDER, 1, 16.5, 16.5);
        final long second = add(Kind.GOBLIN_RAIDER, 1, 17.5, 16.5);
        final long enemy = add(Kind.SKELETON_GUARD, 2, 17.5, 17.5);
        final long far = add(Kind.GOBLIN_RAIDER, 1, 22.5, 16.5);
        drag(16.0, 16.0, 18.0, 18.5);
        assertEquals(2, selection.size());
        assertTrue(selection.contains(first) && selection.contains(second) && !selection.contains(enemy));
        holding(Key.SHIFT_LEFT, () -> click(far));
        assertEquals(3, selection.size());
        holding(Key.SHIFT_LEFT, () -> click(first));
        assertEquals(2, selection.size());
        assertFalse(selection.contains(first));
        holding(Key.SHIFT_LEFT, () -> drag(16.0, 16.0, 16.9, 17.5));
        assertEquals(3, selection.size());
        assertEquals(3, selection.getOwnUnits().length);
    }

    /**
     * A double click on an own unit selects every own unit of its kind in view.
     */
    @Test
    void testDoubleClick()
    {
        final long first = add(Kind.GOBLIN_SLINGER, 1, 14.5, 14.5);
        add(Kind.GOBLIN_SLINGER, 1, 24.5, 22.5);
        add(Kind.GOBLIN_RAIDER, 1, 15.5, 15.5);
        add(Kind.GOBLIN_SLINGER, 1, 50.5, 50.5);
        add(Kind.GOBLIN_SLINGER, 2, 16.5, 14.5);
        click(first);
        assertEquals(1, selection.size());
        click(first);
        assertEquals(2, selection.size());
        assertTrue(selection.isCommanding());
    }

    /**
     * Another side's unit, a building or a mine is selected alone and never commanded; a box with no own unit selects
     * the own town hall it touches.
     */
    @Test
    void testOthers()
    {
        final long enemy = add(Kind.BONE_THRALL, 2, 19.5, 19.5);
        click(enemy);
        assertEquals(1, selection.size());
        assertFalse(selection.isCommanding());
        assertEquals(0, selection.getOwnUnits().length);
        final Level level = match.getLevel();
        final double hallX = level.getStartX(1) + 1.5;
        final double hallY = level.getStartY(1) + 1.5;
        assertTrue(match.getBoard().isBuilding(Picking.pick(match, hallX, hallY)));
        final MineSpot mine = level.getMines().get(0);
        final long picked = Picking.pick(match, mine.x() + 1.5, mine.y() + 1.0);
        assertTrue(match.getBoard().getMine(picked).getGold() > 0);
        assertEquals(Board.NONE, Picking.pick(match, MIDDLE + 1.5, MIDDLE + 1.5));
        final Camera camera = new Scroll().getCamera();
        camera.setPosition(hallX + 2.0, hallY + 2.0);
        camera.snap();
        lens.aim(camera, 1.0);
        drag(hallX - 0.5, hallY + 1.2, hallX + 0.5, hallY + 2.0);
        assertEquals(1, selection.size());
        assertTrue(match.getBoard().isBuilding(selection.get(0)));
        assertFalse(selection.isCommanding());
    }

    /**
     * {@code CTRL} and a digit keep the selection, the digit selects it again, twice soon centers the view on it; a unit
     * that leaves the match leaves the selection and its group.
     */
    @Test
    void testGroups()
    {
        final long first = add(Kind.GOBLIN_RAIDER, 1, 16.5, 16.5);
        final long second = add(Kind.GOBLIN_RAIDER, 1, 18.5, 16.5);
        drag(16.0, 16.0, 19.0, 17.5);
        holding(Key.CONTROL_LEFT, () -> holding(Key.DIGIT_3, this::step));
        click(frameX(MIDDLE + 3.0), frameY(MIDDLE + 3.0));
        assertEquals(0, selection.size());
        holding(Key.DIGIT_3, this::step);
        assertEquals(2, selection.size());
        assertFalse(selection.takeCenter());
        holding(Key.DIGIT_3, this::step);
        assertTrue(selection.takeCenter());
        assertEquals(17.5, selection.getCenterX(), 1E-9);
        assertEquals(16.5, selection.getCenterY(), 1E-9);
        match.getBoard().getWorld().remove(first);
        match.getBoard().flush();
        step();
        assertEquals(1, selection.size());
        assertEquals(second, selection.get(0));
        click(frameX(MIDDLE + 3.0), frameY(MIDDLE + 3.0));
        holding(Key.DIGIT_3, this::step);
        assertEquals(1, selection.size());
        holding(Key.DIGIT_4, this::step);
        assertEquals(1, selection.size());
    }
}
