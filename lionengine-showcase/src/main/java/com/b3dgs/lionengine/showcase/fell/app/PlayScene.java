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

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.figure.Figures;
import com.b3dgs.lionengine.showcase.fell.app.input.Controls;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.stage.Stage;

/**
 * A match: it reads the players, plays the rules once per update step, and gives what happened to the stage, the
 * soldiers, the display and the sounds (ADR-0504).
 *
 * <p>
 * A blow holds the soldiers still for a moment ({@link Blows}). A blow that cuts a limb or a head plays in slow motion
 * ({@link SlowMotion}, ADR-0515), a special attack that lands in a shorter one (ADR-0516), and the last blow of the
 * match in a longer one, the camera close to the fallen.
 * {@code P} or {@code START} pauses and resumes; {@code ESCAPE} pauses a match going on and leaves it once paused or
 * over (the button {@code B} of a gamepad, which blocks, only once a new match is offered), so that one key pressed by
 * mistake never loses a match. A gamepad unplugged while its player fights pauses too
 * (ADR-0521). A confirmation resumes a pause and, once the end was seen, fights again with the same loadouts. In a
 * match of the computer against itself nobody plays: a confirmation pauses it too.
 * </p>
 */
final class PlayScene implements Scene
{
    /** Time of the game the camera stays close to the fallen, in seconds: the slow motion and the end of the fall. */
    private static final double CLOSE_TIME = 1.2;
    /** Time of the game from the last blow until a new match can be asked for, in seconds. */
    private static final double AGAIN_DELAY = 2.0;
    /** Strength of the caw of a crow, far behind the soldiers. */
    private static final double CROW_GAIN = 0.6;
    /** Opacity of the veil of the pause. */
    private static final float PAUSE_ALPHA = 0.55F;
    /** Opacity of the veil of the line that offers a new match. */
    private static final float LINE_ALPHA = 0.7F;
    /** Scale of the title of the pause. */
    private static final int PAUSE_SCALE = 5;
    /** Top of the title of the pause, in pixels. */
    private static final int PAUSE_Y = 148;
    /** Top of the line under the title of the pause, in pixels. */
    private static final int RESUME_Y = 202;
    /** Top of the first line of the special attacks, under it, in pixels. */
    private static final int MOVES_Y = 236;
    /** Height of a line of the special attacks, in pixels. */
    private static final int MOVES_ROW = 14;
    /** Top of the line that offers a new match, in pixels. */
    private static final int AGAIN_Y = 336;
    /** Margin of the veil around a line, in pixels. */
    private static final int LINE_MARGIN = 6;
    /** Scale of the lines. */
    private static final int LINE_SCALE = 2;

