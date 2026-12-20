package br.com.dantesrpg.model.items.equipamentos;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.regex.Pattern;

/** Seleção por ID compartilhada por lojas e recompensas. Nenhum sorteio altera os catálogos. */
public final class DistribuicaoEquipamentos {
    public enum Canal { LOJA, LOOT }

    private static final Pattern NUMERICO = Pattern.compile("[0-9]+(?:[.][0-9]+)?");
    private record Andar(String id, BigDecimal numero) {
        static Andar ler(Object valor, String campo) {
            String id = texto(valor, campo);
            return new Andar(id, NUMERICO.matcher(id).matches() ? new BigDecimal(id) : null);
        }

        boolean inclui(Andar outro) {
            // NULO e rotas especiais (A1, E0, P1...) não pertencem à sequência numérica.
            return numero != null && outro.numero != null
                    ? numero.compareTo(outro.numero) >= 0 : id.equals(outro.id);
        }
    }

    private record Entrada(String classe, String categoria, String raridade, Map<String, ?> tags,
                           List<Andar> andares, boolean loja, boolean loot) {
        boolean permite(Canal canal) {
            return switch (canal) {
                case LOJA -> loja;
                case LOOT -> loot;
            };
        }
    }

    private final Map<String, Entrada> porId = new LinkedHashMap<>();

    public DistribuicaoEquipamentos(Map<String, ? extends Map<String, ?>> armas,
                                   Map<String, ? extends Map<String, ?>> itens,
                                   Map<String, ? extends Map<String, ?>> unicas,
                                   Function<String, Arma> fabricaJava) {
        armas.forEach((id, dados) -> indexar(id, "Arma", dados));
        itens.forEach((id, dados) -> {
            if ("Amuleto".equals(dados.get("classeItem")) || "Armadura".equals(dados.get("classeItem"))) {
                indexar(id, (String) dados.get("classeItem"), dados);
            }
        });
        unicas.forEach((id, dados) -> {
            Arma arma = fabricaJava.apply(id);
            String origem = "disponibilidadeArmasJava.json [" + id + "]";
            if (arma == null) throw new IllegalArgumentException(origem + ": arma Java desconhecida");
            if (!objeto(dados.get("disponibilidade"), origem + ".disponibilidade").containsKey("andares"))
                throw new IllegalArgumentException(origem + ".disponibilidade.andares obrigatório");
            var atributos = new LinkedHashMap<String, Object>(dados);
            atributos.put("nome", arma.getNome());
            atributos.put("categoria", arma.getCategoria());
            atributos.put("raridade", arma.getRaridade().name());
            atributos.put("tipoMoeda", arma.getTipoMoeda());
            atributos.put("shiny", arma.isShiny());
            indexar(id, "Arma", atributos);
        });
    }

    private void indexar(String id, String classe, Map<String, ?> dados) {
        String origem = "[" + texto(id, "ID") + "]";
        String categoria = Objects.toString(dados.get("categoria"), "");
        boolean npc = "NPC".equalsIgnoreCase(categoria) || id.endsWith("[inimigo]")
                || Objects.toString(dados.get("nome"), "").endsWith("[inimigo]");
        var tags = new LinkedHashMap<String, Object>(opcional(dados, "tags", origem));
        for (String chave : List.of("tipo", "andar", "tipoMoeda", "shiny")) {
            if (dados.containsKey(chave)) tags.putIfAbsent(chave, dados.get(chave));
        }
        Map<String, ?> regras = opcional(dados, "disponibilidade", origem);
        String campo = origem + ".disponibilidade";
        var andares = new ArrayList<Andar>();
        if (regras.containsKey("andares")) {
            for (Object valor : lista(regras, "andares", campo)) {
                andares.add(Andar.ler(valor, campo + ".andares[" + andares.size() + "]"));
            }
        } else if (tags.get("andar") != null) {
            andares.add(Andar.ler(tags.get("andar"), origem + ".andar"));
        }
        var entrada = new Entrada(classe, categoria, Objects.toString(dados.get("raridade"), ""),
                tags, andares, !npc && permitido(regras, "loja", campo), !npc && permitido(regras, "loot", campo));
        if (porId.putIfAbsent(id, entrada) != null)
            throw new IllegalArgumentException(origem + ": ID duplicado entre equipamentos");
    }

    public List<String> candidatos(Canal canal, Map<String, ?> filtros) {
        Andar atual = Andar.ler(filtros.get("andar"), "andar");
        String classe = filtro(filtros, "classeItem");
        String categoria = filtro(filtros, "categoria");
        String raridade = filtro(filtros, "raridade");
        Map<String, ?> tags = opcional(filtros, "tags", "seleção");
        List<String> resultado = new ArrayList<>();
        porId.forEach((id, entrada) -> {
            if (entrada.permite(canal) && (classe == null || classe.equalsIgnoreCase(entrada.classe))
                    && (categoria == null || categoria.equalsIgnoreCase(entrada.categoria))
                    && (raridade == null || raridade.equalsIgnoreCase(entrada.raridade))
                    && entrada.tags.entrySet().containsAll(tags.entrySet())
                    && entrada.andares.stream().anyMatch(atual::inclui)) {
                resultado.add(id);
            }
        });
        return List.copyOf(resultado);
    }

