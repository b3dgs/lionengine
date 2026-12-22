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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.WavWriter;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests {@link WorldScene} and {@link WorldSceneBuilder}: the step and frame orders, the music on entry and exit, the
 * collision hand-over of the tile map, the refusals and no allocation per step and frame (REQ-SCENE-001, REQ-MAP-005,
 * REQ-MAP-008, ADR-0151).
 */
final class WorldSceneTest
{
    /** Logical frame width, two views side by side. */
    private static final int FRAME_WIDTH = 64;
    /** Logical frame height. */
    private static final int FRAME_HEIGHT = 32;
    /** Size of a tile and of a view, in pixels. */
    private static final int TILE = 16;
    /** View size in pixels. */
    private static final int VIEW = 32;
    /** Map width in tiles. */
    private static final int MAP_WIDTH = 8;
    /** Map height in tiles. */
    private static final int MAP_HEIGHT = 4;
    /** View width in meters: 16 pixels per meter, one tile per meter. */
    private static final double VIEW_WIDTH = 2.0;
    /** Step of the tests, in seconds. */
    private static final double STEP = 0.25;
    /** Drift of the background, in pixels per second. */
    private static final double DRIFT = 8.0;
    /** Frames of the music. */
    private static final int MUSIC_FRAMES = 4_410;
    /** Sample rate of the music. */
    private static final int RATE = 22_050;
    /** Bits per sample of the music. */
    private static final int BITS = 16;
    /** Rounds of the allocation test. */
    private static final int ROUNDS = 1_000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Image of the background. */
    private static final ResourceKey SKY = new ResourceKey("sky.png");
    /** Image of the tiles. */
    private static final ResourceKey TILES_IMAGE = new ResourceKey("tiles.png");
    /** Sheet of the tiles. */
    private static final ResourceKey TILES = new ResourceKey("tiles");
    /** Music. */
    private static final ResourceKey MUSIC = new ResourceKey("music.wav");
    /** Left view. */
    private static final Viewport LEFT = new Viewport(0, 0, VIEW, FRAME_HEIGHT);
    /** Right view. */
    private static final Viewport RIGHT = new Viewport(VIEW, 0, VIEW, FRAME_HEIGHT);

    /**
     * Writes a mono 16-bit WAV file.
     *
     * @param frames The frames.
     * @return The file bytes.
     */
    private static byte[] wav(int frames)
    {
        return WavWriter.write(new PcmBuffer(new PcmFormat(RATE, PcmFormat.MONO), new short[frames]), BITS);
    }

    /**
     * Creates a camera of a view, centered on the bottom-left tiles of the map.
     *
     * @return The camera.
     */
    private static Camera camera()
    {
        final Camera camera = new Camera(VIEW, FRAME_HEIGHT, VIEW_WIDTH);
        camera.setPosition(1.0, 1.0);
        camera.capture();
        return camera;
    }

