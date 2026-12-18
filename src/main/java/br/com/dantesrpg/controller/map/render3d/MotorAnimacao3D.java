package br.com.dantesrpg.controller.map.render3d;

import javafx.geometry.Point3D;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Shape3D;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Transform;
import javafx.scene.transform.Translate;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Motor compartilhado de animação procedural para miniaturas 3D em JavaFX.
 *
 * <p>Um único {@code MotorAnimacao3D} por viewport ({@link RenderizadorMapa3D} ou
 * {@link br.com.dantesrpg.controller.editor.Visualizador3D}) atualiza todos os canais
 * pré-alocados sem criar {@code Timeline}/{@code AnimationTimer} por miniatura e sem
 * alocar objetos por quadro.
 */
public final class MotorAnimacao3D {
    public static final String CHAVE_CANAIS = "dantesrpg.animacao3d.canais";
    private static final double TAU = Math.PI * 2.0;

    /** Canal pré-alocado ligado diretamente a um {@link Transform} ou {@link PhongMaterial}. */
    public interface Canal {
        void atualizar(double tempoSegundos, double deslocamentoInstanciaSegundos);

        void resetar();
    }

    /** Alvo de brilho isolado por {@link Shape3D} ou grupo de formas com mesmo material base. */
    public static final class SlotMaterialBrilho {
        private final PhongMaterial material;
        private final Color diffuseBase;
        private final Color specularBase;
        private final Color diffusePico;
        private double ultimoFator = -1.0;

        public SlotMaterialBrilho(Shape3D forma) {
            this(forma != null && forma.getMaterial() instanceof PhongMaterial pm ? pm : null);
            if (forma != null) {
                forma.setMaterial(this.material);
            }
        }

        public SlotMaterialBrilho(PhongMaterial base) {
            PhongMaterial original = base != null ? base : new PhongMaterial(Color.web("#9aa3ad"));
            Color diff = original.getDiffuseColor() != null ? original.getDiffuseColor() : Color.web("#9aa3ad");
            Color spec = original.getSpecularColor() != null ? original.getSpecularColor() : Color.color(0.22, 0.22, 0.22);

            PhongMaterial clone = new PhongMaterial(diff);
            clone.setSpecularColor(spec);
            clone.setSpecularPower(original.getSpecularPower());
            clone.setDiffuseMap(original.getDiffuseMap());
            clone.setSpecularMap(original.getSpecularMap());
            clone.setBumpMap(original.getBumpMap());
            clone.setSelfIlluminationMap(original.getSelfIlluminationMap());

            this.material = clone;
            this.diffuseBase = diff;
            this.specularBase = spec;
            this.diffusePico = diff.deriveColor(0.0, 1.1, 1.45, 1.0).interpolate(Color.WHITE, 0.45);
        }

        public PhongMaterial getMaterial() {
            return material;
        }

        public void aplicarFator(double fator) {
            double f = clamp01(fator);
            if (Math.abs(f - ultimoFator) < 1e-3) {
                return;
            }
            ultimoFator = f;
            material.setDiffuseColor(diffuseBase.interpolate(diffusePico, f));
            material.setSpecularColor(specularBase.interpolate(Color.WHITE, clamp01(0.30 + 0.70 * f)));
        }

        public void resetar() {
            ultimoFator = -1.0;
            material.setDiffuseColor(diffuseBase);
            material.setSpecularColor(specularBase);
        }
    }

    private record Registro(Node figura, List<Canal> canais, double deslocamentoInstanciaSegundos) {
    }

    private final List<Registro> registros = new ArrayList<>();
    private final Map<Node, Registro> porFigura = new IdentityHashMap<>();
    private double tempoSegundos;

    /**
     * Registra uma figura construída por {@link FabricaMiniatura3D} caso possua canais de animação.
     *
     * @param figura raiz devolvida pela fábrica
     * @param sementeInstanciaSegundos deslocamento de tempo para dessincronizar múltiplas instâncias
     */
    @SuppressWarnings("unchecked")
    public void registrar(Node figura, double sementeInstanciaSegundos) {
        if (figura == null || porFigura.containsKey(figura)) {
            return;
        }
        Object valor = figura.getProperties().get(CHAVE_CANAIS);
        if (!(valor instanceof List<?> lista) || lista.isEmpty()) {
            return;
        }
        List<Canal> canais = new ArrayList<>(lista.size());
        for (Object item : lista) {
            if (item instanceof Canal c) {
                canais.add(c);
            }
        }
        if (canais.isEmpty()) {
            return;
        }
        Registro registro = new Registro(figura, List.copyOf(canais), sementeInstanciaSegundos);
        porFigura.put(figura, registro);
        registros.add(registro);
    }

