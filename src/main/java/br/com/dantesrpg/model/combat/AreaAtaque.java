package br.com.dantesrpg.model.combat;

import br.com.dantesrpg.model.enums.TipoAlvo;
import java.util.List;

/** Geometria de uma área. O alcance de seleção independe do tamanho da área atingida. */
public record AreaAtaque(TipoAlvo tipoAlvo, int tamanhoArea, int alcance,
                         int anguloGraus, List<Integer> angulosDesvio, double multiplicador, int limiteAlvos) {
    public AreaAtaque(TipoAlvo tipoAlvo, int tamanhoArea, int alcance, int anguloGraus, List<Integer> angulosDesvio) {
        this(tipoAlvo, tamanhoArea, alcance, anguloGraus, angulosDesvio, 1.0, 0);
    }

    public AreaAtaque {
        angulosDesvio = List.copyOf(angulosDesvio);
    }
}
