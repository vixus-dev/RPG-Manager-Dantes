package br.com.dantesrpg.model.map;

import br.com.dantesrpg.model.map.persistence.TileRegistry;
import br.com.dantesrpg.model.map.TerrainData.CategoriaTerreno;
import br.com.dantesrpg.model.map.TerrainData.EfeitoInstance;
import br.com.dantesrpg.model.map.TerrainData.TipoEfeitoSolo;
import br.com.dantesrpg.model.map.TerrainData.TipoTerreno;
import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.map.generation.salas.Celula;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Estado compartilhado do tabuleiro. Não contém nodes, imagens ou dependências de JavaFX. */
public final class EstadoMapa {
    private TileDefinition[][] tiles = new TileDefinition[0][0];
    private boolean[][] paredes = new boolean[0][0];
    private TipoTerreno[][] terrenos = new TipoTerreno[0][0];
    private EfeitoInstance[][] efeitos = new EfeitoInstance[0][0];
    @SuppressWarnings("unchecked")
    private List<EfeitoInstance>[][] efeitosBase = new List[0][0];
    @SuppressWarnings("unchecked")
    private List<EfeitoInstance>[][] sobreposicoes = new List[0][0];
    private boolean[][] carvaoAceso = new boolean[0][0];
    private int[][] paredeHp = new int[0][0];
    private final Map<CoordenadaMapa, List<String>> marcas = new HashMap<>();
    private final List<Consumer<CoordenadaMapa>> ouvintes = new ArrayList<>();
    private long versao;
    private MapaSalas salas;

    public boolean foraDasSalas(int x, int y) {
        return salas != null && switch (salas.celula(x,y)) {
            case RESERVA, EXTERIOR, ABISMO -> true;
            default -> false;
        };
    }

    public boolean semSuperficie(int x, int y) {
        return salas != null && (salas.celula(x,y) == Celula.RESERVA || salas.celula(x,y) == Celula.ABISMO);
    }

    public int getLargura() { return tiles.length; }
    public int getAltura() { return tiles.length == 0 ? 0 : tiles[0].length; }
    public long getVersao() { return versao; }
    public boolean contem(int x, int y) { return x >= 0 && y >= 0 && x < getLargura() && y < getAltura(); }
    public TileDefinition getTile(int x, int y) { return tiles[x][y]; }
    public TipoTerreno getTerreno(int x, int y) { return terrenos[x][y]; }
    public boolean isParede(int x, int y) { return !contem(x, y) || paredes[x][y]; }
    public EfeitoInstance getEfeito(int x, int y) { return contem(x, y) ? efeitos[x][y] : null; }
    public boolean isCarvaoAceso(int x, int y) { return contem(x, y) && carvaoAceso[x][y]; }
    public int getParedeHp(int x, int y) { return contem(x, y) ? paredeHp[x][y] : 0; }

    public CategoriaTerreno getCategoriaTerreno(int x, int y) {
        if (!contem(x, y) || tiles[x][y] == null) return CategoriaTerreno.CHAO;
        if (paredes[x][y]) return CategoriaTerreno.PAREDE;
        CategoriaTerreno cat = tiles[x][y].resolverCategoriaTerreno();
        if (cat == CategoriaTerreno.CHAO && efeitosBase[x][y] != null && !efeitosBase[x][y].isEmpty()) {
            return CategoriaTerreno.CHAO_ESPECIAL;
        }
        return cat == CategoriaTerreno.SOBREPOSICAO ? CategoriaTerreno.CHAO : cat;
    }

    public List<EfeitoInstance> getEfeitosBase(int x, int y) {
        if (!contem(x, y) || efeitosBase[x][y] == null) return List.of();
        return List.copyOf(efeitosBase[x][y]);
    }

    public List<EfeitoInstance> getSobreposicoes(int x, int y) {
        if (!contem(x, y) || sobreposicoes[x][y] == null) return List.of();
        return List.copyOf(sobreposicoes[x][y]);
    }

    /** Retorna todos os efeitos ativos na célula: propriedades do piso especial + sobreposições empilhadas. */
    public List<EfeitoInstance> getTodosEfeitos(int x, int y) {
        if (!contem(x, y)) return List.of();
        List<EfeitoInstance> todos = new ArrayList<>();
        if (efeitosBase[x][y] != null) todos.addAll(efeitosBase[x][y]);
        if (sobreposicoes[x][y] != null) todos.addAll(sobreposicoes[x][y]);
        return todos;
    }

