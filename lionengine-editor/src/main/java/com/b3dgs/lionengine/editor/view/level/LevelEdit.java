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
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * One gesture of the level tab (level-format.md, "Level tab", ADR-0389): the group it makes from the groups of the
 * level document at its current revision ({@link LevelEdits}), applied through the workspace by the tab, one undo step.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LevelEdit
{
    /**
     * Returns the edit adding an empty tile layer of the size of a level.
     *
     * @param index The index of the new layer, in drawing order from the bottom.
     * @param name The name of the layer.
     * @param tileset The key of its tileset file in the resources of the level file.
     * @param level The level shown, which gives the size.
     * @return The edit.
     */
    static LevelEdit addTiles(int index, String name, String tileset, Level level)
    {
        return edits ->
        {
            final int width = level.width();
            final int height = level.height();
            final int[] tiles = new int[width * height];
            Arrays.fill(tiles, TileMap.EMPTY);
            return edits.addLayer(index, new TileLayer(name, new ResourceKey(tileset), width, height, tiles, null));
        };
    }

    /**
     * Returns the edit adding an empty object layer.
     *
     * @param index The index of the new layer, in drawing order from the bottom.
     * @param name The name of the layer.
     * @return The edit.
     */
    static LevelEdit addObjects(int index, String name)
    {
        return edits -> edits.addLayer(index, new ObjectLayer(name, List.of(), List.of()));
    }

    /**
     * Creates the group of the gesture.
     *
     * @param edits The groups of the level document at its current revision.
     * @return The group, {@code null} when the gesture changes nothing: nothing is applied.
     * @throws IllegalArgumentException If the gesture is not valid for the level: the group is not applied and the
     *             refusal is shown.
     */
    OperationGroup create(LevelEdits edits);

    /**
     * Applies the group of the gesture through a workspace, built over the document at its current revision.
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The file of the level document (never {@code null}).
     * @return {@code null} if the document took a group, else the message of the refusal, empty when the gesture made
     *         no group or the document is closed.
     */
    default String apply(Workspace workspace, File file)
    {
        final EditDocument document = workspace.getDocument(file);
        String refused = "";
        try
        {
            final OperationGroup group = document == null ? null : create(new LevelEdits(document.getRoot()));
            if (group != null)
            {
                workspace.apply(file, group);
                refused = null;
            }
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            refused = Problem.describe(exception);
        }
        return refused;
    }
}
