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

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DistanceJoint;
import com.b3dgs.lionengine.dynamics.Joint;
import com.b3dgs.lionengine.dynamics.RevoluteJoint;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * A rope bridge, a ball on a chain, a weight on a spring and a wheel with a motor.
 *
 * @since 11.0.0
 */
final class Workshop extends RigidScene
{
    /** Number of weights. */
    private static final int WEIGHT_COUNT = 8;
    /** Color of the walls. */
    private static final int STONE = 0xFF4A5470;
    /** Color of the planks. */
    private static final int WOOD = 0xFFC08A4C;
    /** Color of the iron. */
    private static final int IRON = 0xFF98A4B8;
    /** Color of the weights. */
    private static final int WEIGHT = 0xFFE0503C;
    /** Color of the wheel. */
    private static final int WHEEL = 0xFF58B060;
    /** Color of the small balls. */
    private static final int BALL = 0xFFF0C040;
    /** Color of the spring. */
    private static final int SPRING = 0xFFFFFFFF;

    /** Number of planks. */
    private static final int PLANKS = 12;
    /** Half of the width of a plank, in meters. */
    private static final double PLANK = 0.25;
    /** Half of its thickness, in meters. */
    private static final double THIN = 0.07;
    /** Distance between two hinges of the bridge at first, in meters. */
    private static final double RUN = 0.45;
    /** Fall between two hinges at first, in meters. */
    private static final double DROP = Math.sqrt(4.0 * PLANK * PLANK - RUN * RUN);
    /** Left end of the bridge, in meters. */
    private static final double BANK = 1.6;
    /** Height of the banks, in meters. */
    private static final double DECK = 4.2;
    /** Place of the weights, in meters. */
    private static final double MIDDLE = BANK + PLANKS * RUN / 2.0;
    /** Width of a bank, in meters. */
    private static final double BANK_HALF = 0.8;

    /** Height of the beam, in meters. */
    private static final double BEAM = 8.6;
    /** Place of the chain, in meters. */
    private static final double CHAIN = 10.4;
    /** Number of links. */
    private static final int LINKS = 9;
    /** Radius of the heavy ball, in meters. */
    private static final double HEAVY_RADIUS = 0.55;
    /** First speed of the heavy ball, in meters per second. */
    private static final double SWING = 7.0;

    /** Place of the spring, in meters. */
    private static final double COIL = 13.2;
    /** Length of the spring, in meters. */
    private static final double LENGTH = 3.2;
    /** Beats of the spring, in hertz. */
    private static final double BEATS = 0.8;
    /** Part of the swing lost. */
    private static final double DAMPING = 0.04;
    /** Turns of the spring. */
    private static final int COILS = 12;
    /** Half of the width of the spring, in meters. */
    private static final double COIL_HALF = 0.18;

    /** Place of the wheel, in meters. */
    private static final double HUB = 17.2;
    /** Height of the wheel, in meters. */
    private static final double HUB_Y = 2.3;
    /** Half of the size of the wheel, in meters. */
    private static final double ARM = 1.6;
    /** Speed of the wheel, in degrees per second. */
    private static final double SPEED = 110.0;
    /** Strength of the motor, in newton meters. */
    private static final double TORQUE = 400.0;
    /** Half of the width of the pit, in meters. */
    private static final double PIT = 2.1;
    /** Half of the height of the walls of the pit, in meters. */
    private static final double PIT_HEIGHT = 2.2;
    /** Number of small balls. */
    private static final int BALLS = 14;
    /** Radius of a small ball, in meters. */
    private static final double SMALL = 0.22;
    /** Place of what waits, in meters. */
    private static final double AWAY = -60.0;
    /** Push of the wind, in meters per second for each second. */
    private static final double WIND = 9.0;

