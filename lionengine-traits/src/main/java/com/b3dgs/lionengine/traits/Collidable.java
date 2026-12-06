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

package com.b3dgs.lionengine.traits;

import java.util.Locale;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.physics.Box;

/**
 * Standard trait: the collision shape of an object, a box or a circle, its layers and the layers it collides with
 * (REQ-STD-005, REQ-STD-010, REQ-STD-014, REQ-STD-016, ADR-0011, ADR-0013, ADR-0014, ADR-0030, ADR-0034, ADR-0082,
 * ADR-0210).
 *
 * <p>
 * Data only, no logic. Fields:
 * </p>
 * <ul>
 * <li>the shape kind ({@link #isCircle()}): an axis-aligned box, the default, set by {@link #setSize(double, double)},
 * or a circle, set by {@link #setRadius(double)};</li>
 * <li>the box size ({@link #getWidth()}, {@link #getHeight()}), the full width and height of an axis-aligned box, in
 * meters, positive or zero, finite, {@code double}; for a circle, the bounding box: both twice the radius;</li>
 * <li>the circle radius ({@link #getRadius()}), in meters, positive or zero, finite, {@code double}; {@code 0} for a
 * box;</li>
 * <li>the offset of the shape center from the position of the {@link Transformable} ({@link #getOffsetX()},
 * {@link #getOffsetY()}), in meters, Y up, finite, {@code double}: the center of the box or the circle is
 * {@code (x + offsetX, y + offsetY)};</li>
 * <li>the layer ({@link #getLayer()}), an {@code int} bit set: the layers the object is in, one bit per layer, 32
 * layers;</li>
 * <li>the mask ({@link #getMask()}), an {@code int} bit set: the layers the object collides with;</li>
 * <li>the trigger flag ({@link #isTrigger()}): a trigger is an area that reports what enters and leaves it and never
 * blocks;</li>
 * <li>the swept flag ({@link #isSwept()}): a swept object is tested along its path of the step, from its previous
 * position, against the tiles and the other objects, so that a fast one does not pass through them (ADR-0210);</li>
 * <li>the role ({@link #getRole()}): {@link CollisionRole#NONE} for an object that blocks nothing, the default,
 * {@link CollisionRole#SOLID} for an object that blocks, carries and pushes the movers, {@link CollisionRole#PLATFORM}
 * for a one-way solid object (REQ-STD-016, ADR-0210), {@link CollisionRole#PUSHABLE} for a mover the other movers push
 * on X and stand on (REQ-STD-017).</li>
 * </ul>
 *
 * <p>
 * Two objects collide only if each mask includes the other's layer: {@code (maskA & layerB) != 0} and
 * {@code (maskB & layerA) != 0} (ADR-0030). A layer of {@code 0} collides with nothing.
 * </p>
 *
 * <p>
 * A new or reset instance has a box of size {@code 0} centered on the position (offset {@code (0, 0)}, ADR-0034), the
 * layer {@link #DEFAULT_LAYER} (bit 0), the mask {@link #ALL_LAYERS}, is not a trigger, is not swept and has the role
 * {@link CollisionRole#NONE}: the game sets the size it wants. A box of size {@code 0} overlaps only a box that
 * strictly contains its center.
 * </p>
 *
 * <p>
 * A circle collides with the other objects by its exact shape (the strict tests of
 * {@link com.b3dgs.lionengine.physics.Circle}), and with the solid tiles and the platforms by its bounding box: it is
 * pushed out of a tile as a box of its diameter, without rounded corners (ADR-0210).
 * </p>
 *
 * <p>
 * Interactions: {@link CollisionSystem} (slot {@value CollisionSystem#SLOT}) finds the overlapping pairs of the objects
 * having a {@link Collidable} and a {@link Transformable}, after {@link MovementSystem} has moved them, and reports the
 * pairs that start and stop overlapping to its {@link CollisionListener}s. Object versus object is detection only
 * between the objects of role {@link CollisionRole#NONE}: neither object is moved, trigger or not; a solid or platform
 * object blocks, carries and pushes the movers, a pushable object blocks them and is pushed by them, in the push-out
 * ({@link TilePushOut}), which never blocks a trigger. Registered in a world with {@link #TYPE}; instances are pooled
 * by the world and must not be kept after their removal. Runtime thread only.
 * </p>
 *
 * <p>
 * Memory: 72 bytes per instance on the desktop JVM (64-bit HotSpot, compressed class pointers), measured with the
 * per-thread allocation counter by {@code TraitMemoryTest} (ADR-0034); the pool also holds one reference per instance.
 * </p>
 *
 * @since 11.0.0
 */
