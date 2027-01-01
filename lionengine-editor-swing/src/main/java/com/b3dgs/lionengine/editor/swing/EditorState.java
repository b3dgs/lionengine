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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The editor's own state (desktop-editor.md, "Files and formats", ADR-0361 decision 10, ADR-0363): the theme, the
 * layout of the panels, the size of the window, the recent projects and the sprites chosen for object files
 * (object-editors.md, "The object tab", ADR-0375), kept in a file a game never loads, in the per-user folder
 * {@code <user home>/.lionengine/editor/}, never in a project (REQ-EDIT-001).
 *
 * <p>
 * The file is JSON written by the {@link JsonWriter} of {@code core}, its root an object with the members
 * {@code format} ({@value #FORMAT}), {@code version}, {@code theme}, {@code width}, {@code height},
 * {@code treeDivider}, {@code problemsDivider}, {@code treeShown}, {@code problemsShown}, {@code brushSeed} (the seed
 * of the brush of the level tab), {@code recent} (an array of projects, each an array of the paths of its folders, the
 * most recent first, at most {@value #RECENT_MAX}) and {@code objectSprites} (an array of objects: {@code object}, the
 * absolute path of an object file; {@code sheet}, the key of a sprite sheet file in the resources of the object file;
 * {@code animation}, the name of one of its animations). A member absent keeps its default; a member not known is
 * ignored. Not thread-safe: used on the Swing event thread.
 * </p>
 */
final class EditorState
{
    /** The format of the state file. */
    static final String FORMAT = "lionengine.editor.state";
    /** The version of the state file. */
    static final int VERSION = 1;
    /** The name of the state file in its folder. */
    static final String FILE = "state.json";
    /** The most recent projects kept. */
    static final int RECENT_MAX = 8;
    /** The light theme of FlatLaf, the default. */
    static final String LIGHT = "light";
    /** The dark theme of FlatLaf. */
    static final String DARK = "dark";
    /** The default width of the window, in pixels, less on a smaller screen. */
    static final int DEFAULT_WIDTH = 1600;
    /** The default height of the window, in pixels, less on a smaller screen. */
    static final int DEFAULT_HEIGHT = 1000;
    /** The default position of the divider of the file tree from the left, in pixels. */
    static final int DEFAULT_TREE_DIVIDER = 320;
    /** The default position of the divider of the problems from the top, in pixels. */
    static final int DEFAULT_PROBLEMS_DIVIDER = 640;
    /** The sizes of the texts, in percents of that of the system. */
    static final List<Integer> TEXT_SIZES = List.of(Integer.valueOf(100),
                                                    Integer.valueOf(115),
                                                    Integer.valueOf(130),
                                                    Integer.valueOf(150));

    /** The member of the format. */
    private static final String MEMBER_FORMAT = "format";
    /** The member of the version. */
    private static final String MEMBER_VERSION = "version";
    /** The member of the theme. */
    private static final String MEMBER_THEME = "theme";
    /** The member of the width. */
    private static final String MEMBER_WIDTH = "width";
    /** The member of the height. */
    private static final String MEMBER_HEIGHT = "height";
    /** The member of the divider of the tree. */
    private static final String MEMBER_TREE_DIVIDER = "treeDivider";
    /** The member of the divider of the problems. */
    private static final String MEMBER_PROBLEMS_DIVIDER = "problemsDivider";
    /** The member of the tree shown. */
    private static final String MEMBER_TREE_SHOWN = "treeShown";
    /** The member of the problems shown. */
    private static final String MEMBER_PROBLEMS_SHOWN = "problemsShown";
    /** The member of the kinds of files hidden. */
    private static final String MEMBER_HIDDEN_KINDS = "hiddenKinds";
    /** The member of the grouping of the files. */
    private static final String MEMBER_GROUPED = "grouped";
    /** The member of the size of the texts. */
    private static final String MEMBER_TEXT_SIZE = "textSize";
    /** The member of the window maximized. */
    private static final String MEMBER_MAXIMIZED = "maximized";
    /** The member of the seed of the brush. */
    private static final String MEMBER_BRUSH_SEED = "brushSeed";
    /** The member of the recent projects. */
    private static final String MEMBER_RECENT = "recent";
    /** The member of the sprites chosen for object files. */
    private static final String MEMBER_OBJECT_SPRITES = "objectSprites";
    /** The member of the object file of a sprite. */
    private static final String MEMBER_OBJECT = "object";
    /** The member of the sheet key of a sprite. */
    private static final String MEMBER_SHEET = "sheet";
    /** The member of the animation of a sprite. */
    private static final String MEMBER_ANIMATION = "animation";

    /**
     * Returns the per-user folder of the editor's state.
     *
     * @return The folder {@code <user home>/.lionengine/editor/}.
     */
    static File getFolder()
    {
        return new File(new File(System.getProperty("user.home"), ".lionengine"), "editor");
    }

    /**
     * Reads a state file.
     *
     * @param file The file (never {@code null}).
     * @return The state read, the defaults when the file does not exist.
     * @throws IOException If the file cannot be read.
     * @throws DefinitionException If the file is not a state file: not JSON, its root not an object, another format
     *             or a member of the wrong type.
     */
    static EditorState read(File file) throws IOException
    {
        final EditorState state = new EditorState();
        if (file.isFile())
        {
            final JsonObject root = new JsonReader().read(Files.readAllBytes(file.toPath()), file.getPath())
                                                    .asObject();
            if (!root.has(MEMBER_FORMAT) || !FORMAT.equals(root.get(MEMBER_FORMAT).asString()))
            {
                throw new DefinitionException("Not an editor state file: " + FORMAT + " expected",
                                              file.getPath(),
                                              root.getLine(),
                                              root.getColumn(),
                                              root.getPath());
            }
            state.load(root);
        }
        return state;
    }

    /** The theme, {@link #LIGHT} or {@link #DARK}. */
    private String theme = LIGHT;
    /** The width of the window, in pixels. */
    private int width = DEFAULT_WIDTH;
    /** The height of the window, in pixels. */
    private int height = DEFAULT_HEIGHT;
    /** The position of the divider of the tree. */
    private int treeDivider = DEFAULT_TREE_DIVIDER;
    /** The position of the divider of the problems. */
    private int problemsDivider = DEFAULT_PROBLEMS_DIVIDER;
    /** The file tree shown. */
    private boolean treeShown = true;
    /** The problems shown. */
    private boolean problemsShown;
    /** The kinds of files hidden in the project panel. */
    private final Set<FormatKind> hiddenKinds = EnumSet.of(FormatKind.TECHNICAL);
    /** Whether the project panel groups the files by kind. */
    private boolean grouped;
    /** The size of the texts, in percents of that of the system. */
    private int textSize = TEXT_SIZES.get(0).intValue();
    /** Whether the window is maximized. */
    private boolean maximized;
    /** The seed of the brush of the level tab (ADR-0437). */
    private int brushSeed = 1;
    /** The recent projects, the most recent first. */
    private final List<List<File>> recent = new ArrayList<>();
    /** The sprites chosen for object files, by absolute and normalized object file, in the order chosen. */
    private final Map<File, ObjectSprite> objectSprites = new LinkedHashMap<>();

    /**
     * Creates the default state.
     */
    EditorState()
    {
        super();
    }

    /**
     * Writes the state, its folder created when needed.
     *
     * @param file The file, created or replaced (never {@code null}).
     * @throws IOException If the file cannot be written.
     */
    void write(File file) throws IOException
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginObject();
        writer.name(MEMBER_FORMAT).value(FORMAT);
        writer.name(MEMBER_VERSION).value(VERSION);
        writer.name(MEMBER_THEME).value(theme);
        writer.name(MEMBER_WIDTH).value(width);
        writer.name(MEMBER_HEIGHT).value(height);
        writer.name(MEMBER_TREE_DIVIDER).value(treeDivider);
        writer.name(MEMBER_PROBLEMS_DIVIDER).value(problemsDivider);
        writer.name(MEMBER_TREE_SHOWN).value(treeShown);
        writer.name(MEMBER_PROBLEMS_SHOWN).value(problemsShown);
        writer.name(MEMBER_HIDDEN_KINDS).beginArray();
        for (final FormatKind kind : hiddenKinds)
        {
            writer.value(kind.name());
        }
        writer.endArray();
        writer.name(MEMBER_GROUPED).value(grouped);
        writer.name(MEMBER_TEXT_SIZE).value(textSize);
        writer.name(MEMBER_MAXIMIZED).value(maximized);
        writer.name(MEMBER_BRUSH_SEED).value(brushSeed);
        writer.name(MEMBER_RECENT).beginArray();
        for (final List<File> project : recent)
        {
            writer.beginArray();
            for (final File folder : project)
            {
                writer.value(folder.getPath());
            }
            writer.endArray();
        }
        writer.endArray();
        writeSprites(writer);
        writer.endObject();
        final File folder = file.getAbsoluteFile().getParentFile();
        Files.createDirectories(folder.toPath());
        Files.write(file.toPath(), writer.toBytes());
    }

    /**
     * Returns the theme.
     *
     * @return {@link #LIGHT} or {@link #DARK}.
     */
    String getTheme()
    {
        return theme;
    }

    /**
     * Sets the theme.
     *
     * @param theme {@link #DARK} for the dark theme, the light theme otherwise.
     */
    void setTheme(String theme)
    {
        this.theme = DARK.equals(theme) ? DARK : LIGHT;
    }

    /**
     * Returns the width of the window.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the window.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Sets the size of the window.
     *
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     */
    void setSize(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    /**
     * Returns the position of the divider of the file tree.
     *
     * @return The position, in pixels from the left.
     */
    int getTreeDivider()
    {
        return treeDivider;
    }

    /**
     * Returns the position of the divider of the problems.
     *
     * @return The position, in pixels from the top.
     */
    int getProblemsDivider()
    {
        return problemsDivider;
    }

    /**
     * Sets the positions of the dividers.
     *
     * @param tree The divider of the file tree, in pixels from the left.
     * @param problems The divider of the problems, in pixels from the top.
     */
    void setDividers(int tree, int problems)
    {
        treeDivider = tree;
        problemsDivider = problems;
    }

    /**
     * Tells whether the file tree is shown.
     *
     * @return {@code true} if shown.
     */
    boolean isTreeShown()
    {
        return treeShown;
    }

    /**
     * Tells whether the problems are shown.
     *
     * @return {@code true} if shown.
     */
    boolean isProblemsShown()
    {
        return problemsShown;
    }

    /**
     * Sets the panels shown.
     *
     * @param tree {@code true} to show the file tree.
     * @param problems {@code true} to show the problems.
     */
    void setShown(boolean tree, boolean problems)
    {
        treeShown = tree;
        problemsShown = problems;
    }

    /**
     * Returns the kinds of files hidden in the project panel.
     *
     * @return The kinds (an unmodifiable view), the technical files by default.
     */
    Set<FormatKind> getHiddenKinds()
    {
        return Collections.unmodifiableSet(hiddenKinds);
    }

    /**
     * Hides or shows a kind of files in the project panel.
     *
     * @param kind The kind.
     * @param hidden {@code true} to hide it.
     */
    void setHidden(FormatKind kind, boolean hidden)
    {
        if (hidden)
        {
            hiddenKinds.add(kind);
        }
        else
        {
            hiddenKinds.remove(kind);
        }
    }

    /**
     * Tells whether the project panel groups the files by kind.
     *
     * @return {@code true} by kind, {@code false} by folder.
     */
    boolean isGrouped()
    {
        return grouped;
    }

    /**
     * Sets whether the project panel groups the files by kind.
     *
     * @param grouped {@code true} by kind, {@code false} by folder.
     */
    void setGrouped(boolean grouped)
    {
        this.grouped = grouped;
    }

    /**
     * Returns the size of the texts.
     *
     * @return The size, one of {@link #TEXT_SIZES}, in percents of that of the system.
     */
    int getTextSize()
    {
        return textSize;
    }

    /**
     * Sets the size of the texts.
     *
     * @param size The size in percents, the first of {@link #TEXT_SIZES} for one that is not in them.
     */
    void setTextSize(int size)
    {
        textSize = TEXT_SIZES.contains(Integer.valueOf(size)) ? size : TEXT_SIZES.get(0).intValue();
    }

    /**
     * Tells whether the window is maximized.
     *
     * @return {@code true} if maximized.
     */
    boolean isMaximized()
    {
        return maximized;
    }

    /**
     * Sets whether the window is maximized.
     *
     * @param maximized {@code true} if maximized.
     */
    void setMaximized(boolean maximized)
    {
        this.maximized = maximized;
    }

    /**
     * Returns the seed of the brush of the level tab.
     *
     * @return The seed, positive, {@code 1} by default.
     */
    int getBrushSeed()
    {
        return brushSeed;
    }

    /**
     * Sets the seed of the brush of the level tab.
     *
     * @param seed The seed, a negative value taken as {@code 0}.
     */
    void setBrushSeed(int seed)
    {
        brushSeed = Math.max(0, seed);
    }

    /**
     * Returns the recent projects.
     *
     * @return The projects, each the list of its folders, the most recent first (unmodifiable).
     */
    List<List<File>> getRecent()
    {
        return Collections.unmodifiableList(recent);
    }

    /**
     * Records a project as the most recent, removing it from its older place and the oldest beyond
     * {@link #RECENT_MAX}.
     *
     * @param folders The folders of the project (never {@code null}).
     */
    void addRecent(List<File> folders)
    {
        final List<File> project = List.copyOf(folders);
        for (int i = recent.size() - 1; i >= 0; i--)
        {
            if (recent.get(i).equals(project))
            {
                recent.remove(i);
            }
        }
        recent.add(0, project);
        while (recent.size() > RECENT_MAX)
        {
            recent.remove(recent.size() - 1);
        }
    }

    /**
     * Returns the sprite chosen for an object file in its tab (object-editors.md, "The object tab").
     *
     * @param object The object file (never {@code null}).
     * @return The sprite, {@code null} if none was chosen.
     */
    ObjectSprite getObjectSprite(File object)
    {
        return objectSprites.get(normalize(object));
    }

    /**
     * Keeps the sprite chosen for an object file in its tab, or forgets it.
     *
     * @param object The object file (never {@code null}).
     * @param sprite The sprite, {@code null} to forget the one chosen.
     */
    void setObjectSprite(File object, ObjectSprite sprite)
    {
        final File key = normalize(object);
        if (sprite == null)
        {
            objectSprites.remove(key);
        }
        else
        {
            objectSprites.put(key, sprite);
        }
    }

    /**
     * Writes the sprites chosen for object files.
     *
     * @param writer The writer, in the root object.
     */
    private void writeSprites(JsonWriter writer)
    {
        writer.name(MEMBER_OBJECT_SPRITES).beginArray();
        for (final Map.Entry<File, ObjectSprite> entry : objectSprites.entrySet())
        {
            writer.beginObject();
            writer.name(MEMBER_OBJECT).value(entry.getKey().getPath());
            writer.name(MEMBER_SHEET).value(entry.getValue().sheet().path());
            writer.name(MEMBER_ANIMATION).value(entry.getValue().animation());
            writer.endObject();
        }
        writer.endArray();
    }

    /**
     * Loads the members of a state file.
     *
     * @param root The root of the file.
     */
    private void load(JsonObject root)
    {
        if (root.has(MEMBER_THEME))
        {
            setTheme(root.get(MEMBER_THEME).asString());
        }
        width = readInt(root, MEMBER_WIDTH, width);
        height = readInt(root, MEMBER_HEIGHT, height);
        treeDivider = readInt(root, MEMBER_TREE_DIVIDER, treeDivider);
        problemsDivider = readInt(root, MEMBER_PROBLEMS_DIVIDER, problemsDivider);
        treeShown = readBoolean(root, MEMBER_TREE_SHOWN, treeShown);
        problemsShown = readBoolean(root, MEMBER_PROBLEMS_SHOWN, problemsShown);
        brushSeed = Math.max(0, readInt(root, MEMBER_BRUSH_SEED, brushSeed));
        grouped = readBoolean(root, MEMBER_GROUPED, grouped);
        setTextSize(readInt(root, MEMBER_TEXT_SIZE, textSize));
        maximized = readBoolean(root, MEMBER_MAXIMIZED, maximized);
        if (root.has(MEMBER_HIDDEN_KINDS))
        {
            readKinds(root.get(MEMBER_HIDDEN_KINDS).asArray());
        }
        if (root.has(MEMBER_RECENT))
        {
            final JsonArray projects = root.get(MEMBER_RECENT).asArray();
            final int count = Math.min(projects.size(), RECENT_MAX);
            for (int i = 0; i < count; i++)
            {
                recent.add(readProject(projects.get(i).asArray()));
            }
        }
        if (root.has(MEMBER_OBJECT_SPRITES))
        {
            final JsonArray sprites = root.get(MEMBER_OBJECT_SPRITES).asArray();
            for (int i = 0; i < sprites.size(); i++)
            {
                readSprite(sprites.get(i).asObject());
            }
        }
    }

    /**
     * Reads the kinds hidden; a name that is not a kind is ignored, as an unknown member is.
     *
     * @param names The names of the kinds.
     */
    private void readKinds(JsonArray names)
    {
        hiddenKinds.clear();
        for (int i = 0; i < names.size(); i++)
        {
            for (final FormatKind kind : FormatKind.values())
            {
                if (kind.name().equals(names.get(i).asString()))
                {
                    hiddenKinds.add(kind);
                }
            }
        }
    }

    /**
     * Reads a sprite chosen for an object file.
     *
     * @param sprite The object of the sprite.
     * @throws DefinitionException If a member is missing, of the wrong type, or not a valid key or name.
     */
    private void readSprite(JsonObject sprite)
    {
        final String object = readText(sprite, MEMBER_OBJECT);
        final String sheet = readText(sprite, MEMBER_SHEET);
        final String animation = readText(sprite, MEMBER_ANIMATION);
        try
        {
            setObjectSprite(new File(object), new ObjectSprite(new ResourceKey(sheet), animation));
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException refused = new DefinitionException(exception.getMessage(),
                                                                        null,
                                                                        sprite.getLine(),
                                                                        sprite.getColumn(),
                                                                        sprite.getPath());
            refused.initCause(exception);
            throw refused;
        }
    }

    /**
     * Returns an object file as the state keeps it.
     *
     * @param file The file.
     * @return The file, absolute and normalized.
     */
    private static File normalize(File file)
    {
        return file.getAbsoluteFile().toPath().normalize().toFile();
    }

    /**
     * Reads a text member that must be written.
     *
     * @param object The object.
     * @param member The member.
     * @return The text.
     * @throws DefinitionException If the member is missing or not a text.
     */
    private static String readText(JsonObject object, String member)
    {
        final JsonValue read = object.get(member);
        if (read == null)
        {
            throw new DefinitionException("Missing member " + member,
                                          null,
                                          object.getLine(),
                                          object.getColumn(),
                                          object.getPath());
        }
        return read.asString();
    }

    /**
     * Reads a project of the recent projects.
     *
     * @param folders The array of the paths of its folders.
     * @return The folders.
     */
    private static List<File> readProject(JsonArray folders)
    {
        final List<File> project = new ArrayList<>(folders.size());
        for (int i = 0; i < folders.size(); i++)
        {
            project.add(new File(folders.get(i).asString()));
        }
        return List.copyOf(project);
    }

    /**
     * Reads an integer member.
     *
     * @param root The root.
     * @param member The member.
     * @param value The value when absent.
     * @return The value.
     */
    private static int readInt(JsonObject root, String member, int value)
    {
        final JsonValue read = root.get(member);
        return read != null ? read.asInt() : value;
    }

    /**
     * Reads a boolean member.
     *
     * @param root The root.
     * @param member The member.
     * @param value The value when absent.
     * @return The value.
     */
    private static boolean readBoolean(JsonObject root, String member, boolean value)
    {
        final JsonValue read = root.get(member);
        return read != null ? read.asBoolean() : value;
    }
}