    /** Amostragem sem reposição. No loot, só concorrem IDs com peso positivo explícito. */
    public List<String> selecionar(Canal canal, Map<String, ?> selecao, Collection<String> excluir,
                                  RandomGenerator sorteio) {
        int quantidade = quantidade(selecao, "seleção");
        var ignorar = new HashSet<>(excluir);
        var disponiveis = new ArrayList<>(candidatos(canal, selecao));
        disponiveis.removeIf(ignorar::contains);
        Map<String, Double> pesos = new LinkedHashMap<>();
        if (canal == Canal.LOOT || selecao.containsKey("pesos")) {
            var configurados = objeto(selecao.get("pesos"), "seleção.pesos");
            configurados.forEach((id, valor) -> {
                String campo = "seleção.pesos[" + id + "]";
                if (!porId.containsKey(id)) throw new IllegalArgumentException(campo + ": equipamento desconhecido");
                if (!(valor instanceof Number n) || !Double.isFinite(n.doubleValue()) || n.doubleValue() <= 0)
                    throw new IllegalArgumentException(campo + ": esperado peso positivo");
                pesos.put(id, n.doubleValue());
            });
            disponiveis.retainAll(pesos.keySet());
        }
        var resultado = new ArrayList<String>();
        while (resultado.size() < quantidade && !disponiveis.isEmpty()) {
            int indice = pesos.isEmpty() ? sorteio.nextInt(disponiveis.size())
                    : sortearIndice(disponiveis, pesos, sorteio);
            resultado.add(disponiveis.remove(indice));
        }
        return List.copyOf(resultado);
    }

    private static int sortearIndice(List<String> ids, Map<String, Double> pesos, RandomGenerator sorteio) {
        double total = ids.stream().mapToDouble(pesos::get).sum();
        if (!Double.isFinite(total)) throw new IllegalArgumentException("seleção.pesos: soma fora do limite");
        double restante = sorteio.nextDouble(total);
        for (int i = 0; i < ids.size(); i++) {
            restante -= pesos.get(ids.get(i));
            if (restante < 0) return i;
        }
        return ids.size() - 1; // arredondamento na soma de frações
    }

    /** Os fixos independem do andar, mas respeitam o canal. Cada sorteado concede uma unidade. */
    public Map<String, Integer> sortearLoot(Map<String, ?> recompensa, RandomGenerator sorteio) {
        var resultado = new LinkedHashMap<String, Integer>();
        int i = 0;
        for (Object item : lista(recompensa, "itensFixos", "loot")) {
            String campo = "itensFixos[" + i++ + "]";
            var fixo = objeto(item, campo);
            String id = texto(fixo.get("id"), campo + ".id");
            var entrada = porId.get(id);
            if (entrada == null || !entrada.permite(Canal.LOOT))
                throw new IllegalArgumentException(campo + ".id indisponível para loot: " + id);
            if (resultado.putIfAbsent(id, quantidade(fixo, campo)) != null)
                throw new IllegalArgumentException(campo + ".id duplicado: " + id);
        }
        i = 0;
        for (Object valor : lista(recompensa, "selecoesPorAndar", "loot")) {
            String campo = "selecoesPorAndar[" + i++ + "]";
            var selecao = objeto(valor, campo);
            try {
                for (String id : selecionar(Canal.LOOT, selecao, resultado.keySet(), sorteio)) resultado.put(id, 1);
            } catch (IllegalArgumentException erro) {
                throw new IllegalArgumentException(campo + "." + erro.getMessage(), erro);
            }
        }
        return Collections.unmodifiableMap(resultado);
    }

    private static boolean permitido(Map<String, ?> regras, String chave, String campo) {
        if (!regras.containsKey(chave)) return true;
        if (regras.get(chave) instanceof Boolean permitido) return permitido;
        throw new IllegalArgumentException(campo + "." + chave + ": esperado booleano");
    }

    private static int quantidade(Map<String, ?> dados, String campo) {
        if (dados.get("quantidade") instanceof Number n && n.intValue() > 0 && n.doubleValue() == n.intValue())
            return n.intValue();
        throw new IllegalArgumentException(campo + ".quantidade: esperado inteiro positivo");
    }

    private static String filtro(Map<String, ?> dados, String chave) {
        return dados.containsKey(chave) ? texto(dados.get(chave), chave) : null;
    }

    private static String texto(Object valor, String campo) {
        if (valor instanceof String s && !s.isBlank()) return s;
        throw new IllegalArgumentException(campo + ": esperado texto não vazio");
    }

    private static List<?> lista(Map<String, ?> dados, String chave, String campo) {
        if (!dados.containsKey(chave)) return List.of();
        if (dados.get(chave) instanceof List<?> lista) return lista;
        throw new IllegalArgumentException(campo + "." + chave + ": esperada lista");
    }

    private static Map<String, ?> opcional(Map<String, ?> dados, String chave, String campo) {
        return dados.containsKey(chave) ? objeto(dados.get(chave), campo + "." + chave) : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, ?> objeto(Object valor, String campo) {
        if (valor instanceof Map<?, ?> mapa && mapa.keySet().stream().allMatch(String.class::isInstance))
            return (Map<String, ?>) mapa;
        throw new IllegalArgumentException(campo + ": esperado objeto");
    }
}
