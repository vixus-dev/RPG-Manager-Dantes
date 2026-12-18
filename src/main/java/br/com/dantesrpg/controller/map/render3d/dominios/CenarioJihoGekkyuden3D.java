package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.PointLight;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 <b>Jihō Gekkyūden</b> ({@code jiho_lillith}):
 * câmara orgânica de carne pulsante ao redor da arena, chuva contínua de sangue
 * caindo do alto e escorrendo pelas paredes até tocar o chão ({@code y >= 0}),
 * e piso viscoso de sangue coagulado reluzente baseado em {@code /effects/sangue_negro.png}.
 */
public final class CenarioJihoGekkyuden3D implements CenarioDominio3D {

    private static final String TEXTURA_SANGUE = "/effects/sangue_negro.png";
    private static final Color COR_CEU_CARNE = Color.rgb(24, 3, 6);
    private static final Color COR_ESFERA_CARNE = Color.rgb(64, 10, 16);

    private final ContextoDominio3D ctx;
    private final Group raiz = new Group();
    private final Group estruturaCarne = new Group();
    private final Group grupoChuva = new Group();
    private final Group grupoOndasChao = new Group();

    private final PhongMaterial[] materiaisChao;
    private final PhongMaterial materialCarneBase;
    private final PhongMaterial materialCarneTendao;
    private final PhongMaterial materialGotaSangue;
    private final PhongMaterial materialFileteParede;
    private final PhongMaterial materialOndaSangue;

    private final List<GotaSangue> gotas = new ArrayList<>();
    private final List<OndaSangue> ondas = new ArrayList<>();
    private final List<BolhaPulso> bolhas = new ArrayList<>();

    private double tempo;

    public CenarioJihoGekkyuden3D(ContextoDominio3D ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");

        Image arteSangue = DominioVisualUtil.carregarTextura(TEXTURA_SANGUE, 128, 128);
        this.materiaisChao = criarMateriaisChaoSangue(arteSangue);
        this.materialCarneBase = criarMaterialCarneOrganica(false);
        this.materialCarneTendao = criarMaterialCarneOrganica(true);
        this.materialGotaSangue = DominioVisualUtil.criarMaterialCor(
                Color.rgb(122, 8, 16), Color.rgb(255, 130, 140), 7.0);
        this.materialGotaSangue.setSelfIlluminationMap(
                DominioVisualUtil.criarTexturaSolida(Color.rgb(42, 3, 6)));
        this.materialFileteParede = DominioVisualUtil.criarMaterialCor(
                Color.rgb(98, 6, 12), Color.rgb(240, 110, 120), 9.0);
        this.materialFileteParede.setSelfIlluminationMap(
                DominioVisualUtil.criarTexturaSolida(Color.rgb(30, 2, 5)));
        this.materialOndaSangue = DominioVisualUtil.criarMaterialCor(
                Color.rgb(148, 16, 24), Color.rgb(255, 165, 170), 6.0);
        this.materialOndaSangue.setSelfIlluminationMap(
                DominioVisualUtil.criarTexturaSolida(Color.rgb(48, 5, 9)));

        construirPiscinaPerimetro();
        construirInteriorDeCarne();
        construirChuvaDeSangue();
        construirIluminacaoInterna();

        raiz.getChildren().addAll(estruturaCarne, grupoOndasChao, grupoChuva);
        DominioVisualUtil.marcarDecorativo(raiz);
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        int idx = (int) Math.floor(DominioVisualUtil.hash01(x, y, 71) * materiaisChao.length);
        return materiaisChao[Math.max(0, Math.min(materiaisChao.length - 1, idx))];
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(COR_CEU_CARNE);
    }

    @Override
    public Optional<Color> getCorEsferaInterior() {
        return Optional.of(COR_ESFERA_CARNE);
    }

    @Override
    public boolean ocultarEsferaInterior() {
        return false;
    }

    @Override
    public double getFatorRaioEsferaInterior() {
        return 1.95;
    }

