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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;

/**
 * The tile push-out of {@link CollisionSystem}: moves the objects out of the solid shapes of a {@link ShapeQuery}, one
 * axis after the other, lands the falling objects on the one-way platforms of another one and on the floor slopes of
 * a {@link SlopeQuery}, and writes their grounded flag (REQ-STD-010, REQ-MAP-008, REQ-MAP-009, REQ-STD-015,
 * REQ-STD-016, REQ-STD-018, ADR-0028, ADR-0030, decisions 6 and 7, ADR-0083, ADR-0132, ADR-0210, ADR-0263,
 * ADR-0476, ADR-0489).
 *
 * <p>
 * For each non-trigger object of its query (a {@link Transformable}, a {@link Collidable} and a {@link Movable}, none
 * of the excluded trait types), with its displacement of the step measured from its previous position:
 * </p>
 * <ol>
 * <li>X pass: the box at {@code (x, previousY)}; if the object moved right, every solid shape overlapping it puts the
 * box at the left of the leftmost one, if it moved left at the right of the rightmost one; no X displacement, no X
 * pass;</li>
 * <li>Y pass: the box at the resolved X and {@code y}; moving down, above the highest overlapping shape (the object is
 * then grounded), moving up, under the lowest one; no Y displacement, no Y pass;</li>
 * <li>platforms: moving down, a one-way platform overlapping the box of the Y pass whose top is at or under the bottom
 * of the box at the previous position, {@code (previousY + offsetY) - height / 2}, within {@value SolidPass#TOLERANCE}
 * m, counts as a shape of the Y pass (the object lands on the highest of all); a platform is never met on X, moving up
 * or by an object already lower than its top, so an object jumps through it from below and walks through it from the
 * sides;</li>
 * <li>a velocity component pointing into a shape that stopped the object is set to {@code 0};</li>
 * <li>the {@link Jumpable} of the object, if any, is grounded if and only if the Y pass pushed it up; with neither
 * shapes, platforms, slopes nor objects, nothing is pushed and the flags are not written;</li>
 * <li>each pass that stopped the object reports the side and the shape to the {@link TileContactListener}s, the shape
 * at the bound nearest to the center of the object on the other axis (ADR-0136).</li>
 * </ol>
 *
 * <p>
 * A pushed box ends exactly touching the shape, never overlapping it (the position is moved by the last ulps if the
 * {@code double} rounding would leave an overlap), so a resting object does not catch on the seams between floor tiles
 * in the next X pass. The shapes are found by the strict overlap of {@link Box#overlaps(Box)}: a box resting on a floor
 * touches it and does not overlap it, so a grounded object is the one gravity moved down into the floor during the
 * step.
 * </p>
 *
 * <p>
 * On X, a shape that enters the rows of a mover by at most {@value SolidPass#TOLERANCE} m at its top or at its bottom
 * does not stop it, whatever its kind: a mover placed on a floor or under a ceiling by a sum that rounds into it does
 * not take it for a wall (ADR-0476). A pushable pushed on X is stopped by the same rule, and a mover pushed or carried
 * is crushed only by what enters its rows further.
 * </p>
 *
 * <p>
 * On Y, a shape that enters the columns of a mover by at most the same tolerance at its left or at its right does not
 * stop it either, whatever its kind but a slope: a mover placed against a wall by a sum that rounds into it falls and
 * rises along this wall, and is not crushed by it (ADR-0489).
 * </p>
 *
 * <p>
 * A swept object ({@link Collidable#isSwept()}) whose box at its previous position overlaps no solid shape is moved
 * along its path instead of the two passes (ADR-0210): its box is swept from its previous position along its
 * displacement by a {@link TileSweep}; at the first contact it is put touching the shape on the axis of the normal
 * (never overlapping it, as above), its velocity component into the shape is set to {@code 0}, the contact is reported
 * with the side of the normal (a contact below grounds it), and the rest of its displacement on the other axis is swept
 * again from there, so it slides along the shape; at most two contacts, one per axis. With no contact its position is
 * left as is. A swept object overlapping a solid shape at its previous position is resolved by the two passes. One that
 * moves down from at most {@value SolidPass#TOLERANCE} m under the top of a platform or of a sided cell is swept from
 * that top, so it lands on it (ADR-0489).
 * </p>
 *
 * <p>
 * Solid and platform objects (ADR-0210): the objects of role {@link CollisionRole#SOLID} or {@link
 * CollisionRole#PLATFORM} are not pushed; first, {@link SolidPass} carries and pushes the movers (the non-trigger
 * objects of role {@link CollisionRole#NONE}) by the moving ones. Then each mover, in ascending ID, is resolved as
 * above, the solid objects that block it counting as solid shapes (on X, its carrier excepted) and the platform objects
 * as platforms (its carrier, or those whose top at the previous position is at or under its previous bottom). The
 * vertical displacement of a carried mover is measured from its previous Y plus the vertical displacement of its
 * carrier, so it lands on it; its horizontal one from its previous X, so a wall stops it. A mover pushed or carried
 * during the step meets in its vertical pass only the shapes on the side it moves toward from that reference, and is
 * reported crushed if it still overlaps a solid tile or a solid object other than its carrier. A mover lifted by an
 * object is grounded. Without solid, platform and pushable objects, the movers are resolved in the order of the query.
 * </p>
 *
 * <p>
 * Pushable objects (REQ-STD-017, ADR-0210): the objects of role {@link CollisionRole#PUSHABLE} are movers resolved
 * first, in ascending ID, the other pushables counting as solid objects; then they block the other movers as solid
 * objects at their current positions. In the X pass of a mover of role {@link CollisionRole#NONE}, each pushable its
 * box overlaps and that was beyond the side of its box at its previous position that it moves toward (within {@value
 * SolidPass#TOLERANCE} m) is first put against its box, then pushed back out of the solid shapes, the solid objects,
 * the other pushables and the other movers of role {@link CollisionRole#NONE} it overlaps there (ADR-0220: a mover
 * resolved at its current position, another one at its current X and its vertical reference), never behind its
 * position; the mover is then resolved against what still blocks it, and reported touching the first pushable put
 * against it if nothing does.
 * </p>
 *
 * <p>
 * Slopes (REQ-STD-018, ADR-0263), by {@link SlopePass}: the vertical reference of a mover is its previous Y plus the
 * displacement of its carrier, its horizontal move the distance from its previous X to its X after the X pass. In the
 * Y pass, moving down (or without vertical displacement for a mover grounded at the previous step), the slope surface
 * under its point that it lands on, climbs or descends to counts as a floor with the solid and platform tops, the
 * highest winning; a snap down extends the box of the pass down to the surface, so a solid shape, an object or a
 * platform on the way stops it first. Moving up, a mover stopped by no ceiling lands on a surface its point ends
 * under. In the X pass, the solid shapes a mover standing on a slope steps onto do not stop it. A pushable pushed on X
 * follows the slope under its point. A swept mover not grounded at the previous step casts its point against the
 * surfaces in its sweep; every swept mover then has the Y pass of its end position when slopes are set. Each allowance
 * uses the steepness {@code k} of its slope ({@link SlopePass#getSteepness(Slope)}): a mover that stood on a slope
 * steps onto the solid shapes and snaps down by {@code k} times half the width of its box plus its horizontal move,
 * {@code k} of the slope it stood on (REQ-STD-023, ADR-0424).
 * </p>
 *
 * <p>
 * Sided cells (REQ-MAP-021, REQ-STD-023, ADR-0424), by {@link SidePass}: a cell blocks a mover crossing one of its
 * solid sides from outside, the box of the mover beyond that side at its previous position. In the X pass, a solid left
 * side stops a mover moving right as a solid shape does, a solid right side one moving left; in the Y pass, a solid
 * bottom side stops a mover moving up, and a solid top side is a floor by the rule of the platforms. A swept mover
 * meets a sided cell only by one of its solid sides. A contact is reported with the box of the cell.
 * </p>
 *
 * <p>
 * This class holds the rules of the axes for the {@link Mover} resolved; the static shapes and their contacts are in
 * {@link TilePass}, the objects in {@link SolidPass}, the push of the pushables in {@link PushableShove} (ADR-0463).
 * </p>
 *
 * <p>
 * Allocates nothing per step once the buffers of the queries fit ({@link FoundBoxes}, a warm-up cost).
 * </p>
 */
