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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * The display of one soldier, at the top of its side of the frame: its name and its rounds, its health, its endurance,
 * its shield and the word shouted under them (ADR-0504).
 *
 * <p>
 * The display is laid out from the outer edge of the frame toward the clock, so that the two sides are mirrored: every
 * place below is a distance from that edge. The bars empty toward the outside.
 * </p>
 *
 * <p>
 * The endurance tells what it buys. It is cut into parts of the cost of one front attack with what the soldier
 * carries: the lit parts are the attacks it can still pay, the last one, incomplete, is dull. The blade beside it is
 * lit while the cheapest attack can start; without it the bar turns to ash. An attack refused makes the bar flash, and
 * an exhausted soldier has it pulse in red. The sequence of blows it landed ({@link Sequence}) stands under it, and the
 * moment to strike back ({@link Riposte}) shines on it.
 * </p>
 */
final class Panel
{
    /** Top of the frame of the bars, in pixels. */
    static final int FRAME_Y = 19;
    /** Outer edge of the health. */
    static final int HEALTH_X = 38;
    /** Top of the health. */
    static final int HEALTH_Y = FRAME_Y + 4;
    /** Width of a full health. */
    static final int HEALTH_WIDTH = 242;
    /** Outer edge of the endurance. */
    static final int ENDURANCE_X = 56;
    /** Top of the endurance. */
    static final int ENDURANCE_Y = FRAME_Y + 20;
    /** Width of a full endurance. */
    static final int ENDURANCE_WIDTH = 214;
    /** Time the health just lost stays before it shrinks, in seconds. */
    static final double LOSS_HOLD = 0.45;
    /** Health lost that goes away in a second. */
    static final double LOSS_RATE = 70.0;
    /** Time the endurance flashes when an attack is refused, in seconds. */
    static final double REFUSED_TIME = 0.5;
    /** Color of the name of a feat, without opacity. */
    static final int FEAT = 0xFFD84A;
    /** Time the name of a feat is larger as it lands, in seconds. */
    static final double FEAT_PUNCH = 0.08;
    /** Time a shout shows, in seconds. */
    static final double SHOUT_TIME = 1.1;
    /** Color of the health just lost. */
    static final int LOSS = 0xFFFFEDB8;
    /** Color of the part of the endurance that pays front attacks. */
    static final int READY = 0xFFFFC634;
    /** Color of the part of the endurance short of a front attack. */
    static final int SHORT = 0xFFB4761E;
    /** Color of the endurance that pays no attack. */
    static final int ASH = 0xFF8C8490;
    /** Color of an attack refused and of an exhausted soldier. */
    static final int ALARM = 0xFFFF3A2C;
    /** Color of the bottom of the bars. */
    static final int TRACK = 0xFF2C2230;

    /** Colors of the health, by side. */
    private static final int[] HEALTH =
    {
        0xFFF0414A, 0xFF4A92FF
    };
    /** Colors of the names and of the shouts, by side, without opacity. */
    private static final int[] LETTERS =
    {
        0xFF9486, 0x86BCFF
    };
    /** Zones. */
    private static final Zone[] ZONES = Zone.values();
    /** Outer edge of the display. */
    private static final int EDGE = 8;
    /** Top of the name. */
    private static final int NAME_Y = 1;
    /** Width left to the name beside the rounds. */
    private static final int NAME_WIDTH = 216;
    /** Width of the arms of the army. */
    private static final int EMBLEM_WIDTH = 30;
    /** Size of a mark. */
    private static final int MARK = 16;
    /** Outer edge of the round next to the clock. */
    private static final int PIP_X = 264;
    /** Top of the rounds. */
    private static final int PIP_Y = 2;
    /** Outer edge of the lamp of the attacks. */
    private static final int BLADE_X = EDGE + EMBLEM_WIDTH;
    /** Top of the lamp of the attacks. */
    private static final int BLADE_Y = FRAME_Y + 17;
    /** Outer edge of the shield. */
    private static final int SHIELD_X = 12;
    /** Top of the shield. */
    private static final int SHIELD_Y = FRAME_Y + 38;
    /** Outer edge of what the shield can absorb. */
    private static final int WEAR_X = 32;
    /** Top of what the shield can absorb. */
    private static final int WEAR_Y = SHIELD_Y + 6;
    /** Width of what a whole shield can absorb. */
    private static final int WEAR_WIDTH = 40;
    /** Height of what the shield can absorb. */
    private static final int WEAR_HEIGHT = 4;
    /** Color of what the shield can absorb. */
    private static final int WEAR = 0xFFE0A65C;
    /** Top of a shout at its end. */
    private static final int SHOUT_Y = 76;
    /** Pixels a shout rises by. */
    private static final double SHOUT_RISE = 10.0;
    /** Part of a shout that fades. */
    private static final double SHOUT_FADE = 0.4;
    /** Width left to a shout. */
    private static final int SHOUT_WIDTH = 296;
    /** Opacity of the cuts of the endurance. */
    private static final float CUT_ALPHA = 0.75F;
    /** Flashes of a refused attack in a second, twice. */
    private static final double REFUSED_RATE = 14.0;
    /** Opacity of the flash of a refused attack. */
    private static final double REFUSED_ALPHA = 0.6;
    /** Pulses of an exhausted soldier in a second. */
    private static final double PULSE_RATE = 3.0;
    /** Lowest opacity of the pulse of an exhausted soldier. */
    private static final double PULSE_LOW = 0.25;
    /** Opacity the pulse of an exhausted soldier gains. */
    private static final double PULSE_RANGE = 0.5;
    /** Layer of the frame, from the first one. */
    private static final int FRAME_LAYER = 2;
    /** Layer of the marks and of the alarms, from the first one. */
    private static final int MARK_LAYER = 3;

