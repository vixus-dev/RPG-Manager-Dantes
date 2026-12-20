package br.com.dantesrpg.model.map.generation.salas;

import br.com.dantesrpg.model.map.CoordenadaMapa;

enum Lado {
    NORTE(0,-1), LESTE(1,0), SUL(0,1), OESTE(-1,0);
    final int dx, dy;

    Lado(int dx, int dy) { this.dx = dx; this.dy = dy; }

    CoordenadaMapa mover(CoordenadaMapa p, int n) {
        return new CoordenadaMapa(p.x()+n*dx, p.y()+n*dy);
    }
}
