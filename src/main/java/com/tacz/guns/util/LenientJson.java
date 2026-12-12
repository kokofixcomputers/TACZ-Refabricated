package com.tacz.guns.util;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;

import java.io.IOException;
import java.io.Reader;

/** Pack files contain comments; 26.x GsonHelper parses strictly, so use the old lenient behaviour. */
public final class LenientJson {
    private LenientJson() {
    }

    public static <T> T fromJson(Gson gson, Reader reader, Class<T> type) {
        try {
            JsonReader jsonReader = new JsonReader(reader);
            jsonReader.setStrictness(Strictness.LENIENT);
            T result = gson.getAdapter(type).read(jsonReader);
            if (result == null) {
                throw new JsonParseException("JSON data was null or empty");
            }
            return result;
        } catch (IOException e) {
            throw new JsonParseException(e);
        }
    }
}
