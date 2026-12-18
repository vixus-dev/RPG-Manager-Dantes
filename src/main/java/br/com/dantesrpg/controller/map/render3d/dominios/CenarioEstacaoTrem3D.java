package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;

import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 "Idle Death Gamble" ({@code dominio_lyria}).
 *
 * <p>Recria o interior claro e limpo de uma estação de trem: piso cerâmico branco/cinza-gelo
 * com grade de rejuntes bem legível e faixa amarela de segurança nas bordas da plataforma,
 * pilares metálicos brancos, vigas superiores leves com luminárias fluorescentes, plataforma
 * oposta, trilhos paralelos e um trem 3D estilizado com múltiplos vagões que cruza
 * periodicamente fora da arena.</p>
 */
public final class CenarioEstacaoTrem3D implements CenarioDominio3D {

    private static final Color COR_CEU_ESTACAO = Color.rgb(214, 224, 234);
    private static final double Y_LEITO_TRILHO = 0.96;
    private static final double Y_TOPO_TRILHO = 0.84;
    private static final double COMP_VAGAO = 4.35;
    private static final double ESPACO_VAGOES = 0.28;
    private static final int QUANTIDADE_VAGOES = 4;
    private static final double DURACAO_PASSAGEM = 6.2;
    private static final double DURACAO_ESPERA = 3.4;

    private final Group raiz = new Group();
    private final PhongMaterial materialPisoA;
    private final PhongMaterial materialPisoB;
    private final Group tremGrupo = new Group();

    private final double tremInicioX;
    private final double tremFimX;
    private double tempoTrem;

    public CenarioEstacaoTrem3D(ContextoDominio3D ctx) {
        Objects.requireNonNull(ctx, "ctx");

        this.materialPisoA = criarMaterialPisoEstacao(false);
        this.materialPisoB = criarMaterialPisoEstacao(true);

        double alcanceX = Math.max(24.0, ctx.largura() * 1.9 + 16.0);
        this.tremInicioX = ctx.centroX() - alcanceX;
        this.tremFimX = ctx.centroX() + alcanceX;
        // Começa com o trem já adentrando a visão principal para feedback imediato
        this.tempoTrem = DURACAO_PASSAGEM * 0.44;

        construirPlataformaEFaixaSeguranca(ctx);
        construirTrilhosEPlataformaOposta(ctx, alcanceX);
        construirEstruturaECoberturaEstacao(ctx);
        construirTremEstilizado(ctx);

        DominioVisualUtil.marcarDecorativo(raiz);
        atualizarPosicaoTrem();
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        return ((x + y) & 1) == 0 ? materialPisoA : materialPisoB;
    }

