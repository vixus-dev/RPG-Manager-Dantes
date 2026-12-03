package br.com.dantesrpg.controller.map;

import br.com.dantesrpg.model.map.Dominio;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

/**
 * Geometria e malha 3D de esfera perfeita para barreiras de domínios restritos (Grau 1).
 * A matemática de cálculo de centro/raio e geração de vértices/normais é pura e testável
 * sem toolkit JavaFX.
 */
public final class EsferaDominio3D {

    public static final int FATIAS_PADRAO = 64;
    public static final int CAMADAS_PADRAO = 32;
    private static final double FOLGA_RAIO_TILES = 0.06;
    private static final double RAIO_MINIMO_TILES = 1.5;

    /** Parâmetros geométricos de uma esfera/círculo perfeito em coordenadas do tabuleiro (tiles). */
    public record Esfera(String id, double centroX, double centroZ, double raio) { }

    /** Dados brutos da malha esférica com normais analíticas unitárias. */
    public record MalhaEsfera(float[] pontos, float[] normais, float[] texCoords, int[] faces) { }

    private EsferaDominio3D() { }

    /**
     * Calcula o centro (cx, cz) e o raio exato (em tiles) de uma esfera/círculo perfeito
     * que envolve todas as bordas das células do domínio informado.
     */
    public static Esfera calcular(Dominio dominio) {
        if (dominio == null) {
            return new Esfera("", 0.5, 0.5, RAIO_MINIMO_TILES);
        }
        int[] limites = dominio.getLimites();
        double centroX;
        double centroZ;
        if (dominio.getCoordenadas().isEmpty()) {
            centroX = dominio.getCentroX() + 0.5;
            centroZ = dominio.getCentroY() + 0.5;
            double raioFallback = Math.max(RAIO_MINIMO_TILES, dominio.getRaio() + 0.5 + FOLGA_RAIO_TILES);
            return new Esfera(dominio.getId(), centroX, centroZ, raioFallback);
        }

        if (dominio.isFormatoCircular() && !dominio.isFusao()) {
            centroX = dominio.getCentroX() + 0.5;
            centroZ = dominio.getCentroY() + 0.5;
        } else {
            centroX = (limites[0] + limites[1] + 1.0) / 2.0;
            centroZ = (limites[2] + limites[3] + 1.0) / 2.0;
        }

        double maxDistanciaCanto = 0.0;
        for (long key : dominio.getCoordenadas()) {
            int tx = (int) (key >> 32);
            int ty = (int) key;
            double dx = Math.max(Math.abs(tx - centroX), Math.abs((tx + 1.0) - centroX));
            double dz = Math.max(Math.abs(ty - centroZ), Math.abs((ty + 1.0) - centroZ));
            double dist = Math.hypot(dx, dz);
            if (dist > maxDistanciaCanto) {
                maxDistanciaCanto = dist;
            }
        }
        double raio = Math.max(RAIO_MINIMO_TILES, maxDistanciaCanto + FOLGA_RAIO_TILES);
        return new Esfera(dominio.getId(), centroX, centroZ, raio);
    }

    /**
     * Constrói uma esfera UV matematicamente perfeita centrada na origem com normais unitárias
     * apontando para dentro ({@code interior == true}) ou para fora ({@code interior == false}).
     *
     * <p>Na convenção JavaFX 3D (eixo Y crescendo para baixo), a face frontal de um triângulo
     * {@code (A, B, C)} aponta na direção {@code (B - A) × (C - A)}.</p>
     */
    public static MalhaEsfera construirDadosEsfera(double raio, int fatias, int camadas, boolean interior) {
        int nFatias = Math.max(8, fatias);
        int nCamadas = Math.max(6, camadas);
        float r = (float) Math.max(0.1, raio);

        int colunas = nFatias + 1;
        int linhas = nCamadas + 1;
        int totalVertices = linhas * colunas;

        float[] pontos = new float[totalVertices * 3];
        float[] normais = new float[totalVertices * 3];
        float[] texCoords = new float[totalVertices * 2];

        float sinalNormal = interior ? -1.0f : 1.0f;

        int vp = 0;
        int vt = 0;
        for (int i = 0; i <= nCamadas; i++) {
            double v = (double) i / nCamadas;
            double phi = Math.PI * v; // 0 = polo superior (-Y), PI = polo inferior (+Y)
            double sinPhi = Math.sin(phi);
            double cosPhi = Math.cos(phi);
            double nyBase = -cosPhi;

            for (int j = 0; j <= nFatias; j++) {
                double u = (double) j / nFatias;
                double theta = 2.0 * Math.PI * u;
                double nxBase = sinPhi * Math.cos(theta);
                double nzBase = sinPhi * Math.sin(theta);

                pontos[vp] = (float) (r * nxBase);
                pontos[vp + 1] = (float) (r * nyBase);
                pontos[vp + 2] = (float) (r * nzBase);

                normais[vp] = (float) (sinalNormal * nxBase);
                normais[vp + 1] = (float) (sinalNormal * nyBase);
                normais[vp + 2] = (float) (sinalNormal * nzBase);
                vp += 3;

                texCoords[vt] = (float) u;
                texCoords[vt + 1] = (float) v;
                vt += 2;
            }
        }

        // Cada camada intermediária gera 2 triângulos por fatia; polos geram 1 triângulo por fatia.
        int totalTriangulos = nFatias * (2 * nCamadas - 2);
        int[] faces = new int[totalTriangulos * 9];
        int f = 0;
        for (int i = 0; i < nCamadas; i++) {
            for (int j = 0; j < nFatias; j++) {
                int p00 = i * colunas + j;
                int p01 = p00 + 1;
                int p10 = (i + 1) * colunas + j;
                int p11 = p10 + 1;

                if (i != 0) {
                    if (interior) {
                        f = adicionarTriangulo(faces, f, p00, p01, p10);
                    } else {
                        f = adicionarTriangulo(faces, f, p00, p10, p01);
                    }
                }
                if (i != nCamadas - 1) {
                    if (interior) {
                        f = adicionarTriangulo(faces, f, p01, p11, p10);
                    } else {
                        f = adicionarTriangulo(faces, f, p01, p10, p11);
                    }
                }
            }
        }

        return new MalhaEsfera(pontos, normais, texCoords, faces);
    }

