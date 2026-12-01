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

/**
 * The side from which an object met another one, told from their boxes at the previous step: for example a fox
 * falling onto a monster comes from {@link #ABOVE} it, while running into it comes from its {@link #LEFT} or its
 * {@link #RIGHT} (REQ-STD-013, ADR-0136).
 *
 * <p>
 * {@link #of(Transformable, Collidable, Transformable, Collidable, double)} compares the boxes of the two objects at
 * their previous positions (captured by {@link TransformCaptureSystem} at the step start), each centered on
 * {@code (previousX + offsetX, previousY + offsetY)} with the size of its {@link Collidable}: the first object is
 * {@link #ABOVE} when its bottom was at or over the top of the other one, less the tolerance; else {@link #BELOW} when
 * its top was at or under the bottom of the other one, plus the tolerance; else {@link #LEFT} or {@link #RIGHT} when
 * its right side was at or left of the left side of the other one (or the opposite), with the same tolerance;
 * otherwise {@link #INSIDE}: the boxes already overlapped at the previous step. Above and below are tested first, so
 * an object arriving on a corner is a landing. Units: meters. Allocates nothing; a game calls it from a
 * {@link CollisionListener} or a system reading the pairs of {@link CollisionSystem}.
 * </p>
 *
 * @since 11.0.0
 */
public enum ContactSide
{
    /** The first object came from above the second one. */
    ABOVE,
    /** The first object came from below the second one. */
    BELOW,
    /** The first object came from the left of the second one. */
    LEFT,
    /** The first object came from the right of the second one. */
    RIGHT,
    /** The boxes already overlapped at the previous step. */
    INSIDE;

    /**
     * Returns the side from which an object met another one.
     *
     * @param first The position of the first object.
     * @param firstBox The box of the first object.
     * @param second The position of the second object.
     * @param secondBox The box of the second object.
     * @param tolerance How far into the other box a side may have been at the previous step and still count, in meters,
     *            at least {@code 0}: a forgiving stomp takes a few tenths.
     * @return The side of the first object.
     * @throws IllegalArgumentException If an argument is {@code null} or the tolerance is negative or not finite.
     */
    public static ContactSide of(Transformable first,
                                 Collidable firstBox,
                                 Transformable second,
                                 Collidable secondBox,
                                 double tolerance)
    {
        if (first == null || firstBox == null || second == null || secondBox == null)
        {
            throw new IllegalArgumentException("Position or box is null");
        }
        if (!Double.isFinite(tolerance) || tolerance < 0.0)
        {
            throw new IllegalArgumentException("Tolerance not positive and finite: " + tolerance);
        }
        final double firstY = first.getPreviousY() + firstBox.getOffsetY();
        final double secondY = second.getPreviousY() + secondBox.getOffsetY();
        final double firstHalfHeight = firstBox.getHeight() / 2.0;
        final double secondHalfHeight = secondBox.getHeight() / 2.0;
        final ContactSide side;
        if (firstY - firstHalfHeight >= secondY + secondHalfHeight - tolerance)
        {
            side = ABOVE;
        }
        else if (firstY + firstHalfHeight <= secondY - secondHalfHeight + tolerance)
        {
            side = BELOW;
        }
        else
        {
            side = horizontal(first, firstBox, second, secondBox, tolerance);
        }
        return side;
    }

    /**
     * Returns the side on X from which an object met another one.
     *
     * @param first The position of the first object.
     * @param firstBox The box of the first object.
     * @param second The position of the second object.
     * @param secondBox The box of the second object.
     * @param tolerance The tolerance, in meters.
     * @return {@link #LEFT}, {@link #RIGHT} or {@link #INSIDE}.
     */
    private static ContactSide horizontal(Transformable first,
                                          Collidable firstBox,
                                          Transformable second,
                                          Collidable secondBox,
                                          double tolerance)
    {
        final double firstX = first.getPreviousX() + firstBox.getOffsetX();
        final double secondX = second.getPreviousX() + secondBox.getOffsetX();
        final double firstHalfWidth = firstBox.getWidth() / 2.0;
        final double secondHalfWidth = secondBox.getWidth() / 2.0;
        final ContactSide side;
        if (firstX + firstHalfWidth <= secondX - secondHalfWidth + tolerance)
        {
            side = LEFT;
        }
        else if (firstX - firstHalfWidth >= secondX + secondHalfWidth - tolerance)
        {
            side = RIGHT;
        }
        else
        {
            side = INSIDE;
        }
        return side;
    }
}
