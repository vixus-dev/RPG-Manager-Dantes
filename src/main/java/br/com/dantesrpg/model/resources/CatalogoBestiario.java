package br.com.dantesrpg.model.resources;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** O ID é global. A origem física, o andar de balanceamento e os encontros são independentes. */
public final class CatalogoBestiario {
    private static final String COMUM = "bestiario.json";
    private static final String INDICE = "bestiario/indice.json";
    private static final Gson GSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
    private static final TypeToken<Map<String, Object>> TIPO = new TypeToken<>() {};

    private CatalogoBestiario() {}

    private static JsonObject ler(String arquivo) {
        String caminho = "/data/" + arquivo;
        try (var fluxo = FileLoader.carregarArquivo(caminho)) {
            if (fluxo == null) throw new IllegalArgumentException(caminho + ": arquivo ausente");
            return JsonCatalogo.ler(caminho, new InputStreamReader(fluxo, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(caminho + ": falha de leitura", e);
        }
    }

    private static Map<String, String> indice() {
        Map<String, String> arquivos = new LinkedHashMap<>();
        ler(INDICE).entrySet().forEach(e -> {
            var valor = e.getValue();
            if (e.getKey().isBlank() || !valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isString()
                    || !valor.getAsString().matches("andar-[a-z0-9.-]+\\.json")) {
                throw new IllegalArgumentException(INDICE + ": arquivo inválido para " + e.getKey());
            }
            String arquivo = "bestiario/" + valor.getAsString();
            if (arquivos.containsValue(arquivo)) throw new IllegalArgumentException(INDICE + ": repetido " + arquivo);
            arquivos.put(e.getKey(), arquivo);
        });
        return arquivos;
    }

    public static List<String> arquivos() {
        List<String> nomes = new ArrayList<>();
        nomes.add(COMUM);
        nomes.addAll(indice().values());
        return nomes;
    }

    public static Map<String, Map<String, Object>> carregar() {
        Map<String, Map<String, Object>> registros = new LinkedHashMap<>();
        for (String arquivo : arquivos()) {
            ler(arquivo).entrySet().forEach(e -> {
                String id = e.getKey();
                String origem = arquivo + " / " + id;
                if (id.isBlank() || !e.getValue().isJsonObject())
                    throw new IllegalArgumentException(origem + ": registro inválido");
                Map<String, Object> dados = GSON.fromJson(e.getValue(), TIPO);
                validar(origem, dados);
                if (registros.putIfAbsent(id, dados) != null)
                    throw new IllegalArgumentException(origem + ": ID duplicado");
            });
        }
        return registros;
    }

    private static void validar(String origem, Map<String, Object> dados) {
        if (dados.containsKey("andar") && (!(dados.get("andar") instanceof String s) || s.isBlank()))
            throw new IllegalArgumentException(origem + ".andar: esperado texto");
        for (String campo : List.of("andares", "tags", "habilidadesNaturais")) {
            if (!dados.containsKey(campo)) continue;
            if (!(dados.get(campo) instanceof List<?> lista)
                    || lista.stream().anyMatch(v -> !(v instanceof String s) || s.isBlank()))
                throw new IllegalArgumentException(origem + "." + campo + ": esperada lista de textos");
        }
    }

    public static List<String> andares(Map<String, Object> dados) {
        if (dados.get("andares") instanceof List<?> lista)
            return lista.stream().map(String.class::cast).map(String::trim).toList();
        return List.of(dados.getOrDefault("andar", "Não informado").toString().trim());
    }

    public static boolean disponivel(Map<String, Object> dados, String andar) {
        return andares(dados).contains(andar);
    }

    public static void salvar(String id, Map<String, Object> dados) throws IOException {
        // Alterar o andar de origem no formulário não move uma entrada existente.
        String destino = null;
        for (String arquivo : arquivos()) {
            if (!ler(arquivo).has(id)) continue;
            if (destino != null) throw new IllegalArgumentException(arquivo + " / " + id + ": ID duplicado");
            destino = arquivo;
        }
        if (destino == null) destino = dados.containsKey("andares") ? COMUM : indice().getOrDefault(dados.get("andar"), COMUM);
        validar(destino + " / " + id, dados);
        JsonObject conteudo = ler(destino);
        conteudo.add(id, GSON.toJsonTree(dados));

        // Na distribuição, resources/ tem precedência sobre o classpath do JAR no FileLoader.
        Path raiz = Files.isDirectory(Path.of("src/main/resources")) ? Path.of("src/main/resources") : Path.of("resources");
        Path alvo = raiz.resolve("data").resolve(destino);
        Files.createDirectories(alvo.getParent());
        Path temporario = Files.createTempFile(alvo.getParent(), "bestiario-", ".tmp");
        try {
            Files.writeString(temporario, GSON.toJson(conteudo) + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(temporario, alvo, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, alvo, StandardCopyOption.REPLACE_EXISTING);
            }
            FileLoader.limparCaches();
        } finally {
            Files.deleteIfExists(temporario);
        }
    }
}
