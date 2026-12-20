package br.com.dantesrpg.model.util;

import br.com.dantesrpg.controller.MapController;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.classes.Campeao;
import br.com.dantesrpg.model.classes.Ladino;
import br.com.dantesrpg.model.combat.DomainManager;
import br.com.dantesrpg.model.combat.KnockbackProcessor;
import br.com.dantesrpg.model.combat.KnockbackResult;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.enums.PesoEntidade;
import br.com.dantesrpg.model.enums.TipoEfeito;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Regras compartilhadas do Ladino V2 (nível 10+):
 * Stealth V2, Sussurro Sombrio permanente, Destruidor de Campeões,
 * Dor Compartilhada e Retaliação.
 */
public final class LadinoUtils {

	public static final String EFEITO_STEALTH = "Stealth";
	public static final String EFEITO_STEALTH_V2 = "Stealth V2";
	public static final String EFEITO_SUSSURRO_SOMBRIO = "Sussurro Sombrio";
	public static final String EFEITO_DOR_COMPARTILHADA = "Dor Compartilhada";
	public static final String EFEITO_RETALIACAO = "Retaliação";

	public static final String PROP_DOR_CAUSADO = "DOR_COMPARTILHADA_CAUSADO";
	public static final String PROP_DOR_SOFRIDO = "DOR_COMPARTILHADA_SOFRIDO";

	public static final int DURACAO_DOR_COMPARTILHADA_TU = 300;
	public static final int DURACAO_RETALIACAO_TU = 9999;
	public static final int RAIO_ESFERA_RETALIACAO = 2;
	public static final int FORCA_EMPUXO_RETALIACAO = 6;

	private LadinoUtils() {
	}

	public static boolean isLadinoV2(Personagem personagem) {
		return personagem != null && personagem.getClasse() instanceof Ladino ladino
				&& ladino.isV2Desbloqueada(personagem);
	}

	public static boolean isSussurroSombrioPermanente(Personagem personagem) {
		return isLadinoV2(personagem);
	}

	public static boolean isDestruidorDeCampeoesAtivo(Personagem personagem) {
		return isLadinoV2(personagem);
	}

	public static boolean estaEmStealth(Personagem personagem) {
		return personagem != null && (personagem.getEfeitosAtivos().containsKey(EFEITO_STEALTH)
				|| personagem.getEfeitosAtivos().containsKey(EFEITO_STEALTH_V2));
	}

	public static boolean estaEmStealthV2(Personagem personagem) {
		return personagem != null && personagem.getEfeitosAtivos().containsKey(EFEITO_STEALTH_V2);
	}

	/** Verifica se o token deve ficar oculto visualmente no tabuleiro devido ao Stealth V2. */
	public static boolean deveOcultarNoTabuleiro(Personagem personagem, Personagem atorTurnoVisual) {
		return estaEmStealthV2(personagem) && personagem != atorTurnoVisual;
	}

	public static double getMultiplicadorDestruidorDeCampeoes(Personagem ator, Personagem alvo) {
		if (!isDestruidorDeCampeoesAtivo(ator) || !isAlvoCampeao(ator, alvo)) {
			return 1.0;
		}
		return 1.50;
	}

	/**
	 * Lista de campeões de Destruidor de Campeões:
	 * 1) inimigos com efeito de campeão/guardião/shield;
	 * 2) inimigos pesados (pesado, muito pesado, imóvel);
	 * 3) chefes (Corte Infernal, Colosso, Prime, Deus, Alter, múltiplos segmentos ou tag chefe/boss);
	 * 4) inimigos radiantes ou com a tag poderoso.
	 */
	public static boolean isAlvoCampeao(Personagem ator, Personagem alvo) {
		if (alvo == null || alvo instanceof ObjetoDestrutivel || alvo instanceof BarreiraDominio) {
			return false;
		}
		if (ator != null && ator.getFaccao() != null && ator.getFaccao().equals(alvo.getFaccao())) {
			return false;
		}

		if (ClassificacaoCriatura.ehChefeOuCampeao(alvo::temTagCriatura) || alvo.isRadiante() || alvo.isPoderoso()) {
			return true;
		}

		PesoEntidade peso = alvo.getPesoEntidade();
		if (peso == PesoEntidade.PESADO || peso == PesoEntidade.MUITO_PESADO || peso == PesoEntidade.IMOVEL) {
			return true;
		}

		if (temEfeitoDeCampeao(alvo)) {
			return true;
		}

		return isChefe(alvo);
	}

