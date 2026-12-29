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
package com.b3dgs.lionengine.text;

import java.util.Arrays;

/**
 * Properties of the characters read by the bidirectional algorithm, from the Unicode Character Database 15.0: the class
 * of each character, the pairs of brackets and the mirrored characters. They are in the engine, so that a text has the
 * same order on every platform.
 */
final class BidiClasses
{
    /** Left-to-right letter. */
    static final int L = 0;
    /** Right-to-left letter. */
    static final int R = 1;
    /** Right-to-left letter of the Arabic scripts. */
    static final int AL = 2;
    /** European digit. */
    static final int EN = 3;
    /** Sign between or before European digits. */
    static final int ES = 4;
    /** Mark of European digits, such as a currency. */
    static final int ET = 5;
    /** Arabic digit. */
    static final int AN = 6;
    /** Separator of the digits. */
    static final int CS = 7;
    /** Mark over or under a letter. */
    static final int NSM = 8;
    /** Character without effect. */
    static final int BN = 9;
    /** End of a paragraph. */
    static final int B = 10;
    /** Tabulation. */
    static final int S = 11;
    /** Space. */
    static final int WS = 12;
    /** Other neutral character. */
    static final int ON = 13;
    /** Start of a left-to-right part. */
    static final int LRE = 14;
    /** Start of a part read as left-to-right letters. */
    static final int LRO = 15;
    /** Start of a right-to-left part. */
    static final int RLE = 16;
    /** Start of a part read as right-to-left letters. */
    static final int RLO = 17;
    /** End of a part. */
    static final int PDF = 18;
    /** Start of a left-to-right isolated part. */
    static final int LRI = 19;
    /** Start of a right-to-left isolated part. */
    static final int RLI = 20;
    /** Start of an isolated part of the direction of its first letter. */
    static final int FSI = 21;
    /** End of an isolated part. */
    static final int PDI = 22;

