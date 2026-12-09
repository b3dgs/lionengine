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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The finger of a match played by touch, over the world (ADR-0272, "Touch play on Android"; ADR-0290): each gesture is
 * decided at the release, as in Grim Hollow, from where the finger touched down, how far it moved and how long it was
 * held.
 *
 * <p>
 * A finger that touches down on the world, outside the panel and the top bar, waits. Lifted without moving more than
 * {@value #SLOP} pixels, it is a tap where it touched down: in a targeting of the panel, the order of the targeting
 * there (a move, a gather, an attack, an attack-move, a building placed); else on an own unit (the nearest own unit
 * within {@value #TAP} pixels of the finger), that unit selected, every own unit of its kind in view at the second of a
 * double tap; else with own units selected, the order of a right click there; else what a click selects there.
 * Moved more than {@value #SLOP} pixels before {@value #HOLD} s, it drags the view, the world following the finger
 * until it is lifted. Held {@value #HOLD} s without moving, then moved, it draws a selection box from where it touched
 * down, selected at the release. A finger that touches down on the panel, the top bar or the minimap is theirs until it
 * is lifted. Runtime thread only.
 * </p>
 */
final class Gesture
{
    /** Distance from a finger to the middle of the body of an own unit that a tap selects, in pixels. */
    static final double TAP = 10.0;
    /** Move of a finger that ends a tap, in pixels. */
    static final double SLOP = 6.0;
    /** Time a still finger is held before a move draws a box, in seconds. */
    static final double HOLD = 0.4;

    /** No finger on the world. */
    private static final int IDLE = 0;
    /** A finger on the world, still and held less than {@value #HOLD} s. */
    private static final int WAIT = 1;
    /** A finger on the world, still and held {@value #HOLD} s or more. */
    private static final int HELD = 2;
    /** A finger dragging the view. */
    private static final int DRAG = 3;
    /** A finger drawing a selection box. */
    private static final int BOX = 4;
    /** A finger that touched down on the panel, the top bar or the minimap. */
    private static final int AWAY = 5;

    /** The selection of the player. */
    private final Selection selection;
    /** The orders of the player. */
    private final Commands commands;
    /** The scroll of the view. */
    private final Scroll scroll;
    /** The state of the finger. */
    private int state = IDLE;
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
        state = IDLE;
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
            state = world ? WAIT : AWAY;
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
        if (state == WAIT || state == HELD)
        {
            tap(match, lens);
        }
        else if (state == BOX)
        {
            selection.drop(match, lens);
        }
        state = IDLE;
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
        final boolean moved = Math.hypot(x - downX, y - downY) > SLOP;
        if (state == WAIT && moved)
        {
            state = DRAG;
        }
        else if (state == WAIT && duration >= HOLD)
        {
            state = HELD;
        }
        else if (state == HELD && moved)
        {
            state = BOX;
        }
        if (state == DRAG)
        {
            scroll.drag(x - lastX, y - lastY);
        }
        else if (state == BOX)
        {
            selection.stretch(downX, downY, x, y);
        }
        lastX = x;
        lastY = y;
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
                selection.tap(match, lens, downX, downY);
            }
        }
    }

    /**
     * Tells whether a finger draws a box or drags the view.
     *
     * @return {@code true} while a finger on the world drags the view or draws a box.
     */
    boolean isMoving()
    {
        return state == DRAG || state == BOX;
    }
}
