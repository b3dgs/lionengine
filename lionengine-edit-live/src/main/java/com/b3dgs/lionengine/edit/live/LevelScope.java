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

import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelObject;

/**
 * What a player may change in one level (ADR-0335 decisions 1 and 5): the operations the game declares on the objects
 * of the definitions it lists.
 *
 * <p>
 * An operation of a group changes one object of an object layer, at {@code /layers/<layer>/objects/<object>}: the
 * {@code add} of an object at the end of the objects ({@link LevelOperation#PLACE}), the {@code remove} of an object
 * ({@link LevelOperation#REMOVE}), the {@code replace} of its {@code x} or {@code y} ({@link LevelOperation#MOVE}), or
 * the {@code add}, {@code replace} or {@code remove} below its {@code values} that reaches {@code player-editable}
 * parameters of the schema of its registry id ({@link LevelOperation#VALUES}); the object, as it is before the group or
 * as the group adds it, has a listed definition. A group that removes an object changes nothing else, and a group adds
 * at most one object, so that no index moves under a later operation of the group. Anything else is out of scope: the
 * cells, the shapes, the layers, the size, the properties, an object of another definition.
 * </p>
 */
final class LevelScope
{
    /** Member of the layers. */
    private static final String LAYERS = "layers";
    /** Member of the objects of a layer. */
    private static final String OBJECTS = "objects";
    /** Member of the values of an object. */
    private static final String VALUES = "values";
    /** Member of the file of an object. */
    private static final String FILE = "file";
    /** Member of the registry id of an object. */
    private static final String ID = "id";
    /** Member of the horizontal position. */
    private static final String X = "x";
    /** Member of the vertical position. */
    private static final String Y = "y";
    /** Tokens of the pointer of an object. */
    private static final int OBJECT_TOKENS = 4;
    /** The index of the object token in a pointer to an object. */
    private static final int OBJECT_INDEX = 3;
    /** The most digits of an index token. */
    private static final int MAX_DIGITS = 10;

    /**
     * Returns a member of an object as a text.
     *
     * @param object The object.
     * @param name The member.
     * @return The text, {@code null} if absent or not a text.
     */
    private static String text(JsonObject object, String name)
    {
        final JsonValue value = object.get(name);
        String text = null;
        if (value != null && value.getKind() == JsonValue.Kind.STRING)
        {
            text = value.asString();
        }
        return text;
    }

    /**
     * Returns an element of a list by its token.
     *
     * @param array The list.
     * @param token The token, a decimal index.
     * @return The element as an object, {@code null} if absent or not an object.
     */
    private static JsonObject element(JsonArray array, String token)
    {
        final int index = index(token);
        JsonObject found = null;
        if (index >= 0 && index < array.size() && array.get(index).getKind() == JsonValue.Kind.OBJECT)
        {
            found = array.get(index).asObject();
        }
        return found;
    }

    /**
     * Reads an index token.
     *
     * @param token The token.
     * @return The index, {@code -1} if the token is not a decimal index.
     */
    private static int index(String token)
    {
        int index = -1;
        if (!token.isEmpty() && token.length() < MAX_DIGITS && token.chars().allMatch(Character::isDigit))
        {
            index = Integer.parseInt(token);
        }
        return index;
    }

    /** The definitions the operations apply to. */
    private final List<LevelObject> definitions;
    /** The operations declared. */
    private final Set<LevelOperation> operations;
    /** The kinds of the objects of the level, which give the schemas of their values. */
    private final Registry<?> kinds;

    /**
     * Creates the scope of a level.
     *
     * @param definitions The definitions the operations apply to, copied.
     * @param operations The operations declared, copied.
     * @param kinds The kinds of the objects of the level.
     */
    LevelScope(List<LevelObject> definitions, Set<LevelOperation> operations, Registry<?> kinds)
    {
        this.definitions = List.copyOf(definitions);
        this.operations = Set.copyOf(operations);
        this.kinds = kinds;
    }

    /**
     * Returns the definitions the operations apply to.
     *
     * @return The definitions, unmodifiable.
     */
    List<LevelObject> getDefinitions()
    {
        return definitions;
    }

    /**
     * Returns the operations declared.
     *
     * @return The operations, unmodifiable.
     */
    Set<LevelOperation> getOperations()
    {
        return operations;
    }