    /** Classes of the characters in order: a letter from {@code A} for {@link #L}, then their count if above one. */
    private static final String CLASSES = "J9LKLMKJeK3LMN2F3N5EHEH2DaHN6AqN6AqN4J6KJqHNF4N4AN2JN2F2D2NAN3DAN5AnNA"
                                            + "vNAchN2A7NeA2NeA5N9ANhI34A4N2A8NA5N2ANA32NA3wI7A74NA2N2FBI19BIBI2BI2BI"
                                            + "B1kG6N2CF2CHCN2IbC1cIlGaFG2C3IC2tI7GNI6C2I2NI4C2DaCnICuIrC2jIbCfB17I9B"
                                            + "2N4B3IBoI4BI9BI3BI5B17I3B4C1cG2C6I8C16IoGIwA1jIAIA4I8A4IA3I7AaI2AtIA1m"
                                            + "IA4I4A8IAkI2AeF2A7FA2IA2I2A1lIA4I2A4I2A2I3A3IAuI2A3IAbI2A1lIA4I5AI2A4I"
                                            + "AkI2AdFA8I6AIA1mIA2IAI4A8IA7I2AbI2AuIA1pIAcIA11N6FNA5IA3IA1jIAI3A5I3AI"
                                            + "4A7I2AbI2AkN7A2IA1mIAfI2AkI2AsI2A1lI2A4I4A8IAkI2AtIA20IA7I3AIA2iIA2I7A"
                                            + "4FA7I8A2qIA2I9AbI7A21I2ArIAIAIN4A1fIeAI5AI2A5IbAI10A9IA2uI4AI6AI2A2I2A"
                                            + "pI2A4I3AgI4AdIA2I2A6IAfIAjjI3A1cNaA2uNAhrMAqN2A39I3AtI2AuI2AuI2A1sI2AI"
                                            + "7A8IA2IbA7FAIAiNaA6NbI3JIA39I2AyIA3aI3A4I2A9IA6I3A4NA3N2A48NyAnI2A2IA1"
                                            + "mIAI7AIAIA2I8A6IaA2IA1cIvA1dI4A1cIAI5AIA5IA14I9AcI2AwI4A2I2AI3A1kIAI2A"
                                            + "3IAI3A1mI8A2I2A48I3AIdAI7A4IA6IA3I2A5iI1sAcdNAN3AbN3AdN3AdN3AdN2AMbJ3A"
                                            + "BNoMKOQSPRHF5NfHNqMJ6TUVWJ6DA3D6E2N3ADaE2N3AhF1cIxAfN2AN4AN2AaNAN3A5N6"
                                            + "ANANANA4FAbN2A4N5A5N4A2NgA15N3A4N3mEFN82A1xNqAN41ApNbAlN14DkA26NciAN9f"
                                            + "A74NhgA2NwAN2xA6dN6A4I3A7N7A3jIA2oIwN2mAyNqAN2hAcN5yAqNcA4MN4A3NpA9I4A"
                                            + "2NA5N2A5N3A2hI2N2A3NA2iNA5gN10A1lN2A1dNgAsN3A1eNfAcN4A4nN4A2rN2AvNA534"
                                            + "N1sAh3kN1jA92N3A2nI4NIaN2AuI2A28I2AeNyA2uNA3dIA3IA4IApI2AN4IAbF2A1mN4A"
                                            + "24I2AqIiAdIA12I8ApIbA1aI3A1cIA2I4A2I2A13IA1vI6A2I2A2I2AcIA8IA1bIA1fIAI"
                                            + "3A2I2A5I2AIA16I2A8IA37N2A3dIA2IA4IAfn3BIBaEB12CdqNiC3jNJwCdN3IgNaA6IgN"
                                            + "wHNHANHN9FN2E2N3ANF2NA4C3zJAN2F3N5EHEH2DaHN6AqN6AqNbA3eF2N3F2AN7AJ9N5J"
                                            + "2A75NA1qN25A3NdA3NA2kIA6aIDrA3eI5Aw5B7zNB69I3BI2B5I4B14I3B4IB4lI2B2aN7"
                                            + "BcgC10I4C8GaC6B80GvB18I2BjC1pI3B1cCmIbCvBiI4B3eAIA1iIfAbNkAaIA2I2AaI3A"
                                            + "1dI4A2I2A7IA1pI3A10I5AI8A1qIAcI2A1gI9AaI4A2IA2nI3A2IAI2A6IA2IA4dIA3I8A"
                                            + "lI2A1lI2A3IA11I7A3I5A5fI8A2I3AIAnIA2cI6AIA4I2AI2A6mI4A6I2AI2ArI2A2dI8A"
                                            + "2IAI2AvNdA1qIAIA2I6AIA2tI3A2I4AI5A77I9AI2A74I2AIA4IA40I4A2I2A4IAwI6A2I"
                                            + "2A14I6A2I4A8IA9I6A2I3A1aIdAI2AbaI7AI6A2cImA2I7AI2AI2A3eI6A3IAI2AI7AIA2"
                                            + "0I2A3IAIA9nI2AbI2A1gI5A5IAIA42N8F4NhA40eIA6IfAasaI5A1nI7At4IA1rI4A27NA"
                                            + "IAf5kI2AJ4A3mkI1aA2InAf4I3A9J8I8A2I7AuI4A1nN2AlN1uI3NA56N2fAp0NA1lNA1l"
                                            + "NA1lNA1lNAaD1eAe8I1jA4I1eA8IAeIAmI5AIfA11sI7AIhA2I7AI2AI5A2sIA4gI7AafI"
                                            + "A1pI4AfFAdoI4AlsB5sI7B31I7BmdC28B1sC28B4wC6oN2CeB74N18A4N2sAcNfA2NfANf"
                                            + "AN11AaDbN5AvNA1mN6A1pNA4yN6A4aNrcA4NhA3NdA3N3bA4N2nA6NcA4NAfNcA4N1kA8N"
                                            + "aA6N14A8NuA2N2A26N9gAcNeA2NdA3N9A7N1aAN7A8NeA4N9A7N9A7N43AN1jA11DaAskJ"
                                            + "2";
    /** Opening brackets, each before its closing one. */
    private static final String BRACKETS = "()[]{}༺༻༼༽᚛᚜⁅⁆⁽⁾₍₎⌈⌉⌊⌋〈〉❨❩❪❫❬❭❮❯❰❱❲❳❴❵⟅⟆⟦⟧⟨⟩⟪⟫⟬⟭⟮⟯⦃⦄⦅⦆⦇⦈⦉⦊⦋⦌"
                                            + "⦍⦐⦏⦎⦑⦒⦓⦔⦕⦖⦗⦘⧘⧙⧚⧛⧼⧽⸢⸣⸤⸥⸦⸧⸨⸩⹕⹖⹗⹘⹙⹚⹛⹜〈〉《》「」『』【】〔〕〖〗〘〙〚〛﹙﹚﹛﹜﹝﹞（）"
                                            + "［］｛｝｟｠｢｣";
    /** Characters whose picture is the mirror of the other one, in pairs. */
    private static final String MIRRORS = "()<>[]{}«»༺༻༼༽᚛᚜‹›⁅⁆⁽⁾₍₎∈∋∉∌∊∍∕⧵∟⯾∠⦣∡⦛∢⦠∤⫮∼∽≃⋍≅≌≒≓≔≕≤≥≦≧≨≩≪"
                                            + "≫≮≯≰≱≲≳≴≵≶≷≸≹≺≻≼≽≾≿⊀⊁⊂⊃⊄⊅⊆⊇⊈⊉⊊⊋⊏⊐⊑⊒⊘⦸⊢⊣⊦⫞⊨⫤⊩⫣⊫⫥⊰⊱⊲⊳⊴⊵⊶⊷⊸⟜⋉⋊"
                                            + "⋋⋌⋐⋑⋖⋗⋘⋙⋚⋛⋜⋝⋞⋟⋠⋡⋢⋣⋤⋥⋦⋧⋨⋩⋪⋫⋬⋭⋰⋱⋲⋺⋳⋻⋴⋼⋶⋽⋷⋾⌈⌉⌊⌋〈〉❨❩❪❫❬❭❮❯❰❱❲❳❴"
                                            + "❵⟃⟄⟅⟆⟈⟉⟋⟍⟕⟖⟝⟞⟢⟣⟤⟥⟦⟧⟨⟩⟪⟫⟬⟭⟮⟯⦃⦄⦅⦆⦇⦈⦉⦊⦋⦌⦍⦐⦎⦏⦑⦒⦓⦔⦕⦖⦗⦘⦤⦥⦨⦩⦪⦫⦬⦭⦮⦯"
                                            + "⧀⧁⧄⧅⧏⧐⧑⧒⧔⧕⧘⧙⧚⧛⧨⧩⧸⧹⧼⧽⨫⨬⨭⨮⨴⨵⨼⨽⩤⩥⩹⩺⩻⩼⩽⩾⩿⪀⪁⪂⪃⪄⪅⪆⪇⪈⪉⪊⪋⪌⪍⪎⪏⪐⪑⪒⪓⪔⪕"
                                            + "⪖⪗⪘⪙⪚⪛⪜⪝⪞⪟⪠⪡⪢⪦⪧⪨⪩⪪⪫⪬⪭⪯⪰⪱⪲⪳⪴⪵⪶⪷⪸⪹⪺⪻⪼⪽⪾⪿⫀⫁⫂⫃⫄⫅⫆⫇⫈⫉⫊⫋⫌⫍⫎⫏⫐⫑⫒⫓⫔"
                                            + "⫕⫖⫬⫭⫷⫸⫹⫺⸂⸃⸄⸅⸉⸊⸌⸍⸜⸝⸠⸡⸢⸣⸤⸥⸦⸧⸨⸩⹕⹖⹗⹘⹙⹚⹛⹜〈〉《》「」『』【】〔〕〖〗〘〙〚〛﹙﹚﹛﹜﹝"
                                            + "﹞﹤﹥（）＜＞［］｛｝｟｠｢｣";
    /** Blocks of the right-to-left letters and of the marks of direction, their first and last characters. */
    private static final int[] ORDERED =
    {
        0x0590, 0x08FF, 0x200E, 0x200F, 0x202A, 0x202E, 0x2066, 0x2069, 0xD802, 0xD803, 0xD83A, 0xD83B, 0xFB1D, 0xFDFF,
        0xFE70, 0xFEFC
    };
    /** Base of the counts. */
    private static final int BASE = 36;
    /** First character of each group of characters of one class. */
    private static final int[] STARTS = new int[CLASSES.length()];
    /** Class of each group. */
    private static final byte[] VALUES = new byte[CLASSES.length()];
    /** Number of groups. */
    private static final int COUNT = readGroups();
    /** Mirrored characters, by code. */
    private static final char[] MIRRORED = createMirrored();

