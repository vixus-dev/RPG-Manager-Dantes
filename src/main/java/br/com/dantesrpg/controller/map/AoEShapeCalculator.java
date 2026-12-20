package br.com.dantesrpg.controller.map;

import br.com.dantesrpg.model.Habilidade;
import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.combat.AreaAtaque;
import br.com.dantesrpg.model.combat.DomainManager;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.enums.TipoAlvo;
import br.com.dantesrpg.model.map.Dominio;
import br.com.dantesrpg.model.map.CoordenadaMapa;


import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Algoritmos puros de cálculo de alcance, AoE e linha de visão para o mapa de combate.
 * Extraído de MapController para isolar lógica de geometria e pathfinding da UI.
 * Não aplica CSS nem modifica estado visual — retorna conjuntos de células/personagens.
 */
public class AoEShapeCalculator {

	private final boolean[][] paredesGrid;
	private final int largura;
	private final int altura;
	private final BiFunction<Integer, Integer, Personagem> personagemLocator;
	private final Supplier<List<Personagem>> combatentesSupplier;

	public AoEShapeCalculator(boolean[][] paredesGrid,
			int largura, int altura,
			BiFunction<Integer, Integer, Personagem> personagemLocator,
			Supplier<List<Personagem>> combatentesSupplier) {
		this.paredesGrid = paredesGrid;
		this.largura = largura;
		this.altura = altura;
		this.personagemLocator = personagemLocator;
		this.combatentesSupplier = combatentesSupplier;
	}

	// ========== ALCANCE DE MOVIMENTO (BFS — bloqueia em paredes e objetos) ==========

	/**
	 * Calcula as células alcançáveis via movimento (BFS ortogonal, respeita domínios).
	 * Não aplica CSS — o chamador é responsável por estilizar as células retornadas.
	 */
	public Set<CoordenadaMapa> calcularCelulasMovimento(int startX, int startY, int maxDist,
			Map<String, Dominio> dominiosAtivos) {
		Set<CoordenadaMapa> resultado = new HashSet<>();
		if (maxDist <= 0 || !dentroDoGrid(startX, startY)) return resultado;

		Queue<CoordenadaMapa> fila = new LinkedList<>();
		int[][] distancias = new int[largura][altura];
		for (int i = 0; i < largura; i++) java.util.Arrays.fill(distancias[i], -1);

		fila.add(new CoordenadaMapa(startX, startY));
		distancias[startX][startY] = 0;
		int[] dx = {0, 0, 1, -1};
		int[] dy = {1, -1, 0, 0};

		while (!fila.isEmpty()) {
			CoordenadaMapa atual = fila.poll();
			int x = atual.x();
			int y = atual.y();
			if (distancias[x][y] + 1 > maxDist) continue;

			for (int i = 0; i < 4; i++) {
				int novoX = x + dx[i];
				int novoY = y + dy[i];
				if (novoX < 0 || novoX >= largura || novoY < 0 || novoY >= altura) continue;

				boolean bloqueadoPorDominio = false;
				for (Dominio dom : dominiosAtivos.values()) {
					if (dom.bloqueiaMovimento(x, y, novoX, novoY)) {
						bloqueadoPorDominio = true;
						break;
					}
				}
				if (bloqueadoPorDominio) continue;

				if (!paredesGrid[novoX][novoY] && distancias[novoX][novoY] == -1) {
					distancias[novoX][novoY] = distancias[x][y] + 1;
					fila.add(new CoordenadaMapa(novoX, novoY));
					resultado.add(new CoordenadaMapa(novoX, novoY));
				}
			}
		}
		return resultado;
	}

	// ========== ALCANCE DE ATAQUE (LoS — permite mirar em objetos) ==========

	/**
	 * Calcula as células atacáveis com linha de visão (Chebyshev + Bresenham).
	 * Não aplica CSS — o chamador é responsável por estilizar as células retornadas.
	 */
	public Set<CoordenadaMapa> calcularCelulasAtaque(int startX, int startY, int maxDist) {
		return calcularCelulasAtaque(startX, startY, maxDist, Map.of());
	}

