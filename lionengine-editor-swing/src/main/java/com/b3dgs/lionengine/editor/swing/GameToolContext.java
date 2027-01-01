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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;

/**
 * The level tab as a tool of the game sees it ({@link GameTool}, level-format.md, "Tools of a game", ADR-0631): the
 * level shown, and the changes of its file and of the files beside it. Used on the Swing event thread.
 *
 * <p>
 * A file changed by {@link #apply(File, OperationGroup)} belongs to the tab from then on: Undo and Redo take the last
 * change whatever its file, Save writes it with the level, the tab shows it as changed, and the closing of the tab asks
 * about it.
 * </p>
 *
 * @since 11.0.0
 */
public interface GameToolContext
{
    /**
     * Returns the workspace, to read the other files of the project.
     *
     * @return The workspace.
     */
    Workspace getWorkspace();

    /**
     * Returns the file of the level.
     *
     * @return The file, opened as a document.
     */
    File getFile();

    /**
     * Returns the level shown.
     *
     * @return The level as edited, {@code null} while the view shows none.
     */
    Level getLevel();

    /**
     * Returns the layer selected.
     *
     * @return The index of the layer, negative for none.
     */
    int getLayer();

    /**
     * Returns the seed of the brush of the tab: the same seed gives the same tiles.
     *
     * @return The seed, positive.
     */
    long getSeed();

    /**
     * Changes the level, one group of its document; a refusal is shown below the view.
     *
     * @param edit The change.
     * @return {@code true} if the document took a group.
     */
    boolean apply(LevelEdit edit);

    /**
     * Opens another file of the project for the tab, without a tab of its own: its changes are undone, saved and closed
     * with those of the level. A refusal is shown below the view.
     *
     * @param file The file, of a format the workspace can open.
     * @return Its document, the one already opened if any; {@code null} when it cannot be read.
     */
    EditDocument open(File file);

    /**
     * Changes another file of the project, one group of its document, opened as {@link #open(File)}; a refusal is
     * shown below the view.
     *
     * @param file The file, of a format the workspace can open.
     * @param group The change.
     * @return {@code true} if the document took the group.
     */
    boolean apply(File file, OperationGroup group);

    /**
     * Shows the properties of the tool ({@link GameTool#getProperties()}) in place of its palette, or its palette.
     *
     * @param shown {@code true} for the properties.
     */
    void showProperties(boolean shown);

    /**
     * Moves the view so that a point of the level is in its middle, within the bounds of the level.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     */
    void center(double x, double y);

    /**
     * Shows a message below the view, such as the reason of a gesture without effect.
     *
     * @param message The message, {@code null} to hide the last one.
     */
    void tell(String message);

    /**
     * Paints the view again, after a change of what the tool draws.
     */
    void repaint();
}
