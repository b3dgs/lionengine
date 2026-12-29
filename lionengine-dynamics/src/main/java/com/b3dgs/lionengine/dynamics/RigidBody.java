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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Trait of a rigid body: its type, shape, density, angle, velocities, damping, friction, restitution, layer, mask,
 * trigger and swept flags and sleep state (REQ-DYN-001, REQ-DYN-002, REQ-DYN-003, ADR-0013, ADR-0014, ADR-0016,
 * ADR-0082, ADR-0221, ADR-0227, ADR-0233).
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
 * its vertices relative to its pose, shifted so that their centroid is the center of mass (ADR-0227). A body of
 * several shapes, or of a concave outline, has a compound ({@link #setShape(CompoundShape)}), shifted so that its
 * center of mass is the one of the body (REQ-DYN-006, ADR-0590). The copy is placed at the pose of the body at each
 * step ({@link #getCircle()}, {@link #getConvexShape()}, {@link #getCompoundShape()}). A new body has no shape, and the
 * system does not step it until it has one;</li>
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
 * layer {@link Collidable#DEFAULT_LAYER} and the mask {@link Collidable#ALL_LAYERS};</li>
 * <li>the trigger flag ({@link #isTrigger()}), {@code false} by default: the contacts of a trigger are reported to the
 * {@link RigidContactListener}s, with a normal impulse of {@code 0}, and solved for neither body; a trigger never wakes
 * a body nor links an island;</li>
 * <li>the swept flag ({@link #isSwept()}), {@code false} by default: a dynamic swept body that is not a trigger does
 * not cross the static and kinematic bodies and the solid tiles in a step, however fast it moves (its time of impact,
 * ADR-0233);</li>
 * <li>the sleep state ({@link #isSleeping()}), awake by default: only a dynamic body sleeps, see below.</li>
 * </ul>
 *
 * <p>
 * <b>Sleeping</b> (ADR-0233). A dynamic body whose linear speed stays under the sleep speed and angular speed under the
 * sleep spin of the {@link DynamicsSettings} for the sleep time, with all the bodies of its island (the dynamic bodies
 * linked by their contacts), falls asleep: its velocities are set to {@code 0} and the system no longer moves it nor
 * solves its contacts. It wakes when a force, a torque or an impulse is applied to it, when its velocity is changed
 * ({@link #setVelocity(double, double)}, {@link #setAngularVelocity(double)}), when its type is set, when an awake body
 * of its island touches it, or when one of its contacts ends or, once it was stepped, begins; or with
 * {@link #setSleeping(boolean)}.
 * </p>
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

    /** The registry id of the trait in the object definition files, given to {@link #FACTORY} (ADR-0463). */
    public static final String ID = "lionengine:rigid-body";

    /**
     * The factory of the registry id {@code lionengine:rigid-body} for object definition files (REQ-RT-007,
     * REQ-DEF-002, ADR-0137, ADR-0257): register it with the storage of {@link #TYPE} in a
     * {@link com.b3dgs.lionengine.ecs.TraitFactoryRegistry}.
     *
     * <p>
     * Parameters, each optional: {@code type} ({@code "static"}, {@code "kinematic"} or {@code "dynamic"}, the
     * default); one shape at most: {@code radius} (m, positive) for a circle, {@code halfWidth} and {@code halfHeight}
     * (m, positive, both required) for an oriented box, {@code vertices} (an array of the coordinates {@code x0,
     * y0, x1, y1, ...} in meters of 3 to 8 vertices in counter-clockwise order, convex) for a polygon, {@code outline}
     * (such an array of any number of vertices, convex or not, edges not crossing) for a compound cut into convex
     * parts, or {@code parts} (an array of objects, each with one shape among {@code radius}, {@code halfWidth} and
     * {@code halfHeight} or {@code vertices}, and its place {@code x} and {@code y} in meters and {@code angle} in
     * degrees, {@code 0} by default) for a compound, none leaving the body without shape; {@code density} (kg/m²,
     * positive or zero, {@value #DEFAULT_DENSITY} by default, positive for a dynamic body);
     * {@code friction} ({@value #DEFAULT_FRICTION}) and {@code restitution}
     * ({@value #DEFAULT_RESTITUTION}), positive or zero; {@code linearDamping} and {@code angularDamping} (1/s,
     * positive or zero, {@code 0}); {@code gravityScale} ({@value #DEFAULT_GRAVITY_SCALE}); {@code fixedRotation},
     * {@code trigger}, {@code swept} and {@code sleeping} (booleans, {@code false}); {@code layer} and {@code mask}
     * ({@code int} bit sets, those of {@link Collidable} by default); {@code angle} (degrees), {@code velocityX} and
     * {@code velocityY} (m/s) and {@code angularVelocity} (degrees/s), {@code 0} by default.
     * </p>
     *
     * @since 11.0.0
     */
    public static final TraitFactory<RigidBody> FACTORY = new RigidBodyFactory();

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

    /** The shape, placed at the pose of the body by each step, and its mass properties. */
    final BodyShape geometry = new BodyShape();
    /** Type. */
    private BodyType bodyType = BodyType.DYNAMIC;
    /** Density, in kilograms per square meter. */
    private double density = DEFAULT_DENSITY;
    /** Angle, velocities and sleep. */
    final BodyMotion motion = new BodyMotion();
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
    /** Trigger flag. */
    private boolean trigger;
    /** Swept flag. */
    private boolean swept;
    /** Pending forces and impulses. */
    final Loads loads = new Loads();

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
     * Sets the type, and wakes the body.
     *
     * @param type The type.
     * @throws IllegalArgumentException If the type is {@code null}, or {@link BodyType#DYNAMIC} with a density of
     *             {@code 0}; the type is left unchanged.
     */
    public void setType(BodyType type)
    {
        Checks.notNull(type, "Body type");
        BodyShape.checkDensity(type, density);
        bodyType = type;
        motion.wake();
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
        Checks.notNull(shape, "Circle");
        final double radius = shape.getRadius();
        Checks.positive(radius, "Circle radius");
        geometry.setCircle(radius);
        geometry.compute(density);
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
        geometry.setConvex(shape);
        geometry.compute(density);
    }

    /**
     * Sets the shape to several circles, boxes and polygons that move as one (REQ-DYN-006, ADR-0590).
     *
     * <p>
     * The parts keep their places relative to the pose of the compound, shifted so that the center of mass of the whole
     * is the one of the body; {@link com.b3dgs.lionengine.physics.MassData#compute(CompoundShape, double)} gives this
     * center in the coordinates of the parts. The parts share the density, the friction and the restitution of the
     * body, and an area that two parts cover counts twice in its mass. The body reports one contact per other body or
     * tile, whatever the number of its parts that touch.
     * </p>
     *
     * @param shape The compound, of one part or more; copied, its pose ignored.
     * @throws IllegalArgumentException If the compound is {@code null} or has no part; the shape is left unchanged.
     */
    public void setShape(CompoundShape shape)
    {
        geometry.setCompound(shape);
        geometry.compute(density);
    }

    /**
     * Tells whether the body has a shape.
     *
     * @return {@code true} once a shape was set.
     */
    public boolean hasShape()
    {
        return geometry.isSet();
    }

    /**
     * Tells whether the shape is a circle.
     *
     * @return {@code true} if the shape is a circle, {@code false} for a box, a polygon, a compound or no shape.
     */
    public boolean isCircle()
    {
        return geometry.isCircle();
    }

    /**
     * Returns the circle of the body, placed at its center of mass by the last step.
     *
     * @return The circle, owned by the body: read only.
     * @throws IllegalStateException If the shape is not a circle.
     */
    public Circle getCircle()
    {
        return geometry.getCircle();
    }

    /**
     * Returns the box or the polygon of the body, placed at its center of mass and angle by the last step.
     *
     * @return The shape, owned by the body: read only.
     * @throws IllegalStateException If the body has no box or polygon.
     */
    public ConvexShape getConvexShape()
    {
        return geometry.getConvex();
    }

    /**
     * Tells whether the shape is a compound.
     *
     * @return {@code true} if the shape was set by {@link #setShape(CompoundShape)}.
     */
    public boolean isCompound()
    {
        return geometry.isCompound();
    }

    /**
     * Returns the compound of the body, placed by the last step: its pose is the center of mass and the angle.
     *
     * @return The compound, owned by the body: read only.
     * @throws IllegalStateException If the shape is not a compound.
     */
    public CompoundShape getCompoundShape()
    {
        return geometry.getCompound();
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
        Checks.notNegative(density, "Density");
        BodyShape.checkDensity(bodyType, density);
        this.density = density;
        geometry.compute(density);
    }

    /**
     * Returns the mass, from the shape and the density.
     *
     * @return The mass, in kilograms, {@code 0} without shape.
     */
    public double getMass()
    {
        return geometry.getMass();
    }

    /**
     * Returns the moment of inertia about the center of mass, from the shape and the density.
     *
     * @return The moment of inertia, in kilogram square meters, {@code 0} without shape.
     */
    public double getInertia()
    {
        return geometry.getInertia();
    }

    /**
     * Returns the angle.
     *
     * @return The angle, in degrees, counter-clockwise from {@code +X}, in {@code [0, 360)} after a step.
     */
    public double getAngle()
    {
        return motion.angle;
    }

    /**
     * Sets the angle, normalized by the next step.
     *
     * @param angle The angle, in degrees, counter-clockwise from {@code +X}, finite.
     * @throws IllegalArgumentException If the angle is not finite; it is left unchanged.
     */
    public void setAngle(double angle)
    {
        motion.angle = Checks.finite(angle, "Angle");
    }

    /**
     * Returns the horizontal velocity of the center of mass.
     *
     * @return The velocity, in meters per second.
     */
    public double getVelocityX()
    {
        return motion.velocityX;
    }

    /**
     * Returns the vertical velocity of the center of mass.
     *
     * @return The velocity, in meters per second, Y up.
     */
    public double getVelocityY()
    {
        return motion.velocityY;
    }

    /**
     * Sets the linear velocity of the center of mass; a value that differs from the current one wakes the body.
     *
     * @param x The horizontal velocity, in meters per second, finite.
     * @param y The vertical velocity, in meters per second, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite; the velocity is left unchanged.
     */
    public void setVelocity(double x, double y)
    {
        Checks.finite(x, "Velocity X");
        Checks.finite(y, "Velocity Y");
        final boolean changed = Double.compare(x, motion.velocityX) != 0
                                || Double.compare(y, motion.velocityY) != 0;
        motion.velocityX = x;
        motion.velocityY = y;
        if (changed)
        {
            motion.wake();
        }
    }

    /**
     * Returns the angular velocity.
     *
     * @return The angular velocity, in degrees per second, counter-clockwise positive.
     */
    public double getAngularVelocity()
    {
        return motion.angularVelocity;
    }

    /**
     * Sets the angular velocity; a value that differs from the current one wakes the body.
     *
     * @param velocity The angular velocity, in degrees per second, counter-clockwise positive, finite.
     * @throws IllegalArgumentException If the value is not finite; it is left unchanged.
     */
    public void setAngularVelocity(double velocity)
    {
        Checks.finite(velocity, "Angular velocity");
        if (Double.compare(velocity, motion.angularVelocity) != 0)
        {
            motion.angularVelocity = velocity;
            motion.wake();
        }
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
        Checks.notNegative(linear, "Linear damping");
        angularDamping = Checks.notNegative(angular, "Angular damping");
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
        gravityScale = Checks.finite(scale, "Gravity scale");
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
        this.friction = Checks.notNegative(friction, "Friction");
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
        this.restitution = Checks.notNegative(restitution, "Restitution");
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
     * Applies a force at the center of mass during the next step, and wakes the body.
     *
     * @param x The horizontal force, in newtons, finite.
     * @param y The vertical force, in newtons, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyForce(double x, double y)
    {
        loads.addForce(Checks.finite(x, FORCE_X), Checks.finite(y, FORCE_Y));
        motion.wake();
    }

    /**
     * Applies a force at a world point during the next step, and wakes the body: it pushes the center of mass and
     * turns the body by its moment about the center of mass at that step.
     *
     * @param x The horizontal force, in newtons, finite.
     * @param y The vertical force, in newtons, finite.
     * @param pointX The horizontal coordinate of the point, in meters, finite.
     * @param pointY The vertical coordinate of the point, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyForceAt(double x, double y, double pointX, double pointY)
    {
        loads.addForceAt(Checks.finite(x, FORCE_X),
                         Checks.finite(y, FORCE_Y),
                         Checks.finite(pointX, POINT_X),
                         Checks.finite(pointY, POINT_Y));
        motion.wake();
    }

    /**
     * Applies a torque during the next step, and wakes the body.
     *
     * @param torque The torque, in newton meters, counter-clockwise positive, finite.
     * @throws IllegalArgumentException If the value is not finite; nothing is applied.
     */
    public void applyTorque(double torque)
    {
        loads.addTorque(Checks.finite(torque, "Torque"));
        motion.wake();
    }

    /**
     * Applies an impulse at the center of mass at the start of the next step, and wakes the body.
     *
     * @param x The horizontal impulse, in newton seconds, finite.
     * @param y The vertical impulse, in newton seconds, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyImpulse(double x, double y)
    {
        loads.addImpulse(Checks.finite(x, IMPULSE_X), Checks.finite(y, IMPULSE_Y));
        motion.wake();
    }

    /**
     * Applies an impulse at a world point at the start of the next step, and wakes the body: it changes the velocity of
     * the center of mass and turns the body by its moment about the center of mass at that step.
     *
     * @param x The horizontal impulse, in newton seconds, finite.
     * @param y The vertical impulse, in newton seconds, finite.
     * @param pointX The horizontal coordinate of the point, in meters, finite.
     * @param pointY The vertical coordinate of the point, in meters, finite.
     * @throws IllegalArgumentException If a value is not finite; nothing is applied.
     */
    public void applyImpulseAt(double x, double y, double pointX, double pointY)
    {
        loads.addImpulseAt(Checks.finite(x, IMPULSE_X),
                           Checks.finite(y, IMPULSE_Y),
                           Checks.finite(pointX, POINT_X),
                           Checks.finite(pointY, POINT_Y));
        motion.wake();
    }

    /**
     * Tells whether the body is a trigger.
     *
     * @return {@code true} if its contacts are reported without response.
     */
    public boolean isTrigger()
    {
        return trigger;
    }

    /**
     * Sets whether the body is a trigger: from the next step, its contacts are reported to the
     * {@link RigidContactListener}s and solved for neither body.
     *
     * @param trigger {@code true} for a trigger.
     */
    public void setTrigger(boolean trigger)
    {
        this.trigger = trigger;
    }

    /**
     * Tells whether the body is swept.
     *
     * @return {@code true} if its time of impact is computed against the static and kinematic bodies and the tiles.
     */
    public boolean isSwept()
    {
        return swept;
    }

    /**
     * Sets whether the body is swept: in a step, a dynamic swept body that is not a trigger stops where it first
     * overlaps a static or kinematic body or a solid tile by about twice the slop, its velocity kept, so that the next
     * step solves the contact (ADR-0233). Swept bodies stop neither each other nor the other dynamic bodies.
     *
     * @param swept {@code true} to stop the body at its first hit, as a shot.
     */
    public void setSwept(boolean swept)
    {
        this.swept = swept;
    }

    /**
     * Tells whether the body sleeps.
     *
     * @return {@code true} if the body sleeps: not moved, its contacts not solved; always {@code false} for a static or
     *         kinematic body.
     */
    public boolean isSleeping()
    {
        return motion.sleeping;
    }

    /**
     * Puts the body to sleep or wakes it.
     *
     * <p>
     * Asleep, a dynamic body has its velocities set to {@code 0} and its pending loads cleared; the next step does not
     * move it, unless a cause of the class description wakes it then. A static or kinematic body never sleeps: putting
     * it to sleep does nothing. Awake, the time the body has spent still is reset. A game may place bodies asleep, for
     * example the settled stack of a level: the contacts they begin at their first step do not wake them.
     * </p>
     *
     * @param sleeping {@code true} to put a dynamic body to sleep, {@code false} to wake it.
     */
    public void setSleeping(boolean sleeping)
    {
        if (!sleeping)
        {
            motion.wake();
        }
        else if (bodyType == BodyType.DYNAMIC)
        {
            motion.sleeping = true;
            motion.stop();
            loads.clear();
        }
    }

    /**
     * Resets the body to the state of a new one, keeping its shape instances.
     */
    private void reset()
    {
        geometry.clear();
        bodyType = BodyType.DYNAMIC;
        density = DEFAULT_DENSITY;
        motion.clear();
        linearDamping = 0.0;
        angularDamping = 0.0;
        gravityScale = DEFAULT_GRAVITY_SCALE;
        fixedRotation = false;
        friction = DEFAULT_FRICTION;
        restitution = DEFAULT_RESTITUTION;
        layer = Collidable.DEFAULT_LAYER;
        mask = Collidable.ALL_LAYERS;
        trigger = false;
        swept = false;
        loads.clear();
    }
}
