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

import javax.swing.JComponent;
import javax.swing.JLabel;

import com.b3dgs.lionengine.edit.EditDocument;

/**
 * The tab of a document whose format has a preview (object-editors.md, "The tabs", ADR-0366 decision 4,
 * ADR-0374, ADR-0375): its inspector beside a view of the engine running the preview of the document.
 * {@link TabContents} creates it from its table of the formats; the shell adds its view to its {@link ViewTimer},
 * reloads it after each {@code CHANGED}, {@code SAVED} or {@code RELOADED} of its file, tells it each
 * {@code CHANGED}, {@code RELOADED} or {@code CLOSED} of another file ({@link #follow(File, EditDocument)}) and
 * closes it with its tab, with the project and before the window closes. Thread: the Swing event thread.
 */
interface PreviewTab
{
    /**
     * Gives the preview the document as it is now; shows the refusal, or hides the last one.
     *
     * @param document The document of the tab.
     * @return {@code true} if the preview follows the document.
     */
    boolean reload(EditDocument document);

    /**
     * Follows a change of another file of the workspace that the preview reads, such as the sheet of the sprite of an
     * object; nothing by default.
     *
     * @param file The file changed, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the preview reads that file.
     */
    default boolean follow(File file, EditDocument document)
    {
        return false;
    }

    /**
     * Closes the view: its loop, its scene and its platform.
     */
    default void close()
    {
        getView().close();
    }

    /**
     * Returns the content of the tab, with its inspector, its view and its line of the refusals.
     *
     * @return The content.
     */
    PreviewPane getPane();

    /**
     * Returns the files the tab changes besides its own, with the order of their changes.
     *
     * @return The history, {@code null} for a tab that changes its file alone.
     */
    default TabHistory getHistory()
    {
        return null;
    }

    /**
     * Returns the view.
     *
     * @return The view of the preview.
     */
    default ViewPanel getView()
    {
        return getPane().getView();
    }

    /**
     * Returns the inspector.
     *
     * @return The inspector of the document.
     */
    default JComponent getInspector()
    {
        return getPane().getInspector();
    }

    /**
     * Returns the line of the refusals.
     *
     * @return The label of the line, hidden while nothing is refused.
     */
    default JLabel getRefusal()
    {
        return getPane().getRefusal().getLabel();
    }

    /**
     * Returns the component of the tab.
     *
     * @return The split of the inspector and the preview.
     */
    default JComponent getComponent()
    {
        return getPane().getComponent();
    }

    /**
     * Adds the tools of the game; only a level tab has some.
     *
     * @param factories What creates them, in their order.
     */
    default void addTools(List<GameToolFactory> factories)
    {
        // The other tabs have no tool of a game
    }
}