	public Set<CoordenadaMapa> calcularCelulasAtaque(int startX, int startY, int maxDist,
			Map<String, Dominio> dominiosAtivos) {
		return calcularCelulasAtaque(startX, startY, maxDist, dominiosAtivos, false);
	}

	public Set<CoordenadaMapa> calcularCelulasAtaqueIgnorandoParedes(int startX, int startY, int maxDist,
			Map<String, Dominio> dominiosAtivos) {
		return calcularCelulasAtaque(startX, startY, maxDist, dominiosAtivos, true);
	}

	private Set<CoordenadaMapa> calcularCelulasAtaque(int startX, int startY, int maxDist,
			Map<String, Dominio> dominiosAtivos, boolean ignorarParedes) {
		Set<CoordenadaMapa> resultado = new HashSet<>();
		if (maxDist <= 0 || !dentroDoGrid(startX, startY)) return resultado;

		for (int y = startY - maxDist; y <= startY + maxDist; y++) {
			for (int x = startX - maxDist; x <= startX + maxDist; x++) {
				if (x < 0 || x >= largura || y < 0 || y >= altura) continue;
				if (x == startX && y == startY) continue;

				boolean isParede = paredesGrid[x][y];
				boolean isObjeto = false;
				if (isParede) {
					Personagem p = personagemLocator.apply(x, y);
					if (p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel) {
						isObjeto = true;
					}
				}
				if (isParede && !isObjeto) continue;

				int dist = Math.max(Math.abs(x - startX), Math.abs(y - startY));
				if (dist > maxDist) continue;

				Collection<Dominio> listaDominios = dominiosAtivos != null ? dominiosAtivos.values() : List.of();
				if (DomainManager.bloqueiaInteracaoEntreCoordenadas(startX, startY, x, y, listaDominios)) {
					Dominio domBarreira = encontrarDominioBarreiraAtacavel(startX, startY, x, y, listaDominios);
					if (domBarreira != null
							&& (ignorarParedes || temLinhaDeVisaoAteBarreira(startX, startY, x, y, domBarreira))) {
						resultado.add(new CoordenadaMapa(x, y));
					}
					continue;
				}

				if (ignorarParedes || temLinhaDeVisao(startX, startY, x, y)) {
					resultado.add(new CoordenadaMapa(x, y));
				}
			}
		}
		return resultado;
	}

	// ========== AoE: ENCONTRAR ALVOS NA FORMA ==========

	public List<Personagem> encontrarAlvosNaForma(int centroX, int centroY, Habilidade habilidade, Personagem ator) {
		return encontrarAlvosNaForma(centroX, centroY, habilidade, ator, Map.of());
	}

	public List<Personagem> encontrarAlvosNaForma(int centroX, int centroY, Habilidade habilidade, Personagem ator,
			Map<String, Dominio> dominiosAtivos) {
		if (habilidade != null && !habilidade.getAreasAtaque().isEmpty()) {
			return new ArrayList<>(multiplicadoresNaForma(centroX, centroY, habilidade, ator, dominiosAtivos).keySet());
		}
		return alvosDaArea(centroX, centroY, habilidade, ator, dominiosAtivos, null);
	}

	/** Um personagem pode ocupar várias células e atravessar mais de uma área no mesmo impacto. */
	public Map<Personagem, Double> multiplicadoresNaForma(int x, int y, Habilidade habilidade, Personagem ator,
			Map<String, Dominio> dominiosAtivos) {
		Map<Personagem, Double> resultado = new LinkedHashMap<>();
		for (AreaAtaque area : habilidade.getAreasAtaque()) {
			List<Personagem> alvos = alvosDaArea(x, y, habilidade, ator, dominiosAtivos, area);
			int limite = area.limiteAlvos() > 0 ? Math.min(alvos.size(), area.limiteAlvos()) : alvos.size();
			for (int i = 0; i < limite; i++) {
				resultado.merge(alvos.get(i), area.multiplicador(), Math::max);
			}
		}
		return resultado;
	}

