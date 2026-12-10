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
package com.b3dgs.lionengine;

import java.util.ArrayList;
import java.util.List;

/**
 * An either/or group of a {@link Schema}: named alternatives, each a set of members of the schema, of which one is
 * present in an object (ADR-0338, amending ADR-0331 decision 2; REQ-EDIT-002).
 *
 * <p>
 * Members that exclude each other, such as a radius or a width and a height, are declared as parameters of the schema,
 * then grouped:
 * </p>
 *
 * <pre>
 * static final Parameter&lt;Double&gt; RADIUS = SCHEMA.real("radius").description("Radius.").required();
 * static final Parameter&lt;Double&gt; WIDTH = SCHEMA.real("width").description("Width.").required();
 * static final Parameter&lt;Double&gt; HEIGHT = SCHEMA.real("height").description("Height.").required();
 * static final Alternatives SHAPE = SCHEMA.alternatives("shape")
 *                                         .description("Shape of the body.")
 *                                         .alternative("circle", RADIUS)
 *                                         .alternative("box", WIDTH, HEIGHT)
 *                                         .required();
 * ...
 * if (SHAPE.read(parameters) == 0) { radius = RADIUS.readDouble(parameters); } else { ... }
 * </pre>
 *
 * <p>
 * An alternative is present when at least one of its members is. {@link #read(Configuration)} gives the index of the
 * present alternative, in declaration order: two alternatives present are refused, naming the members found, and so is
 * none when the group is required; an optional group gives {@code -1} when none is present. The factory then reads the
 * members of that alternative, and only those, through their parameters: a member declared required is required when
 * its alternative is present. The members of the other alternatives are absent, so {@link Configuration#checkAllRead()}
 * keeps refusing an unread member.
 * </p>
 *
 * <p>
 * Declared once, at startup: {@link Schema#alternatives(String)} starts the group, {@link #description(String)}
 * (required) and at least two {@link #alternative(String, Parameter...)} describe it, then {@link #required()} or
 * {@link #optional()} adds it to its schema and ends the declaration. A member belongs to one alternative of one group.
 * Once ended, the group never changes: any thread may read it and read through it.
 * </p>
 *
 * @since 11.0.0
 */
public final class Alternatives
{
    /** Error start: members of two alternatives present. */
    static final String ERROR_CONFLICT = "Members of more than one alternative of ";
    /** Error start: no alternative present in a required group. */
    static final String ERROR_MISSING = "Missing one of the alternatives of ";
    /** Error start: a call after the end of the declaration. */
    static final String ERROR_DECLARED = "Alternatives already declared: ";
    /** Error start: a member that is not a free parameter of the schema. */
    static final String ERROR_MEMBER = "Not a parameter of the schema outside any alternative: ";
    /** Error start: a group ended with fewer than two alternatives or without description. */
    static final String ERROR_INCOMPLETE = "Alternatives need a description and two alternatives: ";

    /** Separator of the parts of an error. */
    private static final String SEPARATOR = ": ";
    /** Separator of the names in an error. */
    private static final String NAMES_SEPARATOR = ", ";
    /** Start of the members of an alternative in an error. */
    private static final String MEMBERS_OPEN = " (";
    /** End of the members of an alternative in an error. */
    private static final char MEMBERS_CLOSE = ')';

    /**
     * Appends a name to a list of names, after a separator unless first.
     *
     * @param text The list.
     * @param item The name.
     * @param first {@code true} for the first name.
     */
    private static void appendName(StringBuilder text, String item, boolean first)
    {
        if (!first)
        {
            text.append(NAMES_SEPARATOR);
        }
        text.append(item);
    }

    /**
     * Returns the name of a parameter, for an error.
     *
     * @param parameter The parameter, may be {@code null}.
     * @return Its name, {@code null} for {@code null}.
     */
    private static String nameOf(Parameter<?> parameter)
    {
        String text = null;
        if (parameter != null)
        {
            text = parameter.getName();
        }
        return text;
    }

    /** The schema of the members. */
    private final Schema schema;
    /** The group name. */
    private final String name;
    /** The names of the alternatives, in declaration order. */
    private final List<String> names = new ArrayList<>();
    /** The members of each alternative, in declaration order. */
    private final List<List<Parameter<?>>> members = new ArrayList<>();
    /** The description, {@code null} until given. */
    private String description;
    /** Whether an object without any alternative is refused. */
    private boolean required;
    /** Whether the declaration ended. */
    private boolean declared;

