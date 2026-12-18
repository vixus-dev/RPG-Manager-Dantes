package br.com.dantesrpg.controller.map.render3d;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.ArmaRanged;
import br.com.dantesrpg.model.items.equipamentos.Grimorio;
import br.com.dantesrpg.model.items.equipamentos.ImplementoMagico;
import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.shape.Shape3D;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Transform;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Resolve classificação, orientação canônica em espaço de personagem ({@code -Z} = frente,
 * {@code -Y} = cima, {@code +X} = direita), pivô de empunhadura, escala normalizada e pose
 * de mão para armas montadas em miniaturas 3D.
 */
public final class EmpunhaduraArma3D {
    private static final double EPS = 1e-4;

    public enum Arquetipo {
        ARCO,
        BESTA,
        PISTOLA,
        ARMA_LONGA,
        MARTELO,
        MACHADO,
        FOICE,
        ESPADA,
        ESPADA_CURVA,
        ADAGA,
        LANCA,
        CAJADO,
        MANOPLA,
        GRIMORIO,
        ORBE,
        CHICOTE
    }

    public record ConfiguracaoMontagem(
            Arquetipo arquetipo,
            boolean maoEsquerdaPreferencial,
            List<Rotate> rotacoesCanonicas,
            double gripX,
            double gripY,
            double gripZ,
            double escala,
            double poseRotacaoX,
            double poseRotacaoY,
            double poseRotacaoZ) {
    }

    private EmpunhaduraArma3D() {
    }

    /** Indica se uma arma montada sozinha deve ocupar a mão esquerda ({@code mao_esq}). */
    public static boolean deveMontarNaMaoEsquerda(Arma arma, Node armaNode) {
        return classificar(arma, armaNode, false) == Arquetipo.ARCO;
    }

