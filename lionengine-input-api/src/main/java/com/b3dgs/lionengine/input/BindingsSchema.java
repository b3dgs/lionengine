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
package com.b3dgs.lionengine.input;

import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The parameters of a bindings definition file, declared once: names, types, ranges and requirements, read by
 * {@link Bindings#read(com.b3dgs.lionengine.JsonValue, List)} (REQ-IN-001, REQ-DEF-002, REQ-EDIT-002, ADR-0035,
 * ADR-0331, ADR-0338, ADR-0340).
 *
 * <p>
 * The actions are the members of {@value Bindings#ACTIONS}, named by the game at run time, so they are a map keyed by
 * free text ({@link #ACTIONS}), its value the list of the bindings of the action, each a code name or an object (a
 * union). What stays in code, because no parameter states it: the actions the game declares being all present and the
 * only ones, a code name being one of {@link InputCodes} once its sign prefix is removed, a code bound twice, an axis
 * or a negative sign on a digital action, a dead zone on a button, and a dead zone below {@code 1} (the range of a
 * number includes its maximum), all against the declared actions or the code table.
 * </p>
 *
 * @since 11.0.0
 */
final class BindingsSchema
{
    /** The parameters of a binding object. */
    static final Schema BINDING = new Schema();
    /** The code name of a binding object. */
    static final Parameter<String> CODE = BINDING.text(Bindings.CODE)
                                                 .minLength(1)
                                                 .description("Name of the input code, with a leading - for the sign"
                                                              + " -1 on an analog action.")
                                                 .required();
    /** The dead zone of a binding object. */
    static final Parameter<Double> DEAD_ZONE = BINDING.real(Bindings.DEAD_ZONE)
                                                      .description("Dead zone of the axis, as a fraction of its range,"
                                                                   + " in [0, 1); axes only.")
                                                      .min(Double.valueOf(0.0))
                                                      .max(Double.valueOf(1.0))
                                                      .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The code name form of a binding. */
    static final Parameter<String> BINDING_NAME = SCHEMA.text(Bindings.ACTIONS).minLength(1).form();
    /** The object form of a binding: a code name and a dead zone. */
    static final Parameter<Configuration> BINDING_OBJECT = SCHEMA.object(Bindings.ACTIONS, BINDING).form();

    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, Bindings.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(Bindings.VERSION)
                                                         .required();
    /** The bindings of each action, by action name. */
    static final Parameter<Map<String, List<Object>>> ACTIONS = SCHEMA.union(Bindings.ACTIONS,
                                                                             BINDING_NAME,
                                                                             BINDING_OBJECT)
                                                                      .list()
                                                                      .map(Parameter.Type.TEXT)
                                                                      .skipComment()
                                                                      .description("Bindings by action name the game"
                                                                                   + " declares, each a code name or"
                                                                                   + " an object with a code name and"
                                                                                   + " a dead zone; an empty list"
                                                                                   + " leaves the action unbound.")
                                                                      .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private BindingsSchema()
    {
        throw new UnsupportedOperationException();
    }
}
