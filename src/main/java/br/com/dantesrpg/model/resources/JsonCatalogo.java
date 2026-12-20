package br.com.dantesrpg.model.resources;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.Reader;

public final class JsonCatalogo {
    private JsonCatalogo() {}

    public static JsonObject ler(String arquivo, Reader leitor) {
        JsonReader json = new JsonReader(leitor);
        json.setStrictness(Strictness.STRICT);
        try {
            JsonElement raiz = lerValor(json);
            if (!raiz.isJsonObject()) throw new IllegalArgumentException(arquivo + ": esperado objeto");
            if (json.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException(arquivo + ": conteúdo excedente");
            return raiz.getAsJsonObject();
        } catch (IOException | JsonParseException | IllegalStateException e) {
            throw new IllegalArgumentException(arquivo + " " + json.getPath() + ": " + e.getMessage(), e);
        }
    }

    // A leitura direta de um JsonObject pelo Gson descartaria silenciosamente chaves repetidas.
    private static JsonElement lerValor(JsonReader json) throws IOException {
        if (json.peek() == JsonToken.BEGIN_OBJECT) {
            JsonObject objeto = new JsonObject();
            json.beginObject();
            while (json.hasNext()) {
                String chave = json.nextName();
                if (objeto.has(chave)) throw new IllegalStateException("chave duplicada: " + chave);
                objeto.add(chave, lerValor(json));
            }
            json.endObject();
            return objeto;
        }
        if (json.peek() == JsonToken.BEGIN_ARRAY) {
            JsonArray lista = new JsonArray();
            json.beginArray();
            while (json.hasNext()) lista.add(lerValor(json));
            json.endArray();
            return lista;
        }
        return JsonParser.parseReader(json);
    }
}