    /** Classifica o arquétipo 3D combinando metadados da {@link Arma} e geometria do nó. */
    public static Arquetipo classificar(Arma arma, Node armaNode, boolean dualSplit) {
        Bounds raw = armaNode != null ? armaNode.getBoundsInParent() : null;
        double rawW = raw != null && !raw.isEmpty() ? raw.getWidth() : 0.0;
        double rawH = raw != null && !raw.isEmpty() ? raw.getHeight() : 0.0;
        double rawD = raw != null && !raw.isEmpty() ? raw.getDepth() : 0.0;

        Bounds semSplay = raw;
        if (dualSplit && Math.abs(extrairRotacaoZUnica(armaNode)) > 1.0) {
            Bounds local = armaNode.getBoundsInLocal();
            if (local != null && !local.isEmpty()) {
                semSplay = local;
            }
        }
        double semSplayW = semSplay != null && !semSplay.isEmpty() ? semSplay.getWidth() : rawW;
        double semSplayH = semSplay != null && !semSplay.isEmpty() ? semSplay.getHeight() : rawH;

        String cat = normalizarTexto(arma != null ? arma.getCategoria() : "");
        String nome = normalizarTexto(arma != null ? arma.getNome() : "");
        String chave = normalizarTexto(arma != null ? arma.getChaveCatalogo() : "");
        String texto = (cat + " " + nome + " " + chave).trim();

        // Em modelos divididos heterogêneos (ex.: Pena-Estilete: livro na esquerda, estilete na direita),
        // distingue metade larga/compacta (livro) da metade esguia (adaga) após neutralizar eventual splay Z.
        if (dualSplit && contemAlgum(texto, "pena", "estilete") && semSplayH > 0.05 && semSplayW / semSplayH > 0.45) {
            return Arquetipo.GRIMORIO;
        }

        if (cat.contains("arco") || contemAlgum(texto, "arco", "cadete estelar")) {
            return Arquetipo.ARCO;
        }
        if (contemAlgum(texto, "besta", "balista")) {
            return Arquetipo.BESTA;
        }
        if (contemAlgum(texto, "manopla", "punho", "garra", "atadura", "aurela sagrada", "aurela-sagrada")) {
            return Arquetipo.MANOPLA;
        }
        if (contemAlgum(texto, "espada-livro", "espada livro")) {
            return Arquetipo.ESPADA;
        }
        if (arma instanceof Grimorio || contemAlgum(texto, "grimorio", "livro", "tomo", "yaweh")) {
            return Arquetipo.GRIMORIO;
        }
        if (contemAlgum(texto, "orbe", "nucleo abissal", "virtude", "coralcerberus")) {
            return Arquetipo.ORBE;
        }
        if (contemAlgum(texto, "rifle", "fuzil", "espingarda", "metralhadora", "bazooka", "canhao",
                "lancador", "lanca-chamas", "lanca chamas", "trabuco", "minigun", "thompson",
                "mosquete", "carabina", "submetralhadora", "shotgun", "sniper", "precisao",
                "arpao explosivo", "arma de fogo longa")) {
            if (contemAlgum(texto, "canhao de mao")
                    && (arma == null || !arma.isDuasMaos())
                    && Math.max(rawW, rawD) < 0.90) {
                return Arquetipo.PISTOLA;
            }
            return Arquetipo.ARMA_LONGA;
        }
        if (contemAlgum(texto, "pistola", "revolver", "terrore")) {
            return Arquetipo.PISTOLA;
        }
        if (cat.contains("arma de fogo")) {
            if ((arma != null && arma.isDuasMaos()) || Math.max(rawW, rawD) > 0.85) {
                return Arquetipo.ARMA_LONGA;
            }
            return Arquetipo.PISTOLA;
        }
        if (contemAlgum(texto, "foice", "gadanha", "palida vigilia")) {
            return Arquetipo.FOICE;
        }
        if (contemAlgum(texto, "machado", "alabarda", "machadinha") || contemPalavra(texto, "rita")) {
            return Arquetipo.MACHADO;
        }
        if (contemAlgum(texto, "martelo", "maca", "marreta", "clava", "cachiporra", "morte solar")) {
            return Arquetipo.MARTELO;
        }
        if (contemAlgum(texto, "lanca", "tridente", "arpao", "pique", "broca")) {
            return Arquetipo.LANCA;
        }
        if (contemAlgum(texto, "cajado", "bastao", "catalisador", "implemento", "cetro",
                "varinha", "pincel", "funda", "sussurro", "copo canopico", "olho de ra")) {
            return Arquetipo.CAJADO;
        }
        if (contemAlgum(texto, "chicote", "corrente", "mangual")) {
            return Arquetipo.CHICOTE;
        }
        if (contemAlgum(texto, "adaga", "estilete", "faca", "punhal", "laminas do exterminio", "laminas gemeas")) {
            return Arquetipo.ADAGA;
        }
        if (contemAlgum(texto, "katana", "sabre", "cimitarra", "scimitarra", "khopesh",
                "espada serra", "espada-serra", "espada curva", "murasame")) {
            return Arquetipo.ESPADA_CURVA;
        }
        if (contemAlgum(texto, "espada", "rapieira", "montante", "lamina",
                "paz & guerra", "paz e guerra", "justica", "temperanca", "thousand blazing suns")) {
            return Arquetipo.ESPADA;
        }
        if (arma instanceof ImplementoMagico) {
            return Arquetipo.CAJADO;
        }
        if (arma instanceof ArmaRanged) {
            if (rawH > Math.max(rawW, rawD) * 1.15) {
                return Arquetipo.ESPADA;
            }
            return Math.max(rawW, rawD) > 0.85 ? Arquetipo.ARMA_LONGA : Arquetipo.PISTOLA;
        }
        return Arquetipo.ESPADA;
    }

    /**
     * Calcula e aplica a orientação canônica em {@code alinhado}, mede os bounds orientados
     * em {@code montagem}, e devolve a configuração completa de empunhadura, escala e pose.
     */
    static ConfiguracaoMontagem prepararMontagem(Arma arma, Group alinhado, Group montagem, Node armaNode,
            boolean dualSplit, boolean maoDireita) {
        Arquetipo arquetipo = classificar(arma, armaNode, dualSplit);
        List<Rotate> canonicas = calcularRotacoesCanonicas(arquetipo, arma, armaNode, dualSplit);
        if (!canonicas.isEmpty()) {
            alinhado.getTransforms().addAll(canonicas);
        }

        Bounds boundsOrientados = alinhado.getBoundsInParent();
        if (boundsOrientados == null || boundsOrientados.isEmpty()) {
            return null;
        }

        List<Bounds> formaBounds = coletarBoundsFormas(alinhado, montagem);
        double[] grip = calcularGrip(arquetipo, boundsOrientados, formaBounds);
        double escala = calcularEscalaNormalizada(arquetipo, arma, boundsOrientados, dualSplit);
        double[] pose = calcularPose(arquetipo, arma, boundsOrientados, maoDireita);

        return new ConfiguracaoMontagem(
                arquetipo,
                arquetipo == Arquetipo.ARCO,
                canonicas,
                grip[0],
                grip[1],
                grip[2],
                escala,
                pose[0],
                pose[1],
                pose[2]);
    }

