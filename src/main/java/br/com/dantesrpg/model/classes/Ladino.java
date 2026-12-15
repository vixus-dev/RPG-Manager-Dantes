package br.com.dantesrpg.model.classes;

import br.com.dantesrpg.model.Classe;
import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.enums.Atributo;
import br.com.dantesrpg.model.habilidades.classe.PassoEscuro;
import br.com.dantesrpg.model.habilidades.classe.Retaliacao;
import br.com.dantesrpg.model.habilidades.classe.SussurroSombrio;
import br.com.dantesrpg.model.habilidades.classe.DestruidorDeGuardioes;
import br.com.dantesrpg.model.habilidades.classe.DorCompartilhada;
import br.com.dantesrpg.model.habilidades.classe.InvestidaTriunfante;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Ladino extends Classe {

	private final String nome = "Ladino";
	private final String descricao = "Um especialista em furtividade e golpes precisos.";
	private final Map<Atributo, Integer> modificadores;
	private final List<Habilidade> habilidadesDaClasse;

	public Ladino() {
		this.modificadores = new HashMap<>();
		// Defina os modificadores (ex: +2 DES, +1 SAG)
		modificadores.put(Atributo.DESTREZA, 2);
		modificadores.put(Atributo.SAGACIDADE, 1);

		this.habilidadesDaClasse = new ArrayList<>();
		this.habilidadesDaClasse.add(new PassoEscuro());
		this.habilidadesDaClasse.add(new DestruidorDeGuardioes());
		this.habilidadesDaClasse.add(new InvestidaTriunfante());
		this.habilidadesDaClasse.add(new SussurroSombrio());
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
		return "Ladino V2";
	}

	@Override
	public String getDescricaoV2() {
		return "Passo ao Outro Lado (Stealth V2: invisível até o turno, ignora golpes comuns e reduz pesados/críticos de habilidade a 10%); "
				+ "Evisceração Triunfante (4 ticks de 75%, ou 6 em Stealth); "
				+ "Sussurro Sombrio e Destruidor de Campeões tornam-se passivos (+50% pós-crítico contra campeões); "
				+ "Dor Compartilhada e Retaliação (acumula dano + 10% de retorno por 300 TU e libera golpe com esfera 2x2 de 25%).";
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
				habilidadesDesbloqueadas.add(adaptarHabilidade(hab, nivelAtual));
			}
		}
		if (v2Ativa) {
			habilidadesDesbloqueadas.add(new DorCompartilhada());
			habilidadesDesbloqueadas.add(new Retaliacao());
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
			if (habilidade == null || habilidade instanceof DorCompartilhada || habilidade instanceof Retaliacao) {
				continue;
			}
			resolvidas.add(adaptarHabilidade(habilidade, personagem));
		}
		if (v2Ativa) {
			resolvidas.add(new DorCompartilhada());
			resolvidas.add(new Retaliacao());
		}
		return resolvidas;
	}

	@Override
	public Habilidade adaptarHabilidade(Habilidade habilidade, int nivel) {
		boolean evoluida = nivel >= getNivelDesbloqueioV2();
		if (habilidade instanceof PassoEscuro) return new PassoEscuro(evoluida);
		if (habilidade instanceof DestruidorDeGuardioes) return new DestruidorDeGuardioes(evoluida);
		if (habilidade instanceof InvestidaTriunfante) return new InvestidaTriunfante(evoluida);
		if (habilidade instanceof SussurroSombrio) return new SussurroSombrio(evoluida);
		return habilidade;
	}
}