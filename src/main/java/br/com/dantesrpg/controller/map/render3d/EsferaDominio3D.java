package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.map.Dominio;
import javafx.scene.image.Image;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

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
    private static final int TEX_LARGURA = 1024;
    private static final int TEX_ALTURA = 512;
    private static final Map<Dominio.EstadoRachaduraBarreira, TexturaBarreira> CACHE_TEXTURAS =
            new EnumMap<>(Dominio.EstadoRachaduraBarreira.class);

    private record TexturaBarreira(Image diffuse, Image selfIllum) { }

    /** Parâmetros geométricos de uma esfera/círculo perfeito em coordenadas do tabuleiro (tiles). */
    public record Esfera(String id, double centroX, double centroZ, double raio) { }

    /** Dados brutos da malha esférica com normais analíticas unitárias. */
    public record MalhaEsfera(float[] pontos, float[] normais, float[] texCoords, int[] faces) { }

    private EsferaDominio3D() { }

    /**
     * Calcula o centro (cx, cz) e o raio compacto (em tiles) da esfera/círculo externo
     * ajustado à borda do domínio para não englobar combatentes em células externas.
     */
    public static Esfera calcular(Dominio dominio) {
        if (dominio == null) {
            return new Esfera("", 0.5, 0.5, RAIO_MINIMO_TILES);
        }
        int[] limites = dominio.getLimites();
        if (dominio.getCoordenadas().isEmpty()) {
            double centroX = dominio.getCentroX() + 0.5;
            double centroZ = dominio.getCentroY() + 0.5;
            double raioFallback = Math.max(RAIO_MINIMO_TILES, dominio.getRaio() + 0.5);
            return new Esfera(dominio.getId(), centroX, centroZ, raioFallback);
        }

        double[] centro = resolverCentro(dominio, limites);
        double centroX = centro[0];
        double centroZ = centro[1];

        double maxDistCentroCelula = 0.0;
        for (long key : dominio.getCoordenadas()) {
            int tx = (int) (key >> 32);
            int ty = (int) key;
            double distCentro = Math.hypot((tx + 0.5) - centroX, (ty + 0.5) - centroZ);
            if (distCentro > maxDistCentroCelula) {
                maxDistCentroCelula = distCentro;
            }
        }

        double minDistFora = Double.POSITIVE_INFINITY;
        for (int tx = limites[0] - 1; tx <= limites[1] + 1; tx++) {
            for (int ty = limites[2] - 1; ty <= limites[3] + 1; ty++) {
                if (!dominio.contemCoordenada(tx, ty)) {
                    double distFora = Math.hypot((tx + 0.5) - centroX, (ty + 0.5) - centroZ);
                    if (distFora < minDistFora) {
                        minDistFora = distFora;
                    }
                }
            }
        }

        double raio;
        if (dominio.isFormatoCircular() && !dominio.isFusao()) {
            double limiteInterno = maxDistCentroCelula + 0.25;
            raio = Double.isFinite(minDistFora)
                    ? Math.min(limiteInterno, minDistFora - 0.08)
                    : limiteInterno;
        } else {
            double meiaLargura = (limites[1] - limites[0] + 1.0) / 2.0;
            double meiaAltura = (limites[3] - limites[2] + 1.0) / 2.0;
            double raioInscrito = Math.min(meiaLargura, meiaAltura);
            double limiteFora = Double.isFinite(minDistFora) ? (minDistFora - 0.5) : raioInscrito;
            raio = Math.min(raioInscrito, limiteFora);
        }
        return new Esfera(dominio.getId(), centroX, centroZ, Math.max(RAIO_MINIMO_TILES, raio));
    }

    /**
     * Calcula o centro (cx, cz) e o raio envolvente completo (em tiles) que cobre inclusive
     * todos os cantos das células do domínio, usado na visão interior para não recortar bordas.
     */
    public static Esfera calcularEnvolvente(Dominio dominio) {
        if (dominio == null) {
            return new Esfera("", 0.5, 0.5, RAIO_MINIMO_TILES);
        }
        int[] limites = dominio.getLimites();
        if (dominio.getCoordenadas().isEmpty()) {
            double centroX = dominio.getCentroX() + 0.5;
            double centroZ = dominio.getCentroY() + 0.5;
            double raioFallback = Math.max(RAIO_MINIMO_TILES, dominio.getRaio() + 0.5 + FOLGA_RAIO_TILES);
            return new Esfera(dominio.getId(), centroX, centroZ, raioFallback);
        }

        double[] centro = resolverCentro(dominio, limites);
        double centroX = centro[0];
        double centroZ = centro[1];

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

    private static double[] resolverCentro(Dominio dominio, int[] limites) {
        if (dominio.isFormatoCircular() && !dominio.isFusao()) {
            return new double[] { dominio.getCentroX() + 0.5, dominio.getCentroY() + 0.5 };
        }
        return new double[] { (limites[0] + limites[1] + 1.0) / 2.0, (limites[2] + limites[3] + 1.0) / 2.0 };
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
        return criarMalhaEsfera(esfera, interior, corInterior, fatorRaio,
                Dominio.EstadoRachaduraBarreira.INTACTA, false);
    }

    /**
     * Cria o {@link MeshView} 3D da esfera perfeita com suporte a estados visuais de rachadura
     * da barreira externa (50% rachada, 75% crítica) e destaque de mira.
     */
    public static MeshView criarMalhaEsfera(Esfera esfera, boolean interior, Color corInterior, double fatorRaio,
            Dominio.EstadoRachaduraBarreira estadoRachadura, boolean destacada) {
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
            Dominio.EstadoRachaduraBarreira estado = estadoRachadura != null
                    ? estadoRachadura
                    : Dominio.EstadoRachaduraBarreira.INTACTA;
            if (estado == Dominio.EstadoRachaduraBarreira.RACHADA
                    || estado == Dominio.EstadoRachaduraBarreira.CRITICA) {
                TexturaBarreira tex = obterTexturaBarreira(estado);
                material.setDiffuseMap(tex.diffuse());
                material.setSelfIlluminationMap(tex.selfIllum());
                material.setDiffuseColor(destacada ? Color.rgb(255, 195, 195) : Color.WHITE);
                material.setSpecularColor(destacada ? Color.rgb(255, 95, 95) : Color.rgb(150, 185, 225));
                material.setSpecularPower(42.0);
            } else {
                material.setDiffuseColor(destacada ? Color.rgb(44, 12, 18) : Color.rgb(6, 6, 10));
                material.setSpecularColor(destacada ? Color.rgb(255, 90, 90) : Color.rgb(42, 44, 58));
                material.setSpecularPower(destacada ? 36.0 : 28.0);
            }
            view.setCullFace(CullFace.NONE);
            view.setMouseTransparent(false);
            view.setUserData("dominio-esfera-exterior:" + esfera.id());
        }
        view.setMaterial(material);
        return view;
    }

    /** Constrói uma malha 3D de estilhaço triangular/facetado para a animação de quebra de barreira. */
    public static MeshView criarMalhaEstilhacoVidro(double largura, double altura, PhongMaterial material) {
        float w = (float) Math.max(0.06, largura);
        float h = (float) Math.max(0.08, altura);
        float[] pts = {
                0f, -h * 0.55f, 0f,
                -w * 0.52f, h * 0.35f, 0.015f,
                w * 0.48f, h * 0.45f, -0.015f,
                w * 0.12f, h * 0.62f, 0.02f
        };
        float[] norms = {
                0f, 0f, 1f,
                0f, 0f, 1f,
                0f, 0f, 1f,
                0f, 0f, 1f
        };
        float[] uvs = { 0.5f, 0f, 0f, 0.8f, 1f, 0.8f, 0.6f, 1f };
        int[] faces = {
                0, 0, 0, 1, 1, 1, 2, 2, 2,
                1, 1, 1, 3, 3, 3, 2, 2, 2
        };
        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        mesh.getPoints().setAll(pts);
        mesh.getNormals().setAll(norms);
        mesh.getTexCoords().setAll(uvs);
        mesh.getFaces().setAll(faces);
        MeshView view = new MeshView(mesh);
        view.setCullFace(CullFace.NONE);
        view.setMouseTransparent(true);
        view.setMaterial(material);
        return view;
    }

    /** Constrói um anel oco fino para o pulso inicial de estilhaçamento (sem tampar o chão). */
    public static MeshView criarAnelOndaVidro3D(double raio, PhongMaterial material) {
        int segs = 48;
        float rIn = (float) Math.max(0.2, raio * 0.93);
        float rOut = (float) Math.max(0.25, raio * 1.03);
        float[] pts = new float[segs * 2 * 3];
        float[] norms = new float[segs * 2 * 3];
        float[] uvs = new float[segs * 2 * 2];
        int[] faces = new int[segs * 2 * 9];

        for (int i = 0; i < segs; i++) {
            double ang = (2.0 * Math.PI * i) / segs;
            float cos = (float) Math.cos(ang);
            float sin = (float) Math.sin(ang);
            int vi = i * 2;
            pts[vi * 3] = rIn * cos;
            pts[vi * 3 + 1] = 0f;
            pts[vi * 3 + 2] = rIn * sin;
            pts[(vi + 1) * 3] = rOut * cos;
            pts[(vi + 1) * 3 + 1] = 0f;
            pts[(vi + 1) * 3 + 2] = rOut * sin;

            norms[vi * 3 + 1] = -1f;
            norms[(vi + 1) * 3 + 1] = -1f;
            uvs[vi * 2] = (float) i / segs;
            uvs[vi * 2 + 1] = 0f;
            uvs[(vi + 1) * 2] = (float) i / segs;
            uvs[(vi + 1) * 2 + 1] = 1f;
        }

        int f = 0;
        for (int i = 0; i < segs; i++) {
            int next = (i + 1) % segs;
            int i0 = i * 2;
            int o0 = i * 2 + 1;
            int i1 = next * 2;
            int o1 = next * 2 + 1;
            f = adicionarTriangulo(faces, f, i0, o0, i1);
            f = adicionarTriangulo(faces, f, o0, o1, i1);
        }

        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        mesh.getPoints().setAll(pts);
        mesh.getNormals().setAll(norms);
        mesh.getTexCoords().setAll(uvs);
        mesh.getFaces().setAll(faces);
        MeshView view = new MeshView(mesh);
        view.setCullFace(CullFace.NONE);
        view.setMouseTransparent(true);
        view.setMaterial(material);
        return view;
    }

    private static TexturaBarreira obterTexturaBarreira(Dominio.EstadoRachaduraBarreira estado) {
        return CACHE_TEXTURAS.computeIfAbsent(estado, EsferaDominio3D::gerarTexturaBarreira);
    }

    private static TexturaBarreira gerarTexturaBarreira(Dominio.EstadoRachaduraBarreira estado) {
        double[][] intensidade = new double[TEX_LARGURA][TEX_ALTURA];
        double[][] brilho = new double[TEX_LARGURA][TEX_ALTURA];

        Random rng = new Random(0x5A17E4B1L);
        int rachadurasFinas = (estado == Dominio.EstadoRachaduraBarreira.CRITICA) ? 26 : 12;
        for (int i = 0; i < rachadurasFinas; i++) {
            double u0 = rng.nextDouble();
            double v0 = 0.08 + rng.nextDouble() * 0.40;
            desenharFraturaUV(intensidade, brilho, rng, u0, v0, 0.07 + rng.nextDouble() * 0.11,
                    1.6, 0.72, 2);
        }

        if (estado == Dominio.EstadoRachaduraBarreira.CRITICA) {
            for (int i = 0; i < 8; i++) {
                double u0 = (i / 8.0) + rng.nextDouble() * 0.09;
                double v0 = 0.10 + rng.nextDouble() * 0.34;
                desenharFraturaUV(intensidade, brilho, rng, u0, v0, 0.14 + rng.nextDouble() * 0.14,
                        4.8, 1.0, 3);
            }
        }

        WritableImage diffuse = new WritableImage(TEX_LARGURA, TEX_ALTURA);
        WritableImage selfIllum = new WritableImage(TEX_LARGURA, TEX_ALTURA);
        PixelWriter dw = diffuse.getPixelWriter();
        PixelWriter sw = selfIllum.getPixelWriter();
        Color baseDiffuse = Color.rgb(6, 6, 10);
        Color corFina = Color.rgb(198, 228, 255);
        Color corForte = Color.rgb(244, 251, 255);
        Color glowCor = Color.rgb(165, 215, 255);

        for (int y = 0; y < TEX_ALTURA; y++) {
            for (int x = 0; x < TEX_LARGURA; x++) {
                double p = intensidade[x][y];
                if (p <= 0.001) {
                    dw.setColor(x, y, baseDiffuse);
                    sw.setColor(x, y, Color.BLACK);
                } else {
                    double b = brilho[x][y];
                    Color alvoDif = corFina.interpolate(corForte, b);
                    dw.setColor(x, y, baseDiffuse.interpolate(alvoDif, p));
                    sw.setColor(x, y, Color.BLACK.interpolate(glowCor, Math.min(1.0, p * (0.55 + 0.45 * b))));
                }
            }
        }
        return new TexturaBarreira(diffuse, selfIllum);
    }

    private static void desenharFraturaUV(double[][] intensidade, double[][] brilho, Random rng,
            double uInicio, double vInicio, double comprimento, double espessuraPx,
            double fatorBrilho, int ramificacoesRestantes) {
        double u = uInicio;
        double v = vInicio;
        double angulo = rng.nextDouble() * Math.PI * 2.0;
        int segmentos = 7 + rng.nextInt(5);
        double passo = comprimento / segmentos;

        for (int s = 0; s < segmentos; s++) {
            angulo += (rng.nextDouble() - 0.5) * 1.10;
            double proxU = u + Math.cos(angulo) * passo;
            double proxV = Math.max(0.03, Math.min(0.56, v + Math.sin(angulo) * passo * 0.55));
            double espAtual = Math.max(1.2, espessuraPx * (1.0 - (s / (double) (segmentos * 1.5))));
            tracarSegmentoUV(intensidade, brilho, u, v, proxU, proxV, espAtual, fatorBrilho);

            if (ramificacoesRestantes > 0 && rng.nextDouble() < 0.44) {
                double anguloRamo = angulo + (rng.nextBoolean() ? 1 : -1) * (0.45 + rng.nextDouble() * 0.65);
                double lenRamo = comprimento * (0.35 + rng.nextDouble() * 0.30);
                double ru = proxU;
                double rv = proxV;
                for (int r = 0; r < 4; r++) {
                    anguloRamo += (rng.nextDouble() - 0.5) * 0.7;
                    double nru = ru + Math.cos(anguloRamo) * (lenRamo / 4.0);
                    double nrv = Math.max(0.03, Math.min(0.56, rv + Math.sin(anguloRamo) * (lenRamo / 4.0) * 0.55));
                    tracarSegmentoUV(intensidade, brilho, ru, rv, nru, nrv, Math.max(1.1, espAtual * 0.55),
                            fatorBrilho * 0.85);
                    ru = nru;
                    rv = nrv;
                }
                if (ramificacoesRestantes > 1 && rng.nextDouble() < 0.35) {
                    desenharFraturaUV(intensidade, brilho, rng, proxU, proxV, comprimento * 0.45,
                            Math.max(1.2, espAtual * 0.6), fatorBrilho * 0.9, ramificacoesRestantes - 2);
                }
            }

            u = proxU;
            v = proxV;
        }
    }

    private static void tracarSegmentoUV(double[][] intensidade, double[][] brilho,
            double u0, double v0, double u1, double v1, double espessuraPx, double fatorBrilho) {
        double x0 = u0 * TEX_LARGURA;
        double y0 = v0 * TEX_ALTURA;
        double x1 = u1 * TEX_LARGURA;
        double y1 = v1 * TEX_ALTURA;
        double raio = Math.max(0.75, espessuraPx * 0.5);
        int margem = (int) Math.ceil(raio + 2.0);
        int minX = (int) Math.floor(Math.min(x0, x1)) - margem;
        int maxX = (int) Math.ceil(Math.max(x0, x1)) + margem;
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, y1)) - margem);
        int maxY = Math.min(TEX_ALTURA - 1, (int) Math.ceil(Math.max(y0, y1)) + margem);

        double dx = x1 - x0;
        double dy = y1 - y0;
        double len2 = dx * dx + dy * dy;

        for (int py = minY; py <= maxY; py++) {
            for (int pxRaw = minX; pxRaw <= maxX; pxRaw++) {
                double t = len2 < 1e-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ((pxRaw - x0) * dx + (py - y0) * dy) / len2));
                double projX = x0 + t * dx;
                double projY = y0 + t * dy;
                double d = Math.hypot(pxRaw - projX, py - projY);
                if (d > raio + 1.2) {
                    continue;
                }
                double peso = d <= raio * 0.65
                        ? 1.0
                        : Math.max(0.0, 1.0 - (d - raio * 0.65) / (raio * 0.35 + 1.2));
                if (peso > 0.0) {
                    int px = Math.floorMod(pxRaw, TEX_LARGURA);
                    if (peso > intensidade[px][py]) {
                        intensidade[px][py] = peso;
                    }
                    if (fatorBrilho > brilho[px][py]) {
                        brilho[px][py] = fatorBrilho;
                    }
                }
            }
        }
    }
}
