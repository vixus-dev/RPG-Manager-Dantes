package br.com.dantesrpg.model.items.equipamentos;

import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.combat.ModoAtaqueArma;
import br.com.dantesrpg.model.combat.effects.EffectFactory;
import br.com.dantesrpg.model.enums.TipoAlvo;
import java.util.*;

/** Leitura estrita apenas do bloco ataque. As armas planas usam os adaptadores legados. */
final class LeitorAtaquesArma {
    private LeitorAtaquesArma() {}

    static List<ModoAtaqueArma> ler(Arma arma, Object valor) {
        Campo ataque = new Campo("armas.json [" + arma.getChaveCatalogo() + "].ataque", valor);
        List<ModoAtaqueArma> modos = new ArrayList<>();
        Set<String> ids = new HashSet<>(Set.of("principal", "alternativo"));
        modos.add(modo(arma, "principal", ataque.campo("principal")));
        for (Campo alt : ataque.listaOpcional("alternativos")) {
            String id = alt.campo("id").texto();
            if (!ids.add(id)) throw alt.campo("id").erro("ID duplicado ou reservado: " + id);
            modos.add(modo(arma, id, alt));
        }
        return List.copyOf(modos);
    }

    private static ModoAtaqueArma modo(Arma arma, String id, Campo modo) {
        boolean principal = "principal".equals(id);
        if (principal && modo.tem("id") && !id.equals(modo.campo("id").texto()))
            throw modo.campo("id").erro("o ID do ataque principal deve ser principal");
        if (modo.booleano("legado", false)) {
            if (!principal || modo.campo("areas").lista().size() != 1)
                throw modo.erro("o modo legado exige uma única área no ataque principal");
            return ModoAtaqueArma.legado(arma, false);
        }
        if (modo.tem("sobreposicao") && !"MAIOR_MULTIPLICADOR".equals(modo.campo("sobreposicao").texto()))
            throw modo.campo("sobreposicao").erro("esperado MAIOR_MULTIPLICADOR");
        List<AreaAtaque> areas = new ArrayList<>();
        for (Campo forma : modo.campo("areas").lista()) areas.add(area(arma, forma));
        if (areas.isEmpty()) throw modo.campo("areas").erro("esperada ao menos uma área");
        if (areas.size() > 1 && areas.stream().anyMatch(a -> !a.tipoAlvo().isFormatoAreaComEpicentro()))
            throw modo.campo("areas").erro("a composição exige áreas com epicentro");
        Map<String, Double> efeitos = new LinkedHashMap<>();
        for (Campo efeito : modo.listaOpcional("efeitos")) {
            String nome = efeito.campo("efeito").texto();
            if (!EffectFactory.getNomesPresets().contains(nome) && !Set.of("Ruptura", "Charm", "Maldição",
                    "Maldicao", "Congelando", "Ljósstígur", "Ljosstigur").contains(nome))
                throw efeito.campo("efeito").erro("efeito desconhecido: " + nome);
            double chance = efeito.campo("chance").numero();
            if (chance < 0 || chance > 1) throw efeito.campo("chance").erro("probabilidade fora de 0 a 1");
            if (efeitos.putIfAbsent(nome, chance) != null) throw efeito.campo("efeito").erro("efeito duplicado: " + nome);
        }
        String nome = principal && !modo.tem("nome") ? "Ataque Básico" : modo.campo("nome").texto();
        return new ModoAtaqueArma(id, nome, modo.tem("descricao") ? modo.campo("descricao").texto() : "",
                modo.inteiro("custoTU", arma.getCustoTU(), 1), modo.inteiro("custoMana", 0, 0),
                areas, modo.multiplicador(), modo.inteiro("numeroAlvos", 1, 1),
                modo.booleano("permiteRepetirAlvo", true), false, modo.booleano("herdarEfeitos", true), efeitos);
    }

    private static AreaAtaque area(Arma arma, Campo area) {
        String nomeTipo = area.campo("tipoAlvo").texto();
        TipoAlvo tipo;
        try {
            tipo = TipoAlvo.valueOf(nomeTipo);
        } catch (IllegalArgumentException e) {
            throw area.campo("tipoAlvo").erro("tipo inválido: " + nomeTipo);
        }
        if (tipo != TipoAlvo.INDIVIDUAL && tipo != TipoAlvo.MULTIPLOS && !tipo.isFormatoAreaComEpicentro())
            throw area.campo("tipoAlvo").erro("formato não suportado: " + tipo);
        boolean cone = tipo == TipoAlvo.CONE;
        if (!cone && (area.tem("anguloGraus") || area.tem("angulosDesvio")))
            throw area.erro("anguloGraus e angulosDesvio são exclusivos do CONE");
        int angulo = cone ? area.campo("anguloGraus").inteiro(1, 360) : 0;
        int alcance = area.inteiro("alcance", arma.getAlcance(), 1);
        int tamanho = switch (tipo) {
            case AREA_CIRCULAR, AREA_QUADRADA -> area.campo("tamanhoArea").inteiro(1, Integer.MAX_VALUE);
            default -> area.inteiro("tamanhoArea", cone ? angulo : 0, 0);
        };
        List<Integer> desvios = area.tem("angulosDesvio") ? area.campo("angulosDesvio").lista().stream()
                .map(c -> c.inteiro(-360, 360)).toList() : List.of(0);
        if (desvios.isEmpty()) throw area.campo("angulosDesvio").erro("lista vazia");
        return new AreaAtaque(tipo, tamanho, alcance, angulo, desvios, area.multiplicador(),
                area.inteiro("limiteAlvos", 0, 0));
    }

    private record Campo(String caminho, Object valor) {
        IllegalArgumentException erro(String motivo) {
            return new IllegalArgumentException(caminho + ": " + motivo);
        }

        Map<?, ?> objeto() {
            if (valor instanceof Map<?, ?> mapa) return mapa;
            throw erro("esperado objeto");
        }

        boolean tem(String nome) { return objeto().containsKey(nome); }
        Campo campo(String nome) { return new Campo(caminho + "." + nome, objeto().get(nome)); }

        List<Campo> lista() {
            if (!(valor instanceof List<?> valores)) throw erro("esperada lista");
            List<Campo> itens = new ArrayList<>();
            for (Object item : valores) itens.add(new Campo(caminho + "[" + itens.size() + "]", item));
            return itens;
        }

        List<Campo> listaOpcional(String nome) { return tem(nome) ? campo(nome).lista() : List.of(); }

        String texto() {
            if (valor instanceof String s && !s.isBlank() && s.strip().equals(s)) return s;
            throw erro("esperado texto não vazio sem espaços externos");
        }

        double numero() {
            if (valor instanceof Number n && Double.isFinite(n.doubleValue())) return n.doubleValue();
            throw erro("esperado número finito");
        }

        double multiplicador() {
            if (!tem("multiplicador")) return 1;
            double n = campo("multiplicador").numero();
            if (n <= 0) throw campo("multiplicador").erro("esperado valor positivo");
            return n;
        }

        int inteiro(int min, int max) {
            double n = numero();
            if (n != Math.rint(n) || n < min || n > max) throw erro("esperado inteiro entre " + min + " e " + max);
            return (int) n;
        }

        int inteiro(String nome, int padrao, int minimo) {
            return tem(nome) ? campo(nome).inteiro(minimo, Integer.MAX_VALUE) : padrao;
        }

        boolean booleano(String nome, boolean padrao) {
            if (!tem(nome)) return padrao;
            if (campo(nome).valor instanceof Boolean b) return b;
            throw campo(nome).erro("esperado booleano");
        }
    }
}
