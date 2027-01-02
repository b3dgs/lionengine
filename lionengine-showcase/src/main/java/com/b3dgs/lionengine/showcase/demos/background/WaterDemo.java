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
package com.b3dgs.lionengine.showcase.demos.background;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.scenery.LineScroll;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A bay whose lower half is the upper one, mirrored and shaken line by line, with a boat drawn once.
 *
 * @since 11.0.0
 */
public final class WaterDemo implements Demo
{
    /** Effects shown: the mirror, the mirror and its waves, the heat over the whole frame. */
    static final int EFFECTS = 3;
    /** Line of the water. */
    static final int SURFACE = 190;

    /** Names of the effects. */
    private static final String[] NAMES =
    {
        "waves", "mirror", "heat"
    };
    /** Strength of the waves, in pixels. */
    private static final double[] STRENGTHS =
    {
        3.0, 7.0, 14.0
    };
    /** Layer of the boat. */
    private static final int LAYER_BOAT = 1;
    /** Layer moved by the lines. */
    private static final int LAYER_LINES = 2;
    /** Layer of the color of the water. */
    private static final int LAYER_TINT = 3;
    /** Color of the water over the mirror. */
    private static final int TINT = 0x60103070;
    /** Length of a wave, in lines. */
    private static final double WAVELENGTH = 24.0;
    /** Length of a wave of heat, in lines. */
    private static final double HEAT_WAVELENGTH = 60.0;
    /** Speed of the waves, in radians per second. */
    private static final double SPEED = 4.0;
    /** Speed of the boat, in pixels per second. */
    private static final double BOAT_SPEED = 30.0;
    /** Speed the player adds to the boat, in pixels per second. */
    private static final double BOAT_STEER = 160.0;
    /** How far the boat goes up and down, in pixels. */
    private static final double BOB = 2.0;
    /** Rows of the boat under the water. */
    private static final int DRAUGHT = 4;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The bay. */
    private final Image bay;
    /** The boat. */
    private final Image boat;
    /** The lines. */
    private final LineScroll lines = new LineScroll(DemoKit.HEIGHT);
    /** Phase of the waves, in radians. */
    private double phase;
    /** Left edge of the boat, in pixels. */
    private double boatX = DemoKit.WIDTH / 2.0;
    /** Left edge of the boat at the step before, in pixels. */
    private double lastX = boatX;
    /** The effect. */
    private int effect;
    /** The strength. */
    private int strength;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public WaterDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        bay = kit.loadImage("water-bay");
        boat = kit.loadImage("water-boat");
    }

    /**
     * Returns the lines of the last frame.
     *
     * @return The lines.
     */
    LineScroll getLines()
    {
        return lines;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            effect = (effect + 1) % EFFECTS;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            strength = (strength + 1) % STRENGTHS.length;
        }
        phase = (phase + SPEED * seconds) % Math.TAU;
        lastX = boatX;
        boatX += (BOAT_SPEED + controls.getSteerX() * BOAT_STEER) * seconds;
        final int span = DemoKit.WIDTH + boat.getWidth();
        if (boatX > DemoKit.WIDTH)
        {
            boatX -= span;
            lastX -= span;
        }
        else if (boatX < -boat.getWidth())
        {
            boatX += span;
            lastX += span;
        }
        final Report report = kit.getReport();
        report.set(0, "effect", NAMES[effect]);
        report.set(1, "strength", Math.round(STRENGTHS[strength]));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        final double amplitude = STRENGTHS[strength];
        bay.draw(commands);
        boat.draw(commands)
            .position((float) (lastX + (boatX - lastX) * alpha),
                      (float) (SURFACE + DRAUGHT - boat.getHeight() + BOB * Turn.sin(phase)))
            .layer(LAYER_BOAT);

        lines.clear();
        lines.mirror(SURFACE, DemoKit.HEIGHT, SURFACE);
        if (effect == 0)
        {
            lines.wave(SURFACE, DemoKit.HEIGHT, amplitude, WAVELENGTH, phase, 2);
        }
        else if (effect == 2)
        {
            lines.wave(0, DemoKit.HEIGHT, amplitude, HEAT_WAVELENGTH, phase, 1);
        }
        lines.render(commands, LAYER_LINES);
        kit.fill(commands, LAYER_TINT, TINT, 0.0, SURFACE, DemoKit.WIDTH, (double) DemoKit.HEIGHT - SURFACE);
    }
}