    /** Remove e reseta os canais de uma figura removida ou reconstruída. */
    public void remover(Node figura) {
        if (figura == null) {
            return;
        }
        Registro removido = porFigura.remove(figura);
        if (removido != null) {
            registros.remove(removido);
            for (int i = 0; i < removido.canais().size(); i++) {
                removido.canais().get(i).resetar();
            }
        }
    }

    public boolean temAnimacoes() {
        return !registros.isEmpty();
    }

    public int getQuantidadeRegistros() {
        return registros.size();
    }

    public double getTempoSegundos() {
        return tempoSegundos;
    }

    /** Avança o relógio interno e atualiza todas as figuras registradas visíveis. */
    public void avancar(double dtSegundos) {
        if (dtSegundos > 0.0) {
            tempoSegundos += dtSegundos;
        }
        if (registros.isEmpty()) {
            return;
        }
        for (int i = 0; i < registros.size(); i++) {
            Registro reg = registros.get(i);
            if (!estaVisivel(reg.figura())) {
                continue;
            }
            List<Canal> canais = reg.canais();
            for (int j = 0; j < canais.size(); j++) {
                canais.get(j).atualizar(tempoSegundos, reg.deslocamentoInstanciaSegundos());
            }
        }
    }

    private static boolean estaVisivel(Node no) {
        for (Node atual = no; atual != null; atual = atual.getParent()) {
            if (!atual.isVisible()) {
                return false;
            }
        }
        return true;
    }

    /** Avalia todas as figuras exatamente em {@code tempoAlvoSegundos} (útil para testes). */
    public void aplicarTempo(double tempoAlvoSegundos) {
        tempoSegundos = Math.max(0.0, tempoAlvoSegundos);
        for (int i = 0; i < registros.size(); i++) {
            Registro reg = registros.get(i);
            List<Canal> canais = reg.canais();
            for (int j = 0; j < canais.size(); j++) {
                canais.get(j).atualizar(tempoSegundos, reg.deslocamentoInstanciaSegundos());
            }
        }
    }

    /** Restaura todas as transformações/materiais animados para a pose de repouso (t = 0 neutro). */
    public void resetar() {
        tempoSegundos = 0.0;
        for (int i = 0; i < registros.size(); i++) {
            List<Canal> canais = registros.get(i).canais();
            for (int j = 0; j < canais.size(); j++) {
                canais.get(j).resetar();
            }
        }
    }

    /** Remove todos os registros (usar ao limpar ou fechar a cena). */
    public void limpar() {
        resetar();
        registros.clear();
        porFigura.clear();
    }

    /** Calcula semente estável em [0, 13.7) segundos a partir da identidade do objeto. */
    public static double sementePorInstancia(Object instancia) {
        if (instancia == null) {
            return 0.0;
        }
        int hash = System.identityHashCode(instancia) * 0x9E3779B9;
        return ((hash >>> 1) % 1370) / 100.0;
    }

    /**
     * Cria um canal ligado ao {@code alvo} inserindo transforms na ordem correta:
     * {@code T_anim (índice 0, espaço do pai) -> R_estática -> R_anim -> S_anim (espaço local)}.
     */
    static Canal criarCanal(Node alvo, AnimacaoDef def, List<SlotMaterialBrilho> slotsBrilho) {
        if (alvo == null || def == null) {
            return null;
        }
        AnimacaoDef.Tipo tipo = def.getTipoResolvido().orElse(null);
        if (tipo == null) {
            return null;
        }
        return switch (tipo) {
            case FLUTUAR -> criarFlutuar(alvo, def);
            case RESPIRAR -> criarRespirar(alvo, def);
            case BATER_ASA -> criarOscilacaoRotacao(alvo, def, "Z", 18.0, 1.4);
            case BALANCAR -> criarOscilacaoRotacao(alvo, def, "Z", 8.0, 0.6);
            case GIRAR -> criarGirar(alvo, def);
            case ORBITAR -> criarOrbitar(alvo, def);
            case PULSAR -> criarPulsar(alvo, def);
            case PULSAR_BRILHO -> criarPulsarBrilho(def, slotsBrilho);
            case OLHAR -> criarOlhar(alvo, def);
            case VIBRAR -> criarVibrar(alvo, def);
        };
    }