final class TilePushOut
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The transformables. */
    private final TraitReader<Transformable> transformables;
    /** The collidables. */
    private final TraitReader<Collidable> collidables;
    /** The movables. */
    private final TraitReader<Movable> movables;
    /** The jumpables, {@code null} without the type. */
    private final TraitStorage<Jumpable> jumpables;
    /** The pushed objects, {@code null} without the type {@link Movable}, as their readers. */
    private final Query pushed;
    /** The mover resolved. */
    private final Mover mover = new Mover();
    /** The queried box. */
    private final Box box = new Box();
    /** The part of {@link #box} in which a shape stops the mover: its rows on X, its columns on Y. */
    private final Box inner = new Box();
    /** The static shapes. */
    private final TilePass tiles = new TilePass();
    /** The bodies seen as solid objects, {@code null} for none. */
    private SolidBodies bodies;
    /** The sweep of the swept objects. */
    private final TileSweep sweep = new TileSweep();
    /** The solid and platform objects. */
    private final SolidPass solidPass;
    /** The slopes of the static shapes. */
    private final SlopePass slopes = tiles.getSlopes();
    /** The push of the pushables, {@code null} without the type {@link Movable}. */
    private final PushableShove shove;

    /**
     * Creates the push-out, over the storages of the world: without the type {@link Movable} registered, there is no
     * mover and it does nothing; without {@link Jumpable}, it writes no grounded flag.
     *
     * @param world The world, with the types of {@link Transformable} and {@link Collidable} registered.
     * @param excluded The storages of the excluded trait types in the world, not kept.
     * @param cellSize The cell size of the grids of the solid and platform objects, in meters, positive and finite.
     * @throws IllegalArgumentException If the excluded set contains {@code null}, an included storage or a storage of
     *             another world, or the cell size is not positive and finite.
     */
    TilePushOut(World world, TraitStorage<?>[] excluded, double cellSize)
    {
        solidPass = new SolidPass(cellSize);
        jumpables = Storages.getOptional(world, Jumpable.TYPE);
        final TraitStorage<Movable> movableStorage = Storages.getOptional(world, Movable.TYPE);
        if (movableStorage == null)
        {
            pushed = null;
            transformables = null;
            collidables = null;
            movables = null;
            shove = null;
        }
        else
        {
            final TraitStorage<Transformable> transformableStorage = world.getStorage(Transformable.TYPE);
            final TraitStorage<Collidable> collidableStorage = world.getStorage(Collidable.TYPE);
            pushed = world.createQuery(new TraitStorage<?>[]
            {
                transformableStorage, collidableStorage, movableStorage
            }, excluded);
            transformables = transformableStorage.createReader(pushed);
            collidables = collidableStorage.createReader(pushed);
            movables = movableStorage.createReader(pushed);
            shove = new PushableShove(transformables, collidables, solidPass, tiles);
        }
    }

    /**
     * Returns the pushed objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Collidable}, a {@link Movable} and no
     *         excluded trait; the triggers among them are skipped. {@code null} without the type {@link Movable}.
     */
    Query getQuery()
    {
        return pushed;
    }

    /**
     * Returns the static shapes, whose queries {@link CollisionSystem} sets.
     *
     * @return The tile pass.
     */
    TilePass getTiles()
    {
        return tiles;
    }

    /**
     * Returns the bodies seen as solid objects.
     *
     * @return The bodies, {@code null} for none.
     */
    SolidBodies getSolidBodies()
    {
        return bodies;
    }

    /**
     * Sets the bodies seen as solid objects.
     *
     * @param bodies The bodies, {@code null} for none.
     */
    void setSolidBodies(SolidBodies bodies)
    {
        this.bodies = bodies;
    }

    /**
     * Carries and pushes the movers by the moving solid and platform objects, then pushes every mover out of the solid
     * shapes and objects, lands it on the platforms and the slopes, writes its grounded flag and reports it if crushed;
     * does nothing without shapes, platforms, slopes and solid or platform objects, nor without movers (the system
     * then refuses the shapes).
     *
     * @param colliding The colliding objects, among which the solid and platform objects are.
     * @param collidingTransformables The transformables of the colliding objects.
     * @param collidingCollidables The collidables of the colliding objects.
     * @throws IllegalArgumentException If the position of a pushed object or of a solid object is not finite.
     */
    void update(Query colliding,
                TraitReader<Transformable> collidingTransformables,
                TraitReader<Collidable> collidingCollidables)
    {
        final boolean objects = pushed != null
                                && solidPass.prepare(colliding,
                                                     collidingTransformables,
                                                     collidingCollidables,
                                                     pushed,
                                                     transformables,
                                                     collidables,
                                                     bodies);
        if (!tiles.isSet() && !objects)
        {
            return;
        }
        solidPass.move(pushed, transformables, collidables);
        final int count = pushed.getCount();
        for (int rank = 0; rank < count; rank++)
        {
            final int position = solidPass.getPosition(rank);
            final Collidable collidable = collidables.get(position);
            if (SolidPass.isMover(collidable))
            {
                resolve(position, collidable);
            }
        }
    }

    /**
     * Pushes a mover out of the solid shapes and objects, lands it on the platforms and the slopes, writes its
     * grounded flag and reports it if crushed. A swept mover ends on the slopes by the vertical pass of its end
     * position, as a mover grounded at the previous step if grounded before or by its sweep.
     *
     * @param position The query position of the mover.
     * @param collidable The shape of the mover.
     */
    private void resolve(int position, Collidable collidable)
    {
        final long id = pushed.getId(position);
        final Transformable transformable = transformables.get(position);
        final Jumpable jumpable = Storages.find(jumpables, id);
        mover.set(position, id, transformable, collidable, movables.get(position));
        mover.setCarriedY(solidPass.getCarriedY(position));
        if (jumpable != null && jumpable.isGrounded())
        {
            stand();
        }
        boolean grounded;
        if (collidable.isSwept() && !solidPass.isCarried(position) && isClear())
        {
            grounded = sweep();
            if (slopes.isSet())
            {
                mover.setGrounded(mover.isGrounded() || grounded);
                grounded |= pushY();
            }
        }
        else
        {
            pushX();
            grounded = pushY();
        }
        solidPass.update(position, transformable, collidable);
        if (jumpable != null)
        {
            jumpable.setGrounded(grounded || solidPass.isLifted(position));
        }
        crush();
    }

    /**
     * Marks the mover grounded at the previous step, with the steepness of the slope its point stood on, if any.
     */
    private void stand()
    {
        final Collidable collidable = mover.getCollidable();
        final double x = mover.getTransformable().getPreviousX() + collidable.getOffsetX();
        mover.setGrounded(true);
        if (slopes.isOn(x, mover.getStartMinY(), collidable.getWidth()))
        {
            mover.setSteepness(slopes.getSteepness());
        }
    }

    /**
     * Reports the mover crushed if pushed or carried during the step and still overlapping, at its resolved position, a
     * solid shape or a solid object other than its carrier in its rows and its columns ({@link #toRows(Box, Box)},
     * {@link #toColumns(Box, Box)}).
     */
    private void crush()
    {
        final int position = mover.getPosition();
        if (solidPass.isPushed(position))
        {
            mover.toBox(box);
            toRows(box, inner);
            toColumns(inner, inner);
            if (tiles.overlaps(inner) || solidPass.findSolids(box, inner, mover.getCollidable(), position, true) > 0)
            {
                solidPass.crushed(mover.getId(), position);
            }
        }
    }

    /**
     * Tells whether the box of the mover at its previous position overlaps no solid shape nor solid object.
     *
     * @return {@code true} if nothing solid overlaps it.
     */
    private boolean isClear()
    {
        final Transformable transformable = mover.getTransformable();
        final Collidable collidable = mover.getCollidable();
        box.set(transformable.getPreviousX() + collidable.getOffsetX(),
                transformable.getPreviousY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        return !tiles.overlaps(box) && solidPass.findSolids(box, box, collidable, mover.getPosition(), false) == 0;
    }

    /**
     * Moves the mover, swept, along its path from its previous position, stopping it at the first shapes it meets, at
     * most one contact per axis, and sliding it on the other axis. A mover not grounded at the previous step also casts
     * its point against the slopes (at most one slope contact, a contact below); one standing on a slope does not meet
     * the solid shapes it steps onto ({@link #stepTop()}).
     *
     * @return {@code true} if a contact below stopped it.
     */
    private boolean sweep()
    {
        final Transformable transformable = mover.getTransformable();
        sweep.begin(transformable.getPreviousX(),
                    transformable.getPreviousY(),
                    transformable.getX(),
                    transformable.getY());
        sweep.setStep(stepTop());
        boolean cast = !mover.isGrounded() && slopes.isSet();
        boolean grounded = false;
        boolean stopped = false;
        for (int i = 0; i < 2 && sweep.isMoving(); i++)
        {
            final Box start = sweep.start(mover.getCollidable());
            sweep.test(tiles);
            solidPass.sweep(sweep, mover.getCollidable(), mover.getPosition());
            final double limit = sweep.isMet() ? sweep.getHit().getFraction() : Double.POSITIVE_INFINITY;
            final double landing = cast ? slopes.cast(start, sweep.getDx(), sweep.getDy()) : Double.POSITIVE_INFINITY;
            if (landing < limit)
            {
                land(landing);
                cast = false;
                grounded = true;
            }
            else if (sweep.isMet())
            {
                grounded |= hit();
            }
            else
            {
                break;
            }
            stopped = true;
        }
        if (stopped)
        {
            sweep.end(transformable);
        }
        return grounded;
    }

    /**
     * Puts the mover, swept, on the slope its point met: its point on the surface, its downward velocity set to
     * {@code 0}, the contact below reported with the box of the slope; the rest of its horizontal displacement is swept
     * again.
     *
     * @param fraction The fraction of the displacement of the last sweep at the contact, in {@code [0, 1]}.
     */
    private void land(double fraction)
    {
        final double x = sweep.getPathX() + fraction * sweep.getDx();
        final double surface = slopes.getSurfaceY(x + mover.getCollidable().getOffsetX());
        sweep.slide(fraction, true, mover.place(MoverSide.FLOOR, surface));
        TileSweep.stop(mover.getMovable(), MoverSide.FLOOR);
        tiles.reportSlope(mover.getId());
    }

    /**
     * Stops the mover, swept, at the contact of its last sweep: against the shape on the axis of the normal, its
     * velocity component into it set to {@code 0}, the contact reported; the rest of its displacement on the other axis
     * is swept again.
     *
     * @return {@code true} for a contact below.
     */
    private boolean hit()
    {
        final MoverSide side = TileSweep.getSide(sweep.getHit());
        TileSweep.stop(mover.getMovable(), side);
        if (sweep.getObject() == SolidObjects.NONE)
        {
            tiles.getListeners().contact(mover.getId(), side, sweep.getShape());
        }
        else
        {
            solidPass.report(mover.getId(), sweep.getObject(), side);
        }
        final double placed = mover.place(side, getBound(sweep.getShape(), side));
        sweep.slide(sweep.getHit().getFraction(), Mover.isVertical(side), placed);
        return side == MoverSide.FLOOR;
    }

    /**
     * Returns the bound of a shape that stops a side of a mover.
     *
     * @param shape The shape.
     * @param side The side of the mover.
     * @return The bound, in meters.
     */
    private static double getBound(Box shape, MoverSide side)
    {
        return switch (side)
        {
            case FLOOR -> shape.getMaxY();
            case CEILING -> shape.getMinY();
            case RIGHT -> shape.getMinX();
            case LEFT -> shape.getMaxX();
        };
    }

    /**
     * Pushes the mover out of the shapes and the solid objects on X, its box at its vertical reference; a pushable it
     * ends touching with no solid shape nor object blocking it is reported as its contact.
     */
    private void pushX()
    {
        final double x = mover.getTransformable().getX();
        final double previousX = mover.getTransformable().getPreviousX();
        if (Double.compare(x, previousX) == 0)
        {
            return;
        }
        final boolean right = x > previousX;
        final int pushable = findObjects(right);
        final double limit = getWall(right);
        final MoverSide side = right ? MoverSide.RIGHT : MoverSide.LEFT;
        final long id = mover.getId();
        if (pushable != SolidObjects.NONE && !tiles.hasSolid())
        {
            solidPass.report(id, pushable, side);
        }
        if (Double.isFinite(limit))
        {
            final double velocityX = mover.getMovable().getVelocityX();
            final double center = box.getY();
            mover.stop(side, limit);
            tiles.report(id, side, limit, center);
            solidPass.report(id, side, limit, center);
            final boolean pusher = mover.getCollidable().getRole() == CollisionRole.NONE;
            if (pusher && solidPass.push(id, velocityX, limit, box))
            {
                mover.getMovable().setVelocity(velocityX, mover.getMovable().getVelocityY());
            }
        }
    }

    /**
     * Finds the solid objects that block the mover on X, its box at its end X and its vertical reference, written in
     * {@link #box}, its rows in {@link #inner}; a mover of role {@link CollisionRole#NONE} first pushes the pushables
     * it walks into ({@link PushableShove}).
     *
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The first pushable the mover ends touching, with no object blocking it, {@link SolidObjects#NONE} if
     *         none.
     */
    private int findObjects(boolean right)
    {
        final int position = mover.getPosition();
        final Collidable collidable = mover.getCollidable();
        box.set(mover.getTransformable().getX() + collidable.getOffsetX(),
                mover.getReferenceY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        toRows(box, inner);
        solidPass.findSolids(box, inner, collidable, position, true);
        final int objects = solidPass.keepAhead(position, false, right);
        int pushable = SolidObjects.NONE;
        if (objects > 0 && collidable.getRole() == CollisionRole.NONE)
        {
            pushable = shove.push(mover, box, right);
            solidPass.findSolids(box, inner, collidable, position, true);
            if (solidPass.keepAhead(position, false, right) > 0)
            {
                pushable = SolidObjects.NONE;
            }
        }
        return pushable;
    }

    /**
     * Returns the side that stops the mover on X, its box in {@link #box}: the nearest one of the static shapes, but
     * the solid ones a mover standing on a slope steps onto ({@link #stepTop()}), and of the objects found.
     *
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The side, in meters, infinite if nothing blocks the mover.
     */
    private double getWall(boolean right)
    {
        final double wall = tiles.wall(box, mover, stepTop(), right);
        final FoundBoxes objects = solidPass.getSeen();
        return right ? Math.min(wall, objects.lowest(false, Double.NEGATIVE_INFINITY))
                     : Math.max(wall, objects.highest(false, Double.POSITIVE_INFINITY));
    }

    /**
     * Returns the highest top of the solid shapes the mover steps onto on X: a mover grounded at the previous step
     * whose point, the middle of the bottom of its box, stood on a slope at its reference ({@link
     * Mover#getSteepness()}) is not stopped on X by a solid shape whose top is at most the steepness of that slope
     * times half the width of its box plus its horizontal move, plus {@value SlopePass#TOLERANCE} m above its bottom
     * there (ADR-0263, ADR-0424).
     *
     * @return The highest top stepped onto, in meters, {@link Double#NEGATIVE_INFINITY} for none.
     */
    private double stepTop()
    {
        final double steepness = mover.getSteepness();
        double top = Double.NEGATIVE_INFINITY;
        if (steepness > 0.0)
        {
            final double span = mover.getCollidable().getWidth() * HALF + mover.getMoveX();
            top = mover.getStartMinY() + steepness * span + SlopePass.TOLERANCE;
        }
        return top;
    }

    /**
     * Pushes the mover out of the shapes and the solid objects on Y, its box at its resolved X, and lands it on the
     * platforms and the slopes it falls onto; its displacement measured from its vertical reference ({@link
     * Mover#getReferenceY()}). A mover grounded at the previous step without vertical displacement is resolved as
     * moving down when slopes are set, so it climbs and descends them.
     *
     * @return {@code true} if the mover was pushed up (a contact below).
     */
    private boolean pushY()
    {
        final double y = mover.getTransformable().getY();
        final double referenceY = mover.getReferenceY();
        final boolean resting = Double.compare(y, referenceY) == 0 && mover.isGrounded() && slopes.isSet();
        boolean grounded = false;
        if (y < referenceY || resting)
        {
            grounded = fall();
        }
        else if (y > referenceY)
        {
            grounded = rise();
        }
        return grounded;
    }

    /**
     * Puts the mover, moving down, on the highest floor its box at the end position overlaps: the solid shapes and
     * objects and the platforms whose top is at or under its previous bottom, in its columns ({@link #toColumns(Box,
     * Box)}), and the slope surface under its point; a snap down to a slope extends the box down to the surface, so it
     * stops on a solid shape or a platform on its way, and a mover that stood on a slope extends it down by its snap
     * reach ({@link Mover#getReach()}), so it snaps down onto the floor at the low end of a slope too.
     *
     * @return {@code true} if a floor was found (a contact below).
     */
    private boolean fall()
    {
        final int position = mover.getPosition();
        final double bottom = mover.getStartMinY();
        mover.toBox(box);
        final double surface = slopes.floor(box, bottom, mover.getMoveX(), mover.isGrounded(), mover.getSteepness());
        extend(surface);
        toColumns(box, inner);
        solidPass.findSolids(box, inner, mover.getCollidable(), position, false);
        solidPass.keepAhead(position, true, false);
        final double under = solidPass.isPushed(position)
                ? bottom + solidPass.getLowered(position) + SolidPass.TOLERANCE
                : Double.POSITIVE_INFINITY;
        solidPass.addPlatforms(inner, mover.getCollidable(), position, bottom);
        final double floor = Math.max(tiles.floor(box, under, bottom), solidPass.getSeen().highest(true, under));
        final double top = Math.max(floor, surface);
        final boolean grounded = top > Double.NEGATIVE_INFINITY;
        if (grounded)
        {
            mover.stop(MoverSide.FLOOR, top);
            if (surface > floor)
            {
                tiles.reportSlope(mover.getId());
            }
            else
            {
                tiles.reportFloor(mover.getId(), top, box.getX(), under, bottom);
                solidPass.report(mover.getId(), MoverSide.FLOOR, top, box.getX());
            }
        }
        return grounded;
    }

    /**
     * Extends {@link #box} down by the snap reach of the mover, and to a slope surface under it.
     *
     * @param surface The slope surface under the point of the mover, in meters, {@link Double#NEGATIVE_INFINITY} if
     *            none.
     */
    private void extend(double surface)
    {
        final double extended = box.getMinY() - mover.getReach();
        final double low = surface > Double.NEGATIVE_INFINITY ? Math.min(extended, surface) : extended;
        if (low < box.getMinY())
        {
            final double top = box.getMaxY();
            box.set(box.getX(), (low + top) * HALF, box.getWidth(), top - low);
        }
    }

    /**
     * Puts the mover, moving up, under the lowest solid shape or object its box at the end position overlaps in its
     * columns ({@link #toColumns(Box, Box)}); with none, on the slope surface under its point that it met from above
     * (its path shallower than the slope).
     *
     * @return {@code true} if a slope stopped it (a contact below).
     */
    private boolean rise()
    {
        final int position = mover.getPosition();
        mover.toBox(box);
        final double surface = slopes.floor(box, mover.getStartMinY(), mover.getMoveX(), false, mover.getSteepness());
        toColumns(box, inner);
        solidPass.findSolids(box, inner, mover.getCollidable(), position, false);
        solidPass.keepAhead(position, true, true);
        final double center = box.getX();
        final double start = mover.getStartMaxY();
        final double over = solidPass.isPushed(position) ? start - SolidPass.TOLERANCE : Double.NEGATIVE_INFINITY;
        final double limit = Math.min(tiles.ceiling(box, over, start), solidPass.getSeen().lowest(true, over));
        final boolean blocked = limit < Double.POSITIVE_INFINITY;
        final boolean landed = !blocked && surface > Double.NEGATIVE_INFINITY;
        if (blocked)
        {
            mover.stop(MoverSide.CEILING, limit);
            tiles.report(mover.getId(), MoverSide.CEILING, limit, center);
            solidPass.report(mover.getId(), MoverSide.CEILING, limit, center);
        }
        else if (landed)
        {
            mover.stop(MoverSide.FLOOR, surface);
            tiles.reportSlope(mover.getId());
        }
        return landed;
    }

    /**
     * Adds a tile contact listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(TileContactListener listener)
    {
        tiles.getListeners().add(listener);
    }

    /**
     * Removes a tile contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeListener(TileContactListener listener)
    {
        tiles.getListeners().remove(listener);
    }

    /**
     * Adds a solid contact listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addSolidListener(SolidContactListener listener)
    {
        solidPass.addListener(listener);
    }

    /**
     * Removes a solid contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeSolidListener(SolidContactListener listener)
    {
        solidPass.removeListener(listener);
    }

    /**
     * Writes the rows of a box in which a shape stops its move on X: the box less {@value SolidPass#TOLERANCE} m at its
     * top and at its bottom, without height for a box lower than both (ADR-0476).
     *
     * @param box The box.
     * @param rows The box written.
     */
    static void toRows(Box box, Box rows)
    {
        final double height = Math.max(box.getHeight() - 2.0 * SolidPass.TOLERANCE, 0.0);
        rows.set(box.getX(), box.getY(), box.getWidth(), height);
    }

    /**
     * Writes the columns of a box in which a shape stops its move on Y: the box less {@value SolidPass#TOLERANCE} m at
     * its left and at its right, without width for a box narrower than both (ADR-0489).
     *
     * @param box The box.
     * @param columns The box written, possibly the same.
     */
    static void toColumns(Box box, Box columns)
    {
        final double width = Math.max(box.getWidth() - 2.0 * SolidPass.TOLERANCE, 0.0);
        columns.set(box.getX(), box.getY(), width, box.getHeight());
    }

    /**
     * Returns the position putting the upper bound of a box at or under a limit, as close as the {@code double} values
     * allow.
     *
     * @param limit The limit, in meters.
     * @param offset The offset of the box center from the position, in meters.
     * @param half The half size of the box, in meters.
     * @return The position, whose box bound {@code (position + offset) + half} is not greater than the limit.
     */
    static double below(double limit, double offset, double half)
    {
        double position = limit - half - offset;
        while (position + offset + half > limit)
        {
            position = Math.nextAfter(position, Double.NEGATIVE_INFINITY);
        }
        return position;
    }

    /**
     * Returns the position putting the lower bound of a box at or over a limit, as close as the {@code double} values
     * allow.
     *
     * @param limit The limit, in meters.
     * @param offset The offset of the box center from the position, in meters.
     * @param half The half size of the box, in meters.
     * @return The position, whose box bound {@code (position + offset) - half} is not lower than the limit.
     */
    static double above(double limit, double offset, double half)
    {
        double position = limit + half - offset;
        while (position + offset - half < limit)
        {
            position = Math.nextUp(position);
        }
        return position;
    }
}
