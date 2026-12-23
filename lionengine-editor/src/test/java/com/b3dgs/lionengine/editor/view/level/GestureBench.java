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
package com.b3dgs.lionengine.editor.view.level;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * A front end of the gestures of a level without a toolkit: the meadow level of the examples in a project folder, its
 * view, the palettes as fields and the answers given beforehand.
 */
final class GestureBench implements LevelPrompt, TileChoices
{
    /** The index of the tile layer. */
    static final int GROUND = 0;
    /** The index of the object layer. */
    static final int THINGS = 1;
    /** The key of the level. */
    static final String MEADOW = "level/meadow.json";
    /** The key of the tileset of the level. */
    static final String TILESET = "tilemap/tileset/meadow.json";
    /** The folder of the resources of the examples. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                                  + "com/b3dgs/lionengine/examples");
    /** The files the level needs. */
    private static final List<String> FILES = List.of(MEADOW,
                                                      TILESET,
                                                      "tutorial/platformer/images/tiles.png",
                                                      "editor/objects/crate.json",
                                                      "editor/particles/dust.json",
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png");
    /** The distance of a pick, in meters. */
    private static final double TOLERANCE = 0.1;
    /** The width of the view. */
    private static final int WIDTH = 256;
    /** The height of the view. */
    private static final int HEIGHT = 96;

    /**
     * Returns the registry of the editor of the level.
     *
     * @return The registry.
     */
    private static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Schema coin = new Schema();
        coin.integer("points").description("Points.").defaultValue(Integer.valueOf(1));
        final Registry<Object> kinds = new Registry<>();
        kinds.register("examples:coin", coin, GestureBench::refuse);
        registry.getLevels().setObjects(kinds);
        final Schema properties = new Schema();
        properties.integer("timeLimit").description("Time.").defaultValue(Integer.valueOf(1));
        registry.getLevels().setProperties(properties);
        return registry;
    }

    /**
     * The factory of the coins, never called by the editor.
     *
     * @param values The values.
     * @return Never.
     */
    private static Object refuse(Configuration values)
    {
        throw new UnsupportedOperationException("Not built by the editor");
    }

    /** The answers of the questions, the next one first; {@code ""} cancels. */
    private final Deque<String> answers = new ArrayDeque<>();
    /** The questions asked, with the text offered. */
    private final List<String> questions = new ArrayList<>();
    /** The level file. */
    private final File file;
    /** The workspace. */
    private final Workspace workspace;
    /** The view. */
    private final LevelPreview preview;
    /** The tools. */
    private final LevelTools tools;
    /** The tile selected. */
    private int tile;
    /** The orientation selected. */
    private int orientation;
    /** The auto-tiling. */
    private boolean autoTiling;
    /** The palette of the brush. */
    private final Classes classes = new Classes();
    /** The palette of the blocks. */
    private final Blocks blocks = new Blocks();
    /** The mark selected. */
    private int mark;
    /** The definition selected. */
    private LevelObject definition;
    /** The refusal of the last group, {@code null} if it was applied. */
    private String refused;
    /** The changes of the selection. */
    private int selections;

