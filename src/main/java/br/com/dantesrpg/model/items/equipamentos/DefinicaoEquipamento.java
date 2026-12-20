package br.com.dantesrpg.model.items.equipamentos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Projeção comum dos dados de equipamento. Campos agrupados têm precedência sobre os legados. */
public final class DefinicaoEquipamento {
    private static final List<String> TAGS = List.of("tipo", "andar", "tipoMoeda", "shiny");
    private static final List<String> ATRIBUTOS = List.of("valorMoedas", "danoBase", "ticksDeDano",
            "atributoMultiplicador", "custoTU", "alcance", "wielding", "municaoMaxima", "maxSlots",
            "penetracaoArmadura", "armaduraBase", "armaduraBonus", "modificadoresDeAtributo", "modificadoresStatus");

    private DefinicaoEquipamento() {}

    public static Map<String, Object> normalizar(Map<String, Object> dados) {
        var plano = new LinkedHashMap<>(dados);
        projetar(dados, plano, "tags", TAGS);
        projetar(dados, plano, "atributos", ATRIBUTOS);
        if (dados.containsKey("habilidades")) {
            var habilidades = lista(dados.get("habilidades"), "habilidades");
            for (int i = 0; i < habilidades.size(); i++) {
                if (!(habilidades.get(i) instanceof String id) || id.isBlank())
                    throw new IllegalArgumentException("habilidades[" + i + "]: esperado ID não vazio");
            }
            plano.remove("habilidadeConcedida");
            plano.put("habilidadesConcedidas", habilidades);
        }
        if (dados.containsKey("efeitos")) {
            List<?> efeitos = lista(dados.get("efeitos"), "efeitos");
            for (int i = 0; i < efeitos.size(); i++) {
                String campo = "efeitos[" + i + "]";
                var efeito = objeto(efeitos.get(i), campo);
                if (!(efeito.get("efeito") instanceof String nome) || nome.isBlank())
                    throw new IllegalArgumentException(campo + ".efeito: esperado nome não vazio");
                if (!(efeito.get("chance") instanceof Number chance) || !Double.isFinite(chance.doubleValue())
                        || chance.doubleValue() < 0 || chance.doubleValue() > 1)
                    throw new IllegalArgumentException(campo + ".chance: esperado número entre zero e um");
            }
            if ("Armadura".equals(dados.get("classeItem"))) {
                plano.keySet().removeAll(List.of("efeitoAoTomarDano", "chanceEfeitoAoTomarDano", "alvoEfeitoAoTomarDano"));
                if (efeitos.size() > 1) throw new IllegalArgumentException("efeitos: armadura admite uma reação");
                if (!efeitos.isEmpty()) {
                    var efeito = objeto(efeitos.getFirst(), "efeitos[0]");
                    plano.put("efeitoAoTomarDano", efeito.get("efeito"));
                    plano.put("chanceEfeitoAoTomarDano", efeito.get("chance"));
                    plano.put("alvoEfeitoAoTomarDano", efeito.getOrDefault("alvo", "ATACANTE"));
                }
            } else if ("Amuleto".equals(dados.get("classeItem"))) {
                if (!efeitos.isEmpty()) throw new IllegalArgumentException("efeitos: amuleto não tem reação de combate");
            } else {
                plano.remove("efeitoAoAcertar");
                plano.remove("chanceEfeito");
                plano.put("efeitosAoAcertar", efeitos);
            }
        }
        if (dados.containsKey("ataque")) {
            var ataque = objeto(dados.get("ataque"), "ataque");
            if (ataque.containsKey("especial")) {
                projetarAtaqueEspecial(plano, objeto(ataque.get("especial"), "ataque.especial"));
            }
            if (ataque.containsKey("principal")) {
                var principal = objeto(ataque.get("principal"), "ataque.principal");
                if (principal.containsKey("areas")) {
                    var areas = lista(principal.get("areas"), "ataque.principal.areas");
                    if (areas.isEmpty()) throw new IllegalArgumentException("ataque.principal.areas: lista vazia");
                    var area = objeto(areas.getFirst(), "ataque.principal.areas[0]");
                    plano.put("tipoAlvo", area.get("tipoAlvo"));
                    String tamanho = "CONE".equals(area.get("tipoAlvo")) ? "anguloGraus" : "tamanhoArea";
                    plano.put("tamanhoArea", area.getOrDefault(tamanho, 0));
                }
            }
        }
        return plano;
    }

