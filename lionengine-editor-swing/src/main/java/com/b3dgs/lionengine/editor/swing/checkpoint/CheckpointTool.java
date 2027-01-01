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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import java.awt.event.KeyEvent;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.GameTool;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tool of the checkpoints in the level tab: while the button to add is on, a click adds one on the ground under
 * the pointer, where the player comes back, its area over it; a drag moves a checkpoint, its restart alone by its
 * point, or the start of the level. The list gives the order, the form the values.
 * 
 * @since 11.0.0
 */
public final class CheckpointTool implements GameTool
{
    /** Color of a checkpoint: amber. */
    private static final int COLOR = 0xFFFFC040;
    /** Color of the selected one: white. */
    private static final int CHOSEN_COLOR = 0xFFFFFFFF;
    /** Color of the start: green. */
    private static final int START_COLOR = 0xFF40FF60;
    /** Color of the way between them, half transparent. */
    private static final int WAY = 0x80FFC040;
    /** Radius of a restart, tiles. */
    private static final double RADIUS = 0.3;
    /** Half a tile. */
    private static final double HALF = 0.5;
    /** The index of the start in the list. */
    static final int START_INDEX = -1;
    /** No selection. */
    private static final int NONE = -2;

    /** The tab. */
    private final GameToolContext context;
    /** How the game uses them. */
    private final CheckpointRules rules;
    /** The list. */
    private final CheckpointList list;
    /** The form. */
    private final CheckpointForm form;
    /** The places. */
    private LevelPlaces places;
    /** The index of the selected one by order, {@link #START_INDEX}, or {@link #NONE}. */
    private int selected = NONE;
    /** The pointer, {@code null} outside. */
    private GameToolPress pointer;
    /** The press of the drag in progress, {@code null} for none. */
    private GameToolPress start;
    /** {@code true} if the drag moves the restart alone. */
    private boolean restart;

    /**
     * Create the tool.
     * 
     * @param context The tab.
     * @param rules How the game uses the start and the checkpoints.
     * @since 11.0.0
     */
    public CheckpointTool(GameToolContext context, CheckpointRules rules)
    {
        super();
        this.context = context;
        this.rules = rules;
        list = new CheckpointList(this);
        form = new CheckpointForm(this);
    }

    @Override
    public String getName()
    {
        return "Checkpoints";
    }

    @Override
    public Icon getIcon()
    {
        return EditorIcon.CHECKPOINT;
    }

    @Override
    public String getUse()
    {
        return "add, move and order where the player starts and comes back";
    }

    @Override
    public int getKey()
    {
        return KeyEvent.VK_C;
    }

    @Override
    public JComponent getPalette()
    {
        return list.getComponent();
    }

    @Override
    public JComponent getProperties()
    {
        return form.getComponent();
    }

    /**
     * Get the places of the level.
     * 
     * @return The places.
     */
    LevelPlaces getPlaces()
    {
        return places;
    }

    /**
     * Get the list.
     * 
     * @return The list.
     */
    CheckpointList getList()
    {
        return list;
    }

    /**
     * Get the selected checkpoint.
     * 
     * @return The checkpoint, {@code null} for none or the start.
     */
    LevelCheckpoint getSelected()
    {
        final List<LevelCheckpoint> checkpoints = places.getCheckpoints();
        return selected >= 0 && selected < checkpoints.size() ? checkpoints.get(selected) : null;
    }

    /**
     * Tell whether the start is selected.
     * 
     * @return {@code true} if it is.
     */
    boolean isStartSelected()
    {
        return selected == START_INDEX && places.getStart() != null;
    }

    /**
     * Select a place.
     * 
     * @param index The index of the checkpoint by order, -1 for the start, lower for none.
     */
    void select(int index)
    {
        selected = index;
        list.show(places, selected);
        form.show();
        context.repaint();
    }

    /**
     * Show the selected place in the middle of the view.
     */
    void go()
    {
        final LevelCheckpoint checkpoint = getSelected();
        if (checkpoint != null)
        {
            context.center(checkpoint.restartX(), checkpoint.restartY());
        }
        else if (isStartSelected())
        {
            context.center(places.getStart().x(), places.getStart().y());
        }
    }

