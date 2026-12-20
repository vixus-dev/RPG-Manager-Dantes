package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio "Fimbulwinter" ({@code fimbulwinter_brunhilda}).
 *
 * <ul>
 *   <li><b>Grau 1 (7x7 restrito):</b> plataforma de gelo cristalino cercada por oceano glacial,
 *       placas de gelo, icebergs e nevasca contínua.</li>
 *   <li><b>Grau 2 (11x11 irrestrito evoluído):</b> chão aberto coberto de neve tática, bordas do
 *       domínio transformadas em geleiras escarpadas sem barreira fechada, paredes internas
 *       convertidas em blocos de gelo ponteagudos com 4 variantes determinísticas de rotação
 *       (0°, 90°, 180°, 270°) e nevasca ativa sobre a área.</li>
 * </ul>
 */
public final class CenarioFimbulwinter3D implements CenarioDominio3D {

    private static final Color COR_CEU_NEVASCA = Color.rgb(122, 162, 194);
    private static final int TOTAL_FLOCOS_GRAU1 = 120;
    private static final int TOTAL_FLOCOS_IRRESTRITO = 148;
    private static final double Y_TOPO_NEVASCA = -9.6;
    private static final double Y_CHAO_NEVASCA_GRAU1 = 0.25;
    private static final double Y_CHAO_NEVASCA_IRRESTRITO = -0.05;

    private final boolean irrestrito;
    private final Group raiz = new Group();
    private final List<CoordenadaMapa> paredesInternas;

    private final PhongMaterial materialGeloA;
    private final PhongMaterial materialGeloB;
    private final PhongMaterial materialGeloC;

    private final double centroX;
    private final double centroZ;
    private final double limiteNevasca;
    private final double yChaoNevasca;
    private final List<ParticulaNevasca> particulas = new ArrayList<>();
    private double tempoAcumulado;
    private boolean descartado;

    private static final class ParticulaNevasca {
        final Node no;
        final double velX;
        final double velY;
        final double velZ;
        final double ampTurbulencia;
        final double freqTurbulencia;
        final double fase;
        final Rotate rotacao;
        final double velRotacao;
        double x;
        double y;
        double z;

        ParticulaNevasca(Node no, double x, double y, double z,
                         double velX, double velY, double velZ,
                         double ampTurbulencia, double freqTurbulencia, double fase,
                         Rotate rotacao, double velRotacao) {
            this.no = no;
            this.x = x;
            this.y = y;
            this.z = z;
            this.velX = velX;
            this.velY = velY;
            this.velZ = velZ;
            this.ampTurbulencia = ampTurbulencia;
            this.freqTurbulencia = freqTurbulencia;
            this.fase = fase;
            this.rotacao = rotacao;
            this.velRotacao = velRotacao;
        }
    }

    public CenarioFimbulwinter3D(ContextoDominio3D ctx) {
        Objects.requireNonNull(ctx, "ctx");

        this.irrestrito = ctx.isIrrestrito();
        this.paredesInternas = List.copyOf(ctx.paredesInternas());
        this.centroX = ctx.centroX();
        this.centroZ = ctx.centroZ();

        double raioBase = Math.max(ctx.raio(), Math.hypot(ctx.largura(), ctx.profundidade()) * 0.5);
        this.limiteNevasca = irrestrito
                ? Math.max(ctx.largura(), ctx.profundidade()) * 0.5 + 2.2
                : raioBase + 10.0;
        this.yChaoNevasca = irrestrito ? Y_CHAO_NEVASCA_IRRESTRITO : Y_CHAO_NEVASCA_GRAU1;

        this.materialGeloA = criarMaterialTileGelo(0);
        this.materialGeloB = criarMaterialTileGelo(1);
        this.materialGeloC = criarMaterialTileGelo(2);

        if (irrestrito) {
            construirBordasGeleiras(ctx);
            construirBlocosGeloParedes(ctx);
        } else {
            construirBordaECristaisArena(ctx);
            construirOceanoDeGelo(raioBase);
            construirPlacasEIcebergs(ctx, raioBase);
        }
        construirNevasca(irrestrito ? TOTAL_FLOCOS_IRRESTRITO : TOTAL_FLOCOS_GRAU1);

        DominioVisualUtil.marcarDecorativo(raiz);
        atualizarParticulas(0.0);
    }

