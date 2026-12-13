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
package com.b3dgs.lionengine.examples.editor.importer;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.LevelImport;

/**
 * The editor extension of the game of {@link LevelImportExample}, as its launcher gives it: the resource root of its
 * files ({@value #ROOT}), its object kind {@value #RUNNER} with the schema of its values, and its import table, the
 * Tiled objects of type {@value #PLAYER} imported as runners (level-format.md decision 15, ADR-0386).
 *
 * @since 11.0.0
 */
public final class HillsGame implements EditorExtension
{
    /** The resource root of the examples, which holds the map. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** The Tiled type of the start of the map. */
    public static final String PLAYER = "player";
    /** The registry id of a runner, the object kind of the start of the map. */
    public static final String RUNNER = "examples:runner";
    /** The default speed of a runner, in meters per second. */
    public static final double SPEED = 6.0;

    /**
     * Returns the registry of the editor with the formats of the engine and the data of the game.
     *
     * @return The registry, filled by the {@link EngineExtension}, then by the extension of the game.
     */
    public static EditorRegistry createRegistry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new HillsGame().register(registry);
        return registry;
    }

    /**
     * The factory of the object kind given to the editor, which reads its schema and never builds it.
     *
     * @param values The values of an object.
     * @return Never.
     * @throws UnsupportedOperationException Always.
     */
    private static String notBuilt(Configuration values)
    {
        throw new UnsupportedOperationException("The editor reads the schemas of the object kinds only");
    }

    /**
     * Creates the extension.
     */
    public HillsGame()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        registry.addRoot(ROOT);
        final Schema runner = new Schema();
        runner.real("speed")
              .description("Speed of the run to the right.")
              .unit(Unit.METERS_PER_SECOND)
              .min(0.0)
              .defaultValue(Double.valueOf(SPEED));
        final Registry<String> kinds = new Registry<>();
        kinds.register(RUNNER, runner, HillsGame::notBuilt);
        registry.setLevelObjects(kinds);
        registry.addImport(new LevelImport(PLAYER, null, null, null, RUNNER));
    }
}
