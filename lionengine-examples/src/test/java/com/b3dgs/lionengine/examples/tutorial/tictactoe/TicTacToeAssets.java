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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;

/**
 * Generates the images and the sounds of the Tic Tac Toe tutorial game, deterministically, with the engine's
 * {@link PngEncoder} and a plain PCM WAV writer: no AI model, no third-party material.
 *
 * <p>
 * Images: the background (the frame with the empty board), the pieces (the marks, the cursor and the highlight of the
 * winning line) and a 5 by 7 pixel font of the characters of {@link BoardView#CHARACTERS}, in the colors of the logo
 * on a dark background. Sounds: 22,050 Hz mono 16-bit PCM, a short click, a rising fanfare and a falling pair of notes,
 * synthesized with {@link StrictMath} so that every platform computes the same samples. {@code TicTacToeAssetsTest}
 * checks that the packaged files are the ones generated here, and rewrites them when run with the system property
 * {@value #PROPERTY} set to their folder.
 * </p>
 */
final class TicTacToeAssets
{
    /** System property naming the folder where the files are written. */
    static final String PROPERTY = "lionengine.tutorial.assets";
    /** Sample rate of the sounds, in hertz. */
    static final int RATE = 22_050;
    /** Frames of the sound of a placed mark: 0.08 s. */
    static final int PLACE_FRAMES = 1_764;
    /** Frames of the sound of a won round: 0.6 s. */
    static final int WIN_FRAMES = 13_230;
    /** Frames of the sound of a drawn round: 0.4 s. */
    static final int DRAW_FRAMES = 8_820;

