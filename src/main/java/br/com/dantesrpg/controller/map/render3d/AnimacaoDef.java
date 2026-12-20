package br.com.dantesrpg.controller.map.render3d;

import java.util.Locale;
import java.util.Optional;

/**
 * Definição serializável de uma animação procedural para miniaturas 3D.
 * Todos os campos são opcionais no JSON; valores ausentes usam padrões adequados por {@link Tipo}.
 */
public final class AnimacaoDef {

    /** Primitivas de animação suportadas pelo motor 3D. */
    public enum Tipo {
        FLUTUAR,
        RESPIRAR,
        BATER_ASA,
        GIRAR,
        ORBITAR,
        BALANCAR,
        PULSAR,
        PULSAR_BRILHO,
        OLHAR,
        VIBRAR;

        public static Optional<Tipo> fromString(String valor) {
            if (valor == null || valor.isBlank()) {
                return Optional.empty();
            }
            String normalizado = valor.trim().toUpperCase(Locale.ROOT);
            for (Tipo tipo : values()) {
                if (tipo.name().equals(normalizado)) {
                    return Optional.of(tipo);
                }
            }
            return Optional.empty();
        }
    }

    private String tipo;
    private String alvo;
    private String eixo;
    private Double amplitude;
    private Double amplitudeSecundaria;
    private Double velocidade;
    private double fase;
    private double offset;
    private boolean espelhar;
    private double pivotX;
    private double pivotY;
    private double pivotZ;
    private boolean dessincronizarInstancia = true;

    public static AnimacaoDef criar(Tipo tipo, String alvo, String eixo, double amplitude, double velocidade,
            double fase, double offset, boolean espelhar) {
        AnimacaoDef def = new AnimacaoDef();
        def.tipo = tipo != null ? tipo.name() : null;
        def.alvo = alvo;
        def.eixo = eixo;
        def.amplitude = amplitude;
        def.velocidade = velocidade;
        def.fase = fase;
        def.offset = offset;
        def.espelhar = espelhar;
        return def;
    }

    public String getTipo() {
        return tipo;
    }

    public Optional<Tipo> getTipoResolvido() {
        return Tipo.fromString(tipo);
    }

    public String getAlvo() {
        return alvo;
    }

    public String getEixo() {
        return eixo;
    }

    public Double getAmplitude() {
        return amplitude;
    }

    public double getAmplitudeOuPadrao(double padrao) {
        return amplitude != null ? amplitude : padrao;
    }

    public Double getAmplitudeSecundaria() {
        return amplitudeSecundaria;
    }

    public Double getVelocidade() {
        return velocidade;
    }

    public double getVelocidadeOuPadrao(double padrao) {
        return velocidade != null ? velocidade : padrao;
    }

    public double getFase() {
        return fase;
    }

    public double getOffset() {
        return offset;
    }

    public boolean isEspelhar() {
        return espelhar;
    }

    public double getPivotX() {
        return pivotX;
    }

    public double getPivotY() {
        return pivotY;
    }

    public double getPivotZ() {
        return pivotZ;
    }

    public boolean isDessincronizarInstancia() {
        return dessincronizarInstancia;
    }
}
