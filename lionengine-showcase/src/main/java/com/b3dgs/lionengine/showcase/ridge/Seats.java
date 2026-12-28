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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * Who plays each crew, and the computer that plays for those without a person.
 */
final class Seats
{
    /** The seat of each crew. */
    private final Seat[] seats;
    /** The skill of the computer of each crew. */
    private final Skill[] skills;
    /** The computer, one for both crews: they never play together. */
    private Gunner gunner;

    /**
     * Creates the seats.
     *
     * @param seats The seat of each crew; the array is shared with the caller.
     * @param skills The skill of the computer of each crew; the array is shared with the caller.
     */
    Seats(Seat[] seats, Skill[] skills)
    {
        super();

        this.seats = seats;
        this.skills = skills;
    }

    /**
     * Creates the seats of a match, the computer playing as well for both crews.
     *
     * @param first Who plays the first crew.
     * @param second Who plays the second crew.
     * @param skill How well the computer plays.
     * @return The seats.
     */
    static Seats create(Seat first, Seat second, Skill skill)
    {
        return new Seats(new Seat[]
        {
            first, second
        }, new Skill[]
        {
            skill, skill
        });
    }

    /**
     * Starts a match.
     *
     * @param field Its field.
     * @param crops The crops.
     */
    void enter(Field field, CropTable crops)
    {
        gunner = new Gunner(field, crops);
    }

    /**
     * Starts a turn.
     *
     * @param cart The cart that plays.
     * @param pouch The crops of its crew.
     */
    void start(Cart cart, Pouch pouch)
    {
        gunner.start(skills[cart.getCrew()], cart, pouch);
    }

    /**
     * Returns who plays a crew.
     *
     * @param crew The crew.
     * @return Its seat.
     */
    Seat get(int crew)
    {
        return seats[crew];
    }

    /**
     * Chooses the command of a step of the aim.
     *
     * @param crew The crew that plays.
     * @param given The command given by the application.
     * @param stepSeconds The step, in seconds.
     * @param charged The power charged so far.
     * @return The command given for a person, the one of the computer otherwise.
     */
    Command choose(int crew, Command given, double stepSeconds, double charged)
    {
        return seats[crew] == Seat.COMPUTER ? gunner.play(stepSeconds, charged) : given;
    }
}