    /** Color of the top of the backdrop. */
    private static final int BACKDROP_TOP = 0x1C2029;
    /** Color of the bottom of the backdrop. */
    private static final int BACKDROP_BOTTOM = 0x0E1014;
    /** Color of a cell of the board. */
    private static final int CELL_COLOR = 0xFF1F2530;
    /** Color of the top edge of a cell, a little lighter. */
    private static final int CELL_LIGHT = 0xFF283040;
    /** Color of the grid lines and of the border of the board. */
    private static final int GRID = 0xFF3A4458;
    /** Opaque alpha, as packed in {@code 0xAARRGGBB}. */
    private static final int OPAQUE = 0xFF000000;
    /** Mask of the color channels of a packed color. */
    private static final int RGB = 0x00FFFFFF;
    /** Bits to shift an alpha value into a packed color. */
    private static final int ALPHA_SHIFT = 24;
    /** Bits of the red channel in a packed color. */
    private static final int RED_SHIFT = 16;
    /** Bits of the green channel in a packed color. */
    private static final int GREEN_SHIFT = 8;
    /** Subsamples on a side of a pixel, to smooth the edges of the marks. */
    private static final int SUBSAMPLES = 4;
    /** Margin of a mark from the edges of its cell, in pixels. */
    private static final double MARGIN = 6.5;
    /** Half of the thickness of the strokes of a mark, in pixels. */
    private static final double HALF_STROKE = 2.0;
    /** Radius of the middle of the ring of {@link Mark#O}, in pixels. */
    private static final double RING = 8.0;
    /** Thickness of the cursor, in pixels. */
    private static final int CURSOR_STROKE = 2;
    /** Length of an arm of a corner of the cursor, in pixels. */
    private static final int CURSOR_ARM = 8;
    /** Alpha of the highlight of the winning line. */
    private static final int WIN_ALPHA = 0x60;
    /** Alpha of the border of the highlight of the winning line. */
    private static final int WIN_BORDER_ALPHA = 0xC0;
    /** Rows of a glyph of the font, in pixels. */
    private static final int GLYPH_ROWS = 7;
    /** Columns of a glyph of the font, in pixels. */
    private static final int GLYPH_COLUMNS = 5;
    /** Font cells on a row of the font image. */
    private static final int FONT_COLUMNS = 16;
    /** Separator of the rows of a glyph in {@link #GLYPHS}. */
    private static final String ROW_SEPARATOR = "/";
    /** Index of the first row of a glyph in {@link #GLYPHS}, after the character and a space. */
    private static final int GLYPH_START = 2;
    /**
     * The glyphs of the font: the character, a space, then the rows from top to bottom separated by {@code /},
     * {@code #} for a lit pixel.
     */
    private static final String[] GLYPHS =
    {
        "  ...../...../...../...../...../...../.....",
        "A .###./#...#/#...#/#####/#...#/#...#/#...#",
        "B ####./#...#/#...#/####./#...#/#...#/####.",
        "C .###./#...#/#..../#..../#..../#...#/.###.",
        "D ####./#...#/#...#/#...#/#...#/#...#/####.",
        "E #####/#..../#..../####./#..../#..../#####",
        "F #####/#..../#..../####./#..../#..../#....",
        "G .###./#...#/#..../#.###/#...#/#...#/.####",
        "H #...#/#...#/#...#/#####/#...#/#...#/#...#",
        "I .###./..#../..#../..#../..#../..#../.###.",
        "J ..###/...#./...#./...#./...#./#..#./.##..",
        "K #...#/#..#./#.#../##.../#.#../#..#./#...#",
        "L #..../#..../#..../#..../#..../#..../#####",
        "M #...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#",
        "N #...#/#...#/##..#/#.#.#/#..##/#...#/#...#",
        "O .###./#...#/#...#/#...#/#...#/#...#/.###.",
        "P ####./#...#/#...#/####./#..../#..../#....",
        "Q .###./#...#/#...#/#...#/#.#.#/#..#./.##.#",
        "R ####./#...#/#...#/####./#.#../#..#./#...#",
        "S .####/#..../#..../.###./....#/....#/####.",
        "T #####/..#../..#../..#../..#../..#../..#..",
        "U #...#/#...#/#...#/#...#/#...#/#...#/.###.",
        "V #...#/#...#/#...#/#...#/#...#/.#.#./..#..",
        "W #...#/#...#/#...#/#.#.#/#.#.#/#.#.#/.#.#.",
        "X #...#/#...#/.#.#./..#../.#.#./#...#/#...#",
        "Y #...#/#...#/.#.#./..#../..#../..#../..#..",
        "Z #####/....#/...#./..#../.#.../#..../#####",
        "0 .###./#...#/#..##/#.#.#/##..#/#...#/.###.",
        "1 ..#../.##../..#../..#../..#../..#../.###.",
        "2 .###./#...#/....#/...#./..#../.#.../#####",
        "3 #####/...#./..#../...#./....#/#...#/.###.",
        "4 ...#./..##./.#.#./#..#./#####/...#./...#.",
        "5 #####/#..../####./....#/....#/#...#/.###.",
        "6 ..##./.#.../#..../####./#...#/#...#/.###.",
        "7 #####/....#/...#./..#../.#.../.#.../.#...",
        "8 .###./#...#/#...#/.###./#...#/#...#/.###.",
        "9 .###./#...#/#...#/.####/....#/...#./.##..",
        "- ...../...../...../.###./...../...../.....",
        ": ...../..#../..#../...../..#../..#../.....",
        "! ..#../..#../..#../..#../..#../...../..#..",
        ". ...../...../...../...../...../..#../..#.."
    };

    /** Notes of the fanfare of a won round, in hertz: C5, E5, G5, C6. */
    private static final double[] WIN_NOTES =
    {
        523.25, 659.26, 783.99, 1046.50
    };
    /** Notes of a drawn round, in hertz: G4, then D4. */
    private static final double[] DRAW_NOTES =
    {
        392.00, 293.66
    };
    /** Frames of a note of the fanfare but the last one, which lasts to the end: 0.1 s. */
    private static final int WIN_NOTE_FRAMES = 2_205;
    /** Frequency of the click of a placed mark at its start, in hertz. */
    private static final double CLICK_START = 1_200.0;
    /** Frequency of the click of a placed mark at its end, in hertz. */
    private static final double CLICK_END = 600.0;
    /** Decay of the click, per second. */
    private static final double CLICK_DECAY = 45.0;
    /** Decay of a note, per second. */
    private static final double NOTE_DECAY = 6.0;
    /** Weight of the second harmonic of a note. */
    private static final double HARMONIC = 0.3;
    /** Peak level of a sound, from {@code 0} to {@code 1}. */
    private static final double LEVEL = 0.5;
    /** Frames of the fade at the start and the end of a note, to avoid clicks. */
    private static final int FADE_FRAMES = 110;
    /** Largest value of a 16-bit sample. */
    private static final int MAX_SAMPLE = Short.MAX_VALUE;
    /** Size of the header of a PCM WAV file, in bytes. */
    private static final int WAV_HEADER = 44;
    /** Size of the RIFF chunk header that the RIFF size leaves out, in bytes. */
    private static final int RIFF_HEADER = 8;
    /** Size of the format chunk, in bytes. */
    private static final int FORMAT_SIZE = 16;
    /** Bits of a sample. */
    private static final short BITS = 16;
    /** Bytes of a sample. */
    private static final short SAMPLE_BYTES = 2;
    /** The PCM format tag. */
    private static final short PCM = 1;
    /** One channel. */
    private static final short MONO = 1;

