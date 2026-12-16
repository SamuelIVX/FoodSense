/*
 * Shared atomic, owner-restricted JSON file persistence helper for FoodSense.
 */

package com.foodsense.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Set;

/**
 * Utility for reading and atomically writing local JSON files under {@code ~/.foodsense}
 * with owner-only permissions where POSIX attributes are supported.
 */
final class SecureJsonStorage {

    private static final int MAX_READ_BYTES = 1024 * 1024; // 1 MB cap

    private SecureJsonStorage() {
    }

    static Path defaultDataDir() {
        return Path.of(System.getProperty("user.home"), ".foodsense");
    }

    static String readBoundedUtf8(Path file) throws IOException {
        if (file == null || !Files.isRegularFile(file) || Files.isSymbolicLink(file)) {
            return null;
        }
        long size = Files.size(file);
        if (size <= 0 || size > MAX_READ_BYTES) {
            return null;
        }
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    static void writeAtomic(Path file, String json) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
            setPosixPermissionsQuietly(parent, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE));
        }

        Path tmp = Files.createTempFile(parent, ".tmp-", ".json");
        try {
            setPosixPermissionsQuietly(tmp, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE));
            Files.writeString(tmp, json, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            setPosixPermissionsQuietly(file, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE));
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void setPosixPermissionsQuietly(Path path, Set<PosixFilePermission> perms) {
        try {
            Files.setPosixFilePermissions(path, perms);
        } catch (UnsupportedOperationException | IOException ignored) {
            // Non-POSIX filesystems (e.g. Windows)
        }
    }
}
