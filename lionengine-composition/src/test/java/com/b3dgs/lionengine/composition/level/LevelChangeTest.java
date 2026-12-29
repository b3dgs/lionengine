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
package com.b3dgs.lionengine.composition.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelPreload;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests {@link LevelChange} and {@link LevelOffset}: the change to a preloaded level in one step (the objects of the
 * old level removed, those of the new one built at the offset, the maps placed, the queries of the collision set, the
 * IDs returned), a refusal leaving the old level whole, the release of the old maps one per step, and the offset of a
 * seamless exit (REQ-SCENE-009, ADR-0443).
 */
final class LevelChangeTest
{
    /** The key of the first level. */
    private static final ResourceKey FIRST = new ResourceKey("levels/first.json");
    /** The key of the second level. */
    private static final ResourceKey SECOND = new ResourceKey("levels/second.json");
    /** The key of the tileset. */
    private static final ResourceKey TILES = new ResourceKey("levels/tiles.json");
    /** The key of the tileset image. */
    private static final ResourceKey IMAGE = new ResourceKey("levels/tiles.png");
    /** The side of a tile, in pixels. */
    private static final int CELL = 16;

    /**
     * Returns the text of a level of one tile layer named {@code ground} and one object layer.
     *
     * @param coins The number of coins of the object layer, at {@code x = 1, 2...} and {@code y = 1.5}.
     * @param extra A text added to the object layer, after the objects.
     * @return The text.
     */
    private static String level(int coins, String extra)
    {
        final StringBuilder objects = new StringBuilder();
        for (int i = 0; i < coins; i++)
        {
            objects.append("{\"id\": \"game:coin\", \"x\": ").append(i + 1).append(".0, \"y\": 1.5},");
        }
        objects.append("{\"file\": \"objects/crate.json\", \"x\": 3.5, \"y\": 1.0}");
        return "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 4, \"height\": 2, \"layers\": ["
               + "{\"name\": \"ground\", \"tileset\": \"levels/tiles.json\", \"rows\": [\"0 0 0 0\", \". . . 1\"]},"
               + "{\"name\": \"things\", \"objects\": [" + objects + "]" + extra + "}]}";
    }

    /** The provider of the files. */
    private FakeResourceProvider provider;
    /** The resources. */
    private Resources resources;
    /** The image cache. */
    private ImageCache cache;
    /** The sheet group. */
    private SheetGroup group;
    /** The workers. */
    private FakeWorkerPool workers;
    /** The inbox. */
    private InboxSpy inbox;
    /** The world. */
    private World world;
    /** The positions. */
    private TraitStorage<Transformable> transformables;
    /** The collision system. */
    private CollisionSystem collision;
    /** The builder of the objects. */
    private LevelObjects builder;
    /** Called at the creation of each coin. */
    private Runnable onCoin = () ->
    {
        // Nothing by default
    };

    /**
     * Creates the test.
     */
    LevelChangeTest()
    {
        super();
    }

