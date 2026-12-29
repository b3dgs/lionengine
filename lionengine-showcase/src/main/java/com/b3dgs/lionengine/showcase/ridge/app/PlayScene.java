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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.input.Device;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * A match: it reads the person whose turn it is, plays the rules once per update step and shows them.
 *
 * <p>
 * {@code P} or {@code START} pauses and resumes; {@code ESCAPE} pauses a match going on and leaves it once paused or
 * over, so that one key pressed by mistake never loses a match. A confirmation resumes a pause and, a moment after the
 * end, starts another match; on a touch screen a finger does both. A match won against the computer is counted in the
 * settings.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Keys of the line that resumes, by device. */
    private static final String[] RESUME =
    {
        "play.resume", "play.resume.pad", "play.resume.touch"
    };
    /** Keys of the line that offers a new match, by device. */
    private static final String[] AGAIN =
    {
        "play.again", "play.again.pad", "play.again.touch"
    };
    /** Time from the end of a match until another one can be asked for, in seconds. */
    private static final double AGAIN_DELAY = 1.5;
    /** Opacity of the veil of the pause. */
    private static final float PAUSE_ALPHA = 0.45F;
    /** Opacity of the veil of the line that offers a new match. */
    private static final float LINE_ALPHA = 0.7F;
    /** Top of the line that offers a new match, in pixels. */
    private static final int AGAIN_Y = 306;
    /** Margin of the veil around the line, in pixels. */
    private static final int MARGIN = 5;
    /** Height of the veil of the line, in pixels. */
    private static final int LINE = 20;

    /** The game. */
    private final Game game;
    /** The match. */
    private final Bout bout;
    /** What reads the person. */
    private final Pilot pilot;
    /** The lines of the pause. */
    private final String[] lines = new String[KeyLines.COUNT + 1];
    /** Seconds since the match is over. */
    private double over;
    /** {@code true} while paused. */
    private boolean paused;

    /**
     * Creates the scene.
     *
     * @param game The game.
     */
    PlayScene(Game game)
    {
        super();

        this.game = game;
        bout = new Bout(game, true);
        pilot = new Pilot(game);
    }

    @Override
    public void enter()
    {
        play();
    }

    /**
     * Starts a match with what the settings hold.
     */
    private void play()
    {
        paused = false;
        over = 0.0;
        final Mode mode = game.getSettings().getMode();
        game.setCursorVisible(mode != Mode.DEMO);
        bout.start(game.getRandom().nextLong(), mode);
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        controls.showButtons(!isOver() && game.getSettings().getMode() != Mode.DEMO, !isOver());
        if (paused)
        {
            updatePaused(controls);
        }
        else if (isOver() && controls.wasBack())
        {
            game.showMenu();
        }
        else if (isAgainOffered() && isAccepted(controls))
        {
            play();
        }
        else if (!isOver() && (controls.wasPause() || controls.wasBack()))
        {
            setPaused(true);
        }
        else
        {
            advance(stepSeconds);
        }
    }

    /**
     * Tells whether the player confirms, by a key, by a button or by a finger anywhere.
     *
     * @param controls The input.
     * @return {@code true} if so.
     */
    private static boolean isAccepted(Controls controls)
    {
        return controls.wasConfirm() || controls.wasTouched();
    }

    /**
     * Resumes a pause or leaves the match.
     *
     * @param controls The input.
     */
    private void updatePaused(Controls controls)
    {
        if (controls.wasBack())
        {
            game.showMenu();
        }
        else if (controls.wasPause() || isAccepted(controls))
        {
            setPaused(false);
        }
    }

    /**
     * Pauses the match or goes on.
     *
     * @param held {@code true} to pause.
     */
    private void setPaused(boolean held)
    {
        paused = held;
        game.getSounds().setPaused(held);
        if (held)
        {
            game.getControls().stopRumble();
        }
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void advance(double stepSeconds)
    {
        final boolean ended = isOver();
        game.getStage().setOverview(game.getControls().isOverview());
        final Command command = pilot.read(bout.getMatch());
        bout.setAim(isHelped(), pilot.getPull());
        bout.advance(stepSeconds, command);
        if (ended)
        {
            over += stepSeconds;
        }
        else if (isOver())
        {
            count();
        }
    }

    /**
     * Tells whether the start of the arc is shown to the person who aims: on the easy skill, against the computer.
     *
     * @return {@code true} for a person who learns.
     */
    boolean isHelped()
    {
        return game.getSettings().getMode() == Mode.ONE_PLAYER && game.getSettings().getSkill() == Skill.EASY;
    }

    /**
     * Counts a match won against the computer.
     */
    private void count()
    {
        if (game.getSettings().getMode() == Mode.ONE_PLAYER && bout.getMatch().getWinner() == 0)
        {
            game.getSettings().addWin();
            game.saveSettings();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        final Device device = game.getControls().getDevice();
        game.getStage().render(game.getCommands(), text, paused ? 1.0 : alpha);
        game.getHud().render(game.getCommands(), text, Layers.HUD);
        if (paused)
        {
            renderVeil(0, Game.HEIGHT, PAUSE_ALPHA);
            KeyLines.fill(strings, device, lines);
            lines[KeyLines.COUNT] = KeyLines.get(strings, device, RESUME);
            game.getHud().renderPanel(game.getCommands(), text, strings.get("play.paused"), lines, Layers.PANEL);
        }
        else
        {
            game.getStage().renderNumbers(text);
            game.getStage().renderMinimap(game.getCommands(), Layers.HUD);
            game.getControls()
                .renderTouch(game.getCommands(),
                             game.getAssets().getWhite(),
                             game.getHud().getIcons(),
                             text,
                             Layers.HUD);
        }
        if (!paused && isAgainOffered())
        {
            renderVeil(AGAIN_Y - MARGIN, LINE, LINE_ALPHA);
            text.drawCentered(KeyLines.get(strings, device, AGAIN),
                              Game.WIDTH / 2.0,
                              AGAIN_Y,
                              1,
                              Palette.CREAM);
        }
    }

    /**
     * Draws a veil as wide as the frame.
     *
     * @param top Its top, in pixels.
     * @param height Its height, in pixels.
     * @param opacity Its opacity.
     */
    private void renderVeil(int top, int height, float opacity)
    {
        Draw.bar(game.getCommands(), game.getAssets().getWhite(), 0.0, top, Game.WIDTH, height)
            .tint(Palette.NIGHT)
            .alpha(opacity)
            .layer(Layers.VEIL);
    }

    @Override
    public void exit()
    {
        paused = false;
        game.getSounds().stop();
        game.getControls().showButtons(false, false);
        game.getControls().resetTouch();
        game.getControls().stopRumble();
        game.setCursorVisible(true);
    }

    /**
     * Tells whether the match is over.
     *
     * @return {@code true} once over.
     */
    private boolean isOver()
    {
        return bout.getMatch().getPhase() == Phase.OVER;
    }

    /**
     * Tells whether a new match can be asked for: a moment after the end, so that a key still played with does not skip
     * it.
     *
     * @return {@code true} once offered.
     */
    boolean isAgainOffered()
    {
        return over >= AGAIN_DELAY;
    }

    /**
     * Tells whether the match is paused.
     *
     * @return {@code true} while paused.
     */
    boolean isPaused()
    {
        return paused;
    }

    /**
     * Returns the match, for the tests.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return bout.getMatch();
    }
}
