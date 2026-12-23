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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.List;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The level of the game, loaded headless as the game loads it, without the images of the application, for the tests of
 * the rules; and the small levels these tests write.
 */
public final class LevelFixture
{
    /** Step of the game, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Column of the foot of the hill, its 45-degree rise. */
    static final int HILL = 27;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Level.class);
    }

    /**
     * Creates a level over a map, with one object layer.
     *
     * @param map The map, giving the size of the level.
     * @param objects The objects of its object layer.
     * @param shapes The shapes of its object layer.
     * @return The level.
     */
    static com.b3dgs.lionengine.level.Level level(TileMap map, List<LevelObject> objects, List<LevelShape> shapes)
    {
        return new com.b3dgs.lionengine.level.Level(map.getWidth(),
                                                    map.getHeight(),
                                                    1.0,
                                                    List.of(new ObjectLayer("objects", objects, shapes)),
                                                    null,
                                                    null);
    }

    /**
     * Reads a level from its document as the game does, the values of its objects checked.
     *
     * @param level The level written in the document.
     * @return The level read.
     */
    static com.b3dgs.lionengine.level.Level read(com.b3dgs.lionengine.level.Level level)
    {
        return LevelReader.read(new JsonReader().read(new LevelWriter().write(level), "test"),
                                null,
                                Physics.check(createResources()));
    }

    /**
     * Returns the kind of a monster of a level.
     *
     * @param monster The monster, as the level places it.
     * @return The kind its values name.
     */
    public static Kind kind(LevelObject monster)
    {
        return Kind.of(monster.values().get(LevelKinds.KIND).asString());
    }

    /** The sheets, which hold the tileset. */
    private final SheetGroup sheets;
    /** The level. */
    private final Level level;

    /**
     * Loads the level.
     */
    LevelFixture()
    {
        this(new RecordingBackend());
    }

    /**
     * Loads the level.
     *
     * @param backend The renderer receiving the texture of its tiles.
     */
    LevelFixture(RecordingBackend backend)
    {
        super();
        final Resources resources = createResources();
        sheets = new SheetGroup(new ImageCache(resources, backend.getTextureStore()));
        level = Level.load(resources, sheets);
    }

    /**
     * Releases the map and its tiles.
     */
    void release()
    {
        level.getMap().close();
        sheets.release();
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the map of the level.
     *
     * @return The tile map, restored for each life.
     */
    TileMap getMap()
    {
        return level.getMap();
    }
}