    /** The weights. */
    private final long[] weights = new long[WEIGHT_COUNT];
    /** The heavy ball. */
    private final long heavy;
    /** The weight of the spring. */
    private final long hung;
    /** The hinge in the middle of the bridge. */
    private final Joint hinge;
    /** Number of joints. */
    private int joints;
    /** Number of weights dropped. */
    private int dropped;

    /**
     * Creates the machines.
     */
    Workshop()
    {
        super();

        final long ground = addBox(BodyType.STATIC, WIDTH / 2.0, 0.0, WIDTH, PLANK, STONE);
        final long beam = addBox(BodyType.STATIC, (CHAIN + COIL) / 2.0, BEAM, 2.0 * 2.0 - 1.0, 2.0 * THIN, STONE);
        hinge = createBridge();
        heavy = createChain(beam);
        hung = addBox(BodyType.DYNAMIC, COIL, BEAM - LENGTH - 1.0, HEAVY_RADIUS, HEAVY_RADIUS, WEIGHT);
        final DistanceJoint spring =
            getDynamics().createDistanceJoint(beam, hung, COIL, BEAM, COIL, BEAM - LENGTH - 1.0);
        spring.setLength(LENGTH);
        spring.setSpring(BEATS, DAMPING);
        createWheel(ground);
        joints += 2;
        for (int i = 0; i < WEIGHT_COUNT; i++)
        {
            weights[i] = addBox(BodyType.STATIC, AWAY - 2.0 * i, 0.0, PLANK + THIN, PLANK + THIN, WEIGHT);
        }
    }