    /** Side. */
    private final Side side;
    /** Pictures. */
    private final HudArt art;
    /** Blows landed in a row. */
    private final Sequence sequence;
    /** Counterattack. */
    private final Riposte riposte;
    /** Name. */
    private CharSequence name = "";
    /** Word shouted. */
    private CharSequence shout = "";
    /** {@code true} if it is the name of a feat. */
    private boolean featNamed;
    /** Time left to the shout. */
    private double shoutTime;
    /** Health of the last step. */
    private double healthSeen = Tuning.HEALTH;
    /** End of the health just lost. */
    private double lossShown = Tuning.HEALTH;
    /** Time left before the health just lost shrinks. */
    private double hold;
    /** Time left to the flash of a refused attack. */
    private double refused;
    /** Real time, for the pulse. */
    private double time;

    /**
     * Creates the display of a soldier.
     *
     * @param side The side.
     * @param art The pictures.
     */
    Panel(Side side, HudArt art)
    {
        this.side = side;
        this.art = art;
        sequence = new Sequence(side, art);
        riposte = new Riposte(side, art);
    }

    /**
     * Sets the name.
     *
     * @param text The name, read at each frame.
     */
    void setName(CharSequence text)
    {
        name = text;
    }

    /**
     * Forgets what happened, before a match.
     *
     * @param soldier The soldier.
     */
    void start(Soldier soldier)
    {
        healthSeen = soldier.getHealth();
        lossShown = healthSeen;
        hold = 0.0;
        refused = 0.0;
        shoutTime = 0.0;
        riposte.clear();
    }

    /**
     * Shows a word under the bars.
     *
     * @param text The word, read at each frame.
     * @param named {@code true} for the name of a feat, which stands out.
     */
    void shout(CharSequence text, boolean named)
    {
        shout = text;
        featNamed = named;
        shoutTime = SHOUT_TIME;
    }

    /**
     * Flashes the endurance: an attack was refused.
     */
    void refuse()
    {
        refused = REFUSED_TIME;
    }

    /**
     * Pulses the endurance: a counterattack gave some back.
     */
    void counter()
    {
        riposte.land();
    }

    /**
     * Follows the soldier for one step.
     *
     * @param soldier The soldier.
     * @param step The step, in seconds.
     */
    void update(Soldier soldier, double step)
    {
        shoutTime = Math.max(0.0, shoutTime - step);
        refused = Math.max(0.0, refused - step);
        riposte.update(step);
        if (soldier.getHealth() < healthSeen)
        {
            hold = LOSS_HOLD;
        }
        else if (hold > 0.0)
        {
            hold -= step;
        }
        else
        {
            lossShown -= LOSS_RATE * step;
        }
        healthSeen = soldier.getHealth();
        lossShown = Math.max(lossShown, healthSeen);
    }

