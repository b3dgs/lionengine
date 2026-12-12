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
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The editor's own state (desktop-editor.md decision 11, ADR-0361 decision 10, ADR-0363): the theme, the layout of the
 * panels, the size of the window and the recent projects, kept in a file a game never loads, in the per-user folder
 * {@code <user home>/.lionengine/editor/}, never in a project (REQ-EDIT-001).
 *
 * <p>
 * The file is JSON written by the {@link JsonWriter} of {@code core}, its root an object with the members
 * {@code format} ({@value #FORMAT}), {@code version}, {@code theme}, {@code width}, {@code height},
 * {@code treeDivider}, {@code problemsDivider}, {@code treeShown}, {@code problemsShown} and {@code recent} (an array
 * of projects, each an array of the paths of its folders, the most recent first, at most {@value #RECENT_MAX}). A
 * member absent keeps its default; a member not known is ignored. Not thread-safe: used on the Swing event thread.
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
    /** The default width of the window, in pixels. */
    static final int DEFAULT_WIDTH = 1280;
    /** The default height of the window, in pixels. */
    static final int DEFAULT_HEIGHT = 800;
    /** The default position of the divider of the file tree from the left, in pixels. */
    static final int DEFAULT_TREE_DIVIDER = 280;
    /** The default position of the divider of the problems from the top, in pixels. */
    static final int DEFAULT_PROBLEMS_DIVIDER = 560;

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
    /** The member of the recent projects. */
    private static final String MEMBER_RECENT = "recent";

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
    private boolean problemsShown = true;
    /** The recent projects, the most recent first. */
    private final List<List<File>> recent = new ArrayList<>();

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
        if (root.has(MEMBER_RECENT))
        {
            final JsonArray projects = root.get(MEMBER_RECENT).asArray();
            final int count = Math.min(projects.size(), RECENT_MAX);
            for (int i = 0; i < count; i++)
            {
                recent.add(readProject(projects.get(i).asArray()));
            }
        }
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
