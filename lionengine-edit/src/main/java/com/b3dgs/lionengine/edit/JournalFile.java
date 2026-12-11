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
package com.b3dgs.lionengine.edit;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Reads a journal from its root, through the parameters of {@link JournalSchema} (REQ-EDIT-007, REQ-DEF-002,
 * ADR-0332 decision 5, ADR-0345).
 *
 * <p>
 * The format and the version are checked, each group is read through its parameters, and every member not read is an
 * error, as in every engine file; {@code comment} is allowed at the root, in a group and in an operation. The
 * operations are read by {@link Operation#read(JsonValue)}, whose {@code value} is any JSON value: the reader checks
 * their member names itself, since a parameter cannot declare such a value.
 * </p>
 *
 * @since 11.0.0
 */
final class JournalFile
{
    /** Error: an operation member that no operation has. */
    private static final String ERROR_UNKNOWN = "Unknown field";
    /** The members of an operation: the ones of its schema, and {@code comment}. */
    private static final List<String> MEMBERS = List.of(Operation.OP,
                                                        Operation.PATH,
                                                        Operation.FROM,
                                                        Operation.VALUE,
                                                        Configuration.COMMENT);
    /** Error: a group without operation. */
    private static final String ERROR_EMPTY = "A group needs at least one operation";

    /**
     * Reads the journal of a root.
     *
     * @param file The configuration of the root object (never {@code null}).
     * @return The journal.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of the
     *             wrong kind, missing or refused by its parameter, or an operation is not valid.
     */
    static Journal read(Configuration file)
    {
        JournalSchema.KIND.read(file);
        JournalSchema.FILE_VERSION.readInt(file);
        final Journal journal = new Journal();
        final List<Configuration> groups = JournalSchema.GROUPS.read(file);
        for (int i = 0; i < groups.size(); i++)
        {
            journal.add(readGroup(groups.get(i)));
        }
        file.checkAllRead();
        return journal;
    }

    /**
     * Reads a group.
     *
     * @param group The configuration of the group.
     * @return The group.
     * @throws DefinitionException If a member is missing, of the wrong kind or refused, or an operation is not valid.
     */
    private static JournalGroup readGroup(Configuration group)
    {
        final String document = JournalSchema.DOCUMENT.read(group);
        final int revision = JournalSchema.REVISION.readInt(group);
        final String base = JournalSchema.BASE.read(group);
        final String label = JournalSchema.LABEL.read(group);
        return new JournalGroup(document, revision, base, new OperationGroup(readOperations(group), label));
    }

    /**
     * Reads the operations of a group.
     *
     * @param group The configuration of the group.
     * @return The operations, at least one.
     * @throws DefinitionException If the member is missing, not an array, empty, or an operation is not valid.
     */
    private static List<Operation> readOperations(Configuration group)
    {
        final JsonArray array = group.getArray(JournalSchema.OPERATIONS_NAME);
        if (array.size() == 0)
        {
            throw group.createError(JournalSchema.OPERATIONS_NAME, ERROR_EMPTY);
        }
        final List<Operation> operations = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++)
        {
            final JsonValue element = array.get(i);
            checkMembers(element.asObject());
            operations.add(Operation.read(element));
        }
        return operations;
    }

    /**
     * Checks that an operation has no member but the ones of its schema and {@code comment}.
     *
     * @param operation The JSON object of the operation.
     * @throws DefinitionException On the first member that no operation has, located at its value.
     */
    private static void checkMembers(JsonObject operation)
    {
        for (int i = 0; i < operation.size(); i++)
        {
            final String name = operation.getKey(i);
            if (!MEMBERS.contains(name))
            {
                throw new DefinitionException(ERROR_UNKNOWN,
                                              operation.getValue(i),
                                              null,
                                              JournalSchema.OPERATIONS_NAME + '.' + name);
            }
        }
    }

    /**
     * Private constructor.
     */
    private JournalFile()
    {
        throw new UnsupportedOperationException();
    }
}
