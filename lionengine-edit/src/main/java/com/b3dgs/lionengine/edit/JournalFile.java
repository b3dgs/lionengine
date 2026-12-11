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
import com.b3dgs.lionengine.JsonValue;

/**
 * Reads a journal from its root, through the parameters of {@link JournalSchema} (REQ-EDIT-007, REQ-DEF-002,
 * ADR-0332 decision 5, ADR-0345).
 *
 * <p>
 * The format and the version are checked, each group is read through its parameters, and every member not read is an
 * error, as in every engine file; {@code comment} is allowed at the root, in a group and in an operation. Each
 * operation is read by {@link Operation#read(JsonValue)}, then its members through their parameters, its
 * {@code value} being a free JSON value (ADR-0346), so that a member the schema does not declare is refused as in
 * every engine file, named with the path of the operations ({@code operations.<member>}).
 * </p>
 *
 * @since 11.0.0
 */
final class JournalFile
{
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
     * Reads the operations of a group: each by {@link Operation#read(JsonValue)}, then its members through their
     * parameters, so that the members the schema does not declare stay unread and are refused by
     * {@link Configuration#checkAllRead()}.
     *
     * @param group The configuration of the group.
     * @return The operations, at least one.
     * @throws DefinitionException If the member is missing, not an array, empty, an operation is not valid, or a member
     *             of an operation is of the wrong type.
     */
    private static List<Operation> readOperations(Configuration group)
    {
        final List<Configuration> members = JournalSchema.OPERATIONS.read(group);
        final JsonArray array = group.getArray(JournalSchema.OPERATIONS_NAME);
        final List<Operation> operations = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++)
        {
            operations.add(Operation.read(array.get(i)));
            final Configuration operation = members.get(i);
            JournalSchema.OP.read(operation);
            JournalSchema.PATH.read(operation);
            JournalSchema.FROM.read(operation);
            JournalSchema.VALUE.read(operation);
        }
        return operations;
    }

    /**
     * Private constructor.
     */
    private JournalFile()
    {
        throw new UnsupportedOperationException();
    }
}