    /**
     * Draws the display of the soldier.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param duel The duel.
     * @param seconds The real time since the frame before, in seconds.
     * @param layer The first layer.
     */
    void render(CommandBuffer commands, GameText text, Duel duel, double seconds, int layer)
    {
        time += seconds;
        final Soldier soldier = duel.getSoldier(side);
        art.drawFrame(commands, side, mirror(EDGE, 0), FRAME_Y, layer + FRAME_LAYER);
        art.drawEmblem(commands, side, mirror(EDGE, EMBLEM_WIDTH), FRAME_Y, layer + MARK_LAYER);
        renderHealth(commands, soldier, layer);
        renderEndurance(commands, soldier, layer);
        renderAlarm(commands, soldier.getMove() == Move.EXHAUSTED, layer + MARK_LAYER);
        riposte.render(commands, soldier, layer + MARK_LAYER);
        sequence.render(commands, soldier.getTechnique(), seconds, layer);
        if (soldier.hasShield())
        {
            renderShield(commands, soldier.getShield() / Tuning.SHIELD, layer);
        }
        for (int i = 0; i < duel.getSettings().rounds(); i++)
        {
            final int mark = i < duel.getWins(side) ? HudArt.PIP_WON + side.ordinal() : HudArt.PIP_OPEN;
            art.drawMark(commands, mark, mirror(PIP_X - i * MARK, MARK), PIP_Y, layer + MARK_LAYER);
        }
        renderTexts(text);
    }

    /**
     * Returns the place of something on the frame of the game.
     *
     * @param x Its distance from the outer edge of the frame.
     * @param width Its width.
     * @return Its left edge.
     */
    private int mirror(int x, int width)
    {
        return Hud.mirror(side, x, width);
    }

    /**
     * Draws the health and what a blow just took.
     *
     * @param commands The render commands.
     * @param soldier The soldier.
     * @param layer The first layer.
     */
    private void renderHealth(CommandBuffer commands, Soldier soldier, int layer)
    {
        art.drawPlain(commands, mirror(HEALTH_X, HEALTH_WIDTH), HEALTH_Y, HEALTH_WIDTH, HudArt.HEALTH_HEIGHT)
            .tint(TRACK)
            .layer(layer);
        final int left = getWidth(soldier.getHealth(), Tuning.HEALTH, HEALTH_WIDTH);
        final int lost = getWidth(lossShown, Tuning.HEALTH, HEALTH_WIDTH) - left;
        if (lost > 0)
        {
            art.drawHealth(commands, mirror(HEALTH_X + left, lost), HEALTH_Y, lost).tint(LOSS).layer(layer + 1);
        }
        if (left > 0)
        {
            art.drawHealth(commands, mirror(HEALTH_X, left), HEALTH_Y, left)
                .tint(HEALTH[side.ordinal()])
                .layer(layer + 1);
        }
    }

    /**
     * Draws the endurance, cut into the front attacks it pays, and the lamp of the attacks.
     *
     * @param commands The render commands.
     * @param soldier The soldier.
     * @param layer The first layer.
     */
    private void renderEndurance(CommandBuffer commands, Soldier soldier, int layer)
    {
        art.drawPlain(commands, mirror(ENDURANCE_X, ENDURANCE_WIDTH), ENDURANCE_Y, ENDURANCE_WIDTH,
                      HudArt.ENDURANCE_HEIGHT)
            .tint(TRACK)
            .layer(layer);
        final double endurance = soldier.getEndurance();
        final double cost = soldier.getLoadout().getAttackCost(Zone.MID);
        final boolean exhausted = soldier.getMove() == Move.EXHAUSTED;
        final boolean able = !exhausted && endurance >= getCheapest(soldier.getLoadout());
        final double paid = able ? Math.floor(endurance / cost) * cost : 0.0;
        final int ready = getWidth(paid, Tuning.ENDURANCE, ENDURANCE_WIDTH);
        final int rest = getWidth(endurance, Tuning.ENDURANCE, ENDURANCE_WIDTH) - ready;
        if (ready > 0)
        {
            art.drawEndurance(commands, mirror(ENDURANCE_X, ready), ENDURANCE_Y, ready).tint(READY).layer(layer + 1);
        }
        if (rest > 0)
        {
            art.drawEndurance(commands, mirror(ENDURANCE_X + ready, rest), ENDURANCE_Y, rest)
                .tint(able ? SHORT : ASH)
                .layer(layer + 1);
        }
        for (int i = 1; i * cost < Tuning.ENDURANCE; i++)
        {
            final int x = ENDURANCE_X + getWidth(i * cost, Tuning.ENDURANCE, ENDURANCE_WIDTH);
            art.drawPlain(commands, mirror(x - 1, 2), ENDURANCE_Y, 2, HudArt.ENDURANCE_HEIGHT)
                .tint(Lettering.fade(Lettering.OUTLINE, 1.0))
                .alpha(CUT_ALPHA)
                .layer(layer + 1);
        }
        final int lamp = able ? HudArt.BLADE_READY : HudArt.BLADE_DARK;
        art.drawMark(commands, exhausted || refused > 0.0 ? HudArt.BLADE_REFUSED : lamp, mirror(BLADE_X, MARK),
                     BLADE_Y, layer + MARK_LAYER);
    }

