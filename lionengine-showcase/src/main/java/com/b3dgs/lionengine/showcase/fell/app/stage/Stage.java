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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The stage of a match, as the scenes use it: the sky of the hour, the landscape, what stands on the moor and in front
 * of it, the camera that frames the two soldiers, the hours that run and the weather (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * A step: {@link #frame(double, double, double, double)} with the places of the two soldiers, then
 * {@link #update(double)}. A frame: {@link #sample(double)} once, then {@link #renderBack(CommandBuffer, int)}, the
 * soldiers drawn by the caller at the place {@link #getOriginX()}, {@link #getGroundY()} and
 * {@link #getPixelsPerMeter()} give, then {@link #renderFront(CommandBuffer, int)}. The images are loaded by the
 * constructor, on the thread that creates the game, and released by {@link #release()}. Runtime thread only; a step
 * and a frame allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Stage
{
    /** Layers drawn behind the soldiers, counted from the layer given to {@link #renderBack(CommandBuffer, int)}. */
    public static final int BACK_LAYERS = 24;
    /** Layers drawn over the soldiers, counted from the layer given to {@link #renderFront(CommandBuffer, int)}. */
    public static final int FRONT_LAYERS = 4;
    /** No cry of the battle. */
    public static final int CRY_NONE = 0;
    /** Cry of the battle: riders charge. */
    public static final int CRY_CHARGE = 1;
    /** Cry of the battle: the crimson army, that of the left, cheers. */
    public static final int CRY_CRIMSON = 2;
    /** Cry of the battle: the azure army, that of the right, cheers. */
    public static final int CRY_AZURE = 3;
    /** Weather drawn from the seed of a match, which changes while it is played. */
    public static final int WEATHER_RANDOM = -1;
    /** Weather of a clear sky, held for a whole match. */
    public static final int WEATHER_CLEAR = 0;
    /** Weather of a rain, held for a whole match. */
    public static final int WEATHER_RAIN = 1;
    /** Weather of a storm, held for a whole match: heavy rain, gusts, lightning and thunder. */
    public static final int WEATHER_STORM = 2;
    /** Weather of a snowfall, held for a whole match. */
    public static final int WEATHER_SNOW = 3;
    /** Weather of a fog, held for a whole match: banks that drift, the far things gone, a still air. */
    public static final int WEATHER_FOG = 4;
    /** Weather of a dry gale that carries dust, held for a whole match. */
    public static final int WEATHER_DUST = 5;

    /** Group of the tint of the soldiers. */
    private static final String FIGURES = "figures";

    /** The camera. */
    private final StageCamera camera = new StageCamera();
    /** The hours. */
    private final Hours hours;
    /** What the seed of a match draws. */
    private final RandomSource random = new RandomSource(0L);
    /** What is drawn. */
    private final Scenery scenery;
    /** The weather. */
    private final Weather weather;
    /** Whether the files are released. */
    private boolean released;

    /**
     * Creates the stage and loads its files.
     *
     * @param resources The resources of the game, serving the files of the stage under {@code stage/}.
     * @param textures The texture store of the render backend.
     */
    public Stage(Resources resources, TextureStore textures)
    {
        super();

        final ImageCache cache = new ImageCache(resources, textures);
        hours = new Hours(resources, cache, textures, StageCamera.HEIGHT);
        weather = new Weather(hours.getCycle());
        scenery = new Scenery(resources, new Pictures(resources, cache, hours), hours, camera, weather);
        start(0L);
    }

    /**
     * Starts a match: the hour is drawn from the seed, the camera cuts to the middle of the arena at the closest view.
     *
     * @param seed The seed of the match.
     */
    public void start(long seed)
    {
        random.reseed(seed);
        hours.setPosition(random.nextDouble());
        camera.start((int) random.nextLong());
        final long seedOfLife = random.nextLong();
        weather.start(random.nextLong());
        scenery.start(seedOfLife);
    }

    /**
     * Gives the two points the camera keeps in view, before each {@link #update(double)}.
     *
     * @param leftX The place of the left soldier along the arena, in meters.
     * @param leftHeight The height of its feet over the ground, in meters.
     * @param rightX The place of the right soldier along the arena, in meters.
     * @param rightHeight The height of its feet over the ground, in meters.
     */
    public void frame(double leftX, double leftHeight, double rightX, double rightHeight)
    {
        camera.frame(leftX, leftHeight, rightX, rightHeight);
    }

    /**
     * Advances the hours, the camera and what lives on the stage by one step.
     *
     * @param stepSeconds The step, in seconds, positive.
     */
    public void update(double stepSeconds)
    {
        Checks.positive(stepSeconds, "Step");
        hours.getCycle().update(stepSeconds);
        weather.update(stepSeconds);
        camera.update(stepSeconds);
        camera.sample(1.0);
        scenery.update(stepSeconds);
    }

    /**
     * Shakes the camera, for a blow.
     *
     * @param strength The strength of the blow, in {@code [0, 1]}.
     */
    public void shake(double strength)
    {
        camera.shake(strength);
        scenery.shake(strength);
    }

    /**
     * Brings the camera close to a place for a time, for the last blow of a match, then back to the framing.
     *
     * @param x The place along the arena, in meters.
     * @param seconds The time the camera stays close, in seconds, positive.
     */
    public void closeUp(double x, double seconds)
    {
        Checks.positive(seconds, "Time");
        camera.closeUp(x, seconds);
    }

    /**
     * Reads the camera for a frame; every value read and drawn until the next call is of that instant.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     */
    public void sample(double alpha)
    {
        camera.sample(alpha);
        scenery.sample(alpha);
    }

    /**
     * Draws what is behind the soldiers: the sky, the landscape, the moor and what stands on it.
     *
     * @param commands The render commands.
     * @param layer The first of the {@value #BACK_LAYERS} layers to draw on.
     */
    public void renderBack(CommandBuffer commands, int layer)
    {
        scenery.renderBack(commands, layer);
    }

    /**
     * Draws what is nearer than the soldiers, over them.
     *
     * @param commands The render commands.
     * @param layer The first of the {@value #FRONT_LAYERS} layers to draw on.
     */
    public void renderFront(CommandBuffer commands, int layer)
    {
        scenery.renderFront(commands, layer);
    }

    /**
     * Returns the frame column of the middle of the arena ({@code x = 0}) at the depth of the fight.
     *
     * @return The column, in pixels of the frame, of the last {@link #sample(double)}.
     */
    public double getOriginX()
    {
        return camera.getProjection().toScreenX(0.0, 0.0);
    }

    /**
     * Returns the frame line of the ground under the soldiers.
     *
     * @return The line, in pixels of the frame, of the last {@link #sample(double)}.
     */
    public double getGroundY()
    {
        return camera.getProjection().toScreenY(0.0, 0.0);
    }

    /**
     * Returns the scale of the depth of the fight: a soldier at {@code x} meters and {@code height} meters stands at
     * the column {@code getOriginX() + x * scale} and the line {@code getGroundY() - height * scale}.
     *
     * @return The pixels of the frame per meter, of the last {@link #sample(double)}.
     */
    public double getPixelsPerMeter()
    {
        final Projection projection = camera.getProjection();
        return projection.getScale(0.0) * projection.getPixelsPerUnit();
    }

    /**
     * Returns the light on the soldiers: that of the hour under the weather, or that of a lightning.
     *
     * @return The color to multiply their pictures with, {@code 0xAARRGGBB}.
     */
    public int getFigureTint()
    {
        return weather.getTint(FIGURES);
    }

    /**
     * Returns the position in the cycle of the hours.
     *
     * @return The position, in {@code [0, 1)}: the cycle starts at dawn.
     */
    public double getHour()
    {
        return hours.getPosition();
    }

    /**
     * Tells how much of the night is in the hour, for what is lit at night.
     *
     * @return {@code 0} by day, {@code 1} in the night, between them at dusk and before dawn.
     */
    public double getNight()
    {
        return hours.getCycle().getPresence(Hours.NIGHT);
    }

    /**
     * Chooses the weather: of the matches to come, and of the one that runs, where it comes from this step on by a fade
     * of a few seconds. The hour goes on. With {@link #WEATHER_RANDOM}, the sequence goes on from the weather shown.
     *
     * @param kind {@link #WEATHER_RANDOM} for a weather drawn from the seed of the match and changing while it is
     *            played, or one weather held for the whole match: {@link #WEATHER_CLEAR}, {@link #WEATHER_RAIN},
     *            {@link #WEATHER_STORM}, {@link #WEATHER_SNOW}, {@link #WEATHER_FOG} or {@link #WEATHER_DUST}.
     * @throws IllegalArgumentException If the kind is none of these.
     */
    public void setWeather(int kind)
    {
        if (kind < WEATHER_RANDOM || kind > WEATHER_DUST)
        {
            throw new IllegalArgumentException("Weather unknown: " + kind);
        }
        weather.choose(kind);
    }

    /**
     * Returns the weather asked for.
     *
     * @return The kind given to {@link #setWeather(int)}, {@link #WEATHER_RANDOM} by default.
     */
    public int getWeather()
    {
        return weather.getAsked();
    }

    /**
     * Tells how hard it rains, for the sound of the rain.
     *
     * @return {@code 0} without rain, {@code 1} in the heaviest rain of a storm.
     */
    public double getRain()
    {
        return weather.getRain();
    }

    /**
     * Tells how hard the wind blows, for its sound.
     *
     * @return {@code 0} in still air, {@code 1} in the gusts of a storm.
     */
    public double getWind()
    {
        return weather.getWind();
    }

    /**
     * Returns the thunder to play at this step, if any, and forgets it: it follows its lightning by the time the sound
     * takes to come.
     *
     * @return The strength of the clap in {@code (0, 1]}, a near one the strongest, or {@code 0} without thunder.
     */
    public double pollThunder()
    {
        return weather.getLightning().pollThunder();
    }

    /**
     * Returns the place of the caw of a crow heard since the last call, for its sound, and forgets it: a crow caws when
     * a strong blow scares it, when it crosses the sky, and sometimes on its perch.
     *
     * @return The place along the arena, in meters; {@link Double#NaN} for none.
     */
    public double pollCaw()
    {
        return scenery.getCrows().pollCaw();
    }

    /**
     * Sets the ardour of the two armies that fight far behind the duel, until the next call; {@link #start(long)} gives
     * both {@code 0.5}. At {@code 0} an army flees, and it comes back when it has ardour again. While both are under
     * {@code 0.35}, they stand apart and wait. Otherwise they fight: the one with more ardour gains ground, sooner when
     * the difference is over {@code 0.5}, and from {@code 0.75} an army cheers.
     *
     * @param crimson The ardour of the army of the left soldier, in {@code [0, 1]}.
     * @param azure The ardour of the army of the right soldier, in {@code [0, 1]}.
     * @throws IllegalArgumentException If a value is outside {@code [0, 1]}.
     */
    public void setMood(double crimson, double azure)
    {
        scenery.getBattle().setMood(checkMood(crimson), checkMood(azure));
    }

    /**
     * Checks the ardour of an army.
     *
     * @param ardour The ardour.
     * @return The same.
     * @throws IllegalArgumentException If it is outside {@code [0, 1]}.
     */
    private static double checkMood(double ardour)
    {
        if (ardour >= 0.0 && ardour <= 1.0)
        {
            return ardour;
        }
        throw new IllegalArgumentException("Ardour not between 0 and 1: " + ardour);
    }

    /**
     * Tells how loud the far battle is, for its murmur. It never jumps, and no weather changes it: it is what is heard,
     * not what is seen.
     *
     * @return {@code 0} while nobody fights, {@code 1} at the height of a clash of armies full of ardour.
     */
    public double getBattle()
    {
        return scenery.getBattle().getClamor().getStrength();
    }

    /**
     * Returns the cry of the far battle to play at this step, if any, and forgets it. At least four seconds go by
     * between two cries.
     *
     * @return {@link #CRY_CHARGE}, {@link #CRY_CRIMSON}, {@link #CRY_AZURE}, or {@link #CRY_NONE}.
     */
    public int pollCry()
    {
        return scenery.getBattle().getClamor().poll();
    }

    /**
     * Releases the files of the stage; calling it again does nothing.
     */
    public void release()
    {
        if (!released)
        {
            released = true;
            scenery.release();
            hours.release();
        }
    }
}
