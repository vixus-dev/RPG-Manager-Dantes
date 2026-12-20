package br.com.dantesrpg.model.map.generation.salas;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import java.util.*;

/** + marca portas preferenciais, * âncoras, O obstáculos, ~ abismos. */
public enum LayoutSala {
    VESTIBULO(2,
            "##+##",
            "#...#",
            "+.*.+",
            "#...#",
            "##+##"),
    CORREDOR(3,
            "####+####",
            "#.......#",
            "+.*...*.+",
            "#.......#",
            "####+####"),
    COMUM(5,
            "####+####",
            "#.......#",
            "#.*...*.#",
            "+.......+",
            "#.*...*.#",
            "#.......#",
            "####+####"),
    ARENA(2,
            "######+######",
            "#...........#",
            "#.*..*...*..#",
            "#..O.....O..#",
            "#...........#",
            "+...........+",
            "#...........#",
            "#..~.....~..#",
            "#.*..*...*..#",
            "#...........#",
            "######+######");

    final int peso;
    private final String[] linhas;

    LayoutSala(int peso, String... linhas) {
        this.linhas = linhas;
        this.peso = peso;
        int w = largura(0), h = altura(0);
        if (peso <= 0 || w < 5 || h < 5 || w % 2 == 0 || h % 2 == 0)
            throw new IllegalArgumentException(name());
        Set<CoordenadaMapa> livres = new HashSet<>();
        for (int y = 0; y < h; y++) {
            if (linhas[y].length() != w) throw new IllegalArgumentException(name());
            for (int x = 0; x < w; x++) {
                char c = linhas[y].charAt(x);
                boolean lateral = x == 0 || x == w-1;
                boolean topo = y == 0 || y == h-1;
                boolean porta = lateral && y == h/2 || topo && x == w/2;
                if ((porta ? "+" : lateral || topo ? "#" : ".*O~").indexOf(c) < 0)
                    throw new IllegalArgumentException(name() + " " + x + "," + y);
                if (c == '.' || c == '*') livres.add(new CoordenadaMapa(x,y));
            }
        }
        var fila = new ArrayDeque<CoordenadaMapa>();
        fila.add(new CoordenadaMapa(w/2,h/2));
        while (!fila.isEmpty()) {
            var p = fila.remove();
            if (livres.remove(p))
                for (Lado lado : Lado.values()) fila.add(lado.mover(p, 1));
        }
        if (!livres.isEmpty()) throw new IllegalArgumentException(name() + " desconectado");
    }

    int largura(int giro) { return giro % 2 == 0 ? linhas[0].length() : linhas.length; }
    int altura(int giro) { return largura(giro+1); }

    char marca(int x, int y, int giro) {
        return switch (giro) {
            case 0 -> linhas[y].charAt(x);
            case 1 -> linhas[altura(0)-1-x].charAt(y);
            case 2 -> linhas[altura(0)-1-y].charAt(largura(0)-1-x);
            case 3 -> linhas[x].charAt(largura(0)-1-y);
            default -> throw new IllegalArgumentException("Rotação " + giro);
        };
    }
}
