package br.com.dantesrpg.model;

import br.com.dantesrpg.model.enums.Atributo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class Classe {
	public static final int NIVEL_DESBLOQUEIO_V2 = 10;

	public abstract String getNome();

	public abstract String getDescricao();

	/**
	 * Retorna os bônus e penalidades de atributo concedidos pela classe. Ex:
	 * {FORCA: +2, ENDURANCE: -1}
	 */
	public abstract Map<Atributo, Integer> getModificadoresDeAtributo();

	public abstract List<Habilidade> getHabilidades(Personagem personagem);

	public String getNomeV2() {
		return null;
	}

	public String getDescricaoV2() {
		return null;
	}

	public int getNivelDesbloqueioV2() {
		return NIVEL_DESBLOQUEIO_V2;
	}

	public boolean possuiV2() {
		return getNomeV2() != null;
	}

	/** Classes V2 são desbloqueadas automaticamente quando o personagem atinge o nível exigido. */
	public boolean isV2Desbloqueada(Personagem personagem) {
		return possuiV2() && personagem != null && personagem.getNivel() >= getNivelDesbloqueioV2();
	}

	public String getNomeExibicao(Personagem personagem) {
		return isV2Desbloqueada(personagem) ? getNomeV2() : getNome();
	}

	public Habilidade adaptarHabilidade(Habilidade habilidade, int nivel) {
		return habilidade;
	}

	public Habilidade adaptarHabilidade(Habilidade habilidade, Personagem personagem) {
		int nivel = personagem != null ? personagem.getNivel() : 1;
		return adaptarHabilidade(habilidade, nivel);
	}

	/** Adapta uma lista de habilidades já armazenada no personagem para o nível atual. */
	public List<Habilidade> resolverHabilidades(Personagem personagem, List<Habilidade> habilidadesBase) {
		List<Habilidade> resolvidas = new ArrayList<>();
		if (habilidadesBase == null) {
			return resolvidas;
		}
		for (Habilidade habilidade : habilidadesBase) {
			if (habilidade != null) {
				resolvidas.add(adaptarHabilidade(habilidade, personagem));
			}
		}
		return resolvidas;
	}
}