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
package com.b3dgs.lionengine.showcase.fell.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * Tests of {@link Notices} over duels played without a scene: the rounds, the signal to fight, the winners told after
 * the blow, the end of the time first, and the shouts beside the soldiers.
 */
final class NoticesTest
{
    /** The loadout of a soldier that kills fast. */
    private static final Loadout KILLER = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE);

    /** Distance two soldiers strike each other from, in meters: a little more than in contact. */
    private static final double NEAR = Tuning.BODY + 0.1;

    /** The game. */
    private FellRig rig;
    /** The notices. */
    private Notices notices;

    /**
     * Creates the notices.
     */
    @BeforeEach
    void create()
    {
        rig = new FellRig();
        notices = new Notices(rig.getGame());
        notices.start();
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Steps a duel with its notices.
     *
     * @param fights The duel.
     */
    private void step(Fights fights)
    {
        fights.step();
        notices.update(fights.getDuel(), Fights.STEP);
    }

    /**
     * Steps a duel with its notices until something happens.
     *
     * @param fights The duel.
     * @param kind What happens.
     */
    private void until(Fights fights, EventKind kind)
    {
        fights.forget();
        while (fights.count(kind) == 0)
        {
            step(fights);
        }
    }

    /**
     * Lets the left soldier kill the right one.
     *
     * @param fights The duel.
     */
    private void kill(Fights fights)
    {
        fights.forget();
        while (fights.count(EventKind.DEATH) == 0)
        {
            fights.face(NEAR);
            fights.attack(Side.LEFT, Zone.HIGH);
            step(fights);
        }
    }

    /**
     * A round is told by its number and the last one by its name, then the signal; the winner a moment after the blow.
     */
    @Test
    void testRounds()
    {
        final Fights fights = new Fights(KILLER, KILLER, 2);
        kill(fights);
        assertEquals("CRIMSON WINS", notices.getNext());
        assertNull(notices.getShown());
        for (int i = 0; i < Fights.count(0.7); i++)
        {
            step(fights);
        }
        assertEquals("CRIMSON WINS", notices.getShown());
        assertNull(notices.getNext());

        until(fights, EventKind.ROUND_START);
        assertEquals("ROUND 2", notices.getShown());
        until(fights, EventKind.FIGHT_START);
        assertEquals("FIGHT!", notices.getShown());

        fights.forget();
        while (fights.count(EventKind.DEATH) == 0)
        {
            fights.face(NEAR);
            fights.attack(Side.RIGHT, Zone.HIGH);
            step(fights);
        }
        assertEquals("AZURE WINS", notices.getNext());
        until(fights, EventKind.ROUND_START);
        assertEquals("LAST ROUND", notices.getShown());
        until(fights, EventKind.FIGHT_START);
        kill(fights);
        assertEquals(Phase.MATCH_END, fights.getDuel().getPhase());
        assertEquals("CRIMSON VICTORY!", notices.getNext());
    }

    /**
     * The end of the time is told at once, then the draw.
     */
    @Test
    void testTime()
    {
        final Fights fights = new Fights(KILLER, KILLER);
        until(fights, EventKind.TIME_UP);

        assertEquals("TIME UP", notices.getShown());
        assertEquals("DRAW", notices.getNext());
        for (int i = 0; i < Fights.count(0.9); i++)
        {
            step(fights);
        }
        assertEquals("TIME UP", notices.getShown());
        for (int i = 0; i < Fights.count(0.2); i++)
        {
            step(fights);
        }
        assertEquals("DRAW", notices.getShown());
    }

    /**
     * A parry, a shield broken and a guard broken are shouted beside their soldier.
     */
    @Test
    void testShouts()
    {
        final Fights fights = new Fights(KILLER, Loadout.DEFAULT);
        fights.face(NEAR);
        fights.attack(Side.LEFT, Zone.MID);
        while (fights.count(EventKind.SWING) == 0)
        {
            step(fights);
        }
        assertNull(notices.getShout(Side.RIGHT));
        fights.guard(Side.RIGHT, Zone.MID);
        fights.forget();
        for (int i = 0; i < 6000 && notices.getShout(Side.RIGHT) == null; i++)
        {
            fights.face(NEAR);
            fights.attack(Side.LEFT, Zone.MID);
            step(fights);
        }
        assertNotNull(notices.getShout(Side.RIGHT));
        assertNull(notices.getShout(Side.LEFT));

        notices.start();
        assertNull(notices.getShout(Side.RIGHT));
    }

    /**
     * The notices are in the language of the player.
     */
    @Test
    void testLanguage()
    {
        rig.getGame().getStrings().setLanguage(Language.GERMAN);
        notices.start();
        final Fights fights = new Fights(KILLER, KILLER, 2);
        kill(fights);
        assertEquals("ROT GEWINNT", notices.getNext());
        until(fights, EventKind.ROUND_START);
        assertEquals("RUNDE 2", notices.getShown());
    }
}
