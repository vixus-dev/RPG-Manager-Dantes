package br.com.dantesrpg.model.combat.damage;

import java.util.function.Consumer;
import java.util.List;

public class DamageEvent {
	private double valorDano;
	private String label;
	private boolean isCritico;

	private Consumer<Double> onHitAction;

	public DamageEvent(double valorDano, String label, boolean isCritico, Consumer<Double> onHitAction) {
		this.valorDano = valorDano;
		this.label = label;
		this.isCritico = isCritico;
		this.onHitAction = onHitAction;
	}

	public double getValorDano() {
		return valorDano;
	}

	public String getLabel() {
		return label;
	}

	public boolean isCritico() {
		return isCritico;
	}

	public void aplicarEfeitos(double danoFinalReal) {
		if (onHitAction != null) {
			onHitAction.accept(danoFinalReal);
		}
	}

	/** Cópias previstas sem alterar o combate. */
	public List<DamageEvent> preverEventosAposAcerto() {
		return List.of();
	}

	/** Chamado somente após um tick confirmado com dano positivo. */
	public List<DamageEvent> criarEventosAposAcerto() {
		return List.of();
	}
}
