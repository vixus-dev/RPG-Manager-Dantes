package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.PointLight;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 "O Ringue da Vontade Inquebrantável" ({@code ringue_alexei}).
 *
 * <p>Apresenta lona vermelha tática com divisórias nítidas, postes de canto robustos,
 * três níveis de cordas tensionadas (dourada, branca e vermelha), saia lateral de ringue,
 * arquibancadas escuras em penumbra sem público, flashes fotográficos aleatórios e
 * holofotes inclinados iluminando a arena.</p>
 */
public final class CenarioRingueVontade3D implements CenarioDominio3D {

    private static final Color COR_FUNDO_ARENA = Color.rgb(4, 4, 8);
    private static final double ALTURA_POSTE = 1.56;
    private static final double Y_CORDA_INFERIOR = -0.32;
    private static final double Y_CORDA_MEDIA = -0.66;
    private static final double Y_CORDA_SUPERIOR = -1.00;
    private static final int TOTAL_FLASHES = 38;

    private final Group raiz = new Group();
    private final PhongMaterial materialLonaA;
    private final PhongMaterial materialLonaB;
    private final List<FlashPlateia> flashes = new ArrayList<>(TOTAL_FLASHES);
    private double tempoAcumulado;

    private static final class FlashPlateia {
        final Group grupo;
        final double duracaoFlash;
        final double intervaloBase;
        final double escalaMaxima;
        double temporizador;

        FlashPlateia(Group grupo, double temporizadorInicial, double duracaoFlash,
                     double intervaloBase, double escalaMaxima) {
            this.grupo = grupo;
            this.temporizador = temporizadorInicial;
            this.duracaoFlash = duracaoFlash;
            this.intervaloBase = intervaloBase;
            this.escalaMaxima = escalaMaxima;
        }
    }

    public CenarioRingueVontade3D(ContextoDominio3D ctx) {
        Objects.requireNonNull(ctx, "ctx");

        this.materialLonaA = criarMaterialLona(false);
        this.materialLonaB = criarMaterialLona(true);

        construirBaseESaiaRingue(ctx);
        construirPostesECordas(ctx);
        construirArquibancadaEscura(ctx);
        construirFlashesPlateia(ctx);
        construirHolofotesArena(ctx);

        DominioVisualUtil.marcarDecorativo(raiz);
        atualizarFlashes(0.0);
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        return ((x + y) & 1) == 0 ? materialLonaA : materialLonaB;
    }

