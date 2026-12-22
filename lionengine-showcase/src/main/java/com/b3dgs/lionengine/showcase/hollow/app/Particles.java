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
package com.b3dgs.lionengine.showcase.hollow.app;

import java.util.Arrays;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Splashes;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The particles of the hollow: the blood of a blow, the bone shards of a struck skeleton and the splinters of a broken
 * barrel, thrown where the rules tell a {@link Splashes splash}; the smoke and the glowing embers above the fires near
 * the soldier; the splashes of the rain on the ground the camera shows; and the dust under the feet of the soldier, in
 * proportion to the distance it walks (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * Each kind is an emitter of its own, built from its definition file of the folder {@code particles}: a fixed pool
 * drawn from random sources that serve only the particles, so they never change the hunt. A kind thrown at a rate
 * carries its fraction of a particle from a step to the next, each fire its own, so that the rate holds whatever the
 * step. They are advanced with the update steps: a pause stops them. Every emitter draws the white pixel of
 * {@link Assets#getSpeck()}, packed with the other images of the game, so the particles draw from the same texture as
 * the sprites (ADR-0228). Runtime thread only.
 * </p>
 */
final class Particles
{
    /** The cell every particle draws: the top left pixel of the white image, the sheet of {@link Assets#getSpeck()}. */
    static final SheetGrid SPECK = new SheetGrid(1, 1, 1, 1, 0, 0);
    /** Kind of particles: the smoke; the first kinds are those of {@link Splashes}. */
    static final int SMOKE = Splashes.KINDS;
    /** Kind of particles: the embers. */
    static final int EMBERS = SMOKE + 1;
    /** Kind of particles: the splashes of the rain. */
    static final int RAIN = EMBERS + 1;
    /** Kind of particles: the dust. */
    static final int DUST = RAIN + 1;

    /** Name of the definition file of each kind, in the folder of the particles. */
    private static final String[] FILES =
    {
        "blood", "bones", "wood", "smoke", "embers", "rain", "dust"
    };
    /** Particles of each kind alive at once at most. */
    private static final int[] CAPACITIES =
    {
        128, 128, 128, 192, 96, 160, 96
    };
    /** Particles thrown by a splash, by kind of splash. */
    private static final int[] PER_SPLASH =
    {
        14, 10, 12
    };
    /** Farthest a fire is from the soldier and still smokes, in meters: a little more than the frame. */
    private static final double REACH = 16.0;
    /** Puffs of smoke of a fire per second. */
    private static final double SMOKE_RATE = 5.0;
    /** Embers of a fire per second. */
    private static final double EMBER_RATE = 3.0;
    /** Height of the flames above the foot of a fire, in meters. */
    private static final double FLAMES = 1.1;
    /** Props followed at most: the fires of a level are few. */
    private static final int PROPS = 512;
    /** Splashes of the rain per second under the heaviest one. */
    private static final double RAIN_RATE = 70.0;
    /** Puffs of dust per meter walked. */
    private static final double DUST_PER_METER = 3.0;
    /** Seed of the blood, the bone shards and the splinters. */
    private static final long SPLASH_SEED = 0x6071L;
    /** Seed of the smoke and the embers. */
    private static final long FIRE_SEED = 0xF1AEL;
    /** Seed of the splashes of the rain. */
    private static final long RAIN_SEED = 0x2A1AL;
    /** Seed of the dust. */
    private static final long DUST_SEED = 0xD057L;

    /**
     * Emits the whole particles of a count owed.
     *
     * @param emitter The emitter.
     * @param owed The particles owed, whole and fraction.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return The fraction left, owed to the next step.
     */
    private static double emit(ParticleEmitter emitter, double owed, double x, double y)
    {
        final int whole = (int) owed;
        if (whole > 0)
        {
            emitter.setPosition(x, y);
            emitter.burst(whole);
        }
        return owed - whole;
    }

    /** The emitter of each kind of particles, in the order they are drawn. */
    private final ParticleEmitter[] emitters;
    /** Fraction of a puff of smoke carried by each prop. */
    private final double[] smokeCarry = new double[PROPS];
    /** Fraction of an ember carried by each prop. */
    private final double[] emberCarry = new double[PROPS];
    /** Fraction of a splash of the rain carried. */
    private double rainCarry;
    /** Fraction of a puff of dust carried. */
    private double dustCarry;

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     */
    Particles(Resources resources, SpriteSheet speck)
    {
        final RandomSource splashes = new RandomSource(SPLASH_SEED);
        final RandomSource fires = new RandomSource(FIRE_SEED);
        final RandomSource[] sources =
        {
            splashes, splashes, splashes, fires, fires, new RandomSource(RAIN_SEED), new RandomSource(DUST_SEED)
        };
        final ParticleLoader loader = new ParticleLoader(resources);
        emitters = new ParticleEmitter[FILES.length];
        for (int i = 0; i < emitters.length; i++)
        {
            final ResourceKey file = new ResourceKey("particles/" + FILES[i] + ".json");
            emitters[i] = new ParticleEmitter(loader.load(file), CAPACITIES[i], sources[i], speck);
            emitters[i].setLayer(View.EFFECT_LAYER);
        }
        emitters[DUST].setLayer(View.THING_LAYER);
    }

    /**
     * Removes every particle, before a hunt.
     */
    void reset()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
        Arrays.fill(smokeCarry, 0.0);
        Arrays.fill(emberCarry, 0.0);
        rainCarry = 0.0;
        dustCarry = 0.0;
    }

    /**
     * Throws the particles of a step, then advances every particle by the step.
     *
     * @param stage The rules, after their step.
     * @param rain The rain, from {@code 0} to {@code 1}.
     * @param cameraX The horizontal place the camera looks at, in meters.
     * @param cameraY The vertical place the camera looks at, in meters.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double rain, double cameraX, double cameraY, double seconds)
    {
        splash(stage.getSplashes());
        final Realm realm = stage.getRealm();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        smoke(realm.getField(), soldier.getX(), soldier.getY(), seconds);
        rainCarry = emit(emitters[RAIN], rainCarry + rain * RAIN_RATE * seconds, cameraX, cameraY);
        final double walked = Math.hypot(soldier.getX() - soldier.getPreviousX(),
                                         soldier.getY() - soldier.getPreviousY());
        dustCarry = emit(emitters[DUST],
                         dustCarry + walked * DUST_PER_METER,
                         soldier.getX(),
                         soldier.getY() - Tuning.BODY_HEIGHT / 2.0);
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
    }

    /**
     * Throws the blood, the bone shards and the splinters of a step.
     *
     * @param splashes The splashes of the step.
     */
    private void splash(Splashes splashes)
    {
        for (int i = 0; i < splashes.getCount(); i++)
        {
            final int kind = splashes.getType(i);
            emitters[kind].setPosition(splashes.getX(i), splashes.getY(i));
            emitters[kind].burst(PER_SPLASH[kind]);
        }
    }

    /**
     * Lets the fires near a place smoke.
     *
     * @param field The ground of the hunt.
     * @param x The horizontal place the fires are near, in meters: the soldier.
     * @param y The vertical place the fires are near, in meters.
     * @param seconds The time of the step, in seconds.
     */
    private void smoke(Field field, double x, double y, double seconds)
    {
        final int props = Math.min(field.getCount(), PROPS);
        for (int i = 0; i < props; i++)
        {
            if (field.getKind(i) == PropKind.FIRE && Math.hypot(field.getX(i) - x, field.getY(i) - y) <= REACH)
            {
                final double top = field.getY(i) - Field.FOOT + FLAMES;
                smokeCarry[i] = emit(emitters[SMOKE], smokeCarry[i] + SMOKE_RATE * seconds, field.getX(i), top);
                emberCarry[i] = emit(emitters[EMBERS], emberCarry[i] + EMBER_RATE * seconds, field.getX(i), top);
            }
        }
    }

    /**
     * Adds every particle to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param scale The pixels per meter of the frame.
     * @param offsetX The horizontal pixel of the world origin.
     * @param offsetY The vertical pixel of the world origin, from the top of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double alpha)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, scale, offsetX, offsetY, alpha);
        }
    }

    /**
     * Returns the number of particles of a kind alive, for the tests.
     *
     * @param kind The kind: one of {@link Splashes}, {@link #SMOKE}, {@link #EMBERS}, {@link #RAIN} or {@link #DUST}.
     * @return The particles alive.
     */
    int getCount(int kind)
    {
        return emitters[kind].getCount();
    }

    /**
     * Releases every emitter; the white pixel belongs to the sheets of the game.
     */
    void release()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.close();
        }
    }
}
