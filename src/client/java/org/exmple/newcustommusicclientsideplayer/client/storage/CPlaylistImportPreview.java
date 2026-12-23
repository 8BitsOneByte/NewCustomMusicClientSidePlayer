package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class CPlaylistImportPreview {
    private final Map<CTrackSourceType, CPlaylistImportPreview> sourceGroups;
    private final List<PlaylistToImport> playlists;
    private final List<String> skippedPlaylistEntries;
    private final List<String> unreadableTrackListPlaylists;
    private final LinkedHashMap<String, List<String>> invalidTracksByPlaylist;
    private final List<String> invalidModifiedAtPlaylists;
    private final List<Rename> renamedPlaylists;

    public CPlaylistImportPreview(
        List<PlaylistToImport> playlists,
        List<String> skippedPlaylistEntries,
        List<String> unreadableTrackListPlaylists,
        Map<String, List<String>> invalidTracksByPlaylist,
        List<String> invalidModifiedAtPlaylists,
        List<Rename> renamedPlaylists
    ) {
        this(playlists, skippedPlaylistEntries, unreadableTrackListPlaylists, invalidTracksByPlaylist,
            invalidModifiedAtPlaylists, renamedPlaylists, Map.of());
    }

    public CPlaylistImportPreview(List<PlaylistToImport> playlists, List<String> skippedPlaylistEntries,
        List<String> unreadableTrackListPlaylists, Map<String, List<String>> invalidTracksByPlaylist,
        List<String> invalidModifiedAtPlaylists, List<Rename> renamedPlaylists,
        Map<CTrackSourceType, CPlaylistImportPreview> sourceGroups) {
        this.sourceGroups = Map.copyOf(sourceGroups);
        this.playlists = copyList(playlists, "playlists");
        this.skippedPlaylistEntries = copyList(skippedPlaylistEntries, "skippedPlaylistEntries");
        this.unreadableTrackListPlaylists = copyList(
            unreadableTrackListPlaylists,
            "unreadableTrackListPlaylists"
        );
        this.invalidTracksByPlaylist = copyInvalidTracks(invalidTracksByPlaylist);
        this.invalidModifiedAtPlaylists = copyList(invalidModifiedAtPlaylists, "invalidModifiedAtPlaylists");
        this.renamedPlaylists = copyList(renamedPlaylists, "renamedPlaylists");
    }

    public List<PlaylistToImport> playlists() {
        return List.copyOf(this.playlists);
    }

    public List<String> skippedPlaylistEntries() {
        return List.copyOf(this.skippedPlaylistEntries);
    }

    public int skippedPlaylistCount() {
        return this.skippedPlaylistEntries.size();
    }

    public List<String> unreadableTrackListPlaylists() {
        return List.copyOf(this.unreadableTrackListPlaylists);
    }

    public Map<String, List<String>> invalidTracksByPlaylist() {
        return copyInvalidTracks(this.invalidTracksByPlaylist);
    }

    public List<String> invalidModifiedAtPlaylists() {
        return List.copyOf(this.invalidModifiedAtPlaylists);
    }

    public List<Rename> renamedPlaylists() {
        return List.copyOf(this.renamedPlaylists);
    }

    public CPlaylistImportPreview sourceGroup(CTrackSourceType type) {
        return this.sourceGroups.get(type);
    }

    public boolean hasWarnings() {
        return this.sourceGroups.values().stream().anyMatch(CPlaylistImportPreview::hasWarnings)
            || !this.skippedPlaylistEntries.isEmpty()
            || !this.unreadableTrackListPlaylists.isEmpty()
            || !this.invalidTracksByPlaylist.isEmpty()
            || !this.invalidModifiedAtPlaylists.isEmpty()
            || !this.renamedPlaylists.isEmpty();
    }

    private static <T> List<T> copyList(List<T> list, String name) {
        return List.copyOf(Objects.requireNonNull(list, name));
    }

    private static LinkedHashMap<String, List<String>> copyInvalidTracks(Map<String, List<String>> source) {
        Objects.requireNonNull(source, "invalidTracksByPlaylist");

        LinkedHashMap<String, List<String>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : source.entrySet()) {
            copy.put(
                Objects.requireNonNull(entry.getKey(), "playlistName"),
                List.copyOf(Objects.requireNonNull(entry.getValue(), "invalidTracks"))
            );
        }

        return copy;
    }

    public static final class PlaylistToImport {
        private final String name;
        private final CTrackSourceType sourceType;
        private final List<Identifier> tracks;
        private final long modifiedAt;
        private final @Nullable JsonObject document;

        public PlaylistToImport(String name, CTrackSourceType sourceType, List<Identifier> tracks, long modifiedAt) {
            this(name, sourceType, tracks, modifiedAt, null);
        }

        PlaylistToImport(String name, CTrackSourceType sourceType, List<Identifier> tracks, long modifiedAt,
                         @Nullable JsonObject document) {
            this.sourceType = Objects.requireNonNull(sourceType, "sourceType");
            this.name = Objects.requireNonNull(name, "name");
            this.tracks = List.copyOf(Objects.requireNonNull(tracks, "tracks"));
            this.modifiedAt = modifiedAt;
            this.document = document == null ? null : document.deepCopy();
        }

        @Nullable JsonObject document() {
            return this.document == null ? null : this.document.deepCopy();
        }

        public String name() {
            return this.name;
        }

        public CTrackSourceType sourceType() {
            return this.sourceType;
        }

        public List<Identifier> tracks() {
            return List.copyOf(this.tracks);
        }

        public long modifiedAt() {
            return this.modifiedAt;
        }
    }

    public static final class Rename {
        private final String originalName;
        private final String importedName;

        public Rename(String originalName, String importedName) {
            this.originalName = Objects.requireNonNull(originalName, "originalName");
            this.importedName = Objects.requireNonNull(importedName, "importedName");
        }

        public String originalName() {
            return this.originalName;
        }

        public String importedName() {
            return this.importedName;
        }
    }
}
