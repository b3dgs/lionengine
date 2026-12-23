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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link FontLoader}: a valid BMFont text file, the lines and keys ignored, the ids and pairs skipped, CRLF lines,
 * each refusal with its line, column and path, the page image, and resource errors (REQ-TEXT-002, ADR-0195).
 */
final class FontLoaderTest
{
    /** Key of the font file. */
    private static final ResourceKey KEY = new ResourceKey("fonts/test.fnt");
    /** Key of the page image, 32 by 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("fonts/page.png");
    /** Line 1. */
    private static final String INFO = "info face=\"Test Font\" size=10 padding=0,0,0,0 spacing=1,1";
    /** Line 2. */
    private static final String COMMON = "common lineHeight=10 base=8 scaleW=32 scaleH=16 pages=1 packed=0";
    /** Line 3. */
    private static final String PAGE = "page id=0 file=\"page.png\"";
    /** Line 4. */
    private static final String CHARS = "chars count=4";
    /** Line 5: the space. */
    private static final String SPACE = "char id=32 x=0 y=0 width=0 height=0 xoffset=0 yoffset=0 xadvance=3 page=0 "
                                        + "chnl=15";
    /** Line 6. */
    private static final String CHAR_A = "char id=65 x=0 y=0 width=5 height=7 xoffset=0 yoffset=1 xadvance=6 page=0 "
                                         + "chnl=15";
    /** Line 7. */
    private static final String CHAR_V = "char id=86 x=5 y=0 width=5 height=7 xoffset=-1 yoffset=1 xadvance=6";
    /** Line 8. */
    private static final String CHAR_Q = "char id=63 x=10 y=2 width=4 height=7 xoffset=1 yoffset=2 xadvance=5";
    /** Line 9. */
    private static final String KERNINGS = "kernings count=1";
    /** Line 10. */
    private static final String KERNING = "kerning first=65 second=86 amount=-1";
    /** A valid file, one line per constant, in order. */
    private static final String VALID = String.join("\n",
                                                    INFO,
                                                    COMMON,
                                                    PAGE,
                                                    CHARS,
                                                    SPACE,
                                                    CHAR_A,
                                                    CHAR_V,
                                                    CHAR_Q,
                                                    KERNINGS,
                                                    KERNING)
                                        + "\n";
    /** Tint of the tests. */
    private static final int TINT = 0xFF2DE2E6;

    /**
     * Returns the valid file with one line replaced.
     *
     * @param line The line to replace, whole.
     * @param replacement The replacement, several lines allowed.
     * @return The file.
     */
    private static String with(String line, String replacement)
    {
        return VALID.replace(line + "\n", replacement + "\n");
    }

    /**
     * Returns the column of the text after a prefix, its last occurrence in a line.
     *
     * @param line The line.
     * @param prefix The prefix.
     * @return The column from {@code 1}.
     */
    private static int after(String line, String prefix)
    {
        return line.lastIndexOf(prefix) + prefix.length() + 1;
    }

    /**
     * Returns a case of a refused value: one line replaced, the error at the value after a prefix.
     *
     * @param line The line to replace.
     * @param number The number of the line.
     * @param replacement The faulty line.
     * @param prefix The text before the faulty value in the faulty line.
     * @param path The path of the error.
     * @return The case.
     */
    private static Arguments value(String line, int number, String replacement, String prefix, String path)
    {
        return Arguments.of(with(line, replacement), number, after(replacement, prefix), path);
    }

    /**
     * Returns a case of a missing key: the key removed from a line, the error at the tag.
     *
     * @param line The line.
     * @param number The number of the line.
     * @param pair The pair to remove, with the space before it.
     * @param path The path of the error.
     * @return The case.
     */
    private static Arguments missing(String line, int number, String pair, String path)
    {
        return Arguments.of(with(line, line.replace(pair, "")), number, 1, path);
    }

