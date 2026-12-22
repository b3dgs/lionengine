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

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Standard trait: how far an object is, the third coordinate of its place in a world drawn in depth (REQ-DEPTH-004,
 * ADR-0011, ADR-0014, ADR-0034, ADR-0250, ADR-0254).
 *
 * <p>
 * Data only, no logic. Fields, all {@code double}:
 * </p>
 * <ul>
 * <li>the depth ({@link #getZ()}), in meters, growing <b>away</b> from the viewer: the third coordinate of the object
 * center, beside the X (to the right) and the Y (up) of its {@link Transformable};</li>
 * <li>the previous depth ({@link #getPreviousZ()}): the depth at the start of the current step, written by
 * {@link DepthCaptureSystem} before any other system runs. Drawing shows the depth between the two,
 * {@link #getZ(double)}, with the interpolation factor {@code alpha} of the loop, as for the
 * position of a {@link Transformable}; such a presentation value never feeds the simulation;</li>
 * <li>the anchor ({@link #getAnchorX()}, {@link #getAnchorY()}): the point of the picture of the object that is drawn
 * on its position, as fractions of that picture from its top-left corner, Y down as in an image. {@code (0.5, 0.5)},
 * the default, is its center, since the position of a {@link Transformable} is the center of the object;
 * {@code (0.5, 1)} is the middle of its bottom, for an object placed by its feet.</li>
 * </ul>
 *
 * <p>
 * A new or reset instance is at the depth {@code 0}, its previous depth too, with the anchor at the center. A game
 * that puts an object at its depth at its creation, or moves it at once to another one, calls {@link #place(double)},
 * which sets the previous depth too, so that the frames drawn before the next capture do not slide the object from its
 * old depth.
 * </p>
 *
 * <p>
 * Interactions: nothing of the engine moves the depth. A game moves it with a tween or with a system of its own,
 * between the capture (slot {@value DepthCaptureSystem#SLOT}) and the collision slots; the standard movement and the
 * collisions stay in the plane, and a game that wants a collision along the depth compares the depths itself. The
 * feed of a depth layer ({@code DepthObjects}, in {@code composition}) reads the trait with the {@link Transformable}
 * of the object and draws its sprite at that place, with the size and in the order its depth gives. Registered in a
 * world with {@link #TYPE}; instances are pooled by the world and must not be kept after their removal. Runtime thread
 * only.
 * </p>
 *
 * <p>
 * Example, an asteroid coming from 300 m away at 60 m/s, with {@code depths} the storage of {@link #TYPE} in the
 * world (each world registers the type once, and adds a {@link DepthCaptureSystem} at its slot):
 * </p>
 *
 * <pre>{@code
 * long asteroid = world.create();
 * transformables.add(asteroid).place(2.0, 1.0);          // meters, X to the right, Y up
 * depths.add(asteroid).place(300.0);                     // meters, away from the viewer
 *
 * // in a system of the game, at each step:
 * Depth moved = depths.get(asteroid);
 * moved.setZ(moved.getZ() - 60.0 * stepSeconds);
 * }</pre>
 *
 * <p>
 * Memory: 48 bytes per instance on the desktop JVM (64-bit HotSpot, compressed class pointers), measured with the
 * per-thread allocation counter by {@code DepthTest} (ADR-0034); the pool also holds one reference per instance.
 * </p>
 *
 * @since 11.0.0
 */
public final class Depth
{
    /** Anchor of a new or reset instance on both axes: the center of the picture. */
    public static final double DEFAULT_ANCHOR = 0.5;

    /** The registry id of the trait in the object definition files, given to {@link #FACTORY} (ADR-0463). */
    public static final String ID = "lionengine:depth";

    /**
     * The trait type to register in a world: creates instances at the depth {@code 0} with the anchor at the center,
     * and resets them to that state on removal. Shared by every world, which each register it once.
     */
    public static final TraitType<Depth> TYPE = new TraitType<>()
    {
        @Override
        public Depth create()
        {
            return new Depth();
        }

        @Override
        public void reset(Depth trait)
        {
            trait.z = 0.0;
            trait.previousZ = 0.0;
            trait.anchorX = DEFAULT_ANCHOR;
            trait.anchorY = DEFAULT_ANCHOR;
        }
    };

    /**
     * The factory of the registry id {@code lionengine:depth} for object definition files (REQ-RT-007, REQ-DEF-002,
     * ADR-0137): register it with the storage of {@link #TYPE} in a {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameters: {@code z} (m, finite, {@code 0} by default), {@code anchorX} and {@code anchorY} (fractions of the
     * picture, finite, {@value #DEFAULT_ANCHOR} by default). The previous depth is set equal to the depth, so that an
     * object created at a depth is not interpolated from {@code 0}; it is not a parameter.
     * </p>
     *
     */
    public static final TraitFactory<Depth> FACTORY = new DepthFactory();

    /** Depth of the center, in meters, away from the viewer. */
    private double z;
    /** Depth of the center at the start of the step, in meters. */
    private double previousZ;
    /** Horizontal anchor, a fraction of the picture from its left edge. */
    private double anchorX = DEFAULT_ANCHOR;
    /** Vertical anchor, a fraction of the picture from its top edge. */
    private double anchorY = DEFAULT_ANCHOR;

    /**
     * Creates a depth in its reset state: at {@code 0}, the anchor at the center.
     */
    public Depth()
    {
        super();
    }

    /**
     * Returns the depth of the center.
     *
     * @return The depth, in meters, growing away from the viewer.
     */
    public double getZ()
    {
        return z;
    }

    /**
     * Returns the depth of the center to draw in a frame, between the start and the end of the last step (ADR-0463).
     *
     * @param alpha The interpolation factor of the frame, in {@code [0, 1]}.
     * @return The depth, in meters: exactly {@link #getPreviousZ()} at {@code 0} and {@link #getZ()} at {@code 1}.
     */
    public double getZ(double alpha)
    {
        return Transformable.interpolate(previousZ, z, alpha);
    }

    /**
     * Puts the object at a depth without a move: sets the depth and the previous depth (ADR-0463). For an object just
     * created or moved at once to another depth; {@link #setZ(double)} moves it.
     *
     * @param z The depth, in meters, growing away from the viewer, finite.
     * @throws IllegalArgumentException If the depth is not finite; nothing is changed.
     */
    public void place(double z)
    {
        setZ(z);
        capture();
    }

    /**
     * Sets the depth of the center; the previous depth is unchanged.
     *
     * @param z The depth, in meters, growing away from the viewer, finite.
     * @throws IllegalArgumentException If the depth is not finite; nothing is changed.
     */
    public void setZ(double z)
    {
        this.z = finite(z);
    }

    /**
     * Returns the depth of the center at the start of the step.
     *
     * @return The previous depth, in meters.
     */
    public double getPreviousZ()
    {
        return previousZ;
    }

    /**
     * Sets the previous depth alone, overwritten by {@link DepthCaptureSystem} at the start of the next step. To put an
     * object at a depth, use {@link #place(double)}.
     *
     * @param previousZ The previous depth, in meters, finite.
     * @throws IllegalArgumentException If the depth is not finite; nothing is changed.
     */
    public void setPreviousZ(double previousZ)
    {
        this.previousZ = finite(previousZ);
    }

    /**
     * Returns the horizontal anchor.
     *
     * @return The fraction of the width of the picture, from its left edge, of the point drawn on the position.
     */
    public double getAnchorX()
    {
        return anchorX;
    }

    /**
     * Returns the vertical anchor.
     *
     * @return The fraction of the height of the picture, from its top edge, of the point drawn on the position.
     */
    public double getAnchorY()
    {
        return anchorY;
    }

    /**
     * Sets the anchor: the point of the picture of the object that is drawn on its position. A fraction outside
     * {@code [0, 1]} is a point outside the picture, and is allowed.
     *
     * @param anchorX The fraction of the width of the picture, from its left edge, finite.
     * @param anchorY The fraction of the height of the picture, from its top edge, finite.
     * @throws IllegalArgumentException If a fraction is not finite; nothing is changed.
     */
    public void setAnchor(double anchorX, double anchorY)
    {
        final double checkedX = finite(anchorX);
        final double checkedY = finite(anchorY);
        this.anchorX = checkedX;
        this.anchorY = checkedY;
    }

    /**
     * Copies the depth into the previous depth.
     */
    void capture()
    {
        previousZ = z;
    }

    /**
     * Checks that a value is finite.
     *
     * @param value The value.
     * @return The value.
     * @throws IllegalArgumentException If the value is not a number or is infinite.
     */
    private static double finite(double value)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException("Value not finite: " + value);
        }
        return value;
    }
}
