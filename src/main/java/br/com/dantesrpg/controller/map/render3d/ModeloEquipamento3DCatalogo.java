package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.resources.FileLoader;
import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Núcleo compartilhado de catálogo somente-dados para modelos 3D de equipamentos
 * carregados de {@code /data/modelos3d/<categoria>/*.json}.
 * Livre de dependências JavaFX para permitir execução em testes unitários headless.
 */
final class ModeloEquipamento3DCatalogo {
    private static final Pattern SUFIXO_INIMIGO = Pattern.compile("(?i)(?:\\[inimigo\\]|_inimigo)$");

    private final Gson gson = new Gson();
    private final Map<String, EntradaModelo> porChave = new LinkedHashMap<>();
    private final Map<String, EntradaModelo> porChaveCompacta = new LinkedHashMap<>();
    private final String pastaModelos;
    private final String tagLog;
    private final boolean carregamentoAutomatico;
    private boolean carregado;

    ModeloEquipamento3DCatalogo(String pastaModelos, String tagLog, boolean carregamentoAutomatico) {
        this.pastaModelos = pastaModelos;
        this.tagLog = tagLog;
        this.carregamentoAutomatico = carregamentoAutomatico;
        this.carregado = !carregamentoAutomatico;
    }

    synchronized void carregar() {
        if (carregado || !carregamentoAutomatico) {
            return;
        }
        recarregar();
    }

    synchronized void recarregar() {
        porChave.clear();
        porChaveCompacta.clear();
        if (carregamentoAutomatico) {
            List<String> arquivos = FileLoader.listarArquivosDeDiretorio(pastaModelos, ".json");
            for (String arquivo : arquivos) {
                carregarArquivo(arquivo);
            }
        }
        carregado = true;
    }

    synchronized void registrarJsonParaTeste(String nomeArquivo, String json) {
        if (json == null || json.isBlank()) {
            return;
        }
        Modelo3DDef modelo = gson.fromJson(json, Modelo3DDef.class);
        registrarModelo(nomeArquivo, modelo);
    }

    synchronized int getQuantidadeModelos() {
        carregar();
        Set<EntradaModelo> unicos = new LinkedHashSet<>(porChave.values());
        return unicos.size();
    }

    synchronized Optional<Modelo3DDef> resolver(List<String> candidatos) {
        EntradaModelo entrada = resolverEntrada(candidatos);
        return entrada == null ? Optional.empty() : Optional.of(entrada.modelo());
    }

    synchronized String resolverChaveModelo(List<String> candidatos) {
        EntradaModelo entrada = resolverEntrada(candidatos);
        return entrada == null ? "" : entrada.chaveCanonica();
    }

    private void carregarArquivo(String nomeArquivo) {
        String caminho = pastaModelos + nomeArquivo;
        try (InputStream is = FileLoader.carregarArquivoOpcional(caminho)) {
            if (is == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                Modelo3DDef modelo = gson.fromJson(reader, Modelo3DDef.class);
                registrarModelo(nomeArquivo, modelo);
            }
        } catch (Exception e) {
            System.err.println("[" + tagLog + "] Falha ao carregar " + caminho + ": " + e.getMessage());
        }
    }

    private void registrarModelo(String nomeArquivo, Modelo3DDef modelo) {
        if (modelo == null || modelo.getPecas().isEmpty()) {
            return;
        }
        String apenasNome = extrairNomeArquivo(nomeArquivo);
        String baseArquivo = normalizarChave(removerExtensao(apenasNome));
        String idModelo = normalizarChave(modelo.getId());
        String chaveCanonica = !idModelo.isEmpty() ? idModelo : baseArquivo;
        if (chaveCanonica.isEmpty()) {
            return;
        }
        EntradaModelo entrada = new EntradaModelo(chaveCanonica, modelo);
        registrar(baseArquivo, entrada, true);
        registrar(idModelo, entrada, true);
        for (String alias : modelo.getAliases()) {
            registrar(normalizarChave(alias), entrada, false);
        }
    }

    private void registrar(String chave, EntradaModelo entrada, boolean sobrescrever) {
        if (chave == null || chave.isEmpty()) {
            return;
        }
        if (sobrescrever) {
            porChave.put(chave, entrada);
        } else {
            porChave.putIfAbsent(chave, entrada);
        }
        porChaveCompacta.putIfAbsent(chave.replace("_", ""), entrada);
    }

    private EntradaModelo resolverEntrada(List<String> candidatos) {
        carregar();
        if (candidatos == null || candidatos.isEmpty() || porChave.isEmpty()) {
            return null;
        }
        for (String candidato : candidatos) {
            EntradaModelo exato = porChave.get(candidato);
            if (exato != null) {
                return exato;
            }
        }
        for (String candidato : candidatos) {
            EntradaModelo compacto = porChaveCompacta.get(candidato.replace("_", ""));
            if (compacto != null) {
                return compacto;
            }
        }
        return null;
    }

    static List<String> listarCandidatos(String nomeOuChave) {
        if (nomeOuChave == null || nomeOuChave.isBlank()) {
            return List.of();
        }
        List<String> candidatos = new ArrayList<>();
        adicionar(candidatos, nomeOuChave);
        adicionar(candidatos, removerSufixoInimigo(nomeOuChave));
        return candidatos;
    }

    static String normalizarChave(String valor) {
        if (valor == null) {
            return "";
        }
        String semAcentos = Normalizer.normalize(valor.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcentos
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }

    static void adicionar(List<String> lista, String valor) {
        String chave = normalizarChave(valor);
        if (!chave.isEmpty() && !lista.contains(chave)) {
            lista.add(chave);
        }
    }

    static String removerSufixoInimigo(String valor) {
        if (valor == null || valor.isBlank()) {
            return "";
        }
        String limpo = SUFIXO_INIMIGO.matcher(valor.trim()).replaceFirst("").trim();
        return limpo.equals(valor.trim()) ? "" : limpo;
    }

    private static String extrairNomeArquivo(String caminho) {
        if (caminho == null) {
            return "";
        }
        String normalizado = caminho.replace('\\', '/');
        int ultimaBarra = normalizado.lastIndexOf('/');
        return ultimaBarra >= 0 ? normalizado.substring(ultimaBarra + 1) : normalizado;
    }

    private static String removerExtensao(String arquivo) {
        if (arquivo == null) {
            return "";
        }
        int ponto = arquivo.lastIndexOf('.');
        return ponto > 0 ? arquivo.substring(0, ponto) : arquivo;
    }

    private record EntradaModelo(String chaveCanonica, Modelo3DDef modelo) {
    }
}
