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

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Technique;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * Tests what the display shows of the feats of Crimson Fell on scripted duels: the arrows of a sequence and the time
 * left to end it, the glint and the pulse of a counterattack, the names of the feats and the flash (REQ-DOC-001,
 * ADR-0516).
 */
final class FeatsTest
{
    /** Sword and shield, in plate. */
    private static final Loadout SWORD = Loadout.of(Weapon.SWORD, true, ArmorGrade.PLATE);
    /** Distance of a fight, within the reach of every weapon. */
    private static final double NEAR = 1.2;
    /** Distance between two arrows. */
    private static final float STRIDE = 17.0F;
    /** Steps after which a guard raised no longer parries. */
    private static final int SETTLED = 20;

    /** Display. */
    private final HudRig rig = new HudRig();

    /**
     * Creates the test.
     */
    FeatsTest()
    {
        super();
    }

    /**
     * Starts a fight, the soldiers within reach.
     *
     * @return The fight.
     */
    private Fights fight()
    {
        final Fights fight = new Fights(SWORD, SWORD, 1);
        fight.face(NEAR);
        rig.getHud().start(fight.getDuel());
        return fight;
    }

    /**
     * Has a soldier land the next blow of its sequence.
     *
     * @param fight The fight.
     * @param side The side.
     * @param combo The combination.
     * @param rank The rank of the blow, {@code 0} or {@code 1}.
     */
    private void land(Fights fight, Side side, Combo combo, int rank)
    {
        final Technique technique = fight.getDuel().getSoldier(side).getTechnique();
        for (int i = 0; i < 60 && fight.getDuel().getSoldier(side).getMove() != Move.STAND; i++)
        {
            rig.steps(fight, 1);
        }
        fight.face(NEAR);
        fight.attack(side, combo.getZone(rank));
        for (int i = 0; i < 60 && technique.getLanded() == rank; i++)
        {
            rig.steps(fight, 1);
        }
        assertEquals(rank + 1, technique.getLanded());
    }

    /**
     * Returns the distance of a mark from the outer edge of a side.
     *
     * @param mark The mark.
     * @param side The side.
     * @return The distance, in pixels.
     */
    private static float getOuter(RenderCommand mark, Side side)
    {
        return side == Side.LEFT ? mark.getX() : Hud.WIDTH - mark.getX();
    }

    /**
     * Each blow landed adds the arrow of its zone, from the outer edge toward the clock, turned toward the opponent;
     * two that lead to a special attack add the lit arrow of the third zone, over the time left, which empties.
     *
     * @param combo The combination.
     */
    @ParameterizedTest
    @EnumSource
    void testSequence(Combo combo)
    {
        for (final Side side : Side.values())
        {
            final Fights fight = fight();
            final Duel duel = fight.getDuel();
            assertTrue(rig.getMarks(duel, HudArt.ARROW + combo.getZone(0).ordinal()).isEmpty());
            land(fight, side, combo, 0);

            final RenderCommand first = rig.getMarks(duel, HudArt.ARROW + combo.getZone(0).ordinal()).getFirst();
            assertEquals((float) Sequence.X, getOuter(first, side));
            assertEquals((float) side.getFacing(), first.getScaleX());
            assertTrue(rig.getTinted(duel, Sequence.BAR).isEmpty());

            land(fight, side, combo, 1);
            assertTrue(rig.getMarks(duel, HudArt.ARROW + combo.getZone(1).ordinal())
                          .stream()
                          .anyMatch(arrow -> getOuter(arrow, side) == Sequence.X + STRIDE));
            final RenderCommand next = rig.getMarks(duel, HudArt.ARROW_NEXT + combo.getZone(2).ordinal()).getFirst();
            assertEquals(Sequence.X + 2.0F * STRIDE, getOuter(next, side));
            final RenderCommand bar = rig.getTinted(duel, Sequence.BAR).getFirst();
            assertEquals(Sequence.BAR_WIDTH, HudRig.getWidth(bar));
            assertEquals(side == Side.LEFT, bar.getX() < Hud.WIDTH / 2.0F);
        }
    }

    /**
     * The bar follows the time left to end the combination, then everything leaves.
     */
    @Test
    void testTimeLeft()
    {
        final Fights fight = fight();
        final Duel duel = fight.getDuel();
        final Technique technique = fight.getLeft().getTechnique();
        land(fight, Side.LEFT, Combo.LUNGE, 0);
        land(fight, Side.LEFT, Combo.LUNGE, 1);
        int last = Sequence.BAR_WIDTH;
        for (int i = 0; i < 200 && technique.getLanded() > 0; i++)
        {
            final RenderCommand bar = rig.getTinted(duel, Sequence.BAR).getFirst();
            final int width = HudRig.getWidth(bar);
            assertEquals(Math.ceil(technique.getTimeLeft() / Tuning.COMBO_WINDOW * Sequence.BAR_WIDTH), width, 1.0);
            assertTrue(width <= last);
            last = width;
            rig.steps(fight, 1);
        }
        assertTrue(last <= 2);
        assertTrue(rig.getTinted(duel, Sequence.BAR).isEmpty());
        for (int mark = HudArt.ARROW; mark < HudArt.ARROW_NEXT + 3; mark++)
        {
            assertTrue(rig.getMarks(duel, mark).isEmpty());
        }
    }

