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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.ArmorSlot;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * What is beside the page that arms a soldier: the soldier in its loadout, standing on the stage where the duel of the
 * menu is fought, and over it a panel that tells what the loadout is worth as labelled bars, each between the least and
 * the most any loadout gives.
 *
 * <p>
 * The bars of what the weight makes worse, the weight itself and the endurance an attack costs, have their own color.
 * Drawing it allocates nothing.
 * </p>
 */
final class Armory
{
    /** Left edge of the panel, in pixels. */
    static final int LEFT = 406;
    /** Width of the panel, in pixels. */
    static final int WIDTH = 222;

    /** Top of the panel, in pixels. */
    private static final int TOP = MenuScene.HEADING_Y - MenuFrame.MARGIN;
    /** Top of the first bar, in pixels. */
    private static final int BARS_Y = MenuScene.HEADING_Y;
    /** Height of a row of the bars, in pixels. */
    private static final int ROW = 13;
    /** Height of a bar, in pixels. */
    private static final int BAR = 7;
    /** Margin of the labels to the edge of the panel, in pixels. */
    private static final int MARGIN = 10;
    /** Width of the labels, in pixels. */
    static final int LABEL_WIDTH = 96;
    /** Width of a full bar, in pixels. */
    private static final double FULL = (double) WIDTH - LABEL_WIDTH - 2 * MARGIN;
    /** Share of a full bar that the least loadout has. */
    private static final double LEAST = 0.12;
    /** Color of the place of a bar. */
    private static final int GROOVE = 0xFF3A3340;
    /** Opacity of the panel. */
    private static final float ALPHA = 0.8F;
    /** What the bars show. */
    private static final Stat[] STATS = Stat.values();
    /** Bottom of the panel, in pixels: over the raised weapon of the soldier. */
    static final int BOTTOM = BARS_Y + STATS.length * ROW + MenuFrame.MARGIN - 2;
    /** Pieces of an armor. */
    private static final ArmorSlot[] SLOTS = ArmorSlot.values();

    /** The game. */
    private final Game game;
    /** The least each bar shows, by ordinal. */
    private final double[] lowest = new double[STATS.length];
    /** The most each bar shows, by ordinal. */
    private final double[] most = new double[STATS.length];
    /** Time since the menu opened, in seconds. */
    private double time;

    /**
     * Creates the panel.
     *
     * @param game The game.
     */
    Armory(Game game)
    {
        super();

        this.game = game;
        for (int i = 0; i < STATS.length; i++)
        {
            lowest[i] = Double.MAX_VALUE;
            most[i] = -Double.MAX_VALUE;
        }
        for (final Weapon weapon : Weapon.values())
        {
            measure(Loadout.of(weapon, false, ArmorGrade.NONE));
            measure(Loadout.of(weapon, !weapon.isTwoHanded(), ArmorGrade.PLATE));
        }
    }

    /**
     * Widens the range of the bars to a loadout. The lightest and the heaviest of each weapon are enough: each number
     * goes one way with the weight.
     *
     * @param loadout The loadout.
     */
    private void measure(Loadout loadout)
    {
        for (final Stat stat : STATS)
        {
            final double value = getValue(stat, loadout);
            lowest[stat.ordinal()] = Math.min(lowest[stat.ordinal()], value);
            most[stat.ordinal()] = Math.max(most[stat.ordinal()], value);
        }
    }

    /**
     * Returns a number of a loadout.
     *
     * @param stat What the bar shows.
     * @param loadout The loadout.
     * @return The number, the larger the longer the bar.
     */
    static double getValue(Stat stat, Loadout loadout)
    {
        return switch (stat)
        {
            case DAMAGE -> loadout.getDamage(Zone.MID);
            case REACH -> loadout.getReach();
            case SWIFTNESS -> 1.0 / loadout.getAttackTime(Zone.MID);
            case SPEED -> loadout.getSpeed();
            case PROTECTION -> getProtection(loadout);
            case WEIGHT -> loadout.getWeight();
            default -> loadout.getAttackCost(Zone.MID);
        };
    }

    /**
     * Returns the protection of a whole armor.
     *
     * @param loadout The loadout.
     * @return The mean protection of its pieces.
     */
    private static double getProtection(Loadout loadout)
    {
        double sum = 0.0;
        for (final ArmorSlot slot : SLOTS)
        {
            sum += loadout.getArmor(slot).getProtection();
        }
        return sum / SLOTS.length;
    }

    /**
     * Returns the length of a bar.
     *
     * @param stat What the bar shows.
     * @param loadout The loadout.
     * @return The share of a full bar, in {@code (0, 1]}.
     */
    double getShare(Stat stat, Loadout loadout)
    {
        final int rank = stat.ordinal();
        return LEAST + (1.0 - LEAST) * (getValue(stat, loadout) - lowest[rank]) / (most[rank] - lowest[rank]);
    }

    /**
     * Lets the soldier breathe for a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
    }

    /**
     * Draws a soldier on the stage, whose camera was read for the frame, and its panel.
     *
     * @param side The side of the soldier.
     */
    void render(Side side)
    {
        final Loadout loadout = game.getSettings().getLoadout(side);
        fill(LEFT, TOP, WIDTH, (double) BOTTOM - TOP, Palette.NIGHT).alpha(ALPHA).layer(Layers.VEIL);
        final Stage stage = game.getStage();
        game.getFigures()
            .renderPreview(game.getCommands(),
                           side,
                           loadout,
                           time,
                           stage.getOriginX() + Attract.PLACE * stage.getPixelsPerMeter(),
                           stage.getGroundY(),
                           1.0,
                           Layers.FIGURES);
        final GameText text = game.getText();
        for (final Stat stat : STATS)
        {
            final int y = BARS_Y + stat.ordinal() * ROW;
            final double x = (double) LEFT + MARGIN + LABEL_WIDTH;
            text.draw(game.getStrings().getChoice(stat), (double) LEFT + MARGIN, y, 1, Palette.PARCHMENT);
            fill(x, y + 1.0, FULL, BAR, GROOVE).layer(Layers.PANEL);
            fill(x, y + 1.0, FULL * getShare(stat, loadout), BAR, stat.isBurden() ? Palette.RUST : Palette.MOSS)
                .layer(Layers.PANEL);
        }
    }

    /**
     * Adds a filled rectangle.
     *
     * @param x Its left edge, in pixels.
     * @param y Its top edge, in pixels.
     * @param width Its width, in pixels.
     * @param height Its height, in pixels.
     * @param color Its color.
     * @return The render commands, on the rectangle added.
     */
    private CommandBuffer fill(double x, double y, double width, double height, int color)
    {
        return Draw.bar(game.getCommands(), game.getAssets().getWhite(), x, y, width, height).tint(color);
    }

    /**
     * What a bar shows.
     */
    enum Stat
    {
        /** The damage of a front attack. */
        DAMAGE,
        /** The reach. */
        REACH,
        /** The front attacks in a second. */
        SWIFTNESS,
        /** The speed of the walk. */
        SPEED,
        /** The protection of the armor. */
        PROTECTION,
        /** The weight. */
        WEIGHT,
        /** The endurance a front attack costs. */
        COST;

        /**
         * Tells whether the less is the better.
         *
         * @return {@code true} for the weight and the endurance.
         */
        boolean isBurden()
        {
            return this == WEIGHT || this == COST;
        }
    }
}
