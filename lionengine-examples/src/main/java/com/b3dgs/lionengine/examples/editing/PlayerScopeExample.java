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
package com.b3dgs.lionengine.examples.editing;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.StringTableBuilder;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.live.LevelOperation;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.PlayerScope;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What a game lets its players change in a level, checked before a change applies (REQ-EDIT-005, ADR-0335 decisions 1
 * and 5).
 *
 * <p>
 * The game of {@link LevelEditExample} lets its players place and move the crates of its yard, nothing else: it
 * builds a {@link PlayerScope} with the level, the crate as the one definition listed and the operations
 * {@link LevelOperation#PLACE} and {@link LevelOperation#MOVE}, then closes it. Four gestures of a player are checked
 * against it, each a group of {@link LevelEdits}: moving a crate and placing one are allowed (and applied), removing a
 * crate and painting a cell are refused with the operation named, and change nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerScopeExample
{
    /** The format of the level, read by the level reader without properties. */
    static final EditFormat FORMAT = new EditFormat(LevelReader.FORMAT,
                                                    LevelReader.getSchema(),
                                                    (root, resources, key) -> LevelReader.read(root, null, null));
    /** The layer of the objects of the yard. */
    private static final int THINGS = 1;
    /** The largest level read, in bytes. */
    private static final int LIMIT = 1 << 16;
    /** The horizontal position a crate is moved to, in tiles. */
    private static final double MOVED_X = 3.5;
    /** The horizontal position a crate is placed at, in tiles. */
    private static final double PLACED_X = 6.5;
    /** The vertical position of the crates moved and placed, in tiles. */
    private static final double CRATE_Y = 2.5;

    /**
     * Private constructor.
     */
    private PlayerScopeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the strings of the interface of the player, in English.
     *
     * @return The strings.
     */
    public static StringTable strings()
    {
        return new StringTableBuilder("en").put(LiveEditor.STRING_UNDO, "Undo")
                                           .put(LiveEditor.STRING_REDO, "Redo")
                                           .put(LiveEditor.STRING_CLOSE, "Back to the game")
                                           .put(LiveEditor.STRING_REFUSED, "Not possible here")
                                           .put(LiveEditor.STRING_REMOVE, "Remove")
                                           .put(LiveEditor.STRING_PLACE, "Place")
                                           .put(LiveEditor.STRING_OBJECT + "crate", "Crate")
                                           .build();
    }

    /**
     * Creates the scope of the players of the yard: crates placed and moved.
     *
     * @return The scope, closed.
     */
    public static PlayerScope createScope()
    {
        final PlayerScope scope = new PlayerScope();
        final LevelObject crate = new LevelObject(LevelEditExample.CRATE, null, null, 0.0, 0.0, null);
        scope.allowLevel(LevelEditExample.LEVEL,
                         List.of(crate),
                         EnumSet.of(LevelOperation.PLACE, LevelOperation.MOVE),
                         new Registry<>());
        scope.close();
        return scope;
    }

    /**
     * Checks four gestures of a player on the yard.
     *
     * @return One line per gesture: its name, then {@code allowed} or the message of the refusal.
     */
    public static List<String> run()
    {
        final Resources resources = LevelEditExample.resources();
        final EditDocument level = EditDocument.open(resources.readBytes(LevelEditExample.LEVEL, LIMIT),
                                                     LevelEditExample.LEVEL,
                                                     FORMAT,
                                                     resources);
        final PlayerScope scope = createScope();
        final LevelObject crate = new LevelObject(LevelEditExample.CRATE, null, null, PLACED_X, CRATE_Y, null);
        final List<String> lines = new ArrayList<>();
        check(lines,
              "move a crate",
              scope,
              level,
              new LevelEdits(level.getRoot()).moveObject(THINGS, 0, MOVED_X, CRATE_Y));
        check(lines, "place a crate", scope, level, new LevelEdits(level.getRoot()).addObject(THINGS, crate));
        check(lines, "remove a crate", scope, level, new LevelEdits(level.getRoot()).removeObject(THINGS, 0));
        check(lines,
              "paint a cell",
              scope,
              level,
              new LevelEdits(level.getRoot()).setCells(0,
                                                        List.of(new LevelEdits.Cell(0,
                                                                                    LevelEditExample.CELL_Y,
                                                                                    LevelEditExample.TILE,
                                                                                    0))));
        return lines;
    }

    /**
     * Checks a gesture, and applies it when allowed.
     *
     * @param lines The lines of the result, filled.
     * @param name The name of the gesture.
     * @param scope The scope.
     * @param level The level.
     * @param group The group of the gesture.
     */
    private static void check(List<String> lines,
                              String name,
                              PlayerScope scope,
                              EditDocument level,
                              OperationGroup group)
    {
        try
        {
            scope.check(level, group);
            level.apply(group);
            lines.add(name + ": allowed");
        }
        catch (final IllegalArgumentException refusal)
        {
            lines.add(name + ": " + reason(refusal));
        }
    }

    /**
     * Gives the reason of a refusal of the scope.
     *
     * @param refusal The refusal.
     * @return Its message, naming what the player may not change.
     */
    private static String reason(IllegalArgumentException refusal)
    {
        return refusal.getMessage();
    }
}
