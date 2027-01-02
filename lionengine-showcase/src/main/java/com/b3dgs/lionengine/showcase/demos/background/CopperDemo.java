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
package com.b3dgs.lionengine.showcase.demos.background;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * Copper bars: one image of a single color over the whole frame and one word, whose colors change at each line of the
 * screen.
 *
 * @since 11.0.0
 */
public final class CopperDemo implements Demo
{
    /** Colors of bars. */
    static final int COLOR_COUNT = 6;
    /** Ways the bars move. */
    static final int PATTERNS = 3;
    /** Most bars, by turns of their colors. */
    static final int MOST = 3;

    /** First row of the palette with a color of the sky. */
    private static final int SKY = 1;
    /** Rows of the palette for the sky. */
    private static final int SKY_ROWS = 90;
    /** Lines of the screen for each row of the sky. */
    private static final int SKY_BAND = 4;
    /** Lines of a bar. */
    private static final int BAR = 15;
    /** Rows of the palette of the word. */
    private static final int WORD_ROWS = 48;
    /** Lines of the screen for each row of the word. */
    private static final int WORD_BAND = 2;
    /** Rows the colors of the word advance, in rows per second. */
    private static final double WORD_SPEED = 20.0;
    /** Layer of the word. */
    private static final int LAYER_WORD = 1;
    /** Line around which the bars move. */
    private static final double MIDDLE = 167.0;
    /** How far the bars go, in lines. */
    private static final double REACH = 120.0;
    /** Speed of the bars, in radians per second. */
    private static final double SPEED = 1.5;
    /** Delay between two bars, in radians. */
    private static final double DELAY = 0.3;
    /** Second speed of a pattern of two waves. */
    private static final double SECOND_SPEED = 1.7;
    /** Period over which every movement repeats, in seconds: whole turns of each wave. */
    private static final double PERIOD = Math.TAU * 20.0;

    /**
     * Returns the line of the middle of a bar.
     *
     * @param pattern The way the bars move.
     * @param bar The bar.
     * @param bars The number of bars.
     * @param time The time, in seconds.
     * @return The line.
     */
    static double getLine(int pattern, int bar, int bars, double time)
    {
        final double phase = time * SPEED - bar * DELAY;
        final double place = switch (pattern)
        {
            case 0 -> Turn.sin(phase);
            case 1 -> Turn.sin(phase) * Turn.cos(phase * SECOND_SPEED);
            default -> Turn.sin(time * SPEED + Math.TAU * bar / bars);
        };
        return MIDDLE + REACH * place;
    }

    /** What the demo uses. */
    private final DemoKit kit;
    /** The image of one color over the frame. */
    private final Sprite screen;
    /** The word. */
    private final Sprite word;
    /** The rows of the palette at each line of the frame. */
    private final LineProgram program = new LineProgram(DemoKit.HEIGHT);
    /** The colors of each line of the frame. */
    private final LinePalette colors;
    /** The colors of each line of the word. */
    private final LinePalette wordColors;
    /** The time, in seconds. */
    private double time;
    /** The time at the step before, in seconds. */
    private double lastTime;
    /** The way the bars move. */
    private int pattern;
    /** The turns of the colors of the bars. */
    private int turns = 1;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public CopperDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final Image image = kit.loadImage("copper-screen");
        final Image letters = kit.loadImage("copper-word");
        final RasterPaletteLoader loader = new RasterPaletteLoader(kit.getResources());
        screen = new Sprite(image);
        word = new Sprite(letters);
        colors = attach(screen, loader.load(DemoKit.image("copper-palette")));
        wordColors = attach(word, loader.load(DemoKit.image("copper-word-palette")));
        word.setLayer(LAYER_WORD);
    }

    /**
     * Gives a sprite a palette by line.
     *
     * @param sprite The sprite.
     * @param palette The palette.
     * @return The colors of each line.
     */
    private LinePalette attach(Sprite sprite, RasterPalette palette)
    {
        final LinePalette lines = new LinePalette(kit.getTextures(), palette, DemoKit.HEIGHT);
        final var map = kit.getImages().bakeIndexMap(sprite.getImage(), palette);
        sprite.setRaster(map, lines);
        kit.own(lines::close);
        kit.own(map::release);
        return lines;
    }

    /**
     * Returns the number of bars.
     *
     * @return The number.
     */
    int getBars()
    {
        return turns * COLOR_COUNT;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            pattern = (pattern + 1) % PATTERNS;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            turns = turns % MOST + 1;
        }
        lastTime = time;
        time += seconds;
        if (time >= PERIOD)
        {
            time -= PERIOD;
            lastTime -= PERIOD;
        }
        final Report report = kit.getReport();
        report.set(0, "bars", getBars());
        report.set(1, "images", 2);
    }

    /**
     * Writes the rows of the bars.
     *
     * @param now The time, in seconds.
     */
    private void writeBars(double now)
    {
        final int bars = getBars();
        for (int bar = bars - 1; bar >= 0; bar--)
        {
            final int top = (int) Math.round(getLine(pattern, bar, bars, now)) - BAR / 2;
            final int first = SKY + SKY_ROWS + bar % COLOR_COUNT * BAR;
            for (int row = 0; row < BAR; row++)
            {
                program.set(top + row, first + row);
            }
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        final double now = lastTime + (time - lastTime) * alpha;
        program.clear();
        program.bands(0, SKY_BAND, SKY, SKY_ROWS);
        writeBars(now);
        colors.resolve(program);

        program.clear();
        final int shift = (int) Math.floor(now * WORD_SPEED);
        for (int line = 0; line < DemoKit.HEIGHT; line++)
        {
            program.set(line, 1 + Math.floorMod(line / WORD_BAND + shift, WORD_ROWS));
        }
        wordColors.resolve(program);

        screen.render(commands, DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
        word.render(commands, DemoKit.WIDTH / 2.0, MIDDLE);
    }
}
