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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.composition.DepthObjects;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A flight through a field of stars with asteroids coming at the player: the objects of a world, each with a
 * {@link Transformable} and a {@link Depth}, drawn by a {@link DepthObjects} (REQ-DEPTH-004, REQ-DOC-001, ADR-0250,
 * ADR-0254).
 *
 * <p>
 * <b>The world.</b> {@link #STARS} stars are spread in a box {@link #FIELD_HALF_WIDTH} m to each side,
 * {@link #FIELD_HALF_HEIGHT} m up and down and {@link #RANGE} m deep. Each step every object comes nearer by
 * {@link #SPEED} m per second; a star that passed the player goes back to the far end. An asteroid is created at the
 * far end every {@link #SPAWN_SECONDS} s, within {@link #PATH_HALF_SIZE} m of the axis of the field (every place the
 * player reaches is inside), with the lifetime of its flight: the world removes it when it has passed. The systems
 * are those of {@code FlightWorld}; none knows a sprite.
 * </p>
 *
 * <p>
 * <b>The picture.</b> Each object is attached to the feed with its sprite as soon as it is created, before the flush
 * that makes it alive, and the feed takes it out when the world removes it: the scene never removes anything from
 * the layer. An asteroid takes its size from the handle {@link DepthObjects#attach(long, Sprite)} returns
 * ({@link DepthLayer#setScale(int, double, double)}). Each frame the feed writes the place of every object between
 * the start and the end of the last step, and the layer draws them through the projection: a star far away is a dot
 * near the middle of the frame, and moves outward and grows as it comes; the asteroids are drawn over the stars
 * behind them and under those before them, by their depth alone. A depth cue fades the far half of the field, so
 * that nothing appears at once at the far end.
 * </p>
 *
 * <p>
 * <b>The keys.</b> {@link DepthKeys#LEFT} and {@link DepthKeys#RIGHT} move the player sideways,
 * {@link DepthKeys#BACK} and {@link DepthKeys#FORWARD} down and up, at {@link #PLAYER_SPEED} m per second, up to
 * {@link #PLAYER_REACH} m from the axis: the camera of the projection follows, the near objects slide much more than
 * the far ones, and an asteroid can be dodged.
 * </p>
 *
 * <p>
 * Headless and deterministic (the random source of the world is seeded): the caller owns the image cache and the
 * command buffer. The images are loaded at the creation and released by {@link #close()}. Nothing is allocated per
 * frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthFlightExample implements DepthPlay
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Width of the view at the reference depth, in meters: 16 pixels per meter. */
    public static final double VIEW_WIDTH = 20.0;
    /** Number of stars. */
    public static final int STARS = 160;
    /** Speed of the flight, in meters per second. */
    public static final double SPEED = 40.0;
    /** Depth under which a star goes back and an asteroid ends, in meters: behind the near limit, out of sight. */
    public static final double END_Z = 1.0;
    /** Depth of the field, in meters. */
    public static final double RANGE = 240.0;
    /** Half the width of the field of stars, in meters. */
    public static final double FIELD_HALF_WIDTH = 60.0;
    /** Half the height of the field of stars, in meters. */
    public static final double FIELD_HALF_HEIGHT = 34.0;
    /** Time between two asteroids, in seconds. */
    public static final double SPAWN_SECONDS = 0.5;
    /** Half the width and the height of the path the asteroids come in, in meters. */
    public static final double PATH_HALF_SIZE = 8.0;
    /** Speed of the player sideways and up and down, in meters per second. */
    public static final double PLAYER_SPEED = 8.0;
    /** Largest distance of the player from the axis on each axis, in meters. */
    public static final double PLAYER_REACH = 6.0;

    /** Seed of the random source of the world. */
    private static final long SEED = 20_261_207L;
    /** Smallest scale of an asteroid: 2 m across. */
    private static final double MIN_SIZE = 1.0;
    /** Range of the scale of an asteroid above the smallest: up to 6 m across. */
    private static final double SIZE_RANGE = 2.0;
    /** Part of the depth of the field from which the depth cue fades the objects. */
    private static final double CUE_START = 0.5;

    /** The world of the stars and of the asteroids. */
    private final FlightWorld field = new FlightWorld(SEED, SPEED, END_Z, RANGE);
    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, VIEW_WIDTH);
    /** The depth layer that draws the objects. */
    private final DepthLayer scene = new DepthLayer(projection, STARS * 2);
    /** The feed of the layer from the world. */
    private final DepthObjects objects = new DepthObjects(field.getWorld(),
                                                          field.getTransformables(),
                                                          field.getDepths(),
                                                          scene);
    /** The asteroid image. */
    private final Image asteroidImage;
    /** The star image. */
    private final Image starImage;
    /** The sprite of every asteroid. */
    private final Sprite asteroid;
    /** Time since the last asteroid, in seconds. */
    private double sinceSpawn;
    /** Horizontal position of the player, in meters. */
    private double x;
    /** Vertical position of the player, in meters. */
    private double y;
    /** Horizontal position of the player at the start of the last step. */
    private double previousX;
    /** Vertical position of the player at the start of the last step. */
    private double previousY;

    /**
     * Creates the field of stars, the player on its axis.
     *
     * @param cache The image cache of the game, holding the asteroid and the star of {@link DepthArt} (never
     *            {@code null}).
     */
    public DepthFlightExample(ImageCache cache)
    {
        super();

        asteroidImage = cache.load(DepthArt.ASTEROID);
        starImage = cache.load(DepthArt.STAR);
        asteroid = new Sprite(asteroidImage);
        final Sprite star = new Sprite(starImage);
        final RandomSource random = field.getRandom();
        for (int i = 0; i < STARS; i++)
        {
            final long id = field.createStar(spread(random, FIELD_HALF_WIDTH),
                                             spread(random, FIELD_HALF_HEIGHT),
                                             END_Z + random.nextDouble() * RANGE);
            objects.attach(id, star);
        }
        field.flush();
        scene.setDepthCue(RANGE * CUE_START, END_Z + RANGE, CommandBuffer.NO_TINT, 0.0);
    }

    /**
     * Returns a value spread about zero.
     *
     * @param random The random source.
     * @param reach The largest distance from zero.
     * @return A value from {@code -reach} to {@code reach}.
     */
    private static double spread(RandomSource random, double reach)
    {
        return (random.nextDouble() * 2.0 - 1.0) * reach;
    }

    /**
     * Returns a position of the player inside its reach.
     *
     * @param position The position, in meters.
     * @return The position, or the limit it passed.
     */
    private static double reach(double position)
    {
        return Math.clamp(position, -PLAYER_REACH, PLAYER_REACH);
    }

    /**
     * Creates an asteroid at the far end of the field, around its axis, and attaches it with its size.
     */
    private void spawn()
    {
        final RandomSource random = field.getRandom();
        final long id = field.createAsteroid(spread(random, PATH_HALF_SIZE),
                                             spread(random, PATH_HALF_SIZE),
                                             END_Z + RANGE,
                                             RANGE / SPEED);
        final int handle = objects.attach(id, asteroid);
        final double size = MIN_SIZE + random.nextDouble() * SIZE_RANGE;
        scene.setScale(handle, size, size);
    }

    /**
     * Returns the projection of the scene.
     *
     * @return The projection.
     */
    public Projection getProjection()
    {
        return projection;
    }

    /**
     * Returns the depth layer of the stars and of the asteroids.
     *
     * @return The depth layer.
     */
    public DepthLayer getScene()
    {
        return scene;
    }

    /**
     * Returns the feed of the layer from the world.
     *
     * @return The feed.
     */
    public DepthObjects getObjects()
    {
        return objects;
    }

    /**
     * Returns the horizontal position of the player at the end of the last step.
     *
     * @return The horizontal position, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the player at the end of the last step.
     *
     * @return The vertical position, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    @Override
    public void update(InputState input, double stepSeconds)
    {
        previousX = x;
        previousY = y;
        final double distance = PLAYER_SPEED * stepSeconds;
        x = reach(x + DepthKeys.axis(input, DepthKeys.LEFT, DepthKeys.RIGHT) * distance);
        y = reach(y + DepthKeys.axis(input, DepthKeys.BACK, DepthKeys.FORWARD) * distance);
        sinceSpawn += stepSeconds;
        if (sinceSpawn >= SPAWN_SECONDS)
        {
            sinceSpawn -= SPAWN_SECONDS;
            spawn();
        }
        field.update(stepSeconds);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        projection.setCamera(previousX + (x - previousX) * alpha, previousY + (y - previousY) * alpha, 0.0);
        objects.update(alpha);
        scene.render(commands);
    }

    @Override
    public void close()
    {
        objects.clear();
        asteroidImage.release();
        starImage.release();
    }
}