    private static List<Rotate> calcularRotacoesCanonicas(Arquetipo arquetipo, Arma arma,
            Node armaNode, boolean dualSplit) {
        List<Rotate> rots = new ArrayList<>(2);
        Bounds raw = armaNode.getBoundsInParent();
        if (raw == null || raw.isEmpty()) {
            return rots;
        }
        double w = raw.getWidth();
        double h = raw.getHeight();
        double d = raw.getDepth();

        // 1) Em armas duplas divididas, neutraliza inclinação decorativa Z (splay) de lâminas.
        Rotate splayUndo = null;
        if (dualSplit && (arquetipo == Arquetipo.ESPADA
                || arquetipo == Arquetipo.ESPADA_CURVA
                || arquetipo == Arquetipo.ADAGA)) {
            double rz = extrairRotacaoZUnica(armaNode);
            if (Math.abs(rz) > 1.0) {
                splayUndo = new Rotate(-rz, Rotate.Z_AXIS);
            }
        }

        // Mede geometria sem splay Z para detectar corretamente o plano da lâmina (XY vs YZ).
        Bounds boundsBase = raw;
        List<Bounds> formasSemSplay = coletarBoundsParaMedicao(armaNode, splayUndo != null);
        if (splayUndo != null && !formasSemSplay.isEmpty()) {
            boundsBase = unirBounds(formasSemSplay);
            w = boundsBase.getWidth();
            h = boundsBase.getHeight();
            d = boundsBase.getDepth();
        }

        switch (arquetipo) {
            case ARCO -> {
                // Arcos verticais apontam -X; -90° Y gira -X -> -Z (frente) e corda +X -> +Z (trás).
                double angY = Math.abs(boundsBase.getMinX()) >= Math.abs(boundsBase.getMaxX()) ? -90.0 : 90.0;
                rots.add(new Rotate(angY, Rotate.Y_AXIS));
            }
            case BESTA -> {
                if (h > Math.max(w, d) * 1.10) {
                    // Besta procedural vertical (-Y): +90° X leva -Y -> -Z (frente).
                    rots.add(new Rotate(90.0, Rotate.X_AXIS));
                } else {
                    // Bestas JSON (+X trilha, ±Z arco): +90° Y leva +X -> -Z (frente) e ±Z -> ±X.
                    rots.add(new Rotate(90.0, Rotate.Y_AXIS));
                }
            }
            case PISTOLA, ARMA_LONGA -> {
                double pitchEmbutido = extrairPitchEmbutidoGrupoUnico(armaNode, arma);
                if (Math.abs(pitchEmbutido) > 15.0) {
                    // Compensa pitch embutido (ex.: Terrore rx=+52° no grupo revolver_terrore) para nivelar em -Z.
                    rots.add(new Rotate(-pitchEmbutido, Rotate.X_AXIS));
                } else if (w > d * 1.15) {
                    // Armas horizontais (+X cano, -Y mira, +Y cabo): +90° Y alinha cano a -Z e mira a -Y.
                    rots.add(new Rotate(90.0, Rotate.Y_AXIS));
                }
            }
            case MARTELO, MACHADO, FOICE -> {
                Bounds cabecaBounds = calcularBoundsEstruturaisSuperiores(
                        armaNode, splayUndo != null, boundsBase, 0.55);
                double cw = cabecaBounds.getWidth();
                double cd = cabecaBounds.getDepth();
                if (cw > cd * 1.15) {
                    double rotY = arquetipo == Arquetipo.MARTELO
                            ? 90.0
                            : escolherYawParaFrenteXY(boundsBase, formasSemSplay, 0.55);
                    rots.add(new Rotate(rotY, Rotate.Y_AXIS));
                }
            }
            case ESPADA, ESPADA_CURVA, ADAGA -> {
                Bounds laminaBounds = calcularBoundsSuperior(boundsBase, formasSemSplay, 0.65);
                double bw = laminaBounds.getWidth();
                double bd = laminaBounds.getDepth();
                if (bw > bd * 1.12) {
                    double rotY = escolherYawParaFrenteXY(boundsBase, formasSemSplay, 0.45);
                    rots.add(new Rotate(rotY, Rotate.Y_AXIS));
                }
            }
            case LANCA, CAJADO, MANOPLA, GRIMORIO, ORBE, CHICOTE -> {
                // Já construídos no eixo canônico (-Y cima / -Z frente).
            }
        }

        if (splayUndo != null) {
            rots.add(splayUndo);
        }
        return rots;
    }