    /**
     * Returns the refused files and the location of their error.
     *
     * @return The cases: file, line, column, path.
     */
    static Stream<Arguments> refused()
    {
        return Stream.of(Arguments.of(VALID.substring(INFO.length() + 1), 1, 1, "info"),
                         Arguments.of("<?xml version=\"1.0\"?>\n<font>\n</font>\n", 1, 1, "info"),
                         Arguments.of("BMF" + (char) 3 + (char) 1 + (char) 0x1C, 1, 1, "info"),
                         Arguments.of("", 1, 1, "info"),
                         Arguments.of("\n \t\r\n  chars count=1\n" + VALID, 3, 3, "info"),
                         Arguments.of(with(COMMON, COMMON + "\n" + COMMON), 3, 1, "common"),
                         Arguments.of(with(PAGE, PAGE + "\n" + PAGE), 4, 1, "page"),
                         Arguments.of(with(COMMON, ""), 1, 1, "common"),
                         Arguments.of(with(PAGE, ""), 1, 1, "page"),
                         Arguments.of(VALID.replace(SPACE + "\n", "")
                                           .replace(CHAR_A + "\n", "")
                                           .replace(CHAR_V + "\n", "")
                                           .replace(CHAR_Q + "\n", ""),
                                      1,
                                      1,
                                      "char"),
                         Arguments.of(with(SPACE, ""), 1, 1, "char.id"),
                         value(COMMON, 2, COMMON.replace("pages=1", "pages=2"), "pages=", "common.pages"),
                         value(COMMON, 2, COMMON.replace("pages=1", "pages=0"), "pages=", "common.pages"),
                         value(COMMON, 2, COMMON.replace("lineHeight=10", "lineHeight=0"), "lineHeight=",
                               "common.lineHeight"),
                         value(COMMON, 2, COMMON.replace("lineHeight=10", "lineHeight=1.5"), "lineHeight=",
                               "common.lineHeight"),
                         value(COMMON, 2, COMMON.replace("scaleW=32", "scaleW=-32"), "scaleW=", "common.scaleW"),
                         value(COMMON, 2, COMMON.replace("scaleH=16", "scaleH=0"), "scaleH=", "common.scaleH"),
                         value(COMMON, 2, COMMON + " lineHeight=12", "lineHeight=", "common.lineHeight"),
                         value(PAGE, 3, "page id=1 file=\"page.png\"", "id=", "page.id"),
                         value(PAGE, 3, "page id=0 file=\"\"", "file=", "page.file"),
                         value(PAGE, 3, "page id=0 file=\"../page.png\"", "file=", "page.file"),
                         value(PAGE, 3, "page id=0 file=\"page.png", "file=", "page.file"),
                         value(PAGE, 3, "page id=0 file=dir\\page.png", "file=", "page.file"),
                         value(CHAR_A, 6, CHAR_A.replace("x=0", "x=-1"), " x=", "char.x"),
                         value(CHAR_A, 6, CHAR_A.replace("y=0", "y=-1"), " y=", "char.y"),
                         value(CHAR_A, 6, CHAR_A.replace("width=5", "width=-5"), "width=", "char.width"),
                         value(CHAR_A, 6, CHAR_A.replace("height=7", "height=-7"), "height=", "char.height"),
                         value(CHAR_A, 6, CHAR_A.replace("xadvance=6", "xadvance=-6"), "xadvance=", "char.xadvance"),
                         value(CHAR_A, 6, CHAR_A.replace("xoffset=0", "xoffset=+1"), "xoffset=", "char.xoffset"),
                         value(CHAR_A, 6, CHAR_A.replace("yoffset=1", "yoffset=-"), "yoffset=", "char.yoffset"),
                         value(CHAR_A, 6, CHAR_A.replace("id=65", "id=2147483648"), "id=", "char.id"),
                         value(CHAR_A, 6, CHAR_A.replace("id=65", "id=x65"), "id=", "char.id"),
                         value(CHAR_A, 6, CHAR_A.replace("x=0", "x=28"), "width=", "char.width"),
                         value(CHAR_A, 6, CHAR_A.replace("y=0", "y=10"), "height=", "char.height"),
                         value(CHAR_A, 6, CHAR_A.replace("page=0", "page=1"), "page=", "char.page"),
                         value(CHAR_V, 7, CHAR_V.replace("id=86", "id=65"), "id=", "char.id"),
                         value(CHAR_V, 7, CHAR_V.replace("xadvance=6", "xadvance=6 xadvance=7"), "xadvance=",
                               "char.xadvance"),
                         value(CHAR_V, 7, CHAR_V.replace("x=5", "x=5 bold"), "x=5 ", "char.bold"),
                         value(CHAR_V, 7, CHAR_V.replace("x=5", "x=5 =1"), "x=5 ", "char."),
                         Arguments.of(with(KERNING, KERNING + "\n" + KERNING), 11, after(KERNING, "first="),
                                      "kerning.first"),
                         value(KERNING, 10, KERNING.replace("amount=-1", "amount=-2147483649"), "amount=",
                               "kerning.amount"),
                         missing(COMMON, 2, " lineHeight=10", "common.lineHeight"),
                         missing(COMMON, 2, " scaleW=32", "common.scaleW"),
                         missing(COMMON, 2, " scaleH=16", "common.scaleH"),
                         missing(COMMON, 2, " pages=1", "common.pages"),
                         missing(PAGE, 3, " id=0", "page.id"),
                         missing(PAGE, 3, " file=\"page.png\"", "page.file"),
                         missing(CHAR_A, 6, " id=65", "char.id"),
                         missing(CHAR_A, 6, " x=0", "char.x"),
                         missing(CHAR_A, 6, " y=0", "char.y"),
                         missing(CHAR_A, 6, " width=5", "char.width"),
                         missing(CHAR_A, 6, " height=7", "char.height"),
                         missing(CHAR_A, 6, " xoffset=0", "char.xoffset"),
                         missing(CHAR_A, 6, " yoffset=1", "char.yoffset"),
                         missing(CHAR_A, 6, " xadvance=6", "char.xadvance"),
                         missing(KERNING, 10, " first=65", "kerning.first"),
                         missing(KERNING, 10, " second=86", "kerning.second"),
                         missing(KERNING, 10, " amount=-1", "kerning.amount"),
                         value(COMMON, 2, COMMON.replace("scaleW=32", "scaleW=64"), "scaleW=", "common.scaleW"),
                         value(COMMON, 2, COMMON.replace("scaleH=16", "scaleH=17"), "scaleH=", "common.scaleH"));
    }

