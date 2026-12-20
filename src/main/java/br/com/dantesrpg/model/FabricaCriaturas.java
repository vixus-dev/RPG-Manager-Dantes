package br.com.dantesrpg.model;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import br.com.dantesrpg.model.items.equipamentos.Arma;

import br.com.dantesrpg.model.enums.Atributo;

/** Cria a unidade sem inseri-la no combate nem disparar hooks antes de equipá-la. */
public final class FabricaCriaturas {
	private FabricaCriaturas() {}

	public static Personagem criar(String nome, Raça raca, Classe classe, Map<Atributo, Integer> atributos,
			double vida, int iniciativa, String faccao, int x, int y) {
		Personagem criatura = new Personagem(nome, raca, classe, 1, atributos, vida, iniciativa);
		criatura.setFaccao(faccao);
		criatura.setPosX(x);
		criatura.setPosY(y);
		return criatura;
	}

	public static void aplicarIdentidade(Personagem criatura, String id, Map<String, Object> dados,
			Function<String, Arma> buscarArma) {
		Arma ataque = null;
		if (dados.containsKey("ataqueNatural")) {
			if (!(dados.get("ataqueNatural") instanceof String chave) || (ataque = buscarArma.apply(chave)) == null)
				throw new IllegalArgumentException(id + ".ataqueNatural inválido: " + dados.get("ataqueNatural"));
		}
		criatura.setAtaqueNatural(ataque);
		criatura.setBestiarioId(id);
		criatura.setTagsCriatura(lista(id, dados, "tags"));
		criatura.setHabilidadesNaturais(lista(id, dados, "habilidadesNaturais"));
	}

	private static List<String> lista(String id, Map<String, Object> dados, String campo) {
		if (!(dados.getOrDefault(campo, List.of()) instanceof List<?> valores)
				|| valores.stream().anyMatch(v -> !(v instanceof String s) || s.isBlank())) {
			throw new IllegalArgumentException(id + "." + campo + " deve conter uma lista de IDs");
		}
		return valores.stream().map(String.class::cast).toList();
	}
}
