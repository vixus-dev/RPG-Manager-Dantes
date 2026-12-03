package br.com.dantesrpg.controller.map.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 "Fimbulwinter" ({@code fimbulwinter_brunhilda}).
 *
 * <p>Transforma a arena em uma plataforma de gelo cristalino com fissuras e bordas táticas
 * nítidas, cercada por um vasto oceano glacial azul-profundo com placas de gelo fraturado,
 * cristais e icebergs estilizados fora da arena, sob uma nevasca contínua com dezenas de
 * flocos e cristais de gelo 3D levados pelo vento.</p>
 */
public final class CenarioFimbulwinter3D implements CenarioDominio3D {

    private static final Color COR_CEU_NEVASCA = Color.rgb(122, 162, 194);
    private static final int TOTAL_FLOCOS = 120;
    private static final double Y_TOPO_NEVASCA = -9.6;
    private static final double Y_CHAO_NEVASCA = 0.25;

    private final Group raiz = new Group();
    private final PhongMaterial materialGeloA;
    private final PhongMaterial materialGeloB;
    private final PhongMaterial materialGeloC;

    private final double centroX;
    private final double centroZ;
    private final double limiteNevasca;
    private final List<ParticulaNevasca> particulas = new ArrayList<>(TOTAL_FLOCOS);
    private double tempoAcumulado;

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

        this.centroX = ctx.centroX();
        this.centroZ = ctx.centroZ();
        double raioBase = Math.max(ctx.raio(), Math.hypot(ctx.largura(), ctx.profundidade()) * 0.5);
        this.limiteNevasca = raioBase + 10.0;

        this.materialGeloA = criarMaterialTileGelo(0);
        this.materialGeloB = criarMaterialTileGelo(1);
        this.materialGeloC = criarMaterialTileGelo(2);

        construirBordaECristaisArena(ctx);
        construirOceanoDeGelo(raioBase);
        construirPlacasEIcebergs(ctx, raioBase);
        construirNevasca();

        DominioVisualUtil.marcarDecorativo(raiz);
        atualizarParticulas(0.0);
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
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
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(COR_CEU_NEVASCA);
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
        atualizarParticulas(passo);
    }

    @Override
    public void descartar() {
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

    private void construirNevasca() {
        PhongMaterial matFlocoBranco = DominioVisualUtil.criarMaterialEmissivo(
                Color.WHITE, Color.rgb(235, 248, 255));
        PhongMaterial matCristalNeve = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(198, 238, 255), Color.rgb(162, 224, 252));

        double larguraVolume = limiteNevasca * 2.0;

        for (int i = 0; i < TOTAL_FLOCOS; i++) {
            double hx = DominioVisualUtil.hash01(i, 5, 809);
            double hy = DominioVisualUtil.hash01(i, 19, 811);
            double hz = DominioVisualUtil.hash01(i, 37, 821);
            double hTam = DominioVisualUtil.hash01(i, 53, 823);
            double hVel = DominioVisualUtil.hash01(i, 71, 827);

            double x = centroX - limiteNevasca + hx * larguraVolume;
            double y = Y_TOPO_NEVASCA + hy * (Y_CHAO_NEVASCA - Y_TOPO_NEVASCA);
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

            if (p.y > Y_CHAO_NEVASCA) {
                p.y = Y_TOPO_NEVASCA + (p.y - Y_CHAO_NEVASCA);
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