    /**
     * Starts the declaration of a group.
     *
     * @param schema The schema of the members.
     * @param name The group name.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    Alternatives(Schema schema, String name)
    {
        if (name == null || name.isEmpty())
        {
            throw new IllegalArgumentException("Alternatives name must not be null or empty");
        }
        this.schema = schema;
        this.name = name;
    }

    /**
     * Gives the short English description of the group, shown by an editor; required before the end of the
     * declaration.
     *
     * @param text The description (never {@code null} or blank).
     * @return This group.
     * @throws IllegalArgumentException If the description is {@code null} or blank.
     * @throws IllegalStateException If the declaration ended.
     */
    public Alternatives description(String text)
    {
        checkOpen();
        if (text == null || text.isBlank())
        {
            throw new IllegalArgumentException(ERROR_INCOMPLETE + name);
        }
        description = text;
        return this;
    }

    /**
     * Adds an alternative.
     *
     * @param alternative The name of the alternative, unique in the group (never {@code null} or empty).
     * @param parameters The members, at least one, each a parameter of the schema of the group, in no other
     *            alternative of the schema.
     * @return This group.
     * @throws IllegalArgumentException If the name is {@code null}, empty or already given, there is no member, or a
     *             member is {@code null}, of another schema or already in an alternative.
     * @throws IllegalStateException If the declaration ended.
     */
    public Alternatives alternative(String alternative, Parameter<?>... parameters)
    {
        checkOpen();
        if (alternative == null || alternative.isEmpty() || indexOf(alternative) >= 0)
        {
            throw new IllegalArgumentException("Null, empty or repeated alternative of " + name + SEPARATOR
                                               + alternative);
        }
        if (parameters == null || parameters.length == 0)
        {
            throw new IllegalArgumentException("Alternative without member: " + alternative);
        }
        for (final Parameter<?> parameter : parameters)
        {
            if (!isFree(parameter))
            {
                throw new IllegalArgumentException(ERROR_MEMBER + nameOf(parameter));
            }
        }
        names.add(alternative);
        members.add(List.of(parameters));
        return this;
    }

    /**
     * Ends the declaration of a required group: an object without any alternative is refused when read.
     *
     * @return This group, added to its schema.
     * @throws IllegalArgumentException If a group of the same name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description or fewer than two alternatives, or
     *             the schema is closed.
     */
    public Alternatives required()
    {
        return declare(true);
    }

    /**
     * Ends the declaration of an optional group: an object may have no alternative, {@link #read(Configuration)} then
     * giving {@code -1}.
     *
     * @return This group, added to its schema.
     * @throws IllegalArgumentException If a group of the same name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, has no description or fewer than two alternatives, or
     *             the schema is closed.
     */
    public Alternatives optional()
    {
        return declare(false);
    }

    /**
     * Tells which alternative an object has. Marks nothing as read: the factory then reads the members of that
     * alternative through their parameters.
     *
     * @param configuration The configuration of the object holding the members (never {@code null}).
     * @return The index of the alternative present, in declaration order, in {@code [0, getCount())}; {@code -1} if
     *         none is present and the group is optional.
     * @throws IllegalArgumentException If the configuration is {@code null}.
     * @throws IllegalStateException If the declaration did not end.
     * @throws DefinitionException If members of two alternatives are present, located at the first member of the
     *             second one and naming it as the parameter, the message listing the members found, or none is present
     *             and the group is required, located at the object and naming the group as the parameter.
     */
    public int read(Configuration configuration)
    {
        if (configuration == null)
        {
            throw new IllegalArgumentException("Configuration must not be null");
        }
        if (!declared)
        {
            throw new IllegalStateException("Alternatives not declared: " + name);
        }
        final JsonObject object = configuration.getJson();
        final int count = names.size();
        int found = -1;
        for (int i = 0; i < count; i++)
        {
            final Parameter<?> present = getPresent(object, i);
            if (present != null && found >= 0)
            {
                throw configuration.createError(object.get(present.getName()),
                                                present.getName(),
                                                ERROR_CONFLICT + name + SEPARATOR + describePresent(object));
            }
            if (present != null)
            {
                found = i;
            }
        }
        if (found < 0 && required)
        {
            throw configuration.createError(object, name, ERROR_MISSING + name + SEPARATOR + describe());
        }
        return found;
    }

    /**
     * Returns the group name.
     *
     * @return The name, unique among the groups of its schema; it names the group in an editor and in the errors, not
     *         a member.
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the description.
     *
     * @return The short English description.
     */
    public String getDescription()
    {
        return description;
    }

