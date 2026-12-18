package br.com.dantesrpg.model.racas;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.Raça;
import br.com.dantesrpg.model.enums.TipoAcao;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.habilidades.raciais.FormaDeMorcego;
import br.com.dantesrpg.model.combat.effects.EffectFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Vampiro extends Raça {

	private final String nome = "Vampiro";
	private final String descricaoPassiva = "Sede de Sangue: Cura 25% do dano causado a inimigos que estejam sangrando.";

	@Override
	public String getNome() {
		return nome;
	}

	@Override
	public String getDescricaoPassiva() {
		if (isV2) {
			return "Bad Omen: Sede de Sangue + Forma de Cobra (-20% dano, 75% Sangramento, 20% Ruptura; ambos = Hemorragia 2 ticks). "
					+ "Cria aura 5x5 a cada 50 TU causando 12,5% do dano da arma (ativo, reduzível/refletível, inesquivável), "
					+ "curando 80% do dano causado e aplicando Presságio (-5 armadura até 100, +0,5% cura recebida até +50%). "
					+ "Golpes em alvos com Presságio e Sangramento curam +3% do dano por acúmulo.";
		}
		return descricaoPassiva;
	}

	@Override
	public String getNomeV2() {
		return "Bad Omen";
	}

	public void toggleTransform(Personagem personagem) {
		this.isTransformed = !this.isTransformed; // Inverte o estado

		String nomeEfeito = "Forma de Cobra";

		if (this.isTransformed) {
			// Se ENTROU na forma
			System.out.println(">>> " + personagem.getNome() + " entra na " + nomeEfeito + "!");

			Efeito efeitoForma = new Efeito(nomeEfeito, TipoEfeito.BUFF, 99999, null, 0, 0);
			personagem.adicionarEfeito(efeitoForma);

		} else {
			System.out.println(">>> " + personagem.getNome() + " sai da " + nomeEfeito + "!");
			personagem.removerEfeito(nomeEfeito);
		}

		personagem.recalcularAtributosEstatisticas();
	}

	@Override
	public double getBonusDanoPercentual(Personagem personagem) {
		if (this.isTransformed) {
			return isV2 ? -0.20 : -0.40;
		}

		return super.getBonusDanoPercentual(personagem);
	}

	@Override
	public List<Habilidade> getRacialAbilities(Personagem personagem) {
		List<Habilidade> abilities = new ArrayList<>();
		FormaDeMorcego forma = new FormaDeMorcego();
		if (isV2) {
			forma.setDescricao("Alterna Forma de Cobra (Bad Omen): -20% dano, 75% Sangramento, 20% Ruptura (ambos = Hemorragia 2 ticks) "
					+ "e cria aura 5x5 que causa 12,5% do dano da arma a cada 50 TU, cura 80% do dano causado e aplica Presságio.");
		}
		abilities.add(forma);
		return abilities;
	}

	@Override
	public void onTimeAdvanced(Personagem personagem, EstadoCombate estado, CombatController controller) {
		// V2 (Bad Omen): Aura de dano 5x5 enquanto transformado
		if (!isV2 || !this.isTransformed || estado == null)
			return;

		int tempoGlobal = estado.getTickCounter();
		if (tempoGlobal % 50 != 0 || tempoGlobal == 0)
			return;

		CombatManager manager = resolverCombatManager(estado, controller);
		Arma arma = personagem.getArmaEquipada();
		if (manager == null || arma == null || !personagem.isAtivoNoCombate())
			return;

		double danoBruto = arma.getDanoBase() * 0.125;
		if (danoBruto <= 0)
			return;

		int raio = 2; // 5x5 = raio 2 (centro + 2 em cada direção)
		String faccao = personagem.getFaccao();
		double curaTotal = 0.0;

		for (Personagem alvo : List.copyOf(estado.getCombatentes())) {
			if (!personagem.isAtivoNoCombate())
				break;
			if (alvo == null || !alvo.isAtivoNoCombate() || alvo == personagem)
				continue;
			if (Objects.equals(faccao, alvo.getFaccao()))
				continue;
			if (manager.getDomainManager() != null && !manager.getDomainManager().podemInteragir(personagem, alvo))
				continue;

			if (estaNaAura(personagem, alvo, raio)) {
				double danoReduzido = manager.getDamageCalculator()
						.aplicarReducaoArmadura(danoBruto, personagem, alvo, estado, arma);
				if (danoReduzido <= 0)
					continue;

				double vidaAntes = alvo.getVidaAtual();
				double escudoAntes = alvo.getEscudoAtual();
				manager.getDamageApplicator().aplicarDanoAoAlvoResolvido(
						personagem, alvo, danoReduzido, false, TipoAcao.REACAO_FANTASMA, estado);

				double danoEmVida = Math.max(0.0, vidaAntes - alvo.getVidaAtual());
				double danoEmEscudo = Math.max(0.0, escudoAntes - alvo.getEscudoAtual());
				double danoEfetivo = danoEmVida + danoEmEscudo;
				if (danoEfetivo <= 0)
					continue;

				curaTotal += danoEfetivo * 0.80;
				System.out.println(">>> BAD OMEN: Aura causa " + String.format("%.1f", danoEfetivo)
						+ " de dano em " + alvo.getNome() + "!");

				if (alvo.isAtivoNoCombate()) {
					Efeito pressagio = EffectFactory.criarEfeito("Presságio", 99999, 1);
					aplicarEfeitoNoAlvo(alvo, pressagio, estado, manager);
				}
			}
		}

		if (curaTotal > 0 && personagem.isAtivoNoCombate()) {
			personagem.setVidaAtual(personagem.getVidaAtual() + curaTotal, estado, controller);
			System.out.println(">>> BAD OMEN: Aura curou " + personagem.getNome() + " em "
					+ String.format("%.1f", curaTotal) + " HP!");
		}
	}

	@Override
	public void onDamageDealt(Personagem personagem, Personagem alvo, double danoCausado, EstadoCombate estado,
			CombatController controller) {
		if (alvo == null || danoCausado <= 0)
			return;

		if (alvo.getEfeitosAtivos().containsKey("Sangramento")) {
			double curaSede = isV2 ? (danoCausado * 0.25) : (int) (danoCausado * 0.25);
			if (curaSede > 0) {
				personagem.setVidaAtual(personagem.getVidaAtual() + curaSede, estado, controller);
				System.out.println(">>> Sede de Sangue (Vampiro) curou " + personagem.getNome() + " em "
						+ String.format("%.1f", curaSede) + " HP!");
			}

			if (isV2) {
				Efeito pressagio = alvo.getEfeitosAtivos().get("Presságio");
				if (pressagio != null && pressagio.getStacks() > 0) {
					double curaPressagio = danoCausado * (0.03 * pressagio.getStacks());
					if (curaPressagio > 0) {
						personagem.setVidaAtual(personagem.getVidaAtual() + curaPressagio, estado, controller);
						System.out.println(">>> BAD OMEN (Presságio x" + pressagio.getStacks() + "): curou "
								+ personagem.getNome() + " em " + String.format("%.1f", curaPressagio) + " HP!");
					}
				}
			}
		}

		if (!this.isTransformed) {
			return;
		}

		CombatManager manager = resolverCombatManager(estado, controller);
		processarEfeitosTransformacao(alvo, danoCausado, estado, manager, Math.random(), Math.random());
	}

	public void processarEfeitosTransformacao(Personagem alvo, double danoCausado, EstadoCombate estado,
			CombatManager manager, double rollSangramento, double rollSecundario) {
		if (!this.isTransformed || alvo == null || danoCausado <= 0) {
			return;
		}

		System.out.println(">>> Forma de Cobra: Verificando chances de efeito...");

		int danoDaSource = Math.max(1, (int) danoCausado);
		boolean efeitoAplicado = false;

		if (isV2) {
			boolean aplicaSangramento = rollSangramento < 0.75;
			boolean aplicaRuptura = rollSecundario < 0.20;

			if (aplicaSangramento && aplicaRuptura) {
				System.out.println(">>> SUCESSO! Aplica [Hemorragia (2 ticks)]!");
				Efeito hemorragia = EffectFactory.criarEfeito("Hemorragia", 200, danoDaSource);
				hemorragia.setDuracaoTUInicial(200);
				hemorragia.setDuracaoTURestante(200);
				aplicarEfeitoNoAlvo(alvo, hemorragia, estado, manager);
				efeitoAplicado = true;
			} else if (aplicaSangramento) {
				System.out.println(">>> SUCESSO! Aplica [Sangramento]!");
				Efeito sangramento = EffectFactory.criarEfeito("Sangramento", 0, danoDaSource);
				aplicarEfeitoNoAlvo(alvo, sangramento, estado, manager);
				efeitoAplicado = true;
			} else if (aplicaRuptura) {
				System.out.println(">>> SUCESSO! Aplica [Ruptura]!");
				Efeito ruptura = EffectFactory.criarEfeito("Ruptura (Cura/Defesa Reduzida)", 250, 0);
				aplicarEfeitoNoAlvo(alvo, ruptura, estado, manager);
				efeitoAplicado = true;
			}
		} else {
			boolean aplicaSangramento = rollSangramento < 0.50;
			boolean aplicaVeneno = rollSecundario < 0.50;

			if (aplicaSangramento && aplicaVeneno) {
				// Causa Toxina (Grau 2: 4 ticks × 50%)
				System.out.println(">>> SUCESSO! Aplica [Toxina]!");
				Efeito toxina = EffectFactory.criarEfeito("Toxina", 0, danoDaSource);
				aplicarEfeitoNoAlvo(alvo, toxina, estado, manager);
				efeitoAplicado = true;
			} else if (aplicaSangramento) {
				// Causa Sangramento (Grau 1: 5 ticks × 25%)
				System.out.println(">>> SUCESSO! Aplica [Sangramento]!");
				Efeito sangramento = EffectFactory.criarEfeito("Sangramento", 0, danoDaSource);
				aplicarEfeitoNoAlvo(alvo, sangramento, estado, manager);
				efeitoAplicado = true;
			} else if (aplicaVeneno) {
				// Causa Veneno (Grau 1: 6 ticks × 20%)
				System.out.println(">>> SUCESSO! Aplica [Veneno]!");
				Efeito veneno = EffectFactory.criarEfeito("Veneno", 0, danoDaSource);
				aplicarEfeitoNoAlvo(alvo, veneno, estado, manager);
				efeitoAplicado = true;
			}
		}

		if (efeitoAplicado) {
			alvo.recalcularAtributosEstatisticas();
		}
	}

	private CombatManager resolverCombatManager(EstadoCombate estado, CombatController controller) {
		if (controller != null && controller.getCombatManager() != null) {
			return controller.getCombatManager();
		}
		return estado != null ? estado.getCombatManager() : null;
	}

	private void aplicarEfeitoNoAlvo(Personagem alvo, Efeito efeito, EstadoCombate estado, CombatManager manager) {
		if (manager != null) {
			manager.getEffectProcessor().aplicarEfeito(alvo, efeito);
		} else {
			alvo.adicionarEfeito(efeito, estado, null);
		}
	}

	private boolean estaNaAura(Personagem centro, Personagem alvo, int raio) {
		int cxMin = centro.getPosX();
		int cxMax = cxMin + Math.max(1, centro.getTamanhoX()) - 1;
		int cyMin = centro.getPosY();
		int cyMax = cyMin + Math.max(1, centro.getTamanhoY()) - 1;

		int axMin = alvo.getPosX();
		int axMax = axMin + Math.max(1, alvo.getTamanhoX()) - 1;
		int ayMin = alvo.getPosY();
		int ayMax = ayMin + Math.max(1, alvo.getTamanhoY()) - 1;

		int dx = Math.max(0, Math.max(axMin - cxMax, cxMin - axMax));
		int dy = Math.max(0, Math.max(ayMin - cyMax, cyMin - ayMax));
		return Math.max(dx, dy) <= raio;
	}
}