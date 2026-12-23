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

import java.util.ArrayList;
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
    /** Separator of the name of a list and the index of an element. */
    private static final String DOT = ".";

    /** The registry of the traits and of the inspectors of the extensions. */
    private final EditorRegistry registry;
    /** The root of the document. */
    private final JsonObject root;
    /** Whether only the basic members are shown. */
    private final boolean basicOnly;
    /** What the root is made of, {@code null} if everything in it is written. */
    private final Written over;

    /**
     * Creates the builder of a document.
     *
     * @param registry The registry of the traits and of the inspectors of the extensions.
     * @param root The root of the document.
     * @param basicOnly {@code true} to show the basic members only.
     */
    RowBuilder(EditorRegistry registry, JsonObject root, boolean basicOnly)
    {
        this(registry, root, basicOnly, null);
    }

    /**
     * Creates the builder of values written over others.
     *
     * @param registry The registry of the traits and of the inspectors of the extensions.
     * @param root The values merged.
     * @param basicOnly {@code true} to show the basic members only.
     * @param over What the root is made of, {@code null} if everything in it is written.
     */
    RowBuilder(EditorRegistry registry, JsonObject root, boolean basicOnly, Written over)
    {
        this.registry = registry;
        this.root = root;
        this.basicOnly = basicOnly;
        this.over = over;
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
     * Builds the rows of the members of an object of the root.
     *
     * @param path The place of the object.
     * @param schema Its schema, {@code null} if none.
     * @return The rows, in the order of the schema.
     */
    List<InspectorRow> build(FieldPath path, Schema schema)
    {
        final List<InspectorRow> rows = new ArrayList<>();
        if (schema != null)
        {
            addMembers(new Holder(path, null, rows), schema, true);
        }
        return rows;
    }

    /**
     * Builds the rows of the registered objects of a map of the root, without the row of the map: the entries are
     * neither added nor removed.
     *
     * @param map The place of the map.
     * @return The rows, in the order written.
     */
    List<InspectorRow> buildEntries(FieldPath map)
    {
        final List<InspectorRow> rows = new ArrayList<>();
        final JsonObject entries = map.read(root).asObject();
        for (int i = 0; i < entries.size(); i++)
        {
            final String id = entries.getKey(i);
            rows.add(registered(map.entry(id), id, null));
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
        final RowKind kind = inspector == null ? SchemaQueries.kindOf(parameter) : RowKind.CUSTOM;
        final InspectorRow row = new InspectorRow(kind, name, path, path.read(root), parent);
        row.setInspector(inspector);
        mark(row);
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
            case INTEGER, LONG, REAL -> row.setStep(SchemaQueries.stepOf(parameter));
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
            final Alternatives group = SchemaQueries.alternativesOf(schema, parameter);
            if (group != null)
            {
                addAlternatives(holder, schema, group, parameter, top);
            }
            else if (!(file && SchemaQueries.isHeader(parameter)) && isShown(parameter, top))
            {
                final FieldPath path = SchemaQueries.member(holder.path, parameter);
                final InspectorRow row = row(path, parameter.getName(), holder.parent);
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
        final boolean shown = !top || !basicOnly || SchemaQueries.isBasic(group);
        if (shown && SchemaQueries.isFirst(schema, group, parameter))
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
            final int written = SchemaQueries.writtenOf(group, holder.path, root);
            row.setForm(written);
            if (written >= 0)
            {
                for (final Parameter<?> member : group.getMembers(written))
                {
                    final InspectorRow child = row(SchemaQueries.member(holder.path, member), member.getName(), row);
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
        return !top || !basicOnly || parameter.isBasic() || SchemaQueries.isRegisteredMap(parameter);
    }

    /**
     * Adds the rows of the two items of a range.
     *
     * @param row The row of the range.
     */
    private void addItems(InspectorRow row)
    {
        row.setStep(SchemaQueries.stepOf(row.getParameter().getElement()));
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
            final boolean single = SchemaQueries.isSingle(element.getType());
            count = value == null && single && list.getMinCount() == list.getMaxCount() ? list.getMinCount() : 0;
        }
        final boolean group = SchemaQueries.isGroup(element);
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
        final boolean registered = SchemaQueries.isRegistered(map.getElement());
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
        row.setKeyChoices(SchemaQueries.unwritten(keys, entries));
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
        else if (SchemaQueries.isRegistered(map.getElement()) && key.getType() == Parameter.Type.REGISTRY_ID)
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
     * Tells a row whether its value is written, or is the one of the definition below.
     *
     * @param row The row.
     */
    private void mark(InspectorRow row)
    {
        if (over != null)
        {
            row.setWritten(row.getPath().read(over.written()) != null, row.getPath().read(over.defined()) != null);
        }
    }

    /**
     * Returns the row of a registered object, the value of an entry of a map keyed by registry ids.
     *
     * @param path The place of the value.
     * @param key The key of the entry, the registry id of its trait.
     * @param parent The row of the map, {@code null} at the top.
     * @return The row: its members by the schema of the trait; of an extension when it registers an inspector for
     *         that schema; read-only when the trait is unknown or has no schema.
     */
    private InspectorRow registered(FieldPath path, String key, InspectorRow parent)
    {
        final Schema schema = SchemaQueries.schemaOf(registry, key);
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
        mark(row);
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
        final int form = SchemaQueries.formOf(row.getParameter(), row.getValue());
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

    /**
     * What the values of a root come from: those written in a placed object, over those of its definition.
     *
     * @param written The values written, in a root of the same shape.
     * @param defined The values of the definition, in a root of the same shape.
     */
    record Written(JsonObject written, JsonObject defined)
    {
        // Data only.
    }
}