    /**
     * Decide entre {@code +90° Y} (lado {@code +X} -> {@code -Z}) e {@code -90° Y} (lado {@code -X} -> {@code -Z})
     * analisando assimetria da região superior em relação ao eixo do cabo.
     */
    private static double escolherYawParaFrenteXY(Bounds total, List<Bounds> formas, double fracaoTopo) {
        double eixoX = calcularCentroEixoInferiorX(total, formas);
        Bounds topo = calcularBoundsSuperior(total, formas, fracaoTopo);
        double distMinX = Math.max(0.0, eixoX - topo.getMinX());
        double distMaxX = Math.max(0.0, topo.getMaxX() - eixoX);
        if (distMinX > distMaxX + 0.005) {
            return -90.0;
        }
        return 90.0;
    }

    private static double calcularCentroEixoInferiorX(Bounds total, List<Bounds> formas) {
        double limiteY = total.getMaxY() - total.getHeight() * 0.25;
        Bounds base = filtrarBoundsPorY(formas, limiteY, Double.POSITIVE_INFINITY);
        return base != null ? (base.getMinX() + base.getMaxX()) / 2.0 : (total.getMinX() + total.getMaxX()) / 2.0;
    }

    private static Bounds calcularBoundsSuperior(Bounds total, List<Bounds> formas, double fracaoTopo) {
        double limiteMaxY = total.getMinY() + total.getHeight() * fracaoTopo;
        Bounds topo = filtrarBoundsPorY(formas, Double.NEGATIVE_INFINITY, limiteMaxY);
        return topo != null ? topo : total;
    }

    /**
     * Mede os bounds das peças estruturais da cabeça/lâmina superior ignorando partículas/anéis finos
     * (ex.: {@code aura_vento} em {@code Machado Turbulento}).
     */
    private static Bounds calcularBoundsEstruturaisSuperiores(Node armaNode, boolean ignorarRotacaoRaizArma,
            Bounds total, double fracaoTopo) {
        List<Shape3D> formas = new ArrayList<>();
        coletarFormas(armaNode, formas);
        double limiteMaxY = total.getMinY() + total.getHeight() * fracaoTopo;

        record FormaMedida(Bounds bounds, double volumeLocal) {
        }

        List<FormaMedida> superiores = new ArrayList<>();
        double maxVol = 0.0;
        for (Shape3D forma : formas) {
            Bounds local = forma.getBoundsInLocal();
            Bounds b = boundsNoEspacoArma(forma, armaNode, ignorarRotacaoRaizArma);
            if (b != null && !b.isEmpty() && b.getMinY() <= limiteMaxY) {
                double volLocal = volume(local);
                superiores.add(new FormaMedida(b, volLocal));
                maxVol = Math.max(maxVol, volLocal);
            }
        }
        if (superiores.isEmpty()) {
            return total;
        }
        double corte = maxVol * 0.08;
        List<Bounds> filtrados = new ArrayList<>();
        for (FormaMedida fm : superiores) {
            if (fm.volumeLocal() >= corte) {
                filtrados.add(fm.bounds());
            }
        }
        return filtrados.isEmpty() ? total : unirBounds(filtrados);
    }

