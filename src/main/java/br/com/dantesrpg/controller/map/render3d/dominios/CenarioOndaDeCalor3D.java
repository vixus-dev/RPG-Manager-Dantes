package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PointLight;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 2 Irrestrito {@code Onda de Calor} ({@code heatWave_*} / {@code zona-heatwave}).
 *
 * <p>Elementos visuais:
 * <ul>
 *   <li>Sol 3D radiante suspenso bem alto no céu sobre o centro do domínio ({@code y} entre {@code -10.5} e {@code -12.2}),
 *       com núcleo incandescente, coroa translúcida, anéis orbitais, raios solares e {@link PointLight} quente sutil.</li>
 *   <li>Ondas de calor translúcidas expandindo e descendo do sol em direção ao chão, desaparecendo e reiniciando
 *       estritamente antes de cruzar {@code y = 0}.</li>
 *   <li>Pool de partículas incandescentes caindo do sol rumo ao chão, que somem e reiniciam no alto ao se aproximar
 *       do solo ({@code y < -0.05}, nunca atravessando abaixo de {@code y = 0}).</li>
 *   <li>Céu mais claro e ensolarado enquanto o domínio estiver ativo, preservando {@code /effects/sun.png} no solo.</li>
 * </ul>
 */
public final class CenarioOndaDeCalor3D implements CenarioDominio3D {

    private static final String CAMINHO_TEXTURA_SOL = "/effects/sun.png";
    private static final Color COR_CEU_EXTERNO = Color.web("#9ec9eb");
    private static final Color COR_CEU_INTERNO = Color.web("#b8daf2");

    private static final double LIMITE_CHAO_ONDA = -0.10;
    private static final double LIMITE_CHAO_PARTICULA_MARGEM = -0.06;
    private static final double MARGEM_SEGURA_SOLO = -0.05;
    private static final int TOTAL_ONDAS = 7;
    private static final int TOTAL_PARTICULAS = 64;

    private final ContextoDominio3D ctx;
    private final Group raiz = new Group();
    private final double centroX;
    private final double centroZ;
    private final double solY;
    private final double raioDistribuicao;
    private final double raioOndaMax;

    private final PhongMaterial materialChaoCentro;
    private final PhongMaterial materialChaoBorda;

    private final Sphere nucleoSol;
    private final Sphere coroaInterna;
    private final Sphere coroaExterna;
    private final Group anelOrbitalA = new Group();
    private final Group anelOrbitalB = new Group();
    private final Group grupoRaios = new Group();

    private final Rotate rotNucleoY = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotAnelA = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotAnelB = new Rotate(0, Rotate.Y_AXIS);
    private final Rotate rotRaios = new Rotate(0, Rotate.Y_AXIS);

    private final List<OndaCalor> ondas = new ArrayList<>(TOTAL_ONDAS);
    private final List<ParticulaSolar> particulas = new ArrayList<>(TOTAL_PARTICULAS);

    private double tempoAcumulado;
    private boolean descartado;