    /**
     * Adds a box.
     *
     * @param type How it moves.
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     * @param halfWidth Half of the width, in meters.
     * @param halfHeight Half of the height, in meters.
     * @param color The color.
     * @return The object.
     */
    private long addBox(BodyType type, double x, double y, double halfWidth, double halfHeight, int color)
    {
        return addShape(type, x, y, new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0), color);
    }

    /**
     * Creates the bridge, its planks hanging from both ends.
     *
     * @return The hinge in the middle.
     */
    private Joint createBridge()
    {
        final double top = DECK / 2.0;
        final double end = BANK + PLANKS * RUN;
        long last = addBox(BodyType.STATIC, BANK - BANK_HALF, top, BANK_HALF, top, STONE);
        final long right = addBox(BodyType.STATIC, end + BANK_HALF, top, BANK_HALF, top, STONE);
        final double slope = Math.toDegrees(Math.atan2(DROP, RUN));
        Joint middle = null;
        for (int i = 0; i <= PLANKS; i++)
        {
            final double x = BANK + i * RUN;
            final double y = DECK - THIN - Math.min(i, PLANKS - i) * DROP;
            long next = right;
            if (i < PLANKS)
            {
                final boolean falling = 2 * i < PLANKS;
                final double half = falling ? -DROP / 2.0 : DROP / 2.0;
                next = addBox(BodyType.DYNAMIC, x + RUN / 2.0, y + half, PLANK, THIN, WOOD);
                getBody(next).setAngle(falling ? -slope : slope);
            }
            final Joint joint = getDynamics().createRevoluteJoint(last, next, x, y);
            middle = 2 * i == PLANKS ? joint : middle;
            last = next;
            joints++;
        }
        return middle;
    }

    /**
     * Creates the chain and its ball.
     *
     * @param beam The beam it hangs from.
     * @return The ball.
     */
    private long createChain(long beam)
    {
        long last = beam;
        for (int i = 0; i < LINKS; i++)
        {
            final double top = BEAM - 2.0 * i * PLANK;
            final long link = addBox(BodyType.DYNAMIC, CHAIN, top - PLANK, THIN, PLANK, IRON);
            getDynamics().createRevoluteJoint(last, link, CHAIN, top);
            last = link;
        }
        final double bottom = BEAM - 2.0 * LINKS * PLANK;
        final long ball = addBall(BodyType.DYNAMIC, CHAIN, bottom - HEAVY_RADIUS, HEAVY_RADIUS, IRON);
        getDynamics().createRevoluteJoint(last, ball, CHAIN, bottom);
        getBody(ball).setVelocity(SWING, 0.0);
        joints += LINKS + 1;
        return ball;
    }

    /**
     * Creates the wheel in its pit, with small balls.
     *
     * @param ground The ground.
     */
    private void createWheel(long ground)
    {
        addBox(BodyType.STATIC, HUB - PIT - PLANK, PIT_HEIGHT, PLANK, PIT_HEIGHT, STONE);
        addBox(BodyType.STATIC, HUB + PIT + PLANK, PIT_HEIGHT, PLANK, PIT_HEIGHT, STONE);
        final long wheel = addCompound(BodyType.DYNAMIC, HUB, HUB_Y, Pile.createCross(ARM), WHEEL);
        final RevoluteJoint motor = getDynamics().createRevoluteJoint(ground, wheel, HUB, HUB_Y);
        motor.setMotor(SPEED, TORQUE);
        for (int i = 0; i < BALLS; i++)
        {
            final double x = HUB + (i % 2 == 0 ? -PIT : PIT) * BANK_HALF;
            addBall(BodyType.DYNAMIC, x, DECK + i * SMALL, SMALL, BALL);
        }
    }

    /**
     * Drops a weight on the bridge.
     */
    void drop()
    {
        final long id = weights[dropped % WEIGHT_COUNT];
        dropped++;
        getBody(id).setType(BodyType.DYNAMIC);
        getBody(id).setVelocity(0.0, 0.0);
        getBody(id).setAngularVelocity(0.0);
        getBody(id).setSleeping(false);
        getPlace(id).place(MIDDLE + (dropped % 2 - 1.0 / 2.0) * PLANKS * RUN / 2.0, HEIGHT + 1.0);
    }

    /**
     * Cuts the bridge in its middle.
     */
    void cut()
    {
        getDynamics().removeJoint(hinge);
        joints--;
    }

    /**
     * Returns whether the bridge is cut.
     *
     * @return {@code true} if it is.
     */
    boolean isCut()
    {
        return hinge.isRemoved();
    }

    /**
     * Returns the number of joints.
     *
     * @return The number.
     */
    int getJoints()
    {
        return joints;
    }

    /**
     * Returns the lowest place of the bridge, or of what is left of it.
     *
     * @return The gap between the ends of its two halves, in meters.
     */
    double getGap()
    {
        final double x = getPlace(hinge.getObjectB()).getX() - getPlace(hinge.getObjectA()).getX();
        final double y = getPlace(hinge.getObjectB()).getY() - getPlace(hinge.getObjectA()).getY();
        return Math.hypot(x, y);
    }

    /**
     * Blows on what hangs.
     *
     * @param strength The strength to the right, from {@code -1} to {@code 1}.
     */
    void blow(double strength)
    {
        if (Math.abs(strength) > 0.0)
        {
            getBody(heavy).applyForce(strength * WIND * getBody(heavy).getMass(), 0.0);
            getBody(hung).applyForce(strength * WIND * getBody(hung).getMass(), 0.0);
        }
    }

    @Override
    void render(CommandBuffer commands, Shapes pen, double alpha)
    {
        super.render(commands, pen, alpha);
        final double endX = getPlace(hung).getX(alpha);
        final double endY = getPlace(hung).getY(alpha);
        pen.color(SPRING);
        double x = COIL;
        double y = BEAM;
        for (int i = 1; i <= COILS; i++)
        {
            final double part = (double) i / COILS;
            final double turn = i % 2 == 0 ? COIL_HALF : -COIL_HALF;
            final double side = i == COILS ? 0.0 : turn;
            final double nextX = COIL + (endX - COIL) * part + side;
            final double nextY = BEAM + (endY - BEAM) * part;
            pen.line(commands, toX(x), toY(y), toX(nextX), toY(nextY));
            x = nextX;
            y = nextY;
        }
    }
}