    @Override
    public boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(COR_CEU_ESTACAO);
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
        double cicloTotal = DURACAO_PASSAGEM + DURACAO_ESPERA;
        tempoTrem = (tempoTrem + passo) % cicloTotal;
        atualizarPosicaoTrem();
    }

    @Override
    public void descartar() {
        tremGrupo.getChildren().clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial criarMaterialPisoEstacao(boolean varianteCinzaGelo) {
        WritableImage textura = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double base = varianteCinzaGelo ? 0.78 : 0.85;
            double ruido = (DominioVisualUtil.hash01(x / 4, y / 4, varianteCinzaGelo ? 41 : 17) - 0.5) * 0.03;

            int distBorda = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
            double rejunte = 0.0;
            if (distBorda <= 3) {
                rejunte = -0.34;
            } else if (distBorda <= 5) {
                rejunte = -0.11;
            } else if (Math.abs(x - w / 2) <= 1 || Math.abs(y - h / 2) <= 1) {
                // Subdivisão discreta de ladrilho 2x2 dentro da tile
                rejunte = -0.10;
            }

            double r = DominioVisualUtil.clamp(base + ruido + rejunte, 0.36, 0.92);
            double g = DominioVisualUtil.clamp(base + 0.015 + ruido + rejunte, 0.39, 0.94);
            double b = DominioVisualUtil.clamp(base + 0.035 + ruido + rejunte, 0.44, 0.96);
            return Color.color(r, g, b);
        });

        // Sem selfIlluminationMap para evitar estourar o piso branco sob a iluminação padrão da cena
        return DominioVisualUtil.criarMaterialTextura(
                textura,
                Color.WHITE,
                Color.rgb(125, 134, 146),
                28.0
        );
    }

    private PhongMaterial criarMaterialFaixaAmarelaTatil() {
        WritableImage textura = DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            if (y <= 2 || y >= h - 3) {
                return Color.rgb(78, 84, 94);
            }
            int cx = (x % 16) - 8;
            int cy = (y % 16) - 8;
            boolean pino = (cx * cx + cy * cy) <= 14;
            if (pino) {
                return Color.rgb(245, 198, 28);
            }
            return Color.rgb(212, 160, 14);
        });
        return DominioVisualUtil.criarMaterialTextura(
                textura, Color.WHITE, Color.rgb(190, 172, 95), 20.0);
    }

    private void construirPlataformaEFaixaSeguranca(ContextoDominio3D ctx) {
        PhongMaterial matConcretoClaro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(192, 199, 210), Color.rgb(220, 226, 234), 18.0);
        PhongMaterial matParedePlataforma = DominioVisualUtil.criarMaterialCor(
                Color.rgb(142, 150, 162), Color.rgb(175, 182, 194), 14.0);
        PhongMaterial matFaixaAmarela = criarMaterialFaixaAmarelaTatil();

        // Corpo sólido da plataforma da arena até o nível dos trilhos
        boolean retangular = ctx.celulas().size() == (long) Math.round(ctx.largura()) * Math.round(ctx.profundidade());
        if (retangular || ctx.celulas().isEmpty()) {
            Box corpoPlataforma = new Box(
                    Math.max(0.5, ctx.largura() - 0.04),
                    Y_LEITO_TRILHO,
                    Math.max(0.5, ctx.profundidade() - 0.04)
            );
            corpoPlataforma.setMaterial(matParedePlataforma);
            corpoPlataforma.setTranslateX(ctx.minX() + ctx.largura() * 0.5);
            corpoPlataforma.setTranslateY(Y_LEITO_TRILHO * 0.5 + 0.02);
            corpoPlataforma.setTranslateZ(ctx.minY() + ctx.profundidade() * 0.5);
            raiz.getChildren().add(corpoPlataforma);
        } else {
            for (CoordenadaMapa c : ctx.celulas()) {
                Box blocoCelula = new Box(1.0, Y_LEITO_TRILHO, 1.0);
                blocoCelula.setMaterial(matParedePlataforma);
                blocoCelula.setTranslateX(c.x() + 0.5);
                blocoCelula.setTranslateY(Y_LEITO_TRILHO * 0.5 + 0.02);
                blocoCelula.setTranslateZ(c.y() + 0.5);
                raiz.getChildren().add(blocoCelula);
            }
        }

        // Borda de acabamento clara + faixa amarela tátil acompanhando cada segmento do perímetro
        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double offForaX = seg.normalX() * 0.07;
            double offForaZ = seg.normalZ() * 0.07;
            Box meioFio = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + offForaX, seg.z1() + offForaZ,
                    seg.x2() + offForaX, seg.z2() + offForaZ,
                    0.03, 0.08, 0.14, matConcretoClaro
            );

            double offDentroX = -seg.normalX() * 0.16;
            double offDentroZ = -seg.normalZ() * 0.16;
            Box faixaAmarela = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + offDentroX, seg.z1() + offDentroZ,
                    seg.x2() + offDentroX, seg.z2() + offDentroZ,
                    -0.012, 0.018, 0.22, matFaixaAmarela
            );

            double offMuroX = seg.normalX() * 0.05;
            double offMuroZ = seg.normalZ() * 0.05;
            Box muroLateral = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + offMuroX, seg.z1() + offMuroZ,
                    seg.x2() + offMuroX, seg.z2() + offMuroZ,
                    Y_LEITO_TRILHO * 0.5 + 0.04, Y_LEITO_TRILHO - 0.02, 0.08, matParedePlataforma
            );

            raiz.getChildren().addAll(meioFio, faixaAmarela, muroLateral);
        }
    }

    private void construirTrilhosEPlataformaOposta(ContextoDominio3D ctx, double alcanceX) {
        double cx = ctx.centroX();
        double minZ = ctx.minY();
        double maxZ = ctx.maxY() + 1.0;

        // Via principal atrás da plataforma (+Z, destaque na câmera padrão) e via secundária na frente (-Z)
        double zTrilhoPrincipal = maxZ + 2.15;
        double zTrilhoSecundario = minZ - 2.15;
        double comprimentoVia = alcanceX * 2.1;

        PhongMaterial matLeito = DominioVisualUtil.criarMaterialCor(
                Color.rgb(122, 130, 142), Color.rgb(148, 156, 168), 10.0);
        PhongMaterial matBrita = DominioVisualUtil.criarMaterialCor(
                Color.rgb(92, 99, 110), Color.rgb(120, 126, 138), 8.0);
        PhongMaterial matDormente = DominioVisualUtil.criarMaterialCor(
                Color.rgb(70, 76, 86), Color.rgb(102, 108, 118), 12.0);
        PhongMaterial matTrilhoAco = DominioVisualUtil.criarMaterialCor(
                Color.rgb(176, 186, 198), Color.rgb(245, 250, 255), 54.0);

        // Piso rebaixado amplo da estação sob todas as vias
        Box baseEstacao = new Box(comprimentoVia + 12.0, 0.14, ctx.profundidade() + 26.0);
        baseEstacao.setMaterial(matLeito);
        baseEstacao.setTranslateX(cx);
        baseEstacao.setTranslateY(Y_LEITO_TRILHO + 0.07);
        baseEstacao.setTranslateZ(ctx.centroZ() + 2.5);
        raiz.getChildren().add(baseEstacao);

        for (double zCentroVia : new double[]{zTrilhoPrincipal, zTrilhoSecundario}) {
            Box faixaBrita = new Box(comprimentoVia, 0.08, 2.55);
            faixaBrita.setMaterial(matBrita);
            faixaBrita.setTranslateX(cx);
            faixaBrita.setTranslateY(Y_LEITO_TRILHO - 0.02);
            faixaBrita.setTranslateZ(zCentroVia);
            raiz.getChildren().add(faixaBrita);

            // Trilhos paralelos de aço polido
            for (double deslocTrilho : new double[]{-0.58, 0.58}) {
                Box trilho = new Box(comprimentoVia, 0.08, 0.09);
                trilho.setMaterial(matTrilhoAco);
                trilho.setTranslateX(cx);
                trilho.setTranslateY(Y_TOPO_TRILHO);
                trilho.setTranslateZ(zCentroVia + deslocTrilho);
                raiz.getChildren().add(trilho);
            }

            // Dormentes de concreto espaçados ao longo da via
            double passoDormente = 0.85;
            for (double x = cx - alcanceX * 0.92; x <= cx + alcanceX * 0.92; x += passoDormente) {
                Box dormente = new Box(0.22, 0.07, 1.72);
                dormente.setMaterial(matDormente);
                dormente.setTranslateX(x);
                dormente.setTranslateY(Y_LEITO_TRILHO - 0.06);
                dormente.setTranslateZ(zCentroVia);
                raiz.getChildren().add(dormente);
            }
        }

        // Plataforma oposta clara atrás do trilho principal (+Z)
        double zInicioOposta = maxZ + 4.35;
        double profOposta = 4.6;
        double zCentroOposta = zInicioOposta + profOposta * 0.5;

        PhongMaterial matPlataformaOposta = DominioVisualUtil.criarMaterialCor(
                Color.rgb(208, 216, 226), Color.rgb(235, 240, 246), 20.0);
        PhongMaterial matFaixaAmarela = criarMaterialFaixaAmarelaTatil();

        Box plataformaOposta = new Box(comprimentoVia * 0.86, Y_LEITO_TRILHO + 0.02, profOposta);
        plataformaOposta.setMaterial(matPlataformaOposta);
        plataformaOposta.setTranslateX(cx);
        plataformaOposta.setTranslateY(Y_LEITO_TRILHO * 0.5);
        plataformaOposta.setTranslateZ(zCentroOposta);

        Box faixaOposta = new Box(comprimentoVia * 0.86, 0.02, 0.24);
        faixaOposta.setMaterial(matFaixaAmarela);
        faixaOposta.setTranslateX(cx);
        faixaOposta.setTranslateY(-0.015);
        faixaOposta.setTranslateZ(zInicioOposta + 0.24);

        // Parede branca-gelo de fundo da estação com listra verde-esmeralda institucional
        PhongMaterial matParedeFundo = DominioVisualUtil.criarMaterialCor(
                Color.rgb(202, 211, 222), Color.rgb(225, 232, 240), 14.0);
        PhongMaterial matListraEstacao = DominioVisualUtil.criarMaterialCor(
                Color.rgb(20, 146, 94), Color.rgb(110, 210, 165), 24.0);

        double zParedeFundo = zInicioOposta + profOposta - 0.18;
        Box paredeFundo = new Box(comprimentoVia * 0.86, 5.2, 0.28);
        paredeFundo.setMaterial(matParedeFundo);
        paredeFundo.setTranslateX(cx);
        paredeFundo.setTranslateY(-2.60);
        paredeFundo.setTranslateZ(zParedeFundo);

        Box listraParede = new Box(comprimentoVia * 0.86, 0.30, 0.31);
        listraParede.setMaterial(matListraEstacao);
        listraParede.setTranslateX(cx);
        listraParede.setTranslateY(-1.60);
        listraParede.setTranslateZ(zParedeFundo - 0.02);

        raiz.getChildren().addAll(plataformaOposta, faixaOposta, paredeFundo, listraParede);
    }

    private void construirEstruturaECoberturaEstacao(ContextoDominio3D ctx) {
        double cx = ctx.centroX();
        double minX = ctx.minX();
        double maxX = ctx.maxX() + 1.0;
        double minZ = ctx.minY();
        double maxZ = ctx.maxY() + 1.0;
        double zPlataformaOposta = maxZ + 6.4;
        double alturaViga = -5.55;

        PhongMaterial matPilarBranco = DominioVisualUtil.criarMaterialCor(
                Color.rgb(218, 224, 234), Color.rgb(245, 248, 252), 26.0);
        PhongMaterial matMetalPrata = DominioVisualUtil.criarMaterialCor(
                Color.rgb(140, 150, 164), Color.rgb(210, 220, 232), 36.0);
        PhongMaterial matFluorescente = DominioVisualUtil.criarMaterialEmissivo(
                Color.WHITE, Color.rgb(230, 242, 255));
        PhongMaterial matPlacaVerde = DominioVisualUtil.criarMaterialCor(
                Color.rgb(18, 138, 86), Color.rgb(110, 210, 165), 24.0);
        PhongMaterial matPlacaBranca = DominioVisualUtil.criarMaterialCor(
                Color.rgb(232, 238, 246), Color.rgb(255, 255, 255), 22.0);
        PhongMaterial matMolduraPlaca = DominioVisualUtil.criarMaterialCor(
                Color.rgb(72, 82, 96), Color.rgb(130, 142, 158), 22.0);

        // Pilares metálicos brancos ladeando a plataforma (fora das tiles jogáveis)
        double[] posicoesX = {
                minX - 0.52,
                maxX + 0.52
        };
        double[] posicoesZ = {
                minZ + 0.35,
                maxZ - 0.35
        };

        for (double px : posicoesX) {
            for (double pz : posicoesZ) {
                adicionarPilarEstacao(px, pz, Math.abs(alturaViga), matPilarBranco, matMetalPrata);
            }
            Box vigaLateral = DominioVisualUtil.criarVigaHorizontal(
                    px, minZ - 1.2, px, zPlataformaOposta + 1.8,
                    alturaViga, 0.22, 0.22, matPilarBranco
            );
            raiz.getChildren().add(vigaLateral);
        }

        // Pilares adicionais na plataforma oposta
        double larguraTotalEstrutura = Math.max(ctx.largura() + 10.0, 22.0);
        int pilaresOpostos = 5;
        for (int i = 0; i < pilaresOpostos; i++) {
            double t = pilaresOpostos == 1 ? 0.5 : i / (double) (pilaresOpostos - 1);
            double px = (cx - larguraTotalEstrutura * 0.5) + larguraTotalEstrutura * t;
            adicionarPilarEstacao(px, zPlataformaOposta, Math.abs(alturaViga), matPilarBranco, matMetalPrata);
        }

        // Cobertura branca sobre a plataforma oposta (sem obstruir a câmera sobre a arena)
        Box marquiseOposta = new Box(larguraTotalEstrutura + 4.0, 0.16, 4.6);
        marquiseOposta.setMaterial(matPilarBranco);
        marquiseOposta.setTranslateX(cx);
        marquiseOposta.setTranslateY(alturaViga - 0.14);
        marquiseOposta.setTranslateZ(zPlataformaOposta + 0.25);
        raiz.getChildren().add(marquiseOposta);

        // Vigas superiores leves com luminárias fluorescentes brancas sobre a via principal e plataforma oposta
        double[] linhasVigasZ = {
                maxZ + 0.45,
                maxZ + 2.25,
                zPlataformaOposta - 1.1
        };
        for (double vz : linhasVigasZ) {
            Box viga = new Box(larguraTotalEstrutura + 3.0, 0.18, 0.20);
            viga.setMaterial(matPilarBranco);
            viga.setTranslateX(cx);
            viga.setTranslateY(alturaViga);
            viga.setTranslateZ(vz);
            raiz.getChildren().add(viga);

            for (int l = -2; l <= 2; l++) {
                double lx = cx + l * (larguraTotalEstrutura * 0.20);
                Box calha = new Box(2.4, 0.07, 0.18);
                calha.setMaterial(matMetalPrata);
                calha.setTranslateX(lx);
                calha.setTranslateY(alturaViga + 0.12);
                calha.setTranslateZ(vz);

                Box tuboLuz = new Box(2.22, 0.055, 0.12);
                tuboLuz.setMaterial(matFluorescente);
                tuboLuz.setTranslateX(lx);
                tuboLuz.setTranslateY(alturaViga + 0.165);
                tuboLuz.setTranslateZ(vz);

                raiz.getChildren().addAll(calha, tuboLuz);
            }
        }

        // Placas de estação suspensas na plataforma oposta
        for (double offsetX : new double[]{-4.2, 0.0, 4.2}) {
            double sx = cx + offsetX;
            double sz = maxZ + 4.75;
            Cylinder hasteEsq = DominioVisualUtil.criarSegmentoCilindrico(
                    sx - 0.75, alturaViga, sz, sx - 0.75, -3.55, sz, 0.028, 8, matMetalPrata);
            Cylinder hasteDir = DominioVisualUtil.criarSegmentoCilindrico(
                    sx + 0.75, alturaViga, sz, sx + 0.75, -3.55, sz, 0.028, 8, matMetalPrata);

            Box moldura = new Box(2.22, 0.72, 0.10);
            moldura.setMaterial(matMolduraPlaca);
            moldura.setTranslateX(sx);
            moldura.setTranslateY(-3.24);
            moldura.setTranslateZ(sz);

            Box placaBase = new Box(2.08, 0.60, 0.13);
            placaBase.setMaterial(matPlacaBranca);
            placaBase.setTranslateX(sx);
            placaBase.setTranslateY(-3.24);
            placaBase.setTranslateZ(sz);

            Box faixaPlaca = new Box(2.10, 0.18, 0.15);
            faixaPlaca.setMaterial(matPlacaVerde);
            faixaPlaca.setTranslateX(sx);
            faixaPlaca.setTranslateY(-3.45);
            faixaPlaca.setTranslateZ(sz);

            raiz.getChildren().addAll(hasteEsq, hasteDir, moldura, placaBase, faixaPlaca);
        }
    }

    private void adicionarPilarEstacao(double x, double z, double altura,
                                       PhongMaterial matBranco, PhongMaterial matPrata) {
        Box base = new Box(0.44, 0.36, 0.44);
        base.setMaterial(matPrata);
        base.setTranslateX(x);
        base.setTranslateY(-0.16);
        base.setTranslateZ(z);

        Cylinder coluna = new Cylinder(0.145, altura, 14);
        coluna.setMaterial(matBranco);
        coluna.setTranslateX(x);
        coluna.setTranslateY(-altura * 0.5);
        coluna.setTranslateZ(z);

        Box capitel = new Box(0.46, 0.20, 0.46);
        capitel.setMaterial(matPrata);
        capitel.setTranslateX(x);
        capitel.setTranslateY(-altura + 0.08);
        capitel.setTranslateZ(z);

        raiz.getChildren().addAll(base, coluna, capitel);
    }

    private void construirTremEstilizado(ContextoDominio3D ctx) {
        double zTrilhoPrincipal = (ctx.maxY() + 1.0) + 2.15;

        PhongMaterial matCarroceria = DominioVisualUtil.criarMaterialCor(
                Color.rgb(206, 214, 224), Color.rgb(245, 250, 255), 38.0);
        PhongMaterial matTeto = DominioVisualUtil.criarMaterialCor(
                Color.rgb(92, 102, 118), Color.rgb(155, 168, 186), 24.0);
        PhongMaterial matChassi = DominioVisualUtil.criarMaterialCor(
                Color.rgb(42, 48, 58), Color.rgb(95, 104, 118), 20.0);
        PhongMaterial matFaixaJanelas = DominioVisualUtil.criarMaterialCor(
                Color.rgb(34, 46, 66), Color.rgb(110, 138, 175), 42.0);
        PhongMaterial matFaixaVerde = DominioVisualUtil.criarMaterialCor(
                Color.rgb(14, 148, 88), Color.rgb(110, 225, 170), 30.0);
        PhongMaterial matFaixaDourada = DominioVisualUtil.criarMaterialCor(
                Color.rgb(228, 172, 28), Color.rgb(255, 232, 140), 34.0);
        PhongMaterial matJanelaIluminada = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(255, 234, 170), Color.rgb(175, 148, 82));
        PhongMaterial matCabineVidro = DominioVisualUtil.criarMaterialCor(
                Color.rgb(24, 38, 58), Color.rgb(150, 190, 230), 56.0);
        PhongMaterial matFarol = DominioVisualUtil.criarMaterialEmissivo(
                Color.WHITE, Color.rgb(255, 248, 218));
        PhongMaterial matLanterna = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(245, 42, 50), Color.rgb(225, 28, 38));
        PhongMaterial matSanfona = DominioVisualUtil.criarMaterialCor(
                Color.rgb(52, 58, 68), Color.rgb(92, 98, 110), 12.0);

        double comprimentoTotal = QUANTIDADE_VAGOES * COMP_VAGAO + (QUANTIDADE_VAGOES - 1) * ESPACO_VAGOES;
        double inicioLocalX = -comprimentoTotal * 0.5 + COMP_VAGAO * 0.5;

        double alturaCorpo = 1.68;
        double larguraCorpo = 1.62;
        double yCentroCorpo = Y_TOPO_TRILHO - 0.34 - alturaCorpo * 0.5;

        for (int v = 0; v < QUANTIDADE_VAGOES; v++) {
            double vx = inicioLocalX + v * (COMP_VAGAO + ESPACO_VAGOES);
            Group vagao = new Group();
            vagao.setTranslateX(vx);

            // Corpo principal prata-branco do vagão
            Box corpo = new Box(COMP_VAGAO, alturaCorpo, larguraCorpo);
            corpo.setMaterial(matCarroceria);
            corpo.setTranslateY(yCentroCorpo);

            // Teto grafite-azulado + módulos de ar-condicionado para silhueta nítida
            Box teto = new Box(COMP_VAGAO - 0.06, 0.16, larguraCorpo - 0.12);
            teto.setMaterial(matTeto);
            teto.setTranslateY(yCentroCorpo - alturaCorpo * 0.5 - 0.06);

            Box unidadeAr = new Box(1.45, 0.15, 0.92);
            unidadeAr.setMaterial(matChassi);
            unidadeAr.setTranslateY(yCentroCorpo - alturaCorpo * 0.5 - 0.18);

            // Chassi inferior e truques/rodas apoiados nos trilhos
            Box chassi = new Box(COMP_VAGAO - 0.14, 0.28, larguraCorpo - 0.22);
            chassi.setMaterial(matChassi);
            chassi.setTranslateY(Y_TOPO_TRILHO - 0.20);

            for (double rx : new double[]{-COMP_VAGAO * 0.32, COMP_VAGAO * 0.32}) {
                Box truque = new Box(0.92, 0.22, 1.34);
                truque.setMaterial(matChassi);
                truque.setTranslateX(rx);
                truque.setTranslateY(Y_TOPO_TRILHO - 0.12);
                vagao.getChildren().add(truque);
            }

            // Faixa contínua grafite-azul-escuro emoldurando as janelas para alto contraste
            Box bandaJanelas = new Box(COMP_VAGAO - 0.04, 0.68, larguraCorpo + 0.025);
            bandaJanelas.setMaterial(matFaixaJanelas);
            bandaJanelas.setTranslateY(yCentroCorpo - 0.22);

            // Faixas coloridas expressas nas laterais
            Box faixaPrincipal = new Box(COMP_VAGAO + 0.02, 0.28, larguraCorpo + 0.03);
            faixaPrincipal.setMaterial(matFaixaVerde);
            faixaPrincipal.setTranslateY(yCentroCorpo + 0.32);

            Box faixaDourada = new Box(COMP_VAGAO + 0.02, 0.085, larguraCorpo + 0.035);
            faixaDourada.setMaterial(matFaixaDourada);
            faixaDourada.setTranslateY(yCentroCorpo + 0.14);

            // Janelas iluminadas quentes recortadas sobre a faixa escura
            for (int j = 0; j < 4; j++) {
                double jx = -1.42 + j * 0.95;
                Box janela = new Box(0.68, 0.48, larguraCorpo + 0.05);
                janela.setMaterial(matJanelaIluminada);
                janela.setTranslateX(jx);
                janela.setTranslateY(yCentroCorpo - 0.22);
                vagao.getChildren().add(janela);
            }

            // Frente aerodinâmica com para-brisa azul-escuro e faróis no vagão dianteiro (+X)
            if (v == QUANTIDADE_VAGOES - 1) {
                Box nariz = new Box(0.44, alturaCorpo - 0.16, larguraCorpo - 0.10);
                nariz.setMaterial(matCarroceria);
                nariz.setTranslateX(COMP_VAGAO * 0.5 + 0.16);
                nariz.setTranslateY(yCentroCorpo + 0.04);

                Box parabrisa = new Box(0.14, 0.66, larguraCorpo - 0.22);
                parabrisa.setMaterial(matCabineVidro);
                parabrisa.setTranslateX(COMP_VAGAO * 0.5 + 0.35);
                parabrisa.setTranslateY(yCentroCorpo - 0.20);

                for (double fz : new double[]{-0.46, 0.46}) {
                    Sphere farol = new Sphere(0.115, 10);
                    farol.setMaterial(matFarol);
                    farol.setTranslateX(COMP_VAGAO * 0.5 + 0.37);
                    farol.setTranslateY(yCentroCorpo + 0.34);
                    farol.setTranslateZ(fz);
                    vagao.getChildren().add(farol);
                }
                vagao.getChildren().addAll(nariz, parabrisa);
            }

            // Lanternas vermelhas no vagão traseiro (-X)
            if (v == 0) {
                Box vidroTraseiro = new Box(0.08, 0.60, larguraCorpo - 0.24);
                vidroTraseiro.setMaterial(matCabineVidro);
                vidroTraseiro.setTranslateX(-COMP_VAGAO * 0.5 - 0.02);
                vidroTraseiro.setTranslateY(yCentroCorpo - 0.20);
                vagao.getChildren().add(vidroTraseiro);

                for (double lz : new double[]{-0.46, 0.46}) {
                    Sphere lanterna = new Sphere(0.10, 10);
                    lanterna.setMaterial(matLanterna);
                    lanterna.setTranslateX(-COMP_VAGAO * 0.5 - 0.03);
                    lanterna.setTranslateY(yCentroCorpo + 0.34);
                    lanterna.setTranslateZ(lz);
                    vagao.getChildren().add(lanterna);
                }
            }

            // Sanfona de acoplamento entre vagões adjacentes
            if (v < QUANTIDADE_VAGOES - 1) {
                Box sanfona = new Box(ESPACO_VAGOES + 0.08, alturaCorpo - 0.22, larguraCorpo - 0.28);
                sanfona.setMaterial(matSanfona);
                sanfona.setTranslateX(COMP_VAGAO * 0.5 + ESPACO_VAGOES * 0.5);
                sanfona.setTranslateY(yCentroCorpo + 0.05);
                vagao.getChildren().add(sanfona);
            }

            vagao.getChildren().addAll(corpo, teto, unidadeAr, chassi, bandaJanelas, faixaPrincipal, faixaDourada);
            tremGrupo.getChildren().add(vagao);
        }

        tremGrupo.setTranslateZ(zTrilhoPrincipal);
        raiz.getChildren().add(tremGrupo);
    }

    private void atualizarPosicaoTrem() {
        if (tempoTrem <= DURACAO_PASSAGEM) {
            double u = tempoTrem / DURACAO_PASSAGEM;
            double x = tremInicioX + (tremFimX - tremInicioX) * u;
            tremGrupo.setVisible(true);
            tremGrupo.setTranslateX(x);
        } else {
            if (tremGrupo.isVisible()) {
                tremGrupo.setVisible(false);
            }
        }
    }
}
