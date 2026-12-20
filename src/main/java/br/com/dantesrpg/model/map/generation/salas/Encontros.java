package br.com.dantesrpg.model.map.generation.salas;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import br.com.dantesrpg.model.resources.CatalogoBestiario;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Regras reutilizáveis e progresso da partida. As chaves são IDs de sala, nunca coordenadas. */
public final class Encontros {
    public enum Estado { PENDENTE, ATIVO, CONCLUIDO }
    public record Spawn(String idMonstro, int x, int y) {}

    private record Sorteio(int grauMaximo, List<String> tags) {}
    private Sorteio sorteio;
    private boolean naAbertura;
    private int atrasoTU = 100;
    private final Map<Integer, List<String>> fixos = new HashMap<>();
    private final Map<Integer, String> sorteados = new HashMap<>();
    private final Map<Integer, Estado> progresso = new HashMap<>();

    private Encontros() {}

    public static Encontros vazios() {
        return new Encontros();
    }

    public static Encontros aleatorios(int grauMaximo, List<String> tags, boolean naAbertura, int atrasoTU) {
        if (grauMaximo < 0 || atrasoTU < 0)
            throw new IllegalArgumentException("Grau máximo e atraso em TU devem ser não negativos");
        var encontros = new Encontros();
        encontros.sorteio = new Sorteio(grauMaximo, List.copyOf(tags));
        encontros.naAbertura = naAbertura;
        encontros.atrasoTU = atrasoTU;
        return encontros;
    }

    /** Para carregar um modelo como nova partida, sem vitórias ou sorteios anteriores. */
    public Encontros novaPartida() {
        var nova = new Encontros();
        nova.sorteio = sorteio;
        nova.naAbertura = naAbertura;
        nova.atrasoTU = atrasoTU;
        fixos.forEach(nova::fixar);
        return nova;
    }

    public boolean naAbertura() { return naAbertura; }
    public int atrasoTU() { return atrasoTU; }

    public void fixar(int salaId, List<String> ids) {
        if (progresso.containsKey(salaId))
            throw new IllegalStateException("Encontro já iniciado na sala " + salaId);
        if (ids.stream().anyMatch(String::isBlank))
            throw new IllegalArgumentException("ID de inimigo vazio na sala " + salaId);
        fixos.put(salaId, List.copyOf(ids));
        sorteados.remove(salaId);
    }

    public void esvaziar(int salaId) {
        fixar(salaId, List.of());
    }

    public Estado estado(int salaId) {
        var ids = fixos.get(salaId);
        if (ids != null ? ids.isEmpty() : sorteio == null) return Estado.CONCLUIDO;
        return progresso.getOrDefault(salaId, Estado.PENDENTE);
    }

    public void concluir(int salaId) {
        progresso.replace(salaId, Estado.ATIVO, Estado.CONCLUIDO);
    }

    /** Chamado apenas se a inserção falhou e o controlador desfez o lote. */
    public void reabrir(int salaId) {
        progresso.remove(salaId, Estado.ATIVO);
    }

    /**
     * A abertura é opcional. Entrar também tenta ativar um encontro antes bloqueado.
     * O controlador informa colisões reais de cada célula, inclusive peões e objetos.
     */
    public List<Spawn> ativar(MapaSalas mapa, Sala sala, boolean abertura,
            Supplier<Map<String, Map<String, Object>>> catalogo, Predicate<CoordenadaMapa> livre) {
        int id = sala.id();
        if ((abertura && !naAbertura) || estado(id) != Estado.PENDENTE) return List.of();

        var dados = catalogo.get();
        var interiores = sala.pisos();
        var pisos = new HashSet<>(interiores);
        pisos.remove(mapa.entrada());
        pisos.remove(mapa.saida());
        var ancoras = new LinkedHashSet<>(sala.encontros());
        ancoras.addAll(interiores);
        List<String> ids = fixos.get(id);
        if (ids == null) {
            String sorteado = sorteados.computeIfAbsent(id, chave -> sortear(mapa, chave, dados, pisos, ancoras));
            if (sorteado == null) return List.of();
            ids = List.of(sorteado);
        }
        // Maiores primeiro. Todas as reservas são locais até haver espaço para o grupo completo.
        var grupo = ids.stream().map(chave -> Porte.ler(chave, dados))
                .sorted(Comparator.comparingLong(Porte::area).reversed()).toList();
        var lote = new ArrayList<Spawn>();
        for (Porte porte : grupo) {
            var posicao = porte.encontrar(ancoras, pisos, livre);
            if (posicao == null) return List.of();
            pisos.removeAll(porte.ocupacao(posicao));
            lote.add(new Spawn(porte.id(), posicao.x(), posicao.y()));
        }
        progresso.put(id, Estado.ATIVO);
        return List.copyOf(lote);
    }

    private String sortear(MapaSalas mapa, int salaId, Map<String, Map<String, Object>> dados,
            Set<CoordenadaMapa> pisos, Set<CoordenadaMapa> ancoras) {
        // O resultado independe da ordem de leitura dos arquivos e de visita às salas.
        var candidatos = dados.keySet().stream().sorted()
                .filter(id -> elegivel(mapa.andar(), dados.get(id)))
                .filter(id -> Porte.ler(id, dados).encontrar(ancoras, pisos, p -> true) != null)
                .toList();
        if (candidatos.isEmpty()) return null;
        var sorteador = new SplittableRandom(mapa.semente() ^ (0x9E3779B97F4A7C15L * salaId));
        return candidatos.get(sorteador.nextInt(candidatos.size()));
    }

    private boolean elegivel(String andar, Map<String, Object> dados) {
        return CatalogoBestiario.disponivel(dados, andar)
                && ((Number) dados.getOrDefault("grau", 0)).intValue() <= sorteio.grauMaximo()
                && ((List<?>) dados.getOrDefault("tags", List.of())).containsAll(sorteio.tags());
    }

    private record Porte(String id, int largura, int altura) {
        static Porte ler(String id, Map<String, Map<String, Object>> catalogo) {
            var dados = catalogo.get(id);
            if (dados == null) throw new IllegalArgumentException("ID ausente no bestiário: " + id);
            // Mesmo porte especial aplicado na criação pelo mapa em BestiarioSpawnService.
            if ("Nebrion".equalsIgnoreCase(id)) return new Porte(id, 7, 7);
            int largura = ((Number) dados.getOrDefault("tamanhoX", 1)).intValue();
            int altura = ((Number) dados.getOrDefault("tamanhoY", 1)).intValue();
            if (largura < 1 || altura < 1) throw new IllegalArgumentException("Porte inválido: " + id);
            return new Porte(id, largura, altura);
        }

        long area() { return (long) largura * altura; }

        CoordenadaMapa encontrar(Set<CoordenadaMapa> ancoras, Set<CoordenadaMapa> pisos,
                Predicate<CoordenadaMapa> livre) {
            if (area() > pisos.size()) return null;
            for (var p : ancoras) {
                var bloco = ocupacao(p);
                if (pisos.containsAll(bloco) && bloco.stream().allMatch(livre)) return p;
            }
            return null;
        }

        List<CoordenadaMapa> ocupacao(CoordenadaMapa p) {
            var bloco = new ArrayList<CoordenadaMapa>();
            for (int dx = 0; dx < largura; dx++)
                for (int dy = 0; dy < altura; dy++)
                    bloco.add(new CoordenadaMapa(p.x() + dx, p.y() + dy));
            return bloco;
        }
    }
}
