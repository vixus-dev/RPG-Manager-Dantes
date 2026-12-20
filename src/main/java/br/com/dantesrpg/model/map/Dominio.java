package br.com.dantesrpg.model.map;

import br.com.dantesrpg.model.Personagem;
import br.com.dantesrpg.model.elementos.BarreiraDominio;
import br.com.dantesrpg.model.enums.TipoDominio;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Representa um domínio (zona de combate) no mapa nos três graus hierárquicos
 * ({@link TipoDominio#DOMINIO}, {@link TipoDominio#DOMINIO_IRRESTRITO} e {@link TipoDominio#HOUGOU}).
 */
public class Dominio {

	/** Estados visuais progressivos de dano da barreira externa (sem barra de HP visível). */
	public enum EstadoRachaduraBarreira {
		INTACTA,
		RACHADA,
		CRITICA,
		QUEBRADA
	}

	private final String id; // Ex: "ringue_alexei", "dominio_lyria", "fusao_abc"
	private final String nomeEfeito; // Nome do Efeito no personagem (ex: "Ringue da Vontade")
	private final Personagem dono; // null para domínios fundidos
	private int centroX;
	private int centroY;
	private final int raio; // Para 7x7 = raio 3
	private final String cssClass; // Classe CSS para estilização visual
	private TipoDominio tipo = TipoDominio.DOMINIO;
	private int custoTUAtivacao = 0;
	private String texturePath; // Caminho do sprite overlay (ex: "/effects/sangue_negro.png"), null = sem overlay
	private double overlayOpacity = 0.7; // Opacidade do sprite overlay (0.0 = transparente, 1.0 = opaco)
	private boolean disputavel = true; // Define se o domínio entra em batalhas de expansão
	private final boolean formatoCircular;
	private double danoAoCruzarBorda;
	private int choqueAoCruzarBordaTU;
	private boolean exigeTesteDestrezaParaSair;
	private double danoAoFalharSaida;
	private double barreiraHpMaximo;
	private double barreiraHpAtual;
	private transient BarreiraDominio barreiraAlvo;

	// Coordenadas das células do domínio (para checagem rápida O(1))
	private final Set<Long> coordenadas = new HashSet<>();

	// Domínios originais que foram fundidos neste (só para domínios fusão)
	private final List<Dominio> dominiosOriginais = new ArrayList<>();
	private boolean isFusao = false;

	// Participantes isolados quando este domínio é de grau HOUGOU
	private final Set<Personagem> participantesHougou = new LinkedHashSet<>();

	public Dominio(String id, String nomeEfeito, Personagem dono, int centroX, int centroY, int tamanho,
			String cssClass) {
		this(id, nomeEfeito, dono, centroX, centroY, tamanho, cssClass, false);
	}

	/** Cria um domínio quadrado ou circular. O formato circular usa raio euclidiano. */
	public Dominio(String id, String nomeEfeito, Personagem dono, int centroX, int centroY, int tamanho,
			String cssClass, boolean formatoCircular) {
		this.id = id;
		this.nomeEfeito = nomeEfeito;
		this.dono = dono;
		this.centroX = centroX;
		this.centroY = centroY;
		this.raio = (tamanho - 1) / 2;
		this.cssClass = cssClass;
		this.formatoCircular = formatoCircular;

		// Pré-calcula todas as coordenadas da área
		for (int y = centroY - raio; y <= centroY + raio; y++) {
			for (int x = centroX - raio; x <= centroX + raio; x++) {
				int dx = x - centroX;
				int dy = y - centroY;
				if (!formatoCircular || (dx * dx) + (dy * dy) <= raio * raio) {
					coordenadas.add(coordKey(x, y));
				}
			}
		}
	}

	/**
	 * Construtor para domínio fundido (fusão de dois domínios empatados).
	 * As coordenadas são a UNIÃO das coordenadas dos domínios originais.
	 */
	private Dominio(String id, String nomeEfeito, String cssClass, Set<Long> coordenadasUnidas,
			List<Dominio> originais) {
		this.id = id;
		this.nomeEfeito = nomeEfeito;
		this.dono = null;
		this.cssClass = cssClass;
		this.formatoCircular = false;
		this.isFusao = true;
		this.dominiosOriginais.addAll(originais);
		this.coordenadas.addAll(coordenadasUnidas);

		long somaX = 0, somaY = 0;
		for (long key : coordenadasUnidas) {
			somaX += (int) (key >> 32);
			somaY += (int) key;
		}
		this.centroX = coordenadasUnidas.isEmpty() ? 0 : (int) (somaX / coordenadasUnidas.size());
		this.centroY = coordenadasUnidas.isEmpty() ? 0 : (int) (somaY / coordenadasUnidas.size());
		this.raio = 0; // Não se aplica em fusão (forma irregular)
	}

	/**
	 * Cria um domínio fundido a partir de dois domínios empatados.
	 * A área é a UNIÃO das duas áreas originais.
	 */
	public static Dominio criarFusao(Dominio a, Dominio b, String fusaoId, String nomeEfeitoFusao) {
		Set<Long> uniao = new HashSet<>(a.coordenadas);
		uniao.addAll(b.coordenadas);

		List<Dominio> originais = new ArrayList<>();
		if (a.isFusao()) {
			originais.addAll(a.getDominiosOriginais());
		} else {
			originais.add(a);
		}
		if (b.isFusao()) {
			originais.addAll(b.getDominiosOriginais());
		} else {
			originais.add(b);
		}

		Dominio fusao = new Dominio(fusaoId, nomeEfeitoFusao, "zona-dominio-fusao", uniao, originais);
		fusao.setTipo((a.isGrau1() || b.isGrau1()) ? TipoDominio.DOMINIO : TipoDominio.DOMINIO_IRRESTRITO);
		fusao.setDisputavel(true);
		if (a.exigeTesteDestrezaParaSair() && b.exigeTesteDestrezaParaSair()) {
			fusao.configurarTesteDestrezaParaSair(Math.max(a.getDanoAoFalharSaida(), b.getDanoAoFalharSaida()));
		}
		double maxDanoBorda = Math.max(a.getDanoAoCruzarBorda(), b.getDanoAoCruzarBorda());
		int maxChoqueBorda = Math.max(a.getChoqueAoCruzarBordaTU(), b.getChoqueAoCruzarBordaTU());
		if (maxDanoBorda > 0 || maxChoqueBorda > 0) {
			fusao.configurarPenalidadeBorda(maxDanoBorda, maxChoqueBorda);
		}
		return fusao;
	}

	/**
	 * Cria um domínio expandido (vitória na disputa).
	 * A área cobre TODA a união das coordenadas originais e preserva os metadados do vencedor.
	 */
	public static Dominio criarExpandido(Dominio vencedor, Dominio perdedor) {
		Set<Long> uniao = new HashSet<>(vencedor.coordenadas);
		uniao.addAll(perdedor.coordenadas);

		Dominio expandido = new Dominio(
				vencedor.id, vencedor.nomeEfeito, vencedor.dono,
				vencedor.centroX, vencedor.centroY, 1, // tamanho dummy
				vencedor.cssClass);
		expandido.coordenadas.clear();
		expandido.coordenadas.addAll(uniao);
		expandido.setTipo(vencedor.getTipo());
		expandido.setCustoTUAtivacao(vencedor.getCustoTUAtivacao());
		expandido.setTexturePath(vencedor.getTexturePath());
		expandido.setOverlayOpacity(vencedor.getOverlayOpacity());
		expandido.setDisputavel(vencedor.isDisputavel());
		if (vencedor.exigeTesteDestrezaParaSair()) {
			expandido.configurarTesteDestrezaParaSair(vencedor.getDanoAoFalharSaida());
		}
		if (vencedor.getDanoAoCruzarBorda() > 0 || vencedor.getChoqueAoCruzarBordaTU() > 0) {
			expandido.configurarPenalidadeBorda(vencedor.getDanoAoCruzarBorda(), vencedor.getChoqueAoCruzarBordaTU());
		}
		if (vencedor.isGrau1() && vencedor.getBarreiraHpMaximo() > 0.0) {
			expandido.barreiraHpMaximo = vencedor.getBarreiraHpMaximo();
			expandido.barreiraHpAtual = vencedor.getBarreiraHpAtual();
		}
		return expandido;
	}

	/**
	 * Chave única para uma coordenada (x, y). Suporta coordenadas de -32768 a
	 * 32767.
	 */
	public static long coordKey(int x, int y) {
		return ((long) x << 32) | (y & 0xFFFFFFFFL);
	}

	/** Verifica se a coordenada (x, y) está dentro deste domínio. O(1). */
	public void deslocarOrigem(int dx, int dy) {
		centroX += dx;
		centroY += dy;
		Set<Long> novas = new HashSet<>();
		for (long chave : coordenadas)
			novas.add(coordKey((int) (chave >> 32) + dx, (int) chave + dy));
		coordenadas.clear();
		coordenadas.addAll(novas);
	}

	public boolean contemCoordenada(int x, int y) {
		return coordenadas.contains(coordKey(x, y));
	}

	/**
	 * Verifica se um personagem intersecta este domínio, considerando seu tamanho no grid.
	 */
	public boolean contemPersonagem(Personagem p) {
		if (p == null) {
			return false;
		}
		int tx = Math.max(1, p.getTamanhoX());
		int ty = Math.max(1, p.getTamanhoY());
		for (int x = p.getPosX(); x < p.getPosX() + tx; x++) {
			for (int y = p.getPosY(); y < p.getPosY() + ty; y++) {
				if (contemCoordenada(x, y)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Alias explícito de interseção para clareza na captura de AoE do Hougou. */
	public boolean intersecaPersonagem(Personagem p) {
		return contemPersonagem(p);
	}

	/**
	 * Retorna as coordenadas em ambos os lados da divisa (fronteira) do domínio:
	 * perímetro interno (células do domínio com vizinho ortogonal fora) e
	 * perímetro externo imediatamente adjacente (células fora com vizinho ortogonal dentro).
	 */
	public Set<CoordenadaMapa> getCoordenadasDivisa() {
		Set<CoordenadaMapa> divisa = new LinkedHashSet<>();
		int[][] dirs = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
		for (long key : coordenadas) {
			int x = (int) (key >> 32);
			int y = (int) key;
			for (int[] d : dirs) {
				int nx = x + d[0];
				int ny = y + d[1];
				if (!contemCoordenada(nx, ny)) {
					divisa.add(new CoordenadaMapa(x, y));
					divisa.add(new CoordenadaMapa(nx, ny));
				}
			}
		}
		return divisa;
	}

	/** Verifica se (x, y) pertence ao perímetro interno (borda externa da barreira) do domínio. */
	public boolean isCelulaPerimetroInterno(int x, int y) {
		if (!contemCoordenada(x, y)) {
			return false;
		}
		return !contemCoordenada(x + 1, y)
				|| !contemCoordenada(x - 1, y)
				|| !contemCoordenada(x, y + 1)
				|| !contemCoordenada(x, y - 1);
	}

	/** Retorna todas as coordenadas do interior do domínio unidas com ambos os lados da divisa. */
	public Set<CoordenadaMapa> getCoordenadasInteriorEDivisa() {
		Set<CoordenadaMapa> resultado = new LinkedHashSet<>();
		for (long key : coordenadas) {
			resultado.add(new CoordenadaMapa((int) (key >> 32), (int) key));
		}
		resultado.addAll(getCoordenadasDivisa());
		return resultado;
	}

	/**
	 * Retorna {@code true} se o personagem/objeto ocupa alguma célula na divisa do domínio
	 * (perímetro interno ou externo adjacente) ou atravessa a linha entre dentro e fora.
	 */
	public boolean tocaDivisa(Personagem p) {
		if (p == null || coordenadas.isEmpty()) {
			return false;
		}
		Set<CoordenadaMapa> divisa = getCoordenadasDivisa();
		int tx = Math.max(1, p.getTamanhoX());
		int ty = Math.max(1, p.getTamanhoY());
		boolean temDentro = false;
		boolean temFora = false;
		for (int x = p.getPosX(); x < p.getPosX() + tx; x++) {
			for (int y = p.getPosY(); y < p.getPosY() + ty; y++) {
				if (divisa.contains(new CoordenadaMapa(x, y))) {
					return true;
				}
				if (contemCoordenada(x, y)) {
					temDentro = true;
				} else {
					temFora = true;
				}
			}
		}
		return temDentro && temFora;
	}

	/**
	 * Verifica se mover de (origemX, origemY) para (destinoX, destinoY) cruza a
	 * fronteira do domínio. Somente domínios de Grau 1 ({@link TipoDominio#DOMINIO})
	 * bloqueiam movimento de fronteira.
	 */
	public boolean bloqueiaMovimento(int origemX, int origemY, int destinoX, int destinoY) {
		if (tipo != TipoDominio.DOMINIO) {
			return false;
		}
		boolean origemDentro = contemCoordenada(origemX, origemY);
		boolean destinoDentro = contemCoordenada(destinoX, destinoY);
		if (exigeTesteDestrezaParaSair) {
			return origemDentro && !destinoDentro;
		}
		return origemDentro != destinoDentro;
	}

	/**
	 * Verifica se ataques, habilidades, miras e AoE estão bloqueados entre duas coordenadas.
	 * Somente domínios de Grau 1 ({@link TipoDominio#DOMINIO}) bloqueiam interações entre dentro e fora.
	 */
	public boolean bloqueiaAtaquesEntre(int x1, int y1, int x2, int y2) {
		if (tipo != TipoDominio.DOMINIO) {
			return false;
		}
		return contemCoordenada(x1, y1) != contemCoordenada(x2, y2);
	}

	/** Configura uma barreira que permite entrada, mas exige teste para sair. */
	public void configurarTesteDestrezaParaSair(double danoAoFalhar) {
		this.exigeTesteDestrezaParaSair = true;
		this.danoAoFalharSaida = Math.max(0.0, danoAoFalhar);
	}

	public boolean exigeTesteDestrezaParaSair() {
		return exigeTesteDestrezaParaSair;
	}

	public double getDanoAoFalharSaida() {
		return danoAoFalharSaida;
	}

	/** Verifica se este domínio tem tiles em comum com outro. */
	public boolean sobrepoe(Dominio outro) {
		if (outro == null) {
			return false;
		}
		for (long coord : outro.coordenadas) {
			if (coordenadas.contains(coord))
				return true;
		}
		return false;
	}

	/** Retorna as coordenadas que se sobrepõem com outro domínio. */
	public Set<Long> getCoordenadasSobrepostas(Dominio outro) {
		Set<Long> sobrepostas = new HashSet<>(coordenadas);
		if (outro != null) {
			sobrepostas.retainAll(outro.coordenadas);
		} else {
			sobrepostas.clear();
		}
		return sobrepostas;
	}

	// --- Getters e Setters ---

	public String getId() {
		return id;
	}

	public String getNomeEfeito() {
		return nomeEfeito;
	}

	public Personagem getDono() {
		return dono;
	}

	public int getCentroX() {
		return centroX;
	}

	public int getCentroY() {
		return centroY;
	}

	public int getRaio() {
		return raio;
	}

	public String getCssClass() {
		return cssClass;
	}

	public TipoDominio getTipo() {
		return tipo;
	}

	public void setTipo(TipoDominio tipo) {
		this.tipo = (tipo != null) ? tipo : TipoDominio.DOMINIO;
	}

	public boolean isGrau1() {
		return tipo == TipoDominio.DOMINIO;
	}

	public boolean isIrrestrito() {
		return tipo == TipoDominio.DOMINIO_IRRESTRITO;
	}

	public boolean isHougou() {
		return tipo == TipoDominio.HOUGOU;
	}

	public int getCustoTUAtivacao() {
		return custoTUAtivacao;
	}

	public void setCustoTUAtivacao(int custoTUAtivacao) {
		this.custoTUAtivacao = Math.max(0, custoTUAtivacao);
	}

	public int getArea() {
		return coordenadas.size();
	}

	public Set<Long> getCoordenadas() {
		return coordenadas;
	}

	public String getTexturePath() {
		return texturePath;
	}

	public void setTexturePath(String texturePath) {
		this.texturePath = texturePath;
	}

	public double getOverlayOpacity() {
		return overlayOpacity;
	}

	public void setOverlayOpacity(double overlayOpacity) {
		this.overlayOpacity = Math.max(0.0, Math.min(1.0, overlayOpacity));
	}

	public boolean isDisputavel() {
		return disputavel;
	}

	public void setDisputavel(boolean disputavel) {
		this.disputavel = disputavel;
	}

	public boolean isFusao() {
		return isFusao;
	}

	public boolean isFormatoCircular() {
		return formatoCircular;
	}

	public Set<Personagem> getParticipantesHougou() {
		return Collections.unmodifiableSet(participantesHougou);
	}

	public void definirParticipantesHougou(Collection<Personagem> participantes) {
		participantesHougou.clear();
		if (participantes != null) {
			for (Personagem p : participantes) {
				if (p != null) {
					participantesHougou.add(p);
				}
			}
		}
	}

	public boolean contemParticipanteHougou(Personagem p) {
		return p != null && participantesHougou.contains(p);
	}

	/** Configura uma punição aplicada a quem tenta atravessar a borda do domínio. */
	public void configurarPenalidadeBorda(double dano, int choqueTU) {
		this.danoAoCruzarBorda = Math.max(0.0, dano);
		this.choqueAoCruzarBordaTU = Math.max(0, choqueTU);
	}

	public double getDanoAoCruzarBorda() {
		return danoAoCruzarBorda;
	}

	public int getChoqueAoCruzarBordaTU() {
		return choqueAoCruzarBordaTU;
	}

	// --- Barreira Externa (Invasão de Domínios) ---

	public void inicializarBarreira(double hpMaximo) {
		this.barreiraHpMaximo = Math.max(0.0, hpMaximo);
		this.barreiraHpAtual = this.barreiraHpMaximo;
		if (this.barreiraAlvo != null) {
			this.barreiraAlvo.sincronizarHpComDominio();
		}
	}

	public boolean possuiBarreiraAtiva() {
		return isGrau1() && barreiraHpMaximo > 0.0 && barreiraHpAtual > 0.0;
	}

	public double getBarreiraHpMaximo() {
		return barreiraHpMaximo;
	}

	public double getBarreiraHpAtual() {
		return barreiraHpAtual;
	}

	public void setBarreiraHpAtual(double novoHp) {
		if (barreiraHpMaximo <= 0.0) {
			this.barreiraHpAtual = 0.0;
		} else {
			this.barreiraHpAtual = Math.max(0.0, Math.min(barreiraHpMaximo, novoHp));
		}
		if (this.barreiraAlvo != null) {
			this.barreiraAlvo.sincronizarHpComDominio();
		}
	}

	public double aplicarDanoBarreira(double dano) {
		if (!possuiBarreiraAtiva() || dano <= 0.0) {
			return 0.0;
		}
		double antes = this.barreiraHpAtual;
		setBarreiraHpAtual(antes - dano);
		return antes - this.barreiraHpAtual;
	}

	/** Fração de dano sofrido pela barreira em [0.0, 1.0]. */
	public double getPorcentagemDanoBarreira() {
		if (barreiraHpMaximo <= 0.0) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(1.0, 1.0 - (barreiraHpAtual / barreiraHpMaximo)));
	}

	/** Estado visual de rachaduras: >=50% RACHADA, >=75% CRITICA, 100% QUEBRADA. */
	public EstadoRachaduraBarreira getEstadoRachaduraBarreira() {
		if (!isGrau1() || barreiraHpMaximo <= 0.0) {
			return EstadoRachaduraBarreira.INTACTA;
		}
		if (barreiraHpAtual <= 0.0) {
			return EstadoRachaduraBarreira.QUEBRADA;
		}
		double pctDano = getPorcentagemDanoBarreira();
		if (pctDano >= 0.75) {
			return EstadoRachaduraBarreira.CRITICA;
		}
		if (pctDano >= 0.50) {
			return EstadoRachaduraBarreira.RACHADA;
		}
		return EstadoRachaduraBarreira.INTACTA;
	}

	public BarreiraDominio getBarreiraAlvo() {
		if (!isGrau1()) {
			return null;
		}
		if (barreiraAlvo == null) {
			barreiraAlvo = new BarreiraDominio(this);
		} else {
			barreiraAlvo.sincronizarHpComDominio();
		}
		return barreiraAlvo;
	}

	public List<Dominio> getDominiosOriginais() {
		return dominiosOriginais;
	}

	/**
	 * Retorna os limites da área para iteração visual. [minX, maxX, minY, maxY]
	 */
	public int[] getLimites() {
		if (coordenadas.isEmpty())
			return new int[] { 0, 0, 0, 0 };

		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
		int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		for (long key : coordenadas) {
			int x = (int) (key >> 32);
			int y = (int) key;
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
		}
		return new int[] { minX, maxX, minY, maxY };
	}
}
