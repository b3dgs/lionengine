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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Rigid bodies drawn as plain shapes.
 *
 * @since 11.0.0
 */
class RigidScene
{
    /** Pixels of a meter. */
    static final double SCALE = 32.0;
    /** Width of the view, in meters. */
    static final double WIDTH = DemoKit.WIDTH / SCALE;
    /** Height of the view, in meters. */
    static final double HEIGHT = (DemoKit.BOTTOM - DemoKit.TOP) / SCALE;

    /** Color of the edges. */
    static final int EDGE = 0xFF101828;

    /** The objects. */
    private final World world = new World();
    /** The places. */
    private final TraitStorage<Transformable> places = world.register(Transformable.TYPE);
    /** The bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** What moves them. */
    private final DynamicsSystem dynamics = new DynamicsSystem(world);
    /** The bodies drawn. */
    private final List<Piece> pieces = new ArrayList<>();

    /**
     * Creates a scene without a body.
     */
    RigidScene()
    {
        super();

        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(dynamics);
    }

    /**
     * Adds a ball.
     *
     * @param type How it moves.
     * @param x The place of its center, in meters.
     * @param y The place of its center, in meters, up.
     * @param radius The radius, in meters.
     * @param color The color.
     * @return The object.
     */
    final long addBall(BodyType type, double x, double y, double radius, int color)
    {
        final Circle circle = new Circle(0.0, 0.0, radius);
        final long id = create(type, x, y);
        bodies.getStaged(id).setShape(circle);
        final Piece piece = new Piece(id, color);
        piece.add(circle);
        return finish(piece);
    }

    /**
     * Adds a box or a polygon, its center of mass at zero.
     *
     * @param type How it moves.
     * @param x The place of its center, in meters.
     * @param y The place of its center, in meters, up.
     * @param shape The shape.
     * @param color The color.
     * @return The object.
     */
    final long addShape(BodyType type, double x, double y, ConvexShape shape, int color)
    {
        final long id = create(type, x, y);
        bodies.getStaged(id).setShape(shape);
        final Piece piece = new Piece(id, color);
        piece.add(shape);
        return finish(piece);
    }

    /**
     * Adds a body of several shapes, its center of mass at zero.
     *
     * @param type How it moves.
     * @param x The place of its center, in meters.
     * @param y The place of its center, in meters, up.
     * @param shape The shapes.
     * @param color The color.
     * @return The object.
     */
    final long addCompound(BodyType type, double x, double y, CompoundShape shape, int color)
    {
        final long id = create(type, x, y);
        bodies.getStaged(id).setShape(shape);
        final Piece piece = new Piece(id, color);
        for (int part = 0; part < shape.getPartCount(); part++)
        {
            if (shape.isCircle(part))
            {
                piece.add(shape.getCircle(part));
            }
            else
            {
                piece.add(shape.getPolygon(part));
            }
        }
        return finish(piece);
    }

    /**
     * Creates an object.
     *
     * @param type How it moves.
     * @param x The place, in meters.
     * @param y The place, in meters, up.
     * @return The object.
     */
    private long create(BodyType type, double x, double y)
    {
        final long id = world.create();
        places.add(id).place(x, y);
        bodies.add(id).setType(type);
        return id;
    }

    /**
     * Keeps a body to draw.
     *
     * @param piece The body.
     * @return The object.
     */
    private long finish(Piece piece)
    {
        pieces.add(piece);
        world.flush();
        return piece.getId();
    }

    /**
     * Returns what moves the bodies.
     *
     * @return The system.
     */
    final DynamicsSystem getDynamics()
    {
        return dynamics;
    }

    /**
     * Returns the place of an object.
     *
     * @param id The object.
     * @return The place.
     */
    final Transformable getPlace(long id)
    {
        return places.get(id);
    }

    /**
     * Returns the body of an object.
     *
     * @param id The object.
     * @return The body.
     */
    final RigidBody getBody(long id)
    {
        return bodies.get(id);
    }

    /**
     * Moves the bodies.
     *
     * @param seconds The time of the step, in seconds.
     */
    void update(double seconds)
    {
        for (int i = 0; i < pieces.size(); i++)
        {
            final Piece piece = pieces.get(i);
            piece.capture(bodies.get(piece.getId()).getAngle());
        }
        world.update(seconds);
    }

    /**
     * Converts a place to the frame.
     *
     * @param x The place, in meters.
     * @return The place, in pixels.
     */
    static float toX(double x)
    {
        return (float) (x * SCALE);
    }

    /**
     * Converts a place to the frame.
     *
     * @param y The place, in meters, up.
     * @return The place, in pixels, down.
     */
    static float toY(double y)
    {
        return (float) (DemoKit.BOTTOM - y * SCALE);
    }

    /**
     * Draws the bodies.
     *
     * @param commands The commands of the frame.
     * @param pen What draws.
     * @param alpha The part of the step.
     */
    void render(CommandBuffer commands, Shapes pen, double alpha)
    {
        pen.layer(1).width(1.0F);
        for (int i = 0; i < pieces.size(); i++)
        {
            final Piece piece = pieces.get(i);
            final Transformable place = places.get(piece.getId());
            final double angle = piece.getAngle(bodies.get(piece.getId()).getAngle(), alpha);
            piece.render(commands, pen, place.getX(alpha), place.getY(alpha), Math.toRadians(angle));
        }
    }
}
