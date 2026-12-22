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
package com.b3dgs.lionengine.edit;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonValue;

/**
 * Parsed JSON Pointer of RFC 6901: the path of a value inside a document (ADR-0332, REQ-EDIT-007).
 *
 * <p>
 * A pointer is {@code ""} (the root) or a sequence of {@code /} followed by a reference token; in a token,
 * {@code ~0} stands for {@code ~} and {@code ~1} for {@code /}, and a {@code ~} followed by anything else is an
 * error. Applied to an array, a token is an index, {@code 0} or a number without leading zero, or {@code -}, the
 * place after the last element; applied to an object, it is a member name. For example
 * {@code /traits/lionengine:movable/maxSpeed} or {@code /frames/3}.
 * </p>
 *
 * <p>
 * A pointer is read from its text ({@link #parse(String)}) or built from the root token by token
 * ({@link #child(String)}, {@link #child(int)}), which encodes them; {@link #find(JsonValue)} gives the value it names
 * in a document (ADR-0468).
 * </p>
 *
 * <p>
 * Immutable and thread-safe. Two pointers are equal when their texts are equal.
 * </p>
 *
 * @since 11.0.0
 */
public final class JsonPointer
{
    /** The pointer of the root, {@code ""}. */
    public static final JsonPointer ROOT = new JsonPointer("", List.of());
    /** Token of the place after the last element of an array. */
    public static final String END = "-";

    /** Separator before each token. */
    private static final char SEPARATOR = '/';
    /** Escape character of a token. */
    private static final char ESCAPE = '~';
    /** Escaped form of {@code ~}. */
    private static final char ESCAPED_TILDE = '0';
    /** Escaped form of {@code /}. */
    private static final char ESCAPED_SLASH = '1';
    /** Path of the root value, as in the JSON paths of {@code core}. */
    private static final String PATH_ROOT = "$";
    /** Opening of a quoted member name in a JSON path. */
    private static final String QUOTED_OPEN = "['";
    /** Closing of a quoted member name in a JSON path. */
    private static final String QUOTED_CLOSE = "']";
    /** Escape character inside a quoted member name of a JSON path. */
    private static final char PATH_ESCAPE = '\\';
    /** Quote of a quoted member name of a JSON path. */
    private static final char QUOTE = '\'';
    /** Largest number of digits read as an index: nine always fit an {@code int}. */
    private static final int MAX_INDEX_DIGITS = 9;
    /** Error start: the text does not start with a separator. */
    private static final String ERROR_START = "Invalid JSON Pointer, not empty and not starting with /: ";
    /** Error start: an escape is neither {@code ~0} nor {@code ~1}. */
    private static final String ERROR_ESCAPE = "Invalid JSON Pointer, ~ not followed by 0 or 1: ";