    // Matrizes de leitura para os algoritmos legados. Mutações pertencem aos métodos abaixo.
    public boolean[][] paredesParaConsulta() { return paredes; }
    public TipoTerreno[][] terrenosParaConsulta() { return terrenos; }
    public EfeitoInstance[][] efeitosParaConsulta() { return efeitos; }
    public List<String> getMarcas(int x, int y) { return marcas.getOrDefault(new CoordenadaMapa(x, y), List.of()); }
    public void observar(Consumer<CoordenadaMapa> ouvinte) { ouvintes.add(ouvinte); }
    public void desobservar(Consumer<CoordenadaMapa> ouvinte) { ouvintes.remove(ouvinte); }

    public void carregar(TileDefinition[][] matriz, TileDefinition padrao) {
        carregar(matriz, padrao, null);
    }

    @SuppressWarnings("unchecked")
    public void carregar(TileDefinition[][] matriz, TileDefinition padrao, MapaSalas salas) {
        Objects.requireNonNull(padrao, "Tile padrão ausente");
        if (matriz == null || matriz.length == 0 || matriz[0] == null || matriz[0].length == 0)
            throw new IllegalArgumentException("Mapa vazio");
        int largura = matriz.length, altura = matriz[0].length;
        for (TileDefinition[] coluna : matriz)
            if (coluna == null || coluna.length != altura) throw new IllegalArgumentException("Mapa irregular");
        this.salas = salas;
        tiles = new TileDefinition[largura][altura];
        paredes = new boolean[largura][altura];
        terrenos = new TipoTerreno[largura][altura];
        efeitos = new EfeitoInstance[largura][altura];
        efeitosBase = new List[largura][altura];
        sobreposicoes = new List[largura][altura];
        carvaoAceso = new boolean[largura][altura];
        paredeHp = new int[largura][altura];
        marcas.clear();
        for (int x = 0; x < largura; x++) for (int y = 0; y < altura; y++) {
            efeitosBase[x][y] = new ArrayList<>();
            sobreposicoes[x][y] = new ArrayList<>();
            atribuirTile(x, y, matriz[x][y] == null ? padrao : matriz[x][y]);
        }
        notificar(null);
    }

    /** Conserva células existentes, inclusive efeitos temporários e HP. Publica uma única mudança de tamanho. */
    public void expandir(TileDefinition[][] matriz, int dx, int dy, Set<CoordenadaMapa> novas) {
        if (dx < 0 || dy < 0 || dx + getLargura() > matriz.length || dy + getAltura() > matriz[0].length)
            throw new IllegalArgumentException("Expansão não contém a grade anterior");
        EstadoMapa destino = new EstadoMapa();
        destino.carregar(matriz, TileRegistry.getInstance().getDefault());
        for (int x = 0; x < getLargura(); x++) for (int y = 0; y < getAltura(); y++) {
            int nx = x + dx, ny = y + dy;
            var ponto = new CoordenadaMapa(nx, ny);
            if (novas.contains(ponto)) continue;
            destino.tiles[nx][ny] = tiles[x][y];
            destino.terrenos[nx][ny] = terrenos[x][y];
            destino.paredes[nx][ny] = paredes[x][y];
            destino.paredeHp[nx][ny] = paredeHp[x][y];
            destino.efeitos[nx][ny] = efeitos[x][y];
            destino.efeitosBase[nx][ny] = efeitosBase[x][y];
            destino.sobreposicoes[nx][ny] = sobreposicoes[x][y];
            destino.carvaoAceso[nx][ny] = carvaoAceso[x][y];
            var marcasAntigas = getMarcas(x, y);
            if (!marcasAntigas.isEmpty()) destino.marcas.put(ponto, marcasAntigas);
        }
        tiles = destino.tiles;
        terrenos = destino.terrenos;
        paredes = destino.paredes;
        paredeHp = destino.paredeHp;
        efeitos = destino.efeitos;
        efeitosBase = destino.efeitosBase;
        sobreposicoes = destino.sobreposicoes;
        carvaoAceso = destino.carvaoAceso;
        marcas.clear();
        marcas.putAll(destino.marcas);
        notificar(null);
    }

    private void atribuirTile(int x, int y, TileDefinition tile) {
        if (tile.resolverCategoriaTerreno() == CategoriaTerreno.SOBREPOSICAO) {
            TileDefinition fallback = TileRegistry.getInstance().getDefault();
            if (tiles[x][y] == null && fallback != null) {
                atribuirTileBase(x, y, fallback);
            }
            for (TileDefinition.EffectConfig cfg : tile.getAllEffects()) {
                adicionarSobreposicaoInterno(x, y, criarEfeitoDeConfig(cfg));
            }
            sincronizarEfeitoPrincipal(x, y);
            return;
        }
        atribuirTileBase(x, y, tile);
    }