public final class Collidable
{
    /** The layer of a new collidable: bit 0, the first of the 32 layers. */
    public static final int DEFAULT_LAYER = 1;
    /** Every layer: the mask of a new collidable, which collides with every layer. */
    public static final int ALL_LAYERS = -1;

    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Parameter of the radius. */
    private static final String PARAMETER_RADIUS = "radius";
    /** Parameter of the width. */
    private static final String PARAMETER_WIDTH = "width";
    /** Parameter of the height. */
    private static final String PARAMETER_HEIGHT = "height";
    /** Parameter of the role. */
    private static final String PARAMETER_ROLE = "role";
    /** The roles. */
    private static final CollisionRole[] ROLES = CollisionRole.values();

    /**
     * The trait type to register in a world: creates instances in the reset state, and resets them to it on removal.
     * Shared by every world, which each register it once.
     */
    public static final TraitType<Collidable> TYPE = new TraitType<>()
    {
        @Override
        public Collidable create()
        {
            return new Collidable();
        }

        @Override
        public void reset(Collidable trait)
        {
            trait.reset();
        }
    };

    /**
     * The factory of the registry id {@code lionengine:collidable} for object definition files
     * (REQ-RT-007, REQ-DEF-002, ADR-0137): register it with the storage of {@link #TYPE} in a
     * {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameters: {@code width} and {@code height} (m, positive or zero, finite, required for a box), or instead
     * {@code radius} (m, positive or zero, finite, for a circle; refused with a width or a height), {@code offsetX} and
     * {@code offsetY} (m, finite, {@code 0} by default), {@code layer} (an {@code int} bit set,
     * {@value #DEFAULT_LAYER} by default), {@code mask} (an {@code int} bit set, {@value #ALL_LAYERS} for every layer
     * by default; a bit 31 is the negative value), {@code trigger} and {@code swept} (booleans, {@code false} by
     * default), {@code role} (the name of a {@link CollisionRole} in lower case, {@code "none"} by default).
     * </p>
     *
     */
    public static final TraitFactory<Collidable> FACTORY = parameters ->
    {
        final double[] readShape = readShape(parameters);
        final double readOffsetX = Parameters.finite(parameters, "offsetX", 0.0);
        final double readOffsetY = Parameters.finite(parameters, "offsetY", 0.0);
        final int readLayer = parameters.getInt("layer", DEFAULT_LAYER);
        final int readMask = parameters.getInt("mask", ALL_LAYERS);
        final boolean readTrigger = parameters.getBoolean("trigger", false);
        final boolean readSwept = parameters.getBoolean("swept", false);
        final CollisionRole readRole = readRole(parameters);
        return trait ->
        {
            trait.setShape(readShape);
            trait.setOffset(readOffsetX, readOffsetY);
            trait.setLayer(readLayer);
            trait.setMask(readMask);
            trait.setTrigger(readTrigger);
            trait.setSwept(readSwept);
            trait.setRole(readRole);
        };
    };

    /** Full box width, in meters, twice the radius for a circle. */
    private double width;
    /** Full box height, in meters, twice the radius for a circle. */
    private double height;
    /** Circle radius, in meters, {@code 0} for a box. */
    private double radius;
    /** Circle flag. */
    private boolean circle;
    /** Horizontal offset of the box center from the position, in meters. */
    private double offsetX;
    /** Vertical offset of the box center from the position, in meters, Y up. */
    private double offsetY;
    /** Layers of the object, one bit per layer. */
    private int layer = DEFAULT_LAYER;
    /** Layers the object collides with, one bit per layer. */
    private int mask = ALL_LAYERS;
    /** Trigger flag. */
    private boolean trigger;
    /** Swept flag. */
    private boolean swept;
    /** Collision role. */
    private CollisionRole role = CollisionRole.NONE;

    /**
     * Creates a collidable in its reset state: a box of size {@code 0} on the position, layer {@link #DEFAULT_LAYER},
     * mask {@link #ALL_LAYERS}, neither a trigger nor swept, role {@link CollisionRole#NONE}.
     */
    public Collidable()
    {
        super();
    }

    /**
     * Returns the box width.
     *
     * @return The full width of the box, in meters, positive or zero; twice the radius for a circle.
     */
    public double getWidth()
    {
        return width;
    }