    /**
     * Parses a pointer.
     *
     * @param text The pointer text, {@code ""} for the root (never {@code null}).
     * @return The pointer.
     * @throws IllegalArgumentException If the text is {@code null} or not a valid pointer.
     */
    public static JsonPointer parse(String text)
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Pointer must not be null");
        }
        final String error = validate(text);
        if (error != null)
        {
            throw new IllegalArgumentException(error);
        }
        return new JsonPointer(text, decode(text));
    }

    /**
     * Checks the text of a pointer.
     *
     * @param text The text (never {@code null}).
     * @return The error message, {@code null} if the text is a valid pointer.
     */
    static String validate(String text)
    {
        String error = null;
        if (!text.isEmpty() && text.charAt(0) != SEPARATOR)
        {
            error = ERROR_START + text;
        }
        final int length = text.length();
        for (int i = 0; error == null && i < length; i++)
        {
            if (text.charAt(i) == ESCAPE && !isEscaped(text, i + 1))
            {
                error = ERROR_ESCAPE + text;
            }
        }
        return error;
    }

    /**
     * Reads a token as an array index.
     *
     * @param token The token.
     * @return The index, {@code -1} if the token is not an index ({@code 0} or digits without leading zero),
     *         {@link Integer#MAX_VALUE} for an index of more than nine digits, past the end of any array.
     */
    static int toIndex(String token)
    {
        final int length = token.length();
        boolean digits = length > 0 && (length == 1 || token.charAt(0) != '0');
        for (int i = 0; digits && i < length; i++)
        {
            final char c = token.charAt(i);
            digits = c >= '0' && c <= '9';
        }
        int index = -1;
        if (digits)
        {
            index = length > MAX_INDEX_DIGITS ? Integer.MAX_VALUE : Integer.parseInt(token);
        }
        return index;
    }

    /**
     * Appends a token to a JSON path: {@code [index]} for an index, {@code .name} for a member name that is an ASCII
     * identifier, {@code ['name']} otherwise (with {@code \} before a quote or a backslash), as {@code core} writes
     * the paths of its errors.
     *
     * @param path The path to complete.
     * @param token The token.
     * @param index {@code true} to write the token as an array index.
     */
    static void appendToken(StringBuilder path, String token, boolean index)
    {
        if (index)
        {
            path.append('[').append(token).append(']');
        }
        else if (isIdentifier(token))
        {
            path.append('.').append(token);
        }
        else
        {
            path.append(QUOTED_OPEN);
            final int length = token.length();
            for (int i = 0; i < length; i++)
            {
                final char c = token.charAt(i);
                if (c == QUOTE || c == PATH_ESCAPE)
                {
                    path.append(PATH_ESCAPE);
                }
                path.append(c);
            }
            path.append(QUOTED_CLOSE);
        }
    }

    /**
     * Starts a JSON path at the root.
     *
     * @return The path {@code $}, to complete.
     */
    static StringBuilder startPath()
    {
        return new StringBuilder(PATH_ROOT);
    }

    /**
     * Tells whether the character after a {@code ~} makes a valid escape.
     *
     * @param text The pointer text.
     * @param index The index of the character after the {@code ~}.
     * @return {@code true} for {@code 0} and {@code 1}.
     */
    private static boolean isEscaped(String text, int index)
    {
        boolean escaped = false;
        if (index < text.length())
        {
            final char c = text.charAt(index);
            escaped = c == ESCAPED_TILDE || c == ESCAPED_SLASH;
        }
        return escaped;
    }

    /**
     * Decodes the tokens of a valid pointer.
     *
     * @param text The pointer text, valid.
     * @return The decoded tokens, in order.
     */
    private static List<String> decode(String text)
    {
        final List<String> tokens = new ArrayList<>();
        final int length = text.length();
        final StringBuilder token = new StringBuilder();
        int i = 1;
        while (i <= length)
        {
            if (i == length || text.charAt(i) == SEPARATOR)
            {
                tokens.add(token.toString());
                token.setLength(0);
            }
            else if (text.charAt(i) == ESCAPE)
            {
                i++;
                token.append(text.charAt(i) == ESCAPED_TILDE ? ESCAPE : SEPARATOR);
            }
            else
            {
                token.append(text.charAt(i));
            }
            i++;
        }
        return List.copyOf(tokens);
    }

    /**
     * Appends an encoded token to the text of a pointer.
     *
     * @param pointer The text to complete.
     * @param token The decoded token.
     * @return The text: a {@code /} then the token, {@code ~} as {@code ~0} and {@code /} as {@code ~1}.
     */
    private static String encode(StringBuilder pointer, String token)
    {
        pointer.append(SEPARATOR);
        final int length = token.length();
        for (int i = 0; i < length; i++)
        {
            final char c = token.charAt(i);
            switch (c)
            {
                case ESCAPE -> pointer.append(ESCAPE).append(ESCAPED_TILDE);
                case SEPARATOR -> pointer.append(ESCAPE).append(ESCAPED_SLASH);
                default -> pointer.append(c);
            }
        }
        return pointer.toString();
    }

    /**
     * Finds the value a token names in another.
     *
     * @param value The value.
     * @param token The decoded token.
     * @return The member of an object, the element of an array, {@code null} if there is none.
     */
    private static JsonValue find(JsonValue value, String token)
    {
        JsonValue found = null;
        if (value.getKind() == JsonValue.Kind.OBJECT)
        {
            found = value.asObject().get(token);
        }
        else if (value.getKind() == JsonValue.Kind.ARRAY)
        {
            final int index = toIndex(token);
            if (index >= 0 && index < value.asArray().size())
            {
                found = value.asArray().get(index);
            }
        }
        return found;
    }

    /**
     * Tells whether a member name is an ASCII identifier: a letter or {@code _}, then letters, digits or {@code _}.
     *
     * @param name The member name.
     * @return {@code true} if the name can follow a dot in a JSON path.
     */
    private static boolean isIdentifier(String name)
    {
        final int length = name.length();
        boolean identifier = length > 0 && !isDigit(name.charAt(0));
        for (int i = 0; identifier && i < length; i++)
        {
            final char c = name.charAt(i);
            identifier = isLetter(c) || isDigit(c) || c == '_';
        }
        return identifier;
    }

    /**
     * Tells whether a character is an ASCII letter.
     *
     * @param c The character.
     * @return {@code true} for {@code a-z} and {@code A-Z}.
     */
    private static boolean isLetter(char c)
    {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }

    /**
     * Tells whether a character is an ASCII digit.
     *
     * @param c The character.
     * @return {@code true} for {@code 0-9}.
     */
    private static boolean isDigit(char c)
    {
        return c >= '0' && c <= '9';
    }

    /** Pointer text, as given. */
    private final String text;
    /** Decoded tokens, in order; unmodifiable. */
    private final List<String> tokens;

    /**
     * Creates a pointer.
     *
     * @param text The pointer text.
     * @param tokens The decoded tokens, unmodifiable.
     */
    private JsonPointer(String text, List<String> tokens)
    {
        this.text = text;
        this.tokens = tokens;
    }

    /**
     * Returns the text of the pointer.
     *
     * @return The text, {@code ""} for the root (never {@code null}).
     */
    public String getText()
    {
        return text;
    }

    /**
     * Returns the decoded tokens: {@code /a~1b/c~0d} gives {@code a/b} and {@code c~d}.
     *
     * @return The tokens, in order, empty for the root; unmodifiable (never {@code null}).
     */
    public List<String> getTokens()
    {
        return tokens;
    }

    /**
     * Tells whether this pointer is the root pointer {@code ""}.
     *
     * @return {@code true} for the root.
     */
    public boolean isRoot()
    {
        return tokens.isEmpty();
    }

    /**
     * Returns the JSON path of the pointer, in the syntax of the errors of {@code core}: {@code $}, then
     * {@code [index]} for a token that is an array index ({@code 0} or digits without leading zero), {@code .name}
     * or {@code ['name']} for any other token. Without the document the pointer cannot tell an index from a member
     * whose name is made of digits; an {@link EditDocument} names the exact path in its errors.
     *
     * @return The JSON path, {@code $} for the root (never {@code null}); for example
     *         {@code $.traits['lionengine:movable'].maxSpeed} for {@code /traits/lionengine:movable/maxSpeed}.
     */
    public String getPath()
    {
        final StringBuilder path = startPath();
        final int count = tokens.size();
        for (int i = 0; i < count; i++)
        {
            final String token = tokens.get(i);
            appendToken(path, token, toIndex(token) >= 0);
        }
        return path.toString();
    }

    /**
     * Tells whether this pointer is a proper prefix of another: the other names a value inside the one this pointer
     * names.
     *
     * @param other The other pointer.
     * @return {@code true} if every token of this pointer starts the other, which has more tokens.
     */
    boolean isProperPrefixOf(JsonPointer other)
    {
        final int count = tokens.size();
        boolean prefix = count < other.tokens.size();
        for (int i = 0; prefix && i < count; i++)
        {
            prefix = tokens.get(i).equals(other.tokens.get(i));
        }
        return prefix;
    }

    /**
     * Returns the pointer of a member of the object, or of an element of the array, this pointer names.
     *
     * @param token The decoded token (never {@code null}): a member name, an index, or {@link #END}; {@code ~} and
     *            {@code /} are encoded in the text of the pointer.
     * @return The pointer one token longer.
     * @throws IllegalArgumentException If {@code token} is {@code null}.
     */
    public JsonPointer child(String token)
    {
        if (token == null)
        {
            throw new IllegalArgumentException("Token must not be null");
        }
        final List<String> longer = new ArrayList<>(tokens.size() + 1);
        longer.addAll(tokens);
        longer.add(token);
        return new JsonPointer(encode(new StringBuilder(text), token), List.copyOf(longer));
    }

    /**
     * Returns the pointer of an element of the array this pointer names.
     *
     * @param index The index of the element, at least {@code 0}.
     * @return The pointer one token longer.
     * @throws IllegalArgumentException If the index is negative.
     */
    public JsonPointer child(int index)
    {
        if (index < 0)
        {
            throw new IllegalArgumentException("Index must not be negative: " + index);
        }
        return child(Integer.toString(index));
    }

    /**
     * Finds the value this pointer names in a document. Allocates nothing.
     *
     * @param root The root of the document (never {@code null}).
     * @return The value, the root itself for the root pointer; {@code null} if a member or an element on the way does
     *         not exist, {@link #END} included.
     * @throws IllegalArgumentException If {@code root} is {@code null}.
     */
    public JsonValue find(JsonValue root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        JsonValue value = root;
        final int count = tokens.size();
        for (int i = 0; value != null && i < count; i++)
        {
            value = find(value, tokens.get(i));
        }
        return value;
    }

    /**
     * Returns the pointer of a sibling: this pointer with its last token replaced.
     *
     * @param token The new last token, decoded.
     * @return The pointer.
     */
    JsonPointer withLast(String token)
    {
        final int last = tokens.size() - 1;
        return new JsonPointer(text.substring(0, text.lastIndexOf(SEPARATOR)), tokens.subList(0, last)).child(token);
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final JsonPointer other && text.equals(other.text);
    }

    @Override
    public int hashCode()
    {
        return text.hashCode();
    }

    /**
     * Returns the text of the pointer.
     *
     * @return The text, as {@link #getText()}.
     */
    @Override
    public String toString()
    {
        return text;
    }
}
