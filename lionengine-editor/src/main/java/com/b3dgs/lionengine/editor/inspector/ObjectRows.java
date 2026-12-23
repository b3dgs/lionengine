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
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;

/**
 * The values of an object placed in a level (level-format.md decision 8, ADR-0391, ADR-0480), as the rows of an
 * inspector: those of its {@code values} over those of its definition, merged as the game merges them
 * ({@link JsonObject#merge(JsonObject, JsonObject)}).
 *
 * <p>
 * The root holds them in one member, by registry id: {@code /values/<trait>/<parameter>} for an object file, one row
 * per trait of the file; {@code /values/<kind>/<parameter>} for an object of a registry id, the rows being directly
 * those of the schema of its kind. A change is made on that root, then each value that differs is written in the
 * object, or reset when it is removed, by {@link LevelEdits}: a value of the definition is never written by the change
 * of another one, and its removal changes nothing.
 * </p>
 */
final class ObjectRows implements RowSource
{
    /** Member of the root holding the values. */
    private static final String VALUES = "values";
    /** An object without member. */
    private static final JsonObject EMPTY = new JsonReader().read("{}", VALUES).asObject();
    /** The root before its values: the header a document needs. */
    private static final JsonObject HEADER = new JsonReader().read("{\"format\": \"" + LevelReader.FORMAT
                                                                   + "\", \"version\": 1}",
                                                                   VALUES)
                                                             .asObject();
    /** The place of the values in the root. */
    private static final FieldPath PATH = new FieldPath("", createParameter());

    /**
     * Creates the parameter of the values.
     *
     * @return A map of registered objects.
     */
    private static Parameter<Map<String, Configuration>> createParameter()
    {
        return new Schema().registeredObject(VALUES)
                           .map(Parameter.Type.REGISTRY_ID)
                           .description("The values of the object, by registry id.")
                           .optional();
    }

    /**
     * Returns a member that is an object.
     *
     * @param holder The object holding it.
     * @param name The name of the member.
     * @return The object, without member if it is missing or not an object.
     */
    private static JsonObject getObject(JsonObject holder, String name)
    {
        final JsonValue member = holder.get(name);
        return member != null && member.getKind() == JsonValue.Kind.OBJECT ? member.asObject() : EMPTY;
    }

    /** The workspace the level is opened in. */
    private final Workspace workspace;
    /** The level file. */
    private final File file;
    /** The index of the object layer. */
    private final int layer;
    /** The index of the object in its layer. */
    private final int index;
    /** The registry id of the kind of the object, {@code null} for an object file. */
    private String kind;
    /** The values shown, those of the object over those of its definition. */
    private JsonObject root = HEADER;
    /** The values written in the object. */
    private JsonObject written = HEADER;

    /**
     * Creates the source.
     *
     * @param workspace The workspace.
     * @param file The level file, opened as long as the source is used.
     * @param layer The index of the object layer.
     * @param index The index of the object in its layer.
     */
    ObjectRows(Workspace workspace, File file, int layer, int index)
    {
        super();

        this.workspace = workspace;
        this.file = file;
        this.layer = layer;
        this.index = index;
    }

    @Override
    public List<InspectorRow> build(EditDocument document, boolean basicOnly)
    {
        final LevelObject object = ValueChanges.find(document.getRoot(), layer, index);
        kind = object.file() == null ? object.id() : null;
        final JsonObject own = object.values() == null ? EMPTY : object.values();
        final JsonObject defined;
        final JsonObject placed;
        if (kind == null)
        {
            final JsonValue definition = workspace.getEditedResources(file).readJson(object.file(), new JsonReader());
            defined = getObject(definition.asObject(), ObjectDefinition.TRAITS);
            placed = own;
        }
        else
        {
            defined = EMPTY.with(kind, EMPTY);
            placed = EMPTY.with(kind, own);
        }
        root = HEADER.with(VALUES, JsonObject.merge(defined, placed));
        written = HEADER.with(VALUES, placed);
        final RowBuilder.Written over = new RowBuilder.Written(written, HEADER.with(VALUES, defined));
        final EditorRegistry registry = workspace.getRegistry();
        final RowBuilder builder = new RowBuilder(registry, root, basicOnly, over);
        return kind == null ? builder.buildEntries(PATH)
                            : builder.build(PATH.entry(kind), registry.getLevels().getObjectSchema(kind));
    }

    @Override
    public JsonObject getRoot(EditDocument document)
    {
        return root;
    }

    @Override
    public String getInspector(EditDocument document)
    {
        return null;
    }

    @Override
    public OperationGroup apply(EditDocument document, OperationGroup group, boolean merge)
    {
        final JsonObject changed = ScratchDocument.apply(root, group);
        final ValueChanges changes = new ValueChanges(getObject(written, VALUES), kind);
        final List<Operation> operations = changes.compare(getObject(root, VALUES), getObject(changed, VALUES))
                                                  .toOperations(document.getRoot(), layer, index);
        return operations.isEmpty() ? null
                                    : workspace.apply(file, new OperationGroup(operations, group.getLabel()), merge);
    }
}
