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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JSplitPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelThemePreview;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.ThemeColors;
import com.b3dgs.lionengine.scenery.ThemeLoader;

/**
 * Test the tab of a theme file without display (REQ-RASTER-007, ADR-0441): the inspector beside the view of the preview
 * and the grid of the colors, the level and the second theme chosen, the slider of the fade changing the frame, the
 * generator applying one group undone and redone as one, its refusals and cancellations, the drag of the camera and the
 * view closed with its tab.
 */
final class LevelThemeTabTest
{
    /** The folder of the resources of the examples. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                                  + "com/b3dgs/lionengine/examples");
    /** The files of the examples a project of the day and dusk themes needs. */
    private static final List<String> FILES = List.of("raster/tiles.png",
                                                      "raster/tiles-palette.png",
                                                      "raster/hero-palette.png",
                                                      "raster/theme/day.json",
                                                      "raster/theme/day-hills.json",
                                                      "raster/theme/dusk.json",
                                                      "raster/theme/dusk-clouds.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png",
                                                      "graphics/water/pond.json",
                                                      "graphics/water/pond-raised.json");
    /** The key of the day theme. */
    private static final String DAY = "raster/theme/day.json";
    /** The key of the dusk theme. */
    private static final String DUSK = "raster/theme/dusk.json";
    /** The key of the level. */
    private static final String LEVEL = "test/level.json";
    /** A level of 8 by 4 cells of 16 pixels, of the tiles of the raster examples. */
    private static final String LEVEL_TEXT = """
        {"format": "lionengine.level", "version": 1, "width": 8, "height": 4,
         "layers": [{"name": "ground", "tileset": "test/tileset.json",
                     "rows": [". . . . . . . .", ". . 2 2 . . . .", "1 1 1 1 1 1 1 1", "1 1 1 1 1 1 1 1"]}]}
        """;
    /** The tileset of the level. */
    private static final String TILESET_TEXT = """
        {"format": "lionengine.tileset", "version": 1, "image": "raster/tiles.png", "cellWidth": 16, "cellHeight": 16,
         "columns": 4, "rows": 1, "tiles": [{"tile": 0, "collision": "solid"}, {"tile": 1, "collision": "solid"},
                                            {"tile": 2, "collision": "solid"}, {"tile": 3, "collision": "solid"}]}
        """;
    /** The key of a theme of a palette of other source colors. */
    private static final String OTHER = "test/other.json";
    /** The theme of a palette of other source colors than the tiles. */
    private static final String OTHER_TEXT = """
        {"format": "lionengine.theme", "version": 1,
         "gradation": {"palette": "raster/hero-palette.png", "colors": []}}
        """;
    /** The key of a theme without sky nor gradation. */
    private static final String EMPTY = "test/empty.json";
    /** A theme without sky nor gradation. */
    private static final String EMPTY_TEXT = "{\"format\": \"lionengine.theme\", \"version\": 1, \"steps\": 8}";
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The key colors and sizes of a generation, in the order the questions are asked, the depth left out. */
    private static final String[] ANSWERS =
    {
        "raster/tiles-palette.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "96", "128"
    };
    /** The sky top of the generation at 4 bits. */
    private static final String QUANTIZED_TOP = "#224488";
    /** Sky top of the day: the first pixel of its frame. */
    private static final int DAY_TOP = 0xFF1C3C8C;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), new EditorState(), dialogs);
    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Copies the files of the project, writes the level, and opens the day theme in the shell.
     *
     * @param temp The folder of the project.
     * @return The day theme file.
     * @throws IOException If a file cannot be copied.
     */
    private File open(Path temp) throws IOException
    {
        for (final String path : FILES)
        {
            final Path target = temp.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        Files.createDirectories(temp.resolve("test"));
        Files.writeString(temp.resolve(LEVEL), LEVEL_TEXT, UTF_8);
        Files.writeString(temp.resolve("test/tileset.json"), TILESET_TEXT, UTF_8);
        Files.writeString(temp.resolve(OTHER), OTHER_TEXT, UTF_8);
        Files.writeString(temp.resolve(EMPTY), EMPTY_TEXT, UTF_8);
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        final File day = Projects.getFile(temp, DAY);
        shell.openFile(day);
        tab(day).getView().setSize(EditorRegistry.DEFAULT_LOGICAL_WIDTH, EditorRegistry.DEFAULT_LOGICAL_HEIGHT);
        return day;
    }

    /**
     * Returns the tab of a file.
     *
     * @param file The theme file.
     * @return The tab.
     */
    private LevelThemeTab tab(File file)
    {
        return LevelThemeTab.of(shell.getTabs().getContent(file));
    }

    /**
     * Runs frames of 60 Hz on a view.
     *
     * @param tab The tab.
     * @param frames The number of frames.
     */
    private void run(LevelThemeTab tab, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Returns the document of a file.
     *
     * @param file The file.
     * @return The document.
     */
    private EditDocument document(File file)
    {
        return shell.getWorkspace().getDocument(file);
    }

    /**
     * Returns the color of the first stop of the sky of a document.
     *
     * @param document The document.
     * @return The text of the color.
     */
    private static String skyTop(EditDocument document)
    {
        return document.getRoot()
                       .get("sky")
                       .asObject()
                       .get("stops")
                       .asArray()
                       .get(0)
                       .asObject()
                       .get("color")
                       .asString();
    }

    /**
     * Test the tab: the inspector beside the view, the grid of the colors, the controls, the view iterated by the timer
     * of the shell and drawing the sky of the theme; the table of the tabs gives a theme tab for the theme format.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPreview(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final JComponent content = shell.getTabs().getContent(day);
        final LevelThemeTab tab = tab(day);

        assertNotNull(tab);
        assertSame(tab, TabContents.getTab(content));
        assertNull(SheetTab.of(content));
        assertEquals(LevelThemeTab.NAME_THEME, content.getName());
        assertTrue(((JSplitPane) content).getDividerLocation() > 0, "The inspector must have a width");
        assertNotNull(TabContents.getInspector(content));
        assertNotNull(KindsFile.find(content, PreviewPane.NAME_VIEW));
        assertNotNull(KindsFile.find(content, LevelThemeTab.NAME_CONTROLS));
        assertNotNull(KindsFile.find(content, LevelThemeGrid.NAME_GRID));
        assertNotNull(KindsFile.find(content, LevelThemeControls.NAME_FADE));
        assertNull(KindsFile.find(content, ViewControls.NAME_ZOOM));
        assertEquals(1, shell.getViews().size());
        assertTrue(shell.getViews().isRunning());
        assertFalse(tab.getRefusal().isVisible());
        assertFalse(tab.getControls().getFade().isEnabled());
        assertTrue(TabContents.hasPreview(shell.getWorkspace().getRegistry(), document(day)));
        assertEquals(ThemeLoader.FORMAT, document(day).getFormat());

        run(tab, 3);
        final BufferedImage frame = tab.getView().getFrame();
        assertEquals(DAY_TOP, frame.getRGB(0, 0));
    }

    /**
     * Test the grid of the colors: the stops of the sky, the source colors, and the colors of each band of the
     * gradation as the line palette of the theme gives them.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGrid(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeGrid grid = tab(day).getGrid();

        assertArrayEquals(new int[]
        {
            0x1C3C8C, 0x68A8E8, 0xC8E0F0
        }, grid.getSkyColors());
        assertEquals(8, grid.getSourceColors().length);
        assertEquals(0x60B048, grid.getSourceColors()[4]);
        assertEquals(0x78C850, grid.getBandColors(4)[0]);
        assertEquals(0x3C7830, grid.getBandColors(4)[grid.getBandColors(4).length - 1]);
        assertNotNull(grid.getToolTipText(new MouseEvent(grid, 0, 0L, 0, 1, 1, 0, false)));
        assertNull(grid.getToolTipText(new MouseEvent(grid, 0, 0L, 0, 5000, 5000, 0, false)));

        tab(day).setFade(0);
        assertEquals(0x224488, ThemeColors.quantize(0x1C3C8D, 4));
        assertEquals(0x1C3C8D, ThemeColors.quantize(0x1C3C8D, 8));
    }

    /**
     * Test the level: asked among the level files of the project, drawn under the theme; a refused level shown below
     * the view; none takes it back.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testLevel(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);

        questions.setChosen(LEVEL);
        assertTrue(tab.chooseLevel());
        assertEquals(new ResourceKey(LEVEL), tab.getPreview().getLevel());
        assertEquals(128, tab.getPreview().getLevelWidth());
        assertEquals("choose [" + LevelThemeTab.NONE + ", " + LEVEL + "]", questions.getQuestions().get(0));
        assertFalse(tab.getRefusal().isVisible());
        run(tab, 2);

        questions.setChosen(null);
        assertTrue(tab.chooseLevel());
        assertNull(tab.getPreview().getLevel());

        questions.setChosen(DAY);
        assertFalse(tab.chooseLevel());
        assertTrue(tab.getRefusal().isVisible());
        assertNull(tab.getPreview().getLevel());
        questions.setAnswers((String) null);
        assertFalse(tab.chooseLevel());
    }

    /**
     * Test the second theme and the slider of the fade: the slider enabled once a theme is chosen, a position of the
     * slider changing the weight of the preview and the frame drawn; a second theme of other colors refused.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFade(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        run(tab, 2);
        final int before = tab.getView().getFrame().getRGB(0, 0);

        questions.setChosen(DUSK);
        assertTrue(tab.chooseSecond());
        assertTrue(questions.getQuestions().get(0).contains(DUSK));
        assertFalse(questions.getQuestions().get(0).contains(DAY), "The theme itself is not offered");
        assertTrue(tab.getControls().getFade().isEnabled());
        assertEquals(new ResourceKey(DUSK), tab.getPreview().getSecond());

        tab.setFade(100);
        assertEquals(1.0, tab.getPreview().getWeight());
        run(tab, 2);
        final int dusk = tab.getView().getFrame().getRGB(0, 0);
        assertNotEquals(before, dusk);

        tab.setFade(50);
        assertEquals(0.5, tab.getPreview().getWeight());
        run(tab, 2);
        final int middle = tab.getView().getFrame().getRGB(0, 0);
        assertNotEquals(before, middle);
        assertNotEquals(dusk, middle);

        tab.setFade(0);
        run(tab, 2);
        assertEquals(before, tab.getView().getFrame().getRGB(0, 0));

        questions.setChosen(LevelThemeTab.NONE);
        assertTrue(tab.chooseSecond());
        assertFalse(tab.getControls().getFade().isEnabled());
        assertNull(tab.getPreview().getFade());
    }

    /**
     * Test a second theme of other source colors: refused, shown below the view, the first one kept.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testSecondRefused(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);

        questions.setChosen(OTHER);
        assertFalse(tab.chooseSecond());

        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(RefusalLine.NOT_SHOWN), tab.getRefusal().getText());
        assertNull(tab.getPreview().getSecond());
        assertFalse(tab.getControls().getFade().isEnabled());
    }

    /**
     * Test the generator: the questions asked in turn, the generated theme applied as one group, undone and redone as
     * one, the colors of the grid and the frame following.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGenerate(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        final Workspace workspace = shell.getWorkspace();
        final byte[] original = document(day).toBytes();
        run(tab, 2);

        questions.setTexts(ANSWERS);
        questions.setChosen("4");
        assertTrue(tab.generate());

        final EditDocument document = document(day);
        assertEquals(QUANTIZED_TOP, skyTop(document));
        assertEquals(4, document.getRoot().get("colorDepth").asInt());
        assertEquals(8, document.getRoot().get("gradation").asObject().get("colors").asArray().size());
        assertEquals(0, document.getRoot().get("tints").asArray().size());
        assertEquals("raster/theme/day-hills.json", document.getRoot().get("background").asString());
        assertEquals("#224488", String.format("#%06X", tab.getGrid().getSkyColors()[0]));
        assertEquals("*day.json", shell.getTabs().getTitle(day));
        assertFalse(tab.getRefusal().isVisible());
        run(tab, 2);
        assertEquals(0xFF224488, tab.getView().getFrame().getRGB(0, 0));
        assertTrue(questions.getQuestions().contains("choose [8, 4]"));
        assertTrue(questions.getQuestions().contains("text #1C3C8C"));
        final byte[] generated = document.toBytes();

        shell.undo();
        assertArrayEquals(original, document(day).toBytes());
        assertEquals(DAY_TOP & 0xFFFFFF, tab.getGrid().getSkyColors()[0]);
        run(tab, 2);
        assertEquals(DAY_TOP, tab.getView().getFrame().getRGB(0, 0));
        assertFalse(workspace.isChanged(day));

        shell.redo();
        assertArrayEquals(generated, document(day).toBytes());
        run(tab, 2);
        assertEquals(0xFF224488, tab.getView().getFrame().getRGB(0, 0));
    }

    /**
     * Test the generator cancelled at any question changes nothing, whichever it is.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGenerateCancelled(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        final byte[] original = document(day).toBytes();

        for (int cancelled = 0; cancelled <= ANSWERS.length; cancelled++)
        {
            final String[] answers = new String[Math.min(cancelled, ANSWERS.length)];
            System.arraycopy(ANSWERS, 0, answers, 0, answers.length);
            questions.setTexts(answers);
            questions.setText(null);
            questions.setChosen(cancelled > 5 ? "8" : null);
            if (cancelled < ANSWERS.length)
            {
                assertFalse(tab.generate(), "Cancelled at " + cancelled);
            }
            assertArrayEquals(original, document(day).toBytes());
            assertFalse(tab.getRefusal().isVisible());
        }
    }

    /**
     * Test the answers the generator refuses: a color that is not one, a contrast outside the range, a missing palette
     * image, a number of lines that is not positive; the message shown below the view, nothing changed.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGenerateRefused(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        final byte[] original = document(day).toBytes();
        final String[][] refused =
        {
            {
                "raster/tiles-palette.png", "blue", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "96", "128"
            },
            {
                "raster/tiles-palette.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "2", "96", "128"
            },
            {
                "raster/tiles-palette.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "x", "96", "128"
            },
            {
                "raster/missing.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "96", "128"
            },
            {
                "raster/tiles-palette.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "0", "128"
            },
            {
                "raster/tiles-palette.png", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "96", "many"
            },
            {
                "raster/theme/day.json", "#1C3C8D", "#C9E1F1", "#FEEFBF", "#0F1041", "0.8", "96", "128"
            }
        };

        for (final String[] answers : refused)
        {
            questions.setTexts(answers);
            questions.setChosen("8");
            assertFalse(tab.generate(), String.join(" ", answers));
            assertTrue(tab.getRefusal().isVisible());
            assertTrue(tab.getRefusal().getText().startsWith(LevelThemeGeneration.NOT_GENERATED),
                       tab.getRefusal().getText());
            assertArrayEquals(original, document(day).toBytes());
        }
    }

    /**
     * Test the generator merges into a document without sky, gradation or color depth: the members added.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGenerateIntoEmptyTheme(@TempDir Path temp) throws IOException
    {
        open(temp);
        final File empty = Projects.getFile(temp, EMPTY);
        shell.openFile(empty);
        final LevelThemeTab tab = tab(empty);

        questions.setTexts(ANSWERS);
        questions.setChosen("8");
        assertTrue(tab.generate());

        final JsonObject root = document(empty).getRoot();
        final JsonValue steps = root.get("steps");
        assertEquals(8, steps.asInt());
        assertTrue(root.has("sky"));
        assertTrue(root.has("gradation"));
        assertEquals("#1C3C8D", skyTop(document(empty)));
        shell.undo();
        assertFalse(document(empty).getRoot().has("sky"));
        assertEquals(8, document(empty).getRoot().get("steps").asInt());
    }

    /**
     * Test a drag over the view: the camera goes from the left and top edges of the level to its right and bottom ones.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testDrag(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        questions.setChosen(LEVEL);
        assertTrue(tab.chooseLevel());
        final int width = tab.getView().getWidth();
        final int height = tab.getView().getHeight();

        tab.drag(width * 2, height * 2);
        assertEquals(Math.max(0, tab.getPreview().getLevelWidth() - tab.getPreview().getFrameWidth()),
                     tab.getPreview().getCameraX());

        tab.drag(-10, -10);
        assertEquals(0, tab.getPreview().getCameraX());
        assertEquals(0, tab.getPreview().getCameraLine());
    }

    /**
     * Test the tab follows the file of the level and of the second theme, the files they and the theme name, and no
     * other.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFollow(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);
        final LevelThemeTab tab = tab(day);
        final File level = Projects.getFile(temp, LEVEL);
        final File dusk = Projects.getFile(temp, DUSK);

        assertFalse(tab.follow(level, null));
        questions.setChosen(LEVEL);
        assertTrue(tab.chooseLevel());
        questions.setChosen(DUSK);
        assertTrue(tab.chooseSecond());

        assertTrue(tab.follow(level, null));
        assertTrue(tab.follow(dusk, null));
        assertTrue(tab.follow(Projects.getFile(temp, "raster/theme/dusk-clouds.json"), null), "named by the dusk");
        assertTrue(tab.follow(Projects.getFile(temp, "test/tileset.json"), null), "named by the level");
        assertTrue(tab.follow(Projects.getFile(temp, "raster/theme/day-hills.json"), null), "named by the day");
        assertFalse(tab.follow(Projects.getFile(temp, OTHER), null));
        assertFalse(tab.getRefusal().isVisible());
        assertNotNull(tab.getPreview().getFade());
        assertEquals(0, tab.getPreview().getCameraX());
        final LevelThemePreview preview = tab.getPreview();
        assertThrows(IllegalArgumentException.class, () -> preview.setWeight(2.0));
    }

    /**
     * Test the view is removed from the timer with its tab.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testClose(@TempDir Path temp) throws IOException
    {
        final File day = open(temp);

        assertEquals(1, shell.getViews().size());
        shell.close(day);

        assertEquals(0, shell.getViews().size());
    }
}
