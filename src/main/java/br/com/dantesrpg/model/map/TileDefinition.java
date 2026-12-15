package br.com.dantesrpg.model.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * POJO que representa a definição de um tipo de tile/bloco do mapa.
 * Deserializado diretamente do tile_registry.json via Gson.
 */
public class TileDefinition {

	private String id;
	private String name;
	private String cssClass;
	private RGBColor rgb;
	private String terrainType;
	private String terrainCategory;
	private boolean walkable;
	private boolean wall;
	private int hp;
	private String category;
	private String texturePath;
	private EffectConfig effect;
	private List<EffectConfig> effects;

	// --- Getters ---

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getCssClass() {
		return cssClass;
	}

	public RGBColor getRgb() {
		return rgb;
	}

	public String getTerrainType() {
		return terrainType;
	}

	public String getTerrainCategory() {
		return terrainCategory;
	}

	public boolean isWalkable() {
		return walkable;
	}

	public boolean isWall() {
		return wall;
	}

	public int getHp() {
		if (hp > 0) {
			return hp;
		}
		return isParedeTile() ? 50 : 0;
	}

	public String getCategory() {
		return category;
	}

	public String getTexturePath() {
		return texturePath;
	}

	public EffectConfig getEffect() {
		return effect;
	}

	public List<EffectConfig> getEffects() {
		return effects == null ? List.of() : Collections.unmodifiableList(effects);
	}

	/** Retorna todos os efeitos configurados para este tile (campo singular e lista). */
	public List<EffectConfig> getAllEffects() {
		List<EffectConfig> lista = new ArrayList<>();
		if (effect != null) {
			lista.add(effect);
		}
		if (effects != null) {
			for (EffectConfig cfg : effects) {
				if (cfg != null) {
					lista.add(cfg);
				}
			}
		}
		return Collections.unmodifiableList(lista);
	}

	/** Resolve a categoria semântica de terreno (CHAO, CHAO_ESPECIAL, SOBREPOSICAO, PAREDE). */
	public TerrainData.CategoriaTerreno resolverCategoriaTerreno() {
		if (terrainCategory != null && !terrainCategory.isBlank()) {
			try {
				return TerrainData.CategoriaTerreno.valueOf(terrainCategory.trim().toUpperCase());
			} catch (IllegalArgumentException ignored) {
			}
		}
		if (wall || !walkable || "PAREDE".equalsIgnoreCase(terrainType) || "OBJETO".equalsIgnoreCase(terrainType)) {
			return TerrainData.CategoriaTerreno.PAREDE;
		}
		if ("Sobreposição".equalsIgnoreCase(category) || "SOBREPOSICAO".equalsIgnoreCase(category)) {
			return TerrainData.CategoriaTerreno.SOBREPOSICAO;
		}
		if (!getAllEffects().isEmpty()) {
			return TerrainData.CategoriaTerreno.CHAO_ESPECIAL;
		}
		if (terrainType != null && !terrainType.isBlank()) {
			try {
				return TerrainData.TipoTerreno.valueOf(terrainType.trim().toUpperCase()).getCategoriaPadrao();
			} catch (IllegalArgumentException ignored) {
			}
		}
		return TerrainData.CategoriaTerreno.CHAO;
	}

	public boolean isParedeTile() {
		return resolverCategoriaTerreno() == TerrainData.CategoriaTerreno.PAREDE;
	}

	/**
	 * Retorna a chave RGB codificada como int único para lookups O(1).
	 * Formato: (r << 16) | (g << 8) | b
	 */
	public int getRgbKey() {
		if (rgb == null) return 0;
		return (rgb.r << 16) | (rgb.g << 8) | rgb.b;
	}

	@Override
	public String toString() {
		return "TileDefinition{id='" + id + "', name='" + name + "', css='" + cssClass + "'}";
	}

	// --- Classes Internas ---

	public static class RGBColor {
		public int r, g, b;

		public RGBColor() {}

		public RGBColor(int r, int g, int b) {
			this.r = r;
			this.g = g;
			this.b = b;
		}

		@Override
		public String toString() {
			return "RGB(" + r + "," + g + "," + b + ")";
		}
	}

	public static class EffectConfig {
		private String tipo;
		private int duracao;
		private int dano;
		private boolean permanente;

		public String getTipo() {
			return tipo;
		}

		public int getDuracao() {
			return duracao;
		}

		public int getDano() {
			return dano;
		}

		public boolean isPermanente() {
			return permanente;
		}
	}
}
