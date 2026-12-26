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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.StandardOptions;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.ArmorSlot;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.input.PadButtons;
import com.b3dgs.lionengine.showcase.fell.app.input.PlayerKeys;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Settings;

/**
 * The pages of the menu and their options, in their order on screen.
 */
final class MenuPages
{
    /** Main page: what changes the play, then play, the options and quit. */
    static final int MAIN = 0;
    /** Options page. */
    static final int OPTIONS = MAIN + 1;
    /** Page that arms the crimson soldier. */
    static final int ARM_LEFT = OPTIONS + 1;
    /** Page that arms the azure soldier. */
    static final int ARM_RIGHT = ARM_LEFT + 1;
    /** Page of what the crimson player plays with, and of its keys. */
    static final int KEYS_LEFT = ARM_RIGHT + 1;
    /** Page of what the azure player plays with, and of its keys. */
    static final int KEYS_RIGHT = KEYS_LEFT + 1;
    /** Page of the CRT. */
    static final int CRT = KEYS_RIGHT + 1;
    /** Page that teaches the special attacks and the counterattack. */
    static final int MOVES = CRT + 1;
    /** Page of the buttons of the crimson player on a gamepad. */
    static final int PAD_LEFT = MOVES + 1;
    /** Page of the buttons of the azure player on a gamepad. */
    static final int PAD_RIGHT = PAD_LEFT + 1;

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    static final int PLAY_ROW = 6;

    /** The labels of the keys of a player, by key ({@link PlayerKeys}). */
    private static final String[] KEYS =
    {
        "option.walk_left",
        "option.walk_right",
        "option.aim_high",
        "option.aim_low",
        "option.attack",
        "option.block",
        "option.jump"
    };

    /**
     * Lists the options of each page, in their order on screen.
     *
     * @return The options, by page.
     */
    static List<List<MenuOption<Game>>> create()
    {
        return List.of(createMain(),
                       createOptions(),
                       createArms(Side.LEFT),
                       createArms(Side.RIGHT),
                       createKeys(Side.LEFT),
                       createKeys(Side.RIGHT),
                       StandardOptions.crtPage(StandardOptions.back()),
                       createMoves(),
                       createButtons(Side.LEFT),
                       createButtons(Side.RIGHT));
    }

    /**
     * Lists the options of the main page.
     *
     * @return The options.
     */
    private static List<MenuOption<Game>> createMain()
    {
        final MenuOption<Game> difficulty = MenuOption.value("option.difficulty",
                                                             g -> g.getStrings()
                                                                   .getChoice(g.getSettings().getDifficulty()),
                                                             (g, step) -> g.getSettings().cycleDifficulty(step));
        final MenuOption<Game> play = MenuOption.action("option.play", Game::showMatch);
        return List.of(MenuOption.value("option.mode",
                                        g -> g.getStrings().getChoice(g.getSettings().getMode()),
                                        (g, step) -> g.getSettings().cycleMode(step)),
                       difficulty.appliesWhen(g -> g.getSettings().getMode() != Mode.TWO_PLAYERS),
                       MenuOption.value("option.rounds",
                                        g -> Settings.getLabel(g.getSettings().getRounds()),
                                        (g, step) -> g.getSettings().cycleRounds(step)),
                       MenuOption.value("option.weather",
                                        g -> g.getStrings().getChoice(g.getSettings().getWeather()),
                                        (g, step) ->
                                        {
                                            g.getSettings().cycleWeather(step);
                                            g.getAttract().applyWeather();
                                        }),
                       createSoldier("option.soldier.left", Side.LEFT, ARM_LEFT),
                       createSoldier("option.soldier.right", Side.RIGHT, ARM_RIGHT),
                       play.withGap(),
                       MenuOption.page("option.moves", MOVES),
                       MenuOption.page("option.options", OPTIONS),
                       MenuOption.action("option.quit", Game::quit));
    }

    /**
     * Creates the option that opens the page that arms a soldier, its weapon shown.
     *
     * @param label The key of the text of its label.
     * @param side The side of the soldier.
     * @param page The rank of the page.
     * @return The option.
     */
    private static MenuOption<Game> createSoldier(String label, Side side, int page)
    {
        final MenuOption<Game> soldier = MenuOption.text(label,
                                                         g -> g.getStrings()
                                                               .getChoice(g.getSettings().getLoadout(side).weapon()),
                                                         Game::saveSettings);
        return soldier.opening(page);
    }

    /**
     * Lists the options of the options page.
     *
     * @return The options.
     */
    private static List<MenuOption<Game>> createOptions()
    {
        return List.of(StandardOptions.display(),
                       StandardOptions.resolution(),
                       StandardOptions.crtSwitch(CRT),
                       MenuOption.value("option.music",
                                        g -> Settings.getLabel(g.getSettings().getMusic()),
                                        (g, step) ->
                                        {
                                            g.getSettings().changeMusic(step);
                                            g.applyVolumes();
                                        }),
                       MenuOption.value("option.effects",
                                        g -> Settings.getLabel(g.getSettings().getEffects()),
                                        (g, step) ->
                                        {
                                            g.getSettings().changeEffects(step);
                                            g.applyVolumes();
                                        }),
                       MenuOption.value("option.gore",
                                        g -> g.getStrings().getChoice(g.getSettings().getGore()),
                                        (g, step) ->
                                        {
                                            g.getSettings().cycleGore(step);
                                            g.applyGore();
                                        }),
                       MenuOption.value("option.rumble",
                                        g -> g.getStrings()
                                              .get(g.getSettings().isRumble() ? "value.on" : "value.off"),
                                        (g, step) ->
                                        {
                                            g.getSettings().toggleRumble();
                                            g.applyRumble();
                                        }),
                       MenuOption.page("option.keys.left", KEYS_LEFT),
                       MenuOption.page("option.keys.right", KEYS_RIGHT),
                       StandardOptions.language(),
                       StandardOptions.back());
    }

