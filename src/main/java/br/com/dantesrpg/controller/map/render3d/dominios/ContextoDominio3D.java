package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.controller.map.render3d.EsferaDominio3D;
import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.map.EstadoMapa;
import br.com.dantesrpg.model.map.TerrainData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Contexto geométrico e lógico imutável fornecido na construção de um {@link CenarioDominio3D}.
 * Centraliza limites, células válidas, paredes internas e bordas pré-calculadas do domínio.
 */
public final class ContextoDominio3D {

    /** Ponto 2D em coordenadas do plano do tabuleiro (X, Z). */
    public record Ponto2D(double x, double z) {
    }

    /**
     * Segmento de borda externa do domínio em coordenadas do mundo (X, Z),
     * acompanhado de sua normal unitária apontando para fora da área.
     */
    public record SegmentoBorda(double x1, double z1, double x2, double z2, double normalX, double normalZ) {
        public double comprimento() {
            return Math.hypot(x2 - x1, z2 - z1);
        }

        public double meioX() {
            return (x1 + x2) * 0.5;
        }

        public double meioZ() {
            return (z1 + z2) * 0.5;
        }
    }

    private final Dominio dominio;
    private final EstadoMapa estadoMapa;
    private final EsferaDominio3D.Esfera esfera;
    private final int minX;
    private final int maxX;
    private final int minY;
    private final int maxY;
    private final List<CoordenadaMapa> celulas;
    private final Set<Long> chavesCelulas;
    private final List<CoordenadaMapa> paredesInternas;
    private final List<SegmentoBorda> segmentosBorda;
    private final List<SegmentoBorda> segmentosBordaMesclados;
    private final List<Ponto2D> verticesBorda;

    public ContextoDominio3D(Dominio dominio, EstadoMapa estadoMapa, EsferaDominio3D.Esfera esfera) {
        this.dominio = Objects.requireNonNull(dominio, "dominio");
        this.estadoMapa = estadoMapa;
        this.esfera = esfera != null ? esfera : EsferaDominio3D.calcular(dominio);

        List<CoordenadaMapa> listaCelulas = new ArrayList<>();
        Set<Long> conjuntoChaves = new HashSet<>();
        List<CoordenadaMapa> listaParedes = new ArrayList<>();
        int cMinX = Integer.MAX_VALUE;
        int cMaxX = Integer.MIN_VALUE;
        int cMinY = Integer.MAX_VALUE;
        int cMaxY = Integer.MIN_VALUE;

        for (long key : dominio.getCoordenadas()) {
            int tx = (int) (key >> 32);
            int ty = (int) key;
            if (estadoMapa != null && !estadoMapa.contem(tx, ty)) {
                continue;
            }
            CoordenadaMapa coord = new CoordenadaMapa(tx, ty);
            listaCelulas.add(coord);
            conjuntoChaves.add(key);
            cMinX = Math.min(cMinX, tx);
            cMaxX = Math.max(cMaxX, tx);
            cMinY = Math.min(cMinY, ty);
            cMaxY = Math.max(cMaxY, ty);
            if (isParedeVisualEm(estadoMapa, tx, ty)) {
                listaParedes.add(coord);
            }
        }

        if (listaCelulas.isEmpty()) {
            int[] lim = dominio.getLimites();
            cMinX = lim[0];
            cMaxX = lim[1];
            cMinY = lim[2];
            cMaxY = lim[3];
        }

        this.minX = cMinX;
        this.maxX = cMaxX;
        this.minY = cMinY;
        this.maxY = cMaxY;
        this.celulas = Collections.unmodifiableList(listaCelulas);
        this.chavesCelulas = Collections.unmodifiableSet(conjuntoChaves);
        this.paredesInternas = Collections.unmodifiableList(listaParedes);
        this.segmentosBorda = Collections.unmodifiableList(
                DominioVisualUtil.calcularSegmentosBorda(this.celulas, this.chavesCelulas));
        this.segmentosBordaMesclados = Collections.unmodifiableList(
                DominioVisualUtil.mesclarSegmentosBorda(this.segmentosBorda));
        this.verticesBorda = Collections.unmodifiableList(
                DominioVisualUtil.extrairVerticesBorda(this.segmentosBordaMesclados));
    }

    private static boolean isParedeVisualEm(EstadoMapa estado, int x, int y) {
        return estado != null && estado.contem(x, y)
                && estado.isParede(x, y)
                && estado.getTerreno(x, y) != TerrainData.TipoTerreno.OBJETO;
    }

    public Dominio dominio() {
        return dominio;
    }

    public EstadoMapa estadoMapa() {
        return estadoMapa;
    }

    public EsferaDominio3D.Esfera esfera() {
        return esfera;
    }

    /** Menor índice X de célula do domínio (mundo inicia em {@code minX}). */
    public int minX() {
        return minX;
    }

    /** Maior índice X de célula do domínio (mundo termina em {@code maxX + 1}). */
    public int maxX() {
        return maxX;
    }

    /** Menor índice Y/Z de célula do domínio (mundo inicia em {@code minY}). */
    public int minY() {
        return minY;
    }