    /**
     * Change the level.
     * 
     * @param edit The change.
     */
    void apply(LevelEdit edit)
    {
        context.apply(edit);
    }

    /**
     * Change the selected checkpoint.
     * 
     * @param after The checkpoint changed.
     */
    void change(LevelCheckpoint after)
    {
        final LevelCheckpoint before = getSelected();
        if (before != null && !before.equals(after))
        {
            apply(places.set(before, after));
        }
    }

    /**
     * Put the selected place on the ground under it.
     */
    void land()
    {
        final LevelCheckpoint checkpoint = getSelected();
        if (checkpoint != null)
        {
            final double y = places.getFeet(checkpoint.restartX(), checkpoint.restartY());
            change(moveRestart(checkpoint, checkpoint.restartX(), y));
        }
        else if (isStartSelected())
        {
            final LevelEntry entry = places.getStart();
            moveStart(entry.x(), places.getFeet(entry.x(), entry.y()));
        }
    }

    /**
     * Move the start, unless it is there.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     */
    private void moveStart(double x, double y)
    {
        final LevelEntry entry = places.getStart();
        if (entry != null && (Double.compare(entry.x(), x) != 0 || Double.compare(entry.y(), y) != 0))
        {
            apply(places.moveStart(x, y));
        }
    }

    /**
     * Move the selected checkpoint in the order.
     * 
     * @param steps The number of places, below 0 for earlier.
     */
    void reorder(int steps)
    {
        final List<LevelCheckpoint> checkpoints = places.getCheckpoints();
        final int to = selected + steps;
        if (steps != 0 && getSelected() != null && to >= 0 && to < checkpoints.size())
        {
            checkpoints.add(to, checkpoints.remove(selected));
            selected = to;
            apply(places.order(checkpoints));
        }
    }

    /**
     * Order the checkpoints by their distance from the start, the selected one staying selected.
     */
    void sort()
    {
        final LevelCheckpoint checkpoint = getSelected();
        final List<LevelCheckpoint> sorted = places.getSorted();
        if (checkpoint != null)
        {
            selected = sorted.indexOf(checkpoint);
        }
        if (!sorted.equals(places.getCheckpoints()))
        {
            apply(places.order(sorted));
        }
    }

    @Override
    public void press(GameToolPress press)
    {
        pointer = press;
        start = null;
        restart = false;
        final int found = find(press);
        if (found > NONE)
        {
            start = press;
            restart = found >= 0 && isOnRestart(places.getCheckpoints().get(found), press);
            select(found);
        }
        else if (list.isAdding() && places.isUsable() && places.isIn(press.x(), press.y()))
        {
            selected = places.getCheckpoints().size();
            pointer = null;
            apply(places.add(places.create(press.x(), press.y())));
            context.showProperties(false);
        }
        else
        {
            select(NONE);
        }
    }

    /**
     * Find a place under the pointer.
     * 
     * @param press The pointer.
     * @return The index of the checkpoint by order, {@link #START_INDEX} or {@link #NONE}.
     */
    private int find(GameToolPress press)
    {
        final List<LevelCheckpoint> checkpoints = places.getCheckpoints();
        int found = NONE;
        for (int i = 0; i < checkpoints.size(); i++)
        {
            if (isOnRestart(checkpoints.get(i), press) || isOnArea(checkpoints.get(i).area(), press))
            {
                found = i;
            }
        }
        final LevelEntry entry = places.getStart();
        if (found == NONE && entry != null && isNear(entry.x(), entry.y(), press))
        {
            found = START_INDEX;
        }
        return found;
    }

    /**
     * Tell whether a checkpoint can be added at the pointer.
     * 
     * @param press The pointer.
     * @return {@code true} if it is in the level, over no other place.
     */
    private boolean isFree(GameToolPress press)
    {
        return places.isIn(press.x(), press.y()) && find(press) == NONE;
    }

    /**
     * Tell whether the pointer is over the restart of a checkpoint.
     * 
     * @param checkpoint The checkpoint.
     * @param press The pointer.
     * @return {@code true} if it is.
     */
    private static boolean isOnRestart(LevelCheckpoint checkpoint, GameToolPress press)
    {
        return isNear(checkpoint.restartX(), checkpoint.restartY(), press);
    }

