package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.List;
import java.util.Map;

public class RotacionarPlus extends Habilidade {
    public RotacionarPlus() {
        super("Rotacionar+", "Cone de 135°, alcance 6: 140% de dano. Reduz armadura e dano causado em 40% por 250 TU.",
                TipoHabilidade.ATIVA, 1, 80, 1, TipoAlvo.CONE, 6, 1.4, 1, List.of());
    }

    @Override public int getAnguloCone() { return 135; }
    @Override public int getAlcanceMaximo() { return 6; }
    @Override public boolean afetaAliados() { return false; }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        if (alvo == null || !alvo.isAtivoNoCombate() || manager == null) return;
        manager.getEffectProcessor().aplicarEfeito(alvo, new Efeito(getNome(), TipoEfeito.DEBUFF, 250,
                Map.of("BONUS_ARMADURA_PERCENTUAL", -0.40, "DANO_BONUS_PERCENTUAL", -0.40), 0, 0));
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        // Dano e efeitos pertencem aos acertos confirmados do pipeline padrão.
    }
}
