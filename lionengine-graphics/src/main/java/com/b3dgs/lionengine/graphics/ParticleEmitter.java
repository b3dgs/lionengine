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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A pool of particles of one {@link ParticleDefinition}: sparks, smoke, dust, rain or fire, moved by the update step
 * and drawn as render commands (REQ-PART-001 to REQ-PART-003, ADR-0211).
 *
 * <p>
 * Pool: the capacity is fixed at creation and the particles are kept in parallel arrays of primitives, so that no call
 * allocates after the constructor. A particle asked for while the pool is full is dropped and counted by
 * {@link #getDropped()}; the particles alive keep their order, the oldest first, which is also their drawing order.
 * </p>
 *
 * <p>
 * Emission: {@link #burst(int)} adds particles at once; between {@link #start()} and {@link #stop()}, each update adds
 * the particles of the rate of the definition for its seconds, the fraction of a particle left being carried to the
 * next update. A new particle appears in the area of the definition around the position of the emitter
 * ({@link #setPosition(double, double)}), leaves in the direction of the definition within its spread, and draws its
 * values from the ranges of the definition with the random source of the emitter, in this order: the place in the area
 * (none for a point, two numbers otherwise), the direction, the speed, the life, the start size, the end size, the
 * rotation, the spin, then the frame for {@link ParticleFrames#RANDOM} with more than one frame. The same seed, the
 * same calls and the same steps give the same particles on every platform: the sines and cosines give the same bits
 * everywhere (REQ-DET-003).
 * </p>
 *
 * <p>
 * Motion: positions are in meters, the Y axis up (ADR-0013). {@link #update(double)} takes the seconds of the update
 * step, scaled by the time scale of the loop (a paused loop gives none, ADR-0017). For each particle it adds the
 * seconds to its age and removes it once its age reaches its life; otherwise it adds the gravity times the seconds to
 * its velocity, divides the velocity by {@code 1 + drag * seconds}, adds the velocity times the seconds to its position
 * and the spin times the seconds to its rotation. Then it emits. Moving the emitter moves the next particles only.
 * </p>
 *
 * <p>
 * Drawing: {@link #render(CommandBuffer, double, double, double, double)} adds one entry per particle, the oldest
 * first, on the layer of the emitter and with the blend mode of the definition; a particle of size or opacity
 * {@code 0} adds none. The position and the rotation are interpolated between the last two updates with the alpha of
 * the loop; the size, the color and the opacity go from their start to their end value along the curve of the
 * definition, over the age divided by the life. The world is converted to the logical frame with the view transform
 * values of the frame: {@code screenX = x * scale + offsetX}, {@code screenY = offsetY - y * scale}, the scale in
 * pixels per meter, zoom included (the values of {@code camera.ViewTransform}). The frame is drawn about its center,
 * scaled so that its width spans the size of the particle.
 * </p>
 *
 * <p>
 * Image: an emitter created with a {@link TextureStore} draws a texture of one white pixel that it owns and releases
 * at {@link #close()}, so that its particles are squares of their color; one created with a {@link SpriteSheet} draws
 * the cells of the sheet, tinted with the color of each particle by a backend that supports the tint, and owns
 * nothing: the sheet stays owned by its acquirer, and once its image is released the emitter can no longer be drawn.
 * The frames of a frame sheet (ADR-0237) are drawn trimmed, as by {@link Sprite}: the entry reads the rectangle of the
 * frame and keeps the picture of the untrimmed frame, its center and its scale from the frame size; an empty frame
 * adds no entry.
 * </p>
 *
 * <p>
 * Runtime thread only (ADR-0018). Every method throws {@link IllegalStateException} once the emitter is closed, but
 * {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleEmitter implements AutoCloseable
{
    /** Opaque white pixel of the texture. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Opaque bit mask of a tint. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;
    /** Half, of a range and of a frame. */
    private static final double HALF = 0.5;
    /** Degrees of a turn. */
    private static final double TURN = 360.0;
    /** Name of the definition, for a message. */
    private static final String NAME_DEFINITION = "Definition";
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Particle emitter is closed";
    /** Middle of a message about a value that is not finite. */
    private static final String NOT_FINITE = " not finite: ";
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";
    /** Number of values of a frame in {@link #frames}: left, top, width, height, offset x, offset y. */
    private static final int STRIDE = 6;
    /** Index of the width of a frame in its values. */
    private static final int WIDTH = 2;
    /** Index of the height of a frame in its values. */
    private static final int HEIGHT = 3;
    /** Index of the horizontal offset of a frame in its values. */
    private static final int OFFSET_X = 4;
    /** Index of the vertical offset of a frame in its values. */
    private static final int OFFSET_Y = 5;

    /**
     * Checks that a value is not {@code null}.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If it is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " is null");
        }
    }

    /**
     * Returns the source rectangles and offsets of the frames drawn, read once from the sheet, whose cells never
     * change.
     *
     * @param sheet The sheet, {@code null} for the white pixel.
     * @param first The first frame of the definition.
     * @param count The number of frames from the first one.
     * @return The values of the frames, {@link #STRIDE} by frame from the first one.
     */
    private static int[] createFrames(SpriteSheet sheet, int first, int count)
    {
        final int[] frames;
        if (sheet == null)
        {
            frames = new int[]
            {
                0, 0, 1, 1, 0, 0
            };
        }
        else
        {
            frames = new int[count * STRIDE];
            for (int i = 0; i < count; i++)
            {
                final int cell = first + i;
                final int base = i * STRIDE;
                frames[base] = sheet.getCellX(cell);
                frames[base + 1] = sheet.getCellY(cell);
                frames[base + WIDTH] = sheet.getCellWidth(cell);
                frames[base + HEIGHT] = sheet.getCellHeight(cell);
                frames[base + OFFSET_X] = sheet.getCellOffsetX(cell);
                frames[base + OFFSET_Y] = sheet.getCellOffsetY(cell);
            }
        }
        return frames;
    }

    /**
     * Returns the value between two others.
     *
     * @param from The value at {@code 0}.
     * @param to The value at {@code 1}.
     * @param fraction The fraction of the way.
     * @return The value.
     */
    private static double lerp(double from, double to, double fraction)
    {
        return from + (to - from) * fraction;
    }

    /**
     * Returns one channel of a color between two colors, kept in {@code [0, 255]}, at its place in the color.
     *
     * @param from The color at {@code 0}, {@code 0xRRGGBB}.
     * @param to The color at {@code 1}, {@code 0xRRGGBB}.
     * @param shift The shift of the channel.
     * @param fraction The fraction of the way.
     * @return The channel, shifted to its place.
     */
    private static int channel(int from, int to, int shift, double fraction)
    {
        final long value = Math.round(lerp(from >> shift & 255, to >> shift & 255, fraction));
        return (int) Math.clamp(value, 0L, 255L) << shift;
    }

    /** Definition of the particles. */
    private ParticleDefinition definition;
    /** Random source of the new particles. */
    private final RandomSource random;
    /** Store of the white pixel, {@code null} for a sheet. */
    private final TextureStore textures;
    /** Texture of the white pixel; unused for a sheet. */
    private final int pixel;
    /** Sheet of the frames, {@code null} for the white pixel. */
    private final SpriteSheet sheet;
    /** Width of a frame, in pixels. */
    private final int frameWidth;
    /** Height of a frame, in pixels. */
    private final int frameHeight;
    /** Source rectangles and offsets of the frames, {@link #STRIDE} values by frame from the first one. */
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
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates an emitter of particles drawn as squares of their color, with its texture of one white pixel.
     *
     * @param definition The definition of the particles (never {@code null}); its frames must be {@code 0} to
     *            {@code 0}.
     * @param capacity The most particles alive at once, positive.
     * @param random The random source of the new particles (never {@code null}), owned by the caller and drawn from by
     *            the emitter only on the runtime thread.
     * @param textures The texture store of the render backend (never {@code null}).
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

        checkNotNull(definition, NAME_DEFINITION);
        if (capacity <= 0)
        {
            throw new IllegalArgumentException("Capacity not positive: " + capacity);
        }
        checkNotNull(random, "Random source");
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
        this.random = random;
        this.textures = textures;
        this.sheet = sheet;
        frameWidth = sheet == null ? 1 : sheet.getCellWidth();
        frameHeight = sheet == null ? 1 : sheet.getCellHeight();
        frameCount = definition.getLastFrame() - definition.getFirstFrame() + 1;
        frames = createFrames(sheet, definition.getFirstFrame(), frameCount);
        pool = new ParticlePool(capacity);
        pixel = textures == null ? 0 : textures.create(1, 1, new int[]
        {
            WHITE
        });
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
     * fraction of a particle carried and the emitting state are kept, so that an emitter that emits keeps emitting at
     * the rate of the new definition from the next {@link #update(double)}. The particles alive keep what was drawn
     * for them when they appeared (position, velocity, age, life, sizes, rotation, spin and frame); what the
     * definition gives to every particle at each update or drawing (gravity, drag, colors, opacities, curve, blend mode
     * and the way the frames are chosen) follows the new definition from then on. Nothing is allocated.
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
        checkOpen();
        checkNotNull(definition, NAME_DEFINITION);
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
     * Returns the particles alive.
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
        checkOpen();
        if (!Double.isFinite(metersX) || !Double.isFinite(metersY))
        {
            throw new IllegalArgumentException("Position" + NOT_FINITE + metersX + SEPARATOR + metersY);
        }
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
     * Sets the render layer of the particles; {@code 0} by default.
     *
     * @param value The layer.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void setLayer(int value)
    {
        checkOpen();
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
     * Starts emitting at the rate of the definition, from the next update. Starting a running emitter changes
     * nothing.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void start()
    {
        checkOpen();
        emitting = true;
    }

    /**
     * Stops emitting at the rate; the particles alive live on, and the fraction of a particle carried is dropped.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void stop()
    {
        checkOpen();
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
        checkOpen();
        if (particles < 0)
        {
            throw new IllegalArgumentException("Burst negative: " + particles);
        }
        emit(particles);
    }

    /**
     * Advances the particles by the seconds of an update step, removes those at the end of their life, then emits at
     * the rate while the emitter runs.
     *
     * @param seconds The seconds of the step, scaled by the time scale, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the seconds are negative or not finite.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void update(double seconds)
    {
        checkOpen();
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Step not positive and finite: " + seconds);
        }
        final double slow = 1.0 / (1.0 + definition.getDrag() * seconds);
        pool.age(seconds, definition.getGravityX(), definition.getGravityY(), slow);
        if (emitting)
        {
            carry += definition.getRate() * seconds;
            final double whole = Math.floor(carry);
            carry -= whole;
            emit(whole);
        }
    }

    /**
     * Removes every particle alive; the emitter keeps emitting if it was.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void clear()
    {
        checkOpen();
        pool.count = 0;
        carry = 0.0;
    }

    /**
     * Adds the render commands of the particles alive, the oldest first.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param scale The pixels of the logical frame per meter, zoom included, positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels from the top, finite.
     * @param alpha The interpolation between the last two updates, in {@code [0, 1]}: {@code 0} draws the particles
     *            where they were before the last update, {@code 1} where it left them.
     * @throws IllegalArgumentException If the buffer is {@code null}, the scale is not positive and finite, an offset
     *             is not finite or the alpha is not in {@code [0, 1]}.
     * @throws IllegalStateException If the emitter is closed, or its sheet is released; nothing is added then.
     */
    public void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double alpha)
    {
        checkOpen();
        checkNotNull(commands, "Commands");
        if (scale <= 0.0 || !Double.isFinite(scale))
        {
            throw new IllegalArgumentException("Scale not positive and finite: " + scale);
        }
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY))
        {
            throw new IllegalArgumentException("Offset" + NOT_FINITE + offsetX + SEPARATOR + offsetY);
        }
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha not in [0, 1]: " + alpha);
        }
        final int texture = sheet == null ? pixel : sheet.getImage().getTexture();
        for (int i = 0; i < pool.count; i++)
        {
            draw(commands, texture, i, scale, offsetX, offsetY, alpha);
        }
    }

    /**
     * Releases the texture of the white pixel, if any. Idempotent; the emitter cannot be used afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            pool.count = 0;
            if (textures != null)
            {
                textures.release(pixel);
            }
        }
    }

    /**
     * Adds particles, as many as the pool has room for, and counts the others as dropped.
     *
     * @param wanted The particles asked for, a whole number at least {@code 0}.
     */
    private void emit(double wanted)
    {
        final int free = pool.getFree();
        final int made = (int) Math.min(wanted, free);
        for (int i = 0; i < made; i++)
        {
            spawn();
        }
        dropped += (long) (wanted - made);
    }

    /**
     * Adds one particle at the end of the pool, which has room for it.
     */
    private void spawn()
    {
        final int i = pool.count;
        place(i);
        final double angle = definition.getDirection() + definition.getSpread() * (random.nextDouble() - HALF);
        final double speed = definition.getSpeed().draw(random);
        pool.velocityXs[i] = ParticleAngles.cos(angle) * speed;
        pool.velocityYs[i] = ParticleAngles.sin(angle) * speed;
        pool.ages[i] = 0.0;
        pool.lives[i] = definition.getLife().draw(random);
        pool.sizeStarts[i] = definition.getSizeStart().draw(random);
        pool.sizeEnds[i] = definition.getSizeEnd().draw(random);
        pool.rotations[i] = definition.getRotation().draw(random);
        pool.previousRotations[i] = pool.rotations[i];
        pool.spins[i] = definition.getSpin().draw(random);
        if (definition.getFrames() == ParticleFrames.RANDOM && frameCount > 1)
        {
            pool.frames[i] = random.nextInt(frameCount);
        }
        else
        {
            pool.frames[i] = 0;
        }
        pool.count++;
    }

    /**
     * Places a new particle in the area around the emitter, its previous position the same.
     *
     * @param i The index of the particle.
     */
    private void place(int i)
    {
        final double width = definition.getAreaWidth();
        final double height = definition.getAreaHeight();
        switch (definition.getArea())
        {
            case RECTANGLE ->
            {
                pool.xs[i] = x + (random.nextDouble() - HALF) * width;
                pool.ys[i] = y + (random.nextDouble() - HALF) * height;
            }
            case CIRCLE -> placeInEllipse(i, width, height);
            default ->
            {
                pool.xs[i] = x;
                pool.ys[i] = y;
            }
        }
        pool.previousXs[i] = pool.xs[i];
        pool.previousYs[i] = pool.ys[i];
    }

    /**
     * Places a new particle in the ellipse of the area, each place of its surface as likely.
     *
     * @param i The index of the particle.
     * @param width The width of the area, in meters.
     * @param height The height of the area, in meters.
     */
    private void placeInEllipse(int i, double width, double height)
    {
        final double radius = Math.sqrt(random.nextDouble()) * HALF;
        final double angle = random.nextDouble() * TURN;
        pool.xs[i] = x + ParticleAngles.cos(angle) * radius * width;
        pool.ys[i] = y + ParticleAngles.sin(angle) * radius * height;
    }

    /**
     * Adds the render command of one particle, unless its size or its opacity is {@code 0}, or its frame is empty.
     *
     * @param commands The command buffer.
     * @param texture The texture.
     * @param i The index of the particle.
     * @param scale The pixels per meter.
     * @param offsetX The horizontal screen position of the world origin.
     * @param offsetY The vertical screen position of the world origin.
     * @param alpha The interpolation.
     */
    private void draw(CommandBuffer commands,
                      int texture,
                      int i,
                      double scale,
                      double offsetX,
                      double offsetY,
                      double alpha)
    {
        final double life = pool.ages[i] / pool.lives[i];
        final double eased = definition.getEasing().apply(life);
        final double size = Math.max(0.0, lerp(pool.sizeStarts[i], pool.sizeEnds[i], eased));
        final double opacity = Math.clamp(lerp(definition.getOpacityStart(), definition.getOpacityEnd(), eased),
                                          0.0,
                                          1.0);
        final int base = frameOf(i, life) * STRIDE;
        final int width = frames[base + WIDTH];
        final int height = frames[base + HEIGHT];
        if (size > 0.0 && opacity > 0.0 && width > 0 && height > 0)
        {
            final double factor = size * scale / frameWidth;
            commands.add(texture, frames[base], frames[base + 1], width, height)
                    .position((float) (offsetX + lerp(pool.previousXs[i], pool.xs[i], alpha) * scale),
                              (float) (offsetY - lerp(pool.previousYs[i], pool.ys[i], alpha) * scale))
                    .scale((float) factor, (float) factor)
                    .rotation((float) lerp(pool.previousRotations[i], pool.rotations[i], alpha))
                    .pivot((float) (frameWidth * HALF - frames[base + OFFSET_X]),
                           (float) (frameHeight * HALF - frames[base + OFFSET_Y]))
                    .tint(colorOf(eased))
                    .alpha((float) opacity)
                    .layer(layer)
                    .blend(definition.getBlend());
        }
    }

    /**
     * Returns the frame of a particle, from the first frame of the definition.
     *
     * @param i The index of the particle.
     * @param life The fraction of its life, in {@code [0, 1)}.
     * @return The frame, in {@code [0, frameCount)}.
     */
    private int frameOf(int i, double life)
    {
        if (definition.getFrames() == ParticleFrames.LIFE)
        {
            return Math.min(frameCount - 1, (int) (life * frameCount));
        }
        return pool.frames[i];
    }

    /**
     * Returns the tint of a particle.
     *
     * @param eased The eased fraction of its life.
     * @return The tint, opaque, {@code 0xAARRGGBB}.
     */
    private int colorOf(double eased)
    {
        final int from = definition.getColorStart();
        final int to = definition.getColorEnd();
        return OPAQUE | channel(from, to, RED, eased) | channel(from, to, GREEN, eased) | channel(from, to, 0, eased);
    }

    /**
     * Checks that the emitter is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
