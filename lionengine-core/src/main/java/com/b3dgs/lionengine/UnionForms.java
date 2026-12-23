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
import java.util.Map;

/**
 * The forms of a union parameter ({@link Parameter.Type#UNION}, ADR-0340): each form is a parameter of another type,
 * told apart from the others by the JSON kind of the value (a number, a string, a boolean, an object, an array), so
 * that a value has one form at most. Declared and checked once, at startup; read when a definition is read.
 */
final class UnionForms
{
    /** Error start: a union whose forms are missing, too few, {@code null}, of another name or members. */
    static final String ERROR_FORMS = "A union has two forms at least, of its name, ended by form(): ";
    /** Error start: a form that cannot be one (a union, a registered object). */
    static final String ERROR_FORM = "Invalid form of a union: ";
    /** Error start: two forms of the same JSON kind, or read as the same Java type. */
    static final String ERROR_KIND = "Two forms of the same JSON kind or value type: ";

    /** Kind bit of a JSON number. */
    private static final int NUMBER = 1;
    /** Kind bit of a JSON string. */
    private static final int STRING = 2;
    /** Kind bit of a JSON boolean. */
    private static final int BOOLEAN = 4;
    /** Kind bit of a JSON object. */
    private static final int OBJECT = 8;
    /** Kind bit of a JSON array. */
    private static final int ARRAY = 16;
    /** Description of a JSON string in an error. */
    private static final String A_STRING = "a string";
    /** Description of a JSON boolean in an error. */
    private static final String A_BOOLEAN = "a boolean";
    /** Description of a JSON object in an error. */
    private static final String AN_OBJECT = "an object";
    /** Description of a JSON array in an error. */
    private static final String AN_ARRAY = "an array";
    /** Separator of the kinds of the forms in an error. */
    private static final String OR = " or ";
    /** Separator of the parts of an error. */
    private static final String SEPARATOR = ": ";

    /**
     * Checks the forms of a union at its declaration.
     *
     * @param schema The schema declaring the union.
     * @param name The name of the union.
     * @param forms The forms.
     * @return The forms, immutable, in declaration order.
     * @throws IllegalArgumentException If there are fewer than two forms, a form is {@code null}, of another name, a
     *             member of the schema, a union, a registered object or a free value, or two forms are of the same JSON
     *             kind or read as the same Java type.
     */
    static List<Parameter<?>> check(Schema schema, String name, Parameter<?>... forms)
    {
        if (forms == null || forms.length < 2)
        {
            throw new IllegalArgumentException(ERROR_FORMS + name);
        }
        int kinds = 0;
        final List<Class<?>> classes = new ArrayList<>(forms.length);
        for (final Parameter<?> form : forms)
        {
            if (form == null || !name.equals(form.getName()) || schema.contains(form))
            {
                throw new IllegalArgumentException(ERROR_FORMS + name);
            }
            final int formKinds = kindsOf(form);
            if (formKinds == 0)
            {
                throw new IllegalArgumentException(ERROR_FORM + name + SEPARATOR + form.getType());
            }
            final Class<?> values = valueClass(form.getType());
            if ((kinds & formKinds) != 0 || classes.contains(values))
            {
                throw new IllegalArgumentException(ERROR_KIND + name + SEPARATOR + form.getType());
            }
            kinds |= formKinds;
            classes.add(values);
        }
        return List.of(forms);
    }

    /**
     * Reads a value of a union: the value of the form of its JSON kind.
     *
     * @param forms The forms of the union.
     * @param configuration The configuration of the object holding the value.
     * @param value The value.
     * @param member The name the errors give: the parameter name, or the key of an entry of a map.
     * @return The value read by its form.
     * @throws DefinitionException If the value is of no form, or invalid for its form.
     */
    static Object read(List<Parameter<?>> forms, Configuration configuration, JsonValue value, String member)
    {
        final int index = find(forms, value);
        if (index < 0)
        {
            throw configuration.createError(value, member, value.typeMessage(describe(forms)));
        }
        return forms.get(index).convert(configuration, value, member);
    }

