package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import java.util.List;

public class BaforadaSombria extends Habilidade {
    public BaforadaSombria() {
        super("Baforada sombria", "Linha de largura 3 e alcance 8: dez ticks de 20% de dano, com Congelamento e Corrupção por acerto.",
                TipoHabilidade.ATIVA, 2, 80, 1, TipoAlvo.LINHA, 3, 0.2, 10, List.of());
    }

    @Override public int getAlcanceMaximo() { return 8; }
    @Override public boolean afetaAliados() { return false; }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        if (alvo == null || !alvo.isAtivoNoCombate() || manager == null) return;
        if (!alvo.isProtagonista() && alvo.getValorPropriedade("IMUNIDADE_CONTROLE") == 0) {
            Fimbulwinter.aplicarCongelamento(alvo, manager, 1);
        }
        manager.getEffectProcessor().aplicarEfeito(alvo, CorrupcaoUtils.criarEfeito(1));
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        // Cada tick confirmado aplica seus próprios efeitos em onAcerto.
    }
}
