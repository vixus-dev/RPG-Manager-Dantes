package br.com.dantesrpg.controller.map.render3d.dominios;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.resources.images.ImageCache;
import javafx.geometry.Point3D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Utilitários compartilhados para construção dos cenários 3D de domínios:
 * geração de texturas procedurais, materiais emissivos/texturizados, geometria de bordas e segmentos 3D.
 */
public final class DominioVisualUtil {

    @FunctionalInterface
    public interface PixelShader {
        Color cor(int x, int y, int largura, int altura);
    }

    private static final Map<String, Image> CACHE_TEXTURA_SOLIDA = new ConcurrentHashMap<>();

    private DominioVisualUtil() {
    }

    /** Cria ou reutiliza uma textura sólida 1x1 para uso em {@code selfIlluminationMap} ou {@code diffuseMap}. */
    public static Image criarTexturaSolida(Color cor) {
        Color c = cor != null ? cor : Color.WHITE;
        String chave = String.format("%d_%d_%d_%d",
                Math.round(c.getRed() * 255),
                Math.round(c.getGreen() * 255),
                Math.round(c.getBlue() * 255),
                Math.round(c.getOpacity() * 255));
        return CACHE_TEXTURA_SOLIDA.computeIfAbsent(chave, k -> {
            WritableImage img = new WritableImage(1, 1);
            img.getPixelWriter().setColor(0, 0, c);
            return img;
        });
    }

