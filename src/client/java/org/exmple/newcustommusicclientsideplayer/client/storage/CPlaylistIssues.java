package org.exmple.newcustommusicclientsideplayer.client.storage;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

final class CPlaylistIssues {
    enum Reason {
        MISSING_FIELD, INVALID_TYPE, INVALID_VALUE, INVALID_LENGTH, INVALID_RECORD, INVALID_ID, INVALID_SOURCE_FORMAT
    }

    private static final Pattern PATH = Pattern.compile(
        "(?:\\$|\\$name|[a-zA-Z_][a-zA-Z_0-9]*)(?:\\[[0-9]+]|\\.[a-zA-Z_][a-zA-Z_0-9]*)*");
    private final JsonArray records = new JsonArray();

    CPlaylistIssues(@Nullable JsonElement stored) {
        if (stored == null || stored.isJsonNull()) return;
        if (!(stored instanceof JsonArray array)) {
            add("invalidData", Reason.INVALID_TYPE, stored);
            return;
        }
        for (int i = 0; i < array.size(); i++) {
            JsonElement item = array.get(i);
            if (empty(item)) continue;
            if (item instanceof JsonObject record && valid(record)) {
                records.add(record);
            } else {
                add("invalidData[" + i + "]", Reason.INVALID_RECORD, item);
            }
        }
    }

    static boolean empty(JsonElement value) {
        return value.isJsonNull()
            || value instanceof JsonArray array && array.isEmpty()
            || value instanceof JsonObject object && object.isEmpty()
            || value instanceof JsonPrimitive text && text.isString() && text.getAsString().isBlank();
    }

    private static boolean valid(JsonObject record) {
        if (!(record.get("path") instanceof JsonPrimitive path && path.isString() && PATH.matcher(path.getAsString()).matches())
            || !(record.get("reason") instanceof JsonPrimitive reason && reason.isString() && !reason.getAsString().isBlank())) {
            return false;
        }
        if (record.has("value")) return true;
        for (Reason known : Reason.values()) {
            if (known.name().equals(reason.getAsString())) return known == Reason.MISSING_FIELD;
        }
        return true;
    }

    void add(String path, Reason reason, @Nullable JsonElement value) {
        JsonObject record = new JsonObject();
        record.addProperty("path", path);
        record.addProperty("reason", value == null ? Reason.MISSING_FIELD.name() : reason.name());
        if (value != null) record.add("value", value);
        records.add(record);
    }

    boolean isEmpty() {
        return records.isEmpty();
    }

    void writeTo(JsonObject target) {
        if (records.isEmpty()) target.remove("invalidData");
        else target.add("invalidData", records.deepCopy());
    }
}