    /**
     * Opens the level of a project.
     *
     * @param folder The folder of the project.
     * @param level The text put in place of {@code "objects": [} of the level, {@code null} for the level as it is.
     * @throws IOException If a file cannot be copied.
     */
    GestureBench(Path folder, String level) throws IOException
    {
        super();

        for (final String path : FILES)
        {
            final Path target = folder.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        final Path source = folder.resolve(MEADOW);
        if (level != null)
        {
            final String text = Files.readString(source, StandardCharsets.UTF_8);
            Files.writeString(source, text.replace("\"objects\": [", level), StandardCharsets.UTF_8);
        }
        workspace = new Workspace(registry(), List.of(folder.toFile()));
        file = source.toFile().getAbsoluteFile();
        workspace.open(file);
        preview = new LevelPreview(workspace.getDocument(file),
                                   workspace.getRegistry(),
                                   workspace.getResources(file),
                                   new RecordingBackend().getTextureStore(),
                                   WIDTH,
                                   HEIGHT);
        final LevelChoices choices = new LevelChoices(this, classes, blocks, () -> mark, () -> definition);
        tools = new LevelTools(preview, this, choices, workspace, file, this::post, () -> selections++);
    }

    /**
     * Applies the group of a gesture, then gives the view the document.
     *
     * @param edit The gesture.
     * @return {@code true} if the document took it.
     */
    private boolean post(LevelEdit edit)
    {
        refused = edit.apply(workspace, file);
        follow();
        return refused == null;
    }

    /**
     * Gives the view and the tools the document as it is now.
     */
    void follow()
    {
        preview.reload(workspace.getDocument(file));
        tools.update();
    }

    /**
     * Creates a pointer over the level.
     *
     * @param tool The tool selected.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param clicks The clicks.
     * @param free Whether the modifier is held.
     * @return The pointer, on the layer of the tool.
     */
    static LevelPress at(LevelTool tool, double x, double y, int clicks, boolean free)
    {
        final boolean cells = switch (tool.getGroup())
        {
            case TILES, BRUSH, BLOCKS, MARKS -> true;
            default -> false;
        };
        return on(cells ? GROUND : THINGS, tool, x, y, clicks, free);
    }

    /**
     * Creates a pointer over a layer.
     *
     * @param layer The layer.
     * @param tool The tool selected.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param clicks The clicks.
     * @param free Whether the modifier is held.
     * @return The pointer.
     */
    static LevelPress on(int layer, LevelTool tool, double x, double y, int clicks, boolean free)
    {
        final TileCell cell = new TileCell((int) Math.floor(x), (int) Math.floor(y));
        return new LevelPress(tool, layer, cell, x, y, TOLERANCE, clicks, free);
    }

    /**
     * Presses, drags and releases.
     *
     * @param from The press.
     * @param to The release.
     * @return {@code true} if a group was applied.
     */
    boolean gesture(LevelPress from, LevelPress to)
    {
        tools.press(from);
        tools.drag(to);
        tools.point(to);
        return tools.release(to);
    }

    /**
     * Gives the answer of the next question.
     *
     * @param text The answer, {@code ""} to cancel.
     */
    void answer(String text)
    {
        answers.add(text);
    }

    @Override
    public String choose(String title, List<String> values)
    {
        questions.add(title + ": " + values);
        return next();
    }

    @Override
    public String askText(String title, String text)
    {
        questions.add(title + ": " + text);
        return next();
    }

    /**
     * Returns the next answer.
     *
     * @return The answer, {@code null} for a cancel.
     */
    private String next()
    {
        final String answer = answers.remove();
        return answer.isEmpty() ? null : answer;
    }

    @Override
    public int getTile()
    {
        return tile;
    }

    @Override
    public int getOrientation()
    {
        return orientation;
    }

    @Override
    public boolean isAutoTiling()
    {
        return autoTiling;
    }

    @Override
    public void select(int selected, int turned)
    {
        tile = selected;
        orientation = turned;
    }

    /**
     * Sets the auto-tiling.
     *
     * @param enabled {@code true} to apply the rules.
     */
    void setAutoTiling(boolean enabled)
    {
        autoTiling = enabled;
    }

    /**
     * Selects a mark.
     *
     * @param selected The mark.
     */
    void setMark(int selected)
    {
        mark = selected;
    }

    /**
     * Selects a definition.
     *
     * @param selected An object of the definition, {@code null} for none.
     */
    void setDefinition(LevelObject selected)
    {
        definition = selected;
    }

    /**
     * Returns the tools.
     *
     * @return The tools.
     */
    LevelTools getTools()
    {
        return tools;
    }

    /**
     * Returns the workspace.
     *
     * @return The workspace.
     */
    Workspace getWorkspace()
    {
        return workspace;
    }

    /**
     * Returns the level file.
     *
     * @return The file.
     */
    File getFile()
    {
        return file;
    }

    /**
     * Returns the level as the view shows it.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return preview.getLevel();
    }

    /**
     * Returns the tile layer.
     *
     * @return The layer.
     */
    TileLayer getGround()
    {
        return (TileLayer) getLevel().layers().get(GROUND);
    }

    /**
     * Returns the object layer.
     *
     * @return The layer.
     */
    ObjectLayer getThings()
    {
        return (ObjectLayer) getLevel().layers().get(THINGS);
    }

    /**
     * Returns the palette of the brush.
     *
     * @return The palette.
     */
    Classes getClasses()
    {
        return classes;
    }

    /**
     * Returns the palette of the blocks.
     *
     * @return The palette.
     */
    Blocks getBlocks()
    {
        return blocks;
    }

    /**
     * Returns the questions asked.
     *
     * @return The questions, with the text or the values offered.
     */
    List<String> getQuestions()
    {
        return questions;
    }

    /**
     * Returns the refusal of the last group.
     *
     * @return The refusal, {@code null} if it was applied.
     */
    String getRefused()
    {
        return refused;
    }

    /**
     * Returns the number of changes of the selection.
     *
     * @return The number.
     */
    int getSelections()
    {
        return selections;
    }

    /**
     * The palette of the brush.
     */
    static final class Classes implements ClassChoices
    {
        /** The classes shown. */
        TileClasses shown;
        /** The class selected. */
        int selected;
        /** The report. */
        String report = "";

        @Override
        public void show(TileClasses classes, Tileset tileset)
        {
            shown = classes;
        }

        @Override
        public int getSelected()
        {
            return selected;
        }

        @Override
        public void setReport(String text)
        {
            report = text;
        }
    }

    /**
     * The palette of the blocks, the last one selected.
     */
    static final class Blocks implements BlockChoices
    {
        /** The files of the blocks. */
        List<String> keys = List.of();
        /** The blocks shown. */
        List<TileBlock> shown = List.of();
        /** Whether a cut is allowed. */
        boolean cutEnabled = true;
        /** The refusal of the last cut. */
        String refusal = "";

        @Override
        public void show(List<String> files, List<TileBlock> blocks, Tileset tileset)
        {
            keys = files;
            shown = blocks;
        }

        @Override
        public TileBlock getSelected()
        {
            return shown.isEmpty() ? null : shown.get(shown.size() - 1);
        }

        @Override
        public void setCutEnabled(boolean enabled)
        {
            cutEnabled = enabled;
        }

        @Override
        public void setRefusal(String text)
        {
            refusal = text;
        }
    }
}
