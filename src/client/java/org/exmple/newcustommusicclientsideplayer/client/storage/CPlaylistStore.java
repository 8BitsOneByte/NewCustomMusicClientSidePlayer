package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.Identifier;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository.BrowseResult;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository.PlaylistSummary;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository.RecoveryNotice;

final class CPlaylistStore {
    private static final Gson GSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private final Path path;
    private CPlaylistStorageStatus status = new CPlaylistStorageStatus(CPlaylistStorageStatus.State.MISSING, List.of());

    CPlaylistStore(Path path) {
        this.path = path;
    }

    synchronized CPlaylistStorageStatus status(CTrackSourceType type) {
        try {
            read(type);
        } catch (IOException ignored) {
        }
        return this.status;
    }

    synchronized List<String> names(CTrackSourceType type) throws IOException {
        return List.copyOf(read(type).entries().keySet());
    }

    synchronized List<PlaylistSummary> summaries(CTrackSourceType type) throws IOException {
        return summaries(read(type));
    }

    private static List<PlaylistSummary> summaries(Document document) {
        List<PlaylistSummary> result = new ArrayList<>();
        document.entries().forEach((name, stored) -> {
            CPlaylistEntry entry = stored.entry();
            CPlaylistData data = entry.data();
            result.add(new PlaylistSummary(name, data.tracks().size(), data.modifiedAt(), data.sourceType(), entry.status()));
        });
        return List.copyOf(result);
    }

    synchronized BrowseResult browse(CTrackSourceType type) throws IOException {
        Document document = read(type);
        if (document.damaged().isEmpty()) return new BrowseResult(summaries(document), false, false, null);

        Path backup;
        try {
            backup = recoverGroups(document);
        } catch (IOException | SecurityException failure) {
            Document current = read(type);
            RecoveryNotice failureNotice = current.damaged().isEmpty() ? null
                : new RecoveryNotice(current.damaged(), this.path, false);
            return new BrowseResult(summaries(current), failureNotice != null, current.damaged().contains(type), failureNotice);
        }
        Document current = read(type);
        return new BrowseResult(summaries(current), !current.damaged().isEmpty(), current.damaged().contains(type),
            new RecoveryNotice(document.damaged(), backup, true));
    }

    private Path recoverGroups(Document document) throws IOException {
        Path directory = this.path.resolveSibling("recovery");
        Files.createDirectories(directory);
        Path backup = Files.createTempFile(directory, "playlists-" + System.currentTimeMillis() + "-", ".json");
        Files.write(backup, document.original(), StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        if (!Arrays.equals(Files.readAllBytes(backup), document.original())) {
            throw new CPlaylistStorageException(CPlaylistStorageException.Reason.ARCHIVE_CONFLICT);
        }
        verifyUnchanged(document.original());
        for (CTrackSourceType damaged : document.damaged()) {
            document.root().getAsJsonObject("playlists").add(damaged.name(), new JsonObject());
        }
        publish(document, false);
        return backup;
    }

    synchronized JsonObject exportPlaylists() throws IOException {
        return read(CTrackSourceType.SOUND_EVENT).root().getAsJsonObject("playlists").deepCopy();
    }

    synchronized Optional<CPlaylistData> get(String name, CTrackSourceType type) throws IOException {
        Document document = read(type);
        StoredPlaylist stored = document.entries().get(name);
        if (document.damaged().contains(type)) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.READ_ONLY);
        if (stored == null) return Optional.empty();
        stored.requireEditable();
        return Optional.of(stored.entry().data());
    }

    synchronized List<Identifier> previewTracks(String name, CTrackSourceType type) throws IOException {
        return read(type).require(name).entry().data().tracks();
    }

    synchronized boolean create(String name, CTrackSourceType type) throws IOException {
        Document document = writable(type);
        if (document.entries().containsKey(name) || document.rawPlaylists().has(name)) return false;
        document.rawPlaylists().add(name, emptyPlaylist(type));
        publish(document, false);
        return true;
    }

    private static JsonObject emptyPlaylist(CTrackSourceType type) {
        return CPlaylistEntry.encode(new CPlaylistData(type, List.of(), System.currentTimeMillis()),
            null, new CPlaylistIssues(null));
    }

