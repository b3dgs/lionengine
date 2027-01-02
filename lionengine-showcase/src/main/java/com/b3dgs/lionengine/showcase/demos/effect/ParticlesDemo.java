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
package com.b3dgs.lionengine.showcase.demos.effect;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * Emitters described by data files: a fountain that bounces, a fire, smoke, sparks.
 *
 * @since 11.0.0
 */
public final class ParticlesDemo implements Demo
{
    /** Particles of a burst. */
    static final int BURST = 400;

    /** Names of the files of the emitters, also their words. */
    private static final String[] NAMES =
    {
        "fountain", "fire", "smoke", "sparks"
    };
    /** Most particles of an emitter. */
    private static final int CAPACITY = 2400;
    /** First value of the random numbers. */
    private static final long SEED = 642L;
    /** Side of the picture of a particle, in pixels. */
    private static final int DOT = 16;
    /** Pixels for a meter. */
    private static final double SCALE = 32.0;
    /** Line of the ground, in pixels. */
    private static final double GROUND = 300.0;
    /** Speed of the emitter, in meters per second. */
    private static final double SPEED = 9.0;
    /** Width of the view, in meters. */
    private static final double WIDTH = DemoKit.WIDTH / SCALE;
    /** Height over the ground, in meters. */
    private static final double HEIGHT = (GROUND - DemoKit.TOP) / SCALE;
    /** Color of the air. */
    private static final int AIR = 0xFF10142A;
    /** Color of the ground. */
    private static final int EARTH = 0xFF2A3358;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The emitters. */
    private final ParticleEmitter[] emitters = new ParticleEmitter[NAMES.length];
    /** The emitter. */
    private int kind;
    /** Place of the emitter, in meters. */
    private double x = WIDTH / 2.0;
    /** Place of the emitter over the ground, in meters. */
    private double y = 1.0;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ParticlesDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final ParticleLoader loader = new ParticleLoader(kit.getResources());
        final RandomSource random = new RandomSource(SEED);
        for (int i = 0; i < NAMES.length; i++)
        {
            emitters[i] = new ParticleEmitter(loader.load(new ResourceKey("particles/" + NAMES[i] + ".json")),
                                              CAPACITY,
                                              random,
                                              kit.loadSheet("particles-dot", DOT, DOT));
            emitters[i].setGround(0.0);
            emitters[i].setLayer(1);
            kit.own(emitters[i]::close);
        }
        emitters[0].start();
    }

    /**
     * Returns the number of particles alive.
     *
     * @return The number.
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

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            emitters[kind].stop();
            kind = (kind + 1) % NAMES.length;
            emitters[kind].start();
        }
        if (controls.isPointing())
        {
            x = controls.getPointerX() / SCALE;
            y = (GROUND - controls.getPointerY()) / SCALE;
        }
        x = Math.clamp(x + controls.getMoveX() * SPEED * seconds, 0.0, WIDTH);
        y = Math.clamp(y + controls.getMoveY() * SPEED * seconds, 0.0, HEIGHT);
        emitters[kind].setPosition(x, y);
        if (controls.wasPressed(DemoControls.SECOND))
        {
            emitters[kind].burst(BURST);
        }
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(seconds);
        }
        final Report report = kit.getReport();
        report.set(0, "particles", getCount());
        report.set(1, "effect", NAMES[kind]);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, AIR, 0.0, 0.0, DemoKit.WIDTH, GROUND);
        kit.fill(commands, 0, EARTH, 0.0, GROUND, DemoKit.WIDTH, DemoKit.HEIGHT - GROUND);
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.render(commands, SCALE, 0.0, GROUND, alpha);
        }
    }
}
