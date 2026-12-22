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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * The tools of the level tab of {@link LevelToolsExample}, each one group of operations of the level document applied
 * through the workspace, as the window applies them.
 */
final class LevelTools
{
    /** Index of the ground layer of the meadow. */
    private static final int GROUND = 0;
    /** The mark of the cells of water. */
    private static final int WATER = 1;
    /** The mark of the cells of a ladder. */
    private static final int LADDER = 2;
    /** The seed of the brush. */
    private static final long SEED = 1L;
    /** The first empty cell of the ground painted by the brush. */
    private static final int PAINTED = 5;

    /**
     * Returns the document of a level file.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The document.
     * @throws IllegalStateException If the file is not opened.
     */
    private static EditDocument document(Workspace workspace, File file)
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalStateException("Level file is not opened: " + file);
        }
        return document;
    }

    /**
     * Returns the operations of the level document as edited.
     *
     * @param workspace The workspace.
     * @param file The level file.
     * @return The operations over its root.
     */
    static LevelEdits edits(Workspace workspace, File file)
    {
        return new LevelEdits(document(workspace, file).getRoot());
    }

    /**
     * Applies a group to the level document through the workspace, recorded in its journal for the undo.
     *
     * @param workspace The workspace.
     * @param file The level file.
     * @param group The group.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group; nothing changes.
     */
    static void apply(Workspace workspace, File file, OperationGroup group)
    {
        workspace.apply(file, group);
    }

    /**
     * Returns the ground of the level document as edited.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The ground layer.
     */
    static TileLayer ground(Workspace workspace, File file)
    {
        return (TileLayer) edits(workspace, file).getLevel().layers().get(GROUND);
    }

    /**
     * The brush: the pairs of tiles of the level learnt, two empty cells of the ground painted with the class of the
     * tile {@code 0}, the cells the fill changed applied as one group.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The cells the fill changed.
     */
    static int brush(Workspace workspace, File file)
    {
        final Level level = edits(workspace, file).getLevel();
        try (LevelBrush brush = new LevelBrush(workspace.getEditedResources(file)))
        {
            brush.learn(level);
            final TileLayer ground = (TileLayer) level.layers().get(GROUND);
            final TileClasses classes = brush.getAdjacency(ground.tileset()).getClasses();
            final int[] painted = new int[ground.width() * ground.height()];
            Arrays.fill(painted, LevelBrush.KEEP);
            painted[PAINTED] = classes.classOf(TileClasses.valueOf(0, TileOrientation.NONE));
            painted[PAINTED + 1] = painted[PAINTED];
            final LevelBrush.Painted cells = brush.paint(level, GROUND, painted, SEED);
            apply(workspace, file, edits(workspace, file).setCells(GROUND, cells.cells()));
            return cells.cells().size();
        }
    }

    /**
     * The assistant of the brush (ADR-0447): the tiles seen next to the neighbours of the bottom-left cell of the
     * ground, then its tile turned upside down, whose pairs were never seen, accepted.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The number of tiles offered at the cell, negated when the turned tile was seen before or is not seen
     *         after its accept.
     */
    static int assist(Workspace workspace, File file)
    {
        final Level level = edits(workspace, file).getLevel();
        try (LevelBrush brush = new LevelBrush(workspace.getEditedResources(file)))
        {
            brush.learn(level);
            final TileLayer ground = (TileLayer) level.layers().get(GROUND);
            final List<LevelBrush.TileChoice> offered = brush.suggest(level, GROUND, 0, 0);
            final int turned = TileClasses.valueOf(ground.getTile(0, 0), TileOrientation.ROTATE_180);
            final boolean before = brush.isSeen(level, GROUND, 0, 0, turned);
            brush.accept(level, GROUND, 0, 0, turned);
            final boolean accepted = !before && brush.isSeen(level, GROUND, 0, 0, turned);
            return accepted ? offered.size() : -offered.size();
        }
    }

    /**
     * A block put: two cells and the mark of one, as one group.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     */
    static void block(Workspace workspace, File file)
    {
        final List<LevelEdits.Cell> cells = List.of(new LevelEdits.Cell(0, 1, 0, TileOrientation.NONE),
                                                    new LevelEdits.Cell(1, 1, 1, TileOrientation.NONE));
        final List<LevelEdits.Mark> marks = List.of(new LevelEdits.Mark(0, 1, LADDER));
        apply(workspace, file, edits(workspace, file).setCells(GROUND, cells, marks));
    }

    /**
     * Two marks painted, as one group.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     */
    static void marks(Workspace workspace, File file)
    {
        final List<LevelEdits.Mark> marks = List.of(new LevelEdits.Mark(2, 0, WATER),
                                                    new LevelEdits.Mark(3, 0, WATER));
        apply(workspace, file, edits(workspace, file).setMarks(GROUND, marks));
    }

    /**
     * Undoes every group of the level document.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The groups undone.
     */
    static int undoAll(Workspace workspace, File file)
    {
        int undone = 0;
        while (document(workspace, file).canUndo())
        {
            workspace.undo(file);
            undone++;
        }
        return undone;
    }

    /**
     * Private constructor.
     */
    private LevelTools()
    {
        throw new UnsupportedOperationException();
    }
}