    /**
     * Returns the box height.
     *
     * @return The full height of the box, in meters, positive or zero; twice the radius for a circle.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Sets the box size: the shape becomes a box, its radius {@code 0}.
     *
     * @param width The full width of the box, in meters, positive or zero, finite.
     * @param height The full height of the box, in meters, positive or zero, finite.
     * @throws IllegalArgumentException If a size is negative, infinite or not a number; the shape is left unchanged.
     */
    public void setSize(double width, double height)
    {
        if (!isSize(width) || !isSize(height))
        {
            throw new IllegalArgumentException("Collidable size is negative or not finite: "
                                               + width
                                               + SEPARATOR
                                               + height);
        }
        this.width = width;
        this.height = height;
        radius = 0.0;
        circle = false;
    }

    /**
     * Tells whether the shape is a circle.
     *
     * @return {@code true} for a circle ({@link #setRadius(double)}), {@code false} for a box (the default).
     * @since 11.0.0
     */
    public boolean isCircle()
    {
        return circle;
    }

    /**
     * Returns the circle radius.
     *
     * @return The radius, in meters, positive or zero; {@code 0} for a box.
     * @since 11.0.0
     */
    public double getRadius()
    {
        return radius;
    }

    /**
     * Sets the circle radius: the shape becomes a circle, its width and height twice the radius (its bounding box).
     *
     * @param radius The radius, in meters, positive or zero, finite, and twice it finite.
     * @throws IllegalArgumentException If the radius is negative, infinite or not a number, or twice it is infinite;
     *             the shape is left unchanged.
     * @since 11.0.0
     */
    public void setRadius(double radius)
    {
        final double diameter = radius * 2.0;
        if (!isSize(radius) || !isSize(diameter))
        {
            throw new IllegalArgumentException("Collidable radius is negative or not finite: " + radius);
        }
        this.radius = radius;
        width = diameter;
        height = diameter;
        circle = true;
    }

    /**
     * Returns the horizontal offset of the box center.
     *
     * @return The offset from the position, in meters.
     */
    public double getOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the vertical offset of the box center.
     *
     * @return The offset from the position, in meters, Y up.
     */
    public double getOffsetY()
    {
        return offsetY;
    }