    /**
     * Checks a group against the scope of the level.
     *
     * @param root The root of the level before the group.
     * @param group The group.
     * @throws IllegalArgumentException If an operation is out of scope, naming it.
     */
    void check(JsonObject root, OperationGroup group)
    {
        final GroupCheck state = new GroupCheck();
        for (int i = 0; i < group.size(); i++)
        {
            final Operation operation = group.get(i);
            if (!ScopeRules.isTest(operation))
            {
                if (!allowed(root, operation, state))
                {
                    throw ScopeRules.refuse(operation);
                }
                state.changes++;
                if (state.removed && state.changes > 1)
                {
                    throw ScopeRules.refuse(operation);
                }
            }
        }
    }

    /**
     * Tells whether one operation is in scope.
     *
     * @param root The root of the level before the group.
     * @param operation The operation, not a {@code test}.
     * @param state The state of the group checked so far.
     * @return {@code true} if allowed.
     */
    private boolean allowed(JsonObject root, Operation operation, GroupCheck state)
    {
        final List<String> tokens = operation.getPath().getTokens();
        final JsonArray objects = objects(root, tokens);
        boolean allowed = objects != null && ScopeRules.isChange(operation);
        if (allowed)
        {
            final String place = tokens.get(1) + '/' + tokens.get(OBJECT_INDEX);
            if (tokens.size() == OBJECT_TOKENS)
            {
                allowed = whole(objects, operation, state, place);
            }
            else
            {
                final JsonObject object = target(objects, tokens, state, place);
                allowed = object != null && isListed(object) && member(object, operation, tokens);
            }
        }
        return allowed;
    }

    /**
     * Returns the object an operation below an object changes: the object added by the group, or one of the level.
     *
     * @param objects The objects of its layer.
     * @param tokens The tokens of the operation.
     * @param state The state of the group.
     * @param place The layer and object tokens of the operation.
     * @return The object, {@code null} if none.
     */
    private static JsonObject target(JsonArray objects, List<String> tokens, GroupCheck state, String place)
    {
        final JsonObject object;
        if (place.equals(state.added))
        {
            object = state.addedObject;
        }
        else
        {
            object = element(objects, tokens.get(OBJECT_INDEX));
        }
        return object;
    }

    /**
     * Tells whether an operation on a whole object is in scope: a place or a removal.
     *
     * @param objects The objects of its layer.
     * @param operation The operation.
     * @param state The state of the group.
     * @param place The layer and object tokens of the operation.
     * @return {@code true} if allowed.
     */
    private boolean whole(JsonArray objects, Operation operation, GroupCheck state, String place)
    {
        final String token = operation.getPath().getTokens().get(OBJECT_INDEX);
        boolean allowed = false;
        if (operation.getKind() == Operation.Kind.ADD && state.added == null)
        {
            allowed = isPlaced(objects, token, operation.getValue());
            if (allowed)
            {
                state.added = place.substring(0, place.indexOf('/') + 1) + objects.size();
                state.addedObject = operation.getValue().asObject();
            }
        }
        else if (operation.getKind() == Operation.Kind.REMOVE && state.changes == 0)
        {
            final JsonObject object = element(objects, token);
            allowed = operations.contains(LevelOperation.REMOVE) && object != null && isListed(object);
            state.removed = allowed;
        }
        return allowed;
    }

    /**
     * Tells whether an object added is a place in scope: appended, of a listed definition, with values in scope.
     *
     * @param objects The objects of its layer.
     * @param token The object token of the operation.
     * @param value The value added.
     * @return {@code true} if allowed.
     */
    private boolean isPlaced(JsonArray objects, String token, JsonValue value)
    {
        final boolean appended = JsonPointer.END.equals(token) || index(token) == objects.size();
        final boolean object = value.getKind() == JsonValue.Kind.OBJECT;
        final boolean placed = operations.contains(LevelOperation.PLACE) && appended && object;
        return placed && isListed(value.asObject()) && placedValues(value.asObject());
    }

