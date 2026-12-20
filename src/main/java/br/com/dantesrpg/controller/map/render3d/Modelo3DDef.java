package br.com.dantesrpg.controller.map.render3d;

import java.util.List;
import java.util.Locale;

/** Definição serializável de uma miniatura 3D low-poly/voxel por primitivas. */
public final class Modelo3DDef {
    public static final double ALTURA_LEGENDA_PADRAO = -1.35;

    private String id;
    private List<String> aliases;
    private double escala = 1.0;
    private double alturaLegenda = ALTURA_LEGENDA_PADRAO;
    private List<Peca> pecas;
    private List<AnimacaoDef> animacoes;

    public String getId() {
        return id;
    }

    public List<String> getAliases() {
        return aliases == null ? List.of() : aliases;
    }

    public double getEscala() {
        return escala > 0.0 ? escala : 1.0;
    }

    public double getAlturaLegenda() {
        return alturaLegenda != 0.0 ? alturaLegenda : ALTURA_LEGENDA_PADRAO;
    }

    public List<Peca> getPecas() {
        return pecas == null ? List.of() : pecas;
    }

    public List<AnimacaoDef> getAnimacoes() {
        return animacoes == null ? List.of() : animacoes;
    }

    public static final class Peca {
        private String tipo;
        private String tag;
        private List<String> tags;
        private double x;
        private double y;
        private double z;
        private double w;
        private double h;
        private double d;
        private double r;
        private double rTopo;
        private double topoX;
        private double topoZ;
        private int div = 8;
        private double sx = 1.0;
        private double sy = 1.0;
        private double sz = 1.0;
        private double rx;
        private double ry;
        private double rz;
        private String ordemRotacao = "ZYX";
        private String cor;
        private boolean brilho;
        private boolean gelo;
        private List<Peca> filhos;
        private List<AnimacaoDef> animacoes;

        public String getTipo() {
            return tipo;
        }

        public String getTag() {
            return tag;
        }

        public List<String> getTags() {
            return tags == null ? List.of() : tags;
        }

        public boolean possuiTag(String alvo) {
            if (alvo == null || alvo.isBlank()) {
                return false;
            }
            String procurado = normalizarTag(alvo);
            if (tag != null && normalizarTag(tag).equals(procurado)) {
                return true;
            }
            if (tags != null) {
                for (String t : tags) {
                    if (t != null && normalizarTag(t).equals(procurado)) {
                        return true;
                    }
                }
            }
            return false;
        }

        public static String normalizarTag(String valor) {
            return valor == null ? "" : valor.trim().toLowerCase(Locale.ROOT);
        }

        public double getX() {
            return x;
        }

        public double getY() {
            return y;
        }

        public double getZ() {
            return z;
        }

        public double getW() {
            return w;
        }

        public double getH() {
            return h;
        }

        public double getD() {
            return d;
        }

        public double getR() {
            return r;
        }

        public double getRTopo() {
            return Math.max(0.0, rTopo);
        }

        public double getTopoX() {
            return topoX;
        }

        public double getTopoZ() {
            return topoZ;
        }

        public int getDiv() {
            return div > 0 ? div : 8;
        }

        public double getSx() {
            return sx > 0.0 ? sx : 1.0;
        }

        public double getSy() {
            return sy > 0.0 ? sy : 1.0;
        }

        public double getSz() {
            return sz > 0.0 ? sz : 1.0;
        }

        public double getRx() {
            return rx;
        }

        public double getRy() {
            return ry;
        }

        public double getRz() {
            return rz;
        }

        public String getOrdemRotacao() {
            return ordemRotacao == null || ordemRotacao.isBlank() ? "ZYX" : ordemRotacao;
        }

        public String getCor() {
            return cor;
        }

        public boolean isBrilho() {
            return brilho;
        }

        public boolean isGelo() {
            return gelo;
        }

        public List<Peca> getFilhos() {
            return filhos == null ? List.of() : filhos;
        }

        public List<AnimacaoDef> getAnimacoes() {
            return animacoes == null ? List.of() : animacoes;
        }
    }
}
