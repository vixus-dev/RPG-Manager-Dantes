package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.items.equipamentos.Armadura;

import java.util.List;
import java.util.Optional;

/**
 * Catálogo somente-dados de modelos 3D de armaduras carregados de {@code /data/modelos3d/armaduras/*.json}.
 * Livre de dependências JavaFX para permitir execução em testes unitários headless.
 */
public final class ModeloArmadura3DCatalogo {
    public static final String PASTA_MODELOS = "/data/modelos3d/armaduras/";
    private static final ModeloArmadura3DCatalogo INSTANCIA = new ModeloArmadura3DCatalogo(true);

    private final ModeloEquipamento3DCatalogo nucleo;

    private ModeloArmadura3DCatalogo(boolean carregamentoAutomatico) {
        this.nucleo = new ModeloEquipamento3DCatalogo(
                PASTA_MODELOS, "ModeloArmadura3DCatalogo", carregamentoAutomatico);
    }

    public static ModeloArmadura3DCatalogo getInstance() {
        return INSTANCIA;
    }

    /** Cria uma instância isolada e vazia para testes unitários sem ler o diretório global de recursos. */
    public static ModeloArmadura3DCatalogo criarInstanciaParaTeste() {
        return new ModeloArmadura3DCatalogo(false);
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

    public synchronized Optional<Modelo3DDef> resolver(Armadura armadura) {
        return nucleo.resolver(listarCandidatos(armadura));
    }

    public synchronized Optional<Modelo3DDef> resolver(String nomeOuChave) {
        return nucleo.resolver(listarCandidatos(nomeOuChave));
    }

    public synchronized String resolverChaveModelo(Armadura armadura) {
        return nucleo.resolverChaveModelo(listarCandidatos(armadura));
    }

    public synchronized String resolverChaveModelo(String nomeOuChave) {
        return nucleo.resolverChaveModelo(listarCandidatos(nomeOuChave));
    }

    public static List<String> listarCandidatos(Armadura armadura) {
        if (armadura == null) {
            return List.of();
        }
        return listarCandidatos(armadura.getNome());
    }

    public static List<String> listarCandidatos(String nomeOuChave) {
        return ModeloEquipamento3DCatalogo.listarCandidatos(nomeOuChave);
    }

    /** Normaliza identificador, nome ou alias de armadura para {@code snake_case} ASCII. */
    public static String normalizarChave(String valor) {
        return ModeloEquipamento3DCatalogo.normalizarChave(valor);
    }
}
