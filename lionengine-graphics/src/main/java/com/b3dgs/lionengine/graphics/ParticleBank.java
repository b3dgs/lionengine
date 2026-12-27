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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The emitters of the effects of a scene, one by kind, each loaded from its definition file: thrown at a place by
 * index, and updated, drawn, cleared and closed together.
 *
 * <pre>
 * try (ParticleBank bank = new ParticleBank(resources, textures))
 * {
 *     bank.add(SMOKE_FILE, 64, random, BACK_LAYER);
 *     bank.add(SPARKS_FILE, 128, random, FRONT_LAYER);
 *     bank.burst(SPARKS, 12, hitX, hitY);
 *     owed = bank.emit(SMOKE, owed + SMOKE_PER_SECOND * seconds, fireX, fireY);
 *     bank.update(seconds);
 *     bank.render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha);
 * }
 * </pre>
 *
 * <p>
 * The index of an emitter is its rank of addition, which is also the order of the updates and of the drawing. The bank
 * owns the emitters it creates, neither the random sources, which several emitters may share, nor the sheets. An
 * emitter that needs more, such as a ground, a wind, a tint or its own rate, is changed through the instance
 * {@link #add(ResourceKey, int, RandomSource, int)} returned or {@link #get(int)}; the caller neither updates nor
 * closes it.
 * </p>
 *
 * <p>
 * Nothing allocates once the emitters are added. Runtime thread only. Once the bank is closed, every method that adds,
 * emits, changes or draws throws {@link IllegalStateException}; the getters still answer, with no particle left, and
 * {@link #close()} does nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleBank implements AutoCloseable
{
    /** Loader of the definitions. */
    private final ParticleLoader loader;
    /** Store of the white pixels, {@code null} for a bank of sheets. */
    private final TextureStore textures;
    /** Emitters, in their order of addition. */
    private final List<ParticleEmitter> emitters = new ArrayList<>();
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates an empty bank whose particles are all drawn from sheets.
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public ParticleBank(Resources resources)
    {
        super();

        loader = new ParticleLoader(resources);
        textures = null;
    }

    /**
     * Creates an empty bank.
     *
     * @param resources The resources the definitions are read from (never {@code null}).
     * @param textures The texture store of the render backend, for the white pixel of the emitters added without a
     *            sheet (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ParticleBank(Resources resources, TextureStore textures)
    {
        super();

        Checks.notNull(textures, "Textures");
        loader = new ParticleLoader(resources);
        this.textures = textures;
    }

    /**
     * Adds an emitter of particles drawn as squares of their color; its index is the number of emitters added before.
     *
     * @param file The key of the definition file (never {@code null}).
     * @param capacity The most particles alive at once, positive.
     * @param random The random source of the particles (never {@code null}), which emitters may share.
     * @param layer The render layer of the particles.
     * @return The emitter, owned by the bank.
     * @throws IllegalArgumentException If the key or the random source is {@code null}, the capacity is not positive,
     *             or the definition asks for a frame beyond the first.
     * @throws IllegalStateException If the bank is closed or was created without a texture store.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not valid.
     */
    public ParticleEmitter add(ResourceKey file, int capacity, RandomSource random, int layer)
    {
        checkOpen();
        if (textures == null)
        {
            throw new IllegalStateException("Particle bank has no texture store");
        }
        return add(new ParticleEmitter(loader.load(file), capacity, random, textures), layer);
    }

    /**
     * Adds an emitter of particles drawn from the cells of a sheet; its index is the number of emitters added before.
     *
     * @param file The key of the definition file (never {@code null}).
     * @param capacity The most particles alive at once, positive.
     * @param random The random source of the particles (never {@code null}), which emitters may share.
     * @param layer The render layer of the particles.
     * @param sheet The sheet of the frames (never {@code null}), owned by its acquirer.
     * @return The emitter, owned by the bank.
     * @throws IllegalArgumentException If the key, the random source or the sheet is {@code null}, the capacity is not
     *             positive, or the last frame of the definition is not a cell of the sheet.
     * @throws IllegalStateException If the bank is closed.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not valid.
     */
    public ParticleEmitter add(ResourceKey file, int capacity, RandomSource random, int layer, SpriteSheet sheet)
    {
        checkOpen();
        return add(new ParticleEmitter(loader.load(file), capacity, random, sheet), layer);
    }

    /**
     * Returns an emitter.
     *
     * @param index The index of the emitter, its rank of addition from {@code 0}.
     * @return The emitter, owned by the bank.
     * @throws IndexOutOfBoundsException If no emitter has this index.
     */
    public ParticleEmitter get(int index)
    {
        return emitters.get(index);
    }

    /**
     * Throws particles at a place: the emitter is moved there, then bursts.
     *
     * @param index The index of the emitter.
     * @param particles The number of particles, at least {@code 0}.
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @throws IllegalArgumentException If the number is negative or a position is not finite.
     * @throws IllegalStateException If the bank is closed.
     * @throws IndexOutOfBoundsException If no emitter has this index.
     */
    public void burst(int index, int particles, double x, double y)
    {
        checkOpen();
        Checks.notNegative(particles, "Burst");
        final ParticleEmitter emitter = emitters.get(index);
        emitter.setPosition(x, y);
        emitter.burst(particles);
    }

    /**
     * Throws the whole part of the particles owed at a place, and returns the fraction left, that the caller adds to
     * those of the next step: one count by thing that emits, such as each fire of a level. Without a whole particle,
     * the emitter is not moved.
     *
     * @param index The index of the emitter.
     * @param owed The particles owed, whole and fraction, finite and at least {@code 0}.
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @return The fraction left, in {@code [0, 1)}.
     * @throws IllegalArgumentException If the count is negative or not finite, or a position is not finite.
     * @throws IllegalStateException If the bank is closed.
     * @throws IndexOutOfBoundsException If no emitter has this index.
     */
    public double emit(int index, double owed, double x, double y)
    {
        checkOpen();
        Checks.notNegative(owed, "Particles owed");
        Checks.finite(x, y, "Position");
        final ParticleEmitter emitter = emitters.get(index);
        final double whole = Math.floor(owed);
        if (whole > 0.0)
        {
            emitter.setPosition(x, y);
            emitter.burst((int) whole);
        }
        return owed - whole;
    }

    /**
     * Updates every emitter by an update step, in the order of addition ({@link ParticleEmitter#update(double)}).
     *
     * @param seconds The seconds of the step, scaled by the time scale, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the seconds are negative or not finite.
     * @throws IllegalStateException If the bank is closed.
     */
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Step");
        for (int i = 0; i < emitters.size(); i++)
        {
            emitters.get(i).update(seconds);
        }
    }

    /**
     * Removes every particle; the fractions the caller owes are its own to drop.
     *
     * @throws IllegalStateException If the bank is closed.
     */
    public void clear()
    {
        checkOpen();
        for (int i = 0; i < emitters.size(); i++)
        {
            emitters.get(i).clear();
        }
    }

    /**
     * Returns the particles alive.
     *
     * @return The count of every emitter, at least {@code 0}.
     */
    public int getCount()
    {
        int count = 0;
        for (int i = 0; i < emitters.size(); i++)
        {
            count += emitters.get(i).getCount();
        }
        return count;
    }

    /**
     * Returns the particles asked for while the pool of their emitter was full, since the creation of the bank.
     *
     * @return The count of every emitter, at least {@code 0}.
     */
    public long getDropped()
    {
        long dropped = 0L;
        for (int i = 0; i < emitters.size(); i++)
        {
            dropped += emitters.get(i).getDropped();
        }
        return dropped;
    }

    /**
     * Adds the render commands of every emitter, in the order of addition
     * ({@link ParticleEmitter#render(CommandBuffer, double, double, double, double)}).
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param scale The pixels of the logical frame per meter, zoom included, positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels from the top, finite.
     * @param factor The presentation factor of the loop, in {@code [0, 1]}.
     * @throws IllegalArgumentException If the buffer is {@code null}, the scale is not positive and finite, an offset
     *             is not finite or the factor is not in {@code [0, 1]}.
     * @throws IllegalStateException If the bank is closed, or the sheet of an emitter is released.
     */
    public void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double factor)
    {
        checkOpen();
        ParticleLook.checkFrame(commands, scale, offsetX, offsetY, factor);
        for (int i = 0; i < emitters.size(); i++)
        {
            emitters.get(i).render(commands, scale, offsetX, offsetY, factor);
        }
    }

    /**
     * Closes every emitter, which releases its white pixel, if any. Idempotent; the bank cannot be used afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            for (int i = 0; i < emitters.size(); i++)
            {
                emitters.get(i).close();
            }
        }
    }

    /**
     * Keeps a new emitter.
     *
     * @param emitter The emitter.
     * @param layer Its layer.
     * @return The emitter.
     */
    private ParticleEmitter add(ParticleEmitter emitter, int layer)
    {
        emitter.setLayer(layer);
        emitters.add(emitter);
        return emitter;
    }

    /**
     * Checks that the bank is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Particle bank is closed");
        }
    }
}