	private List<Personagem> alvosDaArea(int centroX, int centroY, Habilidade habilidade, Personagem ator,
			Map<String, Dominio> dominiosAtivos, AreaAtaque area) {
		List<Personagem> alvosEncontrados = new ArrayList<>();
		Set<Dominio> barreirasAtingidas = new LinkedHashSet<>();
		Set<CoordenadaMapa> celulasDaForma = calcularFormaInterno(
				centroX, centroY, habilidade, ator, dominiosAtivos, barreirasAtingidas, area);
		Collection<Dominio> listaDominios = (dominiosAtivos != null) ? dominiosAtivos.values() : List.of();

		for (Personagem p : combatentesSupplier.get()) {
			if (p == null) continue;
			boolean alvoValido = p.isAtivoNoCombate();
			if (!alvoValido && p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel) {
				alvoValido = ((br.com.dantesrpg.model.elementos.ObjetoDestrutivel) p).isIntacto();
			}
			if (!alvoValido) continue;
			if (!br.com.dantesrpg.model.combat.DomainManager.podemInteragir(ator, p, listaDominios)) continue;

			if (personagemIntersecaForma(p, celulasDaForma)) {
				boolean isAliado = p.getFaccao().equals(ator.getFaccao());
				if (p == ator && !habilidade.afetaSiMesmo()) continue;
				if (isAliado && !habilidade.afetaAliados()) continue;
				if (!isAliado && !habilidade.afetaInimigos() && !p.getFaccao().equals("OBJETO")) continue;
				if (ator.isClone() && p.isClone()) {
					if (ator.getCriador() == p.getCriador()) continue;
				}
				alvosEncontrados.add(p);
			}
		}

		if (habilidade != null && habilidade.afetaInimigos()) {
			for (Dominio domBarreira : barreirasAtingidas) {
				if (domBarreira != null && domBarreira.possuiBarreiraAtiva()) {
					BarreiraDominio barreiraAlvo = domBarreira.getBarreiraAlvo();
					if (barreiraAlvo != null && DomainManager.podemInteragir(ator, barreiraAlvo, listaDominios)) {
						alvosEncontrados.add(barreiraAlvo);
					}
				}
			}
		}
		return alvosEncontrados;
	}

	public Set<CoordenadaMapa> calcularForma(int centroX, int centroY, Habilidade habilidade, Personagem ator) {
		return calcularForma(centroX, centroY, habilidade, ator, Map.of());
	}

	public Set<CoordenadaMapa> calcularForma(int centroX, int centroY, Habilidade habilidade, Personagem ator,
			Map<String, Dominio> dominiosAtivos) {
		if (habilidade == null || habilidade.getAreasAtaque().isEmpty()) {
			return calcularFormaInterno(centroX, centroY, habilidade, ator, dominiosAtivos, null, null);
		}
		Set<CoordenadaMapa> uniao = new LinkedHashSet<>();
		for (AreaAtaque area : habilidade.getAreasAtaque()) {
			uniao.addAll(calcularFormaInterno(centroX, centroY, habilidade, ator, dominiosAtivos, null, area));
		}
		return uniao;
	}