    @Override
    public void atualizar(double dt) {
        if (!Double.isFinite(dt) || dt <= 0.0) {
            return;
        }
        double passo = Math.min(dt, 0.05);
        tempo += passo;

        // Pulsação orgânica sutil das paredes e nervuras de carne
        double pulso = 1.0 + 0.016 * Math.sin(tempo * 1.65);
        double pulsoY = 1.0 + 0.012 * Math.sin(tempo * 1.65 + 0.7);
        estruturaCarne.setScaleX(pulso);
        estruturaCarne.setScaleZ(pulso);
        estruturaCarne.setScaleY(pulsoY);

        for (BolhaPulso b : bolhas) {
            double s = 1.0 + 0.08 * Math.sin(tempo * b.velocidade + b.fase);
            b.no.setScaleX(s);
            b.no.setScaleY(1.0 + 0.06 * Math.cos(tempo * b.velocidade + b.fase));
            b.no.setScaleZ(s);
        }

        // Queda contínua da chuva de sangue — desaparece/recicla estritamente ao tocar y >= 0
        for (GotaSangue g : gotas) {
            g.y += g.velocidade * passo;
            double limiteReciclagem = -g.meiaAltura;
            if (g.y >= limiteReciclagem) {
                g.y = g.yTopo - (g.y - limiteReciclagem) * 0.25;
                if (g.y > limiteReciclagem) {
                    g.y = g.yTopo;
                }
            }
            g.no.setTranslateY(g.y);
            // Afinamento suave no instante de impacto para sumir sem cruzar o piso
            double distChao = Math.max(0.0, -g.y - g.meiaAltura);
            double fator = distChao < 0.35 ? DominioVisualUtil.clamp(distChao / 0.35, 0.15, 1.0) : 1.0;
            g.no.setScaleY(fator);
        }

        // Pequenos impactos/ondulações viscosas na superfície do chão de sangue
        for (OndaSangue o : ondas) {
            o.progresso += o.velocidade * passo;
            if (o.progresso >= 1.0) {
                o.progresso -= Math.floor(o.progresso);
            }
            double p = o.progresso;
            double raio = 0.25 + p * 1.35;
            double espessuraY = Math.max(0.05, 1.0 - p);
            o.no.setScaleX(raio);
            o.no.setScaleZ(raio);
            o.no.setScaleY(espessuraY);
            o.no.setVisible(p < 0.92);
        }
    }

