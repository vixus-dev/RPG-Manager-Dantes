package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.combat.effects.EffectFactory;
import java.util.List;

public class WhirlwindPlus extends Habilidade {
    public WhirlwindPlus() {
        super("Whirlwind+", "Golpe de 360°, alcance 3: quatro ticks de 30% de dano, com Ruptura por 250 TU.",
                TipoHabilidade.ATIVA, 2, 120, 1, TipoAlvo.CONE, 3, 0.3, 4, List.of());
    }

    @Override public int getAnguloCone() { return 360; }
    @Override public int getAlcanceMaximo() { return 3; }
    @Override public boolean afetaAliados() { return false; }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        if (alvo == null || !alvo.isAtivoNoCombate() || manager == null) return;
        manager.getEffectProcessor().aplicarEfeito(alvo,
                EffectFactory.criarEfeito("Ruptura (Cura/Defesa Reduzida)", 250, 0));
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        // Dano e Ruptura pertencem aos acertos confirmados do pipeline padrão.
    }
}
