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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What a game lets its players change (ADR-0335 decisions 1, 5 and 6, REQ-EDIT-005): the {@code player-editable}
 * parameters of the files it names, the operations it declares on the objects it lists in its levels, and the levels
 * of the player built from a shipped template.
 *
 * <p>
 * The game builds the scope on the runtime thread, then closes it ({@link #close()}); a closed scope is read only and
 * may be read from any thread. It is checked when a player makes a change and when a patch of a player is read, so that
 * a patch changed by hand cannot reach what the game does not allow.
 * </p>
 *
 * <p>
 * <b>Files</b> ({@link #allowFile(ResourceKey)}): an {@code add}, {@code replace} or {@code remove} whose pointer
 * reaches a {@code player-editable} parameter of the schema of the format of the document, through the nested schemas
 * on its way; a pointer above such a parameter only with a value whose members all reach one. <b>Levels</b>
 * ({@link #allowLevel(ResourceKey, List, Set, Registry)}): the rules of each {@link LevelOperation} on the objects of
 * the listed definitions, never the cells, the shapes, the layers, the size or the properties. <b>Player levels</b>
 * ({@link #addPlayerLevel(ResourceKey, ResourceKey)}): a level served under a key of its own, built from a shipped
 * template, changed within the scope of its key. Everywhere a {@code test} is allowed, as it changes nothing, and a
 * {@code move} or a {@code copy} is not.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerScope
{
    /** Error of a change after the close. */
    private static final String ERROR_CLOSED = "Scope closed";
    /** The message of a key already in the scope. */
    private static final String ERROR_ALREADY = "Already a file of the scope: ";

    /** The files allowed. */
    private final Set<ResourceKey> files = new HashSet<>();
    /** The scopes of the levels allowed, by key. */
    private final Map<ResourceKey, LevelScope> levels = new HashMap<>();
    /** The templates of the player levels, by key, in the order added. */
    private final Map<ResourceKey, ResourceKey> playerLevels = new LinkedHashMap<>();
    /** {@code true} once closed. */
    private volatile boolean closed;

    /**
     * Creates an empty scope, open: nothing is allowed until the game allows it.
     */
    public PlayerScope()
    {
        super();
    }

    /**
     * Lets a player change the {@code player-editable} parameters of a file.
     *
     * @param file The key of the file (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null} or already a level of the scope.
     * @throws IllegalStateException If the scope is closed.
     */
    public void allowFile(ResourceKey file)
    {
        checkOpen();
        if (file == null)
        {
            throw new IllegalArgumentException("File must not be null");
        }
        if (levels.containsKey(file))
        {
            throw new IllegalArgumentException("Already a level of the scope: " + file);
        }
        files.add(file);
    }

    /**
     * Lets a player make operations on the objects of a level whose definition the game lists, replacing what an
     * earlier call allowed on that level.
     *
     * @param level The key of the level, shipped or of a player level (never {@code null}).
     * @param definitions The definitions the operations apply to (never {@code null}, no {@code null}): an object of
     *            the level has one when it has the same file and registry id; its name, position and values do not
     *            count; copied.
     * @param operations The operations declared (never {@code null}, no {@code null}); copied.
     * @param kinds The kinds of the objects of the level by registry id, whose schemas give the values of
     *            {@link LevelOperation#VALUES} (never {@code null}; an empty registry when the level has no kind).
     * @throws IllegalArgumentException If an argument is {@code null}, holds {@code null}, or the level is already a
     *             file of the scope.
     * @throws IllegalStateException If the scope is closed.
     */
    public void allowLevel(ResourceKey level,
                           List<LevelObject> definitions,
                           Set<LevelOperation> operations,
                           Registry<?> kinds)
    {
        checkOpen();
        if (level == null || definitions == null || operations == null || kinds == null)
        {
            throw new IllegalArgumentException("Level, definitions, operations and kinds must not be null");
        }
        if (definitions.stream().anyMatch(Objects::isNull) || operations.stream().anyMatch(Objects::isNull))
        {
            throw new IllegalArgumentException("Definitions and operations must not hold null");
        }
        if (files.contains(level))
        {
            throw new IllegalArgumentException(ERROR_ALREADY + level);
        }
        levels.put(level, new LevelScope(definitions, operations, kinds));
    }

    /**
     * Adds a level of the player, served under its own key and built from a shipped level; its operations are those
     * {@link #allowLevel(ResourceKey, List, Set, Registry)} gives to its key.
     *
     * @param key The key of the player level, a key no packaged file holds (never {@code null}).
     * @param template The key of the shipped level it starts from (never {@code null}, not {@code key}).
     * @throws IllegalArgumentException If a key is {@code null}, both are equal, the key is already a player level or
     *             a file of the scope, or the template is itself a player level.
     * @throws IllegalStateException If the scope is closed.
     */
    public void addPlayerLevel(ResourceKey key, ResourceKey template)
    {
        checkOpen();
        if (key == null || template == null)
        {
            throw new IllegalArgumentException("Key and template must not be null");
        }
        if (key.equals(template) || playerLevels.containsKey(key) || playerLevels.containsKey(template))
        {
            throw new IllegalArgumentException("Not a new player level over a shipped level: " + key);
        }
        if (files.contains(key))
        {
            throw new IllegalArgumentException(ERROR_ALREADY + key);
        }
        playerLevels.put(key, template);
    }

    /**
     * Closes the scope: it is read only from then on.
     */
    public void close()
    {
        closed = true;
    }

    /**
     * Tells whether the scope is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Tells whether a player may change a document at all.
     *
     * @param key The key of the document.
     * @return {@code true} for a file or a level of the scope.
     */
    public boolean isAllowed(ResourceKey key)
    {
        return files.contains(key) || levels.containsKey(key);
    }

    /**
     * Tells whether a key is a level of the scope.
     *
     * @param key The key.
     * @return {@code true} for a level given to {@link #allowLevel(ResourceKey, List, Set, Registry)}.
     */
    public boolean isLevel(ResourceKey key)
    {
        return levels.containsKey(key);
    }

    /**
     * Returns the operations a player may make on a level.
     *
     * @param level The key of the level.
     * @return The operations, unmodifiable, empty for a key that is not a level of the scope.
     */
    public Set<LevelOperation> getOperations(ResourceKey level)
    {
        final LevelScope scope = levels.get(level);
        Set<LevelOperation> operations = Collections.emptySet();
        if (scope != null)
        {
            operations = scope.getOperations();
        }
        return operations;
    }

    /**
     * Returns the definitions a player may place and change in a level.
     *
     * @param level The key of the level.
     * @return The definitions in the order given, unmodifiable, empty for a key that is not a level of the scope.
     */
    public List<LevelObject> getDefinitions(ResourceKey level)
    {
        final LevelScope scope = levels.get(level);
        List<LevelObject> definitions = Collections.emptyList();
        if (scope != null)
        {
            definitions = scope.getDefinitions();
        }
        return definitions;
    }

    /**
     * Returns the levels of the player.
     *
     * @return Their keys, in the order added.
     */
    public List<ResourceKey> getPlayerLevels()
    {
        return new ArrayList<>(playerLevels.keySet());
    }

    /**
     * Returns the template of a level of the player.
     *
     * @param key The key of the player level.
     * @return The key of its template, {@code null} if the key is not a player level.
     */
    public ResourceKey getTemplate(ResourceKey key)
    {
        return playerLevels.get(key);
    }

    /**
     * Checks that a group is in the scope of a player, before the document applies it.
     *
     * @param document The document the group applies to (never {@code null}), as it is before the group.
     * @param group The group (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the document is not in the scope, or an
     *             operation is out of scope: the message names the first one, {@code Not allowed for a player: <op>
     *             <path>}.
     */
    public void check(EditDocument document, OperationGroup group)
    {
        if (document == null || group == null)
        {
            throw new IllegalArgumentException("Document and group must not be null");
        }
        final ResourceKey key = document.getKey();
        final LevelScope level = levels.get(key);
        if (level != null)
        {
            level.check(document.getRoot(), group);
        }
        else if (files.contains(key))
        {
            checkFile(document, group);
        }
        else
        {
            throw new IllegalArgumentException(ScopeRules.NOT_ALLOWED + key.path());
        }
    }

    /**
     * Checks a group of a file.
     *
     * @param document The document.
     * @param group The group.
     * @throws IllegalArgumentException If an operation is out of scope.
     */
    private static void checkFile(EditDocument document, OperationGroup group)
    {
        final GroupBuilder current = new GroupBuilder(document.getRoot());
        for (int i = 0; i < group.size(); i++)
        {
            final Operation operation = group.get(i);
            if (!ScopeRules.isTest(operation))
            {
                final List<String> tokens = operation.getPath().getTokens();
                final boolean allowed = ScopeRules.isChange(operation)
                                        && !tokens.isEmpty()
                                        && ScopeRules.reaches(document.getSchema(),
                                                              tokens,
                                                              0,
                                                              operation,
                                                              current.find(operation.getPath().getText()));
                if (!allowed)
                {
                    throw ScopeRules.refuse(operation);
                }
            }
        }
    }

    /**
     * Checks that the scope is open.
     *
     * @throws IllegalStateException If closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
