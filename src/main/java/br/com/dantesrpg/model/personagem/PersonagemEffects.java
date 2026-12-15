package br.com.dantesrpg.model.personagem;

import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.util.CorrupcaoUtils;
import br.com.dantesrpg.model.util.LadinoUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Gerencia efeitos ativos (buffs, debuffs, DoTs) de um Personagem.
 * Lógica de imunidade, acúmulo de Sono/Charm, controle mental e expiração.
 */
public class PersonagemEffects {

	private final Personagem personagem;

	public PersonagemEffects(Personagem personagem) {
		this.personagem = personagem;
	}

	// ========== CONSULTA ==========

	public Map<String, Efeito> getEfeitosAtivos() {
		Map<String, Efeito> mapa = personagem.getEfeitosAtivosMutavel();
		return mapa != null ? Collections.unmodifiableMap(mapa) : Collections.emptyMap();
	}

	// ========== ADICIONAR EFEITO ==========

	public void adicionarEfeito(Efeito efeito) {
		adicionarEfeito(efeito, null, null);
	}

	public void adicionarEfeito(Efeito efeito, EstadoCombate estado, CombatManager manager) {
		Map<String, Efeito> efeitosAtivos = personagem.getEfeitosAtivosMutavel();
		if (efeito == null || efeitosAtivos == null)
			return;

		if (CorrupcaoUtils.NOME.equals(efeito.getNome())) {
			Efeito ativo = efeitosAtivos.get(CorrupcaoUtils.NOME);
			if (ativo == null) {
				ativo = CorrupcaoUtils.criarEfeito(1);
				ativo.setStacks(0);
				efeitosAtivos.put(CorrupcaoUtils.NOME, ativo);
			}
			CorrupcaoUtils.acumular(personagem, ativo, Math.max(1, efeito.getStacks()));
			if (personagem.getRaca() != null) personagem.getRaca().onEffectUpdate(personagem, ativo, true);
			return;
		}

		// Imunidade DoT
		if (efeito.getTipo() == TipoEfeito.DOT) {
			if (efeitosAtivos.containsKey("Bênção da Vigília") || efeitosAtivos.containsKey("JACKPOT!")) {
				System.out.println(">>> IMUNIDADE! " + personagem.getNome() + " resistiu ao efeito [" + efeito.getNome() + "].");
				return;
			}
		}

		// Lógica especial: Sono
		if (efeito.getNome().equalsIgnoreCase("Sono")) {
			processarSono(efeitosAtivos);
			return;
		}

		// Lógica especial: Presságio (acúmulos recalculam -5 armadura até 100 e +0,5% cura até 50%)
		if ("Presságio".equals(efeito.getNome())) {
			processarPressagio(efeitosAtivos, efeito);
			return;
		}

		// Lógica especial: Furia do Orc (+2,5% Dano Crítico por acúmulo até o fim do combate)
		if (br.com.dantesrpg.model.racas.Orc.EFEITO_FURIA_DO_ORC.equals(efeito.getNome())) {
			processarFuriaDoOrc(efeitosAtivos, efeito);
			return;
		}

		// Lógica especial: Ljósstígur (acúmulos recalculam -5% armadura e +5% corte de cura por stack)
		if ("Ljósstígur".equalsIgnoreCase(efeito.getNome()) || "Ljosstigur".equalsIgnoreCase(efeito.getNome())) {
			processarLjosstigur(efeitosAtivos, efeito);
			return;
		}

		// Lógica Genérica de Atualização/Acúmulo
		if (efeitosAtivos.containsKey(efeito.getNome())) {
			Efeito existente = efeitosAtivos.get(efeito.getNome());

			// Renova duração (pega a maior)
			existente.setDuracaoTURestante(Math.max(existente.getDuracaoTURestante(), efeito.getDuracaoTURestante()));

			// Soma stacks (Crucial para Charm e Half-Demon)
			if (efeito.getStacks() > 0) {
				existente.setStacks(existente.getStacks() + efeito.getStacks());
			}

			// Acumula escudo de sangue outorgado caso o efeito seja renovado
			if (efeito.getEscudoSangueOutorgado() > 0) {
				existente.setEscudoSangueOutorgado(existente.getEscudoSangueOutorgado() + efeito.getEscudoSangueOutorgado());
			}
		} else {
			// Adiciona novo
			efeitosAtivos.put(efeito.getNome(), efeito);
		}

		System.out.println("DEBUG [" + personagem.getNome() + "]: Efeito aplicado: " + efeito.getNome());

		// Hook: notifica a raça sobre novo efeito
		if (personagem.getRaca() != null) {
			personagem.getRaca().onEffectUpdate(personagem, efeito, true);
		}

		personagem.recalcularAtributosEstatisticas();
	}

