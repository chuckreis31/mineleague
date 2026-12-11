package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import net.minecraft.world.entity.LivingEntity;

/**
 * Örümcek Kraliçe'nin bot kuralı (Parti 21): insanken koza / zehir hazırsa önce onları atar, sonra örümceğe geçip ısırık ve
 * koşuşturma. Form seçimi ortak {@link DonusumBotu} (yakın form = örümcek, menzili ısırığınki). İple Yükseliş botta yalnız
 * canı azken kaçış: bir saniye sonra bulunduğu yere iner ({@link #tick}).
 */
public final class OrumcekKraliceBotu implements BotKurali {
	/** Testler: form değiştirme sayısı. */
	public int degisim;
	private int ipBekle;

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		Donusum d = Donusum.of(b.ps());
		if (d == null) return true;
		if (slot == OrumcekKralice.BICIM) return false; // karar() değiştirir
		if (d.ikinci() && slot == OrumcekKralice.IP) return b.oran() < 0.3; // kaçış
		return true;
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		Donusum d = Donusum.of(ps);
		LivingEntity hedef = DonusumBotu.hedef(b);
		if (d == null || hedef == null || OrumcekKralice.ipte(ps)) return;
		double isirik = ps.statlar == null ? 8 : com.kuzencraft.sampiyonlar.stat.LolVeri.blok(
				ps.statlar.veri.yetenek(Donusum.VERI_BASI + OrumcekKralice.ISIRIK).d("menzil"));
		boolean orumcekHazir = d.ikinci() ? b.hazir(OrumcekKralice.ISIRIK) : d.digerSayac(OrumcekKralice.ISIRIK) == 0;
		boolean insanHazir = d.ikinci() ? d.digerSayac(OrumcekKralice.KOZA) == 0 || d.digerSayac(OrumcekKralice.ZEHIR) == 0
				: b.hazir(OrumcekKralice.KOZA) || b.hazir(OrumcekKralice.ZEHIR);
		// İnsanken koza / zehir hazırsa önce onları at (genel karar), sonra dönüş
		int istenen = !d.ikinci() && insanHazir ? d.form()
				: DonusumBotu.istenen(d.form(), b.kenarMesafe(hedef), OrumcekKralice.ORUMCEK, isirik + 1, orumcekHazir, insanHazir);
		if (DonusumBotu.ayarla(b, istenen, OrumcekKralice.BICIM)) degisim++;
	}

	/** İpteyken bir saniye sonra in (kaçış). */
	@Override
	public void tick(BotBaglami b) {
		if (!OrumcekKralice.ipte(b.ps())) {
			ipBekle = 0;
			return;
		}
		if (++ipBekle >= 20) {
			b.tekrarBas(OrumcekKralice.IP);
			ipBekle = 0;
		}
	}
}
