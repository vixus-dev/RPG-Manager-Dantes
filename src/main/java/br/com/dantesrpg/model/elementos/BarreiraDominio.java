package br.com.dantesrpg.model.elementos;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.model.Efeito;
import br.com.dantesrpg.model.EstadoCombate;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.classes.ClassePlaceholder;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.racas.RaçaPlaceholder;

import java.util.EnumMap;
import java.util.Map;

/**
 * Representação atacável da barreira externa de um domínio restrito (Grau 1).
 * Não participa da fila de turnos e sincroniza seu HP diretamente com o {@link Dominio}.
 */
public class BarreiraDominio extends Personagem {

	private final Dominio dominio;

	public BarreiraDominio(Dominio dominio) {
		super(
				resolverNome(dominio),
				new RaçaPlaceholder(),
				new ClassePlaceholder(),
				1,
				criarAtributosNeutros(),
				(int) Math.max(1L, Math.round(dominio != null ? dominio.getBarreiraHpMaximo() : 1.0)),
				0
		);
		this.dominio = dominio;
		setFaccao("BARREIRA");
		sincronizarHpComDominio();
	}

	private static String resolverNome(Dominio dominio) {
		if (dominio == null || dominio.getNomeEfeito() == null || dominio.getNomeEfeito().isBlank()) {
			return "Barreira de Domínio";
		}
		return "Barreira: " + dominio.getNomeEfeito();
	}

	private static Map<Atributo, Integer> criarAtributosNeutros() {
		Map<Atributo, Integer> atributos = new EnumMap<>(Atributo.class);
		for (Atributo a : Atributo.values()) {
			atributos.put(a, 1);
		}
		return atributos;
	}

	public Dominio getDominio() {
		return dominio;
	}

	public boolean isIntacta() {
		return dominio != null && dominio.possuiBarreiraAtiva();
	}

	public void sincronizarHpComDominio() {
		if (dominio == null) {
			return;
		}
		double max = Math.max(1.0, dominio.getBarreiraHpMaximo());
		double atual = Math.max(0.0, Math.min(max, dominio.getBarreiraHpAtual()));
		setVidaMaximaBase((int) Math.ceil(max));
		setVidaMaxima(max);
		setVidaAtualInterno(atual);
	}

	@Override
	public boolean isAtivoNoCombate() {
		return false;
	}

	@Override
	public boolean isVivo() {
		return isIntacta();
	}

	@Override
	public double getVidaMaxima() {
		return dominio != null ? Math.max(0.0, dominio.getBarreiraHpMaximo()) : super.getVidaMaxima();
	}

	@Override
	public double getVidaAtual() {
		return dominio != null ? Math.max(0.0, dominio.getBarreiraHpAtual()) : super.getVidaAtual();
	}

	@Override
	public void setVidaAtual(double novaVida, EstadoCombate estado, CombatController controller) {
		if (dominio == null) {
			return;
		}
		double max = Math.max(0.0, dominio.getBarreiraHpMaximo());
		double clamped = Math.max(0.0, Math.min(max, novaVida));
		dominio.setBarreiraHpAtual(clamped);
		sincronizarHpComDominio();
	}

	@Override
	public int getArmaduraTotal() {
		return 0;
	}

	@Override
	public double getReducaoDanoArmadura() {
		return 0.0;
	}

	@Override
	public double getReducaoDanoTopor() {
		return 0.0;
	}

	@Override
	public int getPosX() {
		return dominio != null ? dominio.getCentroX() : super.getPosX();
	}

	@Override
	public int getPosY() {
		return dominio != null ? dominio.getCentroY() : super.getPosY();
	}

	@Override
	public boolean ocupa(int x, int y) {
		return dominio != null && dominio.contemCoordenada(x, y);
	}

	@Override
	public void adicionarEfeito(Efeito novoEfeito) {
		// Barreiras de domínio não recebem buffs, debuffs ou DoTs.
	}

	@Override
	public void adicionarEfeito(Efeito novoEfeito, EstadoCombate estado, br.com.dantesrpg.model.CombatManager manager) {
		// Barreiras de domínio não recebem buffs, debuffs ou DoTs.
	}
}
