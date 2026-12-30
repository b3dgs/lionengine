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
package com.b3dgs.lionengine.showcase;

import java.util.List;

/**
 * The options every game offers the same way, with the texts of the common strings: the display, the language, the
 * CRT and its page, and the way back (ADR-0138, ADR-0204, ADR-0225).
 *
 * @since 11.0.0
 */
public final class StandardOptions
{
    /** Key of the text of the label of the way back. */
    private static final String BACK = "option.back";
    /** Key of the text of the label of the screen mode. */
    private static final String DISPLAY = "option.display";
    /** Key of the text of the label of the resolution. */
    private static final String RESOLUTION = "option.resolution";
    /** Key of the text of the label of the language. */
    private static final String LANGUAGE = "option.language";
    /** Key of the text of the label of the CRT. */
    private static final String CRT = "option.crt";
    /** Key of the text of the label of the CRT on its page. */
    private static final String ENABLED = "option.enabled";
    /** Keys of the texts of the labels of the parameters of the CRT, by parameter. */
    private static final List<String> PARAMETERS = List.of("option.scanlines",
                                                           "option.mask",
                                                           "option.curvature",
                                                           "option.vignette");

    /**
     * Creates the option that goes back to the previous page, one empty row under the other options.
     *
     * @param <G> The type of the game.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> back()
    {
        return MenuOption.back(BACK);
    }

    /**
     * Creates the option of the screen mode: a window, a full window or the full screen.
     *
     * @param <G> The type of the game.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> display()
    {
        return MenuOption.value(DISPLAY,
                                game -> game.getDisplay().getScreenLabel(game.getStrings()),
                                (game, step) -> game.getDisplay().cycleScreen(step));
    }

    /**
     * Creates the option of the size of the window, or of the display mode in full screen; it applies where the
     * platform has one to choose.
     *
     * @param <G> The type of the game.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> resolution()
    {
        final MenuOption<G> resolution = MenuOption.value(RESOLUTION,
                                                          game -> game.getDisplay()
                                                                      .getResolutionLabel(game.getStrings()),
                                                          (game, step) -> game.getDisplay().cycleResolution(step));
        return resolution.appliesWhen(game -> game.getDisplay().hasResolution());
    }

    /**
     * Creates the option of the language of the texts, shown by its own name.
     *
     * @param <G> The type of the game.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> language()
    {
        return MenuOption.value(LANGUAGE,
                                game -> game.getStrings().getLanguage().getLabel(),
                                (game, step) -> game.getStrings().cycle(step));
    }

    /**
     * Tells whether an option is the one of the language.
     *
     * @param option The option.
     * @return {@code true} for an option of {@link #language()}.
     */
    static boolean isLanguage(MenuOption<?> option)
    {
        return LANGUAGE.equals(option.label());
    }

    /**
     * Creates the option that opens the page of the CRT, offered where the platform has the CRT.
     *
     * @param <G> The type of the game.
     * @param page The rank of the page of the CRT.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> crt(int page)
    {
        final MenuOption<G> crt = MenuOption.page(CRT, page);
        return crt.offeredWhen(game -> game.getDisplay().hasCrt());
    }

    /**
     * Creates the option of the CRT that shows whether it is on: the left and right directions turn it on and off,
     * and activating the option opens its page; offered where the platform has the CRT.
     *
     * @param <G> The type of the game.
     * @param page The rank of the page of the CRT.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> crtSwitch(int page)
    {
        final MenuOption<G> crt = enabled(CRT);
        return crt.opening(page).offeredWhen(game -> game.getDisplay().hasCrt());
    }

    /**
     * Creates the option that turns the CRT on and off, for a menu without a page of the CRT; offered where the
     * platform has the CRT.
     *
     * @param <G> The type of the game.
     * @return The option.
     */
    public static <G extends ShowcaseGame> MenuOption<G> crtToggle()
    {
        final MenuOption<G> crt = enabled(CRT);
        return crt.offeredWhen(game -> game.getDisplay().hasCrt());
    }

    /**
     * Creates the page of the CRT: on or off, then its parameters, which apply while it is on, then the way back.
     *
     * @param <G> The type of the game.
     * @param back The way back.
     * @return The options of the page, in their order on screen.
     */
    public static <G extends ShowcaseGame> List<MenuOption<G>> crtPage(MenuOption<G> back)
    {
        return List.of(enabled(ENABLED),
                       parameter(DisplayOptions.CRT_SCANLINE),
                       parameter(DisplayOptions.CRT_MASK),
                       parameter(DisplayOptions.CRT_CURVATURE),
                       parameter(DisplayOptions.CRT_VIGNETTE),
                       back);
    }

    /**
     * Creates the option that turns the CRT on and off.
     *
     * @param <G> The type of the game.
     * @param label The key of the text of the label shown.
     * @return The option.
     */
    private static <G extends ShowcaseGame> MenuOption<G> enabled(String label)
    {
        return MenuOption.value(label,
                                game -> game.getDisplay().getCrtLabel(game.getStrings()),
                                (game, step) -> game.getDisplay().toggleCrt());
    }

    /**
     * Creates the option of a parameter of the CRT, which applies while the CRT is on.
     *
     * @param <G> The type of the game.
     * @param parameter The parameter, a {@code CRT_} constant of {@link DisplayOptions}.
     * @return The option.
     */
    private static <G extends ShowcaseGame> MenuOption<G> parameter(int parameter)
    {
        final MenuOption<G> option = MenuOption.value(PARAMETERS.get(parameter),
                                                      game -> game.getDisplay().getCrtParameterLabel(parameter),
                                                      (game, step) -> game.getDisplay()
                                                                          .cycleCrtParameter(parameter, step));
        return option.appliesWhen(game -> game.getDisplay().isCrtOn());
    }

    /**
     * Private constructor.
     */
    private StandardOptions()
    {
        throw new UnsupportedOperationException();
    }
}
