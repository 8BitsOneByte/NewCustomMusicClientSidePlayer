package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

record CPlaylistTracks(List<Identifier> valid, List<JsonElement> rejected) {
    static CPlaylistTracks parse(@Nullable JsonElement raw, CTrackSourceType type, CPlaylistIssues issues) {
        if (!(raw instanceof JsonArray tracks)) {
            issues.add("tracks", CPlaylistIssues.Reason.INVALID_TYPE, raw);
            return new CPlaylistTracks(List.of(), List.of());
        }
        var valid = new LinkedHashSet<Identifier>();
        var rejected = new ArrayList<JsonElement>();
        for (int i = 0; i < tracks.size(); i++) {
            JsonElement value = tracks.get(i);
            if (CPlaylistIssues.empty(value)) continue;
            CPlaylistIssues.Reason reason;
            if (!(value instanceof JsonPrimitive text) || !text.isString()) {
                reason = CPlaylistIssues.Reason.INVALID_TYPE;
            } else {
                String idText = text.getAsString();
                if (idText.equals(":")) continue;
                Identifier id = Identifier.tryParse(idText);
                if (id == null || id.getPath().isEmpty()) {
                    reason = CPlaylistIssues.Reason.INVALID_ID;
                } else if (!type.accepts(id)) {
                    reason = CPlaylistIssues.Reason.INVALID_SOURCE_FORMAT;
                } else {
                    valid.add(id);
                    continue;
                }
            }
            issues.add("tracks[" + i + "]", reason, value);
            rejected.add(value);
        }
        return new CPlaylistTracks(List.copyOf(valid), List.copyOf(rejected));
    }
}
