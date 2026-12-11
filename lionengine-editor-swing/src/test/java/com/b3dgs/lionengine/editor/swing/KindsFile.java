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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.DataFile;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * A format with a parameter of every kind of the inspector, its file, and the helpers of the inspector tests: the
 * workspace of the file, its inspector, a component by name and a row by name.
 */
final class KindsFile
{
    /** The format. */
    static final String FORMAT = "test.kinds";
    /** The name of the file. */
    static final String FILE = "kinds.json";
    /** The schema of a factor. */
    static final Schema FACTOR = new Schema();
    /** The schema of a layer. */
    static final Schema LAYER = new Schema();
    /** The schema of the file. */
    static final Schema SCHEMA = new Schema();
    /** A file of the format. */
    static final String TEXT = """
        {
          "format": "test.kinds",
          "version": 1,
          "count": 4,
          "speed": 0.5,
          "spread": 1.5,
          "factor": {"x": 0.5},
          "layers": [{"name": "sky"}, {"name": "sea", "factor": {"y": 0.2}}],
          "points": [1, 2],
          "weights": {"a": 1.0},
          "icon": "star",
          "radius": 2.0
        }
        """;
    /** The circle of the shape. */
    private static final Parameter<Double> RADIUS;
    /** The width of the box of the shape. */
    private static final Parameter<Double> WIDTH;
    /** The height of the box of the shape. */
    private static final Parameter<Double> HEIGHT;
    /** The shape: a circle or a box. */
    private static final Alternatives SHAPE;

    static
    {
        FACTOR.real("x").description("X.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        FACTOR.real("y").description("Y.").min(0.0).max(2.0).step(0.01).defaultValue(Double.valueOf(1.0));
        LAYER.text("name").description("Name.").minLength(1).required();
        LAYER.object("factor", FACTOR).description("Factor.").defaultValue(null);
        SCHEMA.choice(Configuration.FORMAT, FORMAT).description("Kind.").required();
        SCHEMA.integer(Configuration.VERSION).description("Version.").min(1).max(1).required();
        SCHEMA.integer("count").description("Count.").min(0).max(10).basic().defaultValue(Integer.valueOf(3));
        SCHEMA.longInteger("total").description("Total.").min(Long.valueOf(0L)).defaultValue(Long.valueOf(5L));
        SCHEMA.real("speed").description("Speed.").min(0.0).max(2.0).defaultValue(Double.valueOf(1.0));
        SCHEMA.real("drag").description("Drag.").defaultValue(Double.valueOf(0.5));
        final Parameter<Double> low = SCHEMA.real("low").description("Low.").defaultValue(Double.valueOf(0.0));
        SCHEMA.real("high").description("High.").notBelow(low).defaultValue(Double.valueOf(1.0));
        SCHEMA.real("spread")
              .description("Spread.")
              .min(0.0)
              .step(0.1)
              .orRange()
              .defaultValue(List.of(Double.valueOf(1.0), Double.valueOf(2.0)));
        SCHEMA.bool("loop").description("Loop.").defaultValue(Boolean.FALSE);
        SCHEMA.choice("mode", "a", "b").description("Mode.").defaultValue("a");
        SCHEMA.text("title").description("Title.").maxLength(8).defaultValue("none");
        SCHEMA.resourceKey("image").description("Image.").optional();
        SCHEMA.registryId("target").description("Target.").optional();
        SCHEMA.color("tint").description("Tint.").defaultValue(Integer.valueOf(0xFF10_2030));
        SCHEMA.object("factor", FACTOR).description("Factor.").basic().defaultValue(null);
        SCHEMA.object("layers", LAYER).list().maxCount(3).description("Layers.").defaultValue(List.of());
        SCHEMA.integer("points").min(0).list().minCount(1).maxCount(3).description("Points.").optional();
        SCHEMA.real("weights").min(0.0).map(Parameter.Type.TEXT).description("Weights.").defaultValue(Map.of());
        final Parameter<String> key = SCHEMA.text("icon").minLength(1).form();
        final Parameter<Configuration> object = SCHEMA.object("icon", FACTOR).form();
        SCHEMA.union("icon", key, object).description("Icon.").optional();
        SCHEMA.value("data").description("Data.").optional();
        RADIUS = SCHEMA.real("radius").description("Radius.").min(0.0).required();
        WIDTH = SCHEMA.real("width").description("Width.").min(0.0).required();
        HEIGHT = SCHEMA.real("height").description("Height.").min(0.0).required();
        SHAPE = SCHEMA.alternatives("shape")
                      .description("Shape.")
                      .alternative("circle", RADIUS)
                      .alternative("box", WIDTH, HEIGHT)
                      .optional();
    }

    /**
     * Reads a file of the format through its schema, as an engine reader does.
     *
     * @param file The file.
     */
    static void read(DataFile file)
    {
        final Configuration configuration = new Configuration(file.root().asObject());
        for (int i = 0; i < SCHEMA.getCount(); i++)
        {
            final Parameter<?> parameter = SCHEMA.get(i);
            if (parameter != RADIUS && parameter != WIDTH && parameter != HEIGHT)
            {
                readNested(parameter, parameter.read(configuration));
            }
        }
        final int shape = SHAPE.read(configuration);
        if (shape >= 0)
        {
            for (final Parameter<?> member : SHAPE.getMembers(shape))
            {
                member.read(configuration);
            }
        }
        configuration.checkAllRead();
    }

    /**
     * Reads the members of the objects of a value read.
     *
     * @param parameter The parameter of the value.
     * @param value The value read.
     */
    private static void readNested(Parameter<?> parameter, Object value)
    {
        if (value instanceof final Configuration object)
        {
            Parameter<?> form = parameter;
            if (parameter.getType() == Parameter.Type.UNION)
            {
                form = parameter.getForms().get(parameter.formOf(value));
            }
            final Schema schema = form.getSchema();
            for (int i = 0; i < schema.getCount(); i++)
            {
                readNested(schema.get(i), schema.get(i).read(object));
            }
        }
        else if (value instanceof final List<?> items && parameter.getType() == Parameter.Type.LIST)
        {
            for (final Object item : items)
            {
                readNested(parameter.getElement(), item);
            }
        }
    }

    /**
     * Creates a registry with the engine extension and the format.
     *
     * @return The registry.
     */
    static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addFormat(FORMAT, SCHEMA, KindsFile::read);
        return registry;
    }

