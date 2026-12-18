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
package com.b3dgs.lionengine.editor.swing;

import java.util.List;
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LevelEdits;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tools of the entries, the checkpoints and the exits of the level tab (REQ-EDIT-015, ADR-0436): an entry added at
 * the point clicked; a checkpoint added by a drag for its area, then a click for its restart point; an exit added by a
 * drag for its area; with the select tool, the place under the pointer picked, a drag moving it, the delete key
 * removing it. Each is one group of {@link LevelEdits}; the name of a new place is asked, a new checkpoint takes the
 * order after the highest of the level, a new exit leads to the first entry of the level itself until the inspector
 * changes its target. Thread: the Swing event thread.
 */
final class PlaceTools
{
    /** The question of the name of a new place. */
    static final String PLACE_NAME = "Name";
    /** The refusal of an exit in a level without entry. */
    static final String ERROR_NO_ENTRY = "An exit leads to an entry: add an entry to the level first";

    /**
     * Returns the number of places of a kind of a level, and the highest order of its checkpoints.
     *
     * @param level The level.
     * @param kind The kind.
     * @return The count of the places of the kind; for {@link LevelTool#CHECKPOINT}, the highest order plus one.
     */
    private static int count(Level level, LevelTool kind)
    {
        int count = 0;
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                count = count(objects, kind, count);
            }
        }
        return count;
    }

    /**
     * Adds the places of a kind of a layer to a count.
     *
     * @param objects The layer.
     * @param kind The kind.
     * @param count The count so far.
     * @return The new count, or the highest order plus one for the checkpoints.
     */
    private static int count(ObjectLayer objects, LevelTool kind, int count)
    {
        return switch (kind)
        {
            case ENTRY -> count + objects.entries().size();
            case EXIT -> count + objects.exits().size();
            default -> nextOrder(objects.checkpoints(), count);
        };
    }

    /**
     * Returns the highest order of checkpoints plus one.
     *
     * @param checkpoints The checkpoints.
     * @param count The count so far.
     * @return The highest order plus one, or the count if it is higher.
     */
    private static int nextOrder(List<LevelCheckpoint> checkpoints, int count)
    {
        int result = count;
        for (int j = 0; j < checkpoints.size(); j++)
        {
            result = Math.max(result, checkpoints.get(j).order() + 1);
        }
        return result;
    }

    /**
     * Returns the first entry of a level.
     *
     * @param level The level.
     * @return The name of its first entry.
     * @throws IllegalArgumentException If the level has no entry.
     */
    private static String firstEntry(Level level)
    {
        final List<LevelLayer> layers = level.layers();
        String found = null;
        for (int i = 0; found == null && i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects && !objects.entries().isEmpty())
            {
                found = objects.entries().get(0).name();
            }
        }
        if (found == null)
        {
            throw new IllegalArgumentException(ERROR_NO_ENTRY);
        }
        return found;
    }

    /** The view of the level. */
    private final LevelPreview preview;
    /** The questions. */
    private final InspectorDialogs dialogs;
    /** The key of the level file, the first target of an exit. */
    private final ResourceKey self;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** Shows the selection. */
    private final Runnable selected;
    /** The tool of the drag in progress, {@code null} without one. */
    private LevelTool tool;
    /** The layer of the gesture. */
    private int layer;
    /** The start of the drag, in meters. */
    private double startX;
    /** The start of the drag, in meters. */
    private double startY;
    /** The pointer, in meters. */
    private double pointerX;
    /** The pointer, in meters. */
    private double pointerY;
    /** The area of a checkpoint waiting for its restart point, {@code null} for none. */
    private LevelArea pending;
    /** The selected place, {@code null} for none. */
    private PlaceItem selection;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level.
     * @param dialogs The questions.
     * @param self The key of the level file.
     * @param post Applies the group of a gesture.
     * @param selected Shows the selection.
     */
    PlaceTools(LevelPreview preview,
               InspectorDialogs dialogs,
               ResourceKey self,
               Predicate<LevelEdit> post,
               Runnable selected)
    {
        super();

        this.preview = preview;
        this.dialogs = dialogs;
        this.self = self;
        this.post = post;
        this.selected = selected;
    }

    /**
     * Runs a press of a place tool on an object layer, or of the select tool over the places.
     *
     * @param pressed The tool.
     * @param objectLayer The index of the selected layer.
     * @param x The horizontal position of the pointer, in meters.
     * @param y The vertical position of the pointer, in meters.
     * @param tolerance The distance that picks a point, in meters.
     * @return {@code true} if a gesture started, a place was added or picked.
     */
    boolean press(LevelTool pressed, int objectLayer, double x, double y, double tolerance)
    {
        point(x, y);
        final Level level = preview.getLevel();
        boolean done = false;
        if (pressed == LevelTool.SELECT)
        {
            done = pick(level, x, y, tolerance);
        }
        else if (isObjects(level, objectLayer))
        {
            layer = objectLayer;
            done = true;
            if (pressed == LevelTool.ENTRY)
            {
                done = addEntry(level, x, y);
            }
            else if (pressed == LevelTool.CHECKPOINT && pending != null)
            {
                done = addCheckpoint(level, x, y);
            }
            else
            {
                begin(pressed);
            }
        }
        return done;
    }

    /**
     * Follows the pointer.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    void point(double x, double y)
    {
        pointerX = x;
        pointerY = y;
    }

    /**
     * Ends a drag: the area of a checkpoint kept for its restart point, an exit added, a place moved.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return {@code true} if a group was applied.
     */
    boolean release(double x, double y)
    {
        point(x, y);
        final LevelTool ended = tool;
        tool = null;
        boolean applied = false;
        if (ended == LevelTool.SELECT)
        {
            applied = move(x - startX, y - startY);
        }
        else if (ended == LevelTool.CHECKPOINT)
        {
            pending = PlaceHits.area(startX, startY, x, y);
        }
        else if (ended == LevelTool.EXIT)
        {
            applied = addExit(PlaceHits.area(startX, startY, x, y));
        }
        return applied;
    }

    /**
     * Removes the selected place.
     *
     * @return {@code true} if a place was removed.
     */
    boolean remove()
    {
        final PlaceItem item = selection;
        boolean removed = false;
        if (item != null)
        {
            removed = post.test(edits -> remove(edits, item));
            if (removed)
            {
                select(null);
            }
        }
        return removed;
    }

    /**
     * Drops the gesture in progress and the area waiting for its restart point.
     */
    void cancel()
    {
        tool = null;
        pending = null;
    }

    /**
     * Keeps the selection while the level still has it.
     */
    void update()
    {
        if (selection != null && !selection.exists(preview.getLevel()))
        {
            selection = null;
        }
    }

    /**
     * Selects a place.
     *
     * @param item The place, {@code null} for none.
     */
    void select(PlaceItem item)
    {
        selection = item;
        selected.run();
    }

    /**
     * Selects an exit, as the stage map does when an arrow is opened (ADR-0438).
     *
     * @param layer The index of the object layer of the exit.
     * @param index The index of the exit in its layer.
     */
    void selectExit(int layer, int index)
    {
        select(new PlaceItem(LevelTool.EXIT, layer, index));
    }

    /**
     * Returns the selected place.
     *
     * @return The place, {@code null} for none.
     */
    PlaceItem getSelection()
    {
        return selection;
    }

    /**
     * Tells whether a drag is in progress.
     *
     * @return {@code true} from a press to its release.
     */
    boolean isActive()
    {
        return tool != null;
    }

    /**
     * Returns the area of the drag in progress, or of a checkpoint waiting for its restart point.
     *
     * @return The area, {@code null} for none.
     */
    LevelArea getPendingArea()
    {
        LevelArea area = pending;
        if (tool == LevelTool.CHECKPOINT || tool == LevelTool.EXIT)
        {
            area = PlaceHits.area(startX, startY, pointerX, pointerY);
        }
        return area;
    }

    /**
     * Starts a drag.
     *
     * @param pressed The tool.
     */
    private void begin(LevelTool pressed)
    {
        tool = pressed;
        startX = pointerX;
        startY = pointerY;
    }

    /**
     * Picks the place under the pointer, starting its move.
     *
     * @param level The level shown.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param tolerance The tolerance.
     * @return {@code true} if a place was picked.
     */
    private boolean pick(Level level, double x, double y, double tolerance)
    {
        final PlaceItem item = level == null ? null : PlaceHits.pick(level, x, y, tolerance);
        if (item != null)
        {
            select(item);
            begin(LevelTool.SELECT);
        }
        return item != null;
    }

    /**
     * Adds an entry at a position, its name asked.
     *
     * @param level The level shown.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if added.
     */
    private boolean addEntry(Level level, double x, double y)
    {
        final String name = dialogs.askText(PLACE_NAME, "entry " + (count(level, LevelTool.ENTRY) + 1));
        final int added = layer;
        final boolean done = name != null && post.test(edits -> edits.addEntry(added, new LevelEntry(name, x, y)));
        selectLast(done, LevelTool.ENTRY);
        return done;
    }

    /**
     * Adds the checkpoint of the pending area with its restart point, its name asked.
     *
     * @param level The level shown.
     * @param x The horizontal position of the restart point.
     * @param y The vertical position of the restart point.
     * @return {@code true} if added.
     */
    private boolean addCheckpoint(Level level, double x, double y)
    {
        final LevelArea area = pending;
        pending = null;
        final int order = count(level, LevelTool.CHECKPOINT);
        final String name = dialogs.askText(PLACE_NAME, "checkpoint " + order);
        final int added = layer;
        final boolean done = name != null
                             && post.test(edits -> edits.addCheckpoint(added,
                                                                       new LevelCheckpoint(name, area, x, y, order)));
        selectLast(done, LevelTool.CHECKPOINT);
        return done;
    }

    /**
     * Adds an exit of an area, its name asked, to the first entry of the level itself.
     *
     * @param area The area, {@code null} for none.
     * @return {@code true} if added.
     */
    private boolean addExit(LevelArea area)
    {
        final Level level = preview.getLevel();
        boolean done = false;
        if (area != null && level != null)
        {
            final String name = dialogs.askText(PLACE_NAME, "exit " + (count(level, LevelTool.EXIT) + 1));
            final int added = layer;
            done = name != null
                   && post.test(edits -> edits.addExit(added,
                                                       new LevelExit(name,
                                                                     area,
                                                                     self,
                                                                     firstEntry(edits.getLevel()),
                                                                     Transition.FADE)));
            selectLast(done, LevelTool.EXIT);
        }
        return done;
    }

    /**
     * Moves the selected place.
     *
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters.
     * @return {@code true} if a group was applied.
     */
    private boolean move(double dx, double dy)
    {
        final PlaceItem item = selection;
        final boolean moved = item != null && (Double.compare(dx, 0.0) != 0 || Double.compare(dy, 0.0) != 0);
        return moved && post.test(edits -> move(edits, item, dx, dy));
    }

    /**
     * Selects the last place of a kind of the layer of the gesture, once added.
     *
     * @param done {@code true} if the place was added.
     * @param kind The kind.
     */
    private void selectLast(boolean done, LevelTool kind)
    {
        final ObjectLayer objects = done ? new PlaceItem(kind, layer, 0).getLayer(preview.getLevel()) : null;
        if (objects != null)
        {
            final int size = switch (kind)
            {
                case ENTRY -> objects.entries().size();
                case CHECKPOINT -> objects.checkpoints().size();
                default -> objects.exits().size();
            };
            select(new PlaceItem(kind, layer, size - 1));
        }
    }

    /**
     * Tells whether a layer is an object layer of the level.
     *
     * @param level The level, may be {@code null}.
     * @param index The index of the layer.
     * @return {@code true} if it is.
     */
    private static boolean isObjects(Level level, int index)
    {
        return new PlaceItem(LevelTool.ENTRY, index, 0).getLayer(level) != null;
    }

    /**
     * Returns the group that moves a place.
     *
     * @param edits The groups of the document.
     * @param item The place.
     * @param dx The horizontal translation.
     * @param dy The vertical translation.
     * @return The group, {@code null} if the place is gone.
     */
    private static OperationGroup move(LevelEdits edits, PlaceItem item, double dx, double dy)
    {
        final Level level = edits.getLevel();
        OperationGroup group = null;
        if (item.getEntry(level) != null)
        {
            group = edits.setEntry(item.layer(), item.index(), PlaceHits.move(item.getEntry(level), dx, dy));
        }
        else if (item.getCheckpoint(level) != null)
        {
            group = edits.setCheckpoint(item.layer(), item.index(), PlaceHits.move(item.getCheckpoint(level), dx, dy));
        }
        else if (item.getExit(level) != null)
        {
            group = edits.setExit(item.layer(), item.index(), PlaceHits.move(item.getExit(level), dx, dy));
        }
        return group;
    }

    /**
     * Returns the group that removes a place.
     *
     * @param edits The groups of the document.
     * @param item The place.
     * @return The group.
     */
    private static OperationGroup remove(LevelEdits edits, PlaceItem item)
    {
        final OperationGroup group;
        if (item.kind() == LevelTool.ENTRY)
        {
            group = edits.removeEntry(item.layer(), item.index());
        }
        else if (item.kind() == LevelTool.CHECKPOINT)
        {
            group = edits.removeCheckpoint(item.layer(), item.index());
        }
        else
        {
            group = edits.removeExit(item.layer(), item.index());
        }
        return group;
    }
}
