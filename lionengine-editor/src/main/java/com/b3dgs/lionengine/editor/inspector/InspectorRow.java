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
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.edit.FieldPath;

/**
 * One row of the inspector model (desktop-editor.md, "The model", ADR-0362): a value of the document, its kind, its
 * place ({@link FieldPath}) and what its parameter declares, read at the revision of the model.
 *
 * <p>
 * A row is a member of the object of the file, of a group, of a registered object (a trait) or of an element of a
 * list of groups; an item of a range or a list; an entry of a map; the value of a union in the form written; or a
 * group of alternatives, which has no parameter of its own. {@link #getRows()} gives the rows below it: the members of
 * a group or a registered object, the two items of a range, the elements of a list, the entries of a map, the form
 * written of a union, the members of the alternative written. Its name is the name of its field ({@code speed.min},
 * {@code scale.near}), the key of an entry, or the label of an element of a list of groups (the text of its
 * {@code name} member, else {@code list.index}); it labels the groups the model posts for it.
 * </p>
 *
 * <p>
 * A member not written has no value ({@link #isDefault()}): the component shows its default ({@link #getDefault()}),
 * marked as a default. The bounds, the unit and the step are those of the number, or of the element of a range; the
 * step is the declared step, else {@code 1} for an integer, else {@code 1/100} of the range of a real with both bounds,
 * else {@code 0.01} (decision 6). The hints {@link #getNotBelow()} and {@link #getSameCount()} name the other member
 * of a check across members, which the editor never checks itself: the document refuses the group.
 * </p>
 *
 * <p>
 * Immutable once the model has built it; a new revision of the document gives new rows. Swing event thread, as the
 * model.
 * </p>
 *
 * @since 11.0.0
 */
public final class InspectorRow
{
    /** The kind. */
    private final RowKind kind;
    /** The name. */
    private final String name;
    /** The place of the value, {@code null} for a group of alternatives. */
    private final FieldPath path;
    /** The pointer of the value, or of the object holding a group of alternatives. */
    private final String pointer;
    /** The parameter, {@code null} for a group of alternatives. */
    private final Parameter<?> parameter;
    /** The group of alternatives, {@code null} for another row. */
    private final Alternatives alternatives;
    /** The value written, {@code null} if not written. */
    private final JsonValue value;
    /** The row above, {@code null} at the top. */
    private final InspectorRow parent;
    /** The rows below. */
    private final List<InspectorRow> rowList = new ArrayList<>();
    /** The view of the rows below. */
    private final List<InspectorRow> rows = Collections.unmodifiableList(rowList);
    /** The values offered: of a choice, of the alternatives, of the forms, of the keys of a map. */
    private List<String> choices = List.of();
    /** The keys a new entry of a map may take. */
    private List<String> keyChoices = List.of();
    /** The form or the alternative written, {@code -1} if none. */
    private int form = -1;
    /** The key of an entry of a map, {@code null} for another row. */
    private String key;
    /** The index of an element of a list or an item of a range, {@code -1} for another row. */
    private int index = -1;
    /** Whether the row is a member of an object, which a reset removes. */
    private boolean member;
    /** {@code true} for a value of the definition of an object, not written in the object. */
    private boolean inherited;
    /** {@code true} if the definition of an object gives a value. */
    private boolean defined;
    /** The name of the inspector of an extension, {@code null} if generated. */
    private String inspector;
    /** The step of a number, {@code null} for another kind. */
    private BigDecimal step;
    /** The place of the object holding a group of alternatives, {@code null} for the object of the file. */
    private FieldPath holder;

    /**
     * Creates the row of a value.
     *
     * @param kind The kind.
     * @param name The name.
     * @param path The place of the value.
     * @param value The value written, {@code null} if not written.
     * @param parent The row above, {@code null} at the top.
     */
    InspectorRow(RowKind kind, String name, FieldPath path, JsonValue value, InspectorRow parent)
    {
        this.kind = kind;
        this.name = name;
        this.path = path;
        this.value = value;
        this.parent = parent;
        pointer = path.getPointer();
        parameter = path.getParameter();
        alternatives = null;
    }

