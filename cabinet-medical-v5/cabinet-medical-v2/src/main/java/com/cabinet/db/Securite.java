package com.cabinet.db;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

/** Hachage des mots de passe : SHA-256 avec sel aléatoire, stocké sous la forme "sel:hash". */
public final class Securite {
    private static final SecureRandom RNG = new SecureRandom();
    /** Sans caractères ambigus (0/O, 1/l/I) pour faciliter la lecture par le patient. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private Securite() {}

    /** Mot de passe temporaire de 8 caractères, à remettre à l'utilisateur (il devra le changer). */
    public static String genererTemporaire() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    public static String hacher(String motDePasse) {
        byte[] sel = new byte[16];
        RNG.nextBytes(sel);
        Base64.Encoder b64 = Base64.getEncoder();
        return b64.encodeToString(sel) + ":" + b64.encodeToString(sha256(sel, motDePasse));
    }

    public static boolean verifier(String motDePasse, String stocke) {
        String[] parts = stocke.split(":");
        if (parts.length != 2) return false;
        byte[] sel = Base64.getDecoder().decode(parts[0]);
        byte[] attendu = Base64.getDecoder().decode(parts[1]);
        return MessageDigest.isEqual(sha256(sel, motDePasse), attendu);
    }

    private static byte[] sha256(byte[] sel, String motDePasse) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(sel);
            return md.digest(motDePasse.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
