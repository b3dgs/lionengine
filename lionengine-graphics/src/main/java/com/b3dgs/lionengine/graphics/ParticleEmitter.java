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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A pool of particles of one {@link ParticleDefinition}: sparks, smoke, dust, rain or fire, moved by the update step
 * and drawn as render commands (REQ-PART-001 to REQ-PART-003, REQ-PART-005 to REQ-PART-011, ADR-0211,
 * ADR-0508, ADR-0509, ADR-0510, ADR-0512).
 *
 * <p>
 * Pool: the capacity is fixed at creation and the particles are kept in parallel arrays of primitives, so that no call
 * allocates after the constructor, but for the texture of the white pixel. A particle asked for while the pool is full
 * is dropped and counted by {@link #getDropped()}; the particles alive keep their order, the oldest first, which is
 * also their drawing order.
 * </p>
 *
 * <p>
 * Emission: {@link #burst(int)} adds particles at once; between {@link #start()} and {@link #stop()}, each update adds
 * the particles of the rate of the definition for its seconds, times the scale of the rate
 * ({@link #setRateScale(double)}), the fraction of a particle left being carried to the next update. A new particle
 * appears in the area of the definition around the position of the emitter ({@link #setPosition(double, double)}),
 * leaves in the direction of the definition within its spread, and draws its values from the ranges of the definition
 * with the random source of the emitter, in this order: the place in the area (none for a point, two numbers
 * otherwise), the direction, the speed, the life, the start size, the end size, the rotation, the spin, then the frame
 * for {@link ParticleFrames#RANDOM} with more than one frame, then the height it lands on if the ground has two. The
 * same seed, the same calls and the same steps give the same particles on every platform: the sines and cosines give
 * the same bits everywhere (REQ-DET-003). An emitter that moves may give its velocity to its particles
 * ({@link #setVelocity(double, double)}).
 * </p>
 *
 * <p>
 * Motion: positions are in meters, the Y axis up (ADR-0013). {@link #update(double)} takes the seconds of the update
 * step, scaled by the time scale of the loop (a paused loop gives none, ADR-0017). For each particle it adds the
 * seconds to its age and removes it once its age reaches its life; otherwise it adds the gravity times the seconds to
 * its velocity, brings it to the velocity of the air by the drag, adds the velocity times the seconds to its position
 * and the spin times the seconds to its rotation. Then it emits. Moving the emitter moves the next particles only.
 * </p>
 *
 * <p>
 * Wind: the velocity of the air around the particles ({@link #setWind(double, double)}), at rest by default. The drag
 * of the definition divides the difference between the velocity of a particle and that of the air by
 * {@code 1 + drag * seconds} at each update, so that every particle tends to {@code wind + gravity / drag}: light
 * flakes, of a large drag, follow a gust at once, heavy drops lean little by little. A definition without drag ignores
 * the wind, and a particle that landed does not move.
 * </p>
 *
 * <p>
 * Size and velocity: an emitter may have its largest particles go faster than its smallest ones
 * ({@link #setSizeVelocity(double, double)}), as large drops fall faster than small ones. It draws no number for it.
 * </p>
 *
 * <p>
 * Ground: an emitter may have one, a horizontal floor at a height ({@link #setGround(double)}). A particle that goes
 * down and reaches it in an update ends that update on it, at the place where it met it. It bounces the number of times
 * of the definition, each bounce giving back the restitution of its speed upwards and taking the friction of its speed
 * along the ground and of its spin, from the next update; then it lands: it dies at once, or stays there until the end
 * of its life ({@link ParticleContact}). A particle under the ground is not stopped while it goes up, and is put on the
 * ground by the first update in which it goes down. The places where particles landed in the last update are read by
 * index ({@link #getLandingCount()}, {@link #getLandingX(int)}, {@link #getLandingY(int)},
 * {@link #getLandingSize(int)}), for a mark or a sound.
 * </p>
 *
 * <p>
 * Depth of the ground: a floor seen from the side, as in a picture, has a depth, the farther the higher. An emitter
 * whose ground is between two heights ({@link #setGround(double, double)}) gives each new particle a ground of its own
 * between them, drawn uniformly, so that what lands lies across that band and not on one line. The particle keeps its
 * place in the band when the two heights change. An emitter whose ground has one height, or that has none, draws no
 * number for it.
 * </p>
 *
 * <p>
 * Floor: an emitter may also have a floor of any shape ({@link #setFloor(ParticleFloor)}), such as the tiles and the
 * slopes of a level. A particle that goes down is stopped by it as by the ground, unless the emitter has a gap
 * ({@link #setFloorGap(ParticleRange)}): then the particle that crosses the floor is one of the landings of the update,
 * and goes on, hidden, for a way drawn from the gap, after which it is shown again: so it rains under a bridge as over
 * it. A hidden particle is neither drawn nor told as a landing; it crosses other floors, which hide it again, and meets
 * the ground as the others. The random source gives one number by floor crossed, and none without floor or gap.
 * </p>
 *
 * <p>
 * Drawing: {@link #render(CommandBuffer, double, double, double, double)} adds one entry per particle, the oldest
 * first, on the layer of the emitter and with the blend mode of the definition; a particle of size or opacity {@code 0}
 * adds none. The position and the rotation are interpolated between the last two updates with the factor of the loop;
 * the size, the color and the opacity go from their start to their end value along the curve of the definition, over
 * the age divided by the life. The world is converted to the logical frame with the values of the camera view of the
 * frame: {@code screenX = x * scale + offsetX}, {@code screenY = offsetY - y * scale}, the scale in pixels per meter,
 * zoom included (the values of {@code camera.CameraView}). The frame is drawn about its center, scaled so that its
 * width spans the size of the particle. The tint of the emitter ({@link #setTint(int)}) multiplies the color and the
 * opacity of each particle, whatever the blend mode: the light of a scene, given again whenever it changes. The image
 * of a definition that is aligned ({@link ParticleDefinitionBuilder#aligned(boolean)}) is turned to the velocity its
 * particle has after the last update, its rotation added. A game that draws its particles in another way, such as
 * streaks on whole pixels, gives a painter ({@link #render(CommandBuffer, double, double, double, double,
 * ParticlePainter)}), called with the place of each particle that is not hidden.
 * </p>
 *
 * <p>
 * Image: an emitter created with a {@link TextureStore} draws a texture of one white pixel that it owns, makes at its
 * first render without a painter and releases at {@link #close()}, so that its particles are squares of their color:
 * one that a painter always draws makes no texture. One created with a {@link SpriteSheet} draws the cells of the
 * sheet, tinted with the color of each particle by the backend, and owns nothing: the sheet stays owned by its
 * acquirer, and once its image is released the emitter can no longer be drawn. The frames of a frame sheet (ADR-0237)
 * are drawn trimmed, as by {@link Sprite}: the entry reads the rectangle of the frame and keeps the picture of the
 * untrimmed frame, its center and its scale from the frame size; an empty frame adds no entry.
 * </p>
 *
 * <p>
 * Runtime thread only (ADR-0018). Once the emitter is closed, every method that emits, changes or draws throws
 * {@link IllegalStateException}; the getters still answer, with no particle left, and {@link #close()} does nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleEmitter implements AutoCloseable
{
    /** Height of a ground that no particle reaches: no ground, the default. */
    public static final double NO_GROUND = Double.NEGATIVE_INFINITY;
    /** Opaque white pixel of the texture. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Half, of a range and of a frame. */
    private static final double HALF = 0.5;
    /** Name of the definition, for a message. */
    private static final String NAME_DEFINITION = "Definition";
    /** Name of a number of particles, for a message. */
    private static final String BURST = "Burst";
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";

    /** Definition of the particles. */
    private ParticleDefinition definition;
    /** Store of the white pixel, {@code null} for a sheet. */
    private final TextureStore textures;
    /** Texture of the white pixel, {@code 0} until a render needs it. */
    private int pixel;
    /** Sheet of the frames, {@code null} for the white pixel. */
    private final SpriteSheet sheet;
    /** Width of a frame, in pixels. */
    private final int frameWidth;
    /** Height of a frame, in pixels. */
    private final int frameHeight;
    /** Source rectangles and offsets of the frames, {@link SheetCells#STRIDE} values by frame from the first one. */
    private final int[] frames;
    /** Number of frames, from the first one. */
    private final int frameCount;
    /** State of the particles. */
    private final ParticlePool pool;
    /** Particles dropped for want of room. */
    private long dropped;
    /** Fraction of a particle carried to the next update. */
    private double carry;
    /** {@code true} while emitting at the rate. */
    private boolean emitting;
    /** Horizontal position, in meters. */
    private double x;
    /** Vertical position, in meters. */
    private double y;
    /** Render layer. */
    private int layer;
    /** Tint of the particles, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** Scale of the rate. */
    private double rateScale = 1.0;
    /** Horizontal velocity of the air, in meters per second. */
    private double windX;
    /** Vertical velocity of the air, in meters per second. */
    private double windY;
    /** Horizontal velocity given to the new particles, in meters per second. */
    private double velocityX;
    /** Vertical velocity given to the new particles, in meters per second. */
    private double velocityY;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates an emitter of particles drawn as squares of their color, or by a painter. Its texture of one white pixel
     * is made by the first render without a painter.
     *
     * @param definition The definition of the particles (never {@code null}); its frames must be {@code 0} to
     *            {@code 0}.
     * @param capacity The most particles alive at once, positive.
     * @param random The random source of the new particles (never {@code null}), owned by the caller and drawn from by
     *            the emitter only on the runtime thread.
     * @param textures The texture store of the render backend (never {@code null}), kept until the close.
     * @throws IllegalArgumentException If an argument is {@code null}, the capacity is not positive, or the definition
     *             asks for a frame beyond the first.
     */
    public ParticleEmitter(ParticleDefinition definition, int capacity, RandomSource random, TextureStore textures)
    {
        this(definition, capacity, random, textures, null);
    }

    /**
     * Creates an emitter of particles drawn from the cells of a sheet.
     *
     * @param definition The definition of the particles (never {@code null}); its last frame must be a cell of the
     *            sheet.
     * @param capacity The most particles alive at once, positive.
     * @param random The random source of the new particles (never {@code null}), owned by the caller and drawn from by
     *            the emitter only on the runtime thread.
     * @param sheet The sheet of the frames (never {@code null}), owned by its acquirer.
     * @throws IllegalArgumentException If an argument is {@code null}, the capacity is not positive, or the last frame
     *             of the definition is not a cell of the sheet.
     */
    public ParticleEmitter(ParticleDefinition definition, int capacity, RandomSource random, SpriteSheet sheet)
    {
        this(definition, capacity, random, null, sheet);
    }

    /**
     * Creates an emitter.
     *
     * @param definition The definition.
     * @param capacity The capacity.
     * @param random The random source.
     * @param textures The texture store of the white pixel, {@code null} for a sheet.
     * @param sheet The sheet, {@code null} for the white pixel.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    private ParticleEmitter(ParticleDefinition definition,
                            int capacity,
                            RandomSource random,
                            TextureStore textures,
                            SpriteSheet sheet)
    {
        super();

        Checks.notNull(definition, NAME_DEFINITION);
        Checks.positive(capacity, "Capacity");
        Checks.notNull(random, "Random source");
        if (textures == null && sheet == null)
        {
            throw new IllegalArgumentException("Image source is null");
        }
        final int cells = sheet == null ? 1 : sheet.getCellCount();
        if (definition.getLastFrame() >= cells)
        {
            throw new IllegalArgumentException("Last frame not a cell of the image: " + definition.getLastFrame());
        }
        this.definition = definition;
        this.textures = textures;
        this.sheet = sheet;
        frameWidth = sheet == null ? 1 : sheet.getCellWidth();
        frameHeight = sheet == null ? 1 : sheet.getCellHeight();
        frameCount = definition.getLastFrame() - definition.getFirstFrame() + 1;
        frames = ParticleLook.frames(sheet, definition.getFirstFrame(), frameCount);
        pool = new ParticlePool(capacity, random);
    }

    /**
     * Returns the definition of the particles.
     *
     * @return The definition.
     */
    public ParticleDefinition getDefinition()
    {
        return definition;
    }

    /**
     * Gives the emitter a new definition, used from the next update, for example when the file it was loaded from was
     * edited (REQ-EDIT-004). The capacity, the position, the layer, the random source, the texture or the sheet, the
     * tint, the ground, the floor and its gap, the wind, the velocity, the one given by size, the scale of the rate,
     * the fraction of a particle carried and the emitting state are kept, so that an emitter that emits keeps emitting
     * at the rate of the new definition from the next {@link #update(double)}. The particles alive
     * keep what was drawn for them when they appeared (position, velocity, age, life, sizes, rotation, spin and frame),
     * and those that landed stay; what the definition gives to every particle at each update or drawing (gravity, drag,
     * what happens on the ground, colors, opacities, curve, blend mode, image turned to the velocity and the way the
     * frames are chosen) follows the new definition from then on. Nothing is allocated.
     *
     * <p>
     * The emitter built its table of frames from the first and last frames of its first definition: a definition with
     * other first or last frames is refused, and the emitter is left as it was.
     * </p>
     *
     * @param definition The new definition (never {@code null}); its first and last frames must be those of the
     *            current definition.
     * @throws IllegalArgumentException If the definition is {@code null}, or its first or last frame differs from the
     *             current one.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setDefinition(ParticleDefinition definition)
    {
        ParticleLook.checkOpen(closed);
        Checks.notNull(definition, NAME_DEFINITION);
        if (definition.getFirstFrame() != this.definition.getFirstFrame()
            || definition.getLastFrame() != this.definition.getLastFrame())
        {
            throw new IllegalArgumentException("Frames differ from the emitter: " + definition.getFirstFrame()
                                               + SEPARATOR
                                               + definition.getLastFrame());
        }
        this.definition = definition;
    }

    /**
     * Returns the most particles alive at once.
     *
     * @return The capacity.
     */
    public int getCapacity()
    {
        return pool.xs.length;
    }

    /**
     * Returns the particles alive, those hidden under a floor included.
     *
     * @return The count, in {@code [0, capacity]}.
     */
    public int getCount()
    {
        return pool.count;
    }

    /**
     * Returns the particles asked for while the pool was full, since the creation of the emitter.
     *
     * @return The count of dropped particles, at least {@code 0}.
     */
    public long getDropped()
    {
        return dropped;
    }

    /**
     * Moves the emitter: the next particles appear around this position; the particles alive do not move with it.
     *
     * @param metersX The horizontal position, in meters, finite.
     * @param metersY The vertical position, in meters, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setPosition(double metersX, double metersY)
    {
        ParticleLook.checkOpen(closed);
        Checks.finite(metersX, metersY, "Position");
        x = metersX;
        y = metersY;
    }

    /**
     * Returns the horizontal position of the emitter.
     *
     * @return The position, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the emitter.
     *
     * @return The position, in meters, Y up.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Sets the velocity of the emitter, given to the next particles in addition to the one their definition draws: that
     * of the thing that throws them, such as a cart that leaves dust or a ship that loses sparks. {@code (0, 0)} by
     * default. It moves neither the emitter nor the particles alive.
     *
     * @param metersPerSecondX The horizontal velocity, in meters per second, finite.
     * @param metersPerSecondY The vertical velocity, in meters per second, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setVelocity(double metersPerSecondX, double metersPerSecondY)
    {
        ParticleLook.checkOpen(closed);
        Checks.finite(metersPerSecondX, metersPerSecondY, "Velocity");
        velocityX = metersPerSecondX;
        velocityY = metersPerSecondY;
    }

    /**
     * Returns the horizontal velocity given to the next particles.
     *
     * @return The velocity, in meters per second; {@code 0} by default.
     */
    public double getVelocityX()
    {
        return velocityX;
    }

    /**
     * Returns the vertical velocity given to the next particles.
     *
     * @return The velocity, in meters per second, Y up; {@code 0} by default.
     */
    public double getVelocityY()
    {
        return velocityY;
    }

    /**
     * Sets the velocity the particles have by their size, in addition to the others: a large drop falls faster than a
     * small one. A particle whose start size is the largest of the range of the definition has this velocity, one of
     * the smallest size has the opposite one, and one between them has the part of its place in the range, {@code 0}
     * in the middle; so does every particle of a definition of one start size. {@code (0, 0)} by default.
     *
     * <p>
     * A particle is born with it, and the drag of the definition keeps it: the particle tends to
     * {@code wind + gravity / drag} and this velocity. A change reaches the particles alive as the one of the wind, by
     * the drag; without drag, it is for the next particles only. No number is drawn for it.
     * </p>
     *
     * @param metersPerSecondX The horizontal velocity of the largest particles, in meters per second, finite.
     * @param metersPerSecondY The vertical velocity of the largest particles, in meters per second, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setSizeVelocity(double metersPerSecondX, double metersPerSecondY)
    {
        ParticleLook.checkOpen(closed);
        Checks.finite(metersPerSecondX, metersPerSecondY, "Size velocity");
        pool.sizeVelocityX = metersPerSecondX;
        pool.sizeVelocityY = metersPerSecondY;
    }

    /**
     * Sets the wind, from the next update: the velocity of the air, to which the drag of the definition brings every
     * particle in flight, those alive too. It may change at every step, for example for gusts, and allocates nothing. A
     * definition without drag ignores it.
     *
     * @param metersPerSecondX The horizontal velocity of the air, in meters per second, finite; {@code 0} by default.
     * @param metersPerSecondY The vertical velocity of the air, in meters per second, Y up, finite; {@code 0} by
     *            default.
     * @throws IllegalArgumentException If a value is not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setWind(double metersPerSecondX, double metersPerSecondY)
    {
        ParticleLook.checkOpen(closed);
        Checks.finite(metersPerSecondX, metersPerSecondY, "Wind");
        windX = metersPerSecondX;
        windY = metersPerSecondY;
    }

    /**
     * Returns the horizontal velocity of the air.
     *
     * @return The velocity, in meters per second; {@code 0} by default.
     */
    public double getWindX()
    {
        return windX;
    }

    /**
     * Returns the vertical velocity of the air.
     *
     * @return The velocity, in meters per second, Y up; {@code 0} by default.
     */
    public double getWindY()
    {
        return windY;
    }

    /**
     * Sets the render layer of the particles; {@code 0} by default.
     *
     * @param value The layer.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setLayer(int value)
    {
        ParticleLook.checkOpen(closed);
        layer = value;
    }

    /**
     * Returns the render layer of the particles.
     *
     * @return The layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the tint of the particles, multiplied with the color and the opacity of each one when it is drawn, as
     * {@link Sprite#setTint(int)} does for a sprite: those alive take it too. It may change at any frame, for example
     * with the light of the hour, and allocates nothing. The particles that glow ({@code BlendMode.ADDITIVE}) take it
     * as the others; an emitter whose particles give their own light is given none.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setTint(int argb)
    {
        ParticleLook.checkOpen(closed);
        tint = argb;
    }

    /**
     * Returns the tint of the particles.
     *
     * @return The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Sets the ground the particles land on, from the next update: a horizontal floor over the whole width of the
     * world, of one height, as {@code setGround(metersY, metersY)}. What happens there is in the definition
     * ({@link ParticleDefinitionBuilder#ground(ParticleContact, int, double, double)}). The particles that landed on an
     * earlier ground stay where they are.
     *
     * @param metersY The height of the ground, in meters, Y up, finite; {@link #NO_GROUND} for none.
     * @throws IllegalArgumentException If the height is neither finite nor {@link #NO_GROUND}.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setGround(double metersY)
    {
        setGround(metersY, metersY);
    }

    /**
     * Sets the ground the particles land on, from the next update, between two heights: a floor with a depth, seen from
     * the side. Each particle draws at its birth its place between them, uniformly, and bounces and lands on the height
     * of that place; the particles born before the ground had two heights take the lowest one. When the heights change,
     * every particle in flight keeps its place between them, and those that landed stay where they are.
     *
     * @param lowY The lowest height of the ground, the nearest to the viewer, in meters, Y up, finite, or
     *            {@link #NO_GROUND}, with the other one, for no ground.
     * @param highY The highest height of the ground, the farthest from the viewer, in meters, Y up, finite, at least
     *            {@code lowY}; the same for a ground of one height, whose particles draw no number for it.
     * @throws IllegalArgumentException If a height is not finite, unless both are {@link #NO_GROUND}, or the lowest is
     *             above the highest.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setGround(double lowY, double highY)
    {
        ParticleLook.checkOpen(closed);
        if (Double.compare(lowY, NO_GROUND) != 0 || Double.compare(highY, NO_GROUND) != 0)
        {
            Checks.finite(lowY, highY, "Ground");
        }
        if (lowY > highY)
        {
            throw new IllegalArgumentException("Ground not in order: " + lowY + SEPARATOR + highY);
        }
        pool.groundLow = lowY;
        pool.groundHigh = highY;
    }

    /**
     * Returns the height of the ground, the lowest one of a ground that has two: no particle falls under it.
     *
     * @return The height, in meters, Y up; {@link #NO_GROUND} by default.
     */
    public double getGround()
    {
        return pool.groundLow;
    }

    /**
     * Returns the highest height of the ground.
     *
     * @return The height, in meters, Y up, at least {@link #getGround()} and equal to it for a ground of one height;
     *         {@link #NO_GROUND} by default.
     */
    public double getGroundHigh()
    {
        return pool.groundHigh;
    }

    /**
     * Sets the floor the particles meet when they go down, from the next update, besides the ground: a height by place,
     * such as the tiles and the slopes of a level. The highest of the two is met first, the ground at the same height.
     * Without a gap ({@link #setFloorGap(ParticleRange)}), a particle that meets the floor bounces, dies or stays on it
     * as on the ground; with one, it crosses it. The particles that landed stay where they are when the floor changes,
     * and those hidden under it go on until the end of their hidden way.
     *
     * <p>
     * The floor is asked for each particle in flight that goes down, where its step ends, then, if nothing is met there
     * and it moved sideways, where its step starts: a floor met there counts only if the floor where the step ends is
     * above the height the particle left, by its sideways move at most. The particle lands at the place that was asked,
     * so on the floor. It is met from above only, and one floor by step at most.
     * </p>
     *
     * <p>
     * What a particle passes through: a floor that rises by more than its sideways move in the step, such as a wall or
     * a slope over 45 degrees; a slope that rises faster than the particle falls; and any floor it meets while it goes
     * up, so that a weak bounce on a steep slope may end under it. A floor overhead, lower than the sideways move, may
     * be taken for the rise of the one under the particle.
     * </p>
     *
     * @param floor The floor, called by {@link #update(double)} and kept by the caller, so that no call allocates;
     *            {@code null} for none, the default.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setFloor(ParticleFloor floor)
    {
        ParticleLook.checkOpen(closed);
        pool.floor = floor;
    }

    /**
     * Sets the way the particles go hidden under a floor they cross ({@link #setFloor(ParticleFloor)}), from the next
     * update. A particle that crosses the floor is told as a landing, keeps its velocity and is not drawn any more
     * until it has travelled a way drawn from this range; one already hidden is hidden for the longest of its two ways.
     * Those that are hidden when the gap changes keep the way they drew. One that comes to rest on the ground while it
     * is hidden stays hidden.
     *
     * @param meters The range of the hidden way, in meters along the path of the particle, at least {@code 0};
     *            {@code null} for none, the default: the particles meet the floor as the ground.
     * @throws IllegalArgumentException If the range goes under {@code 0}.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setFloorGap(ParticleRange meters)
    {
        ParticleLook.checkOpen(closed);
        if (meters != null)
        {
            Checks.notNegative(meters.min(), "Floor gap");
        }
        pool.floorGap = meters;
    }

    /**
     * Returns the number of particles that landed in the last update: those that died on the ground or on the floor,
     * those that came to rest there and those that crossed the floor, neither those that bounced nor those that were
     * hidden. One particle lands once by update at most. {@code 0} after {@link #clear()} and {@link #close()}.
     *
     * @return The number of landings, at least {@code 0}.
     */
    public int getLandingCount()
    {
        return pool.landings;
    }

    /**
     * Returns where a particle landed in the last update, along the ground.
     *
     * @param index The index of the landing, the oldest particle first.
     * @return The horizontal position, in meters.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getLandingCount())}.
     */
    public double getLandingX(int index)
    {
        pool.checkLanding(index);
        return pool.landingPlaces[index * ParticlePool.LANDING];
    }

    /**
     * Returns the height a particle landed on in the last update: that of the ground, or the one of the particle
     * between the two of a ground with a depth ({@link #setGround(double, double)}), or that of the floor
     * ({@link #setFloor(ParticleFloor)}).
     *
     * @param index The index of the landing, the oldest particle first.
     * @return The vertical position, in meters, Y up.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getLandingCount())}.
     */
    public double getLandingY(int index)
    {
        pool.checkLanding(index);
        return pool.landingPlaces[index * ParticlePool.LANDING + 1];
    }

    /**
     * Returns the size a particle had when it landed in the last update: its start size, taken to its end size along
     * the curve of the definition by the share of its life it had lived. It is its start size
     * ({@link #getParticleSize(int)}) if its size does not change.
     *
     * @param index The index of the landing, the oldest particle first.
     * @return The size, in meters, at least {@code 0}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getLandingCount())}.
     */
    public double getLandingSize(int index)
    {
        pool.checkLanding(index);
        return pool.landingPlaces[index * ParticlePool.LANDING + 2];
    }

    /**
     * Returns the horizontal velocity of a particle after the last update.
     *
     * @param index The index of the particle, the oldest first.
     * @return The velocity, in meters per second.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getParticleVelocityX(int index)
    {
        pool.checkParticle(index);
        return pool.velocityXs[index];
    }

    /**
     * Returns the vertical velocity of a particle after the last update.
     *
     * @param index The index of the particle, the oldest first.
     * @return The velocity, in meters per second, Y up.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getParticleVelocityY(int index)
    {
        pool.checkParticle(index);
        return pool.velocityYs[index];
    }

    /**
     * Returns the start size a particle drew at its birth, whatever its age.
     *
     * @param index The index of the particle, the oldest first.
     * @return The size, in meters, at least {@code 0}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getParticleSize(int index)
    {
        pool.checkParticle(index);
        return pool.sizeStarts[index];
    }

    /**
     * Returns the share of its life a particle has lived: its age divided by its life.
     *
     * @param index The index of the particle, the oldest first.
     * @return The share, in {@code [0, 1)}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getParticleShare(int index)
    {
        pool.checkParticle(index);
        return pool.ages[index] / pool.lives[index];
    }

    /**
     * Returns the way a particle has travelled since it was shown again under a floor
     * ({@link #setFloorGap(ParticleRange)}), for an opacity that grows from there.
     *
     * @param index The index of the particle, the oldest first.
     * @return The way, in meters along the path of the particle: {@link Double#POSITIVE_INFINITY} if it was never
     *         hidden, and negative while it is hidden, the way left before it is shown.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getParticleWay(int index)
    {
        pool.checkParticle(index);
        return pool.ways[index];
    }

    /**
     * Returns how far the image of a particle reaches from its place, whatever its rotation: half the diagonal of the
     * frame at the largest size the definition gives, a curve that goes past its end values apart. A particle farther
     * than that from the edge of a view is not seen.
     *
     * @return The distance, in meters, at least {@code 0}.
     */
    public double getReach()
    {
        final double size = Math.max(definition.getSizeStart().max(), definition.getSizeEnd().max());
        final double ratio = (double) frameHeight / frameWidth;
        return size * HALF * Math.sqrt(1.0 + ratio * ratio);
    }

    /**
     * Sets the scale of the rate of the definition, from the next update: a rain that thickens and thins, a chimney
     * that dies down. {@code 0} stops the emission while the particles alive live on and {@link #isEmitting()} stays as
     * it was; the fraction of a particle carried is kept. It may change at every step and allocates nothing. The bursts
     * ({@link #burst(int)}) are not scaled.
     *
     * @param scale The scale, finite and at least {@code 0}; {@code 1} by default.
     * @throws IllegalArgumentException If the scale is negative or not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setRateScale(double scale)
    {
        ParticleLook.checkOpen(closed);
        rateScale = Checks.notNegative(scale, "Rate scale");
    }

    /**
     * Returns the scale of the rate of the definition.
     *
     * @return The scale, at least {@code 0}; {@code 1} by default.
     */
    public double getRateScale()
    {
        return rateScale;
    }

    /**
     * Starts emitting at the rate of the definition, from the next update. Starting a running emitter changes
     * nothing.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void start()
    {
        ParticleLook.checkOpen(closed);
        emitting = true;
    }

    /**
     * Stops emitting at the rate; the particles alive live on, and the fraction of a particle carried is dropped.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void stop()
    {
        ParticleLook.checkOpen(closed);
        emitting = false;
        carry = 0.0;
    }

    /**
     * Tells whether the emitter emits at the rate.
     *
     * @return {@code true} between {@link #start()} and {@link #stop()}.
     */
    public boolean isEmitting()
    {
        return emitting;
    }

    /**
     * Adds particles at once, at the current position, with an age of {@code 0}; those the pool has no room for are
     * dropped and counted.
     *
     * @param particles The number of particles, at least {@code 0}.
     * @throws IllegalArgumentException If the number is negative.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void burst(int particles)
    {
        ParticleLook.checkOpen(closed);
        Checks.notNegative(particles, BURST);
        dropped += pool.emit(this,
                             frameCount,
                             particles,
                             definition.getArea(),
                             definition.getAreaWidth(),
                             definition.getAreaHeight());
    }

    /**
     * Adds particles at once, uniformly in a rectangle centered on the current position instead of the area of the
     * definition, with an age of {@code 0}; those the pool has no room for are dropped and counted. For an area known
     * only while the game runs, such as a part of what a camera shows.
     *
     * @param particles The number of particles, at least {@code 0}.
     * @param width The width of the rectangle, in meters, finite and at least {@code 0}.
     * @param height The height of the rectangle, in meters, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the number is negative, or a size is negative or not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void burst(int particles, double width, double height)
    {
        ParticleLook.checkOpen(closed);
        Checks.notNegative(particles, BURST);
        Checks.notNegative(width, "Burst width");
        Checks.notNegative(height, "Burst height");
        dropped += pool.emit(this, frameCount, particles, ParticleArea.RECTANGLE, width, height);
    }

    /**
     * Removes the particles whose place is outside a rectangle, its edges inside, such as those that left what a camera
     * shows and would take the room of others until the end of their life. They are neither dropped nor landed ones,
     * and the landings of the last update stay.
     *
     * @param left The left edge, in meters; infinite for no limit on that side, as the others.
     * @param bottom The bottom edge, in meters, Y up.
     * @param right The right edge, in meters, at least {@code left}.
     * @param top The top edge, in meters, Y up, at least {@code bottom}.
     * @throws IllegalArgumentException If the edges are not in order or one is not a number.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void keepInside(double left, double bottom, double right, double top)
    {
        ParticleLook.checkOpen(closed);
        if (!(left <= right && bottom <= top))
        {
            throw new IllegalArgumentException("Rectangle not in order: " + left
                                               + SEPARATOR
                                               + bottom
                                               + SEPARATOR
                                               + right
                                               + SEPARATOR
                                               + top);
        }
        pool.keepInside(left, bottom, right, top);
    }

    /**
     * Removes the newest particles that are inside a rectangle carried by the velocity of their size
     * ({@link #setSizeVelocity(double, double)}): for each particle, the rectangle is moved by this velocity, times its
     * part of it, times the seconds. Such as those a burst put where the older ones of the same size already are. Its
     * edges are outside, so that a rectangle without a surface removes nothing. They are neither dropped nor landed
     * ones, and the landings of the last update stay.
     *
     * @param first The index of the first particle that may be removed, at least {@code 0}: the older ones stay. From
     *            {@link #getCount()}, there is none.
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters, Y up.
     * @param right The right edge, in meters.
     * @param top The top edge, in meters, Y up.
     * @param seconds The seconds the rectangle is carried for, finite.
     * @throws IllegalArgumentException If the index is negative or the seconds are not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void keepOutside(int first, double left, double bottom, double right, double top, double seconds)
    {
        ParticleLook.checkOpen(closed);
        Checks.notNegative(first, "First particle");
        Checks.finite(seconds, "Seconds");
        pool.keepOutside(first, left, bottom, right, top, seconds);
    }

    /**
     * Removes the particles in flight that are under the ground they are to land on, such as those a burst over a large
     * area put there, which the next update would make land. On a ground with a depth
     * ({@link #setGround(double, double)}), the height that counts is the one of each particle. They are neither
     * dropped nor landed ones, the particles that landed stay, and so do the landings of the last update. Without a
     * ground, nothing is removed.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void keepAboveGround()
    {
        ParticleLook.checkOpen(closed);
        pool.keepAboveGround();
    }

    /**
     * Advances the particles by the seconds of an update step, the wind included, removes those at the end of their
     * life, makes those that reach the ground or the floor bounce, land or cross it, then emits at the rate while the
     * emitter runs.
     *
     * @param seconds The seconds of the step, scaled by the time scale, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the seconds are negative or not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void update(double seconds)
    {
        ParticleLook.checkOpen(closed);
        Checks.notNegative(seconds, "Step");
        pool.update(seconds, definition, windX, windY);
        if (emitting)
        {
            carry += definition.getRate() * rateScale * seconds;
            final double whole = Math.floor(carry);
            carry -= whole;
            dropped += pool.emit(this,
                                 frameCount,
                                 whole,
                                 definition.getArea(),
                                 definition.getAreaWidth(),
                                 definition.getAreaHeight());
        }
    }

    /**
     * Removes every particle alive; the emitter keeps emitting if it was.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void clear()
    {
        ParticleLook.checkOpen(closed);
        pool.count = 0;
        pool.landings = 0;
        carry = 0.0;
    }

    /**
     * Adds the render commands of the particles alive, the oldest first, but for those hidden under a floor, and for
     * one whose size or opacity is {@code 0} or whose frame is empty. The first call makes the texture of the white
     * pixel, if the emitter has no sheet.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param scale The pixels of the logical frame per meter, zoom included, positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels from the top, finite.
     * @param factor The presentation factor of the loop: the interpolation between the last two updates, in
     *            {@code [0, 1]}: {@code 0} draws the particles where they were before the last update, {@code 1} where
     *            it left them.
     * @throws IllegalArgumentException If the buffer is {@code null}, the scale is not positive and finite, an offset
     *             is not finite or the factor is not in {@code [0, 1]}.
     * @throws IllegalStateException If the emitter is closed, or its sheet is released; nothing is added then.
     */
    public void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double factor)
    {
        ParticleLook.checkOpen(closed);
        ParticleLook.checkFrame(commands, scale, offsetX, offsetY, factor);
        final int texture;
        if (sheet == null)
        {
            if (pixel == 0)
            {
                pixel = textures.create(1, 1, new int[]
                {
                    WHITE
                });
            }
            texture = pixel;
        }
        else
        {
            texture = sheet.getImage().getTexture();
        }
        final int shown = Argb.channel(tint, Argb.ALPHA_SHIFT) > 0 ? pool.count : 0;
        for (int i = 0; i < shown; i++)
        {
            if (pool.isShown(i))
            {
                final double life = pool.ages[i] / pool.lives[i];
                final double eased = definition.getEasing().apply(life);
                final double size = pool.sizeOf(i, eased);
                final double faded = ParticleLook.lerp(definition.getOpacityStart(), definition.getOpacityEnd(), eased);
                final double opacity = Math.clamp(faded, 0.0, 1.0);
                final int base = ParticleLook.frame(definition, frameCount, pool.frames[i], life) * SheetCells.STRIDE;
                final int width = frames[base + SheetCells.WIDTH];
                final int height = frames[base + SheetCells.HEIGHT];
                if (size > 0.0 && opacity > 0.0 && width > 0 && height > 0)
                {
                    final double spriteScale = size * scale / frameWidth;
                    final double shownX = ParticleLook.lerp(pool.previousXs[i], pool.xs[i], factor);
                    final double shownY = ParticleLook.lerp(pool.previousYs[i], pool.ys[i], factor);
                    final double turn = ParticleLook.lerp(pool.previousRotations[i], pool.rotations[i], factor);
                    final double heading = ParticleLook.heading(definition, pool.velocityXs[i], pool.velocityYs[i]);
                    commands.add(texture, frames[base + SheetCells.LEFT], frames[base + SheetCells.TOP], width, height)
                            .position((float) (offsetX + shownX * scale), (float) (offsetY - shownY * scale))
                            .scale((float) spriteScale, (float) spriteScale)
                            .rotation((float) (turn + heading))
                            .pivot((float) (frameWidth * HALF - frames[base + SheetCells.OFFSET_X]),
                                   (float) (frameHeight * HALF - frames[base + SheetCells.OFFSET_Y]))
                            .tint(ParticleLook.color(definition, tint, eased))
                            .alpha((float) opacity)
                            .layer(layer)
                            .blend(definition.getBlend());
                }
            }
        }
    }

    /**
     * Has a painter draw the particles alive, the oldest first, but for those hidden under a floor, instead of their
     * image. The places are those of {@link #render(CommandBuffer, double, double, double, double)}. The painter draws
     * what it wants with the values of the emitter: neither the layer, the tint and the blend mode, nor a size or an
     * opacity of {@code 0}, are applied for it. Nothing is allocated, and no texture is made.
     *
     * @param commands The command buffer of the frame, given to the painter (never {@code null}).
     * @param scale The pixels of the logical frame per meter, zoom included, positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels from the top, finite.
     * @param factor The presentation factor of the loop, in {@code [0, 1]}.
     * @param painter The painter, called once by particle shown (never {@code null}).
     * @throws IllegalArgumentException If the buffer or the painter is {@code null}, the scale is not positive and
     *             finite, an offset is not finite or the factor is not in {@code [0, 1]}.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void render(CommandBuffer commands,
                       double scale,
                       double offsetX,
                       double offsetY,
                       double factor,
                       ParticlePainter painter)
    {
        ParticleLook.checkOpen(closed);
        ParticleLook.checkFrame(commands, scale, offsetX, offsetY, factor);
        Checks.notNull(painter, "Painter");
        for (int i = 0; i < pool.count; i++)
        {
            if (pool.isShown(i))
            {
                final double shownX = ParticleLook.lerp(pool.previousXs[i], pool.xs[i], factor);
                final double shownY = ParticleLook.lerp(pool.previousYs[i], pool.ys[i], factor);
                painter.paint(commands, this, i, offsetX + shownX * scale, offsetY - shownY * scale);
            }
        }
    }

    /**
     * Releases the texture of the white pixel, if a render made it. Idempotent; the emitter cannot be used afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            pool.count = 0;
            pool.landings = 0;
            if (pixel != 0)
            {
                textures.release(pixel);
            }
        }
    }
}
