package br.com.dantesrpg.model.classes;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.classe.Combo;
import br.com.dantesrpg.model.habilidades.classe.Overpunch;
import br.com.dantesrpg.model.habilidades.classe.QuebraOssos;
import br.com.dantesrpg.model.habilidades.classe.SequenciaDeSocos;
import br.com.dantesrpg.model.habilidades.classe.SocoSerio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Pugilista extends Classe {

	private final String nome = "Pugilista";
	private final String descricao = "Um mestre do combate corpo a corpo que usa os próprios punhos como armas mortais.";
	private final Map<Atributo, Integer> modificadores;
	private final List<Habilidade> habilidadesDaClasse;

	public Pugilista() {
		this.modificadores = new HashMap<>();
		// Bônus do Pugilista: +2 FOR, +1 DES, -1 END
		modificadores.put(Atributo.FORCA, 2);
		modificadores.put(Atributo.DESTREZA, 1);
		modificadores.put(Atributo.ENDURANCE, -1);
		this.habilidadesDaClasse = new ArrayList<>();
		this.habilidadesDaClasse.add(new Combo());
		this.habilidadesDaClasse.add(new SequenciaDeSocos());
		this.habilidadesDaClasse.add(new QuebraOssos());
		this.habilidadesDaClasse.add(new SocoSerio());
	}

	@Override
	public String getNome() {
		return this.nome;
	}

	@Override
	public String getDescricao() {
		return this.descricao;
	}

	@Override
	public String getNomeV2() {
		return "Pugilista V2";
	}

	@Override
	public String getDescricaoV2() {
		return "Combo! torna-se passivo permanente (cópias de 30%) e desbloqueia Overpunch; "
				+ "Sequência de Socos em cone 90° (alcance 2); "
				+ "Quebra Ossos com modos Individual ou Área circular (raio 2); "
				+ "Soco Sério (4 MP, cone externo 135° e epicentro 90°).";
	}

	@Override
	public Map<Atributo, Integer> getModificadoresDeAtributo() {
		return this.modificadores;
	}

	@Override
	public List<Habilidade> getHabilidades(Personagem personagem) {
		List<Habilidade> habilidadesDesbloqueadas = new ArrayList<>();
		int nivelAtual = personagem != null ? personagem.getNivel() : 1;
		boolean v2Ativa = nivelAtual >= getNivelDesbloqueioV2();
		for (Habilidade hab : this.habilidadesDaClasse) {
			if (nivelAtual >= hab.getNivelNecessario()) {
				if (hab instanceof Combo && v2Ativa) {
					habilidadesDesbloqueadas.add(new Combo(true));
					habilidadesDesbloqueadas.add(new Overpunch());
				} else {
					habilidadesDesbloqueadas.add(adaptarHabilidade(hab, nivelAtual));
				}
			}
		}
		return habilidadesDesbloqueadas;
	}

	@Override
	public List<Habilidade> resolverHabilidades(Personagem personagem, List<Habilidade> habilidadesBase) {
		List<Habilidade> resolvidas = new ArrayList<>();
		if (habilidadesBase == null) {
			return resolvidas;
		}
		boolean v2Ativa = isV2Desbloqueada(personagem);
		for (Habilidade habilidade : habilidadesBase) {
			if (habilidade == null || habilidade instanceof Overpunch) {
				continue;
			}
			if (habilidade instanceof Combo) {
				if (v2Ativa) {
					resolvidas.add(new Combo(true));
					resolvidas.add(new Overpunch());
				} else {
					resolvidas.add(new Combo(false));
				}
			} else {
				resolvidas.add(adaptarHabilidade(habilidade, personagem));
			}
		}
		return resolvidas;
	}

	@Override
	public Habilidade adaptarHabilidade(Habilidade habilidade, int nivel) {
		boolean evoluida = nivel >= getNivelDesbloqueioV2();
		if (habilidade instanceof Combo) return new Combo(evoluida);
		if (habilidade instanceof SequenciaDeSocos) return new SequenciaDeSocos(evoluida);
		if (habilidade instanceof QuebraOssos) return new QuebraOssos(evoluida);
		if (habilidade instanceof SocoSerio) return new SocoSerio(evoluida);
		return habilidade;
	}
}
