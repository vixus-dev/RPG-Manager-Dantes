package br.com.dantesrpg.model.racas;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.items.equipamentos.Arma;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.Raça;
import br.com.dantesrpg.model.enums.TipoEfeito;

/** Comportamento exclusivo do construto GutterMan. */
public class GutterMan extends Raça {

	protected static final String EFEITO_SHIELD = "Shield";
	private static final String EFEITO_COOLDOWN_RESTOCK = "CD:shield Restock";
	private static final int DURACAO_INFINITA = 99_999;

	@Override
	public String getNome() {
		return "Maquina-Maior";
	}

	@Override
	public String getDescricaoPassiva() {
		return "Construto protegido por um escudo que reduz 99% do dano recebido (atravessado por penetração de armadura e DoTs), protege contra reduções de defesa e impede morte enquanto ativo.";
	}

	@Override
	public List<Habilidade> getRacialAbilities(Personagem personagem) {
		return Collections.emptyList();
	}

	@Override
	public void onCombatStart(Personagem personagem, EstadoCombate estado) {
		aplicarShield(personagem);
	}

	public boolean temShieldAtivo(Personagem personagem) {
		return personagem != null && personagem.getEfeitosAtivos().containsKey(EFEITO_SHIELD);
	}

	@Override
	public boolean protegeReducaoDefesa(Personagem personagem) {
		return temShieldAtivo(personagem);
	}

	@Override
	public boolean impedeMorte(Personagem personagem) {
		return temShieldAtivo(personagem);
	}

	@Override
	public double ajustarNovaVidaAposDano(Personagem personagem, double vidaAntiga, double novaVida,
			EstadoCombate estado, CombatController controller) {
		if (personagem != null && vidaAntiga > 0 && novaVida < 1.0 && impedeMorte(personagem)) {
			System.out.println(">>> GUTTERMAN SHIELD: impediu golpe letal (" + personagem.getNome() + " mantido em 1 HP).");
			return Math.min(vidaAntiga, 1.0);
		}
		return novaVida;
	}

	@Override
	public double getMultiplicadorDanoRecebidoPreArmadura(Personagem personagem, Personagem atacante,
			EstadoCombate estado) {
		return getMultiplicadorDanoRecebidoPreArmadura(personagem, atacante, estado,
				atacante != null ? atacante.getArmaEquipada() : null);
	}

	@Override
	public double getMultiplicadorDanoRecebidoPreArmadura(Personagem personagem, Personagem atacante,
			EstadoCombate estado, Arma arma) {
		if (!temShieldAtivo(personagem)) {
			return 1.0;
		}
		double penetracao = 0.0;
		Arma armaEfetiva = arma != null ? arma : (atacante != null ? atacante.getArmaEquipada() : null);
		if (atacante != null && armaEfetiva != null) {
			penetracao = armaEfetiva.getPenetracaoArmaduraPercentual(atacante, personagem, estado);
		}
		double penetracaoClamped = Math.max(0.0, Math.min(penetracao, 1.0));
		double reducaoEfetiva = 0.99 * (1.0 - penetracaoClamped);
		return Math.max(0.0, 1.0 - reducaoEfetiva);
	}

	@Override
	public void onEffectUpdate(Personagem personagem, Efeito efeito, boolean isAplicado) {
		if (personagem == null || efeito == null) {
			return;
		}

		if (!isAplicado && EFEITO_SHIELD.equalsIgnoreCase(efeito.getNome())
				&& !personagem.getEfeitosAtivos().containsKey(EFEITO_COOLDOWN_RESTOCK)) {
			Efeito cooldown = new Efeito(EFEITO_COOLDOWN_RESTOCK, TipoEfeito.DEBUFF, 500, null, 0, 0);
			personagem.adicionarEfeito(cooldown);
			System.out.println(">>> GUTTERMAN: Shield quebrado; shield Restock em cooldown por 500 TU.");
		}
	}

	@Override
	public void onCriticalHitTaken(Personagem personagem, Personagem atacante, EstadoCombate estado) {
		if (temShieldAtivo(personagem)) {
			System.out.println(">>> GUTTERMAN: golpe crítico detectado; Shield removido.");
			personagem.removerEfeito(EFEITO_SHIELD);
		}
	}

	private void aplicarShield(Personagem personagem) {
		if (personagem == null || temShieldAtivo(personagem)) {
			return;
		}
		personagem.adicionarEfeito(new Efeito(EFEITO_SHIELD, TipoEfeito.BUFF, DURACAO_INFINITA,
				Map.of(), 0, 0));
	}
}
