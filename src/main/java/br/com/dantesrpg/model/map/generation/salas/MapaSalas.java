package br.com.dantesrpg.model.map.generation.salas;

import br.com.dantesrpg.model.map.CoordenadaMapa;
import java.util.*;
import static br.com.dantesrpg.model.map.generation.salas.Celula.*;

/** O estado salvo contém as escolhas concretas. O sorteio futuro depende apenas da receita e do índice da sala. */
public final class MapaSalas {
    public static final int VERSAO = 1;
    private final int versao;
    private final long semente;
    private final String bioma, andar;
    private final List<Sala> salas = new ArrayList<>();
    private CoordenadaMapa entrada, saida;
    private Celula[][] grade;
    private transient int deslocamentoX, deslocamentoY;

    private MapaSalas(int largura, int altura, long semente, String bioma, String andar) {
        if (largura < 5 || altura < 5) throw new IllegalArgumentException("Grade mínima de 5×5");
        this.semente = semente;
        this.bioma = Objects.requireNonNull(bioma);
        this.andar = Objects.requireNonNull(andar);
        versao = VERSAO;
        grade = new Celula[largura][altura];
        entrada = new CoordenadaMapa(largura/2, altura/2);
    }

    public int versao() { return versao; }
    public int largura() { return grade.length; }
    public int altura() { return grade[0].length; }
    public long semente() { return semente; }
    public String bioma() { return bioma; }
    public String andar() { return andar; }
    public CoordenadaMapa entrada() { return entrada; }
    public CoordenadaMapa saida() { return saida; }
    public int deslocamentoX() { return deslocamentoX; }
    public int deslocamentoY() { return deslocamentoY; }
    public List<Sala> salas() { return List.copyOf(salas); }
    public Sala salaEm(int x, int y) {
        for (Sala sala : salas) if (sala.contem(x,y)) return sala;
        return null;
    }

    public Celula celula(int x, int y) {
        if (x < 0 || y < 0 || x >= largura() || y >= altura()) return EXTERIOR;
        return grade[x][y] == null ? RESERVA : grade[x][y];
    }

    public static MapaSalas gerar(int largura, int altura, long semente, String bioma, String andar, int quantidade) {
        if (quantidade < 1) throw new IllegalArgumentException("É necessária uma sala inicial");
        var mapa = new MapaSalas(largura, altura, semente, bioma, andar);
        var sorteio = new Random(semente);
        var alteradas = new LinkedHashSet<CoordenadaMapa>();
        LayoutSala layout = Math.min(largura,altura) >= 17 ? LayoutSala.COMUM
                : Math.min(largura,altura) >= 15 ? LayoutSala.CORREDOR : LayoutSala.VESTIBULO;
        int giro = sorteio.nextInt(4);
        var inicial = new Sala(1, layout, giro, largura/2-layout.largura(giro)/2, altura/2-layout.altura(giro)/2);
        inicial.reservar(mapa.entrada);
        mapa.colocar(inicial, alteradas);

        // Cada face entra uma vez. Uma tentativa recusada por ocupação nunca fica livre nesta fase.
        record Face(Sala sala, Lado lado) {}
        List<Face> faces = new ArrayList<>();
        while (mapa.salas.size() < quantidade) {
            Sala origem = mapa.salas.getLast();
            for (Lado lado : Lado.values()) faces.add(new Face(origem,lado));
            int antes = mapa.salas.size();
            while (!faces.isEmpty() && antes == mapa.salas.size()) {
                Face f = faces.remove(sorteio.nextInt(faces.size()));
                var p = f.sala.porta(f.lado);
                if (mapa.tipo(p) == PAREDE) mapa.anexar(f.sala, p, f.lado, false, alteradas);
            }
            if (antes == mapa.salas.size()) break;
        }
        var ultima = mapa.salas.getLast();
        mapa.saida = ultima.pisos().getLast();
        ultima.reservar(mapa.saida);
        mapa.grade[mapa.saida.x()][mapa.saida.y()] = SAIDA;
        return mapa;
    }

    private Celula tipo(CoordenadaMapa p) { return celula(p.x(), p.y()); }

    private void colocar(Sala sala, Set<CoordenadaMapa> alteradas) {
        salas.add(sala);
        for (int x = 0; x < sala.largura(); x++) for (int y = 0; y < sala.altura(); y++) {
            var p = new CoordenadaMapa(sala.origem().x()+x, sala.origem().y()+y);
            grade[p.x()][p.y()] = switch (sala.layout().marca(x,y,sala.rotacao())) {
                case '#', '+' -> PAREDE;
                case '~' -> ABISMO;
                case 'O' -> OBSTACULO;
                default -> PISO;
            };
            alteradas.add(p);
        }
    }

    boolean cabe(Sala sala, boolean crescer) {
        for (int x = sala.origem().x(); x < sala.origem().x()+sala.largura(); x++)
            for (int y = sala.origem().y(); y < sala.origem().y()+sala.altura(); y++) {
                if (crescer && (x < 0 || y < 0 || x >= largura() || y >= altura())) continue;
                if (celula(x,y) != RESERVA) return false;
            }
        return true;
    }

