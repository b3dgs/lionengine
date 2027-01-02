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

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * The demo of the widgets: a text field, a slider, a choice, a toggle and a button that change a robot, used with the
 * keys, the mouse, a finger or a gamepad, and mirrored for the languages read from right to left.
 *
 * @since 11.0.0
 */
public final class WidgetsDemo implements Demo
{
    /** The color of the background. */
    private static final int BACK = 0xFF141A30;
    /** The color of the name. */
    private static final int WHITE = 0xFFFFFFFF;
    /** The color of the ground under the robot. */
    private static final int GROUND = 0xFF28345C;
    /** The layer of the widgets. */
    private static final int LAYER = 2;
    /** The middle of the robot, in pixels. */
    private static final double ROBOT_X = 500.0;
    /** The feet of the robot, in pixels. */
    private static final double ROBOT_Y = 236.0;
    /** The half width of the ground, in pixels. */
    private static final double GROUND_WIDTH = 96.0;
    /** The height of the ground, in pixels. */
    private static final double GROUND_HEIGHT = 8.0;
    /** The place of the name under the feet, in pixels. */
    private static final double NAME_Y = 18.0;
    /** The turn of the robot, in degrees per second. */
    private static final double TURN = 90.0;
    /** The height of a jump, in pixels. */
    private static final double JUMP_HEIGHT = 50.0;
    /** The time of a jump, in seconds. */
    private static final double JUMP_SECONDS = 0.7;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The screen of the widgets. */
    private final UiScreen screen;
    /** The input of the screen. */
    private final MenuUi input;
    /** The widgets. */
    private final WidgetsPage page;
    /** The robot. */
    private final Image robot;
    /** The jump of the robot, from 0 to 1. */
    private final Tween jump = new Tween(1.0, 1.0, 1.0, Easing.LINEAR);
    /** The angle of the robot, in degrees. */
    private double angle;
    /** {@code true} when the page is mirrored. */
    private boolean mirrored;

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public WidgetsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final DemoControls controls = kit.getControls();
        screen = new UiScreen(WidgetsTheme.create(kit), kit.getImages(), kit.getTextures());
        kit.own(screen::close);
        kit.own(controls::free);
        if (controls.getPlatform() != null)
        {
            screen.setPlatform(controls.getPlatform());
        }
        input = new MenuUi(controls.getInput(),
                           new UiActions(DemoControls.UP,
                                         DemoControls.DOWN,
                                         DemoControls.LEFT,
                                         DemoControls.RIGHT,
                                         DemoControls.FIRST,
                                         DemoControls.QUIT,
                                         DemoControls.CLICK));
        final Runnable hop = () -> jump.restart(0.0, 1.0, JUMP_SECONDS, Easing.LINEAR);
        page = new WidgetsPage(screen, kit.getGame().getStrings(), hop);
        screen.setListener(page);
        robot = kit.loadImage("shaders-robot");
    }

    /**
     * Returns the widgets.
     *
     * @return The widgets.
     */
    WidgetsPage getPage()
    {
        return page;
    }

    /**
     * Returns the screen of the widgets.
     *
     * @return The screen.
     */
    UiScreen getScreen()
    {
        return screen;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.SECOND))
        {
            mirrored = !mirrored;
            if (mirrored)
            {
                screen.setMirror(DemoKit.WIDTH);
            }
            else
            {
                screen.removeMirror();
            }
        }
        final GameStrings strings = kit.getGame().getStrings();
        page.refresh(strings);
        input.update(screen, seconds);
        if (screen.getEditedField() == null)
        {
            controls.free();
        }
        else
        {
            controls.reserve(null);
        }
        jump.update(seconds);
        angle = page.isTurning() ? (angle + TURN * seconds) % Math.toDegrees(Math.TAU) : 0.0;
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        final double middle = mirrored ? DemoKit.WIDTH - ROBOT_X : ROBOT_X;
        kit.fill(commands, 0, GROUND, middle - GROUND_WIDTH, ROBOT_Y, 2.0 * GROUND_WIDTH, GROUND_HEIGHT);
        final double part = jump.getValue();
        final double hop = JUMP_HEIGHT * (1.0 - (2.0 * part - 1.0) * (2.0 * part - 1.0));
        final float scale = (float) page.getScale();
        final double width = robot.getWidth() * page.getScale();
        final double height = robot.getHeight() * page.getScale();
        robot.draw(commands)
             .position((float) (middle - width / 2.0), (float) (ROBOT_Y - hop - height))
             .scale(scale, scale)
             .pivot((float) (robot.getWidth() / 2.0), (float) (robot.getHeight() / 2.0))
             .rotation((float) angle)
             .tint(page.getColor())
             .layer(1);
        kit.getGame().getText().drawCentered(page.getName(), middle, ROBOT_Y + NAME_Y, 2, WHITE);
        screen.render(commands, LAYER);
    }
}