    /**
     * The arrow to strike beats with the real time, until the special attack starts.
     */
    @Test
    void testBeat()
    {
        final Fights fight = fight();
        final Duel duel = fight.getDuel();
        land(fight, Side.LEFT, Combo.CRUSHER, 0);
        land(fight, Side.LEFT, Combo.CRUSHER, 1);
        final float first = getBeat(duel);
        rig.frame(duel, 0.05);
        assertTrue(first > 0.0F && getBeat(duel) != first);

        for (int i = 0; i < 60 && fight.getLeft().getTechnique().getSpecial() == null; i++)
        {
            fight.attack(Side.LEFT, Combo.CRUSHER.getZone(2));
            rig.steps(fight, 1);
        }
        assertEquals(0.0F, getBeat(duel));
        assertEquals(1, rig.getMarks(duel, HudArt.ARROW_NEXT + Combo.CRUSHER.getZone(2).ordinal()).size());
    }

    /**
     * Returns the opacity of the beat of the arrow to strike.
     *
     * @param duel The duel.
     * @return The opacity, {@code 0} without a beat.
     */
    private float getBeat(Duel duel)
    {
        final List<RenderCommand> beats = rig.getTinted(duel, Sequence.BEAT)
                                             .stream()
                                             .filter(command -> HudRig.getWidth(command) == 12)
                                             .toList();
        return beats.isEmpty() ? 0.0F : beats.getFirst().getAlpha();
    }

    /**
     * After a blow stopped, a glint runs on the endurance of the soldier that guards and fades; the counterattack that
     * lands makes the bar pulse, brighter where its endurance came back.
     *
     * @param side The side that counterattacks.
     */
    @ParameterizedTest
    @EnumSource
    void testCounter(Side side)
    {
        final Fights fight = fight();
        final Duel duel = fight.getDuel();
        final Technique technique = duel.getSoldier(side).getTechnique();
        fight.guard(side, Combo.LUNGE.getZone(0));
        rig.steps(fight, SETTLED);
        fight.attack(side.getOther(), Combo.LUNGE.getZone(0));
        assertTrue(rig.getTinted(duel, Riposte.GLINT).isEmpty());
        for (int i = 0; i < 60 && !technique.isCounterReady(); i++)
        {
            rig.steps(fight, 1);
        }

        final List<RenderCommand> glint = rig.getTinted(duel, Riposte.GLINT);
        assertEquals(4, glint.size());
        assertTrue(glint.stream().allMatch(part -> side == Side.LEFT == part.getX() < Hud.WIDTH / 2.0F));
        rig.steps(fight, 8);
        final List<RenderCommand> later = rig.getTinted(duel, Riposte.GLINT);
        assertTrue(getAlpha(later) < getAlpha(glint));

        fight.getIntent(side).setBlock(false);
        fight.face(NEAR);
        fight.attack(side, Combo.LUNGE.getZone(0));
        for (int i = 0; i < 60 && technique.getLanded() == 0; i++)
        {
            assertTrue(rig.getTinted(duel, Riposte.GAIN).isEmpty());
            rig.steps(fight, 1);
        }
        assertTrue(rig.getTinted(duel, Riposte.GLINT).isEmpty());
        final List<RenderCommand> pulse = rig.getTinted(duel, Riposte.GAIN);
        assertEquals(2, pulse.size());
        assertTrue(pulse.stream().anyMatch(part -> HudRig.getWidth(part) == Panel.ENDURANCE_WIDTH));
        final double gain = Tuning.COUNTER_GAIN / Tuning.ENDURANCE * Panel.ENDURANCE_WIDTH;
        assertTrue(pulse.stream().anyMatch(part -> Math.abs(HudRig.getWidth(part) - gain) <= 1.0));
        rig.steps(fight, 10);
        assertTrue(getAlpha(rig.getTinted(duel, Riposte.GAIN)) < getAlpha(pulse));
        rig.steps(fight, Fights.count(Riposte.PULSE_TIME));
        assertTrue(rig.getTinted(duel, Riposte.GAIN).isEmpty());
    }

    /**
     * Returns the highest opacity of commands.
     *
     * @param commands The commands.
     * @return The opacity.
     */
    private static double getAlpha(List<RenderCommand> commands)
    {
        return commands.stream().mapToDouble(RenderCommand::getAlpha).max().orElseThrow();
    }