    /** Provider of the files and the image. */
    private FakeResourceProvider provider;
    /** Image cache. */
    private ImageCache cache;
    /** Group receiving the pages. */
    private SheetGroup group;
    /** Loader under test. */
    private FontLoader loader;

    /**
     * Creates the provider holding the image, the cache, the group and the loader of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(32, 16, new int[32 * 16]).write());
        final Resources resources = new Resources(provider);
        cache = new ImageCache(resources, new RecordingBackend());
        group = new SheetGroup(cache);
        loader = new FontLoader(resources);
    }

    /**
     * Releases the group.
     */
    @AfterEach
    void release()
    {
        if (!group.isReleased())
        {
            group.release();
        }
    }

    /**
     * Stores the font file.
     *
     * @param text The text of the file.
     */
    private void define(String text)
    {
        provider.put(KEY, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Loads the file, expects a definition error, and checks that nothing was added or cached.
     *
     * @return The error.
     */
    private DefinitionException assertDefinitionError()
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(group, KEY));
        assertEquals(KEY.path(), error.getSource());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
        assertEquals(0, provider.getUnclosed());
        return error;
    }

    /**
     * Loads the file and checks the font of the valid file: glyphs, advances, kerning, line height and the page sheet.
     *
     * @return The font.
     */
    private BitmapFont assertValidFont()
    {
        final BitmapFont font = loader.load(group, KEY);

        assertEquals(10, font.getLineHeight());
        assertEquals(1, font.getGlyph('A'));
        assertEquals(1, font.getGlyph('a'));
        assertEquals(3, font.getGlyph('z'));
        assertEquals(6, font.getAdvance('A'));
        assertEquals(3, font.getAdvance(' '));
        assertEquals(11, font.getWidth("AV", 1));
        assertEquals(20, font.getWidth("A V?", 1));
        assertSame(group.get(KEY), font.getSheet());
        assertEquals(1, group.size());
        assertEquals(0, provider.getUnclosed());
        return font;
    }

