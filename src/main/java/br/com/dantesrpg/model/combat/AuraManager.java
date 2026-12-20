package br.com.dantesrpg.model.combat;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.classes.Campeao;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.fantasmasnobres.TheMastersCall;
import br.com.dantesrpg.model.map.Dominio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Responsável por auras posicionais (Bênção da Justiça, Vazio do Zeraphon,
 * Vínculo de Selo), passiva do Campeão e efeitos de início de turno
 * (Ringue da Vontade, Idle Death Gamble).
 */
public class AuraManager {

	private final CombatManager combatManager;

	public AuraManager(CombatManager combatManager) {
		this.combatManager = combatManager;
	}

	private CombatController getController() {
		return combatManager.getMainController();
	}

	/** Processa domínios cujas regras dependem do relógio global de TU. */
	public void processarTick(EstadoCombate estado, int tempoGlobalAtual) {
		if (estado == null || !combatManager.getDomainManager().hasMapPort()) return;

		if (tempoGlobalAtual % 25 == 0) {
			Dominio ciclone = combatManager.getDomainManager().getDominio(
					br.com.dantesrpg.model.fantasmasnobres.GravityCiclone.ID_DOMINIO);
			if (ciclone != null) {
				for (Personagem personagem : estado.getCombatentes()) {
					if (personagem == null || !personagem.isAtivoNoCombate()
							|| !combatManager.getDomainManager().isPersonagemNoDominio(
									personagem, br.com.dantesrpg.model.fantasmasnobres.GravityCiclone.ID_DOMINIO)) continue;
					combatManager.getDamageApplicator().aplicarDanoAoAlvo(null, personagem, 4, false,
							br.com.dantesrpg.model.enums.TipoAcao.AMBIENTE, estado);
					System.out.println(">>> Gravity Ciclone: " + personagem.getNome() + " sofre 4 de dano.");
				}
			}
		}

		if (tempoGlobalAtual % 100 == 0) {
			processarTickCercaEletrica(estado);
		}

		processarTickNeveFimbulwinter(estado);
	}

	private void processarTickNeveFimbulwinter(EstadoCombate estado) {
		Dominio fimbul = buscarDominioOuOriginal(br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.ID_DOMINIO);
		boolean fimbulEvoluido = fimbul != null
				&& (fimbul.isIrrestrito() || br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.isEvoluido(fimbul.getDono()));
		String prefixoProp = br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.PROP_NEVE_TU + ":";
		br.com.dantesrpg.model.map.EstadoMapa mapaAtual = combatManager.getDomainManager().getEstadoMapaAtual();

		Personagem dono = fimbul != null ? fimbul.getDono() : null;
		for (Personagem p : estado.getCombatentes()) {
			if (p == null) {
				continue;
			}
			if (!p.isAtivoNoCombate() || combatManager.getDomainManager().estaEmHougou(p)) {
				p.getPropriedades().removeIf(prop -> prop.startsWith(prefixoProp));
				continue;
			}
			boolean dentroDominio = fimbulEvoluido && combatManager.getDomainManager().isPersonagemNoDominio(
					p, br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.ID_DOMINIO);
			boolean isAliadoDominio = dono != null && mesmaFaccao(p, dono);
			boolean sobreNeveOverlay = false;
			if (mapaAtual != null && mapaAtual.contem(p.getPosX(), p.getPosY())) {
				for (var ef : mapaAtual.getTodosEfeitos(p.getPosX(), p.getPosY())) {
					if (ef != null && ef.getTipo() == br.com.dantesrpg.model.map.TerrainData.TipoEfeitoSolo.NEVE) {
						Personagem criadorNeve = ef.getCriador();
						if (criadorNeve == null || !mesmaFaccao(p, criadorNeve)) {
							sobreNeveOverlay = true;
							break;
						}
					}
				}
			}

			if ((dentroDominio && !isAliadoDominio) || sobreNeveOverlay) {
				int neveTu = p.getValorPropriedade(br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.PROP_NEVE_TU) + 1;
				p.getPropriedades().removeIf(prop -> prop.startsWith(prefixoProp));
				if (neveTu >= br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.INTERVALO_NEVE_CONGELANDO_TU) {
					System.out.println(">>> Neve do Fimbulwinter: " + p.getNome()
							+ " permaneceu 50 TU na neve e recebeu 1 stack de Congelando!");
					br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.aplicarCongelando(p, combatManager, 1);
				} else {
					p.getPropriedades().add(prefixoProp + neveTu);
				}
			} else {
				p.getPropriedades().removeIf(prop -> prop.startsWith(prefixoProp));
			}
		}
	}

