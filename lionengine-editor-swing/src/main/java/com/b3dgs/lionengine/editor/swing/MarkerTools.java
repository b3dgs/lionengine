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
import java.util.function.Function;
import java.util.function.Predicate;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;

/**
 * The tools of the cells and of the places of the level tab (REQ-EDIT-015, ADR-0436, ADR-0437): the brush
 * ({@link BrushTools}), the blocks ({@link BlockTools}), the marks tool with its palette of the mark names of the
 * project ({@link CellTools}), the tools of the places ({@link PlaceTools}) and the inspector of the selected place
 * ({@link PlaceInspector}), whose levels and entries are those of the project ({@link LevelLinks}). Thread: the Swing
 * event thread.
 */
final class MarkerTools
{
    /** The brush. */
    private final BrushTools brush;
    /** The assistant of the brush. */
    private final BrushAssistant assistant;
    /** The blocks. */
    private final BlockTools blocks;
    /** The marks tool. */
    private final CellTools cells;
    /** The place tools. */
    private final PlaceTools places;
    /** The inspector of the selected place. */
    private final PlaceInspector inspector;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the place tools (never {@code null}).
     * @param workspace The workspace, which gives the mark names, the key of the level and the levels of the project
     *            (never {@code null}).
     * @param file The file of the level document, opened (never {@code null}).
     * @param apply Applies the group of a gesture, returning the message of its refusal, {@code null} if the document
     *            took it (never {@code null}).
     * @param selected Told when the selected place changes (never {@code null}).
     */
    MarkerTools(LevelPreview preview,
                InspectorDialogs dialogs,
                Workspace workspace,
                File file,
                Function<LevelEdit, String> apply,
                Runnable selected)
    {
        super();

        final Predicate<LevelEdit> post = edit -> apply.apply(edit) == null;
        brush = BrushTools.create(preview, workspace, file);
        assistant = new BrushAssistant(preview, brush::getLearnt, post);
        blocks = new BlockTools(preview, dialogs, workspace, file, post);
        cells = new CellTools(preview, new MarkPalette(workspace.getRegistry().getMarkNames()));
        places = new PlaceTools(preview, dialogs, workspace.getDocument(file).getKey(), post, selected);
        final LevelLinks links = new LevelLinks(workspace, file);
        inspector = new PlaceInspector(apply, links::getLevels, links::getEntries).bind();
    }

    /**
     * Starts the gesture of a cell tool on a cell: a stroke of the brush or of the marks tool, or the put of a block.
     *
     * @param pressed The tool, {@link LevelTool#isCells()}.
     * @param tileLayer The index of the selected layer.
     * @param tx The column.
     * @param ty The row.
     * @param free {@code true} for the modifier: a rectangle.
     * @return {@code true} if a gesture started or a block was put.
     */
    boolean press(LevelTool pressed, int tileLayer, int tx, int ty, boolean free)
    {
        return switch (pressed)
        {
            case BRUSH -> brush.press(tileLayer, tx, ty, free);
            case BLOCK -> blocks.put(tileLayer, tx, ty);
            default -> cells.press(pressed, tileLayer, tx, ty, free);
        };
    }

    /**
     * Continues the gesture in progress to a cell.
     *
     * @param tx The column, any value.
     * @param ty The row, any value.
     */
    void drag(int tx, int ty)
    {
        brush.drag(tx, ty);
        blocks.drag(tx, ty);
        cells.drag(tx, ty);
    }

    /**
     * Ends the gesture in progress: the edit of a stroke, or the rectangle of a block kept for a cut.
     *
     * @param seed The seed of the brush.
     * @return The edit, {@code null} for none.
     */
    LevelEdit release(long seed)
    {
        LevelEdit edit = null;
        if (brush.isActive())
        {
            edit = brush.release(seed);
        }
        else if (blocks.isSelecting())
        {
            blocks.release();
        }
        else
        {
            edit = cells.release();
        }
        return edit;
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from a press to its release.
     */
    boolean isActive()
    {
        return brush.isActive() || blocks.isSelecting() || cells.isActive();
    }

    /**
     * Drops the strokes in progress; the rectangle of a block is kept unless asked.
     *
     * @param selection {@code true} to drop the rectangle of a block too.
     */
    void cancel(boolean selection)
    {
        brush.cancel();
        cells.cancel();
        if (selection)
        {
            blocks.clear();
        }
    }

    /**
     * Stops the tools listening to the workspace.
     */
    void close()
    {
        brush.close();
    }

    /**
     * Returns the assistant of the brush (ADR-0447).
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
     * @return The brush tools.
     */
    BrushTools getBrush()
    {
        return brush;
    }

    /**
     * Returns the blocks.
     *
     * @return The block tools.
     */
    BlockTools getBlocks()
    {
        return blocks;
    }

    /**
     * Returns the marks tool.
     *
     * @return The cell tools.
     */
    CellTools getCells()
    {
        return cells;
    }

    /**
     * Returns the tools of the entries, checkpoints and exits.
     *
     * @return The place tools.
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
}
