package com.example.app.quiz;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pravila za pitanja s upisom odgovora: kako se upisani odgovor uspoređuje s točnim i kako se točan
 * odgovor prikazuje natjecateljima (crtica za svako slovo, bez otkrivanja odgovora).
 */
public final class TextAnswers {

    /** Znak koji u maski zamjenjuje jedno slovo ili znamenku. */
    public static final char HIDDEN = '_';

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private TextAnswers() {}

    /**
     * Jesu li dva odgovora jednaka. Ne razlikuju se velika i mala slova, razmaci oko i unutar odgovora
     * ni dijakritici (natjecatelji često tipkaju na mobitelu bez hrvatskih slova): "Čakovec" = "cakovec".
     */
    public static boolean matches(String given, String correct) {
        return given != null && normalize(given).equals(normalize(correct));
    }

    static String normalize(String s) {
        String withoutMarks = MARKS.matcher(Normalizer.normalize(s.strip(), Normalizer.Form.NFD)).replaceAll("");
        // Đ se u Unicodeu ne rastavlja na D i kvačicu, pa ga treba zamijeniti posebno.
        String plain = withoutMarks.replace('đ', 'd').replace('Đ', 'D');
        return SPACES.matcher(plain).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    /**
     * Maska točnog odgovora: svako slovo i znamenka postaje {@link #HIDDEN}, a razmaci i ostali znakovi
     * (crtica, apostrof…) ostaju, da natjecatelj vidi i koliko riječi ima odgovor. "Novi Sad" → "____ ___".
     */
    public static String mask(String answer) {
        StringBuilder sb = new StringBuilder(answer.length());
        answer.strip().codePoints().forEach(c -> {
            if (Character.isLetterOrDigit(c)) sb.append(HIDDEN);
            else if (Character.isWhitespace(c)) sb.append(' ');
            else sb.appendCodePoint(c);
        });
        return SPACES.matcher(sb).replaceAll(" ");
    }

    /** Ima li odgovor barem jedno slovo ili znamenku (inače maska ne bi imala nijednu crticu). */
    public static boolean hasLetterOrDigit(String answer) {
        return answer.codePoints().anyMatch(Character::isLetterOrDigit);
    }
}
