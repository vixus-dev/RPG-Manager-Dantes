package br.com.dantesrpg.controller.map.render3d;

import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Affine;
import javafx.scene.transform.Rotate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Funde subárvores estáticas de {@link Modelo3DDef} em poucas {@link TriangleMesh} cacheadas
 * com paleta UV para reduzir nós {@code Shape3D} e draw calls no JavaFX 3D.
 */
final class AssadorMalhaModelo3D {
    private static final String COR_PADRAO = "#9aa3ad";
    private static final int BLOCO_PALETA_PX = 4;

    record MalhaAssada(TriangleMesh malha, PhongMaterial material, boolean brilho) {
    }

    @FunctionalInterface
    interface ProvedorMaterialSolido {
        PhongMaterial obter(String corHex, boolean brilho, boolean gelo);
    }

    private static final Map<Modelo3DDef, ConcurrentHashMap<Object, List<MalhaAssada>>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private AssadorMalhaModelo3D() {
    }

    static void limparCache() {
        CACHE.clear();
    }

    static boolean ehSubarvoreEstatica(Modelo3DDef.Peca peca) {
        if (peca == null || peca.getTipo() == null) {
            return false;
        }
        if ((peca.getTag() != null && !peca.getTag().isBlank())
                || !peca.getTags().isEmpty()
                || !peca.getAnimacoes().isEmpty()) {
            return false;
        }
        String tipo = peca.getTipo().trim().toLowerCase(Locale.ROOT);
        if ("grupo".equals(tipo)) {
            for (Modelo3DDef.Peca filho : peca.getFilhos()) {
                if (!ehSubarvoreEstatica(filho)) {
                    return false;
                }
            }
            return true;
        }
        return switch (tipo) {
            case "box", "cylinder", "sphere", "cone", "blade" -> true;
            default -> false;
        };
    }

