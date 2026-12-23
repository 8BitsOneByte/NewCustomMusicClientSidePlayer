package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.MalformedJsonException;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;

public final class CPlaylistTransferService {
    private static final Gson GSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final String FALLBACK_MOD_NAME = "NewCustomMusicClientSidePlayer";
    private static final String UNKNOWN_VERSION = "unknown";
    private static final String MINECRAFT_MOD_ID = "minecraft";
    private static final String MOD_ID_KEY = "modId";
    private static final String PLAYLISTS_KEY = "playlists";
    private static final long FALLBACK_MODIFIED_AT = 0L;

    private final CPlaylistStore store;

    public CPlaylistTransferService() {
        this(CPlaylistRepository.store());
    }

    CPlaylistTransferService(CPlaylistStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    public String defaultFileName() {
        return sanitizeFileName(modName()) + "-" + sanitizeFileName(modVersion()) + "-playlists.txt";
    }

    public void exportPlaylists(Path path) throws IOException {
        Objects.requireNonNull(path, "path");

        Path parent = path.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        JsonObject playlists = this.store.exportPlaylists();

        CPlaylistTransferData data = new CPlaylistTransferData(
            modVersion(),
            minecraftVersion(),
            System.currentTimeMillis(),
            Map.of()
        );
        JsonObject document = GSON.toJsonTree(data).getAsJsonObject();
        document.add(PLAYLISTS_KEY, playlists);
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            GSON.toJson(document, writer);
        }
    }

    public CPlaylistImportPreview previewImport(Path path) throws CPlaylistImportException {
        Objects.requireNonNull(path, "path");

        ParsedTransferFile transferFile = readTransferFile(path);
        validateModId(transferFile.modId());

        return scanPlaylists(transferFile.playlists(), transferFile.version());
    }

    public CPlaylistRepository.ImportResult importPreview(CPlaylistImportPreview preview) throws IOException {
        Objects.requireNonNull(preview, "preview");

        List<CPlaylistRepository.ImportPlaylist> playlists = new ArrayList<>();
        for (CPlaylistImportPreview.PlaylistToImport playlist : preview.playlists()) {
            playlists.add(new CPlaylistRepository.ImportPlaylist(
                playlist.name(),
                playlist.sourceType(),
                playlist.tracks(),
                playlist.modifiedAt(),
                playlist.document()
            ));
        }

        this.store.importPlaylists(playlists);
        return new CPlaylistRepository.ImportResult(playlists.size());
    }

