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
import com.b3dgs.lionengine.showcase.fell.Cpu;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.app.figure.Figures;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * A duel on the stage: the rules of a match, the intents of its two sides, and the drawing of its soldiers on the
 * landscape. The play scene plays one, and the menu lets one run behind its options ({@link Attract}).
 *
 * <p>
 * A step: {@link #read()} takes what the players ask for, then {@link #advance(double)} lets the computer choose and
 * plays the rules, or {@link #hold(double)} keeps the soldiers still for a moment while the stage lives on. A frame:
 * {@link #render(double, double)}. Allocates nothing per step nor per frame.
 * </p>
 */
final class Bout
{
    /** The two sides. */
    private static final Side[] SIDES = Side.values();

    /** The game. */
    private final Game game;
    /** The distance the camera looks to the left of the soldiers, in meters: it moves them to the right. */
    private final double shift;
    /** The rules. */
    private final Duel duel = new Duel();
    /** The computer player of each side. */
    private final Cpu[] cpus =
    {
        new Cpu(Side.LEFT), new Cpu(Side.RIGHT)
    };
    /** What each side asks for. */
    private final Intent[] intents =
    {
        new Intent(), new Intent()
    };

    /**
     * Creates a duel on the stage of the game.
     *
     * @param game The game.
     * @param shift The distance the camera looks to the left of the soldiers, in meters; {@code 0} to center them.
     */
    Bout(Game game, double shift)
    {
        super();

        this.game = game;
        this.shift = shift;
    }

    /**
     * Starts a match, the ground cleared of the one before; the stage goes on as it is.
     *
     * @param settings What the match is played with.
     */
    void start(MatchSettings settings)
    {
        duel.start(settings);
        for (final Side side : SIDES)
        {
            intents[side.ordinal()].clear();
            final Difficulty level = settings.getCpu(side);
            if (level != null)
            {
                cpus[side.ordinal()].start(level, settings.seed());
            }
        }
        game.getFigures().start(duel);
    }

    /**
     * Takes what the players ask for; the sides of the computer are left as they are.
     */
    void read()
    {
        for (final Side side : SIDES)
        {
            if (isPlayer(side))
            {
                game.getControls().read(side, intents[side.ordinal()]);
            }
        }
    }

    /**
     * Plays a step: the choices of the computer, the rules, the camera, the stage and the soldiers.
     *
     * @param stepSeconds The step, in seconds.
     */
    void advance(double stepSeconds)
    {
        for (final Side side : SIDES)
        {
            if (!isPlayer(side))
            {
                cpus[side.ordinal()].update(duel, intents[side.ordinal()], stepSeconds);
            }
        }
        final Intent left = intents[Side.LEFT.ordinal()];
        final Intent right = intents[Side.RIGHT.ordinal()];
        duel.update(left, right, stepSeconds);
        forget(left);
        forget(right);
        hold(stepSeconds);
        game.getFigures().update(duel, stepSeconds);
    }

    /**
     * Forgets the attack and the hop asked for, once the rules took them.
     *
     * @param intent The intent.
     */
    private static void forget(Intent intent)
    {
        intent.setAttack(false);
        intent.setJump(false);
    }

    /**
     * Lets the stage live for a step, the soldiers still.
     *
     * @param stepSeconds The step, in seconds.
     */
    void hold(double stepSeconds)
    {
        final Stage stage = game.getStage();
        final Soldier left = duel.getSoldier(Side.LEFT);
        final Soldier right = duel.getSoldier(Side.RIGHT);
        stage.frame(getLooked(left), left.getHeight(), getLooked(right), right.getHeight());
        stage.update(stepSeconds);
    }

    /**
     * Returns the place the camera looks at for a soldier.
     *
     * @param soldier The soldier.
     * @return The place, in meters, within the arena.
     */
    private double getLooked(Soldier soldier)
    {
        return Math.max(-Tuning.ARENA_HALF, soldier.getX() - shift);
    }

    /**
     * Draws the stage and the soldiers.
     *
     * @param stageAlpha The position of the frame between the last two steps of the stage, in {@code [0, 1]}.
     * @param duelAlpha The position of the frame between the last two steps of the duel, {@code 1} while it holds.
     */
    void render(double stageAlpha, double duelAlpha)
    {
        final CommandBuffer commands = game.getCommands();
        final Stage stage = game.getStage();
        final Figures figures = game.getFigures();
        stage.sample(stageAlpha);
        stage.renderBack(commands, Layers.BACK);
        figures.setView(stage.getOriginX(), stage.getGroundY(), stage.getPixelsPerMeter(), stage.getFigureTint());
        figures.render(commands, duel, duelAlpha, Layers.FIGURES);
        stage.renderFront(commands, Layers.FRONT);
    }

    /**
     * Tells whether a player plays a side.
     *
     * @param side The side.
     * @return {@code true} for a player, {@code false} for the computer.
     */
    boolean isPlayer(Side side)
    {
        return duel.getSettings().getCpu(side) == null;
    }

    /**
     * Returns the rules.
     *
     * @return The duel.
     */
    Duel getDuel()
    {
        return duel;
    }

    /**
     * Returns what a side asks for, for the tests.
     *
     * @param side The side.
     * @return The intent.
     */
    Intent getIntent(Side side)
    {
        return intents[side.ordinal()];
    }
}
