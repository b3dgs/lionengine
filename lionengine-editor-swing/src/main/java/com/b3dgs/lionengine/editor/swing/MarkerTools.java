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
 * The tools of the marks, the entries, the checkpoints and the exits of the level tab (REQ-EDIT-015, ADR-0436): the
 * marks tool with its palette of the mark names of the project ({@link CellTools}), the tools of the places
 * ({@link PlaceTools}) and the inspector of the selected place ({@link PlaceInspector}), whose levels and entries are
 * those of the project ({@link LevelLinks}). Thread: the Swing event thread.
 */
final class MarkerTools
{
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
        cells = new CellTools(preview, new MarkPalette(workspace.getRegistry().getMarkNames()));
        places = new PlaceTools(preview, dialogs, workspace.getDocument(file).getKey(), post, selected);
        final LevelLinks links = new LevelLinks(workspace, file);
        inspector = new PlaceInspector(apply, links::getLevels, links::getEntries).bind();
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
