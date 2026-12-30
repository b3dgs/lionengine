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

import java.util.Locale;

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.input.Device;
import com.b3dgs.lionengine.showcase.ridge.app.net.Room;
import com.b3dgs.lionengine.showcase.ridge.app.net.Trouble;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * A match between two machines. The demo plays behind a panel until the opponent is there, then the host starts the
 * match on both machines, with its own land. The match never pauses: a machine that is late makes the other one wait.
 * Each match played to its end is the last match of both machines.
 */
final class DuelScene implements Scene
{
    /** Keys of the line that offers a new match, by device. */
    private static final String[] AGAIN =
    {
        "play.again", "play.again.pad", "play.again.touch"
    };
    /** Keys of the line that tells how to go back to the menu, by device. */
    private static final String[] MENU =
    {
        "net.menu", "net.menu.pad", "net.menu.touch"
    };
    /** Keys of the line that asks whether to leave, by device. */
    private static final String[] LEAVE =
    {
        "net.leave", "net.leave.pad", "net.leave.touch"
    };
    /** Time from the end of a match until another one can be asked for, in seconds. */
    private static final double AGAIN_DELAY = 1.5;
    /** Time the crew of the player and the code of the match are told at the start of a match, in seconds. */
    private static final double INTRO = 8.0;
    /** Between two parts of the line. */
    private static final String GAP = "   ";
    /** Time without a step before the player is told that the other machine is late, in seconds. */
    private static final double LATE_TIME = 0.5;

    /**
     * Returns the key of the text of a trouble.
     *
     * @param trouble The trouble.
     * @return The key.
     */
    static String getKey(Trouble trouble)
    {
        return "trouble." + trouble.name().toLowerCase(Locale.ROOT);
    }

    /** The game. */
    private final Game game;
    /** Holds the session. */
    private final Duels duels;
    /** The match. */
    private final Bout bout;
    /** What reads the player. */
    private final Pilot pilot;
    /** The lines of the panel. */
    private final String[] lines = new String[2];
    /** The line under the match. */
    private final StringBuilder line = new StringBuilder();
    /** The number of the match shown, 0 before the first one. */
    private int number;
    /** Seconds since the match started. */
    private double time;
    /** Seconds since the match is over. */
    private double over;
    /** Seconds since the last step. */
    private double late;
    /** Whether the player is asked to leave. */
    private boolean asking;

    /**
     * Creates the scene.
     *
     * @param game The game.
     * @param duels Holds the session.
     */
    DuelScene(Game game, Duels duels)
    {
        super();

        this.game = game;
        this.duels = duels;
        bout = new Bout(game, true);
        pilot = new Pilot(game);
    }

    @Override
    public void enter()
    {
        number = 0;
        asking = false;
        game.getAttract().start();
    }

    @Override
    public void update(double stepSeconds)
    {
        final Room room = duels.getRoom();
        if (room.getTrouble() == null)
        {
            connect(room, stepSeconds);
        }
        if (number == 0)
        {
            game.getAttract().update(stepSeconds);
        }
        else if (room.getTrouble() == null)
        {
            play(room, stepSeconds);
        }
        final Controls controls = game.getControls();
        final boolean playing = isPlaying();
        controls.showButtons(playing && bout.getHands().hold(getMatch().getCrew()), playing);
        answer(room, controls);
    }

    /**
     * Keeps the session, and starts the match when both players are there.
     *
     * @param room The session.
     * @param stepSeconds The step, in seconds.
     */
    private void connect(Room room, double stepSeconds)
    {
        room.update(stepSeconds);
        if (number == 0 && room.getNumber() == 0 && room.canStart())
        {
            start(room);
        }
        if (room.getNumber() != number && room.getTrouble() == null)
        {
            number = room.getNumber();
            time = 0.0;
            over = 0.0;
            late = 0.0;
            asking = false;
            bout.start(room.getSeed(), room.getSetup(), room.getCrew());
            bout.recordFrom(room.getSeed(), room.getSetup());
        }
    }

    /**
     * Starts a match with the land of this machine.
     *
     * @param room The session.
     */
    private void start(Room room)
    {
        final long seed = game.getRandom().nextLong();
        room.start(seed, game.getSettings().getSetup(Mode.TWO_PLAYERS, seed));
    }

    /**
     * Plays the step, if the commands of both players came, and gives those of this one.
     *
     * @param room The session.
     * @param stepSeconds The step, in seconds.
     */
    private void play(Room room, double stepSeconds)
    {
        final Match match = getMatch();
        game.getStage().setOverview(game.getControls().isOverview());
        time += stepSeconds;
        late += stepSeconds;
        if (match.getPhase() == Phase.OVER)
        {
            over += stepSeconds;
        }
        if (room.next(match.getCrew()))
        {
            late = 0.0;
            bout.advance(stepSeconds, room.getCommand());
            room.endStep(match.getHash());
        }
        if (isPlaying() && !asking)
        {
            final Command command = pilot.read(match, bout.getHands());
            bout.setAim(false, pilot.getPull());
            room.send(command);
        }
    }