    private static double[] calcularGrip(Arquetipo arquetipo, Bounds b, List<Bounds> formas) {
        double minX = b.getMinX(), maxX = b.getMaxX(), midX = (minX + maxX) / 2.0;
        double minY = b.getMinY(), maxY = b.getMaxY(), midY = (minY + maxY) / 2.0;
        double minZ = b.getMinZ(), maxZ = b.getMaxZ(), midZ = (minZ + maxZ) / 2.0;
        double h = b.getHeight();
        double d = b.getDepth();

        return switch (arquetipo) {
            case ARCO -> {
                double gripY = midY;
                double banda = Math.max(0.05, h * 0.12);
                Bounds riser = filtrarBoundsRiserArco(formas, gripY - banda, gripY + banda);
                if (riser != null) {
                    yield new double[] {
                            (riser.getMinX() + riser.getMaxX()) / 2.0,
                            gripY,
                            (riser.getMinZ() + riser.getMaxZ()) / 2.0
                    };
                }
                yield new double[] { midX, gripY, midZ };
            }
            case BESTA -> {
                double gripZ = maxZ - d * 0.32;
                double gripY = d > h * 1.20 ? maxY - h * 0.28 : midY;
                Bounds perto = filtrarBoundsPorZ(formas, gripZ - d * 0.16, gripZ + d * 0.16);
                double gripX = perto != null ? (perto.getMinX() + perto.getMaxX()) / 2.0 : midX;
                yield new double[] { gripX, gripY, gripZ };
            }
            case PISTOLA -> {
                double gripY = maxY - h * 0.30;
                Bounds cabo = filtrarBoundsPorYZ(
                        formas,
                        maxY - h * 0.38,
                        Double.POSITIVE_INFINITY,
                        minZ + d * 0.45,
                        Double.POSITIVE_INFINITY);
                if (cabo != null) {
                    yield new double[] {
                            (cabo.getMinX() + cabo.getMaxX()) / 2.0,
                            gripY,
                            (cabo.getMinZ() + cabo.getMaxZ()) / 2.0
                    };
                }
                yield new double[] { midX, gripY, maxZ - d * 0.22 };
            }
            case ARMA_LONGA -> {
                double gripZ = maxZ - d * 0.34;
                double gripY = maxY - h * 0.25;
                Bounds perto = filtrarBoundsPorZ(formas, gripZ - d * 0.15, gripZ + d * 0.15);
                double gripX = perto != null ? (perto.getMinX() + perto.getMaxX()) / 2.0 : midX;
                yield new double[] { gripX, gripY, gripZ };
            }
            case MARTELO -> centroEmBandaY(formas, maxY - h * 0.18, maxY - h * 0.35, maxY, midX, midZ);
            case MACHADO -> centroEmBandaY(formas, maxY - h * 0.22, maxY - h * 0.38, maxY, midX, midZ);
            case FOICE -> centroEmBandaY(formas, maxY - h * 0.32, maxY - h * 0.45, maxY, midX, midZ);
            case ESPADA, ESPADA_CURVA, ADAGA, CHICOTE ->
                    centroEmBandaY(formas, maxY - h * 0.12, maxY - h * 0.25, maxY, midX, midZ);
            case LANCA -> centroEmBandaY(formas, maxY - h * 0.36, maxY - h * 0.50, maxY, midX, midZ);
            case CAJADO -> centroEmBandaY(formas, maxY - h * 0.40, maxY - h * 0.55, maxY, midX, midZ);
            case MANOPLA -> calcularGripManopla(b, formas);
            case GRIMORIO, ORBE -> new double[] { midX, midY, midZ };
        };
    }

    private static double[] centroEmBandaY(List<Bounds> formas, double gripY, double bandaMinY, double bandaMaxY,
            double fallbackX, double fallbackZ) {
        Bounds banda = filtrarBoundsPorY(formas, bandaMinY, bandaMaxY);
        if (banda != null) {
            return new double[] {
                    (banda.getMinX() + banda.getMaxX()) / 2.0,
                    gripY,
                    (banda.getMinZ() + banda.getMaxZ()) / 2.0
            };
        }
        return new double[] { fallbackX, gripY, fallbackZ };
    }

