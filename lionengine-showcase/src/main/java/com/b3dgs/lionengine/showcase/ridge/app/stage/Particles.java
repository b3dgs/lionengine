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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import java.util.Locale;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleBank;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.effect.ParticleEffect;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The particles of the stage, all from definition files: what a blast throws, what the crops spill, the smoke and the
 * trail of a shot, the dust of the wheels and the leaves of the wind.
 *
 * <p>
 * The wind of the match is the one of every emitter, and the ground of the match the floor of what falls. Every pool is
 * of a fixed size and nothing is allocated once loaded; the pools too small for a rare crowd drop what they cannot
 * hold.
 * </p>
 */
final class Particles
{
    /** Clods a dig throws. */
    static final int CLODS = 0;
    /** Seeds of a pumpkin. */
    static final int SEEDS = CLODS + 1;
    /** Boards of a wreck or of a crate. */
    static final int SPLINTERS = SEEDS + 1;
    /** Smoke of a shot. */
    static final int MUZZLE = SPLINTERS + 1;
    /** Trail of a shot. */
    static final int TRAIL = MUZZLE + 1;
    /** Dust of the wheels. */
    static final int DUST = TRAIL + 1;
    /** Drops of a splash. */
    static final int SPLASH = DUST + 1;
    /** Leaves in the wind. */
    static final int LEAVES = SPLASH + 1;
    /** Juice of the first crop, the others after it in the order of the crops. */
    static final int JUICE = LEAVES + 1;

    /** Folder of the files. */
    private static final String FOLDER = "particles/";
    /** Extension of the files. */
    private static final String EXTENSION = ".json";
    /** Files of the bank, before the juices. */
    private static final String[] FILES =
    {
        "clods", "seeds", "splinters", "muzzle", "trail", "dust", "splash", "leaves"
    };
    /** Capacities of the bank, before the juices. */
    private static final int[] CAPACITIES =
    {
        128, 48, 96, 48, 96, 48, 96, 112
    };
    /** Capacity of a juice. */
    private static final int JUICE_CAPACITY = 128;
    /** Files of the blasts, from the smallest. */
    private static final String[] BLASTS =
    {
        "blast-small", "blast-medium", "blast-big"
    };
    /** Largest radius of each blast but the last, in meters. */
    private static final double[] RADII =
    {
        1.0, 2.25
    };
    /** Blasts of one size at once: the berries of two clusters. */
    private static final int PLAYS = 12;
    /** Seed of the particles. */
    private static final long SEED = 0x51D6EL;
    /** Speed of the air for a level of the wind, in meters per second. */
    private static final double WIND = 0.55;
    /** Part of the leaves that fall without wind. */
    private static final double CALM = 0.15;
    /** Shots that leave a trail at once. */
    private static final int TRAILS = 12;
    /** Height of the middle of the leaves over the bottom of the map, in meters. */
    private static final double LEAVES_Y = 14.0;
    /** Speed given to the smoke of a shot, in meters per second. */
    private static final double MUZZLE_SPEED = 3.0;
    /** Color of the soil of each landscape. */
    private static final int[] SOILS =
    {
        0xFFB47E50, 0xFFC06C4A, 0xFF7E82B4
    };
    /** Color of the dust of each landscape. */
    private static final int[] DUSTS =
    {
        0xFFE6CCA4, 0xFFF4C09A, 0xFFA8ACD4
    };
    /** Color of the leaves of each landscape. */
    private static final int[] TREES =
    {
        0xFF9CD850, 0xFFFFA83C, 0xFF7CCCBC
    };

    /** The emitters. */
    private final ParticleBank bank;
    /** The blasts, from the smallest. */
    private final ParticleEffect[] blastEffects = new ParticleEffect[BLASTS.length];
    /** Part of a particle not emitted yet by each trail. */
    private final double[] owedTrails = new double[TRAILS];
    /** Part of a particle of dust not emitted yet. */
    private double owedDust;
    /** Match whose ground is the floor. */
    private Match match;

    /**
     * Loads the particles.
     *
     * @param resources The resources of the game.
     * @param sheets The sheets the particles are drawn with.
     * @param bits The sheet of the bits.
     * @param textures The texture store of the render backend.
     */
    Particles(Resources resources, SheetGroup sheets, SpriteSheet bits, TextureStore textures)
    {
        super();

        final RandomSource random = new RandomSource(SEED);
        final ParticleEffectLoader loader = new ParticleEffectLoader(resources);
        for (int i = 0; i < blastEffects.length; i++)
        {
            blastEffects[i] = new ParticleEffect(loader.load(getKey(BLASTS[i])), PLAYS, random, textures, sheets);
            blastEffects[i].setLayer(StageLayers.AIR);
        }
        bank = new ParticleBank(resources, textures);
        for (int i = 0; i < FILES.length; i++)
        {
            bank.add(getKey(FILES[i]), CAPACITIES[i], random, StageLayers.AIR, bits);
        }
        for (int i = 0; i < Crop.BEAN.ordinal(); i++)
        {
            final String crop = Crop.get(i).name().toLowerCase(Locale.ROOT);
            bank.add(getKey("juice-" + crop), JUICE_CAPACITY, random, StageLayers.AIR, bits);
        }
        for (int i = 0; i < JUICE + Crop.BEAN.ordinal(); i++)
        {
            if (i != SPLASH && i != MUZZLE && i != TRAIL && i != DUST)
            {
                bank.get(i).setFloor(this::cross);
            }
        }
    }