    /**
     * Creates the row of a group of alternatives.
     *
     * @param alternatives The group.
     * @param pointer The pointer of the object holding it.
     * @param parent The row above, {@code null} at the top.
     */
    InspectorRow(Alternatives alternatives, String pointer, InspectorRow parent)
    {
        kind = RowKind.ALTERNATIVES;
        name = alternatives.getName();
        path = null;
        value = null;
        parameter = null;
        this.alternatives = alternatives;
        this.pointer = pointer;
        this.parent = parent;
    }

    /**
     * Returns the kind.
     *
     * @return The kind, which tells the component.
     * @since 11.0.0
     */
    public RowKind getKind()
    {
        return kind;
    }

    /**
     * Returns the name.
     *
     * @return The name of the field, the key of an entry or the label of an element of a list of groups.
     * @since 11.0.0
     */
    public String getName()
    {
        return name;
    }

    /**
     * Returns the place of the value.
     *
     * @return The rule of the field, {@code null} for a group of alternatives.
     * @since 11.0.0
     */
    public FieldPath getPath()
    {
        return path;
    }

    /**
     * Returns the pointer of the value.
     *
     * @return The pointer, its tokens escaped; for a group of alternatives, the pointer of the object holding it.
     * @since 11.0.0
     */
    public String getPointer()
    {
        return pointer;
    }

    /**
     * Returns the parameter of the value.
     *
     * <p>
     * The parameters of the rows have different value types: the wildcard is the declared type of each.
     * </p>
     *
     * @return The parameter: a member, the element of a range or a list, the value of a map, a form of a union;
     *         {@code null} for a group of alternatives.
     * @since 11.0.0
     */
    @SuppressWarnings("java:S1452")
    public Parameter<?> getParameter()
    {
        return parameter;
    }

    /**
     * Returns the group of alternatives.
     *
     * @return The group, {@code null} for another kind.
     * @since 11.0.0
     */
    public Alternatives getAlternatives()
    {
        return alternatives;
    }

    /**
     * Returns the value written in the document at the revision of the model.
     *
     * @return The value, the number of a range written as one number for both its items, {@code null} if not written.
     * @since 11.0.0
     */
    public JsonValue getValue()
    {
        return value;
    }

    /**
     * Tells whether the value is not written, its default applying; for the values of an object placed in a level, the
     * value of its definition, which {@link #getValue()} then gives.
     *
     * @return {@code true} if not written.
     * @since 11.0.0
     */
    public boolean isDefault()
    {
        return value == null || inherited;
    }

    /**
     * Returns the default of the value.
     *
     * @return The default of the member, or the item of the default of its range or list, {@code null} if none.
     * @since 11.0.0
     */
    public Object getDefault()
    {
        return path == null ? null : path.getDefault();
    }

    /**
     * Returns the unit of a number.
     *
     * @return The unit, never converted; of the element for a range; {@link Unit#NONE} without one.
     * @since 11.0.0
     */
    public Unit getUnit()
    {
        return parameter == null ? Unit.NONE : number().getUnit();
    }

    /**
     * Returns the inclusive minimum of a number.
     *
     * @return The minimum, of the element for a range, {@code null} if none.
     * @since 11.0.0
     */
    public Number getMin()
    {
        return parameter == null ? null : number().getMin();
    }

    /**
     * Returns the inclusive maximum of a number.
     *
     * @return The maximum, of the element for a range, {@code null} if none.
     * @since 11.0.0
     */
    public Number getMax()
    {
        return parameter == null ? null : number().getMax();
    }

