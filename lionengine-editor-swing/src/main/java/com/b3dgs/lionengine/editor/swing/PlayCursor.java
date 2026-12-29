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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.PlayFrom;
import com.b3dgs.lionengine.editor.PlayStart;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Play from the cursor (ADR-0446): the {@link PlayFrom} hook of the registry called with the key of a level document,
 * its resources as edited and the middle of the bottom edge of a cell, its center on a grid that
 * is not square, in meters. Thread: the Swing event thread.
 */
final class PlayCursor
{
    /** The text before the reason a play from the cursor did not start. */
    static final String NOT_PLAYED = "Not played: ";
    /** The reason when the game gives no hook to play from a point. */
    static final String NO_HOOK = "the game gives no hook to play from a point";
    /** The reason when the pointer has not been over the level. */
    static final String NO_CURSOR = "no cell of the level under the pointer";
    /** Half a cell. */
    private static final double HALF = 0.5;

    /**
     * Starts the game at the cell under the pointer of the level tab shown; nothing when the tab shown is not a level
     * tab.
     *
     * @param tabs The tabs of the shell.
     * @return {@code true} if the hook of the game was called and returned.
     */
    static boolean playShown(DocumentTabs tabs)
    {
        final File shown = tabs.getShown();
        final LevelTab level = shown == null ? null : LevelTab.of(tabs.getContent(shown));
        return level != null && level.playFromCursor();
    }

    /**
     * Calls the hook of the game at a cell of a level.
     *
     * @param workspace The workspace, which gives the registry, the document and its resources.
     * @param file The file of the level document.
     * @param level The level shown, {@code null} if none.
     * @param cell The cell, {@code null} if none.
     * @return {@code null} if the hook was called and returned, else the reason it was not or its refusal.
     */
    static String play(Workspace workspace, File file, Level level, TileCell cell)
    {
        final PlayFrom hook = workspace.getRegistry().getLevels().getPlayFrom();
        final EditDocument document = workspace.getDocument(file);
        String refused = null;
        if (hook == null)
        {
            refused = NO_HOOK;
        }
        else if (cell == null || level == null || document == null)
        {
            refused = NO_CURSOR;
        }
        else
        {
            final double size = level.tileSize();
            double x = (cell.tx() + HALF) * size;
            double y = cell.ty() * size;
            if (!level.grid().isSquare())
            {
                final LevelCells cells = new LevelCells(level);
                x = cells.getCenterX(cell.tx(), cell.ty());
                y = cells.getCenterY(cell.tx(), cell.ty());
            }
            try
            {
                hook.play(new PlayStart(document.getKey(),
                                        workspace.getEditedResources(file),
                                        x,
                                        y));
            }
            catch (final DefinitionException
                         | ResourceException
                         | IllegalArgumentException
                         | IllegalStateException exception)
            {
                refused = Problem.describe(exception);
            }
        }
        return refused;
    }

    /**
     * Private constructor.
     */
    private PlayCursor()
    {
        throw new UnsupportedOperationException();
    }
}