    private void atribuirTileBase(int x, int y, TileDefinition tile) {
        tiles[x][y] = tile;
        boolean ehParede = tile.isParedeTile() || !tile.isWalkable();
        paredes[x][y] = ehParede;
        terrenos[x][y] = resolverTipoTerreno(tile);
        paredeHp[x][y] = ehParede ? Math.max(1, tile.getHp()) : 0;
        carvaoAceso[x][y] = false;
        if (efeitosBase[x][y] == null) efeitosBase[x][y] = new ArrayList<>();
        else efeitosBase[x][y].clear();
        if (sobreposicoes[x][y] == null) sobreposicoes[x][y] = new ArrayList<>();
        if (ehParede) {
            sobreposicoes[x][y].clear();
        }
        for (TileDefinition.EffectConfig config : tile.getAllEffects()) {
            EfeitoInstance efeito = criarEfeitoDeConfig(config);
            if (efeito != null) {
                efeitosBase[x][y].add(efeito);
            }
        }
        sincronizarEfeitoPrincipal(x, y);
    }

    private TipoTerreno resolverTipoTerreno(TileDefinition tile) {
        if (tile == null || tile.getTerrainType() == null || tile.getTerrainType().isBlank()) {
            return TipoTerreno.PADRAO;
        }
        try {
            return TipoTerreno.valueOf(tile.getTerrainType().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return TipoTerreno.PADRAO;
        }
    }

    private EfeitoInstance criarEfeitoDeConfig(TileDefinition.EffectConfig config) {
        if (config == null || config.getTipo() == null || config.getTipo().isBlank()) return null;
        EfeitoInstance efeito = new EfeitoInstance(
                TipoEfeitoSolo.valueOf(config.getTipo().trim().toUpperCase()),
                config.getDuracao(), config.getDano(), null);
        efeito.setPermanente(config.isPermanente());
        return efeito;
    }

    public void aplicarTile(int x, int y, TileDefinition tile) {
        if (foraDasSalas(x,y)) return;
        aplicarExpansao(x, y, tile);
    }

    public void aplicarExpansao(int x, int y, TileDefinition tile) {
        if (!contem(x, y) || tile == null) return;
        atribuirTile(x, y, tile);
        notificar(new CoordenadaMapa(x, y));
    }

    public void definirParedeHp(int x, int y, int hp) {
        if (!contem(x, y)) return;
        paredeHp[x][y] = Math.max(0, hp);
    }

    public void definirEfeito(int x, int y, EfeitoInstance efeito) {
        if (!contem(x, y)) return;
        if (efeito == null) {
            if (sobreposicoes[x][y] != null) {
                sobreposicoes[x][y].clear();
            }
            sincronizarEfeitoPrincipal(x, y);
            notificar(new CoordenadaMapa(x, y));
            return;
        }
        adicionarSobreposicao(x, y, efeito);
    }

    public void adicionarSobreposicao(int x, int y, EfeitoInstance novoEfeito) {
        if (!contem(x, y) || novoEfeito == null) return;
        if (isParede(x, y) || terrenos[x][y] == TipoTerreno.SAIDA) return;
        if (adicionarSobreposicaoInterno(x, y, novoEfeito)) {
            sincronizarEfeitoPrincipal(x, y);
            notificar(new CoordenadaMapa(x, y));
        }
    }

    private boolean adicionarSobreposicaoInterno(int x, int y, EfeitoInstance novoEfeito) {
        if (novoEfeito == null || isParede(x, y) || terrenos[x][y] == TipoTerreno.SAIDA) {
            return false;
        }
        if (novoEfeito.getTipo() == TipoEfeitoSolo.FOGO && terrenos[x][y] == TipoTerreno.CARVAO) {
            boolean jaEstavaAceso = carvaoAceso[x][y];
            carvaoAceso[x][y] = true;
            EfeitoInstance fogoBase = efeitosBase[x][y].stream()
                    .filter(e -> e.getTipo() == TipoEfeitoSolo.FOGO)
                    .findFirst().orElse(null);
            if (fogoBase == null) {
                EfeitoInstance permanente = novoEfeito.copiar();
                permanente.setPermanente(true);
                efeitosBase[x][y].add(permanente);
                return true;
            }
            if (novoEfeito.getDanoPorTick() > fogoBase.getDanoPorTick()) {
                fogoBase.setDanoPorTick(novoEfeito.getDanoPorTick());
            }
            if (novoEfeito.getCriador() != null) {
                fogoBase.setCriador(novoEfeito.getCriador());
            }
            return !jaEstavaAceso;
        }

        if (sobreposicoes[x][y] == null) {
            sobreposicoes[x][y] = new ArrayList<>();
        }
        for (EfeitoInstance existente : sobreposicoes[x][y]) {
            if (existente.getTipo() == novoEfeito.getTipo()) {
                if (novoEfeito.isPermanente()) {
                    existente.setPermanente(true);
                }
                if (novoEfeito.getDuracaoTU() > existente.getDuracaoTU()) {
                    existente.setDuracaoTU(novoEfeito.getDuracaoTU());
                }
                if (novoEfeito.getDanoPorTick() > existente.getDanoPorTick()) {
                    existente.setDanoPorTick(novoEfeito.getDanoPorTick());
                }
                if (novoEfeito.getCriador() != null) {
                    existente.setCriador(novoEfeito.getCriador());
                }
                return true;
            }
        }
        sobreposicoes[x][y].add(novoEfeito);
        return true;
    }

    public void limparSobreposicoes(int x, int y) {
        if (!contem(x, y) || sobreposicoes[x][y] == null || sobreposicoes[x][y].isEmpty()) return;
        sobreposicoes[x][y].clear();
        sincronizarEfeitoPrincipal(x, y);
        notificar(new CoordenadaMapa(x, y));
    }

    /** Remove sobreposições da célula que correspondam ao predicado informado e notifica ouvintes. */
    public boolean removerSobreposicao(int x, int y, Predicate<EfeitoInstance> filtro) {
        if (!contem(x, y) || filtro == null || sobreposicoes[x][y] == null || sobreposicoes[x][y].isEmpty()) {
            return false;
        }
        boolean removeu = sobreposicoes[x][y].removeIf(ef -> ef != null && filtro.test(ef));
        if (removeu) {
            sincronizarEfeitoPrincipal(x, y);
            notificar(new CoordenadaMapa(x, y));
        }
        return removeu;
    }

    public boolean avancarTempoSobreposicoes(int x, int y, int tempoDecorrido) {
        if (!contem(x, y) || sobreposicoes[x][y] == null || sobreposicoes[x][y].isEmpty()) return false;
        boolean expirouAlgum = false;
        Iterator<EfeitoInstance> it = sobreposicoes[x][y].iterator();
        while (it.hasNext()) {
            EfeitoInstance ef = it.next();
            if (!ef.isPermanente()) {
                ef.reduzirDuracao(tempoDecorrido);
                if (ef.expirou()) {
                    it.remove();
                    expirouAlgum = true;
                }
            }
        }
        if (expirouAlgum) {
            sincronizarEfeitoPrincipal(x, y);
            notificar(new CoordenadaMapa(x, y));
        }
        return expirouAlgum;
    }

    private void sincronizarEfeitoPrincipal(int x, int y) {
        if (sobreposicoes[x][y] != null && !sobreposicoes[x][y].isEmpty()) {
            efeitos[x][y] = sobreposicoes[x][y].get(sobreposicoes[x][y].size() - 1);
        } else if (efeitosBase[x][y] != null && !efeitosBase[x][y].isEmpty()) {
            efeitos[x][y] = efeitosBase[x][y].get(0);
        } else {
            efeitos[x][y] = null;
        }
    }

    public void definirBloqueio(int x, int y, boolean bloqueado) {
        if (!contem(x, y) || foraDasSalas(x,y) || paredes[x][y] == bloqueado) return;
        paredes[x][y] = bloqueado;
        notificar(new CoordenadaMapa(x, y));
    }

    public void definirMarcas(int x, int y, Collection<String> valores) {
        if (!contem(x, y)) return;
        List<String> copia = List.copyOf(new LinkedHashSet<>(valores));
        CoordenadaMapa coordenada = new CoordenadaMapa(x, y);
        if (getMarcas(x, y).equals(copia)) return;
        if (copia.isEmpty()) marcas.remove(coordenada); else marcas.put(coordenada, copia);
        notificar(coordenada);
    }

    private void notificar(CoordenadaMapa coordenada) {
        versao++;
        for (Consumer<CoordenadaMapa> ouvinte : List.copyOf(ouvintes)) ouvinte.accept(coordenada);
    }
}
