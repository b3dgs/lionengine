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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JTextField;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Test the layers, the resize, the auto-tiling and the navigation of the level tab without display (level-format.md,
 * "Level tab", ADR-0389): each gesture one group undone as one, a refused group shown and changing nothing; the
 * auto-tiled cells those the map of the game gives through its own {@code place} and {@code destroy}.
 */
final class LevelLayersTest
{
    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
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
     * Opens a level file in the shell, its view sized to twice the logical frame and drawn once.
     *
     * @param temp The folder of the project.
     * @param level The level file.
     * @return The tab.
     */
    private LevelTab open(Path temp, File level)
    {
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, () -> dialogs.getCalls() + " " + shell.getWorkspace().getFile(level));
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getView().iterate();
        return tab;
    }

    /**
     * Returns the root of the document of a file.
     *
     * @param file The file.
     * @return The root.
     */
    private JsonObject root(File file)
    {
        return shell.getWorkspace().getDocument(file).getRoot();
    }

    /**
     * Test the layers: a tile layer added with its tileset and an object layer added above the selected one, renamed,
     * moved, hidden and removed, each gesture one group; a name another layer has refused and shown.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testLayers(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final LevelTab tab = open(temp, level);
        final LayerList layers = tab.getLayers();
        layers.select(0);

        questions.setAnswers(LevelFiles.MEADOW_TILESET);
        questions.setText("back");
        assertTrue(layers.addTiles());
        assertEquals(List.of("ground", "back", "things"), LevelTabTest.names(root(level)));
        assertEquals(1, layers.getLayer());
        assertEquals(". . . . . . . .", LevelTabTest.row(root(level), 1, 0));
        assertTrue(tab.getPalette().getCells().getTileCount() > 0);

        questions.setText("marks");
        assertTrue(layers.addObjects());
        assertEquals(List.of("ground", "back", "marks", "things"), LevelTabTest.names(root(level)));

        questions.setText("things");
        assertFalse(layers.rename());
        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(LevelTab.NOT_APPLIED));
        questions.setText("notes");
        assertTrue(layers.rename());
        assertFalse(tab.getRefusal().isVisible());
        assertTrue(layers.move(1));
        assertEquals(List.of("ground", "back", "things", "notes"), LevelTabTest.names(root(level)));
        assertFalse(layers.move(1));
        assertTrue(layers.move(-1));

        layers.setHidden(true);
        assertFalse(tab.getPreview().isLayerVisible("notes"));
        assertEquals("notes (objects), hidden", LevelFiles.rows(layers.getList()).get(1));
        assertTrue(layers.remove());
        assertEquals(List.of("ground", "back", "things"), LevelTabTest.names(root(level)));
        assertEquals(1, layers.getLayer());
        shell.undo();
        assertEquals(List.of("ground", "back", "notes", "things"), LevelTabTest.names(root(level)));
    }

    /**
     * Test the questions of the layers cancelled: nothing changed; the tilesets offered are those of the project.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testCancelled(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final LevelTab tab = open(temp, level);
        final LayerList layers = tab.getLayers();

        questions.setAnswers((String) null);
        assertFalse(layers.addTiles());
        questions.setText(null);
        assertFalse(layers.addObjects());
        assertFalse(layers.rename());
        assertEquals(List.of("ground", "things"), LevelTabTest.names(root(level)));
        assertFalse(shell.canUndo());
        assertEquals(List.of(LevelFiles.MEADOW_TILESET), tab.getTilesets());
    }

    /**
     * Test the resize: the size asked, the level resized as one group anchored at the bottom-left, a text that is not
     * a size refused and shown, a cancel changing nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testResize(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final LevelTab tab = open(temp, level);

        questions.setText("10 x 4");
        assertTrue(tab.resize());
        assertEquals("text 8 x 3", questions.getQuestions().get(questions.getQuestions().size() - 1));
        assertEquals(10, root(level).get("width").asInt());
        assertEquals(4, root(level).get("height").asInt());
        assertEquals("0 0 1 1 2 . . 3 . .", LevelTabTest.row(root(level), 0, 0));
        assertEquals(10, tab.getPreview().getMap(0).getWidth());
        assertTrue(tab.getCanvas().getNavigation().getHorizontal().getMaximum() > 0);

        questions.setText("ten by four");
        assertFalse(tab.resize());
        assertEquals(LevelTab.NOT_APPLIED + LevelControls.ERROR_SIZE + "ten by four", tab.getRefusal().getText());
        questions.setText(null);
        assertFalse(tab.resize());
        shell.undo();
        assertEquals(8, root(level).get("width").asInt());
        assertFalse(shell.canUndo());
        final LevelEdit empty = LevelControls.resize("0 x 4");
        final LevelEdits edits = new LevelEdits(root(level));
        assertThrows(IllegalArgumentException.class, () -> empty.create(edits));
    }

    /**
     * Test the auto-tiling: off by default; on, a drag painting a row is one group of every cell the map of the game
     * changes through its own {@code place}, an erase of every cell its {@code destroy} changes; the view unchanged
     * until the document has them.
     *
     * @param temp The project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testAutoTiling(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.writePath(temp);
        final LevelTab tab = open(temp, level);
        assertFalse(tab.getPalette().isAutoTiling());
        ((JCheckBox) KindsFile.find(tab.getComponent(), TilePalette.NAME_AUTO_TILING)).doClick();
        assertTrue(tab.getPalette().isAutoTiling());
        assertEquals(0, tab.getPalette().getTile());

        final Game game = new Game(temp);
        assertTrue(LevelTabTest.drag(tab, new int[] {1, 1}, new int[] {2, 1}, new int[] {3, 1}));
        game.place(1, 1);
        game.place(2, 1);
        game.place(3, 1);
        assertEquals(". 1 3 2 . .", LevelTabTest.row(root(level), 0, 1));
        game.assertSame(root(level));

        tab.getControls().setTool(LevelTool.ERASE);
        assertTrue(LevelTabTest.drag(tab, new int[] {2, 1}, new int[] {2, 1}));
        game.destroy(2, 1);
        assertEquals(". 0 . 0 . .", LevelTabTest.row(root(level), 0, 1));
        game.assertSame(root(level));
        assertEquals(0, tab.getPreview().getMap(0).get(1, 1));

        shell.undo();
        assertEquals(". 1 3 2 . .", LevelTabTest.row(root(level), 0, 1));
        tab.getControls().setTool(LevelTool.PAINT);
        assertFalse(LevelTabTest.drag(tab, new int[] {2, 1}, new int[] {2, 1}));
        game.close();
    }

    /**
     * Test the navigation: the scroll bars over the level at the zoom, a drag with the middle button moving the level
     * with the pointer, the center kept in the level.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testNavigation(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final LevelTab tab = open(temp, level);
        final LevelNavigation navigation = tab.getCanvas().getNavigation();
        final double x = tab.getPreview().getX();
        final int range = navigation.getHorizontal().getMaximum() - navigation.getHorizontal().getMinimum();

        assertEquals(ViewPanel.fit(LevelTabTest.WIDTH,
                                   LevelTabTest.HEIGHT,
                                   shell.getWorkspace().getRegistry().getLogicalWidth(),
                                   shell.getWorkspace().getRegistry().getLogicalHeight()),
                     tab.getPreview().getZoom());
        assertEquals(LevelTabTest.WIDTH, tab.getView().getFrame().getWidth());
        assertEquals(LevelTabTest.HEIGHT, tab.getView().getFrame().getHeight());
        navigation.setZoom(4);
        assertEquals(4, tab.getPreview().getZoom());
        assertNotEquals(range, navigation.getHorizontal().getMaximum() - navigation.getHorizontal().getMinimum());
        navigation.getHorizontal().setValue(navigation.getHorizontal().getMinimum());
        assertEquals(0.0, tab.getPreview().getX(), 1.0E-9);
        navigation.getVertical().setValue(navigation.getVertical().getMinimum());
        assertEquals(LevelFiles.MEADOW_HEIGHT, tab.getPreview().getY(), 1.0E-9);

        navigation.moveTo(x, 1.0);
        final Point from = LevelTabTest.center(tab, 2, 1);
        final Point to = LevelTabTest.center(tab, 1, 1);
        navigation.press(from.x, from.y);
        navigation.drag(to.x, to.y);
        navigation.release();
        assertEquals(x + 1.0, tab.getPreview().getX(), 1.0E-9);
        navigation.drag(0, 0);
        assertEquals(x + 1.0, tab.getPreview().getX(), 1.0E-9);
        navigation.moveTo(-100.0, 100.0);
        assertEquals(0.0, tab.getPreview().getX(), 1.0E-9);
        assertEquals(LevelFiles.MEADOW_HEIGHT, tab.getPreview().getY(), 1.0E-9);
        assertNull(tab.getCanvas().getOverlay().getHover());
    }

    /**
     * The map of the game: the level read from its file, its maps created as a game creates them, their cells changed
     * by the engine.
     */
    private static final class Game
    {
        /** The image cache. */
        private final ImageCache cache;
        /** The group of the tilesets. */
        private final SheetGroup group;
        /** The maps. */
        private final LevelMaps maps;

        /**
         * Loads the level of the auto-tiling as a game loads it.
         *
         * @param folder The resource root.
         * @throws IOException If the level cannot be read.
         */
        Game(Path folder) throws IOException
        {
            final Resources resources = new Resources(new FileProvider(folder.toFile()));
            final byte[] bytes = Files.readAllBytes(folder.resolve(LevelFiles.PATH));
            final Level level = LevelReader.read(new JsonReader().read(bytes, LevelFiles.PATH),
                                                 null,
                                                 null,
                                                 new TilesetLoader(resources));
            cache = new ImageCache(resources, new Textures());
            group = new SheetGroup(cache);
            maps = LevelMaps.create(level, group, resources);
        }

        /**
         * Places the tile 0 in a cell with the rules of its tileset.
         *
         * @param tx The column.
         * @param ty The row.
         */
        void place(int tx, int ty)
        {
            maps.getLayers().getMaps().get(0).place(tx, ty, 0);
        }

        /**
         * Destroys the tile of a cell with the rules of its tileset.
         *
         * @param tx The column.
         * @param ty The row.
         */
        void destroy(int tx, int ty)
        {
            maps.getLayers().getMaps().get(0).destroy(tx, ty);
        }

        /**
         * Asserts that the tile layer of a level document holds the cells of the map of the game.
         *
         * @param root The root of the level document.
         */
        void assertSame(JsonObject root)
        {
            final TileMap map = maps.getLayers().getMaps().get(0);
            final TileLayer layer = (TileLayer) new LevelEdits(root).getLevel().layers().get(0);
            for (int ty = 0; ty < LevelFiles.PATH_HEIGHT; ty++)
            {
                for (int tx = 0; tx < LevelFiles.PATH_WIDTH; tx++)
                {
                    assertEquals(map.get(tx, ty), layer.getTile(tx, ty));
                    assertEquals(map.getOrientation(tx, ty), layer.getOrientation(tx, ty));
                }
            }
        }

        /**
         * Closes the maps and releases the group.
         */
        void close()
        {
            maps.getLayers().close();
            group.release();
        }
    }

    /**
     * A texture store giving numbers to the textures.
     */
    private static final class Textures implements TextureStore
    {
        /** The last texture created. */
        private int last;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            last++;
            return last;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release.
        }
    }

    /**
     * Test the eye of a layer: a click on it hides the layer, then shows it; a click elsewhere only selects.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testEye(@TempDir Path temp) throws IOException
    {
        final LayerList layers = open(temp, LevelFiles.copyMeadow(temp)).getLayers();
        final var list = layers.getList();
        list.setSize(300, 200);
        list.doLayout();

        layers.clicked(300 - LayerList.EYE / 2, 5);
        assertTrue(LevelFiles.rows(list).get(0).endsWith(LayerList.HIDDEN));
        layers.clicked(10, 5);
        assertTrue(LevelFiles.rows(list).get(0).endsWith(LayerList.HIDDEN));
        layers.clicked(300 - LayerList.EYE / 2, 5);
        assertFalse(LevelFiles.rows(list).get(0).endsWith(LayerList.HIDDEN));
        layers.clicked(300 - LayerList.EYE / 2, 190);
        assertFalse(LevelFiles.rows(list).get(0).endsWith(LayerList.HIDDEN));
    }

    /**
     * Test the definitions searched: those that hold the text, the selection kept when it does.
     */
    @Test
    void testDefinitionsSearched()
    {
        final DefinitionPalette palette = new DefinitionPalette().bind();
        palette.show(List.of("objects/crate.json", "objects/hero.json"), List.of("game:coin"));
        palette.select("objects/hero.json");
        final JTextField search = (JTextField) KindsFile.find(palette.getComponent(), DefinitionPalette.NAME_SEARCH);

        search.setText("he");
        assertEquals(List.of("objects/hero.json"), LevelFiles.rows(palette.getList()));
        assertEquals("objects/hero.json", palette.getDefinition().file().path());
        search.setText("coin");
        assertEquals("game:coin", palette.getDefinition().id());
        search.setText("");
        assertEquals(3, palette.getList().getModel().getSize());
        assertEquals("game:coin", palette.getDefinition().id());
    }
}