    @Override
    public boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(COR_FUNDO_ARENA);
    }

    @Override
    public boolean ocultarEsferaInterior() {
        return true;
    }

    @Override
    public void atualizar(double dt) {
        if (!Double.isFinite(dt) || dt <= 0.0) {
            return;
        }
        double passo = Math.min(dt, 0.1);
        tempoAcumulado += passo;
        atualizarFlashes(passo);
    }

    @Override
    public void descartar() {
        flashes.clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial criarMaterialLona(boolean varianteEscura) {
        WritableImage textura = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double baseR = varianteEscura ? 0.64 : 0.72;
            double baseG = varianteEscura ? 0.09 : 0.11;
            double baseB = varianteEscura ? 0.12 : 0.14;

            // Trama sutil de lona esticada
            double tramaX = ((x & 3) == 0) ? -0.025 : 0.01;
            double tramaY = ((y & 3) == 0) ? -0.020 : 0.008;
            double ruido = (DominioVisualUtil.hash01(x / 2, y / 2, varianteEscura ? 19 : 7) - 0.5) * 0.04;

            // Vinheta leve nas bordas da tile para manter leitura tática nítida do grid
            int distBorda = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
            double fatorBorda = 0.0;
            if (distBorda <= 2) {
                fatorBorda = -0.26;
            } else if (distBorda <= 5) {
                fatorBorda = -0.07;
            } else if (distBorda == 6) {
                fatorBorda = 0.045;
            }

            double r = DominioVisualUtil.clamp(baseR + tramaX + tramaY + ruido + fatorBorda, 0.08, 0.96);
            double g = DominioVisualUtil.clamp(baseG + tramaX * 0.35 + ruido * 0.4 + fatorBorda * 0.35, 0.02, 0.55);
            double b = DominioVisualUtil.clamp(baseB + tramaY * 0.35 + ruido * 0.4 + fatorBorda * 0.35, 0.03, 0.55);
            return Color.color(r, g, b);
        });

        PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                textura,
                Color.WHITE,
                Color.rgb(170, 95, 95),
                26.0
        );
        mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(22, 4, 5)));
        return mat;
    }

    private void construirBaseESaiaRingue(ContextoDominio3D ctx) {
        PhongMaterial matApron = DominioVisualUtil.criarMaterialCor(
                Color.rgb(122, 20, 26), Color.rgb(155, 65, 65), 18.0);
        PhongMaterial matSaia = DominioVisualUtil.criarMaterialCor(
                Color.rgb(18, 13, 17), Color.rgb(48, 38, 44), 12.0);
        PhongMaterial matFrisoOuro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(212, 166, 56), Color.rgb(255, 232, 150), 32.0);
        PhongMaterial matBaseInterna = DominioVisualUtil.criarMaterialCor(
                Color.rgb(14, 10, 13), Color.rgb(26, 20, 24), 8.0);

        // Plataforma sólida sob o ringue (1 bloco se retangular, ou por célula em formas circulares/fundidas)
        boolean retangular = ctx.celulas().size() == (long) Math.round(ctx.largura()) * Math.round(ctx.profundidade());
        if (retangular || ctx.celulas().isEmpty()) {
            Box plataforma = new Box(
                    Math.max(0.5, ctx.largura() - 0.08),
                    0.96,
                    Math.max(0.5, ctx.profundidade() - 0.08)
            );
            plataforma.setMaterial(matBaseInterna);
            plataforma.setTranslateX(ctx.minX() + ctx.largura() * 0.5);
            plataforma.setTranslateY(0.52);
            plataforma.setTranslateZ(ctx.minY() + ctx.profundidade() * 0.5);
            raiz.getChildren().add(plataforma);
        } else {
            for (CoordenadaMapa c : ctx.celulas()) {
                Box suporte = new Box(1.0, 0.96, 1.0);
                suporte.setMaterial(matBaseInterna);
                suporte.setTranslateX(c.x() + 0.5);
                suporte.setTranslateY(0.52);
                suporte.setTranslateZ(c.y() + 0.5);
                raiz.getChildren().add(suporte);
            }
        }

        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double offApronX = seg.normalX() * 0.14;
            double offApronZ = seg.normalZ() * 0.14;
            double extX = Math.abs(seg.normalZ()) > 0.5 ? 0.28 : 0.0;
            double extZ = Math.abs(seg.normalX()) > 0.5 ? 0.28 : 0.0;
            double x1 = seg.x1() - (seg.x2() >= seg.x1() ? extX * 0.5 : -extX * 0.5);
            double x2 = seg.x2() + (seg.x2() >= seg.x1() ? extX * 0.5 : -extX * 0.5);
            double z1 = seg.z1() - (seg.z2() >= seg.z1() ? extZ * 0.5 : -extZ * 0.5);
            double z2 = seg.z2() + (seg.z2() >= seg.z1() ? extZ * 0.5 : -extZ * 0.5);

            // Borda/apron do ringue no nível da lona
            Box apron = DominioVisualUtil.criarVigaHorizontal(
                    x1 + offApronX, z1 + offApronZ,
                    x2 + offApronX, z2 + offApronZ,
                    0.045, 0.10, 0.28, matApron
            );
            // Saia lateral escura caindo até o piso da arena
            double offSaiaX = seg.normalX() * 0.25;
            double offSaiaZ = seg.normalZ() * 0.25;
            Box saia = DominioVisualUtil.criarVigaHorizontal(
                    x1 + offSaiaX, z1 + offSaiaZ,
                    x2 + offSaiaX, z2 + offSaiaZ,
                    0.56, 0.94, 0.07, matSaia
            );
            // Friso dourado superior e inferior da saia do ringue
            double offFrisoX = seg.normalX() * 0.285;
            double offFrisoZ = seg.normalZ() * 0.285;
            Box frisoSup = DominioVisualUtil.criarVigaHorizontal(
                    x1 + offFrisoX, z1 + offFrisoZ,
                    x2 + offFrisoX, z2 + offFrisoZ,
                    0.16, 0.055, 0.03, matFrisoOuro
            );
            Box frisoInf = DominioVisualUtil.criarVigaHorizontal(
                    x1 + offFrisoX, z1 + offFrisoZ,
                    x2 + offFrisoX, z2 + offFrisoZ,
                    0.92, 0.055, 0.03, matFrisoOuro
            );

            raiz.getChildren().addAll(apron, saia, frisoSup, frisoInf);
        }
    }

    private void construirPostesECordas(ContextoDominio3D ctx) {
        PhongMaterial matPosteMetal = DominioVisualUtil.criarMaterialCor(
                Color.rgb(42, 46, 56), Color.rgb(165, 175, 195), 42.0);
        PhongMaterial matCapOuro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(225, 178, 62), Color.rgb(255, 240, 175), 48.0);
        PhongMaterial matAlmofadaVermelha = DominioVisualUtil.criarMaterialCor(
                Color.rgb(196, 26, 36), Color.rgb(235, 120, 120), 22.0);
        PhongMaterial matAlmofadaBranca = DominioVisualUtil.criarMaterialCor(
                Color.rgb(238, 236, 232), Color.rgb(255, 255, 255), 24.0);
        PhongMaterial matAlmofadaDourada = DominioVisualUtil.criarMaterialCor(
                Color.rgb(222, 174, 52), Color.rgb(255, 238, 165), 28.0);

        PhongMaterial matCordaDourada = DominioVisualUtil.criarMaterialCor(
                Color.rgb(232, 184, 58), Color.rgb(255, 242, 182), 36.0);
        matCordaDourada.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(38, 28, 6)));

        PhongMaterial matCordaBranca = DominioVisualUtil.criarMaterialCor(
                Color.rgb(242, 240, 236), Color.rgb(255, 255, 255), 28.0);
        matCordaBranca.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(32, 32, 34)));

        PhongMaterial matCordaVermelha = DominioVisualUtil.criarMaterialCor(
                Color.rgb(214, 34, 44), Color.rgb(255, 145, 145), 32.0);
        matCordaVermelha.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(Color.rgb(42, 6, 8)));

        PhongMaterial matEsticador = DominioVisualUtil.criarMaterialCor(
                Color.rgb(185, 190, 200), Color.rgb(245, 248, 255), 48.0);

        double cx = ctx.centroX();
        double cz = ctx.centroZ();

        // Postes robustos em cada vértice do perímetro do domínio
        int indicePoste = 0;
        for (ContextoDominio3D.Ponto2D v : ctx.verticesBorda()) {
            double dx = v.x() - cx;
            double dz = v.z() - cz;
            double dist = Math.hypot(dx, dz);
            double offX = dist > 1e-4 ? (dx / dist) * 0.14 : 0.0;
            double offZ = dist > 1e-4 ? (dz / dist) * 0.14 : 0.0;
            double px = v.x() + offX;
            double pz = v.z() + offZ;

            Cylinder poste = new Cylinder(0.105, ALTURA_POSTE, 14);
            poste.setMaterial(matPosteMetal);
            poste.setTranslateX(px);
            poste.setTranslateY(-ALTURA_POSTE * 0.5 + 0.22);
            poste.setTranslateZ(pz);

            // Base metálica no apron
            Cylinder basePoste = new Cylinder(0.145, 0.16, 14);
            basePoste.setMaterial(matPosteMetal);
            basePoste.setTranslateX(px);
            basePoste.setTranslateY(-0.04);
            basePoste.setTranslateZ(pz);

            // Remate dourado no topo do poste
            Sphere topo = new Sphere(0.135, 14);
            topo.setMaterial(matCapOuro);
            topo.setTranslateX(px);
            topo.setTranslateY(-ALTURA_POSTE + 0.22);
            topo.setTranslateZ(pz);

            // Protetor acolchoado de canto voltado para o interior do ringue
            double inX = dist > 1e-4 ? -(dx / dist) * 0.12 : 0.0;
            double inZ = dist > 1e-4 ? -(dz / dist) * 0.12 : 0.0;
            PhongMaterial matAlmofada = switch (indicePoste % 3) {
                case 0 -> matAlmofadaVermelha;
                case 1 -> matAlmofadaBranca;
                default -> matAlmofadaDourada;
            };
            Cylinder almofada = new Cylinder(0.115, 0.92, 12);
            almofada.setMaterial(matAlmofada);
            almofada.setTranslateX(v.x() + offX * 0.35 + inX * 0.35);
            almofada.setTranslateY(-0.66);
            almofada.setTranslateZ(v.z() + offZ * 0.35 + inZ * 0.35);

            raiz.getChildren().addAll(poste, basePoste, topo, almofada);
            indicePoste++;
        }

        // 3 níveis de cordas tensionadas ao longo de cada segmento de borda
        double[] alturasCordas = {Y_CORDA_INFERIOR, Y_CORDA_MEDIA, Y_CORDA_SUPERIOR};
        PhongMaterial[] materiaisCordas = {matCordaDourada, matCordaBranca, matCordaVermelha};

        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double offX = seg.normalX() * 0.06;
            double offZ = seg.normalZ() * 0.06;
            double x1 = seg.x1() + offX;
            double z1 = seg.z1() + offZ;
            double x2 = seg.x2() + offX;
            double z2 = seg.z2() + offZ;
            double comp = seg.comprimento();

            for (int nivel = 0; nivel < alturasCordas.length; nivel++) {
                double yCorda = alturasCordas[nivel];
                Cylinder corda = DominioVisualUtil.criarSegmentoCilindrico(
                        x1, yCorda, z1, x2, yCorda, z2, 0.036, 10, materiaisCordas[nivel]
                );
                raiz.getChildren().add(corda);

                // Esticadores metálicos próximos às extremidades
                if (comp >= 1.5) {
                    double ux = (x2 - x1) / comp;
                    double uz = (z2 - z1) / comp;
                    Cylinder esticadorInicio = DominioVisualUtil.criarSegmentoCilindrico(
                            x1, yCorda, z1, x1 + ux * 0.22, yCorda, z1 + uz * 0.22, 0.048, 8, matEsticador
                    );
                    Cylinder esticadorFim = DominioVisualUtil.criarSegmentoCilindrico(
                            x2 - ux * 0.22, yCorda, z2 - uz * 0.22, x2, yCorda, z2, 0.048, 8, matEsticador
                    );
                    raiz.getChildren().addAll(esticadorInicio, esticadorFim);
                }
            }

            // Tirante vertical separador das 3 cordas em segmentos largos
            if (comp >= 3.0) {
                int divisoes = Math.max(1, (int) Math.floor(comp / 3.5));
                for (int d = 1; d <= divisoes; d++) {
                    double t = (double) d / (divisoes + 1);
                    double sx = x1 + (x2 - x1) * t;
                    double sz = z1 + (z2 - z1) * t;
                    Cylinder tirante = DominioVisualUtil.criarSegmentoCilindrico(
                            sx, Y_CORDA_INFERIOR, sz, sx, Y_CORDA_SUPERIOR, sz, 0.020, 8, matCordaBranca
                    );
                    raiz.getChildren().add(tirante);
                }
            }
        }
    }

    private void construirArquibancadaEscura(ContextoDominio3D ctx) {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raioBase = Math.max(ctx.raio(), Math.hypot(ctx.largura(), ctx.profundidade()) * 0.5);

        PhongMaterial matChaoArena = DominioVisualUtil.criarMaterialCor(
                Color.rgb(9, 9, 13), Color.rgb(24, 24, 34), 10.0);
        PhongMaterial matDegrauEscuro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(16, 16, 22), Color.rgb(42, 44, 56), 14.0);
        PhongMaterial matDegrauBorda = DominioVisualUtil.criarMaterialCor(
                Color.rgb(28, 24, 30), Color.rgb(74, 62, 68), 18.0);
        PhongMaterial matLuzDegrau = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(140, 48, 36), Color.rgb(110, 32, 24));
        PhongMaterial matGrade = DominioVisualUtil.criarMaterialCor(
                Color.rgb(34, 36, 44), Color.rgb(88, 92, 108), 24.0);

        // Chão escuro da arena ao redor do ringue (abaixo da saia do ringue)
        double tamanhoPisoArena = (raioBase + 15.0) * 2.0;
        Box pisoArena = new Box(tamanhoPisoArena, 0.14, tamanhoPisoArena);
        pisoArena.setMaterial(matChaoArena);
        pisoArena.setTranslateX(cx);
        pisoArena.setTranslateY(1.06);
        pisoArena.setTranslateZ(cz);
        raiz.getChildren().add(pisoArena);

        // Arquibancada octogonal em 6 degraus escuros na penumbra (SEM pessoas)
        int setores = 8;
        int degraus = 6;
        for (int s = 0; s < setores; s++) {
            double angulo = s * (2.0 * Math.PI / setores);
            double cos = Math.cos(angulo);
            double sin = Math.sin(angulo);
            double anguloGraus = Math.toDegrees(angulo);

            // Grade baixa de contenção à frente da arquibancada
            double distGrade = raioBase + 2.15;
            double larguraGrade = 2.0 * distGrade * Math.tan(Math.PI / setores) * 0.94;
            Box grade = new Box(0.08, 0.55, larguraGrade);
            grade.setMaterial(matGrade);
            grade.setTranslateX(cx + cos * distGrade);
            grade.setTranslateY(0.72);
            grade.setTranslateZ(cz + sin * distGrade);
            grade.getTransforms().add(new Rotate(-anguloGraus, Rotate.Y_AXIS));
            raiz.getChildren().add(grade);

            for (int d = 0; d < degraus; d++) {
                double dist = raioBase + 3.05 + d * 1.28;
                double larguraSetor = 2.0 * dist * Math.tan(Math.PI / setores) * 0.98;
                double alturaDegrau = 0.62;
                double topoY = 0.72 - d * 0.58; // Sobe suavemente sem bloquear câmera em -45°

                Box blocoDegrau = new Box(1.22, alturaDegrau, larguraSetor);
                blocoDegrau.setMaterial((d & 1) == 0 ? matDegrauEscuro : matDegrauBorda);
                blocoDegrau.setTranslateX(cx + cos * dist);
                blocoDegrau.setTranslateY(topoY + alturaDegrau * 0.5);
                blocoDegrau.setTranslateZ(cz + sin * dist);
                blocoDegrau.getTransforms().add(new Rotate(-anguloGraus, Rotate.Y_AXIS));
                raiz.getChildren().add(blocoDegrau);

                // Filete sutil de balizamento em alguns degraus para desenhar a profundidade da plateia
                if (d == 0 || d == 3) {
                    Box filete = new Box(0.05, 0.04, larguraSetor * 0.72);
                    filete.setMaterial(matLuzDegrau);
                    filete.setTranslateX(cx + cos * (dist - 0.60));
                    filete.setTranslateY(topoY + 0.04);
                    filete.setTranslateZ(cz + sin * (dist - 0.60));
                    filete.getTransforms().add(new Rotate(-anguloGraus, Rotate.Y_AXIS));
                    raiz.getChildren().add(filete);
                }
            }
        }
    }

    private void construirFlashesPlateia(ContextoDominio3D ctx) {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raioBase = Math.max(ctx.raio(), Math.hypot(ctx.largura(), ctx.profundidade()) * 0.5);

        PhongMaterial matNucleoFlash = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(255, 255, 255), Color.rgb(245, 250, 255));
        PhongMaterial matRaioFlash = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(205, 230, 255), Color.rgb(185, 218, 255));

        for (int i = 0; i < TOTAL_FLASHES; i++) {
            double hAng = DominioVisualUtil.hash01(i, 11, 701);
            double hDegrau = DominioVisualUtil.hash01(i, 23, 709);
            double hAlt = DominioVisualUtil.hash01(i, 37, 719);
            double hTempo = DominioVisualUtil.hash01(i, 53, 727);
            double hEscala = DominioVisualUtil.hash01(i, 71, 733);

            double angulo = (i / (double) TOTAL_FLASHES) * Math.PI * 2.0 + (hAng - 0.5) * 0.25;
            int degrau = (int) Math.floor(hDegrau * 6.0);
            double raio = raioBase + 3.1 + degrau * 1.25 + (hAlt - 0.5) * 0.4;
            double posY = 0.42 - degrau * 0.58 - 0.25 - hAlt * 0.55;

            Sphere nucleo = new Sphere(0.11, 10);
            nucleo.setMaterial(matNucleoFlash);

            // Reflexo estelar fino de flash fotográfico na arquibancada escura
            Box raioH = new Box(0.68, 0.032, 0.032);
            raioH.setMaterial(matRaioFlash);
            Box raioV = new Box(0.032, 0.68, 0.032);
            raioV.setMaterial(matRaioFlash);

            Group grupoFlash = new Group(raioH, raioV, nucleo);
            grupoFlash.setTranslateX(cx + Math.cos(angulo) * raio);
            grupoFlash.setTranslateY(posY);
            grupoFlash.setTranslateZ(cz + Math.sin(angulo) * raio);

            double duracao = 0.16 + hAlt * 0.10;
            double intervalo = 1.6 + hTempo * 3.8;
            // Inicia alguns flashes já no pico para impacto visual imediato
            double tempoInicial = (i % 6 == 0) ? (duracao * (0.25 + 0.45 * hEscala)) : (duracao + hTempo * intervalo);
            double escalaMax = 0.95 + hEscala * 0.75;

            flashes.add(new FlashPlateia(grupoFlash, tempoInicial, duracao, intervalo, escalaMax));
            raiz.getChildren().add(grupoFlash);
        }
    }

    private void construirHolofotesArena(ContextoDominio3D ctx) {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raioBase = Math.max(ctx.raio(), Math.hypot(ctx.largura(), ctx.profundidade()) * 0.5);

        PhongMaterial matTrelica = DominioVisualUtil.criarMaterialCor(
                Color.rgb(28, 30, 38), Color.rgb(78, 84, 102), 26.0);
        PhongMaterial matCarcaca = DominioVisualUtil.criarMaterialCor(
                Color.rgb(20, 22, 28), Color.rgb(92, 98, 118), 32.0);
        PhongMaterial matLampada = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(255, 246, 220), Color.rgb(255, 238, 192));

        // 4 bancos de holofotes elevados fora do perímetro do ringue (sem cilindros obstruindo o centro)
        double distHolofote = raioBase + 4.4;
        double alturaHolofote = -6.8;
        double[] angulos = {
                Math.PI * 0.25,
                Math.PI * 0.75,
                Math.PI * 1.25,
                Math.PI * 1.75
        };

        for (double ang : angulos) {
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            double hx = cx + cos * distHolofote;
            double hz = cz + sin * distHolofote;
            double angGraus = Math.toDegrees(ang);

            // Haste vertical externa apoiada na estrutura da arquibancada
            Cylinder torre = DominioVisualUtil.criarSegmentoCilindrico(
                    hx + cos * 1.4, -0.5, hz + sin * 1.4,
                    hx, alturaHolofote, hz,
                    0.11, 10, matTrelica
            );

            // Barra horizontal de suporte com trio de refletores voltados para o ringue
            Group bancoLuz = new Group();
            bancoLuz.setTranslateX(hx);
            bancoLuz.setTranslateY(alturaHolofote);
            bancoLuz.setTranslateZ(hz);
            bancoLuz.getTransforms().add(new Rotate(-angGraus, Rotate.Y_AXIS));

            Box barraSuporte = new Box(0.22, 0.22, 1.95);
            barraSuporte.setMaterial(matTrelica);
            bancoLuz.getChildren().add(barraSuporte);

            for (double oz : new double[]{-0.65, 0.0, 0.65}) {
                Box carcaca = new Box(0.36, 0.34, 0.42);
                carcaca.setMaterial(matCarcaca);
                carcaca.setTranslateX(-0.18);
                carcaca.setTranslateY(0.14);
                carcaca.setTranslateZ(oz);

                Sphere lente = new Sphere(0.15, 10);
                lente.setMaterial(matLampada);
                lente.setTranslateX(-0.34);
                lente.setTranslateY(0.22);
                lente.setTranslateZ(oz);

                bancoLuz.getChildren().addAll(carcaca, lente);
            }

            raiz.getChildren().addAll(torre, bancoLuz);
        }

        // Iluminação quente focada destacando a lona vermelha e as cordas sem estourar brilho
        PointLight luzRingue = new PointLight(Color.rgb(112, 94, 82));
        luzRingue.setTranslateX(cx);
        luzRingue.setTranslateY(-6.8);
        luzRingue.setTranslateZ(cz);
        raiz.getChildren().add(luzRingue);
    }

    private void atualizarFlashes(double dt) {
        for (int i = 0; i < flashes.size(); i++) {
            FlashPlateia flash = flashes.get(i);
            flash.temporizador += dt;
            double ciclo = flash.duracaoFlash + flash.intervaloBase;
            if (flash.temporizador >= ciclo) {
                // Pequena variação determinística para evitar sincronização artificial dos flashes
                double jitter = DominioVisualUtil.hash01(i, (int) (tempoAcumulado * 10.0), 911) * 1.1;
                flash.temporizador = -jitter;
            }

            if (flash.temporizador >= 0.0 && flash.temporizador < flash.duracaoFlash) {
                double u = flash.temporizador / flash.duracaoFlash;
                // Subida rápida (20%) e decaimento suave (80%)
                double intensidade = u < 0.2 ? (u / 0.2) : Math.pow(1.0 - (u - 0.2) / 0.8, 1.7);
                double escala = 0.22 + intensidade * flash.escalaMaxima;
                flash.grupo.setVisible(true);
                flash.grupo.setScaleX(escala);
                flash.grupo.setScaleY(escala);
                flash.grupo.setScaleZ(escala);
            } else {
                if (flash.grupo.isVisible()) {
                    flash.grupo.setVisible(false);
                }
            }
        }
    }
}