    /**
     * Prepares the files, the world with its collision and the builder of its objects.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        put(TILES,
            "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"levels/tiles.png\","
                   + " \"cellWidth\": 16, \"cellHeight\": 16, \"columns\": 2, \"rows\": 1,"
                   + " \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}");
        provider.put(IMAGE, PngWriter.rgba(CELL * 2, CELL, new int[CELL * 2 * CELL]).write());
        put(new ResourceKey("objects/crate.json"),
            "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {"
                                                  + "\"lionengine:transformable\": {\"x\": 0.0, \"y\": 0.0,"
                                                  + " \"width\": 1.0, \"height\": 1.0}}}");
        put(FIRST, level(2, ""));
        put(SECOND, level(3, ""));
        resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        workers = new FakeWorkerPool(1);
        inbox = new InboxSpy();
        world = new World();
        transformables = world.register(Transformable.TYPE);
        world.register(Collidable.TYPE);
        world.register(Movable.TYPE);
        world.register(Jumpable.TYPE);
        final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
        traits.register(Transformable.ID, transformables, Transformable.FACTORY);
        collision = new CollisionSystem(world);
        final Registry<LevelObjectKind> kinds = new Registry<>();
        kinds.register("game:coin", values -> this::coin);
        builder = new LevelObjects(resources, traits, kinds, world);
    }

    /**
     * Releases the group.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Puts a level file.
     *
     * @param key The key.
     * @param text The text.
     */
    private void put(ResourceKey key, String text)
    {
        provider.put(key, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Creates a coin.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The ID of the coin.
     */
    private long coin(double x, double y)
    {
        onCoin.run();
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        return id;
    }

    /**
     * Preloads a level to its end.
     *
     * @param key The key of the level.
     * @return The preload, ready.
     */
    private LevelPreload preload(ResourceKey key)
    {
        final LevelPreload preload = LevelPreload.start(new LevelLoader(resources),
                                                        key,
                                                        cache,
                                                        group,
                                                        workers,
                                                        inbox);
        int steps = 0;
        while (preload.getState() == AsyncState.PENDING && steps < 20)
        {
            workers.runAll();
            inbox.deliverAll();
            preload.update();
            steps++;
        }
        assertEquals(AsyncState.READY, preload.getState());
        return preload;
    }

    /**
     * The ground of a level whose grid is not square is placed, and not handed to the collision (REQ-MAP-028).
     */
    @Test
    void testIsometric()
    {
        final String grid = "\"height\": 2, \"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 16, \"cellHeight\": 8},";
        put(SECOND, level(3, "").replace("\"height\": 2,", grid));
        collision.setTiles((area, results) -> 0);
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        final LevelPreload second = preload(SECOND);

        assertEquals(4, change.change(second, null, null, new LevelOffset(10.0, 2.0)).length);

        assertNull(collision.getTiles());
        assertNull(collision.getMarkQuery());
        assertEquals(10.0, second.getMaps().getLayers().getMap("ground").getOriginX());
        second.getMaps().getLayers().close();
    }

    /**
     * The change removes the objects of the old level, builds those of the new one at the offset, places the new maps
     * there, sets the queries of the collision to the ground map and returns the new IDs; the old maps are closed one
     * per step afterwards.
     */
    @Test
    void testChange()
    {
        final LevelPreload first = preload(FIRST);
        final LevelMaps oldMaps = first.getMaps();
        final long[] oldIds = builder.build(first.getLevel());
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        assertEquals(3, oldIds.length);
        final LevelPreload second = preload(SECOND);

        final long[] ids = change.change(second, oldIds, oldMaps, new LevelOffset(10.0, 2.0));

        assertEquals(4, ids.length);
        assertEquals(4, world.getObjectCount());
        for (final long id : oldIds)
        {
            assertFalse(world.isAlive(id));
        }
        for (final long id : ids)
        {
            assertTrue(world.isAlive(id));
        }
        assertEquals(11.0, transformables.get(ids[0]).getX());
        assertEquals(3.5, transformables.get(ids[0]).getY());
        assertEquals(13.5, transformables.get(ids[3]).getX());
        final TileMap map = second.getMaps().getLayers().getMap("ground");
        assertEquals(10.0, map.getOriginX());
        assertEquals(2.0, map.getOriginY());
        assertEquals(1.0, map.getTileSize());
        assertSame(map, collision.getTiles());
        assertNotNull(collision.getMarkQuery());
        assertEquals(1, oldMaps.getLayers().getMaps().size());
        assertEquals(1, change.getReleasing());
        assertFalse(oldMaps.getLayers().getMap("ground").isClosed());

        assertTrue(change.update());
        assertTrue(oldMaps.getLayers().getMap("ground").isClosed());
        assertEquals(0, change.getReleasing());
        assertFalse(change.update());
        assertFalse(map.isClosed());
        second.getMaps().getLayers().close();
    }

    /**
     * The maps are placed at the offset before the objects are built, so that a kind that reads its map while its
     * object is created finds it there (KIT-24, ADR-0467).
     */
    @Test
    void testMapsPlacedFirst()
    {
        final LevelPreload second = preload(SECOND);
        final TileMap map = second.getMaps().getLayers().getMap("ground");
        final List<Double> origins = new ArrayList<>();
        onCoin = () -> origins.add(Double.valueOf(map.getOriginX()));
        final LevelChange change = new LevelChange(world, builder, collision, "ground");

        change.change(second, null, null, new LevelOffset(10.0, 2.0));

        assertEquals(List.of(10.0, 10.0, 10.0), origins);
        second.getMaps().getLayers().close();
    }

    /**
     * A level changed at an offset has its checkpoints, its exits and its restart points there: the character that
     * enters its areas, in world coordinates, reaches them (KIT-3, ADR-0467).
     */
    @Test
    void testProgressAtOffset()
    {
        final String places = ", \"entries\": [{\"name\": \"start\", \"point\": [2.0, 0.5]}],"
                              + " \"checkpoints\": [{\"name\": \"flag\", \"area\": [2.0, 1.0, 1.0, 2.0],"
                              + " \"restart\": [2.5, 1.0], \"order\": 1}],"
                              + " \"exits\": [{\"name\": \"door\", \"area\": [7.0, 1.0, 1.0, 2.0],"
                              + " \"level\": \"levels/second.json\", \"entry\": \"start\","
                              + " \"transition\": \"SEAMLESS\"}]";
        put(SECOND, level(1, places));
        final LevelOffset offset = new LevelOffset(100.0, -4.0);
        final LevelPreload second = preload(SECOND);
        new LevelChange(world, builder, collision, "ground").change(second, null, null, offset);
        final LevelProgress progress = new LevelProgress(second.getLevel(), "start", offset);

        assertEquals(102.0, progress.getRestartX());
        assertEquals(-3.5, progress.getRestartY());
        progress.update(new Box(2.5, 2.0, 0.5, 1.0));
        assertNull(progress.getReached());
        progress.update(new Box(102.5, -2.0, 0.5, 1.0));
        assertEquals(1, progress.getOrder());
        assertEquals(102.5, progress.getRestartX());
        assertEquals(-3.0, progress.getRestartY());
        progress.update(new Box(107.5, -2.0, 0.5, 1.0));
        assertEquals("door", progress.getExit().name());
        final Level level = second.getLevel();
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(level, "start", null));
        second.getMaps().getLayers().close();
    }

    /**
     * Changing without old level and without offset builds the new level at the origin.
     */
    @Test
    void testFirstLevel()
    {
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        final LevelPreload first = preload(FIRST);

        final long[] ids = change.change(first, null, null);

        assertEquals(3, ids.length);
        assertEquals(1.0, transformables.get(ids[0]).getX());
        assertEquals(0.0, first.getMaps().getLayers().getMap("ground").getOriginX());
        assertEquals(0, change.getReleasing());
        first.getMaps().getLayers().close();
    }

    /**
     * An old object no longer alive is skipped.
     */
    @Test
    void testOldObjectGone()
    {
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        final LevelPreload first = preload(FIRST);
        final long[] oldIds = change.change(first, null, null);
        world.remove(oldIds[0]);
        world.flush();

        final long[] ids = change.change(preload(SECOND), oldIds, first.getMaps());

        assertEquals(4, ids.length);
        assertEquals(4, world.getObjectCount());
    }

    /**
     * A level the builder refuses changes nothing: the old objects stay, the new maps stay at the origin, the collision
     * keeps its queries and the old maps are not queued.
     */
    @Test
    void testRefusedLevel()
    {
        put(SECOND, level(1, "").replace("game:coin", "game:unknown"));
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        final LevelPreload first = preload(FIRST);
        final long[] oldIds = change.change(first, null, null);
        final LevelPreload second = preload(SECOND);

        final LevelMaps oldMaps = first.getMaps();
        final LevelOffset offset = new LevelOffset(5.0, 5.0);
        assertThrows(DefinitionException.class, () -> change.change(second, oldIds, oldMaps, offset));

        assertEquals(3, world.getObjectCount());
        assertTrue(world.isAlive(oldIds[0]));
        assertEquals(0.0, second.getMaps().getLayers().getMap("ground").getOriginX());
        assertSame(first.getMaps().getLayers().getMap("ground"), collision.getTiles());
        assertEquals(0, change.getReleasing());
        second.getMaps().getLayers().close();
        first.getMaps().getLayers().close();
    }

    /**
     * The arguments are checked, and a preload not ready or without the ground layer is refused.
     */
    @Test
    void testRefusals()
    {
        final LevelChange change = new LevelChange(world, builder, collision, "ground");
        final LevelPreload pending = LevelPreload.start(new LevelLoader(resources),
                                                        FIRST,
                                                        cache,
                                                        group,
                                                        workers,
                                                        inbox);
        final LevelPreload ready = preload(FIRST);
        final LevelChange other = new LevelChange(world, builder, collision, "sky");

        assertThrows(IllegalArgumentException.class, () -> new LevelChange(null, builder, collision, "ground"));
        assertThrows(IllegalArgumentException.class, () -> new LevelChange(world, null, collision, "ground"));
        assertThrows(IllegalArgumentException.class, () -> new LevelChange(world, builder, null, "ground"));
        assertThrows(IllegalArgumentException.class, () -> new LevelChange(world, builder, collision, null));
        assertThrows(IllegalArgumentException.class, () -> change.change(null, null, null));
        assertThrows(IllegalArgumentException.class, () -> change.change(ready, null, null, null));
        assertThrows(IllegalStateException.class, () -> change.change(pending, null, null));
        assertThrows(IllegalArgumentException.class, () -> other.change(ready, null, null));
        assertEquals(0, world.getObjectCount());
        pending.cancel();
        ready.getMaps().getLayers().close();
    }

    /**
     * The offset of a seamless exit puts the entry of the new level on the area of the exit, and adds the offset of
     * the level played.
     */
    @Test
    void testSeamless()
    {
        final String places = ", \"entries\": [{\"name\": \"start\", \"point\": [2.0, 0.5]}],"
                              + " \"exits\": [{\"name\": \"door\", \"area\": [7.0, 1.0, 1.0, 2.0],"
                              + " \"level\": \"levels/second.json\", \"entry\": \"start\","
                              + " \"transition\": \"SEAMLESS\"}]";
        put(FIRST, level(1, places));
        put(SECOND, level(1, places));
        final Level first = new LevelLoader(resources).load(FIRST);
        final Level second = new LevelLoader(resources).load(SECOND);
        final LevelExit exit = ((ObjectLayer) first.layers().get(1)).exits().get(0);

        final LevelOffset offset = LevelChange.seamless(exit, second);
        final LevelOffset moved = LevelChange.seamless(exit, second, new LevelOffset(100.0, -4.0));

        assertEquals(new LevelOffset(5.0, 0.5), offset);
        assertEquals(new LevelOffset(105.0, -3.5), moved);
        assertThrows(IllegalArgumentException.class, () -> LevelChange.seamless(null, second));
        assertThrows(IllegalArgumentException.class, () -> LevelChange.seamless(exit, null));
        assertThrows(IllegalArgumentException.class, () -> LevelChange.seamless(exit, second, null));
        final Level noEntry = LevelReader.read(LevelGame.json(level(1, "")), null, null);
        assertThrows(IllegalArgumentException.class, () -> LevelChange.seamless(exit, noEntry));
    }

    /**
     * An offset must be finite.
     */
    @Test
    void testOffset()
    {
        assertEquals(0.0, LevelOffset.ZERO.x());
        assertThrows(IllegalArgumentException.class, () -> new LevelOffset(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelOffset(0.0, Double.POSITIVE_INFINITY));
    }
}