    /**
     * Sets the offset of the box center from the position of the {@link Transformable}.
     *
     * @param offsetX The horizontal offset, in meters, finite.
     * @param offsetY The vertical offset, in meters, Y up, finite.
     * @throws IllegalArgumentException If an offset is infinite or not a number; the offset is left unchanged.
     */
    public void setOffset(double offsetX, double offsetY)
    {
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY))
        {
            throw new IllegalArgumentException("Collidable offset is not finite: " + offsetX + SEPARATOR + offsetY);
        }
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    /**
     * Returns the layers of the object.
     *
     * @return The layer bit set, one bit per layer.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the layers of the object.
     *
     * @param layer The layer bit set, one bit per layer, usually one bit; {@code 0} collides with nothing.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the layers the object collides with.
     *
     * @return The mask bit set, one bit per layer.
     */
    public int getMask()
    {
        return mask;
    }

    /**
     * Sets the layers the object collides with.
     *
     * @param mask The mask bit set, one bit per layer, {@link #ALL_LAYERS} for every layer, {@code 0} for none.
     */
    public void setMask(int mask)
    {
        this.mask = mask;
    }

    /**
     * Tells whether the object is a trigger.
     *
     * @return {@code true} for an area that reports what enters and leaves it and never blocks.
     */
    public boolean isTrigger()
    {
        return trigger;
    }

    /**
     * Sets the trigger flag.
     *
     * @param trigger {@code true} for an area that reports what enters and leaves it and never blocks.
     */
    public void setTrigger(boolean trigger)
    {
        this.trigger = trigger;
    }

    /**
     * Tells whether the object is swept.
     *
     * @return {@code true} if the object is tested along its path of the step (ADR-0210): the tile push-out moves it
     *         from its previous position and stops it at the first solid shape or platform it meets, and the collision
     *         of objects keeps a pair it crossed during the step.
     * @since 11.0.0
     */
    public boolean isSwept()
    {
        return swept;
    }

    /**
     * Sets the swept flag: a swept object may move farther than half of the smallest box per step without passing
     * through a tile or another object (a shot); the others keep that bound (ADR-0030, ADR-0210).
     *
     * @param swept {@code true} to test the object along its path of the step.
     * @since 11.0.0
     */
    public void setSwept(boolean swept)
    {
        this.swept = swept;
    }

    /**
     * Returns the collision role.
     *
     * @return The role, {@link CollisionRole#NONE} for an object that blocks nothing.
     * @since 11.0.0
     */
    public CollisionRole getRole()
    {
        return role;
    }

    /**
     * Sets the collision role: {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM} for an object that blocks,
     * carries and pushes the movers, {@link CollisionRole#PUSHABLE} for a mover the other movers push, from the next
     * step of the collision system (ADR-0210).
     *
     * @param role The role.
     * @throws IllegalArgumentException If the role is {@code null}; the role is left unchanged.
     * @since 11.0.0
     */
    public void setRole(CollisionRole role)
    {
        if (role == null)
        {
            throw new IllegalArgumentException("Collision role is null");
        }
        this.role = role;
    }

    /**
     * Resets the fields: a box of size {@code 0} on the position, layer {@link #DEFAULT_LAYER}, mask
     * {@link #ALL_LAYERS}, neither a trigger nor swept, role {@link CollisionRole#NONE}.
     */
    private void reset()
    {
        width = 0.0;
        height = 0.0;
        radius = 0.0;
        circle = false;
        offsetX = 0.0;
        offsetY = 0.0;
        layer = DEFAULT_LAYER;
        mask = ALL_LAYERS;
        trigger = false;
        swept = false;
        role = CollisionRole.NONE;
    }

    /**
     * Reads the role: the name of a role in lower case.
     *
     * @param parameters The parameter object.
     * @return The role, {@link CollisionRole#NONE} when missing.
     */
    private static CollisionRole readRole(Configuration parameters)
    {
        final String name = parameters.getString(PARAMETER_ROLE, "none");
        for (final CollisionRole value : ROLES)
        {
            if (value.name().toLowerCase(Locale.ROOT).equals(name))
            {
                return value;
            }
        }
        throw parameters.createError(PARAMETER_ROLE, "Unknown collision role: " + name);
    }

    /**
     * Reads the shape: the radius of a circle, refused with a width or a height, or the size of a box.
     *
     * @param parameters The parameter object.
     * @return The radius, positive or zero, then {@link Double#NaN} twice for a circle; {@link Double#NaN}, then the
     *         width and the height for a box.
     */
    private static double[] readShape(Configuration parameters)
    {
        final double read = Parameters.positive(parameters, PARAMETER_RADIUS, Double.NaN);
        final double[] shape;
        if (Double.isNaN(read))
        {
            shape = new double[]
            {
                Double.NaN,
                Parameters.positive(parameters, PARAMETER_WIDTH),
                Parameters.positive(parameters, PARAMETER_HEIGHT)
            };
        }
        else if (Double.isNaN(parameters.getDouble(PARAMETER_WIDTH, Double.NaN))
                 && Double.isNaN(parameters.getDouble(PARAMETER_HEIGHT, Double.NaN)))
        {
            shape = new double[]
            {
                read, Double.NaN, Double.NaN
            };
        }
        else
        {
            throw parameters.createError(PARAMETER_RADIUS, "A radius with a width or a height");
        }
        return shape;
    }

    /**
     * Sets the shape read by {@link #readShape(Configuration)}.
     *
     * @param shape The radius, the width and the height, the radius {@link Double#NaN} for a box.
     */
    private void setShape(double[] shape)
    {
        if (Double.isNaN(shape[0]))
        {
            setSize(shape[1], shape[2]);
        }
        else
        {
            setRadius(shape[0]);
        }
    }

    /**
     * Tells whether a value is a valid box size.
     *
     * @param size The size.
     * @return {@code true} if positive or zero and finite.
     */
    private static boolean isSize(double size)
    {
        return size >= 0.0 && size < Double.POSITIVE_INFINITY;
    }

    /**
     * Tells whether this object and another one collide by their layers: each mask includes the other's layer.
     *
     * @param other The other collidable.
     * @return {@code true} if {@code (mask & other.layer) != 0} and {@code (other.mask & layer) != 0}.
     */
    boolean accepts(Collidable other)
    {
        return (mask & other.layer) != 0 && (other.mask & layer) != 0;
    }

    /**
     * Writes the world box of the object, the bounding box of a circle.
     *
     * @param transformable The position of the object.
     * @param box The box receiving the center {@code (x + offsetX, y + offsetY)} and the size.
     * @throws IllegalArgumentException If the position is not finite.
     */
    void toBox(Transformable transformable, Box box)
    {
        box.set(transformable.getX() + offsetX, transformable.getY() + offsetY, width, height);
    }
}
