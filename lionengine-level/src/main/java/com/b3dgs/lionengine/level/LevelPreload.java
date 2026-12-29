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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncLoading;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The next level loaded while the current one is played (REQ-SCENE-009, ADR-0443): the level file and its tileset
 * files are read and checked on a loading worker, each file once, each tileset image not yet in the image cache is
 * decoded on a worker, then the textures and the tile maps are made on the runtime thread a little at a time, one map
 * per step at most. Nothing is read on the runtime thread (ADR-0462).
 *
 * <p>
 * <b>Steps.</b> {@link #start(LevelLoader, ResourceKey, ImageCache, SheetGroup, WorkerPool, Inbox)} submits the
 * reading. The game calls {@link #update()} once per step, after the inbox is delivered. Each call does at most one of:
 * take the plan of the worker; make the sheet of one tileset (a tileset whose image is not cached yet asks the cache
 * for it with {@link ImageCache#loadAsync(ResourceKey, WorkerPool, Inbox)}, and its texture is created when the loop
 * delivers it, one image per step: the next image is asked for only once the previous one is in the cache); make one
 * tile map. A level with {@code n} tilesets and {@code m} tile layers is ready after {@code 1 + 2n + m} steps at most
 * when the workers are quicker than the loop ({@code 1 + n + m} when the images are cached), more when they are slower.
 * The tile maps are not chunked: a game that draws chunks attaches them to the maps it takes (ADR-0443). A map is made
 * whole in one step, whose time grows with its cells: about 10 ms for a million cells on a desktop, under a step of
 * 16.7 ms, and about 40 ms for four million (ADR-0475); a game cuts a larger level into several.
 * </p>
 *
 * <p>
 * <b>State.</b> {@link AsyncState#PENDING} until the last map is made, then {@link AsyncState#READY} with
 * {@link #getLevel()} and {@link #getMaps()}, or {@link AsyncState#FAILED} with the exception of the reading
 * ({@link LevelLoader#load(ResourceKey)}: a {@code ResourceException} or a {@code DefinitionException}), of a
 * decoding ({@link com.b3dgs.lionengine.graphics.ImageDecodingException}) or of the creation of a map, at the same
 * place and with the same message as when they are done at once. A failed or cancelled preload keeps no map: those it
 * made are closed. The tileset sheets it added to the group before stay there, unlike those of a failed
 * {@link LevelMaps#create}, because it makes one sheet per step: the next try uses them, and they are released with the
 * group (level-streaming.md, "Preload").
 * </p>
 *
 * <p>
 * <b>Ownership.</b> The preload owns the maps until it is {@link AsyncState#READY}: the game then owns them, closes
 * them, and releases them over several steps if it wants (the change of level of {@code composition} does).
 * </p>
 *
 * <p>
 * Thread: created and called on the runtime thread, the owner of the image cache; the workers only read and decode.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelPreload
{
    /** Error: the level is not ready. */
    private static final String ERROR_NOT_READY = "Level preload not ready: ";

    /**
     * Starts the preload of a level.
     *
     * @param loader The loader of the levels of the game (never {@code null}); its check is called on a loading worker.
     * @param key The resource key of the level file (never {@code null}).
     * @param cache The image cache of the game, which decodes the images of the tilesets (never {@code null}).
     * @param group The sheet group of the game over {@code cache}, receiving the sheet of each tileset not in it yet
     *            (never {@code null}); each map acquires its own handle on it.
     * @param workers The loading worker pool of the platform (never {@code null}).
     * @param inbox The inbox of the game loop (never {@code null}).
     * @return The preload, {@link AsyncState#PENDING}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the pool is closed.
     * @since 11.0.0
     */
    public static LevelPreload start(LevelLoader loader,
                                     ResourceKey key,
                                     ImageCache cache,
                                     SheetGroup group,
                                     WorkerPool workers,
                                     Inbox inbox)
    {
        Checks.notNull(loader, "Loader");
        Checks.notNull(key, "Key");
        Checks.notNull(cache, "Cache");
        Checks.notNull(group, "Group");
        Checks.notNull(workers, "Workers");
        Checks.notNull(inbox, "Inbox");
        final AsyncHandle<LevelPlan> reading = AsyncLoading.submit(workers,
                                                                   inbox,
                                                                   () -> LevelPlan.read(loader, key),
                                                                   plan -> plan);
        return new LevelPreload(cache, group, workers, inbox, reading);
    }

    /** The image cache. */
    private final ImageCache cache;
    /** The sheet group. */
    private final SheetGroup group;
    /** The worker pool. */
    private final WorkerPool workers;
    /** The inbox of the loop. */
    private final Inbox inbox;
    /** The reading of the plan, on a worker. */
    private final AsyncHandle<LevelPlan> reading;
    /** The names of the maps made. */
    private final List<String> names = new ArrayList<>();
    /** The maps made. */
    private final List<TileMap> maps = new ArrayList<>();
    /** The marks of the maps made. */
    private final List<TileMarks> marks = new ArrayList<>();
    /** The tile layers of the level. */
    private List<TileLayer> layers = List.of();
    /** The plan, {@code null} until read. */
    private LevelPlan plan;
    /** The image asked for, {@code null} when none. */
    private AsyncHandle<Image> image;
    /** The index of the next tileset to make. */
    private int tileset;
    /** The state. */
    private AsyncState state = AsyncState.PENDING;
    /** The failure, {@code null} unless failed. */
    private RuntimeException failure;
    /** The maps of the level, {@code null} until ready. */
    private LevelMaps result;

    /**
     * Creates the preload.
     *
     * @param cache The image cache.
     * @param group The sheet group.
     * @param workers The worker pool.
     * @param inbox The inbox of the loop.
     * @param reading The reading of the plan, submitted.
     */
    private LevelPreload(ImageCache cache,
                         SheetGroup group,
                         WorkerPool workers,
                         Inbox inbox,
                         AsyncHandle<LevelPlan> reading)
    {
        super();

        this.cache = cache;
        this.group = group;
        this.workers = workers;
        this.inbox = inbox;
        this.reading = reading;
    }

    /**
     * Advances the preload by one step of work, on the runtime thread, once per step of the game after the inbox is
     * delivered: nothing when the work of a worker is not delivered yet, or when the preload is not pending.
     *
     * @since 11.0.0
     */
    public void update()
    {
        if (state == AsyncState.PENDING)
        {
            try
            {
                advance();
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                fail(exception);
            }
        }
    }

    /**
     * Cancels the preload: what a worker still reads or decodes is discarded when it arrives, and the maps made are
     * closed. The tileset sheets already added to the group stay in it and are released with it.
     *
     * @return {@code true} if the preload was pending and is now {@link AsyncState#CANCELLED}, {@code false} if it
     *         had reached a final state.
     * @since 11.0.0
     */
    public boolean cancel()
    {
        final boolean cancelled = state == AsyncState.PENDING;
        if (cancelled)
        {
            state = AsyncState.CANCELLED;
            discard();
        }
        return cancelled;
    }

    /**
     * Returns the state.
     *
     * @return The state: {@link AsyncState#PENDING}, then one final state.
     * @since 11.0.0
     */
    public AsyncState getState()
    {
        return state;
    }

    /**
     * Returns the progress: the tilesets and the maps made over those of the level, {@code 0} until the level is
     * read.
     *
     * @return The progress in {@code [0, 1]}, {@code 1} when ready.
     * @since 11.0.0
     */
    public double getProgress()
    {
        final double progress;
        if (state == AsyncState.READY)
        {
            progress = 1.0;
        }
        else if (plan == null)
        {
            progress = 0.0;
        }
        else
        {
            progress = (double) (tileset + maps.size()) / (plan.keys().size() + layers.size());
        }
        return progress;
    }

    /**
     * Returns the failure.
     *
     * @return The exception of the reading, of a decoding or of the creation of a map when the state is
     *         {@link AsyncState#FAILED}, {@code null} otherwise.
     * @since 11.0.0
     */
    public RuntimeException getFailure()
    {
        return failure;
    }

    /**
     * Returns the level read.
     *
     * @return The level, with the links of its exits checked.
     * @throws IllegalStateException If the state is not {@link AsyncState#READY}.
     * @since 11.0.0
     */
    public Level getLevel()
    {
        checkReady();
        return plan.level();
    }

    /**
     * Returns the tile maps of the level, placed at the origin and filled, as {@link LevelMaps#create} makes them.
     *
     * @return The maps, owned by the caller from now on.
     * @throws IllegalStateException If the state is not {@link AsyncState#READY}.
     * @since 11.0.0
     */
    public LevelMaps getMaps()
    {
        checkReady();
        return result;
    }

    /**
     * Checks that the preload is ready.
     *
     * @throws IllegalStateException If it is not.
     */
    private void checkReady()
    {
        if (state != AsyncState.READY)
        {
            throw new IllegalStateException(ERROR_NOT_READY + state);
        }
    }

    /**
     * Does one step of work.
     */
    private void advance()
    {
        if (plan == null)
        {
            takePlan();
        }
        else if (tileset < plan.keys().size())
        {
            makeSheet();
        }
        else
        {
            makeMap();
        }
        if (state == AsyncState.PENDING && plan != null && isDone())
        {
            state = AsyncState.READY;
            result = LevelMaps.of(plan.level(), names, maps, marks);
        }
    }

    /**
     * Tells whether every sheet and every map is made.
     *
     * @return {@code true} when done.
     */
    private boolean isDone()
    {
        return tileset == plan.keys().size() && maps.size() == layers.size();
    }

    /**
     * Takes the plan once the worker delivered it.
     */
    private void takePlan()
    {
        final AsyncState done = reading.getState();
        if (done == AsyncState.READY)
        {
            plan = reading.get();
            layers = plan.level().getTileLayers();
        }
        else if (done != AsyncState.PENDING)
        {
            fail(reading.getFailure());
        }
    }

    /**
     * Makes the sheet of the next tileset: from the group when it holds it, else from its image, asked for to the
     * cache and made when delivered.
     */
    private void makeSheet()
    {
        final ResourceKey key = plan.keys().get(tileset);
        if (image == null && !group.has(key))
        {
            image = cache.loadAsync(plan.tilesets().get(tileset).getImage(), workers, inbox);
        }
        if (image == null)
        {
            addSheet(key);
        }
        else if (image.getState() == AsyncState.READY)
        {
            final Image acquired = image.get();
            image = null;
            try
            {
                addSheet(key);
            }
            finally
            {
                acquired.release();
            }
        }
        else if (image.getState() != AsyncState.PENDING)
        {
            fail(image.getFailure());
        }
    }

    /**
     * Adds the sheet of the next tileset to the group, the image being cached or the sheet in the group: nothing is
     * read.
     *
     * @param key The key of the tileset file.
     */
    private void addSheet(ResourceKey key)
    {
        TilesetLoader.load(group, key, plan.tilesets().get(tileset));
        tileset++;
    }

    /**
     * Makes the map of the next tile layer.
     */
    private void makeMap()
    {
        final TileLayer layer = layers.get(maps.size());
        final TileMap map = LevelMaps.createMap(plan.level(), layer, group, plan.getTileset(layer.tileset()));
        maps.add(map);
        names.add(layer.name());
        marks.add(LevelMaps.createMarks(layer, map));
    }

    /**
     * Fails the preload, releasing what it made.
     *
     * @param exception The failure.
     */
    private void fail(RuntimeException exception)
    {
        state = AsyncState.FAILED;
        failure = exception;
        discard();
    }

    /**
     * Releases what the preload made: the pending requests are cancelled, the image acquired and the maps closed.
     */
    private void discard()
    {
        reading.cancel();
        if (image != null)
        {
            if (!image.cancel() && image.getState() == AsyncState.READY)
            {
                image.get().release();
            }
            image = null;
        }
        for (final TileMap map : maps)
        {
            map.close();
        }
        maps.clear();
    }
}