	private static boolean temEfeitoDeCampeao(Personagem alvo) {
		if (alvo.getClasse() instanceof Campeao) {
			return true;
		}
		if (alvo.getEfeitosAtivos() == null) {
			return false;
		}
		for (String nomeEfeito : alvo.getEfeitosAtivos().keySet()) {
			String norm = normalizar(nomeEfeito);
			if (norm.contains("campeao") || norm.contains("guardiao") || norm.equals("shield")) {
				return true;
			}
		}
		return false;
	}

	private static boolean isChefe(Personagem alvo) {
		if (alvo.getSegmentosVida() > 1) {
			return true;
		}
		if (alvo.getRaca() != null) {
			String raca = normalizar(alvo.getRaca().getNome());
			if (raca.contains("corte infernal") || raca.contains("colosso")
					|| raca.contains("prime") || raca.contains("deus") || raca.contains("alter")) {
				return true;
			}
		}
		String nome = normalizar(alvo.getNome());
		String bestiarioId = normalizar(alvo.getBestiarioId());
		if (nome.contains("chefe") || nome.contains("boss") || bestiarioId.contains("chefe") || bestiarioId.contains("boss")) {
			return true;
		}
		for (String prop : alvo.getPropriedades()) {
			String normProp = normalizar(prop);
			if (normProp.contains("chefe") || normProp.contains("boss")) {
				return true;
			}
		}
		return false;
	}

