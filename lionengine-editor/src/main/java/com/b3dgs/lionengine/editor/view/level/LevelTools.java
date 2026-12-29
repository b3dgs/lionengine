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
package com.b3dgs.lionengine.editor.view.level;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;

/**
 * The tools of a level, created here, and the one place that gives the pointer to the gesture of the selected tool
 * ({@link LevelTool.Group}, ADR-0469, ADR-0480): the tile tools ({@link TilePainter}), the brush ({@link BrushTools}),
 * the blocks ({@link BlockTools}), the marks tool ({@link CellTools}), the heights tool ({@link HeightTools}), the
 * object and shape tools ({@link ObjectTools}) and the tools of the entries, checkpoints and exits ({@link
 * PlaceTools}).
 *
 * <p>
 * The select tool picks a place first, then an object or a shape, then starts the selection of a rectangle of cells
 * to cut into a block; a place and an object are never picked together. A new tool is a {@link LevelTool} of an
 * existing group, or of a new group with its {@link LevelGesture} here. Thread: the thread of the view.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelTools implements LevelGesture
{
    /** The tile tools. */
    private final TilePainter painter;
    /** The brush. */
    private final BrushTools brush;
    /** The blocks. */
    private final BlockTools blocks;
    /** The marks tool. */
    private final CellTools cells;
    /** The heights tool. */
    private final HeightTools heights;
    /** The object and shape tools. */
    private final ObjectTools objects;
    /** The place tools. */
    private final PlaceTools places;
    /** The gesture of each group of tools but the select tool, which uses three of them. */
    private final Map<LevelTool.Group, LevelGesture> gestures;
    /** The gestures, in the order they are asked. */
    private final List<LevelGesture> all;

    /**
     * Creates the tools; {@link #close()} ends them.
     *
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the tools (never {@code null}).
     * @param choices The palettes, and what is selected in them (never {@code null}).
     * @param workspace The workspace, which gives the key of the level and the levels of the project (never
     *            {@code null}).
     * @param file The file of the level document, opened (never {@code null}).
     * @param post Applies the group of a gesture, {@code true} if the document took it (never {@code null}).
     * @param selected Told when the selected object, shape or place changes (never {@code null}).
     * @throws IllegalStateException If the file is not opened.
     */
    public LevelTools(LevelPreview preview,
                      LevelPrompt dialogs,
                      LevelChoices choices,
                      Workspace workspace,
                      File file,
                      Predicate<LevelEdit> post,
                      Runnable selected)
    {
        super();

        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalStateException("Level file not opened: " + file);
        }
        painter = new TilePainter(preview, choices.tiles(), post);
        brush = BrushTools.create(preview, choices.classes(), workspace, file, post);
        blocks = new BlockTools(preview, choices.blocks(), dialogs, workspace, file, post);
        cells = new CellTools(preview, choices.mark(), post);
        heights = new HeightTools(preview, post);
        objects = new ObjectTools(preview, dialogs, choices.definition(), post, selected);
        places = new PlaceTools(preview, dialogs, document.getKey(), post, selected);
        gestures = Map.of(LevelTool.Group.TILES,
                          painter,
                          LevelTool.Group.BRUSH,
                          brush,
                          LevelTool.Group.BLOCKS,
                          blocks,
                          LevelTool.Group.MARKS,
                          cells,
                          LevelTool.Group.HEIGHTS,
                          heights,
                          LevelTool.Group.OBJECTS,
                          objects,
                          LevelTool.Group.PLACES,
                          places);
        all = List.of(painter, brush, blocks, cells, heights, objects, places);
    }

    @Override
    public boolean press(LevelPress press)
    {
        final LevelTool.Group group = press.tool().getGroup();
        final boolean done;
        if (group == LevelTool.Group.SELECTION)
        {
            done = select(press);
        }
        else
        {
            if (group == LevelTool.Group.OBJECTS)
            {
                dropPlace();
            }
            done = gestures.get(group).press(press);
        }
        return done;
    }

    @Override
    public void drag(LevelPress press)
    {
        for (final LevelGesture gesture : all)
        {
            gesture.drag(press);
        }
    }

    @Override
    public void point(LevelPress press)
    {
        for (final LevelGesture gesture : all)
        {
            gesture.point(press);
        }
    }

    @Override
    public boolean release(LevelPress press)
    {
        LevelGesture ended = null;
        for (final LevelGesture gesture : all)
        {
            if (ended == null && gesture.isActive())
            {
                ended = gesture;
            }
        }
        return ended != null && ended.release(press);
    }

    @Override
    public void cancel()
    {
        for (final LevelGesture gesture : all)
        {
            gesture.cancel();
        }
    }

    @Override
    public void update()
    {
        for (final LevelGesture gesture : all)
        {
            gesture.update();
        }
    }

    @Override
    public boolean isActive()
    {
        boolean active = false;
        for (final LevelGesture gesture : all)
        {
            active = active || gesture.isActive();
        }
        return active;
    }

    /**
     * Removes the selected place, else the selected object or shape, one group.
     *
     * @return {@code true} if it was removed.
     */
    public boolean remove()
    {
        return places.getSelection() == null ? objects.remove() : places.remove();
    }

    /**
     * Releases the tools: the brush no longer follows the workspace.
     */
    public void close()
    {
        brush.close();
    }

    /**
     * Returns the tile tools.
     *
     * @return The tools.
     */
    public TilePainter getPainter()
    {
        return painter;
    }

    /**
     * Returns the object and shape tools.
     *
     * @return The tools.
     */
    public ObjectTools getObjects()
    {
        return objects;
    }

    /**
     * Returns the brush.
     *
     * @return The brush.
     */
    public BrushTools getBrush()
    {
        return brush;
    }

    /**
     * Returns the blocks.
     *
     * @return The blocks.
     */
    public BlockTools getBlocks()
    {
        return blocks;
    }

    /**
     * Returns the marks tool.
     *
     * @return The tool.
     */
    public CellTools getCells()
    {
        return cells;
    }

    /**
     * Returns the heights tool.
     *
     * @return The tool.
     */
    public HeightTools getHeights()
    {
        return heights;
    }

    /**
     * Returns the place tools.
     *
     * @return The tools.
     */
    public PlaceTools getPlaces()
    {
        return places;
    }

    /**
     * Runs a press of the select tool: a place, else an object or a shape, else a rectangle of cells.
     *
     * @param press The pointer.
     * @return {@code true} if something was selected or a rectangle started.
     */
    private boolean select(LevelPress press)
    {
        final boolean done;
        if (places.press(press))
        {
            objects.select(null);
            done = true;
        }
        else
        {
            dropPlace();
            done = objects.press(press) || objects.getSelection() == null && blocks.select(press);
        }
        return done;
    }

    /**
     * Drops the selection of a place: an object or a shape is selected or added instead.
     */
    private void dropPlace()
    {
        if (places.getSelection() != null)
        {
            places.select(null);
        }
    }
}
