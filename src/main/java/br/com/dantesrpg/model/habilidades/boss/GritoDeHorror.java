package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.util.ContratoDeVida;
import br.com.dantesrpg.model.util.ContratoDeVidaUtils;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import br.com.dantesrpg.model.util.Maldicao;
import br.com.dantesrpg.model.util.MaldicaoUtils;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class GritoDeHorror extends Habilidade {
    public GritoDeHorror() {
        super("Grito de HORROR", "Purifica aliados, concede 20% de redução de dano recebido e de TU de habilidades por 300 TU. "
                        + "Todos os jogadores recebem contrato de 10% do HP máximo e 10% de Maldição por 300 TU, além de 10 acúmulos de Corrupção.",
                TipoHabilidade.ATIVA, 0, 100, 1, TipoAlvo.EQUIPE, 99, 0, 0, List.of());
    }

    @Override public boolean afetaInimigos() { return false; }
    @Override public boolean afetaAliados() { return true; }
    @Override public boolean afetaSiMesmo() { return true; }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        if (conjurador == null || !conjurador.isAtivoNoCombate() || manager == null) return;
        List<Personagem> combatentes = estado == null ? List.of(conjurador)
                : new java.util.ArrayList<>(estado.getCombatentes());
        for (Personagem alvo : combatentes) {
            if (alvo == null || !alvo.isAtivoNoCombate()) continue;
            if (Objects.equals(conjurador.getFaccao(), alvo.getFaccao())) {
                purificarAliado(alvo);
                manager.getEffectProcessor().aplicarEfeito(alvo, new Efeito(getNome(), TipoEfeito.BUFF, 300,
                        Map.of("REDUCAO_DANO_MODIFICADOR", 0.20, "REDUCAO_TU_HABILIDADES", 0.20), 0, 0));
            } else if ("JOGADOR".equals(alvo.getFaccao()) && !alvo.isProtagonista()) {
                double valorContrato = alvo.getVidaMaxima() * 0.10;
                ContratoDeVidaUtils.adicionarContrato(alvo, new ContratoDeVida(getNome(), valorContrato, 300, false));
                MaldicaoUtils.adicionarMaldicao(alvo, new Maldicao(getNome(), 0.10, 300, false));
                if (alvo.isAtivoNoCombate()) {
                    manager.getEffectProcessor().aplicarEfeito(alvo, CorrupcaoUtils.criarEfeito(10));
                }
            }
        }
    }

    private void purificarAliado(Personagem aliado) {
        List<String> negativos = aliado.getEfeitosAtivos().values().stream()
                .filter(efeito -> efeito.getTipo() == TipoEfeito.DEBUFF || efeito.getTipo() == TipoEfeito.DOT)
                .map(Efeito::getNome).toList();
        negativos.forEach(aliado::removerEfeito);
        MaldicaoUtils.purificarMaldicoes(aliado);
    }
}