    /**
     * Returns the rows of the glyph of a character.
     *
     * @param character The character.
     * @return The rows, from top to bottom.
     * @throws IllegalStateException If the character has no glyph.
     */
    private static String[] glyph(char character)
    {
        for (final String glyph : GLYPHS)
        {
            if (glyph.charAt(0) == character)
            {
                return glyph.substring(GLYPH_START).split(ROW_SEPARATOR);
            }
        }
        throw new IllegalStateException("No glyph for " + character);
    }

    /**
     * Writes every file into a folder.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    static void write(Path folder) throws IOException
    {
        writeImage(folder, BoardView.BACKGROUND_IMAGE.path(), background());
        writeImage(folder, BoardView.PIECES_IMAGE.path(), pieces());
        writeImage(folder, BoardView.FONT_IMAGE.path(), font());
        Files.write(folder.resolve(GameSounds.PLACE.path()), placeSound());
        Files.write(folder.resolve(GameSounds.WIN.path()), winSound());
        Files.write(folder.resolve(GameSounds.DRAW.path()), drawSound());
    }

    /**
     * Writes an image as a PNG file.
     *
     * @param folder The folder.
     * @param name The file name.
     * @param image The image.
     * @throws IOException If the file cannot be written.
     */
    private static void writeImage(Path folder, String name, PixelBuffer image) throws IOException
    {
        try (OutputStream output = Files.newOutputStream(folder.resolve(name)))
        {
            new PngEncoder().encode(image, output);
        }
    }

    /**
     * Draws the background: a dark backdrop fading downward, and the empty board with its border and grid lines.
     *
     * @return The image, {@link BoardView#WIDTH} by {@link BoardView#HEIGHT} pixels.
     */
    static PixelBuffer background()
    {
        final PixelBuffer image = new PixelBuffer(BoardView.WIDTH, BoardView.HEIGHT);
        for (int y = 0; y < BoardView.HEIGHT; y++)
        {
            final int color = OPAQUE | mix(BACKDROP_TOP, BACKDROP_BOTTOM, y, BoardView.HEIGHT - 1);
            for (int x = 0; x < BoardView.WIDTH; x++)
            {
                image.setPixel(x, y, color);
            }
        }
        final int left = BoardView.BOARD_LEFT;
        final int top = BoardView.BOARD_TOP;
        fill(image, left - 1, top - 1, BoardView.BOARD_SIZE + 2, BoardView.BOARD_SIZE + 2, GRID);
        for (int cell = 0; cell < Board.CELLS; cell++)
        {
            final int x = left + Board.columnOf(cell) * BoardView.STEP;
            final int y = top + Board.rowOf(cell) * BoardView.STEP;
            fill(image, x, y, BoardView.CELL, BoardView.CELL, CELL_COLOR);
            fill(image, x, y, BoardView.CELL, 1, CELL_LIGHT);
        }
        return image;
    }

