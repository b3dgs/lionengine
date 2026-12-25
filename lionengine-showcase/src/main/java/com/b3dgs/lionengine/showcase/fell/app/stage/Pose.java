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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * What the men of a far company do, and its frames in the picture of the companies.
 */
enum Pose
{
    /** They wait, the weapons up. */
    STAND(0, 2, 1.7),
    /** They walk or run. */
    MARCH(2, 4, 7.0),
    /** They strike. */
    FIGHT(6, 4, 6.0),
    /** They cheer. */
    CHEER(10, 2, 3.6);

    /** Frames of a company, one pose after the other. */
    static final int FRAMES = 12;

    /** The first frame. */
    private final int first;
    /** The number of frames. */
    private final int count;
    /** Frames in a second. */
    private final double rate;

    /**
     * Creates a pose.
     *
     * @param first The first frame.
     * @param count The number of frames.
     * @param rate The frames in a second.
     */
    Pose(int first, int count, double rate)
    {
        this.first = first;
        this.count = count;
        this.rate = rate;
    }

    /**
     * Returns the frame to show.
     *
     * @param time The time, in seconds, at least {@code 0}.
     * @return The frame, among those of a company.
     */
    int getFrame(double time)
    {
        return first + (int) (time * rate) % count;
    }
}