    /**
     * Tells whether an operation below an object is in scope: a move or a value.
     *
     * @param object The object, before the operation.
     * @param operation The operation.
     * @param tokens The tokens of its path.
     * @return {@code true} if allowed.
     */
    private boolean member(JsonObject object, Operation operation, List<String> tokens)
    {
        final String name = tokens.get(OBJECT_TOKENS);
        final boolean allowed;
        if ((X.equals(name) || Y.equals(name)) && tokens.size() == OBJECT_TOKENS + 1)
        {
            allowed = operations.contains(LevelOperation.MOVE) && operation.getKind() == Operation.Kind.REPLACE;
        }
        else if (VALUES.equals(name))
        {
            final Schema schema = schema(object);
            allowed = operations.contains(LevelOperation.VALUES)
                      && schema != null
                      && ScopeRules.reaches(schema, tokens, OBJECT_TOKENS + 1, operation, find(object, tokens));
        }
        else
        {
            allowed = false;
        }
        return allowed;
    }

    /**
     * Tells whether the values of a placed object are in scope: none, or only {@code player-editable} ones when the
     * values are declared.
     *
     * @param object The object placed.
     * @return {@code true} if allowed.
     */
    private boolean placedValues(JsonObject object)
    {
        final JsonValue values = object.get(VALUES);
        boolean allowed = values == null;
        if (!allowed && operations.contains(LevelOperation.VALUES))
        {
            final Schema schema = schema(object);
            allowed = schema != null && ScopeRules.reaches(schema, List.of(), 0, values);
        }
        return allowed;
    }

    /**
     * Returns the objects of the object layer of a pointer to an object or below.
     *
     * @param root The root of the level.
     * @param tokens The tokens of the pointer.
     * @return The objects, {@code null} if the pointer is not below the objects of an object layer.
     */
    private static JsonArray objects(JsonObject root, List<String> tokens)
    {
        JsonArray objects = null;
        final JsonValue layers = root.get(LAYERS);
        final boolean below = tokens.size() >= OBJECT_TOKENS
                              && LAYERS.equals(tokens.get(0))
                              && OBJECTS.equals(tokens.get(2));
        if (below && layers != null && layers.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonObject layer = element(layers.asArray(), tokens.get(1));
            final JsonValue list = layer == null ? null : layer.get(OBJECTS);
            if (list != null && list.getKind() == JsonValue.Kind.ARRAY)
            {
                objects = list.asArray();
            }
        }
        return objects;
    }

    /**
     * Returns the value below an object at the tokens of a pointer.
     *
     * @param object The object.
     * @param tokens The tokens, the first four those of the object.
     * @return The value, {@code null} if absent.
     */
    private static JsonValue find(JsonObject object, List<String> tokens)
    {
        JsonValue value = object;
        for (int i = OBJECT_TOKENS; i < tokens.size() && value != null; i++)
        {
            if (value.getKind() == JsonValue.Kind.OBJECT)
            {
                value = value.asObject().get(tokens.get(i));
            }
            else if (value.getKind() == JsonValue.Kind.ARRAY)
            {
                value = element(value.asArray(), tokens.get(i));
            }
            else
            {
                value = null;
            }
        }
        return value;
    }

    /**
     * Returns the schema of the values of an object, the schema of its registry id.
     *
     * @param object The object.
     * @return The schema, {@code null} if the object has no registered id or its id has no schema.
     */
    private Schema schema(JsonObject object)
    {
        final String id = text(object, ID);
        Schema schema = null;
        if (id != null && kinds.getIds().contains(id))
        {
            schema = kinds.getSchema(id);
        }
        return schema;
    }

    /**
     * Tells whether an object has one of the listed definitions: the same file and registry id.
     *
     * @param object The object.
     * @return {@code true} if listed.
     */
    private boolean isListed(JsonObject object)
    {
        final String file = text(object, FILE);
        final String id = text(object, ID);
        boolean listed = false;
        for (int i = 0; i < definitions.size() && !listed; i++)
        {
            final LevelObject definition = definitions.get(i);
            final String definitionFile = definition.file() == null ? null : definition.file().path();
            listed = Objects.equals(definitionFile, file) && Objects.equals(definition.id(), id);
        }
        return listed;
    }

    /**
     * The state of a group being checked.
     */
    private static final class GroupCheck
    {
        /** The layer and index of the object the group adds, {@code null} if none. */
        private String added;
        /** The object the group adds, {@code null} if none. */
        private JsonObject addedObject;
        /** {@code true} once the group removes an object. */
        private boolean removed;
        /** The number of changes checked. */
        private int changes;

        /**
         * Create an empty state.
         */
        GroupCheck()
        {
            super();
        }
    }
}
