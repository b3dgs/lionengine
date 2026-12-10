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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Draws the weather over the hollow: the gloom of the rain, its drops, the leaves the wind carries and the light of
 * a lightning (ADR-0188).
 *
 * <p>
 * The drops and the leaves of the {@link Weather} live in a square that wraps around: the square is laid over the
 * frame and moved with the camera, so that they seem to fall on the ground the soldier walks on. The weather is drawn
 * over the frame at its own size, whatever the zoom of the camera, only its square moving with the ground (ADR-0352).
 * </p>
 */
final class Sky
{
    /** Animation of a falling leaf. */
    private static final String LEAF = "leaf";
    /** Color of the gloom. */
    private static final int GLOOM = 0xFF101828;
    /** Opacity of the gloom under the heaviest rain. */
    private static final double GLOOM_ALPHA = 0.3;
    /** Half. */
    private static final double HALF = 0.5;
    /** Color of a drop. */
    private static final int DROP = 0xFFB4C8E0;
    /** Opacity of a drop. */
    private static final float DROP_ALPHA = 0.55F;
    /** Length of a drop, in pixels. */
    private static final double DROP_LENGTH = 9.0;
    /** Lean of the rain under the full wind, in degrees. */
    private static final double LEAN = 22.0;
    /** Color of a lightning. */
    private static final int LIGHT = 0xFFFFFFFF;
    /** Opacity of a lightning when it strikes. */
    private static final double LIGHT_ALPHA = 0.6;
    /** Turn of a leaf, in degrees per second. */
    private static final double SPIN = 80.0;
    /** Turn between two leaves, in degrees. */
    private static final double APART = 47.0;
    /** Delay of the animation between two leaves, in seconds. */
    private static final double SHIFT = 0.21;

    /** The assets. */
    private final Assets assets;
    /** The command buffer. */
    private final CommandBuffer commands;

    /**
     * Creates the sky.
     *
     * @param game The game.
     */
    Sky(Game game)
    {
        assets = game.getAssets();
        commands = game.getCommands();
    }

    /**
     * Draws the weather.
     *
     * @param weather The weather.
     * @param pixelX The left edge of the frame, in pixels of the frame from the world origin, the zoom included.
     * @param pixelY The bottom edge of the frame, in pixels of the frame from the world origin, Y up.
     */
    void render(Weather weather, int pixelX, int pixelY)
    {
        final double rain = weather.getRain();
        if (rain > 0.0)
        {
            cover(GLOOM, (float) (rain * GLOOM_ALPHA));
        }
        final Image white = assets.getWhite();
        final float lean = (float) (weather.getWind() * LEAN);
        for (int i = 0; i < weather.getDropCount(); i++)
        {
            commands.add(white.getTexture(),
                         white.getTextureX(),
                         white.getTextureY(),
                         white.getWidth(),
                         white.getHeight())
                    .position(wrap(weather.getDropX(i) * Game.WIDTH - pixelX, Game.WIDTH),
                              wrap(weather.getDropY(i) * Game.HEIGHT + pixelY, Game.HEIGHT))
                    .scale((float) (1.0 / white.getWidth()), (float) (DROP_LENGTH / white.getHeight()))
                    .rotation(lean)
                    .tint(DROP)
                    .alpha(DROP_ALPHA)
                    .layer(View.SKY_LAYER);
        }
        final SpriteSheet sheet = assets.getEffects();
        final Animation leaf = sheet.getAnimation(LEAF);
        for (int i = 0; i < weather.getLeafCount(); i++)
        {
            final int cell = Brush.frame(leaf, weather.getTime() + i * SHIFT);
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(cell),
                         sheet.getCellY(cell),
                         sheet.getCellWidth(),
                         sheet.getCellHeight())
                    .position(wrap(weather.getLeafX(i) * Game.WIDTH - pixelX, Game.WIDTH),
                              wrap(weather.getLeafY(i) * Game.HEIGHT + pixelY, Game.HEIGHT))
                    .pivot((float) (sheet.getCellWidth() * HALF), (float) (sheet.getCellHeight() * HALF))
                    .rotation((float) (weather.getTime() * SPIN + i * APART))
                    .layer(View.SKY_LAYER);
        }
        if (weather.getFlash() > 0.0)
        {
            cover(LIGHT, (float) (weather.getFlash() * LIGHT_ALPHA));
        }
    }

    /**
     * Covers the frame with a color.
     *
     * @param color The color.
     * @param opacity The opacity, from {@code 0} to {@code 1}.
     */
    private void cover(int color, float opacity)
    {
        final Image white = assets.getWhite();
        commands.add(white.getTexture(),
                     white.getTextureX(),
                     white.getTextureY(),
                     white.getWidth(),
                     white.getHeight())
                .position(0.0F, 0.0F)
                .scale((float) ((double) Game.WIDTH / white.getWidth()),
                       (float) ((double) Game.HEIGHT / white.getHeight()))
                .tint(color)
                .alpha(opacity)
                .layer(View.SKY_LAYER);
    }

    /**
     * Wraps a pixel around the frame.
     *
     * @param value The pixel.
     * @param size The size of the frame, in pixels.
     * @return The pixel, from {@code 0} included to the size excluded.
     */
    private static float wrap(double value, int size)
    {
        return (float) (value - Math.floor(value / size) * size);
    }
}
