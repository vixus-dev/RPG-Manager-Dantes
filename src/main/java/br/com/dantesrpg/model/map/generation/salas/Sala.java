package br.com.dantesrpg.model.map.generation.salas;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import java.util.*;

public final class Sala {
    private final int id;
    private final LayoutSala layout;
    private final int rotacao;
    private CoordenadaMapa origem;
    private final List<CoordenadaMapa> conexoes = new ArrayList<>();
    private final List<CoordenadaMapa> reservas = new ArrayList<>();

    Sala(int id, LayoutSala layout, int giro, int x, int y) {
        if (giro < 0 || giro > 3) throw new IllegalArgumentException("Rotação " + giro);
        this.id = id;
        this.layout = layout;
        this.rotacao = giro;
        origem = new CoordenadaMapa(x,y);
    }

    public int id() { return id; }
    public LayoutSala layout() { return layout; }
    public int rotacao() { return rotacao; }
    public CoordenadaMapa origem() { return origem; }
    public int largura() { return layout.largura(rotacao); }
    public int altura() { return layout.altura(rotacao); }
    public List<CoordenadaMapa> conexoes() { return List.copyOf(conexoes); }
    public boolean contem(int x, int y) {
        return x >= origem.x() && x < origem.x()+largura() && y >= origem.y() && y < origem.y()+altura();
    }

    public List<CoordenadaMapa> pisos() { return pontos(false); }
    public List<CoordenadaMapa> encontros() { return pontos(true); }

    private List<CoordenadaMapa> pontos(boolean ancoras) {
        var lista = new ArrayList<CoordenadaMapa>();
        for (int x = 1; x < largura()-1; x++) for (int y = 1; y < altura()-1; y++) {
            char c = layout.marca(x,y,rotacao);
            var p = new CoordenadaMapa(origem.x()+x, origem.y()+y);
            if ((c == '*' || !ancoras && c == '.') && !reservas.contains(p)) lista.add(p);
        }
        return lista;
    }

    void reservar(CoordenadaMapa p) { reservas.add(p); }

    void conectar(CoordenadaMapa p, CoordenadaMapa interior) {
        if (!conexoes.contains(p)) {
            conexoes.add(p);
            reservar(interior);
        }
    }

    CoordenadaMapa porta(Lado lado) {
        return new CoordenadaMapa(origem.x()+largura()/2*(1+lado.dx), origem.y()+altura()/2*(1+lado.dy));
    }

    void deslocar(int dx, int dy) {
        origem = new CoordenadaMapa(origem.x()+dx, origem.y()+dy);
        conexoes.replaceAll(p -> new CoordenadaMapa(p.x()+dx, p.y()+dy));
        reservas.replaceAll(p -> new CoordenadaMapa(p.x()+dx, p.y()+dy));
    }
}
