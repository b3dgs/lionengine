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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The particles of the world (ADR-0272, "Particles"; REQ-PART-001 to REQ-PART-004, ADR-0211, ADR-0214), view only: the
 * definition files of {@code particles/} drawn by the emitters of {@code graphics} with the white pixel, each from its
 * own random source of the view, so that the rules are the same with or without them.
 *
 * <p>
 * Batch 2: {@value #CHIPS_LEAST} to {@value #CHIPS_MOST} wood chips at each stroke on a tree, {@value #LEAVES} leaves
 * when a tree falls, {@value #GLINTS} gold glints when a worker comes out of a mine with gold, a puff of
 * {@value #PUFF} specks of dust at each hammer stroke and a ring of {@value #RING} when a site starts or a building is
 * complete. Each burst is set off by an event of the step ({@link Events}), at its place.
 * </p>
 */
final class Effects
{
    /** The fewest chips of a stroke. */
    static final int CHIPS_LEAST = 3;
    /** The most chips of a stroke. */
    static final int CHIPS_MOST = 5;
    /** The leaves of a tree that falls. */
    static final int LEAVES = 10;
    /** The glints of a worker out of a mine with gold. */
    static final int GLINTS = 4;
    /** The specks of dust of a hammer stroke. */
    static final int PUFF = 3;
    /** The specks of dust of a site started or a building complete. */
    static final int RING = 16;
    /** The files, in the order of the emitters. */
    private static final String[] FILES =
    {
        "particles/chips.json", "particles/leaves.json", "particles/glint.json", "particles/dust.json"
    };
    /** The particles each emitter holds. */
    private static final int CAPACITY = 128;
    /** The seed of the random sources of the view. */
    private static final long SEED = 0x5B0EL;
    /** The emitter of the chips. */
    private static final int CHIPS = 0;
    /** The emitter of the leaves. */
    private static final int LEAF = 1;
    /** The emitter of the glints. */
    private static final int GLINT = 2;
    /** The emitter of the dust. */
    private static final int DUST = 3;
    /** Height of a burst above the place of its event, in meters. */
    private static final double ABOVE = 0.5;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources.
     * @param speck The sheet of the white pixel.
     * @return The effects.
     */
    static Effects create(Resources resources, SpriteSheet speck)
    {
        final ParticleEmitter[] emitters = new ParticleEmitter[FILES.length];
        for (int i = 0; i < FILES.length; i++)
        {
            emitters[i] = new ParticleEmitter(ParticleLoader.load(resources, new ResourceKey(FILES[i])),
                                              CAPACITY,
                                              new RandomSource(SEED + i),
                                              speck);
            emitters[i].setLayer(View.ACTOR_LAYER);
        }
        return new Effects(emitters, new RandomSource(SEED));
    }

    /** The emitters. */
    private final ParticleEmitter[] emitters;
    /** The random source of the counts. */
    private final RandomSource random;

    /**
     * Creates the effects.
     *
     * @param emitters The emitters.
     * @param random The random source of the counts.
     */
    private Effects(ParticleEmitter[] emitters, RandomSource random)
    {
        this.emitters = emitters;
        this.random = random;
    }

    /**
     * Sets off the bursts of the events of a step.
     *
     * @param events The events.
     */
    void hear(Events events)
    {
        for (int i = 0; i < events.getCount(); i++)
        {
            final double x = events.getX(i);
            final double y = events.getY(i);
            switch (events.getKind(i))
            {
                case Events.STROKE -> burst(CHIPS, x, y, CHIPS_LEAST + random.nextInt(CHIPS_MOST - CHIPS_LEAST + 1));
                case Events.FELLED -> burst(LEAF, x, y, LEAVES);
                case Events.GLINT -> burst(GLINT, x, y, GLINTS);
                case Events.HAMMER -> burst(DUST, x, y, PUFF);
                case Events.STARTED, Events.BUILT -> burst(DUST, x, y, RING);
                default ->
                {
                    // No particle for the other events.
                }
            }
        }
    }

    /**
     * Sets off a burst.
     *
     * @param emitter The emitter.
     * @param x The horizontal coordinate of the event, in meters.
     * @param y The vertical coordinate of the event, in meters.
     * @param count The particles.
     */
    private void burst(int emitter, double x, double y, int count)
    {
        emitters[emitter].setPosition(x, y + ABOVE);
        emitters[emitter].burst(count);
    }

    /**
     * Moves the particles.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
    }

    /**
     * Draws the particles through the lens, in the viewport of the world.
     *
     * @param commands The command buffer.
     * @param lens The world as the frame shows it.
     * @param alpha The interpolation of the frame.
     */
    void render(CommandBuffer commands, Lens lens, double alpha)
    {
        final double offsetX = -lens.getPixelX();
        final double offsetY = (double) Lens.HEIGHT + lens.getPixelY();
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, Lens.SCALE, offsetX, offsetY, alpha);
        }
    }

    /**
     * Returns the particles alive.
     *
     * @return The count of every emitter.
     */
    int getCount()
    {
        int count = 0;
        for (final ParticleEmitter emitter : emitters)
        {
            count += emitter.getCount();
        }
        return count;
    }

    /**
     * Removes every particle: a new match.
     */
    void clear()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.close();
        }
    }
}