	private void processarPressagio(Map<String, Efeito> efeitosAtivos, Efeito efeito) {
		int stacksIncremento = Math.max(1, efeito.getStacks());
		Efeito efeitoFinal;
		if (efeitosAtivos.containsKey("Presságio")) {
			efeitoFinal = efeitosAtivos.get("Presságio");
			efeitoFinal.setDuracaoTURestante(Math.max(efeitoFinal.getDuracaoTURestante(), efeito.getDuracaoTURestante()));
			efeitoFinal.setStacks(efeitoFinal.getStacks() + stacksIncremento);
		} else {
			efeito.setStacks(stacksIncremento);
			efeitosAtivos.put("Presságio", efeito);
			efeitoFinal = efeito;
		}
		sincronizarModificadoresPressagio(efeitoFinal);

		System.out.println("DEBUG [" + personagem.getNome() + "]: Efeito aplicado: Presságio (" + efeitoFinal.getStacks() + "x)");

		if (personagem.getRaca() != null) {
			personagem.getRaca().onEffectUpdate(personagem, efeitoFinal, true);
		}

		personagem.recalcularAtributosEstatisticas();
	}

	private void sincronizarModificadoresPressagio(Efeito pressagio) {
		int stacks = Math.max(1, pressagio.getStacks());
		Map<String, Double> mods = new java.util.HashMap<>();
		if (pressagio.getModificadores() != null) {
			mods.putAll(pressagio.getModificadores());
		}
		mods.put("ARMADURA_TOTAL", -Math.min(100.0, stacks * 5.0));
		mods.put("REDUCAO_CURA", -Math.min(0.50, stacks * 0.005));
		pressagio.setModificadores(mods);
	}

	private void processarFuriaDoOrc(Map<String, Efeito> efeitosAtivos, Efeito efeito) {
		int stacksIncremento = Math.max(1, efeito.getStacks());
		Efeito efeitoFinal;
		if (efeitosAtivos.containsKey(br.com.dantesrpg.model.racas.Orc.EFEITO_FURIA_DO_ORC)) {
			efeitoFinal = efeitosAtivos.get(br.com.dantesrpg.model.racas.Orc.EFEITO_FURIA_DO_ORC);
			efeitoFinal.setDuracaoTURestante(Math.max(efeitoFinal.getDuracaoTURestante(), efeito.getDuracaoTURestante()));
			efeitoFinal.setStacks(efeitoFinal.getStacks() + stacksIncremento);
		} else {
			efeito.setStacks(stacksIncremento);
			efeitosAtivos.put(br.com.dantesrpg.model.racas.Orc.EFEITO_FURIA_DO_ORC, efeito);
			efeitoFinal = efeito;
		}
		Map<String, Double> mods = new java.util.HashMap<>();
		if (efeitoFinal.getModificadores() != null) {
			mods.putAll(efeitoFinal.getModificadores());
		}
		mods.put("DANO_CRITICO", efeitoFinal.getStacks() * br.com.dantesrpg.model.racas.Orc.DANO_CRITICO_POR_STACK);
		efeitoFinal.setModificadores(mods);

		if (personagem.getRaca() != null) {
			personagem.getRaca().onEffectUpdate(personagem, efeitoFinal, true);
		}

		personagem.recalcularAtributosEstatisticas();
	}