    private static double[] calcularGripManopla(Bounds b, List<Bounds> formas) {
        double h = b.getHeight();
        double minBandY = b.getMinY() + h * 0.20;
        double maxBandY = b.getMaxY() - h * 0.25;
        Bounds maiorBloco = null;
        double maiorVolume = -1.0;

        for (Bounds sb : formas) {
            double cy = (sb.getMinY() + sb.getMaxY()) / 2.0;
            if (cy >= minBandY && cy <= maxBandY) {
                double vol = volume(sb);
                if (vol > maiorVolume) {
                    maiorVolume = vol;
                    maiorBloco = sb;
                }
            }
        }
        if (maiorBloco != null) {
            double gy = clamp(
                    (maiorBloco.getMinY() + maiorBloco.getMaxY()) / 2.0,
                    b.getMinY() + h * 0.24,
                    b.getMaxY() - h * 0.34);
            return new double[] {
                    (maiorBloco.getMinX() + maiorBloco.getMaxX()) / 2.0,
                    gy,
                    (maiorBloco.getMinZ() + maiorBloco.getMaxZ()) / 2.0
            };
        }
        return new double[] {
                (b.getMinX() + b.getMaxX()) / 2.0,
                b.getMinY() + h * 0.36,
                (b.getMinZ() + b.getMaxZ()) / 2.0
        };
    }

    private static double calcularEscalaNormalizada(Arquetipo arquetipo, Arma arma,
            Bounds boundsOrientados, boolean dualSplit) {
        boolean usaMaiorDimensao = arquetipo == Arquetipo.PISTOLA
                || arquetipo == Arquetipo.ARMA_LONGA
                || arquetipo == Arquetipo.BESTA
                || arquetipo == Arquetipo.GRIMORIO
                || arquetipo == Arquetipo.ORBE
                || Math.max(boundsOrientados.getWidth(), boundsOrientados.getDepth())
                        > boundsOrientados.getHeight() * 1.05;

        double comprimentoAtual = usaMaiorDimensao
                ? Math.max(0.05, Math.max(boundsOrientados.getWidth(),
                        Math.max(boundsOrientados.getHeight(), boundsOrientados.getDepth())))
                : Math.max(0.05, boundsOrientados.getHeight());

        double alvo = calcularComprimentoAlvo(arquetipo, arma, dualSplit);
        double escala = alvo / comprimentoAtual;
        if (boundsOrientados.getWidth() > 0.05 && boundsOrientados.getWidth() * escala > 0.95) {
            escala = Math.min(escala, 0.95 / boundsOrientados.getWidth());
        }
        if (boundsOrientados.getDepth() > 0.05 && boundsOrientados.getDepth() * escala > 0.85) {
            escala = Math.min(escala, 0.85 / boundsOrientados.getDepth());
        }
        return clamp(escala, 0.22, 1.45);
    }

    private static double calcularComprimentoAlvo(Arquetipo arquetipo, Arma arma, boolean dualSplit) {
        if (arquetipo == Arquetipo.MANOPLA || arquetipo == Arquetipo.ADAGA || arquetipo == Arquetipo.PISTOLA) {
            return 0.38;
        }
        if (arquetipo == Arquetipo.GRIMORIO || arquetipo == Arquetipo.ORBE) {
            return 0.42;
        }
        if (dualSplit) {
            return 0.56;
        }
        if (arquetipo == Arquetipo.FOICE || arquetipo == Arquetipo.LANCA
                || arquetipo == Arquetipo.ARMA_LONGA) {
            return 0.84;
        }
        if (arma != null && arma.isDuasMaos()) {
            return 0.84;
        }
        if (arquetipo == Arquetipo.ARCO) {
            return 0.74;
        }
        if (arma != null) {
            String texto = normalizarTexto(arma.getCategoria() + " " + arma.getNome());
            if (contemAlgum(texto, "alabarda", "espada longa", "espada pesada", "montante", "cajado", "bastao")) {
                return 0.84;
            }
        }
        return 0.62;
    }

