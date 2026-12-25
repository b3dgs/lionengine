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
import com.b3dgs.lionengine.showcase.fell.FeatKind;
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
    /** Share of the walk of the soldiers the camera follows, for a duel that stands aside. */
    private static final double FOLLOW = 0.6;

    /** The game. */
    private final Game game;
    /** Where the middle of the duel stands on the stage, in meters: {@code 0} for a match. */
    private final double place;
    /** Half the ground the computer players keep to, in meters. */
    private final double pitch;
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
     * Creates the duel of a match, in the middle of the stage, framed by the camera, on the whole arena.
     *
     * @param game The game.
     */
    Bout(Game game)
    {
        this(game, 0.0, Tuning.ARENA_HALF);
    }

    /**
     * Creates a duel that stands aside: the camera stays by the middle of the stage at its closest view, so that the
     * soldiers are seen beside the middle of the frame, on a small ground.
     *
     * @param game The game.
     * @param place Where the middle of the duel stands on the stage, in meters.
     * @param pitch Half the ground the computer players keep to, in meters: past it they only walk back.
     */
    Bout(Game game, double place, double pitch)
    {
        super();

        this.game = game;
        this.place = place;
        this.pitch = pitch;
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
                keep(duel.getSoldier(side), intents[side.ordinal()]);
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
     * Keeps a computer player on its ground: past an end it walks back only.
     *
     * @param soldier Its soldier.
     * @param intent What it asks for.
     */
    private void keep(Soldier soldier, Intent intent)
    {
        if (soldier.getX() > pitch)
        {
            intent.setWalk(Math.min(0.0, intent.getWalk()));
        }
        else if (soldier.getX() < -pitch)
        {
            intent.setWalk(Math.max(0.0, intent.getWalk()));
        }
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
     * Lets the stage live for a step, its weather and its battle heard, the soldiers still.
     *
     * @param stepSeconds The step, in seconds.
     */
    void hold(double stepSeconds)
    {
        final Stage stage = game.getStage();
        final Soldier left = duel.getSoldier(Side.LEFT);
        final Soldier right = duel.getSoldier(Side.RIGHT);
        if (place > 0.0)
        {
            final double looked = (left.getX() + right.getX()) / 2.0 * FOLLOW;
            stage.frame(looked, 0.0, looked, 0.0);
            game.getBattle().rest();
        }
        else
        {
            stage.frame(left.getX(), left.getHeight(), right.getX(), right.getHeight());
            game.getBattle().follow(duel);
        }
        stage.update(stepSeconds);
        game.getVoice().update();
        game.getBattle().speak();
    }

    /**
     * Draws the stage and the soldiers.
     *
     * @param stageAlpha The position of the frame between the last two steps of the stage, in {@code [0, 1]}.
     * @param duelAlpha The position of the frame between the last two steps of the duel, {@code 1} while it holds.
     */
    void render(double stageAlpha, double duelAlpha)
    {
        render(stageAlpha, duelAlpha, true);
    }

    /**
     * Draws the stage, with or without the soldiers.
     *
     * @param stageAlpha The position of the frame between the last two steps of the stage, in {@code [0, 1]}.
     * @param duelAlpha The position of the frame between the last two steps of the duel, {@code 1} while it holds.
     * @param soldiers {@code true} to draw the soldiers, {@code false} for the stage alone.
     */
    void render(double stageAlpha, double duelAlpha, boolean soldiers)
    {
        final CommandBuffer commands = game.getCommands();
        final Stage stage = game.getStage();
        final Figures figures = game.getFigures();
        stage.sample(stageAlpha);
        stage.renderBack(commands, Layers.BACK);
        if (soldiers)
        {
            final double scale = stage.getPixelsPerMeter();
            figures.setView(stage.getOriginX() + place * scale, stage.getGroundY(), scale, stage.getFigureTint());
            figures.render(commands, duelAlpha, Layers.FIGURES);
        }
        stage.renderFront(commands, Layers.FRONT);
    }

    /**
     * Tells whether a special attack landed at the last step, on a soldier or on its guard.
     *
     * @return {@code true} if one did.
     */
    boolean isSpecialLanded()
    {
        boolean special = false;
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            special |= duel.getFeat(i).getKind() == FeatKind.SPECIAL_LANDED;
        }
        return special;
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