    /**
     * Retorna a variante determinística de rotação (0..3 -> 0°, 90°, 180°, 270°)
     * para uma coordenada do tabuleiro.
     */
    public static int varianteRotacaoPorCoordenada(int x, int y) {
        return ((int) Math.floor(DominioVisualUtil.hash01(x, y, 911) * 4.0)) & 3;
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        if (irrestrito) {
            // No Irrestrito a neve é aplicada como sobreposição (NEVE) preservando o piso abaixo.
            return null;
        }
        double h = DominioVisualUtil.hash01(x, y, 313);
        if (h < 0.34) {
            return materialGeloA;
        }
        return h < 0.68 ? materialGeloB : materialGeloC;
    }

    @Override
    public boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    @Override
    public boolean converterParedesEmPilares() {
        return irrestrito;
    }

    @Override
    public List<CoordenadaMapa> getCoordenadasParedesProprias() {
        return irrestrito ? paredesInternas : List.of();
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        if (irrestrito) {
            return cameraDentroDaArea ? Optional.of(COR_CEU_NEVASCA) : Optional.empty();
        }
        return Optional.of(COR_CEU_NEVASCA);
    }

    @Override
    public boolean ocultarEsferaInterior() {
        return !irrestrito;
    }

    @Override
    public void atualizar(double dt) {
        if (descartado || !Double.isFinite(dt) || dt <= 0.0) {
            return;
        }
        double passo = Math.min(dt, 0.1);
        tempoAcumulado += passo;
        atualizarParticulas(passo);
    }

    @Override
    public void descartar() {
        descartado = true;
        particulas.clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial criarMaterialTileGelo(int variante) {
        int semente = 101 + variante * 53;
        double deslocTom = (variante - 1) * 0.045;
        WritableImage textura = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;

            // Tonalidade azul-gelo cristalina saturada (sem estourar para branco sob iluminação padrão)
            double grad = 0.5 + 0.5 * Math.sin((u * 2.2 + v * 1.8 + variante * 0.7) * Math.PI);
            double baseR = 0.36 + grad * 0.14 + deslocTom;
            double baseG = 0.66 + grad * 0.13 + deslocTom * 0.8;
            double baseB = 0.86 + grad * 0.08 + deslocTom * 0.4;

            // Veios e fraturas cristalinas com brilho branco-gelo e sombra safira adjacente
            double diag1 = Math.abs(Math.sin((u * 2.8 + v * 2.1 + variante * 0.35) * Math.PI));
            double diag2 = Math.abs(Math.sin((u * 1.9 - v * 3.1 + variante * 0.61) * Math.PI));
            double brilhoVeio = 0.0;
            if (diag1 < 0.05 || diag2 < 0.042) {
                brilhoVeio = 0.28;
            } else if (diag1 < 0.105 || diag2 < 0.085) {
                brilhoVeio = -0.17;
            }

            double granulo = (DominioVisualUtil.hash01(x / 3, y / 3, semente) - 0.5) * 0.06;

            // Borda tática nítida: sulco azul-safira escuro + bisel de geada clara
            int distBorda = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
            double r;
            double g;
            double b;
            if (distBorda <= 3) {
                r = 0.16;
                g = 0.38;
                b = 0.56;
            } else if (distBorda <= 6) {
                r = DominioVisualUtil.clamp(baseR + 0.22 + granulo, 0.22, 0.88);
                g = DominioVisualUtil.clamp(baseG + 0.16 + granulo, 0.48, 0.94);
                b = DominioVisualUtil.clamp(baseB + 0.08 + granulo, 0.68, 0.98);
            } else {
                r = DominioVisualUtil.clamp(baseR + brilhoVeio + granulo, 0.18, 0.92);
                g = DominioVisualUtil.clamp(baseG + brilhoVeio * 0.85 + granulo, 0.42, 0.95);
                b = DominioVisualUtil.clamp(baseB + brilhoVeio * 0.45 + granulo * 0.5, 0.62, 0.98);
            }
            return Color.color(r, g, b);
        });

