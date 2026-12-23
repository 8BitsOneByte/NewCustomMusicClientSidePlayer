package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;
import org.jspecify.annotations.Nullable;

record CPlaylistEntry(CPlaylistData data, CPlaylistIssues issues, boolean conflict,
                      boolean unreadableTracks, List<JsonElement> rejectedTracks, boolean invalidTime) {
    static CPlaylistEntry parse(String name, JsonElement raw, CTrackSourceType type, int version, long fallbackTime) {
        if (!(raw instanceof JsonObject) && !(version == 1 && raw.isJsonArray())) {
            CPlaylistIssues issues = new CPlaylistIssues(null);
            issues.add("$", CPlaylistIssues.Reason.INVALID_TYPE, raw);
            checkName(name, issues);
            return new CPlaylistEntry(new CPlaylistData(type, List.of(), 0), issues, false, true, List.of(), false);
        }
        JsonObject object = raw instanceof JsonObject value ? value : new JsonObject();
        CPlaylistIssues issues = new CPlaylistIssues(object.get("invalidData"));
        checkName(name, issues);
        CTrackSourceType declared = CPlaylistFormat.sourceType(raw, version);
        if (declared == null) {
            JsonElement source = object.get("sourceType");
            issues.add("sourceType", source instanceof JsonPrimitive text && text.isString()
                ? CPlaylistIssues.Reason.INVALID_VALUE : CPlaylistIssues.Reason.INVALID_TYPE, source);
        }
        JsonElement tracks = raw.isJsonArray() ? raw : object.get("tracks");
        CPlaylistTracks parsed = CPlaylistTracks.parse(tracks, type, issues);
        JsonElement time = object.get("modifiedAt");
        long timestamp = timestamp(time);
        boolean invalidTime = timestamp < 0 && !(version == 1 && time == null);
        if (invalidTime) {
            issues.add("modifiedAt", time instanceof JsonPrimitive number && number.isNumber()
                ? CPlaylistIssues.Reason.INVALID_VALUE : CPlaylistIssues.Reason.INVALID_TYPE, time);
        }
        return new CPlaylistEntry(new CPlaylistData(type, parsed.valid(), timestamp < 0 ? fallbackTime : timestamp),
            issues, declared != null && declared != type, !(tracks instanceof JsonArray), parsed.rejected(), invalidTime);
    }

    static void checkName(String name, CPlaylistIssues issues) {
        if (CPlaylistNames.tooLong(name) && !name.isBlank()) {
            issues.add("$name", CPlaylistIssues.Reason.INVALID_LENGTH, new JsonPrimitive(name));
        }
    }

    private static long timestamp(@Nullable JsonElement time) {
        if (time instanceof JsonPrimitive number && number.isNumber()) {
            try {
                return number.getAsBigDecimal().longValueExact();
            } catch (ArithmeticException | NumberFormatException ignored) {
                return -1;
            }
        }
        return -1;
    }

    CPlaylistRepository.PlaylistStatus status() {
        if (conflict) return CPlaylistRepository.PlaylistStatus.SOURCE_CONFLICT;
        return issues.isEmpty() ? CPlaylistRepository.PlaylistStatus.NORMAL : CPlaylistRepository.PlaylistStatus.DAMAGED;
    }

    static JsonObject encode(CPlaylistData data, @Nullable JsonElement original, CPlaylistIssues issues) {
        JsonObject result = original instanceof JsonObject object ? object.deepCopy() : new JsonObject();
        JsonArray tracks = new JsonArray();
        data.tracks().stream().distinct().forEach(id -> tracks.add(id.toString()));
        result.addProperty("sourceType", data.sourceType().name());
        result.add("tracks", tracks);
        result.addProperty("modifiedAt", data.modifiedAt());
        issues.writeTo(result);
        return result;
    }
}