	private Set<CoordenadaMapa> calcularFormaInterno(int centroX, int centroY, Habilidade habilidade, Personagem ator,
			Map<String, Dominio> dominiosAtivos, Set<Dominio> barreirasAtingidas, AreaAtaque area) {
		if (habilidade == null || ator == null) return Set.of();
		boolean atravessaParedes = habilidade.ignoraParedes();
		TipoAlvo tipo = area == null ? habilidade.getTipoAlvoEfetivo() : area.tipoAlvo();
		int tamanhoArea = area == null ? habilidade.getTamanhoArea() : area.tamanhoArea();
		int alcance = area == null ? habilidade.getAlcanceEfetivo(ator) : area.alcance() + habilidade.getBonusAlcance(ator);
		// Cone e linha partem do ator. Para círculos e quadrados o próprio epicentro deve estar no alcance.
		if (area != null && (tipo == TipoAlvo.AREA_CIRCULAR || tipo == TipoAlvo.AREA_QUADRADA)
				&& Math.max(Math.abs(centroX - ator.getPosX()), Math.abs(centroY - ator.getPosY())) > alcance) {
			return Set.of();
		}

		Set<CoordenadaMapa> celulasDaForma = new HashSet<>();

		if (tipo == TipoAlvo.AREA) {
			int raio = tamanhoArea / 2;
			double pxCenter = ator.getPosX() + (ator.getTamanhoX() - 1) / 2.0;
			double pyCenter = ator.getPosY() + (ator.getTamanhoY() - 1) / 2.0;
			int pxInt = (int) Math.round(pxCenter);
			int pyInt = (int) Math.round(pyCenter);
			
			for (int y = pyInt - raio; y <= pyInt + raio; y++) {
				for (int x = pxInt - raio; x <= pxInt + raio; x++) {
					if (Math.abs(x - pxInt) + Math.abs(y - pyInt) <= raio) {
						coletarCelula(x, y, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas);
					}
				}
			}
		} else if (tipo == TipoAlvo.AREA_CIRCULAR) {
			int raio = tamanhoArea / 2;
			for (int y = centroY - raio; y <= centroY + raio; y++) {
				for (int x = centroX - raio; x <= centroX + raio; x++) {
					if (Math.abs(x - centroX) + Math.abs(y - centroY) <= raio) {
						coletarCelula(x, y, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas);
					}
				}
			}
		} else if (tipo == TipoAlvo.AREA_QUADRADA) {
			int raio = (tamanhoArea - 1) / 2;
			for (int y = centroY - raio; y <= centroY + raio; y++) {
				for (int x = centroX - raio; x <= centroX + raio; x++) {
					coletarCelula(x, y, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas);
				}
			}
		} else if (tipo == TipoAlvo.LINHA) {
			int comprimento = alcance;
			int larguraLinha = Math.max(1, tamanhoArea);
			int inicioLargura = -(larguraLinha / 2);
			int fimLargura = inicioLargura + larguraLinha - 1;
			double pxCenter = ator.getPosX() + (ator.getTamanhoX() - 1) / 2.0;
			double pyCenter = ator.getPosY() + (ator.getTamanhoY() - 1) / 2.0;
			int pxInt = (int) Math.round(pxCenter);
			int pyInt = (int) Math.round(pyCenter);

			double angulo = Math.atan2(centroY - pyCenter, centroX - pxCenter);
			if (angulo < 0) angulo += 2 * Math.PI;
			int setor = (int) Math.round(angulo / (Math.PI / 4)) % 8;

			int[][] direcoes = {
				{ 1,  0}, { 1,  1}, { 0,  1}, {-1,  1},
				{-1,  0}, {-1, -1}, { 0, -1}, { 1, -1}
			};
			int dirX = direcoes[setor][0];
			int dirY = direcoes[setor][1];
			boolean isDiagonal = (dirX != 0 && dirY != 0);

			for (int i = 1; i <= comprimento; i++) {
				int baseX = pxInt + (i * dirX);
				int baseY = pyInt + (i * dirY);
				boolean bloqueado = false;

				for (int j = inicioLargura; j <= fimLargura; j++) {
					int currentX, currentY;
					if (isDiagonal) {
						currentX = baseX + (j * (-dirY));
						currentY = baseY + (j * dirX);
					} else if (dirX != 0) {
						currentX = baseX;
						currentY = baseY + j;
					} else {
						currentX = baseX + j;
						currentY = baseY;
					}
					boolean bloqueadoPorDominio = (ator != null
							&& DomainManager.bloqueiaInteracaoEntreAtorECoordenada(
									ator, currentX, currentY,
									dominiosAtivos != null ? dominiosAtivos.values() : List.of()));
					if (bloqueadoPorDominio) {
						Dominio domBarreira = encontrarDominioBarreiraAtacavel(
								ator, currentX, currentY, dominiosAtivos != null ? dominiosAtivos.values() : List.of());
						if (domBarreira != null) {
							celulasDaForma.add(new CoordenadaMapa(currentX, currentY));
							if (barreirasAtingidas != null) {
								barreirasAtingidas.add(domBarreira);
							}
						}
						bloqueado = true;
						break;
					}
					if (!coletarCelula(currentX, currentY, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas)
							&& !atravessaParedes) {
						bloqueado = true;
						break;
					}
				}
				if (bloqueado) break;
			}
		} else if (tipo == TipoAlvo.CONE) {
			double anguloHabilidadeMetade = Math.toRadians((area == null ? habilidade.getAnguloCone() : area.anguloGraus()) / 2.0);
			double pxCenter = ator.getPosX() + (ator.getTamanhoX() - 1) / 2.0;
			double pyCenter = ator.getPosY() + (ator.getTamanhoY() - 1) / 2.0;
			int pxInt = (int) Math.round(pxCenter);
			int pyInt = (int) Math.round(pyCenter);
			double anguloCentralMouse = Math.atan2(centroY - pyCenter, centroX - pxCenter);
			List<Integer> desvios = area == null ? habilidade.getAngulosDesvio() : area.angulosDesvio();

			int minY = Math.min(pyInt - alcance - 2, ator.getPosY() - alcance);
			int maxY = Math.max(pyInt + alcance + 2, ator.getPosY() + ator.getTamanhoY() - 1 + alcance);
			int minX = Math.min(pxInt - alcance - 2, ator.getPosX() - alcance);
			int maxX = Math.max(pxInt + alcance + 2, ator.getPosX() + ator.getTamanhoX() - 1 + alcance);
			for (int y = minY; y <= maxY; y++) {
				for (int x = minX; x <= maxX; x++) {
					if (x >= ator.getPosX() && x < ator.getPosX() + ator.getTamanhoX() && y >= ator.getPosY() && y < ator.getPosY() + ator.getTamanhoY()) continue;
					if (!dentroDoGrid(x, y)) continue;
					
					// Calcula a menor distância de Chebyshev até o próprio atacante
					int dx = Math.max(0, Math.max(ator.getPosX() - x, x - (ator.getPosX() + ator.getTamanhoX() - 1)));
					int dy = Math.max(0, Math.max(ator.getPosY() - y, y - (ator.getPosY() + ator.getTamanhoY() - 1)));
					int dist = Math.max(dx, dy);
					if (dist > alcance) continue;

					double anguloCelula = Math.atan2(y - pyCenter, x - pxCenter);
					boolean acertou = false;

					for (int desvioGraus : desvios) {
						double desvioRad = Math.toRadians(desvioGraus);
						double anguloCentralAjustado = anguloCentralMouse + desvioRad;
						double diff = anguloCelula - anguloCentralAjustado;
						if (diff > Math.PI) diff -= (2 * Math.PI);
						if (diff < -Math.PI) diff += (2 * Math.PI);
						if (Math.abs(diff) <= anguloHabilidadeMetade) {
							acertou = true;
							break;
						}
					}
					if (acertou) {
						Dominio domBarreira = encontrarDominioBarreiraAtacavel(
								ator, x, y, dominiosAtivos != null ? dominiosAtivos.values() : List.of());
						if (domBarreira != null) {
							if (atravessaParedes || temLinhaDeVisaoAteBarreira(pxInt, pyInt, x, y, domBarreira)) {
								coletarCelula(x, y, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas);
							}
						} else if (atravessaParedes || temLinhaDeVisao(pxInt, pyInt, x, y)) {
							coletarCelula(x, y, atravessaParedes, celulasDaForma, ator, dominiosAtivos, barreirasAtingidas);
						}
					}
				}
			}
		}

		return celulasDaForma;
	}

