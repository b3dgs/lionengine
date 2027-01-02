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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * Texts drawn from font files in four scripts, in a box whose width changes.
 *
 * @since 11.0.0
 */
public final class TextDemo implements Demo
{
    /** The word of the title. */
    private static final String TITLE_TEXT = "LionEngine";
    /** The file of the title. */
    private static final ResourceKey TITLE_FONT = new ResourceKey("fonts/cinzel-bold.ttf");
    /** Size of the title, in pixels. */
    private static final int TITLE_SIZE = 48;
    /** Top of the title, in pixels. */
    private static final double TITLE_Y = 30.0;
    /** Sizes of the texts, in pixels. */
    private static final int[] SIZES =
    {
        16, 20, 12
    };
    /** Widest box, in pixels. */
    private static final int WIDEST = 560;
    /** Narrowest box, in pixels. */
    private static final int NARROWEST = 340;
    /** Height of the box, in pixels. */
    private static final int HEIGHT = 200;
    /** Top of the box, in pixels. */
    private static final double TOP = 98.0;
    /** Space around the text, in pixels. */
    private static final double MARGIN = 8.0;
    /** The most lines. */
    private static final int LINES = 16;
    /** Speed of the sides of the box, in pixels per second. */
    private static final double SPEED = 240.0;
    /** Speed of the sides alone, in radians per second. */
    private static final double TURN = 0.6;
    /** Gold of the title. */
    private static final int GOLD = 0xFFFFD34D;
    /** Color of the background. */
    private static final int BACK = 0xFF1C2238;
    /** Color of the box. */
    private static final int BOX = 0xFF2E3A60;
    /** Layer of the texts. */
    private static final int LAYER_TEXT = 2;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The scripts. */
    private final Script[] scripts = Script.values();
    /** The title. */
    private final BitmapFont title;
    /** The boxes, one by script then by size. */
    private final TextBox[][] boxes = new TextBox[scripts.length][SIZES.length];
    /** The style of the title. */
    private final TextStyle style = new TextStyle().align(TextAlign.CENTER).tint(GOLD).layer(LAYER_TEXT);
    /** The script. */
    private int script;
    /** The size. */
    private int size;
    /** Width of the box, in pixels. */
    private double width = WIDEST;
    /** Angle of the sides alone, in radians. */
    private double angle;
    /** Whether the player holds the box. */
    private boolean held;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public TextDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final TrueTypeLoader loader = new TrueTypeLoader(kit.getResources());
        title = loader.load(kit.getSheets(), TITLE_FONT, TITLE_FONT, new TrueTypeSettings(TITLE_SIZE, TITLE_TEXT));
        for (final Script sample : scripts)
        {
            for (int i = 0; i < SIZES.length; i++)
            {
                final ResourceKey id = new ResourceKey("fonts/" + sample.name() + SIZES[i]);
                final TrueTypeSettings settings = new TrueTypeSettings(SIZES[i], sample.getSample());
                final BitmapFont font = loader.load(kit.getSheets(), id, sample.getFont(), settings);
                final TextBox box = new TextBox(font, WIDEST, HEIGHT, LINES);
                box.setAlign(sample.getAlign());
                box.setLayer(LAYER_TEXT);
                boxes[sample.ordinal()][i] = box;
            }
        }
    }

    /**
     * Returns the script.
     *
     * @return The script.
     */
    Script getScript()
    {
        return scripts[script];
    }

    /**
     * Returns the box drawn.
     *
     * @return The box.
     */
    private TextBox getBox()
    {
        return boxes[script][size];
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            script = (script + 1) % scripts.length;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            size = (size + 1) % SIZES.length;
        }
        held = held || controls.isPointing() || Math.abs(controls.getMoveX()) > 0.0;
        if (controls.isPointing())
        {
            width = Math.abs(controls.getPointerX() - DemoKit.WIDTH / 2.0) * 2.0;
        }
        else if (!held)
        {
            angle = (angle + TURN * seconds) % Math.TAU;
            width = NARROWEST + (WIDEST - NARROWEST) * (1.0 + Turn.cos(angle)) / 2.0;
        }
        width = Math.clamp(width + controls.getMoveX() * SPEED * seconds, NARROWEST, WIDEST);
        getBox().setSize((int) width, HEIGHT);
        final Report report = kit.getReport();
        report.set(0, "script", getScript().getWord());
        report.set(1, "size", SIZES[size]);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        title.draw(commands, TITLE_TEXT, DemoKit.WIDTH / 2.0, TITLE_Y, style);
        final int left = (DemoKit.WIDTH - (int) width) / 2;
        kit.fill(commands, 1, BOX, left - MARGIN, TOP, (int) width + 2.0 * MARGIN, HEIGHT + MARGIN);
        getBox().draw(commands, getScript().getSample(), 0, left, TOP + MARGIN / 2.0);
    }
}