    @Override
    public void descartar() {
        gotas.clear();
        ondas.clear();
        bolhas.clear();
        estruturaCarne.getChildren().clear();
        grupoChuva.getChildren().clear();
        grupoOndasChao.getChildren().clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial[] criarMateriaisChaoSangue(Image arteOriginal) {
        PhongMaterial[] lista = new PhongMaterial[3];
        PixelReader reader = (arteOriginal != null
                && arteOriginal.getPixelReader() != null
                && arteOriginal.getWidth() > 0
                && arteOriginal.getHeight() > 0)
                ? arteOriginal.getPixelReader()
                : null;
        int srcW = reader != null ? (int) arteOriginal.getWidth() : 0;
        int srcH = reader != null ? (int) arteOriginal.getHeight() : 0;

        for (int variante = 0; variante < lista.length; variante++) {
            final int v = variante;
            WritableImage textura = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                double u = x / (double) w;
                double vv = y / (double) h;

                // Base inspirada/combinada com sangue_negro.png
                double baseR;
                double baseG;
                double baseB;
                if (reader != null) {
                    int sx = Math.min(srcW - 1, (int) (u * srcW));
                    int sy = Math.min(srcH - 1, (int) (vv * srcH));
                    Color c = reader.getColor(sx, sy);
                    baseR = c.getRed();
                    baseG = c.getGreen();
                    baseB = c.getBlue();
                } else {
                    double teia = Math.sin((u * 6.0 + v * 0.7) * Math.PI) * Math.cos((vv * 6.0 - v * 0.5) * Math.PI);
                    double veia = Math.pow(Math.abs(teia), 0.6);
                    baseR = 0.22 + 0.34 * veia;
                    baseG = 0.02 + 0.04 * veia;
                    baseB = 0.03 + 0.05 * veia;
                }

                // Coágulos viscosos + brilho líquido escuro sobre a arte
                double onda1 = Math.sin((u * 4.0 + vv * 2.0 + v * 0.45) * Math.PI * 2.0);
                double onda2 = Math.cos((u * 3.0 - vv * 5.0 + v * 0.85) * Math.PI * 2.0);
                double fluxo = 0.5 + 0.5 * (onda1 * 0.55 + onda2 * 0.45);

                // Reflexo especular líquido sutil nas cristas viscosas
                double brilhoLiquido = fluxo > 0.78 ? Math.pow((fluxo - 0.78) / 0.22, 1.8) * 0.32 : 0.0;
                double coaguloEscuro = fluxo < 0.30 ? (0.30 - fluxo) * 0.55 : 0.0;

                double r = DominioVisualUtil.clamp(baseR * 0.92 + 0.10 * fluxo - coaguloEscuro * 0.30 + brilhoLiquido, 0.07, 0.78);
                double g = DominioVisualUtil.clamp(baseG * 0.65 + brilhoLiquido * 0.35, 0.008, 0.16);
                double b = DominioVisualUtil.clamp(baseB * 0.72 + brilhoLiquido * 0.38, 0.012, 0.19);
                return Color.color(r, g, b);
            });

            PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                    textura,
                    Color.WHITE,
                    Color.rgb(255, 130, 138),
                    7.5 + variante * 2.5);
            mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(
                    Color.rgb(34 + variante * 4, 3, 6)));
            lista[variante] = mat;
        }
        return lista;
    }

    private PhongMaterial criarMaterialCarneOrganica(boolean tendao) {
        WritableImage tex = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;
            double fibra = Math.sin((u * 9.0 + Math.sin(v * Math.PI * 4.0) * 0.45) * Math.PI * 2.0);
            double nervura = Math.cos((v * 5.0 + Math.sin(u * Math.PI * 6.0) * 0.35) * Math.PI * 2.0);
            double ruido = DominioVisualUtil.hash01(x / 2, y / 2, tendao ? 99 : 43);
            double t = 0.5 + 0.28 * fibra + 0.14 * nervura + 0.08 * ruido;

            if (tendao) {
                double r = DominioVisualUtil.clamp(0.42 + 0.34 * t, 0.22, 0.82);
                double g = DominioVisualUtil.clamp(0.06 + 0.11 * t, 0.03, 0.22);
                double b = DominioVisualUtil.clamp(0.08 + 0.12 * t, 0.04, 0.24);
                return Color.color(r, g, b);
            }
            double r = DominioVisualUtil.clamp(0.26 + 0.30 * t, 0.14, 0.62);
            double g = DominioVisualUtil.clamp(0.025 + 0.055 * t, 0.015, 0.11);
            double b = DominioVisualUtil.clamp(0.035 + 0.065 * t, 0.02, 0.13);
            return Color.color(r, g, b);
        });

        PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                tex,
                Color.WHITE,
                tendao ? Color.rgb(235, 130, 140) : Color.rgb(195, 85, 95),
                tendao ? 12.0 : 18.0);
        mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(
                tendao ? Color.rgb(42, 6, 9) : Color.rgb(26, 3, 5)));
        return mat;
    }

    private void construirPiscinaPerimetro() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.2, ctx.raio());

        // Lago raso de sangue coagulado estendendo-se sob as paredes de carne (y > 0 para nunca brigar com y = 0)
        Cylinder piscina = new Cylinder(raio * 1.72, 0.06, 48);
        piscina.setTranslateX(cx);
        piscina.setTranslateY(0.05);
        piscina.setTranslateZ(cz);
        piscina.setMaterial(materiaisChao[0]);
        raiz.getChildren().add(piscina);
    }

    private void construirInteriorDeCarne() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.2, ctx.raio());

        estruturaCarne.setTranslateX(cx);
        estruturaCarne.setTranslateY(0.0);
        estruturaCarne.setTranslateZ(cz);

        // 1. Câmara orgânica contínua com faces voltadas para dentro (CullFace.BACK)
        // Permite envolver 360° em carne pulsante sem jamais bloquear a câmera de nenhum ângulo
        double raioParede = raio * 1.32;
        double alturaParede = Math.max(5.0, raio * 1.05);
        MeshView camaraCarne = criarMalhaCamaraCarne(raioParede, alturaParede, 48, 14);
        camaraCarne.setMaterial(materialCarneBase);
        camaraCarne.setCullFace(CullFace.BACK);
        estruturaCarne.getChildren().add(camaraCarne);

        // 2. Costelas, pilares e tendões carnudos esculpidos em relevo ao redor da arena
        int pilares = 16;
        double[] px = new double[pilares];
        double[] pz = new double[pilares];

        for (int i = 0; i < pilares; i++) {
            double ang = (2.0 * Math.PI * i) / pilares;
            double varRaio = 1.0 + (DominioVisualUtil.hash01(i, 1, 19) - 0.5) * 0.10;
            double rAtual = raio * 1.24 * varRaio;
            px[i] = Math.cos(ang) * rAtual;
            pz[i] = Math.sin(ang) * rAtual;

            // Lado mais próximo da câmera padrão (-Z) mantém pilares mais baixos para não obstruir a arena
            boolean ladoCamera = Math.sin(ang) < -0.35;
            double rBase = 0.34 + DominioVisualUtil.hash01(i, 2, 19) * 0.18;
            double alt = alturaParede * (ladoCamera ? 0.32 : (0.86 + DominioVisualUtil.hash01(i, 3, 19) * 0.24));

            double topoX = px[i] * (ladoCamera ? 0.94 : 0.78);
            double topoZ = pz[i] * (ladoCamera ? 0.94 : 0.78);
            Cylinder coluna = DominioVisualUtil.criarSegmentoCilindrico(
                    px[i], 0.10, pz[i],
                    topoX, -alt, topoZ,
                    rBase, 10, materialCarneBase);
            estruturaCarne.getChildren().add(coluna);

            if (!ladoCamera) {
                // Nervura / arco superior curvando em direção ao teto da câmara
                double abobadaX = px[i] * 0.44;
                double abobadaZ = pz[i] * 0.44;
                double altAbobada = alt + 1.15;
                Cylinder nervura = DominioVisualUtil.criarSegmentoCilindrico(
                        topoX, -alt * 0.92, topoZ,
                        abobadaX, -altAbobada, abobadaZ,
                        rBase * 0.62, 8, materialCarneTendao);
                estruturaCarne.getChildren().add(nervura);
            }

            // Massa orgânica / protuberância na base conectando o pilar ao sangue
            Sphere baseCarne = new Sphere(rBase * 1.32, 10);
            baseCarne.setTranslateX(px[i] * 0.96);
            baseCarne.setTranslateY(-rBase * 0.38);
            baseCarne.setTranslateZ(pz[i] * 0.96);
            baseCarne.setScaleY(0.62);
            baseCarne.setMaterial(materialCarneBase);
            estruturaCarne.getChildren().add(baseCarne);

            if (i % 2 == 0) {
                Sphere bolha = new Sphere(0.22 + DominioVisualUtil.hash01(i, 5, 29) * 0.15, 10);
                bolha.setTranslateX(px[i] * 0.92);
                bolha.setTranslateY(-alt * (0.30 + 0.24 * DominioVisualUtil.hash01(i, 6, 29)));
                bolha.setTranslateZ(pz[i] * 0.92);
                bolha.setMaterial(materialCarneTendao);
                estruturaCarne.getChildren().add(bolha);
                bolhas.add(new BolhaPulso(bolha, i * 0.9, 1.8 + DominioVisualUtil.hash01(i, 7, 29) * 1.1));
            }
        }

        // 3. Tendões musculares conectando pilares adjacentes
        for (int i = 0; i < pilares; i++) {
            int prox = (i + 1) % pilares;
            double angMedio = (2.0 * Math.PI * (i + 0.5)) / pilares;
            boolean ladoCamera = Math.sin(angMedio) < -0.35;

            Cylinder tendaoBaixo = DominioVisualUtil.criarSegmentoCilindrico(
                    px[i] * 0.96, -0.45, pz[i] * 0.96,
                    px[prox] * 0.96, -0.68, pz[prox] * 0.96,
                    0.12, 7, materialCarneTendao);
            estruturaCarne.getChildren().add(tendaoBaixo);

            if (!ladoCamera) {
                Cylinder tendaoMedio = DominioVisualUtil.criarSegmentoCilindrico(
                        px[i] * 0.90, -alturaParede * 0.55, pz[i] * 0.90,
                        px[prox] * 0.90, -alturaParede * 0.43, pz[prox] * 0.90,
                        0.11, 7, materialCarneTendao);
                estruturaCarne.getChildren().add(tendaoMedio);
            }
        }

        // 4. Bordas viscerais baixas rentes ao contorno real da arena (qualquer formato de domínio)
        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double comp = seg.comprimento();
            int passos = Math.max(2, (int) Math.ceil(comp * 0.8));
            for (int k = 0; k < passos; k++) {
                double t = (k + 0.5) / passos;
                double wx = seg.x1() + (seg.x2() - seg.x1()) * t + seg.normalX() * 0.34 - cx;
                double wz = seg.z1() + (seg.z2() - seg.z1()) * t + seg.normalZ() * 0.34 - cz;
                double r = 0.19 + 0.13 * DominioVisualUtil.hash01(k, (int) Math.round(seg.meioX() * 10), 53);
                Sphere crista = new Sphere(r, 8);
                crista.setTranslateX(wx);
                crista.setTranslateY(-r * 0.32);
                crista.setTranslateZ(wz);
                crista.setScaleX(1.35);
                crista.setScaleY(0.52);
                crista.setScaleZ(1.35);
                crista.setMaterial(k % 2 == 0 ? materialCarneBase : materialCarneTendao);
                estruturaCarne.getChildren().add(crista);
            }
        }
    }

    /**
     * Constrói uma parede/abóbada cilíndrica orgânica com ondulações de carne e normais
     * voltadas para o interior (mesma convenção de winding de {@code EsferaDominio3D}).
     */
    private static MeshView criarMalhaCamaraCarne(double raioBase, double altura, int fatias, int camadas) {
        int colunas = fatias + 1;
        int linhas = camadas + 1;
        float[] pontos = new float[linhas * colunas * 3];
        float[] texCoords = new float[linhas * colunas * 2];

        int vp = 0;
        int vt = 0;
        for (int i = 0; i <= camadas; i++) {
            double v = i / (double) camadas; // 0 = topo (-altura), 1 = base (+0.15)
            double y = -altura * (1.0 - v) + 0.15 * v;
            // Curva superior levemente fechando em abóbada
            double curvaAbobada = v < 0.35 ? 1.0 - 0.24 * Math.pow((0.35 - v) / 0.35, 1.8) : 1.0;

            for (int j = 0; j <= fatias; j++) {
                double u = j / (double) fatias;
                double theta = 2.0 * Math.PI * u;
                // Costelas orgânicas verticais + ondulações musculares
                double relevo = 1.0
                        + 0.055 * Math.sin(theta * 16.0)
                        + 0.035 * Math.sin(v * Math.PI * 5.0 + theta * 4.0);
                double r = raioBase * curvaAbobada * relevo;

                pontos[vp] = (float) (r * Math.cos(theta));
                pontos[vp + 1] = (float) y;
                pontos[vp + 2] = (float) (r * Math.sin(theta));
                vp += 3;

                texCoords[vt] = (float) (u * 6.0);
                texCoords[vt + 1] = (float) (v * 2.5);
                vt += 2;
            }
        }

        int[] faces = new int[camadas * fatias * 12];
        int f = 0;
        for (int i = 0; i < camadas; i++) {
            for (int j = 0; j < fatias; j++) {
                int p00 = i * colunas + j;
                int p01 = p00 + 1;
                int p10 = (i + 1) * colunas + j;
                int p11 = p10 + 1;
                // Winding interior (p00, p01, p10) e (p01, p11, p10)
                faces[f++] = p00; faces[f++] = p00;
                faces[f++] = p01; faces[f++] = p01;
                faces[f++] = p10; faces[f++] = p10;

                faces[f++] = p01; faces[f++] = p01;
                faces[f++] = p11; faces[f++] = p11;
                faces[f++] = p10; faces[f++] = p10;
            }
        }

        TriangleMesh mesh = new TriangleMesh();
        mesh.getPoints().setAll(pontos);
        mesh.getTexCoords().setAll(texCoords);
        mesh.getFaces().setAll(faces);
        return new MeshView(mesh);
    }

    private void construirChuvaDeSangue() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.2, ctx.raio());
        List<CoordenadaMapa> celulas = ctx.celulas();

        // 1. Gotas/filetes de sangue caindo do alto sobre a arena
        int totalArena = 68;
        for (int i = 0; i < totalArena; i++) {
            double gx;
            double gz;
            if (!celulas.isEmpty()) {
                CoordenadaMapa c = celulas.get(i % celulas.size());
                gx = c.x() + 0.12 + 0.76 * DominioVisualUtil.hash01(i, 11, 101);
                gz = c.y() + 0.12 + 0.76 * DominioVisualUtil.hash01(i, 13, 101);
            } else {
                double ang = DominioVisualUtil.hash01(i, 1, 101) * Math.PI * 2.0;
                double r = Math.sqrt(DominioVisualUtil.hash01(i, 2, 101)) * raio;
                gx = cx + Math.cos(ang) * r;
                gz = cz + Math.sin(ang) * r;
            }

            double alturaGota = 0.24 + 0.28 * DominioVisualUtil.hash01(i, 3, 107);
            double raioGota = 0.022 + 0.014 * DominioVisualUtil.hash01(i, 4, 107);
            double yTopo = -(3.8 + 2.8 * DominioVisualUtil.hash01(i, 5, 107));
            double yInicial = yTopo * DominioVisualUtil.hash01(i, 6, 107) - alturaGota * 0.5;
            double vel = 3.4 + 2.6 * DominioVisualUtil.hash01(i, 7, 107);

            Cylinder drop = new Cylinder(raioGota, alturaGota, 6);
            drop.setTranslateX(gx);
            drop.setTranslateY(yInicial);
            drop.setTranslateZ(gz);
            drop.setMaterial(materialGotaSangue);
            grupoChuva.getChildren().add(drop);
            gotas.add(new GotaSangue(drop, yInicial, yTopo, alturaGota * 0.5, vel));
        }

        // 2. Filetes de sangue escorrendo ao longo das paredes de carne
        int totalParede = 28;
        double raioFilete = raio * 1.14;
        for (int i = 0; i < totalParede; i++) {
            double ang = (2.0 * Math.PI * i) / totalParede + (DominioVisualUtil.hash01(i, 8, 131) - 0.5) * 0.14;
            double gx = cx + Math.cos(ang) * raioFilete;
            double gz = cz + Math.sin(ang) * raioFilete;

            double alturaFilete = 0.42 + 0.36 * DominioVisualUtil.hash01(i, 9, 131);
            double yTopo = -(3.6 + 1.8 * DominioVisualUtil.hash01(i, 10, 131));
            double yInicial = yTopo * DominioVisualUtil.hash01(i, 11, 131) - alturaFilete * 0.5;
            double vel = 1.8 + 1.4 * DominioVisualUtil.hash01(i, 12, 131);

            Cylinder filete = new Cylinder(0.032, alturaFilete, 6);
            filete.setTranslateX(gx);
            filete.setTranslateY(yInicial);
            filete.setTranslateZ(gz);
            filete.setMaterial(materialFileteParede);
            grupoChuva.getChildren().add(filete);
            gotas.add(new GotaSangue(filete, yInicial, yTopo, alturaFilete * 0.5, vel));
        }

        // 3. Pequenas ondulações de respingo de sangue sobre o piso
        int totalOndas = 18;
        for (int i = 0; i < totalOndas; i++) {
            double ox;
            double oz;
            if (!celulas.isEmpty()) {
                CoordenadaMapa c = celulas.get((i * 3) % celulas.size());
                ox = c.x() + 0.2 + 0.6 * DominioVisualUtil.hash01(i, 21, 149);
                oz = c.y() + 0.2 + 0.6 * DominioVisualUtil.hash01(i, 22, 149);
            } else {
                ox = cx;
                oz = cz;
            }
            Cylinder onda = new Cylinder(0.16, 0.012, 12);
            onda.setTranslateX(ox);
            onda.setTranslateY(-0.012);
            onda.setTranslateZ(oz);
            onda.setMaterial(materialOndaSangue);
            grupoOndasChao.getChildren().add(onda);
            ondas.add(new OndaSangue(
                    onda,
                    DominioVisualUtil.hash01(i, 23, 149),
                    0.85 + 0.65 * DominioVisualUtil.hash01(i, 24, 149)));
        }
    }

    private void construirIluminacaoInterna() {
        PointLight luzCarmesim = new PointLight(Color.rgb(175, 36, 44));
        luzCarmesim.setTranslateX(ctx.centroX());
        luzCarmesim.setTranslateY(-Math.max(4.5, ctx.raio() * 1.05));
        luzCarmesim.setTranslateZ(ctx.centroZ() - ctx.raio() * 0.25);
        raiz.getChildren().add(luzCarmesim);
    }

    private static final class GotaSangue {
        final Cylinder no;
        double y;
        final double yTopo;
        final double meiaAltura;
        final double velocidade;

        GotaSangue(Cylinder no, double yInicial, double yTopo, double meiaAltura, double velocidade) {
            this.no = no;
            this.y = yInicial;
            this.yTopo = yTopo;
            this.meiaAltura = meiaAltura;
            this.velocidade = velocidade;
        }
    }

    private static final class OndaSangue {
        final Cylinder no;
        double progresso;
        final double velocidade;

        OndaSangue(Cylinder no, double progressoInicial, double velocidade) {
            this.no = no;
            this.progresso = progressoInicial;
            this.velocidade = velocidade;
        }
    }

    private static final class BolhaPulso {
        final Sphere no;
        final double fase;
        final double velocidade;

        BolhaPulso(Sphere no, double fase, double velocidade) {
            this.no = no;
            this.fase = fase;
            this.velocidade = velocidade;
        }
    }
}
