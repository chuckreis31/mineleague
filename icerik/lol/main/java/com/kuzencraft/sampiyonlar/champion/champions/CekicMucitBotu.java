package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Çekiç Mucit'in bot kuralı (Parti 21): form değiştirmeyi ({@link DonusumBotu}) ve topta "kemer + gülle" birleşimini kullanır.
 * <ul>
 *   <li>Topta en yakın rakip çekicin sıçrayış menzilindeyse ve çekicin sıçrayışı ya da vuruşu hazırsa → çekice geçer;
 *       çekiçte rakip uzaksa (ya da çekicin yetenekleri beklemede) ve topun güllesi hazırsa → topa.</li>
 *   <li>Hız Kemeri yalnız güllenin önüne: kemer ve gülle hazırken rakip gülle menzilindeyse önce kemer, sonra gülle (gülle
 *       kemerden geçip güçlenir).</li>
 * </ul>
 */
public final class CekicMucitBotu implements BotKurali {
	/** Testler: form değiştirme ve kemer + gülle birleşimi sayısı. */
	public int degisim, birlesim;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		Donusum d = Donusum.of(b.ps());
		if (d == null) return true;
		if (slot == CekicMucit.GECIS) return false; // karar() değiştirir
		return !(d.ikinci() && slot == CekicMucit.KEMER); // kemer yalnız güllenin önüne (karar)
	}

	/** Rakibe göre istenen form: yakında çekiç, uzakta top. */
	int istenenForm(BotBaglami b, PlayerState ps, Donusum d, LivingEntity hedef) {
		double mesafe = b.kenarMesafe(hedef);
		boolean cekicHazir = d.ikinci() ? d.digerSayac(CekicMucit.SICRAYIS) == 0 || d.digerSayac(CekicMucit.SARSINTI) == 0
				: b.hazir(CekicMucit.SICRAYIS) || b.hazir(CekicMucit.SARSINTI);
		boolean topHazir = d.ikinci() ? b.hazir(CekicMucit.GULLE) : d.digerSayac(CekicMucit.GULLE) == 0;
		double sicrayis = ps.statlar == null ? 8 : com.kuzencraft.sampiyonlar.stat.LolVeri.blok(ps.statlar.veri.yetenek(CekicMucit.SICRAYIS).d("menzil"));
		return DonusumBotu.istenen(d.form(), mesafe, CekicMucit.CEKIC, sicrayis, cekicHazir, topHazir);
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		Donusum d = Donusum.of(ps);
		LivingEntity hedef = DonusumBotu.hedef(b);
		if (d == null || hedef == null) return;
		if (DonusumBotu.ayarla(b, istenenForm(b, ps, d, hedef), CekicMucit.GECIS)) {
			degisim++;
			return;
		}
		// Topta: kemer + gülle
		if (!d.ikinci() || !b.hazir(CekicMucit.KEMER) || !b.hazir(CekicMucit.GULLE)) return;
		if (b.kenarMesafe(hedef) > ps.blok(CekicMucit.GULLE, "menzil")) return;
		b.bak(hedef, false);
		if (b.kullan(CekicMucit.KEMER, Vec3.ZERO) && b.kullan(CekicMucit.GULLE, Vec3.ZERO)) birlesim++;
	}
}