	// ========== UTILITÁRIOS ==========

	/** Bresenham line-of-sight check. */
	public boolean temLinhaDeVisao(int x0, int y0, int x1, int y1) {
		if (!dentroDoGrid(x0, y0) || !dentroDoGrid(x1, y1)) return false;
		int dx = Math.abs(x1 - x0);
		int dy = -Math.abs(y1 - y0);
		int sx = (x0 < x1) ? 1 : -1;
		int sy = (y0 < y1) ? 1 : -1;
		int err = dx + dy;
		int currentX = x0;
		int currentY = y0;

		while (true) {
			if ((currentX != x0 || currentY != y0) && paredesGrid[currentX][currentY]) {
				if (currentX == x1 && currentY == y1) return true;
				return false;
			}
			if (currentX == x1 && currentY == y1) break;
			int e2 = 2 * err;
			if (e2 >= dy) {
				if (currentX == x1) break;
				err += dy;
				currentX += sx;
			}
			if (e2 <= dx) {
				if (currentY == y1) break;
				err += dx;
				currentY += sy;
			}
		}
		return true;
	}

	/** BFS distance through walkable terrain (-1 se inalcançável ou parede). */
	public int calcularDistancia(int startX, int startY, int endX, int endY) {
		if (!dentroDoGrid(startX, startY) || !dentroDoGrid(endX, endY) || paredesGrid[endX][endY]) return -1;

		Queue<CoordenadaMapa> fila = new LinkedList<>();
		int[][] distancias = new int[largura][altura];
		for (int i = 0; i < largura; i++) java.util.Arrays.fill(distancias[i], -1);
		fila.add(new CoordenadaMapa(startX, startY));
		distancias[startX][startY] = 0;
		int[] dx = {0, 0, 1, -1};
		int[] dy = {1, -1, 0, 0};

		while (!fila.isEmpty()) {
			CoordenadaMapa atual = fila.poll();
			int x = atual.x();
			int y = atual.y();
			if (x == endX && y == endY) return distancias[x][y];

			for (int i = 0; i < 4; i++) {
				int novoX = x + dx[i];
				int novoY = y + dy[i];
				if (novoX >= 0 && novoX < largura && novoY >= 0 && novoY < altura) {
					if (!paredesGrid[novoX][novoY] && distancias[novoX][novoY] == -1) {
						distancias[novoX][novoY] = distancias[x][y] + 1;
						fila.add(new CoordenadaMapa(novoX, novoY));
					}
				}
			}
		}
		return -1;
	}

