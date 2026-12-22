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
package com.b3dgs.lionengine.examples.editor.level;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.examples.editor.ObjectPreviewExample;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The game data of {@link LevelPreviewExample} the extension of its game gives the editor: the scale, the level
 * properties, the object kinds with the schemas of their values, and the sprites of the crate file and of the coins.
 */
final class LevelPreviewData
{
    /** The default time to finish a level, in seconds. */
    private static final int TIME_LIMIT = 120;

    /**
     * Creates the schema of the level properties of the example: its time limit.
     *
     * @return The schema.
     */
    static Schema createProperties()
    {
        final Schema properties = new Schema();
        properties.integer("timeLimit")
                  .description("Time to finish the level.")
                  .unit(Unit.SECONDS)
                  .min(Integer.valueOf(1))
                  .defaultValue(Integer.valueOf(TIME_LIMIT));
        return properties;
    }

    /**
     * Fills the registry of the editor with the game data of the example, as the extension of its game does.
     *
     * @param registry The registry, filled by the extension of the engine.
     */
    static void register(EditorRegistry registry)
    {
        registry.setPixelsPerMeter(LevelPreviewExample.PIXELS_PER_METER);
        registry.getLevels().setProperties(createProperties());
        final Schema coin = new Schema();
        coin.integer("points")
            .description("Points given when taken.")
            .min(Integer.valueOf(1))
            .defaultValue(Integer.valueOf(1));
        final Registry<Object> kinds = new Registry<>();
        kinds.register(LevelPreviewExample.COIN, coin, LevelPreviewData::notBuilt);
        registry.getLevels().setObjects(kinds);
        final ResourceKey sheet = new ResourceKey(LevelPreviewExample.SHEET);
        registry.addObjectSprite(new ResourceKey(LevelPreviewExample.CRATE), sheet, ObjectPreviewExample.WALK);
        registry.getLevels().addSprite(LevelPreviewExample.COIN, sheet, LevelPreviewExample.COIN_ANIMATION);
    }

    /**
     * The factory of the coins given to the editor, which reads their schema and never builds them.
     *
     * @param values The values of a coin.
     * @return Never.
     * @throws UnsupportedOperationException Always.
     */
    private static Object notBuilt(Configuration values)
    {
        throw new UnsupportedOperationException("The editor reads the schemas of the object kinds only");
    }

    /**
     * Private constructor.
     */
    private LevelPreviewData()
    {
        throw new UnsupportedOperationException();
    }
}
