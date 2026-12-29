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

import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Pouch;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.hud.Hud;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.stage.Stage;

/**
 * Reads what the person whose turn it is asks its cart, on any device: the keys, the pointer that points the barrel, or
 * the fingers, one that pulls the shot and one that taps a crop. Nothing is read for a crew that is not held
 * from this machine.
 */
final class Pilot
{
    /** The game. */
    private final Game game;
    /** What the person asks. */
    private final Command command = new Command();
    /** Power a finger holds, {@code 0} without. */
    private double pull;

    /**
     * Creates the pilot.
     *
     * @param game The game.
     */
    Pilot(Game game)
    {
        super();

        this.game = game;
        game.getControls().setField(this::isField);
    }

    /**
     * Tells whether a finger may pull a shot from a place.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return {@code true} out of the bar of the crops and of the small map.
     */
    private boolean isField(double x, double y)
    {
        return game.getHud().findCrop(x, y) == Hud.NO_CROP && !Stage.isOnMinimap(x, y);
    }

    /**
     * Reads what the person asks at this step.
     *
     * @param match The match.
     * @param hands Which crews are held from this machine.
     * @return What it asks, filled again at each call.
     */
    Command read(Match match, Hands hands)
    {
        final Controls controls = game.getControls();
        pull = 0.0;
        if (hands.hold(match.getCrew()))
        {
            controls.read(command, match.getPouch(match.getCrew()), match.getCrop());
            if (controls.isPointing())
            {
                command.setAngle(getPointerAngle(controls, match.getCart(match.getPlayer())));
            }
            if (controls.isTouch())
            {
                readTouch(controls, match.getPouch(match.getCrew()));
            }
        }
        else
        {
            command.clear();
        }
        return command;
    }

    /**
     * Reads the fingers.
     *
     * @param controls The input.
     * @param pouch The crops of the crew that plays.
     */
    private void readTouch(Controls controls, Pouch pouch)
    {
        if (controls.wasTouched())
        {
            final int rank = game.getHud().findCrop(controls.getTouchX(), controls.getTouchY());
            if (rank != Hud.NO_CROP && pouch.has(Crop.get(rank)))
            {
                command.setCrop(Crop.get(rank));
            }
        }
        pull = controls.getPull();
        if (controls.wasLoosed())
        {
            command.shoot(controls.getPullAngle(), pull);
        }
        else if (pull > 0.0)
        {
            command.setAngle(controls.getPullAngle());
        }
    }

    /**
     * Returns the angle that points the barrel of a cart at the pointer.
     *
     * @param controls The input.
     * @param cart The cart.
     * @return The angle, in degrees counter-clockwise from the right.
     */
    private double getPointerAngle(Controls controls, Cart cart)
    {
        final Stage stage = game.getStage();
        final double x = stage.toWorldX(controls.getPointerX()) - cart.getX(1.0);
        final double y = stage.toWorldY(controls.getPointerY()) - cart.getY(1.0) - Tuning.PIVOT;
        final double angle;
        if (y < 0.0)
        {
            // Under the axle the barrel lies on the side of the pointer
            angle = x < 0.0 ? Tuning.ANGLE_MOST : 0.0;
        }
        else
        {
            angle = Math.toDegrees(Math.atan2(y, x));
        }
        return angle;
    }

    /**
     * Returns the power a finger holds.
     *
     * @return The power, {@code 0} without.
     */
    double getPull()
    {
        return pull;
    }
}
