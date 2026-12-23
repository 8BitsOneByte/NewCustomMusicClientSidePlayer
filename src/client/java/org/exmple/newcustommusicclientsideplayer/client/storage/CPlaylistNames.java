package org.exmple.newcustommusicclientsideplayer.client.storage;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.locale.Language;

final class CPlaylistNames {
    private static final int MAX_LENGTH = 50;
    private final Set<String> occupied = new HashSet<>();
    private final Set<String> reserved = new HashSet<>();

    CPlaylistNames(Iterable<String> existing, Iterable<String> incoming) {
        existing.forEach(occupied::add);
        for (String name : incoming) {
            if (!name.isBlank() && !tooLong(name)) reserved.add(name);
        }
    }

    static boolean tooLong(String name) {
        return name.length() > MAX_LENGTH;
    }

    String allocate(String original) {
        boolean automatic = original.isBlank() || tooLong(original);
        String base = original.isBlank()
            ? Language.getInstance().getOrDefault("screen.custommusicclientsideplayer.config_playlists.default_name", "Playlist")
            : original;
        if (!automatic && occupied.add(base)) return base;
        for (int index = 1; ; index++) {
            String suffix = index == 1 ? "" : "(" + index + ")";
            int length = Math.min(base.length(), MAX_LENGTH - suffix.length());
            if (length > 0 && Character.isHighSurrogate(base.charAt(length - 1))) length--;
            String candidate = base.substring(0, length) + suffix;
            if (!reserved.contains(candidate) && occupied.add(candidate)) return candidate;
        }
    }
}
