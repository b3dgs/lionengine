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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelDrawing;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the frames of sprite sheets drawn by the drawings of the game over the view of a level without display
 * (ADR-0450, issue #1397): the frame of an animation of several frames drawn at the place of its pivot through the
 * zoom, mirrored about its pivot; drawn in the order of the calls among the other calls; a missing sheet, animation or
 * frame drawing nothing and logged once; the sheets kept while the resources of the level are the same.
 */
final class LevelDrawingSpritesTest
{
    /** The key of the sheet file written beside the meadow. */
    private static final String SHEET = "sheets/runner.json";
    /** The side of a cell of the sheet, in pixels: one meter of the meadow, one of its cells. */
    private static final int SIDE = 32;
    /** The color of the cell 0 of the sheet: opaque red. */
    private static final int RED = 0xFFFF0000;
    /** The color of the cell 1 of the sheet: opaque green. */
    private static final int GREEN = 0xFF00FF00;
    /** The color of the left half of the cell 2 of the sheet: opaque blue. */
    private static final int BLUE = 0xFF0000FF;
    /** The color of the right half of the cell 2 of the sheet: opaque yellow. */
    private static final int YELLOW = 0xFFFFFF00;
    /** The color of the fills of the drawing: opaque magenta. */
    private static final int MAGENTA = 0xFFFF00FF;
    /** The sheet file: three cells in a row, the pivot at the bottom-left corner of a cell, an animation of three. */
    private static final String SHEET_TEXT = """
            {
              "format": "lionengine.sheet",
              "version": 1,
              "image": "sheets/runner.png",
              "cellWidth": 32,
              "cellHeight": 32,
              "pivotX": 0,
              "pivotY": 32,
              "animations": {
                "walk": {"frames": [1, 2, 0], "frameDuration": 0.1, "loop": "loop"}
              }
            }
            """;

    /** The sprite of the animation of three frames. */
    private static final ObjectSprite WALK = new ObjectSprite(new ResourceKey(SHEET), "walk");
    /** A sprite of a sheet that does not exist. */
    private static final ObjectSprite NO_SHEET = new ObjectSprite(new ResourceKey("sheets/none.json"), "walk");
    /** A sprite of an animation the sheet lacks. */
    private static final ObjectSprite NO_ANIMATION = new ObjectSprite(new ResourceKey(SHEET), "run");

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);
    /** The messages logged. */
    private final List<String> logged = new ArrayList<>();
    /** The errors logged with the messages, {@code null} for none. */
    private final List<Throwable> errors = new ArrayList<>();
    /** The pen of the last call. */
    private LevelPen last;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Writes the sheet and its image beside the meadow: the cell 0 red, the cell 1 green, the cell 2 blue on its left
     * half and yellow on its right half.
     *
     * @param folder The resource root of the meadow.
     * @throws IOException If a file cannot be written.
     */
    private static void writeSheet(Path folder) throws IOException
    {
        final Path sheets = folder.resolve("sheets");
        Files.createDirectories(sheets);
        final BufferedImage image = new BufferedImage(SIDE * 3, SIDE, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        g.setColor(new Color(RED, true));
        g.fillRect(0, 0, SIDE, SIDE);
        g.setColor(new Color(GREEN, true));
        g.fillRect(SIDE, 0, SIDE, SIDE);
        g.setColor(new Color(BLUE, true));
        g.fillRect(SIDE * 2, 0, SIDE / 2, SIDE);
        g.setColor(new Color(YELLOW, true));
        g.fillRect(SIDE * 2 + SIDE / 2, 0, SIDE / 2, SIDE);
        g.dispose();
        ImageIO.write(image, "png", sheets.resolve("runner.png").toFile());
        Files.writeString(folder.resolve(SHEET), SHEET_TEXT, StandardCharsets.UTF_8);
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, with the sheet beside it and a drawing.
     *
     * @param temp The folder of the copy.
     * @param drawing The drawing of the game.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp, LevelDrawing drawing) throws IOException
    {
        registry.getLevels().addDrawing((shown, pen) ->
        {
            last = pen;
            drawing.draw(shown, pen);
        });
        final File level = LevelFiles.copyMeadow(temp);
        writeSheet(temp);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, dialogs.getCalls()::toString);
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getView().iterate();
        tab.getCanvas().getOverlay().getGame().getLog().setSink((level1, message, error) ->
        {
            assertSame(LogLevel.WARNING, level1);
            logged.add(message.toString());
            errors.add(error);
        });
        return tab;
    }

    /**
     * Returns the color at a point of a cell of the meadow.
     *
     * @param tab The tab.
     * @param image The image painted.
     * @param column The column of the cell.
     * @param quarter The quarter of the width of the cell, from {@code 1} at the left to {@code 3} at the right.
     * @return The color at that point, in the middle of the height of the cell.
     */
    private static int colorAt(LevelTab tab, BufferedImage image, int column, int quarter)
    {
        final Rectangle cell = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), column, 0);
        return image.getRGB(cell.x + cell.width * quarter / 4, cell.y + cell.height / 2);
    }

    /**
     * Test the frames: each frame of the animation drawn with its pivot at its position, through the zoom, one meter
     * of the meadow for a cell of the sheet; mirrored about its pivot; the order of the calls kept with the fills.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFrames(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, (shown, pen) ->
        {
            pen.sprite(WALK, 0, 1.0, 0.0, false);
            pen.sprite(WALK, 1, 2.0, 0.0, false);
            pen.sprite(WALK, 1, 4.0, 0.0, true);
            pen.sprite(WALK, 2, 5.0, 0.0, false);
            pen.setColor(MAGENTA);
            pen.fillRectangle(5.0, 0.0, 0.5, 1.0);
            pen.fillRectangle(6.0, 0.0, 1.0, 1.0);
            pen.setColor(0);
            pen.sprite(WALK, 2, 7.0, 1.0, false);
        });
        final BufferedImage image = LevelFiles.paint(tab);
        assertNull(tab.getCanvas().getOverlay().getGame().getFailure());
        assertEquals(GREEN, colorAt(tab, image, 1, 2), "frame 0: the cell 1");
        assertEquals(BLUE, colorAt(tab, image, 2, 1), "frame 1: the cell 2");
        assertEquals(YELLOW, colorAt(tab, image, 2, 3));
        assertEquals(YELLOW, colorAt(tab, image, 3, 1), "mirrored about its pivot, left of it");
        assertEquals(BLUE, colorAt(tab, image, 3, 3));
        assertEquals(MAGENTA, colorAt(tab, image, 5, 1), "a fill after the frame drawn over it");
        assertEquals(RED, colorAt(tab, image, 5, 3), "frame 2: the cell 0");
        assertEquals(MAGENTA, colorAt(tab, image, 6, 2));

        final Rectangle above = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), 7, 1);
        assertEquals(RED,
                     image.getRGB(above.x + above.width / 2, above.y + above.height / 2),
                     "drawn whatever the color");
        assertEquals(1, tab.getCanvas().getOverlay().getGame().getSprites().getCount());
        assertTrue(logged.isEmpty(), logged::toString);

        tab.getPreview().setZoom(2);
        tab.getView().iterate();
        final BufferedImage zoomed = LevelFiles.paint(tab);
        assertEquals(GREEN, colorAt(tab, zoomed, 1, 2), "at the zoom of the view");
        assertEquals(YELLOW, colorAt(tab, zoomed, 3, 1));
    }

    /**
     * Test what does not exist: a sheet, an animation, a frame after the last and before the first; nothing drawn and
     * each logged once over two paints, the drawing going on; a {@code null} sprite refused, the drawing skipped; the
     * pen refused outside a drawing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testMissing(@TempDir Path temp) throws IOException
    {
        final boolean[] broken = new boolean[1];
        final LevelTab tab = open(temp, (shown, pen) ->
        {
            pen.sprite(NO_SHEET, 0, 1.0, 0.0, false);
            pen.sprite(NO_ANIMATION, 0, 2.0, 0.0, false);
            pen.sprite(WALK, 3, 3.0, 0.0, false);
            pen.sprite(WALK, -1, 4.0, 0.0, false);
            pen.sprite(WALK, 0, 5.0, 0.0, false);
            if (broken[0])
            {
                pen.sprite(null, 0, 0.0, 0.0, false);
            }
        });
        final BufferedImage image = LevelFiles.paint(tab);
        LevelFiles.paint(tab);
        for (int column = 1; column < 5; column++)
        {
            assertNotEquals(GREEN, colorAt(tab, image, column, 2));
        }
        assertEquals(GREEN, colorAt(tab, image, 5, 2), "the drawing goes on");
        assertNull(tab.getCanvas().getOverlay().getGame().getFailure());
        assertEquals(4, logged.size(), logged::toString);
        assertTrue(logged.get(0).startsWith(PenSprites.NO_SHEET + "sheets/none.json: "), logged.get(0));
        assertEquals(PenSprites.NO_ANIMATION + SHEET + ": run", logged.get(1));
        assertEquals(PenSprites.NO_FRAME + SHEET + ": walk: 3", logged.get(2));
        assertEquals(PenSprites.NO_FRAME + SHEET + ": walk: -1", logged.get(3));
        assertNotNull(errors.get(0), "the refusal of the sheet logged with it");
        assertNull(errors.get(1));

        broken[0] = true;
        LevelFiles.paint(tab);
        assertEquals("Sprite must not be null", tab.getCanvas().getOverlay().getGame().getFailure());
        final LevelPen pen = last;
        assertThrows(IllegalStateException.class, () -> pen.sprite(WALK, 0, 0.0, 0.0, false));
    }

    /**
     * Test the sheets kept: read once while the resources of the level are the same, read again once the level
     * changed.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testKept(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, (shown, pen) -> pen.sprite(WALK, 0, 1.0, 0.0, false));
        LevelFiles.paint(tab);
        final PenSprites sprites = tab.getCanvas().getOverlay().getGame().getSprites();
        final PenSheet sheet = sprites.getSheet(WALK.sheet());
        LevelFiles.paint(tab);
        assertSame(sheet, sprites.getSheet(WALK.sheet()), "kept while the level is the same");

        assertTrue(tab.post(edits -> edits.setCells(0, List.of(new LevelEdits.Cell(5, 0, 0, 0)))));
        tab.getView().iterate();
        final BufferedImage image = LevelFiles.paint(tab);
        assertNotSame(sheet, sprites.getSheet(WALK.sheet()), "read again once the level changed");
        assertEquals(GREEN, colorAt(tab, image, 1, 2));

        sprites.setResources(new Resources());
        assertEquals(0, sprites.getCount());
    }

    /**
     * Test a tile: its picture over the cell where it is drawn, as the map draws it; a tileset that does not exist and
     * tiles it lacks draw nothing, each logged once over two paints.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTiles(@TempDir Path temp) throws IOException
    {
        final ResourceKey tileset = new ResourceKey("tilemap/tileset/meadow.json");
        final ResourceKey none = new ResourceKey("tilemap/tileset/none.json");
        final int column = 3;
        final LevelTab tab = open(temp, (shown, pen) ->
        {
            pen.tile(tileset, 1, column, 0.0);
            pen.tile(none, 0, 0.0, 0.0);
            pen.tile(tileset, -1, 0.0, 0.0);
            pen.tile(tileset, 100_000, 0.0, 0.0);
        });
        LevelFiles.paint(tab);
        final BufferedImage image = LevelFiles.paint(tab);
        final PenTiles tiles = tab.getCanvas().getOverlay().getGame().getSprites().getTiles(tileset, 1);

        assertNull(tab.getCanvas().getOverlay().getGame().getFailure());
        final int left = tiles.grid().margin() + tiles.grid().cellWidth() + tiles.grid().spacing();
        final int expected = tiles.image().getRGB(left + SIDE / 4, tiles.grid().margin() + SIDE / 2);
        assertEquals(expected, colorAt(tab, image, column, 1));
        assertEquals(3, logged.size(), logged::toString);
        assertTrue(logged.get(0).startsWith(PenSprites.NO_TILES + none.path()), logged::toString);
        assertTrue(logged.get(1).startsWith(PenSprites.NO_TILE + tileset.path()), logged::toString);
    }
}
