package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dönüşümlü şampiyonların bot kurallarının ortak form seçimi (Parti 21: Çekiç Mucit, Vahşi Cadı, Örümcek Kraliçe): "yakında
 * yakın form, uzakta uzak form; formun işe yarar yeteneği yoksa öbürüne". Genel bot kararı R'yi ulti kuralıyla ve vuruş
 * menzilinde dener; dönüşüm ulti değildir: kurallar R'yi genel karara bırakmaz ({@code yetenekOnay} false), kendi
 * {@code karar}'larında {@link #ayarla} ile basar. Bot kuralları içerik setinde durduğu için burada; motordaki
 * {@code champion/Donusum} bot bilmez.
 */
public final class DonusumBotu {
	private DonusumBotu() {}

	/** Form değişimini düşündüğü en uzak rakip (blok). */
	static final double BAKIS = 24;

	/**
	 * @param form       şu anki form
	 * @param mesafe     hedefe kenar uzaklığı (blok)
	 * @param yakinForm  yakın dövüş formunun numarası
	 * @param yakinMenzil yakın forma geçmeye değecek uzaklık (blok; ör. sıçrayış menzili)
	 * @param yakinHazir yakın formun açılış yeteneklerinden biri hazır mı
	 * @param uzakHazir  uzak formun açılış yeteneği hazır mı
	 */
	public static int istenen(int form, double mesafe, int yakinForm, double yakinMenzil, boolean yakinHazir, boolean uzakHazir) {
		int uzakForm = 1 - yakinForm;
		if (form == uzakForm) {
			// Uzaktayken hedef yaklaştı ve yakın formun yeteneği hazır: yakına geç (uzak formun açılışı hazır ve hedef
			// henüz uzakça ise önce onu at)
			if (mesafe <= yakinMenzil && yakinHazir && !(uzakHazir && mesafe > yakinMenzil * 0.6)) return yakinForm;
			return form;
		}
		// Yakın formdayken hedef menzil dışında ya da yakın formun yetenekleri bitti ve uzak form hazır: uzağa geç
		if ((mesafe > yakinMenzil + 1 || !yakinHazir) && uzakHazir) return uzakForm;
		return form;
	}

	/** En yakın görünen rakip şampiyon ({@link #BAKIS} içinde); yoksa null. */
	static LivingEntity hedef(BotBaglami b) {
		LivingEntity en = null;
		double m = Double.MAX_VALUE;
		for (LivingEntity e : b.rakipSampiyonlar(b.bot().position(), BAKIS)) {
			double d = e.distanceToSqr(b.bot());
			if (d < m) {
				m = d;
				en = e;
			}
		}
		return en;
	}

	/** İstenen form şimdikinden farklıysa ve R hazırsa basar. @return form değişti mi */
	static boolean ayarla(BotBaglami b, int istenen, int r) {
		Donusum d = Donusum.of(b.ps());
		if (d == null || istenen == d.form() || !b.hazir(r)) return false;
		return b.kullan(r, Vec3.ZERO);
	}
}