    /**
     * Draws the pieces: the mark {@link Mark#X}, the mark {@link Mark#O}, the cursor and the highlight of the winning
     * line, one cell each, in the order of {@link BoardView#FRAME_X} to {@link BoardView#FRAME_WIN}.
     *
     * @return The image, four cells of {@link BoardView#CELL} pixels side by side.
     */
    static PixelBuffer pieces()
    {
        final int cell = BoardView.CELL;
        final PixelBuffer image = new PixelBuffer(cell * (BoardView.FRAME_WIN + 1), cell);
        for (int y = 0; y < cell; y++)
        {
            for (int x = 0; x < cell; x++)
            {
                image.setPixel(BoardView.FRAME_X * cell + x, y, shade(BoardView.ORANGE, coverage(x, y, true)));
                image.setPixel(BoardView.FRAME_O * cell + x, y, shade(BoardView.TEAL, coverage(x, y, false)));
                image.setPixel(BoardView.FRAME_CURSOR * cell + x, y, isCursor(x, y) ? BoardView.GOLD : 0);
                image.setPixel(BoardView.FRAME_WIN * cell + x, y, shade(BoardView.GOLD, highlight(x, y)));
            }
        }
        return image;
    }

    /**
     * Draws the font: one glyph of white pixels per character of {@link BoardView#CHARACTERS}, in its top-left
     * corner of a cell of {@link BoardView#GLYPH_WIDTH} by {@link BoardView#GLYPH_HEIGHT} pixels.
     *
     * @return The image, {@value #FONT_COLUMNS} cells on a row.
     * @throws IllegalStateException If a character has no glyph.
     */
    static PixelBuffer font()
    {
        final String characters = BoardView.CHARACTERS;
        final int rows = (characters.length() + FONT_COLUMNS - 1) / FONT_COLUMNS;
        final PixelBuffer image = new PixelBuffer(FONT_COLUMNS * BoardView.GLYPH_WIDTH, rows * BoardView.GLYPH_HEIGHT);
        for (int i = 0; i < characters.length(); i++)
        {
            final String[] lines = glyph(characters.charAt(i));
            final int left = i % FONT_COLUMNS * BoardView.GLYPH_WIDTH;
            final int top = i / FONT_COLUMNS * BoardView.GLYPH_HEIGHT;
            for (int y = 0; y < GLYPH_ROWS; y++)
            {
                for (int x = 0; x < GLYPH_COLUMNS; x++)
                {
                    image.setPixel(left + x, top + y, lines[y].charAt(x) == '#' ? OPAQUE | RGB : 0);
                }
            }
        }
        return image;
    }

    /**
     * Synthesizes the sound of a placed mark: a short click falling in pitch.
     *
     * @return The WAV file.
     */
    static byte[] placeSound()
    {
        final short[] samples = new short[PLACE_FRAMES];
        double phase = 0.0;
        for (int i = 0; i < PLACE_FRAMES; i++)
        {
            final double time = i / (double) RATE;
            final double frequency = CLICK_START + (CLICK_END - CLICK_START) * i / PLACE_FRAMES;
            phase += 2.0 * StrictMath.PI * frequency / RATE;
            final double envelope = StrictMath.exp(-CLICK_DECAY * time) * fade(i, PLACE_FRAMES);
            samples[i] = sample(StrictMath.sin(phase) * envelope);
        }
        return wav(samples);
    }

    /**
     * Synthesizes the sound of a won round: four rising notes, the last one held.
     *
     * @return The WAV file.
     */
    static byte[] winSound()
    {
        final short[] samples = new short[WIN_FRAMES];
        for (int note = 0; note < WIN_NOTES.length; note++)
        {
            final int start = note * WIN_NOTE_FRAMES;
            final int end = note == WIN_NOTES.length - 1 ? WIN_FRAMES : start + WIN_NOTE_FRAMES;
            note(samples, start, end, WIN_NOTES[note]);
        }
        return wav(samples);
    }

    /**
     * Synthesizes the sound of a drawn round: two falling notes of the same length.
     *
     * @return The WAV file.
     */
    static byte[] drawSound()
    {
        final short[] samples = new short[DRAW_FRAMES];
        final int length = DRAW_FRAMES / DRAW_NOTES.length;
        for (int note = 0; note < DRAW_NOTES.length; note++)
        {
            note(samples, note * length, (note + 1) * length, DRAW_NOTES[note]);
        }
        return wav(samples);
    }

