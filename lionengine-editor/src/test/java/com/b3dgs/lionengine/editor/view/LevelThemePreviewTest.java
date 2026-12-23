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
package com.b3dgs.lionengine.editor.view;

import static java.nio.charset.StandardCharsets.UTF_8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the {@link LevelThemePreview} (REQ-RASTER-007, ADR-0441) on the day and dusk themes of the examples over a level
 * of the tiles of the raster examples: the theme built from the document, its sky and tiles drawn, the level chosen,
 * the second theme and the weight of the fade, the reload after a change followed or refused, the camera, the steps and
 * the refusals.
 */
final class LevelThemePreviewTest
{
    /** The folder of the resources of the examples. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                                  + "com/b3dgs/lionengine/examples");
    /** The key of the day theme. */
    private static final ResourceKey DAY = new ResourceKey("raster/theme/day.json");
    /** The key of the dusk theme. */
    private static final ResourceKey DUSK = new ResourceKey("raster/theme/dusk.json");
    /** The key of the level of the tests. */
    private static final ResourceKey LEVEL = new ResourceKey("test/level.json");
    /** The key of a theme of a palette of other source colors. */
    private static final ResourceKey OTHER = new ResourceKey("test/other.json");
    /** A level of 8 by 4 cells of 16 pixels, of the tileset of the raster examples. */
    private static final String LEVEL_TEXT = """
        {"format": "lionengine.level", "version": 1, "width": 8, "height": 4,
         "layers": [{"name": "ground", "tileset": "test/tileset.json",
                     "rows": [". . . . . . . .", ". . 2 2 . . . .", "1 1 1 1 1 1 1 1", "1 1 1 1 1 1 1 1"]}]}
        """;
    /** The tileset of the level: the four tiles of the raster examples. */
    private static final String TILESET_TEXT = """
        {"format": "lionengine.tileset", "version": 1, "image": "raster/tiles.png", "cellWidth": 16, "cellHeight": 16,
         "columns": 4, "rows": 1, "tiles": [{"tile": 0, "collision": "solid"}, {"tile": 1, "collision": "solid"},
                                            {"tile": 2, "collision": "solid"}, {"tile": 3, "collision": "solid"}]}
        """;
    /** A theme whose palette has other source colors than the tiles. */
    private static final String OTHER_TEXT = """
        {"format": "lionengine.theme", "version": 1,
         "gradation": {"palette": "raster/hero-palette.png", "colors": []}}
        """;
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Capacity of a frame. */
    private static final int CAPACITY = 1024;
    /** Pixels of the level: 8 cells of 16. */
    private static final int LEVEL_WIDTH = 128;
    /** Pixels of the level: 4 cells of 16. */
    private static final int LEVEL_HEIGHT = 64;
    /** The sky of the day, at the first line of the frame. */
    private static final int DAY_TOP = 0x1C3C8C;

