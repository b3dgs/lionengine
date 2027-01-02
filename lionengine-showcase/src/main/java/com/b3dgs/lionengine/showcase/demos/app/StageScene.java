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
package com.b3dgs.lionengine.showcase.demos.app;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The scene that runs one demo, under its panel, and goes from one to the next.
 */
final class StageScene implements Scene
{
    /** The program. */
    private final Game game;
    /** The panel. */
    private final Panel panel;
    /** What the demo was given, {@code null} out of the scene. */
    private DemoKit kit;
    /** The demo, {@code null} out of the scene. */
    private Demo demo;

    /**
     * Creates the scene.
     *
     * @param game The program.
     */
    StageScene(Game game)
    {
        this.game = game;
        panel = new Panel(game);
    }

    /**
     * Returns the demo that runs.
     *
     * @return The demo.
     */
    Demo getDemo()
    {
        return demo;
    }

    /**
     * Returns the panel.
     *
     * @return The panel.
     */
    Panel getPanel()
    {
        return panel;
    }

    /**
     * Creates the demo chosen.
     */
    private void open()
    {
        kit = new DemoKit(game, game.getResources(), game.getAudio(), game.getControls());
        demo = game.getChoice().get().create(kit);
    }

    /**
     * Releases the demo.
     */
    private void close()
    {
        if (kit != null)
        {
            game.getAudio().stopAll();
            kit.close();
        }
        kit = null;
        demo = null;
    }

    /**
     * Runs another demo.
     *
     * @param step The number of demos after this one.
     */
    private void change(int step)
    {
        close();
        game.getChoice().step(step);
        open();
    }

    @Override
    public void enter()
    {
        open();
    }

    @Override
    public void update(double stepSeconds)
    {
        final DemoControls controls = game.getControls();
        if (controls.wasPointed())
        {
            panel.point(controls);
        }
        if (controls.wasPressed(DemoControls.PANEL))
        {
            panel.toggle();
        }
        if (controls.wasPressed(DemoControls.LANGUAGE))
        {
            game.getStrings().cycle(1);
        }
        if (controls.wasPressed(DemoControls.DISPLAY))
        {
            game.getDisplay().cycleScreen(1);
        }
        if (controls.wasPressed(DemoControls.QUIT))
        {
            game.showMenu();
        }
        else if (controls.wasPressed(DemoControls.PREVIOUS))
        {
            change(-1);
        }
        else if (controls.wasPressed(DemoControls.NEXT))
        {
            change(1);
        }
        else
        {
            demo.update(stepSeconds);
        }
        controls.endStep();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final CommandBuffer commands = game.getCommands();
        demo.render(commands, alpha);
        panel.render(commands, kit.getReport());
    }

    @Override
    public void exit()
    {
        close();
    }
}