    /**
     * Tell whether the pointer is near a point.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @param press The pointer.
     * @return {@code true} if it is.
     */
    private static boolean isNear(double x, double y, GameToolPress press)
    {
        return Math.hypot(press.x() - x, press.y() - y) <= RADIUS + press.tolerance();
    }

    /**
     * Tell whether the pointer is over an area.
     * 
     * @param area The area.
     * @param press The pointer.
     * @return {@code true} if it is.
     */
    private static boolean isOnArea(LevelArea area, GameToolPress press)
    {
        final double right = press.x() - area.x();
        final double up = press.y() - area.y();
        return right >= 0.0 && right <= area.width() && up >= 0.0 && up <= area.height();
    }

    @Override
    public void drag(GameToolPress press)
    {
        pointer = press;
        context.repaint();
    }

    @Override
    public void release(GameToolPress press)
    {
        pointer = press;
        if (start != null)
        {
            final double[] offset = getOffset(press);
            start = null;
            if (Math.abs(offset[0]) + Math.abs(offset[1]) > 0.0)
            {
                drop(offset[0], offset[1]);
            }
        }
        context.repaint();
    }

    /**
     * Drop the selected place.
     * 
     * @param dx The horizontal offset, tiles.
     * @param dy The vertical offset, tiles.
     */
    private void drop(double dx, double dy)
    {
        final LevelCheckpoint checkpoint = getSelected();
        if (checkpoint != null)
        {
            change(move(checkpoint, dx, dy));
        }
        else if (isStartSelected())
        {
            moveStart(places.getStart().x() + dx, places.getStart().y() + dy);
        }
    }

    /**
     * Get the offset of the drag in progress: the place dragged stays in the level.
     * 
     * @param press The pointer.
     * @return The horizontal and the vertical offsets, tiles.
     */
    private double[] getOffset(GameToolPress press)
    {
        final LevelCheckpoint checkpoint = getSelected();
        final LevelEntry entry = places.getStart();
        double x = press.x();
        double y = press.y();
        if (checkpoint != null)
        {
            x = checkpoint.restartX();
            y = checkpoint.restartY();
        }
        else if (entry != null)
        {
            x = entry.x();
            y = entry.y();
        }
        return new double[]
        {
            keep(x, getStep(press.x() - start.x(), press.free()), places.getWidth()),
            keep(y, getStep(press.y() - start.y(), press.free()), places.getHeight())
        };
    }

    /**
     * Keep a place dragged in the level.
     * 
     * @param value The place, tiles.
     * @param offset The offset, tiles.
     * @param size The size of the level, tiles.
     * @return The offset, shorter at the sides of the level; as given for a place that is already out.
     */
    private static double keep(double value, double offset, double size)
    {
        final boolean in = value >= 0.0 && value <= size;
        return in ? Math.clamp(value + offset, 0.0, size) - value : offset;
    }

    /**
     * Get the offset of a drag: whole tiles, or any pixel.
     * 
     * @param offset The offset, tiles.
     * @param free {@code true} for any pixel.
     * @return The offset, tiles.
     */
    private static double getStep(double offset, boolean free)
    {
        final double pixels = 16.0;
        return free ? Math.rint(offset * pixels) / pixels : Math.rint(offset);
    }

    /**
     * Get a checkpoint moved by the drag.
     * 
     * @param checkpoint The checkpoint.
     * @param dx The horizontal offset, tiles.
     * @param dy The vertical offset, tiles.
     * @return The checkpoint: its restart alone when the drag took it.
     */
    private LevelCheckpoint move(LevelCheckpoint checkpoint, double dx, double dy)
    {
        final LevelCheckpoint moved = moveRestart(checkpoint, checkpoint.restartX() + dx, checkpoint.restartY() + dy);
        final LevelArea area = checkpoint.area();
        final LevelArea beside = new LevelArea(area.x() + dx, area.y() + dy, area.width(), area.height());
        return restart ? moved : withArea(moved, beside);
    }

    /**
     * Get a checkpoint with another restart.
     * 
     * @param checkpoint The checkpoint.
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return The checkpoint.
     */
    static LevelCheckpoint moveRestart(LevelCheckpoint checkpoint, double x, double y)
    {
        return new LevelCheckpoint(checkpoint.name(), checkpoint.area(), x, y, checkpoint.order());
    }

