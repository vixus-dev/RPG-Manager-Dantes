package br.com.dantesrpg.model.map;

import br.com.dantesrpg.model.Personagem;

public class TerrainData {

	public enum CategoriaTerreno {
		CHAO, CHAO_ESPECIAL, SOBREPOSICAO, PAREDE
	}

	public enum TipoTerreno {
		PADRAO, PAREDE, CARVAO, OBJETO, SAIDA, LAVA, SANGUE, ACIDO, AGUA;

		public boolean isParede() {
			return this == PAREDE || this == OBJETO;
		}

		public CategoriaTerreno getCategoriaPadrao() {
			if (isParede()) {
				return CategoriaTerreno.PAREDE;
			}
			return switch (this) {
			case CARVAO, LAVA, SANGUE, ACIDO, AGUA -> CategoriaTerreno.CHAO_ESPECIAL;
			default -> CategoriaTerreno.CHAO;
			};
		}
	}

	public enum TipoEfeitoSolo {
		FOGO, FOGO_AMALDICOADO, ACIDO, GAS, ELETRICIDADE, PORTAL, SANGUE, AREIA, AGUAPESADA, AGUA_PROFUNDA, VENENO, NEVE
	}

	public static class EfeitoInstance {
		private TipoEfeitoSolo tipo;
		private int duracaoTU;
		private int danoPorTick;
		private Personagem criador;
		private boolean permanente;

		public EfeitoInstance(TipoEfeitoSolo tipo, int duracaoTU, int danoPorTick, Personagem criador) {
			this.tipo = tipo;
			this.duracaoTU = duracaoTU;
			this.danoPorTick = danoPorTick;
			this.criador = criador;
			this.permanente = false;
		}

		public EfeitoInstance copiar() {
			EfeitoInstance copia = new EfeitoInstance(tipo, duracaoTU, danoPorTick, criador);
			copia.setPermanente(permanente);
			return copia;
		}

		public void reduzirDuracao(int custo) {
			if (!permanente) {
				this.duracaoTU -= custo;
			}
		}

		public boolean expirou() {
			return !permanente && duracaoTU <= 0;
		}

		public TipoEfeitoSolo getTipo() {
			return tipo;
		}

		public int getDuracaoTU() {
			return duracaoTU;
		}

		public void setDuracaoTU(int duracaoTU) {
			this.duracaoTU = duracaoTU;
		}

		public int getDanoPorTick() {
			return danoPorTick;
		}

		public void setDanoPorTick(int danoPorTick) {
			this.danoPorTick = danoPorTick;
		}

		public Personagem getCriador() {
			return criador;
		}

		public void setCriador(Personagem criador) {
			this.criador = criador;
		}

		public void setPermanente(boolean p) {
			this.permanente = p;
		}

		public boolean isPermanente() {
			return permanente;
		}
	}
}
