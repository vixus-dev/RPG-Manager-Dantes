package br.com.dantesrpg.model.map.generation;

import br.com.dantesrpg.model.map.TileDefinition;

import java.util.Random;

public class MapGenerator {
	public static final String BIOMA_CAVERNA_DE_GELO = "Caverna de Gelo";

	public static TileDefinition[][] gerarMapaProcedural(int largura, int altura, String bioma, String densidadeStr) {
		TileDefinition[][] mapa = new TileDefinition[largura][altura];
		Random rand = new Random();
		PaletaBioma paleta = PaletaBioma.resolver(bioma);

		if (paleta.iraExterno()) {
			TileDefinition tileAreia = paleta.piso();
			TileDefinition tileAgua = paleta.efeito();
			boolean dividirVertical = rand.nextBoolean();
			double percentualCorte = 0.45 + rand.nextDouble() * 0.10; // 45% a 55%
			boolean areiaPrimeiraMetade = rand.nextBoolean();
			int limiteCorte = (int) (dividirVertical ? (largura * percentualCorte) : (altura * percentualCorte));
			for (int x = 0; x < largura; x++) {
				for (int y = 0; y < altura; y++) {
					if (x == 0 || y == 0 || x == largura - 1 || y == altura - 1) {
						mapa[x][y] = paleta.parede();
					} else {
						boolean isPrimeiraMetade = dividirVertical ? (x < limiteCorte) : (y < limiteCorte);
						if (isPrimeiraMetade) {
							mapa[x][y] = areiaPrimeiraMetade ? tileAreia : tileAgua;
						} else {
							mapa[x][y] = areiaPrimeiraMetade ? tileAgua : tileAreia;
						}
					}
				}
			}
			// Limpa o centro do mapa para spawn seguro dos personagens
			int meioX = largura / 2;
			int meioY = altura / 2;
			for (int i = -1; i <= 1; i++) {
				for (int j = -1; j <= 1; j++) {
					if (meioX + i > 0 && meioX + i < largura - 1 && meioY + j > 0 && meioY + j < altura - 1) {
						mapa[meioX + i][meioY + j] = tileAreia;
					}
				}
			}
			return mapa;
		}

		double densidade = 0.10;
		
		if ("Baixa".equals(densidadeStr)) {
			densidade = 0.05;
		} else if ("Alta".equals(densidadeStr)) {
			densidade = 0.30;
		}

		TileDefinition chaoBase = paleta.piso();
		TileDefinition chaoSec = paleta.secundario();
		TileDefinition parede = paleta.parede();
		TileDefinition efeito = paleta.efeito();

		for (int x = 0; x < largura; x++) {
			for (int y = 0; y < altura; y++) {
				// Paredes da borda
				if (x == 0 || y == 0 || x == largura - 1 || y == altura - 1) {
					mapa[x][y] = (parede != null) ? parede : chaoBase;
				} else {
					// Preenchimento interno
					double r = rand.nextDouble();
					if (r < densidade) {
						mapa[x][y] = parede != null ? parede : chaoBase;
					} else if (r < densidade + 0.10 && efeito != null) {
						mapa[x][y] = efeito;
					} else if (r < densidade + 0.30) {
						mapa[x][y] = chaoSec;
					} else {
						mapa[x][y] = chaoBase;
					}
				}
			}
		}

		// Limpa o centro do mapa para spawn seguro dos personagens
		int meioX = largura / 2;
		int meioY = altura / 2;
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				if (meioX + i > 0 && meioX + i < largura - 1 && meioY + j > 0 && meioY + j < altura - 1) {
					mapa[meioX + i][meioY + j] = chaoBase;
				}
			}
		}

		return mapa;
	}
}
