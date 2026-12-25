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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import java.util.List;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The figures over a duel played by a test, drawn on a recording backend.
 */
final class Troupe implements AutoCloseable
{
    /** Frame width. */
    static final int WIDTH = 640;
    /** Frame height. */
    static final int HEIGHT = 360;
    /** Entries of a frame at most. */
    private static final int ENTRIES = 4096;
    /** Steps after which a wait is given up. */
    private static final int LIMIT = 6000;
    /** Steps from the middle of the arena to its end. */
    private static final int WAY = 200;
    /** Distance two soldiers hit each other from, in meters. */
    private static final double CLOSE = 1.3;

    /** Backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, ENTRIES);
    /** Figures. */
    private final Figures figures;
    /** Duel. */
    private final Fights fights;

    /**
     * Starts a match at its fight, the soldiers within reach.
     *
     * @param left The loadout of the left soldier.
     * @param right The loadout of the right soldier.
     * @param rounds The rounds to win.
     */
    Troupe(Loadout left, Loadout right, int rounds)
    {
        backend.keepLastFrames(1);
        figures = new Figures(createResources(), backend);
        figures.setGore(true, true);
        fights = new Fights(left, right, rounds);
        fights.face(CLOSE);
        figures.start(getDuel());
        step();
    }

    /**
     * Returns the files of the game.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Duel.class);
    }

    /**
     * Advances the duel and the figures by a step.
     */
    void step()
    {
        fights.step();
        figures.update(getDuel(), Fights.STEP);
    }

    /**
     * Advances the duel and the figures.
     *
     * @param count The number of steps.
     */
    void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step();
        }
    }

    /**
     * Advances until something happens.
     *
     * @param kind What happens.
     */
    void until(EventKind kind)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            step();
            if (has(kind))
            {
                return;
            }
        }
        throw new IllegalStateException("Never " + kind);
    }

    /**
     * Advances until a phase.
     *
     * @param phase The phase.
     */
    void until(Phase phase)
    {
        for (int i = 0; i < LIMIT && getDuel().getPhase() != phase; i++)
        {
            step();
        }
    }

    /**
     * Tells whether something happened in the last step.
     *
     * @param kind What happens.
     * @return {@code true} if an event has this kind.
     */
    boolean has(EventKind kind)
    {
        boolean found = false;
        for (int i = 0; i < getDuel().getEventCount(); i++)
        {
            final DuelEvent event = getDuel().getEvent(i);
            found |= event.getKind() == kind;
        }
        return found;
    }

    /**
     * Has the left soldier attack until it lands a blow.
     *
     * @param zone The zone.
     * @param kind What the blow does.
     */
    void strike(Zone zone, EventKind kind)
    {
        fights.face(CLOSE);
        fights.attack(Side.LEFT, zone);
        until(kind);
    }

    /**
     * Has the left soldier attack until the other one dies.
     *
     * @param zone The zone.
     */
    void kill(Zone zone)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            fights.face(CLOSE);
            fights.attack(Side.LEFT, zone);
            step();
            if (has(EventKind.DEATH))
            {
                return;
            }
        }
        throw new IllegalStateException("Still alive");
    }

    /**
     * Lands the two first blows of a combination, then starts the third.
     *
     * @param side The attacker.
     * @param combo The combination.
     * @param gap The distance between the soldiers when the third starts, in meters.
     */
    void combine(Side side, Combo combo, double gap)
    {
        final Soldier attacker = getDuel().getSoldier(side);
        for (int i = 0; i < Combo.LENGTH; i++)
        {
            for (int j = 0; j < LIMIT && attacker.getMove() != Move.STAND && attacker.getMove() != Move.RECOVER; j++)
            {
                step();
            }
            fights.face(i < Combo.LENGTH - 1 ? CLOSE : gap);
            while (attacker.getMove() != Move.WINDUP)
            {
                fights.attack(side, combo.getZone(i));
                step();
            }
        }
    }

    /**
     * Has a soldier win a round at an end of the arena, or in the middle.
     *
     * @param winner The army of the winner.
     * @param end The end: {@code -1} the left one, {@code 1} the right one, {@code 0} the middle.
     */
    void win(Side winner, int end)
    {
        for (int i = 0; i < WAY; i++)
        {
            fights.getIntent(Side.LEFT).setWalk(end);
            fights.getIntent(Side.RIGHT).setWalk(end);
            step();
        }
        fights.getIntent(winner.getOther()).setWalk(0.0);
        for (int i = 0; i < LIMIT && getDuel().getPhase() == Phase.FIGHT; i++)
        {
            final double gap = getDuel().getSoldier(Side.RIGHT).getX() - getDuel().getSoldier(Side.LEFT).getX();
            fights.getIntent(winner).setWalk(gap > CLOSE ? winner.getFacing() : 0.0);
            if (gap <= CLOSE)
            {
                fights.attack(winner, Zone.MID);
            }
            step();
        }
        fights.getIntent(winner).setWalk(0.0);
    }

    /**
     * Draws a frame.
     *
     * @return The recorded entries.
     */
    List<RecordedCommand> draw()
    {
        commands.clear();
        figures.render(commands, 1.0, 0);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Returns the backend.
     *
     * @return The backend.
     */
    RecordingBackend getBackend()
    {
        return backend;
    }

    /**
     * Returns the commands.
     *
     * @return The commands.
     */
    CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Returns the figures.
     *
     * @return The figures.
     */
    Figures getFigures()
    {
        return figures;
    }

    /**
     * Returns the fixture that plays the duel.
     *
     * @return The fixture.
     */
    Fights getFights()
    {
        return fights;
    }

    /**
     * Returns the duel.
     *
     * @return The duel.
     */
    Duel getDuel()
    {
        return fights.getDuel();
    }

    /**
     * Releases the figures.
     */
    @Override
    public void close()
    {
        figures.release();
    }
}