    /**
     * Lists the options of the page that arms a soldier; the shield is offered with a one-hand weapon only.
     *
     * @param side The side of the soldier.
     * @return The options.
     */
    private static List<MenuOption<Game>> createArms(Side side)
    {
        final MenuOption<Game> shield = MenuOption.value("option.shield",
                                                         g -> g.getStrings()
                                                               .get(g.getSettings().getLoadout(side).shield()
                                                                       ? "shield.wooden" : "shield.none"),
                                                         (g, step) -> g.getSettings().toggleShield(side));
        return List.of(MenuOption.value("option.weapon",
                                        g -> g.getStrings().getChoice(g.getSettings().getLoadout(side).weapon()),
                                        (g, step) -> g.getSettings().cycleWeapon(side, step)),
                       shield.offeredWhen(g -> !g.getSettings().getLoadout(side).weapon().isTwoHanded()),
                       createArmor("option.helmet", side, ArmorSlot.HELMET),
                       createArmor("option.cuirass", side, ArmorSlot.CUIRASS),
                       createArmor("option.gauntlets", side, ArmorSlot.GAUNTLETS),
                       createArmor("option.greaves", side, ArmorSlot.GREAVES),
                       MenuOption.action("option.random",
                                         g -> g.getSettings().setLoadout(side, Loadout.draw(g.getRandom()))),
                       StandardOptions.back());
    }

    /**
     * Creates the option of a piece of armor, its grade ({@link ArmorGrade}) shown.
     *
     * @param label The key of the text of its label.
     * @param side The side of the soldier.
     * @param slot The piece.
     * @return The option.
     */
    private static MenuOption<Game> createArmor(String label, Side side, ArmorSlot slot)
    {
        return MenuOption.value(label,
                                g -> g.getStrings().getChoice(g.getSettings().getLoadout(side).getArmor(slot)),
                                (g, step) -> g.getSettings().cycleArmor(side, slot, step));
    }

    /**
     * Lists the options of the page of the controls of a player: what it plays with, its keys, then
     * the page of its buttons.
     *
     * @param side The side of the player.
     * @return The options.
     */
    private static List<MenuOption<Game>> createKeys(Side side)
    {
        final List<MenuOption<Game>> options = new ArrayList<>();
        options.add(MenuOption.value("option.device",
                                     g -> g.getStrings().getChoice(g.getSettings().getDevice(side)),
                                     (g, step) ->
                                     {
                                         g.getSettings().cycleDevice(side, step);
                                         g.applyDevices();
                                     }));
        for (int key = 0; key < KEYS.length; key++)
        {
            options.add(MenuOption.key(KEYS[key], g -> g.getSettings().getKeys(), PlayerKeys.getSlot(side, key)));
        }
        options.add(MenuOption.page("option.buttons", side == Side.LEFT ? PAD_LEFT : PAD_RIGHT));
        options.add(StandardOptions.back());
        return options;
    }

    /**
     * Lists the options of the page of the buttons of a player on a gamepad.
     *
     * @param side The side of the player.
     * @return The options.
     */
    private static List<MenuOption<Game>> createButtons(Side side)
    {
        return List.of(MenuOption.key(KEYS[PlayerKeys.ATTACK],
                                      g -> g.getSettings().getButtons(side), PadButtons.ATTACK),
                       MenuOption.key(KEYS[PlayerKeys.BLOCK], g -> g.getSettings().getButtons(side), PadButtons.BLOCK),
                       MenuOption.key(KEYS[PlayerKeys.JUMP], g -> g.getSettings().getButtons(side), PadButtons.JUMP),
                       StandardOptions.back());
    }

    /**
     * Lists the rows of the page of the moves: the zones of each combination and the moment of the counterattack. They
     * are read, not changed; the help line tells what the chosen one does.
     *
     * @return The options.
     */
    private static List<MenuOption<Game>> createMoves()
    {
        final List<MenuOption<Game>> options = new ArrayList<>();
        for (final Combo combo : Combo.values())
        {
            options.add(MenuOption.text("combo." + combo.name().toLowerCase(Locale.ROOT),
                                        g -> g.getMoves().getSequence(combo),
                                        MenuPages::read));
        }
        options.add(MenuOption.text("option.counter", g -> g.getStrings().get("move.after"), MenuPages::read));
        options.add(StandardOptions.back());
        return options;
    }

    /**
     * Does nothing: a row that is only read.
     *
     * @param game The game.
     */
    private static void read(Game game)
    {
        // Nothing to do: the help line already tells what the row is
    }

    /**
     * Private constructor.
     */
    private MenuPages()
    {
        throw new UnsupportedOperationException();
    }
}