	private void processarLjosstigur(Map<String, Efeito> efeitosAtivos, Efeito efeito) {
		int stacksIncremento = Math.max(1, efeito.getStacks());
		Efeito efeitoFinal;
		if (efeitosAtivos.containsKey("Ljósstígur")) {
			efeitoFinal = efeitosAtivos.get("Ljósstígur");
			efeitoFinal.setDuracaoTURestante(Math.max(efeitoFinal.getDuracaoTURestante(), efeito.getDuracaoTURestante()));
			efeitoFinal.setStacks(efeitoFinal.getStacks() + stacksIncremento);
			if (efeito.getDanoPorTick() > 0) {
				efeitoFinal.setDanoPorTick(efeito.getDanoPorTick());
			}
			if (efeito.getIntervaloTickTU() > 0) {
				efeitoFinal.setIntervaloTickTU(efeito.getIntervaloTickTU());
			}
		} else {
			efeito.setStacks(stacksIncremento);
			efeitosAtivos.put("Ljósstígur", efeito);
			efeitoFinal = efeito;
		}
		int stacks = Math.max(1, efeitoFinal.getStacks());
		Map<String, Double> mods = new java.util.HashMap<>();
		if (efeitoFinal.getModificadores() != null) {
			mods.putAll(efeitoFinal.getModificadores());
		}
		mods.put("BONUS_ARMADURA_PERCENTUAL", -0.05 * stacks);
		mods.put("REDUCAO_CURA", 0.05 * stacks);
		efeitoFinal.setModificadores(mods);

		System.out.println("DEBUG [" + personagem.getNome() + "]: Efeito aplicado: Ljósstígur (" + stacks + "x)");

		if (personagem.getRaca() != null) {
			personagem.getRaca().onEffectUpdate(personagem, efeitoFinal, true);
		}

		personagem.recalcularAtributosEstatisticas();
	}

	private void processarSono(Map<String, Efeito> efeitosAtivos) {
		// Se já está dormindo, não acumula mais sono
		if (efeitosAtivos.containsKey("Dormindo"))
			return;

		Efeito sonoAtual = efeitosAtivos.get("Sono");
		int stacksAtuais = (sonoAtual != null) ? sonoAtual.getStacks() : 0;

		int novosStacks = stacksAtuais + 1;

		if (novosStacks >= 2) {
			// ESTOUROU: Vira "Dormindo" (300 TU, acorda com 2 ticks de dano)
			removerEfeito("Sono");

			Efeito dormindo = new Efeito("Dormindo", TipoEfeito.DEBUFF, 300, null, 0, 0);
			dormindo.setStacks(0);

			efeitosAtivos.put("Dormindo", dormindo);
			System.out.println(">>> " + personagem.getNome() + " caiu no sono profundo! (300 TU ou 2 hits de dano)");

		} else {
			if (sonoAtual != null) {
				sonoAtual.setStacks(novosStacks);
			} else {
				Efeito novoSono = new Efeito("Sono", TipoEfeito.DEBUFF, 99999, null, 0, 0);
				novoSono.setStacks(novosStacks);
				efeitosAtivos.put("Sono", novoSono);
			}
			System.out.println(">>> " + personagem.getNome() + " está sonolento (" + novosStacks + "/2).");
		}

		personagem.recalcularAtributosEstatisticas();
	}

	// ========== REMOVER EFEITO ==========

	public Efeito removerEfeito(String nomeEfeito) {
		if (CorrupcaoUtils.NOME.equals(nomeEfeito)) return null;
		return removerEfeitoPeloMestre(nomeEfeito);
	}

