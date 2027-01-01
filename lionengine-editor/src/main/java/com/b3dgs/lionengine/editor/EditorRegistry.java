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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What the editor knows of a project, filled by the {@link EditorExtension}s of its launcher (ADR-0334 decision 5):
 * the formats of the data files, each with the engine's reader that checks a file of it and, when the format publishes
 * it, its {@link Schema}; and what the game gives its readers: the trait factories that the object definition files
 * name, the resource roots of its files, the actions of its bindings files and the tile counts of the tilesets of its
 * auto-tiling rules files; and the logical frame size of the game, which the views of the engine draw
 * ({@link #setLogicalFrame(int, int)}, ADR-0364), its scale ({@link #setPixelsPerMeter(double)}) and the sprite it
 * draws an object file with ({@link #addObjectSprite(ResourceKey, ResourceKey, String)}, object-editors.md, "Data of
 * the game", ADR-0370); and the game data of its levels (level-format.md, "Game data of the editor", ADR-0384,
 * {@link #getLevels()}): the schema of its level properties ({@link LevelData#setProperties(Schema)}), the registry of
 * its object kinds ({@link LevelData#setObjects(Registry)}), its import table
 * ({@link LevelData#addImport(LevelImport)}) and the sprite it draws an object kind with
 * ({@link LevelData#addSprite(String, ResourceKey, String)}); the names of the marks of its cells
 * ({@link LevelData#setMarkNames(List)}) and its start levels ({@link LevelData#setStartLevels(List)}), which the level
 * tab and the stage map show (REQ-EDIT-015, ADR-0436).
 *
 * <p>
 * A format is identified by the {@code format} member of the header of its files
 * ({@link com.b3dgs.lionengine.Configuration#FORMAT}, for example {@code lionengine.items}). Its name starts with a
 * lower-case letter and holds only lower-case letters, digits, {@code .}, {@code _} and {@code -}, so that it names the
 * file of its JSON Schema. The trait factories are registered in {@link #getTraits()}, over the storages of
 * {@link #getWorld()}, with the same code as in the game: {@code registry.getTraits().register("game:health",
 * registry.getWorld().register(Health.TYPE), Health.FACTORY)}. Their schemas are exported and the object definition
 * files are read through them.
 * </p>
 *
 * <p>
 * A resource root ({@link #addRoot(String)}) is the folder that the {@code Resources} of the game read, given by its
 * path from the root of the class path, such as {@code com/b3dgs/lionengine/showcase/hollow}: a data file under a
 * folder whose path ends with it is read with the resources of that folder, its key its path in it, as the game loads
 * it, so that the keys the file names (the image of a sprite sheet) are found. The actions
 * ({@link #addAction(Action)}) are those the game declares, which its bindings files bind; the tile counts
 * ({@link #addTileCount(ResourceKey, int)}) are those of the tilesets its code gives an auto-tiling rules file to, by
 * the key of the rules file; rules that a tileset of the project names need none. A game launcher is for one game: its
 * extension gives the data of that game.
 * </p>
 *
 * <p>
 * An extension may register its own inspector for a schema or a parameter type ({@link #addInspector(Schema, String)},
 * {@link #addInspector(Parameter.Type, String)}, ADR-0334 decision 5, ADR-0362): the inspector model of the editor
 * then gives that value as one row naming the inspector, in place of the rows generated from the schema.
 * </p>
 *
 * <p>
 * Not thread-safe: filled, then used, on the thread that launches the editor.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditorRegistry
{
    /** The start of the names of the formats of the engine. */
    static final String ENGINE = "lionengine.";
    /** Logical frame width of a view when the game gives none, in pixels (ADR-0364). */
    public static final int DEFAULT_LOGICAL_WIDTH = 640;
    /** Logical frame height of a view when the game gives none, in pixels (ADR-0364). */
    public static final int DEFAULT_LOGICAL_HEIGHT = 360;
    /**
     * Scale of the game when it gives none, in logical pixels per meter (object-editors.md, "Data of the game",
     * ADR-0370): the scale of the particle preview.
     *
     * @since 11.0.0
     */
    public static final double DEFAULT_PIXELS_PER_METER = 16.0;
    /** Object capacity of the world of the trait storages: validation creates no object. */
    private static final int OBJECT_CAPACITY = 1;
    /** Trait capacity of each storage of the world. */
    private static final int TRAIT_CAPACITY = 1;
    /** Seed of the world, unused: validation creates no object. */
    private static final long SEED = 0L;
    /** Error of an inspector registered twice. */
    private static final String ERROR_INSPECTOR = "Inspector already registered: ";

    /**
     * Tells whether a format name is valid.
     *
     * @param format The format name, may be {@code null}.
     * @return {@code true} if it starts with a lower-case letter and holds only lower-case letters, digits, {@code .},
     *         {@code _} and {@code -}.
     */
    static boolean isValidFormat(String format)
    {
        boolean valid = format != null && !format.isEmpty() && isLower(format.charAt(0));
        if (valid)
        {
            final int length = format.length();
            for (int i = 1; i < length && valid; i++)
            {
                valid = isFormatChar(format.charAt(i));
            }
        }
        return valid;
    }

    /**
     * Tells whether a character is a lower-case ASCII letter.
     *
     * @param c The character.
     * @return {@code true} for {@code a} to {@code z}.
     */
    private static boolean isLower(char c)
    {
        return c >= 'a' && c <= 'z';
    }

    /**
     * Tells whether a character may follow the first one of a format name.
     *
     * @param c The character.
     * @return {@code true} for a lower-case letter, a digit, {@code .}, {@code _} or {@code -}.
     */
    private static boolean isFormatChar(char c)
    {
        final boolean digit = c >= '0' && c <= '9';
        final boolean punctuation = c == '.' || c == '_' || c == '-';
        return isLower(c) || digit || punctuation;
    }

    /**
     * Checks the name of an inspector.
     *
     * @param inspector The name.
     * @throws IllegalArgumentException If the name is {@code null} or empty.
     */
    private static void checkInspector(String inspector)
    {
        if (inspector == null || inspector.isEmpty())
        {
            throw new IllegalArgumentException("Inspector name must not be empty");
        }
    }

    /** The world of the trait storages. */
    private final World world = new World(new WorldConfig(OBJECT_CAPACITY, TRAIT_CAPACITY, SEED));
    /** The trait factories. */
    private final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
    /** The formats, in registration order. */
    private final List<String> formatList = new ArrayList<>();
    /** The view of the formats. */
    private final List<String> formats = Collections.unmodifiableList(formatList);
    /** The reader of each format. */
    private final Map<String, FormatReader> readers = new HashMap<>();
    /** The schema of each format that publishes one. */
    private final Map<String, Schema> schemas = new HashMap<>();
    /** The resource roots, in registration order. */
    private final List<String> rootList = new ArrayList<>();
    /** The resource roots, for the check of duplicates. */
    private final Set<String> rootSet = new HashSet<>();
    /** The view of the resource roots. */
    private final List<String> roots = Collections.unmodifiableList(rootList);
    /** The actions of the game, in registration order. */
    private final List<Action> actionList = new ArrayList<>();
    /** The view of the actions. */
    private final List<Action> actions = Collections.unmodifiableList(actionList);
    /** The tile count of the tileset of each auto-tiling rules file, by the key of the file. */
    private final Map<ResourceKey, Integer> tileCounts = new HashMap<>();
    /** The views of the formats of the game. */
    private final Map<String, PreviewFactory> previews = new HashMap<>();
    /** The inspector registered for each schema, by identity: a schema keeps the equality of its instance. */
    private final Map<Schema, String> schemaInspectors = new HashMap<>();
    /** The inspector registered for each parameter type (ADR-0362). */
    private final Map<Parameter.Type, String> typeInspectors = new EnumMap<>(Parameter.Type.class);
    /** Logical frame width of the game in pixels. */
    private int logicalWidth = DEFAULT_LOGICAL_WIDTH;
    /** Logical frame height of the game in pixels. */
    private int logicalHeight = DEFAULT_LOGICAL_HEIGHT;
    /** Scale of the game in logical pixels per meter. */
    private double pixelsPerMeter = DEFAULT_PIXELS_PER_METER;
    /** The sprite of each object file, by the key of the file. */
    private final Map<ResourceKey, ObjectSprite> objectSprites = new HashMap<>();
    /** The game data of the levels. */
    private final LevelData levels = LevelData.create();
    /** What the game gives for its interface pages. */
    private final PagesData pages = PagesData.create();
    /** What the editor shows the formats as. */
    private final FormatData formatData = FormatData.create();
    /** The pictures of the documents, {@code null} until a launcher gives them. */
    private EditorPictures pictures;
    /** The playtest hook of the game, {@code null} until its launcher gives one. */
    private PlaytestGame playtest;

    /**
     * Creates an empty registry, with an empty world and trait factory registry.
     */
    public EditorRegistry()
    {
        super();
    }

    /**
     * Registers a format whose schema is not published: its files are checked by its reader, and the {@code schema}
     * command writes no JSON Schema of it.
     *
     * @param format The format name, the {@code format} member of its files (see the class comment).
     * @param reader The reader that checks a file of the format (never {@code null}).
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the reader is
     *             {@code null}.
     */
    public void addFormat(String format, FormatReader reader)
    {
        add(format, reader);
    }

    /**
     * Registers a format and its schema: its files are checked by its reader, and the {@code schema} command writes
     * the JSON Schema of the schema.
     *
     * <p>
     * Registering closes the schema ({@link Schema#close()}), as a registry does: no parameter may be declared in it
     * afterwards.
     * </p>
     *
     * @param format The format name, the {@code format} member of its files (see the class comment).
     * @param schema The schema of the root of its files (never {@code null}).
     * @param reader The reader that checks a file of the format (never {@code null}).
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the schema or the
     *             reader is {@code null}.
     */
    public void addFormat(String format, Schema schema, FormatReader reader)
    {
        if (schema == null)
        {
            throw new IllegalArgumentException("Schema must not be null: " + format);
        }
        add(format, reader);
        schema.close();
        schemas.put(format, schema);
    }

    /**
     * Registers a resource root of the game (see the class comment).
     *
     * @param folder The path of the folder from the root of the class path, a valid resource key path such as
     *            {@code com/b3dgs/lionengine/showcase/hollow} (never {@code null}).
     * @throws IllegalArgumentException If the path is not a valid resource key path or is already registered.
     */
    public void addRoot(String folder)
    {
        final String path = new ResourceKey(folder).path();
        if (!rootSet.add(path))
        {
            throw new IllegalArgumentException("Root already registered: " + path);
        }
        rootList.add(path);
    }

    /**
     * Registers the folder of the package of a class of the game as a resource root ({@link #addRoot(String)}): the
     * data files a game packages beside its classes (ADR-0469).
     *
     * @param game A class of the game, in the package its data files are packaged with (never {@code null}).
     * @throws IllegalArgumentException If the class is {@code null} or in no package, or the root is already
     *             registered.
     */
    public void addRoot(Class<?> game)
    {
        Checks.notNull(game, "Game class");
        addRoot(game.getPackageName().replace('.', '/'));
    }

    /**
     * Returns the resource roots of the game.
     *
     * @return The paths of the folders, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<String> getRoots()
    {
        return roots;
    }

    /**
     * Registers an action the game declares, which its bindings files bind.
     *
     * @param action The action (never {@code null}).
     * @throws IllegalArgumentException If the action is {@code null}, or an action with the same id or name is already
     *             registered.
     */
    public void addAction(Action action)
    {
        Checks.notNull(action, "Action");
        final int count = actionList.size();
        for (int i = 0; i < count; i++)
        {
            final Action other = actionList.get(i);
            if (other.id() == action.id() || other.name().equals(action.name()))
            {
                throw new IllegalArgumentException("Action already registered: " + action);
            }
        }
        actionList.add(action);
    }

    /**
     * Registers the actions the game declares, in order, as {@link #addAction(Action)}.
     *
     * @param declared The actions (never {@code null}, no {@code null} element).
     * @throws IllegalArgumentException If the list or an action is {@code null}, or an action with the same id or name
     *             is already registered; the actions before it stay registered.
     */
    public void addActions(List<Action> declared)
    {
        Checks.notNull(declared, "Actions");
        for (final Action action : declared)
        {
            addAction(action);
        }
    }

    /**
     * Returns the actions the game declares.
     *
     * @return The actions, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<Action> getActions()
    {
        return actions;
    }

    /**
     * Registers the tile count of the tileset an auto-tiling rules file is for, when the code of the game gives the
     * rules to the tileset. Rules a tileset file or a Tiled tileset of the project names need none: the editor reads
     * the count there (ADR-0469).
     *
     * @param rules The key of the rules file, its path in its resource root (or its name, outside any root), such as
     *            {@code levels/ground.autotile} (never {@code null}).
     * @param tileCount The number of tiles of the tileset (positive).
     * @throws IllegalArgumentException If the key is {@code null} or already registered, or the count is not positive.
     */
    public void addTileCount(ResourceKey rules, int tileCount)
    {
        Checks.notNull(rules, "Rules key");
        Checks.positive(tileCount, "Tile count");
        if (tileCounts.containsKey(rules))
        {
            throw new IllegalArgumentException("Tile count already registered: " + rules);
        }
        tileCounts.put(rules, Integer.valueOf(tileCount));
    }

    /**
     * Returns the tile count of the tileset an auto-tiling rules file is for.
     *
     * @param rules The key of the rules file.
     * @return The tile count the game gave, {@code 0} if none for this file.
     */
    public int getTileCount(ResourceKey rules)
    {
        final Integer count = tileCounts.get(rules);
        return count == null ? 0 : count.intValue();
    }

    /**
     * Returns the registered formats.
     *
     * @return The format names, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<String> getFormats()
    {
        return formats;
    }

    /**
     * Returns the reader of a format.
     *
     * @param format The format name.
     * @return The reader, {@code null} if the format is not registered.
     */
    public FormatReader getReader(String format)
    {
        return readers.get(format);
    }

    /**
     * Returns the reader of a format, for the files of a folder of which some are edited (ADR-0491, ADR-0495): the
     * tilesets that name an auto-tiling rules file, which its reader looks for in the folder, are read as edited too.
     *
     * @param format The format name.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The reader, {@code null} if the format is not registered.
     */
    FormatReader getReader(String format, Function<ResourceKey, byte[]> edited)
    {
        final FormatReader reader = readers.get(format);
        return reader instanceof final RulesReader rules ? file -> rules.read(file, edited) : reader;
    }

    /**
     * Returns the edit format of a registered format: its name, its schema if it publishes one, and as check its reader
     * (edit-documents.md, "Saving and the round trip", ADR-0346), so that a document of {@code edit} opens the files of
     * the format.
     *
     * <p>
     * The check gives the reader a {@link DataFile} of the content checked, its source the path of the key, and the
     * resources and the key the document gives, so a reader that loads the file through them reads the same bytes. It
     * has no folder: {@link #getEditFormat(String, File)} gives one.
     * </p>
     *
     * @param format The format name.
     * @return The edit format, {@code null} if the format is not registered.
     */
    public EditFormat getEditFormat(String format)
    {
        return getEditFormat(format, null);
    }

    /**
     * Returns the edit format of a registered format for the files of a folder, which its reader may look into
     * ({@link DataFile#folder()}): the tilesets that name an auto-tiling rules file give its tile count (ADR-0469).
     *
     * @param format The format name.
     * @param folder The folder the resources of the documents read, {@code null} when not known.
     * @return The edit format, {@code null} if the format is not registered.
     */
    public EditFormat getEditFormat(String format, File folder)
    {
        return getEditFormat(format, folder, key -> null);
    }

    /**
     * Returns the edit format of a registered format for the files of a folder, some of them edited (ADR-0491): the
     * tilesets that name an auto-tiling rules file, which its reader looks for in the folder, are read as edited too.
     *
     * @param format The format name.
     * @param folder The folder the resources of the documents read, {@code null} when not known.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The edit format, {@code null} if the format is not registered.
     */
    EditFormat getEditFormat(String format, File folder, Function<ResourceKey, byte[]> edited)
    {
        final FormatReader check = getReader(format, edited);
        final EditFormat edit;
        if (check == null)
        {
            edit = null;
        }
        else
        {
            edit = new EditFormat(format,
                                  schemas.get(format),
                                  (root, resources, key) -> check.read(new DataFile(key.path(),
                                                                                    root,
                                                                                    resources,
                                                                                    key,
                                                                                    folder)));
        }
        return edit;
    }

    /**
     * Returns the schema of a format.
     *
     * @param format The format name.
     * @return The schema, {@code null} if the format is not registered or publishes no schema.
     */
    public Schema getSchema(String format)
    {
        return schemas.get(format);
    }

    /**
     * Registers the view of a format of the game (ADR-0480): the tab of its documents shows it beside their inspector,
     * the command {@code render} and the agent server draw it.
     *
     * @param format The format name, registered here before or after ({@link #addFormat}); not one of the engine, whose
     *            views are given by the editor.
     * @param factory Creates the view of a document of the format (never {@code null}).
     * @throws IllegalArgumentException If the format name is invalid, of the engine ({@value #ENGINE}) or has a view
     *             already, or the factory is {@code null}.
     * @since 11.0.0
     */
    public void addPreview(String format, PreviewFactory factory)
    {
        if (!isValidFormat(format) || format.startsWith(ENGINE))
        {
            throw new IllegalArgumentException("Not a format of a game: " + format);
        }
        if (factory == null || previews.containsKey(format))
        {
            throw new IllegalArgumentException("Preview null or already registered: " + format);
        }
        previews.put(format, factory);
    }

    /**
     * Returns the view of a format of the game.
     *
     * @param format The format name, {@code null} for none.
     * @return The factory registered, {@code null} if none.
     * @since 11.0.0
     */
    public PreviewFactory getPreview(String format)
    {
        return format == null ? null : previews.get(format);
    }

    /**
     * Registers the inspector of an extension for a schema (ADR-0334 decision 5, ADR-0362): the inspector model gives
     * the value of a parameter of this schema (a group, a registered object such as a trait) as one row of kind
     * {@code CUSTOM} naming the inspector, in place of the rows generated from the schema, and the component the
     * extension registers under that name in the desktop editor shows it.
     *
     * @param schema The schema, compared by identity (never {@code null}).
     * @param inspector The name of the inspector, such as {@code game:patrol} (never {@code null} or empty).
     * @throws IllegalArgumentException If an argument is {@code null}, the name is empty, or an inspector is already
     *             registered for the schema.
     * @since 11.0.0
     */
    public void addInspector(Schema schema, String inspector)
    {
        Checks.notNull(schema, "Schema");
        checkInspector(inspector);
        if (schemaInspectors.containsKey(schema))
        {
            throw new IllegalArgumentException(ERROR_INSPECTOR + inspector);
        }
        schemaInspectors.put(schema, inspector);
    }

    /**
     * Registers the inspector of an extension for a parameter type (ADR-0334 decision 5, ADR-0362): the inspector
     * model gives every value of this type as one row of kind {@code CUSTOM} naming the inspector, in place of the
     * generated row; an inspector registered for the schema of a group or a registered object comes first.
     *
     * @param type The parameter type (never {@code null}).
     * @param inspector The name of the inspector, such as {@code game:color-wheel} (never {@code null} or empty).
     * @throws IllegalArgumentException If an argument is {@code null}, the name is empty, or an inspector is already
     *             registered for the type.
     * @since 11.0.0
     */
    public void addInspector(Parameter.Type type, String inspector)
    {
        Checks.notNull(type, "Type");
        checkInspector(inspector);
        if (typeInspectors.containsKey(type))
        {
            throw new IllegalArgumentException(ERROR_INSPECTOR + inspector);
        }
        typeInspectors.put(type, inspector);
    }

    /**
     * Returns the inspector registered for a schema.
     *
     * @param schema The schema, may be {@code null}.
     * @return The name of the inspector, {@code null} if none.
     * @since 11.0.0
     */
    public String getInspector(Schema schema)
    {
        return schema == null ? null : schemaInspectors.get(schema);
    }

    /**
     * Returns the inspector registered for a parameter type.
     *
     * @param type The parameter type, may be {@code null}.
     * @return The name of the inspector, {@code null} if none.
     * @since 11.0.0
     */
    public String getInspector(Parameter.Type type)
    {
        return typeInspectors.get(type);
    }

    /**
     * Sets the logical frame size of the game, which a view of the engine draws (desktop-editor.md, "Views of the
     * engine", ADR-0364): the size the game gives its platform, so that a preview shows what the game shows.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive.
     * @since 11.0.0
     */
    public void setLogicalFrame(int width, int height)
    {
        Checks.positive(width, height, "Logical frame size");
        logicalWidth = width;
        logicalHeight = height;
    }

    /**
     * Returns the logical frame width of the game.
     *
     * @return The width in pixels, {@link #DEFAULT_LOGICAL_WIDTH} when the game gives none.
     * @since 11.0.0
     */
    public int getLogicalWidth()
    {
        return logicalWidth;
    }

    /**
     * Returns the logical frame height of the game.
     *
     * @return The height in pixels, {@link #DEFAULT_LOGICAL_HEIGHT} when the game gives none.
     * @since 11.0.0
     */
    public int getLogicalHeight()
    {
        return logicalHeight;
    }

    /**
     * Sets the scale of the game (object-editors.md, "Data of the game", ADR-0370): the logical pixels per meter of its
     * camera at zoom 1, the logical frame width divided by the view width in meters (ADR-0014), so that a preview draws
     * the meters of an object as the game does.
     *
     * @param pixelsPerMeter The logical pixels per meter (positive and finite).
     * @throws IllegalArgumentException If the scale is not positive, not a number or infinite.
     * @since 11.0.0
     */
    public void setPixelsPerMeter(double pixelsPerMeter)
    {
        Checks.positive(pixelsPerMeter, "Pixels per meter");
        this.pixelsPerMeter = pixelsPerMeter;
    }

    /**
     * Returns the scale of the game.
     *
     * @return The logical pixels per meter, {@link #DEFAULT_PIXELS_PER_METER} when the game gives none.
     * @since 11.0.0
     */
    public double getPixelsPerMeter()
    {
        return pixelsPerMeter;
    }

    /**
     * Gives the pictures of the documents, which the command {@code render} and the agent server draw
     * (editor-agents.md, "The command render", ADR-0414): the launcher of the editor gives those of the views of the
     * engine, {@code com.b3dgs.lionengine.editor.view.ViewPictures}, before the extensions.
     *
     * @param pictures The pictures (never {@code null}).
     * @throws IllegalArgumentException If {@code pictures} is {@code null}.
     * @since 11.0.0
     */
    public void setPictures(EditorPictures pictures)
    {
        Checks.notNull(pictures, "Pictures");
        this.pictures = pictures;
    }

    /**
     * Returns the pictures of the documents.
     *
     * @return The pictures given, {@code null} if the launcher gives none: the command {@code render} then refuses.
     * @since 11.0.0
     */
    public EditorPictures getPictures()
    {
        return pictures;
    }

    /**
     * Gives the playtest hook of the game (playtest-bots.md, "The hook of the game", ADR-0420): the launcher of a game
     * that can be playtested gives it with its formats and actions, so that the command {@code playtest} runs its
     * levels headless with an input script.
     *
     * @param playtest The playtest hook of the game (never {@code null}).
     * @throws IllegalArgumentException If {@code playtest} is {@code null}.
     * @since 11.0.0
     */
    public void setPlaytest(PlaytestGame playtest)
    {
        Checks.notNull(playtest, "Playtest");
        this.playtest = playtest;
    }

    /**
     * Returns the playtest hook of the game.
     *
     * @return The hook given, {@code null} if the launcher gives none: the command {@code playtest} then refuses.
     * @since 11.0.0
     */
    public PlaytestGame getPlaytest()
    {
        return playtest;
    }

    /**
     * Registers the sprite the game draws the objects of an object definition file with (object-editors.md, "Data of
     * the game", ADR-0370): a sprite sheet file and one of its animations. Game data of the launcher, never a member of
     * the object file; the object tab of the desktop editor shows it, and lets the user choose one for a file the game
     * gives none for.
     *
     * @param object The key of the object definition file, its path in its resource root (or its name, outside any
     *            root), such as {@code objects/bomb.json} (never {@code null}).
     * @param sheet The key of the sprite sheet file, in the same resources (never {@code null}).
     * @param animation The name of the animation of the sheet the object is drawn with (never {@code null} or empty).
     * @throws IllegalArgumentException If a key is {@code null}, the animation is {@code null} or empty, or a sprite is
     *             already registered for the object file.
     * @since 11.0.0
     */
    public void addObjectSprite(ResourceKey object, ResourceKey sheet, String animation)
    {
        Checks.notNull(object, "Object key");
        if (objectSprites.containsKey(object))
        {
            throw new IllegalArgumentException("Object sprite already registered: " + object);
        }
        objectSprites.put(object, ObjectSprite.of(sheet, animation));
    }

    /**
     * Returns the sprite the game draws the objects of an object definition file with.
     *
     * @param object The key of the object definition file, may be {@code null}.
     * @return The sprite, {@code null} if the game gives none for this file.
     * @since 11.0.0
     */
    public ObjectSprite getObjectSprite(ResourceKey object)
    {
        return objectSprites.get(object);
    }

    /**
     * Returns the data the game gives for its levels (ADR-0469): their properties, the kinds of their objects, the
     * import table, the names of the marks, the start levels, and the hooks of the level tab.
     *
     * @return The data of this registry, empty at first, filled by the launcher of the game.
     */
    public LevelData getLevels()
    {
        return levels;
    }

    /**
     * Returns what the game gives for its interface pages: their theme and their strings.
     *
     * @return The data, empty at first (never {@code null}), always the same object.
     */
    public PagesData getPages()
    {
        return pages;
    }

    /**
     * Returns how the desktop editor shows the files of each format: their kind, the name of the format, the picture
     * of a file (ADR-0630).
     *
     * @return The data, which a game completes with its own formats.
     */
    public FormatData getFormatData()
    {
        return formatData;
    }

    /**
     * Returns the check of the values of the objects of a level (level-format.md, "Objects"): over the trait factories
     * of this registry and the object kinds of the game, creating nothing.
     *
     * @param resources The resources of the level file (never {@code null}).
     * @return The check.
     */
    ValuesCheck getLevelCheck(Resources resources)
    {
        return levels.getCheck(resources, traits);
    }

    /**
     * Returns the world whose storages the trait factories fill.
     *
     * @return The world, created empty with this registry; it never creates an object.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the trait factories that the object definition files name.
     *
     * @return The trait factory registry over {@link #getWorld()}.
     */
    public TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Registers a format and its reader.
     *
     * @param format The format name.
     * @param reader The reader.
     * @throws IllegalArgumentException If the format name is invalid or already registered, or the reader is
     *             {@code null}.
     */
    private void add(String format, FormatReader reader)
    {
        if (!isValidFormat(format))
        {
            throw new IllegalArgumentException("Invalid format name: " + format);
        }
        if (reader == null)
        {
            throw new IllegalArgumentException("Format reader must not be null: " + format);
        }
        if (readers.containsKey(format))
        {
            throw new IllegalArgumentException("Format already registered: " + format);
        }
        formatList.add(format);
        readers.put(format, reader);
    }
}
