package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.map.EstadoMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Cenário 3D do domínio Grau 2 Irrestrito {@code And Justice.. FOR MY SELF!}
 * ({@code falsa_justica} / {@code zona-dominio-justiceiro}).
 *
 * <p>Elementos visuais e estruturais:
 * <ul>
 *   <li>Chão sagrado nítido com a arte {@code /effects/falsa_justica.png} (mármore claro com adornos dourados)
 *       em todas as células do domínio (sem paredes nem objetos do mapa original).</li>
 *   <li>Grade regular de pilares internos de catedral: 1 pilar a cada 5 tiles (4 tiles livres entre cada pilar
 *       e entre a borda e a primeira fileira), expostos via {@link #getCoordenadasParedesProprias()} como os
 *       únicos obstáculos internos criados pelo próprio domínio.</li>
 *   <li>Parede perimetral de catedral santa e limpa ao longo de todas as bordas do domínio: painéis altos de
 *       mármore branco puro, pilares de catedral no ritmo de 5 tiles, vitrais/arcos sagrados com cruz dourada,
 *       galeria superior de trifório, entablamento contínuo e pódio externo de mármore branco que oculta
 *       as paredes cinzas externas do mapa.</li>
 *   <li>Céu branco fosco de luz divina ({@code #eeefe9}) exclusivamente quando a câmera estiver dentro da área;
 *       fora da área, mantém o céu padrão do mapa.</li>
 * </ul>
 */
public final class CenarioSalaoDoTrono3D implements CenarioDominio3D {

    public static final int PASSO_PILARES_INTERNOS = 5;

    private static final String CAMINHO_TEXTURA_CHAO = "/effects/falsa_justica.png";
    private static final Color COR_CEU_DIVINO = Color.web("#eeefe9");

    private static final double ALTURA_PILAR_INTERNO = 4.5;
    private static final double ALTURA_PILAR_BORDA = 4.65;
    private static final double ALTURA_PILAR_CANTO = 5.35;
    private static final double OFFSET_PAREDE_BORDA = 0.12;
    private static final double OFFSET_PILAR_BORDA = 0.14;
    private static final int TOTAL_PARTICULAS_DIVINAS = 36;

    private final ContextoDominio3D ctx;
    private final Group raiz = new Group();
    private final List<CoordenadaMapa> coordenadasPilaresInternos;

    private final PhongMaterial materialChao;
    private final PhongMaterial materialMarmoreFuste;
    private final PhongMaterial materialMarmoreClaro;
    private final PhongMaterial materialParedeCatedral;
    private final PhongMaterial materialVitralDivino;
    private final PhongMaterial materialOuro;
    private final PhongMaterial materialOuroBrilhante;
    private final PhongMaterial materialLuzDivina;
    private final PhongMaterial materialHaloDivino;

    private final List<Sphere> halosCoroa = new ArrayList<>();
    private final List<ParticulaDivina> particulasDivinas = new ArrayList<>(TOTAL_PARTICULAS_DIVINAS);

    private double tempoAcumulado;
    private boolean descartado;

    public CenarioSalaoDoTrono3D(ContextoDominio3D ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
        this.coordenadasPilaresInternos = List.copyOf(ctx.calcularPilaresGrade5());

        Image texturaChao = carregarOuGerarTexturaChao();
        this.materialChao = criarMaterialChao(texturaChao);
        this.materialMarmoreFuste = criarMaterialMarmoreVeiado();
        this.materialMarmoreClaro = criarMaterialMarmoreClaro();
        this.materialParedeCatedral = criarMaterialParedeCatedral();
        this.materialVitralDivino = criarMaterialVitralDivino();
        this.materialOuro = criarMaterialOuro();
        this.materialOuroBrilhante = criarMaterialOuroBrilhante();
        this.materialLuzDivina = DominioVisualUtil.criarMaterialEmissivo(
                Color.web("#fff6d6"), Color.rgb(120, 98, 42));
        // Halo translúcido sem selfIlluminationMap para manter transparência real no JavaFX 3D
        this.materialHaloDivino = DominioVisualUtil.criarMaterialCor(
                Color.rgb(245, 226, 168, 0.24), Color.web("#ebd48e"), 12.0);

        construirPilaresInternosGrade5();
        construirParedePerimetralCatedral();
        construirParticulasDivinas();

        DominioVisualUtil.marcarDecorativo(raiz);
    }

    /**
     * Calcula deterministicamente a grade de pilares internos (1 a cada 5 tiles = 4 tiles livres entre pilares)
     * para o contexto fornecido.
     */
    public static List<CoordenadaMapa> calcularCoordenadasPilaresInternos(ContextoDominio3D ctx) {
        return ctx == null ? List.of() : ctx.calcularPilaresGrade5();
    }

    /**
     * Calcula deterministicamente a grade de pilares internos (1 a cada 5 tiles = 4 tiles livres entre pilares)
     * para qualquer instância de {@link Dominio} e {@link EstadoMapa}.
     */
    public static List<CoordenadaMapa> calcularCoordenadasPilaresInternos(Dominio dominio, EstadoMapa estadoMapa) {
        return ContextoDominio3D.calcularPilaresGrade5(dominio, estadoMapa);
    }

    private void construirPilaresInternosGrade5() {
        if (coordenadasPilaresInternos.isEmpty()) {
            return;
        }
        Group grupoInterno = new Group();
        for (CoordenadaMapa coord : coordenadasPilaresInternos) {
            double wx = coord.x() + 0.5;
            double wz = coord.y() + 0.5;
            grupoInterno.getChildren().add(
                    criarPilarCatedral(wx, wz, ALTURA_PILAR_INTERNO, 0.84, 0.29, true, true));
        }
        raiz.getChildren().add(grupoInterno);
    }

    private void construirParedePerimetralCatedral() {
        List<ContextoDominio3D.SegmentoBorda> segmentos = ctx.segmentosBordaMesclados();
        if (segmentos.isEmpty()) {
            return;
        }

        Group grupoCatedral = new Group();
        Set<String> pilaresPosicionados = new HashSet<>();

        for (ContextoDominio3D.SegmentoBorda seg : segmentos) {
            double comp = seg.comprimento();
            if (comp < 1e-4) {
                continue;
            }
            double nx = seg.normalX();
            double nz = seg.normalZ();
            double tx = (seg.x2() - seg.x1()) / comp;
            double tz = (seg.z2() - seg.z1()) / comp;

            // A borda frontal (normalZ < -0.5) atua como nártex/portal aberto na metade superior para não obstruir
            // a câmera externa, enquanto as demais bordas erguem a parede maciça completa de catedral com vitrais.
            boolean ehPortalFrontal = (nz < -0.5);

            // 1. Pódio/terraço externo de mármore branco puro (cobre de -0.05 até +2.15 para ocultar 100% a face frontal e o topo das paredes cinzas externas)
            double extX1 = seg.x1() - tx * 2.15 + nx * 1.05;
            double extZ1 = seg.z1() - tz * 2.15 + nz * 1.05;
            double extX2 = seg.x2() + tx * 2.15 + nx * 1.05;
            double extZ2 = seg.z2() + tz * 2.15 + nz * 1.05;
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    extX1, extZ1, extX2, extZ2, -0.59, 1.18, 2.20, materialMarmoreClaro));
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    extX1, extZ1, extX2, extZ2, -1.20, 0.05, 2.22, materialOuro));

            // 2. Meio-fio dourado interno rente ao piso do domínio (cobrindo a junta em 0.0)
            double gx1 = seg.x1() - tx * 0.20 + nx * 0.01;
            double gz1 = seg.z1() - tz * 0.20 + nz * 0.01;
            double gx2 = seg.x2() + tx * 0.20 + nx * 0.01;
            double gz2 = seg.z2() + tz * 0.20 + nz * 0.01;
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    gx1, gz1, gx2, gz2, -0.06, 0.12, 0.16, materialOuro));

            // Coordenadas base da parede perimetral (com extensão nos cantos para fechar sem frestas)
            double wx1 = seg.x1() - tx * 0.28 + nx * OFFSET_PAREDE_BORDA;
            double wz1 = seg.z1() - tz * 0.28 + nz * OFFSET_PAREDE_BORDA;
            double wx2 = seg.x2() + tx * 0.28 + nx * OFFSET_PAREDE_BORDA;
            double wz2 = seg.z2() + tz * 0.28 + nz * OFFSET_PAREDE_BORDA;

            if (ehPortalFrontal) {
                // Balaustrada de mármore branco + corrimão dourado no portal frontal (cobrindo de -0.05 a +0.29)
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -0.63, 1.26, 0.34, materialParedeCatedral));
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -1.29, 0.08, 0.40, materialOuro));
            } else {
                // Parede alta contínua de catedral branca limpa com frisos dourados sagrados (face interna em -0.06)
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -0.24, 0.48, 0.36, materialMarmoreClaro));
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -0.50, 0.07, 0.40, materialOuro));
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -1.89, 2.74, 0.30, materialParedeCatedral));
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -1.02, 0.06, 0.36, materialOuro));
                grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                        wx1, wz1, wx2, wz2, -3.27, 0.08, 0.38, materialOuro));
            }

            // 3. Entablamento superior contínuo, galeria de trifório e cornija sagrada (em todas as 4 bordas)
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    wx1, wz1, wx2, wz2, -3.40, 0.22, 0.36, materialMarmoreClaro));
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    wx1, wz1, wx2, wz2, -3.55, 0.08, 0.40, materialOuro));
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    wx1, wz1, wx2, wz2, -4.36, 0.24, 0.44, materialMarmoreClaro));
            grupoCatedral.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                    wx1, wz1, wx2, wz2, -4.52, 0.08, 0.38, materialOuroBrilhante));

            // Colunetas douradas da galeria superior (trifório)
            int totalColunetas = Math.max(2, (int) Math.round(comp / 1.25));
            for (int c = 1; c < totalColunetas; c++) {
                double tc = c / (double) totalColunetas;
                double cx = wx1 + (wx2 - wx1) * tc;
                double cz = wz1 + (wz2 - wz1) * tc;
                Cylinder coluneta = new Cylinder(0.075, 0.68, 8);
                coluneta.setTranslateX(cx);
                coluneta.setTranslateY(-3.90);
                coluneta.setTranslateZ(cz);
                coluneta.setMaterial(materialOuro);
                grupoCatedral.getChildren().add(coluneta);
            }

            // 4. Pilares de catedral nas bordas (no ritmo de 5 tiles) e vitrais/arcos sagrados em cada vão
            int vãos = Math.max(1, (int) Math.round(comp / PASSO_PILARES_INTERNOS));
            double compVao = comp / vãos;

            double px1 = seg.x1() + nx * OFFSET_PILAR_BORDA;
            double pz1 = seg.z1() + nz * OFFSET_PILAR_BORDA;
            double px2 = seg.x2() + nx * OFFSET_PILAR_BORDA;
            double pz2 = seg.z2() + nz * OFFSET_PILAR_BORDA;

            for (int i = 1; i < vãos; i++) {
                double t = i / (double) vãos;
                double px = px1 + (px2 - px1) * t;
                double pz = pz1 + (pz2 - pz1) * t;
                if (registrarPosicaoPilar(pilaresPosicionados, px, pz)) {
                    grupoCatedral.getChildren().add(
                            criarPilarCatedral(px, pz, ALTURA_PILAR_BORDA, 0.86, 0.31, true, true));
                }
            }

            if (compVao >= 2.2) {
                for (int i = 0; i < vãos; i++) {
                    double tMeio = (i + 0.5) / vãos;
                    double bx = wx1 + (wx2 - wx1) * tMeio;
                    double bz = wz1 + (wz2 - wz1) * tMeio;
                    if (ehPortalFrontal) {
                        construirArcoPortalFrontal(grupoCatedral, bx, bz, tx, tz, compVao);
                    } else {
                        construirVitralCatedral(grupoCatedral, bx, bz, tx, tz, compVao);
                    }
                }
            }
        }

        // 5. Torres/pilares monumentais nos 4 cantos da catedral
        for (ContextoDominio3D.Ponto2D vertice : ctx.verticesBorda()) {
            double somaNx = 0.0;
            double somaNz = 0.0;
            for (ContextoDominio3D.SegmentoBorda seg : segmentos) {
                if (perto(seg.x1(), seg.z1(), vertice.x(), vertice.z())
                        || perto(seg.x2(), seg.z2(), vertice.x(), vertice.z())) {
                    somaNx += seg.normalX();
                    somaNz += seg.normalZ();
                }
            }
            double mag = Math.hypot(somaNx, somaNz);
            double ox = mag > 1e-4 ? (somaNx / mag) * (OFFSET_PILAR_BORDA * 1.15) : 0.0;
            double oz = mag > 1e-4 ? (somaNz / mag) * (OFFSET_PILAR_BORDA * 1.15) : 0.0;
            double px = vertice.x() + ox;
            double pz = vertice.z() + oz;

            if (registrarPosicaoPilar(pilaresPosicionados, px, pz)) {
                grupoCatedral.getChildren().add(
                        criarPilarCatedral(px, pz, ALTURA_PILAR_CANTO, 0.98, 0.36, true, true));
            }
        }

        raiz.getChildren().add(grupoCatedral);
    }

    private void construirVitralCatedral(Group destino, double cx, double cz,
                                         double tx, double tz, double compVao) {
        double largJanela = Math.min(2.15, compVao * 0.48);
        double meiaLarg = largJanela * 0.5;
        double xEsq = cx - tx * meiaLarg;
        double zEsq = cz - tz * meiaLarg;
        double xDir = cx + tx * meiaLarg;
        double zDir = cz + tz * meiaLarg;

        // Painel luminoso do vitral sagrado
        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xEsq, zEsq, xDir, zDir, -1.96, 1.72, 0.30, materialVitralDivino));

        // Peitoril dourado inferior
        double xPeitEsq = cx - tx * (meiaLarg + 0.14);
        double zPeitEsq = cz - tz * (meiaLarg + 0.14);
        double xPeitDir = cx + tx * (meiaLarg + 0.14);
        double zPeitDir = cz + tz * (meiaLarg + 0.14);
        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xPeitEsq, zPeitEsq, xPeitDir, zPeitDir, -1.07, 0.09, 0.36, materialOuro));

        // Colunetas douradas laterais (ombreiras do vitral)
        for (int lado : new int[] { -1, 1 }) {
            double jx = cx + tx * (meiaLarg + 0.08) * lado;
            double jz = cz + tz * (meiaLarg + 0.08) * lado;
            Cylinder ombreira = new Cylinder(0.08, 1.82, 8);
            ombreira.setTranslateX(jx);
            ombreira.setTranslateY(-1.98);
            ombreira.setTranslateZ(jz);
            ombreira.setMaterial(materialOuro);
            destino.getChildren().add(ombreira);
        }

        // Cruz sagrada dourada no centro do vitral (montante vertical + travessa horizontal)
        boolean horizontal = Math.abs(tx) >= Math.abs(tz);
        Box montanteVertical = horizontal
                ? new Box(0.08, 1.74, 0.34)
                : new Box(0.34, 1.74, 0.08);
        montanteVertical.setTranslateX(cx);
        montanteVertical.setTranslateY(-1.96);
        montanteVertical.setTranslateZ(cz);
        montanteVertical.setMaterial(materialOuroBrilhante);
        destino.getChildren().add(montanteVertical);

        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xEsq, zEsq, xDir, zDir, -2.14, 0.08, 0.34, materialOuroBrilhante));

        // Arco ogival/escalonado dourado coroando o vitral
        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xPeitEsq, zPeitEsq, xPeitDir, zPeitDir, -2.87, 0.11, 0.36, materialOuro));
        double xArcoEsq = cx - tx * (meiaLarg * 0.68);
        double zArcoEsq = cz - tz * (meiaLarg * 0.68);
        double xArcoDir = cx + tx * (meiaLarg * 0.68);
        double zArcoDir = cz + tz * (meiaLarg * 0.68);
        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xArcoEsq, zArcoEsq, xArcoDir, zArcoDir, -2.99, 0.12, 0.38, materialOuroBrilhante));
    }

    private void construirArcoPortalFrontal(Group destino, double cx, double cz,
                                            double tx, double tz, double compVao) {
        double meiaLarg = Math.min(1.6, compVao * 0.36);
        double xEsq = cx - tx * meiaLarg;
        double zEsq = cz - tz * meiaLarg;
        double xDir = cx + tx * meiaLarg;
        double zDir = cz + tz * meiaLarg;
        destino.getChildren().add(DominioVisualUtil.criarVigaHorizontal(
                xEsq, zEsq, xDir, zDir, -3.18, 0.14, 0.34, materialOuro));
    }

    private void construirParticulasDivinas() {
        Group grupoParticulas = new Group();
        double largura = ctx.largura();
        double profundidade = ctx.profundidade();
        for (int i = 0; i < TOTAL_PARTICULAS_DIVINAS; i++) {
            double raio = 0.055 + DominioVisualUtil.hash01(i, 7, 53) * 0.04;
            Sphere mota = new Sphere(raio, 6);
            mota.setMaterial(materialLuzDivina);

            double xBase = ctx.minX() + 0.6 + DominioVisualUtil.hash01(i, 11, 59) * Math.max(1.0, largura - 1.2);
            double zBase = ctx.minY() + 0.6 + DominioVisualUtil.hash01(i, 13, 61) * Math.max(1.0, profundidade - 1.2);
            double yMin = -(5.5 + DominioVisualUtil.hash01(i, 17, 67) * 3.0);
            double yMax = -(1.4 + DominioVisualUtil.hash01(i, 19, 71) * 1.2);
            double yInicial = yMax + (yMin - yMax) * DominioVisualUtil.hash01(i, 23, 73);
            double velocidade = 0.28 + DominioVisualUtil.hash01(i, 29, 79) * 0.34;
            double fase = DominioVisualUtil.hash01(i, 31, 83) * Math.PI * 2.0;

            ParticulaDivina particula = new ParticulaDivina(mota, xBase, zBase, yMin, yMax, yInicial, velocidade, fase);
            atualizarNoParticula(particula);
            particulasDivinas.add(particula);
            grupoParticulas.getChildren().add(mota);
        }
        raiz.getChildren().add(grupoParticulas);
    }

    private Group criarPilarCatedral(double wx, double wz, double alturaTotal, double larguraBase,
                                     double raioFuste, boolean emblemaCruz, boolean coroaDivina) {
        Group pilar = new Group();
        pilar.setTranslateX(wx);
        pilar.setTranslateZ(wz);

        int divisoes = 14;
        double hBase = 0.24;
        double hMoldura = 0.08;
        double hDado = 0.16;
        double hCapitel = 0.18;
        double hAbaco = 0.20;
        double hFuste = Math.max(0.8, alturaTotal - (hBase + hMoldura + hDado + hCapitel + hAbaco));

        // Pedestal escalonado de mármore branco e ouro
        Box pedestal = new Box(larguraBase, hBase, larguraBase);
        pedestal.setTranslateY(-hBase * 0.5);
        pedestal.setMaterial(materialMarmoreClaro);

        Box molduraBase = new Box(larguraBase * 0.88, hMoldura, larguraBase * 0.88);
        molduraBase.setTranslateY(-(hBase + hMoldura * 0.5));
        molduraBase.setMaterial(materialOuro);

        Box dadoBase = new Box(larguraBase * 0.78, hDado, larguraBase * 0.78);
        dadoBase.setTranslateY(-(hBase + hMoldura + hDado * 0.5));
        dadoBase.setMaterial(materialMarmoreClaro);

        // Fuste cilíndrico canelado de mármore branco veiado
        double yInicioFuste = hBase + hMoldura + hDado;
        double yCentroFuste = -(yInicioFuste + hFuste * 0.5);
        Cylinder fuste = new Cylinder(raioFuste, hFuste, divisoes);
        fuste.setTranslateY(yCentroFuste);
        fuste.setMaterial(materialMarmoreFuste);

        // Anéis astrágalos dourados (inferior, central e superior)
        Cylinder anelInferior = new Cylinder(raioFuste * 1.14, 0.08, divisoes);
        anelInferior.setTranslateY(-(yInicioFuste + 0.10));
        anelInferior.setMaterial(materialOuroBrilhante);

        Cylinder anelMedio = new Cylinder(raioFuste * 1.12, 0.07, divisoes);
        anelMedio.setTranslateY(yCentroFuste);
        anelMedio.setMaterial(materialOuro);

        Cylinder anelSuperior = new Cylinder(raioFuste * 1.16, 0.09, divisoes);
        anelSuperior.setTranslateY(-(yInicioFuste + hFuste - 0.11));
        anelSuperior.setMaterial(materialOuroBrilhante);

        // Capitel coríntio dourado + ábaco de mármore branco + friso de coroamento
        double yCapitel = -(yInicioFuste + hFuste + hCapitel * 0.5);
        Box capitel = new Box(larguraBase * 0.88, hCapitel, larguraBase * 0.88);
        capitel.setTranslateY(yCapitel);
        capitel.setMaterial(materialOuro);

        double yAbaco = -(alturaTotal - hAbaco * 0.5);
        Box abaco = new Box(larguraBase * 1.02, hAbaco, larguraBase * 1.02);
        abaco.setTranslateY(yAbaco);
        abaco.setMaterial(materialMarmoreClaro);

        Box frisoCoroa = new Box(larguraBase * 1.06, 0.06, larguraBase * 1.06);
        frisoCoroa.setTranslateY(-(alturaTotal + 0.03));
        frisoCoroa.setMaterial(materialOuroBrilhante);

        pilar.getChildren().addAll(
                pedestal, molduraBase, dadoBase, fuste,
                anelInferior, anelMedio, anelSuperior,
                capitel, abaco, frisoCoroa);

        if (emblemaCruz) {
            // Emblemas de cruz sagrada dourada em relevo no terço superior do fuste
            double yCruz = -(yInicioFuste + hFuste * 0.68);
            double span = raioFuste * 2.14;
            Box hasteVertX = new Box(span, 0.56, 0.07);
            hasteVertX.setTranslateY(yCruz);
            hasteVertX.setMaterial(materialOuroBrilhante);

            Box bracoHorizX = new Box(span, 0.07, 0.34);
            bracoHorizX.setTranslateY(yCruz - 0.09);
            bracoHorizX.setMaterial(materialOuroBrilhante);

            Box hasteVertZ = new Box(0.07, 0.56, span);
            hasteVertZ.setTranslateY(yCruz);
            hasteVertZ.setMaterial(materialOuroBrilhante);

            Box bracoHorizZ = new Box(0.34, 0.07, span);
            bracoHorizZ.setTranslateY(yCruz - 0.09);
            bracoHorizZ.setMaterial(materialOuroBrilhante);

            pilar.getChildren().addAll(hasteVertX, bracoHorizX, hasteVertZ, bracoHorizZ);
        }

        if (coroaDivina) {
            Cylinder pinaculo = new Cylinder(raioFuste * 0.58, 0.22, 10);
            pinaculo.setTranslateY(-(alturaTotal + 0.17));
            pinaculo.setMaterial(materialOuroBrilhante);

            Sphere orbe = new Sphere(0.22, 12);
            orbe.setTranslateY(-(alturaTotal + 0.44));
            orbe.setMaterial(materialLuzDivina);

            Sphere halo = new Sphere(0.38, 12);
            halo.setTranslateY(-(alturaTotal + 0.44));
            halo.setMaterial(materialHaloDivino);
            halo.setCullFace(CullFace.NONE);
            halosCoroa.add(halo);

            pilar.getChildren().addAll(pinaculo, orbe, halo);
        }

        return pilar;
    }

    private static boolean registrarPosicaoPilar(Set<String> ocupadas, double x, double z) {
        String chave = Math.round(x * 2.0) + ":" + Math.round(z * 2.0);
        return ocupadas.add(chave);
    }

    private static boolean perto(double x1, double z1, double x2, double z2) {
        return Math.abs(x1 - x2) < 0.05 && Math.abs(z1 - z2) < 0.05;
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public void atualizar(double dt) {
        if (descartado || dt <= 0.0) {
            return;
        }
        double passo = Math.min(dt, 0.08);
        tempoAcumulado += passo;

        double pulsoHalo = 1.0 + Math.sin(tempoAcumulado * 2.1) * 0.09;
        for (Sphere halo : halosCoroa) {
            halo.setScaleX(pulsoHalo);
            halo.setScaleY(pulsoHalo);
            halo.setScaleZ(pulsoHalo);
        }

        for (ParticulaDivina p : particulasDivinas) {
            p.y -= p.velocidade * passo;
            if (p.y < p.yMin) {
                p.y = p.yMax;
            }
            atualizarNoParticula(p);
        }
    }

    private void atualizarNoParticula(ParticulaDivina p) {
        double oscX = Math.sin(tempoAcumulado * 0.9 + p.fase) * 0.24;
        double oscZ = Math.cos(tempoAcumulado * 0.75 + p.fase) * 0.24;
        p.no.setTranslateX(p.xBase + oscX);
        p.no.setTranslateY(Math.min(-1.0, p.y));
        p.no.setTranslateZ(p.zBase + oscZ);
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        return materialChao;
    }

    @Override
    public boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    @Override
    public boolean converterParedesEmPilares() {
        return true;
    }

    @Override
    public List<CoordenadaMapa> getCoordenadasParedesProprias() {
        return coordenadasPilaresInternos;
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return cameraDentroDaArea ? Optional.of(COR_CEU_DIVINO) : Optional.empty();
    }

    @Override
    public void descartar() {
        descartado = true;
        halosCoroa.clear();
        particulasDivinas.clear();
        raiz.getChildren().clear();
    }

    private static Image carregarOuGerarTexturaChao() {
        Image carregada = DominioVisualUtil.carregarTextura(CAMINHO_TEXTURA_CHAO, 0, 0);
        if (carregada != null) {
            return carregada;
        }
        return DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            int dx = Math.min(x, w - 1 - x);
            int dy = Math.min(y, h - 1 - y);
            if (dx + dy < 12) {
                return Color.web("#e5b53a");
            }
            double veio = Math.abs(Math.sin((x * 0.14) + (y * 0.10) + Math.sin(y * 0.08) * 1.4));
            return Color.web("#d5cfc2").interpolate(Color.web("#f7f2e8"), DominioVisualUtil.clamp(veio, 0.25, 1.0));
        });
    }

    private static PhongMaterial criarMaterialChao(Image textura) {
        return DominioVisualUtil.criarMaterialTextura(
                textura, Color.WHITE, Color.rgb(120, 115, 102), 28.0);
    }

    private static PhongMaterial criarMaterialMarmoreVeiado() {
        Image textura = DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;
            double canelura = 0.5 + 0.5 * Math.cos(u * Math.PI * 16.0);
            double veio = Math.abs(Math.sin((u * 9.0 + v * 5.0) + Math.sin(v * 11.0) * 0.8));
            double t = DominioVisualUtil.clamp(0.28 + canelura * 0.46 + veio * 0.22, 0.0, 1.0);
            return Color.web("#bfb7a6").interpolate(Color.web("#f2ece0"), t);
        });
        return DominioVisualUtil.criarMaterialTextura(
                textura, Color.WHITE, Color.rgb(115, 110, 98), 28.0);
    }

    private static PhongMaterial criarMaterialMarmoreClaro() {
        return DominioVisualUtil.criarMaterialCor(
                Color.web("#eae3d4"), Color.rgb(110, 105, 95), 26.0);
    }

    private static PhongMaterial criarMaterialParedeCatedral() {
        Image textura = DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            // Blocos de cantaria de mármore sagrado com juntas visíveis e frisos dourados
            boolean juntaHoriz = (y % 16 == 0) || (y % 16 == 1);
            boolean juntaVert = ((x + ((y / 16) % 2) * 16) % 32 <= 1);
            if (y <= 3 || y >= h - 4) {
                return Color.web("#c49328");
            }
            if (juntaHoriz || juntaVert) {
                return Color.web("#bfb6a5");
            }
            double veio = Math.abs(Math.sin((x * 0.11) + (y * 0.09)));
            return Color.web("#dfd7c6").interpolate(Color.web("#f1ece1"), DominioVisualUtil.clamp(veio, 0.25, 1.0));
        });
        return DominioVisualUtil.criarMaterialTextura(
                textura, Color.WHITE, Color.rgb(95, 90, 80), 26.0);
    }

    private static PhongMaterial criarMaterialVitralDivino() {
        Image textura = DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            double nx = (x / (double) w) - 0.5;
            double ny = (y / (double) h) - 0.5;
            boolean bordaExterna = x < 5 || x >= w - 5 || y < 5 || y >= h - 5;
            if (bordaExterna) {
                return Color.web("#9e711b");
            }
            boolean losango = Math.abs((x - y) % 16) == 0 || Math.abs((x + y) % 16) == 0;
            if (losango) {
                return Color.web("#b88728");
            }
            double d = Math.hypot(nx * 1.4, ny);
            double brilho = DominioVisualUtil.clamp(1.0 - d * 1.35, 0.0, 1.0);
            return Color.web("#d8a63c").interpolate(Color.web("#f7e8b8"), brilho);
        });
        PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                textura, Color.WHITE, Color.rgb(180, 155, 95), 20.0);
        mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(38, 28, 10)));
        return mat;
    }

    private static PhongMaterial criarMaterialOuro() {
        return DominioVisualUtil.criarMaterialCor(
                Color.web("#c49228"), Color.web("#ebd08a"), 18.0);
    }

    private static PhongMaterial criarMaterialOuroBrilhante() {
        PhongMaterial mat = DominioVisualUtil.criarMaterialCor(
                Color.web("#dba834"), Color.web("#fae29c"), 14.0);
        mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(20, 14, 3)));
        return mat;
    }

    private static final class ParticulaDivina {
        final Sphere no;
        final double xBase;
        final double zBase;
        final double yMin;
        final double yMax;
        final double velocidade;
        final double fase;
        double y;

        ParticulaDivina(Sphere no, double xBase, double zBase, double yMin, double yMax,
                        double yInicial, double velocidade, double fase) {
            this.no = no;
            this.xBase = xBase;
            this.zBase = zBase;
            this.yMin = yMin;
            this.yMax = yMax;
            this.y = yInicial;
            this.velocidade = velocidade;
            this.fase = fase;
        }
    }
}
