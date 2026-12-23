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

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The game data of the levels of the module {@code lionengine-examples}, as its launcher {@code BombEditor} gives them
 * (level-format.md, "Game data of the editor", ADR-0384), for the tests that check every data file of the examples: the
 * resource root of the examples, where the levels and the tilesets name their files, and the one of the project of the
 * editor examples, where a sprite sheet names its image beside it; the schema of the level properties of
 * {@code LevelFileExample} and the object kinds of {@code LevelFileExample} and {@code LevelSceneExample}, with the
 * schemas of their values; the import table of their Tiled maps (level-format.md, "Import of Tiled and LDtk"): the
 * {@value #PLAYER} of {@code hills.tmj} a runner, the {@value #COIN_TYPE} of the platformer's {@code level.tmj} a coin.
 * The editor module cannot depend on the examples, which depend on it: these schemas restate those of the examples,
 * which {@code BombEditorTest} checks over the same files with the launcher of the examples.
 */
final class ExamplesGame implements EditorExtension
{
    /** The resource root of the examples. */
    static final String ROOT = "com/b3dgs/lionengine/examples";
    /** The resource root of the project of the editor examples. */
    static final String EDITOR_ROOT = ROOT + "/editor";
    /** The registry id of a coin of {@code LevelFileExample}. */
    static final String COIN = "examples:coin";
    /** The registry id of a runner of {@code LevelSceneExample}. */
    static final String RUNNER = "examples:runner";
    /** The Tiled type of the start of {@code hills.tmj}, imported as a runner. */
    static final String PLAYER = "player";
    /** The Tiled type of a coin of {@code level.tmj}, imported as a coin. */
    static final String COIN_TYPE = "coin";

    /**
     * Creates the extension.
     */
    ExamplesGame()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        registry.addRoot(ROOT);
        registry.addRoot(EDITOR_ROOT);
        final Schema properties = new Schema();
        properties.integer("timeLimit")
                  .description("Time to finish the level.")
                  .unit(Unit.SECONDS)
                  .min(1)
                  .defaultValue(Integer.valueOf(120));
        registry.getLevels().setProperties(properties);
        final Schema coin = new Schema();
        coin.integer("points").description("Points given when taken.").min(1).defaultValue(Integer.valueOf(1));
        final Schema runner = new Schema();
        runner.real("speed")
              .description("Speed of the run to the right.")
              .unit(Unit.METERS_PER_SECOND)
              .min(0.0)
              .defaultValue(Double.valueOf(6.0));
        final Registry<Object> kinds = new Registry<>();
        kinds.register(COIN, coin, values -> COIN);
        kinds.register(RUNNER, runner, values -> RUNNER);
        registry.getLevels().setObjects(kinds);
        registry.getLevels().addImport(new LevelImport(PLAYER, null, null, null, RUNNER));
        registry.getLevels().addImport(new LevelImport(COIN_TYPE, null, null, null, COIN));
    }
}
