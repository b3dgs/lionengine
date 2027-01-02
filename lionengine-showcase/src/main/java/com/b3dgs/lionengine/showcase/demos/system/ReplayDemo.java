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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * The demo of the replay: on the left a flight whose input is recorded, on the right the same rules played again with
 * the recorded input alone. A hash of the state tells whether the two are the same.
 *
 * @since 11.0.0
 */
public final class ReplayDemo implements Demo
{
    /** The steps of a flight. */
    private static final int STEP_COUNT = 600;
    /** The steps between two hashes. */
    private static final int HASHES = 30;
    /** The first seed. */
    private static final long FIRST_SEED = 2027L;
    /** The top of the fields, in pixels. */
    private static final double TOP = 86.0;
    /** The lefts of the fields, in pixels. */
    private static final double[] LEFTS =
    {
        12.0, 328.0
    };
    /** The place of the titles, in pixels. */
    private static final double TITLE = 72.0;
    /** The distance of the pointer where the ship goes at full speed, in pixels. */
    private static final double REACH = 40.0;
    /** The color of the background. */
    private static final int BACK = 0xFF0C1020;
    /** The color of a field. */
    private static final int FIELD = 0xFF182244;
    /** The colors of the trails. */
    private static final int[] TRAILS =
    {
        0xFF70C8FF, 0xFF7AE08A
    };
    /** The color of the texts. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The space between a field and its score, in pixels. */
    private static final int SPACE = 6;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The ship. */
    private final Image ship;
    /** The star. */
    private final Image star;
    /** The live flight and the one played again. */
    private final Flight[] flights = new Flight[LEFTS.length];
    /** The recorder of the live flight. */
    private ReplayRecorder recorder;
    /** The playback, {@code null} while the live flight runs. */
    private ReplayPlayback playback;
    /** The seed of the live flight. */
    private long seed = FIRST_SEED;
    /** The steps recorded. */
    private int steps;
    /** The size of the replay, in bytes. */
    private int bytes;
    /** {@code true} if the playback starts with another seed, to show that it is found. */
    private boolean cheating;
    /** {@code true} once the player steered this flight. */
    private boolean steered;

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public ReplayDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        ship = kit.loadImage("replay-ship");
        star = kit.loadImage("replay-star");
        startFlight();
    }

    /**
     * Starts a live flight.
     */
    private void startFlight()
    {
        playback = null;
        steered = false;
        seed++;
        steps = 0;
        bytes = 0;
        flights[0] = new Flight(seed);
        flights[1] = null;
        recorder = new ReplayRecorder(new ReplayInfo("showcase:demos", "1", "", seed, Flight.STEP, 1, Flight.ACTIONS));
    }

    /**
     * Plays the live flight again from its replay, written and read as a file would be.
     */
    private void play()
    {
        final byte[] data = recorder.toReplay().encode();
        bytes = data.length;
        final Replay replay = Replay.decode(data);
        playback = new ReplayPlayback(replay);
        flights[1] = new Flight(cheating ? 0L : replay.getInfo().seed());
    }

    /**
     * Returns the playback.
     *
     * @return The playback, {@code null} while the live flight runs.
     */
    ReplayPlayback getPlayback()
    {
        return playback;
    }

    /**
     * Returns a flight.
     *
     * @param index 0 for the live one, 1 for the one played again.
     * @return The flight, {@code null} if not started.
     */
    Flight getFlight(int index)
    {
        return flights[index];
    }

    /**
     * Steers the live flight: with the keys or the pointer, alone until the player does.
     */
    private void steer()
    {
        final DemoControls controls = kit.getControls();
        final Flight live = flights[0];
        double x = controls.getMoveX();
        double y = controls.getMoveY();
        if (controls.isPointing())
        {
            x = Math.clamp((controls.getPointerX() - LEFTS[0] - live.getX()) / REACH, -1.0, 1.0);
            y = Math.clamp((TOP + live.getY() - controls.getPointerY()) / REACH, -1.0, 1.0);
        }
        steered = steered || Math.abs(x) + Math.abs(y) > 0.0;
        if (steered)
        {
            live.steer(x, y);
        }
        else
        {
            live.steerAlone();
        }
    }

    /**
     * Plays a step of the live flight and records it.
     */
    private void updateLive()
    {
        final Flight live = flights[0];
        steer();
        recorder.capture(0, live.getInput());
        live.update();
        steps++;
        if (steps % HASHES == 0)
        {
            recorder.endStep(live.getHash());
        }
        else
        {
            recorder.endStep();
        }
    }

    /**
     * Plays a step of the recorded flight.
     */
    private void updatePlayback()
    {
        final Flight flight = flights[1];
        playback.next();
        flight.getInput().copy(playback.getFrame(0));
        flight.update();
        if (playback.hasHash())
        {
            playback.check(flight.getHash());
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.SECOND))
        {
            cheating = !cheating;
            if (playback != null)
            {
                play();
            }
        }
        final boolean asked = controls.wasPressed(DemoControls.FIRST);
        if (playback == null)
        {
            updateLive();
            if (asked || steps == STEP_COUNT)
            {
                play();
            }
        }
        else if (asked)
        {
            startFlight();
        }
        else if (playback.hasNext())
        {
            updatePlayback();
        }
        final Report report = kit.getReport();
        report.set(0, "steps", steps);
        report.set(1, "bytes", bytes);
        report.set(2, "same", getResult());
    }

    /**
     * Returns the word that tells whether the flights are the same.
     *
     * @return The key of the word.
     */
    private String getResult()
    {
        final String word;
        if (playback == null)
        {
            word = "recording";
        }
        else if (playback.getDivergence() == ReplayPlayback.NO_STEP)
        {
            word = "yes";
        }
        else
        {
            word = "no";
        }
        return word;
    }

    /**
     * Draws a flight.
     *
     * @param commands The commands of the frame.
     * @param index The flight.
     */
    private void renderFlight(CommandBuffer commands, int index)
    {
        final double left = LEFTS[index];
        kit.fill(commands, 1, FIELD, left, TOP, Flight.WIDTH, Flight.HEIGHT);
        final GameText text = kit.getGame().getText();
        final GameStrings strings = kit.getGame().getStrings();
        text.draw(strings.get(index == 0 ? "replay.live" : "replay.again"), left, TITLE, 1, TRAILS[index]);
        final Flight flight = flights[index];
        if (flight != null)
        {
            text.drawRight(flight.getScoreText(), left + Flight.WIDTH - SPACE, TITLE, 1, TEXT);
            final Shapes pen = kit.getShapes();
            pen.layer(2).color(TRAILS[index]);
            for (int i = 1; i < flight.getTrailSize(); i++)
            {
                pen.line(commands,
                         (float) (left + flight.getTrailX(i - 1)),
                         (float) (TOP + flight.getTrailY(i - 1)),
                         (float) (left + flight.getTrailX(i)),
                         (float) (TOP + flight.getTrailY(i)));
            }
            for (int i = 0; i < Flight.STARS; i++)
            {
                star.draw(commands)
                    .position((float) (left + flight.getStarX(i) - star.getWidth() / 2.0),
                              (float) (TOP + flight.getStarY(i) - star.getHeight() / 2.0))
                    .layer(2 + 1);
            }
            ship.draw(commands)
                .position((float) (left + flight.getX() - ship.getWidth() / 2.0),
                          (float) (TOP + flight.getY() - ship.getHeight() / 2.0))
                .pivot((float) (ship.getWidth() / 2.0), (float) (ship.getHeight() / 2.0))
                .rotation((float) flight.getAngle())
                .layer(2 + 2);
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        for (int i = 0; i < flights.length; i++)
        {
            renderFlight(commands, i);
        }
    }
}
