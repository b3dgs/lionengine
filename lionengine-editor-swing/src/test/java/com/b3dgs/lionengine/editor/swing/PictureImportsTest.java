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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Test the import of a level from a picture from the menu without display (REQ-EDIT-016, ADR-0438): the questions,
 * the report with the cells not found, the project opened again and the level opened; a cancel at each question and
 * a refusal write nothing.
 */
final class PictureImportsTest
{
    /** The side of a cell of the tileset of the auto-tiling, in pixels. */
    private static final int CELL = 16;
    /** The picture imported. */
    private static final String PICTURE = "path.png";
    /** The level written. */
    private static final String LEVEL = "path.json";
    /** The question of the tile size, as recorded by the dialogs. */
    private static final String TILE_SIZE = "text " + LevelImports.TILE_SIZE + " " + TileMap.DEFAULT_TILE_SIZE;
    /** The question of the tolerance, as recorded by the dialogs. */
    private static final String TOLERANCE = "text " + PictureImports.TOLERANCE + " 0";
    /** The question of the background, as recorded by the dialogs. */
    private static final String BACKGROUND = "text " + PictureImports.BACKGROUND + " ";
    /** The choice of a picture, as recorded by the dialogs. */
    private static final String FILE_PNG = "file png";
    /** The choice of a tileset, as recorded by the dialogs. */
    private static final String FILE_JSON = "file json";
    /** The prefix of an error, as recorded by the dialogs. */
    private static final String ERROR = "error ";

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), dialogs);

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Writes the tileset of the auto-tiling and a picture of three cells drawn with it, red, blue and a color it does
     * not have, then opens the project.
     *
     * @param temp The folder of the project.
     * @return The picture.
     * @throws IOException If a file cannot be written.
     */
    private File open(Path temp) throws IOException
    {
        LevelFiles.writePath(temp);
        final BufferedImage image = new BufferedImage(CELL * 3, CELL, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        final Color[] colors =
        {
            Color.RED, Color.BLUE, Color.MAGENTA
        };
        for (int i = 0; i < colors.length; i++)
        {
            g.setColor(colors[i]);
            g.fillRect(i * CELL, 0, CELL, CELL);
        }
        g.dispose();
        final File picture = temp.resolve(PICTURE).toFile();
        ImageIO.write(image, "png", picture);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        assertTrue(shell.openProject(List.of(temp.toFile())));
        return picture;
    }

    /**
     * Test the import from the menu: the questions, the report with the cell not found, the level written into the
     * project and opened, the tiles found.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testImport(@TempDir Path temp) throws IOException
    {
        final EditorMenus menus = new EditorMenus(shell, InputEvent.CTRL_DOWN_MASK, false, () ->
        {
            // No quit
        }, name ->
        {
            // No theme
        });
        shell.setChanged(menus::update);
        assertFalse(menus.getItem(EditorMenus.IMPORT_PICTURE).isEnabled());
        final File picture = open(temp);
        assertTrue(menus.getItem(EditorMenus.IMPORT_PICTURE).isEnabled());
        dialogs.setFiles(picture, temp.resolve(LevelFiles.PATH_TILESET).toFile());
        dialogs.setTexts("1.0", "0", "");
        dialogs.setImport(null, temp.toFile());

        menus.getItem(EditorMenus.IMPORT_PICTURE).doClick(0);

        final List<String> calls = dialogs.getCalls();
        assertEquals(List.of(FILE_PNG, FILE_JSON, TILE_SIZE, TOLERANCE, BACKGROUND, "importFolder auto"),
                     calls.subList(0, 6),
                     calls::toString);
        final String report = calls.get(6);
        assertTrue(report.startsWith("report Imported " + PICTURE + " into "), report);
        assertTrue(report.contains("1 cells not found."), report);
        assertTrue(report.endsWith("Cell 2, 0 not found at 32, 0"), report);
        final File level = Projects.getFile(temp, LEVEL);
        assertTrue(level.isFile());
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, calls::toString);
        final TileLayer layer = (TileLayer) new LevelEdits(shell.getWorkspace().getDocument(level).getRoot()).getLevel()
                                                                                                           .layers()
                                                                                                           .get(0);
        assertEquals(0, layer.getTile(0, 0));
        assertEquals(2, layer.getTile(1, 0));
        assertEquals(TileMap.EMPTY, layer.getTile(2, 0));
    }

    /**
     * Test the cancels: nothing asked after a cancel, nothing written; no import without a project.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testCancel(@TempDir Path temp) throws IOException
    {
        assertFalse(shell.importPicture());
        assertTrue(dialogs.getCalls().isEmpty());
        final File picture = open(temp);
        final File tileset = temp.resolve(LevelFiles.PATH_TILESET).toFile();
        assertFalse(shell.importPicture());
        assertEquals(List.of(FILE_PNG), dialogs.getCalls());

        final List<List<String>> asked = List.of(List.of(FILE_PNG, FILE_JSON),
                                                 List.of(FILE_PNG, FILE_JSON, TILE_SIZE),
                                                 List.of(FILE_PNG, FILE_JSON, TILE_SIZE, TOLERANCE),
                                                 List.of(FILE_PNG, FILE_JSON, TILE_SIZE, TOLERANCE, BACKGROUND),
                                                 List.of(FILE_PNG,
                                                         FILE_JSON,
                                                         TILE_SIZE,
                                                         TOLERANCE,
                                                         BACKGROUND,
                                                         "importFolder auto"));
        final List<String> texts = List.of("1.0", "0", "");
        for (int i = 0; i < asked.size(); i++)
        {
            dialogs.getCalls().clear();
            dialogs.setFiles(i == 0 ? new File[]
            {
                picture
            } : new File[]
            {
                picture, tileset
            });
            dialogs.setTexts(texts.subList(0, Math.max(0, Math.min(texts.size(), i - 1))).toArray(String[]::new));
            assertFalse(shell.importPicture());
            assertEquals(asked.get(i), dialogs.getCalls());
        }
        assertFalse(Files.exists(temp.resolve(LEVEL)));
    }

    /**
     * Test the refusals, shown as errors, nothing written: a tile size, a tolerance and a background that are not
     * numbers or colors, a tolerance out of range, a picture that is not a PNG.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        final File picture = open(temp);
        final File tileset = temp.resolve(LevelFiles.PATH_TILESET).toFile();
        dialogs.setImport(null, temp.toFile());
        final List<List<String>> typed = List.of(List.of("abc", "0", ""),
                                                 List.of("1.0", "abc", ""),
                                                 List.of("1.0", "0", "red"),
                                                 List.of("1.0", "0", "#zz"),
                                                 List.of("1.0", "300", ""));
        for (final List<String> texts : typed)
        {
            dialogs.getCalls().clear();
            dialogs.setFiles(picture, tileset);
            dialogs.setTexts(texts.toArray(String[]::new));
            assertFalse(shell.importPicture());
            final String last = dialogs.getCalls().get(dialogs.getCalls().size() - 1);
            assertTrue(last.startsWith(ERROR + LevelImports.REFUSED), dialogs.getCalls()::toString);
        }
        dialogs.getCalls().clear();
        dialogs.setFiles(tileset, tileset);
        dialogs.setTexts("1.0", "0", "#000000");
        assertFalse(shell.importPicture());
        final String last = dialogs.getCalls().get(dialogs.getCalls().size() - 1);
        assertTrue(last.startsWith(ERROR + LevelImports.REFUSED), dialogs.getCalls()::toString);
        assertFalse(Files.exists(temp.resolve(LEVEL)));
    }
}
