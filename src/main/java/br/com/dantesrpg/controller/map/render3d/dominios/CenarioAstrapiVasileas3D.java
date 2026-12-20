package br.com.dantesrpg.controller.map.render3d.dominios;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 <b>Astrapí Vasiléas</b> ({@code cerca_eletrica_astrapi}):
 * cercas elétricas energizadas ao longo de todo o perímetro da arena (postes metálicos,
 * fios horizontais e arcos/faíscas azul-ciano oscilantes) cercadas por uma cidade
 * tecnológica noturna simples em anel externo.
 */
public final class CenarioAstrapiVasileas3D implements CenarioDominio3D {

    private static final Color COR_CEU_TECH = Color.rgb(6, 11, 22);
    private static final Color COR_ESFERA_TECH = Color.rgb(8, 16, 30);

    private static final double ALTURA_POSTE = 1.18;
    private static final double[] ALTURAS_FIOS = { -0.32, -0.64, -0.96 };

    private final ContextoDominio3D ctx;
    private final Group raiz = new Group();
    private final Group grupoCidade = new Group();
    private final Group grupoCerca = new Group();
    private final Group grupoArcos = new Group();
    private final Group grupoFaiscas = new Group();

    private final PhongMaterial[] materiaisChao;
    private final PhongMaterial[] materiaisPredio;
    private final PhongMaterial materialMetalPoste;
    private final PhongMaterial materialMetalEscuro;
    private final PhongMaterial materialFioEletrico;
    private final PhongMaterial materialArcoEletrico;
    private final PhongMaterial materialFaisca;
    private final PhongMaterial materialNeonCiano;
    private final PhongMaterial materialNeonAzul;

    private final List<ArcoEletrico> arcos = new ArrayList<>();
    private final List<FaiscaEletrica> faiscas = new ArrayList<>();
    private final List<Sphere> faroisAntena = new ArrayList<>();

    private double tempo;
    private double acumuladorArco;
    private int passoArco;

