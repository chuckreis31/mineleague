package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.HaritaHedefi;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kart Falcısı'nın bot kuralı (Parti 17; ayarlar {@code botlar.json → ozel}):
 * <ul>
 *   <li><b>Üç Renk</b> rastgele değil duruma göre: kaçış / yakalama → altın (sersemletme), mana azsa → mavi, minyon → kırmızı,
 *       iki ve daha çok rakip → kırmızı, yoksa altın. Kartlar dönerken istenen kart gelince her tick bakıp basar.</li>
 *   <li><b>Yol Falı</b> ışınlanması: ikinci basış harita seçimi yerine bota verilen noktayla yapılır. Hedef: canı
 *       {@code isinlanmaDostCan} altında, yanında rakip olan uzak dost; ya da yan koridor itme görevinde o koridorun en öndeki
 *       güvenli dost kulesi / minyonu. Yakında rakip varken (kanal 1,5 sn yerinde) başlamaz.</li>
 *   <li>Kaçarken yakındaki rakibe altın kart seçer ve menzildeyse onunla vurup sersemletir.</li>
 * </ul>
 */
public final class KartFalcisiBotu implements BotKurali {
	private static final int RENK = 1, YOL = 3;
	/** İstenen kart (-1 yok). */
	private int kartIstegi = -1;
	/** Işınlanma noktası (pencere açıldı, ikinci basış bekliyor) ve basışın yapılacağı karar sayacı. */
	private Vec3 tpNokta;
	private int tpHazir;
	/** Testler: duruma göre seçilen kart, açılan Yol Falı penceresi, başlayan ışınlanma kanalı, kaçarken altın kartla vuruş sayısı. */
	public int kartSayisi, tpAcilis, tpSayisi, altinKarsilik;

	/**
	 * Kart kararı (saf kural): kaçış / yakalama → altın; mana oranı {@code kartManaAz} altı → mavi; minyon → kırmızı;
	 * hedefin çevresinde {@code kartYakin}+ rakip → kırmızı; yoksa altın.
	 */
	public static int kartSecimi(boolean kacis, boolean yakalama, boolean minyon, double manaOran, int yakinRakip) {
		if (kacis || yakalama) return KartFalcisi.ALTIN;
		if (manaOran < BotBaglami.ozelAyar("kartManaAz")) return KartFalcisi.MAVI;
		if (minyon || yakinRakip >= (int) BotBaglami.ozelAyar("kartYakin")) return KartFalcisi.KIRMIZI;
		return KartFalcisi.ALTIN;
	}

