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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.SheetReloader;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * The game of {@link SheetReloadExample}: a hero walking, its animation advanced at each step; posts the change.
 */
final class SheetReloadGame implements UpdateCallback, RenderCallback, AutoCloseable
{
    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The group of the sheet. */
    private final SheetGroup group;
    /** The sheet. */
    private final SpriteSheet sheet;
    /** The hero. */
    private final AnimatedSprite hero;
    /** The reloader of the sheet files. */
    private final SheetReloader reloader;
    /** The change the editor posts: the duration of a frame of the walk. */
    private final OperationGroup change = new OperationGroup(List.of(Operation.replace(SheetReloadExample.DURATION,
                                                                                         SheetReloadExample.SLOW)),
                                                             SheetReloadExample.WALK);
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;
    /** Changes of frame up to the change. */
    private int switchesBefore;
    /** Changes of frame after it. */
    private int switchesAfter;

    /**
     * Creates the game: its sheet, its hero walking and the reloader that knows them.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    SheetReloadGame(Resources resources, TextureStore textures)
    {
        group = SheetReloadExample.Sheets.create(resources, textures);
        sheet = new SheetLoader(resources).load(group, SheetReloadExample.HERO);
        hero = new AnimatedSprite(new Sprite(sheet));
        hero.play(sheet.getAnimation(SheetReloadExample.WALK));
        reloader = new SheetReloader(resources);
        reloader.add(SheetReloadExample.HERO, sheet, hero);
    }

    /**
     * Returns the clock of the loop.
     *
     * @return The clock.
     */
    SimulatedClock getClock()
    {
        return clock;
    }

    /**
     * Returns the reloader of the sheet files.
     *
     * @return The reloader.
     */
    SheetReloader getReloader()
    {
        return reloader;
    }

    /**
     * Sets the editor.
     *
     * @param editor The editor.
     */
    void setEditor(LiveEditor editor)
    {
        this.editor = editor;
    }

    /**
     * Returns the steps run.
     *
     * @return The steps.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns the changes of frame up to the change.
     *
     * @return The changes.
     */
    int getSwitchesBefore()
    {
        return switchesBefore;
    }

    /**
     * Returns the changes of frame after the change.
     *
     * @return The changes.
     */
    int getSwitchesAfter()
    {
        return switchesAfter;
    }

    /**
     * Returns the duration of the first frame of the animation the sprite plays.
     *
     * @return The duration, in seconds.
     */
    double getSpriteDuration()
    {
        return hero.getAnimation().getFrameDuration(0);
    }

    /**
     * Returns the duration of the first frame of the walk of the sheet.
     *
     * @return The duration, in seconds.
     */
    double getSheetDuration()
    {
        return sheet.getAnimation(SheetReloadExample.WALK).getFrameDuration(0);
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        final int before = hero.getSprite().getFrame();
        if (editor.stepsWorld())
        {
            hero.update(seconds);
        }
        if (hero.getSprite().getFrame() != before)
        {
            if (steps <= SheetReloadExample.CHANGE_STEP)
            {
                switchesBefore++;
            }
            else
            {
                switchesAfter++;
            }
        }
        if (steps == SheetReloadExample.CHANGE_STEP)
        {
            editor.post(SheetReloadExample.HERO, change);
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        // Headless: nothing drawn.
    }

    @Override
    public void close()
    {
        reloader.remove(SheetReloadExample.HERO, hero);
        group.release();
    }
}
