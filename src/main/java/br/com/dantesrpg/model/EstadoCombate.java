package br.com.dantesrpg.model;

import br.com.dantesrpg.model.enums.Atributo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class EstadoCombate {
	private boolean combateAtivo = true;
	private List<Personagem> combatentes;
	private Personagem atorAtual;
	private int tickCounter; // Contador para gerenciar os ticks de DoT
	private int xpAcumuladoPool = 0;
	private CombatManager combatManager;
	private final java.util.Map<Personagem, PosicaoMorteAmaldicoada> inimigosAguardandoArise = new java.util.LinkedHashMap<>();
	private final java.util.Map<Personagem, br.com.dantesrpg.model.combat.FusaoMetamoru.Dados> fusoesMetamoru = new java.util.LinkedHashMap<>();

	/** Posição preservada para a ressurreição amaldiçoada. */
	public record PosicaoMorteAmaldicoada(int x, int y) {
	}

	public void deslocarMortes(int dx, int dy) {
		inimigosAguardandoArise.replaceAll((p, pos) -> new PosicaoMorteAmaldicoada(pos.x()+dx, pos.y()+dy));
	}

	public EstadoCombate(List<Personagem> personagensIniciais) {
		this.combatentes = new ArrayList<>(personagensIniciais);

		// Ordena a lista para estabelecer a iniciativa assim que o combate é criado
		this.combatentes.sort(Comparator.comparingInt(Personagem::getPlacarIniciativa).reversed());

		// Inicializa o estado
		this.atorAtual = null; // O primeiro ator será definido pelo CombatManager
		this.tickCounter = 0;

		// Atribui o TU inicial com base na ordem de iniciativa
		System.out.println("--- Ordem de Iniciativa Definida ---");
		for (int i = 0; i < this.combatentes.size(); i++) {
			Personagem p = this.combatentes.get(i);
			p.setContadorTU(i); // 1º=0 TU, 2º=1 TU, etc.
			System.out.println((i + 1) + ". " + p.getNome() + " (DES: " + p.getAtributosFinais().get(Atributo.DESTREZA)
					+ ") - Inicia em " + p.getContadorTU() + " TU");
		}
	}

	public void resetarIniciativa() {
		this.combatentes.sort(Comparator.comparingInt(Personagem::getPlacarIniciativa).reversed());

		System.out.println("--- Resetando Iniciativa ---");
		for (int i = 0; i < this.combatentes.size(); i++) {
			Personagem p = this.combatentes.get(i);
			// Reinicia o TU: 1º lugar = 0, 2º = 1, etc.
			p.setContadorTU(i);
			// Reseta movimento
			p.setMovimentoRestanteTurno(p.getMovimento());
			System.out.println((i + 1) + ". " + p.getNome() + " - TU: " + p.getContadorTU());
		}
		this.atorAtual = (!combatentes.isEmpty()) ? combatentes.get(0) : null;
	}

	public void adicionarXpAoPool(int xp) {
		this.xpAcumuladoPool += xp;
	}

	public int sacarXpDoPool() {
		int total = this.xpAcumuladoPool;
		this.xpAcumuladoPool = 0;
		return total;
	}

	// --- Getters e Setters ---
	public List<Personagem> getCombatentes() {
		return combatentes;
	}

	public Personagem getAtorAtual() {
		return atorAtual;
	}

	public void setAtorAtual(Personagem atorAtual) {
		this.atorAtual = atorAtual;
	}

	public int getTickCounter() {
		return tickCounter;
	}

	public void setTickCounter(int tickCounter) {
		this.tickCounter = tickCounter;
	}

	public boolean isCombateAtivo() {
		return combateAtivo;
	}

	public void setCombateAtivo(boolean combateAtivo) {
		this.combateAtivo = combateAtivo;
	}

	public CombatManager getCombatManager() {
		return combatManager;
	}

	public void setCombatManager(CombatManager combatManager) {
		this.combatManager = combatManager;
	}

	public boolean colocarEmEsperaParaArise(Personagem personagem) {
		if (personagem == null || inimigosAguardandoArise.containsKey(personagem)) {
			return false;
		}
		inimigosAguardandoArise.put(personagem,
				new PosicaoMorteAmaldicoada(personagem.getPosX(), personagem.getPosY()));
		return true;
	}

	public java.util.Map<Personagem, PosicaoMorteAmaldicoada> getInimigosAguardandoArise() {
		return java.util.Map.copyOf(inimigosAguardandoArise);
	}

	public void removerDaEsperaArise(Personagem personagem) {
		inimigosAguardandoArise.remove(personagem);
	}

	public void registrarFusaoMetamoru(Personagem fusao, br.com.dantesrpg.model.combat.FusaoMetamoru.Dados dados) {
		if (fusao != null && dados != null) fusoesMetamoru.put(fusao, dados);
	}

	public java.util.Map<Personagem, br.com.dantesrpg.model.combat.FusaoMetamoru.Dados> getFusoesMetamoru() {
		return java.util.Map.copyOf(fusoesMetamoru);
	}

	public br.com.dantesrpg.model.combat.FusaoMetamoru.Dados removerFusaoMetamoru(Personagem fusao) {
		return fusoesMetamoru.remove(fusao);
	}

	/**
	 * Verifica se um personagem está fisicamente dentro de um domínio específico.
	 * Atalho que delega ao CombatManager -> CombatController -> MapController.
	 */
	public boolean isPersonagemNoDominio(Personagem p, String dominioId) {
		if (combatManager == null)
			return false;
		return combatManager.getDomainManager().isPersonagemNoDominio(p, dominioId);
	}

}