    /**
     * A valid file gives a font whose glyphs are drawn from their rectangles at their offsets, kerning applied; the
     * page image joins the group as a sheet of one cell under the key of the file.
     */
    @Test
    void testLoad()
    {
        define(VALID);

        final BitmapFont font = assertValidFont();
        final SpriteSheet sheet = font.getSheet();
        final CommandBuffer commands = new CommandBuffer(320, 200, 4);
        font.draw(commands, "AV ?", 10.0, 20.0, new TextStyle().scale(2).tint(TINT));

        assertEquals(KEY, sheet.getId());
        assertEquals(IMAGE, sheet.getImage().getKey());
        assertEquals(1, sheet.getCellCount());
        assertEquals(32, sheet.getCellWidth());
        assertEquals(16, sheet.getCellHeight());
        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0, command.getSourceX());
        assertEquals(10.0F, command.getX());
        assertEquals(22.0F, command.getY());
        commands.readEntry(1, command);
        assertEquals(5, command.getSourceX());
        assertEquals(18.0F, command.getX());
        commands.readEntry(2, command);
        assertEquals(10, command.getSourceX());
        assertEquals(2, command.getSourceY());
        assertEquals(4, command.getSourceWidth());
        assertEquals(7, command.getSourceHeight());
        assertEquals(40.0F, command.getX());
        assertEquals(24.0F, command.getY());
        assertEquals(TINT, command.getTint());
    }

    /**
     * Lines may end with {@code \r\n}, the last line may have no line break, blank lines are ignored, and tabs separate
     * the pairs like spaces.
     */
    @Test
    void testLineBreaks()
    {
        define("\n \t\n" + VALID.replace("\n", "\r\n")
                                .replace(" x=", "\tx=")
                                .replace("\r\nkernings", "\r\n\r\nkernings")
                                .stripTrailing());

        assertValidFont();
    }

    /**
     * Unknown tags, unknown keys, the keys of {@code info}, {@code chars} and {@code kernings}, quoted values with
     * spaces, and a second {@code info} line are ignored.
     */
    @Test
    void testIgnored()
    {
        define(VALID.replace(INFO, "info face=\"unterminated size=10 face=1 bold")
                    .replace(CHARS, "chars count=x count=y\ninfo face=\"Again\"\nmetadata author=\"A B\" =")
                    .replace(CHAR_A, CHAR_A + " letter=\"capital a\" extra=1,2,3")
                    .replace(KERNINGS, "kernings")
                    .replace(PAGE, PAGE + " name=\"x = y\""));

        assertValidFont();
    }

    /**
     * A character whose id is not a {@code char} value is checked, then skipped; a kerning pair of a character the
     * file does not list is skipped, even listed twice.
     */
    @Test
    void testSkipped()
    {
        define(VALID.replace(CHAR_Q,
                             CHAR_Q + "\nchar id=-1 x=0 y=0 width=1 height=1 xoffset=0 yoffset=0 xadvance=2"
                                     + "\nchar id=128512 x=0 y=0 width=1 height=1 xoffset=0 yoffset=0 xadvance=2"
                                     + "\nchar id=65536 x=0 y=0 width=1 height=1 xoffset=0 yoffset=0 xadvance=2")
                    .replace(KERNING,
                             KERNING + "\nkerning first=-1 second=65 amount=2"
                                     + "\nkerning first=65 second=70 amount=2"
                                     + "\nkerning first=65 second=70 amount=2"
                                     + "\nkerning first=65536 second=86 amount=2"
                                     + "\nkerning first=86 second=128512 amount=2"));

        final BitmapFont font = assertValidFont();

        assertEquals(5, font.getAdvance('F'));
        assertEquals(11, font.getWidth("AF", 1));
        group.release();
        group = new SheetGroup(cache);

        define(VALID.replace(SPACE + "\n", "").replace(CHARS, "char id=-1 x=0 y=0 width=1 height=1 xoffset=0 "
                                                              + "yoffset=0 xadvance=-2"));
        final DefinitionException error = assertDefinitionError();
        assertEquals("char.xadvance", error.getPath());
        assertEquals(4, error.getLine());
    }

    /**
     * Every other kind of character and pair is kept: the space takes part in kerning, a negative offset and a zero
     * advance are kept, an image larger than the page is accepted, and a font file at the root finds its page at the
     * root.
     */
    @Test
    void testAccepted()
    {
        final ResourceKey root = new ResourceKey("root.fnt");
        provider.put(new ResourceKey("page.png"), PngWriter.rgba(40, 20, new int[40 * 20]).write());
        provider.put(root,
                     VALID.replace(KERNING, KERNING + "\nkerning first=32 second=65 amount=2")
                          .replace("xadvance=5", "xadvance=0")
                          .getBytes(StandardCharsets.UTF_8));

        final BitmapFont font = loader.load(group, root);

        assertEquals(new ResourceKey("page.png"), font.getSheet().getImage().getKey());
        assertEquals(40, font.getSheet().getImage().getWidth());
        assertEquals(32, font.getSheet().getCellWidth());
        assertEquals(11, font.getWidth(" A", 1));
        assertEquals(0, font.getAdvance('?'));
        assertEquals(-1, font.getKerning(font.getGlyph('A'), font.getGlyph('V')));
    }

    /**
     * Each refused file is an error located at its faulty value, or at the tag for a missing key, or at the
     * {@code info} tag for a missing line, with the path {@code <tag>.<key>}; nothing is added or cached.
     *
     * @param text The file.
     * @param line The line of the error.
     * @param column The column of the error.
     * @param path The path of the error.
     */
    @ParameterizedTest
    @MethodSource("refused")
    void testRefused(String text, int line, int column, String path)
    {
        define(text);

        final DefinitionException error = assertDefinitionError();

        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(line, error.getLine(), error.getMessage());
        assertEquals(column, error.getColumn(), error.getMessage());
    }

    /**
     * The messages name the fault, as the feature page writes them.
     */
    @Test
    void testMessages()
    {
        define(with(CHAR_A, CHAR_A.replace("xadvance=6", "xadvance=-6")));
        assertEquals("Value below 0 (fonts/test.fnt:6:66, char.xadvance)", assertDefinitionError().getMessage());

        define(with(COMMON, COMMON.replace("pages=1", "pages=3")));
        assertTrue(assertDefinitionError().getMessage().startsWith("Several pages: 3; one page is read ("));

        define("<?xml version=\"1.0\"?>");
        assertTrue(assertDefinitionError().getMessage()
                                          .startsWith("Not a BMFont text file (the XML and binary forms are not "
                                                      + "read) ("));

        define(with(PAGE, "page id=0 file=\"../page.png\""));
        assertTrue(assertDefinitionError().getCause() instanceof IllegalArgumentException);
    }

    /**
     * A file over 1 MiB is refused on line 1, without path, before it is parsed.
     */
    @Test
    void testSize()
    {
        final String padding = "x".repeat(FontLoader.MAX_SIZE - VALID.length() - 1);
        define(VALID + padding + "\n");
        assertValidFont();
        group.release();
        group = new SheetGroup(cache);

        define(VALID + padding + "\n\n");
        final DefinitionException error = assertDefinitionError();

        assertEquals(1, error.getLine());
        assertEquals(1, error.getColumn());
        assertNull(error.getPath());
        assertEquals("File larger than 1048576 bytes (fonts/test.fnt:1:1)", error.getMessage());
    }

    /**
     * A missing or unreadable file or page image raises the resource exception of its key, an image that cannot be
     * decoded an image decoding error; nothing is added or cached.
     */
    @Test
    void testResourceErrors()
    {
        final ResourceException missing = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(KEY, missing.getKey());

        define(with(PAGE, "page id=0 file=\"absent.png\""));
        final ResourceException image = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(new ResourceKey("fonts/absent.png"), image.getKey());

        provider.put(IMAGE, new byte[]
        {
            1, 2, 3
        });
        define(VALID);
        assertThrows(ImageDecodingException.class, () -> loader.load(group, KEY));

        provider.failOn(KEY);
        final ResourceException unreadable = assertThrows(ResourceException.class, () -> loader.load(group, KEY));
        assertEquals(ResourceException.Reason.INACCESSIBLE, unreadable.getReason());
        assertEquals(0, provider.getUnclosed());
        assertEquals(0, group.size());
        assertEquals(0, cache.size());
    }

    /**
     * A file already in the group is refused, and a released group before anything is read.
     */
    @Test
    void testGroupRules()
    {
        define(VALID);
        loader.load(group, KEY);
        assertThrows(IllegalStateException.class, () -> loader.load(group, KEY));
        assertEquals(1, group.size());
        final int opened = provider.getOpened();
        group.release();

        assertThrows(IllegalStateException.class, () -> loader.load(group, KEY));
        assertEquals(opened, provider.getOpened());
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNullArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new FontLoader(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load(null, KEY));
        assertThrows(IllegalArgumentException.class, () -> loader.load(group, null));
    }
}
