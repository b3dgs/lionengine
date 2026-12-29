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
package com.b3dgs.lionengine.composition.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the maps of a level in a {@link WorldScene}: drawn in the order of the level with the objects over the ground,
 * replaced while the scene plays, handed to the collision system with their marks, and drawn where the change of level
 * placed them (REQ-SCENE-001, REQ-SCENE-009, ADR-0481).
 */
final class WorldSceneLevelTest
{
    /** The side of a tile, in pixels, for one meter. */
    private static final int TILE = 16;
    /** The size of the view, in tiles. */
    private static final int SIZE = 4;
    /** The size of the view, in pixels. */
    private static final int PIXELS = SIZE * TILE;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The name of the ground layer. */
    private static final String GROUND = "ground";
    /** Rounds of the allocation test. */
    private static final int ROUNDS = 1_000;
    /** Allocation tolerance, in bytes, over the measured steps and frames. */
    private static final long ALLOCATION_TOLERANCE = 1_024L;
    /** The key of the level. */
    private static final ResourceKey LEVEL = new ResourceKey("levels/level.json");
    /** The key of the level on an isometric grid. */
    private static final ResourceKey ISOMETRIC = new ResourceKey("levels/isometric.json");

    /** Render backend and texture store. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The command buffer of the frame. */
    private final CommandBuffer commands = new CommandBuffer(PIXELS, PIXELS, 4);
    /** The world. */
    private final World world = new World();
    /** The camera, on the bottom-left tiles. */
    private final Camera camera = new Camera(PIXELS, PIXELS, SIZE);
    /** The view. */
    private final Views views = new Views(List.of(new View(camera, new Viewport(0, 0, PIXELS, PIXELS))));
    /** The collision system. */
    private CollisionSystem collision;
    /** The resources. */
    private Resources resources;
    /** The sheets. */
    private SheetGroup group;
    /** The maps of the level: back, ground and front, each with one tile in the column of its index. */
    private LevelMaps maps;
    /** The texture of the game layer. */
    private int texture;

    /**
     * Creates the level and the collision system.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(new ResourceKey("levels/tiles.png"), PngWriter.rgba(TILE * 2, TILE, new int[TILE * 2 * TILE]).write());
        put(provider,
            "levels/tiles.json",
            "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"levels/tiles.png\","
                                 + " \"cellWidth\": 16, \"cellHeight\": 16, \"columns\": 2, \"rows\": 1,"
                                 + " \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}");
        put(provider,
            LEVEL.path(),
            level(""));
        put(provider,
            ISOMETRIC.path(),
            level("\"grid\": {\"shape\": \"ISOMETRIC\", \"cellWidth\": 16, \"cellHeight\": 8}, "));
        resources = new Resources(provider);
        group = new SheetGroup(new ImageCache(resources, backend));
        maps = load(LEVEL);
        world.register(Transformable.TYPE);
        world.register(Collidable.TYPE);
        world.register(Movable.TYPE);
        world.register(Jumpable.TYPE);
        collision = new CollisionSystem(world);
        camera.setPosition(SIZE / 2.0, SIZE / 2.0);
        camera.capture();
        texture = backend.getTextureStore().create(1, 1, new int[1]);
    }

    /**
     * Releases the sheets.
     */
    @AfterEach
    void release()
    {
        maps.getLayers().close();
        group.release();
    }

