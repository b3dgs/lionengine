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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Match;

/**
 * What the stage shows for each event of a match: which particles, which light and how much the camera shakes.
 */
final class Reactions
{
    /** Clods thrown for a meter of the radius of a blast in the ground. */
    private static final int CLODS = 9;
    /** Bits of juice for a meter of the radius of a blast. */
    private static final int JUICE = 9;
    /** Seeds of a pumpkin. */
    private static final int SEEDS = 18;
    /** Boards of a wreck. */
    private static final int WRECK = 16;
    /** Boards of a crate. */
    private static final int CRATE = 10;
    /** Drops of what falls in the water. */
    private static final int DROPS = 28;
    /** Drops of a cart that sinks. */
    private static final int WAVE = 44;
    /** Puffs at the mouth of a barrel. */
    private static final int SMOKE = 7;
    /** Puffs of dust of a bounce. */
    private static final int BOUNCE = 3;
    /** Puffs of dust of a crate that lands. */
    private static final int THUMP = 8;
    /** Bits of the grapes that split. */
    private static final int SPLIT = 8;
    /** Height over the ground at which a blast still throws clods, in meters. */
    private static final double REACH = 0.5;

    /** The particles. */
    private final Particles particles;
    /** The lights. */
    private final Glows glows;
    /** The numbers. */
    private final Numbers numbers;
    /** The camera. */
    private final StageCamera camera;

    /**
     * Creates the reactions.
     *
     * @param particles The particles.
     * @param glows The lights.
     * @param numbers The numbers.
     * @param camera The camera.
     */
    Reactions(Particles particles, Glows glows, Numbers numbers, StageCamera camera)
    {
        super();

        this.particles = particles;
        this.glows = glows;
        this.numbers = numbers;
        this.camera = camera;
    }

    /**
     * Shows an event.
     *
     * @param match The match.
     * @param index The rank of the event.
     */
    void show(Match match, int index)
    {
        final Events events = match.getEvents();
        final double x = events.getX(index);
        final double y = events.getY(index);
        switch (events.getKind(index))
        {
            case FIRE ->
            {
                final double angle = match.getCart(events.getCart(index)).getAngle();
                particles.shoot(SMOKE, x, y, Angles.cos(angle), Angles.sin(angle));
            }
            case BLAST -> blast(match, index);
            case SPLIT -> particles.burst(Particles.JUICE + Crop.GRAPES.ordinal(), SPLIT, x, y);
            case HEAP ->
            {
                final double top = match.getFloor(x, y + events.getValue(index) + REACH);
                particles.burst(Particles.CLODS, (int) (CLODS * events.getValue(index)), x, top);
            }
            case SPLASH -> particles.burst(Particles.SPLASH, DROPS, x, y);
            case SUNK -> particles.burst(Particles.SPLASH, WAVE, x, match.getWater());
            case LOST -> particles.burst(Particles.SPLINTERS, WRECK, x, y);
            default -> showSmall(match, index);
        }
    }

    /**
     * Shows an event that throws a little, or a number.
     *
     * @param match The match.
     * @param index The rank of the event.
     */
    private void showSmall(Match match, int index)
    {
        final Events events = match.getEvents();
        final double x = events.getX(index);
        final double y = events.getY(index);
        switch (events.getKind(index))
        {
            case LEAP, CRATE_LANDED -> particles.burst(Particles.DUST, THUMP, x, y);
            case BOUNCE -> particles.burst(Particles.DUST, BOUNCE, x, y);
            case HURT, LAND ->
            {
                final int crew = match.getCart(events.getCart(index)).getCrew();
                numbers.show((int) Math.round(events.getValue(index)), crew, x, y);
            }
            case PICKUP -> showRepair(events, index);
            case CRATE_LOST -> particles.burst(Particles.SPLINTERS, CRATE, x, y);
            default ->
            {
                // The other events throw nothing
            }
        }
    }

    /**
     * Shows the health a repair gave; a crop picked up shows no number.
     *
     * @param events The events of the step.
     * @param index The rank of the event.
     */
    private void showRepair(Events events, int index)
    {
        if (events.getCrop(index) == null)
        {
            numbers.show((int) Math.round(events.getValue(index)),
                         Numbers.REPAIR,
                         events.getX(index),
                         events.getY(index));
        }
    }

    /**
     * Shows a blast: its light, its smoke, what the crop spills, what it digs, and the shake.
     *
     * @param match The match.
     * @param index The rank of the event.
     */
    private void blast(Match match, int index)
    {
        final Events events = match.getEvents();
        final double x = events.getX(index);
        final double y = events.getY(index);
        final double radius = events.getValue(index);
        final Crop crop = events.getCrop(index);
        particles.blast(radius, x, y);
        glows.flash(radius, x, y);
        camera.shake(radius);
        if (y - radius - REACH < match.getFloor(x, y))
        {
            particles.burst(Particles.CLODS, (int) (CLODS * radius), x, y);
        }
        if (crop != null)
        {
            particles.burst(Particles.JUICE + crop.ordinal(), (int) (JUICE * radius), x, y);
        }
        if (crop == Crop.PUMPKIN)
        {
            particles.burst(Particles.SEEDS, SEEDS, x, y);
        }
    }
}
