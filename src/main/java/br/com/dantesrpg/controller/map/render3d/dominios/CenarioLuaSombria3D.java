package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.TileDefinition;
import javafx.scene.Group;
import javafx.scene.PointLight;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cenário 3D do domínio Grau 1 <b>Lua Sombria</b> ({@code lua_sombria}):
 * vazio pitch black absoluto ({@link Color#BLACK}), piso escuro estrelado com pequenos
 * brilhos cintilantes sobre as tiles e uma lua minguante prateada brilhante bem nítida no céu.
 */
public final class CenarioLuaSombria3D implements CenarioDominio3D {

    private final ContextoDominio3D ctx;
    private final Group raiz = new Group();
    private final Group grupoLua = new Group();
    private final Group grupoBrilhosChao = new Group();
    private final Group grupoEstrelasCeu = new Group();

    private final PhongMaterial[] materiaisChao;
    private final PhongMaterial materialBrilhoPrata;
    private final PhongMaterial materialBrilhoAzul;
    private final PhongMaterial materialHaloLua;

    private final List<EstrelaCintilante> brilhos = new ArrayList<>();
    private MeshView haloLua;

    private double tempo;

    public CenarioLuaSombria3D(ContextoDominio3D ctx) {
        this.ctx = Objects.requireNonNull(ctx, "ctx");

        this.materiaisChao = criarMateriaisChaoEstrelado();
        this.materialBrilhoPrata = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(245, 248, 255), Color.rgb(235, 242, 255));
        this.materialBrilhoAzul = DominioVisualUtil.criarMaterialEmissivo(
                Color.rgb(195, 218, 255), Color.rgb(175, 205, 255));
        this.materialHaloLua = criarMaterialHaloLunar();

        construirLuaMinguante();
        construirBrilhosTiles();
        construirEstrelasDistantes();

        raiz.getChildren().addAll(grupoEstrelasCeu, grupoLua, grupoBrilhosChao);
        DominioVisualUtil.marcarDecorativo(raiz);
    }

    @Override
    public Group getRaiz() {
        return raiz;
    }

    @Override
    public PhongMaterial resolverMaterialChao(int x, int y, TileDefinition tileOriginal) {
        int idx = (int) Math.floor(DominioVisualUtil.hash01(x, y, 137) * materiaisChao.length);
        return materiaisChao[Math.max(0, Math.min(materiaisChao.length - 1, idx))];
    }

    @Override
    public Optional<Color> getCorFundoCeu(boolean cameraDentroDaArea) {
        return Optional.of(Color.BLACK);
    }

    @Override
    public Optional<Color> getCorEsferaInterior() {
        return Optional.of(Color.BLACK);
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
        tempo += Math.min(dt, 0.05);

        // Cintilação suave dos brilhos estelares sobre as tiles e no céu escuro
        for (EstrelaCintilante e : brilhos) {
            double onda = 0.5 + 0.5 * Math.sin(tempo * e.velocidade + e.fase);
            double pico = Math.pow(onda, 2.4);
            double escala = e.escalaMin + (e.escalaMax - e.escalaMin) * pico;
            e.no.setScaleX(escala);
            e.no.setScaleY(escala);
            e.no.setScaleZ(escala);
        }

        // Respiração luminosa sutil da aura lunar
        if (haloLua != null) {
            double pulsoHalo = 1.0 + 0.045 * Math.sin(tempo * 1.15);
            haloLua.setScaleX(pulsoHalo);
            haloLua.setScaleY(pulsoHalo);
        }
    }

    @Override
    public void descartar() {
        brilhos.clear();
        haloLua = null;
        grupoLua.getChildren().clear();
        grupoBrilhosChao.getChildren().clear();
        grupoEstrelasCeu.getChildren().clear();
        raiz.getChildren().clear();
    }

    private PhongMaterial[] criarMateriaisChaoEstrelado() {
        PhongMaterial[] lista = new PhongMaterial[4];
        for (int variante = 0; variante < lista.length; variante++) {
            final int seed = 307 + variante * 59;
            WritableImage difusa = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                boolean borda = x == 0 || y == 0 || x == w - 1 || y == h - 1;
                double baseR = borda ? 0.055 : 0.012;
                double baseG = borda ? 0.060 : 0.013;
                double baseB = borda ? 0.095 : 0.024;
                double brilhoEstrela = calcularEstrelaProcedural(x, y, seed);
                if (brilhoEstrela > 0.0) {
                    double tom = DominioVisualUtil.hash01(x / 3, y / 3, seed + 17);
                    double r = DominioVisualUtil.clamp(baseR + brilhoEstrela * (0.86 + 0.14 * tom), 0.0, 1.0);
                    double g = DominioVisualUtil.clamp(baseG + brilhoEstrela * (0.90 + 0.10 * tom), 0.0, 1.0);
                    double b = DominioVisualUtil.clamp(baseB + brilhoEstrela, 0.0, 1.0);
                    return Color.color(r, g, b);
                }
                return Color.color(baseR, baseG, baseB);
            });

            WritableImage emissiva = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
                double brilhoEstrela = calcularEstrelaProcedural(x, y, seed);
                if (brilhoEstrela <= 0.0) {
                    return Color.rgb(2, 2, 5);
                }
                double tom = DominioVisualUtil.hash01(x / 3, y / 3, seed + 17);
                double r = DominioVisualUtil.clamp(brilhoEstrela * (0.85 + 0.15 * tom), 0.0, 1.0);
                double g = DominioVisualUtil.clamp(brilhoEstrela * (0.90 + 0.10 * tom), 0.0, 1.0);
                double b = DominioVisualUtil.clamp(brilhoEstrela, 0.0, 1.0);
                return Color.color(r, g, b);
            });

            PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                    difusa, Color.WHITE, Color.rgb(42, 48, 72), 28.0);
            mat.setSelfIlluminationMap(emissiva);
            lista[variante] = mat;
        }
        return lista;
    }

    /**
     * Gera pontinhos estelares discretos com alguns pequenos brilhos em cruz (3x3 px)
     * mantendo a tile majoritariamente pitch black.
     */
    private static double calcularEstrelaProcedural(int x, int y, int seed) {
        double centro = DominioVisualUtil.hash01(x, y, seed);
        if (centro > 0.9984) {
            return 1.0;
        }
        if (centro > 0.9968) {
            return 0.65;
        }
        // Halo em cruz de 1 pixel ao redor das estrelas mais brilhantes
        if (DominioVisualUtil.hash01(x - 1, y, seed) > 0.9988
                || DominioVisualUtil.hash01(x + 1, y, seed) > 0.9988
                || DominioVisualUtil.hash01(x, y - 1, seed) > 0.9988
                || DominioVisualUtil.hash01(x, y + 1, seed) > 0.9988) {
            return 0.48;
        }
        return 0.0;
    }

    private PhongMaterial criarMaterialSuperficieLunar() {
        WritableImage superficie = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double u = x / (double) w;
            double v = y / (double) h;
            double cratera1 = Math.hypot(u - 0.34, v - 0.38);
            double cratera2 = Math.hypot(u - 0.28, v - 0.66);
            double cratera3 = Math.hypot(u - 0.56, v - 0.52);
            double mare = 0.0;
            if (cratera1 < 0.16) {
                mare += (0.16 - cratera1) * 0.9;
            }
            if (cratera2 < 0.12) {
                mare += (0.12 - cratera2) * 0.8;
            }
            if (cratera3 < 0.14) {
                mare += (0.14 - cratera3) * 0.7;
            }
            double textura = 0.04 * Math.sin(u * 22.0) * Math.cos(v * 18.0);
            double lum = DominioVisualUtil.clamp(0.95 - mare * 0.65 + textura, 0.72, 1.0);
            return Color.color(lum * 0.94, lum * 0.97, lum);
        });

        PhongMaterial mat = DominioVisualUtil.criarMaterialTextura(
                superficie, Color.WHITE, Color.rgb(240, 248, 255), 8.0);
        mat.setSelfIlluminationMap(superficie);
        return mat;
    }

    private PhongMaterial criarMaterialHaloLunar() {
        WritableImage haloDifusa = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double dx = (x + 0.5) / w * 2.0 - 1.0;
            double dy = (y + 0.5) / h * 2.0 - 1.0;
            double dist = Math.hypot(dx + 0.16, dy);
            if (dist >= 0.92) {
                return Color.TRANSPARENT;
            }
            double t = 1.0 - dist / 0.92;
            double alfa = Math.pow(t, 2.4) * 0.36;
            return Color.color(0.76, 0.87, 1.0, DominioVisualUtil.clamp(alfa, 0.0, 0.36));
        });

        WritableImage haloEmissiva = DominioVisualUtil.criarTexturaProcedural(128, 128, (x, y, w, h) -> {
            double dx = (x + 0.5) / w * 2.0 - 1.0;
            double dy = (y + 0.5) / h * 2.0 - 1.0;
            double dist = Math.hypot(dx + 0.16, dy);
            if (dist >= 0.92) {
                return Color.BLACK;
            }
            double t = 1.0 - dist / 0.92;
            double intensidade = Math.pow(t, 2.4) * 0.36;
            return Color.color(0.76 * intensidade, 0.87 * intensidade, 1.0 * intensidade);
        });

        PhongMaterial mat = new PhongMaterial(Color.WHITE);
        mat.setDiffuseMap(haloDifusa);
        mat.setSelfIlluminationMap(haloEmissiva);
        return mat;
    }

    private void construirLuaMinguante() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.2, ctx.raio());
        double raioLua = Math.max(1.15, raio * 0.27);

        // Posicionada bem visível no alto do céu tanto na vista padrão (-45°) quanto em ângulos mais baixos
        grupoLua.setTranslateX(cx + raio * 0.08);
        grupoLua.setTranslateY(-Math.max(2.05, raio * 0.44));
        grupoLua.setTranslateZ(cz + raio * 1.12);
        // Leve inclinação para encarar o observador + rotação poética da foice lunar
        grupoLua.getTransforms().addAll(
                new Rotate(-20.0, Rotate.X_AXIS),
                new Rotate(-14.0, Rotate.Z_AXIS));

        // 1. Malha 3D nítida em formato geométrico exato de lua minguante
        MeshView malhaLua = criarMalhaLuaMinguante(raioLua, 0.18, 48);
        malhaLua.setMaterial(criarMaterialSuperficieLunar());
        malhaLua.setCullFace(CullFace.NONE);

        // 2. Halo luminoso prateado suave imediatamente atrás da lua
        double tamHalo = raioLua * 2.35;
        haloLua = criarPlanoQuadrado(tamHalo, tamHalo);
        haloLua.setTranslateZ(0.24);
        haloLua.setMaterial(materialHaloLua);
        haloLua.setCullFace(CullFace.NONE);

        // 3. Luz lunar prateada suave iluminando de leve as bordas das miniaturas
        PointLight luzLunar = new PointLight(Color.rgb(105, 125, 165));
        luzLunar.setTranslateZ(-0.6);

        grupoLua.getChildren().addAll(haloLua, malhaLua, luzLunar);
    }

    /**
     * Constrói uma malha 3D sólida em formato de lua minguante pela interseção exata
     * de dois círculos (arco externo e arco interno deslocado à direita), com espessura 3D.
     */
    private static MeshView criarMalhaLuaMinguante(double raioExterno, double espessura, int segmentos) {
        double rOut = raioExterno;
        double d = raioExterno * 0.37;
        double rIn = raioExterno * 0.98;

        // Pontos exatos de interseção das pontas (chifres) da lua minguante
        double xInt = (rOut * rOut - rIn * rIn + d * d) / (2.0 * d);
        double yInt = Math.sqrt(Math.max(1e-6, rOut * rOut - xInt * xInt));

        double angOutInicio = Math.atan2(yInt, xInt);
        double angOutFim = 2.0 * Math.PI - angOutInicio;
        double angInInicio = Math.atan2(yInt, xInt - d);
        double angInFim = 2.0 * Math.PI - angInInicio;

        int n = Math.max(16, segmentos);
        float zFrente = (float) (-espessura * 0.5);
        float zTras = (float) (espessura * 0.5);

        // Por passo i: 4 vértices -> [0]=frenteOut, [1]=frenteIn, [2]=trasOut, [3]=trasIn
        float[] pontos = new float[(n + 1) * 4 * 3];
        float[] texCoords = new float[(n + 1) * 2 * 2];

        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double aOut = angOutInicio + (angOutFim - angOutInicio) * t;
            double aIn = angInInicio + (angInFim - angInInicio) * t;

            float ox = (float) (Math.cos(aOut) * rOut);
            float oy = (float) (-Math.sin(aOut) * rOut);
            float ix = (float) (d + Math.cos(aIn) * rIn);
            float iy = (float) (-Math.sin(aIn) * rIn);

            int baseP = i * 12;
            pontos[baseP] = ox;
            pontos[baseP + 1] = oy;
            pontos[baseP + 2] = zFrente;

            pontos[baseP + 3] = ix;
            pontos[baseP + 4] = iy;
            pontos[baseP + 5] = zFrente;

            pontos[baseP + 6] = ox;
            pontos[baseP + 7] = oy;
            pontos[baseP + 8] = zTras;

            pontos[baseP + 9] = ix;
            pontos[baseP + 10] = iy;
            pontos[baseP + 11] = zTras;

            int baseT = i * 4;
            texCoords[baseT] = (float) DominioVisualUtil.clamp((ox / rOut) * 0.5 + 0.5, 0.0, 1.0);
            texCoords[baseT + 1] = (float) DominioVisualUtil.clamp((oy / rOut) * 0.5 + 0.5, 0.0, 1.0);
            texCoords[baseT + 2] = (float) DominioVisualUtil.clamp((ix / rOut) * 0.5 + 0.5, 0.0, 1.0);
            texCoords[baseT + 3] = (float) DominioVisualUtil.clamp((iy / rOut) * 0.5 + 0.5, 0.0, 1.0);
        }

        // Frente (2 tri/seg), trás (2 tri/seg), borda externa (2 tri/seg), borda interna (2 tri/seg)
        int[] faces = new int[n * 8 * 6];
        int f = 0;
        for (int i = 0; i < n; i++) {
            int fOut0 = i * 4;
            int fIn0 = fOut0 + 1;
            int bOut0 = fOut0 + 2;
            int bIn0 = fOut0 + 3;

            int fOut1 = (i + 1) * 4;
            int fIn1 = fOut1 + 1;
            int bOut1 = fOut1 + 2;
            int bIn1 = fOut1 + 3;

            int tOut0 = i * 2;
            int tIn0 = tOut0 + 1;
            int tOut1 = (i + 1) * 2;
            int tIn1 = tOut1 + 1;

            // Face frontal
            f = putTri(faces, f, fOut0, tOut0, fOut1, tOut1, fIn1, tIn1);
            f = putTri(faces, f, fOut0, tOut0, fIn1, tIn1, fIn0, tIn0);
            // Face traseira
            f = putTri(faces, f, bOut0, tOut0, bIn1, tIn1, bOut1, tOut1);
            f = putTri(faces, f, bOut0, tOut0, bIn0, tIn0, bIn1, tIn1);
            // Rim externo
            f = putTri(faces, f, fOut0, tOut0, bOut0, tOut0, bOut1, tOut1);
            f = putTri(faces, f, fOut0, tOut0, bOut1, tOut1, fOut1, tOut1);
            // Rim interno
            f = putTri(faces, f, fIn0, tIn0, bIn1, tIn1, bIn0, tIn0);
            f = putTri(faces, f, fIn0, tIn0, fIn1, tIn1, bIn1, tIn1);
        }

        TriangleMesh mesh = new TriangleMesh();
        mesh.getPoints().setAll(pontos);
        mesh.getTexCoords().setAll(texCoords);
        mesh.getFaces().setAll(faces);
        return new MeshView(mesh);
    }

    private static MeshView criarPlanoQuadrado(double largura, double altura) {
        float hw = (float) (largura * 0.5);
        float hh = (float) (altura * 0.5);
        TriangleMesh mesh = new TriangleMesh();
        mesh.getPoints().setAll(
                -hw, -hh, 0,
                hw, -hh, 0,
                hw, hh, 0,
                -hw, hh, 0);
        mesh.getTexCoords().setAll(
                0, 0,
                1, 0,
                1, 1,
                0, 1);
        mesh.getFaces().setAll(
                0, 0, 1, 1, 2, 2,
                0, 0, 2, 2, 3, 3);
        return new MeshView(mesh);
    }

    private static int putTri(int[] faces, int offset,
                              int p0, int t0, int p1, int t1, int p2, int t2) {
        faces[offset] = p0;
        faces[offset + 1] = t0;
        faces[offset + 2] = p1;
        faces[offset + 3] = t1;
        faces[offset + 4] = p2;
        faces[offset + 5] = t2;
        return offset + 6;
    }

    private void construirBrilhosTiles() {
        List<CoordenadaMapa> celulas = ctx.celulas();
        if (celulas.isEmpty()) {
            return;
        }
        int passo = Math.max(1, celulas.size() / 64);
        int indice = 0;
        for (int i = 0; i < celulas.size(); i += passo) {
            CoordenadaMapa c = celulas.get(i);
            // 1 a 2 pequenos brilhos cintilantes por célula amostrada
            int qtd = (DominioVisualUtil.hash01(c.x(), c.y(), 401) > 0.45) ? 2 : 1;
            for (int k = 0; k < qtd; k++) {
                double sx = c.x() + 0.14 + 0.72 * DominioVisualUtil.hash01(c.x() + k * 7, c.y(), 409);
                double sz = c.y() + 0.14 + 0.72 * DominioVisualUtil.hash01(c.x(), c.y() + k * 11, 419);
                double tam = 0.036 + 0.028 * DominioVisualUtil.hash01(indice, k, 431);

                Box estrela = new Box(tam, 0.012, tam);
                estrela.setTranslateX(sx);
                estrela.setTranslateY(-0.014);
                estrela.setTranslateZ(sz);
                estrela.getTransforms().add(new Rotate(45.0, Rotate.Y_AXIS));
                estrela.setMaterial((indice % 3 == 0) ? materialBrilhoAzul : materialBrilhoPrata);
                grupoBrilhosChao.getChildren().add(estrela);

                brilhos.add(new EstrelaCintilante(
                        estrela,
                        DominioVisualUtil.hash01(indice, 1, 443) * Math.PI * 2.0,
                        1.4 + 2.4 * DominioVisualUtil.hash01(indice, 2, 443),
                        0.28,
                        1.35));
                indice++;
            }
        }
    }

    private void construirEstrelasDistantes() {
        double cx = ctx.centroX();
        double cz = ctx.centroZ();
        double raio = Math.max(3.2, ctx.raio());

        // Estrelas muito discretas no vazio pitch black ao redor para dar profundidade noturna sem poluir o preto
        int total = 44;
        for (int i = 0; i < total; i++) {
            double ang = (2.0 * Math.PI * i) / total + (DominioVisualUtil.hash01(i, 1, 503) - 0.5) * 0.22;
            double dist = raio * (1.55 + 1.10 * DominioVisualUtil.hash01(i, 2, 503));
            double altura = -(0.35 + raio * (0.20 + 0.75 * DominioVisualUtil.hash01(i, 3, 503)));
            double rEstrela = 0.032 + 0.026 * DominioVisualUtil.hash01(i, 4, 503);

            Sphere s = new Sphere(rEstrela, 6);
            s.setTranslateX(cx + Math.cos(ang) * dist);
            s.setTranslateY(altura);
            s.setTranslateZ(cz + Math.sin(ang) * dist);
            s.setMaterial((i % 4 == 0) ? materialBrilhoAzul : materialBrilhoPrata);
            grupoEstrelasCeu.getChildren().add(s);

            brilhos.add(new EstrelaCintilante(
                    s,
                    DominioVisualUtil.hash01(i, 5, 503) * Math.PI * 2.0,
                    0.9 + 1.8 * DominioVisualUtil.hash01(i, 6, 503),
                    0.35,
                    1.25));
        }
    }

    private static final class EstrelaCintilante {
        final javafx.scene.Node no;
        final double fase;
        final double velocidade;
        final double escalaMin;
        final double escalaMax;

        EstrelaCintilante(javafx.scene.Node no, double fase, double velocidade,
                          double escalaMin, double escalaMax) {
            this.no = no;
            this.fase = fase;
            this.velocidade = velocidade;
            this.escalaMin = escalaMin;
            this.escalaMax = escalaMax;
        }
    }
}
