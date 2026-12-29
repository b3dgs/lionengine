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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.DrawnShaders;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests the soldiers over a duel: what the events show, the end of a soldier by the gore chosen, what stays over the
 * rounds, and the entries of a frame (REQ-DOC-001, REQ-SKEL-006).
 */
final class FiguresTest
{
    /** Light of a night. */
    private static final int NIGHT = 0xFF6070B0;
    /** Weak loadout, without armor. */
    private static final Loadout BARE = Loadout.of(Weapon.SWORD, false, ArmorGrade.NONE);
    /** Strong loadout. */
    private static final Loadout STRONG = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE);

    /** Troupe. */
    private Troupe troupe;

    /**
     * Creates the test.
     */
    FiguresTest()
    {
        super();
    }

    /**
     * Releases the figures.
     */
    @AfterEach
    void close()
    {
        if (troupe != null)
        {
            troupe.close();
        }
    }

    /**
     * Starts a fight.
     *
     * @param right The loadout of the right soldier.
     * @return The figures.
     */
    private Figures start(Loadout right)
    {
        troupe = new Troupe(STRONG, right, 2);
        return troupe.getFigures();
    }

    /**
     * Counts the entries of a layer.
     *
     * @param frame The frame.
     * @param layer The layer.
     * @return The number.
     */
    private static long count(List<RecordedCommand> frame, int layer)
    {
        return frame.stream().filter(command -> command.getLayer() == layer).count();
    }

    /**
     * What a blow throws depends on what it lands on.
     *
     * @param armor The armor of the soldier hit.
     * @param kind The event.
     * @param sparks {@code true} for sparks.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "NONE, HIT_FLESH, false", "LEATHER, HIT_LEATHER, false", "PLATE, HIT_PLATE, true"
    })
    void testHit(ArmorGrade armor, EventKind kind, boolean sparks)
    {
        final Figures figures = start(Loadout.of(Weapon.SWORD, false, armor));
        troupe.strike(Zone.MID, kind);

        final Effects effects = figures.getEffects();
        assertTrue(effects.getSprays().getCount(SprayKind.BLOOD) > 5);
        assertEquals(sparks, effects.getSprays().getCount(SprayKind.SPARKS) > 0);
        assertTrue(figures.getFighter(Side.RIGHT).isWhite());
        assertTrue(DrawnShaders.of(troupe.draw(), GameShader.FLASH).size() > 5);
        assertEquals(1L, troupe.draw().stream().filter(command -> command.getMesh() != null).count());
        assertFalse(figures.getFighter(Side.LEFT).isWhite());
        assertTrue(figures.getFighter(Side.LEFT).getTrail().getCount() > 0);
        troupe.steps(5);
        assertFalse(figures.getFighter(Side.RIGHT).isWhite());
    }

    /**
     * Without blood a blow on flesh shows a flash, and nothing on the ground.
     */
    @Test
    void testNoBlood()
    {
        final Figures figures = start(BARE);
        figures.setGore(false, true);
        assertFalse(figures.isBlood());
        assertFalse(figures.isCuts());
        troupe.strike(Zone.MID, EventKind.HIT_FLESH);

        final Effects effects = figures.getEffects();
        assertEquals(0, effects.getSprays().getCount(SprayKind.BLOOD));
        assertEquals(1, effects.getSprays().getCount(SprayKind.FLASH));
        troupe.steps(120);
        assertEquals(0, effects.getStains().getMarks());
    }

    /**
     * A guard throws sparks from a weapon and splinters from a shield, and stops the weapon.
     *
     * @param shield {@code true} for a shield.
     * @param kind The event.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "true, BLOCK_SHIELD", "false, BLOCK_WEAPON"
    })
    void testGuard(boolean shield, EventKind kind)
    {
        final Figures figures = start(Loadout.of(Weapon.SWORD, shield, ArmorGrade.PLATE));
        troupe.getFights().guard(Side.RIGHT, Zone.MID);
        troupe.steps(40);
        troupe.strike(Zone.MID, kind);

        final Effects effects = figures.getEffects();
        assertEquals(shield, effects.getSprays().getCount(SprayKind.CHIPS_RIGHT) > 0);
        assertEquals(!shield, effects.getSprays().getCount(SprayKind.SPARKS) > 0);
        assertEquals(0, effects.getSprays().getCount(SprayKind.CHIPS_LEFT));
        troupe.step();
        assertEquals(Posture.CONTACT, figures.getFighter(Side.LEFT).getPosture().getTime(), 1.0e-9);
    }

    /**
     * A shield is battered below half of what it absorbs, then breaks in two halves, and the fist shows.
     */
    @Test
    void testShield()
    {
        final Figures figures = start(Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE));
        final Fighter guard = figures.getFighter(Side.RIGHT);
        assertEquals(Dress.WHOLE, Dress.getShield(guard.getFigure().getSkeleton()));
        troupe.getFights().guard(Side.RIGHT, Zone.MID);
        troupe.steps(40);
        troupe.strike(Zone.MID, EventKind.SHIELD_BROKEN);

        assertNull(Dress.getShield(guard.getFigure().getSkeleton()));
        assertTrue(guard.getFigure().getSkeleton().isSlotVisible(Dress.FIST));
        assertEquals(2, figures.getPieces().getCount());
        assertTrue(figures.getEffects().getSprays().getCount(SprayKind.CHIPS_RIGHT) > 20);
        assertEquals(3, figures.getEffects().getSprays().getCount(SprayKind.IRON));
    }

    /**
     * The shield of a soldier hit less hard is battered first.
     */
    @Test
    void testBattered()
    {
        troupe = new Troupe(Loadout.of(Weapon.AXE, false, ArmorGrade.NONE),
                            Loadout.of(Weapon.SWORD, true, ArmorGrade.PLATE),
                            1);
        troupe.getFights().guard(Side.RIGHT, Zone.LOW);
        troupe.steps(40);
        troupe.strike(Zone.LOW, EventKind.BLOCK_SHIELD);

        assertEquals(Dress.BATTERED,
                     Dress.getShield(troupe.getFigures().getFighter(Side.RIGHT).getFigure().getSkeleton()));
    }

    /**
     * A parry and a clash throw sparks, and the soldiers are thrown back.
     */
    @Test
    void testParryClash()
    {
        final Figures figures = start(Loadout.of(Weapon.GREATSWORD, false, ArmorGrade.NONE));
        troupe.getFights().strikeTogether(Side.LEFT, Zone.HIGH, Zone.HIGH);
        figures.update(troupe.getDuel(), Fights.STEP);
        assertTrue(troupe.has(EventKind.CLASH));
        assertTrue(figures.getEffects().getSprays().getCount(SprayKind.SPARKS) > 40);
        assertEquals("parried-two", figures.getFighter(Side.LEFT).getPosture().getName());
        assertEquals("parried-two", figures.getFighter(Side.RIGHT).getPosture().getName());

        troupe.steps(120);
        troupe.getFights().face(1.3);
        troupe.getFights().attack(Side.LEFT, Zone.MID);
        while (figures.getFighter(Side.LEFT).getPosture().getTime() < Posture.BACK
               || troupe.getFights().getLeft().getMove() != Move.WINDUP)
        {
            troupe.step();
        }
        troupe.getFights().guard(Side.RIGHT, Zone.MID);
        troupe.until(EventKind.PARRY);
        assertTrue(figures.getEffects().getSprays().getCount(SprayKind.SPARKS) > 40);
    }

    /**
     * With the cuts, the zone of the last blow decides what flies away: the part leaves, bounces, and the stump bleeds.
     *
     * @param zone The zone.
     */
    @ParameterizedTest
    @EnumSource(Zone.class)
    void testCuts(Zone zone)
    {
        final Figures figures = start(BARE);
        assertTrue(figures.isCuts());
        troupe.kill(zone);

        assertTrue(figures.isSevered());
        assertEquals(troupe.getFights().getRight().getX(), figures.getSeverX(), 0.5);
        assertEquals(1, figures.getPieces().getCount());
        assertEquals(zone == Zone.HIGH, figures.getPieces().get(0).isHead());
        final Fighter dead = figures.getFighter(Side.RIGHT);
        assertEquals(Cut.of(zone).getFall(), dead.getPosture().getName());
        int bounces = 0;
        for (int i = 0; i < 170; i++)
        {
            troupe.step();
            assertFalse(figures.isSevered());
            for (int j = 0; j < figures.getBounceCount(); j++)
            {
                bounces++;
                assertTrue(figures.getBounceStrength(j) > 0.0 && figures.getBounceStrength(j) <= 1.0);
                assertEquals(zone == Zone.HIGH, figures.isBounceHead(j));
                assertEquals(figures.getPieces().get(0).getX(), figures.getBounceX(j), 0.2);
            }
        }
        assertTrue(bounces > 0);
        assertEquals(1, figures.getEffects().getStains().getPools());
        assertTrue(figures.getEffects().getStains().getMarks() > 20);
    }

    /**
     * Without the cuts the soldier falls whole, on its blood; without blood, on nothing.
     */
    @Test
    void testFall()
    {
        for (final boolean blood : new boolean[]
        {
            true, false
        })
        {
            final Figures figures = start(BARE);
            figures.setGore(blood, false);
            troupe.kill(Zone.HIGH);
            assertFalse(figures.isSevered());
            troupe.until(EventKind.FALL);

            assertEquals("fall", figures.getFighter(Side.RIGHT).getPosture().getName());
            assertEquals(0, figures.getPieces().getCount());
            assertEquals(blood ? 1 : 0, figures.getEffects().getStains().getPools());
            assertTrue(figures.getEffects().getSprays().getCount(SprayKind.DUST) > 5);
            troupe.close();
            troupe = null;
        }
    }

    /**
     * The body, its part and its blood stay in the next round, the winner leaves, fresh soldiers come in; a new match
     * starts on a clean ground.
     */
    @Test
    void testRounds()
    {
        final Figures figures = start(BARE);
        troupe.kill(Zone.LOW);
        final double place = troupe.getFights().getRight().getX();
        final Figure body = figures.getFighter(Side.RIGHT).getFigure();
        troupe.until(Phase.INTRO);

        assertEquals(1, figures.getBodies().getLying());
        assertEquals(1, figures.getPieces().getCount());
        assertNotEquals(body, figures.getFighter(Side.RIGHT).getFigure());
        assertEquals(place, body.getX(), 1.5);
        assertFalse(figures.getFighter(Side.RIGHT).isDead());
        final double still = body.getX();
        troupe.until(Phase.FIGHT);
        assertEquals(still, body.getX());
        assertEquals(0, figures.getBodies().getLeaving());
        assertTrue(count(troupe.draw(), 1) > 15);

        figures.start(troupe.getDuel());
        assertEquals(0, figures.getBodies().getLying());
        assertEquals(0, figures.getPieces().getCount());
        assertEquals(0, figures.getEffects().getStains().getMarks());
        assertEquals(0, figures.getEffects().getStains().getPools());
    }

    /**
     * Wherever a round is won, its winner leaves by its own camp, facing the way it runs, behind the others; it is past
     * the place of the fresh soldier of its army before that one is there, and gone when the fight starts: a player
     * never sees three fighters.
     *
     * @param winner The army of the winner.
     * @param end The end of the arena the round is won at, {@code 0} for its middle.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "LEFT, -1", "LEFT, 0", "LEFT, 1", "RIGHT, -1", "RIGHT, 0", "RIGHT, 1"
    })
    void testLeave(Side winner, int end)
    {
        troupe = new Troupe(STRONG, STRONG, 2);
        final Figures figures = troupe.getFigures();
        troupe.win(winner, end);
        final Soldier fresh = troupe.getDuel().getSoldier(winner);
        final int camp = -winner.getFacing();
        boolean left = false;
        while (troupe.getDuel().getPhase() != Phase.FIGHT)
        {
            troupe.step();
            if (figures.getBodies().getLeaving() > 0)
            {
                left = true;
                final Figure figure = figures.getBodies().getLeaving(0);
                assertEquals(camp > 0, figure.getX() > figure.getX(0.0));
                assertEquals(camp < 0, figure.getSkeleton().isMirrored());
                final boolean here = troupe.getDuel().getPhase() == Phase.INTRO
                                     && Math.abs(fresh.getX()) < 2.0;
                assertFalse(here && figure.getX() * camp < fresh.getX() * camp);
            }
        }

        assertTrue(left);
        assertEquals(0, figures.getBodies().getLeaving());
        assertEquals(0, count(troupe.draw(), 2));
    }

    /**
     * The winner of the match stays with its weapon raised.
     */
    @Test
    void testWinner()
    {
        troupe = new Troupe(STRONG, BARE, 1);
        troupe.kill(Zone.MID);
        troupe.steps(300);

        assertFalse(troupe.getFigures().getFighter(Side.LEFT).isAway());
        assertEquals("victory-two", troupe.getFigures().getFighter(Side.LEFT).getPosture().getName());
    }

    /**
     * Two soldiers stand on their place of the frame, at its scale, facing each other, in the light of the hour, the
     * attacker before the other one, each over its shadow.
     */
    @Test
    void testRender()
    {
        final Figures figures = start(BARE);
        figures.setView(300.0, 280.0, 49.0, NIGHT);
        final List<RecordedCommand> frame = troupe.draw();
        final double scale = 49.0 / 64.0;

        assertEquals(2, count(frame, 0));
        assertEquals(18, count(frame, 3));
        assertEquals(18, count(frame, 4));
        final RecordedCommand left = frame.stream().filter(entry -> entry.getLayer() == 4).findFirst().orElseThrow();
        final RecordedCommand right = frame.stream().filter(entry -> entry.getLayer() == 3).findFirst().orElseThrow();
        assertEquals(scale, left.getScaleX(), 1.0e-6);
        assertEquals(-scale, right.getScaleX(), 1.0e-6);
        assertEquals(scale, right.getScaleY(), 1.0e-6);
        assertEquals(300.0 - 0.65 * 49.0, left.getX(), 30.0);
        assertEquals(300.0 + 0.65 * 49.0, right.getX(), 30.0);
        assertTrue(frame.stream().allMatch(entry -> entry.getTint() == NIGHT));

        troupe.getFights().attack(Side.RIGHT, Zone.HIGH);
        troupe.steps(3);
        final RecordedCommand front = troupe.draw()
                                            .stream()
                                            .filter(entry -> entry.getLayer() == 4)
                                            .findFirst()
                                            .orElseThrow();
        assertEquals(-scale, front.getScaleX(), 1.0e-6);
    }

    /**
     * A hop lifts the soldier, not its shadow; a landing raises dust.
     */
    @Test
    void testHop()
    {
        final Figures figures = start(BARE);
        figures.setView(320.0, 298.0, 64.0, CommandBuffer.NO_TINT);
        troupe.getFights().getIntent(Side.LEFT).setJump(true);
        troupe.steps(16);
        final RecordedCommand shadow = troupe.draw().get(0);
        assertEquals(298.0F, shadow.getY());
        assertTrue(shadow.getScaleX() < 0.8F);
        assertTrue(figures.getFighter(Side.LEFT).getFigure().getHeight() > 0.4);

        troupe.until(EventKind.LAND);
        assertTrue(figures.getEffects().getSprays().getCount(SprayKind.DUST) > 1);
    }

    /**
     * A soldier that moves behind its guard lifts its feet.
     */
    @Test
    void testShuffle()
    {
        final Figures figures = start(BARE);
        troupe.getFights().guard(Side.LEFT, Zone.MID);
        troupe.steps(20);
        final Figure figure = figures.getFighter(Side.LEFT).getFigure();
        final double rest = figure.getBoneHeight(Bones.FOOT);
        troupe.getFights().getIntent(Side.LEFT).setWalk(-1.0);
        double highest = 0.0;
        for (int i = 0; i < 90; i++)
        {
            troupe.step();
            highest = Math.max(highest, figure.getBoneHeight(Bones.FOOT));
        }

        assertTrue(highest > rest + 0.02);
    }

    /**
     * The menu shows a soldier of each army, dressed again when its loadout changes.
     */
    @Test
    void testPreview()
    {
        final Figures figures = start(BARE);
        final CommandBuffer commands = troupe.getCommands();
        commands.clear();
        figures.renderPreview(commands, Side.LEFT, BARE, 0.5, 100.0, 300.0, 1.5, 2);
        final int bare = commands.size();
        figures.renderPreview(commands, Side.RIGHT, Loadout.DEFAULT, 0.5, 500.0, 300.0, 1.5, 2);
        assertEquals(19, bare);
        assertEquals(38, commands.size());
        troupe.getBackend().present(commands);
        final List<RecordedCommand> frame = troupe.getBackend().getLastFrame();
        assertEquals(1.5F, frame.get(1).getScaleX());
        assertEquals(-1.5F, frame.get(bare + 1).getScaleX());
        assertTrue(frame.stream().allMatch(entry -> entry.getLayer() == 2));
        assertEquals(100.0F, frame.get(1).getX(), 60.0F);
        assertEquals(500.0F, frame.get(bare + 1).getX(), 60.0F);
    }

    /**
     * Releasing twice does nothing more, and frees every texture.
     */
    @Test
    void testRelease()
    {
        final Figures figures = start(BARE);
        final int texture = troupe.draw().get(0).getTexture();
        assertTrue(troupe.getBackend().isAlive(texture));

        figures.release();
        figures.release();

        assertFalse(troupe.getBackend().isAlive(texture));
    }
}