    /**
     * Get a checkpoint with another area.
     * 
     * @param checkpoint The checkpoint.
     * @param area The area.
     * @return The checkpoint.
     */
    static LevelCheckpoint withArea(LevelCheckpoint checkpoint, LevelArea area)
    {
        return new LevelCheckpoint(checkpoint.name(),
                                   area,
                                   checkpoint.restartX(),
                                   checkpoint.restartY(),
                                   checkpoint.order());
    }

    @Override
    public void move(GameToolPress press)
    {
        drag(press);
    }

    @Override
    public void cancel()
    {
        start = null;
        list.setAdding(false);
        context.repaint();
    }

    @Override
    public void remove()
    {
        final LevelCheckpoint checkpoint = getSelected();
        if (checkpoint != null)
        {
            selected = NONE;
            apply(places.remove(checkpoint));
        }
    }

    @Override
    public void update()
    {
        final Level level = context.getLevel();
        final List<LevelLayer> layers = level == null ? List.of() : level.layers();
        TileLayer ground = null;
        for (final LevelLayer layer : layers)
        {
            if (ground == null && layer instanceof final TileLayer tiles)
            {
                ground = tiles;
            }
        }
        final Resources resources = context.getWorkspace().getEditedResources(context.getFile());
        final TilesetDefinition tileset = ground == null ? null : new TilesetLoader(resources).read(ground.tileset());
        places = new LevelPlaces(rules, level, ground, tileset);
        list.show(places, selected);
        form.show();
    }

    @Override
    public void draw(LevelShown shown, LevelPen pen)
    {
        final List<LevelCheckpoint> checkpoints = places.getCheckpoints();
        final LevelEntry entry = places.getStart();
        double x = entry == null ? 0.0 : entry.x();
        double y = entry == null ? 0.0 : entry.y();
        for (int i = 0; i < checkpoints.size(); i++)
        {
            final LevelCheckpoint checkpoint = checkpoints.get(i);
            pen.setColor(WAY);
            if (i > 0 || entry != null)
            {
                pen.line(x, y, checkpoint.restartX(), checkpoint.restartY());
            }
            draw(pen, checkpoint, i == selected ? CHOSEN_COLOR : COLOR, String.valueOf(i + 1));
            x = checkpoint.restartX();
            y = checkpoint.restartY();
        }
        if (entry != null)
        {
            pen.setColor(isStartSelected() ? CHOSEN_COLOR : START_COLOR);
            pen.circle(entry.x(), entry.y(), RADIUS);
            pen.text("Start", entry.x() + RADIUS, entry.y() + RADIUS);
        }
        if (pointer != null)
        {
            drawGesture(pen);
        }
    }

    /**
     * Draw the drag in progress, or the checkpoint a click would add.
     * 
     * @param pen The pen.
     */
    private void drawGesture(LevelPen pen)
    {
        final LevelCheckpoint checkpoint = getSelected();
        if (start != null)
        {
            final double dx = getOffset(pointer)[0];
            final double dy = getOffset(pointer)[1];
            if (checkpoint != null)
            {
                draw(pen, move(checkpoint, dx, dy), COLOR, "");
            }
            else if (isStartSelected())
            {
                pen.setColor(START_COLOR);
                pen.circle(places.getStart().x() + dx, places.getStart().y() + dy, RADIUS);
            }
        }
        else if (list.isAdding() && places.isUsable() && isFree(pointer))
        {
            draw(pen, places.create(pointer.x(), pointer.y()), COLOR, "New");
        }
    }

    /**
     * Draw a checkpoint.
     * 
     * @param pen The pen.
     * @param checkpoint The checkpoint.
     * @param color Its color.
     * @param name The text beside it.
     */
    private static void draw(LevelPen pen, LevelCheckpoint checkpoint, int color, String name)
    {
        final LevelArea area = checkpoint.area();
        pen.setColor(color);
        pen.rectangle(area.x(), area.y(), area.width(), area.height());
        pen.circle(checkpoint.restartX(), checkpoint.restartY(), RADIUS);
        pen.circle(checkpoint.restartX(), checkpoint.restartY(), RADIUS * HALF);
        pen.text(name, area.x() + area.width(), area.y() + area.height());
    }
}
