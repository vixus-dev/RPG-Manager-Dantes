package br.com.dantesrpg.controller.service;

import br.com.dantesrpg.controller.CombatController;
import br.com.dantesrpg.controller.MapController;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.ObjetoDestrutivel;
import br.com.dantesrpg.model.map.*;
import br.com.dantesrpg.model.map.generation.PaletaBioma;
import br.com.dantesrpg.model.map.generation.salas.*;
import br.com.dantesrpg.model.map.persistence.MapMetadata;
import javafx.application.Platform;
import java.util.*;

/** Uma sessão por arena. Não guarda coordenadas de inimigos como identidade. */
public final class SalasCombateService {
    private final MapController mapa;
    private final CombatController combate;
    private final MapaSalas salas;
    private final Encontros encontros;
    private final Map<Personagem, Integer> participantes = new IdentityHashMap<>();
    private final Set<CoordenadaMapa> rupturas = new LinkedHashSet<>();
    private boolean encerrada;

    public SalasCombateService(MapController mapa, CombatController combate, MapaSalas salas, Encontros encontros) {
        this.mapa = mapa;
        this.combate = combate;
        this.salas = Objects.requireNonNull(salas);
        this.encontros = Objects.requireNonNull(encontros);
        if (salas.versao() != MapaSalas.VERSAO)
            throw new IllegalArgumentException("Versão de salas desconhecida " + salas.versao());
    }

    public MapaSalas geometria() { return salas; }

    public void encerrar() {
        encerrada = true;
        rupturas.clear();
        combate.getCombatentes().removeAll(participantes.keySet());
    }

    /** Só os dois caminhos de destruição enfileiram. A fila agrupa o dano simultâneo da ação JavaFX. */
    public void romper(int x, int y) {
        Celula tipo = salas.celula(x,y);
        if (tipo != Celula.PAREDE && tipo != Celula.OBSTACULO) return;
        boolean primeira = rupturas.isEmpty();
        rupturas.add(new CoordenadaMapa(x,y));
        if (primeira) Platform.runLater(this::processarRupturas);
    }

    public void processarRupturas() {
        if (encerrada || rupturas.isEmpty()) return;
        int anteriores = salas.salas().size();
        var lote = List.copyOf(rupturas);
        rupturas.clear();
        EstadoMapa estado = mapa.getEstadoMapaPrincipal();
        var alteradas = salas.romper(lote);
        int dx = salas.deslocamentoX(), dy = salas.deslocamentoY();
        // Uma passagem pode consumir a parede oposta, mesmo sem dano direto nela.
        combate.getCombatentes().removeIf(p -> p instanceof ObjetoDestrutivel
                && alteradas.contains(new CoordenadaMapa(p.getPosX()+dx, p.getPosY()+dy))
                && salas.celula(p.getPosX()+dx, p.getPosY()+dy) != Celula.PAREDE);
        if (estado.getLargura() != salas.largura() || estado.getAltura() != salas.altura()) {
            mapa.prepararExpansao();
            if (dx != 0 || dy != 0) {
                for (var p : combate.getCombatentes()) {
                    p.setPosX(p.getPosX()+dx);
                    p.setPosY(p.getPosY()+dy);
                }
                combate.getEstadoCombate().deslocarMortes(dx, dy);
                if (combate.getCombatManager() != null)
                    combate.getCombatManager().getDomainManager().deslocarTerreno(dx, dy);
                var dominios = new HashSet<>(mapa.getDominiosAtivos().values());
                for (var d : List.copyOf(dominios)) dominios.addAll(d.getDominiosOriginais());
                dominios.forEach(d -> d.deslocarOrigem(dx,dy));
            }
            estado.expandir(PaletaBioma.matriz(salas), dx, dy, alteradas);
        } else {
            for (var c : alteradas) estado.aplicarExpansao(c.x(), c.y(), PaletaBioma.tile(salas,c.x(),c.y()));
            mapa.sincronizarParedesDestrutiveis();
        }
        if (encontros.naAbertura())
            for (Sala s : salas.salas()) if (s.id() > anteriores) ativar(s, true);
        mapa.desenharPeoes(combate.getCombatentes());
    }

    public void entrar(Personagem jogador) {
        if (encerrada || !combate.isPlayer(jogador) || !jogador.isAtivoNoCombate()) return;
        Sala sala = salas.salaEm(jogador.getPosX(), jogador.getPosY());
        if (sala != null) ativar(sala, false);
    }

    private void ativar(Sala sala, boolean abertura) {
        var estado = combate.getEstadoCombate();
        var lote = encontros.ativar(salas, sala, abertura, combate::getBestiarioDatabase,
                c -> !mapa.getEstadoMapaPrincipal().isParede(c.x(), c.y())
                        && mapa.getPersonagemNaCelula(c.x(), c.y()) == null);
        if (lote.isEmpty()) return;
        var ator = estado.getAtorAtual();
        int tu = (ator == null ? estado.getTickCounter() : ator.getContadorTU()) + encontros.atrasoTU();
        var anteriores = new HashSet<>(combate.getCombatentes());
        try {
            for (var spawn : lote) {
                var p = combate.criarParaSala(spawn.idMonstro(), spawn.x(), spawn.y());
                p.setContadorTU(tu);
                participantes.put(p, sala.id());
            }
        } catch (RuntimeException erro) {
            combate.getCombatentes().removeIf(p -> !anteriores.contains(p));
            participantes.keySet().retainAll(anteriores);
            encontros.reabrir(sala.id());
            throw erro;
        }
        combate.atualizarInterfaceTotal();
        mapa.desenharPeoes(combate.getCombatentes());
    }

