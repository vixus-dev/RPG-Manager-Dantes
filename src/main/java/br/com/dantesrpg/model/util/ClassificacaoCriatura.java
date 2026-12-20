package br.com.dantesrpg.model.util;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Apenas marcadores permanentes. Efeitos, peso e facção dependem do contexto do golpe. */
public final class ClassificacaoCriatura {
	private ClassificacaoCriatura() {}

	public static boolean ehChefeOuCampeao(Predicate<String> possuiTag) {
		return possuiTag.test("CHEFE") || possuiTag.test("CAMPEAO") || possuiTag.test("BOSS");
	}

	public static boolean ehChefeOuCampeao(Map<String, Object> dados) {
		return dados.get("tags") instanceof List<?> tags && ehChefeOuCampeao(tags::contains);
	}
}