	public boolean dentroDoGrid(int x, int y) {
		return x >= 0 && x < largura && y >= 0 && y < altura;
	}

	// ========== PRIVADOS ==========

	private boolean coletarCelula(int x, int y, boolean atravessaParedes, Set<CoordenadaMapa> celulasColetadas,
			Personagem ator, Map<String, Dominio> dominiosAtivos, Set<Dominio> barreirasAtingidas) {
		if (x >= 0 && x < largura && y >= 0 && y < altura) {
			Collection<Dominio> listaDominios = dominiosAtivos != null ? dominiosAtivos.values() : List.of();
			if (ator != null && DomainManager.bloqueiaInteracaoEntreAtorECoordenada(ator, x, y, listaDominios)) {
				Dominio domBarreira = encontrarDominioBarreiraAtacavel(ator, x, y, listaDominios);
				if (domBarreira != null) {
					celulasColetadas.add(new CoordenadaMapa(x, y));
					if (barreirasAtingidas != null) {
						barreirasAtingidas.add(domBarreira);
					}
				}
				return false;
			}
			CoordenadaMapa cell = new CoordenadaMapa(x, y);
			if (cell != null) {
				if (paredesGrid[x][y] && !atravessaParedes) {
					Personagem p = personagemLocator.apply(x, y);
					boolean isObjeto = (p instanceof br.com.dantesrpg.model.elementos.ObjetoDestrutivel);
					if (!isObjeto) return false;
				}
				celulasColetadas.add(cell);
				return true;
			}
		}
		return false;
	}

