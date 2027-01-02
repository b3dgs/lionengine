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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A flat wall of bricks and studs whose normal map gives the light its relief.
 *
 * @since 11.0.0
 */
public final class ReliefDemo implements Demo
{
    /** Heights of the light, in pixels. */
    private static final int[] HEIGHTS =
    {
        40, 90, 15
    };
    /** Light of the room. */
    private static final int AMBIENT = 0x202434;
    /** Color of the light. */
    private static final int COLOR = 0xFFE8C0;
    /** Radius of the light, in pixels. */
    private static final float RADIUS = 260.0F;
    /** Intensity of the light. */
    private static final float INTENSITY = 1.5F;
    /** Speed of the light, in pixels per second. */
    private static final double SPEED = 240.0;
    /** Speed of the light alone, in radians per second. */
    private static final double TURN = 0.9;
    /** Path of the light alone, in pixels. */
    private static final double PATH = 200.0;
    /** Seconds without a move of the player before the light moves alone. */
    private static final double WAIT = 3.0;
    /** Middle of the wall, in pixels. */
    private static final double MIDDLE_Y = 167.0;
    /** Layer of the bulb. */
    private static final int LAYER_BULB = 2;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The wall. */
    private final Sprite wall;
    /** The normal map. */
    private final Image normals;
    /** The bulb. */
    private final Image bulb;
    /** Place of the light, in pixels. */
    private double x = DemoKit.WIDTH / 2.0;
    /** Place of the light, in pixels. */
    private double y = MIDDLE_Y;
    /** Angle of the light alone, in radians. */
    private double angle;
    /** Seconds since the last move of the player. */
    private double idle = WAIT;
    /** The height of the light. */
    private int height;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public ReliefDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        wall = new Sprite(kit.loadImage("relief-wall"));
        normals = kit.loadImage("relief-wall-normals");
        bulb = kit.loadImage("lights-bulb");
        wall.setNormalMap(normals);
    }

    /**
     * Returns whether the wall has its relief.
     *
     * @return {@code true} with the normal map.
     */
    boolean isRaised()
    {
        return wall.getNormalMap() != null;
    }

    /**
     * Moves the light where the player asks.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    private void move(DemoControls controls, double seconds)
    {
        final boolean asked = controls.isPointing() || controls.isMoving();
        idle = asked ? 0.0 : idle + seconds;
        if (controls.isPointing())
        {
            x = controls.getPointerX();
            y = controls.getPointerY();
        }
        if (idle >= WAIT)
        {
            angle = (angle + TURN * seconds) % Math.TAU;
            x += (DemoKit.WIDTH / 2.0 + PATH * Turn.sin(angle) - x) * seconds;
            y += (MIDDLE_Y + PATH / 2.0 * Turn.sin(2.0 * angle) - y) * seconds;
        }
        x = Math.clamp(x + controls.getMoveX() * SPEED * seconds, 0.0, DemoKit.WIDTH);
        y = Math.clamp(y - controls.getMoveY() * SPEED * seconds, DemoKit.TOP, DemoKit.BOTTOM);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            wall.setNormalMap(isRaised() ? null : normals);
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            height = (height + 1) % HEIGHTS.length;
        }
        move(controls, seconds);
        final Report report = kit.getReport();
        report.set(0, "relief", isRaised() ? "on" : "off");
        report.set(1, "height", HEIGHTS[height]);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        wall.render(commands, DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
        commands.lighting(1, AMBIENT);
        commands.light((float) x, (float) y, RADIUS, COLOR, INTENSITY).lightHeight((float) HEIGHTS[height]);
        bulb.draw(commands)
            .position((float) (x - bulb.getWidth() / 2.0), (float) (y - bulb.getHeight() / 2.0))
            .tint(DemoKit.OPAQUE | COLOR)
            .layer(LAYER_BULB);
    }
}