    /**
     * Returns the key of a definition file.
     *
     * @param name Its name.
     * @return The key.
     */
    private static ResourceKey getKey(String name)
    {
        return new ResourceKey(FOLDER + name + EXTENSION);
    }

    /**
     * Finds the ground a particle falls on.
     *
     * @param x The horizontal place, in meters.
     * @param fromY The highest height, in meters.
     * @param toY The lowest height, in meters.
     * @return The ground between them, {@link ParticleEmitter#NO_GROUND} for none.
     */
    private double cross(double x, double fromY, double toY)
    {
        double ground = ParticleEmitter.NO_GROUND;
        if (x > 0.0 && x < Tuning.WIDTH && fromY < Tuning.HEIGHT)
        {
            final double floor = match.getFloor(x, fromY);
            if (floor > 0.0 && floor <= fromY && floor >= toY)
            {
                ground = floor;
            }
        }
        return ground;
    }

    /**
     * Shows a match that starts.
     *
     * @param started The match.
     */
    void start(Match started)
    {
        match = started;
        bank.clear();
        for (final ParticleEffect blast : blastEffects)
        {
            blast.clear();
        }
        final Landscape landscape = started.getLandscape();
        bank.get(CLODS).setTint(SOILS[landscape.ordinal()]);
        bank.get(DUST).setTint(DUSTS[landscape.ordinal()]);
        bank.get(LEAVES).setTint(TREES[landscape.ordinal()]);
        bank.get(LEAVES).setPosition(Tuning.WIDTH / 2.0, LEAVES_Y);
        bank.get(LEAVES).start();
    }

    /**
     * Throws particles.
     *
     * @param part What is thrown, {@link #CLODS} for example.
     * @param count How many.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void burst(int part, int count, double x, double y)
    {
        bank.burst(part, count, x, y);
    }

    /**
     * Throws the smoke of a shot.
     *
     * @param count How many puffs.
     * @param x The horizontal place of the mouth of the barrel, in meters.
     * @param y Its vertical place, in meters.
     * @param directionX The horizontal part of the direction of the shot.
     * @param directionY The vertical part of the direction of the shot.
     */
    void shoot(int count, double x, double y, double directionX, double directionY)
    {
        bank.get(MUZZLE).setVelocity(directionX * MUZZLE_SPEED, directionY * MUZZLE_SPEED);
        bank.burst(MUZZLE, count, x, y);
    }

    /**
     * Shows a blast, in the size nearest to its radius.
     *
     * @param radius The radius, in meters.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void blast(double radius, double x, double y)
    {
        int size = 0;
        while (size < RADII.length && radius > RADII[size])
        {
            size++;
        }
        blastEffects[size].play(x, y);
    }

    /**
     * Emits what goes on and moves every particle, after a step of the match.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        final double wind = match.getWind() * WIND;
        for (int i = 0; i < JUICE + Crop.BEAN.ordinal(); i++)
        {
            bank.get(i).setWind(wind, 0.0);
        }
        for (final ParticleEffect blast : blastEffects)
        {
            for (int part = 0; part < 2; part++)
            {
                blast.getEmitter(part).setWind(wind, 0.0);
            }
        }
        final double strength = (double) Math.abs(match.getWind()) / Tuning.WIND_MOST;
        bank.get(LEAVES).setRateScale(CALM + (1.0 - CALM) * strength);
        emitTrails(stepSeconds);
        emitDust(stepSeconds);
        bank.update(stepSeconds);
        for (final ParticleEffect blast : blastEffects)
        {
            blast.update(stepSeconds);
        }
    }

    /**
     * Leaves a trail behind each shot in the air.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void emitTrails(double stepSeconds)
    {
        final double most = bank.get(TRAIL).getDefinition().getRate() * stepSeconds;
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final double x = match.getFlying(i).getX(1.0);
            final double y = match.getFlying(i).getY(1.0);
            if (!match.getFlying(i).isBoring())
            {
                owedTrails[i] = bank.emit(TRAIL, owedTrails[i] + most, x, y);
            }
        }
    }

    /**
     * Raises dust under a cart that drives.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void emitDust(double stepSeconds)
    {
        final Cart cart = match.getCart(match.getPlayer());
        if (cart.isRolling() && cart.isGrounded())
        {
            final double owed = owedDust + bank.get(DUST).getDefinition().getRate() * stepSeconds;
            owedDust = bank.emit(DUST, owed, cart.getX(1.0), cart.getY(1.0));
        }
    }

    /**
     * Draws the particles, in the viewport of the world.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void render(CommandBuffer commands, Lens lens, double alpha)
    {
        bank.render(commands, Lens.PIXELS, -lens.getLeft(), lens.getTop(), alpha);
        for (final ParticleEffect blast : blastEffects)
        {
            blast.render(commands, Lens.PIXELS, -lens.getLeft(), lens.getTop(), alpha);
        }
    }

    /**
     * Returns an emitter, for the tests.
     *
     * @param part What it throws, {@link #CLODS} for example.
     * @return The emitter.
     */
    ParticleEmitter get(int part)
    {
        return bank.get(part);
    }

    /**
     * Returns a blast, for the tests.
     *
     * @param size Its size, {@code 0} for the smallest.
     * @return The effect.
     */
    ParticleEffect getBlast(int size)
    {
        return blastEffects[size];
    }

    /**
     * Releases the particles.
     */
    void close()
    {
        for (final ParticleEffect blast : blastEffects)
        {
            blast.close();
        }
        bank.close();
    }
}
