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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.MassData;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Trait of a rigid body: its type, shape, density, angle, velocities, damping, friction, restitution, layer and mask
 * (REQ-DYN-001, REQ-DYN-002, ADR-0013, ADR-0014, ADR-0016, ADR-0082, ADR-0221, ADR-0227).
 *
 * <p>
 * Beside a {@link com.b3dgs.lionengine.traits.Transformable}, which holds the position of the <b>center of mass</b>
 * (meters, Y up) and the previous position used for interpolation, and stepped by the {@link DynamicsSystem}. Fields:
 * </p>
 * <ul>
 * <li>the type ({@link #getType()}), {@link BodyType#DYNAMIC} by default;</li>
 * <li>the shape, in body coordinates around the center of mass: a circle ({@link #setShape(Circle)}) of positive
 * radius, or an oriented box or a convex polygon ({@link #setShape(ConvexShape)}); the shape given is copied and its
 * pose ignored: a circle and a box are centered on the center of mass, at the angle of the body, and a polygon keeps
 * its vertices relative to its pose, shifted so that their centroid is the center of mass (ADR-0227). The copy is
 * placed at the pose of the body at each step ({@link #getCircle()}, {@link #getConvexShape()}). A new body has no
 * shape, and the system does not step it until it has one;</li>
 * <li>the density ({@link #getDensity()}), in kilograms per square meter, {@value #DEFAULT_DENSITY} by default, from
 * which the mass ({@link #getMass()}, kilograms) and the moment of inertia about the center of mass
 * ({@link #getInertia()}, kilogram square meters) follow; a dynamic body of zero density is refused;</li>
 * <li>the angle ({@link #getAngle()}), in degrees, counter-clockwise from {@code +X}: any finite value may be set, and
 * the system normalizes it to {@code [0, 360)} at each step (ADR-0016, ADR-0227);</li>
 * <li>the linear velocity ({@link #getVelocityX()}, {@link #getVelocityY()}), in meters per second, and the angular
 * velocity ({@link #getAngularVelocity()}), in degrees per second, counter-clockwise positive, not normalized;</li>
 * <li>the linear and angular damping ({@link #getLinearDamping()}, {@link #getAngularDamping()}), per second,
 * {@code 0} by default: each step multiplies the velocity by {@code 1 / (1 + step * damping)};</li>
 * <li>the gravity scale ({@link #getGravityScale()}), {@value #DEFAULT_GRAVITY_SCALE} by default, and the fixed
 * rotation flag ({@link #isFixedRotation()}), which keeps the angle and gives the body an infinite inertia;</li>
 * <li>the friction ({@link #getFriction()}), {@value #DEFAULT_FRICTION} by default, combined with the other body's as
 * the square root of their product, and the restitution ({@link #getRestitution()}), {@value #DEFAULT_RESTITUTION} by
 * default, combined as the larger of the two;</li>
 * <li>the layer and the mask ({@link #getLayer()}, {@link #getMask()}), {@code int} bit sets with the rule of
 * {@link Collidable}: two bodies meet when each one's mask includes the other one's layer (ADR-0082); by default the
 * layer {@link Collidable#DEFAULT_LAYER} and the mask {@link Collidable#ALL_LAYERS}.</li>
 * </ul>
 *
 * <p>
 * Forces (newtons), torques (newton meters) and impulses (newton seconds) are accumulated by the {@code apply}
 * methods and applied by the next step, before its integration, to a dynamic body; then they are cleared, whatever
 * the type. A force or an impulse at a world point also turns the body by its moment about the center of mass at that
 * step.
 * </p>
 *
 * <p>
 * Registered in a world with {@link #TYPE}; instances are pooled by the world and must not be kept after their
 * removal. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class RigidBody
{
    /** Default density, in kilograms per square meter. */
    public static final double DEFAULT_DENSITY = 1.0;
    /** Default friction. */
    public static final double DEFAULT_FRICTION = 0.6;
    /** Default restitution. */
    public static final double DEFAULT_RESTITUTION = 0.0;
    /** Default gravity scale. */
    public static final double DEFAULT_GRAVITY_SCALE = 1.0;

    /** The trait type, to register in a world; a reset instance is the state of a new one. */
    public static final TraitType<RigidBody> TYPE = new TraitType<>()
    {
        @Override
        public RigidBody create()
        {
            return new RigidBody();
        }

        @Override
        public void reset(RigidBody trait)
        {
            trait.reset();
        }
    };

    /** Message of a value that is not finite. */
    private static final String NOT_FINITE = " is not finite: ";
    /** Name of a horizontal force. */
    private static final String FORCE_X = "Force X";
    /** Name of a vertical force. */
    private static final String FORCE_Y = "Force Y";
    /** Name of a horizontal impulse. */
    private static final String IMPULSE_X = "Impulse X";
    /** Name of a vertical impulse. */
    private static final String IMPULSE_Y = "Impulse Y";
    /** Name of a point horizontal coordinate. */
    private static final String POINT_X = "Point X";
    /** Name of a point vertical coordinate. */
    private static final String POINT_Y = "Point Y";

    /** The circle, placed at the pose of the body. */
    private final Circle circle = new Circle();
    /** The box, placed at the pose of the body. */
    private final OrientedBox box = new OrientedBox(0.0, 0.0, 1.0, 1.0, 0.0);
    /** The mass properties of the last shape or density set. */
    private final MassData massData = new MassData();
    /** The polygon, placed at the pose of the body, created at the first polygon set. */
    private ConvexPolygon polygon;
    /** The convex shape, {@code null} without one. */
    private ConvexShape convex;
    /** Whether the shape is the circle. */
    private boolean round;
    /** Type. */
    private BodyType bodyType = BodyType.DYNAMIC;
    /** Density, in kilograms per square meter. */
    private double density = DEFAULT_DENSITY;
    /** Mass, in kilograms. */
    private double mass;
    /** Moment of inertia, in kilogram square meters. */
    private double inertia;
    /** Angle, in degrees. */
    private double angle;
    /** Horizontal velocity, in meters per second. */
    private double velocityX;
    /** Vertical velocity, in meters per second. */
    private double velocityY;
    /** Angular velocity, in degrees per second. */
    private double angularVelocity;
    /** Linear damping, per second. */
    private double linearDamping;
    /** Angular damping, per second. */
    private double angularDamping;
    /** Gravity scale. */
    private double gravityScale = DEFAULT_GRAVITY_SCALE;
    /** Fixed rotation flag. */
    private boolean fixedRotation;
    /** Friction. */
    private double friction = DEFAULT_FRICTION;
    /** Restitution. */
    private double restitution = DEFAULT_RESTITUTION;
    /** Layer bit set. */
    private int layer = Collidable.DEFAULT_LAYER;
    /** Mask bit set. */
    private int mask = Collidable.ALL_LAYERS;
    /** Pending forces and impulses. */
    private final Loads loads = new Loads();

    /**
     * Creates a body in its reset state: dynamic, without shape, of density {@value #DEFAULT_DENSITY}, at rest.
     */
    public RigidBody()
    {
        super();
    }

    /**
     * Returns the type.
     *
     * @return The type.
     */
    public BodyType getType()
    {
        return bodyType;
    }

    /**
     * Sets the type.
     *
     * @param type The type.
     * @throws IllegalArgumentException If the type is {@code null}, or {@link BodyType#DYNAMIC} with a density of
     *             {@code 0}; the type is left unchanged.
     */
    public void setType(BodyType type)
    {
        if (type == null)
        {
            throw new IllegalArgumentException("Body type is null");
        }
        checkDynamic(type, density);
        bodyType = type;
    }

    /**
     * Sets the shape to a circle, centered on the center of mass.
     *
     * @param shape The circle, of positive radius; copied, its center ignored.
     * @throws IllegalArgumentException If the circle is {@code null} or its radius is {@code 0}; the shape is left
     *             unchanged.
     */
    public void setShape(Circle shape)
    {
        if (shape == null)
        {
            throw new IllegalArgumentException("Circle is null");
        }
        final double radius = shape.getRadius();
        if (radius <= 0.0)
        {
            throw new IllegalArgumentException("Circle radius is not positive: " + radius);
        }
        circle.set(0.0, 0.0, radius);
        round = true;
        convex = null;
        computeMass();
    }

    /**
     * Sets the shape to an oriented box or a convex polygon.
     *
     * <p>
     * A box keeps its half extents, centered on the center of mass at the angle of the body; a polygon keeps its
     * vertices relative to its pose (turned back by its angle about its position, within the last bits of a
     * {@code double} when its angle is not {@code 0}), shifted so that their centroid is the center of mass.
     * </p>
     *
     * @param shape The box or the polygon; copied, its pose ignored.
     * @throws IllegalArgumentException If the shape is {@code null}; the shape is left unchanged.
     */
    public void setShape(ConvexShape shape)
    {
        switch (shape)
        {
            case final OrientedBox other ->
            {
                box.set(0.0, 0.0, other.getHalfWidth(), other.getHalfHeight(), 0.0);
                convex = box;
            }
            case final ConvexPolygon other ->
            {
                setPolygon(other);
                convex = polygon;
            }
            case null, default -> throw new IllegalArgumentException("Convex shape is null");
        }
        round = false;
        computeMass();
    }

    /**
     * Tells whether the body has a shape.
     *
     * @return {@code true} once a shape was set.
     */
    public boolean hasShape()
    {
        return round || convex != null;
    }

    /**
     * Tells whether the shape is a circle.
     *
     * @return {@code true} if the shape is a circle, {@code false} for a box, a polygon or no shape.
     */
    public boolean isCircle()
    {
        return round;
    }

    /**
     * Returns the circle of the body, placed at its center of mass by the last step.
     *
     * @return The circle, owned by the body: read only.
     * @throws IllegalStateException If the shape is not a circle.
     */
    public Circle getCircle()
    {
        if (!round)
        {
            throw new IllegalStateException("Body shape is not a circle");
        }
        return circle;
    }

    /**
     * Returns the box or the polygon of the body, placed at its center of mass and angle by the last step.
     *
     * @return The shape, owned by the body: read only.
     * @throws IllegalStateException If the body has no box or polygon.
     */
    public ConvexShape getConvexShape()
    {
        if (convex == null)
        {
            throw new IllegalStateException("Body shape is not a box or a polygon");
        }
        return convex;
    }

    /**
     * Returns the density.
     *
     * @return The density, in kilograms per square meter.
     */
    public double getDensity()
    {
        return density;
    }

    /**
     * Sets the density.
     *
     * @param density The density, in kilograms per square meter, positive or zero, finite; positive for a dynamic body.
     * @throws IllegalArgumentException If the density is negative, not finite, or {@code 0} for a dynamic body; it is
     *             left unchanged.
     */
    public void setDensity(double density)
    {
        DynamicsSettings.checkPositive(density, "Density");
        checkDynamic(bodyType, density);
        this.density = density;
        computeMass();
    }

    /**
     * Returns the mass, from the shape and the density.
     *
     * @return The mass, in kilograms, {@code 0} without shape.
     */
    public double getMass()
    {
        return mass;
    }

    /**
     * Returns the moment of inertia about the center of mass, from the shape and the density.
     *
     * @return The moment of inertia, in kilogram square meters, {@code 0} without shape.
     */
    public double getInertia()
    {
        return inertia;
    }

    /**
     * Returns the angle.
     *
     * @return The angle, in degrees, counter-clockwise from {@code +X}, in {@code [0, 360)} after a step.
     */
    public double getAngle()
    {
        return angle;
    }

    /**
     * Sets the angle, normalized by the next step.
     *
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If the angle is not finite; it is left unchanged.
     */
    public void setAngle(double angle)
    {
        this.angle = checkFinite(angle, "Angle");
    }

    /**
     * Returns the horizontal velocity of the center of mass.
     *
     * @return The velocity, in meters per second.
     */
    public double getVelocityX()
    {
        return velocityX;
    }

    /**
     * Returns the vertical velocity of the center of mass.
     *
     * @return The velocity, in meters per second, Y up.
     */
    public double getVelocityY()
    {
        return velocityY;
    }

    /**
     * Sets the linear velocity of the center of mass.
     *
     * @param x The horizontal velocity, in meters per second, finite.
     * @param y The vertical velocity, in meters per second, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite; the velocity is left unchanged.
     */
    public void setVelocity(double x, double y)
    {
        checkFinite(x, "Velocity X");
        velocityY = checkFinite(y, "Velocity Y");
        velocityX = x;
    }

    /**
     * Returns the angular velocity.
     *
     * @return The angular velocity, in degrees per second, counter-clockwise positive.
     */
    public double getAngularVelocity()
    {
        return angularVelocity;
    }

    /**
     * Sets the angular velocity.
     *
     * @param velocity The angular velocity, in degrees per second, counter-clockwise positive, finite.
     * @throws IllegalArgumentException If the value is not finite; it is left unchanged.
     */
    public void setAngularVelocity(double velocity)
    {
        angularVelocity = checkFinite(velocity, "Angular velocity");
    }

    /**
     * Returns the linear damping.
     *
     * @return The linear damping, per second.
     */
    public double getLinearDamping()
    {
        return linearDamping;
    }

    /**
     * Returns the angular damping.
     *
     * @return The angular damping, per second.
     */
    public double getAngularDamping()
    {
        return angularDamping;
    }

    /**
     * Sets the damping.
     *
     * @param linear The linear damping, per second, positive or zero, finite.
     * @param angular The angular damping, per second, positive or zero, finite.
     * @throws IllegalArgumentException If a value is negative or not finite; the damping is left unchanged.
     */
    public void setDamping(double linear, double angular)
    {
        DynamicsSettings.checkPositive(linear, "Linear damping");
        angularDamping = DynamicsSettings.checkPositive(angular, "Angular damping");
        linearDamping = linear;
    }

    /**
     * Returns the gravity scale.
     *
     * @return The factor of the gravity of the system.
     */
    public double getGravityScale()
    {
        return gravityScale;
    }

    /**
     * Sets the gravity scale.
     *
     * @param scale The factor of the gravity of the system, finite ({@code 0}: no gravity, negative: upward).
     * @throws IllegalArgumentException If the value is not finite; it is left unchanged.
     */
    public void setGravityScale(double scale)
    {
        gravityScale = checkFinite(scale, "Gravity scale");
    }

    /**
     * Tells whether the rotation is fixed.
     *
     * @return {@code true} if the body never turns.
     */
    public boolean isFixedRotation()
    {
        return fixedRotation;
    }

    /**
     * Sets whether the rotation is fixed: a fixed body keeps its angle and its angular velocity is set to {@code 0}
     * at each step, as for a character.
     *
     * @param fixed {@code true} to keep the angle.
     */
    public void setFixedRotation(boolean fixed)
    {
        fixedRotation = fixed;
    }

    /**
     * Returns the friction.
     *
     * @return The friction, positive or zero.
     */
    public double getFriction()
    {
        return friction;
    }

    /**
     * Sets the friction.
     *
     * @param friction The friction, positive or zero, finite.
     * @throws IllegalArgumentException If the value is negative or not finite; it is left unchanged.
     */
    public void setFriction(double friction)
    {
        this.friction = DynamicsSettings.checkPositive(friction, "Friction");
    }

    /**
     * Returns the restitution.
     *
     * @return The restitution, positive or zero.
     */
    public double getRestitution()
    {
        return restitution;
    }

    /**
     * Sets the restitution: the fraction of the relative normal speed kept by a bounce.
     *
     * @param restitution The restitution, positive or zero, finite.
     * @throws IllegalArgumentException If the value is negative or not finite; it is left unchanged.
     */
    public void setRestitution(double restitution)
    {
        this.restitution = DynamicsSettings.checkPositive(restitution, "Restitution");
    }

    /**
     * Returns the layer.
     *
     * @return The layers the body is in, one bit per layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the layer.
     *
     * @param layer The layers the body is in, one bit per layer.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the mask.
     *
     * @return The layers the body meets, one bit per layer.
     */
    public int getMask()
    {
        return mask;
    }

    /**
     * Sets the mask.
     *
     * @param mask The layers the body meets, one bit per layer.
     */
    public void setMask(int mask)
    {
        this.mask = mask;
    }

    /**
     * Applies a force at the center of mass during the next step.
     *
     * @param x The horizontal force, in newtons, finite.
     * @param y The vertical force, in newtons, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyForce(double x, double y)
    {
        loads.addForce(checkFinite(x, FORCE_X), checkFinite(y, FORCE_Y));
    }

    /**
     * Applies a force at a world point during the next step: it pushes the center of mass and turns the body by its
     * moment about the center of mass at that step.
     *
     * @param x The horizontal force, in newtons, finite.
     * @param y The vertical force, in newtons, finite.
     * @param pointX The horizontal coordinate of the point, in meters, finite.
     * @param pointY The vertical coordinate of the point, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyForceAt(double x, double y, double pointX, double pointY)
    {
        loads.addForceAt(checkFinite(x, FORCE_X),
                         checkFinite(y, FORCE_Y),
                         checkFinite(pointX, POINT_X),
                         checkFinite(pointY, POINT_Y));
    }

    /**
     * Applies a torque during the next step.
     *
     * @param torque The torque, in newton meters, counter-clockwise positive, finite.
     * @throws IllegalArgumentException If the value is not finite; nothing is applied.
     */
    public void applyTorque(double torque)
    {
        loads.addTorque(checkFinite(torque, "Torque"));
    }

    /**
     * Applies an impulse at the center of mass at the start of the next step.
     *
     * @param x The horizontal impulse, in newton seconds, finite.
     * @param y The vertical impulse, in newton seconds, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyImpulse(double x, double y)
    {
        loads.addImpulse(checkFinite(x, IMPULSE_X), checkFinite(y, IMPULSE_Y));
    }

    /**
     * Applies an impulse at a world point at the start of the next step: it changes the velocity of the center of mass
     * and turns the body by its moment about the center of mass at that step.
     *
     * @param x The horizontal impulse, in newton seconds, finite.
     * @param y The vertical impulse, in newton seconds, finite.
     * @param pointX The horizontal coordinate of the point, in meters, finite.
     * @param pointY The vertical coordinate of the point, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyImpulseAt(double x, double y, double pointX, double pointY)
    {
        loads.addImpulseAt(checkFinite(x, IMPULSE_X),
                           checkFinite(y, IMPULSE_Y),
                           checkFinite(pointX, POINT_X),
                           checkFinite(pointY, POINT_Y));
    }

    /**
     * Returns the pending forces and impulses.
     *
     * @return The loads, owned by the body.
     */
    Loads getLoads()
    {
        return loads;
    }

    /**
     * Writes the angle and the velocities computed by a step.
     *
     * @param angle The angle, in degrees, normalized.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param angularVelocity The angular velocity, in degrees per second.
     */
    void setState(double angle, double velocityX, double velocityY, double angularVelocity)
    {
        this.angle = angle;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.angularVelocity = angularVelocity;
    }

    /**
     * Places the shape at a pose.
     *
     * @param x The center of mass horizontal coordinate, in meters.
     * @param y The center of mass vertical coordinate, in meters.
     * @param degrees The angle, in degrees.
     */
    void place(double x, double y, double degrees)
    {
        if (round)
        {
            circle.set(x, y, circle.getRadius());
        }
        else
        {
            convex.setPose(x, y, degrees);
        }
    }

    /**
     * Copies a polygon recentered on its centroid into the polygon of the body.
     *
     * @param other The polygon.
     */
    private void setPolygon(ConvexPolygon other)
    {
        final int count = other.getVertexCount();
        final double[] coordinates = new double[count * 2];
        final double radians = Math.toRadians(other.getAngle());
        final double cos = Math.cos(radians);
        final double sin = Math.sin(radians);
        for (int i = 0; i < count; i++)
        {
            final double dx = other.getVertexX(i) - other.getX();
            final double dy = other.getVertexY(i) - other.getY();
            coordinates[i * 2] = cos * dx + sin * dy;
            coordinates[i * 2 + 1] = cos * dy - sin * dx;
        }
        if (polygon == null)
        {
            polygon = new ConvexPolygon(coordinates);
        }
        else
        {
            polygon.setVertices(coordinates);
        }
        polygon.setPose(0.0, 0.0, 0.0);
        massData.compute(polygon, 0.0);
        final double centerX = massData.getCenterX();
        final double centerY = massData.getCenterY();
        for (int i = 0; i < count; i++)
        {
            coordinates[i * 2] -= centerX;
            coordinates[i * 2 + 1] -= centerY;
        }
        polygon.setVertices(coordinates);
    }

    /**
     * Computes the mass and the inertia of the shape, at the origin.
     */
    private void computeMass()
    {
        if (round)
        {
            circle.set(0.0, 0.0, circle.getRadius());
            massData.compute(circle, density);
        }
        else if (convex == box)
        {
            box.setPose(0.0, 0.0, 0.0);
            massData.compute(box, density);
        }
        else if (convex != null)
        {
            polygon.setPose(0.0, 0.0, 0.0);
            massData.compute(polygon, density);
        }
        mass = hasShape() ? massData.getMass() : 0.0;
        inertia = hasShape() ? massData.getInertia() : 0.0;
    }

    /**
     * Resets the body to the state of a new one, keeping its shape instances.
     */
    private void reset()
    {
        round = false;
        convex = null;
        bodyType = BodyType.DYNAMIC;
        density = DEFAULT_DENSITY;
        mass = 0.0;
        inertia = 0.0;
        angle = 0.0;
        velocityX = 0.0;
        velocityY = 0.0;
        angularVelocity = 0.0;
        linearDamping = 0.0;
        angularDamping = 0.0;
        gravityScale = DEFAULT_GRAVITY_SCALE;
        fixedRotation = false;
        friction = DEFAULT_FRICTION;
        restitution = DEFAULT_RESTITUTION;
        layer = Collidable.DEFAULT_LAYER;
        mask = Collidable.ALL_LAYERS;
        loads.clear();
    }

    /**
     * Checks that a dynamic body has a positive density.
     *
     * @param type The type.
     * @param density The density.
     * @throws IllegalArgumentException If the type is dynamic and the density {@code 0}.
     */
    private static void checkDynamic(BodyType type, double density)
    {
        if (type == BodyType.DYNAMIC && density <= 0.0)
        {
            throw new IllegalArgumentException("Dynamic body of zero density");
        }
    }

    /**
     * Checks a finite value.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @return The value.
     * @throws IllegalArgumentException If the value is not finite.
     */
    private static double checkFinite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(name + NOT_FINITE + value);
        }
        return value;
    }
}
