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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The parameters of a journal file, declared once: names, types and requirements, read by {@link JournalFile}
 * (REQ-EDIT-007, REQ-EDIT-002, ADR-0332 decision 5, ADR-0331, ADR-0345).
 *
 * <p>
 * The root holds the {@code groups}; a group holds the {@code document} key, the {@code revision} and the {@code base}
 * hash it applied to, an optional {@code label}, and its {@code operations}, at least one; an operation holds its
 * {@code op}, {@code path}, and {@code from} or {@code value} as its kind needs. What the schema cannot say, because no
 * parameter states it: the {@code value} of an operation is any JSON value, an object, an array or {@code null}
 * included, while a parameter declares a number, a boolean or a text (the three forms below); a path that is a valid
 * JSON Pointer; the members an operation of a given kind needs. They stay in {@link Operation#read} and in the
 * reader of the journal.
 * </p>
 *
 * @since 11.0.0
 */
final class JournalSchema
{
    /** Name of the member of a group holding its operations. */
    static final String OPERATIONS_NAME = "operations";
    /** Name of the member of the root holding its groups. */
    static final String GROUPS_NAME = "groups";

    /** The members of an operation. */
    static final Schema OPERATION = new Schema();
    /** The kind of an operation. */
    static final Parameter<String> OP = OPERATION.choice(Operation.OP, kinds())
                                                 .description("Kind of the operation, as in RFC 6902.")
                                                 .required();
    /** The pointer of the target of an operation. */
    static final Parameter<String> PATH = OPERATION.text(Operation.PATH)
                                                   .description("JSON Pointer of the target, as in RFC 6901.")
                                                   .required();
    /** The pointer of the source of a move or a copy. */
    static final Parameter<String> FROM = OPERATION.text(Operation.FROM)
                                                   .description("JSON Pointer of the source, for move and copy.")
                                                   .optional();
    /** The number form of the value of an operation. */
    static final Parameter<Double> VALUE_NUMBER = OPERATION.real(Operation.VALUE).form();
    /** The boolean form of the value of an operation. */
    static final Parameter<Boolean> VALUE_BOOLEAN = OPERATION.bool(Operation.VALUE).form();
    /** The text form of the value of an operation. */
    static final Parameter<String> VALUE_TEXT = OPERATION.text(Operation.VALUE).form();
    /** The value of an operation. */
    static final Parameter<Object> VALUE = OPERATION.union(Operation.VALUE, VALUE_NUMBER, VALUE_BOOLEAN, VALUE_TEXT)
                                                    .description("Value of add, replace and test: any JSON value;"
                                                                 + " only its scalar forms are declared here.")
                                                    .optional();

    /** The members of a group. */
    static final Schema GROUP = new Schema();
    /** The resource key of the document of a group. */
    static final Parameter<String> DOCUMENT = GROUP.resourceKey("document")
                                                   .minLength(1)
                                                   .description("Resource key of the document the group applies to.")
                                                   .required();
    /** The revision of the document a group was applied to. */
    static final Parameter<Integer> REVISION = GROUP.integer("revision")
                                                    .min(0)
                                                    .description("Revision of the document the group was applied to,"
                                                                 + " reported and never compared.")
                                                    .required();
    /** The hash of the document a group was applied to. */
    static final Parameter<String> BASE = GROUP.text("base")
                                               .minLength(1)
                                               .description("Hash of the document the group was applied to, such as"
                                                            + " sha-256:9f2c.")
                                               .required();
    /** The label of a group. */
    static final Parameter<String> LABEL = GROUP.text("label")
                                                .description("Text for a history list; no game reads it.")
                                                .optional();
    /** The operations of a group. */
    static final Parameter<List<Configuration>> OPERATIONS = GROUP.object(OPERATIONS_NAME, OPERATION)
                                                                  .list()
                                                                  .minCount(1)
                                                                  .description("The recorded group, in order.")
                                                                  .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, Journal.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(Journal.VERSION)
                                                         .required();
    /** The groups of the journal. */
    static final Parameter<List<Configuration>> GROUPS = SCHEMA.object(GROUPS_NAME, GROUP)
                                                               .list()
                                                               .description("The groups, in the order they were"
                                                                            + " applied.")
                                                               .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Gives the names of the kinds of operation.
     *
     * @return The names, in order.
     */
    private static String[] kinds()
    {
        final Operation.Kind[] values = Operation.Kind.values();
        final String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++)
        {
            names[i] = values[i].getName();
        }
        return names;
    }

    /**
     * Private constructor.
     */
    private JournalSchema()
    {
        throw new UnsupportedOperationException();
    }
}
