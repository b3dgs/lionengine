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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the {@link EditorState}: the defaults, the file written and read again, the recent projects, the sprites chosen
 * for object files, and the files refused (desktop-editor.md, "Files and formats", ADR-0363, object-editors.md, "The
 * object tab", ADR-0375).
 */
final class EditorStateTest
{
    /** A width. */
    private static final int WIDTH = 900;
    /** A height. */
    private static final int HEIGHT = 700;
    /** A divider. */
    private static final int TREE = 200;
    /** A divider. */
    private static final int PROBLEMS = 400;
    /** The beginning of a state file with sprites, before the members of a sprite. */
    private static final String SPRITES = "{\"format\": \"" + EditorState.FORMAT + "\", \"objectSprites\": [{";

    /**
     * Test the defaults, given when the file does not exist, and the per-user folder.
     *
     * @param temp A folder.
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testDefaults(@TempDir Path temp) throws IOException
    {
        final EditorState state = EditorState.read(temp.resolve(EditorState.FILE).toFile());

        assertEquals(EditorState.LIGHT, state.getTheme());
        assertEquals(EditorState.DEFAULT_WIDTH, state.getWidth());
        assertEquals(EditorState.DEFAULT_HEIGHT, state.getHeight());
        assertEquals(EditorState.DEFAULT_TREE_DIVIDER, state.getTreeDivider());
        assertEquals(EditorState.DEFAULT_PROBLEMS_DIVIDER, state.getProblemsDivider());
        assertTrue(state.isTreeShown());
        assertFalse(state.isProblemsShown());
        assertFalse(state.isMaximized());
        assertFalse(state.isGrouped());
        assertEquals(EditorState.TEXT_SIZES.get(0).intValue(), state.getTextSize());
        assertEquals(Set.of(FormatKind.TECHNICAL), state.getHiddenKinds());
        assertEquals(1, state.getBrushSeed());
        assertEquals(List.of(), state.getRecent());
        assertEquals(new File(new File(System.getProperty("user.home"), ".lionengine"), "editor"),
                     EditorState.getFolder());
    }

    /**
     * Test a state written, its folder created, then read again.
     *
     * @param temp A folder.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testWriteRead(@TempDir Path temp) throws IOException
    {
        final File file = temp.resolve("user").resolve(EditorState.FILE).toFile();
        final EditorState state = new EditorState();
        state.setTheme(EditorState.DARK);
        state.setSize(WIDTH, HEIGHT);
        state.setDividers(TREE, PROBLEMS);
        state.setShown(false, true);
        state.setBrushSeed(WIDTH);
        state.addRecent(List.of(new File("a"), new File("b")));
        state.addRecent(List.of(new File("c")));

        state.write(file);
        final EditorState read = EditorState.read(file);

        assertEquals(EditorState.DARK, read.getTheme());
        assertEquals(WIDTH, read.getWidth());
        assertEquals(HEIGHT, read.getHeight());
        assertEquals(TREE, read.getTreeDivider());
        assertEquals(PROBLEMS, read.getProblemsDivider());
        assertFalse(read.isTreeShown());
        assertTrue(read.isProblemsShown());
        assertEquals(WIDTH, read.getBrushSeed());
        assertEquals(List.of(List.of(new File("c")), List.of(new File("a"), new File("b"))), read.getRecent());
        assertTrue(Files.readString(file.toPath(), StandardCharsets.UTF_8).contains("\"format\""));
    }

    /**
     * Test the recent projects: the most recent first, each once, at most {@link EditorState#RECENT_MAX}.
     */
    @Test
    void testRecent()
    {
        final EditorState state = new EditorState();
        final List<List<File>> expected = new ArrayList<>();
        for (int i = 0; i <= EditorState.RECENT_MAX; i++)
        {
            final List<File> project = List.of(new File("p" + i));
            state.addRecent(project);
            expected.add(0, project);
        }
        final List<File> again = List.of(new File("p" + 2));
        state.addRecent(again);
        expected.removeIf(again::equals);
        expected.add(0, again);

        assertEquals(expected.subList(0, EditorState.RECENT_MAX), state.getRecent());
        state.setTheme("other");
        assertEquals(EditorState.LIGHT, state.getTheme());
    }

    /**
     * Test the files refused: not JSON, another format, a member of the wrong type; a file without the members keeps
     * the defaults.
     *
     * @param temp A folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        final File file = temp.resolve(EditorState.FILE).toFile();
        final Path path = file.toPath();

        Files.writeString(path, "{", StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));
        Files.writeString(path, "{\"format\": \"other\"}", StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));
        Files.writeString(path, "{\"version\": 1}", StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));
        Files.writeString(path, "{\"format\": \"" + EditorState.FORMAT + "\", \"width\": \"wide\"}",
                          StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));

        Files.writeString(path, "{\"format\": \"" + EditorState.FORMAT + "\", \"other\": 1}", StandardCharsets.UTF_8);
        assertEquals(EditorState.DEFAULT_WIDTH, EditorState.read(file).getWidth());
    }

    /**
     * Test the sprites chosen for object files: kept by the absolute and normalized file, forgotten, written and read
     * again.
     *
     * @param temp A folder.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testObjectSprites(@TempDir Path temp) throws IOException
    {
        final EditorState state = new EditorState();
        final File hero = temp.resolve("objects").resolve("hero.json").toFile();
        final File crate = temp.resolve("objects").resolve("crate.json").toFile();
        final ObjectSprite walk = new ObjectSprite(new ResourceKey("hero.json"), "walk");
        final ObjectSprite open = new ObjectSprite(new ResourceKey("sheets/crate.json"), "open");

        assertNull(state.getObjectSprite(hero));
        state.setObjectSprite(hero, walk);
        state.setObjectSprite(crate, open);
        assertEquals(walk, state.getObjectSprite(temp.resolve("objects").resolve("..").resolve("objects/hero.json")
                                                     .toFile()));
        state.setObjectSprite(crate, null);
        assertNull(state.getObjectSprite(crate));
        state.setObjectSprite(crate, open);

        final File file = temp.resolve(EditorState.FILE).toFile();
        state.write(file);
        final EditorState read = EditorState.read(file);

        assertEquals(walk, read.getObjectSprite(hero));
        assertEquals(open, read.getObjectSprite(crate));
    }

    /**
     * Test the sprites refused: a member missing, a member of the wrong type, an animation empty.
     *
     * @param temp A folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSpritesRefused(@TempDir Path temp) throws IOException
    {
        final File file = temp.resolve(EditorState.FILE).toFile();
        final Path path = file.toPath();

        Files.writeString(path, SPRITES + "\"object\": \"a.json\", \"sheet\": \"b.json\"}]}", StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));
        Files.writeString(path, SPRITES + "\"object\": 1, \"sheet\": \"b.json\", \"animation\": \"c\"}]}",
                          StandardCharsets.UTF_8);
        assertThrows(DefinitionException.class, () -> EditorState.read(file));
        Files.writeString(path, SPRITES + "\"object\": \"a.json\", \"sheet\": \"b.json\", \"animation\": \"\"}]}",
                          StandardCharsets.UTF_8);
        final DefinitionException refused = assertThrows(DefinitionException.class, () -> EditorState.read(file));
        assertInstanceOf(IllegalArgumentException.class, refused.getCause(), refused.getMessage());
    }
}
