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
package com.b3dgs.lionengine.showcase.rally.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleBank;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.rally.Match;

/**
 * The sparks thrown where the ball meets a paddle or a wall: a small additive burst at the contact point, in the color
 * of the paddle or of the wall (REQ-PART-001 to REQ-PART-004, ADR-0316).
 *
 * <p>
 * Three emitters built from {@code particles/spark-*.json}, one by color, each a fixed pool drawn from a random source
 * of its own. The particles live in pixels of the logical frame, one meter being one pixel; a burst is placed with
 * {@link Court#toFrameX(double, double)} so that it follows the view. The emitters are advanced by the update steps, so
 * a pause freezes the sparks. Runtime thread only.
 * </p>
 */
final class Sparks
{
    /** Sparks thrown by a paddle return. */
    static final int PER_HIT = 8;
    /** Sparks thrown by a wall bounce. */
    static final int PER_WALL = 5;
    /** Particles alive at once at most, for each color. */
    static final int CAPACITY = 64;
    /** Layer of the sparks, above the ball. */
    static final int LAYER = 4;

    /** Emitter of the return of player 1. */
    private static final int FIRST = 0;
    /** Emitter of the return of player 2. */
    private static final int SECOND = 1;
    /** Emitter of the walls. */
    private static final int WALL = 2;
    /** Definition files of the emitters. */
    private static final ResourceKey[] FILES =
    {
        new ResourceKey("particles/spark-cyan.json"),
        new ResourceKey("particles/spark-magenta.json"),
        new ResourceKey("particles/spark-lavender.json")
    };
    /** Seed of the sparks. */
    private static final long SEED = 0x5EA11L;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The sparks.
     */
    static Sparks create(Resources resources, TextureStore textures)
    {
        final ParticleBank bank = new ParticleBank(resources, textures);
        for (int i = 0; i < FILES.length; i++)
        {
            bank.add(FILES[i], CAPACITY, new RandomSource(SEED + i), LAYER);
        }
        return new Sparks(bank);
    }

    /** The emitters, one by color. */
    private final ParticleBank bank;

    /**
     * Creates the sparks.
     *
     * @param bank The emitters of the player 1 return, the player 2 return and the walls.
     */
    private Sparks(ParticleBank bank)
    {
        this.bank = bank;
    }

    /**
     * Removes every spark, before a match.
     */
    void reset()
    {
        bank.clear();
    }

    /**
     * Throws the sparks of the events of a step, then advances every spark by the step.
     *
     * @param match The match, just updated.
     * @param court The arena, to place the sparks in the frame.
     * @param seconds The time of the step, in seconds.
     */
    void update(Match match, Court court, double seconds)
    {
        final int events = match.getEvents();
        if ((events & Match.EVENT_HIT) != 0)
        {
            final int owner = match.getBall().getVelocityX() > 0.0 ? FIRST : SECOND;
            burst(owner, court, match.getHitX(), match.getHitY(), PER_HIT);
        }
        if ((events & Match.EVENT_WALL) != 0)
        {
            burst(WALL, court, match.getWallX(), match.getWallY(), PER_WALL);
        }
        bank.update(seconds);
    }

    /**
     * Throws a burst at a court position.
     *
     * @param emitter The emitter of the color.
     * @param court The arena.
     * @param x The position along the court.
     * @param y The position across the court.
     * @param count The sparks.
     */
    private void burst(int emitter, Court court, double x, double y, int count)
    {
        // The vertical axis of the particles goes up, the one of the frame goes down.
        bank.burst(emitter, count, court.toFrameX(x, y), -court.toFrameY(x, y));
    }

    /**
     * Adds the sparks to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double alpha)
    {
        bank.render(commands, 1.0, 0.0, 0.0, alpha);
    }

    /**
     * Returns the number of sparks alive, for the tests.
     *
     * @return The sparks alive, every color.
     */
    int getCount()
    {
        return bank.getCount();
    }

    /**
     * Releases the emitters and their textures.
     */
    void release()
    {
        bank.close();
    }
}
