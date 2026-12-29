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
package com.b3dgs.lionengine.ui.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ParameterBuilder;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.ChoiceValues;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Gauge;
import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.ListRows;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.UiFixture;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of {@link PagesDefinition}, {@link PagesLoader}, {@link PagesContent} and {@link Pages}: the widgets a file
 * gives, what the game must give, and each refusal of a file at its place (REQ-UI-010, ADR-0594).
 */
final class PagesDefinitionTest
{
    /** Key of the file. */
    private static final ResourceKey KEY = new ResourceKey("menu.json");
    /** Start of a file, up to its pages. */
    private static final String START = "{\"format\": \"lionengine.pages\", \"version\": 1, \"pages\": [";
    /** Bounds of a widget placed by itself. */
    private static final String BOUNDS = "\"bounds\": {\"x\": 1, \"y\": 2, \"width\": 90, \"height\": 12}";
    /** A column. */
    private static final String COLUMN = "\"column\": {\"x\": 10, \"y\": 20, \"width\": 90, \"height\": 12,"
                                         + " \"spacing\": 3}";
    /** Id of the first page. */
    private static final String TITLE = "title";
    /** Id of the second page. */
    private static final String OPTIONS = "options";
    /** Id of a widget. */
    private static final String FIRST = "a";
    /** Id of another widget. */
    private static final String SECOND = "b";

    /**
     * Returns the files refused.
     *
     * @return The pages, the path of the error and the start of its message.
     */
    static Stream<Arguments> refused()
    {
        return Stream.of(Arguments.of("", "$.pages", "Fewer"),
                         Arguments.of("{\"id\": \"p\"}, {\"id\": \"p\"}", "$.pages[1].id", "Id given twice: p"),
                         Arguments.of(page(widget(FIRST, "") + ", " + widget(FIRST, "")),
                                      "$.pages[0].widgets[1].id",
                                      "Id given twice: a"),
                         Arguments.of(page("{\"id\": \"a\"}"),
                                      "$.pages[0].widgets[0]",
                                      "Bounds missing in a page without layout"),
                         Arguments.of("{\"id\": \"p\", " + COLUMN + ", \"widgets\": [" + widget(FIRST, "") + "]}",
                                      "$.pages[0].widgets[0].bounds",
                                      "Bounds in a page that places its widgets"),
                         Arguments.of(page(widget(FIRST, ", \"button\": {\"page\": \"none\"}")),
                                      "$.pages[0].widgets[0].button.page",
                                      "Page not in the file: none"),
                         Arguments.of(page(widget(FIRST, ", \"imageButton\": {\"page\": \"none\"}")),
                                      "$.pages[0].widgets[0].imageButton.page",
                                      "Page not in the file: none"),
                         Arguments.of(page(widget(FIRST, ", \"links\": {\"up\": \"none\"}")),
                                      "$.pages[0].widgets[0].links",
                                      "Widget not in the page: none"),
                         Arguments.of(page(widget(FIRST, ", \"shortcut\": \"F1\"")),
                                      "$.pages[0].widgets[0].shortcut",
                                      "Not the name of an input code: F1"),
                         Arguments.of(page(widget(FIRST, ", \"shortcut\": \"KEY_F1\"")
                                           + ", "
                                           + widget(SECOND, ", \"shortcut\": \"KEY_F1\"")),
                                      "$.pages[0].widgets[1].shortcut",
                                      "Shortcut given twice in the page: KEY_F1"),
                         Arguments.of(page(widget(FIRST, ", \"slider\": {\"min\": 3, \"max\": 3}")),
                                      "$.pages[0].widgets[0].slider.max",
                                      "Maximum not above the minimum: 3"),
                         Arguments.of(page(widget(FIRST, ", \"stepper\": {\"min\": 3, \"max\": 2, \"step\": 1}")),
                                      "$.pages[0].widgets[0].stepper.max",
                                      "Maximum below the minimum: 2.0"),
                         Arguments.of(page(widget(FIRST, ", \"button\": {\"color\": 3}")),
                                      "$.pages[0].widgets[0].button.color",
                                      "Unknown field"),
                         Arguments.of(page(widget(FIRST, ", \"button\": {}, \"gauge\": {}")),
                                      "$.pages[0].widgets[0].gauge",
                                      ""),
                         Arguments.of(page(widget(FIRST, ", \"textField\": {\"maxLength\": 1025}")),
                                      "$.pages[0].widgets[0].textField.maxLength",
                                      "Above the maximum 1024"));
    }