    /** Maior índice Y/Z de célula do domínio (mundo termina em {@code maxY + 1}). */
    public int maxY() {
        return maxY;
    }

    /** Largura da área do domínio em tiles (eixo X). */
    public double largura() {
        return Math.max(1.0, (maxX - minX) + 1.0);
    }

    /** Profundidade da área do domínio em tiles (eixo Z). */
    public double profundidade() {
        return Math.max(1.0, (maxY - minY) + 1.0);
    }

    /** Centro geométrico X da esfera/área em coordenadas do mundo. */
    public double centroX() {
        return esfera.centroX();
    }

    /** Centro geométrico Z da esfera/área em coordenadas do mundo. */
    public double centroZ() {
        return esfera.centroZ();
    }

    /** Raio da esfera envolvente em tiles. */
    public double raio() {
        return esfera.raio();
    }

    public boolean isGrau1() {
        return dominio.isGrau1();
    }

    public boolean isIrrestrito() {
        return dominio.isIrrestrito();
    }

    /** Todas as células válidas dentro do domínio (recortadas ao mapa quando presente). */
    public List<CoordenadaMapa> celulas() {
        return celulas;
    }

    /** Células dentro do domínio que são paredes visuais no mapa original. */
    public List<CoordenadaMapa> paredesInternas() {
        return paredesInternas;
    }

    /** Segmentos unitários de 1 tile ao longo de toda a fronteira do domínio. */
    public List<SegmentoBorda> segmentosBorda() {
        return segmentosBorda;
    }

    /** Segmentos de borda colineares mesclados (ideais para cordas, vigas e cercas contínuas). */
    public List<SegmentoBorda> segmentosBordaMesclados() {
        return segmentosBordaMesclados;
    }

    /** Vértices únicos dos cantos da borda mesclada (ideais para postes de ringue ou cerca). */
    public List<Ponto2D> verticesBorda() {
        return verticesBorda;
    }

    public boolean contemCelula(int x, int y) {
        return chavesCelulas.contains(Dominio.coordKey(x, y));
    }

    public boolean isParedeOriginal(int x, int y) {
        return isParedeVisualEm(estadoMapa, x, y);
    }

    /**
     * Verifica se um ponto no plano do mundo {@code (worldX, worldZ)} está dentro da área do domínio.
     */
    public boolean contemPontoMundo(double worldX, double worldZ) {
        int tx = (int) Math.floor(worldX);
        int ty = (int) Math.floor(worldZ);
        if (!chavesCelulas.isEmpty()) {
            return chavesCelulas.contains(Dominio.coordKey(tx, ty));
        }
        return dominio.contemCoordenada(tx, ty);
    }

    /**
     * Calcula as coordenadas internas de pilares deste contexto em grade regular de passo 5
     * (1 pilar a cada 5 tiles = 4 tiles livres entre pilares e entre a borda e a primeira fileira),
     * evitando a célula central/dono do domínio.
     */
    public List<CoordenadaMapa> calcularPilaresGrade5() {
        return calcularPilaresGrade5(dominio, estadoMapa);
    }

    /**
     * Calcula deterministicamente as coordenadas internas de pilares em grade de passo 5
     * para qualquer domínio e estado de mapa.
     */
    public static List<CoordenadaMapa> calcularPilaresGrade5(Dominio dominio, EstadoMapa estadoMapa) {
        if (dominio == null || dominio.getCoordenadas().isEmpty()) {
            return List.of();
        }
        int cMinX = Integer.MAX_VALUE;
        int cMaxX = Integer.MIN_VALUE;
        int cMinY = Integer.MAX_VALUE;
        int cMaxY = Integer.MIN_VALUE;
        for (long key : dominio.getCoordenadas()) {
            int tx = (int) (key >> 32);
            int ty = (int) key;
            if (estadoMapa != null && !estadoMapa.contem(tx, ty)) {
                continue;
            }
            cMinX = Math.min(cMinX, tx);
            cMaxX = Math.max(cMaxX, tx);
            cMinY = Math.min(cMinY, ty);
            cMaxY = Math.max(cMaxY, ty);
        }
        if (cMinX > cMaxX || cMinY > cMaxY) {
            return List.of();
        }
        int donoX = dominio.getDono() != null ? dominio.getDono().getPosX() : dominio.getCentroX();
        int donoY = dominio.getDono() != null ? dominio.getDono().getPosY() : dominio.getCentroY();
        List<CoordenadaMapa> pilares = new ArrayList<>();
        for (int x = cMinX + 5; x <= cMaxX - 5; x += 5) {
            for (int y = cMinY + 5; y <= cMaxY - 5; y += 5) {
                if (!dominio.contemCoordenada(x, y)) {
                    continue;
                }
                if (estadoMapa != null && !estadoMapa.contem(x, y)) {
                    continue;
                }
                if ((x == dominio.getCentroX() && y == dominio.getCentroY())
                        || (x == donoX && y == donoY)) {
                    continue;
                }
                pilares.add(new CoordenadaMapa(x, y));
            }
        }
        return Collections.unmodifiableList(pilares);
    }
}
