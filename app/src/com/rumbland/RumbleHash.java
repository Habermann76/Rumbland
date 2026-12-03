package com.rumbland;

import java.security.MessageDigest;

/**
 * Rumble-Login-Hash (Port der Semantik von plugin.video.rumble/lib/md5ex.py).
 * md5ex ist ein verpackter Standard-MD5 auf 16-Bit-Wort-Arrays; die
 * hashStretch-Konstruktion laesst sich als iterative MD5-Kette auf
 * Bytes abbilden (siehe Kommentare). Gegen Python-Referenz verifiziert.
 */
public class RumbleHash {

    private static byte[] md5(byte[] msg) {
        try {
            return MessageDigest.getInstance("MD5").digest(msg);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02x", x & 0xff));
        return sb.toString();
    }

    private static byte[] ascii(String s) {
        byte[] b = new byte[s.length()];
        for (int i = 0; i < s.length(); i++) b[i] = (byte) (s.charAt(i) & 0xff);
        return b;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] r = new byte[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    /** MD5-Hex einer Nachricht aus Low-Bytes der Chars (ASCII-sicher). */
    public static String hash(String n) {
        return hex(md5(ascii(n)));
    }

    /**
     * hashStretch: e=utf8(pw); g=MD5(salt+e);
     * dann i mal: g=MD5(hexAscii(g) + e). Rueckgabe = Hex des Digests.
     */
    public static String hashStretch(String password, String salt, int iterations) {
        byte[] e = password.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] g = md5(concat(ascii(salt), e));
        for (int r = 0; r < iterations; r++) {
            byte[] msg = concat(ascii(hex(g)), e);
            g = md5(msg);
        }
        return hex(g);
    }

    /** user.login password_hashes wie rumble_user.py. */
    public static String loginHashes(String password, String salt0, String salt1, String salt2) {
        return hash(hashStretch(password, salt0, 128) + salt1) + ","
                + hashStretch(password, salt2, 128) + "," + salt1;
    }
}
