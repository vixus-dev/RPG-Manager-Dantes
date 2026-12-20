package br.com.dantesrpg.model.map.persistence;

import java.util.ArrayList;
import java.util.List;
import br.com.dantesrpg.model.map.generation.salas.MapaSalas;
import br.com.dantesrpg.model.map.generation.salas.Encontros;

public class MapMetadata {
    // Ausentes nos presets antigos. O mapa descreve a geometria, os encontros guardam a partida.
    public MapaSalas salas;
    public Encontros encontros;
    public List<PosicaoJogador> equipe;
    public record PosicaoJogador(String nome, int x, int y, int tu) {}

    // Opcional: preserva pintura de terrenos sem alterar o formato dos mapas antigos.
    private List<TileData> tiles = new ArrayList<>();
    public List<TileData> getTiles() { return tiles == null ? List.of() : tiles; }
    public void adicionarTile(int x,int y,String id) { tiles.add(new TileData(x,y,id)); }
    public record TileData(int x,int y,String id) { }

	private List<Ponto> paredes = new ArrayList<>();
	private List<Ponto> saidas = new ArrayList<>();
	private List<ObjetoData> objetos = new ArrayList<>();
	private List<InimigoSpawn> inimigos = new ArrayList<>();

	public List<Ponto> getParedes() {
		return paredes;
	}

	public List<Ponto> getSaidas() {
		return saidas;
	}

	public List<ObjetoData> getObjetos() {
		return objetos;
	}

	public List<InimigoSpawn> getInimigos() {
		return inimigos;
	}

	// --- Classes Internas Auxiliares ---

	public static class Ponto {
		public int x, y;
		public Integer hp;

		public Ponto(int x, int y) {
			this.x = x;
			this.y = y;
		}

		public Ponto(int x, int y, Integer hp) {
			this.x = x;
			this.y = y;
			this.hp = hp;
		}
	}

	public static class ObjetoData {
		public int x, y;
		public int hp;

		public ObjetoData(int x, int y, int hp) {
			this.x = x;
			this.y = y;
			this.hp = hp;
		}
	}

	public static class InimigoSpawn {
		public int x, y;
		public String idMonstro;
		public Integer salaId;
		public Integer tu;
		public Double vida;
		public Double mana;

		public InimigoSpawn(int x, int y, String id) {
			this.x = x;
			this.y = y;
			this.idMonstro = id;
		}
	}
}