	private Dominio encontrarDominioBarreiraAtacavel(int startX, int startY, int x, int y,
			Collection<Dominio> dominios) {
		if (dominios == null || dominios.isEmpty()) {
			return null;
		}
		Dominio encontrado = null;
		for (Dominio dom : dominios) {
			if (dom == null || !dom.isGrau1() || !dom.possuiBarreiraAtiva()) {
				continue;
			}
			if (!dom.contemCoordenada(startX, startY) && dom.contemCoordenada(x, y)
					&& dom.isCelulaPerimetroInterno(x, y)) {
				encontrado = dom;
				break;
			}
		}
		if (encontrado == null) {
			return null;
		}
		for (Dominio outro : dominios) {
			if (outro == null || outro == encontrado || !outro.isGrau1()) {
				continue;
			}
			if (outro.contemCoordenada(startX, startY) != outro.contemCoordenada(x, y)) {
				return null;
			}
		}
		return encontrado;
	}

	private Dominio encontrarDominioBarreiraAtacavel(Personagem ator, int x, int y, Collection<Dominio> dominios) {
		if (ator == null || dominios == null || dominios.isEmpty()) {
			return null;
		}
		for (Dominio dom : dominios) {
			if (dom == null || !dom.isGrau1() || !dom.possuiBarreiraAtiva()) {
				continue;
			}
			if (dom.contemCoordenada(x, y) && dom.isCelulaPerimetroInterno(x, y)
					&& !DomainManager.bloqueiaInteracaoParaBarreira(ator, x, y, dom, dominios)) {
				return dom;
			}
		}
		return null;
	}

	private boolean temLinhaDeVisaoAteBarreira(int x0, int y0, int x1, int y1, Dominio barreiraDom) {
		if (!dentroDoGrid(x0, y0) || !dentroDoGrid(x1, y1)) {
			return false;
		}
		int dx = Math.abs(x1 - x0);
		int dy = -Math.abs(y1 - y0);
		int sx = (x0 < x1) ? 1 : -1;
		int sy = (y0 < y1) ? 1 : -1;
		int err = dx + dy;
		int currentX = x0;
		int currentY = y0;

		while (true) {
			if ((currentX != x0 || currentY != y0) && (currentX != x1 || currentY != y1)) {
				if (paredesGrid[currentX][currentY]) {
					return false;
				}
				if (barreiraDom != null && barreiraDom.contemCoordenada(currentX, currentY)
						&& !barreiraDom.isCelulaPerimetroInterno(currentX, currentY)) {
					return false;
				}
			}
			if (currentX == x1 && currentY == y1) {
				break;
			}
			int e2 = 2 * err;
			if (e2 >= dy) {
				if (currentX == x1) break;
				err += dy;
				currentX += sx;
			}
			if (e2 <= dx) {
				if (currentY == y1) break;
				err += dx;
				currentY += sy;
			}
		}
		return true;
	}

	private boolean personagemIntersecaForma(Personagem personagem, Set<CoordenadaMapa> celulasDaForma) {
		if (personagem == null || celulasDaForma == null || celulasDaForma.isEmpty()) return false;

		for (int y = personagem.getPosY(); y < personagem.getPosY() + personagem.getTamanhoY(); y++) {
			for (int x = personagem.getPosX(); x < personagem.getPosX() + personagem.getTamanhoX(); x++) {
				if (!dentroDoGrid(x, y)) continue;
				if (celulasDaForma.contains(new CoordenadaMapa(x, y))) return true;
			}
		}
		return false;
	}
}