    /** Cria uma textura procedural via {@link WritableImage}. */
    public static WritableImage criarTexturaProcedural(int largura, int altura, PixelShader shader) {
        int w = Math.max(1, largura);
        int h = Math.max(1, altura);
        WritableImage img = new WritableImage(w, h);
        int[] pixels = new int[w * h];
        int idx = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Color cor = shader.cor(x, y, w, h);
                if (cor == null || cor.getOpacity() <= 0.0) {
                    pixels[idx++] = 0;
                } else {
                    double a = Math.max(0.0, Math.min(1.0, cor.getOpacity()));
                    int ai = (int) Math.round(a * 255.0);
                    int ri = (int) Math.round(Math.max(0.0, Math.min(1.0, cor.getRed())) * a * 255.0);
                    int gi = (int) Math.round(Math.max(0.0, Math.min(1.0, cor.getGreen())) * a * 255.0);
                    int bi = (int) Math.round(Math.max(0.0, Math.min(1.0, cor.getBlue())) * a * 255.0);
                    pixels[idx++] = (ai << 24) | (ri << 16) | (gi << 8) | bi;
                }
            }
        }
        PixelWriter pw = img.getPixelWriter();
        pw.setPixels(0, 0, w, h, PixelFormat.getIntArgbPreInstance(), pixels, 0, w);
        return img;
    }

    /** Cria um {@link PhongMaterial} com cor difusa, especular e brilho especular configurados. */
    public static PhongMaterial criarMaterialCor(Color difusa, Color especular, double poderEspecular) {
        PhongMaterial mat = new PhongMaterial(difusa != null ? difusa : Color.GRAY);
        if (especular != null) {
            mat.setSpecularColor(especular);
        }
        mat.setSpecularPower(Math.max(1.0, poderEspecular));
        return mat;
    }

    /** Cria um {@link PhongMaterial} auto-iluminado (ideal para luzes, lua, sol, faíscas, neon). */
    public static PhongMaterial criarMaterialEmissivo(Color difusa, Color brilho) {
        PhongMaterial mat = new PhongMaterial(difusa != null ? difusa : Color.WHITE);
        Color glow = brilho != null ? brilho : (difusa != null ? difusa : Color.WHITE);
        mat.setSelfIlluminationMap(criarTexturaSolida(glow));
        mat.setSpecularColor(glow);
        mat.setSpecularPower(12.0);
        return mat;
    }

    /** Cria um {@link PhongMaterial} com {@code diffuseMap} e propriedades especulares. */
    public static PhongMaterial criarMaterialTextura(Image textura, Color corDifusa,
                                                     Color corEspecular, double poderEspecular) {
        PhongMaterial mat = new PhongMaterial(corDifusa != null ? corDifusa : Color.WHITE);
        if (textura != null) {
            mat.setDiffuseMap(textura);
        }
        if (corEspecular != null) {
            mat.setSpecularColor(corEspecular);
        }
        mat.setSpecularPower(Math.max(1.0, poderEspecular));
        return mat;
    }

    /** Cria um {@link PhongMaterial} texturizado com auto-iluminação sutil ou intensa. */
    public static PhongMaterial criarMaterialTexturaEmissiva(Image textura, Color brilho) {
        PhongMaterial mat = new PhongMaterial(Color.WHITE);
        if (textura != null) {
            mat.setDiffuseMap(textura);
        }
        if (brilho != null) {
            mat.setSelfIlluminationMap(criarTexturaSolida(brilho));
        }
        return mat;
    }

    /** Carrega textura de recurso de forma segura via {@link ImageCache}, retornando {@code null} se ausente. */
    public static Image carregarTextura(String caminho, double largura, double altura) {
        if (caminho == null || caminho.isBlank()) {
            return null;
        }
        try {
            Image img = ImageCache.getOpcional(caminho, largura, altura);
            return (img != null && !img.isError()) ? img : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Marca recursivamente um nó e todos os seus filhos como {@code mouseTransparent = true}. */
    public static void marcarDecorativo(Node node) {
        if (node == null) {
            return;
        }
        node.setMouseTransparent(true);
        if (node instanceof Parent parent) {
            for (Node filho : parent.getChildrenUnmodifiable()) {
                marcarDecorativo(filho);
            }
        }
    }

    /**
     * Cria um cilindro 3D conectando exatamente os dois pontos {@code (x1, y1, z1)} e {@code (x2, y2, z2)}.
     */
    public static Cylinder criarSegmentoCilindrico(double x1, double y1, double z1,
                                                   double x2, double y2, double z2,
                                                   double raio, int divisoes, PhongMaterial material) {
        Point3D p1 = new Point3D(x1, y1, z1);
        Point3D p2 = new Point3D(x2, y2, z2);
        Point3D diff = p2.subtract(p1);
        double comprimento = diff.magnitude();
        Cylinder cil = new Cylinder(Math.max(0.002, raio), Math.max(0.002, comprimento), Math.max(4, divisoes));
        if (material != null) {
            cil.setMaterial(material);
        }
        Point3D meio = p1.midpoint(p2);
        cil.setTranslateX(meio.getX());
        cil.setTranslateY(meio.getY());
        cil.setTranslateZ(meio.getZ());

        if (comprimento > 1e-6) {
            Point3D dir = diff.normalize();
            Point3D eixo = Rotate.Y_AXIS.crossProduct(dir);
            double dot = Math.max(-1.0, Math.min(1.0, Rotate.Y_AXIS.dotProduct(dir)));
            double angulo = Math.toDegrees(Math.acos(dot));
            if (eixo.magnitude() > 1e-6) {
                cil.getTransforms().add(new Rotate(angulo, eixo));
            } else if (dot < 0) {
                cil.getTransforms().add(new Rotate(180.0, Rotate.X_AXIS));
            }
        }
        cil.setMouseTransparent(true);
        return cil;
    }

    /**
     * Cria uma barra/viga horizontal alinhada ao segmento {@code (x1, z1) -> (x2, z2)} na altura {@code y}.
     */
    public static Box criarVigaHorizontal(double x1, double z1, double x2, double z2,
                                          double y, double altura, double espessura, PhongMaterial material) {
        double dx = x2 - x1;
        double dz = z2 - z1;
        double comprimento = Math.hypot(dx, dz);
        Box box = new Box(Math.max(0.005, comprimento), Math.max(0.005, altura), Math.max(0.005, espessura));
        if (material != null) {
            box.setMaterial(material);
        }
        box.setTranslateX((x1 + x2) * 0.5);
        box.setTranslateY(y);
        box.setTranslateZ((z1 + z2) * 0.5);
        if (comprimento > 1e-6) {
            double anguloY = Math.toDegrees(Math.atan2(-dz, dx));
            if (Math.abs(anguloY) > 1e-4) {
                box.getTransforms().add(new Rotate(anguloY, Rotate.Y_AXIS));
            }
        }
        box.setMouseTransparent(true);
        return box;
    }

    /** Detecta todos os segmentos unitários (1 tile) na fronteira externa do conjunto de células. */
    public static List<ContextoDominio3D.SegmentoBorda> calcularSegmentosBorda(
            List<CoordenadaMapa> celulas, Set<Long> chavesCelulas) {
        List<ContextoDominio3D.SegmentoBorda> segmentos = new ArrayList<>();
        if (celulas == null || celulas.isEmpty() || chavesCelulas == null) {
            return segmentos;
        }
        for (CoordenadaMapa c : celulas) {
            int x = c.x();
            int y = c.y();
            if (!chavesCelulas.contains(Dominio.coordKey(x, y - 1))) {
                segmentos.add(new ContextoDominio3D.SegmentoBorda(x, y, x + 1, y, 0, -1));
            }
            if (!chavesCelulas.contains(Dominio.coordKey(x, y + 1))) {
                segmentos.add(new ContextoDominio3D.SegmentoBorda(x, y + 1, x + 1, y + 1, 0, 1));
            }
            if (!chavesCelulas.contains(Dominio.coordKey(x - 1, y))) {
                segmentos.add(new ContextoDominio3D.SegmentoBorda(x, y, x, y + 1, -1, 0));
            }
            if (!chavesCelulas.contains(Dominio.coordKey(x + 1, y))) {
                segmentos.add(new ContextoDominio3D.SegmentoBorda(x + 1, y, x + 1, y + 1, 1, 0));
            }
        }
        return segmentos;
    }

    /** Mescla segmentos unitários colineares de mesma normal em trechos contínuos. */
    public static List<ContextoDominio3D.SegmentoBorda> mesclarSegmentosBorda(
            List<ContextoDominio3D.SegmentoBorda> brutos) {
        List<ContextoDominio3D.SegmentoBorda> resultado = new ArrayList<>();
        if (brutos == null || brutos.isEmpty()) {
            return resultado;
        }
        List<ContextoDominio3D.SegmentoBorda> horizontais = new ArrayList<>();
        List<ContextoDominio3D.SegmentoBorda> verticais = new ArrayList<>();
        for (ContextoDominio3D.SegmentoBorda s : brutos) {
            if (Math.abs(s.z1() - s.z2()) < 1e-6) {
                horizontais.add(s);
            } else {
                verticais.add(s);
            }
        }

        horizontais.sort(Comparator.comparingDouble(ContextoDominio3D.SegmentoBorda::normalZ)
                .thenComparingDouble(ContextoDominio3D.SegmentoBorda::z1)
                .thenComparingDouble(s -> Math.min(s.x1(), s.x2())));
        ContextoDominio3D.SegmentoBorda atual = null;
        for (ContextoDominio3D.SegmentoBorda s : horizontais) {
            double minX = Math.min(s.x1(), s.x2());
            double maxX = Math.max(s.x1(), s.x2());
            if (atual != null
                    && Math.abs(atual.normalZ() - s.normalZ()) < 1e-6
                    && Math.abs(atual.z1() - s.z1()) < 1e-6
                    && Math.abs(atual.x2() - minX) < 1e-6) {
                atual = new ContextoDominio3D.SegmentoBorda(atual.x1(), atual.z1(), maxX, atual.z2(), 0, atual.normalZ());
            } else {
                if (atual != null) {
                    resultado.add(atual);
                }
                atual = new ContextoDominio3D.SegmentoBorda(minX, s.z1(), maxX, s.z1(), 0, s.normalZ());
            }
        }
        if (atual != null) {
            resultado.add(atual);
        }

        verticais.sort(Comparator.comparingDouble(ContextoDominio3D.SegmentoBorda::normalX)
                .thenComparingDouble(ContextoDominio3D.SegmentoBorda::x1)
                .thenComparingDouble(s -> Math.min(s.z1(), s.z2())));
        atual = null;
        for (ContextoDominio3D.SegmentoBorda s : verticais) {
            double minZ = Math.min(s.z1(), s.z2());
            double maxZ = Math.max(s.z1(), s.z2());
            if (atual != null
                    && Math.abs(atual.normalX() - s.normalX()) < 1e-6
                    && Math.abs(atual.x1() - s.x1()) < 1e-6
                    && Math.abs(atual.z2() - minZ) < 1e-6) {
                atual = new ContextoDominio3D.SegmentoBorda(atual.x1(), atual.z1(), atual.x2(), maxZ, atual.normalX(), 0);
            } else {
                if (atual != null) {
                    resultado.add(atual);
                }
                atual = new ContextoDominio3D.SegmentoBorda(s.x1(), minZ, s.x1(), maxZ, s.normalX(), 0);
            }
        }
        if (atual != null) {
            resultado.add(atual);
        }
        return resultado;
    }

    /** Extrai os vértices únicos de quina dos segmentos de borda mesclados. */
    public static List<ContextoDominio3D.Ponto2D> extrairVerticesBorda(
            List<ContextoDominio3D.SegmentoBorda> mesclados) {
        Map<String, ContextoDominio3D.Ponto2D> unicos = new LinkedHashMap<>();
        if (mesclados != null) {
            for (ContextoDominio3D.SegmentoBorda s : mesclados) {
                adicionarVertice(unicos, s.x1(), s.z1());
                adicionarVertice(unicos, s.x2(), s.z2());
            }
        }
        return new ArrayList<>(unicos.values());
    }

    private static void adicionarVertice(Map<String, ContextoDominio3D.Ponto2D> mapa, double x, double z) {
        String chave = Math.round(x * 100) + ":" + Math.round(z * 100);
        mapa.putIfAbsent(chave, new ContextoDominio3D.Ponto2D(x, z));
    }

    /** Limita um valor ao intervalo {@code [min, max]}. */
    public static double clamp(double valor, double min, double max) {
        return Math.max(min, Math.min(max, valor));
    }

    /** Hash determinístico simples em {@code [0, 1)} para variações procedurais por coordenada. */
    public static double hash01(int x, int y, int semente) {
        int h = x * 374761393 + y * 668265263 + semente * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7FFFFFFF) / (double) 0x80000000L;
    }
}