    /**
     * The name of a feat lands larger, in gold, beside its soldier, and gives way to a shout; a match that starts
     * forgets it.
     *
     * @param side The side.
     */
    @ParameterizedTest
    @EnumSource
    void testNames(Side side)
    {
        final Fights fight = fight();
        final Duel duel = fight.getDuel();
        rig.getHud().shoutFeat(side, "SCYTHE");
        final RenderCommand first = rig.find(duel, "SCYTHE", Panel.FEAT).getFirst();
        assertEquals(3.0F, first.getScaleX());
        assertEquals(side == Side.LEFT, first.getX() < Hud.WIDTH / 2.0F);
        assertTrue(first.getY() + 3.0F * first.getSourceHeight() < Notice.BAND_Y);
        rig.steps(fight, Fights.count(Panel.FEAT_PUNCH) + 1);
        assertEquals(2.0F, rig.find(duel, "SCYTHE", Panel.FEAT).getFirst().getScaleX());

        rig.getHud().shout(side, "PARRY!");
        assertTrue(rig.find(duel, "SCYTHE", Panel.FEAT).isEmpty());
        assertTrue(rig.find(duel, "PARRY!", Panel.FEAT).isEmpty());
        rig.getHud().shoutFeat(side, "COUNTER!");
        assertFalse(rig.find(duel, "COUNTER!", Panel.FEAT).isEmpty());
        rig.getHud().start(duel);
        assertTrue(rig.find(duel, "COUNTER!", Panel.FEAT).isEmpty());
    }

    /**
     * The flash covers the frame under the display, the strongest at once, half of the picture at most, and is gone
     * ten frames later by the real time, no step needed.
     *
     * @param side The side that strikes.
     */
    @ParameterizedTest
    @EnumSource
    void testFlash(Side side)
    {
        final Duel duel = fight().getDuel();
        assertEquals(0.0, getFlash(duel, side, 0.0));
        rig.getHud().flash(side, 5.0);
        rig.getHud().flash(side.getOther(), 0.5);

        final RenderCommand veil = rig.frame(duel, 0.0).getFirst();
        assertEquals(Hud.getFlashColor(side), veil.getTint());
        assertEquals(HudRig.LAYER, veil.getLayer());
        assertEquals(Hud.WIDTH, HudRig.getWidth(veil));
        assertEquals((float) Hud.HEIGHT, veil.getScaleY() * veil.getSourceHeight());
        double last = getFlash(duel, side, Fights.STEP);
        assertEquals(Hud.FLASH_ALPHA, last, 1.0e-6);
        for (int i = 1; i < 10; i++)
        {
            final double alpha = getFlash(duel, side, Fights.STEP);
            assertTrue(alpha < last);
            assertTrue(i < 4 || alpha < Hud.FLASH_ALPHA / 2.0, "Quick out");
            last = alpha;
        }
        assertEquals(0.0, getFlash(duel, side, Fights.STEP));
    }

    /**
     * Draws a frame and returns the opacity of the flash.
     *
     * @param duel The duel.
     * @param side The side that strikes.
     * @param seconds The time of the frame.
     * @return The opacity, {@code 0} without a flash.
     */
    private double getFlash(Duel duel, Side side, double seconds)
    {
        return rig.frame(duel, seconds)
                  .stream()
                  .filter(command -> command.getTint() == Hud.getFlashColor(side))
                  .mapToDouble(RenderCommand::getAlpha)
                  .sum();
    }

    /**
     * The opacity of the veil falls with the square of the time left, at every frame; a weaker flash than the one still
     * seen is not shown, a stronger one is.
     */
    @Test
    void testFlashDecay()
    {
        final Duel duel = fight().getDuel();
        final double time = 0.16;
        rig.getHud().flash(Side.LEFT, 0.8);
        double left = time;
        for (int frame = 0; frame < 12; frame++)
        {
            final double part = left / time;
            assertEquals(0.5 * 0.8 * part * part, getFlash(duel, Side.LEFT, Fights.STEP), 1.0e-6, "Frame " + frame);
            left = Math.max(0.0, left - Fights.STEP);
        }

        rig.getHud().flash(Side.RIGHT, 1.0);
        assertEquals(0.5, getFlash(duel, Side.RIGHT, 0.04), 1.0e-6);
        rig.getHud().flash(Side.LEFT, 0.4);
        assertEquals(0.0, getFlash(duel, Side.LEFT, 0.0));
        rig.getHud().flash(Side.LEFT, 0.6);
        assertEquals(0.3, getFlash(duel, Side.LEFT, 0.0), 1.0e-6);
    }

    /**
     * A weak flash is weaker, a stronger one takes its place, and a match that starts has none.
     */
    @Test
    void testFlashStrength()
    {
        final Duel duel = fight().getDuel();
        rig.getHud().flash(Side.LEFT, 0.3);
        assertEquals(Hud.FLASH_ALPHA * 0.3, getFlash(duel, Side.LEFT, 0.0), 1.0e-6);
        rig.getHud().flash(Side.RIGHT, 0.8);
        assertEquals(0.0, getFlash(duel, Side.LEFT, 0.0));
        assertEquals(Hud.FLASH_ALPHA * 0.8, getFlash(duel, Side.RIGHT, 0.0), 1.0e-6);
        rig.getHud().start(duel);
        assertEquals(0.0, getFlash(duel, Side.RIGHT, 0.0));
    }
}
