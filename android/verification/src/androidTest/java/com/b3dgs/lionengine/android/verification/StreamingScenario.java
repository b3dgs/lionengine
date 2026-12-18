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
package com.b3dgs.lionengine.android.verification;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.IntBinaryOperator;

import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.composition.LevelChange;
import com.b3dgs.lionengine.composition.LevelObjectKind;
import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.composition.LevelOffset;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelPreload;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelRequest;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The scenario of the level streaming (REQ-SCENE-009, ADR-0443) of the device test {@code StreamingTest}: the
 * scenario of {@code LevelStreamingExample} of {@code lionengine-examples}, which is desktop only and so not on the
 * device, built again over the shared modules. Two levels of {@value #WIDTH} by {@value #HEIGHT} cells over two
 * tilesets of 256 tiles each (a PNG image of 512 by 512 pixels), with {@value #OBJECTS} runners, are generated in
 * memory; the first is played while the second is preloaded on the workers, then changed to in one step, placed so
 * that its entry lies on the exit of the first, then the old maps are closed one per step. The loop runs on a
 * controllable clock, one update step per iteration, and the longest iteration (the delivery of the inbox, then the
 * step) of each phase is measured in nanoseconds.
 */
final class StreamingScenario
{
    /** The key of the first level, played from the start. */
    static final ResourceKey FIRST = new ResourceKey("streaming/first.json");
    /** The key of the second level, preloaded. */
    static final ResourceKey SECOND = new ResourceKey("streaming/second.json");
    /** The width of a level, in cells. */
    static final int WIDTH = 212;
    /** The height of a level, in cells. */
    static final int HEIGHT = 15;
    /** The number of objects of a level. */
    static final int OBJECTS = 60;
    /** The duration of one update step at 60 steps per second, in nanoseconds: the budget of a step. */
    static final long FRAME_BUDGET_NANOS = 16_666_667L;
    /** The phases of the scenario: play, preload, change, release, done. */
    static final String[] PHASES =
    {
        "play", "preload", "change", "release", "done"
    };

    /** The registry id of the runner. */
    private static final String RUNNER = "examples:runner";
    /** The name of the tile layer the runners walk on. */
    private static final String GROUND = "ground";
    /** The number of tiles of a tileset. */
    private static final int TILES = 256;
    /** The side of a tile, in pixels. */
    private static final int CELL = 32;
    /** The number of columns and rows of a tileset. */
    private static final int GRID = 16;
    /** The distance between two runners, in meters. */
    private static final double SPACING = 3.4;
    /** The first runner, in meters from the left of the level. */
    private static final double FIRST_RUNNER = 4.0;
    /** The number of speeds of the runners. */
    private static final int SPEEDS = 5;
    /** The rows of the ground, solid. */
    private static final int GROUND_ROWS = 2;
    /** The period of the scenery, in cells. */
    private static final int PERIOD = 4;
    /** The factors of the tiles of the scenery. */
    private static final int[] SCATTER = {7, 13};
    /** The multiplier of the generator of the pixels. */
    private static final int MULTIPLIER = 1_103_515_245;
    /** The increment of the generator of the pixels. */
    private static final int INCREMENT = 12_345;
    /** The opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** The shift that keeps the color of a generated pixel. */
    private static final int COLOR_SHIFT = 8;
    /** The tilesets of the first layer of the levels. */
    private static final String[] GROUND_SETS = {"streaming/a.json", "streaming/c.json"};
    /** The tilesets of the second layer of the levels. */
    private static final String[] SCENERY_SETS = {"streaming/b.json", "streaming/d.json"};
    /** The exit of the first level, to the entry of the second. */
    private static final String EXIT = ", \"exits\": [{\"name\": \"door\", \"area\": [205.0, 2.0, 5.0, 10.0],"
                                       + " \"level\": \"streaming/second.json\", \"entry\": \"start\","
                                       + " \"transition\": \"SEAMLESS\"}]";
    /** The duration of a frame of the controllable clock, in nanoseconds: 60 Hz. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The frames after which the run gives up. */
    private static final int MAX_FRAMES = 2_000;
    /** The pause between two frames, which lets the workers work, in milliseconds. */
    private static final long PACE_MILLIS = 1L;
    /** The frame at which the preload starts. */
    private static final int START_FRAME = 20;
    /** The frame from which the change happens, once the preload is ready. */
    private static final int CHANGE_FRAME = 90;
    /** The width of the runner, in meters. */
    private static final double RUNNER_WIDTH = 0.75;
    /** The height of the runner, in meters. */
    private static final double RUNNER_HEIGHT = 0.875;
    /** The gravity of the runner, in meters per second squared. */
    private static final double GRAVITY = -30.0;
    /** The default speed of a runner, in meters per second. */
    private static final double DEFAULT_SPEED = 6.0;
    /** The schema of the values of a runner. */
    private static final Schema SCHEMA = new Schema();
    /** The speed of a runner. */
    private static final Parameter<Double> SPEED = SCHEMA.real("speed")
                                                         .description("Speed of the run to the right.")
                                                         .unit(Unit.METERS_PER_SECOND)
                                                         .min(0.0)
                                                         .defaultValue(Double.valueOf(DEFAULT_SPEED));

    static
    {
        SCHEMA.close();
    }

    /** The phase of the step run last, as an index of {@link #PHASES}. */
    private int phase;
    /** The frame. */
    private int frame;
    /** The updates the preload was pending for. */
    private int preloadSteps;
    /** The offset of the second level. */
    private LevelOffset offset = LevelOffset.ZERO;
    /** The failure of the preload, {@code null} if none. */
    private RuntimeException failure;
    /** The preload, {@code null} before it starts. */
    private LevelPreload preload;

    /** The resources. */
    private final Resources resources;
    /** The world of the objects. */
    private final World world = new World();
    /** The collision system. */
    private final CollisionSystem collision;
    /** The workers. */
    private final WorkerPool workers;
    /** The image cache. */
    private final ImageCache cache;
    /** The sheet group. */
    private final SheetGroup group;
    /** The builder of the objects of a level. */
    private final LevelObjects builder;
    /** The check of the values of the objects of a level. */
    private final ValuesCheck check;
    /** The change of level. */
    private final LevelChange change;
    /** The inbox of the loop, set once the loop is created. */
    private Inbox inbox;
    /** The level played. */
    private Level level;
    /** The maps of the level played. */
    private LevelMaps maps;
    /** The objects of the level played. */
    private long[] ids;

    /**
     * Creates the game and plays its first level.
     *
     * @param resources The resources of the levels.
     * @param textures The texture store of the render backend.
     * @param workers The loading worker pool of the platform.
     */
    private StreamingScenario(Resources resources, TextureStore textures, WorkerPool workers)
    {
        super();
        this.resources = resources;
        this.workers = workers;
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
        traits.register("lionengine:transformable", transformables, Transformable.FACTORY);
        traits.register("lionengine:movable", movables, Movable.FACTORY);
        traits.register("lionengine:gravity", gravities, Gravity.FACTORY);
        traits.register("lionengine:collidable", collidables, Collidable.FACTORY);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, null);
        world.addSystem(collision, CollisionSystem.SLOT);

        final Registry<LevelObjectKind> kinds = new Registry<>();
        kinds.register(RUNNER, SCHEMA, values ->
        {
            final double speed = SPEED.readDouble(values);
            return (x, y) ->
            {
                final long id = world.create();
                final double center = y + RUNNER_HEIGHT / 2.0;
                final Transformable transformable = transformables.add(id);
                transformable.setSize(RUNNER_WIDTH, RUNNER_HEIGHT);
                transformable.setPosition(x, center);
                transformable.setPreviousPosition(x, center);
                movables.add(id).setVelocity(speed, 0.0);
                gravities.add(id).setAcceleration(GRAVITY);
                collidables.add(id).setSize(RUNNER_WIDTH, RUNNER_HEIGHT);
                return id;
            };
        });
        builder = new LevelObjects(resources, traits, kinds, world);
        check = LevelObjects.check(resources, traits, kinds);
        cache = new ImageCache(resources, textures);
        group = new SheetGroup(cache);
        change = new LevelChange(world, builder, collision, GROUND);
        level = LevelReader.load(resources, FIRST, null, check);
        maps = LevelMaps.create(level, group, resources);
        ids = builder.build(level);
        collision.setShapeQuery(maps.getMap(GROUND));
    }

    /**
     * Creates the resources of the two levels, their tilesets and their images, generated in memory.
     *
     * @return The resources.
     * @throws UncheckedIOException If a file cannot be written to memory.
     */
    static Resources createResources()
    {
        final MemoryProvider memory = new MemoryProvider();
        try
        {
            put(memory, FIRST, level(0, EXIT));
            put(memory, SECOND, level(1, ""));
            for (int i = 0; i < GROUND_SETS.length; i++)
            {
                writeTileset(memory, GROUND_SETS[i]);
                writeTileset(memory, SCENERY_SETS[i]);
            }
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return new Resources(memory);
    }

    /**
     * Runs the scenario: the first level is played, the second is preloaded, then changed to, then the old maps are
     * closed.
     *
     * @param resources The resources, from {@link #createResources()}.
     * @param textures The texture store of the render backend.
     * @param workers The loading worker pool of the platform.
     * @return The measure.
     * @throws IllegalStateException If the scenario does not end.
     */
    static Result run(Resources resources, TextureStore textures, WorkerPool workers)
    {
        final StreamingScenario scenario = new StreamingScenario(resources, textures, workers);
        final long[] longest = new long[PHASES.length];
        final SceneManager scenes = new SceneManager();
        final long[] now = new long[1];
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> now[0], new Log(), scenes, scenes);
        scenario.inbox = loop.getInbox();
        scenes.switchTo(scenario.new Playing());
        int frames = 0;
        while (scenario.phase != PHASES.length - 1 && frames < MAX_FRAMES && loop.getState() != LoopState.STOPPED)
        {
            final long start = System.nanoTime();
            loop.iterate();
            final long duration = System.nanoTime() - start;
            longest[scenario.phase] = Math.max(longest[scenario.phase], duration);
            now[0] += FRAME_NANOS;
            frames++;
            pause();
        }
        scenes.clear();
        final Result result = new Result(scenario.preloadSteps,
                                         scenario.ids.length,
                                         scenario.offset.x(),
                                         scenario.offset.y(),
                                         longest);
        final boolean done = scenario.phase == PHASES.length - 1;
        scenario.maps.close();
        scenario.group.release();
        if (scenario.failure != null)
        {
            throw scenario.failure;
        }
        if (!done)
        {
            throw new IllegalStateException("The scenario did not end in " + frames + " frames");
        }
        return result;
    }

    /**
     * Waits a little, so that the loading workers run between two frames, as they do between two frames of a game.
     */
    private static void pause()
    {
        try
        {
            Thread.sleep(PACE_MILLIS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Writes a tileset file and its image.
     *
     * @param memory The provider.
     * @param tileset The key of the tileset file.
     * @throws IOException If a file cannot be written.
     */
    private static void writeTileset(MemoryProvider memory, String tileset) throws IOException
    {
        final String image = tileset.replace(".json", ".png");
        put(memory,
            new ResourceKey(tileset),
            "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"" + image + "\", \"cellWidth\": "
                                      + CELL + ", \"cellHeight\": " + CELL + ", \"columns\": " + GRID + ", \"rows\": "
                                      + GRID + ", \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}");
        try (OutputStream output = memory.openWrite(new ResourceKey(image)))
        {
            new PngEncoder().encode(image(tileset.hashCode()), output);
        }
    }

    /**
     * Returns the text of a level.
     *
     * @param which The index of the tilesets of the level.
     * @param places The exits of the object layer, after its objects.
     * @return The text.
     */
    private static String level(int which, String places)
    {
        final StringBuilder text = new StringBuilder(32 * 1024);
        text.append("{\"format\": \"lionengine.level\", \"version\": 1, \"width\": ")
            .append(WIDTH)
            .append(", \"height\": ")
            .append(HEIGHT)
            .append(", \"layers\": [\n");
        layer(text, "ground", GROUND_SETS[which], (x, y) -> y < GROUND_ROWS ? 0 : -1);
        layer(text,
              "scenery",
              SCENERY_SETS[which],
              (x, y) -> (x + y) % PERIOD == 0 && y >= GROUND_ROWS ? (x * SCATTER[0] + y * SCATTER[1]) % TILES : -1);
        text.append("{\"name\": \"things\", \"objects\": [");
        for (int i = 0; i < OBJECTS; i++)
        {
            text.append(i > 0 ? ",\n" : "\n")
                .append("{\"id\": \"")
                .append(RUNNER)
                .append("\", \"x\": ")
                .append(FIRST_RUNNER + i * SPACING)
                .append(", \"y\": 2.0, \"values\": {\"speed\": ")
                .append(1.0 + i % SPEEDS)
                .append("}}");
        }
        text.append("], \"entries\": [{\"name\": \"start\", \"point\": [2.0, 3.0]}]").append(places).append("}]}");
        return text.toString();
    }

    /**
     * Appends a tile layer.
     *
     * @param text The text of the level.
     * @param name The name of the layer.
     * @param tileset The key of its tileset file.
     * @param tile The tile of a cell by its column and its row from the bottom, {@code -1} for an empty cell.
     */
    private static void layer(StringBuilder text, String name, String tileset, IntBinaryOperator tile)
    {
        text.append("{\"name\": \"").append(name).append("\", \"tileset\": \"").append(tileset);
        text.append("\", \"rows\": [");
        for (int y = 0; y < HEIGHT; y++)
        {
            text.append(y > 0 ? ",\n\"" : "\n\"");
            for (int x = 0; x < WIDTH; x++)
            {
                final int index = tile.applyAsInt(x, y);
                text.append(x > 0 ? " " : "").append(index < 0 ? "." : Integer.toString(index));
            }
            text.append('"');
        }
        text.append("]},\n");
    }

    /**
     * Returns the image of a tileset: a pattern that compresses badly, as a drawn image does.
     *
     * @param seed The seed of the pattern.
     * @return The pixels.
     */
    private static PixelBuffer image(int seed)
    {
        final int side = CELL * GRID;
        final PixelBuffer pixels = new PixelBuffer(side, side);
        int value = seed;
        for (int y = 0; y < side; y++)
        {
            for (int x = 0; x < side; x++)
            {
                value = value * MULTIPLIER + INCREMENT;
                pixels.setPixel(x, y, OPAQUE | value >>> COLOR_SHIFT);
            }
        }
        return pixels;
    }

    /**
     * Writes a text file.
     *
     * @param memory The provider.
     * @param key The key of the file.
     * @param text The text.
     * @throws IOException If the file cannot be written.
     */
    private static void put(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Returns the first exit of the level played.
     *
     * @return The exit.
     */
    private LevelExit findExit()
    {
        for (final LevelLayer layer : level.layers())
        {
            if (layer instanceof final ObjectLayer objects && !objects.exits().isEmpty())
            {
                return objects.exits().get(0);
            }
        }
        throw new IllegalStateException("The level played has no exit");
    }

    /**
     * Advances the preload, then the change and the release.
     */
    private void advance()
    {
        if (preload.getState() == AsyncState.PENDING)
        {
            preload.update();
            preloadSteps++;
            phase = 1;
        }
        else if (preload.getState() == AsyncState.READY && phase == 1 && frame >= CHANGE_FRAME)
        {
            offset = LevelChange.seamless(findExit(), preload.getLevel());
            final long[] next = change.change(preload, ids, maps, offset);
            level = preload.getLevel();
            maps = preload.getMaps();
            ids = next;
            phase = 2;
        }
        else if (preload.getState() == AsyncState.FAILED)
        {
            failure = preload.getFailure();
            phase = PHASES.length - 1;
        }
        else if (phase == 2 || phase == 3)
        {
            change.update();
            phase = change.getReleasing() == 0 ? PHASES.length - 1 : 3;
        }
    }

    /**
     * The measure of a run: the longest iteration of the loop in each phase, in nanoseconds.
     *
     * @param preloadSteps The updates the preload was pending for.
     * @param objects The objects of the level changed to.
     * @param offsetX The horizontal offset the second level was placed at, in meters.
     * @param offsetY The vertical offset the second level was placed at, in meters.
     * @param longest The longest iteration of each phase, by index of {@link #PHASES}.
     */
    record Result(int preloadSteps, int objects, double offsetX, double offsetY, long[] longest)
    {
        /**
         * Returns the longest iteration of the whole scenario: the number the budget of a step is compared with.
         *
         * @return The duration in nanoseconds.
         */
        long longestNanos()
        {
            long max = 0L;
            for (final long duration : longest)
            {
                max = Math.max(max, duration);
            }
            return max;
        }
    }

    /**
     * The scene: it plays the first level, starts the preload of the second at a given frame, advances it once per
     * step, changes to it in one step when it is ready and the player reaches the exit, then closes the old maps one
     * per step.
     */
    private final class Playing implements Scene
    {
        @Override
        public void enter()
        {
            // The game plays its first level already.
        }

        @Override
        public void update(double stepSeconds)
        {
            world.update(stepSeconds);
            frame++;
            if (frame == START_FRAME)
            {
                preload = LevelPreload.start(new LevelRequest(resources, SECOND, null, check),
                                             cache,
                                             group,
                                             workers,
                                             inbox);
            }
            if (preload != null && phase != PHASES.length - 1)
            {
                advance();
            }
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // The measure is about the steps: nothing is drawn.
        }

        @Override
        public void exit()
        {
            if (preload != null && preload.getState() == AsyncState.PENDING)
            {
                preload.cancel();
            }
        }

        @Override
        public void dispose()
        {
            // The scenario owns what the scene uses.
        }
    }
}
