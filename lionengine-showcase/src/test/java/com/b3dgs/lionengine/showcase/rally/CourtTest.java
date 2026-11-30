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
package com.b3dgs.lionengine.showcase.rally;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link Court}: conversion of the court coordinates to the frame in both views, the drawing of the neon sprites,
 * the animated background, the flash and the camera shake.
 */
final class CourtTest
{
    /** Precision of the conversions. */
    private static final double DELTA = 1.0e-9;
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Tint of the drawing. */
    private static final int TINT = 0xFF336699;
    /** Layer of the drawing. */
    private static final int LAYER = 3;
    /** Duration of the impacts of the tests, in seconds. */
    private static final double DURATION = 0.3;
    /** Color of the flashes of the tests. */
    private static final int FLASH = 0xFFFF3F9E;

    /** The command buffer. */
    private CommandBuffer commands;
    /** The images. */
    private Assets assets;
    /** The court. */
    private Court court;

    /**
     * Creates the court of each test.
     */
    @BeforeEach
    void prepare()
    {
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 64);
        assets = new Assets(Assets.createResources(), new RecordingBackend().getTextureStore());
        court = new Court(commands, assets);
    }

    /**
     * Returns the horizontal frame position of the court origin after a frame began.
     *
     * @return The position.
     */
    private double frameX()
    {
        court.drawBackground(1.0);
        return court.toFrameX(0.0, 0.0);
    }

    /**
     * Returns the vertical frame position of the court origin after a frame began.
     *
     * @return The position.
     */
    private double frameY()
    {
        court.drawBackground(1.0);
        return court.toFrameY(0.0, 0.0);
    }

    /**
     * The default view is horizontal and the center of the court is the center of the frame.
     */
    @Test
    void testHorizontal()
    {
        final double centerX = Tuning.LENGTH / 2.0;
        final double centerY = Tuning.WIDTH / 2.0;

        assertEquals(Settings.View.HORIZONTAL, court.getView());
        assertEquals(Game.WIDTH / 2.0, court.toFrameX(centerX, centerY), DELTA);
        assertEquals(Game.HEIGHT / 2.0, court.toFrameY(centerX, centerY), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0) + 10.0, court.toFrameX(10.0, 0.0), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0) + 10.0, court.toFrameY(0.0, 10.0), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0), court.toFrameY(10.0, 0.0), DELTA);
    }

    /**
     * In the vertical view, x goes up and y goes right: player 1 is at the bottom.
     */
    @Test
    void testVertical()
    {
        final double centerX = Tuning.LENGTH / 2.0;
        final double centerY = Tuning.WIDTH / 2.0;
        court.setView(Settings.View.VERTICAL);

        assertEquals(Settings.View.VERTICAL, court.getView());
        assertEquals(Game.WIDTH / 2.0, court.toFrameX(centerX, centerY), DELTA);
        assertEquals(Game.HEIGHT / 2.0, court.toFrameY(centerX, centerY), DELTA);
        assertEquals(court.toFrameY(0.0, 0.0) - 10.0, court.toFrameY(10.0, 0.0), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0) + 10.0, court.toFrameX(0.0, 10.0), DELTA);
        assertEquals(court.toFrameX(0.0, 0.0), court.toFrameX(10.0, 0.0), DELTA);
        assertTrue(court.toFrameY(0.0, centerY) > court.toFrameY(Tuning.LENGTH, centerY));
    }

    /**
     * The conversion from the frame gives back the position across the court in both views.
     */
    @Test
    void testToCourtY()
    {
        final double x = 73.0;
        final double y = 41.5;

        assertEquals(y, court.toCourtY(court.toFrameX(x, y), court.toFrameY(x, y)), DELTA);
        court.setView(Settings.View.VERTICAL);
        assertEquals(y, court.toCourtY(court.toFrameX(x, y), court.toFrameY(x, y)), DELTA);
    }

    /**
     * Draws a neon frame with its pivot at its center, the rotation of the view, the stretch, the tint and the
     * position of the court.
     */
    @Test
    void testDrawNeon()
    {
        final SpriteSheet sheet = assets.getPaddle();

        court.drawNeon(sheet, 10.0, 20.0, 2.0, TINT, LAYER);
        court.setView(Settings.View.VERTICAL);
        court.drawNeon(sheet, 10.0, 20.0, 2.0, TINT, LAYER);

        assertEquals(2, commands.size());
        final int horizontal = commands.getEntry(0);
        final int vertical = commands.getEntry(1);
        assertEquals(sheet.getCellWidth() / 2.0F, commands.getPivotX(horizontal), 0.0F);
        assertEquals(sheet.getCellHeight() / 2.0F, commands.getPivotY(horizontal), 0.0F);
        assertEquals(0.0F, commands.getRotation(horizontal), 0.0F);
        assertEquals(90.0F, commands.getRotation(vertical), 0.0F);
        assertEquals(1.0F, commands.getScaleX(horizontal), 0.0F);
        assertEquals(2.0F, commands.getScaleY(horizontal), 0.0F);
        assertEquals(TINT, commands.getTint(horizontal));
        assertEquals(LAYER, commands.getLayer(horizontal));
        assertEquals(sheet.getCellWidth(), commands.getSourceWidth(horizontal));
        assertEquals(sheet.getCellHeight(), commands.getSourceHeight(horizontal));
        assertEquals(sheet.getCellX(0), commands.getSourceX(horizontal));
        assertEquals(sheet.getCellY(0), commands.getSourceY(horizontal));
        assertEquals(court.toFrameX(10.0, 20.0), commands.getX(horizontal), 0.0F);
        assertEquals(court.toFrameY(10.0, 20.0), commands.getY(horizontal), 0.0F);
        assertEquals(court.toFrameX(10.0, 20.0), commands.getX(vertical), 0.0F);
        assertEquals(court.toFrameY(10.0, 20.0), commands.getY(vertical), 0.0F);
    }

    /**
     * The court image is drawn centered on the court, on the layer asked.
     */
    @Test
    void testDrawCourt()
    {
        court.drawCourt(LAYER);

        assertEquals(1, commands.size());
        final int entry = commands.getEntry(0);
        assertEquals(LAYER, commands.getLayer(entry));
        assertEquals(assets.getCourt().getWidth(), commands.getSourceWidth(entry));
        assertEquals(assets.getCourt().getHeight(), commands.getSourceHeight(entry));
        assertEquals(Game.WIDTH / 2.0F, commands.getX(entry), 0.0F);
        assertEquals(Game.HEIGHT / 2.0F, commands.getY(entry), 0.0F);
    }

    /**
     * The glow frame of the neon sprites advances with the update steps.
     */
    @Test
    void testGlowAnimates()
    {
        final SpriteSheet sheet = assets.getPaddle();
        court.drawNeon(sheet, 0.0, 0.0, 1.0, TINT, LAYER);
        court.update(0.25);
        court.drawNeon(sheet, 0.0, 0.0, 1.0, TINT, LAYER);

        final int first = commands.getEntry(0);
        final int second = commands.getEntry(1);
        assertTrue(commands.getSourceX(first) != commands.getSourceX(second)
                   || commands.getSourceY(first) != commands.getSourceY(second));
    }

    /**
     * The background draws the sky then the grid, whose frame changes over time.
     */
    @Test
    void testBackgroundAnimates()
    {
        court.drawBackground(1.0);
        court.update(0.3);
        court.drawBackground(1.0);

        assertEquals(4, commands.size());
        final int sky = commands.getEntry(0);
        final int first = commands.getEntry(1);
        final int second = commands.getEntry(3);
        assertEquals(assets.getBackground().getWidth(), commands.getSourceWidth(sky));
        assertEquals(assets.getGrid().getCellWidth(), commands.getSourceWidth(first));
        assertEquals(assets.getGrid().getCellHeight(), commands.getSourceHeight(first));
        assertEquals(assets.getGrid().getCellY(0), commands.getSourceY(first));
        assertNotEquals(commands.getSourceY(first), commands.getSourceY(second));
    }

    /**
     * An impact draws a flash whose alpha fades to nothing after its duration.
     */
    @Test
    void testFlash()
    {
        court.drawFlash();
        assertEquals(0, commands.size());

        court.impact(Tuning.SHAKE, DURATION, FLASH);
        court.drawFlash();
        assertEquals(1, commands.size());
        final float start = commands.getAlpha(commands.getEntry(0));
        assertTrue(start > 0.0F);
        assertEquals(FLASH, commands.getTint(commands.getEntry(0)));

        commands.clear();
        court.update(DURATION / 2.0);
        court.drawFlash();
        assertEquals(1, commands.size());
        final float half = commands.getAlpha(commands.getEntry(0));
        assertTrue(half > 0.0F);
        assertTrue(half < start);

        commands.clear();
        court.update(DURATION);
        court.drawFlash();
        assertEquals(0, commands.size());
    }

    /**
     * The frame positions move during a shake, then settle back once it is over.
     */
    @Test
    void testShake()
    {
        final double baseX = frameX();
        final double baseY = frameY();
        assertEquals(Game.WIDTH / 2.0 - Tuning.LENGTH / 2.0, baseX, DELTA);

        court.impact(Tuning.END_SHAKE, DURATION, FLASH);
        boolean moved = false;
        for (int i = 0; i < (int) (DURATION / STEP) - 2; i++)
        {
            court.update(STEP);
            moved |= Math.abs(frameX() - baseX) > 0.0 || Math.abs(frameY() - baseY) > 0.0;
        }
        assertTrue(moved);

        for (int i = 0; i < 20; i++)
        {
            court.update(STEP);
        }
        assertEquals(baseX, frameX(), DELTA);
        assertEquals(baseY, frameY(), DELTA);
        assertEquals(Math.rint(frameX()), frameX(), 0.0);
        assertFalse(Double.isNaN(frameY()));
    }

    /**
     * The conversion from the frame to the court ignores the shake.
     */
    @Test
    void testCourtYIgnoresShake()
    {
        final double expected = court.toCourtY(100.0, 100.0);

        court.impact(Tuning.END_SHAKE, DURATION, FLASH);
        for (int i = 0; i < 5; i++)
        {
            court.update(STEP);
            court.drawBackground(1.0);
            assertEquals(expected, court.toCourtY(100.0, 100.0), DELTA);
        }
    }
}
