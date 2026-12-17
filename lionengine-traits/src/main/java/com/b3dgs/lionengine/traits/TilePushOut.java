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
 * REQ-STD-016, REQ-STD-018, ADR-0028, ADR-0030, decisions 6 and 7, ADR-0083, ADR-0132, ADR-0210, ADR-0263).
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
 * of the box at the previous position, {@code (previousY + offsetY) - height / 2}, counts as a shape of the Y pass
 * (the object lands on the highest of all); a platform is never met on X, moving up or by an object already lower
 * than its top, so an object jumps through it from below and walks through it from the sides;</li>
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
 * A swept object ({@link Collidable#isSwept()}) whose box at its previous position overlaps no solid shape is moved
 * along its path instead of the two passes (ADR-0210): its box is swept from its previous position along its
 * displacement by a {@link TileSweep}; at the first contact it is put touching the shape on the axis of the normal
 * (never overlapping it, as above), its velocity component into the shape is set to {@code 0}, the contact is reported
 * with the side of the normal (a contact below grounds it), and the rest of its displacement on the other axis is swept
 * again from there, so it slides along the shape; at most two contacts, one per axis. With no contact its position is
 * left as is. A swept object overlapping a solid shape at its previous position is resolved by the two passes.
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
 * {@code k} of the slope it stood on (REQ-STD-023, ADR-0423).
 * </p>
 *
 * <p>
 * Sided cells (REQ-MAP-021, REQ-STD-023, ADR-0423), by {@link SidePass}: a cell blocks a mover crossing one of its
 * solid sides from outside, the box of the mover beyond that side at its previous position. In the X pass, a solid left
 * side stops a mover moving right as a solid shape does, a solid right side one moving left; in the Y pass, a solid
 * bottom side stops a mover moving up, and a solid top side is a floor by the rule of the platforms. A swept mover
 * meets a sided cell only by one of its solid sides. A contact is reported with the box of the cell.
 * </p>
 *
 * <p>
 * Allocates nothing per step: the result buffer of the queries starts empty and grows to
 * {@code max(count, 2 * length)} boxes when a query returns more shapes than it holds (a warm-up cost), then the query
 * is repeated.
 * </p>
 */
final class TilePushOut
{
    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];
    /** No listener. */
    private static final TileContactListener[] NO_LISTENERS = new TileContactListener[0];
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The transformables. */
    private final TraitReader<Transformable> transformables;
    /** The collidables. */
    private final TraitReader<Collidable> collidables;
    /** The movables. */
    private final TraitReader<Movable> movables;
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables;
    /** The pushed objects. */
    private final Query pushed;
    /** The queried box. */
    private final Box box = new Box();
    /** The solid shapes found. */
    private Box[] solids = NO_BOXES;
    /** The platforms found. */
    private Box[] platformBoxes = NO_BOXES;
    /** The solid shapes, {@code null} for none. */
    private ShapeQuery tiles;
    /** The one-way platforms, {@code null} for none. */
    private ShapeQuery platforms;
    /** The bodies seen as solid objects, {@code null} for none. */
    private SolidBodies bodies;
    /** The platforms found by the last query. */
    private int platformCount;
    /** The solid shapes found by the last {@link #findX(int, long, double, double, double, Collidable)}. */
    private int tileCount;
    /** The shape reported to the listeners. */
    private final Box contact = new Box();
    /** The box of a mover that may stop a pushable. */
    private final Box blocker = new Box();
    /** The sweep of the swept objects. */
    private final TileSweep sweep = new TileSweep();
    /** The solid and platform objects. */
    private final SolidPass solidPass;
    /** The slopes. */
    private final SlopePass slopes = new SlopePass();
    /** The sided cells. */
    private final SidePass sides = new SidePass();
    /** The box of a slope reported to the listeners. */
    private final Box cell = new Box();
    /** The horizontal reference of the mover resolved: its previous X, in meters. */
    private double referenceX;
    /** The vertical reference of the mover resolved: its previous Y plus the displacement of its carrier, in meters. */
    private double referenceY;
    /** {@code true} if the mover resolved was grounded at the previous step (its {@link Jumpable} flag). */
    private boolean groundedBefore;
    /** {@code true} if the mover resolved was grounded at the previous step with its point on a slope there. */
    private boolean onSlope;
    /** The steepness of the slope the point of the mover stood on at its reference, {@code 1} if none. */
    private double steepness = 1.0;
    /** The tile contact listeners, in registration order, replaced on each change. */
    private TileContactListener[] listeners = NO_LISTENERS;

    /**
     * Creates the push-out.
     *
     * @param world The world.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world.
     * @param excluded The storages of the excluded trait types in the world, not kept.
     * @param cellSize The cell size of the grids of the solid and platform objects, in meters, positive and finite.
     * @throws IllegalArgumentException If an argument is {@code null}, the excluded set contains {@code null} or an
     *             included storage, a storage belongs to another world, or the cell size is not positive and finite.
     */
    TilePushOut(World world,
                TraitStorage<Transformable> transformables,
                TraitStorage<Collidable> collidables,
                TraitStorage<Movable> movables,
                TraitStorage<Jumpable> jumpables,
                TraitStorage<?>[] excluded,
                double cellSize)
    {
        solidPass = new SolidPass(cellSize);
        MovementSystem.check(world, movables, "Movable");
        MovementSystem.check(world, jumpables, "Jumpable");
        this.jumpables = jumpables;
        pushed = world.createQuery(new TraitStorage<?>[]
        {
            transformables, collidables, movables
        }, excluded);
        this.transformables = transformables.createReader(pushed);
        this.collidables = collidables.createReader(pushed);
        this.movables = movables.createReader(pushed);
    }

    /**
     * Returns the pushed objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Collidable}, a {@link Movable} and no
     *         excluded trait; the triggers among them are skipped.
     */
    Query getQuery()
    {
        return pushed;
    }

    /**
     * Returns the solid shapes.
     *
     * @return The solid shapes, {@code null} for none.
     */
    ShapeQuery getShapeQuery()
    {
        return tiles;
    }

    /**
     * Sets the solid shapes.
     *
     * @param tiles The solid shapes, {@code null} for none.
     */
    void setShapeQuery(ShapeQuery tiles)
    {
        this.tiles = tiles;
    }

    /**
     * Returns the one-way platforms.
     *
     * @return The platform query, {@code null} for none.
     */
    ShapeQuery getPlatformQuery()
    {
        return platforms;
    }

    /**
     * Sets the one-way platforms.
     *
     * @param platforms The platform query, {@code null} for none.
     */
    void setPlatformQuery(ShapeQuery platforms)
    {
        this.platforms = platforms;
    }

    /**
     * Returns the slopes.
     *
     * @return The slope query, {@code null} for none.
     */
    SlopeQuery getSlopeQuery()
    {
        return slopes.getQuery();
    }

    /**
     * Sets the slopes.
     *
     * @param slopes The slope query, {@code null} for none.
     */
    void setSlopeQuery(SlopeQuery slopes)
    {
        this.slopes.setQuery(slopes);
    }

    /**
     * Returns the sided cells, whose query {@link CollisionSystem} sets.
     *
     * @return The side pass.
     */
    SidePass getSides()
    {
        return sides;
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
     * does nothing without shapes, platforms, slopes and solid or platform objects.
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
        final boolean objects = solidPass.prepare(colliding,
                                                  collidingTransformables,
                                                  collidingCollidables,
                                                  pushed,
                                                  transformables,
                                                  collidables,
                                                  bodies);
        final boolean shapes = tiles != null || platforms != null;
        if (!shapes && !slopes.isSet() && !sides.isSet() && !objects)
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
        final Movable movable = movables.get(position);
        final boolean jumpable = jumpables.has(id);
        groundedBefore = jumpable && jumpables.get(id).isGrounded();
        referenceX = transformable.getPreviousX();
        referenceY = transformable.getPreviousY() + solidPass.getCarriedY(position);
        onSlope = groundedBefore
                  && slopes.isOn(referenceX + collidable.getOffsetX(),
                                 referenceY + collidable.getOffsetY() - collidable.getHeight() * HALF,
                                 collidable.getWidth());
        steepness = onSlope ? slopes.getSteepness() : 1.0;
        boolean grounded;
        if (collidable.isSwept() && !solidPass.isCarried(position) && isClear(position, transformable, collidable))
        {
            grounded = sweep(position, id, transformable, collidable, movable);
            if (slopes.isSet())
            {
                groundedBefore |= grounded;
                grounded |= pushY(position, id, transformable, collidable, movable);
            }
        }
        else
        {
            pushX(position, id, transformable, collidable, movable);
            grounded = pushY(position, id, transformable, collidable, movable);
        }
        solidPass.update(position, transformable, collidable);
        if (jumpable)
        {
            jumpables.get(id).setGrounded(grounded || solidPass.isLifted(position));
        }
        crush(position, id, transformable, collidable);
    }

    /**
     * Reports a mover crushed if pushed or carried during the step and still overlapping a solid shape or a solid
     * object other than its carrier.
     *
     * @param position The query position of the mover.
     * @param id The mover.
     * @param transformable The position of the mover, resolved.
     * @param collidable The shape of the mover.
     */
    private void crush(int position, long id, Transformable transformable, Collidable collidable)
    {
        if (solidPass.isPushed(position))
        {
            collidable.toBox(transformable, box);
            final boolean tile = tiles != null && find(tiles, false) > 0;
            if (tile || solidPass.findSolids(box, collidable, position, true) > 0)
            {
                solidPass.crushed(id, position);
            }
        }
    }

    /**
     * Tells whether the box of an object at its previous position overlaps no solid shape nor solid object.
     *
     * @param position The query position of the object.
     * @param transformable The position.
     * @param collidable The box.
     * @return {@code true} if nothing solid overlaps it.
     */
    private boolean isClear(int position, Transformable transformable, Collidable collidable)
    {
        box.set(transformable.getPreviousX() + collidable.getOffsetX(),
                transformable.getPreviousY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        final boolean tile = tiles != null && find(tiles, false) > 0;
        return !tile && solidPass.findSolids(box, collidable, position, false) == 0;
    }

    /**
     * Moves a swept object along its path from its previous position, stopping it at the first shapes it meets, at most
     * one contact per axis, and sliding it on the other axis. A mover not grounded at the previous step also casts its
     * point against the slopes (at most one slope contact, a contact below); one standing on a slope does not meet the
     * solid shapes it steps onto ({@link #stepTop(double, double, Collidable)}).
     *
     * @param position The query position of the object.
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if a contact below stopped it.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private boolean sweep(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double x = transformable.getX();
        sweep.begin(transformable.getPreviousX(), transformable.getPreviousY(), x, transformable.getY());
        sweep.setStep(stepTop(x, transformable.getPreviousX(), collidable));
        boolean cast = !groundedBefore && slopes.isSet();
        boolean grounded = false;
        boolean stopped = false;
        for (int i = 0; i < 2 && sweep.isMoving(); i++)
        {
            final Box start = sweep.start(collidable);
            sweep.test(tiles, platforms, sides);
            solidPass.sweep(sweep, collidable, position);
            final double limit = sweep.isMet() ? sweep.getHit().getFraction() : Double.POSITIVE_INFINITY;
            final double landing = cast ? slopes.cast(start, sweep.getDx(), sweep.getDy()) : Double.POSITIVE_INFINITY;
            if (landing < limit)
            {
                land(id, landing, collidable, movable);
                cast = false;
                grounded = true;
            }
            else if (sweep.isMet())
            {
                grounded |= hit(id, collidable, movable);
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
     * Puts a swept object on the slope its point met: its point on the surface, its downward velocity set to {@code 0},
     * the contact below reported with the box of the slope; the rest of its horizontal displacement is swept again.
     *
     * @param id The object.
     * @param fraction The fraction of the displacement of the last sweep at the contact, in {@code [0, 1]}.
     * @param collidable The box.
     * @param movable The velocity.
     */
    private void land(long id, double fraction, Collidable collidable, Movable movable)
    {
        final double x = sweep.getPathX() + fraction * sweep.getDx();
        final double surface = slopes.getSurfaceY(x + collidable.getOffsetX());
        sweep.slide(fraction, true, above(surface, collidable.getOffsetY(), collidable.getHeight() * HALF));
        movable.setVelocity(movable.getVelocityX(), Math.max(movable.getVelocityY(), 0.0));
        slopes.toBox(cell);
        report(id, TileSide.FLOOR, cell);
    }

    /**
     * Stops a swept object at the contact of its last sweep: against the shape on the axis of the normal, its velocity
     * component into it set to {@code 0}, the contact reported; the rest of its displacement on the other axis is swept
     * again.
     *
     * @param id The object.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} for a contact below.
     */
    private boolean hit(long id, Collidable collidable, Movable movable)
    {
        final TileSide side = TileSweep.getSide(sweep.getHit());
        TileSweep.stop(movable, side);
        reportSweep(id, side);
        final boolean vertical = side == TileSide.FLOOR || side == TileSide.CEILING;
        final double offset = vertical ? collidable.getOffsetY() : collidable.getOffsetX();
        final double half = (vertical ? collidable.getHeight() : collidable.getWidth()) * HALF;
        sweep.slide(sweep.getHit().getFraction(), vertical, place(sweep.getShape(), side, offset, half));
        return side == TileSide.FLOOR;
    }

    /**
     * Reports the contact of the last sweep to the tile or the solid contact listeners.
     *
     * @param id The object.
     * @param side The side of the object stopped.
     */
    private void reportSweep(long id, TileSide side)
    {
        if (sweep.getObject() == SolidObjects.NONE)
        {
            report(id, side, sweep.getShape());
        }
        else
        {
            solidPass.report(id, sweep.getObject(), side);
        }
    }

    /**
     * Returns the position on the axis of a side putting the box against the shape.
     *
     * @param shape The shape.
     * @param side The side of the object stopped by the shape.
     * @param offset The offset of the box center from the position on that axis, in meters.
     * @param half The half size of the box on that axis, in meters.
     * @return The position, the box touching the shape without overlapping it.
     */
    private static double place(Box shape, TileSide side, double offset, double half)
    {
        return switch (side)
        {
            case FLOOR -> above(shape.getMaxY(), offset, half);
            case CEILING -> below(shape.getMinY(), offset, half);
            case RIGHT -> below(shape.getMinX(), offset, half);
            case LEFT -> above(shape.getMaxX(), offset, half);
        };
    }

    /**
     * Pushes an object out of the shapes and the solid objects on X, its box at its vertical reference.
     *
     * @param position The query position of the object.
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void pushX(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double x = transformable.getX();
        final double previousX = transformable.getPreviousX();
        if (Double.compare(x, previousX) == 0)
        {
            return;
        }
        final double y = referenceY + collidable.getOffsetY();
        final int found = findX(position, id, x, previousX, y, collidable);
        final double offsetX = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final double start = previousX + offsetX;
        final double wall = sides.wall(box, start - half, start + half, x > previousX);
        if (found > 0 || Double.isFinite(wall))
        {
            final double velocityX = movable.getVelocityX();
            final int count = tileCount;
            final double center = box.getY();
            final TileSide side;
            final double limit;
            if (x > previousX)
            {
                side = TileSide.RIGHT;
                limit = Math.min(Math.min(lowest(count, false, Double.NEGATIVE_INFINITY),
                                          solidPass.lowest(false, Double.NEGATIVE_INFINITY)),
                                 wall);
                transformable.setPosition(below(limit, offsetX, half), transformable.getY());
                movable.setVelocity(Math.min(movable.getVelocityX(), 0.0), movable.getVelocityY());
            }
            else
            {
                side = TileSide.LEFT;
                limit = Math.max(Math.max(highest(count, false, Double.POSITIVE_INFINITY),
                                          solidPass.highest(false, Double.POSITIVE_INFINITY)),
                                 wall);
                transformable.setPosition(above(limit, offsetX, half), transformable.getY());
                movable.setVelocity(Math.max(movable.getVelocityX(), 0.0), movable.getVelocityY());
            }
            final Box shape = nearest(solids, count, false, limit, center, Double.POSITIVE_INFINITY);
            report(id, side, shape == null ? sides.toBox(cell, limit) : shape);
            solidPass.report(id, side, limit, center);
            if (collidable.getRole() == CollisionRole.NONE && solidPass.push(id, velocityX, limit, box))
            {
                movable.setVelocity(velocityX, movable.getVelocityY());
            }
        }
    }

    /**
     * Finds the solid shapes and objects that block a mover on X, its box at its end X and its vertical reference; a
     * mover of role {@link CollisionRole#NONE} first pushes the pushables it walks into ({@link #shove(int, double,
     * Collidable, boolean)}), and a pushable it ends touching with nothing else blocking it is reported as its contact.
     * A mover standing on a slope is not blocked by the solid shapes it steps onto ({@link #stepTop(double, double,
     * Collidable)}).
     *
     * @param position The query position of the mover.
     * @param id The mover.
     * @param x The horizontal position of the mover, in meters.
     * @param previousX The previous horizontal position of the mover, in meters.
     * @param y The center of the mover box on Y, in meters.
     * @param collidable The shape of the mover.
     * @return The number of shapes and objects found, the shapes in {@link #solids} ({@link #tileCount}), the objects
     *         in the solid pass.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private int findX(int position, long id, double x, double previousX, double y, Collidable collidable)
    {
        box.set(x + collidable.getOffsetX(), y, collidable.getWidth(), collidable.getHeight());
        solidPass.findSolids(box, collidable, position, true);
        int objects = solidPass.keepAhead(position, false, x > previousX);
        int pushable = SolidObjects.NONE;
        if (objects > 0 && collidable.getRole() == CollisionRole.NONE)
        {
            pushable = shove(position, previousX, collidable, x > previousX);
            box.set(x + collidable.getOffsetX(), y, collidable.getWidth(), collidable.getHeight());
            solidPass.findSolids(box, collidable, position, true);
            objects = solidPass.keepAhead(position, false, x > previousX);
        }
        tileCount = tiles == null ? 0 : find(tiles, false);
        if (tileCount > 0)
        {
            tileCount = SlopePass.keepAbove(solids, tileCount, stepTop(x, previousX, collidable));
        }
        if (tileCount + objects == 0 && pushable != SolidObjects.NONE)
        {
            solidPass.report(id, pushable, x > previousX ? TileSide.RIGHT : TileSide.LEFT);
        }
        return tileCount + objects;
    }

    /**
     * Returns the highest top of the solid shapes a mover steps onto on X: a mover grounded at the previous step whose
     * point, the middle of the bottom of its box, stood on a slope at its reference ({@link #onSlope}) is not stopped
     * on X by a solid shape whose top is at most the steepness of that slope times half the width of its box plus its
     * horizontal move, plus {@value SlopePass#TOLERANCE} m above its bottom there (ADR-0263, ADR-0423).
     *
     * @param x The horizontal position of the mover, in meters.
     * @param previousX The previous horizontal position of the mover, in meters.
     * @param collidable The shape of the mover.
     * @return The highest top stepped onto, in meters, {@link Double#NEGATIVE_INFINITY} for none.
     */
    private double stepTop(double x, double previousX, Collidable collidable)
    {
        double top = Double.NEGATIVE_INFINITY;
        if (onSlope)
        {
            final double bottom = referenceY + collidable.getOffsetY() - collidable.getHeight() * HALF;
            top = bottom + steepness * (collidable.getWidth() * HALF + Math.abs(x - previousX)) + SlopePass.TOLERANCE;
        }
        return top;
    }

    /**
     * Pushes on X the pushables a mover of role {@link CollisionRole#NONE} walks into, its box at its end X in
     * {@link #box}: each one, in ascending ID, is put against the side of that box, then pushed back out of the solid
     * shapes, the solid objects, the other pushables and the other movers it then overlaps on X, never behind its
     * position (no chain). Its velocity is left as is; its contacts with the shapes and objects are reported.
     *
     * @param pusher The query position of the mover.
     * @param previousX The previous horizontal position of the mover, in meters.
     * @param collidable The shape of the mover.
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The first pushable put against the mover box, {@link SolidObjects#NONE} if none.
     */
    private int shove(int pusher, double previousX, Collidable collidable, boolean right)
    {
        final double edge = right ? box.getMaxX() : box.getMinX();
        final double start = previousX + collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final int count = solidPass.findShoved(start - half, start + half, right);
        int touching = SolidObjects.NONE;
        for (int i = 0; i < count; i++)
        {
            final int entry = solidPass.getShoved(i);
            if (shove(entry, edge, right, pusher) && touching == SolidObjects.NONE)
            {
                touching = entry;
            }
        }
        return touching;
    }

    /**
     * Pushes a pushable on X against an edge, then back out of what it overlaps.
     *
     * @param entry The pushable.
     * @param edge The side of the mover box it is put against, in meters.
     * @param right {@code true} for a push right, {@code false} left.
     * @param pusher The query position of the mover pushing it.
     * @return {@code true} if it ended against the edge.
     */
    private boolean shove(int entry, double edge, boolean right, int pusher)
    {
        final int position = solidPass.getPushablePosition(entry);
        final Transformable transformable = transformables.get(position);
        final Collidable collidable = collidables.get(position);
        final double offset = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final double current = transformable.getX();
        final double target = right ? above(edge, offset, half) : below(edge, offset, half);
        box.set(target + offset,
                transformable.getY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        final int count = tiles == null ? 0 : find(tiles, false);
        final int objects = solidPass.findSolids(box, collidable, position, true);
        final double movers = findBlockers(pusher, collidable, right);
        double placed = target;
        if (count + objects > 0 || Double.isFinite(movers))
        {
            final long id = solidPass.getId(entry);
            final double center = box.getY();
            final TileSide side = right ? TileSide.RIGHT : TileSide.LEFT;
            final double limit;
            if (right)
            {
                limit = Math.min(Math.min(lowest(count, false, Double.NEGATIVE_INFINITY),
                                          solidPass.lowest(false, Double.NEGATIVE_INFINITY)),
                                 movers);
                placed = Math.clamp(below(limit, offset, half), current, Math.max(current, target));
            }
            else
            {
                limit = Math.max(Math.max(highest(count, false, Double.POSITIVE_INFINITY),
                                          solidPass.highest(false, Double.POSITIVE_INFINITY)),
                                 movers);
                placed = Math.clamp(above(limit, offset, half), Math.min(current, target), current);
            }
            report(id, side, nearest(solids, count, false, limit, center, Double.POSITIVE_INFINITY));
            solidPass.report(id, side, limit, center);
        }
        transformable.setPosition(placed, follow(transformable, collidable, placed));
        solidPass.update(position, transformable, collidable);
        return Double.compare(placed, target) == 0;
    }

    /**
     * Returns the vertical position of a pushed pushable that follows the slopes: put on the surface under its point at
     * its new X by the rules of {@link SlopePass#floor(Box, double, double, boolean, double)}, its current position as
     * its reference, grounded if its point stands on a slope there.
     *
     * @param transformable The position of the pushable, before the push.
     * @param collidable The shape of the pushable.
     * @param placed The horizontal position it is pushed to, in meters.
     * @return The vertical position, its current one if no slope meets it.
     */
    private double follow(Transformable transformable, Collidable collidable, double placed)
    {
        final double y = transformable.getY();
        double followed = y;
        if (slopes.isSet())
        {
            final double offsetY = collidable.getOffsetY();
            final double half = collidable.getHeight() * HALF;
            final double bottom = y + offsetY - half;
            final double width = collidable.getWidth();
            final boolean on = slopes.isOn(transformable.getX() + collidable.getOffsetX(), bottom, width);
            box.set(placed + collidable.getOffsetX(), y + offsetY, width, collidable.getHeight());
            final double surface = slopes.floor(box,
                                                bottom,
                                                Math.abs(placed - transformable.getX()),
                                                on,
                                                on ? slopes.getSteepness() : 1.0);
            if (surface > Double.NEGATIVE_INFINITY)
            {
                followed = above(surface, offsetY, half);
            }
        }
        return followed;
    }

    /**
     * Returns the bound of the movers that stop a pushable pushed by a mover, its box at its target in {@link #box}:
     * the non-trigger movers of role {@link CollisionRole#NONE} but the pusher, blocking it by the layers and masks,
     * whose box overlaps it (at its current position once resolved, else at its current X and its vertical reference).
     *
     * @param pusher The query position of the mover pushing it.
     * @param pushable The shape of the pushable.
     * @param right {@code true} for a push right, {@code false} left.
     * @return The lowest left side of these movers for a push right, the highest right side for a push left, an
     *         infinity of the direction of the push if none.
     */
    private double findBlockers(int pusher, Collidable pushable, boolean right)
    {
        double limit = right ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
        final MappedGrid movers = solidPass.getMoverGrid();
        final int count = movers.query(box);
        for (int i = 0; i < count; i++)
        {
            final int position = movers.get(i);
            final Collidable other = collidables.get(position);
            if (position != pusher && isBlocker(pushable, other) && overlapsBlocker(position, other))
            {
                limit = right ? Math.min(limit, blocker.getMinX()) : Math.max(limit, blocker.getMaxX());
            }
        }
        return limit;
    }

    /**
     * Tells whether a mover stops a pushable.
     *
     * @param pushable The shape of the pushable.
     * @param other The shape of the mover.
     * @return {@code true} for a non-trigger mover of role {@link CollisionRole#NONE} whose layers and masks block the
     *         pushable, as for a solid object.
     */
    private static boolean isBlocker(Collidable pushable, Collidable other)
    {
        final boolean blocked = (pushable.getMask() & other.getLayer()) != 0;
        final boolean blocks = (other.getMask() & pushable.getLayer()) != 0;
        return blocked && blocks && !other.isTrigger() && other.getRole() == CollisionRole.NONE;
    }

    /**
     * Sets {@link #blocker} to the box of a mover and tells whether it overlaps {@link #box}.
     *
     * @param position The query position of the mover.
     * @param collidable The shape of the mover.
     * @return {@code true} if its box at its current position once resolved, else at its current X and its vertical
     *         reference, overlaps the box.
     */
    private boolean overlapsBlocker(int position, Collidable collidable)
    {
        final Transformable transformable = transformables.get(position);
        if (solidPass.isResolved(position))
        {
            collidable.toBox(transformable, blocker);
        }
        else
        {
            blocker.set(transformable.getX() + collidable.getOffsetX(),
                        transformable.getPreviousY() + solidPass.getCarriedY(position) + collidable.getOffsetY(),
                        collidable.getWidth(),
                        collidable.getHeight());
        }
        return blocker.overlaps(box);
    }

    /**
     * Pushes an object out of the shapes and the solid objects on Y, its box at its resolved X, and lands it on the
     * platforms and the slopes it falls onto; its displacement measured from its vertical reference ({@link
     * #referenceY}). A mover grounded at the previous step without vertical displacement is resolved as moving down
     * when slopes are set, so it climbs and descends them.
     *
     * @param position The query position of the object.
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if the object was pushed up (a contact below).
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private boolean pushY(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double y = transformable.getY();
        final boolean resting = Double.compare(y, referenceY) == 0 && groundedBefore && slopes.isSet();
        boolean grounded = false;
        if (y < referenceY || resting)
        {
            grounded = fall(position, id, transformable, collidable, movable);
        }
        else if (y > referenceY)
        {
            grounded = rise(position, id, transformable, collidable, movable);
        }
        return grounded;
    }

    /**
     * Puts an object moving down on the highest floor its box at the end position overlaps: the solid shapes and
     * objects, the platforms whose top is at or under its previous bottom, and the slope surface under its point; a
     * snap down to a slope extends the box down to the surface, so it stops on a solid shape or a platform on its way,
     * and a mover that stood on a slope ({@link #onSlope}) extends it down by its snap reach, so it snaps down onto the
     * floor at the low end of a slope too.
     *
     * @param position The query position of the object.
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if a floor was found (a contact below).
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private boolean fall(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double offsetY = collidable.getOffsetY();
        final double half = collidable.getHeight() * HALF;
        final double bottom = referenceY + offsetY - half;
        box.set(transformable.getX() + collidable.getOffsetX(),
                transformable.getY() + offsetY,
                collidable.getWidth(),
                collidable.getHeight());
        final double move = Math.abs(transformable.getX() - referenceX);
        final double surface = slopes.floor(box, bottom, move, groundedBefore, steepness);
        final double reach = onSlope ? steepness * (box.getWidth() * HALF + move) + SlopePass.TOLERANCE : 0.0;
        final double extended = box.getMinY() - reach;
        final double low = surface > Double.NEGATIVE_INFINITY ? Math.min(extended, surface) : extended;
        if (low < box.getMinY())
        {
            final double top = box.getMaxY();
            box.set(box.getX(), (low + top) * HALF, box.getWidth(), top - low);
        }
        final int count = tiles == null ? 0 : find(tiles, false);
        solidPass.findSolids(box, collidable, position, false);
        solidPass.keepAhead(position, true, false);
        final double under = solidPass.isPushed(position) ? bottom + SolidPass.TOLERANCE : Double.POSITIVE_INFINITY;
        final double center = box.getX();
        solidPass.addPlatforms(box, collidable, position, bottom);
        final double solid = Math.max(highest(count, true, under), solidPass.highest(true, under));
        final double floor = Math.max(Math.max(solid, highestPlatform(bottom)), sides.floor(box, bottom));
        final double top = Math.max(floor, surface);
        final boolean grounded = top > Double.NEGATIVE_INFINITY;
        if (grounded)
        {
            transformable.setPosition(transformable.getX(), above(top, offsetY, half));
            movable.setVelocity(movable.getVelocityX(), Math.max(movable.getVelocityY(), 0.0));
            if (surface > floor)
            {
                slopes.toBox(cell);
                report(id, TileSide.FLOOR, cell);
            }
            else
            {
                reportFloor(id, count, top, center, under, bottom);
            }
        }
        return grounded;
    }

    /**
     * Puts an object moving up under the lowest solid shape or object its box at the end position overlaps; with none,
     * on the slope surface under its point that it met from above (its path shallower than the slope).
     *
     * @param position The query position of the object.
     * @param id The object.
     * @param transformable The position.
     * @param collidable The box.
     * @param movable The velocity.
     * @return {@code true} if a slope stopped it (a contact below).
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private boolean rise(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        final double offsetY = collidable.getOffsetY();
        final double half = collidable.getHeight() * HALF;
        box.set(transformable.getX() + collidable.getOffsetX(),
                transformable.getY() + offsetY,
                collidable.getWidth(),
                collidable.getHeight());
        final double bottom = referenceY + offsetY - half;
        final double surface = slopes.floor(box,
                                            bottom,
                                            Math.abs(transformable.getX() - referenceX),
                                            false,
                                            steepness);
        final int count = tiles == null ? 0 : find(tiles, false);
        solidPass.findSolids(box, collidable, position, false);
        solidPass.keepAhead(position, true, true);
        final boolean moved = solidPass.isPushed(position);
        final double center = box.getX();
        final double over = moved ? referenceY + offsetY + half - SolidPass.TOLERANCE : Double.NEGATIVE_INFINITY;
        final double ceiling = sides.ceiling(box, referenceY + offsetY + half);
        final double limit = Math.min(Math.min(lowest(count, true, over), solidPass.lowest(true, over)), ceiling);
        final boolean blocked = limit < Double.POSITIVE_INFINITY;
        final boolean landed = !blocked && surface > Double.NEGATIVE_INFINITY;
        if (blocked)
        {
            transformable.setPosition(transformable.getX(), below(limit, offsetY, half));
            movable.setVelocity(movable.getVelocityX(), Math.min(movable.getVelocityY(), 0.0));
            final Box shape = nearest(solids, count, true, limit, center, Double.POSITIVE_INFINITY);
            report(id, TileSide.CEILING, shape == null ? sides.toBox(cell, limit) : shape);
            solidPass.report(id, TileSide.CEILING, limit, center);
        }
        else if (landed)
        {
            transformable.setPosition(transformable.getX(), above(surface, offsetY, half));
            movable.setVelocity(movable.getVelocityX(), Math.max(movable.getVelocityY(), 0.0));
            slopes.toBox(cell);
            report(id, TileSide.FLOOR, cell);
        }
        return landed;
    }

    /**
     * Reports a contact below to the tile and the solid contact listeners: the floor or platform tile and the object at
     * the top the object was put on.
     *
     * @param id The object.
     * @param count The solid shapes found.
     * @param top The top the object was put on, in meters.
     * @param center The center of the object on X, in meters.
     * @param under The highest top of a solid shape accepted, in meters.
     * @param bottom The bottom of the object at its vertical reference, in meters.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void reportFloor(long id, int count, double top, double center, double under, double bottom)
    {
        final Box floor = nearest(solids, count, true, top, center, under);
        final Box platform = nearest(platformBoxes, platformCount, true, top, center, bottom);
        final Box found = closer(floor, platform, center);
        report(id, TileSide.FLOOR, found == null ? sides.toBox(cell, top) : found);
        solidPass.report(id, TileSide.FLOOR, top, center);
    }

    /**
     * Returns the highest top of the platforms overlapping the box that are at or under the previous bottom of the
     * object.
     *
     * @param bottom The bottom of the box at the previous position, in meters.
     * @return The highest top, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    private double highestPlatform(double bottom)
    {
        double limit = Double.NEGATIVE_INFINITY;
        platformCount = 0;
        if (platforms != null)
        {
            final int count = find(platforms, true);
            platformCount = count;
            for (int i = 0; i < count; i++)
            {
                final double top = platformBoxes[i].getMaxY();
                if (top <= bottom)
                {
                    limit = Math.max(limit, top);
                }
            }
        }
        return limit;
    }

    /**
     * Returns the lowest lower bound of the found shapes on an axis, among those whose lower bound is at or over a
     * value.
     *
     * @param count The found shapes, possibly none.
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param over The lowest lower bound accepted, {@link Double#NEGATIVE_INFINITY} for every shape.
     * @return The lowest lower bound, in meters, {@link Double#POSITIVE_INFINITY} if none.
     */
    private double lowest(int count, boolean vertical, double over)
    {
        double limit = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final double bound = vertical ? solids[i].getMinY() : solids[i].getMinX();
            if (bound >= over)
            {
                limit = Math.min(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Returns the highest upper bound of the found shapes on an axis, among those whose upper bound is at or under a
     * value.
     *
     * @param count The found shapes, possibly none.
     * @param vertical {@code true} for Y, {@code false} for X.
     * @param under The highest upper bound accepted, {@link Double#POSITIVE_INFINITY} for every shape.
     * @return The highest upper bound, in meters, {@link Double#NEGATIVE_INFINITY} if none.
     */
    private double highest(int count, boolean vertical, double under)
    {
        double limit = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++)
        {
            final double bound = vertical ? solids[i].getMaxY() : solids[i].getMaxX();
            if (bound <= under)
            {
                limit = Math.max(limit, bound);
            }
        }
        return limit;
    }

    /**
     * Adds a tile contact listener at the end of the list; it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(TileContactListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Tile contact listener is null or already registered");
        }
        final TileContactListener[] grown = new TileContactListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a tile contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeListener(TileContactListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Tile contact listener not registered");
        }
        final TileContactListener[] shrunk = new TileContactListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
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
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(TileContactListener listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Reports a contact to the listeners current at its start.
     *
     * @param id The object.
     * @param side The side of the object.
     * @param shape The shape that stopped it, {@code null} to report nothing.
     */
    private void report(long id, TileSide side, Box shape)
    {
        if (shape != null)
        {
            final TileContactListener[] current = listeners;
            for (final TileContactListener listener : current)
            {
                contact.set(shape);
                listener.onTileContact(id, side, contact);
            }
        }
    }

    /**
     * Returns the found shape whose bound on an axis is a limit, the nearest to a center on the other axis.
     *
     * @param boxes The found shapes.
     * @param count The number of found shapes.
     * @param vertical {@code true} for a bound on Y (a floor or a ceiling), {@code false} on X (a wall).
     * @param limit The bound the object was put against.
     * @param center The center of the object on the other axis.
     * @param under The highest top of an accepted shape, {@link Double#POSITIVE_INFINITY} for no condition.
     * @return The shape, {@code null} without listener or shape at the limit.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private Box nearest(Box[] boxes, int count, boolean vertical, double limit, double center, double under)
    {
        Box found = null;
        if (listeners.length > 0)
        {
            double distance = Double.POSITIVE_INFINITY;
            for (int i = 0; i < count; i++)
            {
                final Box shape = boxes[i];
                final double gap = Math.abs((vertical ? shape.getX() : shape.getY()) - center);
                if (isAt(shape, vertical, limit) && shape.getMaxY() <= under && gap < distance)
                {
                    distance = gap;
                    found = shape;
                }
            }
        }
        return found;
    }

    /**
     * Tells whether a bound of a shape is a limit.
     *
     * @param shape The shape.
     * @param vertical {@code true} for the bounds on Y, {@code false} on X.
     * @param limit The limit.
     * @return {@code true} if its lower or its upper bound on the axis is the limit.
     */
    private static boolean isAt(Box shape, boolean vertical, double limit)
    {
        final double min = vertical ? shape.getMinY() : shape.getMinX();
        final double max = vertical ? shape.getMaxY() : shape.getMaxX();
        return Double.compare(min, limit) == 0 || Double.compare(max, limit) == 0;
    }

    /**
     * Returns the shape whose center is nearer to a center on X, the first on a tie.
     *
     * @param first The first shape, {@code null} if none.
     * @param second The second shape, {@code null} if none.
     * @param center The center, in meters.
     * @return The nearer shape, {@code null} if both are {@code null}.
     */
    private static Box closer(Box first, Box second, double center)
    {
        final Box found;
        if (first == null)
        {
            found = second;
        }
        else
        {
            final boolean firstNearer = second == null
                                        || Math.abs(first.getX() - center) <= Math.abs(second.getX() - center);
            found = firstNearer ? first : second;
        }
        return found;
    }

    /**
     * Finds the shapes overlapping the box, growing the buffer when they do not fit.
     *
     * @param query The shapes or the platforms.
     * @param platform {@code true} to write the platform buffer, {@code false} the solid one.
     * @return The number of shapes found, all in the buffer.
     */
    private int find(ShapeQuery query, boolean platform)
    {
        Box[] buffer = platform ? platformBoxes : solids;
        int count = query.query(box, buffer);
        if (count > buffer.length)
        {
            final Box[] grown = new Box[Math.max(count, buffer.length * 2)];
            System.arraycopy(buffer, 0, grown, 0, buffer.length);
            for (int i = buffer.length; i < grown.length; i++)
            {
                grown[i] = new Box();
            }
            buffer = grown;
            if (platform)
            {
                platformBoxes = grown;
            }
            else
            {
                solids = grown;
            }
            count = query.query(box, buffer);
        }
        return count;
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