    synchronized void recreate(String name, CTrackSourceType type) throws IOException {
        Document document = writable(type);
        StoredPlaylist stored = document.require(name);
        CPlaylistData empty = new CPlaylistData(type, List.of(), System.currentTimeMillis());
        document.replace(stored.key(), name, CPlaylistEntry.encode(empty, stored.raw(), new CPlaylistIssues(null)));
        publish(document, false);
    }

    synchronized void save(String name, CPlaylistData playlist) throws IOException {
        Document document = writable(playlist.sourceType());
        StoredPlaylist stored = document.entries().get(name);
        if (stored == null) {
            if (document.rawPlaylists().has(name)) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.NAME_CONFLICT);
            document.rawPlaylists().add(name, CPlaylistEntry.encode(playlist, null, new CPlaylistIssues(null)));
        } else {
            stored.requireEditable();
            document.replace(stored.key(), name, stored.encode(playlist));
        }
        publish(document, false);
    }

    synchronized boolean delete(String name, CTrackSourceType type) throws IOException {
        Document document = writable(type);
        StoredPlaylist stored = document.entries().get(name);
        if (stored == null) return false;
        document.rawPlaylists().remove(stored.key());
        publish(document, false);
        return true;
    }

    synchronized void rename(String oldName, String newName, CPlaylistData playlist) throws IOException {
        Document document = writable(playlist.sourceType());
        StoredPlaylist stored = document.require(oldName);
        stored.requireEditable();
        document.replace(stored.key(), newName, stored.encode(playlist));
        publish(document, false);
    }

    synchronized void renameConflict(String name, String replacement, CTrackSourceType type) throws IOException {
        Document document = writable(type);
        StoredPlaylist stored = document.require(name);
        if (!stored.entry().conflict()) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.STORAGE_CHANGED);
        document.replace(stored.key(), replacement, stored.raw());
        publish(document, false);
    }

    synchronized boolean move(String name, int offset, CTrackSourceType type) throws IOException {
        Document document = writable(type);
        List<String> names = new ArrayList<>(document.rawPlaylists().keySet());
        String key = document.require(name).key();
        int current = names.indexOf(key);
        long target = (long) current + offset;
        if (current < 0 || offset == 0 || target < 0 || target >= names.size()) return false;
        names.remove(current);
        names.add((int) target, key);
        JsonObject reordered = new JsonObject();
        for (String entry : names) reordered.add(entry, document.rawPlaylists().get(entry));
        document.root().getAsJsonObject("playlists").add(type.name(), reordered);
        publish(document, false);
        return true;
    }

    synchronized void importPlaylists(List<CPlaylistRepository.ImportPlaylist> playlists) throws IOException {
        Document document = writable(CTrackSourceType.SOUND_EVENT);
        for (CTrackSourceType type : CTrackSourceType.values()) {
            List<CPlaylistRepository.ImportPlaylist> additions = playlists.stream().filter(p -> p.sourceType() == type).toList();
            if (additions.isEmpty()) continue;
            Document group = type == document.type() ? document : document.view(type);
            for (var playlist : additions) {
                if (group.entries().containsKey(playlist.name()) || group.rawPlaylists().has(playlist.name())) {
                    throw new CPlaylistStorageException(CPlaylistStorageException.Reason.NAME_CONFLICT);
                }
                JsonObject entry = playlist.document();
                if (entry == null) {
                    CPlaylistData data = new CPlaylistData(type, playlist.tracks(), playlist.modifiedAt());
                    entry = CPlaylistEntry.encode(data, null, new CPlaylistIssues(null));
                }
                group.rawPlaylists().add(playlist.name(), entry);
            }
        }
        if (!playlists.isEmpty()) publish(document, false);
    }

    private Document writable(CTrackSourceType type) throws IOException {
        Document document = read(type);
        if (!document.damaged().isEmpty()) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.READ_ONLY);
        return document;
    }

    private Document read(CTrackSourceType type) throws IOException {
        try {
            return readDocument(type);
        } catch (CPlaylistStorageException exception) {
            CPlaylistStorageStatus.State state = exception.reason() == CPlaylistStorageException.Reason.UNSUPPORTED_VERSION
                ? CPlaylistStorageStatus.State.UNSUPPORTED_VERSION : CPlaylistStorageStatus.State.INVALID_DATA;
            this.status = new CPlaylistStorageStatus(state, List.of());
            throw exception;
        } catch (IOException exception) {
            this.status = new CPlaylistStorageStatus(CPlaylistStorageStatus.State.IO_ERROR, List.of());
            throw exception;
        } catch (RuntimeException exception) {
            this.status = new CPlaylistStorageStatus(CPlaylistStorageStatus.State.INVALID_DATA, List.of());
            throw new CPlaylistStorageException(CPlaylistStorageException.Reason.INVALID_DATA);
        }
    }

    private Document readDocument(CTrackSourceType type) throws IOException {
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(this.path, BasicFileAttributes.class);
        } catch (NoSuchFileException exception) {
            JsonObject root = new JsonObject();
            root.addProperty("formatVersion", CPlaylistFormat.CURRENT_VERSION);
            root.add("playlists", new JsonObject());
            this.status = new CPlaylistStorageStatus(CPlaylistStorageStatus.State.MISSING, List.of());
            return new Document(root, null, type, CPlaylistFormat.CURRENT_VERSION, 0);
        }
        if (!attributes.isRegularFile()) {
            throw new IOException("Unreadable storage");
        }
        byte[] original = Files.readAllBytes(this.path);
        JsonElement parsed;
        String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(original)).toString();
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            parsed = JsonParser.parseReader(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new CPlaylistStorageException(CPlaylistStorageException.Reason.INVALID_DATA);
            }
        }
        if (!(parsed instanceof JsonObject root)) {
            throw new CPlaylistStorageException(CPlaylistStorageException.Reason.INVALID_DATA);
        }
        int version = CPlaylistFormat.version(root.get("formatVersion"));
        if (!(root.get("playlists") instanceof JsonObject rawPlaylists)) {
            throw new CPlaylistStorageException(CPlaylistStorageException.Reason.INVALID_DATA);
        }
        long fallbackTime = Math.max(0L, attributes.lastModifiedTime().toMillis());
        if (version < 3) {
            JsonObject groups = new JsonObject();
            JsonObject unknown = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : rawPlaylists.entrySet()) {
                CTrackSourceType source = CPlaylistFormat.sourceType(entry.getValue(), version);
                if (source == null) {
                    unknown.add(entry.getKey(), entry.getValue());
                    continue;
                }
                if (!groups.has(source.name())) groups.add(source.name(), new JsonObject());
                JsonElement value = entry.getValue();
                if (version == 1) {
                    if (value instanceof JsonObject || value.isJsonArray()) {
                        JsonObject migrated = value instanceof JsonObject object ? object : new JsonObject();
                        if (value.isJsonArray()) migrated.add("tracks", value);
                        migrated.addProperty("sourceType", source.name());
                        if (!migrated.has("modifiedAt")) migrated.addProperty("modifiedAt", fallbackTime);
                        value = migrated;
                    }
                }
                groups.getAsJsonObject(source.name()).add(entry.getKey(), value);
            }
            if (!unknown.isEmpty()) groups.add("UNKNOWN_LEGACY", unknown);
            root.add("playlists", groups);
            root.addProperty("formatVersion", CPlaylistFormat.CURRENT_VERSION);
            publish(new Document(root, original, type, version, fallbackTime), true);
            return readDocument(type);
        }
        Document document = new Document(root, original, type, version, fallbackTime);
        List<String> conflicts = document.entries().entrySet().stream()
            .filter(entry -> entry.getValue().entry().conflict()).map(Map.Entry::getKey).toList();
        this.status = new CPlaylistStorageStatus(!document.damaged().isEmpty() ? CPlaylistStorageStatus.State.READ_ONLY
            : conflicts.isEmpty() ? CPlaylistStorageStatus.State.READY : CPlaylistStorageStatus.State.PARTIAL, conflicts);
        return document;
    }

    private void publish(Document document, boolean migration) throws IOException {
        Files.createDirectories(this.path.getParent());
        Path temporary = Files.createTempFile(this.path.getParent(), "playlists-", ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(document.root()), StandardCharsets.UTF_8);
            verifyUnchanged(document.original());
            if (migration) {
                archive(document.original(), document.version());
                verifyUnchanged(document.original());
            }
            Files.move(temporary, this.path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void verifyUnchanged(byte[] original) throws IOException {
        byte[] current;
        try {
            current = Files.readAllBytes(this.path);
        } catch (NoSuchFileException exception) {
            current = null;
        }
        if (!Arrays.equals(original, current)) {
            throw new CPlaylistStorageException(CPlaylistStorageException.Reason.STORAGE_CHANGED);
        }
    }

    private void archive(byte[] original, int version) throws IOException {
        Path archive = this.path.resolveSibling(this.path.getFileName() + (version == 1 ? ".migrated" : ".v" + version + ".migrated"));
        try {
            byte[] existing = Files.readAllBytes(archive);
            if (!Arrays.equals(original, existing)) {
                throw new CPlaylistStorageException(CPlaylistStorageException.Reason.ARCHIVE_CONFLICT);
            }
            return;
        } catch (NoSuchFileException ignored) {
        }
        Files.createFile(archive);
        try {
            Files.write(archive, original, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            Files.deleteIfExists(archive);
            throw exception;
        }
    }

    private record StoredPlaylist(String key, JsonElement raw, CPlaylistEntry entry) {
        void requireEditable() throws CPlaylistStorageException {
            if (entry.conflict()) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.SOURCE_MISMATCH);
        }

        JsonObject encode(CPlaylistData playlist) {
            return CPlaylistEntry.encode(playlist, raw, entry.issues());
        }
    }

    private record Document(JsonObject root, byte[] original, CTrackSourceType type, int version, long fallbackTime,
                            Set<CTrackSourceType> damaged, Map<String, StoredPlaylist> entries) {
        Document(JsonObject root, byte[] original, CTrackSourceType type, int version, long fallbackTime) {
            this(root, original, type, version, fallbackTime, EnumSet.noneOf(CTrackSourceType.class), new LinkedHashMap<>());
            JsonObject groups = root.getAsJsonObject("playlists");
            for (CTrackSourceType source : CTrackSourceType.values()) {
                if (groups.has(source.name()) && !groups.get(source.name()).isJsonObject()) damaged.add(source);
            }
            if (damaged.contains(type)) return;
            if (!groups.has(type.name())) return;
            JsonObject raw = rawPlaylists();
            CPlaylistNames names = new CPlaylistNames(List.of(), raw.keySet());
            raw.entrySet().forEach(item -> {
                String key = item.getKey();
                CPlaylistEntry entry = CPlaylistEntry.parse(key, item.getValue(), type, CPlaylistFormat.CURRENT_VERSION, fallbackTime);
                entries.put(names.allocate(key), new StoredPlaylist(key, item.getValue(), entry));
            });
        }

        Document view(CTrackSourceType source) {
            return new Document(root, original, source, version, fallbackTime);
        }

        JsonObject rawPlaylists() {
            JsonObject groups = root.getAsJsonObject("playlists");
            if (!groups.has(type.name())) groups.add(type.name(), new JsonObject());
            return groups.getAsJsonObject(type.name());
        }

        StoredPlaylist require(String name) throws CPlaylistStorageException {
            StoredPlaylist stored = entries.get(name);
            if (stored == null) throw new CPlaylistStorageException(CPlaylistStorageException.Reason.UNREADABLE_PLAYLIST);
            return stored;
        }

        void replace(String key, String name, JsonElement value) throws CPlaylistStorageException {
            if (name.isBlank() || CPlaylistNames.tooLong(name)) {
                throw new CPlaylistStorageException(CPlaylistStorageException.Reason.INVALID_DATA);
            }
            if ((entries.containsKey(name) && !entries.get(name).key().equals(key))
                || (!name.equals(key) && rawPlaylists().has(name))) {
                throw new CPlaylistStorageException(CPlaylistStorageException.Reason.NAME_CONFLICT);
            }
            if (key.equals(name)) {
                rawPlaylists().add(name, value);
                return;
            }
            JsonObject renamed = new JsonObject();
            rawPlaylists().entrySet().forEach(item -> {
                if (item.getKey().equals(key)) renamed.add(name, value);
                else renamed.add(item.getKey(), item.getValue());
            });
            root.getAsJsonObject("playlists").add(type.name(), renamed);
        }
    }
}