    /**
     * Writes a file, opens the workspace of its folder and the file.
     *
     * @param folder The folder.
     * @param registry The registry.
     * @param text The content.
     * @return The workspace, the file opened.
     * @throws IOException If the file cannot be written or read.
     */
    static Workspace open(Path folder, EditorRegistry registry, String text) throws IOException
    {
        final File file = file(folder);
        Files.writeString(file.toPath(), text, StandardCharsets.UTF_8);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(file);
        return workspace;
    }

    /**
     * Returns the file of a folder.
     *
     * @param folder The folder.
     * @return The file, as the workspace names it.
     */
    static File file(Path folder)
    {
        return folder.resolve(FILE).toAbsolutePath().normalize().toFile();
    }

    /**
     * Creates the inspector of the file.
     *
     * @param workspace The workspace, the file opened.
     * @param folder The folder.
     * @param dialogs The questions.
     * @param inspectors The components of the extensions.
     * @return The inspector.
     */
    static InspectorPanel panel(Workspace workspace,
                                Path folder,
                                InspectorDialogs dialogs,
                                Map<String, CustomInspector> inspectors)
    {
        return InspectorPanel.create(new InspectorModel(workspace, file(folder)),
                                     inspectors,
                                     component -> dialogs,
                                     FORMAT);
    }

    /**
     * Finds a component by its name.
     *
     * @param component The root.
     * @param name The name.
     * @return The first component of that name, depth first, {@code null} if none.
     */
    static Component find(Component component, String name)
    {
        Component found = null;
        if (name.equals(component.getName()))
        {
            found = component;
        }
        else if (component instanceof final Container container)
        {
            for (int i = 0; i < container.getComponentCount() && found == null; i++)
            {
                found = find(container.getComponent(i), name);
            }
        }
        return found;
    }

    /**
     * Returns a component of an inspector by its name.
     *
     * @param panel The inspector.
     * @param name The name.
     * @param type The type of the component.
     * @param <T> The type of the component.
     * @return The component.
     * @throws IllegalArgumentException If none has that name and type.
     */
    static <T extends Component> T get(InspectorPanel panel, String name, Class<T> type)
    {
        final Component component = find(panel.getComponent(), name);
        if (!type.isInstance(component))
        {
            throw new IllegalArgumentException("No " + type.getSimpleName() + " named " + name + ": " + component);
        }
        return type.cast(component);
    }

    /**
     * Returns a row of an inspector by its name, searched depth first.
     *
     * @param panel The inspector.
     * @param name The name.
     * @return The row.
     * @throws IllegalArgumentException If no row has that name.
     */
    static InspectorRow row(InspectorPanel panel, String name)
    {
        final InspectorRow row = find(panel.getModel().getRows(), name);
        if (row == null)
        {
            throw new IllegalArgumentException("No row " + name);
        }
        return row;
    }

    /**
     * Finds a row by its name, depth first.
     *
     * @param rows The rows.
     * @param name The name.
     * @return The row, {@code null} if none.
     */
    private static InspectorRow find(List<InspectorRow> rows, String name)
    {
        InspectorRow found = null;
        for (int i = 0; i < rows.size() && found == null; i++)
        {
            final InspectorRow row = rows.get(i);
            found = name.equals(row.getName()) ? row : find(row.getRows(), name);
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private KindsFile()
    {
        throw new UnsupportedOperationException();
    }
}