    /**
     * Draws the alarm over the endurance: the flash of an attack refused, or the pulse of an exhausted soldier.
     *
     * @param commands The render commands.
     * @param exhausted {@code true} for an exhausted soldier.
     * @param layer The layer.
     */
    private void renderAlarm(CommandBuffer commands, boolean exhausted, int layer)
    {
        final double alpha;
        if (exhausted)
        {
            alpha = PULSE_LOW + PULSE_RANGE * Math.abs(time * PULSE_RATE % 2.0 - 1.0);
        }
        else
        {
            alpha = refused > 0.0 && (int) (refused * REFUSED_RATE) % 2 == 0 ? REFUSED_ALPHA : 0.0;
        }
        if (alpha > 0.0)
        {
            art.drawPlain(commands, mirror(ENDURANCE_X, ENDURANCE_WIDTH), ENDURANCE_Y, ENDURANCE_WIDTH,
                          HudArt.ENDURANCE_HEIGHT)
                .tint(ALARM)
                .alpha((float) alpha)
                .layer(layer);
        }
    }

    /**
     * Draws the shield and what it can still absorb.
     *
     * @param commands The render commands.
     * @param part The part it can still absorb, in {@code (0, 1]}.
     * @param layer The first layer.
     */
    private void renderShield(CommandBuffer commands, double part, int layer)
    {
        final int state = Math.min(HudArt.SHIELD_STATES - 1, (int) ((1.0 - part) * HudArt.SHIELD_STATES));
        final int mark = HudArt.SHIELD + side.ordinal() * HudArt.SHIELD_STATES + state;
        art.drawMark(commands, mark, mirror(SHIELD_X, MARK), SHIELD_Y, layer + MARK_LAYER);
        art.drawPlain(commands, mirror(WEAR_X - 1, WEAR_WIDTH + 2), WEAR_Y - 1, WEAR_WIDTH + 2, WEAR_HEIGHT + 2)
            .tint(TRACK)
            .layer(layer);
        final int width = Math.max(1, getWidth(part, 1.0, WEAR_WIDTH));
        art.drawPlain(commands, mirror(WEAR_X, width), WEAR_Y, width, WEAR_HEIGHT).tint(WEAR).layer(layer + 1);
    }

    /**
     * Draws the name and the shout.
     *
     * @param text The text drawer.
     */
    private void renderTexts(GameText text)
    {
        final int color = LETTERS[side.ordinal()];
        renderText(text, name, NAME_WIDTH, NAME_Y, 2, Lettering.fade(color, 1.0));
        if (shoutTime > 0.0)
        {
            final double left = shoutTime / SHOUT_TIME;
            final double y = SHOUT_Y + Math.rint(SHOUT_RISE * left);
            final int scale = featNamed && SHOUT_TIME - shoutTime < FEAT_PUNCH ? 2 + 1 : 2;
            renderText(text, shout, SHOUT_WIDTH, y, scale, Lettering.fade(featNamed ? FEAT : color, left / SHOUT_FADE));
        }
    }

    /**
     * Draws a text from the outer edge of the display, as large as it fits.
     *
     * @param text The text drawer.
     * @param line The text.
     * @param width The width left to it.
     * @param y The top edge.
     * @param largest The largest scale.
     * @param color The color.
     */
    private void renderText(GameText text, CharSequence line, int width, double y, int largest, int color)
    {
        final int scale = Lettering.fit(text, line, width, largest);
        Lettering.draw(text, line, mirror(EDGE, text.width(line, scale) - scale), y, scale, color);
    }

    /**
     * Returns the endurance of the cheapest attack of a soldier.
     *
     * @param loadout What it carries.
     * @return The endurance.
     */
    private static double getCheapest(Loadout loadout)
    {
        double cost = Double.POSITIVE_INFINITY;
        for (final Zone zone : ZONES)
        {
            cost = Math.min(cost, loadout.getAttackCost(zone));
        }
        return cost;
    }

    /**
     * Returns the width of a value on a bar; what is left of a value is never drawn empty.
     *
     * @param value The value.
     * @param full The value of a full bar.
     * @param width The width of a full bar.
     * @return The width, in pixels.
     */
    private static int getWidth(double value, double full, int width)
    {
        return (int) Math.ceil(value / full * width);
    }
}
