package br.com.dantesrpg.model.habilidades.boss;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import java.util.List;

/** Os nomes enigmáticos são os IDs de conteúdo fornecidos para o Leviathan Alter. */
public class AtaqueCorruptor extends Habilidade {
    private final boolean multiplos;

    public AtaqueCorruptor(boolean multiplos) {
        super(multiplos ? "????+" : "????",
                "Dez ticks de 10% de dano, com um acúmulo de Corrupção por acerto."
                        + (multiplos ? " Atinge até três alvos." : " Atinge um alvo."),
                TipoHabilidade.ATIVA, 0, multiplos ? 75 : 50, 1,
                multiplos ? TipoAlvo.MULTIPLOS : TipoAlvo.INDIVIDUAL, 0, 0.1, 10, List.of());
        this.multiplos = multiplos;
    }

    @Override public int getAlcanceMaximo() { return 8; }
    @Override public int getNumeroDeAlvos() { return multiplos ? 3 : 1; }
    @Override public boolean afetaAliados() { return false; }

    @Override
    public void onAcerto(Personagem conjurador, Personagem alvo, EstadoCombate estado, CombatManager manager) {
        if (alvo == null || !alvo.isAtivoNoCombate() || manager == null) return;
        manager.getEffectProcessor().aplicarEfeito(alvo, CorrupcaoUtils.criarEfeito(1));
    }

    @Override
    public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
        // Cada tick confirmado aplica seu próprio acúmulo em onAcerto.
    }
}