    private static double[] calcularPose(Arquetipo arquetipo, Arma arma, Bounds boundsOrientados, boolean maoDireita) {
        return switch (arquetipo) {
            case ARCO -> new double[] { 4.0, 0.0, 10.0 };
            case BESTA -> new double[] { 4.0, 0.0, 0.0 };
            case PISTOLA -> new double[] { 5.0, 0.0, 0.0 };
            case ARMA_LONGA -> {
                double yaw = (arma != null && arma.isDuasMaos()) ? (maoDireita ? 8.0 : -8.0) : 0.0;
                yield new double[] { 6.0, yaw, 0.0 };
            }
            case MARTELO, MACHADO -> new double[] { 48.0, 0.0, 0.0 };
            case FOICE -> new double[] { 44.0, 0.0, 0.0 };
            case ESPADA, ESPADA_CURVA -> new double[] { 50.0, 0.0, 0.0 };
            case ADAGA -> new double[] { 58.0, 0.0, 0.0 };
            case LANCA -> new double[] { 66.0, 0.0, 0.0 };
            case CAJADO -> new double[] { 26.0, 0.0, 0.0 };
            case MANOPLA -> new double[] { 75.0, 0.0, 0.0 };
            case GRIMORIO -> {
                boolean livroAbertoHorizontal = Math.max(boundsOrientados.getWidth(), boundsOrientados.getDepth())
                        > boundsOrientados.getHeight() * 1.15;
                yield new double[] { livroAbertoHorizontal ? 20.0 : 15.0, 0.0, 0.0 };
            }
            case ORBE -> new double[] { 15.0, 0.0, 0.0 };
            case CHICOTE -> new double[] { 55.0, 0.0, 0.0 };
        };
    }

    private static double extrairPitchEmbutidoGrupoUnico(Node armaNode, Arma arma) {
        if (armaNode instanceof Group grupo && grupo.getChildren().size() == 1
                && grupo.getChildren().getFirst() instanceof Group filho) {
            Rotate rotXUnica = extrairRotacaoUnicaNoEixo(filho, Rotate.X_AXIS);
            if (rotXUnica != null && Math.abs(rotXUnica.getAngle()) > 15.0) {
                return rotXUnica.getAngle();
            }
        }
        if (arma != null && "terrore".equals(normalizarTexto(arma.getNome()))) {
            return 52.0;
        }
        return 0.0;
    }

    private static double extrairRotacaoZUnica(Node node) {
        Rotate rotZ = extrairRotacaoUnicaNoEixo(node, Rotate.Z_AXIS);
        return rotZ != null ? rotZ.getAngle() : 0.0;
    }

    private static Rotate extrairRotacaoUnicaNoEixo(Node node, javafx.geometry.Point3D eixoEsperado) {
        if (node == null) {
            return null;
        }
        Rotate encontrada = null;
        for (Transform t : node.getTransforms()) {
            if (t instanceof Rotate r && Math.abs(r.getAngle()) > EPS) {
                if (eixoIgual(r.getAxis(), eixoEsperado) && encontrada == null) {
                    encontrada = r;
                } else {
                    return null;
                }
            }
        }
        return encontrada;
    }

    private static boolean eixoIgual(javafx.geometry.Point3D a, javafx.geometry.Point3D b) {
        return Math.abs(a.getX() - b.getX()) < 1e-3
                && Math.abs(a.getY() - b.getY()) < 1e-3
                && Math.abs(a.getZ() - b.getZ()) < 1e-3;
    }

    private static List<Bounds> coletarBoundsFormas(Node raiz, Parent ancestral) {
        List<Shape3D> formas = new ArrayList<>();
        coletarFormas(raiz, formas);
        List<Bounds> resultado = new ArrayList<>(formas.size());
        for (Shape3D forma : formas) {
            Bounds b = boundsRelativoA(forma, ancestral);
            if (b != null && !b.isEmpty()) {
                resultado.add(b);
            }
        }
        return resultado;
    }

    private static List<Bounds> coletarBoundsParaMedicao(Node armaNode, boolean ignorarRotacaoRaizArma) {
        List<Shape3D> formas = new ArrayList<>();
        coletarFormas(armaNode, formas);
        List<Bounds> resultado = new ArrayList<>(formas.size());
        for (Shape3D forma : formas) {
            Bounds b = boundsNoEspacoArma(forma, armaNode, ignorarRotacaoRaizArma);
            if (b != null && !b.isEmpty()) {
                resultado.add(b);
            }
        }
        return resultado;
    }

    private static Bounds boundsNoEspacoArma(Shape3D forma, Node armaNode, boolean ignorarRotacaoRaizArma) {
        Bounds b = forma.getBoundsInLocal();
        Node atual = forma;
        while (atual != null) {
            if (ignorarRotacaoRaizArma && atual == armaNode) {
                break;
            }
            b = atual.localToParent(b);
            if (atual == armaNode) {
                break;
            }
            atual = atual.getParent();
        }
        return b;
    }

