package gg.vape.service.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * Deep-copies JSON trees for the service's own storage.
 *
 * <p>Kept local to the service on purpose: {@code gg.vape.config.ConfigJsonUtils}
 * pulls in client-only types ({@code GuiComponent}, {@code Base64Util}), which
 * would drag half the game client into the standalone service jar. It also
 * cannot rely on {@link JsonElement#deepCopy()} — the same store class runs
 * inside the injected game process, where 1.7.10/1.8.9 ship Gson 2.2.4 and that
 * method does not exist. The recursion below is byte-for-byte equivalent to the
 * client helper, so both paths produce the same tree.
 */
public final class JsonCopy {
    private JsonCopy() {
    }

    public static JsonElement deepCopy(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return JsonNull.INSTANCE;
        }
        if (element.isJsonPrimitive()) {
            return element;
        }
        if (element.isJsonArray()) {
            JsonArray copy = new JsonArray();
            for (JsonElement child : element.getAsJsonArray()) {
                copy.add(deepCopy(child));
            }
            return copy;
        }
        JsonObject copy = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            copy.add(entry.getKey(), deepCopy(entry.getValue()));
        }
        return copy;
    }

    public static JsonObject deepCopy(JsonObject object) {
        return (JsonObject) deepCopy((JsonElement) object);
    }

    public static JsonArray deepCopy(JsonArray array) {
        return (JsonArray) deepCopy((JsonElement) array);
    }
}