    /**
     * Writes a page without layout.
     *
     * @param widgets Its widgets.
     * @return The page.
     */
    private static String page(String widgets)
    {
        return "{\"id\": \"title\", \"widgets\": [" + widgets + "]}";
    }

    /**
     * Writes a widget with its bounds.
     *
     * @param id Its id.
     * @param members Its other members, each after a comma.
     * @return The widget.
     */
    private static String widget(String id, String members)
    {
        return "{\"id\": \"" + id + "\", " + BOUNDS + members + "}";
    }

    /**
     * Reads pages.
     *
     * @param pages The pages of the file.
     * @return The definition.
     */
    private static PagesDefinition load(String pages)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(KEY, (START + pages + "]}").getBytes(StandardCharsets.UTF_8));
        return new PagesLoader(new Resources(provider)).load(KEY);
    }

    /**
     * Checks the place of a widget.
     *
     * @param widget The widget.
     * @param x The left edge expected.
     * @param y The top edge expected.
     * @param width The width expected.
     * @param height The height expected.
     */
    private static void assertBounds(Widget widget, int x, int y, int width, int height)
    {
        assertEquals(List.of(x, y, width, height),
                     List.of(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
    }

    /** The font and the screen. */
    private final UiFixture ui = new UiFixture();
    /** The screen. */
    private final UiScreen screen = ui.createScreen();

    /**
     * Creates the test.
     */
    PagesDefinitionTest()
    {
        super();
    }

    /**
     * Closes the screen.
     */
    @AfterEach
    void close()
    {
        screen.close();
        ui.close();
    }

    /**
     * Creates the pages of a file for a game that gives nothing.
     *
     * @param pages The pages of the file.
     * @return The pages.
     */
    private Pages create(String pages)
    {
        return load(pages).create(screen, new PagesContent());
    }

    /**
     * Tests a file refused: the path and the message of its error.
     *
     * @param pages The pages of the file.
     * @param path The path of the error.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("refused")
    void testRefused(String pages, String path, String message)
    {
        final DefinitionException exception = assertThrows(DefinitionException.class, () -> load(pages));

        assertEquals(path, exception.getPath());
        assertTrue(exception.getMessage().contains(message), exception.getMessage());
    }

    /**
     * Tests a page: its ids, its axis, its frame, its flags, a column, and a button that opens a page written after.
     */
    @Test
    void testPages()
    {
        final Pages pages = create("{\"id\": \"title\", \"axis\": \"horizontal\", \"wrap\": false, \"overlay\": true, "
                                   + "\"frame\": {\"x\": 1, \"y\": 2, \"width\": 3, \"height\": 4}, "
                                   + COLUMN
                                   + ", \"widgets\": [{\"id\": \"a\", \"label\": \"PLAY\", \"button\": {}},"
                                   + " {\"id\": \"b\", \"gapBefore\": 5, \"button\": {\"page\": \"options\"}}]},"
                                   + "{\"id\": \"options\"}");
        final Page title = pages.getPage(TITLE);
        final Button second = pages.getWidget(SECOND, Button.class);

        assertEquals(List.of(TITLE, OPTIONS), List.copyOf(pages.getPageIds()));
        assertEquals(Page.Axis.HORIZONTAL, title.getAxis());
        assertFalse(title.isWrap());
        assertTrue(title.isOverlay());
        assertEquals("PLAY", pages.getWidget(FIRST, Widget.class).getLabel());
        assertNull(pages.getWidget(FIRST, Button.class).getTargetPage());
        assertSame(pages.getPage(OPTIONS), second.getTargetPage());
        assertBounds(pages.getWidget(FIRST, Button.class), 10, 20, 90, 12);
        assertBounds(second, 10, 40, 90, 12);
        assertNull(screen.getPage());
        assertEquals(List.of(TITLE, OPTIONS), load("{\"id\": \"title\"}, {\"id\": \"options\"}").getPageIds());
    }

    /**
     * Tests a row and a grid.
     */
    @Test
    void testRowAndGrid()
    {
        final Pages pages = create("{\"id\": \"title\", \"row\": {\"x\": 1, \"y\": 2, \"width\": 30, \"height\": 9},"
                                   + " \"widgets\": [{\"id\": \"a\"}, {\"id\": \"b\"}]},"
                                   + "{\"id\": \"options\", \"grid\": {\"x\": 1, \"y\": 2, \"columns\": 2,"
                                   + " \"width\": 30, \"height\": 9, \"spacing\": 1},"
                                   + " \"widgets\": [{\"id\": \"c\"}, {\"id\": \"d\"}, {\"id\": \"e\"}]}");

        assertBounds(pages.getWidget(SECOND, Label.class), 31, 2, 30, 9);
        assertBounds(pages.getWidget("d", Label.class), 32, 2, 30, 9);
        assertBounds(pages.getWidget("e", Label.class), 1, 12, 30, 9);
        assertEquals(2, pages.getPage(OPTIONS).getColumns());
    }

    /**
     * Tests what every widget has.
     */
    @Test
    void testCommon()
    {
        final Pages pages = create(page(widget(FIRST,
                                               ", \"tooltip\": \"TIP\", \"shortcut\": \"KEY_F1\", \"enabled\": false,"
                                                      + " \"visible\": false, \"gapBefore\": 7")
                                        + ", "
                                        + widget(SECOND, "")));
        final Widget first = pages.getWidget(FIRST, Label.class);
        final Widget second = pages.getWidget(SECOND, Label.class);

        assertBounds(first, 1, 2, 90, 12);
        assertEquals("TIP", first.getTooltip());
        assertEquals(Key.F1, first.getShortcut());
        assertFalse(first.isEnabled());
        assertFalse(first.isVisible());
        assertEquals(7, first.getGapBefore());
        assertEquals("", second.getLabel());
        assertEquals(Widget.NO_SHORTCUT, second.getShortcut());
        assertTrue(second.isEnabled());
        assertTrue(second.isVisible());
    }

    /**
     * Tests the links: a direction moves the focus to the widget the file names.
     */
    @Test
    void testLinks()
    {
        final Pages pages = create(page(widget(FIRST, ", \"button\": {}, \"links\": {\"down\": \"c\"}")
                                        + ", "
                                        + widget(SECOND, ", \"button\": {}")
                                        + ", "
                                        + widget("c", ", \"button\": {}")));
        final Page page = pages.getPage(TITLE);
        final UiInput input = new UiInput();
        screen.open(page);
        input.setHeld(Direction.DOWN, true);
        screen.update(input, 0.1);

        assertSame(pages.getWidget("c", Button.class), page.getFocus());
    }

    /**
     * Tests the kinds that hold a value.
     */
    @Test
    void testValueKinds()
    {
        final Pages pages = create(page(widget("toggle", ", \"toggle\": {\"off\": \"NO\", \"on\": \"YES\"}")
                                        + ", "
                                        + widget("choice", ", \"choice\": {\"values\": [\"EASY\", \"HARD\"]}")
                                        + ", "
                                        + widget("slider", ", \"slider\": {\"min\": 2, \"max\": 8, \"step\": 3}")
                                        + ", "
                                        + widget("stepper", ", \"stepper\": {\"min\": -1, \"step\": 0.5}")
                                        + ", "
                                        + widget("field", ", \"textField\": {\"maxLength\": 12}")));
        final Slider slider = pages.getWidget("slider", Slider.class);
        final Stepper stepper = pages.getWidget("stepper", Stepper.class);

        assertEquals("NO", pages.getWidget("toggle", Toggle.class).getValueText().toString());
        assertEquals(2, pages.getWidget("choice", Choice.class).getCount());
        assertEquals("EASY", pages.getWidget("choice", Choice.class).getValueText().toString());
        assertEquals(List.of(2, 8, 3), List.of(slider.getMin(), slider.getMax(), slider.getStep()));
        assertEquals(List.of(-1.0, Stepper.NO_MAX, 0.5),
                     List.of(stepper.getMin(), stepper.getMax(), stepper.getStep()));
        assertEquals(12, pages.getWidget("field", TextField.class).getMaxLength());
    }

    /**
     * Tests the other kinds, with what the game gives.
     */
    @Test
    void testOtherKinds()
    {
        final ListRows rows = new ListRows()
        {
            @Override
            public int size()
            {
                return 3;
            }

            @Override
            public void get(int index, StringBuilder builder)
            {
                builder.append(index);
            }
        };
        final CustomWidget custom = new CustomWidget("custom", "")
        {
            // A widget of the game
        };
        final PagesContent content = new PagesContent().setRows("list", rows).setWidget(custom);
        final Pages pages = load(page(widget("image",
                                             ", \"imageButton\": {\"hint\": \"F\", \"page\": \"title\","
                                                      + " \"icon\": {\"image\": \"a.png\", \"width\": 4,"
                                                      + " \"height\": 5}}")
                                      + ", "
                                      + widget("plain", ", \"imageButton\": {}")
                                      + ", "
                                      + widget("gauge", ", \"gauge\": {\"color\": \"#102030\"}")
                                      + ", "
                                      + widget("bar", ", \"gauge\": {}")
                                      + ", "
                                      + widget("list", ", \"list\": {\"rowHeight\": 6, \"scrollBar\": false}")
                                      + ", "
                                      + widget("custom", ", \"label\": \"MAP\", \"custom\": {}"))).create(screen,
                                                                                                         content);
        final ImageButton image = pages.getWidget("image", ImageButton.class);
        final ListBox list = pages.getWidget("list", ListBox.class);

        assertEquals("F", image.getHint());
        assertSame(pages.getPage(TITLE), image.getTargetPage());
        assertEquals(new Icon(new ResourceKey("a.png"), 0, 0, 4, 5), image.getIcon());
        assertNull(pages.getWidget("plain", ImageButton.class).getIcon());
        assertEquals(0xFF102030, pages.getWidget("gauge", Gauge.class).getColor());
        assertEquals(Gauge.THEME_COLOR, pages.getWidget("bar", Gauge.class).getColor());
        assertSame(rows, list.getRows());
        assertEquals(6, list.getRowHeight());
        assertFalse(list.hasScrollBar());
        assertSame(custom, pages.getWidget("custom", CustomWidget.class));
        assertEquals("MAP", custom.getLabel());
    }

    /**
     * Tests the texts: a key is replaced by the text of the strings, two prefixes stand for one, and a key needs the
     * strings.
     */
    @Test
    void testTexts()
    {
        final StringTable strings = StringTable.read(new JsonReader().read("{\"format\": \"lionengine.strings\","
                                                                           + " \"version\": 1, \"language\": \"fr\","
                                                                           + " \"strings\": {\"menu.play\":"
                                                                           + " \"JOUER\"}}",
                                                                           "fr.json"));
        final PagesDefinition file = load(page(widget(FIRST, ", \"label\": \"@menu.play\", \"tooltip\": \"@@X\"")));
        final Pages pages = file.create(screen, new PagesContent().setStrings(strings));
        final UiScreen other = ui.createScreen();
        final PagesContent empty = new PagesContent();
        final PagesDefinition unknown = load(page(widget(FIRST, ", \"label\": \"@menu.none\"")));
        final PagesContent known = new PagesContent().setStrings(strings);

        assertEquals("JOUER", pages.getWidget(FIRST, Label.class).getLabel());
        assertEquals("@X", pages.getWidget(FIRST, Label.class).getTooltip());
        assertThrows(IllegalArgumentException.class, () -> file.create(other, empty));
        assertThrows(IllegalArgumentException.class, () -> unknown.create(other, known));
        other.close();
    }

    /**
     * Tests what the game does not give: refused with the id of the widget, and no widget left on the screen, so that
     * the pages may be created again.
     */
    @Test
    void testMissingContent()
    {
        final PagesContent empty = new PagesContent();
        for (final String kind : List.of("\"list\": {\"rowHeight\": 6}", "\"choice\": {}", "\"custom\": {}"))
        {
            final PagesDefinition file = load(page(widget(FIRST, "") + ", " + widget(SECOND, ", " + kind)));
            final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                    () -> file.create(screen, empty));

            assertTrue(exception.getMessage().endsWith("not given for the widget: b"), exception.getMessage());
        }
        assertEquals("", create(page(widget(FIRST, ""))).getWidget(FIRST, Label.class).getLabel());
    }

    /**
     * A draft shows a file without its game: the key of a missing string, rows, a value and a widget in place of those
     * of the game, and what is given is still used.
     */
    @Test
    void testDraft()
    {
        final String third = "c";
        final StringTable strings = StringTable.read(new JsonReader().read("{\"format\": \"lionengine.strings\","
                                                                           + " \"version\": 1, \"language\": \"en\","
                                                                           + " \"strings\": {\"known\": \"Known\"}}",
                                                                           "en.json"));
        final Pages pages = load(page(widget(FIRST, ", \"label\": \"@known\", \"list\": {\"rowHeight\": 6}")
                                      + ", "
                                      + widget(SECOND, ", \"label\": \"@lost\", \"choice\": {}")
                                      + ", "
                                      + widget(third, ", \"label\": \"@known\", \"custom\": {}")))
                .create(screen, PagesContent.createDraft().setStrings(strings));
        final StringBuilder text = new StringBuilder();
        final ListRows rows = pages.getWidget(FIRST, ListBox.class).getRows();
        rows.get(rows.size() - 1, text);

        assertEquals("Row 20", text.toString());
        assertEquals("lost", pages.getWidget(SECOND, Choice.class).getLabel());
        assertEquals(1, pages.getWidget(SECOND, Choice.class).getCount());
        assertEquals("Known", pages.getWidget(third, CustomWidget.class).getLabel());
    }

    /**
     * Tests the values of a choice given by the game.
     */
    @Test
    void testGivenValues()
    {
        final Choice source = new Choice("source", "", "X");
        final ChoiceValues values = new ChoiceValues()
        {
            @Override
            public int size()
            {
                return 4;
            }

            @Override
            public void get(int index, StringBuilder builder)
            {
                builder.append(source.getId());
            }
        };
        final Pages pages = load(page(widget(FIRST, ", \"choice\": {}"))).create(screen,
                                                                                new PagesContent().setValues(FIRST,
                                                                                                             values));

        assertEquals(4, pages.getWidget(FIRST, Choice.class).getCount());
    }

    /**
     * Tests the search of a page and of a widget that is not there, or of another type.
     */
    @Test
    void testFind()
    {
        final Pages pages = create(page(widget(FIRST, "")));

        assertThrows(IllegalArgumentException.class, () -> pages.getPage(OPTIONS));
        assertThrows(IllegalArgumentException.class, () -> pages.getPage(null));
        assertThrows(IllegalArgumentException.class, () -> pages.getWidget(SECOND, Widget.class));
        assertThrows(IllegalArgumentException.class, () -> pages.getWidget(FIRST, Button.class));
        assertThrows(IllegalArgumentException.class, () -> pages.getWidget(FIRST, null));
    }

    /**
     * Tests the arguments refused.
     */
    @Test
    void testArguments()
    {
        final PagesDefinition file = load(page(""));
        final PagesContent content = new PagesContent();
        final PagesLoader loader = new PagesLoader(new Resources(new FakeResourceProvider(false)));

        assertThrows(IllegalArgumentException.class, () -> PagesDefinition.read(null));
        assertThrows(IllegalArgumentException.class, () -> file.create(null, content));
        assertThrows(IllegalArgumentException.class, () -> file.create(screen, null));
        assertThrows(IllegalArgumentException.class, () -> new PagesLoader(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
        assertThrows(IllegalArgumentException.class, () -> content.setStrings(null));
        assertThrows(IllegalArgumentException.class, () -> content.setRows(FIRST, null));
        assertThrows(IllegalArgumentException.class, () -> content.setValues(FIRST, null));
        assertThrows(IllegalArgumentException.class, () -> content.setWidget(null));
    }

    /**
     * Tests the schema: the one the reader uses, closed.
     */
    @Test
    void testSchema()
    {
        final Schema schema = PagesDefinition.getSchema();
        final ParameterBuilder<Integer> late = schema.integer("late").description("Too late.");

        assertSame(PagesSchema.SCHEMA, schema);
        assertThrows(IllegalStateException.class, late::optional);
    }
}
