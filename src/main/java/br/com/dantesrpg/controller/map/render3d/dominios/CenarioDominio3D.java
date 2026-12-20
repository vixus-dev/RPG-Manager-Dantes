package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;

import java.util.List;
import java.util.Optional;

/**
 * Contrato visual para cenários 3D customizados de domínios (Grau 1 no interior da esfera
 * e Grau 2 Irrestrito no mapa aberto).
 *
 * <p>Convenção JavaFX 3D do tabuleiro:
 * <ul>
 *   <li>O chão está em {@code y = 0}; valores negativos de {@code y} apontam para cima (céu)
 *       e valores positivos apontam para baixo do chão.</li>
 *   <li>Cada célula {@code (tx, ty)} ocupa {@code [tx, tx + 1]} em X e {@code [ty, ty + 1]} em Z.</li>
 *   <li>Todo nó decorativo em {@link #getRaiz()} deve ter {@code mouseTransparent = true} para
 *       nunca bloquear cliques nas tiles ou miniaturas.</li>
 * </ul>
 */
public interface CenarioDominio3D {

    /** Grupo raiz com todos os elementos 3D decorativos do cenário (borda, céu, partículas, etc.). */
    Group getRaiz();

    /**
     * Avança animações contínuas do cenário (partículas, trem, flashes, chuva de sangue, arcos, etc.).
     *
     * @param dt delta de tempo em segundos (limitado pelo renderizador, tipicamente {@code <= 0.05})
     */
    default void atualizar(double dt) {
    }

    /**
     * Permite substituir visualmente o material do piso de cada célula dentro da área do domínio.
     *
     * @param x            coordenada X da célula no tabuleiro
     * @param y            coordenada Y da célula no tabuleiro
     * @param tileOriginal definição original da tile no {@code EstadoMapa}
     * @return material customizado para o piso dessa célula, ou {@code null} para manter o piso original
     */
    default PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        return null;
    }

    /**
     * Indica se as marcas translúcidas genéricas de zona de domínio ({@code marca:zona-*}) devem ser
     * suprimidas sobre o piso customizado deste cenário para preservar a nitidez do chão.
     */
    default boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    /**
     * Quando {@code true}, paredes dentro da área do domínio são convertidas visualmente em piso no
     * renderizador 3D para que o cenário posicione pilares/estruturas próprias em suas coordenadas
     * (ex.: salão do trono de {@code And Justice.. FOR MY SELF!}), preservando o mapa lógico intacto.
     */
    default boolean converterParedesEmPilares() {
        return false;
    }

    /**
     * Cor de fundo da {@code SubScene} (céu/vazio) enquanto o cenário estiver ativo.
     *
     * @param cameraDentroDaArea {@code true} quando a câmera/foco está dentro da área deste domínio
     * @return cor desejada para o fundo da cena, ou {@link Optional#empty()} para manter o fundo padrão
     */
    default Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.empty();
    }

    /**
     * Cor difusa opcional para tingir a parede interna da esfera de um domínio Grau 1 quando ela
     * permanecer visível.
     */
    default Optional<Color> getCorEsferaInterior() {
        return Optional.empty();
    }

    /**
     * Quando {@code true} (em domínios Grau 1), oculta visualmente a parede da esfera interna
     * (mantendo o nó no grafo para contratos de QA) para permitir ambientes abertos ao redor da arena
     * (estação com trem, oceano de gelo, cidade tech, arquibancada/flashes, vazio estrelado).
     */
    default boolean ocultarEsferaInterior() {
        return false;
    }

    /**
     * Multiplicador opcional de escala da esfera interior Grau 1 quando {@link #ocultarEsferaInterior()}
     * for {@code false} (ex.: {@code 2.0} para ampliar a abóbada ao redor da arena).
     */
    default double getFatorRaioEsferaInterior() {
        return 1.0;
    }

    /**
     * Coordenadas internas de paredes/pilares criadas pelo próprio domínio (ex.: grade de 1 pilar a cada 5 tiles
     * em {@code And Justice.. FOR MY SELF!}). Paredes originais do mapa dentro da área do domínio são sempre
     * removidas enquanto o domínio estiver ativo.
     */
    default List<CoordenadaMapa> getCoordenadasParedesProprias() {
        return List.of();
    }

    /** Libera referências, caches locais ou recursos do cenário ao encerrar o domínio ou fechar o 3D. */
    default void descartar() {
    }
}