    /**
     * Returns the step of a number (decision 6): the declared step, else {@code 1} for an integer, else {@code 1/100}
     * of the range of a real with both bounds, else {@code 0.01}. A real posted is rounded to its decimals.
     *
     * @return The step, positive; {@code null} for a row that is not a number or a range.
     * @since 11.0.0
     */
    public BigDecimal getStep()
    {
        return step;
    }

    /**
     * Returns the description, the tooltip of the row.
     *
     * @return The description of the parameter or the group, else of the row above; empty if none.
     * @since 11.0.0
     */
    public String getDescription()
    {
        final String own = alternatives == null ? parameter.getDescription() : alternatives.getDescription();
        return own.isEmpty() && parent != null ? parent.getDescription() : own;
    }

    /**
     * Tells whether the row is basic: shown by the {@code basic} filter.
     *
     * @return {@code true} for a basic parameter, or a group of alternatives with a basic member.
     * @since 11.0.0
     */
    public boolean isBasic()
    {
        final boolean basic;
        if (alternatives == null)
        {
            basic = parameter.isBasic();
        }
        else
        {
            basic = SchemaQueries.isBasic(alternatives);
        }
        return basic;
    }

    /**
     * Tells whether the value is required.
     *
     * @return {@code true} for a required parameter or group of alternatives, an element, an item or an entry.
     * @since 11.0.0
     */
    public boolean isRequired()
    {
        return alternatives == null ? parameter.isRequired() : alternatives.isRequired();
    }

    /**
     * Returns the values offered.
     *
     * @return The values of a choice, the names of the alternatives, the type names of the forms of a union, the keys
     *         offered for a new entry of a map (its choices, or the trait ids of the registry for a map of registered
     *         objects keyed by registry ids); empty otherwise; unmodifiable.
     * @since 11.0.0
     */
    public List<String> getChoices()
    {
        return choices;
    }

    /**
     * Returns the keys a new entry of a map may still take (object-editors.md, "Trait ids", ADR-0370): the keys
     * offered ({@link #getChoices()}) that the map does not write yet, so for the {@code traits} of an object
     * definition the trait ids of {@link com.b3dgs.lionengine.editor.EditorRegistry#getTraits()} not in the file.
     *
     * @return The keys, in the order of {@link #getChoices()}; empty for a map whose keys are typed (no key offered),
     *         for a map that writes every key offered, and for another kind; unmodifiable.
     * @since 11.0.0
     */
    public List<String> getKeyChoices()
    {
        return keyChoices;
    }

    /**
     * Returns the form of a union or the alternative of a group written.
     *
     * @return The index of the form or of the alternative written (of the default of a union not written),
     *         {@code -1} if none or for another kind.
     * @since 11.0.0
     */
    public int getForm()
    {
        return form;
    }

    /**
     * Returns the name of the member this number is no less than (ADR-0339), a hint never checked by the editor.
     *
     * @return The name of the other member, {@code null} if none.
     * @since 11.0.0
     */
    public String getNotBelow()
    {
        return parameter == null || parameter.getNotBelow() == null ? null : parameter.getNotBelow().getName();
    }

    /**
     * Returns the name of the list this list has as many elements as (ADR-0339), a hint never checked by the editor.
     *
     * @return The name of the other list, {@code null} if none.
     * @since 11.0.0
     */
    public String getSameCount()
    {
        return parameter == null || parameter.getSameCount() == null ? null : parameter.getSameCount().getName();
    }

    /**
     * Returns the rows below this one.
     *
     * @return The rows, in the order of the schema or of the document; unmodifiable.
     * @since 11.0.0
     */
    public List<InspectorRow> getRows()
    {
        return rows;
    }

    /**
     * Returns the inspector of an extension that shows the row.
     *
     * @return The name the extension registered, for a row of kind {@link RowKind#CUSTOM}; {@code null} otherwise.
     * @since 11.0.0
     */
    public String getInspector()
    {
        return inspector;
    }

