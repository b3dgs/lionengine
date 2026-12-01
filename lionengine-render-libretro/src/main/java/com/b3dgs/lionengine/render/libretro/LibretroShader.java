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
package com.b3dgs.lionengine.render.libretro;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A libretro GLSL shader file, read and checked by the loader (ADR-0135, REQ-FILTER-008).
 *
 * <p>
 * The file holds both stages, the vertex one under a preprocessor test of {@code VERTEX} and the fragment one under a
 * test of {@code FRAGMENT}. Its {@code #pragma parameter NAME "Description" DEFAULT MINIMUM MAXIMUM [STEP]} lines
 * declare its parameters (the description and the step are not kept). A {@code #version} line names {@code 100},
 * {@code 110}, {@code 120} or {@code 130} without profile: the backend replaces it with the version of its context.
 * Refused, naming the line: another version, an {@code #include} line, a malformed parameter line, a file without one
 * of the stages, and an input other than the source of the pass, the previous pass and the original frame (a pass
 * named by its number or alias, {@code PassPrev<k>} other than the previous pass and the original frame, a previous
 * frame {@code Prev<k>}, the slang names {@code PassFeedback<k>} and {@code OrigHistory<k>}). Comments are ignored,
 * except that a parameter line is read wherever it is, as libretro does.
 * </p>
 */
final class LibretroShader
{
    /** A parameter line; spaces and tabs separate the words of the lines. */
    private static final Pattern PARAMETER = Pattern.compile("^[ \\t]*#[ \\t]*pragma[ \\t]+parameter\\b(.*)$");
    /** The fields of a parameter line: name, quoted description, values. */
    private static final Pattern PARAMETER_FIELDS = Pattern.compile("^[ \\t]+([^ \\t\"]+)[ \\t]+\"[^\"]*\""
                                                                    + "[ \\t]+([^ \\t].*)$");
    /** A version line: the text after {@code #version}. */
    private static final Pattern VERSION = Pattern.compile("^[ \\t]*#[ \\t]*version\\b(.*)$");
    /** An include line. */
    private static final Pattern INCLUDE = Pattern.compile("^[ \\t]*#[ \\t]*include\\b");
    /** A test of a stage. */
    private static final Pattern STAGE = Pattern.compile("^[ \\t]*#[ \\t]*(?:if|ifdef|elif)\\b"
                                                         + ".*\\b(VERTEX|FRAGMENT)\\b");
    /** Suffixes of the uniforms and attributes of an input. */
    private static final String SUFFIXES = "(Texture|TextureSize|InputSize|TexCoord)\\b";
    /** A uniform or attribute of an input: family, number, suffix. */
    private static final Pattern INPUT = Pattern.compile("\\b(PassPrev|PassFeedback|OrigHistory|Pass|Prev)(\\d*)"
                                                         + SUFFIXES);
    /** Separator of the values of a parameter line. */
    private static final Pattern SPACES = Pattern.compile("[ \\t]+");
    /** Accepted versions. */
    private static final Set<String> VERSIONS = Set.of("100", "110", "120", "130");
    /** Family of the passes counted back. */
    private static final String PASS_PREV = "PassPrev";
    /** Family of the passes counted from the first one. */
    private static final String PASS = "Pass";
    /** Values of a parameter line without step. */
    private static final int VALUES = 3;
    /** Values of a parameter line with its step. */
    private static final int VALUES_STEP = 4;
    /** Index of the maximum in the values of a parameter line. */
    private static final int MAXIMUM = 2;
    /** Longest number of a pass, in digits. */
    private static final int DIGITS = 6;
    /** Stage of the vertex shader. */
    private static final String VERTEX = "VERTEX";
    /** Error of a malformed parameter line. */
    private static final String ERROR_PARAMETER = "Malformed #pragma parameter line";
    /** Error of a refused version. */
    private static final String ERROR_VERSION = "Unsupported #version, 100 to 130 expected: ";
    /** Error of an include line. */
    private static final String ERROR_INCLUDE = "Unsupported #include";
    /** Error of a missing stage. */
    private static final String ERROR_STAGE = "No stage tested with #if defined(VERTEX) and #elif defined(FRAGMENT)";
    /** Error of a refused input. */
    private static final String ERROR_INPUT = "Unsupported input, only the source, the previous pass and the original"
                                              + " frame: ";

    /**
     * Reads and checks a shader file.
     *
     * @param resources The resources holding the file.
     * @param file The file.
     * @return The shader.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws LibretroException If a line is refused.
     */
    static LibretroShader read(Resources resources, ResourceKey file)
    {
        return new LibretroShader(file, LibretroText.read(resources, file));
    }

    /**
     * Reads a parameter line.
     *
     * @param fields The text after {@code #pragma parameter}.
     * @param file The file.
     * @param line The line, from {@code 1}.
     * @return The parameter.
     * @throws LibretroException If the line is malformed or the parameter is refused.
     */
    private static FilterParameter parameter(String fields, ResourceKey file, int line)
    {
        final Matcher matcher = PARAMETER_FIELDS.matcher(fields);
        final String[] values = matcher.matches() ? SPACES.split(matcher.group(2).trim()) : new String[0];
        if (values.length != VALUES && values.length != VALUES_STEP)
        {
            throw new LibretroException(ERROR_PARAMETER, file, line);
        }
        try
        {
            return new FilterParameter(matcher.group(1),
                                       Float.parseFloat(values[0]),
                                       Float.parseFloat(values[1]),
                                       Float.parseFloat(values[MAXIMUM]));
        }
        catch (final IllegalArgumentException exception)
        {
            throw new LibretroException(ERROR_PARAMETER, file, line, exception);
        }
    }

    /**
     * Tells whether the text after {@code #version} names an accepted version.
     *
     * @param text The text after {@code #version}, without comment.
     * @return {@code true} for {@code 100}, {@code 110}, {@code 120} or {@code 130} alone, without profile.
     */
    private static boolean isAccepted(String text)
    {
        final String[] words = SPACES.split(text.trim());
        return words.length == 1 && VERSIONS.contains(words[0]);
    }

    /**
     * Tells whether an input of the libretro families may be read by a pass.
     *
     * @param family The family: {@code PassPrev}, {@code Pass}, {@code Prev}, {@code PassFeedback} or
     *            {@code OrigHistory}.
     * @param number The number after the family, empty for none.
     * @param pass The number of the pass, from {@code 1}.
     * @return {@code true} for {@code PassPrev1}, {@code PassPrev<pass>}, {@code Pass<pass-1>} from the second pass,
     *         and a family of passes without number (not a libretro name).
     */
    private static boolean isAllowed(String family, String number, int pass)
    {
        final boolean passes = PASS_PREV.equals(family) || PASS.equals(family);
        boolean allowed = passes && number.isEmpty();
        if (passes && !number.isEmpty() && number.length() <= DIGITS)
        {
            final int index = Integer.parseInt(number);
            allowed = PASS_PREV.equals(family) ? index == 1 || index == pass : index > 0 && index == pass - 1;
        }
        return allowed;
    }

    /** The file. */
    private final ResourceKey file;
    /** The lines without comments. */
    private final List<String> code;
    /** The declared parameters, in their order, with their line. */
    private final List<LibretroDeclaration> parameters = new ArrayList<>();

    /**
     * Creates a shader from its lines.
     *
     * @param file The file.
     * @param lines The lines.
     * @throws LibretroException If a line is refused.
     */
    LibretroShader(ResourceKey file, List<String> lines)
    {
        this.file = file;
        code = LibretroText.withoutComments(lines);
        for (int i = 0; i < lines.size(); i++)
        {
            final Matcher matcher = PARAMETER.matcher(lines.get(i));
            if (matcher.matches())
            {
                parameters.add(new LibretroDeclaration(parameter(matcher.group(1), file, i + 1), file, i + 1));
            }
        }
        checkDirectives();
    }

    /**
     * Checks the version and include lines and the tests of the stages.
     *
     * @throws LibretroException If a line is refused or a stage is missing.
     */
    private void checkDirectives()
    {
        boolean vertex = false;
        boolean fragment = false;
        for (int i = 0; i < code.size(); i++)
        {
            final String line = code.get(i);
            final Matcher version = VERSION.matcher(line);
            if (version.matches() && !isAccepted(version.group(1)))
            {
                throw new LibretroException(ERROR_VERSION + line.trim(), file, i + 1);
            }
            if (INCLUDE.matcher(line).find())
            {
                throw new LibretroException(ERROR_INCLUDE, file, i + 1);
            }
            final Matcher stage = STAGE.matcher(line);
            if (stage.find())
            {
                vertex |= VERTEX.equals(stage.group(1));
                fragment |= !VERTEX.equals(stage.group(1));
            }
        }
        if (!vertex || !fragment)
        {
            throw new LibretroException(ERROR_STAGE, file, Math.max(1, code.size()));
        }
    }

    /**
     * Returns the file.
     *
     * @return The file.
     */
    ResourceKey getFile()
    {
        return file;
    }

    /**
     * Returns the declared parameters.
     *
     * @return The parameters, in their order, with their line (unmodifiable).
     */
    List<LibretroDeclaration> getParameters()
    {
        return Collections.unmodifiableList(parameters);
    }

    /**
     * Checks that the shader, run as a pass, reads only the source, the previous pass and the original frame.
     *
     * @param pass The number of the pass, from {@code 1}.
     * @param others The aliases of the other passes than the previous one.
     * @throws LibretroException If another input is read.
     */
    void checkInputs(int pass, List<String> others)
    {
        final List<Pattern> aliases = new ArrayList<>(others.size());
        for (int i = 0; i < others.size(); i++)
        {
            aliases.add(Pattern.compile("\\b" + Pattern.quote(others.get(i)) + SUFFIXES));
        }
        for (int i = 0; i < code.size(); i++)
        {
            final String line = code.get(i);
            final Matcher input = INPUT.matcher(line);
            while (input.find())
            {
                if (!isAllowed(input.group(1), input.group(2), pass))
                {
                    throw new LibretroException(ERROR_INPUT + input.group(), file, i + 1);
                }
            }
            for (int j = 0; j < aliases.size(); j++)
            {
                final Matcher alias = aliases.get(j).matcher(line);
                if (alias.find())
                {
                    throw new LibretroException(ERROR_INPUT + alias.group(), file, i + 1);
                }
            }
        }
    }
}
