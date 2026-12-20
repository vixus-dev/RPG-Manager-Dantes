package br.com.dantesrpg.model.habilidades;

import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.enums.TipoEfeito;
import br.com.dantesrpg.model.habilidades.HabilidadeConfiguravel.EfeitoConfigurado;
import br.com.dantesrpg.model.habilidades.HabilidadeConfiguravel.Gatilho;
import br.com.dantesrpg.model.resources.FileLoader;
import br.com.dantesrpg.model.resources.JsonCatalogo;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class CatalogoHabilidades {
    private static final String ARQUIVO = "/data/habilidades.json";
    private static final Set<String> MODIFICADORES = Set.of(
            "REDUCAO_DANO_MODIFICADOR", "BONUS_ARMADURA_PERCENTUAL", "DANO_BONUS_PERCENTUAL");
    // Esses nomes selecionam fluxos especiais e até casts em CombatManager e DamageCalculator.
    private static final Set<String> NOMES_RESERVADOS = Set.of(
            "Fulgor Negro", "Soco Sério", "Caçada", "Arqui-magia", "Trocado", "Ataque Basico", "Ataque Básico");

    private CatalogoHabilidades() {}

    static Map<String, Supplier<Habilidade>> carregar(Set<String> idsJava) {
        var fluxo = FileLoader.carregarArquivo(ARQUIVO);
        if (fluxo == null) throw new IllegalStateException("Catálogo obrigatório ausente: " + ARQUIVO);
        try (var leitor = new InputStreamReader(fluxo, StandardCharsets.UTF_8)) {
            return ler(ARQUIVO, leitor, idsJava);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao fechar " + ARQUIVO, e);
        }
    }

    /** Valida todo o catálogo antes de disponibilizar qualquer construtor à fábrica. */
    public static Map<String, Supplier<Habilidade>> ler(String arquivo, Reader leitor, Set<String> idsJava) {
        JsonObject entradas = JsonCatalogo.ler(arquivo, leitor);
        Map<String, JsonObject> resolvidas = new LinkedHashMap<>();
        for (String id : entradas.keySet()) {
            String origem = arquivo + " [" + id + "]";
            if (id.isBlank()) throw new IllegalArgumentException(origem + ": ID vazio");
            // O backup de magias de Yaweh usa vírgula como separador e remove espaços externos.
            if (!id.equals(id.strip()) || id.contains(","))
                throw new IllegalArgumentException(origem + ": ID com vírgula ou espaços externos");
            if (idsJava.contains(id)) throw new IllegalArgumentException(origem + ": ID já registrado em Java");
            resolver(arquivo, entradas, id, resolvidas, new HashSet<>());
        }
        // A ordem de resolução valida cada base antes das variantes que herdaram seus dados.
        Map<String, Supplier<Habilidade>> resultado = new HashMap<>();
        resolvidas.forEach((id, entrada) -> resultado.put(id,
                definir(id, new Campo(arquivo + " [" + id + "]", entrada))));
        return Map.copyOf(resultado);
    }

    // A variante substitui cada campo declarado por inteiro, inclusive área e listas.
    private static JsonObject resolver(String arquivo, JsonObject entradas, String id,
                                       Map<String, JsonObject> resolvidas, Set<String> visitando) {
        if (resolvidas.containsKey(id)) return resolvidas.get(id);
        Campo entrada = new Campo(arquivo + " [" + id + "]", entradas.get(id));
        JsonObject dados = entrada.objeto();
        if (dados.has("base")) {
            Campo base = entrada.campo("base");
            String pai = base.texto();
            if (!entradas.has(pai)) throw base.erro("referência inexistente: " + pai);
            if (!visitando.add(id)) throw base.erro("ciclo na herança de " + pai);
            JsonObject herdados = resolver(arquivo, entradas, pai, resolvidas, visitando);
            JsonObject uniao = new JsonObject();
            herdados.entrySet().forEach(e -> uniao.add(e.getKey(), e.getValue()));
            uniao.remove("nome"); // a variante tem sua própria identidade
            dados.entrySet().forEach(e -> uniao.add(e.getKey(), e.getValue()));
            dados = uniao;
        }
        resolvidas.put(id, dados);
        return dados;
    }

    private static HabilidadeConfiguravel.Definicao definir(String id, Campo dados) {
        String nome = dados.objeto().has("nome") ? dados.campo("nome").texto() : id;
        if (NOMES_RESERVADOS.contains(nome)) throw dados.erro("nome reservado a habilidade Java: " + nome);
        return new HabilidadeConfiguravel.Definicao(id, nome,
                dados.campo("descricao").texto(), dados.campo("custoMana").inteiro(0, Integer.MAX_VALUE),
                dados.campo("custoTU").positivo(), dados.campo("nivelNecessario").positivo(),
                dados.campo("multiplicadorDeDano").multiplicador(), dados.campo("ticksDeDano").positivo(),
                dados.campo("afetaAliados").booleano(), area(dados.campo("area")),
                dados.objeto().has("mensagem") ? dados.campo("mensagem").texto() : null,
                dados.objeto().has("efeitos") ? dados.campo("efeitos").elementos().stream()
                        .map(CatalogoHabilidades::efeito).toList() : List.of());
    }

    private static EfeitoConfigurado efeito(Campo dados) {
        Gatilho gatilho = dados.campo("gatilho").enumeracao(Gatilho.class);
        TipoEfeito tipo = dados.campo("tipo").enumeracao(TipoEfeito.class);
        if (tipo == TipoEfeito.DOT) throw dados.campo("tipo").erro("DoTs permanecem em Java");
        if (dados.objeto().has("chance")) throw dados.campo("chance").erro("efeitos apenas determinísticos");
        Campo mods = dados.campo("modificadores");
        Map<String, Double> valores = new HashMap<>();
        for (String chave : mods.objeto().keySet()) {
            Campo mod = mods.campo(chave);
            if (!MODIFICADORES.contains(chave)) throw mod.erro("modificador não suportado");
            valores.put(chave, mod.numero());
        }
        if (valores.isEmpty()) throw mods.erro("esperado ao menos um modificador");
        return new EfeitoConfigurado(gatilho, dados.campo("nome").texto(), tipo,
                dados.campo("duracaoTU").positivo(), Map.copyOf(valores));
    }

    private static AreaAtaque area(Campo area) {
        Campo formato = area.campo("tipoAlvo");
        TipoAlvo tipo = formato.enumeracao(TipoAlvo.class);
        if (!tipo.isFormatoAreaComEpicentro()) throw formato.erro("formato de área não suportado: " + tipo);
        if (tipo != TipoAlvo.CONE && area.objeto().has("anguloGraus"))
            throw area.campo("anguloGraus").erro("apenas para CONE");
        int angulo = tipo == TipoAlvo.CONE ? area.campo("anguloGraus").inteiro(1, 360) : 30;
        List<Integer> desvios = List.of(0);
        if (area.objeto().has("angulosDesvio")) {
            Campo lista = area.campo("angulosDesvio");
            if (tipo != TipoAlvo.CONE) throw lista.erro("apenas para CONE");
            desvios = lista.elementos().stream().map(d -> d.inteiro(-360, 360)).toList();
            if (desvios.isEmpty()) throw lista.erro("lista vazia");
        }
        return new AreaAtaque(tipo, area.campo("tamanhoArea").positivo(), area.campo("alcance").positivo(),
                angulo, desvios);
    }

    /** Acesso tipado sem coerções de strings, booleanos ou frações pelo Gson. */
    private record Campo(String caminho, JsonElement valor) {
        IllegalArgumentException erro(String motivo) {
            return new IllegalArgumentException(caminho + ": " + motivo);
        }

        JsonObject objeto() {
            if (!valor.isJsonObject()) throw erro("esperado objeto");
            return valor.getAsJsonObject();
        }

        Campo campo(String nome) {
            if (!objeto().has(nome)) throw new IllegalArgumentException(caminho + "." + nome + ": campo obrigatório ausente");
            return new Campo(caminho + "." + nome, objeto().get(nome));
        }

        List<Campo> elementos() {
            if (!valor.isJsonArray()) throw erro("esperada lista");
            List<Campo> itens = new ArrayList<>();
            for (var item : valor.getAsJsonArray()) itens.add(new Campo(caminho + "[" + itens.size() + "]", item));
            return itens;
        }

        String texto() {
            if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isString() || valor.getAsString().isBlank())
                throw erro("esperado texto não vazio");
            return valor.getAsString();
        }

        <T extends Enum<T>> T enumeracao(Class<T> tipo) {
            String nome = texto();
            try {
                return Enum.valueOf(tipo, nome);
            } catch (IllegalArgumentException e) {
                throw erro(tipo.getSimpleName() + " inválido: " + nome);
            }
        }

        boolean booleano() {
            if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isBoolean()) throw erro("esperado booleano");
            return valor.getAsBoolean();
        }

        double numero() {
            if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isNumber() || !Double.isFinite(valor.getAsDouble()))
                throw erro("esperado número finito");
            return valor.getAsDouble();
        }

        double multiplicador() {
            double n = numero();
            if (n <= 0) throw erro("esperado multiplicador positivo");
            return n;
        }

        int positivo() { return inteiro(1, Integer.MAX_VALUE); }

        int inteiro(int minimo, int maximo) {
            numero();
            try {
                int n = valor.getAsBigDecimal().intValueExact();
                if (n < minimo || n > maximo) throw erro("esperado inteiro entre " + minimo + " e " + maximo);
                return n;
            } catch (ArithmeticException | NumberFormatException e) {
                throw erro("esperado número inteiro");
            }
        }
    }
}
