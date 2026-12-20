package br.com.dantesrpg.model.armas.unicas;

import br.com.dantesrpg.model.AcaoMestreInput;
import br.com.dantesrpg.model.items.equipamentos.ArmaMelee;
import br.com.dantesrpg.model.CombatManager;
import br.com.dantesrpg.model.items.equipamentos.EfeitoOnHit;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.enums.Raridade;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.habilidades.HabilidadeFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Machado Jötunbani — arma única de Brunhilda, com despertar da Bifrost no nível 10. */
public class MachadoJotunbani extends ArmaMelee {

	public static final String EFEITO_BIFROST_ATIVA = "Bifrost (ativa)";
	public static final String EFEITO_CONGELAMENTO = "Congelamento";
	public static final String EFEITO_LJOSSTIGUR = "Ljósstígur";

	public static final String HABILIDADE_ARREMESSO = "Arremesso de Machado";
	public static final String HABILIDADE_OLHO_HEIMDALL = "Olho de Heimdall";
	public static final String HABILIDADE_SVERD_BIFROST = "Sverð Bifröst";
	public static final String HABILIDADE_FACHO_GJALLAR = "Facho de Gjallar";
	public static final String HABILIDADE_TRAVESSIA = "Travessia dos Nove Reinos";

	private static final int NIVEL_DESPERTAR_BIFROST = 10;
	private static final double BONUS_DANO_BIFROST = 0.20;
	private static final int MAX_ALVOS_RICOCHETE = 3;
	private static final double MULTIPLICADOR_RICOCHETE = 0.50;

	private Personagem portador;

	public MachadoJotunbani() {
		super("Machado Jötunbani", "Machado",
				"O poder do gelo nórdico concentrado em um machado histórico",
				Raridade.UNICO, 20, 30, 1, Atributo.FORCA, 90, 2);
		this.setTipoMoeda("OURO");
		this.setWielding(2);
		this.setTipoAlvo(TipoAlvo.CONE);
		this.setTamanhoArea(135);
		this.addHabilidadeConcedida(HABILIDADE_ARREMESSO);
		this.setNomeEfeitoOnHit(EFEITO_CONGELAMENTO);
		this.setChanceEfeitoOnHit(0.5);
	}

	public void vincularPortador(Personagem portador) {
		if (portador != null) {
			this.portador = portador;
		}
	}

	public boolean isBifrostAtiva() {
		return isBifrostAtiva(this.portador);
	}

	public boolean isBifrostAtiva(Personagem ator) {
		Personagem referencia = ator != null ? ator : this.portador;
		return referencia != null && referencia.getEfeitosAtivos().containsKey(EFEITO_BIFROST_ATIVA);
	}

	@Override
	public void onCombatStart(Personagem ator, EstadoCombate estado) {
		vincularPortador(ator);
	}

	@Override
	public int getAlcance() {
		return super.getAlcance() + (isBifrostAtiva() ? 1 : 0);
	}

	@Override
	public double getBonusDanoArma(Personagem ator, Personagem alvo, EstadoCombate estado, AcaoMestreInput input) {
		vincularPortador(ator);
		return isBifrostAtiva(ator) ? (1.0 + BONUS_DANO_BIFROST) : 1.0;
	}

	@Override
	public void onAttackHit(Personagem ator, Personagem alvo, double danoCausado, EstadoCombate estado,
			CombatManager manager) {
		vincularPortador(ator);
		super.onAttackHit(ator, alvo, danoCausado, estado, manager);
	}

	@Override
	public String getNomeEfeitoOnHit() {
		return isBifrostAtiva() ? EFEITO_LJOSSTIGUR : super.getNomeEfeitoOnHit();
	}

	@Override
	public double getChanceEfeitoOnHit() {
		return isBifrostAtiva() ? 1.0 : super.getChanceEfeitoOnHit();
	}

	@Override
	public List<EfeitoOnHit> getEfeitosOnHit() {
		if (isBifrostAtiva()) {
			return List.of(new EfeitoOnHit(EFEITO_LJOSSTIGUR, 1.0));
		}
		return super.getEfeitosOnHit();
	}

	@Override
	public List<String> getHabilidadesConcedidasNomes() {
		List<String> habilidades = new ArrayList<>();
		boolean bifrostAtiva = isBifrostAtiva();
		boolean podeBifrost = (this.portador == null) || (this.portador.getNivel() >= NIVEL_DESPERTAR_BIFROST);

		if (bifrostAtiva) {
			habilidades.add(HABILIDADE_SVERD_BIFROST);
			habilidades.add(HABILIDADE_FACHO_GJALLAR);
			habilidades.add(HABILIDADE_TRAVESSIA);
		} else {
			habilidades.add(HABILIDADE_ARREMESSO);
		}

		if (podeBifrost) {
			habilidades.add(HABILIDADE_OLHO_HEIMDALL);
		}
		return Collections.unmodifiableList(habilidades);
	}

	@Override
	public Habilidade getHabilidadeInstancia(String nomeHab) {
		if (nomeHab == null) {
			return null;
		}
		Habilidade hab = HabilidadeFactory.criarHabilidadePorNome(nomeHab);
		return hab != null ? hab : super.getHabilidadeInstancia(nomeHab);
	}

	// === Ataque Alternativo: Ricochete ===

	@Override
	public boolean hasAtaqueAlternativoBasico() {
		return true;
	}

	@Override
	public String getNomeAtaqueAlternativoBasico() {
		return "Ricochete";
	}

	@Override
	public String getDescricaoAtaqueAlternativoBasico() {
		return String.format(java.util.Locale.US,
				"0.50x Dano por alvo, até %d alvos (Múltiplos), alcance %d",
				MAX_ALVOS_RICOCHETE, getAlcanceAtaqueAlternativoBasico());
	}

	@Override
	public double getMultiplicadorAtaqueAlternativoBasico() {
		return MULTIPLICADOR_RICOCHETE;
	}

	@Override
	public int getAlcanceAtaqueAlternativoBasico() {
		return getAlcance();
	}

	@Override
	public TipoAlvo getTipoAlvoAtaqueAlternativoBasico() {
		return TipoAlvo.MULTIPLOS;
	}

	@Override
	public int getNumeroAlvosAtaqueAlternativoBasico() {
		return MAX_ALVOS_RICOCHETE;
	}

	@Override
	public boolean isAtaqueAlternativoPermiteRepetirAlvo() {
		return false;
	}
}
