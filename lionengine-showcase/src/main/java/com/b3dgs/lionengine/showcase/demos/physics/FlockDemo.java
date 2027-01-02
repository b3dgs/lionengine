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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A school of fish that follows a food or flees a danger.
 *
 * @since 11.0.0
 */
public final class FlockDemo implements Demo
{
    /** Pixels of a meter. */
    private static final double SCALE = 16.0;
    /** Color of the food. */
    private static final int FOOD = 0xFFF4E28C;
    /** Color of the danger. */
    private static final int DANGER = 0xFFE03030;
    /** Radius of the hand, in pixels. */
    private static final float RADIUS = 5.0F;
    /** Speed of the hand alone, in radians per second. */
    private static final double TURN = 0.45;
    /** Turns down of the hand alone. */
    private static final double DOWN = 2.7;
    /** Part of the view the hand alone crosses. */
    private static final double REACH = 0.4;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The fish. */
    private final School school = new School();
    /** The sea. */
    private final Image sea;
    /** The image of a rock. */
    private final Image rock;
    /** The image of a fish. */
    private final Image fish;
    /** The hand. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** Time of the hand alone, in seconds. */
    private double alone;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public FlockDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        sea = kit.loadImage("flock-sea");
        rock = kit.loadImage("flock-rock");
        fish = kit.loadImage("flock-fish");
    }

    /**
     * Returns the fish.
     *
     * @return The fish.
     */
    School getSchool()
    {
        return school;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            school.getSwim().changeHand();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            school.getSwim().changeGroup();
        }
        hand.update(controls, seconds);
        if (hand.isIdle())
        {
            alone += seconds;
            hand.place(DemoKit.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(TURN * alone)),
                       DemoKit.HEIGHT * (1.0 / 2.0 + REACH * Turn.sin(DOWN * TURN * alone)));
        }
        school.getSwim().setHand(hand.getX() / SCALE, (DemoKit.BOTTOM - hand.getY()) / SCALE);
        school.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "fish", School.COUNT);
        report.set(1, "hand", school.getSwim().isFeared() ? "danger" : "food");
        report.set(2, "group", school.getSwim().isGrouped() ? "yes" : "no");
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        sea.draw(commands);
        for (int i = 0; i < School.getRocks(); i++)
        {
            rock.draw(commands)
                .position((float) (School.getRockX(i) * SCALE - rock.getWidth() / 2.0),
                          (float) (DemoKit.BOTTOM - School.getRockY(i) * SCALE - rock.getHeight() / 2.0))
                .layer(1);
        }
        for (int i = 0; i < School.COUNT; i++)
        {
            final Transformable place = school.getPlace(i);
            final Movable speed = school.getSpeed(i);
            final double angle = Math.toDegrees(Math.atan2(speed.getVelocityY(), speed.getVelocityX()));
            fish.draw(commands)
                .pivot((float) (fish.getWidth() / 2.0), (float) (fish.getHeight() / 2.0))
                .position((float) (place.getX(alpha) * SCALE), (float) (DemoKit.BOTTOM - place.getY(alpha) * SCALE))
                .rotation((float) angle)
                .scale(1.0F, speed.getVelocityX() < 0.0 ? -1.0F : 1.0F)
                .layer(2);
        }
        kit.getShapes().layer(2 + 1).color(school.getSwim().isFeared() ? DANGER : FOOD);
        kit.getShapes().fillCircle(commands, (float) hand.getX(), (float) hand.getY(), RADIUS);
    }
}