    static int contarPrimitivasFolha(List<Modelo3DDef.Peca> pecas) {
        if (pecas == null || pecas.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (Modelo3DDef.Peca peca : pecas) {
            total += contarPrimitivasFolha(peca);
        }
        return total;
    }

    private static int contarPrimitivasFolha(Modelo3DDef.Peca peca) {
        if (peca == null || peca.getTipo() == null) {
            return 0;
        }
        String tipo = peca.getTipo().trim().toLowerCase(Locale.ROOT);
        if ("grupo".equals(tipo)) {
            return contarPrimitivasFolha(peca.getFilhos());
        }
        return switch (tipo) {
            case "box", "cylinder", "sphere", "cone", "blade" -> 1;
            default -> 0;
        };
    }

    static List<MalhaAssada> obterOuAssar(Modelo3DDef modelo, Object chaveGrupo,
            List<Modelo3DDef.Peca> pecasEstaticas, ProvedorMaterialSolido provedorMaterial) {
        if (pecasEstaticas == null || pecasEstaticas.isEmpty()) {
            return List.of();
        }
        if (modelo == null || chaveGrupo == null) {
            return assarLista(pecasEstaticas, provedorMaterial);
        }
        ConcurrentHashMap<Object, List<MalhaAssada>> mapaGrupo;
        synchronized (CACHE) {
            mapaGrupo = CACHE.computeIfAbsent(modelo, m -> new ConcurrentHashMap<>());
        }
        return mapaGrupo.computeIfAbsent(chaveGrupo, k -> assarLista(pecasEstaticas, provedorMaterial));
    }

    private static List<MalhaAssada> assarLista(List<Modelo3DDef.Peca> pecasEstaticas,
            ProvedorMaterialSolido provedorMaterial) {
        AcumuladorPaleta padrao = new AcumuladorPaleta(false);
        AcumuladorPaleta gelo = new AcumuladorPaleta(true);
        Map<String, AcumuladorCorUnica> brilhos = new LinkedHashMap<>();

        Affine identidade = new Affine();
        for (Modelo3DDef.Peca peca : pecasEstaticas) {
            coletarRecursivo(peca, identidade, padrao, gelo, brilhos);
        }

        List<MalhaAssada> resultado = new ArrayList<>();
        MalhaAssada malhaPadrao = padrao.finalizar(provedorMaterial);
        if (malhaPadrao != null) {
            resultado.add(malhaPadrao);
        }
        MalhaAssada malhaGelo = gelo.finalizar(provedorMaterial);
        if (malhaGelo != null) {
            resultado.add(malhaGelo);
        }
        for (AcumuladorCorUnica acc : brilhos.values()) {
            MalhaAssada malhaBrilho = acc.finalizar(provedorMaterial);
            if (malhaBrilho != null) {
                resultado.add(malhaBrilho);
            }
        }
        return List.copyOf(resultado);
    }

    private static void coletarRecursivo(Modelo3DDef.Peca peca, Affine acumulada,
            AcumuladorPaleta padrao, AcumuladorPaleta gelo, Map<String, AcumuladorCorUnica> brilhos) {
        if (peca == null || peca.getTipo() == null) {
            return;
        }
        Affine transform = combinarTransform(acumulada, peca);
        String tipo = peca.getTipo().trim().toLowerCase(Locale.ROOT);
        if ("grupo".equals(tipo)) {
            for (Modelo3DDef.Peca filho : peca.getFilhos()) {
                coletarRecursivo(filho, transform, padrao, gelo, brilhos);
            }
            return;
        }

        String corNorm = normalizarCor(peca.getCor());
        if (peca.isBrilho()) {
            AcumuladorCorUnica acc = brilhos.computeIfAbsent(corNorm, AcumuladorCorUnica::new);
            emitirPrimitiva(acc.geometria, tipo, peca, transform, 0);
        } else if (peca.isGelo()) {
            int texIdx = gelo.obterIndiceCor(corNorm);
            emitirPrimitiva(gelo.geometria, tipo, peca, transform, texIdx);
        } else {
            int texIdx = padrao.obterIndiceCor(corNorm);
            emitirPrimitiva(padrao.geometria, tipo, peca, transform, texIdx);
        }
    }

    private static Affine combinarTransform(Affine acumulada, Modelo3DDef.Peca peca) {
        Affine combinada = new Affine(acumulada);
        if (peca.getX() != 0.0 || peca.getY() != 0.0 || peca.getZ() != 0.0) {
            combinada.appendTranslation(peca.getX(), peca.getY(), peca.getZ());
        }
        String ordem = peca.getOrdemRotacao().toUpperCase(Locale.ROOT);
        for (int i = 0; i < ordem.length(); i++) {
            char eixo = ordem.charAt(i);
            if (eixo == 'X' && peca.getRx() != 0.0) {
                combinada.appendRotation(peca.getRx(), 0.0, 0.0, 0.0, Rotate.X_AXIS);
            } else if (eixo == 'Y' && peca.getRy() != 0.0) {
                combinada.appendRotation(peca.getRy(), 0.0, 0.0, 0.0, Rotate.Y_AXIS);
            } else if (eixo == 'Z' && peca.getRz() != 0.0) {
                combinada.appendRotation(peca.getRz(), 0.0, 0.0, 0.0, Rotate.Z_AXIS);
            }
        }
        double sx = peca.getSx();
        double sy = peca.getSy();
        double sz = peca.getSz();
        if (Math.abs(sx - 1.0) > 1e-4 || Math.abs(sy - 1.0) > 1e-4 || Math.abs(sz - 1.0) > 1e-4) {
            combinada.appendScale(sx, sy, sz, 0.0, 0.0, 0.0);
        }
        return combinada;
    }

    private static void emitirPrimitiva(BufferGeometria buf, String tipo, Modelo3DDef.Peca peca,
            Affine t, int texIdx) {
        switch (tipo) {
            case "box" -> emitirBox(buf,
                    Math.max(0.005, peca.getW()),
                    Math.max(0.005, peca.getH()),
                    Math.max(0.005, peca.getD()),
                    t, texIdx);
            case "cylinder" -> emitirConeOuCilindro(buf,
                    Math.max(0.005, peca.getR()),
                    Math.max(0.005, peca.getR()),
                    Math.max(0.005, peca.getH()),
                    Math.max(3, peca.getDiv()),
                    0.0, 0.0, Math.PI * 0.5, t, texIdx);
            case "cone" -> emitirConeOuCilindro(buf,
                    Math.max(0.004, peca.getR()),
                    peca.getRTopo(),
                    Math.max(0.005, peca.getH()),
                    Math.max(3, peca.getDiv()),
                    peca.getTopoX(),
                    peca.getTopoZ(),
                    0.0, t, texIdx);
            case "blade" -> emitirBlade(buf,
                    Math.max(0.004, peca.getW()),
                    Math.max(0.005, peca.getH()),
                    Math.max(0.005, peca.getD()),
                    peca.getTopoX(),
                    peca.getTopoZ(),
                    t, texIdx);
            case "sphere" -> emitirEsfera(buf,
                    Math.max(0.005, peca.getR()),
                    peca.getDiv(),
                    t, texIdx);
            default -> {
            }
        }
    }

    private static void emitirBox(BufferGeometria buf, double w, double h, double d, Affine t, int texIdx) {
        double hx = w * 0.5;
        double hy = h * 0.5;
        double hz = d * 0.5;
        boolean inverter = determinanteNegativo(t);

        int v0 = buf.adicionarVertice(-hx, -hy, -hz, t);
        int v1 = buf.adicionarVertice(hx, -hy, -hz, t);
        int v2 = buf.adicionarVertice(hx, -hy, hz, t);
        int v3 = buf.adicionarVertice(-hx, -hy, hz, t);
        int v4 = buf.adicionarVertice(-hx, hy, -hz, t);
        int v5 = buf.adicionarVertice(hx, hy, -hz, t);
        int v6 = buf.adicionarVertice(hx, hy, hz, t);
        int v7 = buf.adicionarVertice(-hx, hy, hz, t);

        // Topo (-Y) e Base (+Y)
        buf.adicionarFace(v0, v1, v2, texIdx, 0, inverter);
        buf.adicionarFace(v0, v2, v3, texIdx, 0, inverter);
        buf.adicionarFace(v4, v7, v6, texIdx, 0, inverter);
        buf.adicionarFace(v4, v6, v5, texIdx, 0, inverter);
        // Frente (-Z) e Trás (+Z)
        buf.adicionarFace(v0, v4, v5, texIdx, 0, inverter);
        buf.adicionarFace(v0, v5, v1, texIdx, 0, inverter);
        buf.adicionarFace(v2, v6, v7, texIdx, 0, inverter);
        buf.adicionarFace(v2, v7, v3, texIdx, 0, inverter);
        // Direita (+X) e Esquerda (-X)
        buf.adicionarFace(v1, v5, v6, texIdx, 0, inverter);
        buf.adicionarFace(v1, v6, v2, texIdx, 0, inverter);
        buf.adicionarFace(v3, v7, v4, texIdx, 0, inverter);
        buf.adicionarFace(v3, v4, v0, texIdx, 0, inverter);
    }

    private static void emitirConeOuCilindro(BufferGeometria buf, double rBase, double rTopo, double altura, int div,
            double topoX, double topoZ, double angOffset, Affine t, int texIdx) {
        double yBase = altura * 0.5;
        double yTopo = -altura * 0.5;
        boolean pontiagudo = rTopo < 1e-4;
        boolean inverter = determinanteNegativo(t);
        int grupoLateral = div >= 8 ? 1 : 0;

        int baseStart = buf.numVertices();
        for (int i = 0; i < div; i++) {
            double ang = angOffset + (2.0 * Math.PI * i) / div;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            buf.adicionarVertice(rBase * cos, yBase, rBase * sin, t);
        }

        if (pontiagudo) {
            int idxApice = buf.adicionarVertice(topoX, yTopo, topoZ, t);
            int idxCentroBase = buf.adicionarVertice(0.0, yBase, 0.0, t);
            for (int i = 0; i < div; i++) {
                int prox = (i + 1) % div;
                buf.adicionarFace(baseStart + i, baseStart + prox, idxApice, texIdx, grupoLateral, inverter);
                buf.adicionarFace(idxCentroBase, baseStart + prox, baseStart + i, texIdx, 2, inverter);
            }
            return;
        }

        int topoStart = buf.numVertices();
        for (int i = 0; i < div; i++) {
            double ang = angOffset + (2.0 * Math.PI * i) / div;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            buf.adicionarVertice(topoX + rTopo * cos, yTopo, topoZ + rTopo * sin, t);
        }
        int idxCentroBase = buf.adicionarVertice(0.0, yBase, 0.0, t);
        int idxCentroTopo = buf.adicionarVertice(topoX, yTopo, topoZ, t);

        for (int i = 0; i < div; i++) {
            int prox = (i + 1) % div;
            int bi = baseStart + i;
            int bProx = baseStart + prox;
            int ti = topoStart + i;
            int tProx = topoStart + prox;
            buf.adicionarFace(bi, bProx, ti, texIdx, grupoLateral, inverter);
            buf.adicionarFace(bProx, tProx, ti, texIdx, grupoLateral, inverter);
            buf.adicionarFace(idxCentroBase, bProx, bi, texIdx, 2, inverter);
            buf.adicionarFace(idxCentroTopo, ti, tProx, texIdx, 4, inverter);
        }
    }

    private static void emitirBlade(BufferGeometria buf, double largura, double altura, double profundidade,
            double topoX, double topoZ, Affine t, int texIdx) {
        double hw = largura * 0.5;
        double hh = altura * 0.5;
        double hd = profundidade * 0.5;
        boolean inverter = determinanteNegativo(t);

        int v0 = buf.adicionarVertice(topoX, -hh, topoZ, t);
        int v1 = buf.adicionarVertice(0.0, hh, 0.0, t);
        int v2 = buf.adicionarVertice(0.0, 0.0, -hd, t);
        int v3 = buf.adicionarVertice(0.0, 0.0, hd, t);
        int v4 = buf.adicionarVertice(-hw, 0.0, 0.0, t);
        int v5 = buf.adicionarVertice(hw, 0.0, 0.0, t);

        buf.adicionarFace(v0, v2, v5, texIdx, 0, inverter);
        buf.adicionarFace(v0, v5, v3, texIdx, 0, inverter);
        buf.adicionarFace(v0, v3, v4, texIdx, 0, inverter);
        buf.adicionarFace(v0, v4, v2, texIdx, 0, inverter);
        buf.adicionarFace(v1, v5, v2, texIdx, 0, inverter);
        buf.adicionarFace(v1, v3, v5, texIdx, 0, inverter);
        buf.adicionarFace(v1, v4, v3, texIdx, 0, inverter);
        buf.adicionarFace(v1, v2, v4, texIdx, 0, inverter);
    }

    private static void emitirEsfera(BufferGeometria buf, double r, int divBruto, Affine t, int texIdx) {
        int nFatias = Math.max(4, divBruto);
        int nCamadas = Math.max(2, (nFatias + 1) / 2);
        boolean inverter = determinanteNegativo(t);

        int idxPoloSup = buf.adicionarVertice(0.0, -r, 0.0, t);
        int primeiroAnelStart = buf.numVertices();
        for (int i = 1; i < nCamadas; i++) {
            double phi = (Math.PI * i) / nCamadas;
            double y = -r * Math.cos(phi);
            double rAnel = r * Math.sin(phi);
            for (int j = 0; j < nFatias; j++) {
                double theta = (2.0 * Math.PI * j) / nFatias;
                buf.adicionarVertice(rAnel * Math.cos(theta), y, rAnel * Math.sin(theta), t);
            }
        }
        int idxPoloInf = buf.adicionarVertice(0.0, r, 0.0, t);

        // Calota superior
        for (int j = 0; j < nFatias; j++) {
            int jProx = (j + 1) % nFatias;
            buf.adicionarFace(idxPoloSup, primeiroAnelStart + j, primeiroAnelStart + jProx, texIdx, 1, inverter);
        }
        // Faixas intermediárias
        for (int i = 0; i < nCamadas - 2; i++) {
            int anelA = primeiroAnelStart + i * nFatias;
            int anelB = anelA + nFatias;
            for (int j = 0; j < nFatias; j++) {
                int jProx = (j + 1) % nFatias;
                int a0 = anelA + j;
                int a1 = anelA + jProx;
                int b0 = anelB + j;
                int b1 = anelB + jProx;
                buf.adicionarFace(a0, b0, b1, texIdx, 1, inverter);
                buf.adicionarFace(a0, b1, a1, texIdx, 1, inverter);
            }
        }
        // Calota inferior
        int ultimoAnelStart = primeiroAnelStart + (nCamadas - 2) * nFatias;
        for (int j = 0; j < nFatias; j++) {
            int jProx = (j + 1) % nFatias;
            buf.adicionarFace(ultimoAnelStart + j, idxPoloInf, ultimoAnelStart + jProx, texIdx, 1, inverter);
        }
    }

    private static boolean determinanteNegativo(Affine t) {
        double det = t.getMxx() * (t.getMyy() * t.getMzz() - t.getMyz() * t.getMzy())
                - t.getMxy() * (t.getMyx() * t.getMzz() - t.getMyz() * t.getMzx())
                + t.getMxz() * (t.getMyx() * t.getMzy() - t.getMyy() * t.getMzx());
        return det < 0.0;
    }

    private static String normalizarCor(String corHex) {
        return (corHex == null || corHex.isBlank()) ? COR_PADRAO : corHex.trim().toLowerCase(Locale.ROOT);
    }

    private static Color parsearCor(String corHex) {
        try {
            return Color.web(corHex);
        } catch (IllegalArgumentException e) {
            return Color.web(COR_PADRAO);
        }
    }

    private static final class AcumuladorPaleta {
        final boolean gelo;
        final BufferGeometria geometria = new BufferGeometria();
        final Map<String, Integer> indicePorCor = new LinkedHashMap<>();

        AcumuladorPaleta(boolean gelo) {
            this.gelo = gelo;
        }

        int obterIndiceCor(String corNorm) {
            return indicePorCor.computeIfAbsent(corNorm, k -> indicePorCor.size());
        }

        MalhaAssada finalizar(ProvedorMaterialSolido provedor) {
            if (geometria.vazia()) {
                return null;
            }
            int k = indicePorCor.size();
            TriangleMesh mesh = new TriangleMesh();
            PhongMaterial mat;
            if (k == 1) {
                String unicaCor = indicePorCor.keySet().iterator().next();
                mesh.getTexCoords().addAll(0.0f, 0.0f);
                mat = provedor.obter(unicaCor, false, gelo);
            } else {
                int largura = k * BLOCO_PALETA_PX;
                int[] pixels = new int[largura * BLOCO_PALETA_PX];
                float[] texCoords = new float[k * 2];
                int i = 0;
                for (String corHex : indicePorCor.keySet()) {
                    Color c = parsearCor(corHex);
                    int r = (int) Math.round(c.getRed() * 255.0);
                    int g = (int) Math.round(c.getGreen() * 255.0);
                    int b = (int) Math.round(c.getBlue() * 255.0);
                    int argb = (255 << 24) | (r << 16) | (g << 8) | b;
                    int colBase = i * BLOCO_PALETA_PX;
                    for (int py = 0; py < BLOCO_PALETA_PX; py++) {
                        int rowOffset = py * largura + colBase;
                        for (int px = 0; px < BLOCO_PALETA_PX; px++) {
                            pixels[rowOffset + px] = argb;
                        }
                    }
                    texCoords[i * 2] = (colBase + BLOCO_PALETA_PX * 0.5f) / (float) largura;
                    texCoords[i * 2 + 1] = 0.5f;
                    i++;
                }
                WritableImage paleta = new WritableImage(largura, BLOCO_PALETA_PX);
                PixelWriter pw = paleta.getPixelWriter();
                pw.setPixels(0, 0, largura, BLOCO_PALETA_PX, PixelFormat.getIntArgbPreInstance(), pixels, 0, largura);
                mesh.getTexCoords().setAll(texCoords);

                mat = new PhongMaterial(Color.WHITE);
                mat.setDiffuseMap(paleta);
                if (gelo) {
                    mat.setSpecularColor(Color.web("#c8f4ff"));
                    mat.setSpecularPower(7);
                } else {
                    mat.setSpecularColor(Color.color(0.22, 0.22, 0.22));
                    mat.setSpecularPower(16);
                }
            }
            geometria.gravarEm(mesh);
            return new MalhaAssada(mesh, mat, false);
        }
    }

    private static final class AcumuladorCorUnica {
        final String corHex;
        final BufferGeometria geometria = new BufferGeometria();

        AcumuladorCorUnica(String corHex) {
            this.corHex = corHex;
        }

        MalhaAssada finalizar(ProvedorMaterialSolido provedor) {
            if (geometria.vazia()) {
                return null;
            }
            TriangleMesh mesh = new TriangleMesh();
            mesh.getTexCoords().addAll(0.0f, 0.0f);
            geometria.gravarEm(mesh);
            PhongMaterial mat = provedor.obter(corHex, true, false);
            return new MalhaAssada(mesh, mat, true);
        }
    }

    private static final class BufferGeometria {
        private float[] pontos = new float[256 * 3];
        private int pontosLen;
        private int[] faces = new int[512 * 6];
        private int facesLen;
        private int[] smooth = new int[512];
        private int smoothLen;

        boolean vazia() {
            return facesLen == 0;
        }

        int numVertices() {
            return pontosLen / 3;
        }

        int adicionarVertice(double lx, double ly, double lz, Affine t) {
            int idx = pontosLen / 3;
            if (pontosLen + 3 > pontos.length) {
                pontos = Arrays.copyOf(pontos, pontos.length * 2);
            }
            pontos[pontosLen++] = (float) (t.getMxx() * lx + t.getMxy() * ly + t.getMxz() * lz + t.getTx());
            pontos[pontosLen++] = (float) (t.getMyx() * lx + t.getMyy() * ly + t.getMyz() * lz + t.getTy());
            pontos[pontosLen++] = (float) (t.getMzx() * lx + t.getMzy() * ly + t.getMzz() * lz + t.getTz());
            return idx;
        }

        void adicionarFace(int v0, int v1, int v2, int texIdx, int grupoSmooth, boolean inverter) {
            if (facesLen + 6 > faces.length) {
                faces = Arrays.copyOf(faces, faces.length * 2);
            }
            if (smoothLen + 1 > smooth.length) {
                smooth = Arrays.copyOf(smooth, smooth.length * 2);
            }
            faces[facesLen++] = v0;
            faces[facesLen++] = texIdx;
            if (inverter) {
                faces[facesLen++] = v2;
                faces[facesLen++] = texIdx;
                faces[facesLen++] = v1;
                faces[facesLen++] = texIdx;
            } else {
                faces[facesLen++] = v1;
                faces[facesLen++] = texIdx;
                faces[facesLen++] = v2;
                faces[facesLen++] = texIdx;
            }
            smooth[smoothLen++] = grupoSmooth;
        }

        void gravarEm(TriangleMesh mesh) {
            mesh.getPoints().setAll(pontos, 0, pontosLen);
            mesh.getFaces().setAll(faces, 0, facesLen);
            mesh.getFaceSmoothingGroups().setAll(smooth, 0, smoothLen);
        }
    }
}