    /**
     * Writes a note: a tone and its second harmonic, decaying, faded in and out.
     *
     * @param samples The samples of the sound.
     * @param start The first frame of the note.
     * @param end The frame after the last one.
     * @param frequency The frequency, in hertz.
     */
    private static void note(short[] samples, int start, int end, double frequency)
    {
        final int length = end - start;
        for (int i = 0; i < length; i++)
        {
            final double time = i / (double) RATE;
            final double angle = 2.0 * StrictMath.PI * frequency * time;
            final double tone = (StrictMath.sin(angle) + HARMONIC * StrictMath.sin(2.0 * angle)) / (1.0 + HARMONIC);
            samples[start + i] = sample(tone * StrictMath.exp(-NOTE_DECAY * time) * fade(i, length));
        }
    }

    /**
     * Returns the gain of the fades at the start and the end of a sound.
     *
     * @param frame The frame in the sound.
     * @param length The frames of the sound.
     * @return The gain, from {@code 0} to {@code 1}.
     */
    private static double fade(int frame, int length)
    {
        final int edge = Math.min(frame, length - 1 - frame);
        return Math.min(1.0, edge / (double) FADE_FRAMES);
    }

    /**
     * Converts a level to a 16-bit sample at {@link #LEVEL}.
     *
     * @param value The level, from {@code -1} to {@code 1}.
     * @return The sample.
     */
    private static short sample(double value)
    {
        return (short) Math.round(value * LEVEL * MAX_SAMPLE);
    }

    /**
     * Writes samples as a 16-bit mono PCM WAV file at {@link #RATE}.
     *
     * @param samples The samples.
     * @return The file.
     */
    private static byte[] wav(short[] samples)
    {
        final int data = samples.length * SAMPLE_BYTES;
        final ByteBuffer buffer = ByteBuffer.allocate(WAV_HEADER + data).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(WAV_HEADER - RIFF_HEADER + data);
        buffer.put("WAVE".getBytes(StandardCharsets.US_ASCII));
        buffer.put("fmt ".getBytes(StandardCharsets.US_ASCII)).putInt(FORMAT_SIZE);
        buffer.putShort(PCM).putShort(MONO).putInt(RATE).putInt(RATE * SAMPLE_BYTES);
        buffer.putShort(SAMPLE_BYTES).putShort(BITS);
        buffer.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(data);
        for (final short value : samples)
        {
            buffer.putShort(value);
        }
        return buffer.array();
    }

    /**
     * Returns how much of a pixel a mark covers, by counting the covered subsamples.
     *
     * @param x The column of the pixel in its cell.
     * @param y The row of the pixel in its cell.
     * @param cross {@code true} for the cross of {@link Mark#X}, {@code false} for the ring of {@link Mark#O}.
     * @return The covered part, from {@code 0} to {@code 1}.
     */
    private static double coverage(int x, int y, boolean cross)
    {
        int covered = 0;
        for (int j = 0; j < SUBSAMPLES; j++)
        {
            for (int i = 0; i < SUBSAMPLES; i++)
            {
                final double px = x + (i + 0.5) / SUBSAMPLES;
                final double py = y + (j + 0.5) / SUBSAMPLES;
                if (cross ? isOnCross(px, py) : isOnRing(px, py))
                {
                    covered++;
                }
            }
        }
        return covered / (double) (SUBSAMPLES * SUBSAMPLES);
    }

    /**
     * Tells whether a point is on one of the two strokes of the cross, with round ends.
     *
     * @param x The horizontal position in the cell.
     * @param y The vertical position in the cell.
     * @return {@code true} if covered.
     */
    private static boolean isOnCross(double x, double y)
    {
        final double far = BoardView.CELL - MARGIN;
        return distanceToSegment(x, y, MARGIN, MARGIN, far, far) <= HALF_STROKE
               || distanceToSegment(x, y, far, MARGIN, MARGIN, far) <= HALF_STROKE;
    }

    /**
     * Tells whether a point is on the ring.
     *
     * @param x The horizontal position in the cell.
     * @param y The vertical position in the cell.
     * @return {@code true} if covered.
     */
    private static boolean isOnRing(double x, double y)
    {
        final double center = BoardView.CELL / 2.0;
        final double distance = Math.sqrt((x - center) * (x - center) + (y - center) * (y - center));
        return Math.abs(distance - RING) <= HALF_STROKE;
    }

