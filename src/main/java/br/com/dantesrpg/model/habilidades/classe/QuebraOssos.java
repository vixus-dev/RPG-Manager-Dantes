package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.enums.TipoHabilidade;
import java.util.Collections;
import java.util.HashMap; // Import necessário
import java.util.List;
import java.util.Map; // Import necessário

public class QuebraOssos extends Habilidade {
	private final boolean evoluida;
	private String modo = "Individual";

	public QuebraOssos() {
		this(false);
	}

	public QuebraOssos(boolean evoluida) {
		super("Quebra Ossos", // Nome
				evoluida ? "Individual: 225% de dano. Área circular de raio 2: 157,5% de dano. Reduz a defesa dos alvos por 250 TU."
						: "Causa 225% de dano e reduz a armadura do alvo por 250 TU.",
				TipoHabilidade.ATIVA, 3, // Custo de Mana
				125, // Custo de TU
				5, // Nível Necessário
				TipoAlvo.INDIVIDUAL, 2.25, // Multiplicador de Dano (225%)
				1, // Ticks de Dano
				Collections.emptyList());
		this.evoluida = evoluida;
	}

	public void setOpcaoSelecionada(String opcao) {
		if (evoluida && ("Área".equals(opcao) || "Individual".equals(opcao))) modo = opcao;
	}
	public boolean isArea() { return evoluida && "Área".equals(modo); }
	@Override public List<String> getOpcoesSelection() { return evoluida ? List.of("Individual", "Área") : null; }
	@Override public TipoAlvo getTipoAlvo() { return isArea() ? TipoAlvo.AREA_CIRCULAR : TipoAlvo.INDIVIDUAL; }
	@Override public TipoAlvo getTipoAlvoEfetivo() { return getTipoAlvo(); }
	@Override public int getTamanhoArea() { return isArea() ? 5 : 0; }
	@Override public double getMultiplicadorDeDano() { return isArea() ? 2.25 * 0.70 : 2.25; }
	@Override public boolean afetaAliados() { return !isArea(); }

	@Override
	public int getAlcanceMaximo() {
		return 2;
	}

	@Override
	public void executar(Personagem conjurador, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
		if (alvos == null || alvos.isEmpty()) return;
		List<Personagem> atingidos = isArea() ? alvos : alvos.subList(0, 1);
		for (Personagem alvo : atingidos) {
			if (alvo == null || !alvo.isVivo()) continue;
			Map<String, Double> modificadores = new HashMap<>();
			modificadores.put("REDUCAO_DANO_MODIFICADOR", -0.30);
			Efeito debuff = new Efeito("Armadura Quebrada", TipoEfeito.DEBUFF, 250, modificadores, 0, 0);
			manager.getEffectProcessor().aplicarEfeito(alvo, debuff);
			alvo.recalcularAtributosEstatisticas();
		}
	}
}