    /**
     * Reads the groups of characters.
     *
     * @return Their count.
     */
    private static int readGroups()
    {
        int count = 0;
        int character = 0;
        int index = 0;
        while (index < CLASSES.length())
        {
            STARTS[count] = character;
            VALUES[count] = (byte) (CLASSES.charAt(index) - 'A');
            index++;
            int length = 0;
            while (index < CLASSES.length() && !isClass(CLASSES.charAt(index)))
            {
                length = length * BASE + Character.digit(CLASSES.charAt(index), BASE);
                index++;
            }
            character += Math.max(1, length);
            count++;
        }
        return count;
    }

    /**
     * Tells whether a character of the classes is a class.
     *
     * @param character The character.
     * @return {@code true} for a class, {@code false} for a digit of a count.
     */
    private static boolean isClass(char character)
    {
        return character >= 'A' && character <= 'Z';
    }

    /**
     * Sorts the mirrored characters.
     *
     * @return The characters.
     */
    private static char[] createMirrored()
    {
        final char[] mirrored = MIRRORS.toCharArray();
        Arrays.sort(mirrored);
        return mirrored;
    }

    /**
     * Returns the class of a character.
     *
     * @param codePoint The character.
     * @return Its class.
     */
    static int get(int codePoint)
    {
        final int index = Arrays.binarySearch(STARTS, 0, COUNT, codePoint);
        return VALUES[index < 0 ? -index - 2 : index];
    }