    /**
     * Follows what the player asks of the session.
     *
     * @param room The session.
     * @param controls The input.
     */
    private void answer(Room room, Controls controls)
    {
        final boolean accepted = isAccepted(controls);
        if (asking && isPlaying())
        {
            asking = !controls.wasBack();
            if (asking && accepted)
            {
                game.showMenu();
            }
        }
        else if (controls.wasBack() || controls.wasPause())
        {
            leave();
        }
        else if (accepted && isAgainOffered() && room.canStart())
        {
            start(room);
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
     * Goes back to the menu, after a question while the match is played.
     */
    private void leave()
    {
        if (isPlaying())
        {
            asking = true;
        }
        else
        {
            game.showMenu();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final GameStrings strings = game.getStrings();
        final Device device = game.getControls().getDevice();
        final Trouble trouble = duels.getRoom().getTrouble();
        if (number == 0)
        {
            game.getAttract().render(alpha);
            final String status = duels.getRoom().isHost() ? "net.waiting" : "net.joining";
            lines[0] = strings.get(trouble == null ? status : getKey(trouble));
            lines[1] = KeyLines.get(strings, device, MENU);
            Curtain.drawPanel(game, strings.get("page.network"), lines);
        }
        else
        {
            renderMatch(late > 0.0 ? 1.0 : alpha);
            line.setLength(0);
            write(strings, device, trouble);
            if (!line.isEmpty())
            {
                Curtain.drawLine(game, line);
            }
        }
    }

    /**
     * Draws the match.
     *
     * @param alpha The part of the step passed.
     */
    private void renderMatch(double alpha)
    {
        game.getStage().render(game.getCommands(), game.getText(), alpha);
        game.getHud().render(game.getCommands(), game.getText(), Layers.HUD);
        game.getStage().renderNumbers(game.getText());
        game.getStage().renderMinimap(game.getCommands(), Layers.HUD);
        game.getControls()
            .renderTouch(game.getCommands(),
                         game.getAssets().getWhite(),
                         game.getHud().getIcons(),
                         game.getText(),
                         Layers.HUD);
    }

    /**
     * Writes the line under the match, the most pressing one.
     *
     * @param strings The texts.
     * @param device What the player plays with.
     * @param trouble Why the session stopped, {@code null} while all goes well.
     */
    private void write(GameStrings strings, Device device, Trouble trouble)
    {
        if (trouble != null)
        {
            write(strings.get(getKey(trouble)), KeyLines.get(strings, device, MENU));
        }
        else if (isAgainOffered())
        {
            if (duels.getRoom().isHost())
            {
                line.append(KeyLines.get(strings, device, AGAIN));
            }
            else
            {
                write(strings.get("net.next"), KeyLines.get(strings, device, MENU));
            }
        }
        else if (asking && isPlaying())
        {
            line.append(KeyLines.get(strings, device, LEAVE));
        }
        else if (late >= LATE_TIME)
        {
            line.append(strings.get("net.late"));
        }
        else if (time < INTRO)
        {
            strings.append(line, "net.crew", strings.get(Board.CREWS[duels.getRoom().getCrew()]));
            line.append(GAP);
            strings.append(line, "net.code", duels.getCode());
        }
    }

    /**
     * Writes what happens, then what can be done.
     *
     * @param status What happens.
     * @param keys What can be done.
     */
    private void write(String status, String keys)
    {
        line.append(status).append(GAP).append(keys);
    }

    @Override
    public void exit()
    {
        duels.leave();
        game.getSounds().stop();
        game.getControls().showButtons(false, false);
        game.getControls().resetTouch();
        game.getControls().stopRumble();
    }

    /**
     * Tells whether the match is under way.
     *
     * @return {@code true} from its start to its end, while the session holds.
     */
    private boolean isPlaying()
    {
        return number > 0 && getMatch().getPhase() != Phase.OVER && duels.getRoom().getTrouble() == null;
    }

    /**
     * Tells whether a new match can be asked for.
     *
     * @return {@code true} a moment after the end.
     */
    boolean isAgainOffered()
    {
        return over >= AGAIN_DELAY;
    }

    /**
     * Returns the number of the match.
     *
     * @return The number, 0 while the opponent is waited for.
     */
    int getNumber()
    {
        return number;
    }

    /**
     * Returns the match.
     *
     * @return The match.
     */
    Match getMatch()
    {
        return bout.getMatch();
    }
}
