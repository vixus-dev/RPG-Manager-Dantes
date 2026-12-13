package br.com.dantesrpg.model.habilidades.classe;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.*;
import java.util.*;

public class Bencao extends Habilidade {
	private final boolean evoluida;

	public Bencao() {
		this(false);
	}

	public Bencao(boolean evoluida) {
		super("Bênção", evoluida
				? "Abençoa aliados em uma área 5x5 e reduz em 1 o Pecado de cada alvo. Escolha Poder (+30% de dano), Rapidez (+3 de movimento e -25 TU), Vida (escudo de 25% da vida máxima) ou Fé (+25 de armadura). Os efeitos duram 250 TU."
				: "Escolha um buff para um aliado.",
				TipoHabilidade.ATIVA, 2, 120, 5,
				evoluida ? TipoAlvo.AREA_QUADRADA : TipoAlvo.INDIVIDUAL, evoluida ? 5 : 0, 0.0, 0,
				Collections.emptyList());
		this.evoluida = evoluida;
	}

	public boolean isEvoluida() {
		return evoluida;
	}

	@Override
	public int getAlcanceMaximo() {
		return 5;
	}

	@Override
	public boolean afetaInimigos() { return false; }

	@Override
	public boolean afetaAliados() { return true; }

	@Override
	public boolean afetaSiMesmo() { return true; }

	@Override
	public List<String> getOpcoesSelection() {
		return Arrays.asList("Poder", "Rapidez", "Vida", "Fé");
	}

	public void executarComEscolha(List<Personagem> alvos, String escolha) {
		if (alvos == null || alvos.isEmpty()) return;
		List<Personagem> atingidos = evoluida ? alvos : alvos.subList(0, 1);
		for (Personagem alvo : atingidos) aplicarBuff(alvo, escolha);
	}

	public void executarComEscolha(Personagem alvo, String escolha) {
		if (alvo != null) aplicarBuff(alvo, escolha);
	}

	private void aplicarBuff(Personagem alvo, String escolha) {
		if (alvo == null || escolha == null || !getOpcoesSelection().contains(escolha)) return;

		if (evoluida) {
			alvo.setPecado(alvo.getPecado() - 1);
		}
		Map<String, Double> mods = new HashMap<>();
		String nomeBuff = "Bênção Maior: " + escolha;

		switch (escolha) {
		case "Poder":
			mods.put("DANO_BONUS_PERCENTUAL", 0.30);
			break;
		case "Rapidez":
			alvo.setContadorTU(Math.max(0, alvo.getContadorTU() - 25));
			mods.put("MOVIMENTO", 3.0);
			break;
		case "Vida":
			alvo.adicionarEscudoNormal((int) (alvo.getVidaMaxima() * 0.25));
			break;
		case "Fé":
			mods.put("ARMADURA_TOTAL", 25.0);
			break;
		}

		// Cria efeito
		Efeito buff = new Efeito(nomeBuff, TipoEfeito.BUFF, 250, mods, 0, 0);
		alvo.adicionarEfeito(buff);

		System.out.println(">>> Bênção em " + alvo.getNome() + ": " + nomeBuff);
		alvo.recalcularAtributosEstatisticas();
	}

	// Mantém o executar padrão vazio ou chamando um default caso algo dê errado
	@Override
	public void executar(Personagem c, List<Personagem> alvos, EstadoCombate estado, CombatManager manager) {
	}
}