    private static Bounds boundsRelativoA(Node descendente, Parent ancestral) {
        Bounds b = descendente.getBoundsInLocal();
        Node atual = descendente;
        while (atual != null && atual != ancestral) {
            b = atual.localToParent(b);
            atual = atual.getParent();
        }
        return b;
    }

    private static void coletarFormas(Node node, List<Shape3D> destino) {
        if (node instanceof Shape3D forma) {
            destino.add(forma);
        } else if (node instanceof Parent parent) {
            for (Node filho : parent.getChildrenUnmodifiable()) {
                coletarFormas(filho, destino);
            }
        }
    }

    private static Bounds filtrarBoundsRiserArco(List<Bounds> formas, double minY, double maxY) {
        double bx0 = Double.POSITIVE_INFINITY, by0 = Double.POSITIVE_INFINITY, bz0 = Double.POSITIVE_INFINITY;
        double bx1 = Double.NEGATIVE_INFINITY, by1 = Double.NEGATIVE_INFINITY, bz1 = Double.NEGATIVE_INFINITY;
        boolean achou = false;
        for (Bounds sb : formas) {
            if (sb.getMaxY() >= minY && sb.getMinY() <= maxY
                    && Math.min(sb.getWidth(), sb.getDepth()) >= 0.025) {
                bx0 = Math.min(bx0, sb.getMinX());
                by0 = Math.min(by0, sb.getMinY());
                bz0 = Math.min(bz0, sb.getMinZ());
                bx1 = Math.max(bx1, sb.getMaxX());
                by1 = Math.max(by1, sb.getMaxY());
                bz1 = Math.max(bz1, sb.getMaxZ());
                achou = true;
            }
        }
        return achou ? new javafx.geometry.BoundingBox(bx0, by0, bz0, bx1 - bx0, by1 - by0, bz1 - bz0) : null;
    }

    private static Bounds filtrarBoundsPorY(List<Bounds> formas, double minY, double maxY) {
        return filtrarBoundsPorYZ(formas, minY, maxY, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    private static Bounds filtrarBoundsPorZ(List<Bounds> formas, double minZ, double maxZ) {
        return filtrarBoundsPorYZ(formas, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, minZ, maxZ);
    }

    private static Bounds filtrarBoundsPorYZ(List<Bounds> formas, double minY, double maxY,
            double minZ, double maxZ) {
        double bx0 = Double.POSITIVE_INFINITY, by0 = Double.POSITIVE_INFINITY, bz0 = Double.POSITIVE_INFINITY;
        double bx1 = Double.NEGATIVE_INFINITY, by1 = Double.NEGATIVE_INFINITY, bz1 = Double.NEGATIVE_INFINITY;
        boolean achou = false;
        for (Bounds sb : formas) {
            if (sb.getMaxY() >= minY && sb.getMinY() <= maxY
                    && sb.getMaxZ() >= minZ && sb.getMinZ() <= maxZ) {
                bx0 = Math.min(bx0, sb.getMinX());
                by0 = Math.min(by0, sb.getMinY());
                bz0 = Math.min(bz0, sb.getMinZ());
                bx1 = Math.max(bx1, sb.getMaxX());
                by1 = Math.max(by1, sb.getMaxY());
                bz1 = Math.max(bz1, sb.getMaxZ());
                achou = true;
            }
        }
        return achou ? new javafx.geometry.BoundingBox(bx0, by0, bz0, bx1 - bx0, by1 - by0, bz1 - bz0) : null;
    }

    private static Bounds unirBounds(List<Bounds> formas) {
        return filtrarBoundsPorYZ(formas,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    private static double volume(Bounds b) {
        return Math.max(0.001, b.getWidth()) * Math.max(0.001, b.getHeight()) * Math.max(0.001, b.getDepth());
    }

    private static double clamp(double valor, double min, double max) {
        return Math.max(min, Math.min(max, valor));
    }

    private static String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private static boolean contemAlgum(String texto, String... trechos) {
        for (String trecho : trechos) {
            if (texto.contains(trecho)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contemPalavra(String texto, String palavra) {
        if (texto.isEmpty()) {
            return false;
        }
        String padded = " " + texto.replaceAll("[^a-z0-9]+", " ") + " ";
        return padded.contains(" " + palavra + " ");
    }
}
