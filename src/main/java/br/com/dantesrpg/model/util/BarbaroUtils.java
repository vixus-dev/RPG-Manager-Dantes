package br.com.dantesrpg.model.util;

import br.com.dantesrpg.model.combat.effects.EffectFactory;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.enums.TipoAcao;
import br.com.dantesrpg.model.map.EstadoMapa;
import java.util.List;
import java.util.Objects;

/**
 * Regras específicas do Bárbaro: acúmulos de Raiva e impactos do Balanço Temerário.
 * A dívida e o bônus proporcional de Raiva são gerenciados por
 * {@link ContratoDeVidaUtils}, preservando os IDs antigos dos contratos.
 */
public final class BarbaroUtils {

	public static final String EFEITO_CONTRATO = ContratoDeVidaUtils.EFEITO_BARBARO_BUFF;
	public static final String EFEITO_BALANCO_TEMERARIO = "Balanço Temerário";

	private static final int STACKS_POR_USO = 2;
	private static final int MAX_STACKS = 16;

	private BarbaroUtils() {
	}

	private static boolean isBarbaroV2(Personagem personagem) {
		if (personagem == null) {
			return false;
		}
		if (personagem.getClasse() != null) {
			return personagem.isClasseV2();
		}
		return personagem.getNivel() >= br.com.dantesrpg.model.Classe.NIVEL_DESBLOQUEIO_V2;
	}

	/** Acumula stacks no contrato Bárbaro, respeitando o limite de 16 (80% HP). */
	public static void acumularContrato(Personagem personagem) {
		if (personagem == null)
			return;

		ContratoDeVida existente = ContratoDeVidaUtils.getContratoBarbaro(personagem);
		int stacksAtuais = (existente != null) ? existente.getStacksBarbaroIniciais() : 0;
		int novosStacks = Math.min(MAX_STACKS, stacksAtuais + (isBarbaroV2(personagem) ? 8 : STACKS_POR_USO));
		if (novosStacks == stacksAtuais)
			return;

		double percentualTotal = novosStacks * 0.05;
		double valor = personagem.getVidaMaximaBase() * percentualTotal;

		if (existente != null) {
			// Remove o antigo e cria o novo com a dívida cheia (acumula do zero após incrementar).
			personagem.getContratosDeVida().remove(existente);
		}
		ContratoDeVida novo = new ContratoDeVida(ContratoDeVida.FONTE_BARBARO, valor, -1, false);
		novo.setStacksBarbaroIniciais(novosStacks);
		ContratoDeVidaUtils.adicionarContrato(personagem, novo);
	}

	/** Encerra o contrato bárbaro (usado no fim do combate). */
	public static void encerrarContrato(Personagem personagem) {
		if (personagem == null || !temContratoAtivo(personagem))
			return;
		ContratoDeVida c = ContratoDeVidaUtils.getContratoBarbaro(personagem);
		if (c != null) {
			personagem.getContratosDeVida().remove(c);
		}
		personagem.removerEfeito(EFEITO_CONTRATO);
		personagem.removerEfeito(ContratoDeVidaUtils.EFEITO_BARBARO_EVOLUIDO);
		personagem.recalcularAtributosEstatisticas();
	}

	public static boolean temContratoAtivo(Personagem personagem) {
		return ContratoDeVidaUtils.getContratoBarbaro(personagem) != null;
	}

	public static int getStacksContrato(Personagem personagem) {
		return ContratoDeVidaUtils.getStacksBarbaro(personagem);
	}

	public static int getPercentualContrato(Personagem personagem) {
		return ContratoDeVidaUtils.getPercentualContratoBarbaro(personagem);
	}

	public static int getBonusDanoPercentual(Personagem personagem) {
		return ContratoDeVidaUtils.getBonusDanoPercentualBarbaro(personagem);
	}

	/** O sorteio ocorre apenas no acerto confirmado; dano secundário não dispara on-hit. */
	public static void processarBalancoTemerario(Personagem ator, Personagem alvo, double dano,
			EstadoCombate estado, CombatManager manager) {
		processarBalancoTemerario(ator, alvo, dano, estado, manager, Math.random());
	}

	static void processarBalancoTemerario(Personagem ator, Personagem alvo, double dano,
			EstadoCombate estado, CombatManager manager, double sorteio) {
		if (ator == null || alvo == null || manager == null || dano <= 0
				|| !ator.getEfeitosAtivos().containsKey(EFEITO_BALANCO_TEMERARIO)) return;
		boolean evoluida = isBarbaroV2(ator);
		if (sorteio < (evoluida ? 0.80 : 0.50)) {
			manager.getEffectProcessor().aplicarEfeito(alvo, EffectFactory.criarEfeito("Choque", 1, 20));
			return;
		}
		if (!evoluida || estado == null || alvo.getPosX() < 0 || alvo.getPosY() < 0) return;
		EstadoMapa mapa = manager.getMainController() != null ? manager.getMainController().getEstadoMapa() : null;
		for (Personagem vizinho : List.copyOf(estado.getCombatentes())) {
			if (vizinho == ator || vizinho == alvo || !vizinho.isAtivoNoCombate()
					|| Objects.equals(ator.getFaccao(), vizinho.getFaccao())) continue;
			if (!intersecaImpacto(vizinho, alvo.getPosX(), alvo.getPosY(), mapa)) continue;
			double danoReduzido = manager.getDamageCalculator().aplicarReducaoArmadura(dano, ator, vizinho, estado);
			manager.getDamageApplicator().aplicarDanoAoAlvoResolvido(ator, vizinho, danoReduzido, false, TipoAcao.ECO, estado);
		}
	}

	private static boolean intersecaImpacto(Personagem personagem, int centroX, int centroY, EstadoMapa mapa) {
		for (int x = Math.max(centroX - 1, personagem.getPosX());
				x <= Math.min(centroX + 1, personagem.getPosX() + personagem.getTamanhoX() - 1); x++) {
			for (int y = Math.max(centroY - 1, personagem.getPosY());
					y <= Math.min(centroY + 1, personagem.getPosY() + personagem.getTamanhoY() - 1); y++) {
				if (x >= 0 && y >= 0 && (mapa == null || mapa.getLargura() == 0 || !mapa.isParede(x, y))) return true;
			}
		}
		return false;
	}
}
