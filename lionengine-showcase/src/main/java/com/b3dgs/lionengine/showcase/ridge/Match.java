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

import com.b3dgs.lionengine.StateHash;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A match between two crews of three carts, turn after turn, until one crew or none is left.
 *
 * <p>
 * {@link #start(long, Landscape, Seat, Seat, Skill)} writes the ground and starts the match, again and again on the
 * same object; {@link #update(double, Command)} plays one step, the command applied to the cart that plays while it
 * aims, unless the computer plays its crew. The same seed, landscape, seats, skill and commands give the same match on
 * every platform: every random number comes from the random source of the world, seeded by the match, and nothing reads
 * a clock. A step allocates nothing once its buffers fit, but the item of a supply crate taken.
 * </p>
 *
 * <p>
 * The tile maps belong to the data, one for each landscape: two matches running together need two of them.
 * </p>
 *
 * @since 11.0.0
 */
public final class Match
{
    /** The winner of a match without one: a draw, or a match not over. */
    public static final int NOBODY = -1;

    /** The data of the game. */
    private final RidgeData data;
    /** The hash of the state. */
    private final StateHash hash = new StateHash();
    /** The events of the step. */
    private final Events events = new Events();
    /** The crops of each crew. */
    private final Pouch[] pouches = new Pouch[Tuning.CREWS];
    /** Who plays. */
    private final Turns turns = new Turns();
    /** The commands applied. */
    private final Aiming aiming = new Aiming();
    /** Who plays each crew, once a match started. */
    private Seats seats;
    /** The arcs shown to a person, once a match started. */
    private Ballistics ballistics;
    /** The field, once a match started. */
    private Field field;
    /** The landscape. */
    private Landscape landscape;
    /** The phase. */
    private Phase phase = Phase.OVER;
    /** Time since the start of the phase, in seconds. */
    private double time;
    /** Time the carts have been at rest, in seconds. */
    private double rest;
    /** Time left to the cart that plays, in seconds. */
    private double clock;
    /** The crew that won. */
    private int winner = NOBODY;
    /** Tells whether the shot of the turn left. */
    private boolean fired;
    /** Tells whether the events were raised by the start and not read by a step yet. */
    private boolean fresh;

    /**
     * Creates the match; {@link #start(long, Landscape, Seat, Seat, Skill)} starts it.
     *
     * @param data The data of the game.
     */
    public Match(RidgeData data)
    {
        super();

        this.data = data;
    }

    /**
     * Starts a match, on the thread that loaded the data.
     *
     * @param seed The seed of everything drawn: the ground, the places of the carts, the crew that plays first, the
     *            winds.
     * @param newLandscape The landscape.
     * @param first Who plays the first crew.
     * @param second Who plays the second crew.
     * @param skill How well the computer plays.
     */
    public void start(long seed, Landscape newLandscape, Seat first, Seat second, Skill skill)
    {
        start(seed, newLandscape, Seats.create(first, second, skill));
    }

    /**
     * Starts a match, on the thread that loaded the data.
     *
     * @param seed The seed of everything drawn.
     * @param setup What the match starts from.
     */
    public void start(long seed, Setup setup)
    {
        start(seed, setup.landscape(), setup.first(), setup.second(), setup.skill());
    }

    /**
     * Starts a match, on the thread that loaded the data.
     *
     * @param seed The seed of everything drawn.
     * @param newLandscape The landscape.
     * @param newSeats Who plays each crew.
     */
    void start(long seed, Landscape newLandscape, Seats newSeats)
    {
        landscape = newLandscape;
        seats = newSeats;
        events.clear();
        for (int i = 0; i < pouches.length; i++)
        {
            pouches[i] = new Pouch(data.getCrops());
        }
        field = new Field(data, newLandscape, seed, events, pouches);
        ballistics = new Ballistics(field, data.getCrops());
        seats.enter(field, data.getCrops());
        turns.reset(field.getRandom().nextInt(0, Tuning.CREWS - 1));
        aiming.reset();
        winner = NOBODY;
        startTurn();
        fresh = true;
    }

    /**
     * Plays one step.
     *
     * @param stepSeconds The step, in seconds.
     * @param command What the person who plays asks; read during {@link Phase#READY} and {@link Phase#AIM} only, and
     *            never when the computer plays the crew.
     */
    public void update(double stepSeconds, Command command)
    {
        if (!fresh)
        {
            events.clear();
        }
        fresh = false;
        time += stepSeconds;
        if (phase == Phase.READY)
        {
            aiming.watch(command);
        }
        else if (phase == Phase.AIM)
        {
            aim(stepSeconds, seats.choose(turns.getCrew(), command, stepSeconds, aiming.getPower()));
        }
        field.update(stepSeconds);
        advance(stepSeconds);
    }

    /**
     * Applies the command to the cart that plays and counts its time down.
     *
     * @param stepSeconds The step, in seconds.
     * @param command The command.
     */
    private void aim(double stepSeconds, Command command)
    {
        final Cart cart = getCart(turns.getCart());
        final Pouch pouch = pouches[turns.getCrew()];
        final double before = clock;
        clock = Math.max(0.0, clock - stepSeconds);
        tick(before);
        if (aiming.update(command, cart, pouch, stepSeconds) && clock > 0.0)
        {
            field.getCarts().park();
            fired = true;
            final Crop crop = getCrop();
            pouch.use(crop);
            field.getShots().fire(cart, crop, aiming.getPower());
        }
        else
        {
            field.getCarts().drive(cart.getIndex(), aiming.isCharging() ? 0 : command.getDrive());
        }
    }

    /**
     * Tells each of the last seconds of the turn.
     *
     * @param before The time left before the step, in seconds.
     */
    private void tick(double before)
    {
        final double left = Math.ceil(clock);
        if (left < Math.ceil(before) && left > 0.0 && left <= Tuning.TICKS)
        {
            events.add(EventKind.TICK, getCart(turns.getCart()), left);
        }
    }

    /**
     * Goes to the next phase when the one played is over.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void advance(double stepSeconds)
    {
        switch (phase)
        {
            case READY -> endReady();
            case AIM -> endAim();
            case FLIGHT -> endFlight();
            case SETTLE -> settle(stepSeconds);
            case SUPPLY -> endSupply();
            default -> time = 0.0;
        }
    }

    /**
     * Starts the aim once the crew had the time to get ready.
     */
    private void endReady()
    {
        if (time >= Tuning.READY_TIME)
        {
            enter(Phase.AIM);
        }
    }

    /**
     * Ends the aim once the shot left, the time is over, or the cart is lost.
     */
    private void endAim()
    {
        final Cart cart = getCart(turns.getCart());
        if (fired || clock <= 0.0 || cart.getHealth() == 0)
        {
            field.getCarts().park();
            aiming.stop();
            enter(fired ? Phase.FLIGHT : Phase.SETTLE);
        }
    }

    /**
     * Ends the flight once nothing flies, or the time is over.
     */
    private void endFlight()
    {
        if (!field.isFlying() || time >= Tuning.FLIGHT_TIME)
        {
            field.getPool().clear();
            enter(Phase.SETTLE);
        }
    }

    /**
     * Ends the turn once the supply is over.
     */
    private void endSupply()
    {
        if (isSupplied())
        {
            endTurn();
        }
    }

    /**
     * Waits for the carts and the crates to rest, then bursts the carts without health, and waits again if another one
     * was hurt.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void settle(double stepSeconds)
    {
        rest = field.isResting() ? rest + stepSeconds : 0.0;
        if (rest >= Tuning.REST_TIME || time >= Tuning.SETTLE_TIME)
        {
            if (field.getBlasts().burstWrecks())
            {
                enter(Phase.SETTLE);
            }
            else if (isDecided())
            {
                finish();
            }
            else
            {
                supply();
            }
        }
    }

    /**
     * Brings what comes between two turns: a supply crate after every third one, and the tide.
     */
    private void supply()
    {
        final Water water = field.getSite().water();
        if (turns.getNumber() >= Tuning.TIDE_TURN)
        {
            water.raise();
            if (water.isRising())
            {
                events.add(EventKind.TIDE, Tuning.WIDTH / 2.0, water.getLevel(), water.getTarget(), null);
            }
        }
        if (turns.getNumber() % Tuning.CRATE_TURNS == 0)
        {
            field.getCrates().drop();
        }
        enter(Phase.SUPPLY);
    }

    /**
     * Tells whether what comes between two turns is there.
     *
     * @return {@code true} once the water is at its level and the crates are on the ground.
     */
    private boolean isSupplied()
    {
        return !field.getSite().water().isRising()
               && (!field.getCrates().isFalling() || time >= Tuning.SUPPLY_TIME);
    }

    /**
     * Ends a turn: the match is over, or the next cart plays.
     */
    private void endTurn()
    {
        if (isDecided())
        {
            finish();
        }
        else
        {
            startTurn();
        }
    }

    /**
     * Starts a turn: the next cart, its wind, its fuel and its clock; the crew that plays second is repaired before its
     * first one.
     */
    private void startTurn()
    {
        turns.next(field.getCarts().getAll());
        field.getSite().wind().draw(field.getRandom());
        if (turns.getNumber() == Tuning.CREWS)
        {
            field.getCarts().repair(turns.getCrew(), Tuning.SECOND_REPAIR);
        }
        final Cart cart = getCart(turns.getCart());
        cart.setFuel(Tuning.FUEL);
        clock = Tuning.TURN_TIME;
        fired = false;
        aiming.start(turns.getCrew(), pouches[turns.getCrew()]);
        seats.start(cart, pouches[turns.getCrew()]);
        events.add(EventKind.TURN, cart, turns.getNumber());
        enter(Phase.READY);
    }

    /**
     * Ends the match.
     */
    private void finish()
    {
        for (int crew = 0; crew < Tuning.CREWS; crew++)
        {
            if (field.getCarts().count(crew) > 0)
            {
                winner = crew;
            }
        }
        events.add(EventKind.OVER, Tuning.WIDTH / 2.0, Tuning.HEIGHT / 2.0, winner, null);
        enter(Phase.OVER);
    }

    /**
     * Tells whether one crew or none is left.
     *
     * @return {@code true} once the match is decided.
     */
    private boolean isDecided()
    {
        boolean decided = false;
        for (int crew = 0; crew < Tuning.CREWS; crew++)
        {
            decided |= field.getCarts().count(crew) == 0;
        }
        return decided;
    }

    /**
     * Enters a phase.
     *
     * @param next The phase.
     */
    private void enter(Phase next)
    {
        phase = next;
        time = 0.0;
        rest = 0.0;
    }

    /**
     * Returns the field.
     *
     * @return The field of the match.
     */
    Field getField()
    {
        return field;
    }

    /**
     * Returns the phase.
     *
     * @return The phase, {@link Phase#OVER} before the first match.
     */
    public Phase getPhase()
    {
        return phase;
    }

    /**
     * Returns the time since the start of the phase.
     *
     * @return The time, in seconds, always {@code 0} once the match is over.
     */
    public double getPhaseTime()
    {
        return time;
    }

    /**
     * Returns the number of the turn.
     *
     * @return The number, from {@code 1}.
     */
    public int getTurn()
    {
        return turns.getNumber();
    }

    /**
     * Returns the crew that plays.
     *
     * @return {@code 0} or {@code 1}.
     */
    public int getCrew()
    {
        return turns.getCrew();
    }

    /**
     * Returns the cart that plays.
     *
     * @return Its index, read with {@link #getCart(int)}.
     */
    public int getPlayer()
    {
        return turns.getCart();
    }

    /**
     * Returns a cart.
     *
     * @param index The index, from {@code 0} to {@value Tuning#CARTS} excluded, the crews taking turns from the left to
     *            the right at the start.
     * @return The cart, the same object during a match.
     */
    public Cart getCart(int index)
    {
        return field.getCarts().getAll()[index];
    }

    /**
     * Returns the number of carts of a crew on the field.
     *
     * @param crew The crew.
     * @return The number, up to {@value Tuning#CREW_CARTS}.
     */
    public int getLeft(int crew)
    {
        return field.getCarts().count(crew);
    }

    /**
     * Returns the time left to the cart that plays.
     *
     * @return The time, in seconds, up to {@value Tuning#TURN_TIME}.
     */
    public double getClock()
    {
        return clock;
    }

    /**
     * Returns the level of the wind.
     *
     * @return The level, from {@code -10}, the strongest to the left, to {@code 10}, the strongest to the right.
     */
    public int getWind()
    {
        return field.getSite().wind().getLevel();
    }

    /**
     * Returns the level of the water.
     *
     * @return The height of its surface, in meters.
     */
    public double getWater()
    {
        return field.getSite().water().getLevel();
    }

    /**
     * Returns the crew that won.
     *
     * @return The crew, {@link #NOBODY} for a draw or before {@link Phase#OVER}.
     */
    public int getWinner()
    {
        return winner;
    }

    /**
     * Returns the crop chosen by the crew that plays.
     *
     * @return The crop.
     */
    public Crop getCrop()
    {
        return aiming.getCrop(turns.getCrew());
    }

    /**
     * Returns the power being charged.
     *
     * @return From {@value Tuning#POWER_LEAST} to {@code 1}, {@code 0} without charge.
     */
    public double getPower()
    {
        return aiming.getPower();
    }

    /**
     * Tells whether a shot is being charged.
     *
     * @return {@code true} while the charge is held.
     */
    public boolean isCharging()
    {
        return aiming.isCharging();
    }

    /**
     * Returns the number of things that fly, bounce or bore.
     *
     * @return The number.
     */
    public int getFlyingCount()
    {
        return field.getPool().getCount();
    }

    /**
     * Returns a thing that flies, bounces or bores.
     *
     * @param index The index, from {@code 0} to {@link #getFlyingCount()} excluded, in the order they were made.
     * @return The thing, valid until the next step.
     */
    public Flying getFlying(int index)
    {
        return field.getPool().get(index);
    }

    /**
     * Returns the number of supply crates on the field.
     *
     * @return The number, up to {@value Tuning#CRATES}.
     */
    public int getCrateCount()
    {
        return field.getCrates().getCount();
    }

    /**
     * Returns a supply crate.
     *
     * @param index The index, from {@code 0} to {@link #getCrateCount()} excluded, the oldest first.
     * @return The crate, valid until the next step.
     */
    public Crate getCrate(int index)
    {
        return field.getCrates().get(index);
    }

    /**
     * Returns who plays a crew.
     *
     * @param crew The crew.
     * @return Its seat.
     */
    public Seat getSeat(int crew)
    {
        return seats.get(crew);
    }

    /**
     * Returns the predictions of the arcs of this match, for example to show where the shot of a person goes.
     *
     * @return The predictions, valid until the match is started again; the computer does not use them.
     */
    public Ballistics getBallistics()
    {
        return ballistics;
    }

    /**
     * Returns the crops of a crew.
     *
     * @param crew The crew.
     * @return Its pouch.
     */
    public Pouch getPouch(int crew)
    {
        return pouches[crew];
    }

    /**
     * Returns what happened in the last step.
     *
     * @return The events, the same object always, those of the start being read after the first step.
     */
    public Events getEvents()
    {
        return events;
    }

    /**
     * Returns the landscape.
     *
     * @return The landscape.
     */
    public Landscape getLandscape()
    {
        return landscape;
    }

    /**
     * Returns the tile map of the ground.
     *
     * @return The map, owned by the data.
     */
    public TileMap getMap()
    {
        return field.getSite().ground().getMap();
    }

    /**
     * Returns the height of the ground under a point, for example to tilt a cart.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return The top of the first ground at or under the point, in meters, {@code 0} without any.
     */
    public double getFloor(double x, double y)
    {
        return field.getSite().ground().getFloor(x, y);
    }

    /**
     * Computes the hash of the state, which tells whether two machines, or a match and its replay, still play the same
     * match: the turn, its clocks, the wind and the water, every cart, and what flies. The ground is not read, the
     * carts and the shots that meet it are.
     *
     * @return The hash, the same for the same states only.
     */
    public long getHash()
    {
        hash.clear();
        hash.add(phase.ordinal());
        hash.add(turns.getNumber());
        hash.add(time);
        hash.add(clock);
        hash.add(getWind());
        hash.add(getWater());
        hash.add(aiming.getPower());
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = getCart(i);
            hash.add(cart.getHealth());
            hash.add(cart.getX());
            hash.add(cart.getY());
            hash.add(cart.getAngle());
        }
        for (int i = 0; i < getFlyingCount(); i++)
        {
            hash.add(getFlying(i).getX());
            hash.add(getFlying(i).getY());
        }
        return hash.get();
    }
}