	private static int kartHesapla(BotBaglami b, LivingEntity hedef) {
		Statlar st = b.st();
		double mana = st.maxMana() > 0 ? st.mana / st.maxMana() : 1;
		boolean sampiyon = hedef != null && b.gorunenRakipSampiyon(hedef);
		boolean yakalama = sampiyon && (hedef.getHealth() / Math.max(1, hedef.getMaxHealth()) < BotBaglami.ozelAyar("kartYakalamaCan")
				|| b.oldurmeyeCalisiyor(hedef));
		int yakin = sampiyon ? b.rakipSampiyonlar(hedef.position(), 6).size() : 0;
		return kartSecimi(b.geriCekiliyor(), yakalama, hedef instanceof Minyon, mana, yakin);
	}

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		if (slot == YOL) return false; // karar() kullanır (genel ulti kuralı hedefe ışınlanma açar)
		if (slot != RENK) return true;
		PlayerState ps = b.ps();
		if (KartFalcisi.wDurum(ps) != 0) return false; // kartlar dönüyor (tick seçer) ya da kart seçili
		kartIstegi = kartHesapla(b, hedef);
		return true;
	}

	/** Pencere açıkken ikinci basış gelene dek bekler (bu sırada yürümez); ışınlanma kanalında yerinde durur. */
	@Override
	public boolean kanalda(BotBaglami b) {
		return tpNokta != null || b.ps() != null && b.ps().sampiyon instanceof KartFalcisi && Kanal.aktif(b.bot());
	}

	@Override
	public void tick(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || ps.statlar == null) return;
		// Dönen kartlarda istenen kart gelince bas
		int donen = KartFalcisi.donenKartSimdi(bot, ps);
		if (donen >= 0) {
			if (kartIstegi < 0) kartIstegi = kartHesapla(b, null);
			if (donen == kartIstegi) {
				b.tekrarBas(RENK);
				kartIstegi = -1;
				kartSayisi++;
			}
		}
		// Yol Falı: pencere açık, noktayı seç (ikinci basış)
		if (tpNokta != null) {
			if (!KartFalcisi.yolAcik(ps)) {
				tpNokta = null;
			} else if (b.sayac() >= tpHazir) {
				Vec3 n = tpNokta;
				if (!b.rakipSampiyonlar(bot.position(), 8).isEmpty()) {
					tpNokta = null; // yanıma rakip geldi: kanal yerinde 1,5 sn, vazgeç
				} else {
					// Pencere açıldıktan "tekrarGecikme" (0,5 sn) dolmadan basış reddedilir: kanal başlayana dek her tick dener
					HaritaHedefi.seciliNokta(bot, n, () -> b.tekrarBas(YOL));
					if (Kanal.aktif(bot)) {
						tpNokta = null;
						tpSayisi++;
					}
				}
			}
		}
	}

	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || ps.statlar == null) return;
		isinlanmaDene(b, ps);
		if (b.geriCekiliyor()) altinKarsilik(b, ps);
	}

	/** Kaçarken yakındaki rakibe altın kart: seçili ve menzildeyse vurup sersemlet. */
	private void altinKarsilik(BotBaglami b, PlayerState ps) {
		ServerPlayer bot = b.bot();
		LivingEntity en = null;
		double enMesafe = Double.MAX_VALUE;
		for (LivingEntity e : b.rakipSampiyonlar(bot.position(), 9)) {
			double d = e.distanceToSqr(bot);
			if (d < enMesafe) {
				enMesafe = d;
				en = e;
			}
		}
		if (en == null) return;
		if (KartFalcisi.wDurum(ps) == 0 && b.hazir(RENK)) {
			if (b.kullan(RENK, null)) kartIstegi = KartFalcisi.ALTIN;
		} else if (KartFalcisi.wDurum(ps) == 2 && KartFalcisi.seciliKart(ps) == KartFalcisi.ALTIN && b.kenarMesafe(en) <= b.menzil()) {
			b.saldir(en);
			altinKarsilik++;
		}
	}

	/** Yol Falı penceresini açar ve noktayı belirler (bkz. sınıf açıklaması). */
	private void isinlanmaDene(BotBaglami b, PlayerState ps) {
		ServerPlayer bot = b.bot();
		if (tpNokta != null || !b.hazir(YOL) || KartFalcisi.yolAcik(ps) || Kanal.aktif(bot) || b.oran() < 0.5) return;
		if (!b.rakipSampiyonlar(bot.position(), b.ayar("tehlikeMesafe")).isEmpty()) return; // kanal 1,5 sn yerinde
		double menzil = ps.blok(YOL, "menzil") * 0.95;
		Vec3 nokta = null;
		// A) uzaktaki can-düşük dostun yanına (çevresinde rakip var)
		double enCan = Double.MAX_VALUE;
		for (ServerPlayer p : b.dostlar()) {
			double d = Math.hypot(p.getX() - bot.getX(), p.getZ() - bot.getZ());
			double can = p.getHealth() / Math.max(1, p.getMaxHealth());
			if (d < BotBaglami.ozelAyar("isinlanmaDostMesafe") || d > menzil || can >= BotBaglami.ozelAyar("isinlanmaDostCan") || can >= enCan) continue;
			if (b.rakipSampiyonlar(p.position(), BotBaglami.ozelAyar("isinlanmaRakipYaricap")).isEmpty()) continue;
			Vec3 geri = new Vec3(bot.getX() - p.getX(), 0, bot.getZ() - p.getZ());
			Vec3 yon = geri.lengthSqr() < 1.0E-6 ? Vec3.ZERO : geri.normalize();
			enCan = can;
			nokta = p.position().add(yon.scale(3));
		}
		// B) yan koridor itme görevi: o koridorun en öndeki güvenli dost kulesi / minyonu
		if (nokta == null && b.yanKoridorItmesi() && b.rakipler().isEmpty()) {
			LivingEntity hedef = b.isinlanmaHedefi();
			if (hedef != null && Math.hypot(hedef.getX() - bot.getX(), hedef.getZ() - bot.getZ()) <= menzil) nokta = hedef.position();
		}
		if (nokta == null) return;
		if (b.kullan(YOL, null)) {
			tpNokta = nokta;
			tpHazir = b.sayac() + (int) BotBaglami.ozelAyar("isinlanmaBekle");
			tpAcilis++;
		}
	}
}
