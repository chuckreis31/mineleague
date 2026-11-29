package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.server.level.ServerPlayer;

/**
 * Can bedeli (LoL "health cost"): json'da {@code "kaynak": "CAN"} olan şampiyonların yetenekleri mana yerine candan ödenir.
 * Yetenek verisinde {@code "canBedeli"} (derece başı düz LoL canı) ve/veya {@code "canBedeliOran"} (mevcut canın oranı, ör.
 * 0.08) yazılır. {@link AbilityManager#useAbility} kullanmadan önce {@link #yeterli} sorar, başarılı kullanımdan sonra
 * {@link #ode} keser. Oyuncu şampiyonların canı LoL ölçeğindedir (1 can = 1 LoL canı).
 * <p>Ödeme hasar değildir (hasar olayı, ölüm özeti, kalkan yoktur); bedel canı 1'in altına indiremez. LoL'deki gibi
 * mevcut canı bedelden az olan yetenek kullanılamaz.
 */
public final class CanBedeli {
	private CanBedeli() {}

	/** Bu şampiyon candan mı öder? */
	public static boolean candanMi(PlayerState s) {
		return s != null && s.statlar != null && s.statlar.veri.kaynak == LolVeri.Kaynak.CAN;
	}

	/** Yuvanın şu anki bedeli (LoL canı; düz + mevcut can oranı). */
	public static double bedel(ServerPlayer p, PlayerState s, int slot) {
		if (!candanMi(s)) return 0;
		LolVeri.Yetenek y = s.statlar.veri.yetenek(slot);
		if (y == null) return 0;
		int derece = Math.max(1, s.statlar.derece[slot]);
		double b = 0;
		if (y.var("canBedeli")) b += y.d("canBedeli", derece);
		if (y.var("canBedeliOran")) b += y.d("canBedeliOran", derece) * p.getHealth();
		return b;
	}

	/** Bedeli ödeyecek kadar can var mı? (bedelsiz yuvalar her zaman true) */
	public static boolean yeterli(ServerPlayer p, PlayerState s, int slot) {
		double b = bedel(p, s, slot);
		return b <= 0 || p.getHealth() > b;
	}

	/** Bedeli candan keser. @return kesilen miktar */
	public static double ode(ServerPlayer p, PlayerState s, int slot) {
		double b = bedel(p, s, slot);
		if (b <= 0) return 0;
		float once = p.getHealth();
		p.setHealth((float) Math.max(1, once - b));
		return once - p.getHealth();
	}

	/** Bedelin bir kısmını geri verir (ör. Deli Hekim'in testeresi isabet edince %50/%100). */
	public static void iadeEt(ServerPlayer p, double lolMiktar) {
		if (lolMiktar <= 0 || !p.isAlive()) return;
		p.setHealth((float) Math.min(p.getMaxHealth(), p.getHealth() + lolMiktar));
	}
}