        // Sem selfIlluminationMap para manter textura, fissuras e divisórias bem visíveis
        return DominioVisualUtil.criarMaterialTextura(
                textura,
                Color.WHITE,
                Color.rgb(155, 205, 232),
                44.0
        );
    }

    private void construirBlocosGeloParedes(ContextoDominio3D ctx) {
        if (ctx.paredesInternas().isEmpty()) {
            return;
        }
        PhongMaterial matGeloClaro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(148, 214, 246), Color.rgb(235, 250, 255), 58.0);
        PhongMaterial matGeloProfundo = DominioVisualUtil.criarMaterialCor(
                Color.rgb(74, 154, 206), Color.rgb(212, 244, 255), 52.0);
        PhongMaterial matBaseNeve = DominioVisualUtil.criarMaterialCor(
                Color.rgb(206, 232, 246), Color.rgb(240, 250, 255), 26.0);

        Group grupoBlocos = new Group();
        for (CoordenadaMapa c : ctx.paredesInternas()) {
            grupoBlocos.getChildren().add(
                    criarBlocoGeloPonteagudo(c.x(), c.y(), matGeloClaro, matGeloProfundo, matBaseNeve));
        }
        raiz.getChildren().add(grupoBlocos);
    }

    private Group criarBlocoGeloPonteagudo(int tileX, int tileY, PhongMaterial matGeloClaro,
                                           PhongMaterial matGeloProfundo, PhongMaterial matBaseNeve) {
        Group grupo = new Group();
        grupo.setTranslateX(tileX + 0.5);
        grupo.setTranslateY(0.0);
        grupo.setTranslateZ(tileY + 0.5);

        int variante = varianteRotacaoPorCoordenada(tileX, tileY);
        double anguloY = variante * 90.0;
        grupo.getTransforms().add(new Rotate(anguloY, Rotate.Y_AXIS));

        double varAlt = DominioVisualUtil.hash01(tileX, tileY, 937) * 0.34;

        // Base nevada/glacial assentada na tile
        Box base = new Box(0.84, 0.14, 0.84);
        base.setMaterial(matBaseNeve);
        base.setTranslateY(-0.07);

        // Espigão principal ponteagudo assimétrico (6 faces cristalinas)
        MeshView picoPrincipal = criarEspigaoGeloMesh(
                0.38, 1.46 + varAlt, 0.04, -0.05, 6, matGeloClaro);
        picoPrincipal.setTranslateX(-0.05);
        picoPrincipal.setTranslateY(-0.04);
        picoPrincipal.setTranslateZ(0.03);
        picoPrincipal.getTransforms().add(new Rotate(12.0, Rotate.Z_AXIS));

        // Espigão secundário frontal/direito inclinado para evidenciar a variante de rotação
        MeshView picoSecundario = criarEspigaoGeloMesh(
                0.24, 0.98 + varAlt * 0.6, 0.08, 0.04, 5, matGeloProfundo);
        picoSecundario.setTranslateX(0.18);
        picoSecundario.setTranslateY(-0.03);
        picoSecundario.setTranslateZ(-0.14);
        picoSecundario.getTransforms().addAll(
                new Rotate(-18.0, Rotate.Z_AXIS),
                new Rotate(14.0, Rotate.X_AXIS)
        );

        // Lasca terciária menor no quadrante oposto
        MeshView lasca = criarEspigaoGeloMesh(
                0.19, 0.72 + varAlt * 0.4, -0.05, 0.06, 4, matGeloClaro);
        lasca.setTranslateX(-0.19);
        lasca.setTranslateY(-0.02);
        lasca.setTranslateZ(-0.16);
        lasca.getTransforms().addAll(
                new Rotate(20.0, Rotate.Z_AXIS),
                new Rotate(16.0, Rotate.X_AXIS)
        );

        grupo.getChildren().addAll(base, picoPrincipal, picoSecundario, lasca);
        return grupo;
    }

    private void construirBordasGeleiras(ContextoDominio3D ctx) {
        PhongMaterial matGeleiraClara = DominioVisualUtil.criarMaterialCor(
                Color.rgb(154, 218, 248), Color.rgb(236, 251, 255), 54.0);
        PhongMaterial matGeleiraAzul = DominioVisualUtil.criarMaterialCor(
                Color.rgb(74, 152, 204), Color.rgb(208, 242, 255), 48.0);
        PhongMaterial matBaseGeleira = DominioVisualUtil.criarMaterialCor(
                Color.rgb(198, 228, 244), Color.rgb(238, 250, 255), 30.0);

        Group grupoGeleiras = new Group();

        // Banco glacial contínuo ao longo de toda a fronteira externa (sem barreira física)
        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double comp = seg.comprimento();
            if (comp < 1e-4) {
                continue;
            }
            double offX = seg.normalX() * 0.14;
            double offZ = seg.normalZ() * 0.14;
            Box cristaBase = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + offX, seg.z1() + offZ,
                    seg.x2() + offX, seg.z2() + offZ,
                    -0.08, 0.18, 0.28, matBaseGeleira
            );
            grupoGeleiras.getChildren().add(cristaBase);

            boolean bordaFrontal = seg.normalZ() < -0.5;
            double fatorAltura = bordaFrontal ? 0.56 : 1.0;
            double dirX = (seg.x2() - seg.x1()) / comp;
            double dirZ = (seg.z2() - seg.z1()) / comp;
            int passos = Math.max(1, (int) Math.round(comp / 0.85));

            for (int i = 0; i < passos; i++) {
                double t = (i + 0.5) / passos;
                double dist = t * comp;
                double h1 = DominioVisualUtil.hash01((int) Math.round(seg.x1() * 10) + i,
                        (int) Math.round(seg.z1() * 10), 701);
                double h2 = DominioVisualUtil.hash01(i, (int) Math.round((seg.x2() + seg.z2()) * 10), 709);

                double gx = seg.x1() + dirX * dist + seg.normalX() * (0.20 + h1 * 0.10);
                double gz = seg.z1() + dirZ * dist + seg.normalZ() * (0.20 + h1 * 0.10);
                double alturaPico = (0.76 + h2 * 0.62) * fatorAltura;
                double raioBase = 0.24 + h1 * 0.12;

                MeshView pico = criarEspigaoGeloMesh(
                        raioBase, alturaPico,
                        seg.normalX() * 0.08, seg.normalZ() * 0.08,
                        5, (i & 1) == 0 ? matGeleiraClara : matGeleiraAzul);
                pico.setTranslateX(gx);
                pico.setTranslateY(-0.02);
                pico.setTranslateZ(gz);
                pico.getTransforms().add(new Rotate(h1 * 180.0, Rotate.Y_AXIS));
                grupoGeleiras.getChildren().add(pico);
            }
        }

        // Aglomerados de geleiras maiores nos vértices de quina da borda
        int idx = 0;
        for (ContextoDominio3D.Ponto2D v : ctx.verticesBorda()) {
            double dx = v.x() - centroX;
            double dz = v.z() - centroZ;
            double dist = Math.hypot(dx, dz);
            double dirX = dist > 1e-4 ? dx / dist : 1.0;
            double dirZ = dist > 1e-4 ? dz / dist : 0.0;
            double px = v.x() + dirX * 0.24;
            double pz = v.z() + dirZ * 0.24;
            double fatorFrente = dz < -0.5 ? 0.62 : 1.0;
            double alturaPrincipal = (1.12 + DominioVisualUtil.hash01(idx, 7, 733) * 0.42) * fatorFrente;

            MeshView picoQuina = criarEspigaoGeloMesh(
                    0.34, alturaPrincipal, dirX * 0.08, dirZ * 0.08, 6, matGeleiraClara);
            picoQuina.setTranslateX(px);
            picoQuina.setTranslateY(-0.02);
            picoQuina.setTranslateZ(pz);
            picoQuina.getTransforms().add(new Rotate(idx * 45.0, Rotate.Y_AXIS));

            MeshView picoApoio = criarEspigaoGeloMesh(
                    0.22, alturaPrincipal * 0.68, -dirX * 0.05, -dirZ * 0.05, 5, matGeleiraAzul);
            picoApoio.setTranslateX(px + dirX * 0.18);
            picoApoio.setTranslateY(-0.01);
            picoApoio.setTranslateZ(pz + dirZ * 0.18);
            picoApoio.getTransforms().add(new Rotate(idx * 63.0 + 25.0, Rotate.Y_AXIS));

            grupoGeleiras.getChildren().addAll(picoQuina, picoApoio);
            idx++;
        }

        raiz.getChildren().add(grupoGeleiras);
    }

    /**
     * Constrói um espigão/prisma de gelo ponteagudo facetado com normais explícitas
     * apontando para fora (eixo Y negativo = para cima no JavaFX 3D).
     */
    private static MeshView criarEspigaoGeloMesh(double raioBase, double altura,
                                                  double deslocApexX, double deslocApexZ,
                                                  int lados, PhongMaterial material) {
        int n = Math.max(4, lados);
        float[] baseX = new float[n];
        float[] baseZ = new float[n];
        for (int i = 0; i < n; i++) {
            double ang = (2.0 * Math.PI * i) / n;
            double modulacao = (i & 1) == 0 ? 1.0 : 0.84;
            baseX[i] = (float) (Math.cos(ang) * raioBase * modulacao);
            baseZ[i] = (float) (Math.sin(ang) * raioBase * modulacao);
        }

        float ax = (float) deslocApexX;
        float ay = (float) -Math.max(0.15, altura);
        float az = (float) deslocApexZ;

        // n triângulos laterais + (n - 2) triângulos na base = 2n - 2 triângulos
        int totalTris = n + (n - 2);
        float[] pontos = new float[totalTris * 9];
        float[] normais = new float[totalTris * 9];
        float[] uvs = { 0f, 1f, 1f, 1f, 0.5f, 0f };
        int[] faces = new int[totalTris * 9];

        int pOff = 0;
        int fOff = 0;
        int vIdx = 0;

        for (int i = 0; i < n; i++) {
            int prox = (i + 1) % n;
            pOff = gravarTrianguloComNormal(
                    pontos, normais, faces, pOff, fOff, vIdx,
                    baseX[i], 0f, baseZ[i],
                    baseX[prox], 0f, baseZ[prox],
                    ax, ay, az);
            fOff += 9;
            vIdx += 3;
        }

        for (int i = 1; i < n - 1; i++) {
            pOff = gravarTrianguloComNormal(
                    pontos, normais, faces, pOff, fOff, vIdx,
                    baseX[0], 0f, baseZ[0],
                    baseX[i + 1], 0f, baseZ[i + 1],
                    baseX[i], 0f, baseZ[i]);
            fOff += 9;
            vIdx += 3;
        }

        TriangleMesh mesh = new TriangleMesh(VertexFormat.POINT_NORMAL_TEXCOORD);
        mesh.getPoints().setAll(pontos);
        mesh.getNormals().setAll(normais);
        mesh.getTexCoords().setAll(uvs);
        mesh.getFaces().setAll(faces);

        MeshView view = new MeshView(mesh);
        view.setCullFace(CullFace.BACK);
        view.setMouseTransparent(true);
        view.setMaterial(material);
        return view;
    }

    private static int gravarTrianguloComNormal(float[] pontos, float[] normais, int[] faces,
                                                int pOff, int fOff, int vIdx,
                                                float x0, float y0, float z0,
                                                float x1, float y1, float z1,
                                                float x2, float y2, float z2) {
        pontos[pOff] = x0;     pontos[pOff + 1] = y0; pontos[pOff + 2] = z0;
        pontos[pOff + 3] = x1; pontos[pOff + 4] = y1; pontos[pOff + 5] = z1;
        pontos[pOff + 6] = x2; pontos[pOff + 7] = y2; pontos[pOff + 8] = z2;

        float ux = x1 - x0, uy = y1 - y0, uz = z1 - z0;
        float vx = x2 - x0, vy = y2 - y0, vz = z2 - z0;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-6f) {
            nx /= len;
            ny /= len;
            nz /= len;
        } else {
            nx = 0f;
            ny = -1f;
            nz = 0f;
        }

        for (int k = 0; k < 3; k++) {
            int base = pOff + k * 3;
            normais[base] = nx;
            normais[base + 1] = ny;
            normais[base + 2] = nz;
        }

        faces[fOff] = vIdx;     faces[fOff + 1] = vIdx;     faces[fOff + 2] = 0;
        faces[fOff + 3] = vIdx + 1; faces[fOff + 4] = vIdx + 1; faces[fOff + 5] = 1;
        faces[fOff + 6] = vIdx + 2; faces[fOff + 7] = vIdx + 2; faces[fOff + 8] = 2;
        return pOff + 9;
    }

    private void construirBordaECristaisArena(ContextoDominio3D ctx) {
        PhongMaterial matBordaGelo = DominioVisualUtil.criarMaterialCor(
                Color.rgb(104, 178, 218), Color.rgb(210, 240, 255), 42.0);
        PhongMaterial matCristal = DominioVisualUtil.criarMaterialCor(
                Color.rgb(74, 158, 208), Color.rgb(225, 248, 255), 58.0);
        PhongMaterial matBaseGelo = DominioVisualUtil.criarMaterialCor(
                Color.rgb(52, 114, 158), Color.rgb(160, 218, 246), 32.0);

        // Plataforma glacial espessa sob as tiles da arena
        boolean retangular = ctx.celulas().size() == (long) Math.round(ctx.largura()) * Math.round(ctx.profundidade());
        if (retangular || ctx.celulas().isEmpty()) {
            Box blocoArena = new Box(
                    Math.max(0.5, ctx.largura() + 0.16),
                    0.38,
                    Math.max(0.5, ctx.profundidade() + 0.16)
            );
            blocoArena.setMaterial(matBaseGelo);
            blocoArena.setTranslateX(ctx.minX() + ctx.largura() * 0.5);
            blocoArena.setTranslateY(0.21);
            blocoArena.setTranslateZ(ctx.minY() + ctx.profundidade() * 0.5);
            raiz.getChildren().add(blocoArena);
        } else {
            for (CoordenadaMapa c : ctx.celulas()) {
                Box blocoCelula = new Box(1.06, 0.38, 1.06);
                blocoCelula.setMaterial(matBaseGelo);
                blocoCelula.setTranslateX(c.x() + 0.5);
                blocoCelula.setTranslateY(0.21);
                blocoCelula.setTranslateZ(c.y() + 0.5);
                raiz.getChildren().add(blocoCelula);
            }
        }

        // Talude de gelo ao longo da borda da arena
        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double offX = seg.normalX() * 0.12;
            double offZ = seg.normalZ() * 0.12;
            Box borda = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + offX, seg.z1() + offZ,
                    seg.x2() + offX, seg.z2() + offZ,
                    0.12, 0.28, 0.26, matBordaGelo
            );
            raiz.getChildren().add(borda);
        }

        // Aglomerados de cristais de gelo nos vértices externos
        int idx = 0;
        for (ContextoDominio3D.Ponto2D v : ctx.verticesBorda()) {
            double dx = v.x() - centroX;
            double dz = v.z() - centroZ;
            double dist = Math.hypot(dx, dz);
            double dirX = dist > 1e-4 ? dx / dist : 1.0;
            double dirZ = dist > 1e-4 ? dz / dist : 0.0;
            double px = v.x() + dirX * 0.28;
            double pz = v.z() + dirZ * 0.28;

            double alturaPrincipal = 0.56 + DominioVisualUtil.hash01(idx, 7, 401) * 0.34;
            Box cristalPrincipal = new Box(0.20, alturaPrincipal, 0.20);
            cristalPrincipal.setMaterial(matCristal);
            cristalPrincipal.setTranslateX(px);
            cristalPrincipal.setTranslateY(-alturaPrincipal * 0.42);
            cristalPrincipal.setTranslateZ(pz);
            cristalPrincipal.getTransforms().addAll(
                    new Rotate(24.0 + idx * 37.0, Rotate.Y_AXIS),
                    new Rotate(10.0, Rotate.Z_AXIS)
            );

            Box cristalSecundario = new Box(0.14, alturaPrincipal * 0.62, 0.14);
            cristalSecundario.setMaterial(matBordaGelo);
            cristalSecundario.setTranslateX(px + dirX * 0.16);
            cristalSecundario.setTranslateY(-alturaPrincipal * 0.24);
            cristalSecundario.setTranslateZ(pz + dirZ * 0.16);
            cristalSecundario.getTransforms().addAll(
                    new Rotate(58.0 + idx * 29.0, Rotate.Y_AXIS),
                    new Rotate(-18.0, Rotate.X_AXIS)
            );

            raiz.getChildren().addAll(cristalPrincipal, cristalSecundario);
            idx++;
        }
    }

    private void construirOceanoDeGelo(double raioBase) {
        WritableImage texturaOceano = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;
            double onda1 = Math.sin((u * 6.0 + v * 2.5) * Math.PI);
            double onda2 = Math.cos((u * 3.0 - v * 5.0) * Math.PI);
            double fenda = Math.abs(Math.sin((u * 4.2 + v * 3.8) * Math.PI));
            double brilhoFenda = fenda < 0.05 ? 0.24 : 0.0;

            double r = DominioVisualUtil.clamp(0.14 + onda1 * 0.04 + brilhoFenda, 0.06, 0.72);
            double g = DominioVisualUtil.clamp(0.36 + onda2 * 0.05 + brilhoFenda * 0.85, 0.22, 0.84);
            double b = DominioVisualUtil.clamp(0.58 + (onda1 + onda2) * 0.04 + brilhoFenda * 0.55, 0.40, 0.92);
            return Color.color(r, g, b);
        });

        PhongMaterial matOceano = DominioVisualUtil.criarMaterialTextura(
                texturaOceano, Color.WHITE, Color.rgb(165, 222, 248), 52.0);

        double extensao = Math.max(76.0, (raioBase + 28.0) * 2.0);
        Box oceano = new Box(extensao, 0.18, extensao);
        oceano.setMaterial(matOceano);
        oceano.setTranslateX(centroX);
        oceano.setTranslateY(0.36);
        oceano.setTranslateZ(centroZ);

        raiz.getChildren().add(oceano);
    }

    private void construirPlacasEIcebergs(ContextoDominio3D ctx, double raioBase) {
        PhongMaterial matPlacaTopo = DominioVisualUtil.criarMaterialCor(
                Color.rgb(152, 208, 236), Color.rgb(225, 246, 255), 38.0);
        PhongMaterial matIcebergClaro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(124, 194, 232), Color.rgb(228, 248, 255), 48.0);
        PhongMaterial matIcebergAzul = DominioVisualUtil.criarMaterialCor(
                Color.rgb(54, 128, 178), Color.rgb(185, 232, 255), 54.0);

        // Placas de gelo quebrado flutuando sobre o oceano glacial ao redor da arena
        int totalPlacas = 28;
        for (int i = 0; i < totalPlacas; i++) {
            double ang = (i / (double) totalPlacas) * Math.PI * 2.0
                    + (DominioVisualUtil.hash01(i, 3, 503) - 0.5) * 0.22;
            double dist = raioBase + 1.45 + DominioVisualUtil.hash01(i, 17, 509) * 11.5;
            double px = centroX + Math.cos(ang) * dist;
            double pz = centroZ + Math.sin(ang) * dist;
            if (ctx.contemPontoMundo(px, pz)) {
                continue;
            }

            double larg = 1.2 + DominioVisualUtil.hash01(i, 29, 521) * 2.4;
            double prof = 1.0 + DominioVisualUtil.hash01(i, 43, 523) * 2.1;
            double esp = 0.14 + DominioVisualUtil.hash01(i, 59, 541) * 0.12;

            Box placa = new Box(larg, esp, prof);
            placa.setMaterial((i & 1) == 0 ? matPlacaTopo : matIcebergClaro);
            placa.setTranslateX(px);
            placa.setTranslateY(0.24 - esp * 0.35);
            placa.setTranslateZ(pz);
            placa.getTransforms().add(new Rotate(DominioVisualUtil.hash01(i, 71, 547) * 180.0, Rotate.Y_AXIS));
            raiz.getChildren().add(placa);
        }

        // Icebergs e agulhas de gelo estilizadas ao redor fora da arena
        int totalIcebergs = 18;
        for (int i = 0; i < totalIcebergs; i++) {
            double ang = (i / (double) totalIcebergs) * Math.PI * 2.0
                    + (DominioVisualUtil.hash01(i, 13, 601) - 0.5) * 0.18;
            double dist = raioBase + 3.8 + DominioVisualUtil.hash01(i, 31, 607) * 9.5;
            double ix = centroX + Math.cos(ang) * dist;
            double iz = centroZ + Math.sin(ang) * dist;

            // Icebergs mais altos no fundo (+Z) e laterais; mais baixos na frente (-Z) para nunca obstruir câmera
            double fatorFrente = Math.sin(ang) < -0.35 ? 0.45 : 1.0;
            double alturaPico = (2.2 + DominioVisualUtil.hash01(i, 47, 613) * 3.8) * fatorFrente;
            double baseLarg = 1.35 + DominioVisualUtil.hash01(i, 61, 617) * 1.9;

            Group iceberg = new Group();
            iceberg.setTranslateX(ix);
            iceberg.setTranslateY(0.28);
            iceberg.setTranslateZ(iz);

            Box picoPrincipal = new Box(baseLarg * 0.68, alturaPico, baseLarg * 0.62);
            picoPrincipal.setMaterial(matIcebergClaro);
            picoPrincipal.setTranslateY(-alturaPico * 0.45);
            picoPrincipal.getTransforms().addAll(
                    new Rotate(DominioVisualUtil.hash01(i, 73, 619) * 90.0, Rotate.Y_AXIS),
                    new Rotate((DominioVisualUtil.hash01(i, 79, 631) - 0.5) * 16.0, Rotate.Z_AXIS)
            );

            Box facetaAzul = new Box(baseLarg * 0.52, alturaPico * 0.72, baseLarg * 0.50);
            facetaAzul.setMaterial(matIcebergAzul);
            facetaAzul.setTranslateX(baseLarg * 0.34);
            facetaAzul.setTranslateY(-alturaPico * 0.30);
            facetaAzul.setTranslateZ(-baseLarg * 0.20);
            facetaAzul.getTransforms().addAll(
                    new Rotate(35.0 + i * 21.0, Rotate.Y_AXIS),
                    new Rotate(14.0, Rotate.X_AXIS)
            );

            Box blocoBase = new Box(baseLarg * 1.15, alturaPico * 0.28, baseLarg * 1.05);
            blocoBase.setMaterial(matPlacaTopo);
            blocoBase.setTranslateY(-alturaPico * 0.10);
            blocoBase.getTransforms().add(new Rotate(i * 41.0, Rotate.Y_AXIS));

            iceberg.getChildren().addAll(blocoBase, picoPrincipal, facetaAzul);
            raiz.getChildren().add(iceberg);
        }
    }

    private void construirNevasca(int totalFlocos) {
        PhongMaterial matFlocoBranco = DominioVisualUtil.criarMaterialEmissivo(
                Color.WHITE, Color.rgb(235, 248, 255));
        PhongMaterial matCristalNeve = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(198, 238, 255), Color.rgb(162, 224, 252));

        double larguraVolume = limiteNevasca * 2.0;

        for (int i = 0; i < totalFlocos; i++) {
            double hx = DominioVisualUtil.hash01(i, 5, 809);
            double hy = DominioVisualUtil.hash01(i, 19, 811);
            double hz = DominioVisualUtil.hash01(i, 37, 821);
            double hTam = DominioVisualUtil.hash01(i, 53, 823);
            double hVel = DominioVisualUtil.hash01(i, 71, 827);

            double x = centroX - limiteNevasca + hx * larguraVolume;
            double y = Y_TOPO_NEVASCA + hy * (yChaoNevasca - Y_TOPO_NEVASCA);
            double z = centroZ - limiteNevasca + hz * larguraVolume;

            Node no;
            Rotate rot = null;
            if ((i % 3) == 0) {
                double lado = 0.085 + hTam * 0.095;
                Box cristal = new Box(lado, lado * 0.45, lado);
                cristal.setMaterial(matCristalNeve);
                rot = new Rotate(hTam * 180.0, Rotate.Y_AXIS);
                cristal.getTransforms().addAll(rot, new Rotate(32.0, Rotate.X_AXIS));
                no = cristal;
            } else {
                double raioFloco = 0.06 + hTam * 0.075;
                Sphere floco = new Sphere(raioFloco, 8);
                floco.setMaterial((i & 1) == 0 ? matFlocoBranco : matCristalNeve);
                no = floco;
            }

            // Vento glacial constante soprando em diagonal (+X, +Z) enquanto a neve cai (+Y)
            double velX = 1.65 + hVel * 1.45;
            double velY = 1.45 + hTam * 1.35;
            double velZ = 0.55 + hVel * 0.65;
            double ampTurb = 0.25 + hTam * 0.35;
            double freqTurb = 1.4 + hVel * 1.8;
            double fase = hx * Math.PI * 2.0;
            double velRot = 45.0 + hVel * 85.0;

            particulas.add(new ParticulaNevasca(
                    no, x, y, z, velX, velY, velZ, ampTurb, freqTurb, fase, rot, velRot
            ));
            raiz.getChildren().add(no);
        }
    }

    private void atualizarParticulas(double dt) {
        double minX = centroX - limiteNevasca;
        double maxX = centroX + limiteNevasca;
        double minZ = centroZ - limiteNevasca;
        double maxZ = centroZ + limiteNevasca;
        double spanX = maxX - minX;
        double spanZ = maxZ - minZ;

        for (ParticulaNevasca p : particulas) {
            p.x += (p.velX + Math.sin(tempoAcumulado * p.freqTurbulencia + p.fase) * p.ampTurbulencia) * dt;
            p.y += p.velY * dt;
            p.z += (p.velZ + Math.cos(tempoAcumulado * p.freqTurbulencia + p.fase) * p.ampTurbulencia * 0.6) * dt;

            if (p.y > yChaoNevasca) {
                p.y = Y_TOPO_NEVASCA + (p.y - yChaoNevasca);
            }
            if (p.x > maxX) {
                p.x -= spanX;
            } else if (p.x < minX) {
                p.x += spanX;
            }
            if (p.z > maxZ) {
                p.z -= spanZ;
            } else if (p.z < minZ) {
                p.z += spanZ;
            }

            p.no.setTranslateX(p.x);
            p.no.setTranslateY(p.y);
            p.no.setTranslateZ(p.z);
            if (p.rotacao != null) {
                p.rotacao.setAngle((p.rotacao.getAngle() + p.velRotacao * dt) % 360.0);
            }
        }
    }
}