	private void processarTickCercaEletrica(EstadoCombate estado) {
		Dominio cerca = combatManager.getDomainManager().getDominio(
				br.com.dantesrpg.model.fantasmasnobres.AstrapiVasileas.ID_DOMINIO);
		if (cerca == null || cerca.getDono() == null) return;

		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem == null || !personagem.isAtivoNoCombate()
					|| !combatManager.getDomainManager().isPersonagemNoDominio(
							personagem, br.com.dantesrpg.model.fantasmasnobres.AstrapiVasileas.ID_DOMINIO)) continue;
			if (mesmaFaccao(personagem, cerca.getDono())) {
				double cura = personagem.getVidaMaxima() * 0.10;
				personagem.regenerarVidaFracionada(cura, estado, getController());
				personagem.setManaAtual(Math.min(personagem.getManaMaxima(), personagem.getManaAtual() + 1));
				System.out.println(">>> Cerca Elétrica: " + personagem.getNome() + " recupera 10% de HP e 1 MP.");
			} else {
				combatManager.getEffectProcessor().aplicarEfeito(personagem,
						br.com.dantesrpg.model.combat.effects.EffectFactory.criarEfeito("Choque", 1, 5));
				System.out.println(">>> Cerca Elétrica: " + personagem.getNome() + " recebe Choque (+5 TU).");
			}
		}
	}

	// ========== ATUALIZAÇÃO DE AURAS ==========

	public void atualizarAuras(EstadoCombate estado) {
		atualizarCercaEletrica(estado);

		// --- BÊNÇÃO DA JUSTIÇA (Darrell) ---
		Personagem darrell = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getEfeitosAtivos().containsKey("Modo Justiça")).findFirst()
				.orElse(null);

		if (darrell != null) {
			int raio = 3;
			int cx = darrell.getPosX();
			int cy = darrell.getPosY();
			Map<String, Double> mods = new HashMap<>();
			mods.put("DANO_BONUS_PERCENTUAL", 0.15);
			mods.put("REDUCAO_DANO_MODIFICADOR", 0.05);

			for (Personagem p : estado.getCombatentes()) {
				if (p.isAtivoNoCombate() && p.getFaccao().equals(darrell.getFaccao()) && !p.equals(darrell)) {
					int dist = Math.max(Math.abs(p.getPosX() - cx), Math.abs(p.getPosY() - cy));
					boolean temBuff = p.getEfeitosAtivos().containsKey("Bênção da Justiça");
					if (dist <= raio && !temBuff) {
						p.adicionarEfeito(new Efeito("Bênção da Justiça", TipoEfeito.BUFF, 999, mods, 0, 0));
						p.recalcularAtributosEstatisticas();
					} else if (dist > raio && temBuff) {
						p.removerEfeito("Bênção da Justiça");
						p.recalcularAtributosEstatisticas();
					}
				}
			}
		} else {
			for (Personagem p : estado.getCombatentes()) {
				if (p.getEfeitosAtivos().containsKey("Bênção da Justiça")) {
					p.removerEfeito("Bênção da Justiça");
					p.recalcularAtributosEstatisticas();
				}
			}
		}

		// --- AURA DO ZERAPHON (O ZERO) ---
		Personagem zeraphon = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getEfeitosAtivos().containsKey("Aura do Zero")).findFirst()
				.orElse(null);

		if (zeraphon != null) {
			int raioZero = 3;
			int zx = zeraphon.getPosX();
			int zy = zeraphon.getPosY();

			Map<String, Double> modsZero = new HashMap<>();
			modsZero.put("REDUCAO_DANO_MODIFICADOR", -0.30);
			modsZero.put("DANO_BONUS_PERCENTUAL", -0.50);

			for (Personagem p : estado.getCombatentes()) {
				if (p.isAtivoNoCombate() && !p.getFaccao().equals(zeraphon.getFaccao())) {
					int dist = Math.max(Math.abs(p.getPosX() - zx), Math.abs(p.getPosY() - zy));
					boolean temDebuff = p.getEfeitosAtivos().containsKey("O Vazio");

					if (dist <= raioZero && !temDebuff) {
						System.out.println(">>> " + p.getNome() + " entrou no VAZIO de Zeraphon.");
						p.adicionarEfeito(new Efeito("O Vazio", TipoEfeito.DEBUFF, 999, modsZero, 0, 0));
						p.recalcularAtributosEstatisticas();
					} else if (dist > raioZero && temDebuff) {
						System.out.println(">>> " + p.getNome() + " saiu do VAZIO.");
						p.removerEfeito("O Vazio");
						p.recalcularAtributosEstatisticas();
					}
				}
			}
		} else {
			for (Personagem p : estado.getCombatentes()) {
				if (p.getEfeitosAtivos().containsKey("O Vazio")) {
					p.removerEfeito("O Vazio");
					p.recalcularAtributosEstatisticas();
				}
			}
		}

		// --- AURA DE SANGUE (Lillith — Mergulho) ---
		Personagem lillith = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getEfeitosAtivos().containsKey("Aura de Sangue")).findFirst()
				.orElse(null);

		if (lillith != null) {
			int raioLilith = 3;
			int lx = lillith.getPosX();
			int ly = lillith.getPosY();

			Map<String, Double> modsIntoxicado = new HashMap<>();
			modsIntoxicado.put("REDUCAO_DANO_MODIFICADOR", -0.30);

			for (Personagem p : estado.getCombatentes()) {
				if (!p.isAtivoNoCombate())
					continue;

				int dist = Math.max(Math.abs(p.getPosX() - lx), Math.abs(p.getPosY() - ly));
				boolean isAliado = p.getFaccao() != null && p.getFaccao().equals(lillith.getFaccao());

				if (isAliado) {
					boolean temCoagulacao = p.getEfeitosAtivos().containsKey("Coagulação");
					if (dist <= raioLilith && !temCoagulacao) {
						Efeito coagulacao = new Efeito("Coagulação", TipoEfeito.BUFF, 9999, null, 0, 120);
						p.adicionarEfeito(coagulacao);
						p.recalcularAtributosEstatisticas();
						System.out.println(">>> " + p.getNome() + " entrou na Aura de Sangue (Coagulação).");
					} else if (dist > raioLilith && temCoagulacao) {
						p.removerEfeito("Coagulação");
						p.recalcularAtributosEstatisticas();
						System.out.println(">>> " + p.getNome() + " saiu da Aura de Sangue.");
					}
				} else {
					boolean temIntoxicado = p.getEfeitosAtivos().containsKey("Intoxicado");
					if (dist <= raioLilith && !temIntoxicado) {
						Efeito intoxicado = new Efeito("Intoxicado", TipoEfeito.DEBUFF, 9999, modsIntoxicado, 0, 0);
						p.adicionarEfeito(intoxicado);
						p.recalcularAtributosEstatisticas();
						System.out.println(">>> " + p.getNome() + " foi Intoxicado pela Aura de Sangue.");
					} else if (dist > raioLilith && temIntoxicado) {
						p.removerEfeito("Intoxicado");
						p.recalcularAtributosEstatisticas();
						System.out.println(">>> " + p.getNome() + " saiu da Aura de Sangue (Intoxicado removido).");
					}
				}
			}
		} else {
			for (Personagem p : estado.getCombatentes()) {
				if (p.getEfeitosAtivos().containsKey("Coagulação")) {
					p.removerEfeito("Coagulação");
					p.recalcularAtributosEstatisticas();
				}
				if (p.getEfeitosAtivos().containsKey("Intoxicado")) {
					p.removerEfeito("Intoxicado");
					p.recalcularAtributosEstatisticas();
				}
			}
		}

		atualizarTheMastersCall(estado);

		// --- DOMÍNIO JIHŌ GEKKYŪDEN (Lillith) — efeitos por tile ---
		if (combatManager.getDomainManager().hasMapPort()) {
			Dominio jiho = buscarDominioOuOriginal("jiho_lillith");
			if (jiho != null) {
				Personagem donoJiho = jiho.getDono();
				String faccaoDono = (donoJiho != null) ? donoJiho.getFaccao() : null;

				for (Personagem p : estado.getCombatentes()) {
					if (!p.isAtivoNoCombate())
						continue;

					boolean dentro = combatManager.getDomainManager().isPersonagemNoDominio(p, "jiho_lillith");
					boolean isAliado = faccaoDono != null && faccaoDono.equals(p.getFaccao());

					if (isAliado) {
						boolean temBuff = p.getEfeitosAtivos().containsKey("Benção do Gekkyūden");
						if (dentro && !temBuff) {
							Map<String, Double> modsBuff = new HashMap<>();
							modsBuff.put("DANO_BONUS_PERCENTUAL", 0.50);
							// intervaloTickTU=5 → tick custom no CombatManager gera +1 escudo de sangue.
							Efeito buff = new Efeito("Benção do Gekkyūden", TipoEfeito.BUFF, 9999, modsBuff, 0, 5);
							p.adicionarEfeito(buff);
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " recebe Benção do Gekkyūden.");
						} else if (!dentro && temBuff) {
							p.removerEfeito("Benção do Gekkyūden");
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " saiu do Jihō Gekkyūden (Benção removida).");
						}
					} else {
						boolean temDebuff = p.getEfeitosAtivos().containsKey("Maldição do Gekkyūden");
						if (dentro && !temDebuff) {
							Map<String, Double> modsDebuff = new HashMap<>();
							modsDebuff.put("MOVIMENTO", -2.0);
							// danoPorTick=1, intervaloTickTU=20 → tick custom no CombatManager causa 1 dano.
							Efeito debuff = new Efeito("Maldição do Gekkyūden", TipoEfeito.DEBUFF, 9999, modsDebuff, 1, 20);
							p.adicionarEfeito(debuff);
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " recebe Maldição do Gekkyūden.");
						} else if (!dentro && temDebuff) {
							p.removerEfeito("Maldição do Gekkyūden");
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " saiu do Jihō Gekkyūden (Maldição removida).");
						}
					}
				}
			} else {
				for (Personagem p : estado.getCombatentes()) {
					if (p.getEfeitosAtivos().containsKey("Benção do Gekkyūden")) {
						p.removerEfeito("Benção do Gekkyūden");
						p.recalcularAtributosEstatisticas();
					}
					if (p.getEfeitosAtivos().containsKey("Maldição do Gekkyūden")) {
						p.removerEfeito("Maldição do Gekkyūden");
						p.recalcularAtributosEstatisticas();
					}
				}
			}
		}

		// --- DOMÍNIO FIMBULWINTER (Brunhilda) — efeitos por tile ---
		if (combatManager.getDomainManager().hasMapPort()) {
			Dominio fimbul = buscarDominioOuOriginal("fimbulwinter_brunhilda");
			if (fimbul != null) {
				Personagem donoFimbul = fimbul.getDono();
				String faccaoDono = (donoFimbul != null) ? donoFimbul.getFaccao() : null;
				boolean fimbulEvoluido = fimbul.isIrrestrito()
						|| br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.isEvoluido(donoFimbul);

				for (Personagem p : estado.getCombatentes()) {
					if (!p.isAtivoNoCombate())
						continue;

					boolean dentro = combatManager.getDomainManager().isPersonagemNoDominio(p, "fimbulwinter_brunhilda");
					boolean isAliado = faccaoDono != null && faccaoDono.equals(p.getFaccao());

					if (isAliado) {
						boolean temBuff = p.getEfeitosAtivos().containsKey("Bênção de Fimbulwinter");
						if (dentro && !temBuff) {
							Map<String, Double> modsBuff = new HashMap<>();
							modsBuff.put("ARMADURA_TOTAL", 50.0);
							modsBuff.put("DANO_BONUS_PERCENTUAL", 0.25);
							Efeito buff = new Efeito("Bênção de Fimbulwinter", TipoEfeito.BUFF, 9999, modsBuff, 0, 0);
							p.adicionarEfeito(buff);
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " recebe Bênção de Fimbulwinter.");
						} else if (!dentro && temBuff) {
							p.removerEfeito("Bênção de Fimbulwinter");
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " saiu do Fimbulwinter (Bênção removida).");
						}
					} else {
						boolean temDebuff = p.getEfeitosAtivos().containsKey("Maldição de Fimbulwinter");
						if (dentro && !temDebuff) {
							Map<String, Double> modsDebuff = new HashMap<>();
							modsDebuff.put("REDUCAO_CURA", 0.20);
							// No V1 (<10), intervaloTickTU=100 aplica 1 stack de Congelamento; no V2 (>=10), a neve aplica Congelando a cada 50 TU.
							int intervaloCongelamento = fimbulEvoluido ? 0 : 100;
							Efeito debuff = new Efeito("Maldição de Fimbulwinter", TipoEfeito.DEBUFF, 9999, modsDebuff, 0, intervaloCongelamento);
							p.adicionarEfeito(debuff);
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " recebe Maldição de Fimbulwinter.");
						} else if (!dentro && temDebuff) {
							p.removerEfeito("Maldição de Fimbulwinter");
							p.getPropriedades().removeIf(prop -> prop.startsWith(
									br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.PROP_NEVE_TU + ":"));
							p.recalcularAtributosEstatisticas();
							System.out.println(">>> " + p.getNome() + " saiu do Fimbulwinter (Maldição removida).");
						}
					}
				}
			} else {
				for (Personagem p : estado.getCombatentes()) {
					if (p.getEfeitosAtivos().containsKey("Bênção de Fimbulwinter")) {
						p.removerEfeito("Bênção de Fimbulwinter");
						p.recalcularAtributosEstatisticas();
					}
					if (p.getEfeitosAtivos().containsKey("Maldição de Fimbulwinter")) {
						p.removerEfeito("Maldição de Fimbulwinter");
						p.recalcularAtributosEstatisticas();
					}
					p.getPropriedades().removeIf(prop -> prop.startsWith(
							br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.PROP_NEVE_TU + ":"));
				}
			}
		}

		// --- AURA ROCK DO SOL ---
		Personagem portadorGnosis = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getEfeitosAtivos().containsKey("Gnosis de Fogo")).findFirst()
				.orElse(null);

		if (portadorGnosis != null) {
			int raioRock = 3;
			int gx = portadorGnosis.getPosX();
			int gy = portadorGnosis.getPosY();

			Map<String, Double> modsRock = new HashMap<>();
			modsRock.put("TAXA_CRITICA", 0.05);
			modsRock.put("DANO_CRITICO", 0.15);
			modsRock.put("CUSTO_TU_PERCENTUAL", -0.10);

			for (Personagem p : estado.getCombatentes()) {
				if (!p.isAtivoNoCombate())
					continue;

				int dist = Math.max(Math.abs(p.getPosX() - gx), Math.abs(p.getPosY() - gy));
				boolean temRock = p.getEfeitosAtivos().containsKey("Rock do Sol");

				if (dist <= raioRock && !temRock) {
					Efeito rockDoSol = new Efeito("Rock do Sol", TipoEfeito.BUFF, 9999, modsRock, 0, 0);
					p.adicionarEfeito(rockDoSol);
					p.recalcularAtributosEstatisticas();
				} else if (dist > raioRock && temRock) {
					p.removerEfeito("Rock do Sol");
					p.recalcularAtributosEstatisticas();
				}
			}
		} else {
			for (Personagem p : estado.getCombatentes()) {
				if (p.getEfeitosAtivos().containsKey("Rock do Sol")) {
					p.removerEfeito("Rock do Sol");
					p.recalcularAtributosEstatisticas();
				}
			}
		}

		// --- AURA DO INEFÁVEL SOL (Escanor / Sol) ---
		Personagem sol = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getPropriedades().stream().anyMatch(prop -> prop.startsWith("AURA_INEFAVEL_SOL:")))
				.findFirst()
				.orElse(null);

		double totalEscudoInfernalGlobal = estado.getCombatentes().stream()
				.filter(Personagem::isAtivoNoCombate)
				.mapToDouble(Personagem::getEscudoInfernalAtual)
				.sum();

		if (sol != null) {
			int sx = sol.getPosX() + (sol.getTamanhoX() / 2);
			int sy = sol.getPosY() + (sol.getTamanhoY() / 2);

			String nomeConjurador = sol.getPropriedades().stream()
					.filter(prop -> prop.startsWith("AURA_INEFAVEL_SOL:"))
					.findFirst()
					.map(prop -> prop.split(":")[1].trim())
					.orElse("");

			Personagem conjurador = estado.getCombatentes().stream().filter(p -> p.getNome().equals(nomeConjurador)).findFirst().orElse(null);
			String faccaoSol = conjurador != null ? conjurador.getFaccao() : sol.getFaccao();
			boolean ondaAtiva = sol.getEfeitosAtivos().containsKey("Onda de Calor (Ativa)");

			String idDominioSol = "heatWave_" + sol.getNome();
			boolean temDominioSol = combatManager.getDomainManager().temDominioOuFusao(idDominioSol);

			for (Personagem p : estado.getCombatentes()) {
				if (!p.isAtivoNoCombate() || p.equals(sol)) continue;

				int dist = Math.max(Math.abs(p.getPosX() - sx), Math.abs(p.getPosY() - sy));
				boolean dentro = temDominioSol
						? combatManager.getDomainManager().isPersonagemNoDominio(p, idDominioSol)
						: (dist <= 3);

				boolean temQueimadura = p.getEfeitosAtivos().containsKey("Queimadura Inefável");
				boolean temMeioDia = p.getEfeitosAtivos().containsKey("Meio Dia");

				if (dentro && ondaAtiva) {
					if (p.getNome().equals("Escanor") || (conjurador != null && p.equals(conjurador))) {
						if (!temMeioDia) {
							Efeito meioDia = new Efeito("Meio Dia", TipoEfeito.BUFF, 9999, new HashMap<>(), 0, 0);
							p.adicionarEfeito(meioDia);
							temMeioDia = true;
							System.out.println(">>> " + p.getNome() + " recebe a benção do Meio Dia.");
						}
						if (temMeioDia) {
							Efeito meioDia = p.getEfeitosAtivos().get("Meio Dia");
							if (meioDia != null && meioDia.getModificadores() != null) {
								meioDia.getModificadores().put("DANO_BONUS_PERCENTUAL", 0.001 * totalEscudoInfernalGlobal);
							}
							p.recalcularAtributosEstatisticas();
						}
					} else {
						// Comparação de facção segura contra nulos
						boolean mesmaFaccao = (p.getFaccao() == null && faccaoSol == null) 
								|| (p.getFaccao() != null && p.getFaccao().equals(faccaoSol));
						if (!mesmaFaccao) {
							if (!temQueimadura) {
								Map<String, Double> mods = new HashMap<>();
								mods.put("REDUCAO_CURA", 0.50);
								Efeito queimadura = new Efeito("Queimadura Inefável", TipoEfeito.DEBUFF, 9999, mods, 0, 20);
								p.adicionarEfeito(queimadura);
								p.recalcularAtributosEstatisticas();
								System.out.println(">>> " + p.getNome() + " está queimando pela presença do Sol.");
							}
						}
					}
				} else {
					if (temMeioDia) {
						p.removerEfeito("Meio Dia");
						p.recalcularAtributosEstatisticas();
					}
					if (temQueimadura) {
						p.removerEfeito("Queimadura Inefável");
						p.recalcularAtributosEstatisticas();
					}
				}
			}
		} else {
			for (Personagem p : estado.getCombatentes()) {
				if (p.getEfeitosAtivos().containsKey("Meio Dia")) {
					p.removerEfeito("Meio Dia");
					p.recalcularAtributosEstatisticas();
				}
				if (p.getEfeitosAtivos().containsKey("Queimadura Inefável")) {
					p.removerEfeito("Queimadura Inefável");
					p.recalcularAtributosEstatisticas();
				}
			}
		}

		// Limpeza robusta de domínios visuais de Onda de Calor órfãos ou expirados (Sol inativo ou sem efeito ativo)
		if (combatManager.getDomainManager().hasMapPort()) {
			List<String> dominiosARemover = new ArrayList<>();
			for (Dominio dom : new ArrayList<>(combatManager.getDomainManager().getDominiosAtivos().values())) {
				if (dom == null) continue;
				if (dom.getId().startsWith("heatWave_")) {
					String idDom = dom.getId();
					Personagem solDono = estado.getCombatentes().stream()
							.filter(p -> p.isAtivoNoCombate() && idDom.equals("heatWave_" + p.getNome()))
							.findFirst()
							.orElse(null);
					if (solDono == null || !solDono.getEfeitosAtivos().containsKey("Onda de Calor (Ativa)")) {
						dominiosARemover.add(idDom);
					}
				} else if (dom.isFusao()) {
					for (Dominio orig : dom.getDominiosOriginais()) {
						if (orig != null && orig.getId().startsWith("heatWave_")) {
							String idOrig = orig.getId();
							Personagem solDono = estado.getCombatentes().stream()
									.filter(p -> p.isAtivoNoCombate() && idOrig.equals("heatWave_" + p.getNome()))
									.findFirst()
									.orElse(null);
							if (solDono == null || !solDono.getEfeitosAtivos().containsKey("Onda de Calor (Ativa)")) {
								dominiosARemover.add(idOrig);
							}
						}
					}
				}
			}
			for (String idDom : dominiosARemover) {
				System.out.println("MAPA: Limpando domínio [" + idDom + "] (Sol inativo ou Onda de Calor expirada).");
				combatManager.getDomainManager().encerrarDominioPorId(idDom, estado);
			}
		}

		// --- VÍNCULO DE SELO ---
		Map<Personagem, Integer> contagemSelos = new HashMap<>();

		for (Personagem p : estado.getCombatentes()) {
			if (p.isAtivoNoCombate()) {
				for (String prop : p.getPropriedades()) {
					if (prop.startsWith("PORTADOR_SELO:")) {
						String nomeMestre = prop.split(":")[1].trim();

						Personagem mestre = estado.getCombatentes().stream()
								.filter(m -> m.getNome().trim().equalsIgnoreCase(nomeMestre)).findFirst().orElse(null);

						if (mestre != null) {
							contagemSelos.put(mestre, contagemSelos.getOrDefault(mestre, 0) + 1);
						}
					}
				}
			}
		}

		for (Personagem mestre : estado.getCombatentes()) {
			int qtdSelos = contagemSelos.getOrDefault(mestre, 0);
			String keyBuff = "Vínculo de Selo";

			Efeito efeitoExistente = mestre.getEfeitosAtivos().get(keyBuff);

			if (qtdSelos > 0) {
				if (efeitoExistente == null) {
					Map<String, Double> mods = new HashMap<>();
					mods.put("MP_MAXIMO", (double) qtdSelos);
					Efeito novoBuff = new Efeito(keyBuff, TipoEfeito.BUFF, 9999, mods, 0, 0);
					novoBuff.setStacks(qtdSelos);
					mestre.adicionarEfeito(novoBuff);
				} else {
					if (efeitoExistente.getStacks() != qtdSelos) {
						efeitoExistente.setStacks(qtdSelos);
						efeitoExistente.getModificadores().put("MP_MAXIMO", (double) qtdSelos);
						mestre.recalcularAtributosEstatisticas();
						System.out.println(">>> SELOS: Atualizado para " + qtdSelos);
					}
				}
			} else if (efeitoExistente != null) {
				mestre.removerEfeito(keyBuff);
			}
		}
	}

	private void atualizarCercaEletrica(EstadoCombate estado) {
		if (estado == null || !combatManager.getDomainManager().hasMapPort()) return;
		String idCerca = br.com.dantesrpg.model.fantasmasnobres.AstrapiVasileas.ID_DOMINIO;
		Dominio cerca = buscarDominioOuOriginal(idCerca);

		for (Personagem personagem : estado.getCombatentes()) {
			if (personagem == null) continue;
			boolean naCerca = cerca != null && cerca.getDono() != null && personagem.isAtivoNoCombate()
					&& combatManager.getDomainManager().isPersonagemNoDominio(personagem, idCerca);
			boolean aliadoDentro = naCerca && mesmaFaccao(personagem, cerca.getDono());
			boolean inimigoDentro = naCerca && !mesmaFaccao(personagem, cerca.getDono());
			boolean temRestauracao = personagem.getEfeitosAtivos().containsKey("Restauração da Cerca Elétrica");
			boolean temDebuff = personagem.getEfeitosAtivos().containsKey("Supressão da Cerca Elétrica");

			if (aliadoDentro && !temRestauracao) {
				personagem.adicionarEfeito(new Efeito("Restauração da Cerca Elétrica", TipoEfeito.BUFF,
						9999, Map.of(), 0, 0));
				System.out.println(">>> Cerca Elétrica: " + personagem.getNome() + " recebe a restauração do campo.");
			} else if (!aliadoDentro && temRestauracao) {
				personagem.removerEfeito("Restauração da Cerca Elétrica");
			}

			if (inimigoDentro && !temDebuff) {
				personagem.adicionarEfeito(new Efeito("Supressão da Cerca Elétrica", TipoEfeito.DEBUFF,
						9999, Map.of("DANO_BONUS_PERCENTUAL", -0.25), 0, 0));
				System.out.println(">>> Cerca Elétrica: dano de " + personagem.getNome() + " reduzido em 25%.");
			} else if (!inimigoDentro && temDebuff) {
				personagem.removerEfeito("Supressão da Cerca Elétrica");
			}
		}
	}

	// ========== EFEITOS DE INÍCIO DE TURNO ==========

	public void checarEfeitosDeInicioDeTurno(Personagem ator, EstadoCombate estado) {
		if (ator.getRaca() != null) {
			ator.getRaca().onTurnStart(ator, estado);
		}
		if (ator.getFantasmaNobre() != null) {
			ator.getFantasmaNobre().onTurnStart(ator, estado, combatManager);
		}

		processarTurnoTheMastersCall(ator, estado);

		// --- PROTEÇÃO DOS CÉUS (Sarvant / YAWEH) ---
		// Se Despertar Divino estiver ativo, a lógica do escudo é controlada pelo FN (onTurnStart)
		if (ator.getEfeitosAtivos().containsKey("Proteção dos Céus")
				&& !ator.getEfeitosAtivos().containsKey("Despertar Divino")) {
			Efeito efeito = ator.getEfeitosAtivos().get("Proteção dos Céus");
			double currentShield = ator.getEscudoDivinoAtual();
			int lastShield = 20; // fallback padrão
			String propKey = "ProtecaoCeusLastHP:";
			for (String prop : ator.getPropriedades()) {
				if (prop.startsWith(propKey)) {
					try {
						lastShield = Integer.parseInt(prop.substring(propKey.length()));
					} catch (Exception e) {}
					break;
				}
			}

			if (currentShield == lastShield) {
				// Se o HP do escudo não mudou, aumenta a taxa crítica em 5% cumulativamente
				Map<String, Double> mods = efeito.getModificadores();
				if (mods == null) {
					mods = new HashMap<>();
					efeito.setModificadores(mods);
				} else if (!(mods instanceof HashMap)) {
					mods = new HashMap<>(mods);
					efeito.setModificadores(mods);
				}
				double currentCrit = mods.getOrDefault("TAXA_CRITICA", 0.0);
				mods.put("TAXA_CRITICA", currentCrit + 0.05);
				System.out.println(">>> Proteção dos Céus: Escudo intacto! Taxa Crítica acumulada: +" + (int)((currentCrit + 0.05) * 100) + "%");
			} else {
				// Se o HP do escudo diminuiu, restaura o valor para 20
				ator.setEscudoDivinoMaximo(20.0);
				ator.setEscudoDivinoAtual(20.0);
				currentShield = 20.0;
				System.out.println(">>> Proteção dos Céus: Escudo danificado! Restaurado para 20 HP.");
			}

			// Atualiza a propriedade com o novo valor do escudo
			ator.getPropriedades().removeIf(prop -> prop.startsWith(propKey));
			ator.adicionarPropriedade(propKey + (int) currentShield);
			ator.recalcularAtributosEstatisticas();
		}

		// Ringue da Vontade (Alexei)
		if (ator.getEfeitosAtivos().containsKey("Ringue (Preparando)")) {
			System.out.println(">>> Início do Turno: Ativando 'O Ringue da Vontade Inquebrantável'!");

			ator.removerEfeito("Ringue (Preparando)");

			Efeito efeitoRingue = new Efeito("Ringue da Vontade",
					TipoEfeito.BUFF, 400, Map.of(), 0, 0);
			combatManager.getEffectProcessor().aplicarEfeito(ator, efeitoRingue);

			if (combatManager.getDomainManager().hasMapPort()) {
				Dominio ringue = new Dominio("ringue_alexei", "Ringue da Vontade", ator,
						ator.getPosX(), ator.getPosY(), 7, "zona-dominio-alexei");
				ringue.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
				ringue.setCustoTUAtivacao(40);
				combatManager.getDomainManager().ativarDominioNoMapa(ringue, ator, estado);
			}
		}

		// Domínio Idle Death Gamble (Lyria)
		if (ator.getEfeitosAtivos().containsKey("Domínio: Idle Death Gamble (Preparando)")) {
			System.out.println(">>> Início do Turno: Ativando 'Idle Death Gamble'!");

			ator.removerEfeito("Domínio: Idle Death Gamble (Preparando)");

			br.com.dantesrpg.model.fantasmasnobres.ApostadorIncansavel.ativarEfeitoDominio(ator);

			if (combatManager.getDomainManager().hasMapPort()) {
				Dominio dominio = new Dominio("dominio_lyria", "Domínio: Idle Death Gamble", ator,
						ator.getPosX(), ator.getPosY(), 7, "zona-dominio-lyria");
				dominio.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
				dominio.setCustoTUAtivacao(50);
				combatManager.getDomainManager().ativarDominioNoMapa(dominio, ator, estado);
			}
		}

		// Falsa Justiça (Justiceiro Cego)
		if (ator.getEfeitosAtivos().containsKey("Falsa Justiça (Preparando)")) {
			System.out.println(">>> Início do Turno: Ativando 'And Justice.. FOR MY SELF!'");

			ator.removerEfeito("Falsa Justiça (Preparando)");
			br.com.dantesrpg.model.fantasmasnobres.AndJusticeForMySelf.ativarAura(ator, estado, combatManager);
		}

		// Domínio Jihō Gekkyūden (Lillith)
		if (ator.getEfeitosAtivos().containsKey("Jihō Gekkyūden (Preparando)")) {
			System.out.println(">>> Início do Turno: Ativando 'Jihō Gekkyūden'!");

			ator.removerEfeito("Jihō Gekkyūden (Preparando)");

			// Marcador de duração do domínio (500 TU). Quando expira, o CombatManager
			// remove o domínio do mapa e aplica a exaustão.
			Efeito dominioMarker = new Efeito("Jihō Gekkyūden", TipoEfeito.BUFF, 500, Map.of(), 0, 0);
			combatManager.getEffectProcessor().aplicarEfeito(ator, dominioMarker);

			if (combatManager.getDomainManager().hasMapPort()) {
				Dominio jiho = new Dominio("jiho_lillith", "Jihō Gekkyūden", ator,
						ator.getPosX(), ator.getPosY(), 7, "zona-dominio-lillith");
				jiho.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
				jiho.setCustoTUAtivacao(30);
				jiho.setTexturePath("/effects/sangue_negro.png");
				combatManager.getDomainManager().ativarDominioNoMapa(jiho, ator, estado);
			}
		}

		// Domínio Fimbulwinter (Brunhilda)
		if (ator.getEfeitosAtivos().containsKey("Fimbulwinter (Preparando)")) {
			boolean fimbulEvoluido = br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.isEvoluido(ator);
			System.out.println(">>> Início do Turno: Ativando 'Fimbulwinter'"
					+ (fimbulEvoluido ? " (Evoluído 11x11 Irrestrito)!" : "!"));

			ator.removerEfeito("Fimbulwinter (Preparando)");

			Efeito dominioMarker = new Efeito("Fimbulwinter", TipoEfeito.BUFF, 600, Map.of(), 0, 0);
			combatManager.getEffectProcessor().aplicarEfeito(ator, dominioMarker);

			if (combatManager.getDomainManager().hasMapPort()) {
				int tamanho = br.com.dantesrpg.model.fantasmasnobres.Fimbulwinter.getTamanhoArea(ator);
				Dominio fimbul = new Dominio("fimbulwinter_brunhilda", "Fimbulwinter", ator,
						ator.getPosX(), ator.getPosY(), tamanho, "zona-dominio-fimbulwinter");
				fimbul.setTipo(fimbulEvoluido
						? br.com.dantesrpg.model.enums.TipoDominio.DOMINIO_IRRESTRITO
						: br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
				fimbul.setCustoTUAtivacao(50);
				// Sem overlay texture para fimbulwinter já que a cor de fundo do CSS dá a atmosfera azul gelada
				combatManager.getDomainManager().ativarDominioNoMapa(fimbul, ator, estado);
			}
		}

		// Domínio Lua Sombria (Lua Profana)
		if (ator.getEfeitosAtivos().containsKey("Lua Sombria (Preparando)")) {
			System.out.println(">>> Início do Turno: Ativando 'Lua Sombria'!");

			ator.removerEfeito("Lua Sombria (Preparando)");

			// Efeito "Lua Sombria" dura 1000 TU.
			Efeito dominioMarker = new Efeito("Lua Sombria", TipoEfeito.BUFF, 1000, Map.of(), 0, 0);
			combatManager.getEffectProcessor().aplicarEfeito(ator, dominioMarker);

			if (combatManager.getDomainManager().hasMapPort()) {
				Dominio luaSombria = new Dominio("lua_sombria", "Lua Sombria", ator,
						ator.getPosX(), ator.getPosY(), 7, "zona-dominio-luasombria");
				luaSombria.setTipo(br.com.dantesrpg.model.enums.TipoDominio.DOMINIO);
				luaSombria.setCustoTUAtivacao(0);
				luaSombria.setTexturePath("/effects/sombra.png");
				combatManager.getDomainManager().ativarDominioNoMapa(luaSombria, ator, estado);
			}
		}

		// Passiva do Campeão
		if (ator.getClasse() instanceof Campeao) {
			verificarPassivaCampeao(ator, estado);
		}
	}

	private void atualizarTheMastersCall(EstadoCombate estado) {
		Personagem conjuradorCrash = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && p.getEfeitosAtivos().containsKey(TheMastersCall.EFEITO_CRASH))
				.findFirst()
				.orElse(null);

		if (conjuradorCrash == null) {
			removerGotLuckySemAura(estado);
			return;
		}

		int raio = TheMastersCall.calcularRaio(conjuradorCrash);
		int cx = conjuradorCrash.getPosX();
		int cy = conjuradorCrash.getPosY();
		int duracaoRestante = conjuradorCrash.getEfeitosAtivos().get(TheMastersCall.EFEITO_CRASH)
				.getDuracaoTURestante();

		for (Personagem p : estado.getCombatentes()) {
			if (!p.isAtivoNoCombate()) {
				continue;
			}

			boolean aliado = mesmaFaccao(p, conjuradorCrash);
			int distancia = calcularDistanciaQuadrada(p, cx, cy);
			boolean dentro = aliado && distancia <= raio;
			boolean temGotLucky = p.getEfeitosAtivos().containsKey(TheMastersCall.EFEITO_GOT_LUCKY);

			if (dentro && !temGotLucky) {
				Efeito gotLucky = new Efeito(TheMastersCall.EFEITO_GOT_LUCKY, TipoEfeito.BUFF,
						Math.max(1, duracaoRestante), Map.of(), 0, 0);
				p.adicionarEfeito(gotLucky);
				p.recalcularAtributosEstatisticas();
				System.out.println(">>> " + p.getNome() + " recebeu Got Lucky.");
			} else if (!dentro && temGotLucky) {
				p.removerEfeito(TheMastersCall.EFEITO_GOT_LUCKY);
				p.recalcularAtributosEstatisticas();
				System.out.println(">>> " + p.getNome() + " saiu da aura Crash of Worlds.");
			}
		}
	}

	private void removerGotLuckySemAura(EstadoCombate estado) {
		for (Personagem p : estado.getCombatentes()) {
			if (p.getEfeitosAtivos().containsKey(TheMastersCall.EFEITO_GOT_LUCKY)) {
				p.removerEfeito(TheMastersCall.EFEITO_GOT_LUCKY);
				p.recalcularAtributosEstatisticas();
			}
		}
	}

	private void processarTurnoTheMastersCall(Personagem ator, EstadoCombate estado) {
		if (ator == null || !ator.isAtivoNoCombate()) {
			return;
		}

		for (Personagem conjurador : estado.getCombatentes()) {
			if (!conjurador.isAtivoNoCombate()
					|| !conjurador.getEfeitosAtivos().containsKey(TheMastersCall.EFEITO_ECSTASY)
					|| !mesmaFaccao(ator, conjurador)) {
				continue;
			}
			curarAliadosNoEcstasy(conjurador, estado);
		}
	}

	private void curarAliadosNoEcstasy(Personagem conjurador, EstadoCombate estado) {
		Efeito aura = conjurador.getEfeitosAtivos().get(TheMastersCall.EFEITO_ECSTASY);
		if (aura == null || aura.getModificadores() == null) {
			return;
		}

		double curaBase = aura.getModificadores().getOrDefault(TheMastersCall.CHAVE_CURA_BASE, 0.0);
		if (curaBase <= 0) {
			return;
		}

		int raio = TheMastersCall.calcularRaio(conjurador);
		int cx = conjurador.getPosX();
		int cy = conjurador.getPosY();
		double divisor = calcularDivisorCura(conjurador, estado);

		for (Personagem aliado : estado.getCombatentes()) {
			if (!aliado.isAtivoNoCombate() || !mesmaFaccao(aliado, conjurador)) {
				continue;
			}

			int distancia = calcularDistanciaQuadrada(aliado, cx, cy);
			if (distancia > raio) {
				continue;
			}

			double multiplicador = TheMastersCall.calcularMultiplicadorCuraPorDistancia(distancia);
			double cura = (curaBase * multiplicador) / divisor;
			if (cura > 0) {
				aliado.regenerarVidaFracionada(cura, estado, getController());
				System.out.println(">>> Ecstasy of Gold cura " + aliado.getNome() + " em "
						+ String.format(java.util.Locale.US, "%.2f", cura) + " HP.");
			}
		}
	}

	private double calcularDivisorCura(Personagem conjurador, EstadoCombate estado) {
		long aliadosAtivos = estado.getCombatentes().stream()
				.filter(p -> p.isAtivoNoCombate() && mesmaFaccao(p, conjurador))
				.count();
		return Math.max(1.0, aliadosAtivos / 2.0);
	}

	private int calcularDistanciaQuadrada(Personagem p, int cx, int cy) {
		return Math.max(Math.abs(p.getPosX() - cx), Math.abs(p.getPosY() - cy));
	}

	private Dominio buscarDominioOuOriginal(String id) {
		Dominio direto = combatManager.getDomainManager().getDominio(id);
		if (direto != null) {
			return direto;
		}
		for (Dominio ativo : combatManager.getDomainManager().getDominiosAtivos().values()) {
			if (ativo != null && ativo.isFusao()) {
				for (Dominio orig : ativo.getDominiosOriginais()) {
					if (orig != null && id.equals(orig.getId())) {
						return orig;
					}
				}
			}
		}
		return null;
	}

	private boolean mesmaFaccao(Personagem a, Personagem b) {
		return a != null && b != null && a.getFaccao() != null && a.getFaccao().equals(b.getFaccao());
	}

	// ========== PASSIVA DO CAMPEÃO ==========

	public void verificarPassivaCampeao(Personagem ator, EstadoCombate estado) {
		String faccaoAtor = ator.getFaccao();
		int inimigosProximos = 0;

		for (Personagem p : estado.getCombatentes()) {
			if (p == ator || !p.isAtivoNoCombate())
				continue;
			if (faccaoAtor != null && faccaoAtor.equals(p.getFaccao()))
				continue;

			int dist = Math.max(Math.abs(p.getPosX() - ator.getPosX()), Math.abs(p.getPosY() - ator.getPosY()));
			if (dist <= 1) {
				inimigosProximos++;
			}
		}

		boolean temEfeito = ator.getEfeitosAtivos().containsKey("Escudo do Campeão");

		if (inimigosProximos >= 2 && !temEfeito) {
			Efeito escudo = new Efeito("Escudo do Campeão", TipoEfeito.BUFF, 9999,
					Map.of("ARMADURA_TOTAL", 20.0), 0, 0);
			ator.adicionarEfeito(escudo);
			ator.recalcularAtributosEstatisticas();
			System.out.println(">>> Passiva Campeão: " + ator.getNome() + " recebe +20 de armadura! ("
					+ inimigosProximos + " inimigos próximos)");
		} else if (inimigosProximos < 2 && temEfeito) {
			ator.removerEfeito("Escudo do Campeão");
			ator.recalcularAtributosEstatisticas();
			System.out.println(">>> Passiva Campeão: Armadura extra removida (poucos inimigos próximos).");
		}
	}
}
