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

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The inspector of a document of the desktop editor, without a window (REQ-EDIT-012, desktop-editor.md, "Inspector
 * model" and "Widgets by kind", ADR-0362): the rows generated from the schema of its format, their values at the
 * revision of the document, and the groups of a change, of a structural edit and of a gesture, posted through the
 * {@link Workspace}.
 *
 * <p>
 * Rows ({@link #getRows()}, {@link InspectorRow}): one per parameter of the schema of the format, its {@code format}
 * and {@code version} left out; for an object definition, the map {@code traits} with one row per trait, its rows those
 * of the schema of the trait in the registry of the game. A row of each kind of {@link RowKind}; a value or a
 * structure an extension registers an inspector for ({@link EditorRegistry#addInspector(com.b3dgs.lionengine.Schema,
 * String)}) is one row of kind {@link RowKind#CUSTOM} in place of the generated ones. The {@code basic} filter
 * ({@link #setBasicOnly(boolean)}) shows the basic members only. The rows are built again at each new revision of the
 * document: after each group the model posts, and at {@link #refresh()} after an undo, a redo or a reload done
 * elsewhere.
 * </p>
 *
 * <p>
 * Changes, each one group labeled by the name of its row, through the rule of a field ({@link FieldPath}, ADR-0360):
 * {@link #change(InspectorRow, Object)} posts a value typed and confirmed, or left: a {@code replace} of
 * its pointer when written, the {@code add} of the first level not written otherwise, so the first change of a member
 * not written is an undo step of its own; a real is rounded to the decimals of the step of its row.
 * {@link #drag(InspectorRow, Object)} posts the values of a held gesture (a slider dragged, a spinner held): its second
 * and later changes of the same row join the first one, one undo step, until {@link #endGesture()} (ADR-0354 decision
 * 11). Structural edits: an element of a list added, removed or moved; an entry of a map added, removed
 * or renamed (a {@code move}); the form of a union or the alternative of a group changed (one group: the {@code remove}
 * of the members of the old alternative, the {@code add} of the required members of the new); a range split into two
 * numbers or joined; an optional member reset (its {@code remove}). The values of a structure created are the default,
 * or the smallest valid value of the kind ({@link ValuePrompt} asks the ones no value can be built for).
 * </p>
 *
 * <p>
 * Checks: the model never checks a value itself. The document checks each group with the engine reader of its format;
 * a group refused changes nothing and its {@link com.b3dgs.lionengine.DefinitionException} names the field and the
 * rule, to be shown at the field. A check across members ({@link InspectorRow#getNotBelow()},
 * {@link InspectorRow#getSameCount()}) is only a hint.
 * </p>
 *
 * <p>
 * Not thread-safe: the thread that drives the workspace, the Swing event thread of the desktop editor, makes every
 * call.
 * </p>
 *
 * @since 11.0.0
 */
public final class InspectorModel
{
    /** Separator of the tokens of a pointer. */
    private static final String SLASH = "/";
    /** Error of a row of another kind. */
    private static final String ERROR_KIND = "Not a row of kind ";
    /** Error of a value not written. */
    private static final String ERROR_WRITTEN = "Not an element or an entry written: ";
    /** Error of an index out of its list. */
    private static final String ERROR_INDEX = "Invalid index: ";
    /** Error of a key already written. */
    private static final String ERROR_KEY = "Key already written: ";

    /**
     * Checks the kind of a row.
     *
     * @param row The row (never {@code null}).
     * @param kind The kind expected.
     * @throws IllegalStateException If the row is of another kind.
     */
    private static void check(InspectorRow row, RowKind kind)
    {
        if (row.getKind() != kind)
        {
            throw new IllegalStateException(ERROR_KIND + kind + ": " + row.getName());
        }
    }

    /**
     * Checks an index in a container.
     *
     * @param index The index.
     * @param count The number of items of the container.
     * @throws IllegalArgumentException If the index is outside {@code [0, count)}.
     */
    private static void checkIndex(int index, int count)
    {
        if (index < 0 || index >= count)
        {
            throw new IllegalArgumentException(ERROR_INDEX + index);
        }
    }

    /**
     * Tells whether a map written holds a key.
     *
     * @param map The row of the map.
     * @param key The key.
     * @return {@code true} if an entry of that key is written.
     */
    private static boolean hasKey(InspectorRow map, String key)
    {
        final JsonValue value = map.getValue();
        return value != null && value.getKind() == JsonValue.Kind.OBJECT && value.asObject().has(key);
    }

    /**
     * Returns a value as posted for a row: a real rounded to the decimals of the step of the row.
     *
     * @param row The row.
     * @param value The value.
     * @return The value boxed as the rule writes it.
     */
    private static Object round(InspectorRow row, Object value)
    {
        final Object boxed = Edits.box(value);
        final Parameter<?> parameter = row.getParameter();
        final Parameter<?> number = parameter.getType() == Parameter.Type.RANGE ? parameter.getElement() : parameter;
        final Object rounded;
        if (boxed instanceof final Double real && number.getType() == Parameter.Type.REAL && row.getStep() != null)
        {
            final BigDecimal decimal = FieldPath.round(BigDecimal.valueOf(real.doubleValue()), row.getStep());
            rounded = Double.valueOf(decimal.doubleValue());
        }
        else
        {
            rounded = boxed;
        }
        return rounded;
    }

    /**
     * Adds the {@code remove} of the members written of an alternative.
     *
     * @param operations The operations.
     * @param holder The place of the object holding them, {@code null} for the object of the file.
     * @param members The members of the alternative.
     * @param root The root of the document.
     */
    private static void removeWritten(List<Operation> operations,
                                      FieldPath holder,
                                      List<Parameter<?>> members,
                                      JsonObject root)
    {
        for (final Parameter<?> member : members)
        {
            final FieldPath path = SchemaQueries.member(holder, member);
            if (path.read(root) != null)
            {
                operations.add(Operation.remove(path.getPointer()));
            }
        }
    }

    /** The workspace the document is opened in. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** What the rows show and change. */
    private final RowSource source;
    /** The document the rows were built from. */
    private EditDocument document;
    /** The revision of the document the rows were built at. */
    private int revision;
    /** Whether only the basic members are shown. */
    private boolean basicOnly;
    /** The rows. */
    private List<InspectorRow> rows = List.of();
    /** The pointer of the row of the gesture held, {@code null} if none. */
    private String gesture;

    /**
     * Creates the inspector of a document opened in a workspace, its rows built at its current revision.
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The file of the document, opened in the workspace (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the file is not opened.
     * @since 11.0.0
     */
    public InspectorModel(Workspace workspace, File file)
    {
        this(workspace, file, new DocumentRows(workspace, file));
    }

    /**
     * Creates an inspector, its rows built at the current revision of the document.
     *
     * @param workspace The workspace.
     * @param file The file of the document.
     * @param source What the rows show and change.
     * @throws IllegalArgumentException If an argument is {@code null}, or the file is not opened.
     */
    private InspectorModel(Workspace workspace, File file, RowSource source)
    {
        if (workspace == null || file == null || workspace.getDocument(file) == null)
        {
            throw new IllegalArgumentException("Workspace and an opened file are required: " + file);
        }
        this.workspace = workspace;
        this.file = file;
        this.source = source;
        build();
    }

    /**
     * Creates the inspector of the values of an object placed in a level (level-format.md, "Level tab", ADR-0480): for
     * an object file, a row per trait of the file ({@link RowKind#REGISTERED}) over the rows of its parameters; for an
     * object of a registry id, the rows of the schema of its kind. A value the object does not write is the one of its
     * definition, as edited in the workspace, and is told as a default ({@link InspectorRow#isDefault()}).
     *
     * <p>
     * The pointers of the rows start at the object: {@code /values/<trait>/<parameter>}, or
     * {@code /values/<kind>/<parameter>}. A change writes in the level the values that differ, no other; a reset gives
     * the object the value of its definition again. A change that leaves the values shown as they are posts nothing and
     * returns {@code null}.
     * </p>
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The level file, opened in the workspace (never {@code null}).
     * @param layer The index of the object layer in the level.
     * @param object The index of the object in its layer, which stays the one shown: the model of another object is
     *            another model.
     * @return The inspector.
     * @throws IllegalArgumentException If an argument is {@code null}, or the file is not opened.
     * @throws IllegalStateException If the level has no such object, here or when the rows are built again.
     * @throws com.b3dgs.lionengine.DefinitionException If the object file is not a JSON object, here or when the rows
     *             are built again.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the object file cannot be read, here or when the rows
     *             are built again.
     * @since 11.0.0
     */
    public static InspectorModel ofObject(Workspace workspace, File file, int layer, int object)
    {
        return new InspectorModel(workspace, file, new ObjectRows(workspace, file, layer, object));
    }

    /**
     * Creates the inspector of one object of the lists of a document, by the schema of its format: a page or a widget
     * of a file of interface pages (ADR-0594).
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The file of the document, opened as long as the model is used.
     * @param pointer The pointer of the object, the name of a list then an index, once or more (never {@code null}); it
     *            stays the one shown, without rows once the document has no such object.
     * @return The inspector.
     * @throws IllegalArgumentException If an argument is {@code null}, the file is not opened, or the format has no
     *             such list of objects.
     * @since 11.0.0
     */
    public static InspectorModel ofElement(Workspace workspace, File file, JsonPointer pointer)
    {
        Checks.notNull(pointer, "Pointer");
        return new InspectorModel(workspace, file, new ElementRows(workspace, file, pointer));
    }

    /**
     * Returns the file of the document.
     *
     * @return The file given.
     * @since 11.0.0
     */
    public File getFile()
    {
        return file;
    }

    /**
     * Returns the revision of the document the rows were built at.
     *
     * @return The revision ({@link EditDocument#getRevision()}).
     * @since 11.0.0
     */
    public int getRevision()
    {
        return revision;
    }

    /**
     * Returns the rows of the document.
     *
     * @return The rows of the members of the object of the file, in the order of the schema of its format; empty for
     *         a format without schema; those of {@link #ofObject} for an object of a level; unmodifiable.
     * @since 11.0.0
     */
    public List<InspectorRow> getRows()
    {
        return rows;
    }

    /**
     * Returns the inspector an extension registers for the schema of the format of the document.
     *
     * @return The name of the inspector, {@code null} if none: the rows are shown.
     * @since 11.0.0
     */
    public String getInspector()
    {
        return source.getInspector(document);
    }

    /**
     * Tells whether only the basic members are shown.
     *
     * @return {@code true} if the {@code basic} filter is on.
     * @since 11.0.0
     */
    public boolean isBasicOnly()
    {
        return basicOnly;
    }

    /**
     * Turns the {@code basic} filter on or off, the rows built again: the members of the object of the file and of
     * each registered object that are basic, with all their rows below; a map of registered objects always.
     *
     * @param basicOnly {@code true} to show the basic members only.
     * @since 11.0.0
     */
    public void setBasicOnly(boolean basicOnly)
    {
        this.basicOnly = basicOnly;
        build();
    }

    /**
     * Builds the rows again when the document has a new revision (an undo, a redo) or was opened again.
     *
     * @return {@code true} if the rows were built again.
     * @throws IllegalStateException If the document is no longer opened.
     * @since 11.0.0
     */
    public boolean refresh()
    {
        final EditDocument current = require();
        final boolean changed = current != document || current.getRevision() != revision;
        if (changed)
        {
            build();
        }
        return changed;
    }

    /**
     * Posts a change of the value of a row, typed and confirmed or left; ends a gesture held.
     *
     * @param row The row, of any kind but {@link RowKind#ALTERNATIVES} and {@link RowKind#READ_ONLY}.
     * @param value The value: a number, a boolean, a text (a color as its text) or a {@link JsonValue} (a free value,
     *            a structure); a real is rounded to the decimals of the step of the row.
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row cannot be changed, or the document is no longer opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup change(InspectorRow row, Object value)
    {
        gesture = null;
        return post(row, value, false);
    }

    /**
     * Posts a change of a held gesture: the first of the row posted alone, its next ones joining it in one undo step
     * until {@link #endGesture()} or a change of another row (ADR-0354 decision 11).
     *
     * @param row The row, of any kind but {@link RowKind#ALTERNATIVES} and {@link RowKind#READ_ONLY}.
     * @param value The value, as for {@link #change(InspectorRow, Object)}.
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row cannot be changed, or the document is no longer opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup drag(InspectorRow row, Object value)
    {
        final boolean merge = row.getPointer().equals(gesture);
        gesture = row.getPointer();
        return post(row, value, merge);
    }

    /**
     * Ends the gesture held: the next change starts a new undo step.
     *
     * @since 11.0.0
     */
    public void endGesture()
    {
        gesture = null;
    }

    /**
     * Resets an optional member written: its {@code remove}, its default applying again.
     *
     * @param row The row ({@link InspectorRow#canReset()}).
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row cannot be reset, or the document is no longer opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup reset(InspectorRow row)
    {
        if (!row.canReset())
        {
            throw new IllegalStateException("Not an optional member written: " + row.getName());
        }
        return post(row.getName(), List.of(Operation.remove(row.getPointer())));
    }

    /**
     * Adds an element at the end of a list, built as the values of a new structure; a list not written is written with
     * its default, or the elements built, and one more.
     *
     * @param list The row of the list.
     * @param prompt The prompt of the values no value can be built for, {@code null} to cancel them.
     * @return The group as recorded by the document, {@code null} if a prompt cancelled it.
     * @throws IllegalStateException If the row is not a list, or the document is no longer opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group (its maximum count), which
     *             changes nothing.
     * @since 11.0.0
     */
    public OperationGroup add(InspectorRow list, ValuePrompt prompt)
    {
        check(list, RowKind.LIST);
        final Values values = new Values(workspace.getRegistry(), prompt);
        final JsonValue written = list.getValue();
        final List<Operation> operations;
        if (written != null && written.getKind() == JsonValue.Kind.ARRAY)
        {
            final String pointer = list.getPointer() + SLASH + written.asArray().size();
            final JsonValue element = values.create(list.getParameter().getElement(), pointer, null);
            operations = element == null ? null : List.of(Operation.add(pointer, element));
        }
        else
        {
            final JsonValue created = values.createList(list.getParameter(), list.getPointer());
            operations = created == null ? null : Edits.write(list.getPath(), source.getRoot(require()), created);
        }
        return operations == null ? null : post(list.getName(), operations);
    }

    /**
     * Removes an element of a list or an entry of a map.
     *
     * @param row The row of the element or the entry, written.
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row is not an element or an entry written, or the document is no longer
     *             opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group (its minimum count), which
     *             changes nothing.
     * @since 11.0.0
     */
    public OperationGroup remove(InspectorRow row)
    {
        final InspectorRow parent = row.getParent();
        final boolean element = parent != null && parent.getKind() == RowKind.LIST && row.getIndex() >= 0;
        final boolean entry = parent != null && parent.getKind() == RowKind.MAP && row.getKey() != null;
        if (!(element || entry) || row.getValue() == null)
        {
            throw new IllegalStateException(ERROR_WRITTEN + row.getName());
        }
        return post(parent.getName(), List.of(Operation.remove(row.getPointer())));
    }

    /**
     * Moves an element of a list to another index (a {@code move}): up or down.
     *
     * @param element The row of the element, written.
     * @param index The new index, in the list.
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row is not an element written, or the document is no longer opened.
     * @throws IllegalArgumentException If the index is not in the list.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup move(InspectorRow element, int index)
    {
        final InspectorRow parent = element.getParent();
        if (parent == null || parent.getKind() != RowKind.LIST || element.getValue() == null)
        {
            throw new IllegalStateException(ERROR_WRITTEN + element.getName());
        }
        checkIndex(index, parent.getValue().asArray().size());
        final String to = parent.getPointer() + SLASH + index;
        return post(parent.getName(), List.of(Operation.move(element.getPointer(), to)));
    }

    /**
     * Adds an entry to a map, its value built as those of a new structure (for a registered object, the required
     * members of the schema of the trait of its key); a map not written is added with it.
     *
     * @param map The row of the map.
     * @param key The key of the new entry (never {@code null}).
     * @param prompt The prompt of the values no value can be built for, {@code null} to cancel them.
     * @return The group as recorded by the document, {@code null} if a prompt cancelled it.
     * @throws IllegalStateException If the row is not a map, or the document is no longer opened.
     * @throws IllegalArgumentException If the key is {@code null} or already written.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group (a key not of its kind),
     *             which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup put(InspectorRow map, String key, ValuePrompt prompt)
    {
        check(map, RowKind.MAP);
        if (key == null || hasKey(map, key))
        {
            throw new IllegalArgumentException(ERROR_KEY + key);
        }
        final FieldPath entry = map.getPath().entry(key);
        final Values values = new Values(workspace.getRegistry(), prompt);
        final JsonValue value = values.create(map.getParameter().getElement(), entry.getPointer(), key);
        return value == null ? null : post(map.getName(), Edits.write(entry, source.getRoot(require()), value));
    }

    /**
     * Renames an entry of a map: a {@code move} of its value to the new key.
     *
     * @param entry The row of the entry.
     * @param key The new key (never {@code null}).
     * @return The group as recorded by the document.
     * @throws IllegalStateException If the row is not an entry of a map, or the document is no longer opened.
     * @throws IllegalArgumentException If the key is {@code null} or already written.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group (a key not of its kind),
     *             which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup rename(InspectorRow entry, String key)
    {
        final InspectorRow map = entry.getParent();
        if (map == null || map.getKind() != RowKind.MAP || entry.getKey() == null)
        {
            throw new IllegalStateException(ERROR_WRITTEN + entry.getName());
        }
        if (key == null || hasKey(map, key))
        {
            throw new IllegalArgumentException(ERROR_KEY + key);
        }
        final String to = JsonPointer.parse(map.getPointer()).child(key).getText();
        return post(map.getName(), List.of(Operation.move(entry.getPointer(), to)));
    }

    /**
     * Changes the form of a union: one {@code replace} (or {@code add}) with a value of the new form, built as the
     * values of a new structure.
     *
     * @param union The row of the union.
     * @param form The index of the new form.
     * @param prompt The prompt of the values no value can be built for, {@code null} to cancel them.
     * @return The group as recorded by the document, {@code null} if a prompt cancelled it.
     * @throws IllegalStateException If the row is not a union, or the document is no longer opened.
     * @throws IllegalArgumentException If the index is not the index of a form.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup setForm(InspectorRow union, int form, ValuePrompt prompt)
    {
        check(union, RowKind.UNION);
        final List<Parameter<?>> forms = union.getParameter().getForms();
        checkIndex(form, forms.size());
        final Values values = new Values(workspace.getRegistry(), prompt);
        final JsonValue value = values.create(forms.get(form), union.getPointer(), null);
        return value == null ? null
                             : post(union.getName(),
                                    Edits.write(union.getPath(), source.getRoot(require()), value));
    }

    /**
     * Changes the alternative written of a group of alternatives: one group, the {@code remove} of the members written
     * of the other alternatives, then the {@code add} of the required members of the new one (its first member when
     * none is required), built as the values of a new structure.
     *
     * @param row The row of the group.
     * @param alternative The index of the new alternative.
     * @param prompt The prompt of the values no value can be built for, {@code null} to cancel them.
     * @return The group as recorded by the document, {@code null} if a prompt cancelled it or the alternative is the
     *         one written.
     * @throws IllegalStateException If the row is not a group of alternatives, or the document is no longer opened.
     * @throws IllegalArgumentException If the index is not the index of an alternative.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup setAlternative(InspectorRow row, int alternative, ValuePrompt prompt)
    {
        check(row, RowKind.ALTERNATIVES);
        final Alternatives group = row.getAlternatives();
        checkIndex(alternative, group.getCount());
        OperationGroup recorded = null;
        if (alternative != row.getForm())
        {
            final JsonObject root = source.getRoot(require());
            final List<Operation> operations = new ArrayList<>();
            for (int i = 0; i < group.getCount(); i++)
            {
                removeWritten(operations, row.getHolder(), group.getMembers(i), root);
            }
            final List<FieldPath> paths = new ArrayList<>();
            final List<JsonValue> created = new ArrayList<>();
            final Values values = new Values(workspace.getRegistry(), prompt);
            boolean built = true;
            for (final Parameter<?> member : Values.created(group.getMembers(alternative)))
            {
                final FieldPath path = SchemaQueries.member(row.getHolder(), member);
                final JsonValue value = built ? values.create(member, path.getPointer(), null) : null;
                built = value != null;
                paths.add(path);
                created.add(value);
            }
            if (built)
            {
                operations.addAll(Edits.writeAll(paths, root, created));
                recorded = post(row.getName(), operations);
            }
        }
        return recorded;
    }

    /**
     * Splits a range written as one number into two numbers, or joins two numbers into one, the minimum.
     *
     * @param range The row of the range.
     * @param split {@code true} to write two numbers, {@code false} to write one.
     * @return The group as recorded by the document, {@code null} if the range is already so written.
     * @throws IllegalStateException If the row is not a range, or the document is no longer opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, which changes nothing.
     * @since 11.0.0
     */
    public OperationGroup setRange(InspectorRow range, boolean split)
    {
        check(range, RowKind.RANGE);
        JsonValue value = range.getValue();
        if (value == null)
        {
            value = new Values(workspace.getRegistry(), null).create(range.getParameter(), range.getPointer(), null);
        }
        final boolean array = value.getKind() == JsonValue.Kind.ARRAY;
        OperationGroup recorded = null;
        if (split != array || range.getValue() == null)
        {
            final JsonValue written;
            if (split)
            {
                written = array ? value : Values.pair(value);
            }
            else
            {
                written = array ? value.asArray().get(0) : value;
            }
            recorded = post(range.getName(), Edits.write(range.getPath(), source.getRoot(require()), written));
        }
        return recorded;
    }

    /**
     * Returns the keys of the files under the resource root of the document, offered to a resource key.
     *
     * @return The paths of the files from the folder of the resource root of the document (the folder its key is the
     *         path in), with {@code /}, hidden files and folders left out, in name order.
     * @throws IOException If the folder cannot be read.
     * @throws IllegalStateException If the document is no longer opened.
     * @since 11.0.0
     */
    public List<String> getResourceKeys() throws IOException
    {
        return ResourceFiles.list(file, require().getKey().path());
    }

    /**
     * Returns the keys a value can take: the files under the resource root of the document of the kinds the same value
     * names in the files of the project of the same format, this one included. The kind of a data file is its format,
     * the one of another file its extension; the elements of a list and the entries of a map are the same value.
     *
     * @param pointer The pointer of the value, written or not (never {@code null}).
     * @return The keys, as {@link #getResourceKeys()}, without the files with a problem; every key but the technical
     *         files when no file of the project names an existing file there.
     * @throws IOException If the folder cannot be read.
     * @throws IllegalArgumentException If the pointer is {@code null} or not valid.
     * @throws IllegalStateException If the document is no longer opened.
     * @since 11.0.0
     */
    public List<String> getResourceKeys(String pointer) throws IOException
    {
        final List<String> tokens = KeyKinds.generalize(JsonPointer.parse(pointer), rows);
        return new KeyKinds(workspace, file, require()).filter(tokens, getResourceKeys());
    }

    /**
     * Posts a change of the value of a row.
     *
     * @param row The row.
     * @param value The value.
     * @param merge {@code true} to join the last step when the group continues it.
     * @return The group as recorded by the document.
     */
    private OperationGroup post(InspectorRow row, Object value, boolean merge)
    {
        if (row.getKind() == RowKind.ALTERNATIVES || row.getKind() == RowKind.READ_ONLY)
        {
            throw new IllegalStateException("Row not changed by a value: " + row.getName());
        }
        final List<Operation> operations = Edits.write(row.getPath(), source.getRoot(require()), round(row, value));
        return post(row.getName(), operations, merge);
    }

    /**
     * Posts a structural edit, a new undo step.
     *
     * @param label The label of the group.
     * @param operations The operations.
     * @return The group as recorded by the document.
     */
    private OperationGroup post(String label, List<Operation> operations)
    {
        gesture = null;
        return post(label, operations, false);
    }

    /**
     * Posts a group through the workspace, then builds the rows at the new revision.
     *
     * @param label The label of the group.
     * @param operations The operations.
     * @param merge {@code true} to join the last step when the group continues it.
     * @return The group as recorded by the document.
     */
    private OperationGroup post(String label, List<Operation> operations, boolean merge)
    {
        final OperationGroup recorded = source.apply(require(), new OperationGroup(operations, label), merge);
        build();
        return recorded;
    }

    /**
     * Builds the rows at the current revision of the document.
     */
    private void build()
    {
        document = require();
        revision = document.getRevision();
        rows = List.copyOf(source.build(document, basicOnly));
    }

    /**
     * Returns the document of the file.
     *
     * @return The document.
     * @throws IllegalStateException If the file is no longer opened.
     */
    private EditDocument require()
    {
        final EditDocument current = workspace.getDocument(file);
        if (current == null)
        {
            throw new IllegalStateException("Document no longer opened: " + file);
        }
        return current;
    }
}
