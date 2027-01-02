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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * Bodies with a mass that fall, roll, pile up and fall asleep.
 *
 * @since 11.0.0
 */
public final class BodiesDemo implements Demo
{
    /** Color of the background. */
    private static final int BACK = 0xFF283450;
    /** Color of the mark. */
    private static final int MARK = 0xFFFFFFFF;
    /** Half of the size of the mark, in pixels. */
    private static final float SIZE = 5.0F;
    /** Seconds between two bodies. */
    private static final double DELAY = 0.35;
    /** Speed of the place where the bodies fall alone, in radians per second. */
    private static final double TURN = 0.9;
    /** Part of the view it crosses. */
    private static final double REACH = 0.38;
    /** Seconds before the blast of the demo alone. */
    private static final double PERIOD = 40.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The bodies. */
    private final Pile pile = new Pile();
    /** The place where the bodies fall. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** Seconds before the next body. */
    private double wait;
    /** Time of the demo alone, in seconds. */
    private double alone;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public BodiesDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
    }

    /**
     * Returns the bodies.
     *
     * @return The bodies.
     */
    Pile getPile()
    {
        return pile;
    }

    /**
     * Throws the bodies away from the mark.
     */
    private void blast()
    {
        pile.blast(hand.getX() / RigidScene.SCALE, (DemoKit.BOTTOM - hand.getY()) / RigidScene.SCALE);
    }

    /**
     * Plays alone: a new body now and then until all fell, then a blast.
     *
     * @param seconds The time of the step, in seconds.
     */
    private void play(double seconds)
    {
        alone += seconds;
        hand.place(DemoKit.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(TURN * alone)), DemoKit.HEIGHT / 2.0);
        if (pile.getCount() < Pile.COUNT)
        {
            drop(seconds);
        }
        if (alone >= PERIOD)
        {
            alone = 0.0;
            blast();
        }
    }

    /**
     * Drops a body when it is time.
     *
     * @param seconds The time of the step, in seconds.
     */
    private void drop(double seconds)
    {
        wait -= seconds;
        if (wait <= 0.0)
        {
            wait = DELAY;
            pile.drop(hand.getX() / RigidScene.SCALE);
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        hand.update(controls, seconds);
        if (controls.wasPressed(DemoControls.FIRST))
        {
            hand.hold();
            pile.drop(hand.getX() / RigidScene.SCALE);
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            hand.hold();
            blast();
        }
        if (hand.isIdle())
        {
            play(seconds);
        }
        else if (controls.isPointing())
        {
            drop(seconds);
        }
        pile.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "bodies", pile.getCount());
        report.set(1, "sleeping", pile.getSleeping());
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        pile.render(commands, kit.getShapes(), alpha);
        final double x = hand.getX();
        final double y = hand.getY();
        kit.getShapes().layer(2).color(MARK);
        kit.getShapes().line(commands, (float) (x - SIZE), (float) y, (float) (x + SIZE), (float) y);
        kit.getShapes().line(commands, (float) x, (float) (y - SIZE), (float) x, (float) (y + SIZE));
    }
}
