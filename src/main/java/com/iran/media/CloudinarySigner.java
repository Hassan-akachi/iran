package com.iran.media;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Cloudinary's upload signature, written by hand (no SDK) so you can see exactly what it does:
 *   1. sort the parameters by name
 *   2. join them as  a=1&b=2
 *   3. append the API secret
 *   4. SHA-1, as hex
 * The app sends the signature with the file. Cloudinary repeats the calculation with the same
 * secret; if the result matches, it knows OUR server approved this upload. The secret itself
 * never leaves the server.
 */
public final class CloudinarySigner {

    private CloudinarySigner() {}

    public static String sign(Map<String, String> params, String apiSecret) {
        String toSign = new TreeMap<>(params).entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((toSign + apiSecret).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 not available", e);
        }
    }
}
