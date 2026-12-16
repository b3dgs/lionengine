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
package com.b3dgs.lionengine.edit.live;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the in-game editor of a player adds to the editor (ADR-0335 decisions 5 and 6, ADR-0411): the documents opened
 * through the patches of the player, each change checked by their scope, the changes of each document followed and
 * written to its patch at a save, and the strings of the game. Runtime thread only.
 */
final class PlayerEdits
{
    /** The patches of the player. */
    private final PlayerPatches patches;
    /** The strings of the game. */
    private final StringTable strings;
    /** The changes of the player, by document. */
    private final Map<ResourceKey, PlayerChanges> changes = new HashMap<>();
    /** The key of the last document changed, {@code null} if none. */
    private ResourceKey lastChanged;

    /**
     * Creates the edits of a player.
     *
     * @param patches The patches of the player.
     * @param strings The strings of the game.
     */
    PlayerEdits(PlayerPatches patches, StringTable strings)
    {
        this.patches = patches;
        this.strings = strings;
    }

    /**
     * Opens a document through the patches, when not opened yet.
     *
     * @param key The key of the document.
     * @param documents The documents of the editor.
     * @throws IllegalArgumentException If the scope does not allow the key.
     */
    void open(ResourceKey key, Documents documents)
    {
        if (!documents.isOpened(key))
        {
            documents.put(key, patches.open(key));
            changes.put(key, new PlayerChanges(patches.getKept(key)));
        }
    }

    /**
     * Checks a group by the scope of the player.
     *
     * @param document The document.
     * @param group The group.
     * @throws IllegalArgumentException If the group is out of scope.
     */
    void check(EditDocument document, OperationGroup group)
    {
        patches.getScope().check(document, group);
    }

    /**
     * Records a change of a document.
     *
     * @param document The document, changed.
     * @param group The group as journaled.
     * @param undo {@code null} for a group applied, {@code TRUE} for an undo, {@code FALSE} for a redo.
     */
    void changed(EditDocument document, JournalGroup group, Boolean undo)
    {
        lastChanged = document.getKey();
        final PlayerChanges change = changes.get(lastChanged);
        if (undo == null)
        {
            change.applied(group);
        }
        else if (undo.booleanValue())
        {
            change.undone(document.getHash(), group);
        }
        else
        {
            change.redone(group);
        }
    }

    /**
     * Writes the patch of each document changed since the last save.
     *
     * @throws com.b3dgs.lionengine.resources.ResourceException If a patch cannot be written.
     */
    void save()
    {
        for (final Map.Entry<ResourceKey, PlayerChanges> entry : changes.entrySet())
        {
            final PlayerChanges change = entry.getValue();
            if (change.isChanged())
            {
                patches.write(entry.getKey(), change.getGroups());
                change.saved();
            }
        }
    }

    /**
     * Forgets the documents, at the close of the editor.
     */
    void clear()
    {
        changes.clear();
    }

    /**
     * Returns the scope of the player.
     *
     * @return The scope.
     */
    PlayerScope getScope()
    {
        return patches.getScope();
    }

    /**
     * Returns the operations the scope allows on a level.
     *
     * @param level The key of the level, {@code null} for none.
     * @return The operations, empty for no level or a level out of the scope.
     */
    Set<LevelOperation> getOperations(ResourceKey level)
    {
        return level == null ? Set.of() : patches.getScope().getOperations(level);
    }

    /**
     * Returns the definitions the scope lists for a level.
     *
     * @param level The key of the level, {@code null} for none.
     * @return The definitions, empty for no level or a level out of the scope.
     */
    List<LevelObject> getDefinitions(ResourceKey level)
    {
        return level == null ? List.of() : patches.getScope().getDefinitions(level);
    }

    /**
     * Returns the text of a string of the game.
     *
     * @param key The key of the string.
     * @return The text.
     * @throws IllegalArgumentException If the strings have no such key.
     */
    String text(String key)
    {
        return strings.get(key);
    }

    /**
     * Returns the strings of the game.
     *
     * @return The strings.
     */
    StringTable getStrings()
    {
        return strings;
    }

    /**
     * Returns the key of the last document changed.
     *
     * @return The key, {@code null} if none.
     */
    ResourceKey getLastChanged()
    {
        return lastChanged;
    }
}
