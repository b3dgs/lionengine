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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * The particles of the world (real-time-strategy.md, "Display"; REQ-PART-001 to REQ-PART-004, ADR-0211, ADR-0214), view
 * only: the definition files of {@code particles/} drawn by the emitters of {@code graphics} with the white pixel, each
 * from its own random source of the view, so that the rules are the same with or without them.
 *
 * <p>
 * The bursts: {@value #CHIPS_LEAST} to {@value #CHIPS_MOST} wood chips at each stroke on a tree, {@value #LEAVES}
 * leaves when a tree falls, {@value #GLINTS} gold glints when a worker comes out of a mine with gold, a puff of
 * {@value #PUFF} specks of dust at each hammer stroke and a ring of {@value #RING} when a site starts or a building is
 * complete; in a fight (ADR-0286), {@value #DROPS} drops of ichor at a blow on a goblin and {@value #REMAINS} at its
 * death, {@value #SHARDS} bone shards at a blow on a skeleton and {@value #REMAINS} when it falls apart,
 * {@value #RUBBLE} pieces of debris when a building falls, a puff of {@value #PUFF_STONE} specks where a sling stone
 * lands, and the flames and the smoke of the buildings damaged ({@link #burn(Match, double)}). Each burst is set off by
 * an event of the step ({@link Events}), at its place.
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
    /** Drops of ichor of a blow on a goblin. */
    static final int DROPS = 5;
    /** Bone shards of a blow on a skeleton. */
    static final int SHARDS = 4;
    /** Bone shards or drops of a death. */
    static final int REMAINS = 10;
    /** Debris of a building that falls. */
    static final int RUBBLE = 32;
    /** Specks of the puff of a sling stone. */
    static final int PUFF_STONE = 4;
    /** Seconds between two flames of a building damaged. */
    static final double BURN_PERIOD = 0.15;
    /** Flames of a building damaged at each time. */
    static final int FLAMES = 2;
    /** Part of its health under which a building burns. */
    static final double BURNING = 0.5;
    /** Part of its health under which a building also smokes. */
    static final double SMOKING = 0.25;
    /** The files, in the order of the emitters. */
    private static final String[] FILES =
    {
        "particles/chips.json", "particles/leaves.json", "particles/glint.json", "particles/dust.json",
        "particles/ichor.json", "particles/bones.json", "particles/fire.json", "particles/smoke.json",
        "particles/debris.json", "particles/pebble.json"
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
    /** The emitter of the ichor. */
    private static final int ICHOR = 4;
    /** The emitter of the bone shards. */
    private static final int BONES = 5;
    /** The emitter of the fire. */
    private static final int FIRE = 6;
    /** The emitter of the smoke. */
    private static final int SMOKE = 7;
    /** The emitter of the debris. */
    private static final int DEBRIS = 8;
    /** The emitter of the puff of a sling stone. */
    private static final int PEBBLE = 9;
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
            emitters[i] = new ParticleEmitter(new ParticleLoader(resources).load(new ResourceKey(FILES[i])),
                                              CAPACITY,
                                              new RandomSource(SEED + i),
                                              speck);
            emitters[i].setLayer(Paint.ACTOR_LAYER);
        }
        return new Effects(emitters, new RandomSource(SEED));
    }

    /** The emitters. */
    private final ParticleEmitter[] emitters;
    /** The random source of the counts. */
    private final RandomSource random;
    /** Time until the next flames, in seconds. */
    private double burn;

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
                default -> hearFight(events.getKind(i), x, y);
            }
        }
    }

    /**
     * Sets off the burst of an event of a fight.
     *
     * @param kind The kind of the event.
     * @param x The horizontal coordinate of the event, in meters.
     * @param y The vertical coordinate of the event, in meters.
     */
    private void hearFight(int kind, double x, double y)
    {
        switch (kind)
        {
            case Events.HIT_FLESH -> burst(ICHOR, x, y, DROPS);
            case Events.HIT_BONE -> burst(BONES, x, y, SHARDS);
            case Events.GOBLIN_DEATH -> burst(ICHOR, x, y, REMAINS);
            case Events.SKELETON_DEATH -> burst(BONES, x, y, REMAINS);
            case Events.FALLEN -> burst(DEBRIS, x, y, RUBBLE);
            case Events.PEBBLE -> burst(PEBBLE, x, y - ABOVE, PUFF_STONE);
            default ->
            {
                // No particle for the other events.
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
     * Lights the buildings damaged that the player knows: {@value #FLAMES} flames over each one under {@value #BURNING}
     * of its health, and smoke over each one under {@value #SMOKING}, every {@value #BURN_PERIOD} s
     * (real-time-strategy.md, "Display").
     *
     * @param match The match.
     * @param seconds The step, in seconds.
     */
    void burn(Match match, double seconds)
    {
        burn -= seconds;
        if (burn <= 0.0)
        {
            burn += BURN_PERIOD;
            final Board board = match.getBoard();
            final Query buildings = board.getBuildings();
            for (int i = 0; i < buildings.getCount(); i++)
            {
                final Building building = board.getBuilding(buildings.getId(i));
                if (building.isStanding() && match.getSight().knows(match.getPlayer(), building))
                {
                    flame(building);
                }
            }
        }
    }

    /**
     * Lights a building known: a flame under {@value #BURNING} of its health, with smoke under {@value #SMOKING}.
     *
     * @param building The building, standing.
     */
    private void flame(Building building)
    {
        final double part = building.getHealth() / (double) building.getKind().getHealth();
        final int size = building.getKind().getSize();
        final double x = building.getCellX() + random.nextDouble() * size;
        final double y = building.getCellY() + size * BURNING + random.nextDouble() * size * BURNING;
        if (part < BURNING)
        {
            burst(FIRE, x, y, FLAMES);
        }
        if (part < SMOKING)
        {
            burst(SMOKE, x, y + ABOVE, 1);
        }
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