    /**
     * Returns the distance from a point to a segment.
     *
     * @param x The horizontal position of the point.
     * @param y The vertical position of the point.
     * @param x1 The horizontal position of the start of the segment.
     * @param y1 The vertical position of the start of the segment.
     * @param x2 The horizontal position of the end of the segment.
     * @param y2 The vertical position of the end of the segment.
     * @return The distance.
     */
    private static double distanceToSegment(double x, double y, double x1, double y1, double x2, double y2)
    {
        final double dx = x2 - x1;
        final double dy = y2 - y1;
        final double along = ((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy);
        final double t = Math.max(0.0, Math.min(1.0, along));
        final double ex = x - (x1 + t * dx);
        final double ey = y - (y1 + t * dy);
        return Math.sqrt(ex * ex + ey * ey);
    }

    /**
     * Tells whether a pixel is on the cursor: four corner brackets along the edges of the cell.
     *
     * @param x The column of the pixel in its cell.
     * @param y The row of the pixel in its cell.
     * @return {@code true} if lit.
     */
    private static boolean isCursor(int x, int y)
    {
        final int last = BoardView.CELL - 1;
        final boolean edge = x < CURSOR_STROKE
                             || y < CURSOR_STROKE
                             || x > last - CURSOR_STROKE
                             || y > last - CURSOR_STROKE;
        final boolean corner = (x < CURSOR_ARM || x > last - CURSOR_ARM) && (y < CURSOR_ARM || y > last - CURSOR_ARM);
        return edge && corner;
    }

    /**
     * Returns the opacity of the highlight of the winning line: a light fill with a stronger border.
     *
     * @param x The column of the pixel in its cell.
     * @param y The row of the pixel in its cell.
     * @return The opacity, from {@code 0} to {@code 1}.
     */
    private static double highlight(int x, int y)
    {
        final int last = BoardView.CELL - 1;
        final boolean border = x == 0 || y == 0 || x == last || y == last;
        return (border ? WIN_BORDER_ALPHA : WIN_ALPHA) / 255.0;
    }

    /**
     * Returns a color with an opacity.
     *
     * @param color The color, packed {@code 0xAARRGGBB}; its alpha is replaced.
     * @param opacity The opacity, from {@code 0} to {@code 1}.
     * @return The packed color, {@code 0} when fully transparent.
     */
    private static int shade(int color, double opacity)
    {
        final int alpha = (int) Math.round(opacity * 255.0);
        return alpha == 0 ? 0 : alpha << ALPHA_SHIFT | color & RGB;
    }

    /**
     * Mixes two colors linearly.
     *
     * @param from The first color, packed {@code 0xRRGGBB}.
     * @param to The second color, packed {@code 0xRRGGBB}.
     * @param step The step, from {@code 0} to {@code steps}.
     * @param steps The steps from the first color to the second.
     * @return The mixed color, packed {@code 0xRRGGBB}.
     */
    private static int mix(int from, int to, int step, int steps)
    {
        int mixed = 0;
        for (final int shift : new int[]
        {
            RED_SHIFT, GREEN_SHIFT, 0
        })
        {
            final int a = from >> shift & 0xFF;
            final int b = to >> shift & 0xFF;
            mixed |= a + (b - a) * step / steps << shift;
        }
        return mixed;
    }

    /**
     * Fills a rectangle with a color.
     *
     * @param image The image.
     * @param left The left edge.
     * @param top The top edge.
     * @param width The width.
     * @param height The height.
     * @param color The color, packed {@code 0xAARRGGBB}.
     */
    private static void fill(PixelBuffer image, int left, int top, int width, int height, int color)
    {
        for (int y = top; y < top + height; y++)
        {
            for (int x = left; x < left + width; x++)
            {
                image.setPixel(x, y, color);
            }
        }
    }

    /**
     * Private constructor.
     */
    private TicTacToeAssets()
    {
        throw new UnsupportedOperationException();
    }
}