    private static ParsedTransferFile readTransferFile(Path path) throws CPlaylistImportException {
        if (!Files.isRegularFile(path)) {
            throw CPlaylistImportException.ioError(null);
        }

        try {
            if (Files.size(path) == 0L) {
                throw CPlaylistImportException.ioError(null);
            }
        } catch (IOException exception) {
            throw CPlaylistImportException.ioError(exception);
        }

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonReader jsonReader = new JsonReader(reader);
            jsonReader.setStrictness(com.google.gson.Strictness.STRICT);
            if (jsonReader.peek() != JsonToken.BEGIN_OBJECT) {
                throw CPlaylistImportException.invalidPlaylistFile();
            }

            JsonElement formatVersion = null;
            boolean versionSeen = false;
            String modId = null;
            boolean modIdReadable = false;
            List<RawPlaylistEntry> playlists = null;
            jsonReader.beginObject();
            while (jsonReader.hasNext()) {
                String name = jsonReader.nextName();
                if ("formatVersion".equals(name)) {
                    if (versionSeen) {
                        throw CPlaylistImportException.unsupportedVersion();
                    }
                    versionSeen = true;
                    formatVersion = JsonParser.parseReader(jsonReader);
                } else if (MOD_ID_KEY.equals(name)) {
                    if (jsonReader.peek() == JsonToken.STRING) {
                        modId = jsonReader.nextString();
                        modIdReadable = true;
                    } else {
                        jsonReader.skipValue();
                    }
                } else if (PLAYLISTS_KEY.equals(name)) {
                    if (jsonReader.peek() == JsonToken.BEGIN_OBJECT) {
                        playlists = readPlaylistEntries(jsonReader);
                    } else {
                        jsonReader.skipValue();
                    }
                } else {
                    jsonReader.skipValue();
                }
            }
            jsonReader.endObject();
            if (jsonReader.peek() != JsonToken.END_DOCUMENT) {
                throw CPlaylistImportException.invalidPlaylistFile();
            }

            if (!modIdReadable || playlists == null) {
                throw CPlaylistImportException.invalidPlaylistFile();
            }

            int version = CPlaylistFormat.version(formatVersion);
            if (version >= 3) {
                List<RawPlaylistEntry> flattened = new ArrayList<>();
                for (RawPlaylistEntry group : playlists) {
                    CTrackSourceType type;
                    try { type = CTrackSourceType.valueOf(group.name()); }
                    catch (IllegalArgumentException exception) {
                        continue;
                    }
                    if (!(group.value() instanceof JsonObject)) continue;
                    for (RawPlaylistEntry entry : group.children()) {
                        flattened.add(new RawPlaylistEntry(entry.name(), entry.value(), List.of(), type));
                    }
                }
                playlists = flattened;
            }
            return new ParsedTransferFile(modId, playlists, version);
        } catch (CPlaylistStorageException exception) {
            if (exception.reason() == CPlaylistStorageException.Reason.UNSUPPORTED_VERSION) {
                throw CPlaylistImportException.unsupportedVersion();
            }
            throw CPlaylistImportException.invalidPlaylistFile(exception);
        } catch (JsonParseException | IllegalStateException | MalformedJsonException exception) {
            throw CPlaylistImportException.invalidPlaylistFile(exception);
        } catch (IOException exception) {
            throw CPlaylistImportException.ioError(exception);
        }
    }

    private static List<RawPlaylistEntry> readPlaylistEntries(JsonReader jsonReader) throws IOException {
        List<RawPlaylistEntry> entries = new ArrayList<>();
        jsonReader.beginObject();
        while (jsonReader.hasNext()) {
            String playlistName = jsonReader.nextName();
            if (jsonReader.peek() == JsonToken.BEGIN_OBJECT) {
                List<RawPlaylistEntry> children = readPlaylistEntries(jsonReader);
                JsonObject object = new JsonObject();
                children.forEach(child -> object.add(child.name(), child.value()));
                entries.add(new RawPlaylistEntry(playlistName, object, children));
            } else entries.add(new RawPlaylistEntry(playlistName, JsonParser.parseReader(jsonReader)));
        }
        jsonReader.endObject();

        return entries;
    }

    private static void validateModId(String modId) throws CPlaylistImportException {
        if (!NewcustommusicclientsideplayerClient.MOD_ID.equals(modId)) {
            throw CPlaylistImportException.invalidPlaylistFile();
        }
    }

    private CPlaylistImportPreview scanPlaylists(List<RawPlaylistEntry> playlistEntries, int version) throws CPlaylistImportException {
        List<CPlaylistImportPreview.PlaylistToImport> all = new ArrayList<>();
        Map<CTrackSourceType, CPlaylistImportPreview> groups = new java.util.EnumMap<>(CTrackSourceType.class);
        List<String> skipped = new ArrayList<>();
        for (int i = 0; i < playlistEntries.size(); i++) {
            RawPlaylistEntry entry = playlistEntries.get(i);
            if (entry.source(version) == null)
                skipped.add(Integer.toString(i + 1));
        }
        for (CTrackSourceType type : CTrackSourceType.values()) {
            var entries = playlistEntries.stream().filter(entry -> entry.source(version) == type).toList();
            CPlaylistImportPreview group = scanSource(entries, version, type);
            groups.put(type, group);
            all.addAll(group.playlists());
        }
        if (all.isEmpty()) throw CPlaylistImportException.noCompatiblePlaylists();
        return new CPlaylistImportPreview(all, skipped, List.of(), Map.of(), List.of(), List.of(), groups);
    }

    private CPlaylistImportPreview scanSource(List<RawPlaylistEntry> playlistEntries, int version,
        CTrackSourceType type) throws CPlaylistImportException {
        CPlaylistNames names = new CPlaylistNames(readExistingPlaylistNames(type),
            playlistEntries.stream().map(entry -> entry.name().trim()).toList());

        List<CPlaylistImportPreview.PlaylistToImport> playlists = new ArrayList<>();
        List<String> unreadableTrackListPlaylists = new ArrayList<>();
        LinkedHashMap<String, List<String>> invalidTracksByPlaylist = new LinkedHashMap<>();
        List<String> invalidModifiedAtPlaylists = new ArrayList<>();
        List<CPlaylistImportPreview.Rename> renamedPlaylists = new ArrayList<>();

        for (RawPlaylistEntry entry : playlistEntries) {
            String originalName = entry.name().trim();
            String importName = names.allocate(originalName);
            if (!importName.equals(originalName) && !originalName.isBlank() && !CPlaylistNames.tooLong(originalName)) {
                renamedPlaylists.add(new CPlaylistImportPreview.Rename(originalName, importName));
            }

            CPlaylistEntry parsed = CPlaylistEntry.parse(entry.name(), entry.value(), type, version, FALLBACK_MODIFIED_AT);
            JsonObject document;
            if (parsed.conflict()) {
                document = entry.value().getAsJsonObject().deepCopy();
                if (CPlaylistNames.tooLong(entry.name())) {
                    CPlaylistIssues issues = new CPlaylistIssues(document.get("invalidData"));
                    CPlaylistEntry.checkName(entry.name(), issues);
                    issues.writeTo(document);
                }
            } else {
                if (parsed.unreadableTracks() && entry.value().isJsonObject()) unreadableTrackListPlaylists.add(importName);
                if (!parsed.rejectedTracks().isEmpty()) {
                    invalidTracksByPlaylist.put(importName, parsed.rejectedTracks().stream()
                        .map(value -> value instanceof JsonPrimitive text && text.isString() ? text.getAsString() : GSON.toJson(value))
                        .toList());
                }
                if (parsed.invalidTime()) invalidModifiedAtPlaylists.add(importName);
                document = CPlaylistEntry.encode(parsed.data(), entry.value(), parsed.issues());
            }
            playlists.add(new CPlaylistImportPreview.PlaylistToImport(
                importName, type, parsed.data().tracks(), parsed.data().modifiedAt(), document
            ));
        }

        return new CPlaylistImportPreview(
            playlists,
            List.of(),
            unreadableTrackListPlaylists,
            invalidTracksByPlaylist,
            invalidModifiedAtPlaylists,
            renamedPlaylists
        );
    }

    private List<String> readExistingPlaylistNames(CTrackSourceType type) throws CPlaylistImportException {
        try {
            return this.store.names(type);
        } catch (IOException exception) {
            throw CPlaylistImportException.ioError(exception);
        }
    }

    private static String modName() {
        return FabricLoader.getInstance()
            .getModContainer(NewcustommusicclientsideplayerClient.MOD_ID)
            .map(container -> container.getMetadata().getName())
            .filter(name -> !name.isBlank())
            .orElse(FALLBACK_MOD_NAME);
    }

    private static String modVersion() {
        return modVersion(NewcustommusicclientsideplayerClient.MOD_ID);
    }

    private static String minecraftVersion() {
        return modVersion(MINECRAFT_MOD_ID);
    }

    private static String modVersion(String modId) {
        return FabricLoader.getInstance()
            .getModContainer(modId)
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .filter(version -> !version.isBlank())
            .orElse(UNKNOWN_VERSION);
    }

    private static String sanitizeFileName(String value) {
        String sanitized = value.trim().replaceAll("[\\\\/:*?\"<>|]+", "_");
        if (sanitized.isBlank()) {
            return UNKNOWN_VERSION;
        }

        return sanitized.toLowerCase(Locale.ROOT).equals("unknown") ? UNKNOWN_VERSION : sanitized;
    }

    private record ParsedTransferFile(String modId, List<RawPlaylistEntry> playlists, int version) {
    }

    private record RawPlaylistEntry(String name, JsonElement value, List<RawPlaylistEntry> children,
                                    @Nullable CTrackSourceType group) {
        RawPlaylistEntry(String name, JsonElement value, List<RawPlaylistEntry> children) {
            this(name, value, children, null);
        }

        @Nullable CTrackSourceType source(int version) {
            return group == null ? CPlaylistFormat.sourceType(value, version) : group;
        }

        RawPlaylistEntry(String name, JsonElement value) {
            this(name, value, List.of());
        }
    }
}