    /**
     * Returns the colors of the sky bands of a frame, in the order they are drawn.
     *
     * @param buffer The frame.
     * @return The tints of the entries of the layer of the sky.
     */
    private static int[] sky(CommandBuffer buffer)
    {
        final int[] colors = new int[buffer.size()];
        int count = 0;
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < buffer.size(); rank++)
        {
            buffer.read(rank, command);
            if (command.getLayer() == Theme.SKY_LAYER)
            {
                colors[count++] = command.getTint();
            }
        }
        return Arrays.copyOf(colors, count);
    }

    /**
     * Counts the entries of the layers of the tiles.
     *
     * @param buffer The frame.
     * @return The count.
     */
    private static int tiles(CommandBuffer buffer)
    {
        int count = 0;
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < buffer.size(); entry++)
        {
            buffer.readEntry(entry, command);
            if (command.getLayer() >= LevelThemeMaps.LAYER)
            {
                count++;
            }
        }
        return count;
    }

    /** The backend of the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The frame. */
    private final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
    /** The registry. */
    private final EditorRegistry registry = new EditorRegistry();
    /** The resources: the examples and the files of the test. */
    private Resources resources;
    /** The preview. */
    private LevelThemePreview preview;
    /** The document of the preview. */
    private EditDocument document;

    /**
     * Creates the resources and the preview of the day theme.
     *
     * @throws IOException If the file of the day theme cannot be read.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        new EngineExtension().register(registry);
        final StreamProvider files = new StreamProvider();
        files.register(LEVEL, () -> new ByteArrayInputStream(LEVEL_TEXT.getBytes(UTF_8)));
        files.register(new ResourceKey("test/tileset.json"),
                       () -> new ByteArrayInputStream(TILESET_TEXT.getBytes(UTF_8)));
        files.register(OTHER, () -> new ByteArrayInputStream(OTHER_TEXT.getBytes(UTF_8)));
        resources = new Resources(files, new FileProvider(EXAMPLES));
        document = open(DAY);
        preview = new LevelThemePreview(document, registry, resources, backend.getTextureStore(), WIDTH, HEIGHT);
    }

    /**
     * Closes the preview.
     */
    @AfterEach
    void close()
    {
        preview.close();
    }

    /**
     * Opens the document of a theme file of the examples. The reader accepts every content: the preview is tested on
     * what it reads itself.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private EditDocument open(ResourceKey key) throws IOException
    {
        final EditFormat format = new EditFormat(ThemeLoader.FORMAT, ThemeLoader.getSchema(), (r, s, k) ->
        {
            // Accepted: the preview is tested on what it builds.
        });
        final byte[] bytes = Files.readAllBytes(new File(EXAMPLES, key.path()).toPath());
        return EditDocument.open(bytes, key, format, resources);
    }

    /**
     * Draws a frame.
     *
     * @return The frame, cleared before.
     */
    private CommandBuffer draw()
    {
        buffer.clear();
        preview.render(buffer, 0.0);
        return buffer;
    }

    /**
     * Test the theme is built from the document and drawn alone: the bands of its sky, from its top color, and no tile.
     */
    @Test
    void testTheme()
    {
        final int[] sky = sky(draw());

        assertNotNull(preview.getTheme());
        assertNull(preview.getFade());
        assertNull(preview.getSecondTheme());
        assertNull(preview.getRefusal());
        assertEquals(0, tiles(buffer));
        assertEquals(HEIGHT / 8, sky.length);
        assertEquals(0xFF000000 | DAY_TOP, sky[0]);
        assertEquals(WIDTH, preview.getFrameWidth());
        assertEquals(HEIGHT, preview.getFrameHeight());
        assertEquals(0, preview.getLevelWidth());
        assertEquals(0, preview.getLevelHeight());
    }

    /**
     * Test a level: its tiles drawn over the sky, in the colors of the gradation, the camera kept inside the level.
     */
    @Test
    void testLevel()
    {
        assertTrue(preview.setLevel(LEVEL, resources));

        assertEquals(LEVEL, preview.getLevel());
        assertEquals(LEVEL_WIDTH, preview.getLevelWidth());
        assertEquals(LEVEL_HEIGHT, preview.getLevelHeight());
        draw();
        final int all = tiles(buffer);
        assertTrue(all > 0);
        assertNotNull(preview.getTheme().getLinePalette());
        assertEquals(1, preview.getProgram().getRow(0));

        preview.setCamera(1000, 1000);
        assertEquals(LEVEL_WIDTH - WIDTH, preview.getCameraX());
        assertEquals(LEVEL_HEIGHT - HEIGHT, preview.getCameraLine());
        preview.setCamera(-5, -5);
        assertEquals(0, preview.getCameraX());
        assertEquals(0, preview.getCameraLine());
        draw();
        final int shown = tiles(buffer);
        assertTrue(shown > 0);

        assertTrue(preview.setLevel(null, null));
        assertNull(preview.getLevel());
        assertEquals(0, preview.getLevelWidth());
        assertEquals(0, tiles(draw()));
    }

    /**
     * Test the gradation follows the camera: the rows of the line program are those of the bands from the level line
     * shown, the same camera giving the same rows.
     */
    @Test
    void testGradationFollowsCamera()
    {
        assertTrue(preview.setLevel(LEVEL, resources));
        preview.setCamera(0, 0);
        draw();
        final int first = preview.getProgram().getRow(0);
        final int again = preview.getProgram().getRow(0);

        preview.setCamera(0, LEVEL_HEIGHT - HEIGHT);
        draw();

        assertEquals(1, first);
        assertEquals(first, again);
        assertEquals(1 + (LEVEL_HEIGHT - HEIGHT) / 16, preview.getProgram().getRow(0));
        assertEquals(LEVEL_HEIGHT - HEIGHT, preview.getProgram().getCameraY());
    }

    /**
     * Test a level that cannot be read: refused, the view unchanged, the refusal kept until the next success.
     */
    @Test
    void testLevelRefused()
    {
        assertTrue(preview.setLevel(LEVEL, resources));

        assertFalse(preview.setLevel(new ResourceKey("test/missing.json"), resources));
        assertNotNull(preview.getRefusal());
        assertEquals(LEVEL, preview.getLevel());
        assertEquals(LEVEL_WIDTH, preview.getLevelWidth());
        assertFalse(preview.setLevel(DAY, resources));
        assertNotNull(preview.getRefusal());
        assertThrows(IllegalArgumentException.class, () -> preview.setLevel(LEVEL, null));
        assertEquals(LEVEL, preview.getLevel());
        assertTrue(preview.setLevel(LEVEL, resources));
        assertNull(preview.getRefusal());
    }

    /**
     * Test the second theme and the weight: the fade built, the sky going from the day to the dusk, a weight outside
     * {@code [0, 1]} refused, the second theme taken back.
     */
    @Test
    void testFade()
    {
        assertTrue(preview.setLevel(LEVEL, resources));
        final int[] day = sky(draw()).clone();

        assertTrue(preview.setSecond(DUSK));

        assertEquals(DUSK, preview.getSecond());
        assertNotNull(preview.getFade());
        assertNotNull(preview.getSecondTheme());
        assertEquals(0.0, preview.getWeight());
        assertEquals(0, preview.getFade().getStep());
        assertEquals(day.length, sky(draw()).length);
        assertEquals(day[0], sky(draw())[0]);

        preview.setWeight(1.0);
        final int[] dusk = sky(draw()).clone();
        assertEquals(1.0, preview.getWeight());
        assertEquals(preview.getFade().getSteps(), preview.getFade().getStep());
        assertNotEquals(day[0], dusk[0]);
        assertTrue(tiles(buffer) > 0);

        preview.setWeight(0.5);
        final int[] middle = sky(draw()).clone();
        assertNotEquals(day[0], middle[0]);
        assertNotEquals(dusk[0], middle[0]);
        assertThrows(IllegalArgumentException.class, () -> preview.setWeight(1.5));
        assertThrows(IllegalArgumentException.class, () -> preview.setWeight(Double.NaN));

        assertTrue(preview.setSecond(null));
        assertNull(preview.getFade());
        assertNull(preview.getSecond());
        assertEquals(day[0], sky(draw())[0]);
        assertEquals(0.5, preview.getWeight());
    }

    /**
     * Test a second theme the fade refuses, or that is missing: nothing changes, the refusal is kept.
     */
    @Test
    void testSecondRefused()
    {
        assertTrue(preview.setSecond(DUSK));
        final Theme theme = preview.getTheme();

        assertFalse(preview.setSecond(OTHER));
        assertNotNull(preview.getRefusal());
        assertSame(theme, preview.getTheme());
        assertEquals(DUSK, preview.getSecond());
        assertFalse(preview.setSecond(new ResourceKey("test/missing.json")));
        assertNotNull(preview.getRefusal());
        assertNotNull(preview.getFade());
        assertTrue(preview.setSecond(DUSK));
        assertNull(preview.getRefusal());
    }

    /**
     * Test the reload after a change of the document: the sky follows, the level, the second theme and the weight
     * stay; a change the preview cannot build is refused and leaves the view as it was.
     *
     * @throws IOException If the file of a theme cannot be read.
     */
    @Test
    void testReload() throws IOException
    {
        assertTrue(preview.setLevel(LEVEL, resources));
        assertTrue(preview.setSecond(DUSK));
        preview.setWeight(0.5);
        final int before = sky(draw())[0];
        final Theme theme = preview.getTheme();

        document.apply(new OperationGroup(List.of(Operation.replace("/sky/stops/0/color", "#FF0000")), "sky"));
        assertTrue(preview.reload(document));

        assertNotSame(theme, preview.getTheme());
        assertNotEquals(before, sky(draw())[0]);
        assertEquals(LEVEL, preview.getLevel());
        assertEquals(DUSK, preview.getSecond());
        assertEquals(0.5, preview.getWeight());
        assertNotNull(preview.getFade());
        assertTrue(tiles(buffer) > 0);

        final Theme kept = preview.getTheme();
        document.apply(new OperationGroup(List.of(Operation.replace("/background", "test/missing.json")), "missing"));
        assertFalse(preview.reload(document));
        assertNotNull(preview.getRefusal());
        assertSame(kept, preview.getTheme());
        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());

        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));
        final EditDocument dusk = open(DUSK);
        assertThrows(IllegalArgumentException.class, () -> preview.reload(dusk));
    }

    /**
     * Test the steps: the background and the clocks advance, the animations of the tiles too.
     */
    @Test
    void testUpdate()
    {
        assertTrue(preview.setLevel(LEVEL, resources));
        assertTrue(preview.setSecond(DUSK));
        final double time = preview.getTheme().getTime();

        preview.update(0.5);

        assertEquals(time + 0.5, preview.getTheme().getTime(), 1.0E-9);
        assertTrue(preview.setSecond(null));
        preview.update(0.25);
        assertEquals(0.25, preview.getTheme().getTime(), 1.0E-9);
    }

    /**
     * Test the refusals of the creation, and the closed preview.
     */
    @Test
    void testRefusals()
    {
        final EditorRegistry reg = registry;
        final Resources files = resources;
        final EditDocument doc = document;
        final TextureStore textures = backend.getTextureStore();
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(null, reg, files, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(doc, null, files, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(doc, reg, null, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new LevelThemePreview(doc, reg, files, null, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(doc, reg, files, textures, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(doc, reg, files, textures, WIDTH, 0));

        preview.close();
        preview.close();
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
        assertThrows(IllegalStateException.class, () -> preview.render(buffer, 0.0));
        assertThrows(IllegalStateException.class, () -> preview.setSecond(null));
        assertThrows(IllegalStateException.class, () -> preview.setLevel(null, null));
        assertThrows(IllegalStateException.class, () -> preview.setWeight(0.0));
        assertThrows(IllegalStateException.class, () -> preview.setCamera(0, 0));
        assertThrows(IllegalStateException.class, () -> preview.reload(doc));
        assertThrows(IllegalStateException.class, preview::getTheme);
        assertThrows(IllegalStateException.class, preview::getFade);
        assertThrows(IllegalStateException.class, preview::getSecondTheme);
    }

    /**
     * Test the preview of a document that is not a theme is refused.
     */
    @Test
    void testNotATheme()
    {
        final EditFormat format = new EditFormat("lionengine.particles", new Schema(), (r, s, k) ->
        {
            // Accepted.
        });
        final byte[] text = "{\"format\": \"lionengine.particles\", \"version\": 1}".getBytes(UTF_8);
        final EditDocument other = EditDocument.open(text, new ResourceKey("test/particles.json"), format, resources);

        final TextureStore textures = backend.getTextureStore();
        assertThrows(IllegalArgumentException.class,
                     () -> new LevelThemePreview(other, registry, resources, textures, WIDTH, HEIGHT));
    }
}
