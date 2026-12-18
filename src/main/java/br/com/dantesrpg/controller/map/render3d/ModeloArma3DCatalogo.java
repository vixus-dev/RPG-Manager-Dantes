package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.ArmaMelee;
import br.com.dantesrpg.model.items.equipamentos.ArmaRanged;
import br.com.dantesrpg.model.items.equipamentos.Grimorio;
import br.com.dantesrpg.model.items.equipamentos.ImplementoMagico;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Catálogo somente-dados de modelos 3D de armas carregados de {@code /data/modelos3d/armas/*.json}.
 * Livre de dependências JavaFX para permitir execução em testes unitários headless.
 */
public final class ModeloArma3DCatalogo {
    public static final String PASTA_MODELOS = "/data/modelos3d/armas/";
    private static final ModeloArma3DCatalogo INSTANCIA = new ModeloArma3DCatalogo(true);

    private final ModeloEquipamento3DCatalogo nucleo;

    private ModeloArma3DCatalogo(boolean carregamentoAutomatico) {
        this.nucleo = new ModeloEquipamento3DCatalogo(
                PASTA_MODELOS, "ModeloArma3DCatalogo", carregamentoAutomatico);
    }

    public static ModeloArma3DCatalogo getInstance() {
        return INSTANCIA;
    }

    /** Cria uma instância isolada e vazia para testes unitários sem ler o diretório global de recursos. */
    public static ModeloArma3DCatalogo criarInstanciaParaTeste() {
        return new ModeloArma3DCatalogo(false);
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

    public synchronized Optional<Modelo3DDef> resolver(Arma arma) {
        return nucleo.resolver(listarCandidatos(arma));
    }

    public synchronized Optional<Modelo3DDef> resolver(String nomeOuChave) {
        return nucleo.resolver(listarCandidatos(nomeOuChave));
    }

    public synchronized String resolverChaveModelo(Arma arma) {
        return nucleo.resolverChaveModelo(listarCandidatos(arma));
    }

    public synchronized String resolverChaveModelo(String nomeOuChave) {
        return nucleo.resolverChaveModelo(listarCandidatos(nomeOuChave));
    }

    public static List<String> listarCandidatos(Arma arma) {
        if (arma == null) {
            return List.of();
        }
        List<String> candidatos = new ArrayList<>();
        String chaveCatalogo = arma.getChaveCatalogo();
        String nome = arma.getNome();

        ModeloEquipamento3DCatalogo.adicionar(candidatos, chaveCatalogo);
        ModeloEquipamento3DCatalogo.adicionar(candidatos, nome);
        ModeloEquipamento3DCatalogo.adicionar(candidatos, ModeloEquipamento3DCatalogo.removerSufixoInimigo(chaveCatalogo));
        ModeloEquipamento3DCatalogo.adicionar(candidatos, ModeloEquipamento3DCatalogo.removerSufixoInimigo(nome));

        Class<?> classe = arma.getClass();
        if (classe != ArmaMelee.class && classe != ArmaRanged.class
                && classe != ImplementoMagico.class && classe != Grimorio.class) {
            ModeloEquipamento3DCatalogo.adicionar(candidatos, classe.getSimpleName());
        }
        return candidatos;
    }

    public static List<String> listarCandidatos(String nomeOuChave) {
        return ModeloEquipamento3DCatalogo.listarCandidatos(nomeOuChave);
    }

    /**
     * Normaliza um identificador/nome/alias de arma para {@code snake_case} ASCII:
     * remove diacríticos, converte para minúsculas e troca sequências não alfanuméricas por {@code _},
     * preservando números e distinções como {@code v2}, {@code shiny}, {@code 2}, {@code curta} vs {@code longa}.
     */
    public static String normalizarChave(String valor) {
        return ModeloEquipamento3DCatalogo.normalizarChave(valor);
    }
}
