package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.resources.FileLoader;
import com.google.gson.Gson;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Catálogo somente-dados de miniaturas 3D carregadas de /data/modelos3d/*.json. */
public final class Modelo3DCatalogo {
    public static final String PASTA_MODELOS = "/data/modelos3d/";
    private static final Modelo3DCatalogo INSTANCIA = new Modelo3DCatalogo();

    private final Gson gson = new Gson();
    private final Map<String, EntradaModelo> porChave = new LinkedHashMap<>();
    private final Map<String, EntradaModelo> porChaveCompacta = new LinkedHashMap<>();
    private boolean carregado;

    private Modelo3DCatalogo() {
    }

    public static Modelo3DCatalogo getInstance() {
        return INSTANCIA;
    }

    public synchronized void carregar() {
        if (carregado) {
            return;
        }
        recarregar();
    }

    public synchronized void recarregar() {
        porChave.clear();
        porChaveCompacta.clear();
        List<String> arquivos = FileLoader.listarArquivosDeDiretorio(PASTA_MODELOS, ".json");
        for (String arquivo : arquivos) {
            carregarArquivo(arquivo);
        }
        carregado = true;
    }

    private void carregarArquivo(String nomeArquivo) {
        String caminho = PASTA_MODELOS + nomeArquivo;
        try (InputStream is = FileLoader.carregarArquivoOpcional(caminho)) {
            if (is == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                Modelo3DDef modelo = gson.fromJson(reader, Modelo3DDef.class);
                if (modelo == null || modelo.getPecas().isEmpty()) {
                    return;
                }
                String baseArquivo = normalizarChave(removerExtensao(nomeArquivo));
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
        } catch (Exception e) {
            System.err.println("[Modelo3DCatalogo] Falha ao carregar " + caminho + ": " + e.getMessage());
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

    public synchronized Optional<Modelo3DDef> resolver(Personagem personagem) {
        EntradaModelo entrada = resolverEntrada(personagem);
        return entrada == null ? Optional.empty() : Optional.of(entrada.modelo());
    }

    public synchronized String resolverChaveModelo(Personagem personagem) {
        EntradaModelo entrada = resolverEntrada(personagem);
        return entrada == null ? "" : entrada.chaveCanonica();
    }

    private EntradaModelo resolverEntrada(Personagem personagem) {
        carregar();
        if (personagem == null || porChave.isEmpty()) {
            return null;
        }
        List<String> candidatos = listarCandidatos(personagem);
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

    static List<String> listarCandidatos(Personagem personagem) {
        if (personagem == null) {
            return List.of();
        }
        Personagem referencia = (personagem.isClone() && personagem.getCriador() != null)
                ? personagem.getCriador()
                : personagem;

        List<String> baseCandidatos = new ArrayList<>();
        String bestiarioId = referencia.getBestiarioId();
        String nomeBaseImagem = referencia.getNomeBaseImagem();
        String jsonBase = removerExtensao(referencia.getJsonFileName());
        String nome = referencia.getNome();

        if (referencia.isRadiante()) {
            adicionar(baseCandidatos, comSufixoRadiante(bestiarioId));
            adicionar(baseCandidatos, comSufixoRadiante(nomeBaseImagem));
            adicionar(baseCandidatos, comSufixoRadiante(removerSufixoRadiante(limparSpawn(nome))));
        }

        adicionar(baseCandidatos, bestiarioId);
        adicionar(baseCandidatos, nomeBaseImagem);
        adicionar(baseCandidatos, jsonBase);
        adicionar(baseCandidatos, nome);

        adicionar(baseCandidatos, limparSpawn(bestiarioId));
        adicionar(baseCandidatos, removerSufixoRadiante(limparSpawn(bestiarioId)));
        adicionar(baseCandidatos, limparSpawn(nomeBaseImagem));
        adicionar(baseCandidatos, removerSufixoRadiante(limparSpawn(nomeBaseImagem)));
        adicionar(baseCandidatos, limparSpawn(nome));
        adicionar(baseCandidatos, removerSufixoRadiante(limparSpawn(nome)));

        if (referencia.getRaca() == null || !referencia.getRaca().isTransformed()) {
            return baseCandidatos;
        }

        List<String> candidatos = new ArrayList<>(baseCandidatos.size() * 2);
        for (String base : baseCandidatos) {
            candidatos.add(base + "_transformado");
        }
        candidatos.addAll(baseCandidatos);
        return candidatos;
    }

    private static String comSufixoRadiante(String valor) {
        String limpo = removerSufixoRadiante(limparSpawn(valor));
        return limpo.isEmpty() ? "" : limpo + "_radiante";
    }

    private static void adicionar(List<String> lista, String valor) {
        String chave = normalizarChave(valor);
        if (!chave.isEmpty() && !lista.contains(chave)) {
            lista.add(chave);
        }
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

    private static String limparSpawn(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.trim()
                .replaceFirst("(?i)^servo:\\s*", "")
                .replaceFirst("(?i)_aliado$", "")
                .replaceAll("\\s+\\d+$", "")
                .trim();
    }

    private static String removerSufixoRadiante(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.trim()
                .replaceFirst("(?i)\\s+radiante(?:\\s+\\d+)?$", "")
                .trim();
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
