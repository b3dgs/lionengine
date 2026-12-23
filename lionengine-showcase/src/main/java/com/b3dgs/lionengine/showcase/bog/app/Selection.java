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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The selection of the player (real-time-strategy.md, "Selection and orders"): the view's, it changes nothing in the
 * world and gives no order by itself.
 *
 * <p>
 * A left click selects the unit under the pointer (within {@value Picking#PICK_RADIUS} m of the middle of its body),
 * else the building or the mine; a click on the ground empties the selection. A drag of more than {@value #DRAG} pixels
 * draws a box and selects the own units in it, or, when none, the first own building in it. {@code SHIFT} with a click
 * adds an own unit to the selection or removes it, with a box adds the own units in it. A double click on an own unit
 * (two clicks within {@value #DOUBLE_TIME} s and {@value #DRAG} pixels) selects every own unit of its kind in view. No
 * limit on the number of units selected. A building is selected alone; another side's unit or building, or a mine, is
 * selected alone and shown, never commanded. {@code CTRL} and a digit keep the selection as a group, the digit selects
 * it again, and twice within {@value #GROUP_TIME} s centers the view on it. Only what the side sees can be picked
 * ({@link Picking#isSeen(Match, int, long)}, ADR-0286). A unit that dies or goes into a mine, a building removed, and
 * what the side no longer sees leave the selection. Played by touch, the taps and the boxes of a finger select instead
 * of the left button ({@link Gesture}, ADR-0290).
 * </p>
 */
final class Selection
{
    /** Distance a press moves before it becomes a box, in pixels. */
    static final double DRAG = 4.0;
    /** Distance from a finger to the middle of the body of an own unit that a tap selects, in pixels. */
    static final double TAP = 10.0;
    /** Time between the two clicks of a double click, in seconds. */
    static final double DOUBLE_TIME = 0.35;
    /** Time between the two presses of a digit that center the view on its group, in seconds. */
    static final double GROUP_TIME = 0.4;

    /** The objects selected. */
    private long[] ids = new long[Board.CAPACITY];
    /** Number of objects selected. */
    private int count;
    /** {@code true} if the selection holds own units, which take orders. */
    private boolean own;
    /** The groups, by digit. */
    private final long[][] groups = new long[Controls.GROUPS][];
    /** The number of units of each group. */
    private final int[] groupCounts = new int[Controls.GROUPS];
    /** The object under the pointer, {@link Board#NONE} if none. */
    private long hovered = Board.NONE;
    /** {@code true} while the left button is held after a press in the world. */
    private boolean pressed;
    /** {@code true} once the press moved enough to be a box. */
    private boolean dragging;
    /** {@code true} while the box is a finger's ({@link Gesture}), which the left button does not follow. */
    private boolean finger;
    /** Horizontal coordinate of the press, in pixels of the frame. */
    private double pressX;
    /** Vertical coordinate of the press, in pixels of the frame. */
    private double pressY;
    /** Horizontal coordinate of the pointer while pressed, in pixels of the frame. */
    private double dragX;
    /** Vertical coordinate of the pointer while pressed, in pixels of the frame. */
    private double dragY;
    /** Time of the selection, in seconds. */
    private double time;
    /** Time of the last click, in seconds. */
    private double clickTime = Double.NEGATIVE_INFINITY;
    /** Horizontal coordinate of the last click, in pixels. */
    private double clickX;
    /** Vertical coordinate of the last click, in pixels. */
    private double clickY;
    /** The unit of the last click. */
    private long clickId = Board.NONE;
    /** The digit pressed last. */
    private int digit;
    /** Time the digit was pressed last, in seconds. */
    private double digitTime = Double.NEGATIVE_INFINITY;
    /** The kind of an own unit newly selected, whose voice answers, {@code null} if none. */
    private Kind voice;
    /** {@code true} if the view is to be centered on the point of the selection. */
    private boolean center;
    /** Horizontal coordinate of the point to center on, in meters. */
    private double centerX;
    /** Vertical coordinate of the point to center on, in meters. */
    private double centerY;

    /**
     * Creates the selection of the player, empty.
     */
    Selection()
    {
        super();
    }

    /**
     * Updates the selection for a step: drops the objects that left the match, finds the object under the pointer and,
     * if asked, reads the clicks, the boxes and the groups.
     *
     * @param match The match.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @param stepSeconds The step, in seconds.
     * @param clicks {@code true} to read the clicks of the left button, {@code false} while a targeting takes them.
     */
    void update(Match match, Controls controls, Lens lens, double stepSeconds, boolean clicks)
    {
        time += stepSeconds;
        prune(match);
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        final boolean world = controls.isPointerInside() && Lens.isInside(x, y);
        hovered = world ? Picking.pick(match, lens.toWorldX(x), lens.toWorldY(y)) : Board.NONE;
        if (clicks && world && controls.wasPressed(Controls.CLICK))
        {
            pressed = true;
            dragging = false;
            pressX = x;
            pressY = y;
        }
        if (pressed && !finger)
        {
            follow(match, controls, lens, x, y);
        }
        final int pressedDigit = controls.getDigit();
        if (pressedDigit > 0)
        {
            group(match, pressedDigit, controls.isDown(Controls.GROUP));
        }
    }

    /**
     * Follows the pointer while the left button is held, and ends the press at its release.
     *
     * @param match The match.
     * @param controls The input.
     * @param lens The world as the frame shows it.
     * @param x The horizontal coordinate of the pointer, in pixels of the frame.
     * @param y The vertical coordinate of the pointer, in pixels of the frame.
     */
    private void follow(Match match, Controls controls, Lens lens, double x, double y)
    {
        dragX = Math.clamp(x, Lens.X, Lens.X + Lens.WIDTH - 1.0);
        dragY = Math.clamp(y, Lens.Y, Lens.Y + Lens.HEIGHT - 1.0);
        dragging = dragging || Math.hypot(dragX - pressX, dragY - pressY) > DRAG;
        if (!controls.isDown(Controls.CLICK))
        {
            pressed = false;
            release(match, lens, controls.isDown(Controls.ADD));
        }
    }

    /**
     * Ends a press: a box when it moved, else a click.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     * @param add {@code true} while {@code SHIFT} is held.
     */
    private void release(Match match, Lens lens, boolean add)
    {
        if (dragging)
        {
            box(match,
                Math.min(lens.toWorldX(pressX), lens.toWorldX(dragX)),
                Math.min(lens.toWorldY(pressY), lens.toWorldY(dragY)),
                Math.max(lens.toWorldX(pressX), lens.toWorldX(dragX)),
                Math.max(lens.toWorldY(pressY), lens.toWorldY(dragY)),
                add);
            dragging = false;
        }
        else
        {
            click(match, lens, Picking.pick(match, lens.toWorldX(pressX), lens.toWorldY(pressY)), add, DRAG);
        }
    }

    /**
     * Selects what a click picked.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     * @param id The object picked, {@link Board#NONE} for the ground.
     * @param add {@code true} while {@code SHIFT} is held.
     * @param reach The distance of the second click of a double click to the first one, in pixels.
     */
    private void click(Match match, Lens lens, long id, boolean add, double reach)
    {
        final boolean twice = isDoubleClick(id, reach);
        clickTime = time;
        clickX = pressX;
        clickY = pressY;
        clickId = id;
        final boolean ownUnit = isOwnUnit(match, id);
        if (ownUnit && twice)
        {
            selectKind(match, lens, match.getBoard().getUnit(id).getKind());
        }
        else if (ownUnit && add && own)
        {
            toggle(id);
        }
        else if (id != Board.NONE)
        {
            choose(id, ownUnit);
            voice = ownUnit ? match.getBoard().getUnit(id).getKind() : null;
        }
        else if (!add)
        {
            clear();
        }
    }

    /**
     * Tells whether a click picks the same object as the last one, soon enough and near enough.
     *
     * @param id The object the click picked.
     * @param reach The distance of the second click to the first one, in pixels.
     * @return {@code true} for the second click of a double click.
     */
    private boolean isDoubleClick(long id, double reach)
    {
        final boolean near = Math.hypot(pressX - clickX, pressY - clickY) <= reach;
        return id != Board.NONE && id == clickId && time - clickTime <= DOUBLE_TIME && near;
    }

    /**
     * Selects the own units in a box, or the first own building in it when none.
     *
     * @param match The match.
     * @param left The left edge of the box, in meters.
     * @param bottom The bottom edge of the box, in meters.
     * @param right The right edge of the box, in meters.
     * @param top The top edge of the box, in meters.
     * @param add {@code true} to add the units to the own units selected.
     */
    private void box(Match match, double left, double bottom, double right, double top, boolean add)
    {
        if (!add || !own)
        {
            count = 0;
            own = false;
        }
        boxUnits(match, left, bottom, right, top);
        if (count == 0)
        {
            final long building = findBuilding(match, left, bottom, right, top);
            if (building != Board.NONE)
            {
                choose(building, false);
            }
        }
    }

    /**
     * Adds the own units in a box, the middle of their body inside it, to the selection.
     *
     * @param match The match.
     * @param left The left edge of the box, in meters.
     * @param bottom The bottom edge of the box, in meters.
     * @param right The right edge of the box, in meters.
     * @param top The top edge of the box, in meters.
     */
    private void boxUnits(Match match, double left, double bottom, double right, double top)
    {
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = board.getPosition(id);
            final double y = position.getY() + Picking.BODY;
            final boolean in = position.getX() >= left && position.getX() <= right && y >= bottom && y <= top;
            if (in && board.getUnit(id).getSide() == match.getPlayer() && indexOf(id) < 0 && Picking.isShown(board, id))
            {
                append(id);
                own = true;
                voice = board.getUnit(id).getKind();
            }
        }
    }

    /**
     * Returns the first own building a box touches.
     *
     * @param match The match.
     * @param left The left edge of the box, in meters.
     * @param bottom The bottom edge of the box, in meters.
     * @param right The right edge of the box, in meters.
     * @param top The top edge of the box, in meters.
     * @return The building, {@link Board#NONE} if none.
     */
    private static long findBuilding(Match match, double left, double bottom, double right, double top)
    {
        final Board board = match.getBoard();
        final Query buildings = board.getBuildings();
        long found = Board.NONE;
        for (int i = 0; i < buildings.getCount() && found == Board.NONE; i++)
        {
            final Building building = board.getBuilding(buildings.getId(i));
            final int size = building.getKind().getSize();
            final boolean across = building.getCellX() < right && building.getCellX() + size > left;
            final boolean shown = Picking.isShown(board, buildings.getId(i));
            final boolean high = building.getCellY() < top && building.getCellY() + size + Picking.ROOF > bottom;
            if (building.getSide() == match.getPlayer() && across && high && shown)
            {
                found = buildings.getId(i);
            }
        }
        return found;
    }

    /**
     * Selects every own unit of a kind in view.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     * @param kind The kind.
     */
    private void selectKind(Match match, Lens lens, Kind kind)
    {
        count = 0;
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Transformable position = board.getPosition(id);
            if (isOwnUnit(match, id) && board.getUnit(id).getKind() == kind && Picking.isShown(board, id)
                && lens.isInView(position.getX(), position.getY()))
            {
                append(id);
            }
        }
        own = count > 0;
        voice = kind;
    }

    /**
     * Keeps the selection as a group, or selects a group again; the same digit twice in a short time centers the view
     * on its group.
     *
     * @param match The match.
     * @param pressedDigit The digit, from {@code 1}.
     * @param keep {@code true} to keep the selection as the group.
     */
    private void group(Match match, int pressedDigit, boolean keep)
    {
        final int index = pressedDigit - 1;
        if (keep)
        {
            final int size = own ? count : 0;
            groups[index] = new long[size];
            System.arraycopy(ids, 0, groups[index], 0, size);
            groupCounts[index] = size;
        }
        else if (groupCounts[index] > 0)
        {
            count = 0;
            for (int i = 0; i < groupCounts[index]; i++)
            {
                if (match.getBoard().isUnit(groups[index][i]))
                {
                    append(groups[index][i]);
                }
            }
            own = count > 0;
            if (pressedDigit == digit && time - digitTime <= GROUP_TIME && own)
            {
                centerOn(match);
            }
        }
        digit = keep ? 0 : pressedDigit;
        digitTime = time;
    }

    /**
     * Asks the view to center on the middle of the units selected.
     *
     * @param match The match.
     */
    private void centerOn(Match match)
    {
        double x = 0.0;
        double y = 0.0;
        for (int i = 0; i < count; i++)
        {
            final Transformable position = match.getBoard().getPosition(ids[i]);
            x += position.getX();
            y += position.getY();
        }
        centerX = x / count;
        centerY = y / count;
        center = true;
    }

    /**
     * Tells whether an object is an own unit.
     *
     * @param match The match.
     * @param id The object.
     * @return {@code true} if a unit of the side of the player.
     */
    private static boolean isOwnUnit(Match match, long id)
    {
        final Board board = match.getBoard();
        return id != Board.NONE && board.isUnit(id) && board.getSideOf(id) == match.getPlayer();
    }

    /**
     * Selects one object alone.
     *
     * @param id The object.
     * @param ownUnit {@code true} if it is an own unit.
     */
    private void choose(long id, boolean ownUnit)
    {
        count = 0;
        append(id);
        own = ownUnit;
    }

    /**
     * Selects an own unit alone: a click on its icon in the panel (ADR-0285). Its voice answers.
     *
     * @param match The match.
     * @param id The unit, kept only if it is an own unit of the match.
     */
    void only(Match match, long id)
    {
        if (isOwnUnit(match, id))
        {
            choose(id, true);
            voice = match.getBoard().getUnit(id).getKind();
        }
    }

    /**
     * Selects by the tap of a finger on an own unit (ADR-0290): the nearest own unit shown within {@value #TAP}
     * pixels of the finger, from the middle of its body; a second tap on the same unit within {@value #DOUBLE_TIME} s
     * and {@value #TAP} pixels of the first selects every own unit of its kind in view, as a double click.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     * @param x The horizontal coordinate of the finger, in pixels of the frame.
     * @param y The vertical coordinate of the finger, in pixels of the frame, Y down.
     * @return {@code true} if an own unit was tapped, {@code false} if none is near the finger (nothing changes then).
     */
    boolean tapOwn(Match match, Lens lens, double x, double y)
    {
        final long id = Picking.pickOwn(match, lens.toWorldX(x), lens.toWorldY(y), TAP / Lens.SCALE);
        if (id != Board.NONE)
        {
            pressX = x;
            pressY = y;
            click(match, lens, id, false, TAP);
        }
        return id != Board.NONE;
    }

    /**
     * Selects by the tap of a finger on what is not an own unit, without own units selected (ADR-0290): what a click
     * there selects, the selection emptied on the ground.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     * @param x The horizontal coordinate of the finger, in pixels of the frame.
     * @param y The vertical coordinate of the finger, in pixels of the frame, Y down.
     */
    void tapOther(Match match, Lens lens, double x, double y)
    {
        pressX = x;
        pressY = y;
        click(match, lens, Picking.pick(match, lens.toWorldX(x), lens.toWorldY(y)), false, TAP);
    }

    /**
     * Draws the box of a finger (ADR-0290), kept inside the world.
     *
     * @param fromX The horizontal coordinate where the finger touched down, in pixels of the frame.
     * @param fromY The vertical coordinate where the finger touched down, in pixels of the frame, Y down.
     * @param toX The horizontal coordinate of the finger, in pixels of the frame.
     * @param toY The vertical coordinate of the finger, in pixels of the frame, Y down.
     */
    void stretch(double fromX, double fromY, double toX, double toY)
    {
        pressed = true;
        finger = true;
        dragging = true;
        pressX = fromX;
        pressY = fromY;
        dragX = Math.clamp(toX, Lens.X, Lens.X + Lens.WIDTH - 1.0);
        dragY = Math.clamp(toY, Lens.Y, Lens.Y + Lens.HEIGHT - 1.0);
    }

    /**
     * Selects the box of a finger lifted: the own units in it, or the first own building in it when none.
     *
     * @param match The match.
     * @param lens The world as the frame shows it.
     */
    void drop(Match match, Lens lens)
    {
        if (pressed && finger)
        {
            pressed = false;
            finger = false;
            release(match, lens, false);
        }
    }

    /**
     * Forgets the box of a finger without selecting it.
     */
    void unpress()
    {
        if (finger)
        {
            pressed = false;
            finger = false;
            dragging = false;
        }
    }

    /**
     * Adds an own unit to the selection, or removes it when it is in it already.
     *
     * @param id The unit.
     */
    private void toggle(long id)
    {
        final int index = indexOf(id);
        if (index < 0)
        {
            append(id);
        }
        else
        {
            System.arraycopy(ids, index + 1, ids, index, count - index - 1);
            count--;
            own = count > 0;
        }
    }

    /**
     * Appends an object to the selection, the array grown when full.
     *
     * @param id The object.
     */
    private void append(long id)
    {
        if (count == ids.length)
        {
            final long[] grown = new long[Math.max(Board.CAPACITY, count * 2)];
            System.arraycopy(ids, 0, grown, 0, count);
            ids = grown;
        }
        ids[count] = id;
        count++;
    }

    /**
     * Returns the rank of an object in the selection.
     *
     * @param id The object.
     * @return The rank, {@code -1} if not selected.
     */
    private int indexOf(long id)
    {
        int index = -1;
        for (int i = 0; i < count && index < 0; i++)
        {
            if (ids[i] == id)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Drops the objects that left the match or that the side no longer sees: at each update, and after the step of the
     * match, before the panel and the frame read the selection.
     *
     * @param match The match.
     */
    void prune(Match match)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            if (match.getBoard().getWorld().isAlive(ids[i]) && Picking.isSeen(match, match.getPlayer(), ids[i]))
            {
                ids[kept] = ids[i];
                kept++;
            }
        }
        count = kept;
        own = own && count > 0;
    }

    /**
     * Empties the selection.
     */
    void clear()
    {
        count = 0;
        own = false;
    }

    /**
     * Returns the own units selected, for an order.
     *
     * @return A copy of the units, empty if the selection holds no own unit.
     */
    long[] getOwnUnits()
    {
        final long[] units = new long[own ? count : 0];
        System.arraycopy(ids, 0, units, 0, units.length);
        return units;
    }

    /**
     * Takes the kind of an own unit newly selected, whose voice answers the selection.
     *
     * @return The kind, {@code null} if none was selected since the last call.
     */
    Kind takeVoice()
    {
        final Kind taken = voice;
        voice = null;
        return taken;
    }

    /**
     * Tells whether the view is to be centered on a group, and forgets it.
     *
     * @return {@code true} once after a digit was pressed twice.
     */
    boolean takeCenter()
    {
        final boolean taken = center;
        center = false;
        return taken;
    }

    /**
     * Returns the horizontal coordinate of the point to center the view on.
     *
     * @return The coordinate, in meters.
     */
    double getCenterX()
    {
        return centerX;
    }

    /**
     * Returns the vertical coordinate of the point to center the view on.
     *
     * @return The coordinate, in meters.
     */
    double getCenterY()
    {
        return centerY;
    }

    /**
     * Tells whether the selection holds own units, which take orders.
     *
     * @return {@code true} if commanding.
     */
    boolean isCommanding()
    {
        return own;
    }

    /**
     * Tells whether the selection holds an own worker.
     *
     * @param board The objects.
     * @return {@code true} if one of the own units selected is a worker.
     */
    boolean hasWorker(Board board)
    {
        boolean found = false;
        for (int i = 0; i < count && own && !found; i++)
        {
            found = board.getUnit(ids[i]).getKind().isWorker();
        }
        return found;
    }

    /**
     * Tells whether an object is selected.
     *
     * @param id The object.
     * @return {@code true} if selected.
     */
    boolean contains(long id)
    {
        return indexOf(id) >= 0;
    }

    /**
     * Returns the number of objects selected.
     *
     * @return The count.
     */
    int size()
    {
        return count;
    }

    /**
     * Returns an object of the selection.
     *
     * @param index The rank, below {@link #size()}.
     * @return The object.
     */
    long get(int index)
    {
        return ids[index];
    }

    /**
     * Returns the object under the pointer.
     *
     * @return The object, {@link Board#NONE} if none.
     */
    long getHovered()
    {
        return hovered;
    }

    /**
     * Tells whether a box is drawn.
     *
     * @return {@code true} while a press moved more than {@value #DRAG} pixels.
     */
    boolean isDragging()
    {
        return pressed && dragging;
    }

    /**
     * Returns the left edge of the box.
     *
     * @return The edge, in pixels of the frame.
     */
    double getBoxLeft()
    {
        return Math.min(pressX, dragX);
    }

    /**
     * Returns the top edge of the box.
     *
     * @return The edge, in pixels of the frame.
     */
    double getBoxTop()
    {
        return Math.min(pressY, dragY);
    }

    /**
     * Returns the width of the box.
     *
     * @return The width, in pixels.
     */
    double getBoxWidth()
    {
        return Math.abs(dragX - pressX);
    }

    /**
     * Returns the height of the box.
     *
     * @return The height, in pixels.
     */
    double getBoxHeight()
    {
        return Math.abs(dragY - pressY);
    }
}
