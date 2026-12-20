package br.com.dantesrpg.model.map.generation;

import br.com.dantesrpg.model.map.TileDefinition;
import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.map.persistence.TileRegistry;

import java.util.List;
import java.util.SplittableRandom;

/** A mesma configuração alimenta o gerador clássico e a pintura das salas. */
public record PaletaBioma(String nome, String idPiso, String idSecundario, String idParede, String idEfeito) {
    private static final String IRA_EXTERNO = "Ira Externo";
    private static final List<PaletaBioma> BIOMAS = List.of(
            new PaletaBioma("Superficie", "floor", null, "wall", null),
            new PaletaBioma("E.D.E.N", "floor", null, "wall", null),
            new PaletaBioma("E.D.E.N Segundo", "floor3", null, "wall3", null),
            new PaletaBioma("E.D.E.N Externo", "floor2", null, "wall2", "coal"),
            new PaletaBioma("Limbo", "grass1", null, null, null),
            new PaletaBioma("Templo Grego", "floor4", null, "wall4", null),
            new PaletaBioma("Inferno", "floor5", null, null, "lava"),
            new PaletaBioma("Clair De Lune", "floor6", null, "wall5", null),
            new PaletaBioma("Luxuria Interno", "floor7", null, "wall7", null),
            new PaletaBioma("Luxuria Externo", "floor7", null, "wall6", null),
            new PaletaBioma("Gula", "floor8", null, "wall8", "sangue"),
            new PaletaBioma("Gula Factory", "floor9", null, "wall7", "acido"),
            new PaletaBioma("Ganacia Externo", "sand", "SandBrick", null, "LiquidGold"),
            new PaletaBioma("Ganacia Interno", "SandBrick", null, "sandStone", null),
            new PaletaBioma("Ira Interno", "floor6", null, "wall7", null),
            new PaletaBioma(IRA_EXTERNO, "areia", null, "sandStone", "agua"),
            new PaletaBioma("Ira Submerso Externo", "aguaProfunda", null, null, null),
            new PaletaBioma("Ira Externo FreeRoam", "areia", "sandStone", null, null),
            new PaletaBioma(MapGenerator.BIOMA_CAVERNA_DE_GELO, "piso_gelo", null, "parede_gelo", null),
            new PaletaBioma("Exemple", "floor7", "floor", "wall7", "acido"));

    public static List<String> nomes() {
        return BIOMAS.stream().map(PaletaBioma::nome).toList();
    }

    public static PaletaBioma resolver(String nome) {
        for (var paleta : BIOMAS) if (paleta.nome.equalsIgnoreCase(nome)) return paleta;
        throw new IllegalArgumentException("Bioma desconhecido: " + nome);
    }

    private static TileDefinition exigir(String id) {
        TileRegistry registro = TileRegistry.getInstance();
        if (!registro.isLoaded()) registro.load();
        TileDefinition tile = registro.getById(id);
        if (tile == null) throw new IllegalStateException("Tile ausente em tile_registry.json: " + id);
        return tile;
    }

    boolean iraExterno() { return IRA_EXTERNO.equals(nome); }
    TileDefinition piso() { return exigir(idPiso); }
    TileDefinition secundario() { return idSecundario == null ? piso() : exigir(idSecundario); }
    TileDefinition parede() { return idParede == null ? null : exigir(idParede); }
    TileDefinition efeito() { return idEfeito == null ? null : exigir(idEfeito); }

    public static TileDefinition[][] matriz(MapaSalas mapa) {
        var paleta = resolver(mapa.bioma());
        var tiles = new TileDefinition[mapa.largura()][mapa.altura()];
        for (int x = 0; x < mapa.largura(); x++)
            for (int y = 0; y < mapa.altura(); y++)
                tiles[x][y] = paleta.pintar(mapa, x, y);
        return tiles;
    }

    public static TileDefinition tile(MapaSalas mapa, int x, int y) {
        return resolver(mapa.bioma()).pintar(mapa, x, y);
    }

    private TileDefinition pintar(MapaSalas mapa, int x, int y) {
        return switch (mapa.celula(x, y)) {
            case RESERVA, ABISMO -> exigir("fog");
            case EXTERIOR -> exigir("wall3");
            case PAREDE -> exigir(idParede == null ? "wall" : idParede);
            case OBSTACULO -> exigir("object");
            case SAIDA -> exigir("exit");
            case PISO -> pintarPiso(mapa.semente(), x - mapa.entrada().x(), y - mapa.entrada().y());
        };
    }

    // Coordenadas relativas mantêm a pintura estável ao ampliar a grade para norte/oeste.
    private TileDefinition pintarPiso(long semente, int dx, int dy) {
        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1) return piso();
        if (iraExterno()) {
            var corte = new SplittableRandom(semente);
            boolean primeiraMetade = (corte.nextBoolean() ? dx : dy) < 0;
            return primeiraMetade == corte.nextBoolean() ? piso() : efeito();
        }
        if (idSecundario == null && idEfeito == null) return piso();
        double sorteio = new SplittableRandom(semente ^ ((long) dx << 32) ^ (dy & 0xffffffffL)).nextDouble();
        if (sorteio < 0.10 && idEfeito != null) return efeito();
        // Não bloquear uma passagem com o arenito secundário de Ira Externo FreeRoam.
        if (sorteio < 0.30 && idSecundario != null && secundario().isWalkable()) return secundario();
        return piso();
    }
}
