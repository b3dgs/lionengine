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
package com.b3dgs.lionengine.editor.inspector;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * Builds the rows of a document from the schema of its format (ADR-0362): one row per parameter, its format and
 * version left out at the top of the file; the members of a parameter of a group of alternatives under one row of the
 * group, at the place of its first member; below a row, the rows of its members, items, elements, entries or form
 * (see {@link InspectorRow}).
 *
 * <p>
 * The elements of a list are those written; a list of fixed count of single values not written shows its items at
 * their defaults. The entries of a map are those written, its {@code comment} member left out when the map skips it.
 * A registered object, the value of an entry of a map keyed by registry ids, is read through the schema of the trait
 * of its key ({@link EditorRegistry#getTraits()}): a key the registry does not know, or a trait without schema, gives
 * a read-only row. The {@code basic} filter applies to the members of the object of the file and of each registered
 * object: a basic member with all its rows below, a map of registered objects always (its entries being filtered).
 * </p>
 */
final class RowBuilder
{
    /** Name of the text member that labels an element of a list of groups. */
    static final String NAME = "name";
    /** Step of a real without step and without both bounds (decision 6). */
    static final BigDecimal REAL_STEP = new BigDecimal("0.01");
    /** Number of steps of the range of a real with both bounds and without step. */
    private static final BigDecimal REAL_DIVISIONS = BigDecimal.valueOf(100L);
    /** Separator of the name of a list and the index of an element. */
    private static final String DOT = ".";

    /**
     * Tells whether a list of parameters holds a basic one.
     *
     * @param members The parameters.
     * @return {@code true} if one is basic.
     */
    static boolean hasBasic(List<Parameter<?>> members)
    {
        boolean basic = false;
        final int count = members.size();
        for (int i = 0; i < count && !basic; i++)
        {
            basic = members.get(i).isBasic();
        }
        return basic;
    }

    /**
     * Returns a number as a decimal.
     *
     * @param number The number, may be {@code null}.
     * @return The decimal, {@code null} for {@code null} or a real not finite.
     */
    static BigDecimal decimal(Number number)
    {
        final BigDecimal decimal;
        if (number instanceof Double || number instanceof Float)
        {
            final double real = number.doubleValue();
            decimal = Double.isFinite(real) ? BigDecimal.valueOf(real) : null;
        }
        else
        {
            decimal = number == null ? null : BigDecimal.valueOf(number.longValue());
        }
        return decimal;
    }

    /**
     * Returns the step of a number (decision 6).
     *
     * @param number The parameter of the number.
     * @return The declared step, else {@code 1} for an integer, else {@code 1/100} of the range of a real with both
     *         bounds, else {@value #REAL_STEP}.
     */
    static BigDecimal stepOf(Parameter<?> number)
    {
        final BigDecimal declared = decimal(number.getStep());
        final BigDecimal min = decimal(number.getMin());
        final BigDecimal max = decimal(number.getMax());
        final BigDecimal step;
        if (declared != null)
        {
            step = declared;
        }
        else if (number.getType() != Parameter.Type.REAL)
        {
            step = BigDecimal.ONE;
        }
        else if (min != null && max != null && min.compareTo(max) < 0)
        {
            step = max.subtract(min).divide(REAL_DIVISIONS);
        }
        else
        {
            step = REAL_STEP;
        }
        return step;
    }

    /**
     * Returns the form of a value of a union: the form of its JSON kind (ADR-0340).
     *
     * @param union The union.
     * @param value The value written, {@code null} if not written.
     * @return The index of the form, of the default when not written, {@code -1} if none.
     */
    static int formOf(Parameter<?> union, JsonValue value)
    {
        int form = -1;
        if (value == null)
        {
            form = union.getDefault() == null ? -1 : union.formOf(union.getDefault());
        }
        else
        {
            final List<Parameter<?>> forms = union.getForms();
            for (int i = 0; i < forms.size() && form < 0; i++)
            {
                if (accepts(forms.get(i).getType(), value.getKind()))
                {
                    form = i;
                }
            }
        }
        return form;
    }

    /**
     * Tells whether a type is written as a JSON value of a kind.
     *
     * @param type The type.
     * @param kind The kind of the JSON value.
     * @return {@code true} if a value of the type may be of that kind.
     */
    static boolean accepts(Parameter.Type type, JsonValue.Kind kind)
    {
        return switch (type)
        {
            case INTEGER, LONG -> kind == JsonValue.Kind.LONG;
            case REAL -> kind == JsonValue.Kind.LONG || kind == JsonValue.Kind.DOUBLE;
            case BOOLEAN -> kind == JsonValue.Kind.BOOLEAN;
            case TEXT, CHOICE, RESOURCE_KEY, REGISTRY_ID, COLOR -> kind == JsonValue.Kind.STRING;
            case OBJECT, MAP -> kind == JsonValue.Kind.OBJECT;
            case LIST -> kind == JsonValue.Kind.ARRAY;
            case RANGE -> accepts(Parameter.Type.REAL, kind) || kind == JsonValue.Kind.ARRAY;
            default -> true;
        };
    }

    /**
     * Tells whether a parameter is a registered object, read through the schema of its key.
     *
     * @param parameter The parameter.
     * @return {@code true} for an object without schema.
     */
    static boolean isRegistered(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.OBJECT && parameter.getSchema() == null;
    }

    /**
     * Tells whether a parameter is a group, an object with a schema.
     *
     * @param parameter The parameter.
     * @return {@code true} for an object with a schema.
     */
    static boolean isGroup(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.OBJECT && parameter.getSchema() != null;
    }

    /**
     * Returns the path of a member of an object.
     *
     * @param holder The place of the object, {@code null} for the object of the file.
     * @param member The parameter of the member.
     * @return The path.
     */
    static FieldPath member(FieldPath holder, Parameter<?> member)
    {
        return holder == null ? new FieldPath("", member) : holder.member(member);
    }

    /**
     * Returns the group of alternatives of a schema holding a parameter.
     *
     * @param schema The schema.
     * @param parameter The parameter.
     * @return The group, {@code null} if the parameter is in none.
     */
    static Alternatives alternativesOf(Schema schema, Parameter<?> parameter)
    {
        Alternatives found = null;
        for (int i = 0; i < schema.getAlternativesCount() && found == null; i++)
        {
            final Alternatives group = schema.getAlternatives(i);
            for (int j = 0; j < group.getCount() && found == null; j++)
            {
                found = contains(group.getMembers(j), parameter) ? group : null;
            }
        }
        return found;
    }

    /**
     * Tells whether a list holds a parameter.
     *
     * @param members The parameters.
     * @param parameter The parameter, compared by identity.
     * @return {@code true} if held.
     */
    static boolean contains(List<Parameter<?>> members, Parameter<?> parameter)
    {
        boolean contains = false;
        final int count = members.size();
        for (int i = 0; i < count && !contains; i++)
        {
            contains = members.get(i) == parameter;
        }
        return contains;
    }

    /**
     * Returns the schema of a trait.
     *
     * @param registry The registry of the traits.
     * @param id The registry id of the trait.
     * @return The schema, {@code null} if the registry does not know the id or the trait has none.
     */
    static Schema schemaOf(EditorRegistry registry, String id)
    {
        final List<String> ids = registry.getTraits().getIds();
        boolean known = false;
        for (int i = 0; i < ids.size() && !known; i++)
        {
            known = ids.get(i).equals(id);
        }
        return known ? registry.getTraits().getSchema(id) : null;
    }

    /**
     * Tells whether a parameter is a member of the header of a file.
     *
     * @param parameter The parameter.
     * @return {@code true} for {@code format} and {@code version}.
     */
    private static boolean isHeader(Parameter<?> parameter)
    {
        final String name = parameter.getName();
        return Configuration.FORMAT.equals(name) || Configuration.VERSION.equals(name);
    }

    /**
     * Tells whether a parameter is a map of registered objects, always shown by the {@code basic} filter.
     *
     * @param parameter The parameter.
     * @return {@code true} for a map whose values are registered objects.
     */
    private static boolean isRegisteredMap(Parameter<?> parameter)
    {
        return parameter.getType() == Parameter.Type.MAP && isRegistered(parameter.getElement());
    }

    /**
     * Tells whether the first member of a group of alternatives in a schema is a parameter.
     *
     * @param schema The schema.
     * @param group The group.
     * @param parameter The parameter.
     * @return {@code true} if no member of the group is declared before it.
     */
    private static boolean isFirst(Schema schema, Alternatives group, Parameter<?> parameter)
    {
        Parameter<?> first = null;
        for (int i = 0; i < schema.getCount() && first == null; i++)
        {
            final Parameter<?> member = schema.get(i);
            first = alternativesOf(schema, member) == group ? member : null;
        }
        return first == parameter;
    }

    /**
     * Returns the alternative of a group written in an object.
     *
     * @param group The group.
     * @param holder The place of the object, {@code null} for the object of the file.
     * @param root The root of the document.
     * @return The index of the first alternative with a member written, {@code -1} if none.
     */
    private static int writtenOf(Alternatives group, FieldPath holder, JsonObject root)
    {
        int written = -1;
        for (int i = 0; i < group.getCount() && written < 0; i++)
        {
            final List<Parameter<?>> members = group.getMembers(i);
            for (int j = 0; j < members.size() && written < 0; j++)
            {
                written = member(holder, members.get(j)).read(root) == null ? -1 : i;
            }
        }
        return written;
    }

    /**
     * Returns the kind of the row of a parameter.
     *
     * @param parameter The parameter.
     * @return The kind: the one of its type, {@link RowKind#GROUP} for an object with a schema,
     *         {@link RowKind#READ_ONLY} for a registered object outside a map.
     */
    private static RowKind kindOf(Parameter<?> parameter)
    {
        return switch (parameter.getType())
        {
            case OBJECT -> isGroup(parameter) ? RowKind.GROUP : RowKind.READ_ONLY;
            case final Parameter.Type type -> RowKind.valueOf(type.name());
        };
    }

    /**
     * Tells whether a group of alternatives has a basic member.
     *
     * @param group The group.
     * @return {@code true} if one member of one alternative is basic.
     */
    static boolean isBasic(Alternatives group)
    {
        boolean basic = false;
        for (int i = 0; i < group.getCount() && !basic; i++)
        {
            basic = hasBasic(group.getMembers(i));
        }
        return basic;
    }

    /**
     * Tells whether a type is a single value, without rows below it.
     *
     * @param type The type.
     * @return {@code true} for a number, a boolean, a text of any kind and a color.
     */
    private static boolean isSingle(Parameter.Type type)
    {
        return switch (type)
        {
            case OBJECT, LIST, MAP, RANGE, UNION, VALUE -> false;
            default -> true;
        };
    }

    /**
     * Returns the keys offered that a map does not write yet.
     *
     * @param keys The keys offered.
     * @param entries The entries written, {@code null} if none.
     * @return The keys not written, in their order; unmodifiable.
     */
    private static List<String> unwritten(List<String> keys, JsonObject entries)
    {
        final List<String> free = new ArrayList<>(keys.size());
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            final String key = keys.get(i);
            if (entries == null || !entries.has(key))
            {
                free.add(key);
            }
        }
        return Collections.unmodifiableList(free);
    }

    /** The registry of the traits and of the inspectors of the extensions. */
    private final EditorRegistry registry;
    /** The root of the document. */
    private final JsonObject root;
    /** Whether only the basic members are shown. */
    private final boolean basicOnly;

    /**
     * Creates a builder.
     *
     * @param registry The registry of the traits and of the inspectors of the extensions.
     * @param root The root of the document.
     * @param basicOnly {@code true} to show the basic members only.
     */
    RowBuilder(EditorRegistry registry, JsonObject root, boolean basicOnly)
    {
        this.registry = registry;
        this.root = root;
        this.basicOnly = basicOnly;
    }

    /**
     * Builds the rows of the file.
     *
     * @param schema The schema of its format, {@code null} if none.
     * @return The rows, in the order of the schema.
     */
    List<InspectorRow> build(Schema schema)
    {
        final List<InspectorRow> rows = new ArrayList<>();
        if (schema != null)
        {
            addMembers(new Holder(null, null, rows), schema, true);
        }
        return rows;
    }

    /**
     * Returns the row of a value and the rows below it.
     *
     * @param path The place of the value.
     * @param label The name of the row when the path has none.
     * @param parent The row above, {@code null} at the top.
     * @return The row.
     */
    InspectorRow row(FieldPath path, String label, InspectorRow parent)
    {
        final Parameter<?> parameter = path.getParameter();
        final String name = path.getName().isEmpty() ? label : path.getName();
        final String inspector = inspectorOf(parameter);
        final RowKind kind = inspector == null ? kindOf(parameter) : RowKind.CUSTOM;
        final InspectorRow row = new InspectorRow(kind, name, path, path.read(root), parent);
        row.setInspector(inspector);
        fill(row);
        return row;
    }

    /**
     * Returns the inspector an extension registers for a parameter.
     *
     * @param parameter The parameter.
     * @return The inspector of the schema of a group, else of its type, {@code null} if none.
     */
    private String inspectorOf(Parameter<?> parameter)
    {
        final String inspector = registry.getInspector(parameter.getSchema());
        return inspector == null ? registry.getInspector(parameter.getType()) : inspector;
    }

    /**
     * Fills a row with what its kind holds below it.
     *
     * @param row The row.
     */
    private void fill(InspectorRow row)
    {
        final Parameter<?> parameter = row.getParameter();
        switch (row.getKind())
        {
            case INTEGER, LONG, REAL -> row.setStep(stepOf(parameter));
            case CHOICE -> row.setChoices(parameter.getChoices());
            case RANGE -> addItems(row);
            case GROUP -> addMembers(new Holder(row.getPath(), row, null), parameter.getSchema(), false);
            case LIST -> addElements(row);
            case MAP -> addEntries(row);
            case UNION -> addForm(row);
            default ->
            {
                // A single value, a free value, a value of an extension or a read-only one: no row below.
            }
        }
    }

    /**
     * Adds the rows of the members of a schema.
     *
     * @param holder The object holding them.
     * @param schema The schema.
     * @param top {@code true} for the object of the file or of a registered object, which the filter applies to.
     */
    private void addMembers(Holder holder, Schema schema, boolean top)
    {
        final boolean file = holder.path == null && holder.parent == null;
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final Alternatives group = alternativesOf(schema, parameter);
            if (group != null)
            {
                addAlternatives(holder, schema, group, parameter, top);
            }
            else if (!(file && isHeader(parameter)) && isShown(parameter, top))
            {
                final InspectorRow row = row(member(holder.path, parameter), parameter.getName(), holder.parent);
                row.setMember();
                holder.add(row);
            }
        }
    }

    /**
     * Adds the row of a group of alternatives at the place of its first member.
     *
     * @param holder The object holding it.
     * @param schema The schema.
     * @param group The group.
     * @param parameter The parameter declared, a member of the group.
     * @param top {@code true} for the object of the file or of a registered object.
     */
    private void addAlternatives(Holder holder, Schema schema, Alternatives group, Parameter<?> parameter, boolean top)
    {
        final boolean shown = !top || !basicOnly || isBasic(group);
        if (shown && isFirst(schema, group, parameter))
        {
            final String pointer = holder.path == null ? "" : holder.path.getPointer();
            final InspectorRow row = new InspectorRow(group, pointer, holder.parent);
            row.setHolder(holder.path);
            final List<String> names = new ArrayList<>(group.getCount());
            for (int i = 0; i < group.getCount(); i++)
            {
                names.add(group.getAlternative(i));
            }
            row.setChoices(List.copyOf(names));
            final int written = writtenOf(group, holder.path, root);
            row.setForm(written);
            if (written >= 0)
            {
                for (final Parameter<?> member : group.getMembers(written))
                {
                    final InspectorRow child = row(member(holder.path, member), member.getName(), row);
                    child.setMember();
                    row.add(child);
                }
            }
            holder.add(row);
        }
    }

    /**
     * Tells whether a member is shown by the filter.
     *
     * @param parameter The member.
     * @param top {@code true} for a member of the object of the file or of a registered object.
     * @return {@code true} if shown.
     */
    private boolean isShown(Parameter<?> parameter, boolean top)
    {
        return !top || !basicOnly || parameter.isBasic() || isRegisteredMap(parameter);
    }

    /**
     * Adds the rows of the two items of a range.
     *
     * @param row The row of the range.
     */
    private void addItems(InspectorRow row)
    {
        row.setStep(stepOf(row.getParameter().getElement()));
        for (int i = 0; i < 2; i++)
        {
            final InspectorRow item = row(row.getPath().item(i), row.getName(), row);
            item.setIndex(i);
            row.add(item);
        }
    }

    /**
     * Adds the rows of the elements of a list.
     *
     * @param row The row of the list.
     */
    private void addElements(InspectorRow row)
    {
        final Parameter<?> list = row.getParameter();
        final Parameter<?> element = list.getElement();
        final JsonValue value = row.getValue();
        final int count;
        if (value != null && value.getKind() == JsonValue.Kind.ARRAY)
        {
            count = value.asArray().size();
        }
        else
        {
            final boolean single = isSingle(element.getType());
            count = value == null && single && list.getMinCount() == list.getMaxCount() ? list.getMinCount() : 0;
        }
        final boolean group = isGroup(element);
        for (int i = 0; i < count; i++)
        {
            final FieldPath path = group ? row.getPath().element(i) : row.getPath().item(i);
            final InspectorRow child = row(path, group ? labelOf(row, path, i) : row.getName() + DOT + i, row);
            child.setIndex(i);
            row.add(child);
        }
    }

    /**
     * Returns the name of an element of a list of groups.
     *
     * @param list The row of the list.
     * @param element The path of the element.
     * @param index The index of the element.
     * @return The text of its {@value #NAME} member when its schema has a text member of that name and the element
     *         holds it, otherwise {@code list.index}.
     */
    private String labelOf(InspectorRow list, FieldPath element, int index)
    {
        final Schema schema = element.getParameter().getSchema();
        String label = null;
        for (int i = 0; i < schema.getCount() && label == null; i++)
        {
            final Parameter<?> member = schema.get(i);
            if (NAME.equals(member.getName()) && member.getType() == Parameter.Type.TEXT)
            {
                final JsonValue value = element.member(member).read(root);
                label = value != null && value.getKind() == JsonValue.Kind.STRING ? value.asString() : null;
            }
        }
        return label == null ? list.getName() + DOT + index : label;
    }

    /**
     * Adds the rows of the entries of a map, and the keys offered for a new entry.
     *
     * @param row The row of the map.
     */
    private void addEntries(InspectorRow row)
    {
        final Parameter<?> map = row.getParameter();
        final boolean registered = isRegistered(map.getElement());
        final List<String> keys = keysOf(map);
        row.setChoices(keys);
        final JsonValue value = row.getValue();
        final JsonObject entries = value != null && value.getKind() == JsonValue.Kind.OBJECT ? value.asObject() : null;
        for (int i = 0; entries != null && i < entries.size(); i++)
        {
            final String name = entries.getKey(i);
            if (!(map.isCommentSkipped() && Configuration.COMMENT.equals(name)))
            {
                final FieldPath path = row.getPath().entry(name);
                final InspectorRow entry = registered ? registered(path, name, row) : row(path, name, row);
                entry.setKey(name);
                row.add(entry);
            }
        }
        row.setKeyChoices(unwritten(keys, entries));
    }

    /**
     * Returns the keys offered for a new entry of a map.
     *
     * @param map The map.
     * @return The choices of its key, or the trait ids of the registry for a map of registered objects keyed by
     *         registry ids, empty otherwise.
     */
    private List<String> keysOf(Parameter<?> map)
    {
        final Parameter<String> key = map.getKey();
        final List<String> keys;
        if (key.getType() == Parameter.Type.CHOICE)
        {
            keys = key.getChoices();
        }
        else if (isRegistered(map.getElement()) && key.getType() == Parameter.Type.REGISTRY_ID)
        {
            keys = List.copyOf(registry.getTraits().getIds());
        }
        else
        {
            keys = List.of();
        }
        return keys;
    }

    /**
     * Returns the row of a registered object, the value of an entry of a map keyed by registry ids.
     *
     * @param path The place of the value.
     * @param key The key of the entry, the registry id of its trait.
     * @param parent The row of the map.
     * @return The row: its members by the schema of the trait; of an extension when it registers an inspector for
     *         that schema; read-only when the trait is unknown or has no schema.
     */
    private InspectorRow registered(FieldPath path, String key, InspectorRow parent)
    {
        final Schema schema = schemaOf(registry, key);
        final String inspector = registry.getInspector(schema);
        final RowKind kind;
        if (schema == null)
        {
            kind = RowKind.READ_ONLY;
        }
        else
        {
            kind = inspector == null ? RowKind.REGISTERED : RowKind.CUSTOM;
        }
        final InspectorRow row = new InspectorRow(kind, key, path, path.read(root), parent);
        row.setInspector(inspector);
        if (kind == RowKind.REGISTERED)
        {
            addMembers(new Holder(path, row, null), schema, true);
        }
        return row;
    }

    /**
     * Adds the row of the value of a union in the form written, and the names of its forms.
     *
     * @param row The row of the union.
     */
    private void addForm(InspectorRow row)
    {
        final List<Parameter<?>> forms = row.getParameter().getForms();
        final List<String> names = new ArrayList<>(forms.size());
        for (int i = 0; i < forms.size(); i++)
        {
            names.add(forms.get(i).getType().name());
        }
        row.setChoices(List.copyOf(names));
        final int form = formOf(row.getParameter(), row.getValue());
        row.setForm(form);
        if (form >= 0)
        {
            row.add(row(row.getPath().form(form), row.getName(), row));
        }
    }

    /**
     * The object whose members are added: its place, and the row or the list receiving the rows.
     */
    private static final class Holder
    {
        /** The place of the object, {@code null} for the object of the file. */
        private final FieldPath path;
        /** The row receiving the rows, {@code null} at the top. */
        private final InspectorRow parent;
        /** The list receiving the rows at the top, {@code null} below a row. */
        private final List<InspectorRow> top;

        /**
         * Creates the holder.
         *
         * @param path The place of the object, {@code null} for the object of the file.
         * @param parent The row receiving the rows, {@code null} at the top.
         * @param top The list receiving the rows at the top, {@code null} below a row.
         */
        Holder(FieldPath path, InspectorRow parent, List<InspectorRow> top)
        {
            this.path = path;
            this.parent = parent;
            this.top = top;
        }

        /**
         * Adds a row.
         *
         * @param row The row.
         */
        void add(InspectorRow row)
        {
            if (parent == null)
            {
                top.add(row);
            }
            else
            {
                parent.add(row);
            }
        }
    }
}
