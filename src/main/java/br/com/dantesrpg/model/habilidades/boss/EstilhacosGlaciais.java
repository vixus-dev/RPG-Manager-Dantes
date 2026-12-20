package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter;

import java.util.List;

public final class EstilhacosGlaciais extends Habilidade {
    public EstilhacosGlaciais() {
        super("Estilhaços Glaciais",
                "Dispara dois estilhaços de 55% de dano em uma linha de largura 2 e alcance 6. "
                        + "Cada acerto aplica um acúmulo de Congelamento.",
                TipoHabilidade.ATIVA, 2, 110, 1, TipoAlvo.LINHA, 2, 0.55, 2, List.of());
    }

    @Override
    public int getAlcanceMaximo() {
        return 6;
    }

    @Override
    public boolean afetaAliados() {
        return false;
    }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        if (manager != null && alvo != null && alvo.isAtivoNoCombate() && !alvo.isProtagonista()
                && alvo.getValorPropriedade("IMUNIDADE_CONTROLE") == 0) {
            Fimbulwinter.aplicarCongelamento(alvo, manager, 1);
        }
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        // Os estilhaços aplicam Congelamento individualmente ao acertar.
    }
}
