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

import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.physics.ConvexPolygon;

/**
 * The parameters of a part of a compound in the parameter object of {@code lionengine:rigid-body}: its shape and its
 * place (REQ-DYN-006, REQ-EDIT-002, ADR-0331, ADR-0590).
 */
final class BodyPartSchema
{
    /** The parameters of a part. */
    static final Schema SCHEMA = new Schema();
    /** The radius of a circle. */
    static final Parameter<Double> RADIUS = SCHEMA.real("radius")
                                                  .unit(Unit.METERS)
                                                  .description("Radius of the circle, positive.")
                                                  .min(Double.MIN_VALUE)
                                                  .required();
    /** The half width of a box. */
    static final Parameter<Double> HALF_WIDTH = SCHEMA.real("halfWidth")
                                                      .unit(Unit.METERS)
                                                      .description("Half width of the box, positive.")
                                                      .min(Double.MIN_VALUE)
                                                      .required();
    /** The half height of a box. */
    static final Parameter<Double> HALF_HEIGHT = SCHEMA.real("halfHeight")
                                                       .unit(Unit.METERS)
                                                       .description("Half height of the box, positive.")
                                                       .min(Double.MIN_VALUE)
                                                       .required();
    /** The vertices of a polygon. */
    static final Parameter<List<Double>> VERTICES = SCHEMA.real("vertices")
                                                          .unit(Unit.METERS)
                                                          .description("Coordinates x0, y0, x1, y1, ... of 3 to 8 "
                                                                       + "vertices, counter-clockwise, convex.")
                                                          .list()
                                                          .minCount(ConvexPolygon.MIN_VERTICES * 2)
                                                          .maxCount(ConvexPolygon.MAX_VERTICES * 2)
                                                          .required();
    /** The shape. */
    static final Alternatives SHAPE = SCHEMA.alternatives("shape")
                                            .description("Shape of the part: a circle, a box or a polygon.")
                                            .alternative("circle", RADIUS)
                                            .alternative("box", HALF_WIDTH, HALF_HEIGHT)
                                            .alternative("polygon", VERTICES)
                                            .required();
    /** The horizontal place. */
    static final Parameter<Double> X = SCHEMA.real("x")
                                             .unit(Unit.METERS)
                                             .description("Horizontal place of the part among the others.")
                                             .defaultValue(0.0);
    /** The vertical place. */
    static final Parameter<Double> Y = SCHEMA.real("y")
                                             .unit(Unit.METERS)
                                             .description("Vertical place of the part among the others, Y up.")
                                             .defaultValue(0.0);
    /** The angle. */
    static final Parameter<Double> ANGLE = SCHEMA.real("angle")
                                                 .unit(Unit.DEGREES)
                                                 .description("Angle of the part, counter-clockwise.")
                                                 .defaultValue(0.0);

    /**
     * Private constructor.
     */
    private BodyPartSchema()
    {
        super();
    }
}
