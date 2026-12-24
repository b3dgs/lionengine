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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * Tests the display of a match of Crimson Fell on scripted duels: the bars of the health and of the endurance, the
 * shield, the rounds, the clock, the names, the notices and the shouts (REQ-DOC-001, ADR-0504).
 */
final class HudTest
{
    /** Sword and shield, without armor. */
    private static final Loadout SWORD = Loadout.of(Weapon.SWORD, true, ArmorGrade.NONE);
    /** Greataxe, without armor. */
    private static final Loadout GREATAXE = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE);
    /** Axe, without armor. */
    private static final Loadout AXE = Loadout.of(Weapon.AXE, false, ArmorGrade.NONE);
    /** Colors of the health, by side. */
    private static final int[] HEALTH =
    {
        0xFFF0414A, 0xFF4A92FF
    };
    /** Colors of the names, by side. */
    private static final int[] LETTERS =
    {
        0xFFB4A6, 0xACD4FF
    };
    /** Color of a notice. */
    private static final int GOLD = 0xFFC634;
    /** The white of a notice that lands. */
    private static final int WHITE = 0xFFFFFF;
    /** Distance of a fight, within the reach of every weapon. */
    private static final double NEAR = 1.2;
    /** Distance no weapon reaches from. */
    private static final double FAR = 5.0;

    /** Display. */
    private final HudRig rig = new HudRig();

    /**
     * Creates the test.
     */
    HudTest()
    {
        super();
    }

    /**
     * Starts a fight, the soldiers at a distance.
     *
     * @param left The loadout of the left soldier.
     * @param right The loadout of the right soldier.
     * @param rounds The rounds to win.
     * @param gap The distance.
     * @return The fight.
     */
    private Fights fight(Loadout left, Loadout right, int rounds, double gap)
    {
        final Fights fight = new Fights(left, right, rounds);
        fight.face(gap);
        rig.getHud().start(fight.getDuel());
        return fight;
    }

    /**
     * Plays a fight until something happens, followed by the display.
     *
     * @param fight The fight.
     * @param kind What happens.
     */
    private void until(Fights fight, EventKind kind)
    {
        fight.forget();
        for (int i = 0; i < 1000 && fight.count(kind) == 0; i++)
        {
            rig.steps(fight, 1);
        }
        assertTrue(fight.count(kind) > 0);
    }

    /**
     * Returns the only stretch of a color.
     *
     * @param duel The duel.
     * @param tint The color.
     * @return The command.
     */
    private RenderCommand only(Duel duel, int tint)
    {
        final List<RenderCommand> found = rig.getTinted(duel, tint);
        assertEquals(1, found.size());
        return found.getFirst();
    }

    /**
     * Exhausts the left soldier behind its guard.
     *
     * @return The fight.
     */
    private Fights exhaust()
    {
        final Loadout guard = Loadout.of(Weapon.SWORD, false, ArmorGrade.PLATE);
        final Fights fight = fight(guard, GREATAXE, 1, NEAR);
        fight.guard(Side.LEFT, Zone.LOW);
        for (int i = 0; i < 6 && fight.getLeft().getMove() != Move.EXHAUSTED; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.RIGHT, Zone.LOW);
            rig.steps(fight, 1);
            for (int j = 0; j < 60 && fight.getLeft().getMove() != Move.EXHAUSTED; j++)
            {
                rig.steps(fight, 1);
            }
        }
        assertEquals(Move.EXHAUSTED, fight.getLeft().getMove());
        return fight;
    }

    /**
     * A match starts with full bars, the two sides mirrored about the middle, on the layers of the display.
     */
    @Test
    void testStart()
    {
        final Fights fight = fight(SWORD, SWORD, 2, FAR);
        final Duel duel = fight.getDuel();
        final RenderCommand left = only(duel, HEALTH[0]);
        final RenderCommand right = only(duel, HEALTH[1]);

        assertEquals(Panel.HEALTH_WIDTH, HudRig.getWidth(left));
        assertEquals(Panel.HEALTH_WIDTH, HudRig.getWidth(right));
        assertEquals((float) Panel.HEALTH_X, left.getX());
        assertEquals((float) (Hud.WIDTH - Panel.HEALTH_X - Panel.HEALTH_WIDTH), right.getX());
        assertTrue(rig.getTinted(duel, Panel.LOSS).isEmpty());
        assertEquals(2, rig.getMarks(duel, HudArt.BLADE_READY).size());
        for (final RenderCommand command : rig.frame(duel, 0.0))
        {
            assertTrue(command.getLayer() == HudRig.TEXT_LAYER
                       || command.getLayer() >= HudRig.LAYER && command.getLayer() < HudRig.LAYER + Hud.LAYERS);
            assertTrue(command.getY() < 80.0F, "The fight is under the display");
        }
    }

    /**
     * A blow takes its part of the bar at once, toward the outside; the health lost stays pale a moment, then shrinks.
     *
     * @param side The side hit.
     */
    @ParameterizedTest
    @EnumSource
    void testBlow(Side side)
    {
        final Fights fight = fight(GREATAXE, GREATAXE, 1, NEAR);
        final Duel duel = fight.getDuel();
        fight.attack(side.getOther(), Zone.MID);
        until(fight, EventKind.HIT_FLESH);

        final double part = duel.getSoldier(side).getHealth() / Tuning.HEALTH;
        final RenderCommand health = only(duel, HEALTH[side.ordinal()]);
        final RenderCommand loss = only(duel, Panel.LOSS);
        final int width = HudRig.getWidth(health);
        final int lost = HudRig.getWidth(loss);
        assertEquals(Math.ceil(part * Panel.HEALTH_WIDTH), width, 0.0);
        assertEquals(Panel.HEALTH_WIDTH, width + lost);
        final float outer = side == Side.LEFT ? health.getX() : Hud.WIDTH - health.getX() - width;
        assertEquals((float) Panel.HEALTH_X, outer);
        assertEquals(side == Side.LEFT ? health.getX() + width : health.getX() - lost, loss.getX());

        rig.steps(fight, Fights.count(Panel.LOSS_HOLD) - 1);
        assertEquals(lost, HudRig.getWidth(only(duel, Panel.LOSS)), "Held");
        rig.steps(fight, 10);
        final int later = HudRig.getWidth(only(duel, Panel.LOSS));
        assertTrue(later < lost, "Shrinking");
        rig.steps(fight, Fights.count(Tuning.HEALTH / Panel.LOSS_RATE));
        assertTrue(rig.getTinted(duel, Panel.LOSS).isEmpty());
        assertEquals(width, HudRig.getWidth(only(duel, HEALTH[side.ordinal()])));
    }

    /**
     * The endurance is cut by the cost of a front attack: the parts that pay one are lit, what is over is dull, and
     * there are fewer parts with a heavier weapon.
     */
    @Test
    void testEndurance()
    {
        final Fights fight = fight(SWORD, GREATAXE, 1, FAR);
        final Duel duel = fight.getDuel();
        final int cuts = countCuts(duel);
        assertEquals((int) (Tuning.ENDURANCE / SWORD.getAttackCost(Zone.MID))
                     + (int) (Tuning.ENDURANCE / GREATAXE.getAttackCost(Zone.MID)),
                     cuts);

        fight.attack(Side.LEFT, Zone.MID);
        rig.steps(fight, 1);
        final double cost = SWORD.getAttackCost(Zone.MID);
        final int paid = (int) (fight.getLeft().getEndurance() / cost);
        assertEquals((int) (Tuning.ENDURANCE / cost) - 1, paid);
        final RenderCommand ready = rig.getTinted(duel, Panel.READY).getFirst();
        final RenderCommand rest = rig.getTinted(duel, Panel.SHORT).getFirst();
        assertEquals((float) Panel.ENDURANCE_X, ready.getX());
        assertEquals(Math.ceil(paid * cost / Tuning.ENDURANCE * Panel.ENDURANCE_WIDTH), HudRig.getWidth(ready), 0.0);
        assertEquals(ready.getX() + HudRig.getWidth(ready), rest.getX());
        assertEquals(Math.ceil(fight.getLeft().getEndurance() / Tuning.ENDURANCE * Panel.ENDURANCE_WIDTH),
                     HudRig.getWidth(ready) + (double) HudRig.getWidth(rest));
        assertEquals(cuts, countCuts(duel), "The cuts stay in the empty part");
    }

    /**
     * Counts the cuts of the endurance bars.
     *
     * @param duel The duel.
     * @return The number of cuts.
     */
    private int countCuts(Duel duel)
    {
        return (int) rig.getTinted(duel, 0xFF000000 | Lettering.OUTLINE)
                        .stream()
                        .filter(command -> HudRig.getWidth(command) == 2)
                        .count();
    }

    /**
     * An attack without the endurance it costs makes the bar flash and the blade turn red for a moment; without the
     * endurance of the cheapest attack, the blade is dark and the bar is ash.
     */
    @Test
    void testTired()
    {
        final Fights fight = fight(SWORD, GREATAXE, 1, FAR);
        final Duel duel = fight.getDuel();
        fight.getIntent(Side.RIGHT).setAim(Zone.LOW);
        final double cheapest = GREATAXE.getAttackCost(Zone.LOW);
        while (fight.getRight().getEndurance() >= cheapest)
        {
            fight.attack(Side.RIGHT, Zone.LOW);
            rig.steps(fight, 1);
        }
        assertEquals(1, rig.getMarks(duel, HudArt.BLADE_DARK).size());
        assertEquals(1, rig.getMarks(duel, HudArt.BLADE_READY).size());
        assertEquals(1, rig.getTinted(duel, Panel.ASH).size());
        assertTrue(rig.getTinted(duel, Panel.ALARM).isEmpty());

        fight.forget();
        while (fight.count(EventKind.TIRED) == 0)
        {
            fight.attack(Side.RIGHT, Zone.LOW);
            rig.steps(fight, 1);
        }
        int lit = 0;
        for (int i = 0; i < Fights.count(Panel.REFUSED_TIME) - 1; i++)
        {
            final List<RenderCommand> alarm = rig.getTinted(duel, Panel.ALARM);
            lit += alarm.size();
            assertTrue(alarm.stream().allMatch(command -> command.getX() > Hud.WIDTH / 2.0F));
            assertEquals(1, rig.getMarks(duel, HudArt.BLADE_REFUSED).size());
            rig.steps(fight, 1);
        }
        assertTrue(lit > 5 && lit < 25, "Blinking: " + lit);
        rig.steps(fight, 2);
        assertTrue(rig.getTinted(duel, Panel.ALARM).isEmpty());
        assertTrue(rig.getMarks(duel, HudArt.BLADE_REFUSED).isEmpty());
    }

    /**
     * An exhausted soldier has its endurance pulse in red with the real time, during a pause too, until it recovers.
     */
    @Test
    void testExhausted()
    {
        final Fights fight = exhaust();
        final Duel duel = fight.getDuel();
        assertEquals(1, rig.getMarks(duel, HudArt.BLADE_REFUSED).size());
        final RenderCommand first = only(duel, Panel.ALARM);
        assertTrue(first.getX() < Hud.WIDTH / 2.0F);
        assertEquals(Panel.ENDURANCE_WIDTH, HudRig.getWidth(first));
        rig.frame(duel, 0.15);
        final float later = only(duel, Panel.ALARM).getAlpha();
        assertTrue(Math.abs(later - first.getAlpha()) > 0.1F);
        assertTrue(rig.getTinted(duel, Panel.READY).stream().allMatch(ready -> ready.getX() > Hud.WIDTH / 2.0F));

        fight.getIntent(Side.LEFT).clear();
        for (int i = 0; i < 200 && fight.getLeft().getMove() == Move.EXHAUSTED; i++)
        {
            rig.steps(fight, 1);
        }
        assertTrue(rig.getTinted(duel, Panel.ALARM).isEmpty());
    }

    /**
     * A shield is shown while its soldier has it, more broken as it wears, with a bar of what is left.
     */
    @Test
    void testShield()
    {
        final Fights fight = fight(SWORD, AXE, 1, NEAR);
        final Duel duel = fight.getDuel();
        assertEquals(1, rig.getMarks(duel, HudArt.SHIELD).size());
        assertTrue(rig.getMarks(duel, HudArt.SHIELD + HudArt.SHIELD_STATES).isEmpty(), "The right one has none");
        final int full = HudRig.getWidth(only(duel, 0xFFE0A65C));

        fight.guard(Side.LEFT, Zone.LOW);
        fight.steps(20);
        fight.attack(Side.RIGHT, Zone.LOW);
        until(fight, EventKind.BLOCK_SHIELD);
        assertTrue(rig.getMarks(duel, HudArt.SHIELD).isEmpty());
        assertEquals(1, rig.getMarks(duel, HudArt.SHIELD + 2).size());
        final int worn = HudRig.getWidth(only(duel, 0xFFE0A65C));
        assertEquals(Math.ceil(full * fight.getLeft().getShield() / Tuning.SHIELD), worn, 0.0);

        fight.steps(60);
        fight.face(NEAR);
        fight.attack(Side.RIGHT, Zone.LOW);
        until(fight, EventKind.SHIELD_BROKEN);
        assertTrue(rig.getTinted(duel, 0xFFE0A65C).isEmpty());
        for (int state = 0; state < HudArt.SHIELD_STATES; state++)
        {
            assertTrue(rig.getMarks(duel, HudArt.SHIELD + state).isEmpty());
        }
    }

    /**
     * There is one mark by round to win on each side, the one next to the clock won first.
     *
     * @param rounds The rounds to win.
     */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void testRounds(int rounds)
    {
        final Fights fight = fight(SWORD, GREATAXE, rounds, FAR);
        final Duel duel = fight.getDuel();
        assertEquals(2 * rounds, rig.getMarks(duel, HudArt.PIP_OPEN).size());

        for (int i = 0; i < 2000 && duel.getWins(Side.RIGHT) == 0; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.RIGHT, Zone.HIGH);
            rig.steps(fight, 1);
        }
        final List<RenderCommand> won = rig.getMarks(duel, HudArt.PIP_WON + 1);
        assertEquals(1, won.size());
        assertTrue(rig.getMarks(duel, HudArt.PIP_WON).isEmpty());
        final List<RenderCommand> open = rig.getMarks(duel, HudArt.PIP_OPEN);
        assertEquals(2 * rounds - 1, open.size());
        assertTrue(open.stream().allMatch(pip -> pip.getX() < won.getFirst().getX() == pip.getX() < Hud.WIDTH / 2.0F));
        assertEquals(rounds == 1 ? Phase.MATCH_END : Phase.ROUND_END, duel.getPhase());
    }

    /**
     * The clock tells the seconds left, rounded up; the last ten are red, each larger as it starts.
     */
    @Test
    void testClock()
    {
        final Fights fight = fight(SWORD, SWORD, 1, FAR);
        final Duel duel = fight.getDuel();
        final List<RenderCommand> plain = rig.find(duel, "90", Hud.CLOCK & WHITE);
        assertEquals(2, plain.size());
        assertEquals(3.0F, plain.getFirst().getScaleX());

        fight.until(state -> state.getTimeLeft() <= Tuning.WARNING_SECONDS + 0.5);
        assertEquals(2, rig.find(duel, "11", Hud.CLOCK & WHITE).size());
        assertTrue(rig.find(duel, "11", Hud.CLOCK_LOW & WHITE).isEmpty());
        until(fight, EventKind.TIME_WARNING);
        assertEquals(4.0F, rig.find(duel, "10", Hud.CLOCK_LOW & WHITE).getFirst().getScaleX());
        rig.steps(fight, 30);
        assertEquals(3.0F, rig.find(duel, "10", Hud.CLOCK_LOW & WHITE).getFirst().getScaleX());

        fight.until(EventKind.TIME_UP);
        assertEquals(3.0F, rig.find(duel, "0", Hud.CLOCK_LOW & WHITE).getFirst().getScaleX());
    }

    /**
     * A name of twelve capitals is written twice its size and stays clear of the rounds, a longer one at its own size;
     * the name of the right soldier ends at the edge of the frame.
     */
    @Test
    void testNames()
    {
        final Duel duel = fight(SWORD, SWORD, 3, FAR).getDuel();
        assertTrue(rig.find(duel, "MMMMMMMMMMMM", LETTERS[0]).isEmpty());
        rig.getHud().setName(Side.LEFT, "MMMMMMMMMMMM");
        rig.getHud().setName(Side.RIGHT, "MMMMMMMMMMMMMMMMMMMM");

        final List<RenderCommand> left = rig.find(duel, "MMMMMMMMMMMM", LETTERS[0]);
        final float pip = rig.getMarks(duel, HudArt.PIP_OPEN).getFirst().getX();
        assertEquals(2.0F, left.getFirst().getScaleX());
        assertTrue(left.getLast().getX() + 2.0F * left.getLast().getSourceWidth() < pip);
        final RenderCommand last = rig.find(duel, "MMMMMMMMMMMMMMMMMMMM", LETTERS[1]).getLast();
        assertEquals(1.0F, last.getScaleX());
        assertEquals(Hud.WIDTH - 8.0F, last.getX() + last.getSourceWidth());
    }

    /**
     * A notice lands larger and white, takes its size and its color, then fades and leaves; its band closes with it.
     */
    @Test
    void testNotice()
    {
        final Fights fight = fight(SWORD, SWORD, 1, FAR);
        final Duel duel = fight.getDuel();
        final String line = "FIGHT!";
        rig.getHud().announce(line, 1.0, GOLD);

        final float large = rig.find(duel, line, WHITE).getFirst().getScaleX();
        final float narrow = getBandHeight(duel);
        rig.steps(fight, Fights.count(Notice.FLASH) + 1);
        final RenderCommand settled = rig.find(duel, line, GOLD).getFirst();
        assertEquals(large - 1.0F, settled.getScaleX());
        assertEquals(0xFF, settled.getTint() >>> 24);
        assertTrue(narrow < getBandHeight(duel));
        assertEquals((float) Notice.BAND_HEIGHT, getBandHeight(duel));

        rig.steps(fight, 45);
        assertTrue(rig.find(duel, line, GOLD).getFirst().getTint() >>> 24 < 0xFF, "Fading");
        assertTrue(getBandHeight(duel) < Notice.BAND_HEIGHT);
        rig.steps(fight, 10);
        assertTrue(rig.find(duel, line, GOLD).isEmpty());
        assertEquals(0.0F, getBandHeight(duel));
    }

    /**
     * Returns the height of the band behind a notice.
     *
     * @param duel The duel.
     * @return The height, in pixels, {@code 0} without a band.
     */
    private float getBandHeight(Duel duel)
    {
        return rig.getTinted(duel, 0xFF000000 | Lettering.OUTLINE)
                  .stream()
                  .filter(command -> HudRig.getWidth(command) == Hud.WIDTH)
                  .map(command -> Float.valueOf(command.getScaleY() * command.getSourceHeight()))
                  .findFirst()
                  .orElse(Float.valueOf(0.0F))
                  .floatValue();
    }

    /**
     * A notice of twenty-two capitals stays in the frame, even as it lands; another one takes its place, and a match
     * that starts has none.
     */
    @Test
    void testNoticeFits()
    {
        final Fights fight = fight(SWORD, SWORD, 1, FAR);
        final Duel duel = fight.getDuel();
        final String line = "MMMMMMMMMMMMMMMMMMMMMM";
        rig.getHud().announce(line, 1.0, GOLD);
        for (int i = 0; i < 2; i++)
        {
            final List<RenderCommand> glyphs = rig.find(duel, line, i == 0 ? WHITE : GOLD);
            final RenderCommand last = glyphs.getLast();
            final float left = glyphs.getFirst().getX();
            final float right = last.getX() + last.getScaleX() * last.getSourceWidth();
            assertTrue(left > 0.0F && right < Hud.WIDTH);
            assertEquals(Hud.WIDTH, left + right, 2.0F, "In the middle");
            assertTrue(last.getScaleX() >= 3.0F);
            rig.steps(fight, 20);
        }

        rig.getHud().announce("ROUND 2", 1.0, GOLD);
        assertTrue(rig.find(duel, line, GOLD).isEmpty());
        assertFalse(rig.find(duel, "ROUND 2", WHITE).isEmpty());
        rig.getHud().start(duel);
        assertTrue(rig.find(duel, "ROUND 2", WHITE).isEmpty());
    }

    /**
     * A shout stands under the bars of its soldier, rises, fades and leaves.
     *
     * @param side The side.
     */
    @ParameterizedTest
    @EnumSource
    void testShout(Side side)
    {
        final Fights fight = fight(SWORD, SWORD, 1, FAR);
        final Duel duel = fight.getDuel();
        final int color = LETTERS[side.ordinal()];
        rig.getHud().shout(side, "PARRY");
        rig.steps(fight, 1);

        final RenderCommand first = rig.find(duel, "PARRY", color).getFirst();
        assertEquals(side == Side.LEFT, first.getX() < Hud.WIDTH / 2.0F);
        assertEquals(0xFF, first.getTint() >>> 24);
        rig.steps(fight, Fights.count(Panel.SHOUT_TIME * 0.8));
        final RenderCommand later = rig.find(duel, "PARRY", color).getFirst();
        assertTrue(later.getY() < first.getY());
        assertTrue(later.getTint() >>> 24 < 0xFF);
        rig.steps(fight, Fights.count(Panel.SHOUT_TIME * 0.2) + 1);
        assertTrue(rig.find(duel, "PARRY", color).isEmpty());
    }

    /**
     * A match that starts forgets the blows, the refusals and the shouts of the last one.
     */
    @Test
    void testRestart()
    {
        final Fights first = fight(SWORD, GREATAXE, 1, NEAR);
        first.attack(Side.RIGHT, Zone.HIGH);
        until(first, EventKind.HIT_FLESH);
        rig.getHud().shout(Side.LEFT, "PARRY");
        assertFalse(rig.getTinted(first.getDuel(), Panel.LOSS).isEmpty());

        final Duel duel = fight(SWORD, GREATAXE, 1, FAR).getDuel();

        assertTrue(rig.getTinted(duel, Panel.LOSS).isEmpty());
        assertTrue(rig.find(duel, "PARRY", LETTERS[0]).isEmpty());
        assertTrue(rig.getTinted(duel, Panel.ALARM).isEmpty());
    }

    /**
     * The release frees every texture, and a second one does nothing.
     */
    @Test
    void testRelease()
    {
        final Duel duel = fight(SWORD, SWORD, 1, FAR).getDuel();
        final List<Integer> textures = rig.frame(duel, 0.0)
                                          .stream()
                                          .filter(command -> command.getLayer() < HudRig.TEXT_LAYER)
                                          .map(command -> Integer.valueOf(command.getTexture()))
                                          .distinct()
                                          .toList();
        assertEquals(5, textures.size());
        assertTrue(textures.stream().allMatch(texture -> rig.getBackend().isAlive(texture.intValue())));

        rig.getHud().release();
        rig.getHud().release();

        assertTrue(textures.stream().noneMatch(texture -> rig.getBackend().isAlive(texture.intValue())));
    }
}