    private static int adicionarTriangulo(int[] faces, int offset, int a, int b, int c) {
        faces[offset] = a;
        faces[offset + 1] = a;
        faces[offset + 2] = a;
        faces[offset + 3] = b;
        faces[offset + 4] = b;
        faces[offset + 5] = b;
        faces[offset + 6] = c;
        faces[offset + 7] = c;
        faces[offset + 8] = c;
        return offset + 9;
    }

    /**
     * Cria o {@link MeshView} 3D da esfera perfeita posicionado no centro do domínio sobre o plano do chão (Y = 0).
     * <ul>
     *   <li>{@code interior == false}: esfera preta opaca vista de fora ({@link CullFace#NONE}), bloqueando a visão do interior.</li>
     *   <li>{@code interior == true}: esfera opaca em seu interior ({@link CullFace#BACK} com faces voltadas para dentro),
     *       permitindo à câmera enxergar apenas o interior do domínio cercado pela parede esférica opaca.</li>
     * </ul>
     */
    public static MeshView criarMalhaEsfera(Esfera esfera, boolean interior) {
        return criarMalhaEsfera(esfera, interior, null, 1.0);
    }

    /**
     * Cria o {@link MeshView} 3D da esfera perfeita com opção de tingimento e fator de raio no modo interior.
     * Mantém intactos os contratos de {@code userData}, {@code cullFace} e {@code mouseTransparent}.
     */
    public static MeshView criarMalhaEsfera(Esfera esfera, boolean interior, Color corInterior, double fatorRaio) {
        double raioEfetivo = interior ? esfera.raio() * Math.max(0.5, fatorRaio) : esfera.raio();
        MalhaEsfera dados = construirDadosEsfera(raioEfetivo, FATIAS_PADRAO, CAMADAS_PADRAO, interior);
        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        mesh.getPoints().setAll(dados.pontos());
        mesh.getNormals().setAll(dados.normais());
        mesh.getTexCoords().setAll(dados.texCoords());
        mesh.getFaces().setAll(dados.faces());

        MeshView view = new MeshView(mesh);
        view.setTranslateX(esfera.centroX());
        view.setTranslateY(0.0);
        view.setTranslateZ(esfera.centroZ());

        PhongMaterial material = new PhongMaterial();
        if (interior) {
            if (corInterior != null) {
                material.setDiffuseColor(corInterior);
                material.setSpecularColor(corInterior.getBrightness() < 0.05
                        ? Color.BLACK
                        : corInterior.interpolate(Color.WHITE, 0.25));
                material.setSpecularPower(18.0);
            } else {
                // Interior opaco escuro com contraste sutil contra o vazio preto para evidenciar a esfera perfeita
                material.setDiffuseColor(Color.rgb(18, 18, 25));
                material.setSpecularColor(Color.rgb(58, 60, 78));
                material.setSpecularPower(22.0);
            }
            view.setCullFace(CullFace.BACK);
            view.setMouseTransparent(true);
            view.setUserData("dominio-esfera-interior:" + esfera.id());
        } else {
            // Exterior preto sólido opaco que impede a visão do interior do domínio
            material.setDiffuseColor(Color.rgb(6, 6, 10));
            material.setSpecularColor(Color.rgb(42, 44, 58));
            material.setSpecularPower(28.0);
            view.setCullFace(CullFace.NONE);
            view.setMouseTransparent(false);
            view.setUserData("dominio-esfera-exterior:" + esfera.id());
        }
        view.setMaterial(material);
        return view;
    }
}
