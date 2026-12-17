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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.GroundContact;
import com.b3dgs.lionengine.traits.GroundProbe;

/**
 * The ground under the two feet of the box of {@link TileSidesExample}, probed after each step and printed, one line,
 * when the kind or the marks of the floor under a foot change.
 */
final class GroundLog
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** The position of a line printed. */
    private static final String POSITION = "x=%.2f bottom=%.2f ";
    /** The ground of a line printed: the kind and the marks of the floor under the left foot, then the right foot. */
    private static final String GROUND = "left=%s marks=%x right=%s marks=%x";

    /** The probe of the ground. */
    private final GroundProbe probe;
    /** The ground under the feet. */
    private final GroundContact contact = new GroundContact();
    /** The ground printed at each change. */
    private final List<String> lines = new ArrayList<>();
    /** The ground last printed: kinds and marks of the two feet. */
    private String last = "";

    /**
     * Creates the log over the queries of a collision system.
     *
     * @param collision The collision system.
     */
    GroundLog(CollisionSystem collision)
    {
        probe = new GroundProbe(collision);
    }

    /**
     * Probes the ground under the feet of a box, from half its size above its bottom to half its size under it, and
     * prints it when it changed.
     *
     * @param x The horizontal center of the box, in meters.
     * @param bottom The bottom of the box, in meters.
     * @param size The width of the box, the distance between its feet, in meters.
     */
    void probe(double x, double bottom, double size)
    {
        final double window = size * HALF;
        probe.probe(x, bottom, size, window, window, contact);
        final String ground = String.format(Locale.ROOT,
                                            GROUND,
                                            contact.getKind(GroundContact.LEFT),
                                            Integer.valueOf(contact.getMarks(GroundContact.LEFT)),
                                            contact.getKind(GroundContact.RIGHT),
                                            Integer.valueOf(contact.getMarks(GroundContact.RIGHT)));
        if (!ground.equals(last))
        {
            last = ground;
            lines.add(String.format(Locale.ROOT, POSITION, Double.valueOf(x), Double.valueOf(bottom)) + ground);
        }
    }

    /**
     * Returns the ground printed at each change.
     *
     * @return The lines, live.
     */
    List<String> getLines()
    {
        return lines;
    }
}
