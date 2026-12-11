package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.world.entity.LivingEntity;

/**
 * Vahşi Cadı'nın bot kuralı (Parti 21): uzaktan insan (mızrak), yakında puma (pençe, sıçrayış, savurma). Form seçimi ortak
 * {@link DonusumBotu}; puma Avlanana iki kat uzaktan sıçrayabildiği için yakın form menzili Avlanana uzar. Kapan genel
 * kurala kalır.
 */
public final class VahsiCadiBotu implements BotKurali {
	/** Testler: form değiştirme sayısı. */
	public int degisim;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		return slot != VahsiCadi.BICIM || Donusum.of(b.ps()) == null; // karar() değiştirir
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		Donusum d = Donusum.of(ps);
		LivingEntity hedef = DonusumBotu.hedef(b);
		if (d == null || hedef == null) return;
		boolean av = VahsiCadi.avlananMi(b.bot(), ps, hedef);
		double sicrayis = ps.statlar == null ? 6 : com.kuzencraft.sampiyonlar.stat.LolVeri.blok(
				ps.statlar.veri.yetenek(Donusum.VERI_BASI + VahsiCadi.SICRAYIS).d(av ? "avMenzil" : "menzil"));
		boolean pumaHazir = d.ikinci() ? b.hazir(VahsiCadi.SICRAYIS) || b.hazir(VahsiCadi.DARBE)
				: d.digerSayac(VahsiCadi.SICRAYIS) == 0 || d.digerSayac(VahsiCadi.DARBE) == 0;
		boolean insanHazir = d.ikinci() ? d.digerSayac(VahsiCadi.MIZRAK) == 0 : b.hazir(VahsiCadi.MIZRAK);
		int istenen = DonusumBotu.istenen(d.form(), b.kenarMesafe(hedef), VahsiCadi.PUMA, sicrayis + 1, pumaHazir, insanHazir);
		if (DonusumBotu.ayarla(b, istenen, VahsiCadi.BICIM)) degisim++;
	}
}