    private static Canal criarFlutuar(Node alvo, AnimacaoDef def) {
        Translate tr = inserirTranslacaoPreRotacao(alvo);
        String eixo = normalizarEixo(def.getEixo(), "Y");
        boolean ex = eixo.indexOf('X') >= 0;
        boolean ey = eixo.indexOf('Y') >= 0 || (!ex && eixo.indexOf('Z') < 0);
        boolean ez = eixo.indexOf('Z') >= 0;
        double amp = def.getAmplitudeOuPadrao(0.045);
        double vel = def.getVelocidadeOuPadrao(0.55);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double v = sinal * (offset + amp * Math.sin(TAU * vel * tempo + faseRad));
                if (ex) tr.setX(v);
                if (ey) tr.setY(v);
                if (ez) tr.setZ(v);
            }

            @Override
            public void resetar() {
                tr.setX(0.0);
                tr.setY(0.0);
                tr.setZ(0.0);
            }
        };
    }

    private static Canal criarOrbitar(Node alvo, AnimacaoDef def) {
        Translate tr = inserirTranslacaoPreRotacao(alvo);
        String plano = normalizarEixo(def.getEixo(), "XZ");
        double r1 = def.getAmplitudeOuPadrao(0.25);
        double r2 = def.getAmplitudeSecundaria() != null ? def.getAmplitudeSecundaria() : r1;
        double vel = def.getVelocidadeOuPadrao(90.0);
        double faseGraus = def.getFase() + def.getOffset();
        double dir = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();
        boolean planoXY = plano.contains("X") && plano.contains("Y") && !plano.contains("Z");
        boolean planoYZ = plano.contains("Y") && plano.contains("Z") && !plano.contains("X");

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double ang = Math.toRadians((vel * tempo) * dir + faseGraus);
                double a = r1 * Math.cos(ang);
                double b = r2 * Math.sin(ang);
                if (planoXY) {
                    tr.setX(a);
                    tr.setY(b);
                } else if (planoYZ) {
                    tr.setY(a);
                    tr.setZ(b);
                } else {
                    tr.setX(a);
                    tr.setZ(b);
                }
            }

            @Override
            public void resetar() {
                tr.setX(0.0);
                tr.setY(0.0);
                tr.setZ(0.0);
            }
        };
    }

    private static Canal criarVibrar(Node alvo, AnimacaoDef def) {
        Translate tr = inserirTranslacaoPreRotacao(alvo);
        String eixo = normalizarEixo(def.getEixo(), "XZ");
        boolean ex = eixo.indexOf('X') >= 0;
        boolean ey = eixo.indexOf('Y') >= 0;
        boolean ez = eixo.indexOf('Z') >= 0;
        if (!ex && !ey && !ez) {
            ex = true;
            ez = true;
        }
        boolean finalX = ex, finalY = ey, finalZ = ez;
        double amp = def.getAmplitudeOuPadrao(0.008);
        double vel = def.getVelocidadeOuPadrao(10.0);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                if (finalX) {
                    tr.setX(sinal * (offset + amp * Math.sin(TAU * vel * tempo + faseRad)));
                }
                if (finalY) {
                    tr.setY(sinal * (offset + amp * Math.cos(TAU * vel * 1.37 * tempo + faseRad + 0.9)));
                }
                if (finalZ) {
                    tr.setZ(sinal * (offset + amp * Math.sin(TAU * vel * 1.73 * tempo + faseRad + 2.1)));
                }
            }

            @Override
            public void resetar() {
                tr.setX(0.0);
                tr.setY(0.0);
                tr.setZ(0.0);
            }
        };
    }

    private static Canal criarOscilacaoRotacao(Node alvo, AnimacaoDef def, String eixoPadrao, double ampPadrao, double velPadrao) {
        Point3D vetorEixo = resolverVetorEixo(normalizarEixo(def.getEixo(), eixoPadrao));
        Rotate rot = inserirRotacaoPosStatic(alvo, vetorEixo, def.getPivotX(), def.getPivotY(), def.getPivotZ());
        double amp = def.getAmplitudeOuPadrao(ampPadrao);
        double vel = def.getVelocidadeOuPadrao(velPadrao);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                rot.setAngle(sinal * (offset + amp * Math.sin(TAU * vel * tempo + faseRad)));
            }

            @Override
            public void resetar() {
                rot.setAngle(0.0);
            }
        };
    }

    private static Canal criarGirar(Node alvo, AnimacaoDef def) {
        Point3D vetorEixo = resolverVetorEixo(normalizarEixo(def.getEixo(), "Y"));
        Rotate rot = inserirRotacaoPosStatic(alvo, vetorEixo, def.getPivotX(), def.getPivotY(), def.getPivotZ());
        double vel = def.getVelocidadeOuPadrao(45.0);
        double offset = def.getOffset();
        double faseGraus = def.getFase();
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double ang = (sinal * (offset + vel * tempo + faseGraus)) % 360.0;
                rot.setAngle(ang);
            }

            @Override
            public void resetar() {
                rot.setAngle(0.0);
            }
        };
    }

    private static Canal criarOlhar(Node alvo, AnimacaoDef def) {
        String eixoStr = normalizarEixo(def.getEixo(), "Y");
        Point3D eixoPrimario = resolverVetorEixo(eixoStr);
        Point3D eixoSecundario = "X".equals(eixoStr) ? Rotate.Y_AXIS : Rotate.X_AXIS;
        Rotate rotPrim = inserirRotacaoPosStatic(alvo, eixoPrimario, def.getPivotX(), def.getPivotY(), def.getPivotZ());

        double amp = def.getAmplitudeOuPadrao(10.0);
        double ampSec = def.getAmplitudeSecundaria() != null ? def.getAmplitudeSecundaria() : amp * 0.35;
        Rotate rotSec = Math.abs(ampSec) > 1e-6
                ? inserirRotacaoPosStatic(alvo, eixoSecundario, def.getPivotX(), def.getPivotY(), def.getPivotZ())
                : null;
        double vel = def.getVelocidadeOuPadrao(0.28);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double w = TAU * vel * tempo + faseRad;
                double ang1 = sinal * (offset + amp * (0.7 * Math.sin(w) + 0.3 * Math.sin(w * 2.3 + 1.1)));
                rotPrim.setAngle(ang1);
                if (rotSec != null) {
                    rotSec.setAngle(sinal * (ampSec * Math.sin(w * 1.7 + 0.6)));
                }
            }

            @Override
            public void resetar() {
                rotPrim.setAngle(0.0);
                if (rotSec != null) {
                    rotSec.setAngle(0.0);
                }
            }
        };
    }

    private static Canal criarRespirar(Node alvo, AnimacaoDef def) {
        Scale sc = inserirEscalaLocal(alvo, def.getPivotX(), def.getPivotY(), def.getPivotZ());
        String eixo = normalizarEixo(def.getEixo(), "Y");
        boolean uniforme = eixo.equals("XYZ") || (eixo.contains("X") && eixo.contains("Y") && eixo.contains("Z"));
        boolean ex = eixo.indexOf('X') >= 0;
        boolean ey = eixo.indexOf('Y') >= 0 || (!ex && eixo.indexOf('Z') < 0);
        boolean ez = eixo.indexOf('Z') >= 0;

        double amp = def.getAmplitudeOuPadrao(0.035);
        double ampSec = def.getAmplitudeSecundaria() != null
                ? def.getAmplitudeSecundaria()
                : (uniforme ? amp : -amp * 0.25);
        double vel = def.getVelocidadeOuPadrao(0.45);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double s = Math.sin(TAU * vel * tempo + faseRad) * sinal;
                double p = offset + amp * s;
                double q = offset + ampSec * s;
                sc.setX(Math.max(0.05, 1.0 + (ex ? p : q)));
                sc.setY(Math.max(0.05, 1.0 + (ey ? p : q)));
                sc.setZ(Math.max(0.05, 1.0 + (ez ? p : q)));
            }

            @Override
            public void resetar() {
                sc.setX(1.0);
                sc.setY(1.0);
                sc.setZ(1.0);
            }
        };
    }

    private static Canal criarPulsar(Node alvo, AnimacaoDef def) {
        Scale sc = inserirEscalaLocal(alvo, def.getPivotX(), def.getPivotY(), def.getPivotZ());
        String eixo = normalizarEixo(def.getEixo(), "XYZ");
        boolean ex = eixo.indexOf('X') >= 0;
        boolean ey = eixo.indexOf('Y') >= 0;
        boolean ez = eixo.indexOf('Z') >= 0;
        if (!ex && !ey && !ez) {
            ex = true;
            ey = true;
            ez = true;
        }
        boolean finalX = ex, finalY = ey, finalZ = ez;
        double amp = def.getAmplitudeOuPadrao(0.08);
        double vel = def.getVelocidadeOuPadrao(0.8);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double f = Math.max(0.05, 1.0 + offset + amp * Math.sin(TAU * vel * tempo + faseRad) * sinal);
                if (finalX) sc.setX(f);
                if (finalY) sc.setY(f);
                if (finalZ) sc.setZ(f);
            }

            @Override
            public void resetar() {
                sc.setX(1.0);
                sc.setY(1.0);
                sc.setZ(1.0);
            }
        };
    }

    private static Canal criarPulsarBrilho(AnimacaoDef def, List<SlotMaterialBrilho> slots) {
        if (slots == null || slots.isEmpty()) {
            return null;
        }
        List<SlotMaterialBrilho> copiaSlots = List.copyOf(slots);
        double amp = def.getAmplitudeOuPadrao(0.65);
        double vel = def.getVelocidadeOuPadrao(0.85);
        double offset = def.getOffset();
        double faseRad = Math.toRadians(def.getFase());
        double sinal = def.isEspelhar() ? -1.0 : 1.0;
        boolean dessinc = def.isDessincronizarInstancia();

        return new Canal() {
            @Override
            public void atualizar(double t, double dInst) {
                double tempo = dessinc ? t + dInst : t;
                double onda = 0.5 + 0.5 * Math.sin(TAU * vel * tempo + faseRad) * sinal;
                double fator = offset + amp * onda;
                for (int i = 0; i < copiaSlots.size(); i++) {
                    copiaSlots.get(i).aplicarFator(fator);
                }
            }

            @Override
            public void resetar() {
                for (int i = 0; i < copiaSlots.size(); i++) {
                    copiaSlots.get(i).resetar();
                }
            }
        };
    }

    private static Translate inserirTranslacaoPreRotacao(Node alvo) {
        Translate tr = new Translate(0.0, 0.0, 0.0);
        alvo.getTransforms().add(0, tr);
        return tr;
    }

    private static Rotate inserirRotacaoPosStatic(Node alvo, Point3D eixo, double px, double py, double pz) {
        Rotate rot = new Rotate(0.0, px, py, pz, eixo);
        List<Transform> lista = alvo.getTransforms();
        int indiceEscala = lista.size();
        while (indiceEscala > 0 && lista.get(indiceEscala - 1) instanceof Scale) {
            indiceEscala--;
        }
        lista.add(indiceEscala, rot);
        return rot;
    }

    private static Scale inserirEscalaLocal(Node alvo, double px, double py, double pz) {
        Scale sc = new Scale(1.0, 1.0, 1.0, px, py, pz);
        alvo.getTransforms().add(sc);
        return sc;
    }

    private static String normalizarEixo(String eixo, String padrao) {
        if (eixo == null || eixo.isBlank()) {
            return padrao;
        }
        return eixo.trim().toUpperCase(Locale.ROOT);
    }

    private static Point3D resolverVetorEixo(String eixo) {
        return switch (eixo) {
            case "X" -> Rotate.X_AXIS;
            case "Z" -> Rotate.Z_AXIS;
            default -> Rotate.Y_AXIS;
        };
    }

    private static double clamp01(double valor) {
        return Math.max(0.0, Math.min(1.0, valor));
    }
}