    public CenarioOndaDeCalor3D(ContextoDominio3D ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");
        this.centroX = ctx.centroX();
        this.centroZ = ctx.centroZ();
        this.solY = -DominioVisualUtil.clamp(10.2 + ctx.raio() * 0.16, 10.5, 12.2);
        this.raioDistribuicao = DominioVisualUtil.clamp(ctx.raio() * 0.85, 3.5, 11.5);
        this.raioOndaMax = DominioVisualUtil.clamp(ctx.raio() * 0.92, 4.2, 10.2);

        Image texturaSol = carregarOuGerarTexturaChao();
        this.materialChaoCentro = criarMaterialChao(texturaSol, Color.web("#ffe6a8"), Color.rgb(88, 46, 10),
                Color.web("#ffd878"));
        this.materialChaoBorda = criarMaterialChao(texturaSol, Color.web("#eba968"), Color.rgb(48, 24, 6),
                Color.web("#ffae42"));

        PhongMaterial matNucleo = criarMaterialNucleoSolar();
        // Coroas sem selfIlluminationMap para preservar transparência real no JavaFX 3D
        PhongMaterial matCoroaInterna = DominioVisualUtil.criarMaterialCor(
                Color.rgb(255, 206, 76, 0.30), Color.web("#ffe58f"), 8.0);
        PhongMaterial matCoroaExterna = DominioVisualUtil.criarMaterialCor(
                Color.rgb(255, 148, 36, 0.14), Color.web("#ffb347"), 10.0);
        PhongMaterial matAnelSol = DominioVisualUtil.criarMaterialEmissivo(
                Color.web("#ffd257"), Color.web("#ffae24"));
        PhongMaterial matRaioSol = DominioVisualUtil.criarMaterialEmissivo(
                Color.web("#ffe48a"), Color.web("#ffc43d"));
        PhongMaterial matOndaPrincipal = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(255, 168, 46, 0.42), Color.web("#ff981a"));
        PhongMaterial matOndaSecundaria = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(255, 224, 104, 0.30), Color.web("#ffca3a"));
        PhongMaterial matBordaSolar = DominioVisualUtil.criarMaterialEmissivo(
                Color.web("#ff9e2c"), Color.rgb(180, 82, 14));

        PhongMaterial[] matsParticulas = new PhongMaterial[] {
                DominioVisualUtil.criarMaterialEmissivo(Color.web("#fff6c8"), Color.web("#ffe57f")),
                DominioVisualUtil.criarMaterialEmissivo(Color.web("#ffc63d"), Color.web("#ffa814")),
                DominioVisualUtil.criarMaterialEmissivo(Color.web("#ff7b1c"), Color.web("#ff5500"))
        };

        this.nucleoSol = new Sphere(2.05, 28);
        this.nucleoSol.setMaterial(matNucleo);
        this.nucleoSol.getTransforms().add(rotNucleoY);

        this.coroaInterna = new Sphere(2.55, 22);
        this.coroaInterna.setMaterial(matCoroaInterna);
        this.coroaInterna.setCullFace(CullFace.NONE);

        this.coroaExterna = new Sphere(3.22, 20);
        this.coroaExterna.setMaterial(matCoroaExterna);
        this.coroaExterna.setCullFace(CullFace.NONE);

        construirSol(matAnelSol, matRaioSol);
        construirOndasCalor(matOndaPrincipal, matOndaSecundaria);
        construirParticulas(matsParticulas);
        construirBordaSolar(matBordaSolar);

        PointLight luzSolar = new PointLight(Color.rgb(255, 214, 142));
        luzSolar.setTranslateX(centroX);
        luzSolar.setTranslateY(solY + 2.8);
        luzSolar.setTranslateZ(centroZ);
        raiz.getChildren().add(luzSolar);

        DominioVisualUtil.marcarDecorativo(raiz);
    }

    private void construirSol(PhongMaterial matAnel, PhongMaterial matRaio) {
        Group grupoSol = new Group();
        grupoSol.setTranslateX(centroX);
        grupoSol.setTranslateY(solY);
        grupoSol.setTranslateZ(centroZ);

        construirAnelPoligonal(anelOrbitalA, 3.55, 0.09, 20, matAnel);
        anelOrbitalA.getTransforms().addAll(
                new Rotate(22.0, Rotate.X_AXIS),
                new Rotate(14.0, Rotate.Z_AXIS),
                rotAnelA);

        construirAnelPoligonal(anelOrbitalB, 4.25, 0.07, 22, matAnel);
        anelOrbitalB.getTransforms().addAll(
                new Rotate(-28.0, Rotate.X_AXIS),
                new Rotate(-18.0, Rotate.Z_AXIS),
                rotAnelB);

        int totalRaios = 12;
        for (int i = 0; i < totalRaios; i++) {
            double angulo = (Math.PI * 2.0 * i) / totalRaios;
            double inclinacao = (i % 3 == 0) ? 0.32 : (i % 3 == 1 ? -0.26 : 0.04);
            double rIni = 2.25;
            double rFim = (i % 2 == 0) ? 3.95 : 3.45;
            double cosInc = Math.cos(inclinacao);
            double sinInc = Math.sin(inclinacao);
            double x1 = Math.cos(angulo) * cosInc * rIni;
            double y1 = sinInc * rIni;
            double z1 = Math.sin(angulo) * cosInc * rIni;
            double x2 = Math.cos(angulo) * cosInc * rFim;
            double y2 = sinInc * rFim;
            double z2 = Math.sin(angulo) * cosInc * rFim;
            Cylinder raio = DominioVisualUtil.criarSegmentoCilindrico(
                    x1, y1, z1, x2, y2, z2, 0.085, 6, matRaio);
            grupoRaios.getChildren().add(raio);
        }
        grupoRaios.getTransforms().add(rotRaios);

        grupoSol.getChildren().addAll(nucleoSol, coroaInterna, coroaExterna, anelOrbitalA, anelOrbitalB, grupoRaios);
        raiz.getChildren().add(grupoSol);
    }

    private void construirOndasCalor(PhongMaterial matPrincipal, PhongMaterial matSecundaria) {
        Group grupoOndas = new Group();
        double yInicio = solY + 2.2;
        for (int i = 0; i < TOTAL_ONDAS; i++) {
            Group grupo = new Group();
            construirAnelPoligonal(grupo, 1.0, 0.036, 20, matPrincipal);
            construirAnelPoligonal(grupo, 0.84, 0.022, 16, matSecundaria);
            double faseInicial = (i + 0.35) / TOTAL_ONDAS;
            double velocidade = 0.24 + DominioVisualUtil.hash01(i, 11, 7) * 0.08;
            OndaCalor onda = new OndaCalor(grupo, yInicio, faseInicial, velocidade);
            aplicarEstadoOnda(onda);
            ondas.add(onda);
            grupoOndas.getChildren().add(grupo);
        }
        raiz.getChildren().add(grupoOndas);
    }

    private void construirParticulas(PhongMaterial[] materiais) {
        Group grupoParticulas = new Group();
        for (int i = 0; i < TOTAL_PARTICULAS; i++) {
            boolean ehFaisca = (i % 3 == 0);
            double meiaAltura;
            Node no;
            PhongMaterial mat = materiais[i % materiais.length];
            if (ehFaisca) {
                double altura = 0.20 + DominioVisualUtil.hash01(i, 5, 19) * 0.12;
                meiaAltura = altura * 0.5;
                Cylinder faisca = new Cylinder(0.036, altura, 6);
                faisca.setMaterial(mat);
                no = faisca;
            } else {
                double raio = 0.075 + DominioVisualUtil.hash01(i, 9, 23) * 0.075;
                meiaAltura = raio;
                Sphere brasa = new Sphere(raio, 8);
                brasa.setMaterial(mat);
                no = brasa;
            }
            ParticulaSolar particula = new ParticulaSolar(no, i, meiaAltura);
            double progressoInicial = DominioVisualUtil.hash01(i, 31, 41) * 0.92;
            reiniciarParticula(particula, progressoInicial);
            particulas.add(particula);
            grupoParticulas.getChildren().add(no);
        }
        raiz.getChildren().add(grupoParticulas);
    }

    private void construirBordaSolar(PhongMaterial matBorda) {
        Group grupoBorda = new Group();
        for (ContextoDominio3D.SegmentoBorda seg : ctx.segmentosBordaMesclados()) {
            double ox = seg.normalX() * 0.04;
            double oz = seg.normalZ() * 0.04;
            Box viga = DominioVisualUtil.criarVigaHorizontal(
                    seg.x1() + ox, seg.z1() + oz,
                    seg.x2() + ox, seg.z2() + oz,
                    -0.028, 0.052, 0.10, matBorda);
            grupoBorda.getChildren().add(viga);
        }
        raiz.getChildren().add(grupoBorda);
    }

    private static void construirAnelPoligonal(Group destino, double raio, double espessura,
                                               int segmentos, PhongMaterial material) {
        int n = Math.max(8, segmentos);
        for (int i = 0; i < n; i++) {
            double a1 = (Math.PI * 2.0 * i) / n;
            double a2 = (Math.PI * 2.0 * (i + 1)) / n;
            double x1 = Math.cos(a1) * raio;
            double z1 = Math.sin(a1) * raio;
            double x2 = Math.cos(a2) * raio;
            double z2 = Math.sin(a2) * raio;
            Cylinder seg = DominioVisualUtil.criarSegmentoCilindrico(
                    x1, 0.0, z1, x2, 0.0, z2, espessura, 6, material);
            destino.getChildren().add(seg);
        }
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

        rotNucleoY.setAngle((tempoAcumulado * 16.0) % 360.0);
        rotAnelA.setAngle((tempoAcumulado * 24.0) % 360.0);
        rotAnelB.setAngle((-tempoAcumulado * 19.0) % 360.0);
        rotRaios.setAngle((tempoAcumulado * 11.0) % 360.0);

        double pulsoInterno = 1.0 + Math.sin(tempoAcumulado * 2.6) * 0.045;
        coroaInterna.setScaleX(pulsoInterno);
        coroaInterna.setScaleY(pulsoInterno);
        coroaInterna.setScaleZ(pulsoInterno);

        double pulsoExterno = 1.0 + Math.cos(tempoAcumulado * 1.9) * 0.06;
        coroaExterna.setScaleX(pulsoExterno);
        coroaExterna.setScaleY(pulsoExterno);
        coroaExterna.setScaleZ(pulsoExterno);

        for (OndaCalor onda : ondas) {
            onda.progresso += passo * onda.velocidade;
            if (onda.progresso >= 1.0) {
                onda.grupo.setVisible(false);
                onda.progresso = onda.progresso % 1.0;
            }
            aplicarEstadoOnda(onda);
        }

        for (ParticulaSolar p : particulas) {
            p.y += p.vy * passo;
            p.x += p.vx * passo;
            p.z += p.vz * passo;
            if (p.y >= p.limiteChaoY || p.y >= MARGEM_SEGURA_SOLO) {
                p.no.setVisible(false);
                reiniciarParticula(p, 0.0);
            } else {
                aplicarEstadoParticula(p);
            }
        }
    }

    private void aplicarEstadoOnda(OndaCalor onda) {
        double p = DominioVisualUtil.clamp(onda.progresso, 0.0, 0.9999);
        double y = onda.yInicio + (LIMITE_CHAO_ONDA - onda.yInicio) * p;
        if (y >= LIMITE_CHAO_ONDA || y >= MARGEM_SEGURA_SOLO) {
            onda.grupo.setVisible(false);
            onda.progresso = 0.0;
            onda.grupo.setTranslateX(centroX);
            onda.grupo.setTranslateY(onda.yInicio);
            onda.grupo.setTranslateZ(centroZ);
            return;
        }
        double raioAtual = 1.65 + (raioOndaMax - 1.65) * Math.pow(p, 0.85);
        double fatorVertical = p > 0.82 ? Math.max(0.15, (1.0 - p) / 0.18) : 1.0;

        onda.grupo.setTranslateX(centroX);
        onda.grupo.setTranslateY(y);
        onda.grupo.setTranslateZ(centroZ);
        onda.grupo.setScaleX(raioAtual);
        onda.grupo.setScaleY(fatorVertical);
        onda.grupo.setScaleZ(raioAtual);
        onda.grupo.setVisible(true);
    }

    private void reiniciarParticula(ParticulaSolar p, double progressoInicial) {
        p.ciclo++;
        int s = p.indice * 17 + p.ciclo * 13;
        double angulo = DominioVisualUtil.hash01(s, 3, 101) * Math.PI * 2.0;
        double raioOrigem = 0.35 + DominioVisualUtil.hash01(s, 7, 107) * 1.95;
        double raioDestino = 0.65 + Math.sqrt(DominioVisualUtil.hash01(s, 13, 113)) * raioDistribuicao;

        double x0 = centroX + Math.cos(angulo) * raioOrigem;
        double z0 = centroZ + Math.sin(angulo) * raioOrigem;
        double y0 = solY + 0.8 + DominioVisualUtil.hash01(s, 17, 127) * 1.8;

        double distanciaVertical = Math.max(2.0, p.limiteChaoY - y0);
        p.vy = 2.9 + DominioVisualUtil.hash01(s, 23, 131) * 3.1;
        double tempoQueda = distanciaVertical / p.vy;

        double xDest = centroX + Math.cos(angulo) * raioDestino;
        double zDest = centroZ + Math.sin(angulo) * raioDestino;
        p.vx = (xDest - x0) / tempoQueda;
        p.vz = (zDest - z0) / tempoQueda;
        p.faseOscilacao = DominioVisualUtil.hash01(s, 29, 137) * Math.PI * 2.0;
        p.freqOscilacao = 2.2 + DominioVisualUtil.hash01(s, 37, 139) * 2.5;

        double t = DominioVisualUtil.clamp(progressoInicial, 0.0, 0.94);
        p.x = x0 + p.vx * tempoQueda * t;
        p.z = z0 + p.vz * tempoQueda * t;
        p.y = y0 + distanciaVertical * t;

        aplicarEstadoParticula(p);
    }

    private void aplicarEstadoParticula(ParticulaSolar p) {
        if (p.y >= p.limiteChaoY || p.y >= MARGEM_SEGURA_SOLO) {
            p.no.setVisible(false);
            p.no.setTranslateY(solY + 1.2);
            return;
        }
        double oscilacao = Math.sin(tempoAcumulado * p.freqOscilacao + p.faseOscilacao) * 0.22;
        double distanciaAteChao = p.limiteChaoY - p.y;
        double escala = distanciaAteChao < 1.3 ? DominioVisualUtil.clamp(distanciaAteChao / 1.3, 0.22, 1.0) : 1.0;

        p.no.setTranslateX(p.x + oscilacao);
        p.no.setTranslateY(p.y);
        p.no.setTranslateZ(p.z - oscilacao * 0.65);
        p.no.setScaleX(escala);
        p.no.setScaleY(escala);
        p.no.setScaleZ(escala);
        p.no.setVisible(true);
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        double dx = (x + 0.5) - centroX;
        double dz = (y + 0.5) - centroZ;
        double dist = Math.hypot(dx, dz);
        return dist <= ctx.raio() * 0.55 ? materialChaoCentro : materialChaoBorda;
    }

    @Override
    public boolean ocultarMarcaDominioNoChao() {
        return true;
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(cameraDentroDaArea ? COR_CEU_INTERNO : COR_CEU_EXTERNO);
    }

    @Override
    public void descartar() {
        descartado = true;
        ondas.clear();
        particulas.clear();
        raiz.getChildren().clear();
    }

    private static Image carregarOuGerarTexturaChao() {
        Image carregada = DominioVisualUtil.carregarTextura(CAMINHO_TEXTURA_SOL, 0, 0);
        if (carregada != null) {
            return carregada;
        }
        return DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            double nx = (x / (double) w) - 0.5;
            double ny = (y / (double) h) - 0.5;
            double d = Math.hypot(nx, ny);
            double t = DominioVisualUtil.clamp(1.0 - d * 1.65, 0.0, 1.0);
            return Color.web("#c43e0c").interpolate(Color.web("#ffdf2e"), t);
        });
    }

    private static PhongMaterial criarMaterialChao(Image textura, Color difusa, Color emissao, Color especular) {
        PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(textura, difusa, especular, 18.0);
        mat.setSelfIlluminationMap(DominioVisualUtil.criarTexturaSolida(emissao));
        return mat;
    }

    private static PhongMaterial criarMaterialNucleoSolar() {
        Image superficie = DominioVisualUtil.criarTexturaProcedural(64, 64, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;
            double onda = 0.5 + 0.25 * Math.sin(u * Math.PI * 8.0 + Math.cos(v * Math.PI * 6.0))
                    + 0.25 * Math.cos(v * Math.PI * 10.0 - u * Math.PI * 4.0);
            double ruido = DominioVisualUtil.hash01(x / 2, y / 2, 71) * 0.25;
            double t = DominioVisualUtil.clamp(onda * 0.78 + ruido, 0.0, 1.0);
            return Color.web("#ff9e1f").interpolate(Color.web("#fffbe0"), t);
        });
        return DominioVisualUtil.criarMaterialTexturaEmissiva(superficie, Color.web("#ffea99"));
    }

    private static final class OndaCalor {
        final Group grupo;
        final double yInicio;
        final double velocidade;
        double progresso;

        OndaCalor(Group grupo, double yInicio, double progressoInicial, double velocidade) {
            this.grupo = grupo;
            this.yInicio = yInicio;
            this.progresso = progressoInicial;
            this.velocidade = velocidade;
        }
    }

    private static final class ParticulaSolar {
        final Node no;
        final int indice;
        final double limiteChaoY;
        int ciclo;
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        double faseOscilacao;
        double freqOscilacao;

        ParticulaSolar(Node no, int indice, double meiaAltura) {
            this.no = no;
            this.indice = indice;
            this.limiteChaoY = Math.min(LIMITE_CHAO_PARTICULA_MARGEM - meiaAltura, MARGEM_SEGURA_SOLO - 0.05);
        }
    }
}