    /**
     * Tells whether a character is neither right-to-left nor a mark of direction.
     *
     * @param character The character.
     * @return {@code true} if it has no effect on a left-to-right text.
     */
    static boolean isPlain(char character)
    {
        boolean plain = true;
        for (int i = 0; i < ORDERED.length && plain; i += 2)
        {
            plain = character < ORDERED[i] || character > ORDERED[i + 1];
        }
        return plain;
    }

    /**
     * Returns the closing bracket of an opening one.
     *
     * @param character The character.
     * @return Its closing bracket, {@code 0} if the character is no opening bracket.
     */
    static char getClosing(char character)
    {
        final int index = BRACKETS.indexOf(character);
        return index >= 0 && index % 2 == 0 ? BRACKETS.charAt(index + 1) : 0;
    }

    /**
     * Tells whether a character is a closing bracket.
     *
     * @param character The character.
     * @return {@code true} if it is one.
     */
    static boolean isClosing(char character)
    {
        return BRACKETS.indexOf(character) % 2 == 1;
    }

    /**
     * Returns the character drawn in a right-to-left part.
     *
     * @param character The character.
     * @return Its mirrored character, itself if it has none.
     */
    static char getMirror(char character)
    {
        char mirror = character;
        if (Arrays.binarySearch(MIRRORED, character) >= 0)
        {
            mirror = MIRRORS.charAt(MIRRORS.indexOf(character) ^ 1);
        }
        return mirror;
    }

    /**
     * Private constructor.
     */
    private BidiClasses()
    {
        throw new UnsupportedOperationException();
    }
}
