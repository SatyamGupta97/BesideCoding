package com.example.besideCoding.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * BCrypt password handling with a migration path for the plain-text passwords stored by
 * earlier versions: a legacy password still verifies once, and the caller then re-saves it
 * hashed (see {@link #needsUpgrade}).
 */
@Component
public class PasswordService {

    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]?\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    public boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (isHashed(stored)) {
            return encoder.matches(rawPassword, stored);
        }
        return MessageDigest.isEqual(
                rawPassword.getBytes(StandardCharsets.UTF_8),
                stored.getBytes(StandardCharsets.UTF_8));
    }

    public boolean needsUpgrade(String stored) {
        return stored != null && !stored.isEmpty() && !isHashed(stored);
    }

    static boolean isHashed(String stored) {
        return BCRYPT.matcher(stored).matches();
    }
}