    /**
     * Tells whether the group is required.
     *
     * @return {@code true} if an object without any alternative is refused, {@code false} if it may have none.
     */
    public boolean isRequired()
    {
        return required;
    }

    /**
     * Returns the number of alternatives.
     *
     * @return The number of alternatives, at least two once declared.
     */
    public int getCount()
    {
        return names.size();
    }

    /**
     * Returns the name of an alternative.
     *
     * @param index The index, in declaration order, in {@code [0, getCount())}.
     * @return The name of the alternative.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public String getAlternative(int index)
    {
        return names.get(index);
    }

    /**
     * Returns the members of an alternative.
     *
     * <p>
     * The members have different value types: the wildcard is the declared type of each, whose description needs no
     * type argument.
     * </p>
     *
     * @param index The index, in declaration order, in {@code [0, getCount())}.
     * @return The members, in declaration order, unmodifiable.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    @SuppressWarnings("java:S1452")
    public List<Parameter<?>> getMembers(int index)
    {
        return members.get(index);
    }

    /**
     * Tells whether a parameter is a member of an alternative of this group.
     *
     * @param parameter The parameter.
     * @return {@code true} if a member.
     */
    boolean contains(Parameter<?> parameter)
    {
        boolean contains = false;
        final int count = members.size();
        for (int i = 0; !contains && i < count; i++)
        {
            contains = members.get(i).contains(parameter);
        }
        return contains;
    }

    /**
     * Tells whether a parameter may be added to an alternative: declared in the schema, in no alternative yet.
     *
     * @param parameter The parameter, may be {@code null}.
     * @return {@code true} if it may be added.
     */
    private boolean isFree(Parameter<?> parameter)
    {
        return schema.contains(parameter) && !schema.isGrouped(parameter) && !contains(parameter);
    }

    /**
     * Ends the declaration.
     *
     * @param mandatory {@code true} for a required group.
     * @return This group, added to its schema.
     * @throws IllegalArgumentException If a group of the same name is already declared in the schema.
     * @throws IllegalStateException If the declaration ended, is incomplete, or the schema is closed.
     */
    private Alternatives declare(boolean mandatory)
    {
        checkOpen();
        if (description == null || names.size() < 2)
        {
            throw new IllegalStateException(ERROR_INCOMPLETE + name);
        }
        required = mandatory;
        schema.add(this);
        declared = true;
        return this;
    }

    /**
     * Returns the first member of an alternative present in an object.
     *
     * @param object The object.
     * @param index The index of the alternative.
     * @return The first member present, {@code null} if none.
     */
    private Parameter<?> getPresent(JsonObject object, int index)
    {
        final List<Parameter<?>> alternative = members.get(index);
        final int count = alternative.size();
        Parameter<?> present = null;
        for (int i = 0; present == null && i < count; i++)
        {
            if (object.has(alternative.get(i).getName()))
            {
                present = alternative.get(i);
            }
        }
        return present;
    }

    /**
     * Describes the members present in an object, of every alternative.
     *
     * @param object The object.
     * @return The names of the members present, in declaration order.
     */
    private String describePresent(JsonObject object)
    {
        final StringBuilder text = new StringBuilder();
        boolean first = true;
        for (final List<Parameter<?>> alternative : members)
        {
            for (final Parameter<?> member : alternative)
            {
                if (object.has(member.getName()))
                {
                    appendName(text, member.getName(), first);
                    first = false;
                }
            }
        }
        return text.toString();
    }

    /**
     * Describes the alternatives: each name with its members.
     *
     * @return The description, such as {@code circle (radius), box (width, height)}.
     */
    private String describe()
    {
        final StringBuilder text = new StringBuilder();
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            appendName(text, names.get(i), i == 0);
            text.append(MEMBERS_OPEN);
            final List<Parameter<?>> alternative = members.get(i);
            for (int j = 0; j < alternative.size(); j++)
            {
                appendName(text, alternative.get(j).getName(), j == 0);
            }
            text.append(MEMBERS_CLOSE);
        }
        return text.toString();
    }

    /**
     * Returns the index of an alternative.
     *
     * @param alternative The name of the alternative.
     * @return The index, {@code -1} if none has the name.
     */
    private int indexOf(String alternative)
    {
        int index = -1;
        final int count = names.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (names.get(i).equals(alternative))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks that the declaration did not end.
     *
     * @throws IllegalStateException If the declaration ended.
     */
    private void checkOpen()
    {
        if (declared)
        {
            throw new IllegalStateException(ERROR_DECLARED + name);
        }
    }
}