    private boolean anexar(Sala origem, CoordenadaMapa p, Lado lado, boolean expandir, Set<CoordenadaMapa> alteradas) {
        var vizinha = lado.mover(p,1);
        var sorteio = new Random(semente + 0xd1b54a32d192ed03L * salas.size());
        // Priorizar espaço reservado. Só realocar se nenhuma rotação de nenhum layout couber.
        for (int fase = 0; fase <= (expandir ? 1 : 0); fase++) {
            var opcoes = new ArrayList<Sala>();
            for (LayoutSala layout : LayoutSala.values()) {
                for (int giro = 0; giro < 4; giro++) {
                    int x = vizinha.x() - layout.largura(giro)/2*(1-lado.dx);
                    int y = vizinha.y() - layout.altura(giro)/2*(1-lado.dy);
                    Sala candidata = new Sala(salas.size()+1, layout, giro, x, y);
                    if (cabe(candidata, fase == 1))
                        for (int i = 0; i < layout.peso; i++) opcoes.add(candidata);
                }
            }
            if (opcoes.isEmpty()) continue;
            Sala nova = opcoes.get(sorteio.nextInt(opcoes.size()));
            if (fase == 1) p = ampliar(nova, p, alteradas);
            colocar(nova, alteradas);
            ligar(origem, nova, p, lado, alteradas);
            return true;
        }
        return false;
    }

    private void ligar(Sala a, Sala b, CoordenadaMapa p, Lado lado, Set<CoordenadaMapa> alteradas) {
        var q = lado.mover(p,1);
        a.conectar(p,lado.mover(p,-1));
        b.conectar(q,lado.mover(p,2));
        grade[p.x()][p.y()] = grade[q.x()][q.y()] = PISO;
        alteradas.add(p);
        alteradas.add(q);
    }

    private static int bloco(int n) { return n <= 0 ? 0 : ((n+15)/16)*16; }

    private CoordenadaMapa ampliar(Sala nova, CoordenadaMapa p, Set<CoordenadaMapa> alteradas) {
        int dx = bloco(-nova.origem().x()), dy = bloco(-nova.origem().y());
        int direita = bloco(nova.origem().x()+nova.largura()-largura());
        int baixo = bloco(nova.origem().y()+nova.altura()-altura());
        var maior = new Celula[largura()+dx+direita][altura()+dy+baixo];
        for (int x = 0; x < largura(); x++) System.arraycopy(grade[x],0,maior[x+dx],dy,altura());
        grade = maior;
        if (dx == 0 && dy == 0) return p;
        deslocamentoX += dx;
        deslocamentoY += dy;
        for (Sala s : salas) s.deslocar(dx,dy);
        nova.deslocar(dx,dy);
        entrada = new CoordenadaMapa(entrada.x()+dx, entrada.y()+dy);
        saida = new CoordenadaMapa(saida.x()+dx, saida.y()+dy);
        var anteriores = List.copyOf(alteradas);
        alteradas.clear();
        for (var a : anteriores) alteradas.add(new CoordenadaMapa(a.x()+dx,a.y()+dy));
        return new CoordenadaMapa(p.x()+dx,p.y()+dy);
    }

    private static boolean transitavel(Celula c) { return c == PISO || c == SAIDA; }

    /** Recebe coordenadas anteriores ao lote. Devolve somente coordenadas finais. */
    public Set<CoordenadaMapa> romper(List<CoordenadaMapa> rupturas) {
        if (versao != VERSAO) throw new IllegalStateException("Versão de salas incompatível " + versao);
        deslocamentoX = deslocamentoY = 0;
        var alteradas = new LinkedHashSet<CoordenadaMapa>();
        record Face(int id, Lado lado) {}
        var geradas = new HashSet<Face>();
        // Privilegiar o meio do trecho destruído para aproveitar toda a largura da brecha.
        var lote = new HashSet<>(rupturas);
        var ordem = Comparator.comparingInt((CoordenadaMapa p) -> {
            int vizinhos = 0;
            for (Lado lado : Lado.values()) if (lote.contains(lado.mover(p,1))) vizinhos++;
            return -vizinhos;
        }).thenComparingInt(CoordenadaMapa::x).thenComparingInt(CoordenadaMapa::y);
        var validas = rupturas.stream().distinct().filter(p -> tipo(p) == PAREDE || tipo(p) == OBSTACULO)
                .sorted(ordem).toList();
        for (var original : validas) {
            var p = new CoordenadaMapa(original.x()+deslocamentoX,original.y()+deslocamentoY);
            if (tipo(p) == PISO) continue;
            alteradas.add(p);
            Sala sala = salaEm(p.x(),p.y());
            if (tipo(p) == OBSTACULO) {
                grade[p.x()][p.y()] = PISO;
                continue;
            }
            // Cantos não têm um piso adjacente interno. Não abrir para o vazio.
            grade[p.x()][p.y()] = EXTERIOR;
            for (var lado : Lado.values()) {
                var dentro = lado.mover(p,-1);
                var fora = lado.mover(p,1);
                if (sala.contem(fora.x(),fora.y()) || !sala.contem(dentro.x(),dentro.y()) || !transitavel(tipo(dentro))) continue;
                var outra = salaEm(fora.x(),fora.y());
                if (outra != null) {
                    var destino = lado.mover(p,2);
                    if (outra.contem(destino.x(), destino.y()) && transitavel(tipo(destino))
                            && (tipo(fora) == PAREDE || tipo(fora) == PISO))
                        ligar(sala, outra, p, lado, alteradas);
                } else {
                    var face = new Face(sala.id(), lado);
                    if (!geradas.contains(face) && anexar(sala,p,lado,true,alteradas)) geradas.add(face);
                }
                break;
            }
        }
        return alteradas;
    }
}
