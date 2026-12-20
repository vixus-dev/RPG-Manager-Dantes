package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.items.equipamentos.Amuleto;

import java.util.List;
import java.util.Optional;

/**
 * Catálogo somente-dados de modelos 3D de amuletos carregados de {@code /data/modelos3d/amuletos/*.json}.
 * Livre de dependências JavaFX para permitir execução em testes unitários headless.
 */
public final class ModeloAmuleto3DCatalogo {
    public static final String PASTA_MODELOS = "/data/modelos3d/amuletos/";
    private static final ModeloAmuleto3DCatalogo INSTANCIA = new ModeloAmuleto3DCatalogo(true);

    private final ModeloEquipamento3DCatalogo nucleo;

    private ModeloAmuleto3DCatalogo(boolean carregamentoAutomatico) {
        this.nucleo = new ModeloEquipamento3DCatalogo(
                PASTA_MODELOS, "ModeloAmuleto3DCatalogo", carregamentoAutomatico);
    }

    public static ModeloAmuleto3DCatalogo getInstance() {
        return INSTANCIA;
    }

    /** Cria uma instância isolada e vazia para testes unitários sem ler o diretório global de recursos. */
    public static ModeloAmuleto3DCatalogo criarInstanciaParaTeste() {
        return new ModeloAmuleto3DCatalogo(false);
    }

    public synchronized void carregar() {
        nucleo.carregar();
    }

    public synchronized void recarregar() {
        nucleo.recarregar();
    }

    /** Registra uma definição JSON diretamente nesta instância (uso em testes de contrato). */
    public synchronized void registrarJsonParaTeste(String nomeArquivo, String json) {
        nucleo.registrarJsonParaTeste(nomeArquivo, json);
    }

    public synchronized int getQuantidadeModelos() {
        return nucleo.getQuantidadeModelos();
    }

    public synchronized Optional<Modelo3DDef> resolver(Amuleto amuleto) {
        return nucleo.resolver(listarCandidatos(amuleto));
    }

    public synchronized Optional<Modelo3DDef> resolver(String nomeOuChave) {
        return nucleo.resolver(listarCandidatos(nomeOuChave));
    }

    public synchronized String resolverChaveModelo(Amuleto amuleto) {
        return nucleo.resolverChaveModelo(listarCandidatos(amuleto));
    }

    public synchronized String resolverChaveModelo(String nomeOuChave) {
        return nucleo.resolverChaveModelo(listarCandidatos(nomeOuChave));
    }

    public static List<String> listarCandidatos(Amuleto amuleto) {
        if (amuleto == null) {
            return List.of();
        }
        return listarCandidatos(amuleto.getNome());
    }

    public static List<String> listarCandidatos(String nomeOuChave) {
        return ModeloEquipamento3DCatalogo.listarCandidatos(nomeOuChave);
    }

    /** Normaliza identificador, nome ou alias de amuleto para {@code snake_case} ASCII. */
    public static String normalizarChave(String valor) {
        return ModeloEquipamento3DCatalogo.normalizarChave(valor);
    }
}