	private static String normalizar(String texto) {
		if (texto == null) {
			return "";
		}
		return Normalizer.normalize(texto, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.toLowerCase(Locale.ROOT)
				.trim();
	}

	// ========== DOR COMPARTILHADA & RETALIAÇÃO ==========

	public static void limparAcumuladoDorCompartilhada(Personagem personagem) {
		if (personagem == null) {
			return;
		}
		personagem.getPropriedades().removeIf(p -> p != null
				&& (p.startsWith(PROP_DOR_CAUSADO + ":") || p.startsWith(PROP_DOR_SOFRIDO + ":")));
	}

	public static void registrarDanoCausadoDorCompartilhada(Personagem personagem, double dano) {
		if (personagem == null || dano <= 0) {
			return;
		}
		double atual = obterValorDecimalPropriedade(personagem, PROP_DOR_CAUSADO);
		definirValorDecimalPropriedade(personagem, PROP_DOR_CAUSADO, atual + dano);
	}

	public static void registrarDanoSofridoDorCompartilhada(Personagem personagem, double dano) {
		if (personagem == null || dano <= 0) {
			return;
		}
		double atual = obterValorDecimalPropriedade(personagem, PROP_DOR_SOFRIDO);
		definirValorDecimalPropriedade(personagem, PROP_DOR_SOFRIDO, atual + dano);
	}

	public static double obterDanoCausadoDorCompartilhada(Personagem personagem) {
		return obterValorDecimalPropriedade(personagem, PROP_DOR_CAUSADO);
	}

	public static double obterDanoSofridoDorCompartilhada(Personagem personagem) {
		return obterValorDecimalPropriedade(personagem, PROP_DOR_SOFRIDO);
	}

	public static double obterAcumuladoRetaliacao(Personagem personagem) {
		return obterDanoCausadoDorCompartilhada(personagem) + obterDanoSofridoDorCompartilhada(personagem);
	}

	public static void concluirDorCompartilhada(Personagem personagem) {
		if (personagem == null || !personagem.isVivo()) {
			return;
		}
		personagem.adicionarEfeito(new br.com.dantesrpg.model.Efeito(
				EFEITO_RETALIACAO, TipoEfeito.BUFF, DURACAO_RETALIACAO_TU, null, 0, 0));
		System.out.println(">>> DOR COMPARTILHADA ENCERRADA: " + personagem.getNome()
				+ " recebeu [" + EFEITO_RETALIACAO + "] (acumulado: "
				+ String.format(Locale.ROOT, "%.1f", obterAcumuladoRetaliacao(personagem)) + ").");
	}

	public static void consumirRetaliacao(Personagem personagem) {
		if (personagem == null) {
			return;
		}
		personagem.removerEfeito(EFEITO_RETALIACAO);
		limparAcumuladoDorCompartilhada(personagem);
	}

	/** Retorna combatentes na esfera de raio 2 (Manhattan) ao redor do alvo principal, excluindo ator e alvoPrincipal. */
	public static List<Personagem> encontrarAlvosNaEsferaRetaliacao(Personagem ator, Personagem alvoPrincipal,
			EstadoCombate estado, CombatManager manager) {
		List<Personagem> encontrados = new ArrayList<>();
		if (ator == null || alvoPrincipal == null || estado == null || estado.getCombatentes() == null) {
			return encontrados;
		}
		DomainManager domainManager = manager != null ? manager.getDomainManager() : null;
		for (Personagem candidato : estado.getCombatentes()) {
			if (candidato == null || candidato == ator || candidato == alvoPrincipal) {
				continue;
			}
			boolean ativo = candidato.isAtivoNoCombate();
			if (!ativo && candidato instanceof ObjetoDestrutivel obj) {
				ativo = obj.isIntacto();
			}
			if (!ativo) {
				continue;
			}
			if (domainManager != null && !domainManager.podemInteragir(ator, candidato)) {
				continue;
			}
			if (estaNaEsfera(alvoPrincipal, candidato, RAIO_ESFERA_RETALIACAO)) {
				encontrados.add(candidato);
			}
		}
		return encontrados;
	}

	public static void empurrarAliadosNaEsfera(Personagem ator, Personagem alvoPrincipal,
			EstadoCombate estado, CombatManager manager) {
		if (ator == null || alvoPrincipal == null || estado == null || manager == null) {
			return;
		}
		KnockbackProcessor kp = manager.getKnockbackProcessor();
		if (kp == null) {
			return;
		}
		MapController mapController = manager.getMainController() != null
				? manager.getMainController().getMapController()
				: null;
		for (Personagem candidato : List.copyOf(encontrarAlvosNaEsferaRetaliacao(ator, alvoPrincipal, estado, manager))) {
			if (!candidato.isVivo() || !Objects.equals(ator.getFaccao(), candidato.getFaccao())) {
				continue;
			}
			KnockbackResult resultado = kp.calcularEmpuxo(alvoPrincipal, candidato, FORCA_EMPUXO_RETALIACAO, mapController);
			if (resultado.houveMomento()) {
				kp.executarEmpuxo(candidato, resultado);
			}
		}
	}

	private static boolean estaNaEsfera(Personagem centro, Personagem candidato, int raio) {
		for (int cy = centro.getPosY(); cy < centro.getPosY() + Math.max(1, centro.getTamanhoY()); cy++) {
			for (int cx = centro.getPosX(); cx < centro.getPosX() + Math.max(1, centro.getTamanhoX()); cx++) {
				for (int y = candidato.getPosY(); y < candidato.getPosY() + Math.max(1, candidato.getTamanhoY()); y++) {
					for (int x = candidato.getPosX(); x < candidato.getPosX() + Math.max(1, candidato.getTamanhoX()); x++) {
						if (Math.abs(x - cx) + Math.abs(y - cy) <= raio) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static double obterValorDecimalPropriedade(Personagem personagem, String chave) {
		if (personagem == null) {
			return 0.0;
		}
		String prefixo = chave + ":";
		for (String prop : personagem.getPropriedades()) {
			if (prop != null && prop.startsWith(prefixo)) {
				try {
					return Double.parseDouble(prop.substring(prefixo.length()));
				} catch (NumberFormatException ignored) {
					return 0.0;
				}
			}
		}
		return 0.0;
	}

	private static void definirValorDecimalPropriedade(Personagem personagem, String chave, double valor) {
		if (personagem == null) {
			return;
		}
		String prefixo = chave + ":";
		personagem.getPropriedades().removeIf(p -> p != null && p.startsWith(prefixo));
		personagem.getPropriedades().add(prefixo + String.format(Locale.ROOT, "%.4f", Math.max(0.0, valor)));
	}
}