	public Efeito removerEfeitoPeloMestre(String nomeEfeito) {
		Map<String, Efeito> efeitosAtivos = personagem.getEfeitosAtivosMutavel();
		if (efeitosAtivos.containsKey(nomeEfeito)) {
			Efeito removido = efeitosAtivos.remove(nomeEfeito);

			if ("Controle Mental".equals(nomeEfeito)) {
				reverterControleMental();
			}

			if ("Maldição de Coral".equals(nomeEfeito)) {
				personagem.limparHabilidadeBloqueadaPorCoral();
			}

			if ("Maldição".equals(nomeEfeito)) {
				if (!personagem.getMaldicoes().isEmpty()) {
					personagem.getMaldicoes().clear();
				}
			}

			if ("Choque".equals(nomeEfeito)) {
				if (removido.getModificadores() != null && removido.getModificadores().containsKey("TU_ADICIONADO")) {
					double tuExtra = removido.getModificadores().get("TU_ADICIONADO");
					personagem.setContadorTU(personagem.getContadorTU() + (int) tuExtra);
					System.out.println(">>> CHOQUE PROCOU! +" + (int) tuExtra + " TU em " + personagem.getNome());

}
			}

			if ("Fortificar".equals(nomeEfeito)) {
				double outorgado = removido.getEscudoSangueOutorgado();
				if (outorgado > 0) {
					double atual = personagem.getEscudoSangueAtual();
					double restante = Math.min(outorgado, atual);
					if (restante > 0) {
						personagem.setEscudoSangueAtual(atual - restante);
						if (personagem.isVivo()) {
							double cura = restante / 2.0;
							personagem.setVidaAtual(personagem.getVidaAtual() + cura);

}
					}
				}
			}

			if ("Proteção dos Céus".equals(nomeEfeito)) {
				personagem.getPropriedades().removeIf(prop -> prop.startsWith("ProtecaoCeusLastHP:"));
				personagem.setEscudoDivinoAtual(Math.max(0.0, personagem.getEscudoDivinoAtual() - 20.0));
			}

			if (LadinoUtils.EFEITO_DOR_COMPARTILHADA.equals(nomeEfeito) && removido.expirou()) {
				LadinoUtils.concluirDorCompartilhada(personagem);
			}

			if (LadinoUtils.EFEITO_RETALIACAO.equals(nomeEfeito)) {
				LadinoUtils.limparAcumuladoDorCompartilhada(personagem);
			}

			if (personagem.getRaca() != null) {
				personagem.getRaca().onEffectUpdate(personagem, removido, false);
			}

			personagem.recalcularAtributosEstatisticas();
			return removido;
		}
		return null;
	}

	// ========== CONTROLE MENTAL ==========

	private void reverterControleMental() {
		String faccaoOriginal = null;
		String propParaRemover = null;

		for (String prop : personagem.getPropriedades()) {
			if (prop.startsWith("ORIGINAL_FACTION:")) {
				faccaoOriginal = prop.split(":")[1];
				propParaRemover = prop;
				break;
			}
		}

		if (faccaoOriginal != null) {
			personagem.setFaccao(faccaoOriginal);
			personagem.getPropriedades().remove(propParaRemover);
			System.out.println(">>> " + personagem.getNome() + " recobrou a consciência! Voltou para: " + faccaoOriginal);
		}
	}

	// ========== REDUZIR DURAÇÃO ==========

	public void reduzirDuracaoEfeitos(int tempoDecorrido) {
		Map<String, Efeito> efeitosAtivos = personagem.getEfeitosAtivosMutavel();
		List<String> paraRemover = new ArrayList<>();

		for (Efeito e : efeitosAtivos.values()) {
			if (CorrupcaoUtils.NOME.equals(e.getNome())) continue;
			if (!e.getNome().equals("Charm")) { // Charm não expira por tempo
				e.reduzirDuracao(tempoDecorrido);
				if (e.expirou()) {
					paraRemover.add(e.getNome());
				}
			}
		}

		for (String nome : paraRemover) {
			System.out.println(">>> Efeito expirou: " + nome);
			removerEfeito(nome);
		}
	}

	/** Restaura o estado salvo sem disparar dano, contratos ou perda de vidas. */
	public void restaurarCorrupcao(int acumulos) {
		Map<String, Efeito> efeitos = personagem.getEfeitosAtivosMutavel();
		if (acumulos > 0 && acumulos < 100) efeitos.put(CorrupcaoUtils.NOME, CorrupcaoUtils.criarEfeito(acumulos));
		else efeitos.remove(CorrupcaoUtils.NOME);
		personagem.recalcularAtributosEstatisticas();
	}
}
