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
package com.b3dgs.lionengine.graphics.effect;

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A particle effect of several emitters, played at any number of places at once: one call throws the flash, the sparks
 * and the smoke of an explosion (REQ-PART-015).
 *
 * <pre>
 * final ParticleEffectDefinition definition = new ParticleEffectLoader(resources).load(EXPLOSION_FILE);
 * final ParticleEffect explosion = new ParticleEffect(definition, 8, random, textures);
 *
 * explosion.play(hitX, hitY);
 *
 * explosion.update(seconds);
 * explosion.render(commands, view.getScale(), view.getOffsetX(), view.getOffsetY(), alpha);
 * </pre>
 *
 * <p>
 * <b>Plays.</b> {@link #play(double, double)} starts a play at a place and returns its handle, for an effect that moves
 * ({@link #move(int, double, double)}) or that goes on until it is stopped ({@link #stop(int)}); an explosion needs
 * neither. A play ends by itself once its last part has thrown its last particles; the particles go on to the end of
 * their life. A handle is given once: that of a play that ended does nothing. When every play is taken, the next one
 * is refused: {@link #NO_PLAY}, and nothing is thrown.
 * </p>
 *
 * <p>
 * <b>Parts.</b> The plays share one {@link ParticleEmitter} by part, so that its pool, its white pixel and its
 * settings are those of the part whatever the number of plays: {@link #getEmitter(int)} gives it, for a ground, a
 * floor, a wind, a tint or a scale of its rate. The game neither moves, starts, updates, draws nor closes it. A part
 * throws its burst at its place once its delay has passed, in the call to {@code play} without a delay, then the rate
 * of its definition times the seconds spent in its duration, each play carrying its own fraction of a particle.
 * </p>
 *
 * <p>
 * <b>Order.</b> The parts are updated and drawn in their order; in an update, the particles move first, then the plays
 * throw, the oldest first, part by part. The same random source, calls and steps give the same particles on every
 * platform.
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> The effect owns its emitters, neither the random source nor the sheets. Nothing allocates after the
 * constructor but the white pixel of an emitter at its first render. Runtime thread only. Once closed, every method
 * that changes or draws throws {@link IllegalStateException}; the counts are {@code 0} and {@link #close()} does
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleEffect implements AutoCloseable
{
    /** Handle of no play. */
    public static final int NO_PLAY = 0;

    /** Margin on the comparison of times, in seconds: the rounding of a sum of steps. */
    private static final double MARGIN = 1.0e-9;
    /** Name of a place, for the message of a refusal. */
    private static final String NAME_POSITION = "Position";

    /** Parts of the effect. */
    private final List<ParticleEffectPart> parts;
    /** Emitter of each part. */
    private final ParticleEmitter[] emitters;
    /** Handles of the plays, the oldest first. */
    private final int[] handles;
    /** Horizontal place of each play. */
    private final double[] xs;
    /** Vertical place of each play. */
    private final double[] ys;
    /** Seconds since the start of each play. */
    private final double[] ages;
    /** Fraction of a particle owed by each part of each play, play by play. */
    private final double[] owed;
    /** Seconds from the start of a play to its end. */
    private final double end;
    /** Number of plays. */
    private int count;
    /** Last handle given. */
    private int lastHandle;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates an effect whose particles are all squares of their color.
     *
     * @param definition The definition (never {@code null}), without sheet.
     * @param plays The most plays at once, positive.
     * @param random The random source of the particles (never {@code null}), which effects may share.
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, the number of plays is not positive, or a part
     *             names a sheet or asks for a frame beyond the first.
     */
    public ParticleEffect(ParticleEffectDefinition definition, int plays, RandomSource random, TextureStore textures)
    {
        this(definition, plays, random, textures, null);
    }

    /**
     * Creates an effect whose parts that name a sheet are drawn from its cells.
     *
     * @param definition The definition (never {@code null}).
     * @param plays The most plays at once, positive.
     * @param random The random source of the particles (never {@code null}), which effects may share.
     * @param textures The texture store of the render backend (never {@code null}).
     * @param sheets The group that holds the sheets of {@link ParticleEffectDefinition#getSheets()} at least, kept
     *            loaded by the game; {@code null} for a definition without sheet.
     * @throws IllegalArgumentException If the definition, the random source or the texture store is {@code null}, the
     *             number of plays is not positive, a part names a sheet and there is no group, or asks for a frame that
     *             is not a cell of its sheet.
     * @throws IllegalStateException If a sheet is not in the group or the handle of the group is released.
     */
    public ParticleEffect(ParticleEffectDefinition definition,
                          int plays,
                          RandomSource random,
                          TextureStore textures,
                          SheetGroup sheets)
    {
        super();

        Checks.notNull(definition, "Definition");
        Checks.positive(plays, "Plays");
        Checks.notNull(textures, "Textures");
        parts = definition.parts();
        emitters = new ParticleEmitter[parts.size()];
        double last = 0.0;
        for (int i = 0; i < emitters.length; i++)
        {
            final ParticleEffectPart part = parts.get(i);
            emitters[i] = createEmitter(part, random, textures, sheets);
            emitters[i].setLayer(part.layer());
            last = Math.max(last, part.timing().getEnd());
        }
        end = last;
        handles = new int[plays];
        xs = new double[plays];
        ys = new double[plays];
        ages = new double[plays];
        owed = new double[Math.multiplyExact(plays, emitters.length)];
    }

    /**
     * Creates the emitter of a part.
     *
     * @param part The part.
     * @param random The random source.
     * @param textures The texture store.
     * @param sheets The sheets, {@code null} for none.
     * @return The emitter.
     * @throws IllegalArgumentException If the part names a sheet and there is no group.
     */
    private static ParticleEmitter createEmitter(ParticleEffectPart part,
                                                 RandomSource random,
                                                 TextureStore textures,
                                                 SheetGroup sheets)
    {
        final ParticleEmitter emitter;
        if (part.sheet() == null)
        {
            emitter = new ParticleEmitter(part.particles(), part.capacity(), random, textures);
        }
        else if (sheets == null)
        {
            throw new IllegalArgumentException("Effect without sheets: " + part.sheet());
        }
        else
        {
            emitter = new ParticleEmitter(part.particles(), part.capacity(), random, sheets.get(part.sheet()));
        }
        return emitter;
    }

    /**
     * Starts a play at a place: the bursts without a delay are thrown at once, the rest by the next updates.
     *
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @return The handle of the play, {@link #NO_PLAY} if every play is taken: nothing is thrown then.
     * @throws IllegalArgumentException If a position is not finite.
     * @throws IllegalStateException If the effect is closed.
     */
    public int play(double x, double y)
    {
        checkOpen();
        Checks.finite(x, y, NAME_POSITION);
        int handle = NO_PLAY;
        if (count < handles.length)
        {
            lastHandle = lastHandle == Integer.MAX_VALUE ? 1 : lastHandle + 1;
            handle = lastHandle;
            handles[count] = handle;
            xs[count] = x;
            ys[count] = y;
            ages[count] = 0.0;
            for (int i = 0; i < emitters.length; i++)
            {
                owed[count * emitters.length + i] = 0.0;
                final ParticleEffectTiming timing = parts.get(i).timing();
                if (timing.delay() <= MARGIN)
                {
                    emit(count, i, timing.burst());
                }
            }
            count++;
            if (end <= MARGIN)
            {
                // Every part threw its burst: the play ended with this call.
                count--;
            }
        }
        return handle;
    }

    /**
     * Moves a play: its next particles appear around its new place, those alive stay on their way.
     *
     * @param play The handle of the play; one that ended does nothing.
     * @param x The horizontal position, in meters, finite.
     * @param y The vertical position, in meters, Y up, finite.
     * @throws IllegalArgumentException If a position is not finite.
     * @throws IllegalStateException If the effect is closed.
     */
    public void move(int play, double x, double y)
    {
        checkOpen();
        Checks.finite(x, y, NAME_POSITION);
        final int index = find(play);
        if (index >= 0)
        {
            xs[index] = x;
            ys[index] = y;
        }
    }

    /**
     * Ends a play: it throws nothing more, and its particles go on to the end of their life.
     *
     * @param play The handle of the play; one that ended does nothing.
     * @throws IllegalStateException If the effect is closed.
     */
    public void stop(int play)
    {
        checkOpen();
        final int index = find(play);
        if (index >= 0)
        {
            remove(index);
        }
    }

    /**
     * Tells whether a play may still throw particles.
     *
     * @param play The handle of the play.
     * @return {@code true} until its last part has thrown its last particles or it is stopped.
     */
    public boolean isPlaying(int play)
    {
        return find(play) >= 0;
    }

    /**
     * Returns the number of plays that may still throw particles.
     *
     * @return The number, in {@code [0, plays]}.
     */
    public int getPlaying()
    {
        return count;
    }

    /**
     * Returns the emitter of a part, for its ground, its floor, its wind, its tint or the scale of its rate.
     *
     * @param part The index of the part in the definition.
     * @return The emitter, owned by the effect.
     * @throws IndexOutOfBoundsException If no part has this index.
     */
    public ParticleEmitter getEmitter(int part)
    {
        return emitters[part];
    }

    /**
     * Sets the layer of the effect: the particles of a part are drawn on this layer plus that of the part.
     *
     * @param layer The render layer, {@code 0} by default.
     * @throws IllegalStateException If the effect is closed.
     */
    public void setLayer(int layer)
    {
        checkOpen();
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i].setLayer(layer + parts.get(i).layer());
        }
    }

    /**
     * Returns the particles alive.
     *
     * @return The count of every part, at least {@code 0}.
     */
    public int getCount()
    {
        int particles = 0;
        for (final ParticleEmitter emitter : emitters)
        {
            particles += emitter.getCount();
        }
        return particles;
    }

    /**
     * Returns the particles asked for while the pool of their part was full, since the creation of the effect.
     *
     * @return The count of every part, at least {@code 0}.
     */
    public long getDropped()
    {
        long dropped = 0L;
        for (final ParticleEmitter emitter : emitters)
        {
            dropped += emitter.getDropped();
        }
        return dropped;
    }

    /**
     * Advances the particles by the seconds of an update step ({@link ParticleEmitter#update(double)}), then has the
     * plays throw those of the step and ends the plays that are over.
     *
     * @param seconds The seconds of the step, scaled by the time scale, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the seconds are negative or not finite.
     * @throws IllegalStateException If the effect is closed.
     */
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Step");
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
        int index = 0;
        while (index < count)
        {
            final double from = ages[index];
            final double to = from + seconds;
            for (int i = 0; i < emitters.length; i++)
            {
                throwPart(index, i, from, to);
            }
            ages[index] = to;
            if (to >= end - MARGIN)
            {
                remove(index);
            }
            else
            {
                index++;
            }
        }
    }

    /**
     * Ends every play and removes every particle.
     *
     * @throws IllegalStateException If the effect is closed.
     */
    public void clear()
    {
        checkOpen();
        count = 0;
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
    }

    /**
     * Adds the render commands of the particles, part by part
     * ({@link ParticleEmitter#render(CommandBuffer, double, double, double, double)}).
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param scale The pixels of the logical frame per meter, zoom included, positive and finite.
     * @param offsetX The horizontal screen position of the world origin, in pixels, finite.
     * @param offsetY The vertical screen position of the world origin, in pixels from the top, finite.
     * @param factor The presentation factor of the loop, in {@code [0, 1]}.
     * @throws IllegalArgumentException If the buffer is {@code null}, the scale is not positive and finite, an offset
     *             is not finite or the factor is not in {@code [0, 1]}.
     * @throws IllegalStateException If the effect is closed, or the sheet of a part is released.
     */
    public void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double factor)
    {
        checkOpen();
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, scale, offsetX, offsetY, factor);
        }
    }

    /**
     * Ends every play and closes the emitters, which releases their white pixel, if any. Idempotent; the effect cannot
     * be used afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            count = 0;
            for (final ParticleEmitter emitter : emitters)
            {
                emitter.close();
            }
        }
    }

    /**
     * Throws the particles of a part for a step of a play.
     *
     * @param play The index of the play.
     * @param index The index of the part.
     * @param from The age of the play at the start of the step, in seconds.
     * @param to The age of the play at the end of the step, in seconds.
     */
    private void throwPart(int play, int index, double from, double to)
    {
        final ParticleEffectTiming timing = parts.get(index).timing();
        final double start = timing.delay() - MARGIN;
        if (from < start && to >= start && start > 0.0)
        {
            emit(play, index, timing.burst());
        }
        final double spent = Math.min(to, timing.getEnd()) - Math.max(from, timing.delay());
        if (spent > 0.0)
        {
            final ParticleEmitter emitter = emitters[index];
            final int slot = play * emitters.length + index;
            final double due = owed[slot] + emitter.getDefinition().getRate() * emitter.getRateScale() * spent;
            final double whole = Math.floor(due + MARGIN);
            owed[slot] = due - whole;
            emit(play, index, (int) whole);
        }
    }

    /**
     * Throws particles of a part at the place of a play.
     *
     * @param play The index of the play.
     * @param index The index of the part.
     * @param particles The number of particles.
     */
    private void emit(int play, int index, int particles)
    {
        if (particles > 0)
        {
            final ParticleEffectPart part = parts.get(index);
            emitters[index].setPosition(xs[play] + part.x(), ys[play] + part.y());
            emitters[index].burst(particles);
        }
    }

    /**
     * Returns the index of a play.
     *
     * @param play The handle of the play.
     * @return The index, {@code -1} if it ended.
     */
    private int find(int play)
    {
        int index = count - 1;
        while (index >= 0 && handles[index] != play)
        {
            index--;
        }
        return index;
    }

    /**
     * Removes a play, the others keeping their order.
     *
     * @param index The index of the play.
     */
    private void remove(int index)
    {
        final int next = index + 1;
        final int moved = count - next;
        System.arraycopy(handles, next, handles, index, moved);
        System.arraycopy(xs, next, xs, index, moved);
        System.arraycopy(ys, next, ys, index, moved);
        System.arraycopy(ages, next, ages, index, moved);
        final int stride = emitters.length;
        System.arraycopy(owed, next * stride, owed, index * stride, moved * stride);
        count--;
    }

    /**
     * Checks that the effect is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException("Particle effect is closed");
        }
    }
}
