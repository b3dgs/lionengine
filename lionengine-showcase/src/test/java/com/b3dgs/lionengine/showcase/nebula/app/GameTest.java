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
package com.b3dgs.lionengine.showcase.nebula.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.effect.ParticleEffect;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.DrawnShaders;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.nebula.Kind;
import com.b3dgs.lionengine.showcase.nebula.Phase;
import com.b3dgs.lionengine.showcase.nebula.Sky;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.showcase.nebula.Tuning;
import com.b3dgs.lionengine.showcase.nebula.Weapon;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the whole game, through the platform, the loop, the scenes, the input state and the fake audio
 * backend: the menu and its options, the display, the mouse, a flight with the keys, the pointer and a gamepad, the
 * pause, a shield lost with the shake, the flash and the slow motion, the flight lost with the zoom, the nebula
 * crossed and the best score, the loop on another thread, the run and the quit (REQ-DOC-001, ADR-0148).
 */
final class GameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the waves. */
    private static final long SEED = 3L;
    /** Top of the best score on the main page. */
    private static final int BEST_Y = 316;
    /** Middle of the row of the shields in the menu, the second one. */
    private static final double SHIELDS_ROW_Y = 110.0 + 6.0;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** Index of the gamepad slot. */
    private static final int PAD = 1;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;
    /** The gamepad slot, disconnected. */
    private FakeDevice pad;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Creates a platform with its renderer attached.
     *
     * @param backend The renderer.
     * @return The platform.
     */
    private static HeadlessPlatform platform(RecordingBackend backend)
    {
        final HeadlessPlatform created = new HeadlessPlatform(Game.WIDTH,
                                                              Game.HEIGHT,
                                                              DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                              new Log().getSink());
        created.setDisplayModes(List.of(MODE));
        created.attach(backend);
        return created;
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown, with the CRT offered and a gamepad slot.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform = platform(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.enableCrt();
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), PAD, false);
        game.attachGamepads(List.<InputDevice>of(pad));
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key or a button.
     *
     * @param code The code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Presses and releases a key several times.
     *
     * @param code The code.
     * @param times The times.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            tap(code);
        }
    }

    /**
     * Returns the menu shown.
     *
     * @return The menu.
     */
    private MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the flight shown.
     *
     * @return The scene of the flight.
     */
    private PlayScene scene()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Starts a flight from the menu, waits for the end of the ready pause, then stops the waves and keeps the nebula
     * from being crossed: a rock stays far away, out of reach.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = scene().getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.FLYING, stage.getPhase());
        stage.getSky().addFoe(Kind.ROCK, 100.0, 5.0, 0.0, 0.0);
        stage.setTime(Tuning.FLIGHT_TIME);
        frames(1);
        return stage;
    }

    /**
     * Returns the position of the moth of a flight.
     *
     * @param stage The stage.
     * @return The position.
     */
    private static Transformable moth(Stage stage)
    {
        return stage.getSky().getMothPosition();
    }

    /**
     * Returns where the moth was drawn in the last frame.
     *
     * @return The horizontal position of its sprite, in pixels of the frame.
     */
    private float drawnMoth()
    {
        float x = Float.NaN;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Layers.MOTH)
            {
                x = command.getX();
            }
        }
        return x;
    }

    /**
     * The menu is shown at the start, in a window twice the frame, with the music streaming; a choice plays its sound.
     */
    @Test
    void testMenu()
    {
        assertEquals(Options.PLAY, menu().getSelected());
        assertEquals(Game.WIDTH * 2, platform.getSurfaceWidth());
        assertFalse(renderer.getLastFrame().isEmpty());
        assertEquals(1, audio.getStreams().size());
        final int played = audio.getPlayed().size();

        tap(Key.DOWN);

        assertEquals(Options.OPTIONS, menu().getSelected());
        assertEquals(played + 1, audio.getPlayed().size());

        tap(Key.UP, 2);
        assertEquals(Options.SHIELDS, menu().getSelected());
        tap(Key.UP);
        assertEquals(Options.QUIT, menu().getSelected());
    }

    /**
     * The main page holds the shields, one empty row, then play, the options and quit; it ends above the best score
     * and the help line, and the options page is a page of its own with the way back.
     */
    @Test
    void testMainPage()
    {
        final MenuScene menu = menu();
        assertTrue(menu.isMain());
        assertEquals(4, menu.size());
        assertEquals("SHIELDS", menu.getLabel(0));
        assertEquals("PLAY", menu.getLabel(1));
        assertEquals("OPTIONS", menu.getLabel(2));
        assertEquals("QUIT", menu.getLabel(3));
        final int[] bounds = menu.getMainBounds();
        assertTrue(bounds[1] - bounds[0] >= 5 * 24, "One empty row between the shields and play");
        assertTrue(bounds[1] < 316, "Above the best score");

        tap(Key.DOWN);
        tap(Key.ENTER);
        assertFalse(menu.isMain());
        assertEquals(8, menu.size());
        assertEquals("BACK", menu.getLabel(menu.size() - 1));
        final int last = menu.size() - 1;
        assertEquals(24 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        final int[] frame = menu.getFrame();
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 340);
        tap(Key.ESCAPE);
        assertTrue(menu.isMain());
        assertTrue(menu.getFrame()[3] >= menu.getMainBounds()[1]);
        assertTrue(menu.getFrame()[1] <= menu.getMainBounds()[0]);
        assertEquals(Options.OPTIONS, menu.getSelected());
    }

    /**
     * A message of a flight appears as it falls into its place, bounces once, and the prompt under it blinks.
     */
    @Test
    void testMessage()
    {
        final Hud hud = new Hud(game);
        final Stage stage = play();
        hud.start();
        hud.update(stage, true, 0.0);
        assertEquals(0.0, hud.getMessageOpacity());
        final double from = hud.getMessageTop();
        hud.update(stage, true, 0.45);
        assertEquals(1.0, hud.getMessageOpacity(), 1.0e-9);
        final double place = hud.getMessageTop();
        assertTrue(from < place);
        hud.update(stage, true, 0.35);
        assertTrue(hud.getPromptOpacity() < 1.0);
        assertEquals(place, hud.getMessageTop(), 1.0e-9);
        hud.update(stage, true, 0.4);
        assertTrue(hud.getMessageTop() < place);
        hud.update(stage, true, 5.0);
        assertEquals(place, hud.getMessageTop(), 1.0e-9);
    }

    /**
     * The score shown counts up to the one of the flight, and the message falls into its place.
     */
    @Test
    void testCount()
    {
        final Stage stage = play();
        final Hud hud = new Hud(game);
        hud.start();
        hud.update(stage, false, 1.0);
        assertEquals(0, hud.getShownScore());
        for (int i = 0; i < SECOND && stage.getScore() == 0; i++)
        {
            stage.getSky().addSpark(moth(stage).getX(), moth(stage).getY());
            frames(1);
        }
        final int score = stage.getScore();
        assertTrue(score > 0);
        hud.update(stage, false, 0.05);
        assertTrue(hud.getShownScore() > 0);
        assertTrue(hud.getShownScore() < score);
        hud.update(stage, true, 1.0);
        assertEquals(score, hud.getShownScore());
        hud.start();
        assertEquals(0, hud.getShownScore());
    }

    /**
     * Counts the commands of the best score in the last frame: its text is gold, of the small scale, at the bottom.
     *
     * @return The number of glyphs drawn for the best score.
     */
    private int bestDrawn()
    {
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Layers.TEXT
                && command.getTint() == Palette.GOLD
                && command.getY() >= BEST_Y
                && command.getScaleY() < 2.0F)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Shows a language.
     *
     * @param language The language.
     */
    private void speak(Language language)
    {
        game.getStrings().setLanguage(language);
        frames(2);
    }

    /**
     * Returns the middle of the texts of a color drawn above a line in the last frame.
     *
     * @param color The color.
     * @param bottom The line, in pixels.
     * @return The middle of the first and the last glyphs, in pixels.
     */
    private double middle(int color, int bottom)
    {
        double left = Game.WIDTH;
        double right = 0.0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Layers.TEXT && command.getTint() == color && command.getY() < bottom)
            {
                left = Math.min(left, command.getX());
                right = Math.max(right, command.getX());
            }
        }
        assertTrue(left <= right, "No text of this color");
        return (left + right) / 2.0;
    }

    /**
     * In Arabic and in Hebrew the menu is mirrored, frame and moth included; in Hindi, drawn with the same font, and in
     * English it is not.
     */
    @Test
    void testMirroredMenu()
    {
        final MenuScene menu = menu();
        final int[] frame = menu.getFrame();
        final float moth = drawnMoth();
        assertTrue(moth < frame[0]);

        for (final Language language : List.of(Language.ARABIC, Language.HEBREW))
        {
            speak(language);

            assertEquals(Game.WIDTH - frame[2], menu.getFrame()[0]);
            assertEquals(Game.WIDTH - frame[0], menu.getFrame()[2]);
            assertEquals(Game.WIDTH - moth, drawnMoth());
        }
        for (final Language language : List.of(Language.HINDI, Language.HEBREW, Language.ENGLISH))
        {
            speak(language);

            assertEquals(language == Language.HEBREW, menu.getFrame()[0] != frame[0]);
            assertEquals(language == Language.HEBREW, drawnMoth() != moth);
        }
    }

    /**
     * In a mirrored menu the left direction goes to the next value, and the mouse still finds the rows.
     */
    @Test
    void testMirroredInput()
    {
        speak(Language.HEBREW);
        tap(Key.UP);
        assertEquals(Options.SHIELDS, menu().getSelected());

        tap(Key.LEFT);
        assertEquals(Tuning.DEFAULT_SHIELDS + 1, game.getSettings().getShields());
        tap(Key.RIGHT);
        assertEquals(Tuning.DEFAULT_SHIELDS, game.getSettings().getShields());

        tap(Key.DOWN);
        game.getInput().setPointer(0, menu().getFrame()[0] + 40.0, SHIELDS_ROW_Y, true);
        frames(2);
        assertEquals(Options.SHIELDS, menu().getSelected());
        tap(PointerButton.LEFT);
        assertEquals(Tuning.DEFAULT_SHIELDS + 1, game.getSettings().getShields());
    }

    /**
     * The right direction goes through every language and back to the first one, those read from right to left
     * included, the left direction through them in the other order, and an activation goes to the next one.
     */
    @Test
    void testLanguages()
    {
        final MenuScene menu = menu();
        tap(Key.DOWN);
        tap(Key.ENTER);
        tap(Key.UP, 2);
        assertEquals(Options.LANGUAGE, menu.getSelected());
        final List<Language> languages = game.getStrings().getLanguages();
        final int count = languages.size();
        final int first = languages.indexOf(game.getStrings().getLanguage());

        for (int i = 1; i <= count; i++)
        {
            tap(Key.RIGHT);
            assertEquals(languages.get((first + i) % count), game.getStrings().getLanguage());
        }
        for (int i = count - 1; i >= 0; i--)
        {
            tap(Key.LEFT);
            assertEquals(languages.get((first + i) % count), game.getStrings().getLanguage());
        }
        speak(Language.ARABIC);
        tap(Key.ENTER);
        assertEquals(Language.HEBREW, game.getStrings().getLanguage());
    }

    /**
     * In a flight, the shields and the weapon on one side and the score on the other exchange their sides in Hebrew.
     */
    @Test
    void testMirroredDisplay()
    {
        play();
        final int bottom = Game.HEIGHT / 4;
        final double center = Game.WIDTH / 2.0;
        assertTrue(middle(Palette.LILAC, bottom) < center);
        assertTrue(middle(Palette.WHITE, bottom) > center);

        speak(Language.HEBREW);

        assertTrue(middle(Palette.LILAC, bottom) > center);
        assertTrue(middle(Palette.WHITE, bottom) < center);
    }

    /**
     * The best score is shown under the main page and hidden on the options page, where its line would overlap the
     * last rows; it comes back with the main page.
     */
    @Test
    void testBestOnMainPageOnly()
    {
        final MenuScene menu = menu();
        assertTrue(menu.isBestShown());
        assertTrue(bestDrawn() > 0);

        tap(Key.DOWN);
        tap(Key.ENTER);
        assertFalse(menu.isMain());

        assertFalse(menu.isBestShown());
        assertEquals(0, bestDrawn());
        assertTrue(menu.getBounds(menu.size() - 1)[1] > BEST_Y, "The last row reaches the line of the best score");

        tap(Key.ESCAPE);

        assertTrue(menu.isBestShown());
        assertTrue(bestDrawn() > 0);
    }

    /**
     * The options change the shields, the CRT and the volumes, each shown as its value; play has no value to change.
     */
    @Test
    void testOptions()
    {
        final MenuScene menu = menu();
        final int played = audio.getPlayed().size();
        tap(Key.RIGHT);
        assertEquals(played, audio.getPlayed().size());
        assertEquals("", Options.PLAY.getValue(game));
        assertEquals("PLAY", Options.PLAY.getLabel(game));

        tap(Key.UP);
        tap(Key.RIGHT, 2);
        assertEquals(Tuning.MAX_SHIELDS, game.getSettings().getShields());
        assertEquals("5", Options.SHIELDS.getValue(game));
        tap(Key.ENTER);
        assertEquals(1, game.getSettings().getShields());
        tap(Key.LEFT);
        assertEquals(Tuning.MAX_SHIELDS, game.getSettings().getShields());

        tap(Key.DOWN, 2);
        assertEquals(Options.OPTIONS, menu.getSelected());
        tap(Key.ENTER);
        assertFalse(menu.isMain());
        assertEquals(Options.DISPLAY, menu.getSelected());
        tap(Key.DOWN, 2);
        assertEquals(Options.CRT, menu.getSelected());
        assertEquals("OFF", Options.CRT.getValue(game));
        tap(Key.RIGHT);
        assertTrue(game.getDisplay().isCrtOn());
        assertEquals("ON", Options.CRT.getValue(game));

        tap(Key.DOWN);
        tap(Key.LEFT);
        assertEquals(5, game.getSettings().getMusic());
        assertEquals("5", Options.MUSIC.getValue(game));
        tap(Key.DOWN);
        tap(Key.RIGHT, 3);
        assertEquals(0, game.getSettings().getEffects());
        assertEquals("0", Options.EFFECTS.getValue(game));
    }

    /**
     * The display option switches to full screen in the display mode of the monitor; in a full window the resolution
     * does not apply and is skipped.
     */
    @Test
    void testDisplay()
    {
        final MenuScene menu = menu();
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertEquals(Options.DISPLAY, menu.getSelected());
        assertEquals(game.getDisplay().getScreenLabel(game.getStrings()), Options.DISPLAY.getValue(game));
        assertEquals(game.getDisplay().getResolutionLabel(game.getStrings()), Options.RESOLUTION.getValue(game));

        tap(Key.RIGHT);
        assertFalse(Options.RESOLUTION.isActive(game));
        tap(Key.DOWN);
        assertEquals(Options.CRT, menu.getSelected());

        tap(Key.UP);
        tap(Key.RIGHT);
        assertEquals(ScreenMode.FULL_SCREEN, platform.getEffectiveResult().effective().screenMode());
        tap(Key.DOWN);
        assertEquals(Options.RESOLUTION, menu.getSelected());
        tap(Key.RIGHT);
        assertTrue(Options.RESOLUTION.isActive(game));
    }

    /**
     * The mouse chooses the option under the pointer and a click activates it.
     */
    @Test
    void testMouse()
    {
        final InputState input = game.getInput();
        input.setPointer(0, Game.WIDTH / 2.0, SHIELDS_ROW_Y, true);
        frames(2);
        assertEquals(Options.SHIELDS, menu().getSelected());

        tap(PointerButton.LEFT);

        assertEquals(Tuning.DEFAULT_SHIELDS + 1, game.getSettings().getShields());
    }

    /**
     * Without CRT on the platform, the menu lists no CRT option.
     */
    @Test
    void testNoCrt()
    {
        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game plain = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        plain.start();
        other.iterate();
        final MenuScene menu = assertInstanceOf(MenuScene.class, plain.getScenes().getActive());

        assertEquals(4, menu.size());
        assertFalse(Options.CRT.isAvailable(plain));
        assertTrue(Options.DISPLAY.isAvailable(plain));
        plain.close();
    }

    /**
     * A flight starts with the shields of the settings; the arrows move the moth and the space bar fires, with its
     * sound.
     */
    @Test
    void testPlay()
    {
        final Stage stage = play();
        assertEquals(Tuning.DEFAULT_SHIELDS, stage.getShields());
        final double x = moth(stage).getX();
        final double y = moth(stage).getY();
        final int played = audio.getPlayed().size();

        game.getInput().press(Key.RIGHT);
        game.getInput().press(Key.UP);
        game.getInput().press(Key.SPACE);
        frames(SECOND / 2);

        assertTrue(moth(stage).getX() > x + 3.0);
        assertTrue(moth(stage).getY() > y + 3.0);
        assertTrue(stage.getSky().getShotQuery().getCount() > 0);
        assertTrue(audio.getPlayed().size() > played);
    }

    /**
     * Taking a weapon pickup in a flight switches the weapon shot and the icon of the display, and the pickup is drawn
     * with the icon of its weapon while it drifts.
     */
    @Test
    void testWeapon()
    {
        final Stage stage = play();
        final int icon = Cells.getIcon(Weapon.BOLT);
        assertTrue(drawnIcon(icon));
        stage.getSky().addPickup(Tuning.WIDTH - 4.0, Tuning.HEIGHT - 1.5, Weapon.SPREAD);
        frames(2);
        assertTrue(drawnIcon(Cells.getIcon(Weapon.SPREAD)), "The pickup is drawn with its icon");
        assertEquals(Weapon.BOLT, stage.getWeapon());

        stage.getSky().addPickup(moth(stage).getX(), moth(stage).getY(), Weapon.SPREAD);
        frames(3);

        assertEquals(Weapon.SPREAD, stage.getWeapon());
        assertTrue(drawnIcon(Cells.getIcon(Weapon.SPREAD)));
        game.getInput().press(Key.SPACE);
        frames(2);
        game.getInput().release(Key.SPACE);
        int bullets = 0;
        final Sky sky = stage.getSky();
        for (int i = 0; i < sky.getShotQuery().getCount(); i++)
        {
            bullets += sky.getLayer(sky.getShotQuery().getId(i)) == Sky.BOLT_LAYER ? 1 : 0;
        }
        assertEquals(Weapon.SPREAD.getCount(stage.getPower()), bullets);
    }

    /**
     * Tells whether the last frame drew a cell of the effects sheet, such as the icon of a weapon in the display or on
     * a pickup.
     *
     * @param cell The cell of the icon in the effects sheet.
     * @return {@code true} if a command shows that cell.
     */
    private boolean drawnIcon(int cell)
    {
        boolean found = false;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            found |= command.getSourceX() == cell % 8 * 32 && command.getSourceY() == cell / 8 * 32;
        }
        return found;
    }

    /**
     * A bolt hitting a foe throws additive sparks at its place, drawn on their layer and gone a moment later.
     */
    @Test
    void testSparks()
    {
        final Stage stage = play();
        final ParticleEmitter sparks = game.getParticles().getSparks();
        assertEquals(0, sparks.getCount());
        stage.getSky().addFoe(Kind.ROCK, moth(stage).getX() + 4.0, moth(stage).getY(), 0.0, 0.0);

        game.getInput().press(Key.SPACE);
        boolean drawn = false;
        for (int i = 0; i < SECOND && !drawn; i++)
        {
            frames(1);
            for (final RecordedCommand command : renderer.getLastFrame())
            {
                drawn |= command.getLayer() == Layers.HITS && command.getBlend() == BlendMode.ADDITIVE;
            }
        }
        game.getInput().release(Key.SPACE);

        assertTrue(drawn);
        assertTrue(sparks.getCount() > 0);
        stage.getSky().addFoe(Kind.ROCK, 100.0, 5.0, 0.0, 0.0);
        frames(SECOND * 2);
        assertEquals(0, sparks.getCount());
    }

    /**
     * The engine of the moth leaves additive motes behind it while it flies, drawn under the moth.
     */
    @Test
    void testTrail()
    {
        play();
        final ParticleEmitter trail = game.getParticles().getTrail();
        boolean drawn = false;
        for (int i = 0; i < SECOND && !drawn; i++)
        {
            frames(1);
            for (final RecordedCommand command : renderer.getLastFrame())
            {
                drawn |= command.getLayer() == Layers.FOES && command.getBlend() == BlendMode.ADDITIVE;
            }
        }

        assertTrue(drawn);
        assertTrue(trail.getCount() > 0);
        assertTrue(trail.getCount() <= trail.getCapacity());
    }

    /**
     * A foe shot down bursts into shards thrown at its place, drawn with the explosions and gone a moment later.
     */
    @Test
    void testDebris()
    {
        final Stage stage = play();
        final ParticleEffect debris = game.getParticles().getBurst(1);
        assertEquals(0, debris.getCount());
        stage.getSky().addFoe(Kind.ROCK, moth(stage).getX() + 4.0, moth(stage).getY(), 0.0, 0.0);

        game.getInput().press(Key.SPACE);
        boolean drawn = false;
        for (int i = 0; i < SECOND * 8 && !drawn; i++)
        {
            frames(1);
            if (debris.getCount() > 0)
            {
                for (final RecordedCommand command : renderer.getLastFrame())
                {
                    drawn |= command.getLayer() == Layers.BURSTS && command.getBlend() == BlendMode.NORMAL;
                }
            }
        }
        game.getInput().release(Key.SPACE);

        assertTrue(drawn);
        frames(SECOND * 3);
        assertEquals(0, debris.getCount());
        assertEquals(0, debris.getPlaying());
    }

    /**
     * The moth follows the moves of the pointer at all times, without a button held, and fires only on the button.
     */
    @Test
    void testDrag()
    {
        final Stage stage = play();
        final InputState input = game.getInput();
        final double x = moth(stage).getX();
        final double y = moth(stage).getY();
        input.setPointer(0, 300.0, 200.0, true);
        frames(2);
        input.setPointer(0, 332.0, 168.0, true);
        frames(2);
        input.setPointer(0, 364.0, 136.0, true);
        frames(8);

        assertEquals(x + 2.0, moth(stage).getX(), 1.0e-9);
        assertEquals(y + 2.0, moth(stage).getY(), 1.0e-9);
        assertEquals(0, stage.getSky().getShotQuery().getCount());

        input.press(PointerButton.LEFT);
        frames(4);
        assertTrue(stage.getSky().getShotQuery().getCount() > 0);
        input.release(PointerButton.LEFT);
    }

    /**
     * A drag of the pointer made while the flight is paused is not followed once it resumes.
     */
    @Test
    void testDragWhilePaused()
    {
        final Stage stage = play();
        final InputState input = game.getInput();
        input.setPointer(0, 300.0, 200.0, true);
        frames(2);
        tap(Key.P);
        assertTrue(scene().isPaused());
        final double x = moth(stage).getX();

        input.setPointer(0, 500.0, 200.0, true);
        frames(2);
        tap(Key.P);
        frames(4);

        assertFalse(scene().isPaused());
        assertEquals(x, moth(stage).getX(), 1.0e-9);
    }

    /**
     * A gamepad plugged in drives the menu, moves the moth with its stick, fires and pauses.
     */
    @Test
    void testGamepad()
    {
        pad.connect();
        frames(1);
        pad.tap(GamepadButton.DPAD_DOWN);
        frames(2);
        assertEquals(Options.OPTIONS, menu().getSelected());
        pad.tap(GamepadButton.DPAD_UP);
        frames(2);
        pad.tap(GamepadButton.A);
        frames(2);
        final Stage stage = scene().getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        final double x = moth(stage).getX();
        final double y = moth(stage).getY();

        pad.axis(GamepadAxis.LEFT_X, 0.5);
        pad.axis(GamepadAxis.LEFT_Y, 1.0);
        pad.press(GamepadButton.A);
        frames(SECOND / 2);

        assertTrue(moth(stage).getX() > x + 1.0);
        assertTrue(moth(stage).getX() < x + 3.0);
        assertTrue(moth(stage).getY() < y - 3.0);
        assertTrue(stage.getSky().getShotQuery().getCount() > 0);

        pad.tap(GamepadButton.START);
        frames(2);
        assertTrue(scene().isPaused());
        pad.tap(GamepadButton.B);
        frames(2);
        assertEquals(Options.PLAY, menu().getSelected());
    }

    /**
     * {@code P} pauses and resumes; a paused flight is drawn where it stopped, whatever the time between two frames;
     * {@code ESCAPE} goes back to the menu.
     */
    @Test
    void testPause()
    {
        final Stage stage = play();
        game.getInput().press(Key.RIGHT);
        tap(Key.P);
        assertTrue(scene().isPaused());
        final double x = moth(stage).getX();
        frames(SECOND);
        assertEquals(x, moth(stage).getX());
        final float drawn = drawnMoth();
        assertEquals(x * Game.WIDTH / Tuning.WIDTH, drawn, 0.01);
        now[0] += FRAME / 2;
        platform.iterate();
        assertEquals(drawn, drawnMoth());

        tap(Key.P);
        frames(2);
        assertFalse(scene().isPaused());
        assertTrue(moth(stage).getX() > x);

        tap(Key.ESCAPE);
        assertEquals(Options.PLAY, menu().getSelected());
    }

    /**
     * A foe hit by a bolt flashes: it is drawn as a white silhouette for a moment.
     */
    @Test
    void testFlash()
    {
        final Stage stage = play();
        stage.getSky().addFoe(Kind.ROCK, moth(stage).getX() + 4.0, moth(stage).getY(), 0.0, 0.0);
        game.getInput().press(Key.SPACE);
        boolean flashed = false;
        for (int i = 0; i < SECOND && !flashed; i++)
        {
            frames(1);
            flashed = !DrawnShaders.of(renderer.getLastFrame(), GameShader.FLASH).isEmpty();
        }
        game.getInput().release(Key.SPACE);

        assertTrue(flashed);
    }

    /**
     * A shield lost shakes the camera, flashes the screen, slows the time of the game down for a moment, and puts a
     * light around the moth.
     */
    @Test
    void testHurt()
    {
        final Stage stage = play();
        final PlayScene scene = scene();
        assertEquals(0, DrawnShaders.of(renderer.getLastFrame(), GameShader.OUTLINE).size());
        stage.getSky().addFoe(Kind.PEBBLE, moth(stage).getX(), moth(stage).getY(), 0.0, 0.0);
        frames(2);

        assertEquals(1, DrawnShaders.of(renderer.getLastFrame(), GameShader.OUTLINE).size());
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertTrue(scene.getCamera().getShake().isRunning());
        assertTrue(game.getAssets().getFlash().isActive());
        assertTrue(scene.isSlow());
        assertEquals(PlayScene.KNOCK, Math.abs(scene.getCamera().getRotation().getValue()), 0.6);
        assertTrue(scene.getCamera().getRotation().isRunning());
        final double safe = stage.getSafe();

        frames(12);
        assertTrue(scene.isSlow());
        assertTrue(safe - stage.getSafe() < 0.1);

        frames((int) (PlayScene.HURT_SLOW_TIME * SECOND));
        assertFalse(scene.isSlow());
        final double normal = stage.getSafe();
        frames(12);
        assertTrue(Math.abs(scene.getCamera().getRotation().getValue()) < PlayScene.KNOCK / 2.0);
        assertEquals(0.2, normal - stage.getSafe(), 0.02);
    }

    /**
     * The last shield lost zooms the camera on the moth in a slow motion; once the end was shown, {@code ENTER} goes
     * back to the menu, which shows the best score.
     */
    @Test
    void testLost()
    {
        game.getSettings().changeShields(-2);
        final Stage stage = play();
        final PlayScene scene = scene();
        final Transformable moth = moth(stage);
        stage.getSky().addSpark(moth.getX(), moth.getY());
        frames(2);
        stage.getSky().addSpark(moth.getX(), moth.getY());
        frames(2);
        stage.getSky().addSpark(moth.getX(), moth.getY());
        frames(2);
        assertEquals(Tuning.SPARK_POINTS, stage.getScore());
        stage.getSky().addFoe(Kind.PEBBLE, moth.getX(), moth.getY(), 0.0, 0.0);
        frames(2);

        assertEquals(Phase.LOST, stage.getPhase());
        assertTrue(scene.getCamera().getZoom().isRunning());
        assertEquals(PlayScene.OVER_TURN, scene.getCamera().getRotation().getTarget());
        assertEquals(PlayScene.OVER_ZOOM, scene.getCamera().getZoom().getTarget());
        assertTrue(scene.isSlow());
        tap(Key.ENTER);
        assertEquals(scene, game.getScenes().getActive());

        frames(4 * SECOND);
        assertTrue(stage.isOver());
        assertFalse(scene.isSlow());
        assertEquals(PlayScene.OVER_ZOOM, scene.getCamera().getZoom().getValue(), 1.0e-9);
        assertEquals(PlayScene.OVER_TURN, scene.getCamera().getRotation().getValue(), 1.0e-9);
        tap(Key.ENTER);

        menu();
        assertEquals(Tuning.SPARK_POINTS, game.getBest());

        tap(Key.ENTER);
        assertEquals(1.0, scene.getCamera().getZoom().getValue());
        assertEquals(0.0, scene.getCamera().getRotation().getValue());
        assertEquals(Tuning.WIDTH / 2.0, scene.getCamera().getX());
        assertEquals(0, stage.getScore());
    }

    /**
     * Leaving a flight during its slow motion gives the game its speed back.
     */
    @Test
    void testLeftWhileSlow()
    {
        final Stage stage = play();
        stage.getSky().addFoe(Kind.PEBBLE, moth(stage).getX(), moth(stage).getY(), 0.0, 0.0);
        frames(2);
        final PlayScene scene = scene();
        assertTrue(scene.isSlow());

        tap(Key.ESCAPE);
        frames(3);

        menu();
        assertFalse(scene.isSlow());
    }

    /**
     * Once the waves are over and the sky empty, the nebula is crossed; after a moment a click goes back to the
     * menu, and the score is the best one.
     */
    @Test
    void testCrossed()
    {
        tap(Key.ENTER);
        final Stage stage = scene().getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        stage.setTime(Tuning.FLIGHT_TIME);
        frames(2);
        assertEquals(Phase.CROSSED, stage.getPhase());

        frames((int) (Tuning.END_TIME * SECOND) + 2);
        tap(PointerButton.LEFT);

        menu();
        assertEquals(Tuning.DEFAULT_SHIELDS * Tuning.SHIELD_POINTS, game.getBest());
    }

    /**
     * The application going to the background pauses the output of the audio backend, coming back resumes it
     * (ADR-0147, ADR-0153); each frame is measured.
     */
    @Test
    void testAudioPausedAndFrameTimes()
    {
        platform.post(PlatformEvent.Kind.BACKGROUND);
        frames(1);
        assertTrue(audio.isOutputPaused());
        platform.post(PlatformEvent.Kind.FOREGROUND);
        frames(1);
        assertFalse(audio.isOutputPaused());
        final long count = game.getFrameTimes().getCount();

        frames(3);

        assertEquals(count + 3, game.getFrameTimes().getCount());
    }

    /**
     * The game runs on another thread than the one that loaded it, as the desktop loop does: it is created here, then
     * started and run by the other thread, which owns the screen of its menu; a flight with its waves, the moth weaving
     * and firing.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRuntimeThread() throws InterruptedException
    {
        game.close();
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform = platform(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread runtime = new Thread(() ->
        {
            game.start();
            frames(2);
            tap(Key.ENTER);
            game.getInput().press(Key.SPACE);
            for (int i = 0; i < 12; i++)
            {
                game.getInput().press(i % 2 == 0 ? Key.UP : Key.DOWN);
                frames(SECOND);
                game.getInput().release(i % 2 == 0 ? Key.UP : Key.DOWN);
            }
            tap(Key.ESCAPE);
            tap(Key.ENTER);
            frames(SECOND);
        });
        runtime.setUncaughtExceptionHandler((thread, exception) -> failure.set(exception));
        runtime.start();
        runtime.join();

        assertNull(failure.get());
    }

    /**
     * Running a game on the headless platform starts it and releases it at once.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Game second = Game.create(GameContexts.create(platform(backend), backend, () -> now[0], new Log()));
        final int texture = second.getAssets().getWhite().getTexture();
        final int wasp = second.getAssets().getWasp().getTexture();

        second.run();

        assertNull(second.getScenes().getActive());
        assertFalse(backend.isAlive(texture));
        assertFalse(backend.isAlive(wasp));
    }

    /**
     * {@code QUIT} stops the loop, as {@code ESCAPE} in the menu; closing the game releases its textures.
     */
    @Test
    void testQuit()
    {
        final int texture = game.getAssets().getWhite().getTexture();
        tap(Key.DOWN, 2);
        assertEquals(Options.QUIT, menu().getSelected());
        game.getInput().press(Key.ENTER);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);

        game.close();
        game = null;
        assertFalse(renderer.isAlive(texture));

        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game second = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        second.start();
        other.iterate();
        second.getInput().press(Key.ESCAPE);
        now[0] += FRAME;
        other.iterate();
        assertThrows(IllegalStateException.class, other::iterate);
        second.close();
    }
}