    /**
     * Stores a text file.
     *
     * @param provider The provider.
     * @param path The path of the file.
     * @param text The text.
     */
    private static void put(FakeResourceProvider provider, String path, String text)
    {
        provider.put(new ResourceKey(path), text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Writes a tile layer.
     *
     * @param name The name.
     * @param row The tiles of its row.
     * @return The layer.
     */
    private static String layer(String name, String row)
    {
        return "{\"name\": \"" + name + "\", \"tileset\": \"levels/tiles.json\", \"rows\": [\"" + row + "\"]}";
    }

    /**
     * Writes a level of three layers, each with one tile in the column of its index.
     *
     * @param grid The member of its grid, empty for square cells.
     * @return The text.
     */
    private static String level(String grid)
    {
        return "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 4, \"height\": 1, " + grid + "\"layers\": ["
               + layer("back", "0 . . .")
               + ','
               + layer(GROUND, ". 0 . .")
               + ','
               + layer("front", ". . 0 .")
               + "]}";
    }

    /**
     * Creates the maps of a level.
     *
     * @param key The key of the level.
     * @return The maps, new.
     */
    private LevelMaps load(ResourceKey key)
    {
        return LevelMaps.create(new LevelLoader(resources).load(key), group, resources);
    }

    /**
     * Starts the builder of a scene whose game layer is one sprite.
     *
     * @return The builder.
     */
    private WorldSceneBuilder builder()
    {
        return WorldScene.builder(commands, world, views).layers((buffer, frame) -> buffer.add(texture, 0, 0, 1, 1));
    }

    /**
     * Renders a frame.
     *
     * @param scene The scene.
     * @return The horizontal position of each tile in pixels, {@code -1} for the sprite of the game, in order.
     */
    private List<Integer> frame(WorldScene scene)
    {
        commands.clear();
        scene.render(0.0, STEP);
        backend.present(commands);
        final List<Integer> drawn = new ArrayList<>();
        for (final RecordedCommand command : backend.getLastFrame())
        {
            drawn.add(Integer.valueOf(command.getTexture() == texture ? -1 : Math.round(command.getX())));
        }
        return drawn;
    }

    /**
     * The maps are drawn in the order of the level, the game's layers over the ground and under the maps above it.
     */
    @Test
    void testOrder()
    {
        final WorldScene scene = builder().level(maps, GROUND, collision).build();
        assertEquals(List.of(0, TILE, -1, TILE * 2), frame(scene));

        scene.setLevel(maps, "back");
        assertEquals(List.of(0, -1, TILE, TILE * 2), frame(scene));
        scene.setLevel(maps, "front");
        assertEquals(List.of(0, TILE, TILE * 2, -1), frame(scene));
    }

    /**
     * The ground and its marks are in the collision system from the entry to the exit, and those the game set meanwhile
     * are kept.
     */
    @Test
    void testCollision()
    {
        final WorldScene scene = builder().level(maps, GROUND, collision).build();
        assertNull(collision.getTiles());

        scene.enter();
        assertSame(maps.getLayers().getMap(GROUND), collision.getTiles());
        assertSame(maps.getMarks(GROUND), collision.getMarkQuery());
        scene.exit();
        assertNull(collision.getTiles());
        assertNull(collision.getMarkQuery());

        scene.enter();
        final ShapeQuery tiles = (area, results) -> 0;
        final MarkQuery marks = maps.getMarks("back");
        collision.setTiles(tiles);
        collision.setMarkQuery(marks);
        scene.exit();
        assertSame(tiles, collision.getTiles());
        assertSame(marks, collision.getMarkQuery());
    }

    /**
     * A level set while the scene plays replaces the one drawn and handed to the collision system, at once; set before,
     * it is handed at the entry. The maps replaced stay open.
     */
    @Test
    void testSetLevel()
    {
        final LevelMaps next = load(LEVEL);
        final TileMap nextGround = next.getLayers().getMap(GROUND);
        nextGround.set(3, 0, 0);
        final WorldScene scene = builder().level(maps, GROUND, collision).build();
        scene.setLevel(maps, GROUND);
        assertNull(collision.getTiles());
        scene.enter();

        scene.setLevel(next, GROUND);

        assertSame(nextGround, collision.getTiles());
        assertSame(next.getMarks(GROUND), collision.getMarkQuery());
        assertEquals(List.of(0, TILE, TILE * 3, -1, TILE * 2), frame(scene));
        assertFalse(maps.getLayers().getMap(GROUND).isClosed());
        scene.exit();
        assertNull(collision.getTiles());
        next.getLayers().close();
    }

    /**
     * A scene of one map, or without map, takes a level; without a collision system nothing is handed.
     */
    @Test
    void testFromOneMap()
    {
        final TileMap ground = maps.getLayers().getMap(GROUND);
        final WorldScene one = builder().level(maps, GROUND, collision).tileMap(ground, collision).build();
        assertEquals(List.of(TILE, -1), frame(one));
        one.enter();
        assertNull(collision.getMarkQuery());
        one.setLevel(maps, "back");
        assertSame(maps.getLayers().getMap("back"), collision.getTiles());
        one.exit();

        final WorldScene none = builder().build();
        none.enter();
        none.setLevel(maps, GROUND);
        assertEquals(List.of(0, TILE, -1, TILE * 2), frame(none));
        assertNull(collision.getTiles());
        none.exit();
    }

    /**
     * A map is drawn where it is placed, as a change of level leaves it.
     */
    @Test
    void testPlacement()
    {
        for (final TileMap map : maps.getLayers().getMaps())
        {
            map.setPlacement(1.0, 0.5, 1.0);
        }
        final WorldScene scene = builder().level(maps, GROUND, collision).build();

        assertEquals(List.of(TILE, TILE * 2, -1, TILE * 3), frame(scene));
        assertEquals(PIXELS - TILE - TILE / 2, Math.round(backend.getLastFrame().get(0).getY()));
    }

    /**
     * The maps of an isometric level are drawn on their diamonds, in the order of the level with the objects over the
     * ground, where they are placed; its ground stops no object (REQ-MAP-028).
     */
    @Test
    void testIsometric()
    {
        final LevelMaps isometric = load(ISOMETRIC);
        final WorldScene scene = builder().level(isometric, GROUND, collision).build();
        scene.enter();
        assertNull(collision.getTiles());
        assertNull(collision.getMarkQuery());

        assertEquals(List.of(0, TILE / 2, -1, TILE), frame(scene));
        final float first = backend.getLastFrame().get(0).getY();
        assertEquals(TILE / 4, Math.round(backend.getLastFrame().get(1).getY() - first));

        for (final TileMap map : isometric.getLayers().getMaps())
        {
            map.setPlacement(1.0, 0.5, 1.0);
        }
        assertEquals(List.of(TILE, TILE + TILE / 2, -1, TILE * 2), frame(scene));
        assertEquals(-TILE / 2, Math.round(backend.getLastFrame().get(0).getY() - first));

        scene.setLevel(maps, GROUND);
        assertSame(maps.getLayers().getMap(GROUND), collision.getTiles());
        assertEquals(List.of(0, TILE, -1, TILE * 2), frame(scene));
        scene.exit();
        isometric.getLayers().close();
    }

    /**
     * A step advances the animated tiles of every map.
     */
    @Test
    void testAnimatedTiles()
    {
        final TileMap front = maps.getLayers().getMap("front");
        front.getTileset().setAnimation(0, new Animation(new int[] {0, 1}, STEP, AnimationLoop.LOOP));
        final WorldScene scene = builder().level(maps, GROUND, collision).build();
        frame(scene);
        final RenderCommand readCommand = new RenderCommand();
        commands.readEntry(3, readCommand);
        assertEquals(0, readCommand.getSourceX());

        scene.update(STEP);

        frame(scene);
        commands.readEntry(3, readCommand);
        assertEquals(TILE, readCommand.getSourceX());
    }

    /**
     * Missing arguments, a level without the ground layer and a collision system where nothing moves are refused, and
     * change nothing.
     */
    @Test
    void testRefusals()
    {
        final World still = new World();
        still.register(Transformable.TYPE);
        still.register(Collidable.TYPE);
        final CollisionSystem objects = new CollisionSystem(still);
        final WorldSceneBuilder builder = builder().level(maps, GROUND, collision);

        assertThrows(IllegalArgumentException.class, () -> builder.level(null, GROUND, collision));
        assertThrows(IllegalArgumentException.class, () -> builder.level(maps, null, collision));
        assertThrows(IllegalArgumentException.class, () -> builder.level(maps, "sky", collision));
        assertThrows(IllegalArgumentException.class, () -> builder.level(maps, GROUND, null));
        assertThrows(IllegalStateException.class, () -> builder.level(maps, GROUND, objects));
        final WorldScene scene = builder.build();
        assertThrows(IllegalArgumentException.class, () -> scene.setLevel(null, GROUND));
        assertThrows(IllegalArgumentException.class, () -> scene.setLevel(maps, null));
        assertThrows(IllegalArgumentException.class, () -> scene.setLevel(maps, "sky"));
        assertEquals(List.of(0, TILE, -1, TILE * 2), frame(scene));
    }

    /**
     * A step and a frame of a level allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final WorldScene scene = builder().level(maps, GROUND, collision).build();
        scene.enter();

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ROUNDS; i++)
            {
                scene.update(STEP);
                commands.clear();
                scene.render(1.0, STEP);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated);
        scene.exit();
    }
}