    /**
     * Returns the form of a JSON value.
     *
     * @param forms The forms of the union.
     * @param value The value.
     * @return The index of the form of its JSON kind, {@code -1} if none.
     */
    static int find(List<Parameter<?>> forms, JsonValue value)
    {
        final int kind = kindOf(value.getKind());
        int index = -1;
        final int count = forms.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if ((kindsOf(forms.get(i)) & kind) != 0)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the form of a value read through a union.
     *
     * @param forms The forms of the union.
     * @param value The value, may be {@code null}.
     * @return The index of the form whose value type the value has, {@code -1} if none or {@code null}.
     */
    static int formOf(List<Parameter<?>> forms, Object value)
    {
        int index = -1;
        final int count = forms.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (valueClass(forms.get(i).getType()).isInstance(value))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Describes the JSON kinds of the forms, for an error.
     *
     * @param forms The forms.
     * @return The kinds, such as {@code a number or a string}, in the order of the forms.
     */
    private static String describe(List<Parameter<?>> forms)
    {
        final List<String> kinds = new ArrayList<>();
        final int count = forms.size();
        for (int i = 0; i < count; i++)
        {
            final int formKinds = kindsOf(forms.get(i));
            addKind(kinds, formKinds, NUMBER, JsonValue.NUMBER);
            addKind(kinds, formKinds, STRING, A_STRING);
            addKind(kinds, formKinds, BOOLEAN, A_BOOLEAN);
            addKind(kinds, formKinds, OBJECT, AN_OBJECT);
            addKind(kinds, formKinds, ARRAY, AN_ARRAY);
        }
        return String.join(OR, kinds);
    }

    /**
     * Adds the description of a kind to a list if a set of kinds has it.
     *
     * @param kinds The descriptions.
     * @param formKinds The kinds of a form.
     * @param kind The kind bit.
     * @param description The description of the kind.
     */
    private static void addKind(List<String> kinds, int formKinds, int kind, String description)
    {
        if ((formKinds & kind) != 0)
        {
            kinds.add(description);
        }
    }

    /**
     * Returns the kind bit of a JSON value kind.
     *
     * @param kind The kind.
     * @return The kind bit, {@code 0} for {@code null}.
     */
    private static int kindOf(JsonValue.Kind kind)
    {
        final int bit;
        switch (kind)
        {
            case LONG, DOUBLE -> bit = NUMBER;
            case STRING -> bit = STRING;
            case BOOLEAN -> bit = BOOLEAN;
            case OBJECT -> bit = OBJECT;
            case ARRAY -> bit = ARRAY;
            default -> bit = 0;
        }
        return bit;
    }

    /**
     * Returns the JSON kinds a form accepts.
     *
     * @param form The form.
     * @return The kind bits, {@code 0} for a parameter that cannot be a form: a union, a registered object or a free
     *         value, which has every kind (ADR-0346).
     */
    private static int kindsOf(Parameter<?> form)
    {
        final int kinds;
        switch (form.getType())
        {
            case INTEGER, LONG, REAL -> kinds = NUMBER;
            case BOOLEAN -> kinds = BOOLEAN;
            case TEXT, CHOICE, RESOURCE_KEY, REGISTRY_ID, COLOR -> kinds = STRING;
            case OBJECT -> kinds = form.isRegistered() ? 0 : OBJECT;
            case MAP -> kinds = OBJECT;
            case LIST -> kinds = ARRAY;
            case RANGE -> kinds = NUMBER | ARRAY;
            default -> kinds = 0;
        }
        return kinds;
    }

    /**
     * Returns the Java type of the values read through a type.
     *
     * <p>
     * Each type gives the class of its own values: the wildcard is the class of any of them.
     * </p>
     *
     * @param type The type.
     * @return The class of its values.
     */
    @SuppressWarnings("java:S1452")
    static Class<?> valueClass(Parameter.Type type)
    {
        final Class<?> result;
        switch (type)
        {
            case INTEGER, COLOR -> result = Integer.class;
            case LONG -> result = Long.class;
            case REAL -> result = Double.class;
            case BOOLEAN -> result = Boolean.class;
            case OBJECT -> result = Configuration.class;
            case LIST, RANGE -> result = List.class;
            case MAP -> result = Map.class;
            case UNION -> result = Object.class;
            case VALUE -> result = JsonValue.class;
            default -> result = String.class;
        }
        return result;
    }

    /**
     * Private constructor.
     */
    private UnionForms()
    {
        throw new UnsupportedOperationException();
    }
}