    public void atualizarVitorias() {
        var vivos = new HashSet<Integer>();
        for (var p : combate.getCombatentes())
            if (p.isAtivoNoCombate() && participantes.containsKey(p)) vivos.add(participantes.get(p));
        for (int id : participantes.values()) if (!vivos.contains(id)) encontros.concluir(id);
    }

    public void salvar(MapMetadata meta) {
        atualizarVitorias();
        meta.salas = salas;
        meta.encontros = encontros;
        meta.equipe = combate.getCombatentes().stream()
                .filter(p -> combate.isPlayer(p) && p.isAtivoNoCombate())
                .map(p -> new MapMetadata.PosicaoJogador(p.getNome(), p.getPosX(), p.getPosY(), p.getContadorTU()))
                .toList();
    }

    public void registrar(MapMetadata.InimigoSpawn registro, Personagem p) {
        registro.salaId = participantes.get(p);
        registro.tu = p.getContadorTU();
        registro.vida = p.getVidaAtual();
        registro.mana = p.getManaAtual();
    }

    public void restaurar(MapMetadata.InimigoSpawn registro) {
        if (registro.salaId != null && encontros.estado(registro.salaId) != Encontros.Estado.ATIVO) return;
        Personagem p = combate.criarParaSala(registro.idMonstro, registro.x, registro.y);
        if (registro.salaId != null) participantes.put(p, registro.salaId);
        if (registro.tu != null) p.setContadorTU(registro.tu);
        if (registro.vida != null) p.setVidaAtual(registro.vida);
        if (registro.mana != null) p.setManaAtual(registro.mana);
    }

    /** Posiciona a equipe perto da entrada sem ocupar a saída ou sobrepor peões. */
    public void posicionarEquipe(List<MapMetadata.PosicaoJogador> equipe) {
        var salvos = new ArrayList<MapMetadata.PosicaoJogador>(equipe == null ? List.of() : equipe);
        var inicio = salas.entrada();
        var pontos = new ArrayList<CoordenadaMapa>();
        for (var sala : salas.salas()) {
            for (int x = sala.origem().x(); x < sala.origem().x()+sala.largura(); x++)
                for (int y = sala.origem().y(); y < sala.origem().y()+sala.altura(); y++)
                    if (salas.celula(x,y) == Celula.PISO) pontos.add(new CoordenadaMapa(x,y));
        }
        pontos.sort(Comparator.comparingInt(c -> Math.abs(c.x()-inicio.x()) + Math.abs(c.y()-inicio.y())));
        var ocupados = new ArrayList<Personagem>();
        var pendentes = new ArrayList<Personagem>();
        for (var p : combate.getCombatentes()) {
            if (!p.isAtivoNoCombate() || p instanceof ObjetoDestrutivel) continue;
            var pos = new CoordenadaMapa(p.getPosX(),p.getPosY());
            if (combate.isPlayer(p)) {
                var registro = salvos.stream().filter(r -> r.nome().equals(p.getNome())).findFirst();
                if (registro.isEmpty()) {
                    pendentes.add(p);
                    continue;
                }
                var r = registro.get();
                salvos.remove(r);
                p.setContadorTU(r.tu());
                pos = new CoordenadaMapa(r.x(), r.y());
            }
            if (cabe(p,pos,ocupados)) {
                p.setPosX(pos.x());
                p.setPosY(pos.y());
                ocupados.add(p);
            } else pendentes.add(p);
        }
        for (var p : pendentes) {
            var ponto = pontos.stream().filter(c -> cabe(p,c,ocupados)).findFirst();
            if (ponto.isEmpty()) throw new IllegalStateException("Falta espaço para " + p.getNome() + " na arena");
            p.setPosX(ponto.get().x());
            p.setPosY(ponto.get().y());
            ocupados.add(p);
        }
    }

    private boolean limiteOuBloqueado(int x, int y) {
        var grade = mapa.getEstadoMapaPrincipal();
        return grade.foraDasSalas(x,y) || grade.isParede(x,y);
    }

    private boolean cabe(Personagem p, CoordenadaMapa c, List<Personagem> ocupados) {
        for (int x = c.x(); x < c.x()+Math.max(1,p.getTamanhoX()); x++)
            for (int y = c.y(); y < c.y()+Math.max(1,p.getTamanhoY()); y++) {
                if (limiteOuBloqueado(x,y)) return false;
                for (var outro : ocupados) if (outro.ocupa(x,y)) return false;
            }
        return true;
    }
}
