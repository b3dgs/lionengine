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

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;

/**
 * The tools of the level tab, created here with the palettes and the inspector they use, and the one place that gives
 * the pointer to the gesture of the selected tool ({@link LevelTool.Group}, ADR-0469): the tile tools
 * ({@link TilePainter}), the brush and its assistant ({@link BrushTools}, {@link BrushAssistant}), the blocks
 * ({@link BlockTools}), the marks tool ({@link CellTools}), the object and shape tools ({@link ObjectTools}) and the
 * tools of the entries, checkpoints and exits ({@link PlaceTools}, with the {@link PlaceInspector} of the selected
 * one).
 *
 * <p>
 * The select tool picks a place first, then an object or a shape, then starts the selection of a rectangle of cells
 * to cut into a block; a place and an object are never picked together. A new tool is a {@link LevelTool} of an
 * existing group, or of a new group with its {@link LevelGesture} here. Thread: the Swing event thread.
 * </p>
 */
final class LevelTools implements LevelGesture
{
    /** The palette of the tiles. */
    private final TilePalette tiles = new TilePalette();
    /** The palette of the definitions. */
    private final DefinitionPalette definitions = new DefinitionPalette();
    /** The tile tools. */
    private final TilePainter painter;
    /** The brush. */
    private final BrushTools brush;
    /** The assistant of the brush. */
    private final BrushAssistant assistant;
    /** The blocks. */
    private final BlockTools blocks;
    /** The marks tool. */
    private final CellTools cells;
    /** The object and shape tools. */
    private final ObjectTools objects;
    /** The place tools. */
    private final PlaceTools places;
    /** The inspector of the selected place. */
    private final PlaceInspector inspector;
    /** The gesture of each group of tools but the select tool, which uses three of them. */
    private final Map<LevelTool.Group, LevelGesture> gestures;
    /** The gestures, in the order they are asked. */
    private final List<LevelGesture> all;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the tools (never {@code null}).
     * @param workspace The workspace, which gives the mark names, the key of the level and the levels of the project
     *            (never {@code null}).
     * @param file The file of the level document, opened (never {@code null}).
     * @param apply Applies the group of a gesture, returning the message of its refusal, {@code null} if the document
     *            took it (never {@code null}).
     * @param selected Told when the selected object, shape or place changes (never {@code null}).
     */
    LevelTools(LevelPreview preview,
               InspectorDialogs dialogs,
               Workspace workspace,
               File file,
               Function<LevelEdit, String> apply,
               Runnable selected)
    {
        super();

        final Predicate<LevelEdit> post = edit -> apply.apply(edit) == null;
        painter = new TilePainter(preview, tiles, post);
        brush = BrushTools.create(preview, workspace, file, post);
        assistant = BrushAssistant.of(preview, brush, post);
        blocks = new BlockTools(preview, dialogs, workspace, file, post);
        cells = new CellTools(preview, workspace.getRegistry().getLevels().getMarkNames(), post);
        objects = new ObjectTools(preview, dialogs, definitions::getDefinition, post, selected);
        places = new PlaceTools(preview, dialogs, workspace.getDocument(file).getKey(), post, selected);
        inspector = PlaceInspector.create(apply, workspace, file);
        gestures = Map.of(LevelTool.Group.TILES,
                          painter,
                          LevelTool.Group.BRUSH,
                          brush,
                          LevelTool.Group.BLOCKS,
                          blocks,
                          LevelTool.Group.MARKS,
                          cells,
                          LevelTool.Group.OBJECTS,
                          objects,
                          LevelTool.Group.PLACES,
                          places);
        all = List.of(painter, brush, blocks, cells, objects, places);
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
    boolean remove()
    {
        return places.getSelection() == null ? objects.remove() : places.remove();
    }

    /**
     * Releases the tools: the brush no longer follows the workspace.
     */
    void close()
    {
        brush.close();
    }

    /**
     * Returns the palette of the tiles.
     *
     * @return The palette.
     */
    TilePalette getTiles()
    {
        return tiles;
    }

    /**
     * Returns the palette of the definitions.
     *
     * @return The palette.
     */
    DefinitionPalette getDefinitions()
    {
        return definitions;
    }

    /**
     * Returns the tile tools.
     *
     * @return The tools.
     */
    TilePainter getPainter()
    {
        return painter;
    }

    /**
     * Returns the object and shape tools.
     *
     * @return The tools.
     */
    ObjectTools getObjects()
    {
        return objects;
    }

    /**
     * Returns the assistant of the brush.
     *
     * @return The assistant.
     */
    BrushAssistant getAssistant()
    {
        return assistant;
    }

    /**
     * Returns the brush.
     *
     * @return The brush.
     */
    BrushTools getBrush()
    {
        return brush;
    }

    /**
     * Returns the blocks.
     *
     * @return The blocks.
     */
    BlockTools getBlocks()
    {
        return blocks;
    }

    /**
     * Returns the marks tool.
     *
     * @return The tool.
     */
    CellTools getCells()
    {
        return cells;
    }

    /**
     * Returns the place tools.
     *
     * @return The tools.
     */
    PlaceTools getPlaces()
    {
        return places;
    }

    /**
     * Returns the inspector of the selected place.
     *
     * @return The inspector.
     */
    PlaceInspector getInspector()
    {
        return inspector;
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