    public CenarioAstrapiVasileas3D(ContextoDominio3D ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");

        this.materiaisChao = criarMateriaisChaoTech();
        this.materiaisPredio = criarMateriaisPredioTech();
        this.materialMetalPoste = DominioVisualUtil.criarMaterialCor(
                Color.rgb(54, 66, 84), Color.rgb(175, 225, 255), 24.0);
        this.materialMetalEscuro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(20, 28, 42), Color.rgb(90, 150, 200), 18.0);
        this.materialFioEletrico = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(68, 232, 255), Color.rgb(45, 220, 255));
        this.materialArcoEletrico = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(220, 252, 255), Color.rgb(165, 245, 255));
        this.materialFaisca = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(235, 255, 255), Color.rgb(120, 240, 255));
        this.materialNeonCiano = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(42, 224, 255), Color.rgb(30, 205, 255));
        this.materialNeonAzul = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(64, 150, 255), Color.rgb(48, 128, 255));

        construirCercaEletrica();
        construirCidadeTecnologica();
        construirIluminacaoTech();

        raiz.getChildren().addAll(grupoCidade, grupoCerca, grupoArcos, grupoFaiscas);
        DominioVisualUtil.marcarDecorativo(raiz);
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        int idx = (int) Math.floor(DominioVisualUtil.hash01(x, y, 211) * materiaisChao.length);
        return materiaisChao[Math.max(0, Math.min(materiaisChao.length - 1, idx))];
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(COR_CEU_TECH);
    }

    @Override
    public Optional<Color> getCorEsferaInterior() {
        return Optional.of(COR_ESFERA_TECH);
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
        double passo = Math.min(dt, 0.05);
        tempo += passo;
        acumuladorArco += passo;

        // Oscilação elétrica dos arcos em zigue-zague ao longo das cercas
        if (acumuladorArco >= 0.075) {
            acumuladorArco = 0.0;
            passoArco++;
            for (int i = 0; i < arcos.size(); i++) {
                ArcoEletrico arco = arcos.get(i);
                double chance = DominioVisualUtil.hash01(i, passoArco, 613);
                boolean ativo = chance > 0.24;
                arco.no.setVisible(ativo);
                if (ativo) {
                    double jitterY = (DominioVisualUtil.hash01(i, passoArco, 617) - 0.5) * 0.24;
                    double jitterN = (DominioVisualUtil.hash01(i, passoArco, 619) - 0.5) * 0.14;
                    double ang = 16.0 + 22.0 * DominioVisualUtil.hash01(i, passoArco, 631);
                    double sinal = (i + passoArco) % 2 == 0 ? 1.0 : -1.0;
                    arco.no.setTranslateX(arco.baseX + arco.normalX * jitterN);
                    arco.no.setTranslateY(arco.baseY + jitterY);
                    arco.no.setTranslateZ(arco.baseZ + arco.normalZ * jitterN);
                    arco.rotZ1.setAngle(sinal * ang);
                    arco.rotZ2.setAngle(-sinal * ang);
                    double esp = 0.8 + 0.7 * DominioVisualUtil.hash01(i, passoArco, 641);
                    arco.no.setScaleY(esp);
                }
            }
        }

        // Pulso sutil de intensidade na cor dos fios energizados
        double pulso = 0.78 + 0.22 * Math.sin(tempo * 9.5);
        materialFioEletrico.setDiffuseColor(Color.color(0.22 * pulso, 0.88 * pulso, 1.0));

        // Faíscas elétricas saltando ao redor dos fios e postes
        for (FaiscaEletrica f : faiscas) {
            f.progresso += f.velocidade * passo;
            if (f.progresso >= 1.0) {
                f.progresso -= Math.floor(f.progresso);
            }
            double p = f.progresso;
            double arcoY = -Math.sin(p * Math.PI) * 0.24;
            f.no.setTranslateX(f.origemX + f.dirX * p * 0.36);
            f.no.setTranslateY(f.origemY + arcoY + p * 0.12);
            f.no.setTranslateZ(f.origemZ + f.dirZ * p * 0.36);
            double s = Math.max(0.15, 1.0 - p);
            f.no.setScaleX(s);
            f.no.setScaleY(s);
            f.no.setScaleZ(s);
        }

        // Faróis das antenas da cidade piscando suavemente
        for (int i = 0; i < faroisAntena.size(); i++) {
            double p = 0.75 + 0.45 * Math.sin(tempo * 2.6 + i * 1.1);
            Sphere farol = faroisAntena.get(i);
            farol.setScaleX(p);
            farol.setScaleY(p);
            farol.setScaleZ(p);
        }
    }

    @Override
    public void descartar() {
        arcos.clear();
        faiscas.clear();
        faroisAntena.clear();
        grupoCidade.getChildren().clear();
        grupoCerca.getChildren().clear();
        grupoArcos.getChildren().clear();
        grupoFaiscas.getChildren().clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial[] criarMateriaisChaoTech() {
        PhongMaterial[] lista = new PhongMaterial[2];
        for (int v = 0; v < lista.length; v++) {
            final int variante = v;
            WritableImage difusa = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                boolean bordaExterna = x <= 2 || y <= 2 || x >= w - 3 || y >= h - 3;
                boolean linhaCircuito = (x == 16 && y > 16 && y < 48) || (y == 16 && x > 16 && x < 48)
                        || (variante == 1 && (x == w - 18 && y > h - 52 && y < h - 18));
                boolean canto = (x < 10 && y < 10) || (x > w - 11 && y > h - 11);

                if (bordaExterna) {
                    return Color.rgb(24, 96, 128);
                }
                if (linhaCircuito) {
                    return Color.rgb(30, 122, 158);
                }
                if (canto) {
                    return Color.rgb(22, 34, 52);
                }
                double micro = ((x / 16 + y / 16) % 2 == 0) ? 0.012 : 0.0;
                return Color.color(0.068 + micro, 0.095 + micro, 0.145 + micro * 1.3);
            });

            WritableImage emissiva = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                boolean borda = x <= 1 || y <= 1 || x >= w - 2 || y >= h - 2;
                boolean circuito = (x == 16 && y > 16 && y < 48) || (y == 16 && x > 16 && x < 48);
                if (borda) {
                    return Color.rgb(18, 92, 122);
                }
                if (circuito) {
                    return Color.rgb(24, 130, 168);
                }
                return Color.rgb(3, 6, 12);
            });

            PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                    difusa, Color.WHITE, Color.rgb(110, 195, 235), 22.0);
            mat.setSelfIlluminationMap(emissiva);
            lista[v] = mat;
        }
        return lista;
    }

    private PhongMaterial[] criarMateriaisPredioTech() {
        PhongMaterial[] lista = new PhongMaterial[3];
        for (int v = 0; v < lista.length; v++) {
            final int variante = v;
            WritableImage difusa = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                boolean faixaLateral = x <= 3 || x >= w - 4;
                boolean faixaJanela = (y % 16) >= 6 && (y % 16) <= 9 && (x % 16) >= 3 && (x % 16) <= 12;
                double acesso = DominioVisualUtil.hash01(x / 16, y / 16, 701 + variante * 31);
                boolean janelaAcesa = faixaJanela && acesso > 0.38;

                if (faixaLateral && variante != 2) {
                    return Color.rgb(26, 172, 224);
                }
                if (janelaAcesa) {
                    return acesso > 0.78 ? Color.rgb(115, 238, 255) : Color.rgb(42, 160, 230);
                }
                return Color.rgb(12 + variante * 2, 19 + variante * 2, 32 + variante * 3);
            });

            WritableImage emissiva = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                boolean faixaLateral = (x <= 2 || x >= w - 3) && variante != 2;
                boolean faixaJanela = (y % 16) >= 6 && (y % 16) <= 9 && (x % 16) >= 3 && (x % 16) <= 12;
                double acesso = DominioVisualUtil.hash01(x / 16, y / 16, 701 + variante * 31);
                boolean janelaAcesa = faixaJanela && acesso > 0.38;

                if (faixaLateral) {
                    return Color.rgb(22, 165, 220);
                }
                if (janelaAcesa) {
                    return acesso > 0.78 ? Color.rgb(95, 225, 255) : Color.rgb(28, 130, 210);
                }
                return Color.rgb(2, 4, 8);
            });

            PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                    difusa, Color.WHITE, Color.rgb(75, 135, 180), 26.0);
            mat.setSelfIlluminationMap(emissiva);
            lista[v] = mat;
        }
        return lista;
    }

    private void construirCercaEletrica() {
        List<ContextoDominio3D.SegmentoBorda> segmentos = ctx.segmentosBordaMesclados();
        if (segmentos.isEmpty()) {
            return;
        }

        // Coleta vértices de canto + postes intermediários ao longo de segmentos longos
        Map<String, ContextoDominio3D.Ponto2D> posicoesPostes = new LinkedHashMap<>();
        for (ContextoDominio3D.Ponto2D v : ctx.verticesBorda()) {
            registrarPoste(posicoesPostes, v.x(), v.z());
        }

        int indiceFaisca = 0;
        for (int sIdx = 0; sIdx < segmentos.size(); sIdx++) {
            ContextoDominio3D.SegmentoBorda seg = segmentos.get(sIdx);
            double comp = seg.comprimento();
            if (comp < 1e-4) {
                continue;
            }

            // Meio-fio metálico rente à borda da arena
            Box baseBorda = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1(), seg.z1(), seg.x2(), seg.z2(),
                    -0.03, 0.06, 0.09, materialMetalEscuro);
            grupoCerca.getChildren().add(baseBorda);

            // 3 fios horizontais energizados por segmento de borda
            for (double yFio : ALTURAS_FIOS) {
                Cylinder fio = DominioVisualUtil.criarSegmentoCilindrico(
                        seg.x1(), yFio, seg.z1(),
                        seg.x2(), yFio, seg.z2(),
                        0.022, 6, materialFioEletrico);
                grupoCerca.getChildren().add(fio);
            }

            // Postes intermediários a cada ~2.2 tiles para segmentos longos
            int divisoes = Math.max(1, (int) Math.round(comp / 2.2));
            for (int d = 1; d < divisoes; d++) {
                double t = d / (double) divisoes;
                double px = seg.x1() + (seg.x2() - seg.x1()) * t;
                double pz = seg.z1() + (seg.z2() - seg.z1()) * t;
                registrarPoste(posicoesPostes, px, pz);
            }

            // Arcos elétricos em zigue-zague distribuídos ao longo do segmento
            int qtdArcos = Math.max(2, (int) Math.round(comp * 0.9));
            double angY = Math.toDegrees(Math.atan2(-(seg.z2() - seg.z1()), seg.x2() - seg.x1()));
            double meioComp = Math.min(0.48, Math.max(0.24, comp / qtdArcos * 0.44));
            for (int a = 0; a < qtdArcos; a++) {
                double t = (a + 0.5) / qtdArcos;
                double ax = seg.x1() + (seg.x2() - seg.x1()) * t;
                double az = seg.z1() + (seg.z2() - seg.z1()) * t;
                double ay = ALTURAS_FIOS[(a + sIdx) % ALTURAS_FIOS.length];

                Group parZigzag = new Group();
                parZigzag.setTranslateX(ax);
                parZigzag.setTranslateY(ay);
                parZigzag.setTranslateZ(az);
                parZigzag.getTransforms().add(new Rotate(angY, Rotate.Y_AXIS));

                Box perna1 = new Box(meioComp, 0.028, 0.028);
                perna1.setTranslateX(-meioComp * 0.45);
                Rotate rotZ1 = new Rotate(22.0, Rotate.Z_AXIS);
                perna1.getTransforms().add(rotZ1);
                perna1.setMaterial(materialArcoEletrico);

                Box perna2 = new Box(meioComp, 0.028, 0.028);
                perna2.setTranslateX(meioComp * 0.45);
                Rotate rotZ2 = new Rotate(-22.0, Rotate.Z_AXIS);
                perna2.getTransforms().add(rotZ2);
                perna2.setMaterial(materialArcoEletrico);

                parZigzag.getChildren().addAll(perna1, perna2);
                grupoArcos.getChildren().add(parZigzag);
                arcos.add(new ArcoEletrico(parZigzag, rotZ1, rotZ2, ax, ay, az, seg.normalX(), seg.normalZ()));
            }

            // Faíscas elétricas saltando dos fios
            int qtdFaiscas = Math.max(2, (int) Math.ceil(comp * 0.65));
            for (int k = 0; k < qtdFaiscas; k++) {
                double t = DominioVisualUtil.hash01(sIdx, k, 809);
                double fx = seg.x1() + (seg.x2() - seg.x1()) * t;
                double fz = seg.z1() + (seg.z2() - seg.z1()) * t;
                double fy = ALTURAS_FIOS[k % ALTURAS_FIOS.length];

                Box faisca = new Box(0.055, 0.055, 0.055);
                faisca.setTranslateX(fx);
                faisca.setTranslateY(fy);
                faisca.setTranslateZ(fz);
                faisca.getTransforms().add(new Rotate(45.0, Rotate.Y_AXIS));
                faisca.setMaterial(materialFaisca);
                grupoFaiscas.getChildren().add(faisca);

                double angDisp = (DominioVisualUtil.hash01(indiceFaisca, 1, 821) - 0.5) * 1.4;
                double dirX = seg.normalX() * Math.cos(angDisp) - seg.normalZ() * Math.sin(angDisp);
                double dirZ = seg.normalX() * Math.sin(angDisp) + seg.normalZ() * Math.cos(angDisp);
                faiscas.add(new FaiscaEletrica(
                        faisca, fx, fy, fz, dirX, dirZ,
                        DominioVisualUtil.hash01(indiceFaisca, 2, 821),
                        1.4 + 1.6 * DominioVisualUtil.hash01(indiceFaisca, 3, 821)));
                indiceFaisca++;
            }
        }

        // Instancia os postes metálicos com isoladores e bobinas luminosas
        for (ContextoDominio3D.Ponto2D p : posicoesPostes.values()) {
            construirPosteEletrico(p.x(), p.z());
        }
    }

    private static void registrarPoste(Map<String, ContextoDominio3D.Ponto2D> mapa, double x, double z) {
        String chave = Math.round(x * 20) + ":" + Math.round(z * 20);
        mapa.putIfAbsent(chave, new ContextoDominio3D.Ponto2D(x, z));
    }

    private void construirPosteEletrico(double x, double z) {
        Box base = new Box(0.17, 0.12, 0.17);
        base.setTranslateX(x);
        base.setTranslateY(-0.06);
        base.setTranslateZ(z);
        base.setMaterial(materialMetalEscuro);

        Cylinder haste = new Cylinder(0.055, ALTURA_POSTE, 8);
        haste.setTranslateX(x);
        haste.setTranslateY(-ALTURA_POSTE * 0.5);
        haste.setTranslateZ(z);
        haste.setMaterial(materialMetalPoste);

        Sphere topo = new Sphere(0.088, 10);
        topo.setTranslateX(x);
        topo.setTranslateY(-ALTURA_POSTE - 0.05);
        topo.setTranslateZ(z);
        topo.setMaterial(materialNeonCiano);

        grupoCerca.getChildren().addAll(base, haste, topo);

        for (double yFio : ALTURAS_FIOS) {
            Cylinder isolador = new Cylinder(0.085, 0.045, 8);
            isolador.setTranslateX(x);
            isolador.setTranslateY(yFio);
            isolador.setTranslateZ(z);
            isolador.setMaterial(materialNeonAzul);
            grupoCerca.getChildren().add(isolador);
        }
    }

    private void construirCidadeTecnologica() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.0, ctx.raio());

        // Plataforma escura externa da cidade (y > 0 para nunca interferir nas tiles y = 0)
        Cylinder baseCidade = new Cylinder(raio + 9.2, 0.08, 48);
        baseCidade.setTranslateX(cx);
        baseCidade.setTranslateY(0.09);
        baseCidade.setTranslateZ(cz);
        baseCidade.setMaterial(materialMetalEscuro);
        grupoCidade.getChildren().add(baseCidade);

        // Faixas luminosas discretas tipo avenidas tech irradiando para fora da arena
        int avenidas = 8;
        for (int i = 0; i < avenidas; i++) {
            double ang = (2.0 * Math.PI * i) / avenidas;
            double x1 = cx + Math.cos(ang) * (raio + 0.8);
            double z1 = cz + Math.sin(ang) * (raio + 0.8);
            double x2 = cx + Math.cos(ang) * (raio + 8.5);
            double z2 = cz + Math.sin(ang) * (raio + 8.5);
            Box faixa = DominioVisualUtil.criarVigaHorizontal(
                    x1, z1, x2, z2, 0.04, 0.02, 0.07,
                    (i % 2 == 0) ? materialNeonCiano : materialNeonAzul);
            grupoCidade.getChildren().add(faixa);
        }

        // Anel interno de blocos tecnológicos simples + anel externo de torres prismáticas
        construirAnelPredios(cx, cz, raio + 2.55, 16, 1.4, 3.0, 911);
        construirAnelPredios(cx, cz, raio + 5.20, 20, 2.2, 4.9, 953);
    }

    private void construirAnelPredios(double cx, double cz, double raioAnel, int quantidade,
                                      double alturaMin, double alturaMax, int seed) {
        for (int i = 0; i < quantidade; i++) {
            double ang = (2.0 * Math.PI * i) / quantidade + (DominioVisualUtil.hash01(i, 1, seed) - 0.5) * 0.14;
            double r = raioAnel + (DominioVisualUtil.hash01(i, 2, seed) - 0.5) * 0.75;
            double bx = cx + Math.cos(ang) * r;
            double bz = cz + Math.sin(ang) * r;

            // Prédios do lado próximo à câmera padrão (-Z) ficam mais baixos para não obstruir a arena
            double fatorCamera = Math.sin(ang) < -0.35 ? 0.55 : 1.0;
            double largura = 0.85 + 0.85 * DominioVisualUtil.hash01(i, 3, seed);
            double prof = 0.85 + 0.85 * DominioVisualUtil.hash01(i, 4, seed);
            double altura = (alturaMin + (alturaMax - alturaMin) * DominioVisualUtil.hash01(i, 5, seed)) * fatorCamera;

            PhongMaterial matPredio = materiaisPredio[i % materiaisPredio.length];
            Box torre = new Box(largura, altura, prof);
            torre.setTranslateX(bx);
            torre.setTranslateY(-altura * 0.5 + 0.05);
            torre.setTranslateZ(bz);
            double rot = Math.toDegrees(-ang);
            torre.getTransforms().add(new Rotate(rot, Rotate.Y_AXIS));
            torre.setMaterial(matPredio);

            // Faixa luminosa horizontal no topo da torre
            Box aroTopo = new Box(largura + 0.06, 0.08, prof + 0.06);
            aroTopo.setTranslateX(bx);
            aroTopo.setTranslateY(-altura + 0.16);
            aroTopo.setTranslateZ(bz);
            aroTopo.getTransforms().add(new Rotate(rot, Rotate.Y_AXIS));
            aroTopo.setMaterial((i % 2 == 0) ? materialNeonCiano : materialNeonAzul);

            grupoCidade.getChildren().addAll(torre, aroTopo);

            // Antena simples com farol luminoso em metade das torres
            if (DominioVisualUtil.hash01(i, 6, seed) > 0.45) {
                double altAntena = 0.55 + 0.75 * DominioVisualUtil.hash01(i, 7, seed);
                Cylinder antena = new Cylinder(0.025, altAntena, 6);
                antena.setTranslateX(bx);
                antena.setTranslateY(-altura - altAntena * 0.5 + 0.05);
                antena.setTranslateZ(bz);
                antena.setMaterial(materialMetalPoste);

                Sphere farol = new Sphere(0.055, 8);
                farol.setTranslateX(bx);
                farol.setTranslateY(-altura - altAntena + 0.05);
                farol.setTranslateZ(bz);
                farol.setMaterial((i % 3 == 0) ? materialFaisca : materialNeonCiano);

                grupoCidade.getChildren().addAll(antena, farol);
                faroisAntena.add(farol);
            }
        }
    }

    private void construirIluminacaoTech() {
        PointLight luzEletrica = new PointLight(Color.rgb(75, 165, 215));
        luzEletrica.setTranslateX(ctx.centroX());
        luzEletrica.setTranslateY(-Math.max(4.5, ctx.raio() * 1.15));
        luzEletrica.setTranslateZ(ctx.centroZ() - ctx.raio() * 0.25);
        raiz.getChildren().add(luzEletrica);
    }

    private static final class ArcoEletrico {
        final Group no;
        final Rotate rotZ1;
        final Rotate rotZ2;
        final double baseX;
        final double baseY;
        final double baseZ;
        final double normalX;
        final double normalZ;

        ArcoEletrico(Group no, Rotate rotZ1, Rotate rotZ2, double baseX, double baseY, double baseZ,
                     double normalX, double normalZ) {
            this.no = no;
            this.rotZ1 = rotZ1;
            this.rotZ2 = rotZ2;
            this.baseX = baseX;
            this.baseY = baseY;
            this.baseZ = baseZ;
            this.normalX = normalX;
            this.normalZ = normalZ;
        }
    }

    private static final class FaiscaEletrica {
        final Box no;
        final double origemX;
        final double origemY;
        final double origemZ;
        final double dirX;
        final double dirZ;
        double progresso;
        final double velocidade;

        FaiscaEletrica(Box no, double origemX, double origemY, double origemZ,
                       double dirX, double dirZ, double progressoInicial, double velocidade) {
            this.no = no;
            this.origemX = origemX;
            this.origemY = origemY;
            this.origemZ = origemZ;
            this.dirX = dirX;
            this.dirZ = dirZ;
            this.progresso = progressoInicial;
            this.velocidade = velocidade;
        }
    }
}
