package org.exmple.newcustommusicclientsideplayer.client.storage;

import java.nio.file.Path;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;
import org.jspecify.annotations.Nullable;

public final class CPlaylistRepository {
    private static final CPlaylistStore STORE = new CPlaylistStore(FabricLoader.getInstance()
        .getConfigDir().resolve(NewcustommusicclientsideplayerClient.MOD_ID).resolve("playlists.json"));

    private CPlaylistRepository() {
    }

    static CPlaylistStore store() {
        return STORE;
    }

    public static synchronized CPlaylistStorageStatus storageStatus() {
        return STORE.status(currentSource());
    }

    public static synchronized boolean createPlaylist(String name) throws IOException {
        return createPlaylist(name, currentSource());
    }

    public static synchronized boolean createPlaylist(String name, CTrackSourceType type) throws IOException {
        return STORE.create(name, type);
    }

    public static synchronized boolean deletePlaylist(String name) throws IOException {
        return STORE.delete(name, currentSource());
    }

    public static synchronized boolean exists(String name) throws IOException {
        return STORE.names(currentSource()).contains(name);
    }

    public static synchronized List<String> listPlaylistNames() throws IOException {
        return STORE.names(currentSource());
    }

    public static synchronized List<PlaylistSummary> listPlaylistSummaries() throws IOException {
        return listPlaylistSummaries(currentSource());
    }

    public static synchronized boolean movePlaylist(String name, int offset) throws IOException {
        return STORE.move(name, offset, currentSource());
    }

    public static synchronized Optional<CPlaylistData> getPlaylist(String name) throws IOException {
        return STORE.get(name, currentSource());
    }

    public static synchronized void savePlaylist(String name, CPlaylistData playlist) throws IOException {
        STORE.save(name, playlist);
    }

    private static CTrackSourceType currentSource() {
        return NewcustommusicclientsideplayerClient.getModConfig().defaultTrackSource();
    }

    public static synchronized List<String> listPlaylistNames(CTrackSourceType type) throws IOException {
        return STORE.names(type);
    }

    public static synchronized List<PlaylistSummary> listPlaylistSummaries(CTrackSourceType type) throws IOException {
        return STORE.summaries(type);
    }

    public static synchronized Optional<CPlaylistData> getPlaylist(String name, CTrackSourceType type) throws IOException {
        return STORE.get(name, type);
    }

    public static synchronized boolean deletePlaylist(String name, CTrackSourceType type) throws IOException {
        return STORE.delete(name, type);
    }

    public static synchronized boolean movePlaylist(String name, int offset, CTrackSourceType type) throws IOException {
        return STORE.move(name, offset, type);
    }

    public static synchronized void renamePlaylist(String oldName, String newName, CPlaylistData playlist) throws IOException {
        STORE.rename(oldName, newName, playlist);
    }

    public static synchronized JsonObject exportPlaylists() throws IOException {
        return STORE.exportPlaylists();
    }

    public static synchronized ImportResult importPlaylists(List<ImportPlaylist> playlists) throws IOException {
        STORE.importPlaylists(playlists);
        return new ImportResult(playlists.size());
    }

    public enum PlaylistStatus {
        NORMAL, DAMAGED, SOURCE_CONFLICT
    }

    public record PlaylistSummary(String name, int trackCount, long modifiedAt, CTrackSourceType sourceType,
                                  PlaylistStatus status) {
    }

    public record RecoveryNotice(Set<CTrackSourceType> groups, Path file, boolean recovered) {
        public RecoveryNotice {
            groups = Set.copyOf(groups);
            file = file.toAbsolutePath().normalize();
        }
    }

    public record BrowseResult(List<PlaylistSummary> summaries, boolean readOnly, boolean failed,
                               @Nullable RecoveryNotice notice) {
    }

    public static BrowseResult browse(CTrackSourceType type) throws IOException {
        return STORE.browse(type);
    }

    public static List<Identifier> previewTracks(String name, CTrackSourceType type) throws IOException {
        return STORE.previewTracks(name, type);
    }

    public static void renameConflict(String name, String replacement, CTrackSourceType type) throws IOException {
        STORE.renameConflict(name, replacement, type);
    }

    public static void recreate(String name, CTrackSourceType type) throws IOException {
        STORE.recreate(name, type);
    }

    public record ImportPlaylist(String name, CTrackSourceType sourceType, List<Identifier> tracks, long modifiedAt,
                                 @Nullable JsonObject document) {
        public ImportPlaylist(String name, CTrackSourceType sourceType, List<Identifier> tracks, long modifiedAt) {
            this(name, sourceType, tracks, modifiedAt, null);
        }

        public ImportPlaylist {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(sourceType, "sourceType");
            tracks = List.copyOf(tracks);
            document = document == null ? null : document.deepCopy();
        }

        @Override
        public @Nullable JsonObject document() {
            return document == null ? null : document.deepCopy();
        }
    }

    public record ImportResult(int importedCount) {
    }
}
