package br.com.dantesrpg.model.classes;

import br.com.dantesrpg.model.*;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.classe.*;
import java.util.*;

public class Paladino extends Classe {
	private final String nome = "Paladino";
	private final String descricao = "Guerreiro sagrado focado em buffs e proteção.";
	private final Map<Atributo, Integer> modificadores;
	private final List<Habilidade> habilidadesDaClasse;

	public Paladino() {
		this.modificadores = new HashMap<>();
		modificadores.put(Atributo.FORCA, 1);
		modificadores.put(Atributo.ENDURANCE, 1);
		modificadores.put(Atributo.TOPOR, 1);
		modificadores.put(Atributo.SORTE, -1);

		this.habilidadesDaClasse = new ArrayList<>();
		this.habilidadesDaClasse.add(new Rezar());
		this.habilidadesDaClasse.add(new Purificar());
		this.habilidadesDaClasse.add(new Bencao());
		this.habilidadesDaClasse.add(new SwordOfHope());
	}

	@Override
	public String getNome() {
		return nome;
	}

	@Override
	public String getDescricao() {
		return descricao;
	}

	@Override
	public String getNomeV2() {
		return "Paladino V2";
	}

	@Override
	public String getDescricaoV2() {
		return "Rezar aplica todas as bênçãos de uma vez por 200 TU e reduz Pecado em 2; "
				+ "Purificar remove debuffs, DoTs e maldições de toda a equipe; "
				+ "Bênção abençoa aliados em área 5×5 e reduz Pecado em 1.";
	}

	@Override
	public Map<Atributo, Integer> getModificadoresDeAtributo() {
		return modificadores;
	}

	@Override
	public List<Habilidade> getHabilidades(Personagem personagem) {
		List<Habilidade> desbloqueadas = new ArrayList<>();
		int nivelAtual = personagem != null ? personagem.getNivel() : 1;
		for (Habilidade h : habilidadesDaClasse) {
			if (nivelAtual >= h.getNivelNecessario()) {
				desbloqueadas.add(adaptarHabilidade(h, nivelAtual));
			}
		}
		return desbloqueadas;
	}

	@Override
	public Habilidade adaptarHabilidade(Habilidade habilidade, int nivel) {
		boolean evoluida = nivel >= getNivelDesbloqueioV2();
		if (habilidade instanceof Rezar) return new Rezar(evoluida);
		if (habilidade instanceof Purificar) return new Purificar(evoluida);
		if (habilidade instanceof Bencao) return new Bencao(evoluida);
		return habilidade;
	}
}