    /**
     * Returns the key of an entry of a map.
     *
     * @return The key, {@code null} for another row.
     * @since 11.0.0
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the index of an element of a list or an item of a range.
     *
     * @return The index, {@code -1} for another row.
     * @since 11.0.0
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Returns the row above.
     *
     * @return The row, {@code null} at the top.
     * @since 11.0.0
     */
    public InspectorRow getParent()
    {
        return parent;
    }

    /**
     * Tells whether an element can be added to a list, or an entry to a map.
     *
     * @return {@code true} for a list below its maximum count, or a map whose keys are typed or that may still take a
     *         key offered ({@link #getKeyChoices()}).
     * @since 11.0.0
     */
    public boolean canAdd()
    {
        final boolean map = kind == RowKind.MAP && (choices.isEmpty() || !keyChoices.isEmpty());
        return map || kind == RowKind.LIST && rows.size() < parameter.getMaxCount();
    }

    /**
     * Tells whether an element can be removed from a list, or an entry from a map.
     *
     * @return {@code true} for a list above its minimum count, or a map with an entry.
     * @since 11.0.0
     */
    public boolean canRemove()
    {
        final boolean list = kind == RowKind.LIST && rows.size() > parameter.getMinCount();
        return list || kind == RowKind.MAP && !rows.isEmpty();
    }

    /**
     * Tells whether the value can be reset: an optional member written, which a reset removes; for the values of an
     * object placed in a level, a member its definition gives too, required or not.
     *
     * @return {@code true} if a reset removes it.
     * @since 11.0.0
     */
    public boolean canReset()
    {
        final boolean written = value != null && !inherited;
        return member && written && (defined || !parameter.isRequired());
    }

    /**
     * Returns the parameter of the number of the row.
     *
     * @return The element of a range, the parameter otherwise.
     */
    private Parameter<?> number()
    {
        return parameter.getType() == Parameter.Type.RANGE ? parameter.getElement() : parameter;
    }

    /**
     * Adds a row below.
     *
     * @param row The row.
     */
    void add(InspectorRow row)
    {
        rowList.add(row);
    }

    /**
     * Sets the values offered.
     *
     * @param choices The values, unmodifiable.
     */
    void setChoices(List<String> choices)
    {
        this.choices = choices;
    }

    /**
     * Sets the keys a new entry of a map may still take.
     *
     * @param keyChoices The keys, unmodifiable.
     */
    void setKeyChoices(List<String> keyChoices)
    {
        this.keyChoices = keyChoices;
    }

    /**
     * Sets the form or the alternative written.
     *
     * @param form The index, {@code -1} if none.
     */
    void setForm(int form)
    {
        this.form = form;
    }

    /**
     * Sets the key of an entry.
     *
     * @param key The key.
     */
    void setKey(String key)
    {
        this.key = key;
    }

    /**
     * Sets the index of an element or an item.
     *
     * @param index The index.
     */
    void setIndex(int index)
    {
        this.index = index;
    }

    /**
     * Marks the row as a member of an object.
     */
    void setMember()
    {
        member = true;
    }

    /**
     * Sets where the value of an object placed in a level comes from.
     *
     * @param written {@code true} if the object writes it.
     * @param given {@code true} if its definition gives one.
     */
    void setWritten(boolean written, boolean given)
    {
        inherited = !written;
        defined = given;
    }

    /**
     * Sets the inspector of an extension.
     *
     * @param inspector The name.
     */
    void setInspector(String inspector)
    {
        this.inspector = inspector;
    }

    /**
     * Returns the place of the object holding a group of alternatives.
     *
     * @return The place, {@code null} for the object of the file or for another row.
     */
    FieldPath getHolder()
    {
        return holder;
    }

    /**
     * Sets the place of the object holding a group of alternatives.
     *
     * @param holder The place, {@code null} for the object of the file.
     */
    void setHolder(FieldPath holder)
    {
        this.holder = holder;
    }

    /**
     * Sets the step of a number.
     *
     * @param step The step.
     */
    void setStep(BigDecimal step)
    {
        this.step = step;
    }
}