    // O especial ainda usa o mesmo fluxo de ataque alternativo das armas planas.
    private static void projetarAtaqueEspecial(Map<String, Object> plano, Map<String, Object> especial) {
        var area = objeto(especial.get("area"), "ataque.especial.area");
        Object tipo = area.get("tipoAlvo");
        plano.put("HasSpecialAttack", true);
        plano.put("SpecialAttackName", especial.get("nome"));
        plano.put("SpecialAttackDMG", especial.get("multiplicador"));
        plano.put("SpecialAttackCD", especial.get("multiplicadorTU"));
        plano.put("SpecialAttackType", tipo);
        plano.put("SpecialAttackSize", area.get("CONE".equals(tipo) ? "anguloGraus" : "tamanhoArea"));
        plano.put("SpecialAttackRange", area.getOrDefault("alcance", 1));
        plano.remove("SpecialAttackEffect");
        plano.remove("SpecialAttackEffectChance");
        if (especial.containsKey("efeito")) {
            var efeito = objeto(especial.get("efeito"), "ataque.especial.efeito");
            plano.put("SpecialAttackEffect", efeito.get("efeito"));
            plano.put("SpecialAttackEffectChance", efeito.getOrDefault("chance", 1));
        }
    }

    private static void projetar(Map<String, Object> dados, Map<String, Object> plano,
                                 String grupo, List<String> campos) {
        if (!dados.containsKey(grupo)) return;
        var valores = objeto(dados.get(grupo), grupo);
        for (String campo : campos) {
            if (valores.containsKey(campo)) plano.put(campo, valores.get(campo));
        }
    }

    /** Aplica apenas os campos fornecidos pelo formulário. Preserva extensões, variantes e tags adicionais. */
    public static Map<String, Object> editar(Map<String, Object> anterior, Map<String, Object> campos) {
        var saida = new LinkedHashMap<String, Object>();
        if (anterior != null) {
            saida.putAll(anterior);
            // Em entradas mistas, os grupos continuam prevalecendo sobre chaves planas obsoletas.
            projetar(anterior, saida, "tags", TAGS);
            projetar(anterior, saida, "atributos", ATRIBUTOS);
        }
        saida.putAll(campos);
        agrupar(saida, "tags", TAGS);
        agrupar(saida, "atributos", ATRIBUTOS);
        if (campos.containsKey("habilidadesConcedidas")) {
            saida.remove("habilidadeConcedida");
            saida.put("habilidades", saida.remove("habilidadesConcedidas"));
        }
        if (campos.containsKey("efeitoAoAcertar") || campos.containsKey("efeitoAoTomarDano")) {
            boolean defesa = campos.containsKey("efeitoAoTomarDano");
            var efeitos = new java.util.ArrayList<Object>(lista(saida.getOrDefault("efeitos",
                    saida.getOrDefault("efeitosAoAcertar", List.of())), "efeitos"));
            var efeito = efeitos.isEmpty() ? new LinkedHashMap<String, Object>()
                    : new LinkedHashMap<>(objeto(efeitos.removeFirst(), "efeitos[0]"));
            efeito.put("efeito", saida.remove(defesa ? "efeitoAoTomarDano" : "efeitoAoAcertar"));
            efeito.put("chance", saida.remove(defesa ? "chanceEfeitoAoTomarDano" : "chanceEfeito"));
            if (defesa) efeito.put("alvo", saida.remove("alvoEfeitoAoTomarDano"));
            efeitos.addFirst(efeito);
            saida.remove("efeitosAoAcertar");
            saida.put("efeitos", efeitos);
        }
        if (campos.containsKey("tipoAlvo")) {
            var ataque = new LinkedHashMap<>(objeto(saida.getOrDefault("ataque", Map.of()), "ataque"));
            var principal = new LinkedHashMap<>(objeto(ataque.getOrDefault("principal", Map.of("legado", true)),
                    "ataque.principal"));
            var areas = new java.util.ArrayList<Object>(lista(principal.getOrDefault("areas", List.of()), "areas"));
            var area = areas.isEmpty() ? new LinkedHashMap<String, Object>()
                    : new LinkedHashMap<>(objeto(areas.removeFirst(), "areas[0]"));
            Object tipo = saida.remove("tipoAlvo");
            area.put("tipoAlvo", tipo);
            area.remove("anguloGraus");
            area.remove("tamanhoArea");
            if (!"CONE".equals(tipo)) area.remove("angulosDesvio");
            area.put("CONE".equals(tipo) ? "anguloGraus" : "tamanhoArea", saida.remove("tamanhoArea"));
            areas.addFirst(area);
            principal.put("areas", areas);
            ataque.put("principal", principal);
            saida.put("ataque", ataque);
        }
        return saida;
    }

    private static void agrupar(Map<String, Object> saida, String grupo, List<String> campos) {
        var valores = new LinkedHashMap<>(objeto(saida.getOrDefault(grupo, Map.of()), grupo));
        for (String campo : campos) {
            if (saida.containsKey(campo)) valores.put(campo, saida.remove(campo));
        }
        if (!valores.isEmpty()) saida.put(grupo, valores);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objeto(Object valor, String caminho) {
        if (valor instanceof Map<?, ?>) return (Map<String, Object>) valor;
        throw new IllegalArgumentException(caminho + ": esperado objeto");
    }

    private static List<?> lista(Object valor, String caminho) {
        if (valor instanceof List<?> itens) return itens;
        throw new IllegalArgumentException(caminho + ": esperada lista");
    }
}