    /** The game. */
    private final Game game;
    /** The duel. */
    private final Bout bout;
    /** The weight of the blows. */
    private final Blows blows;
    /** The notices of the display. */
    private final Notices notices;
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
        bout = new Bout(game);
        blows = new Blows(game);
        notices = new Notices(game);
    }

    @Override
    public void enter()
    {
        game.setCursorVisible(false);
        fight();
    }

    /**
     * Starts a match on a stage of its own hour, with what the settings hold.
     */
    private void fight()
    {
        final long seed = game.getRandom().nextLong();
        game.getSlowMotion().end();
        setPaused(false);
        blows.clear();
        game.getControls().setAlone(game.getSettings().getMode() == Mode.VS_CPU);
        game.startStage(seed);
        bout.start(game.getSettings().createMatch(seed));
        notices.start();
        game.getHud().start(bout.getDuel());
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = game.getControls();
        if (paused)
        {
            updatePaused(controls);
        }
        else if (isOver() && isExitAsked(controls))
        {
            game.showMenu();
        }
        else if (isAgainOffered() && controls.wasConfirm())
        {
            fight();
        }
        else if (!isOver() && isPauseAsked(controls))
        {
            setPaused(true);
            game.getSlowMotion().end();
            controls.stopRumble();
        }
        else
        {
            advance(stepSeconds);
        }
    }

    /**
     * Tells whether the input asks to leave a match that is over. The button {@code B} of a gamepad, which blocks, is
     * read only once a new match is offered, so that a block asked just after the last blow does not skip the end.
     *
     * @param controls The input.
     * @return {@code true} to go back to the menu.
     */
    private boolean isExitAsked(Controls controls)
    {
        return controls.wasLeave() || isAgainOffered() && controls.wasBack();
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
        else if (controls.wasPause() || controls.wasConfirm())
        {
            setPaused(false);
        }
    }

    /**
     * Tells whether the input asks to pause a match going on.
     *
     * @param controls The input.
     * @return {@code true} for the pause and the way out, for the gamepad of a player unplugged, and for
     *         any button of the menu when nobody plays.
     */
    private boolean isPauseAsked(Controls controls)
    {
        final boolean any = controls.wasConfirm() || controls.wasBack();
        final boolean watched = game.getSettings().getMode() == Mode.CPU_VS_CPU && any;
        return controls.wasPause() || controls.wasLeave() || watched || isUnplugged(controls);
    }

    /**
     * Tells whether the gamepad of a player was unplugged at this step.
     *
     * @param controls The input.
     * @return {@code true} if one was.
     */
    private boolean isUnplugged(Controls controls)
    {
        return bout.isPlayer(Side.LEFT) && controls.wasUnplugged(Side.LEFT)
               || bout.isPlayer(Side.RIGHT) && controls.wasUnplugged(Side.RIGHT);
    }

    /**
     * Pauses or resumes, the music muffled during a pause.
     *
     * @param pause {@code true} to pause.
     */
    private void setPaused(boolean pause)
    {
        paused = pause;
        game.getControls().setPlaying(!pause);
        game.getSounds().setMuffled(pause);
    }

    /**
     * Plays a step: the soldiers stand still while a blow holds them, else the rules go on.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void advance(double stepSeconds)
    {
        bout.read();
        if (blows.isStopped())
        {
            blows.pass(stepSeconds / game.getSlowMotion().getScale());
            bout.hold(stepSeconds);
        }
        else
        {
            bout.advance(stepSeconds);
            game.getHud().update(bout.getDuel(), stepSeconds);
            playSounds();
            blows.react(bout.getDuel());
            notices.update(bout.getDuel(), stepSeconds);
            slowDown();
        }
        if (isOver())
        {
            // Nobody plays any more: a tap anywhere may ask for a new match
            game.getControls().setAlone(false);
        }
    }

    /**
     * Plays the sounds of the events of the step, each heard from its place on the frame.
     */
    private void playSounds()
    {
        final Stage stage = game.getStage();
        final double scale = stage.getPixelsPerMeter();
        final double center = (Game.WIDTH / 2.0 - stage.getOriginX()) / scale;
        final double half = Game.WIDTH / 2.0 / scale;
        final Gore gore = game.getSettings().getGore();
        game.getSounds().play(bout.getDuel(), center, half, gore.isBlood(), gore.isCuts());
        forwardSounds(center, half);
    }

    /**
     * Gives the sounds what the stage and the soldiers did by themselves, which the rules do not know: the caw of a
     * crow, and a cut head that meets the ground or a foot. Called at each step of the rules, after their own sounds.
     *
     * @param center The place along the arena the frame is centered on, in meters.
     * @param half Half the width of the arena the frame shows, in meters.
     */
    private void forwardSounds(double center, double half)
    {
        final double caw = game.getStage().pollCaw();
        if (!Double.isNaN(caw))
        {
            game.getSounds().playCrow(getPan(caw, center, half), CROW_GAIN);
        }
        final Figures figures = game.getFigures();
        for (int i = 0; i < figures.getBounceCount(); i++)
        {
            if (figures.isBounceHead(i))
            {
                game.getSounds()
                    .playHeadBounce(getPan(figures.getBounceX(i), center, half), figures.getBounceStrength(i));
            }
        }
    }

    /**
     * Returns the side a place is heard from.
     *
     * @param x The place along the arena, in meters.
     * @param center The place along the arena the frame is centered on, in meters.
     * @param half Half the width of the arena the frame shows, in meters.
     * @return The pan, from {@code -1} on the left to {@code 1} on the right, a place out of the frame at its edge.
     */
    private static double getPan(double x, double center, double half)
    {
        return Math.clamp((x - center) / half, -1.0, 1.0);
    }

    /**
     * Slows the time down when a special attack landed at the last step, longer when the step cut a soldier, and still
     * longer when it killed one and won the match, whatever is shown of it: the camera then comes close to the fallen.
     * A cut and a special attack have no hit stop.
     */
    private void slowDown()
    {
        final Duel duel = bout.getDuel();
        boolean last = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            if (event.getKind() == EventKind.DEATH && isOver())
            {
                game.getStage().closeUp(event.getX(), CLOSE_TIME);
                last = true;
            }
        }
        final boolean severed = game.getFigures().isSevered();
        final boolean special = bout.isSpecialLanded();
        if (last)
        {
            game.getSlowMotion().finish();
        }
        else if (severed)
        {
            game.getSlowMotion().cut();
        }
        else if (special)
        {
            game.getSlowMotion().strike();
        }
        if (severed || special)
        {
            // The slow motion holds the blow better than a hit stop, which would freeze what it throws
            blows.clear();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        game.getSlowMotion().pass(unscaledDeltaSeconds);
        final double blend = paused ? 1.0 : alpha;
        bout.render(blend, blows.isStopped() ? 1.0 : blend);
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        game.getHud().render(game.getCommands(), text, bout.getDuel(), unscaledDeltaSeconds, Layers.HUD);
        game.getControls().renderTouch(game, game.getAssets().getWhite(), strings, Layers.PANEL);
        if (paused)
        {
            renderVeil(0, Game.HEIGHT, PAUSE_ALPHA);
            text.drawCentered(strings.get("play.paused"), Game.WIDTH / 2.0, PAUSE_Y, PAUSE_SCALE, Palette.GOLD);
            renderLine(text, strings.get(getKey("play.resume", "play.resume.touch", "play.resume.pad")), RESUME_Y);
            final Moves moves = game.getMoves();
            for (int i = 0; i < moves.getLineCount(); i++)
            {
                text.drawCentered(moves.getLine(i),
                                  Game.WIDTH / 2.0,
                                  (double) MOVES_Y + i * MOVES_ROW,
                                  1,
                                  Palette.PARCHMENT);
            }
        }
        else if (isAgainOffered())
        {
            final int top = AGAIN_Y - LINE_MARGIN;
            renderVeil(top, Game.HEIGHT - top, LINE_ALPHA);
            renderLine(text, strings.get(getKey("play.again", "play.again.touch", "play.again.pad")), AGAIN_Y);
        }
    }

    /**
     * Returns the key of a line that tells what to press, for the device used last.
     *
     * @param keyboard The key of the line for the keyboard.
     * @param touch The key of the line for a touch screen.
     * @param pad The key of the line for a gamepad.
     * @return The key of the line.
     */
    private String getKey(String keyboard, String touch, String pad)
    {
        final String line;
        if (game.getControls().isPadUsed())
        {
            line = pad;
        }
        else if (game.getControls().isTouch())
        {
            line = touch;
        }
        else
        {
            line = keyboard;
        }
        return line;
    }

    /**
     * Draws a line across the frame.
     *
     * @param text The text drawer.
     * @param line The line.
     * @param top Its top, in pixels.
     */
    private static void renderLine(GameText text, String line, int top)
    {
        text.drawCentered(line, Game.WIDTH / 2.0, top, LINE_SCALE, Palette.PARCHMENT);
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
        game.getSlowMotion().end();
        setPaused(false);
        game.getControls().stopRumble();
        game.getControls().setAlone(false);
        game.setCursorVisible(true);
    }

    /**
     * Tells whether the match is over, from its last blow.
     *
     * @return {@code true} once over.
     */
    private boolean isOver()
    {
        return bout.getDuel().getPhase() == Phase.MATCH_END;
    }

    /**
     * Tells whether a new match can be asked for: a moment after the last blow, so that a key still played with does
     * not skip the end.
     *
     * @return {@code true} once offered.
     */
    boolean isAgainOffered()
    {
        return isOver() && bout.getDuel().getPhaseTime() >= AGAIN_DELAY;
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
     * Returns the duel, for the tests.
     *
     * @return The duel.
     */
    Bout getBout()
    {
        return bout;
    }

    /**
     * Returns the weight of the blows, for the tests.
     *
     * @return The blows.
     */
    Blows getBlows()
    {
        return blows;
    }

    /**
     * Returns the notices, for the tests.
     *
     * @return The notices.
     */
    Notices getNotices()
    {
        return notices;
    }
}
