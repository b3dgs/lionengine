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
package com.b3dgs.lionengine.showcase.editor;

import com.b3dgs.lionengine.editor.PlaytestRun;
import com.b3dgs.lionengine.editor.PlaytestValues;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.showcase.meadow.app.ScriptedPlay;

/**
 * A run of Fox Hop's meadow, the play given by its playtest hook {@link FoxHopPlaytest} (ADR-0422): each step gives
 * the frame to the play, whose values are then written for its probes.
 */
final class FoxHopRun implements PlaytestRun
{
    /** The play. */
    private final ScriptedPlay play;

    /**
     * Creates a run.
     *
     * @param play The play.
     */
    FoxHopRun(ScriptedPlay play)
    {
        this.play = play;
    }

    @Override
    public void step(ActionFrame input)
    {
        play.step(input);
    }

    @Override
    public void read(PlaytestValues values)
    {
        values.number(FoxHopPlaytest.X, play.getX());
        values.number(FoxHopPlaytest.Y, play.getY());
        values.flag(FoxHopPlaytest.GROUNDED, play.isGrounded());
        values.text(FoxHopPlaytest.STATE, play.getState());
        values.number(FoxHopPlaytest.LIVES, play.getLives());
        values.number(FoxHopPlaytest.HEALTH, play.getHealth());
        values.number(FoxHopPlaytest.COINS, play.getCoins());
        values.number(FoxHopPlaytest.SCORE, play.getScore());
        values.number(FoxHopPlaytest.TIME, play.getTime());
        for (final String event : ScriptedPlay.EVENTS)
        {
            values.flag(event, play.hasEvent(event));
        }
    }

    @Override
    public boolean isEnded()
    {
        return play.isEnded();
    }

    @Override
    public void draw()
    {
        play.draw();
    }

    @Override
    public void close()
    {
        play.close();
    }
}
