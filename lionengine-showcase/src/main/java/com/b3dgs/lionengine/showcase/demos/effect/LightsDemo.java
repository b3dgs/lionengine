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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A dark room of crates, a lamp the player carries and colored lights that turn, every one stopped by the crates.
 *
 * @since 11.0.0
 */
public final class LightsDemo implements Demo
{
    /** Kinds of shadows: soft, sharp, none. */
    static final int SHADOW_KINDS = 3;
    /** Most lights that turn. */
    static final int MOST = 6;

    /** Names of the kinds of shadows. */
    private static final String[] NAMES =
    {
        "soft", "sharp", "none"
    };
    /** Centers of the crates, in pixels. */
    private static final int[][] CRATES =
    {
        {112, 96}, {112, 232}, {216, 164}, {320, 84}, {320, 250}, {424, 164}, {528, 96}, {528, 232}
    };
    /** Colors of the lights that turn. */
    private static final int[] COLORS =
    {
        0xFF5040, 0x40A0FF, 0x50FF70, 0xFFC040, 0xC060FF, 0x40FFE0
    };
    /** Light of the room. */
    private static final int AMBIENT = 0x141828;
    /** Color of the lamp. */
    private static final int LAMP = 0xFFF0D0;
    /** Radius of the lamp, in pixels. */
    private static final float LAMP_RADIUS = 230.0F;
    /** Radius of a light that turns, in pixels. */
    private static final float RADIUS = 170.0F;
    /** Size of a lamp for a soft border, in pixels. */
    private static final float SOFT = 14.0F;
    /** Speed of the lamp, in pixels per second. */
    private static final double SPEED = 190.0;
    /** Speed of the lights that turn, in radians per second. */
    private static final double TURN = 0.6;
    /** Width of their path, in pixels. */
    private static final double PATH_X = 262.0;
    /** Height of their path, in pixels. */
    private static final double PATH_Y = 104.0;
    /** Middle of the room, in pixels. */
    private static final double MIDDLE_Y = 167.0;
    /** Layer of the crates. */
    private static final int LAYER_CRATE = 1;
    /** Layer lit. */
    private static final int LAYER_LIT = 2;
    /** Layer of the bulbs, over the darkness. */
    private static final int LAYER_BULB = 3;
    /** Half the side of the lamp, in pixels. */
    private static final double MARGIN = 12.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The floor. */
    private final Image floor;
    /** The crate. */
    private final Image crate;
    /** The bulb. */
    private final Image bulb;
    /** The shape of a crate, around its center. */
    private final Occluder shape;
    /** Place of the lamp, in pixels. */
    private double x = DemoKit.WIDTH / 2.0;
    /** Place of the lamp, in pixels. */
    private double y = MIDDLE_Y;
    /** Angle of the lights that turn, in radians. */
    private double angle;
    /** The kind of shadows. */
    private int shadows;
    /** Number of lights that turn. */
    private int count = 2;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public LightsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        floor = kit.loadImage("lights-floor");
        crate = kit.loadImage("lights-crate");
        bulb = kit.loadImage("lights-bulb");
        final double side = crate.getWidth();
        shape = Occluder.rectangle(-side / 2.0, -side / 2.0, side, side);
    }

    /**
     * Returns the number of lights.
     *
     * @return The number, the lamp included.
     */
    int getLights()
    {
        return count + 1;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            shadows = (shadows + 1) % SHADOW_KINDS;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            count = (count + 1) % (MOST + 1);
        }
        if (controls.isPointing())
        {
            x = controls.getPointerX();
            y = controls.getPointerY();
        }
        x = Math.clamp(x + controls.getMoveX() * SPEED * seconds, MARGIN, DemoKit.WIDTH - MARGIN);
        y = Math.clamp(y - controls.getMoveY() * SPEED * seconds, DemoKit.TOP + MARGIN, DemoKit.BOTTOM - MARGIN);
        angle = (angle + TURN * seconds) % Math.TAU;
        final Report report = kit.getReport();
        report.set(0, "lights", getLights());
        report.set(1, "shadows", NAMES[shadows]);
    }

    /**
     * Adds a light and its bulb.
     *
     * @param commands The commands.
     * @param lightX The place, in pixels.
     * @param lightY The place, in pixels.
     * @param radius The radius, in pixels.
     * @param color The color.
     */
    private void renderLight(CommandBuffer commands, double lightX, double lightY, float radius, int color)
    {
        commands.light((float) lightX, (float) lightY, radius, color, 1.0F)
                .lightSize(shadows == 0 ? SOFT : 0.0F)
                .lightShadows(shadows != 2);
    }

    /**
     * Draws the bulb of a light.
     *
     * @param commands The commands.
     * @param lightX The place, in pixels.
     * @param lightY The place, in pixels.
     * @param color The color.
     */
    private void renderBulb(CommandBuffer commands, double lightX, double lightY, int color)
    {
        bulb.draw(commands)
            .position((float) (lightX - bulb.getWidth() / 2.0), (float) (lightY - bulb.getHeight() / 2.0))
            .tint(DemoKit.OPAQUE | color)
            .layer(LAYER_BULB);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        floor.draw(commands);
        final double half = crate.getWidth() / 2.0;
        for (final int[] place : CRATES)
        {
            crate.draw(commands).position((float) (place[0] - half), (float) (place[1] - half)).layer(LAYER_CRATE);
        }
        commands.lighting(LAYER_LIT, AMBIENT);
        renderLight(commands, x, y, LAMP_RADIUS, LAMP);
        renderBulb(commands, x, y, LAMP);
        for (int i = 0; i < count; i++)
        {
            final double turn = angle + Math.TAU * i / count;
            final double lightX = DemoKit.WIDTH / 2.0 + PATH_X * Turn.cos(turn);
            final double lightY = MIDDLE_Y + PATH_Y * Turn.sin(turn);
            renderLight(commands, lightX, lightY, RADIUS, COLORS[i]);
            renderBulb(commands, lightX, lightY, COLORS[i]);
        }
        for (final int[] place : CRATES)
        {
            commands.occluder(shape, (float) place[0], (float) place[1]);
        }
    }
}