    /** Render backend and texture store. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Command buffer of the frame. */
    private final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, 4);
    /** World of the scene. */
    private final World world = new World();
    /** Positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** Collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** Velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** Jumps. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** Collision system with the tile storages, no shape query. */
    private final CollisionSystem collision = new CollisionSystem(world,
                                                                  transformables,
                                                                  collidables,
                                                                  movables,
                                                                  jumpables,
                                                                  null);
    /** Camera of the left view. */
    private final Camera left = camera();
    /** Camera of the right view. */
    private final Camera right = camera();
    /** The two views. */
    private final Views views = Views.split(SplitLayout.SIDE_BY_SIDE, FRAME_WIDTH, FRAME_HEIGHT, List.of(left, right));
    /** Audio backend. */
    private final FakeAudioBackend audioBackend = new FakeAudioBackend(new InboxSpy());
    /** Audio system. */
    private final Audio audio = new Audio(audioBackend);
    /** Images. */
    private ImageCache cache;
    /** Tile sheets. */
    private SheetGroup group;
    /** Tile map: a solid bottom row. */
    private TileMap map;
    /** Image of the background. */
    private Image skyImage;
    /** Background layer. */
    private ParallaxLayer sky;
    /** Music. */
    private LongSound music;
    /** Texture of the game layer. */
    private int texture;

    /**
     * Creates the test.
     */
    WorldSceneTest()
    {
        super();
    }

    /**
     * Loads the images, the tile map and the music.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(SKY, PngWriter.rgba(VIEW, VIEW, new int[VIEW * VIEW]).write());
        provider.put(TILES_IMAGE, PngWriter.rgba(TILE * 2, TILE, new int[TILE * 2 * TILE]).write());
        provider.put(MUSIC, wav(MUSIC_FRAMES));
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, backend);
        group = new SheetGroup(cache);
        group.add(TILES, TILES_IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, TILES, MAP_WIDTH, MAP_HEIGHT);
        map.getTileset().setCollision(0, TileCollision.SOLID);
        for (int tx = 0; tx < MAP_WIDTH; tx++)
        {
            map.set(tx, 0, 0);
        }
        skyImage = cache.load(SKY);
        sky = new ParallaxLayer(skyImage);
        sky.setFactor(0.0, 0.0);
        sky.setDrift(DRIFT, 0.0);
        music = new LongSoundLoader(resources).stream(MUSIC);
        texture = backend.getTextureStore().create(1, 1, new int[1]);
    }

    /**
     * Releases the map and the images.
     */
    @AfterEach
    void release()
    {
        music.release();
        map.close();
        group.release();
        skyImage.release();
    }

    /**
     * Builds a scene with every part and the given hooks.
     *
     * @param events The recorded events.
     * @return The scene.
     */
    private WorldScene full(List<String> events)
    {
        return WorldScene.builder(commands, world, views)
                         .tileMap(map, collision)
                         .background(sky)
                         .music(audio, music)
                         .onStep(seconds -> events.add("hook"))
                         .layers((buffer, frame) -> buffer.add(texture, 0, 0, 1, 1))
                         .build();
    }

    /**
     * Renders a frame of the scene to the backend.
     *
     * @param scene The scene.
     * @return The commands of the frame.
     */
    private List<RecordedCommand> frame(WorldScene scene)
    {
        commands.clear();
        scene.render(0.0, STEP);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * A step captures the cameras, updates the world and flushes it, runs the hook, then updates the cameras, which
     * sample their target after the hook.
     */
    @Test
    void testStepOrder()
    {
        final List<String> events = new ArrayList<>();
        final long[] created = new long[1];
        world.addSystem(seconds ->
        {
            events.add("world");
            right.translate(1.0, 0.0);
            created[0] = world.create();
        }, 1);
        left.getFollow().setLookup((key, position) ->
        {
            events.add("follow left");
            position[0] = 1.0;
            position[1] = 1.0;
            return true;
        });
        left.getFollow().start(1L);
        right.getFollow().setLookup((key, position) ->
        {
            events.add("follow right");
            return false;
        });
        right.getFollow().start(1L);
        final WorldScene scene = WorldScene.builder(commands, world, views).onStep(seconds ->
        {
            events.add("hook");
            assertTrue(world.isAlive(created[0]), "Hook after the flush");
        }).build();
        final int before = right.getPixelX(1.0);

        scene.update(STEP);

        assertEquals(List.of("world", "hook", "follow left", "follow right"), events);
        // The move of the world is seen from the captured position: the capture ran before the world.
        assertEquals(before, right.getPixelX(0.0));
        assertEquals(before + TILE, right.getPixelX(1.0));
        assertSame(world, scene.getWorld());
        assertSame(views, scene.getViews());
    }

    /**
     * The background advances with the steps, as a layer advanced by the same time.
     */
    @Test
    void testBackgroundAdvance()
    {
        final WorldScene scene = WorldScene.builder(commands, world, views).background(sky).build();
        final List<Float> still = positions(frame(scene), LEFT);
        final ParallaxLayer reference = new ParallaxLayer(skyImage);
        reference.setFactor(0.0, 0.0);
        reference.setDrift(DRIFT, 0.0);
        reference.advance(STEP * 2);

        scene.update(STEP);
        scene.update(STEP);

        final List<Float> moved = positions(frame(scene), LEFT);
        commands.clear();
        reference.render(commands, 0.0, 0.0, VIEW, FRAME_HEIGHT);
        backend.present(commands);
        assertEquals(positions(backend.getLastFrame(), new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT)), moved);
        assertNotEquals(still, moved);
    }

    /**
     * Returns the horizontal positions of the commands of a viewport.
     *
     * @param frame The commands of a frame.
     * @param viewport The viewport.
     * @return The positions, in order.
     */
    private static List<Float> positions(List<RecordedCommand> frame, Viewport viewport)
    {
        final List<Float> positions = new ArrayList<>();
        for (final RecordedCommand command : frame)
        {
            if (viewport.equals(command.getViewport()))
            {
                positions.add(Float.valueOf(command.getX()));
            }
        }
        return positions;
    }

    /**
     * Each view draws its background, then its tile map, then the game's layers, inside its viewport.
     */
    @Test
    void testFrameOrder()
    {
        final WorldScene scene = full(new ArrayList<>());
        final int skyTexture = skyImage.getTexture();
        final int tileTexture = group.get(TILES).getImage().getTexture();

        final List<RecordedCommand> frame = frame(scene);

        final List<String> runs = new ArrayList<>();
        for (final RecordedCommand command : frame)
        {
            final String part = part(command.getTexture(), skyTexture, tileTexture);
            final String run = (LEFT.equals(command.getViewport()) ? "left " : "right ") + part;
            if (runs.isEmpty() || !runs.get(runs.size() - 1).equals(run))
            {
                runs.add(run);
            }
        }
        assertEquals(List.of("left sky", "left tiles", "left game", "right sky", "right tiles", "right game"), runs);
        assertEquals(RIGHT, frame.get(frame.size() - 1).getViewport());
    }

    /**
     * Names the part of the frame a texture belongs to.
     *
     * @param drawn The texture drawn.
     * @param skyTexture The texture of the background.
     * @param tileTexture The texture of the tiles.
     * @return The part.
     */
    private String part(int drawn, int skyTexture, int tileTexture)
    {
        if (drawn == skyTexture)
        {
            return "sky";
        }
        return drawn == tileTexture ? "tiles" : game(drawn);
    }

    /**
     * Names the game part.
     *
     * @param drawn The texture drawn.
     * @return The part.
     */
    private String game(int drawn)
    {
        return drawn == texture ? "game" : "unknown";
    }

    /**
     * The tile map is drawn with the whole-pixel rectangle of the camera: a camera one tile higher shows the solid
     * row one tile lower.
     */
    @Test
    void testTileMapRectangle()
    {
        final WorldScene scene = WorldScene.builder(commands, world, views).tileMap(map).build();
        final float low = frame(scene).get(0).getY();
        left.setPosition(1.0, 2.0);
        left.capture();

        final float high = frame(scene).get(0).getY();

        assertEquals(low + TILE, high);
    }

    /**
     * The music plays from the entry and stops at the exit.
     */
    @Test
    void testMusic()
    {
        final WorldScene scene = full(new ArrayList<>());
        assertFalse(music.isPlaying());

        scene.enter();

        assertTrue(music.isPlaying());
        assertEquals(1, audio.getLongPlayingCount());

        scene.exit();

        assertFalse(music.isPlaying());
        assertEquals(0, audio.getLongPlayingCount());
        assertFalse(music.isReleased());
    }

    /**
     * The tile map is the shape query and the platform query of the collision system from the entry to the exit; a
     * query the game set meanwhile is kept.
     */
    @Test
    void testCollisionHandOver()
    {
        final WorldScene scene = full(new ArrayList<>());
        assertNull(collision.getShapeQuery());

        scene.enter();

        assertSame(map, collision.getShapeQuery());
        final ShapeQuery platforms = collision.getPlatformQuery();
        assertNotNull(platforms);

        scene.exit();

        assertNull(collision.getShapeQuery());
        assertNull(collision.getPlatformQuery());

        scene.enter();
        final ShapeQuery other = (area, results) -> 0;
        collision.setShapeQuery(other);
        collision.setPlatformQuery(other);
        scene.exit();

        assertSame(other, collision.getShapeQuery());
        assertSame(other, collision.getPlatformQuery());
    }

    /**
     * A scene without the optional parts steps and renders nothing but the game's layers.
     */
    @Test
    void testMinimal()
    {
        final WorldScene scene = WorldScene.builder(commands, world, views).build();
        scene.enter();
        scene.update(STEP);

        assertTrue(frame(scene).isEmpty());
        scene.exit();
        assertEquals(0, audio.getLongPlayingCount());
    }

    /**
     * A step advances the animated tiles of the tile map, shown by the next frame (REQ-MAP-013, ADR-0462).
     */
    @Test
    void testAnimatedTiles()
    {
        map.getTileset().setAnimation(0, new Animation(new int[] {0, 1}, STEP, AnimationLoop.LOOP));
        final WorldScene scene = WorldScene.builder(commands, world, views).tileMap(map).build();
        scene.enter();
        commands.clear();
        scene.render(0.0, 0.0);
        assertEquals(0, commands.getSourceX(0));

        scene.update(STEP);
        commands.clear();
        scene.render(0.0, 0.0);
        assertEquals(TILE, commands.getSourceX(0));
        scene.exit();
    }

    /**
     * A map given without collision replaces the hand-over given before; each build is a new scene.
     */
    @Test
    void testBuilder()
    {
        final WorldSceneBuilder builder = WorldScene.builder(commands, world, views).tileMap(map, collision).tileMap(map);
        final WorldScene first = builder.build();

        first.enter();

        assertNull(collision.getShapeQuery());
        assertNotSame(first, builder.build());
    }

    /**
     * Refusals: null parts, a layer added twice, a collision system without the tile storages.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> WorldScene.builder(null, world, views));
        assertThrows(IllegalArgumentException.class, () -> WorldScene.builder(commands, null, views));
        assertThrows(IllegalArgumentException.class, () -> WorldScene.builder(commands, world, null));
        final WorldSceneBuilder builder = WorldScene.builder(commands, world, views).background(sky);
        assertThrows(IllegalArgumentException.class, () -> builder.background(sky));
        assertThrows(IllegalArgumentException.class, () -> builder.background(null));
        assertThrows(IllegalArgumentException.class, () -> builder.tileMap(null));
        assertThrows(IllegalArgumentException.class, () -> builder.tileMap(null, collision));
        assertThrows(IllegalArgumentException.class, () -> builder.tileMap(map, null));
        assertThrows(IllegalArgumentException.class, () -> builder.music(null, music));
        assertThrows(IllegalArgumentException.class, () -> builder.music(audio, null));
        assertThrows(IllegalArgumentException.class, () -> builder.onStep(null));
        assertThrows(IllegalArgumentException.class, () -> builder.layers(null));
        final CollisionSystem objects = new CollisionSystem(world, transformables, collidables);
        assertThrows(IllegalStateException.class, () -> builder.tileMap(map, objects));
    }

    /**
     * A step and a frame of a scene with every part allocate nothing beyond the view transforms of the cameras. The
     * baseline keeps its transforms, as the scene does: a transform that stays in the method is replaced by scalars
     * once the code is compiled, which would make the baseline depend on the compiler.
     */
    @Test
    void testNoAllocation()
    {
        final List<String> events = new ArrayList<>();
        final WorldScene scene = WorldScene.builder(commands, world, views)
                                           .tileMap(map, collision)
                                           .background(sky)
                                           .onStep(seconds -> events.clear())
                                           .layers((buffer, frame) -> buffer.add(texture, 0, 0, 1, 1))
                                           .build();
        scene.enter();
        final double[] sink = new double[1];
        final ViewTransform[] kept = new ViewTransform[1];
        final long baseline = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ROUNDS; i++)
            {
                kept[0] = left.getViewTransform(1.0);
                sink[0] += kept[0].scale();
                kept[0] = right.getViewTransform(1.0);
                sink[0] += kept[0].scale();
            }
        }, ALLOCATION_TOLERANCE);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ROUNDS; i++)
            {
                scene.update(STEP);
                commands.clear();
                scene.render(1.0, STEP);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < baseline + ALLOCATION_TOLERANCE, "Allocated " + allocated + ", baseline " + baseline);
        scene.exit();
    }
}
