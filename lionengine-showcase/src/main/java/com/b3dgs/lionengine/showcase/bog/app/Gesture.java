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

import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * The finger of a match played by touch, over the world (real-time-strategy.md, "Touch play"; ADR-0290): each gesture
 * is decided at the release, as in Grim Hollow, from where the finger touched down, how far it moved and how long it
 * was held.
 *
 * <p>
 * A finger that touches down on the world, outside the panel and the top bar, waits. Lifted without moving more than
 * {@value #SLOP} pixels, it is a tap where it touched down: in a targeting of the panel, the order of the targeting
 * there (a move, a gather, an attack, an attack-move, a building placed); else on an own unit (the nearest own unit
 * within {@value Selection#TAP} pixels of the finger), that unit selected, every own unit of its kind in view at the
 * second of a double tap; else with own units selected, the order of a right click there; else what a click selects
 * there.
 * Moved more than {@value #SLOP} pixels before {@value #HOLD} s, it drags the view, the world following the finger
 * until it is lifted. Held {@value #HOLD} s without moving, then moved, it draws a selection box from where it touched
 * down, selected at the release. While a building is placed, a finger held {@value #SHOW} s or moved carries its
 * footprint {@value #LIFT} pixels above it, so that the finger never covers the place, scrolls the view near its edges
 * and places the building at the release; a release out of the world keeps it to place (ADR-0640). A finger that
 * touches down on the panel, the top bar or the minimap is theirs until it is lifted. Runtime thread only.
 * </p>
 */
final class Gesture
{
    /** Move of a finger that ends a tap, in pixels. */
    static final double SLOP = 6.0;
    /** Time a still finger is held before a move draws a box, in seconds. */
    static final double HOLD = 0.4;

    /** Time a still finger is held before it carries the footprint of a building, in seconds. */
    static final double SHOW = 0.15;
    /** Distance of the footprint carried above the finger, in pixels. */
    static final double LIFT = 40.0;

    /** Distance from the edges of the world where the footprint carried scrolls the view, in pixels. */
    private static final double EDGE = 24.0;
    /** Speed of that scroll, in pixels per second. */
    private static final double EDGE_SPEED = 160.0;

    /** The selection of the player. */
    private final Selection selection;
    /** The orders of the player. */
    private final Commands commands;
    /** The scroll of the view. */
    private final Scroll scroll;
    /** The state of the finger. */
    private State state = State.IDLE;
    /** Where the finger touched down, in pixels of the frame. */
    private double downX;
    /** Where the finger touched down, in pixels of the frame, Y down. */
    private double downY;
    /** Where the finger was at the previous step, in pixels of the frame. */
    private double lastX;
    /** Where the finger was at the previous step, in pixels of the frame, Y down. */
    private double lastY;
    /** Time the finger has been held, in seconds. */
    private double duration;

    /**
     * Creates the gesture of a player, no finger down.
     *
     * @param selection The selection of the player.
     * @param commands The orders of the player.
     * @param scroll The scroll of the view.
     */
    Gesture(Selection selection, Commands commands, Scroll scroll)
    {
        this.selection = selection;
        this.commands = commands;
        this.scroll = scroll;
    }

    /**
     * Forgets the finger and the box it drew: a new match, or the pause page opened.
     */
    void reset()
    {
        state = State.IDLE;
        selection.unpress();
    }

    /**
     * Reads the finger of a step, after the panel and the minimap, and gives its selection, its order or its drag.
     *
     * @param match The match.
     * @param controls The input: the first finger is the pointer and its left button.
     * @param lens The world as the frame shows it, aimed for the step.
     * @param over {@code true} if the panel took the pointer at this step.
     * @param seconds The step, in seconds.
     */
    void update(Match match, Controls controls, Lens lens, boolean over, double seconds)
    {
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        final boolean down = controls.isDown(Controls.CLICK);
        if (controls.wasPressed(Controls.CLICK))
        {
            final boolean world = !over && controls.isPointerInside() && Lens.isInside(x, y);
            state = world ? State.WAIT : State.AWAY;
            downX = x;
            downY = y;
            lastX = x;
            lastY = y;
            duration = 0.0;
        }
        else if (!down)
        {
            lift(match, lens);
        }
        else
        {
            move(x, y, seconds);
            if (state == State.CARRY)
            {
                scroll(x, lifted(), seconds);
            }
        }
    }

    /**
     * Ends the gesture of a finger lifted: a tap, or the box selected.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     */
    private void lift(Match match, Lens lens)
    {
        if (state == State.WAIT || state == State.HELD)
        {
            tap(match, lens);
        }
        else if (state == State.BOX)
        {
            selection.drop(match, lens);
        }
        else if (state == State.CARRY && Lens.isInside(lastX, lifted()))
        {
            commands.tap(match, selection, lens.toWorldX(lastX), lens.toWorldY(lifted()));
        }
        state = State.IDLE;
    }

    /**
     * Follows a finger held: the wait of a tap, the drag of the view, the box.
     *
     * @param x The horizontal position of the finger, in pixels of the frame.
     * @param y The vertical position of the finger, in pixels of the frame, Y down.
     * @param seconds The step, in seconds.
     */
    private void move(double x, double y, double seconds)
    {
        duration += seconds;
        change(Math.hypot(x - downX, y - downY) > SLOP);
        if (state == State.DRAG)
        {
            scroll.drag(x - lastX, y - lastY);
        }
        else if (state == State.BOX)
        {
            selection.stretch(downX, downY, x, y);
        }
        lastX = x;
        lastY = y;
    }

    /**
     * Changes what the finger does once it moved or was held for long enough.
     *
     * @param moved {@code true} if the finger is away from where it touched down.
     */
    private void change(boolean moved)
    {
        if (state == State.HELD && moved)
        {
            state = State.BOX;
        }
        else if (state == State.WAIT)
        {
            final boolean placing = commands.getPlacing() != null;
            if (moved || placing && duration >= SHOW)
            {
                state = placing ? State.CARRY : State.DRAG;
            }
            else if (duration >= HOLD)
            {
                state = State.HELD;
            }
        }
    }

    /**
     * Scrolls the view while the footprint carried is near the edges of the world.
     *
     * @param x The horizontal position of the footprint, in pixels of the frame.
     * @param y The vertical position of the footprint, in pixels of the frame, Y down.
     * @param seconds The step, in seconds.
     */
    private void scroll(double x, double y, double seconds)
    {
        final double way = EDGE_SPEED * seconds;
        scroll.drag(way * edge(x - Lens.X, Lens.WIDTH), way * edge(y - Lens.Y, Lens.HEIGHT));
    }

    /**
     * Returns the way the world goes for a place on an axis of the view.
     *
     * @param position The place from the low edge, in pixels.
     * @param size The size of the view, in pixels.
     * @return {@code 1} near the low edge or past it, {@code -1} near the high one, {@code 0} elsewhere.
     */
    private static double edge(double position, double size)
    {
        final double way;
        if (position < EDGE)
        {
            way = 1.0;
        }
        else if (position > size - EDGE)
        {
            way = -1.0;
        }
        else
        {
            way = 0.0;
        }
        return way;
    }

    /**
     * Returns where the finger carries the footprint: above it, less and less near the bottom of the view, so that
     * every place can be reached.
     *
     * @return The place, in pixels of the frame, Y down.
     */
    private double lifted()
    {
        final double under = Math.max(0.0, Lens.FRAME_HEIGHT - lastY);
        return lastY - LIFT * Math.min(1.0, under / (2.0 * LIFT));
    }

    /**
     * Returns the horizontal place of the footprint of the building placed.
     *
     * @return The place above the finger that carries it, else the middle of the view, in pixels of the frame.
     */
    double getPlaceX()
    {
        return state == State.CARRY ? lastX : Lens.X + Lens.WIDTH / 2.0;
    }

    /**
     * Returns the vertical place of the footprint of the building placed.
     *
     * @return The place above the finger that carries it, else the middle of the view, in pixels of the frame, Y down.
     */
    double getPlaceY()
    {
        return state == State.CARRY ? lifted() : Lens.Y + Lens.HEIGHT / 2.0;
    }

    /**
     * Gives the tap of a finger where it touched down.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     */
    private void tap(Match match, Lens lens)
    {
        final double worldX = lens.toWorldX(downX);
        final double worldY = lens.toWorldY(downY);
        if (commands.isTargeting())
        {
            commands.tap(match, selection, worldX, worldY);
        }
        else if (!selection.tapOwn(match, lens, downX, downY))
        {
            if (selection.isCommanding())
            {
                commands.tap(match, selection, worldX, worldY);
            }
            else
            {
                selection.tapOther(match, lens, downX, downY);
            }
        }
    }

    /**
     * What the finger does.
     */
    private enum State
    {
        /** No finger on the world. */
        IDLE,
        /** A finger on the world, still and held less than {@value Gesture#HOLD} s. */
        WAIT,
        /** A finger on the world, still and held {@value Gesture#HOLD} s or more. */
        HELD,
        /** A finger dragging the view. */
        DRAG,
        /** A finger drawing a selection box. */
        BOX,
        /** A finger carrying the footprint of a building above it. */
        CARRY,
        /** A finger that touched down on the panel, the top bar or the minimap. */
        AWAY
    }
}
