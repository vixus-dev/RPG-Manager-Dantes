package br.com.dantesrpg.model.combat;

import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.items.equipamentos.EfeitoOnHit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Um modo selecionado por ação. Cada área do modo usa o mesmo ponto de mira. */
public record ModoAtaqueArma(String id, String nome, String descricao, int custoTU, int custoMana,
                            List<AreaAtaque> areas, double multiplicador, int numeroAlvos,
                            boolean permiteRepetirAlvo, boolean legado, boolean herdarEfeitos,
                            Map<String, Double> efeitos) {
    public ModoAtaqueArma {
        areas = List.copyOf(areas);
        efeitos = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(efeitos));
    }

    /** Um efeito local com o mesmo nome substitui a chance herdada, inclusive quando é zero. */
    public List<EfeitoOnHit> efeitosResolvidos(Arma arma) {
        Map<String, Double> chances = new LinkedHashMap<>();
        if (herdarEfeitos) {
            for (EfeitoOnHit efeito : arma.getEfeitosOnHit()) chances.put(efeito.getNome(), efeito.getChance());
        }
        chances.putAll(efeitos);
        return chances.entrySet().stream().filter(e -> e.getValue() > 0)
                .map(e -> new EfeitoOnHit(e.getKey(), e.getValue())).toList();
    }

    public static ModoAtaqueArma legado(Arma arma, boolean alternativo) {
        var desvios = "cadete Estelar".equalsIgnoreCase(arma.getNome()) ? List.of(-30, 0, 30) : List.of(0);
        if (alternativo) {
            var area = new AreaAtaque(arma.getTipoAlvoAtaqueAlternativoBasico(), arma.getTamanhoAreaAtaqueAlternativoBasico(),
                    arma.getAlcanceAtaqueAlternativoBasico(), arma.getAnguloAtaqueAlternativoBasico(), desvios);
            return new ModoAtaqueArma("alternativo", arma.getNomeAtaqueAlternativoBasico(),
                    arma.getDescricaoAtaqueAlternativoBasico(), (int) (arma.getCustoTU() * arma.getCustoTUMultiplierAtaqueAlternativo()),
                    0, List.of(area), arma.getMultiplicadorAtaqueAlternativoBasico(), arma.getNumeroAlvosAtaqueAlternativoBasico(),
                    arma.isAtaqueAlternativoPermiteRepetirAlvo(), true, true, Map.of());
        }
        var area = new AreaAtaque(arma.getTipoAlvo(), arma.getTamanhoArea(), arma.getAlcance(), arma.getAnguloCone(), desvios);
        return new ModoAtaqueArma("principal", "Ataque Básico", "", arma.getCustoTU(), 0,
                List.of(area), 1.0, 1, true, true, true, Map.of());
    }
}
